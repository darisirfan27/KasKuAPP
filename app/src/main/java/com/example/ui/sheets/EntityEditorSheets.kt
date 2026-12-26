package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Budget
import com.example.model.Category
import com.example.model.CategoryType
import com.example.model.Wallet
import com.example.model.WalletType
import com.example.ui.theme.LocalKasKuColors
import com.example.ui.theme.PresetHexColors
import com.example.util.AvailableIconKeys
import com.example.util.formatNumberInput
import com.example.util.formatYearMonthLabel
import com.example.util.iconForKey
import com.example.util.parseHexColor
import com.example.util.parseRupiahDigits

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WalletEditorSheet(
    editing: Wallet?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        type: WalletType,
        initialBalance: Long,
        colorHex: String,
        iconKey: String,
        archived: Boolean
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val kasKu = LocalKasKuColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var type by remember(editing) { mutableStateOf(editing?.walletType ?: WalletType.CASH) }
    var balanceDigits by remember(editing) { mutableStateOf(editing?.initialBalance?.takeIf { it > 0 }?.toString() ?: "") }
    var colorHex by remember(editing) { mutableStateOf(editing?.colorHex ?: PresetHexColors.first()) }
    var iconKey by remember(editing) { mutableStateOf(editing?.iconKey ?: WalletType.CASH.defaultIcon) }
    var archived by remember(editing) { mutableStateOf(editing?.archived == true) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Tambah Dompet" else "Ubah Dompet",
                    style = MaterialTheme.typography.titleLarge
                )
                if (editing != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus dompet", tint = kasKu.expense)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60); error = null },
                label = { Text("Nama Dompet / Rekening") },
                placeholder = { Text("Contoh: Bank BCA, GoPay, Kas Toko") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_name_input")
            )

            OutlinedTextField(
                value = formatNumberInput(balanceDigits),
                onValueChange = { balanceDigits = it.filter { c -> c.isDigit() }.take(12) },
                label = { Text("Saldo Awal (Rupiah)") },
                prefix = { Text("Rp ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_balance_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Jenis Akun", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WalletType.entries.forEach { wt ->
                        FilterChip(
                            selected = type == wt,
                            onClick = {
                                type = wt
                                if (editing == null) iconKey = wt.defaultIcon
                            },
                            label = { Text(wt.label) }
                        )
                    }
                }
            }

            ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })

            if (editing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Arsipkan Dompet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Dompet yang diarsipkan disembunyikan dari total saldo aktif.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = archived, onCheckedChange = { archived = it })
                }
            }

            if (error != null) {
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = kasKu.expense)
            }

            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Nama dompet tidak boleh kosong."
                    } else {
                        onSave(
                            editing?.id,
                            name.trim(),
                            type,
                            parseRupiahDigits(balanceDigits),
                            colorHex,
                            iconKey,
                            archived
                        )
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_wallet_button")
            ) {
                Text(if (editing == null) "Simpan Dompet" else "Perbarui Dompet")
            }
        }
    }

    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus ${editing.name}?") },
            text = { Text("Dompet akan dihapus dari daftar. Riwayat transaksi lama tidak ikut terhapus.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; onDelete(editing.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = kasKu.expense)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorSheet(
    editing: Category?,
    initialType: CategoryType,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val kasKu = LocalKasKuColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var type by remember(editing, initialType) { mutableStateOf(editing?.categoryType ?: initialType) }
    var iconKey by remember(editing) { mutableStateOf(editing?.iconKey ?: "category") }
    var colorHex by remember(editing) { mutableStateOf(editing?.colorHex ?: PresetHexColors.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Tambah Kategori" else "Ubah Kategori",
                    style = MaterialTheme.typography.titleLarge
                )
                if (editing != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus kategori", tint = kasKu.expense)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CategoryType.entries.forEachIndexed { idx, ct ->
                    SegmentedButton(
                        selected = type == ct,
                        onClick = { type = ct },
                        shape = SegmentedButtonDefaults.itemShape(idx, CategoryType.entries.size)
                    ) {
                        Text(ct.label)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(50); error = null },
                label = { Text("Nama Kategori") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Ikon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailableIconKeys.forEach { (key, label) ->
                        val selected = iconKey == key
                        val tint = parseHexColor(colorHex)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) tint else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForKey(key),
                                contentDescription = label,
                                tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })

            if (error != null) {
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = kasKu.expense)
            }

            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Nama kategori tidak boleh kosong."
                    } else {
                        onSave(editing?.id, name.trim(), type, iconKey, colorHex)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_category_button")
            ) {
                Text(if (editing == null) "Simpan Kategori" else "Perbarui Kategori")
            }
        }
    }

    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus ${editing.name}?") },
            text = { Text("Kategori akan dihapus dari daftar pilihan.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; onDelete(editing.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = kasKu.expense)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorSheet(
    editing: Budget?,
    yearMonth: String,
    expenseCategories: List<Category>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (existingId: String?, category: Category, yearMonth: String, limitAmount: Long) -> Unit,
    onDelete: (String) -> Unit
) {
    val kasKu = LocalKasKuColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCatId by remember(editing, expenseCategories) {
        mutableStateOf(editing?.categoryId ?: expenseCategories.firstOrNull()?.id.orEmpty())
    }
    var limitDigits by remember(editing) {
        mutableStateOf(editing?.limitAmount?.takeIf { it > 0 }?.toString() ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (editing == null) "Atur Anggaran" else "Ubah Anggaran",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = formatYearMonthLabel(yearMonth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editing != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus anggaran", tint = kasKu.expense)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Kategori Pengeluaran", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id; error = null },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formatNumberInput(limitDigits),
                onValueChange = { limitDigits = it.filter { c -> c.isDigit() }.take(12); error = null },
                label = { Text("Batas Anggaran Bulanan") },
                prefix = { Text("Rp ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )

            if (error != null) {
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = kasKu.expense)
            }

            Button(
                onClick = {
                    val cat = expenseCategories.firstOrNull { it.id == selectedCatId }
                    val limit = parseRupiahDigits(limitDigits)
                    when {
                        cat == null -> error = "Pilih kategori pengeluaran."
                        limit <= 0L -> error = "Masukkan batas anggaran lebih dari Rp 0."
                        else -> onSave(editing?.id, cat, yearMonth, limit)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_budget_button")
            ) {
                Text("Simpan Anggaran")
            }
        }
    }

    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus Anggaran?") },
            text = { Text("Anggaran untuk ${editing.categoryName} pada bulan ini akan dihapus.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; onDelete(editing.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = kasKu.expense)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerRow(
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Warna Aksen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PresetHexColors.forEach { hex ->
                val color = parseHexColor(hex)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 0.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Terpilih",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
