package com.example.data

import com.example.model.Budget
import com.example.model.Category
import com.example.model.CategoryType
import com.example.model.DefaultSeeds
import com.example.model.ThemeMode
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.model.Wallet
import com.example.model.WalletType
import com.example.util.millisToYearMonth
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val MAX_AMOUNT = 100_000_000_000L
private const val MAX_DATE_MILLIS = 4_102_444_800_000L
private val COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
private val YEAR_MONTH_REGEX = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")

class KasKuRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Sesi pengguna berubah. Silakan coba lagi.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun walletsCol(uid: String) = userDoc(uid).collection("wallets")
    private fun categoriesCol(uid: String) = userDoc(uid).collection("categories")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")
    private fun budgetsCol(uid: String) = userDoc(uid).collection("budgets")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    fun observeProfile(userId: String): Flow<UserProfile?> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(userId, OperationType.GET, "users/$userId")

    fun observeWallets(userId: String): Flow<List<Wallet>> =
        walletsCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<Wallet> { it.archived }.thenBy { it.name.lowercase() })
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/wallets")

    fun observeCategories(userId: String): Flow<List<Category>> =
        categoriesCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<Category> { it.type }.thenBy { it.name.lowercase() })
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/categories")

    fun observeTransactions(userId: String): Flow<List<Transaction>> =
        transactionsCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Transaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.transactionDateMillis }
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/transactions")

    fun observeBudgets(userId: String): Flow<List<Budget>> =
        budgetsCol(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Budget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.categoryName.lowercase() }
            }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/budgets")

    suspend fun ensureAccountInitialized(userId: String): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = userDoc(uid)
            val snapshot = userRef.get().await()

            val currentUser = auth.currentUser
            val displayName = (currentUser?.displayName ?: "").take(100)
            val email = (currentUser?.email ?: "").take(150)

            val shouldSeed = if (!snapshot.exists()) {
                userRef.set(
                    mapOf(
                        "displayName" to displayName,
                        "email" to email,
                        "currency" to "IDR",
                        "themeMode" to ThemeMode.SYSTEM.name,
                        "balanceHidden" to false,
                        "seededDefaults" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            } else {
                val seeded = snapshot.getBoolean("seededDefaults") == true
                !seeded
            }

            if (shouldSeed) {
                val existingWallets = walletsCol(uid).limit(1).get().await()
                val existingCats = categoriesCol(uid).limit(1).get().await()
                val batch = db.batch()

                if (existingWallets.isEmpty) {
                    DefaultSeeds.starterWallets.forEachIndexed { idx, (name, type, colorHex) ->
                        val wRef = walletsCol(uid).document("starter_wallet_$idx")
                        batch.set(
                            wRef,
                            mapOf(
                                "name" to name,
                                "type" to type.name,
                                "initialBalance" to 0L,
                                "colorHex" to colorHex,
                                "iconKey" to type.defaultIcon,
                                "archived" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                if (existingCats.isEmpty) {
                    DefaultSeeds.starterCategories.forEachIndexed { idx, seed ->
                        val cRef = categoriesCol(uid).document("starter_cat_$idx")
                        batch.set(
                            cRef,
                            mapOf(
                                "name" to seed.name,
                                "type" to seed.type.name,
                                "iconKey" to seed.iconKey,
                                "colorHex" to seed.colorHex,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                batch.update(
                    userRef,
                    mapOf(
                        "seededDefaults" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        userId: String,
        themeMode: ThemeMode? = null,
        balanceHidden: Boolean? = null,
        spreadsheetUrl: String? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (themeMode != null) updates["themeMode"] = themeMode.name
            if (balanceHidden != null) updates["balanceHidden"] = balanceHidden
            if (spreadsheetUrl != null) updates["spreadsheetUrl"] = spreadsheetUrl.trim().take(500)
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- WALLETS ---
    suspend fun saveWallet(
        userId: String,
        existingId: String?,
        name: String,
        type: WalletType,
        initialBalance: Long,
        colorHex: String,
        iconKey: String,
        archived: Boolean = false
    ): Result<Unit> {
        val trimmedName = name.trim()
        val path = "users/$userId/wallets/${existingId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            require(trimmedName.length in 1..60) { "Nama dompet harus 1–60 karakter." }
            require(initialBalance in 0..MAX_AMOUNT) { "Saldo awal tidak valid." }
            require(COLOR_REGEX.matches(colorHex)) { "Format warna tidak valid." }
            require(iconKey.length in 1..40) { "Ikon tidak valid." }

            if (existingId.isNullOrBlank()) {
                val docRef = walletsCol(uid).document()
                docRef.set(
                    mapOf(
                        "name" to trimmedName,
                        "type" to type.name,
                        "initialBalance" to initialBalance,
                        "colorHex" to colorHex,
                        "iconKey" to iconKey,
                        "archived" to archived,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                require(ID_REGEX.matches(existingId)) { "ID dompet tidak valid." }
                walletsCol(uid).document(existingId).update(
                    mapOf(
                        "name" to trimmedName,
                        "type" to type.name,
                        "initialBalance" to initialBalance,
                        "colorHex" to colorHex,
                        "iconKey" to iconKey,
                        "archived" to archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWallet(userId: String, walletId: String): Result<Unit> {
        val path = "users/$userId/wallets/$walletId"
        return try {
            val uid = requireUserId(userId)
            require(walletId.isNotBlank() && ID_REGEX.matches(walletId)) { "ID dompet tidak valid." }
            walletsCol(uid).document(walletId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CATEGORIES ---
    suspend fun saveCategory(
        userId: String,
        existingId: String?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String
    ): Result<Unit> {
        val trimmedName = name.trim()
        val path = "users/$userId/categories/${existingId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            require(trimmedName.length in 1..50) { "Nama kategori harus 1–50 karakter." }
            require(COLOR_REGEX.matches(colorHex)) { "Format warna tidak valid." }
            require(iconKey.length in 1..40) { "Ikon tidak valid." }

            if (existingId.isNullOrBlank()) {
                categoriesCol(uid).document().set(
                    mapOf(
                        "name" to trimmedName,
                        "type" to type.name,
                        "iconKey" to iconKey,
                        "colorHex" to colorHex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                require(ID_REGEX.matches(existingId)) { "ID kategori tidak valid." }
                categoriesCol(uid).document(existingId).update(
                    mapOf(
                        "name" to trimmedName,
                        "type" to type.name,
                        "iconKey" to iconKey,
                        "colorHex" to colorHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(userId: String, categoryId: String): Result<Unit> {
        val path = "users/$userId/categories/$categoryId"
        return try {
            val uid = requireUserId(userId)
            require(categoryId.isNotBlank() && ID_REGEX.matches(categoryId)) { "ID kategori tidak valid." }
            categoriesCol(uid).document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TRANSACTIONS ---
    suspend fun saveTransaction(
        userId: String,
        existingId: String?,
        type: TransactionType,
        amount: Long,
        walletId: String,
        walletName: String,
        toWalletId: String?,
        toWalletName: String?,
        categoryId: String?,
        categoryName: String,
        note: String,
        transactionDateMillis: Long
    ): Result<Unit> {
        val path = "users/$userId/transactions/${existingId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            require(amount in 1..MAX_AMOUNT) { "Nominal transaksi harus lebih dari Rp 0." }
            require(ID_REGEX.matches(walletId)) { "Pilih dompet sumber." }
            require(transactionDateMillis in 1..MAX_DATE_MILLIS) { "Tanggal transaksi tidak valid." }
            val trimmedNote = note.trim().take(200)
            val yearMonth = millisToYearMonth(transactionDateMillis)
            require(YEAR_MONTH_REGEX.matches(yearMonth)) { "Bulan transaksi tidak valid." }

            if (type == TransactionType.TRANSFER) {
                require(!toWalletId.isNullOrBlank() && ID_REGEX.matches(toWalletId)) {
                    "Pilih dompet tujuan transfer."
                }
                require(toWalletId != walletId) {
                    "Dompet tujuan harus berbeda dari dompet sumber."
                }
            }

            val safeWalletName = walletName.trim().take(60)
            val safeCategoryName = if (type == TransactionType.TRANSFER) "Transfer" else categoryName.trim().take(60)
            val safeToWalletName = if (type == TransactionType.TRANSFER) toWalletName?.trim()?.take(60) else null
            val safeToWalletId = if (type == TransactionType.TRANSFER) toWalletId else null
            val safeCategoryId = if (type == TransactionType.TRANSFER) null else categoryId?.takeIf { ID_REGEX.matches(it) }

            val basePayload = mutableMapOf<String, Any?>(
                "type" to type.name,
                "amount" to amount,
                "walletId" to walletId,
                "walletName" to safeWalletName,
                "categoryName" to safeCategoryName,
                "note" to trimmedNote,
                "transactionDateMillis" to transactionDateMillis,
                "yearMonth" to yearMonth,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existingId.isNullOrBlank()) {
                basePayload["createdAt"] = FieldValue.serverTimestamp()
                val recorderEmail = auth.currentUser?.email?.trim()?.take(150)
                if (!recorderEmail.isNullOrBlank()) basePayload["recordedBy"] = recorderEmail
                if (safeToWalletId != null) basePayload["toWalletId"] = safeToWalletId
                if (safeToWalletName != null) basePayload["toWalletName"] = safeToWalletName
                if (safeCategoryId != null) basePayload["categoryId"] = safeCategoryId
                @Suppress("UNCHECKED_CAST")
                val filtered = basePayload.filterValues { it != null } as Map<String, Any>
                transactionsCol(uid).document().set(filtered).await()
            } else {
                require(ID_REGEX.matches(existingId)) { "ID transaksi tidak valid." }
                basePayload["toWalletId"] = safeToWalletId ?: FieldValue.delete()
                basePayload["toWalletName"] = safeToWalletName ?: FieldValue.delete()
                basePayload["categoryId"] = safeCategoryId ?: FieldValue.delete()
                @Suppress("UNCHECKED_CAST")
                val updateMap = basePayload.filterValues { it != null } as Map<String, Any>
                transactionsCol(uid).document(existingId).update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun importSpreadsheetData(
        userId: String,
        parsed: ParsedSpreadsheet,
        spreadsheetUrl: String? = null
    ): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)

            // Fetch existing IDs so we preserve customized wallet/category names and immutable createdAt on re-sync
            val existingWallets = walletsCol(uid).get().await().documents.associate { it.id to (it.getString("name") ?: "") }
            val existingCategories = categoriesCol(uid).get().await().documents.associate { it.id to (it.getString("name") ?: "") }
            val existingTxIds = transactionsCol(uid).get().await().documents.map { it.id }.toSet()

            val walletNames = mutableMapOf<String, String>()
            val categoryNames = mutableMapOf<String, String>()
            walletNames.putAll(existingWallets)
            categoryNames.putAll(existingCategories)

            data class BatchOp(val apply: (com.google.firebase.firestore.WriteBatch) -> Unit)
            val ops = mutableListOf<BatchOp>()

            parsed.wallets.forEach { w ->
                if (w.id !in existingWallets) {
                    walletNames[w.id] = w.name
                    val ref = walletsCol(uid).document(w.id)
                    ops.add(BatchOp { batch ->
                        batch.set(
                            ref,
                            mapOf(
                                "name" to w.name.take(60),
                                "type" to w.type.name,
                                "initialBalance" to 0L,
                                "colorHex" to w.colorHex,
                                "iconKey" to w.iconKey.take(40),
                                "archived" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    })
                }
            }

            parsed.categories.forEach { c ->
                if (c.id !in existingCategories) {
                    categoryNames[c.id] = c.name
                    val ref = categoriesCol(uid).document(c.id)
                    ops.add(BatchOp { batch ->
                        batch.set(
                            ref,
                            mapOf(
                                "name" to c.name.take(50),
                                "type" to c.type.name,
                                "iconKey" to c.iconKey.take(40),
                                "colorHex" to c.colorHex,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    })
                }
            }

            parsed.transactions.forEach { tx ->
                val wName = (walletNames[tx.walletId] ?: tx.walletId).take(60)
                val toWName = tx.toWalletId?.let { (walletNames[it] ?: it).take(60) }
                val catName = if (tx.type == TransactionType.TRANSFER) {
                    "Transfer"
                } else {
                    (tx.categoryId?.let { categoryNames[it] } ?: tx.type.label).take(60)
                }
                val ref = transactionsCol(uid).document(tx.id)
                val isUpdate = tx.id in existingTxIds

                ops.add(BatchOp { batch ->
                    val payload = mutableMapOf<String, Any?>(
                        "type" to tx.type.name,
                        "amount" to tx.amount.coerceAtLeast(1L),
                        "walletId" to tx.walletId,
                        "walletName" to wName,
                        "categoryName" to catName,
                        "note" to tx.note.take(200),
                        "transactionDateMillis" to tx.transactionDateMillis,
                        "yearMonth" to tx.yearMonth,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isUpdate) {
                        payload["toWalletId"] = tx.toWalletId ?: FieldValue.delete()
                        payload["toWalletName"] = toWName ?: FieldValue.delete()
                        payload["categoryId"] = tx.categoryId ?: FieldValue.delete()
                        payload["recordedBy"] = tx.recordedBy ?: FieldValue.delete()
                        @Suppress("UNCHECKED_CAST")
                        batch.update(ref, payload.filterValues { it != null } as Map<String, Any>)
                    } else {
                        payload["createdAt"] = FieldValue.serverTimestamp()
                        if (tx.toWalletId != null) payload["toWalletId"] = tx.toWalletId
                        if (toWName != null) payload["toWalletName"] = toWName
                        if (tx.categoryId != null) payload["categoryId"] = tx.categoryId
                        if (tx.recordedBy != null) payload["recordedBy"] = tx.recordedBy
                        @Suppress("UNCHECKED_CAST")
                        batch.set(ref, payload.filterValues { it != null } as Map<String, Any>)
                    }
                })
            }

            if (!spreadsheetUrl.isNullOrBlank()) {
                val userRef = userDoc(uid)
                ops.add(BatchOp { batch ->
                    batch.update(
                        userRef,
                        mapOf(
                            "spreadsheetUrl" to spreadsheetUrl.trim().take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                })
            }

            ops.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { it.apply(batch) }
                batch.commit().await()
            }

            Result.success(parsed.transactions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank() && ID_REGEX.matches(transactionId)) { "ID transaksi tidak valid." }
            transactionsCol(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BUDGETS ---
    suspend fun saveBudget(
        userId: String,
        existingId: String?,
        categoryId: String,
        categoryName: String,
        yearMonth: String,
        limitAmount: Long
    ): Result<Unit> {
        val trimmedCatName = categoryName.trim().take(60)
        val path = "users/$userId/budgets/${existingId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            require(ID_REGEX.matches(categoryId)) { "Pilih kategori pengeluaran." }
            require(trimmedCatName.isNotEmpty()) { "Nama kategori wajib diisi." }
            require(YEAR_MONTH_REGEX.matches(yearMonth)) { "Bulan anggaran tidak valid." }
            require(limitAmount in 1..MAX_AMOUNT) { "Batas anggaran harus lebih dari Rp 0." }

            if (existingId.isNullOrBlank()) {
                val deterministicId = "b_${categoryId.take(40)}_${yearMonth.replace("-", "_")}"
                val docRef = budgetsCol(uid).document(deterministicId)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "categoryName" to trimmedCatName,
                            "limitAmount" to limitAmount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "categoryId" to categoryId,
                            "categoryName" to trimmedCatName,
                            "yearMonth" to yearMonth,
                            "limitAmount" to limitAmount,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                require(ID_REGEX.matches(existingId)) { "ID anggaran tidak valid." }
                budgetsCol(uid).document(existingId).update(
                    mapOf(
                        "categoryId" to categoryId,
                        "categoryName" to trimmedCatName,
                        "yearMonth" to yearMonth,
                        "limitAmount" to limitAmount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        val path = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            require(budgetId.isNotBlank() && ID_REGEX.matches(budgetId)) { "ID anggaran tidak valid." }
            budgetsCol(uid).document(budgetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
