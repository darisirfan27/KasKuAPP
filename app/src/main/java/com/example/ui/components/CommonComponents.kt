package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CategoryBreakdown
import com.example.model.MonthlyCashflowPoint
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.MoneyDisplayStyle
import com.example.ui.theme.MoneyHeadlineStyle
import com.example.ui.theme.MoneyRowStyle
import com.example.util.formatRupiah
import com.example.util.formatRupiahCompact
import com.example.util.formatShortDate
import com.example.util.formatYearMonthLabel
import com.example.util.iconForKey
import com.example.util.parseHexColor

@Composable
fun HeroBalanceCard(
    totalBalance: Long,
    monthIncome: Long,
    monthExpense: Long,
    selectedMonth: String,
    balanceHidden: Boolean,
    onToggleHidden: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(kasKu.heroStart, kasKu.heroEnd)
                )
            )
    ) {
        // Subtle editorial geometric rings drawn behind content
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.92f, size.height * 0.08f)
            )
            drawCircle(
                color = Color(0xFFE5B04C).copy(alpha = 0.14f),
                radius = size.minDimension * 0.28f,
                center = Offset(size.width * 0.88f, size.height * 0.95f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 340.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Total Saldo Bersih",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        MonthSwitcherPill(
                            yearMonth = selectedMonth,
                            onPrev = onPrevMonth,
                            onNext = onNextMonth,
                            darkSurface = true
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total Saldo Bersih",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        MonthSwitcherPill(
                            yearMonth = selectedMonth,
                            onPrev = onPrevMonth,
                            onNext = onNextMonth,
                            darkSurface = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatRupiah(totalBalance, masked = balanceHidden),
                    style = MoneyDisplayStyle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(
                    onClick = onToggleHidden,
                    modifier = Modifier.testTag("toggle_balance_visibility")
                ) {
                    Icon(
                        imageVector = if (balanceHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (balanceHidden) "Tampilkan saldo" else "Sembunyikan saldo",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroFlowBadge(
                    label = "Pemasukan",
                    amount = monthIncome,
                    isIncome = true,
                    masked = balanceHidden,
                    modifier = Modifier.weight(1f)
                )
                HeroFlowBadge(
                    label = "Pengeluaran",
                    amount = monthExpense,
                    isIncome = false,
                    masked = balanceHidden,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroFlowBadge(
    label: String,
    amount: Long,
    isIncome: Boolean,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (isIncome) Color(0xFF63D9AD).copy(alpha = 0.22f)
                        else Color(0xFFFF8F85).copy(alpha = 0.24f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = if (isIncome) Color(0xFF8FF0C9) else Color(0xFFFFB2AB),
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatRupiah(amount, masked = masked),
                    style = MoneyRowStyle.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MonthSwitcherPill(
    yearMonth: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    darkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgColor = if (darkSurface) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
    val textColor = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val border = if (darkSurface) null else BorderStroke(1.dp, LocalKasKuColors.current.cardBorder)

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = border,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier.testTag("month_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Bulan sebelumnya",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = formatYearMonthLabel(yearMonth),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = textColor,
                maxLines = 1
            )
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("month_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Bulan berikutnya",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun CategoryIconBadge(
    iconKey: String,
    colorHex: String,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp
) {
    val color = parseHexColor(colorHex)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconForKey(iconKey),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun TransactionItemCard(
    transaction: Transaction,
    categoryIconKey: String,
    categoryColorHex: String,
    balanceHidden: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    val (amountColor, signPrefix) = when (transaction.transactionType) {
        TransactionType.INCOME -> kasKu.income to "+"
        TransactionType.EXPENSE -> kasKu.expense to "-"
        TransactionType.TRANSFER -> kasKu.transfer to ""
    }
    val title = when {
        transaction.transactionType == TransactionType.TRANSFER ->
            "Transfer ke ${transaction.toWalletName ?: "Dompet"}"
        transaction.categoryName.isNotBlank() -> transaction.categoryName
        else -> transaction.transactionType.label
    }
    val subtitle = buildString {
        if (transaction.transactionType == TransactionType.TRANSFER) {
            append("${transaction.walletName} → ${transaction.toWalletName ?: "-"}")
        } else {
            append(transaction.walletName.ifBlank { "Dompet" })
        }
        if (transaction.note.isNotBlank()) {
            append(" • ")
            append(transaction.note)
        }
        if (!transaction.recordedBy.isNullOrBlank()) {
            val shortName = transaction.recordedBy.substringBefore("@").take(16)
            if (shortName.isNotBlank()) {
                append(" • ")
                append(shortName)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, kasKu.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("tx_item_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (transaction.transactionType == TransactionType.TRANSFER) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(kasKu.transferSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Transfer",
                        tint = kasKu.transfer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                CategoryIconBadge(
                    iconKey = categoryIconKey,
                    colorHex = categoryColorHex
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (balanceHidden) "Rp ••••••" else "$signPrefix${formatRupiah(transaction.amount)}",
                    style = MoneyRowStyle,
                    color = amountColor,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatShortDate(transaction.transactionDateMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun EmptyLedgerState(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_ledger)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFFF7F6F2),
            modifier = Modifier.fillMaxWidth(0.76f)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_ledger,
                contentDescription = "Buku kas masih kosong",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("empty_state_cta_button")
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun SixMonthCashflowChart(
    points: List<MonthlyCashflowPoint>,
    modifier: Modifier = Modifier
) {
    val kasKu = LocalKasKuColors.current
    val maxVal = (points.maxOfOrNull { maxOf(it.income, it.expense) } ?: 1L).coerceAtLeast(1L)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tren Arus Kas 6 Bulan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(label = "Masuk", color = kasKu.income)
                LegendDot(label = "Keluar", color = kasKu.expense)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.24f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            val gap = 4.dp.toPx()
            val maxHeight = size.height - 8.dp.toPx()

            // Horizontal baseline + guide
            drawLine(
                color = trackColor,
                start = Offset(0f, maxHeight * 0.5f),
                end = Offset(size.width, maxHeight * 0.5f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = trackColor,
                start = Offset(0f, maxHeight),
                end = Offset(size.width, maxHeight),
                strokeWidth = 1.5.dp.toPx()
            )

            points.forEachIndexed { index, pt ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incomeH = ((pt.income.toFloat() / maxVal.toFloat()) * maxHeight).coerceAtLeast(if (pt.income > 0) 6.dp.toPx() else 2.dp.toPx())
                val expenseH = ((pt.expense.toFloat() / maxVal.toFloat()) * maxHeight).coerceAtLeast(if (pt.expense > 0) 6.dp.toPx() else 2.dp.toPx())

                drawRoundRect(
                    color = if (pt.income > 0) kasKu.income else trackColor,
                    topLeft = Offset(centerX - barWidth - gap / 2f, maxHeight - incomeH),
                    size = Size(barWidth, incomeH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = if (pt.expense > 0) kasKu.expense else trackColor,
                    topLeft = Offset(centerX + gap / 2f, maxHeight - expenseH),
                    size = Size(barWidth, expenseH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                Text(
                    text = pt.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Skala puncak: ${formatRupiahCompact(maxVal)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdown>,
    totalAmount: Long,
    centerLabel: String,
    balanceHidden: Boolean,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480),
        label = "donut_reveal"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(152.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = 22.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )

                var startAngle = -90f
                val gapAngle = if (items.size > 1) 2.5f else 0f
                items.forEach { item ->
                    val sweep = (item.percentage / 100f) * 360f * progress
                    val drawSweep = (sweep - gapAngle).coerceAtLeast(1f)
                    drawArc(
                        color = parseHexColor(item.colorHex),
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (balanceHidden) "••••" else formatRupiahCompact(totalAmount),
                    style = MoneyHeadlineStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.take(5).forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(item.colorHex))
                    )
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${item.percentage.toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
