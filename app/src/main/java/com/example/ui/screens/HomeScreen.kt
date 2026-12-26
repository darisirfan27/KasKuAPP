package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BudgetProgress
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.model.WalletWithBalance
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.MoneyRowStyle
import com.example.util.formatRupiah
import com.example.util.iconForKey
import com.example.util.parseHexColor
import com.example.viewmodel.KasKuDashboardData

@Composable
fun HomeScreen(
    data: KasKuDashboardData,
    userDisplayName: String,
    onToggleHidden: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onOpenAnalyticsBudget: () -> Unit,
    onAddWallet: () -> Unit,
    onWalletClick: (String) -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onSeeAllTransactions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    val categoryMap = data.categories.associateBy { it.id }
    val activeWallets = data.walletsWithBalance.filterNot { it.wallet.archived }
    val recentTransactions = data.monthTransactions.take(6)
    val greetingName = userDisplayName.trim().substringBefore(" ").ifBlank { "Sahabat" }
    val initials = greetingName.take(1).uppercase()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Halo, $greetingName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Ringkasan keuangan KasKu Anda",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Hero Balance Card
        item {
            HeroBalanceCard(
                totalBalance = data.totalBalance,
                monthIncome = data.monthIncome,
                monthExpense = data.monthExpense,
                selectedMonth = data.selectedMonth,
                balanceHidden = data.balanceHidden,
                onToggleHidden = onToggleHidden,
                onPrevMonth = onPrevMonth,
                onNextMonth = onNextMonth,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Masuk",
                    icon = Icons.Rounded.ArrowDownward,
                    tint = kasKu.income,
                    container = kasKu.incomeSoft,
                    onClick = { onQuickAddTransaction(TransactionType.INCOME) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_income")
                )
                QuickActionTile(
                    label = "Keluar",
                    icon = Icons.Rounded.ArrowUpward,
                    tint = kasKu.expense,
                    container = kasKu.expenseSoft,
                    onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_expense")
                )
                QuickActionTile(
                    label = "Transfer",
                    icon = Icons.Rounded.SwapHoriz,
                    tint = kasKu.transfer,
                    container = kasKu.transferSoft,
                    onClick = { onQuickAddTransaction(TransactionType.TRANSFER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_transfer")
                )
                QuickActionTile(
                    label = "Anggaran",
                    icon = Icons.Rounded.PieChart,
                    tint = MaterialTheme.colorScheme.secondary,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = onOpenAnalyticsBudget,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_open_budget")
                )
            }
        }

        // Wallets Horizontal Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dompet & Rekening",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onAddWallet,
                        modifier = Modifier.testTag("home_add_wallet_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(activeWallets, key = { it.wallet.id }) { item ->
                        WalletMiniCard(
                            item = item,
                            balanceHidden = data.balanceHidden,
                            onClick = { onWalletClick(item.wallet.id) }
                        )
                    }
                }
            }
        }

        // Budget Preview (if user has budgets this month)
        if (data.monthBudgets.isNotEmpty()) {
            item {
                BudgetTeaserCard(
                    budgets = data.monthBudgets.take(3),
                    balanceHidden = data.balanceHidden,
                    onSeeAll = onOpenAnalyticsBudget,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Transaksi Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (data.monthTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onSeeAllTransactions,
                        modifier = Modifier.testTag("home_see_all_tx_button")
                    ) {
                        Text("Lihat semua")
                    }
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "Belum Ada Transaksi",
                    message = "Mulai catat pemasukan atau pengeluaran pertama Anda bulan ini untuk melihat arus kas secara otomatis.",
                    actionLabel = "Catat Transaksi Pertama",
                    onAction = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(recentTransactions, key = { it.id }) { tx ->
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

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalKasKuColors.current.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WalletMiniCard(
    item: WalletWithBalance,
    balanceHidden: Boolean,
    onClick: () -> Unit
) {
    val accent = parseHexColor(item.wallet.colorHex)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalKasKuColors.current.cardBorder),
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("wallet_card_${item.wallet.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForKey(item.wallet.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = item.wallet.walletType.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Column {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatRupiah(item.balance, masked = balanceHidden),
                    style = MoneyRowStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BudgetTeaserCard(
    budgets: List<BudgetProgress>,
    balanceHidden: Boolean,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, kasKu.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Progres Anggaran",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onSeeAll) {
                    Text("Kelola")
                }
            }
            budgets.forEach { bp ->
                val progressColor = when {
                    bp.ratio >= 1f -> kasKu.expense
                    bp.ratio >= 0.8f -> kasKu.warning
                    else -> parseHexColor(bp.colorHex)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bp.budget.categoryName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(bp.ratio * 100).toInt()}% • ${formatRupiah(bp.spent, masked = balanceHidden)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = progressColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { bp.ratio.coerceIn(0f, 1f) },
                        color = progressColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}
