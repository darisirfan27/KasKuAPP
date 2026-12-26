package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.CategoryType
import com.example.model.TransactionType
import com.example.model.WalletType
import com.example.util.millisToYearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

data class ImportedWalletSpec(
    val id: String,
    val name: String,
    val type: WalletType,
    val colorHex: String,
    val iconKey: String
)

data class ImportedCategorySpec(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: String
)

data class ImportedTransactionRow(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val categoryId: String?,
    val walletId: String,
    val toWalletId: String?,
    val transactionDateMillis: Long,
    val yearMonth: String,
    val note: String,
    val recordedBy: String?
)

data class ParsedSpreadsheet(
    val wallets: List<ImportedWalletSpec>,
    val categories: List<ImportedCategorySpec>,
    val transactions: List<ImportedTransactionRow>,
    val skippedRows: Int
)

object SpreadsheetImporter {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    private val SHEETS_ID_REGEX = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)")
    private val GID_REGEX = Regex("[?#&]gid=(\\d+)")

    private val knownWallets = mapOf(
        "wal-tunai" to ImportedWalletSpec("wal-tunai", "Tunai", WalletType.CASH, "#0F5C4A", "payments"),
        "wal-ewallet" to ImportedWalletSpec("wal-ewallet", "E-Wallet", WalletType.EWALLET, "#B97A14", "account_balance_wallet"),
        "wal-tabungan" to ImportedWalletSpec("wal-tabungan", "Tabungan", WalletType.SAVINGS, "#137A56", "savings"),
        "wal-1798008080788-jfxr" to ImportedWalletSpec("wal-1798008080788-jfxr", "Bank Utama", WalletType.BANK, "#26658C", "account_balance"),
        "wal-1798024474817-qh86" to ImportedWalletSpec("wal-1798024474817-qh86", "Tabungan Khusus", WalletType.SAVINGS, "#2D6B73", "savings"),
        "wal-1798026858496-n18k" to ImportedWalletSpec("wal-1798026858496-n18k", "Kas Pegangan", WalletType.CASH, "#8C583A", "payments")
    )

    private val knownCategories = mapOf(
        "cat-hunian" to ImportedCategorySpec("cat-hunian", "Hunian", CategoryType.EXPENSE, "home", "#6B4E9B"),
        "cat-makan" to ImportedCategorySpec("cat-makan", "Makanan & Minuman", CategoryType.EXPENSE, "restaurant", "#C14338"),
        "cat-ngopi" to ImportedCategorySpec("cat-ngopi", "Ngopi & Jajan", CategoryType.EXPENSE, "coffee", "#8C583A"),
        "cat-transport" to ImportedCategorySpec("cat-transport", "Transportasi", CategoryType.EXPENSE, "directions_car", "#26658C"),
        "cat-tagihan" to ImportedCategorySpec("cat-tagihan", "Tagihan & Cicilan", CategoryType.EXPENSE, "receipt_long", "#A63A69"),
        "cat-1798093927614-fyt7" to ImportedCategorySpec("cat-1798093927614-fyt7", "Kebutuhan & Motor", CategoryType.EXPENSE, "shopping_bag", "#2D6B73"),
        "cat-lain-keluar" to ImportedCategorySpec("cat-lain-keluar", "Pengeluaran Lain", CategoryType.EXPENSE, "more_horiz", "#B97A14"),
        "cat-lain-masuk" to ImportedCategorySpec("cat-lain-masuk", "Pemasukan Lain", CategoryType.INCOME, "payments", "#137A56")
    )

    fun toCsvExportUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.contains("output=csv") || trimmed.contains("format=csv") || trimmed.contains("tqx=out:csv")) {
            return trimmed
        }
        val match = SHEETS_ID_REGEX.find(trimmed) ?: return trimmed
        val spreadsheetId = match.groupValues[1]
        val gid = GID_REGEX.find(trimmed)?.groupValues?.get(1)
        return if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv"
        }
    }

    suspend fun loadBundledCsv(context: Context): String = withContext(Dispatchers.IO) {
        context.resources.openRawResource(R.raw.kasku_database_keuangan).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }
    }

    suspend fun readUriCsv(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: throw IllegalStateException("File spreadsheet tidak dapat dibaca.")
    }

    suspend fun fetchUrlCsv(rawUrl: String): String = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        require(trimmed.startsWith("https://")) {
            "Masukkan link HTTPS Google Sheets atau URL CSV yang valid."
        }
        var currentUrl = toCsvExportUrl(trimmed)
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/csv,text/plain;q=0.9,*/*;q=0.8")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect URL tidak valid.")
                    currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException(
                        "Gagal mengunduh spreadsheet (HTTP $code). Pastikan akses link diatur ke 'Siapa saja yang memiliki link dapat melihat'."
                    )
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val trimmedBody = body.trimStart()
                if (trimmedBody.startsWith("<!DOCTYPE html", ignoreCase = true) ||
                    trimmedBody.startsWith("<html", ignoreCase = true)
                ) {
                    throw IllegalStateException(
                        "Link mengarah ke halaman web/login, bukan CSV. Gunakan link Google Sheets (akses: 'Siapa saja dengan link dapat melihat') atau link CSV langsung."
                    )
                }
                if (trimmedBody.startsWith("{") || trimmedBody.startsWith("[")) {
                    throw IllegalStateException(
                        "Link mengembalikan format JSON, bukan CSV. Pastikan URL Apps Script atau spreadsheet mengekspor format CSV KasKu."
                    )
                }
                return@withContext body
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Terlalu banyak pengalihan URL saat membaca spreadsheet.")
    }

    fun parseCsv(rawCsv: String): ParsedSpreadsheet {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        val rows = parseCsvRecords(cleaned).filter { row -> row.any { it.isNotBlank() } }
        require(rows.size >= 2) { "Spreadsheet kosong atau belum memiliki baris transaksi." }

        val headers = rows.first().map { it.trim().lowercase(Locale.US) }
        fun colIndex(vararg names: String): Int =
            headers.indexOfFirst { h -> names.any { it == h } }

        val idxId = colIndex("id")
        val idxType = colIndex("tipe", "type")
        val idxAmount = colIndex("nominal", "amount")
        val idxCat = colIndex("id kategori", "kategori", "categoryid", "category")
        val idxWallet = colIndex("id dompet", "dompet", "walletid", "wallet")
        val idxToWallet = colIndex("id dompet tujuan", "dompet tujuan", "towalletid", "to_wallet_id")
        val idxDate = colIndex("tanggal", "date")
        val idxTime = colIndex("waktu", "time")
        val idxNote = colIndex("catatan", "note", "keterangan")
        val idxCreated = colIndex("dibuat pada", "createdat", "created_at")
        val idxRecorder = colIndex("dicatat oleh", "recordedby", "oleh", "user")

        require(idxType >= 0 && idxAmount >= 0 && idxWallet >= 0 && idxDate >= 0) {
            "Format kolom CSV tidak sesuai KasKu (butuh kolom: Tipe, Nominal, ID Dompet, Tanggal)."
        }

        val walletsMap = LinkedHashMap<String, ImportedWalletSpec>()
        val categoriesMap = LinkedHashMap<String, ImportedCategorySpec>()
        val transactions = mutableListOf<ImportedTransactionRow>()
        var skipped = 0

        val fallbackColors = listOf("#0F5C4A", "#26658C", "#B97A14", "#C14338", "#6B4E9B", "#2D6B73", "#8C583A", "#A63A69")

        rows.drop(1).forEachIndexed { rowIdx, cols ->
            fun cell(index: Int): String = if (index in cols.indices) cols[index].trim() else ""

            val rawType = cell(idxType).uppercase(Locale.US)
            val txType = when (rawType) {
                "INCOME", "PEMASUKAN", "MASUK" -> TransactionType.INCOME
                "EXPENSE", "PENGELUARAN", "KELUAR" -> TransactionType.EXPENSE
                "TRANSFER", "PINDAH" -> TransactionType.TRANSFER
                else -> {
                    skipped++
                    return@forEachIndexed
                }
            }

            val amount = cell(idxAmount).replace(Regex("[^0-9]"), "").toLongOrNull() ?: 0L
            if (amount <= 0L) {
                skipped++
                return@forEachIndexed
            }

            val rawWalletId = sanitizeId(cell(idxWallet), "wal-impor-${rowIdx + 1}")
            val walletSpec = walletsMap.getOrPut(rawWalletId) {
                knownWallets[rawWalletId] ?: ImportedWalletSpec(
                    id = rawWalletId,
                    name = prettyNameFromId(rawWalletId, "Dompet"),
                    type = inferWalletType(rawWalletId),
                    colorHex = fallbackColors[walletsMap.size % fallbackColors.size],
                    iconKey = inferWalletType(rawWalletId).defaultIcon
                )
            }

            val rawToWallet = cell(idxToWallet)
            val toWalletId = if (txType == TransactionType.TRANSFER && rawToWallet.isNotBlank()) {
                val safeToId = sanitizeId(rawToWallet, "wal-tujuan-${rowIdx + 1}")
                if (safeToId != walletSpec.id) {
                    walletsMap.getOrPut(safeToId) {
                        knownWallets[safeToId] ?: ImportedWalletSpec(
                            id = safeToId,
                            name = prettyNameFromId(safeToId, "Dompet Tujuan"),
                            type = inferWalletType(safeToId),
                            colorHex = fallbackColors[walletsMap.size % fallbackColors.size],
                            iconKey = inferWalletType(safeToId).defaultIcon
                        )
                    }
                    safeToId
                } else null
            } else null

            if (txType == TransactionType.TRANSFER && toWalletId == null) {
                skipped++
                return@forEachIndexed
            }

            val rawCat = cell(idxCat)
            val categoryId: String? = if (txType == TransactionType.TRANSFER || rawCat.equals("transfer", true) || rawCat.isBlank()) {
                null
            } else {
                val safeCatId = sanitizeId(rawCat, "cat-impor-${rowIdx + 1}")
                categoriesMap.getOrPut(safeCatId) {
                    knownCategories[safeCatId] ?: ImportedCategorySpec(
                        id = safeCatId,
                        name = prettyNameFromId(safeCatId, "Kategori"),
                        type = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE,
                        iconKey = if (txType == TransactionType.INCOME) "payments" else "category",
                        colorHex = fallbackColors[categoriesMap.size % fallbackColors.size]
                    )
                }
                safeCatId
            }

            val dateMillis = parseDateMillis(
                dateStr = cell(idxDate),
                timeStr = cell(idxTime),
                fallbackMillis = cell(idxCreated).toLongOrNull()
            )
            val yearMonth = millisToYearMonth(dateMillis)
            val txId = sanitizeId(cell(idxId), "tx-impor-${dateMillis}-${rowIdx + 1}")
            val note = cell(idxNote).take(200)
            val recorder = cell(idxRecorder).take(150).takeIf { it.isNotBlank() }

            transactions.add(
                ImportedTransactionRow(
                    id = txId,
                    type = txType,
                    amount = amount,
                    categoryId = categoryId,
                    walletId = walletSpec.id,
                    toWalletId = toWalletId,
                    transactionDateMillis = dateMillis,
                    yearMonth = yearMonth,
                    note = note,
                    recordedBy = recorder
                )
            )
        }

        require(transactions.isNotEmpty()) {
            "Tidak ada baris transaksi valid yang ditemukan pada spreadsheet."
        }

        return ParsedSpreadsheet(
            wallets = walletsMap.values.toList(),
            categories = categoriesMap.values.toList(),
            transactions = transactions,
            skippedRows = skipped
        )
    }

    private fun parseDateMillis(dateStr: String, timeStr: String, fallbackMillis: Long?): Long {
        val combined = if (timeStr.matches(Regex("^\\d{1,2}:\\d{2}$"))) "$dateStr $timeStr" else dateStr
        val patterns = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd", "dd/MM/yyyy HH:mm", "dd/MM/yyyy")
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = fmt.parse(combined) ?: if (pattern == "yyyy-MM-dd") fmt.parse(dateStr) else null
                if (parsed != null && parsed.time in 1..4_102_444_800_000L) {
                    return parsed.time
                }
            } catch (_: Exception) {
                // try next pattern
            }
        }
        if (fallbackMillis != null && fallbackMillis in 1..4_102_444_800_000L) {
            return fallbackMillis
        }
        return System.currentTimeMillis()
    }

    private fun sanitizeId(raw: String, fallback: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "-").trim('-').take(100)
        return if (cleaned.isNotBlank() && ID_REGEX.matches(cleaned)) cleaned else fallback
    }

    private fun inferWalletType(id: String): WalletType {
        val lower = id.lowercase(Locale.US)
        return when {
            lower.contains("tunai") || lower.contains("cash") -> WalletType.CASH
            lower.contains("ewallet") || lower.contains("gopay") || lower.contains("ovo") || lower.contains("dana") -> WalletType.EWALLET
            lower.contains("tabungan") || lower.contains("saving") -> WalletType.SAVINGS
            lower.contains("usaha") || lower.contains("toko") -> WalletType.BUSINESS
            else -> WalletType.BANK
        }
    }

    private fun prettyNameFromId(id: String, fallbackPrefix: String): String {
        val stripped = id.removePrefix("wal-").removePrefix("cat-")
        if (stripped.any { it.isDigit() } && stripped.count { it.isDigit() } > 6) {
            return "$fallbackPrefix (${stripped.takeLast(4).uppercase(Locale.US)})"
        }
        return stripped
            .split("-", "_")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            }
            .ifBlank { fallbackPrefix }
            .take(50)
    }

    private fun parseCsvRecords(content: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < content.length && content[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < content.length && content[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.setLength(0)
                    result.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            result.add(currentRow.toList())
        }
        return result
    }
}
