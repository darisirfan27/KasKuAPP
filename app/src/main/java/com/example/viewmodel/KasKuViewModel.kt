package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KasKuRepository
import com.example.model.Budget
import com.example.model.BudgetProgress
import com.example.model.Category
import com.example.model.CategoryBreakdown
import com.example.model.CategoryType
import com.example.model.MonthlyCashflowPoint
import com.example.model.ThemeMode
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.Wallet
import com.example.model.WalletType
import com.example.model.WalletWithBalance
import com.example.util.currentYearMonth
import com.example.util.formatYearMonthShort
import com.example.util.shiftYearMonth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KasKuDashboardData(
    val profile: UserProfile?,
    val wallets: List<Wallet>,
    val walletsWithBalance: List<WalletWithBalance>,
    val categories: List<Category>,
    val allTransactions: List<Transaction>,
    val monthTransactions: List<Transaction>,
    val budgets: List<Budget>,
    val monthBudgets: List<BudgetProgress>,
    val selectedMonth: String,
    val totalBalance: Long,
    val monthIncome: Long,
    val monthExpense: Long,
    val savingsRatePercent: Int,
    val expenseBreakdown: List<CategoryBreakdown>,
    val incomeBreakdown: List<CategoryBreakdown>,
    val sixMonthTrend: List<MonthlyCashflowPoint>,
    val balanceHidden: Boolean,
    val themeMode: ThemeMode
)

data class TransactionFilters(
    val query: String = "",
    val type: TransactionType? = null,
    val walletId: String? = null
)

class KasKuViewModel(
    private val repository: KasKuRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(currentYearMonth())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _filters = MutableStateFlow(TransactionFilters())
    val filters: StateFlow<TransactionFilters> = _filters.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureAccountInitialized(currentUserId)
                .onFailure { err ->
                    Log.w(TAG, "Account init warning: ${err.message}", err)
                    _events.tryEmit(err.localizedMessage ?: "Gagal menyiapkan data awal akun.")
                }
        }
    }

    val dashboardState: StateFlow<UiState<KasKuDashboardData>> = combine(
        combine(
            repository.observeProfile(currentUserId),
            repository.observeWallets(currentUserId),
            repository.observeCategories(currentUserId)
        ) { profile, wallets, categories -> Triple(profile, wallets, categories) },
        combine(
            repository.observeTransactions(currentUserId),
            repository.observeBudgets(currentUserId),
            _selectedMonth
        ) { txs, budgets, month -> Triple(txs, budgets, month) }
    ) { (profile, wallets, categories), (allTx, budgets, month) ->
        UiState.Success(buildDashboard(profile, wallets, categories, allTx, budgets, month)) as UiState<KasKuDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing dashboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data KasKu."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private fun buildDashboard(
        profile: UserProfile?,
        wallets: List<Wallet>,
        categories: List<Category>,
        allTx: List<Transaction>,
        budgets: List<Budget>,
        month: String
    ): KasKuDashboardData {
        val monthTx = allTx.filter { it.yearMonth == month }
        val categoryMap = categories.associateBy { it.id }

        // Per-wallet real-time balances across all time + monthly cashflow
        val walletsWithBalance = wallets.map { wallet ->
            var balance = wallet.initialBalance
            var mIn = 0L
            var mOut = 0L
            for (tx in allTx) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> {
                        if (tx.walletId == wallet.id) {
                            balance += tx.amount
                            if (tx.yearMonth == month) mIn += tx.amount
                        }
                    }
                    TransactionType.EXPENSE -> {
                        if (tx.walletId == wallet.id) {
                            balance -= tx.amount
                            if (tx.yearMonth == month) mOut += tx.amount
                        }
                    }
                    TransactionType.TRANSFER -> {
                        if (tx.walletId == wallet.id) balance -= tx.amount
                        if (tx.toWalletId == wallet.id) balance += tx.amount
                    }
                }
            }
            WalletWithBalance(wallet, balance, mIn, mOut)
        }

        val activeWalletIds = wallets.filterNot { it.archived }.map { it.id }.toSet()
        val totalBalance = walletsWithBalance
            .filter { it.wallet.id in activeWalletIds }
            .sumOf { it.balance }

        val monthIncome = monthTx
            .filter { it.transactionType == TransactionType.INCOME }
            .sumOf { it.amount }
        val monthExpense = monthTx
            .filter { it.transactionType == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val savingsRate = if (monthIncome > 0L) {
            (((monthIncome - monthExpense).toDouble() / monthIncome.toDouble()) * 100.0).toInt()
        } else {
            0
        }

        val expenseBreakdown = computeBreakdown(
            monthTx.filter { it.transactionType == TransactionType.EXPENSE },
            categoryMap,
            monthExpense,
            defaultColor = "#C14338"
        )
        val incomeBreakdown = computeBreakdown(
            monthTx.filter { it.transactionType == TransactionType.INCOME },
            categoryMap,
            monthIncome,
            defaultColor = "#0F5C4A"
        )

        val sixMonthTrend = (-5..0).map { offset ->
            val ym = shiftYearMonth(month, offset)
            val txForYm = allTx.filter { it.yearMonth == ym }
            MonthlyCashflowPoint(
                yearMonth = ym,
                shortLabel = formatYearMonthShort(ym),
                income = txForYm.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amount },
                expense = txForYm.filter { it.transactionType == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }

        val spentByCategory = monthTx
            .filter { it.transactionType == TransactionType.EXPENSE && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val monthBudgets = budgets
            .filter { it.yearMonth == month }
            .map { budget ->
                val cat = categoryMap[budget.categoryId]
                BudgetProgress(
                    budget = budget,
                    spent = spentByCategory[budget.categoryId] ?: 0L,
                    colorHex = cat?.colorHex ?: "#0F5C4A",
                    iconKey = cat?.iconKey ?: "category"
                )
            }
            .sortedByDescending { it.ratio }

        return KasKuDashboardData(
            profile = profile,
            wallets = wallets,
            walletsWithBalance = walletsWithBalance,
            categories = categories,
            allTransactions = allTx,
            monthTransactions = monthTx,
            budgets = budgets,
            monthBudgets = monthBudgets,
            selectedMonth = month,
            totalBalance = totalBalance,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            savingsRatePercent = savingsRate,
            expenseBreakdown = expenseBreakdown,
            incomeBreakdown = incomeBreakdown,
            sixMonthTrend = sixMonthTrend,
            balanceHidden = profile?.balanceHidden == true,
            themeMode = ThemeMode.fromRaw(profile?.themeMode ?: ThemeMode.SYSTEM.name)
        )
    }

    private fun computeBreakdown(
        txs: List<Transaction>,
        categoryMap: Map<String, Category>,
        grandTotal: Long,
        defaultColor: String
    ): List<CategoryBreakdown> {
        if (grandTotal <= 0L || txs.isEmpty()) return emptyList()
        return txs.groupBy { it.categoryId ?: it.categoryName }
            .map { (key, list) ->
                val cat = categoryMap[key]
                val total = list.sumOf { it.amount }
                CategoryBreakdown(
                    categoryId = key,
                    categoryName = cat?.name ?: list.first().categoryName.ifBlank { "Lainnya" },
                    colorHex = cat?.colorHex ?: defaultColor,
                    iconKey = cat?.iconKey ?: "category",
                    total = total,
                    percentage = (total.toFloat() / grandTotal.toFloat()) * 100f
                )
            }
            .sortedByDescending { it.total }
    }

    fun changeMonth(offset: Int) {
        _selectedMonth.value = shiftYearMonth(_selectedMonth.value, offset)
    }

    fun setMonth(yearMonth: String) {
        _selectedMonth.value = yearMonth
    }

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(query = query)
    }

    fun updateTypeFilter(type: TransactionType?) {
        _filters.value = _filters.value.copy(type = type)
    }

    fun updateWalletFilter(walletId: String?) {
        _filters.value = _filters.value.copy(walletId = walletId)
    }

    fun toggleBalanceHidden(currentHidden: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, balanceHidden = !currentHidden)
                .onFailure { _events.tryEmit("Gagal memperbarui preferensi saldo.") }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, themeMode = mode)
                .onFailure { _events.tryEmit("Gagal mengubah tema aplikasi.") }
        }
    }

    fun importBundledSpreadsheet(context: android.content.Context) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val raw = com.example.data.SpreadsheetImporter.loadBundledCsv(context)
                val parsed = com.example.data.SpreadsheetImporter.parseCsv(raw)
                val result = repository.importSpreadsheetData(currentUserId, parsed)
                result.onSuccess { count ->
                    _selectedMonth.value = parsed.transactions.maxByOrNull { it.transactionDateMillis }?.yearMonth ?: _selectedMonth.value
                    _events.tryEmit("Berhasil mengimpor $count transaksi & ${parsed.wallets.size} dompet dari KasKu Database Keuangan.")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Gagal mengimpor data spreadsheet.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Gagal membaca file spreadsheet bawaan.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importSpreadsheetFromUri(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val raw = com.example.data.SpreadsheetImporter.readUriCsv(context, uri)
                val parsed = com.example.data.SpreadsheetImporter.parseCsv(raw)
                val result = repository.importSpreadsheetData(currentUserId, parsed)
                result.onSuccess { count ->
                    _selectedMonth.value = parsed.transactions.maxByOrNull { it.transactionDateMillis }?.yearMonth ?: _selectedMonth.value
                    val skippedNote = if (parsed.skippedRows > 0) " (${parsed.skippedRows} baris dilewati)" else ""
                    _events.tryEmit("Berhasil mengimpor $count transaksi dari file CSV$skippedNote.")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Gagal mengimpor file CSV.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Format file CSV tidak valid.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncSpreadsheetFromUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            _events.tryEmit("Masukkan link Google Sheets terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val raw = com.example.data.SpreadsheetImporter.fetchUrlCsv(trimmed)
                val parsed = com.example.data.SpreadsheetImporter.parseCsv(raw)
                val result = repository.importSpreadsheetData(currentUserId, parsed, spreadsheetUrl = trimmed)
                result.onSuccess { count ->
                    _selectedMonth.value = parsed.transactions.maxByOrNull { it.transactionDateMillis }?.yearMonth ?: _selectedMonth.value
                    _events.tryEmit("Tersinkronisasi! $count transaksi dimuat dari link Spreadsheet.")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan data spreadsheet.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Gagal terhubung ke link Spreadsheet.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amount: Long,
        wallet: Wallet,
        toWallet: Wallet?,
        category: Category?,
        note: String,
        transactionDateMillis: Long,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTransaction(
                userId = currentUserId,
                existingId = existingId,
                type = type,
                amount = amount,
                walletId = wallet.id,
                walletName = wallet.name,
                toWalletId = toWallet?.id,
                toWalletName = toWallet?.name,
                categoryId = category?.id,
                categoryName = category?.name ?: "",
                note = note,
                transactionDateMillis = transactionDateMillis
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(if (existingId == null) "Transaksi tersimpan." else "Transaksi diperbarui.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan transaksi.")
            }
        }
    }

    fun deleteTransaction(txId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTransaction(currentUserId, txId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Transaksi dihapus.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi.")
            }
        }
    }

    fun saveWallet(
        existingId: String?,
        name: String,
        type: WalletType,
        initialBalance: Long,
        colorHex: String,
        iconKey: String,
        archived: Boolean = false,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveWallet(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                type = type,
                initialBalance = initialBalance,
                colorHex = colorHex,
                iconKey = iconKey,
                archived = archived
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(if (existingId == null) "Dompet ditambahkan." else "Dompet diperbarui.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan dompet.")
            }
        }
    }

    fun deleteWallet(walletId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteWallet(currentUserId, walletId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Dompet dihapus.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menghapus dompet.")
            }
        }
    }

    fun saveCategory(
        existingId: String?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveCategory(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                type = type,
                iconKey = iconKey,
                colorHex = colorHex
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(if (existingId == null) "Kategori ditambahkan." else "Kategori diperbarui.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan kategori.")
            }
        }
    }

    fun deleteCategory(categoryId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCategory(currentUserId, categoryId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Kategori dihapus.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menghapus kategori.")
            }
        }
    }

    fun saveBudget(
        existingId: String?,
        category: Category,
        yearMonth: String,
        limitAmount: Long,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveBudget(
                userId = currentUserId,
                existingId = existingId,
                categoryId = category.id,
                categoryName = category.name,
                yearMonth = yearMonth,
                limitAmount = limitAmount
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Anggaran bulanan disimpan.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan anggaran.")
            }
        }
    }

    fun deleteBudget(budgetId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteBudget(currentUserId, budgetId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Anggaran dihapus.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menghapus anggaran.")
            }
        }
    }

    private companion object {
        const val TAG = "KasKuVM"
    }
}
