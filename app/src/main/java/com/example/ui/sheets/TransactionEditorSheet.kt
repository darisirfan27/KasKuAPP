package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Category
import com.example.model.CategoryType
import com.example.model.Transaction
import com.example.model.TransactionType
import com.example.model.Wallet
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.MoneyHeadlineStyle
import com.example.util.formatNumberInput
import com.example.util.formatShortDate
import com.example.util.iconForKey
import com.example.util.parseHexColor
import com.example.util.parseRupiahDigits

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    editing: Transaction?,
    initialType: TransactionType,
    wallets: List<Wallet>,
    categories: List<Category>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        type: TransactionType,
        amount: Long,
        wallet: Wallet,
        toWallet: Wallet?,
        category: Category?,
        note: String,
        dateMillis: Long
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val kasKu = LocalKasKuColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeWallets = remember(wallets) { wallets.filterNot { it.archived }.ifEmpty { wallets } }

    var type by remember(editing, initialType) {
        mutableStateOf(editing?.transactionType ?: initialType)
    }
    var amountDigits by remember(editing) {
        mutableStateOf(editing?.amount?.takeIf { it > 0 }?.toString() ?: "")
    }
    var selectedWalletId by remember(editing, activeWallets) {
        mutableStateOf(editing?.walletId ?: activeWallets.firstOrNull()?.id.orEmpty())
    }
    var selectedToWalletId by remember(editing, activeWallets) {
        mutableStateOf(
            editing?.toWalletId
                ?: activeWallets.firstOrNull { it.id != selectedWalletId }?.id.orEmpty()
        )
    }
    var selectedCategoryId by remember(editing, categories, type) {
        val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        mutableStateOf(
            editing?.categoryId
                ?: categories.firstOrNull { it.categoryType == catType }?.id.orEmpty()
        )
    }
    var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }
    var dateMillis by remember(editing) {
        mutableLongStateOf(editing?.transactionDateMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val matchingCategories = remember(categories, type) {
        val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.categoryType == catType }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (editing == null) "Catat Transaksi" else "Ubah Transaksi",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (editing != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_transaction_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus transaksi",
                            tint = kasKu.expense
                        )
                    }
                }
            }

            // Type Selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, t ->
                    SegmentedButton(
                        selected = type == t,
                        onClick = {
                            type = t
                            validationError = null
                            if (t != TransactionType.TRANSFER) {
                                val targetCatType = if (t == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                                if (categories.none { it.id == selectedCategoryId && it.categoryType == targetCatType }) {
                                    selectedCategoryId = categories.firstOrNull { it.categoryType == targetCatType }?.id.orEmpty()
                                }
                            } else if (selectedToWalletId.isBlank() || selectedToWalletId == selectedWalletId) {
                                selectedToWalletId = activeWallets.firstOrNull { it.id != selectedWalletId }?.id.orEmpty()
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        modifier = Modifier.testTag("tx_type_${t.name.lowercase()}")
                    ) {
                        Text(t.label, maxLines = 1)
                    }
                }
            }

            // Amount Input
            OutlinedTextField(
                value = formatNumberInput(amountDigits),
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(12)
                    amountDigits = digits
                    validationError = null
                },
                label = { Text("Nominal (Rupiah)") },
                prefix = { Text("Rp ", style = MoneyHeadlineStyle, color = MaterialTheme.colorScheme.primary) },
                textStyle = MoneyHeadlineStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            // Quick Amount Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25_000L to "+25rb", 50_000L to "+50rb", 100_000L to "+100rb", 500_000L to "+500rb").forEach { (addVal, label) ->
                    AssistChip(
                        onClick = {
                            val current = parseRupiahDigits(amountDigits)
                            amountDigits = (current + addVal).coerceAtMost(99_999_999_999L).toString()
                            validationError = null
                        },
                        label = { Text(label) }
                    )
                }
            }

            // Source Wallet
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (type == TransactionType.TRANSFER) "Dari Dompet" else "Dompet / Rekening",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeWallets.forEach { wallet ->
                        FilterChip(
                            selected = selectedWalletId == wallet.id,
                            onClick = {
                                selectedWalletId = wallet.id
                                if (type == TransactionType.TRANSFER && selectedToWalletId == wallet.id) {
                                    selectedToWalletId = activeWallets.firstOrNull { it.id != wallet.id }?.id.orEmpty()
                                }
                                validationError = null
                            },
                            label = { Text(wallet.name) }
                        )
                    }
                }
            }

            // Destination Wallet for Transfer OR Category Picker for Income/Expense
            if (type == TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ke Dompet Tujuan",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val targetWallets = activeWallets.filter { it.id != selectedWalletId }
                    if (targetWallets.isEmpty()) {
                        Text(
                            text = "Tambahkan minimal 2 dompet untuk melakukan transfer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = kasKu.expense
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            targetWallets.forEach { wallet ->
                                FilterChip(
                                    selected = selectedToWalletId == wallet.id,
                                    onClick = {
                                        selectedToWalletId = wallet.id
                                        validationError = null
                                    },
                                    label = { Text(wallet.name) }
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kategori",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        matchingCategories.forEach { cat ->
                            val isSelected = selectedCategoryId == cat.id
                            val catColor = parseHexColor(cat.colorHex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) catColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = if (isSelected) BorderStroke(1.5.dp, catColor) else null,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedCategoryId = cat.id
                                        validationError = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = iconForKey(cat.iconKey),
                                        contentDescription = null,
                                        tint = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Date Picker Row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDatePicker = true }
                    .testTag("tx_date_picker_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tanggal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatShortDate(dateMillis),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Note Input
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text("Catatan (opsional)") },
                placeholder = { Text("Contoh: Makan siang bersama tim") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = kasKu.expense
                )
            }

            Button(
                onClick = {
                    val amount = parseRupiahDigits(amountDigits)
                    val wallet = activeWallets.firstOrNull { it.id == selectedWalletId }
                    val toWallet = activeWallets.firstOrNull { it.id == selectedToWalletId }
                    val category = matchingCategories.firstOrNull { it.id == selectedCategoryId }

                    when {
                        amount <= 0L -> validationError = "Masukkan nominal lebih dari Rp 0."
                        wallet == null -> validationError = "Tambahkan atau pilih dompet terlebih dahulu."
                        type == TransactionType.TRANSFER && (toWallet == null || toWallet.id == wallet.id) ->
                            validationError = "Pilih dompet tujuan yang berbeda."
                        else -> onSave(editing?.id, type, amount, wallet, toWallet, category, note, dateMillis)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button")
            ) {
                Text(if (editing == null) "Simpan Transaksi" else "Simpan Perubahan")
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm && editing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Catatan ini akan dihapus permanen dan saldo dompet akan diperbarui otomatis.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editing.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = kasKu.expense)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}
