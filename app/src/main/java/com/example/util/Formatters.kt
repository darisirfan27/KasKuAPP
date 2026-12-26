package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.Transaction
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val IndonesiaLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long, showSign: Boolean = false, masked: Boolean = false): String {
    if (masked) return "Rp ••••••"
    val formatter = NumberFormat.getNumberInstance(IndonesiaLocale)
    val absFormatted = formatter.format(kotlin.math.abs(amount))
    val sign = when {
        amount < 0 -> "-"
        showSign && amount > 0 -> "+"
        else -> ""
    }
    return "${sign}Rp $absFormatted"
}

fun formatRupiahCompact(amount: Long): String {
    val abs = kotlin.math.abs(amount)
    val sign = if (amount < 0) "-" else ""
    return when {
        abs >= 1_000_000_000L -> String.format(IndonesiaLocale, "%s%.1fM", sign, abs / 1_000_000_000.0)
        abs >= 1_000_000L -> String.format(IndonesiaLocale, "%s%.1fjt", sign, abs / 1_000_000.0)
        abs >= 1_000L -> String.format(IndonesiaLocale, "%s%drb", sign, abs / 1_000L)
        else -> "${sign}$abs"
    }
}

fun formatNumberInput(digitsOnly: String): String {
    val cleaned = digitsOnly.filter { it.isDigit() }.trimStart('0')
    if (cleaned.isEmpty()) return ""
    val value = cleaned.toLongOrNull() ?: return ""
    return NumberFormat.getNumberInstance(IndonesiaLocale).format(value)
}

fun parseRupiahDigits(input: String): Long {
    val digits = input.filter { it.isDigit() }
    return digits.toLongOrNull() ?: 0L
}

fun currentYearMonth(): String {
    val cal = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

fun millisToYearMonth(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

fun shiftYearMonth(yearMonth: String, offsetMonths: Int): String {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, offsetMonths)
    }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

private val MonthNamesId = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)

private val ShortMonthNamesId = listOf(
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
)

fun formatYearMonthLabel(yearMonth: String): String {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0) ?: ""
    val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12) - 1
    return "${MonthNamesId[monthIdx]} $year"
}

fun formatYearMonthShort(yearMonth: String): String {
    val parts = yearMonth.split("-")
    val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12) - 1
    return ShortMonthNamesId[monthIdx]
}

fun formatDateHeader(millis: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        sameDay(target, today) -> "Hari Ini"
        sameDay(target, yesterday) -> "Kemarin"
        else -> SimpleDateFormat("EEEE, d MMM yyyy", IndonesiaLocale).format(Date(millis))
    }
}

fun formatShortDate(millis: Long): String {
    return SimpleDateFormat("d MMM yyyy", IndonesiaLocale).format(Date(millis))
}

fun dayStartMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF0F5C4A)): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        if (cleaned.length == 6) {
            Color(android.graphics.Color.parseColor("#$cleaned"))
        } else {
            fallback
        }
    } catch (_: IllegalArgumentException) {
        fallback
    }
}

val AvailableIconKeys = listOf(
    "restaurant" to "Makan",
    "coffee" to "Kopi",
    "directions_car" to "Transpor",
    "shopping_bag" to "Belanja",
    "receipt_long" to "Tagihan",
    "home" to "Rumah",
    "medical_services" to "Sehat",
    "movie" to "Hiburan",
    "sports_esports" to "Game",
    "school" to "Edukasi",
    "work" to "Gaji",
    "store" to "Usaha",
    "card_giftcard" to "Bonus",
    "trending_up" to "Investasi",
    "savings" to "Tabungan",
    "payments" to "Tunai",
    "account_balance" to "Bank",
    "account_balance_wallet" to "Dompet",
    "category" to "Umum",
    "more_horiz" to "Lainnya"
)

fun iconForKey(key: String): ImageVector = when (key) {
    "restaurant" -> Icons.Rounded.Restaurant
    "coffee" -> Icons.Rounded.Coffee
    "directions_car" -> Icons.Rounded.DirectionsCar
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "receipt_long" -> Icons.AutoMirrored.Rounded.ReceiptLong
    "home" -> Icons.Rounded.Home
    "medical_services" -> Icons.Rounded.MedicalServices
    "movie" -> Icons.Rounded.Movie
    "sports_esports" -> Icons.Rounded.SportsEsports
    "school" -> Icons.Rounded.School
    "work" -> Icons.Rounded.Work
    "store" -> Icons.Rounded.Store
    "card_giftcard" -> Icons.Rounded.CardGiftcard
    "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
    "savings" -> Icons.Rounded.Savings
    "payments" -> Icons.Rounded.Payments
    "account_balance" -> Icons.Rounded.AccountBalance
    "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
    "swap_horiz" -> Icons.Rounded.SwapHoriz
    "more_horiz" -> Icons.Rounded.MoreHoriz
    else -> Icons.Rounded.Category
}

fun buildMonthlyCsvReport(yearMonth: String, transactions: List<Transaction>): String {
    val header = "ID,Tipe,Nominal,ID Kategori,ID Dompet,ID Dompet Tujuan,Tanggal,Waktu,Catatan,Dibuat Pada,Diperbarui Pada,Dicatat Oleh"
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    val rows = transactions
        .sortedBy { it.transactionDateMillis }
        .map { tx ->
            val dt = Date(tx.transactionDateMillis)
            val date = dateFmt.format(dt)
            val time = timeFmt.format(dt)
            val catId = if (tx.type == "TRANSFER") "transfer" else (tx.categoryId ?: "")
            val toWallet = tx.toWalletId ?: ""
            val noteEscaped = "\"${tx.note.replace("\"", "\"\"")}\""
            val createdMs = tx.createdAt?.toDate()?.time ?: tx.transactionDateMillis
            val updatedMs = tx.updatedAt?.toDate()?.time ?: createdMs
            val recorder = tx.recordedBy ?: ""
            "${tx.id},${tx.type.lowercase(Locale.US)},${tx.amount},$catId,${tx.walletId},$toWallet,$date,$time,$noteEscaped,$createdMs,$updatedMs,$recorder"
        }
    return buildString {
        appendLine(header)
        rows.forEach { appendLine(it) }
    }
}
