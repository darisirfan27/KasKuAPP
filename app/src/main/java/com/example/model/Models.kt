package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class WalletType(val label: String, val defaultIcon: String) {
    CASH("Tunai", "payments"),
    BANK("Rekening Bank", "account_balance"),
    EWALLET("E-Wallet", "account_balance_wallet"),
    SAVINGS("Tabungan", "savings"),
    BUSINESS("Kas Usaha", "store");

    companion object {
        fun fromRaw(raw: String): WalletType =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class CategoryType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran");

    companion object {
        fun fromRaw(raw: String): CategoryType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Terang"),
    DARK("Gelap");

    companion object {
        fun fromRaw(raw: String): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    val currency: String = "IDR",
    val themeMode: String = ThemeMode.SYSTEM.name,
    val balanceHidden: Boolean = false,
    val seededDefaults: Boolean = false,
    val spreadsheetUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = WalletType.CASH.name,
    val initialBalance: Long = 0L,
    val colorHex: String = "#0F5C4A",
    val iconKey: String = "payments",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val walletType: WalletType get() = WalletType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = CategoryType.EXPENSE.name,
    val iconKey: String = "category",
    val colorHex: String = "#0F5C4A",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryType: CategoryType get() = CategoryType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class Transaction(
    @DocumentId val id: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Long = 0L,
    val walletId: String = "",
    val toWalletId: String? = null,
    val walletName: String = "",
    val toWalletName: String? = null,
    val categoryId: String? = null,
    val categoryName: String = "",
    val note: String = "",
    val recordedBy: String? = null,
    val transactionDateMillis: Long = 0L,
    val yearMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType get() = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class Budget(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val yearMonth: String = "",
    val limitAmount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WalletWithBalance(
    val wallet: Wallet,
    val balance: Long,
    val monthIncome: Long,
    val monthExpense: Long
)

data class CategoryBreakdown(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val iconKey: String,
    val total: Long,
    val percentage: Float
)

data class MonthlyCashflowPoint(
    val yearMonth: String,
    val shortLabel: String,
    val income: Long,
    val expense: Long
)

data class BudgetProgress(
    val budget: Budget,
    val spent: Long,
    val colorHex: String,
    val iconKey: String
) {
    val ratio: Float
        get() = if (budget.limitAmount > 0L) (spent.toFloat() / budget.limitAmount.toFloat()) else 0f
}

object DefaultSeeds {
    val starterWallets = listOf(
        Triple("Dompet Tunai", WalletType.CASH, "#0F5C4A"),
        Triple("Rekening Bank", WalletType.BANK, "#26658C"),
        Triple("E-Wallet", WalletType.EWALLET, "#B97A14")
    )

    val starterCategories = listOf(
        // Expense categories
        CategorySeed("Makanan & Minuman", CategoryType.EXPENSE, "restaurant", "#C14338"),
        CategorySeed("Transportasi", CategoryType.EXPENSE, "directions_car", "#26658C"),
        CategorySeed("Belanja Harian", CategoryType.EXPENSE, "shopping_bag", "#B97A14"),
        CategorySeed("Tagihan & Utilitas", CategoryType.EXPENSE, "receipt_long", "#6B4E9B"),
        CategorySeed("Kesehatan", CategoryType.EXPENSE, "medical_services", "#2D6B73"),
        CategorySeed("Hiburan", CategoryType.EXPENSE, "movie", "#A63A69"),
        CategorySeed("Pendidikan", CategoryType.EXPENSE, "school", "#4B6043"),
        CategorySeed("Lainnya", CategoryType.EXPENSE, "more_horiz", "#8C583A"),
        // Income categories
        CategorySeed("Gaji", CategoryType.INCOME, "work", "#0F5C4A"),
        CategorySeed("Bonus & Tunjangan", CategoryType.INCOME, "card_giftcard", "#137A56"),
        CategorySeed("Usaha & Freelance", CategoryType.INCOME, "store", "#2D6B73"),
        CategorySeed("Investasi", CategoryType.INCOME, "trending_up", "#B97A14"),
        CategorySeed("Pemasukan Lain", CategoryType.INCOME, "payments", "#26658C")
    )

    data class CategorySeed(
        val name: String,
        val type: CategoryType,
        val iconKey: String,
        val colorHex: String
    )
}
