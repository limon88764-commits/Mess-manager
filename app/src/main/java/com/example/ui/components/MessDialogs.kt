package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.FineCategoryEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.MessDateUtils

@Composable
fun AddEditMemberDialog(
    initialMember: MemberEntity? = null,
    defaultMealCharge: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, openingBalance: Double, customMealRate: Double?) -> Unit
) {
    var name by remember { mutableStateOf(initialMember?.name ?: "") }
    var phone by remember { mutableStateOf(initialMember?.phone ?: "") }
    var openingText by remember {
        mutableStateOf(
            if (initialMember != null) MessDateUtils.formatCompactAmount(initialMember.openingBalance) else "0"
        )
    }
    var customMealText by remember {
        mutableStateOf(initialMember?.customMealRate?.let { MessDateUtils.formatCompactAmount(it) } ?: "")
    }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialMember == null) "Add Member" else "Edit Member") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = false },
                    label = { Text("Member Name *") },
                    isError = nameError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Balance (৳)") },
                    supportingText = { Text("Positive credit or negative due carried forward") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_opening_balance_input")
                )
                OutlinedTextField(
                    value = customMealText,
                    onValueChange = { customMealText = it },
                    label = { Text("Custom Meal Rate (৳) — Optional") },
                    placeholder = { Text("Default: ${MessDateUtils.formatTaka(defaultMealCharge)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_custom_rate_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        val opening = openingText.toDoubleOrNull() ?: 0.0
                        val customRate = customMealText.toDoubleOrNull()?.takeIf { it > 0.0 }
                        onSave(name.trim(), phone.trim(), opening, customRate)
                    }
                },
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDepositDialog(
    members: List<MemberEntity>,
    fixedMember: MemberEntity? = null,
    initialDeposit: DepositEntity? = null,
    onDismiss: () -> Unit,
    onSave: (memberId: Long, amount: Double, date: String, note: String) -> Unit
) {
    val activeOrAll = remember(members) { members.filter { it.isActive }.ifEmpty { members } }
    var selectedMember by remember {
        mutableStateOf(
            fixedMember
                ?: initialDeposit?.let { d -> members.find { it.id == d.memberId } }
                ?: activeOrAll.firstOrNull()
        )
    }
    var memberDropdownExpanded by remember { mutableStateOf(false) }
    var amountText by remember {
        mutableStateOf(initialDeposit?.let { MessDateUtils.formatCompactAmount(it.amount) } ?: "")
    }
    var date by remember { mutableStateOf(initialDeposit?.date ?: MessDateUtils.todayIso()) }
    var note by remember { mutableStateOf(initialDeposit?.note ?: "") }
    var amountError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialDeposit == null) "Add Money / Deposit" else "Edit Deposit") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fixedMember == null && initialDeposit == null) {
                    ExposedDropdownMenuBox(
                        expanded = memberDropdownExpanded,
                        onExpandedChange = { memberDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedMember?.name ?: "Select Member",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Member *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("deposit_member_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = memberDropdownExpanded,
                            onDismissRequest = { memberDropdownExpanded = false }
                        ) {
                            activeOrAll.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.name) },
                                    onClick = {
                                        selectedMember = m
                                        memberDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Member: ${selectedMember?.name ?: ""}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = false },
                    label = { Text("Deposit Amount (৳) *") },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("deposit_amount_input")
                )

                DatePickerField(
                    label = "Payment Date",
                    isoDate = date,
                    onDateSelected = { date = it },
                    testTag = "deposit_date_picker"
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Reference (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("deposit_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val mem = selectedMember
                    if (amt == null || amt <= 0.0 || mem == null) {
                        amountError = true
                    } else {
                        onSave(mem.id, amt, date, note.trim())
                    }
                },
                modifier = Modifier.testTag("save_deposit_button")
            ) {
                Text("Save Deposit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplyEditFineDialog(
    members: List<MemberEntity>,
    categories: List<FineCategoryEntity>,
    fixedMemberId: Long? = null,
    initialFine: FineEntity? = null,
    defaultCategoryName: String? = null,
    relatedDutyId: Long? = null,
    relatedDutyTitle: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        memberId: Long,
        categoryId: Long?,
        categoryName: String,
        amount: Double,
        date: String,
        description: String,
        note: String
    ) -> Unit
) {
    val activeOrAll = remember(members) { members.filter { it.isActive }.ifEmpty { members } }
    var selectedMember by remember {
        mutableStateOf(
            fixedMemberId?.let { id -> members.find { it.id == id } }
                ?: initialFine?.let { f -> members.find { it.id == f.memberId } }
                ?: activeOrAll.firstOrNull()
        )
    }
    var memberExpanded by remember { mutableStateOf(false) }

    val initialCategory = remember(categories, initialFine, defaultCategoryName) {
        when {
            initialFine != null -> categories.find { it.id == initialFine.categoryId || it.name == initialFine.categoryName }
            defaultCategoryName != null -> categories.find { it.name.equals(defaultCategoryName, ignoreCase = true) }
            else -> categories.firstOrNull()
        }
    }
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var categoryExpanded by remember { mutableStateOf(false) }

    var amountText by remember {
        mutableStateOf(
            initialFine?.let { MessDateUtils.formatCompactAmount(it.amount) }
                ?: initialCategory?.let { MessDateUtils.formatCompactAmount(it.defaultAmount) }
                ?: "50"
        )
    }
    var date by remember { mutableStateOf(initialFine?.date ?: MessDateUtils.todayIso()) }
    var description by remember {
        mutableStateOf(
            initialFine?.description
                ?: relatedDutyTitle?.let { "Missed $it" }
                ?: initialCategory?.name
                ?: ""
        )
    }
    var note by remember { mutableStateOf(initialFine?.note ?: "") }
    var amountError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialFine == null) "Apply Fine" else "Edit Fine") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fixedMemberId == null && initialFine == null) {
                    ExposedDropdownMenuBox(
                        expanded = memberExpanded,
                        onExpandedChange = { memberExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedMember?.name ?: "Select Member",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Member *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = memberExpanded,
                            onDismissRequest = { memberExpanded = false }
                        ) {
                            activeOrAll.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.name) },
                                    onClick = { selectedMember = m; memberExpanded = false }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Member: ${selectedMember?.name ?: ""}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: initialFine?.categoryName ?: "Select Category",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Fine Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        categories.filter { it.isActive }.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.name} (${MessDateUtils.formatTaka(cat.defaultAmount)})") },
                                onClick = {
                                    selectedCategory = cat
                                    amountText = MessDateUtils.formatCompactAmount(cat.defaultAmount)
                                    if (description.isBlank() || categories.any { it.name == description }) {
                                        description = cat.name
                                    }
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = false },
                    label = { Text("Fine Amount (৳) *") },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("fine_amount_input")
                )

                DatePickerField(
                    label = "Fine Date",
                    isoDate = date,
                    onDateSelected = { date = it }
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Reason / Description") },
                    modifier = Modifier.fillMaxWidth().testTag("fine_description_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Additional Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val mem = selectedMember
                    if (amt == null || amt <= 0.0 || mem == null) {
                        amountError = true
                    } else {
                        onSave(
                            mem.id,
                            selectedCategory?.id,
                            selectedCategory?.name ?: initialFine?.categoryName ?: "Other violations",
                            amt,
                            date,
                            description.ifBlank { selectedCategory?.name ?: "Fine" },
                            note
                        )
                    }
                },
                modifier = Modifier.testTag("save_fine_button")
            ) {
                Text("Confirm Fine")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun MemberAdjustmentDialog(
    memberName: String,
    onDismiss: () -> Unit,
    onSave: (type: String, amount: Double, date: String, description: String, note: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(AdjustmentEntity.TYPE_OTHER_CHARGE) }
    var amountText by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(MessDateUtils.todayIso()) }
    var description by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Charge / Credit • $memberName") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedType == AdjustmentEntity.TYPE_OTHER_CHARGE,
                        onClick = { selectedType = AdjustmentEntity.TYPE_OTHER_CHARGE },
                        label = { Text("Other Charge") }
                    )
                    FilterChip(
                        selected = selectedType == AdjustmentEntity.TYPE_CREDIT,
                        onClick = { selectedType = AdjustmentEntity.TYPE_CREDIT },
                        label = { Text("Credit (+)") }
                    )
                    FilterChip(
                        selected = selectedType == AdjustmentEntity.TYPE_ADJUSTMENT,
                        onClick = { selectedType = AdjustmentEntity.TYPE_ADJUSTMENT },
                        label = { Text("Adjust (+/-)") }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = false },
                    label = {
                        Text(
                            when (selectedType) {
                                AdjustmentEntity.TYPE_CREDIT -> "Credit Amount (৳) *"
                                AdjustmentEntity.TYPE_OTHER_CHARGE -> "Charge Amount (৳) *"
                                else -> "Signed Adjustment (৳, +/-) *"
                            }
                        )
                    },
                    isError = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(label = "Date", isoDate = date, onDateSelected = { date = it })
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description *") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt == 0.0 || (selectedType != AdjustmentEntity.TYPE_ADJUSTMENT && amt < 0.0)) {
                    error = true
                } else {
                    onSave(
                        selectedType,
                        amt,
                        date,
                        description.ifBlank { selectedType.replace('_', ' ') },
                        note
                    )
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReversalReasonDialog(
    title: String,
    summary: String,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(summary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reversal Reason (audit trail)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason.trim()) }) {
                Text("Reverse Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
