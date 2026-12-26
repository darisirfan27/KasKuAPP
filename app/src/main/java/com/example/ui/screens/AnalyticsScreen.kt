package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BudgetProgress
import com.example.model.CategoryBreakdown
import com.example.model.CategoryType
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonthSwitcherPill
import com.example.ui.components.SixMonthCashflowChart
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.MoneyHeadlineStyle
import com.example.ui.theme.MoneyRowStyle
import com.example.util.formatRupiah
import com.example.util.parseHexColor
import com.example.viewmodel.KasKuDashboardData

@Composable
fun AnalyticsScreen(
    data: KasKuDashboardData,
    initialTab: Int,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBudget: () -> Unit,
    onEditBudget: (BudgetProgress) -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var breakdownType by remember { mutableIntStateOf(0) } // 0 = Expense, 1 = Income
    val kasKu = LocalKasKuColors.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        val activeBreakdownList = if (breakdownType == 0) data.expenseBreakdown else data.incomeBreakdown
        val activeBreakdownTotal = if (breakdownType == 0) data.monthExpense else data.monthIncome

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Analisis",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    MonthSwitcherPill(
                        yearMonth = data.selectedMonth,
                        onPrev = onPrevMonth,
                        onNext = onNextMonth
                    )
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("analytics_tab_report")
                    ) {
                        Text("Laporan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("analytics_tab_budget")
                    ) {
                        Text("Anggaran", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (selectedTab == 0) {
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                NetCashflowSummaryCard(data = data)
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, kasKu.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SixMonthCashflowChart(
                                        points = data.sixMonthTrend,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = onExportCsv,
                                    enabled = data.monthTransactions.isNotEmpty(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("export_csv_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Bagikan Laporan CSV Bulan Ini", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryBreakdownCard(
                                    breakdownType = breakdownType,
                                    onBreakdownTypeChange = { breakdownType = it },
                                    activeList = activeBreakdownList,
                                    activeTotal = activeBreakdownTotal,
                                    balanceHidden = data.balanceHidden
                                )
                                activeBreakdownList.forEach { item ->
                                    BreakdownDetailRow(item = item, balanceHidden = data.balanceHidden)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        NetCashflowSummaryCard(data = data)
                    }

                    // 6-Month Bar Chart
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, kasKu.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SixMonthCashflowChart(
                                points = data.sixMonthTrend,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }

                    // Donut Breakdown
                    item {
                        CategoryBreakdownCard(
                            breakdownType = breakdownType,
                            onBreakdownTypeChange = { breakdownType = it },
                            activeList = activeBreakdownList,
                            activeTotal = activeBreakdownTotal,
                            balanceHidden = data.balanceHidden
                        )
                    }

                    // Detailed Category List
                    items(activeBreakdownList, key = { "bd_${breakdownType}_${it.categoryId}" }) { item ->
                        BreakdownDetailRow(item = item, balanceHidden = data.balanceHidden)
                    }

                    // Export CSV Button
                    item {
                        OutlinedButton(
                            onClick = onExportCsv,
                            enabled = data.monthTransactions.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bagikan Laporan CSV Bulan Ini", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
            // Budget Tab
            item {
                val totalLimit = data.monthBudgets.sumOf { it.budget.limitAmount }
                val totalSpent = data.monthBudgets.sumOf { it.spent }
                val totalRatio = if (totalLimit > 0L) (totalSpent.toFloat() / totalLimit.toFloat()) else 0f
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, kasKu.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Total Anggaran Terpakai",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${formatRupiah(totalSpent, masked = data.balanceHidden)} / ${formatRupiah(totalLimit, masked = data.balanceHidden)}",
                                    style = MoneyRowStyle.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onAddBudget,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("add_budget_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Atur")
                            }
                        }
                        if (totalLimit > 0L) {
                            LinearProgressIndicator(
                                progress = { totalRatio.coerceIn(0f, 1f) },
                                color = when {
                                    totalRatio >= 1f -> kasKu.expense
                                    totalRatio >= 0.8f -> kasKu.warning
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }

            if (data.monthBudgets.isEmpty()) {
                item {
                    EmptyLedgerState(
                        title = "Belum Ada Anggaran",
                        message = "Tetapkan batas pengeluaran bulanan per kategori agar keuangan tetap terkendali.",
                        actionLabel = "Buat Anggaran Pertama",
                        onAction = onAddBudget
                    )
                }
            } else {
                items(data.monthBudgets, key = { it.budget.id }) { bp ->
                    BudgetProgressCard(
                        item = bp,
                        balanceHidden = data.balanceHidden,
                        onClick = { onEditBudget(bp) }
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun NetCashflowSummaryCard(data: KasKuDashboardData) {
    val kasKu = LocalKasKuColors.current
    val net = data.monthIncome - data.monthExpense
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, kasKu.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Arus Kas Bersih",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiah(net, showSign = true, masked = data.balanceHidden),
                        style = MoneyHeadlineStyle,
                        color = if (net >= 0) kasKu.income else kasKu.expense,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (data.savingsRatePercent >= 0) kasKu.incomeSoft else kasKu.expenseSoft
                ) {
                    Text(
                        text = "Tabung ${data.savingsRatePercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (data.savingsRatePercent >= 0) kasKu.income else kasKu.expense,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricBox(
                    label = "Total Masuk",
                    amount = data.monthIncome,
                    color = kasKu.income,
                    bg = kasKu.incomeSoft,
                    masked = data.balanceHidden,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "Total Keluar",
                    amount = data.monthExpense,
                    color = kasKu.expense,
                    bg = kasKu.expenseSoft,
                    masked = data.balanceHidden,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    breakdownType: Int,
    onBreakdownTypeChange: (Int) -> Unit,
    activeList: List<CategoryBreakdown>,
    activeTotal: Long,
    balanceHidden: Boolean
) {
    val kasKu = LocalKasKuColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, kasKu.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Distribusi Kategori",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = breakdownType == 0,
                    onClick = { onBreakdownTypeChange(0) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text(CategoryType.EXPENSE.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = breakdownType == 1,
                    onClick = { onBreakdownTypeChange(1) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text(CategoryType.INCOME.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (activeList.isEmpty()) {
                Text(
                    text = "Belum ada data ${if (breakdownType == 0) "pengeluaran" else "pemasukan"} pada bulan ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                CategoryDonutChart(
                    items = activeList,
                    totalAmount = activeTotal,
                    centerLabel = if (breakdownType == 0) "Keluar" else "Masuk",
                    balanceHidden = balanceHidden
                )
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    amount: Long,
    color: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
            Text(
                text = formatRupiah(amount, masked = masked),
                style = MoneyRowStyle.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BreakdownDetailRow(
    item: CategoryBreakdown,
    balanceHidden: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalKasKuColors.current.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIconBadge(iconKey = item.iconKey, colorHex = item.colorHex, size = 38.dp, iconSize = 19.dp)
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRupiah(item.total, masked = balanceHidden),
                        style = MoneyRowStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", item.percentage)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                color = parseHexColor(item.colorHex),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun BudgetProgressCard(
    item: BudgetProgress,
    balanceHidden: Boolean,
    onClick: () -> Unit
) {
    val kasKu = LocalKasKuColors.current
    val remaining = item.budget.limitAmount - item.spent
    val (statusLabel, statusColor, statusBg) = when {
        item.ratio >= 1f -> Triple("Melebihi", kasKu.expense, kasKu.expenseSoft)
        item.ratio >= 0.8f -> Triple("Waspada", kasKu.warning, kasKu.warningSoft)
        else -> Triple("Aman", kasKu.income, kasKu.incomeSoft)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, kasKu.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("budget_card_${item.budget.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIconBadge(iconKey = item.iconKey, colorHex = item.colorHex, size = 40.dp, iconSize = 20.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.budget.categoryName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (remaining >= 0) "Sisa ${formatRupiah(remaining, masked = balanceHidden)}"
                        else "Lewat ${formatRupiah(-remaining, masked = balanceHidden)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else kasKu.expense
                    )
                }
                Surface(shape = CircleShape, color = statusBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { item.ratio.coerceIn(0f, 1f) },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Terpakai ${formatRupiah(item.spent, masked = balanceHidden)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Batas ${formatRupiah(item.budget.limitAmount, masked = balanceHidden)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
