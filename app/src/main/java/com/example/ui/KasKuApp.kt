package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.KasKuRepository
import com.example.model.Budget
import com.example.model.Category
import com.example.model.CategoryType
import com.example.model.ThemeMode
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.Wallet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsSettingsScreen
import com.example.ui.sheets.BudgetEditorSheet
import com.example.ui.sheets.CategoryEditorSheet
import com.example.ui.sheets.TransactionEditorSheet
import com.example.ui.sheets.WalletEditorSheet
import com.example.ui.theme.KasKuTheme
import com.example.util.buildMonthlyCsvReport
import com.example.util.formatYearMonthLabel
import com.example.viewmodel.KasKuViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class KasKuTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Beranda", Icons.Rounded.Home, Icons.Outlined.Home),
    TRANSACTIONS("Transaksi", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    ANALYTICS("Analisis", Icons.Rounded.PieChart, Icons.Outlined.PieChart),
    WALLETS("Dompet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)
}

@Composable
fun KasKuAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var themeOverride by remember { mutableStateOf(ThemeMode.SYSTEM) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val darkTheme = when (themeOverride) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    KasKuTheme(darkTheme = darkTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            key(user.uid) {
                KasKuMainScreen(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName.orEmpty(),
                    userEmail = user.email.orEmpty(),
                    onThemeResolved = { themeOverride = it }
                )
            }
        }
    }
}

@Composable
private fun KasKuMainScreen(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    onThemeResolved: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KasKuViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KasKuViewModel(KasKuRepository(db), currentUserId)
            }
        }
    )

    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val csvPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSpreadsheetFromUri(context, uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(KasKuTab.HOME) }
    var analyticsInitialTab by remember { mutableIntStateOf(0) }

    // Sheet States
    var showTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showWalletSheet by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }

    var showCategorySheet by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var initialCategoryType by remember { mutableStateOf(CategoryType.EXPENSE) }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }

    if (currentTab != KasKuTab.HOME) {
        BackHandler { currentTab = KasKuTab.HOME }
    }

    val loadedData = (state as? UiState.Success)?.data
    LaunchedEffect(loadedData?.themeMode) {
        loadedData?.themeMode?.let(onThemeResolved)
    }

    fun shareCsv() {
        val data = loadedData ?: return
        val csv = buildMonthlyCsvReport(data.selectedMonth, data.monthTransactions)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan KasKu ${formatYearMonthLabel(data.selectedMonth)}")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan CSV"))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (loadedData != null && currentTab != KasKuTab.WALLETS) {
                    FloatingActionButton(
                        onClick = {
                            editingTx = null
                            initialTxType = TransactionType.EXPENSE
                            showTxSheet = true
                        },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Catat transaksi baru")
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        KasKuTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == KasKuTab.ANALYTICS) analyticsInitialTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        KasKuTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == KasKuTab.ANALYTICS) analyticsInitialTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val ui = state) {
                        UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Menyiapkan buku kas…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Gagal memuat data: ${ui.message}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        is UiState.Success -> {
                            val data = ui.data
                            val contentModifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1080.dp)

                            when (currentTab) {
                                KasKuTab.HOME -> HomeScreen(
                                    data = data,
                                    userDisplayName = data.profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
                                    onToggleHidden = { viewModel.toggleBalanceHidden(data.balanceHidden) },
                                    onPrevMonth = { viewModel.changeMonth(-1) },
                                    onNextMonth = { viewModel.changeMonth(1) },
                                    onQuickAddTransaction = { type ->
                                        editingTx = null
                                        initialTxType = type
                                        showTxSheet = true
                                    },
                                    onOpenAnalyticsBudget = {
                                        analyticsInitialTab = 1
                                        currentTab = KasKuTab.ANALYTICS
                                    },
                                    onAddWallet = {
                                        editingWallet = null
                                        showWalletSheet = true
                                    },
                                    onWalletClick = { walletId ->
                                        viewModel.updateWalletFilter(walletId)
                                        currentTab = KasKuTab.TRANSACTIONS
                                    },
                                    onTransactionClick = { tx ->
                                        editingTx = tx
                                        initialTxType = tx.transactionType
                                        showTxSheet = true
                                    },
                                    onSeeAllTransactions = { currentTab = KasKuTab.TRANSACTIONS },
                                    onImportBundledSpreadsheet = { viewModel.importBundledSpreadsheet(context) },
                                    isBusy = isBusy,
                                    modifier = contentModifier
                                )

                                KasKuTab.TRANSACTIONS -> TransactionsScreen(
                                    data = data,
                                    filters = filters,
                                    onPrevMonth = { viewModel.changeMonth(-1) },
                                    onNextMonth = { viewModel.changeMonth(1) },
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onTypeFilterChange = viewModel::updateTypeFilter,
                                    onWalletFilterChange = viewModel::updateWalletFilter,
                                    onTransactionClick = { tx ->
                                        editingTx = tx
                                        initialTxType = tx.transactionType
                                        showTxSheet = true
                                    },
                                    onAddTransaction = {
                                        editingTx = null
                                        initialTxType = TransactionType.EXPENSE
                                        showTxSheet = true
                                    },
                                    modifier = contentModifier
                                )

                                KasKuTab.ANALYTICS -> AnalyticsScreen(
                                    data = data,
                                    initialTab = analyticsInitialTab,
                                    onPrevMonth = { viewModel.changeMonth(-1) },
                                    onNextMonth = { viewModel.changeMonth(1) },
                                    onAddBudget = {
                                        editingBudget = null
                                        showBudgetSheet = true
                                    },
                                    onEditBudget = { bp ->
                                        editingBudget = bp.budget
                                        showBudgetSheet = true
                                    },
                                    onExportCsv = ::shareCsv,
                                    modifier = contentModifier
                                )

                                KasKuTab.WALLETS -> WalletsSettingsScreen(
                                    data = data,
                                    userDisplayName = data.profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
                                    userEmail = data.profile?.email?.ifBlank { userEmail } ?: userEmail,
                                    onAddWallet = {
                                        editingWallet = null
                                        showWalletSheet = true
                                    },
                                    onEditWallet = { w ->
                                        editingWallet = w.wallet
                                        showWalletSheet = true
                                    },
                                    onAddCategory = { cType ->
                                        editingCategory = null
                                        initialCategoryType = cType
                                        showCategorySheet = true
                                    },
                                    onEditCategory = { c ->
                                        editingCategory = c
                                        initialCategoryType = c.categoryType
                                        showCategorySheet = true
                                    },
                                    onThemeModeChange = { mode ->
                                        onThemeResolved(mode)
                                        viewModel.setThemeMode(mode)
                                    },
                                    onExportCsv = ::shareCsv,
                                    onImportBundledSpreadsheet = { viewModel.importBundledSpreadsheet(context) },
                                    onPickCsvFile = {
                                        csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                    },
                                    onSyncSpreadsheetUrl = viewModel::syncSpreadsheetFromUrl,
                                    isBusy = isBusy,
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    },
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Modal Bottom Sheets
    if (showTxSheet && loadedData != null) {
        TransactionEditorSheet(
            editing = editingTx,
            initialType = initialTxType,
            wallets = loadedData.wallets,
            categories = loadedData.categories,
            isBusy = isBusy,
            onDismiss = { showTxSheet = false },
            onSave = { existingId, type, amount, wallet, toWallet, category, note, dateMillis ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    type = type,
                    amount = amount,
                    wallet = wallet,
                    toWallet = toWallet,
                    category = category,
                    note = note,
                    transactionDateMillis = dateMillis,
                    onSuccess = { showTxSheet = false }
                )
            },
            onDelete = { txId ->
                viewModel.deleteTransaction(txId) { showTxSheet = false }
            }
        )
    }

    if (showWalletSheet) {
        WalletEditorSheet(
            editing = editingWallet,
            isBusy = isBusy,
            onDismiss = { showWalletSheet = false },
            onSave = { id, name, type, initBal, color, icon, archived ->
                viewModel.saveWallet(id, name, type, initBal, color, icon, archived) {
                    showWalletSheet = false
                }
            },
            onDelete = { id ->
                viewModel.deleteWallet(id) { showWalletSheet = false }
            }
        )
    }

    if (showCategorySheet) {
        CategoryEditorSheet(
            editing = editingCategory,
            initialType = initialCategoryType,
            isBusy = isBusy,
            onDismiss = { showCategorySheet = false },
            onSave = { id, name, type, icon, color ->
                viewModel.saveCategory(id, name, type, icon, color) {
                    showCategorySheet = false
                }
            },
            onDelete = { id ->
                viewModel.deleteCategory(id) { showCategorySheet = false }
            }
        )
    }

    if (showBudgetSheet && loadedData != null) {
        val expenseCategories = loadedData.categories.filter { it.categoryType == CategoryType.EXPENSE }
        BudgetEditorSheet(
            editing = editingBudget,
            yearMonth = loadedData.selectedMonth,
            expenseCategories = expenseCategories,
            isBusy = isBusy,
            onDismiss = { showBudgetSheet = false },
            onSave = { id, category, ym, limit ->
                viewModel.saveBudget(id, category, ym, limit) { showBudgetSheet = false }
            },
            onDelete = { id ->
                viewModel.deleteBudget(id) { showBudgetSheet = false }
            }
        )
    }
}
