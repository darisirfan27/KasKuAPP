package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonthSwitcherPill
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.MoneyRowStyle
import com.example.util.dayStartMillis
import com.example.util.formatDateHeader
import com.example.util.formatRupiah
import com.example.viewmodel.KasKuDashboardData
import com.example.viewmodel.TransactionFilters

@Composable
fun TransactionsScreen(
    data: KasKuDashboardData,
    filters: TransactionFilters,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onWalletFilterChange: (String?) -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onAddTransaction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    val categoryMap = remember(data.categories) { data.categories.associateBy { it.id } }

    val filtered = remember(data.monthTransactions, filters) {
        val q = filters.query.trim().lowercase()
        data.monthTransactions.filter { tx ->
            val matchesType = filters.type == null || tx.transactionType == filters.type
            val matchesWallet = filters.walletId == null ||
                tx.walletId == filters.walletId ||
                tx.toWalletId == filters.walletId
            val matchesQuery = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                tx.categoryName.lowercase().contains(q) ||
                tx.walletName.lowercase().contains(q) ||
                (tx.toWalletName?.lowercase()?.contains(q) == true)
            matchesType && matchesWallet && matchesQuery
        }
    }

    val totalIn = remember(filtered) {
        filtered.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amount }
    }
    val totalOut = remember(filtered) {
        filtered.filter { it.transactionType == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val net = totalIn - totalOut

    val grouped = remember(filtered) {
        filtered
            .sortedByDescending { it.transactionDateMillis }
            .groupBy { dayStartMillis(it.transactionDateMillis) }
            .entries
            .toList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Month Picker
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Transaksi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                MonthSwitcherPill(
                    yearMonth = data.selectedMonth,
                    onPrev = onPrevMonth,
                    onNext = onNextMonth
                )
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = filters.query,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari kategori, dompet, atau catatan…") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (filters.query.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = kasKu.cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("transactions_search_input")
            )
        }

        // Type & Wallet Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filters.type == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text("Semua") },
                        modifier = Modifier.testTag("filter_type_all")
                    )
                }
                items(TransactionType.entries) { type ->
                    FilterChip(
                        selected = filters.type == type,
                        onClick = { onTypeFilterChange(if (filters.type == type) null else type) },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("filter_type_${type.name.lowercase()}")
                    )
                }
                if (data.wallets.isNotEmpty()) {
                    items(data.wallets, key = { "wf_${it.id}" }) { wallet ->
                        FilterChip(
                            selected = filters.walletId == wallet.id,
                            onClick = {
                                onWalletFilterChange(if (filters.walletId == wallet.id) null else wallet.id)
                            },
                            label = { Text(wallet.name) }
                        )
                    }
                }
            }
        }

        // Filtered Summary Strip
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, kasKu.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryMiniCol("Masuk", totalIn, kasKu.income, data.balanceHidden, Modifier.weight(1f))
                    SummaryMiniCol("Keluar", totalOut, kasKu.expense, data.balanceHidden, Modifier.weight(1f))
                    SummaryMiniCol("Selisih", net, if (net >= 0) kasKu.income else kasKu.expense, data.balanceHidden, Modifier.weight(1f))
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = if (filters.query.isNotEmpty() || filters.type != null || filters.walletId != null) {
                        "Tidak Ada Hasil Cocok"
                    } else {
                        "Catatan Bulan Ini Kosong"
                    },
                    message = if (filters.query.isNotEmpty() || filters.type != null || filters.walletId != null) {
                        "Coba ubah filter atau kata kunci pencarian Anda."
                    } else {
                        "Tambahkan transaksi pemasukan, pengeluaran, atau transfer untuk mulai mencatat buku kas."
                    },
                    actionLabel = "Catat Transaksi",
                    onAction = onAddTransaction,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            grouped.forEach { (dayMillis, itemsForDay) ->
                item(key = "header_$dayMillis") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDateHeader(dayMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val dayNet = itemsForDay.sumOf {
                            when (it.transactionType) {
                                TransactionType.INCOME -> it.amount
                                TransactionType.EXPENSE -> -it.amount
                                TransactionType.TRANSFER -> 0L
                            }
                        }
                        if (dayNet != 0L) {
                            Text(
                                text = formatRupiah(dayNet, showSign = true, masked = data.balanceHidden),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (dayNet > 0) kasKu.income else kasKu.expense
                            )
                        }
                    }
                }
                items(itemsForDay, key = { it.id }) { tx ->
                    val cat = categoryMap[tx.categoryId]
                    TransactionItemCard(
                        transaction = tx,
                        categoryIconKey = cat?.iconKey ?: "category",
                        categoryColorHex = cat?.colorHex ?: if (tx.transactionType == TransactionType.INCOME) "#137A56" else "#C14338",
                        balanceHidden = data.balanceHidden,
                        onClick = { onTransactionClick(tx) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniCol(
    label: String,
    amount: Long,
    valueColor: androidx.compose.ui.graphics.Color,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatRupiah(amount, masked = masked),
            style = MoneyRowStyle.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
