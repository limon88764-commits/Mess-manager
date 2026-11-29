package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.entity.ExpenseEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.MessCard
import com.example.ui.components.ReversalReasonDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PurplePrimary
import com.example.ui.viewmodel.MessUiState
import java.io.File

private enum class ExpensePeriodFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month")
}

@Composable
fun ExpensesScreen(
    uiState: MessUiState,
    onAddExpense: (category: String, amount: Double, date: String, description: String, note: String, receiptUri: Uri?) -> Unit,
    onUpdateExpense: (expense: ExpenseEntity, newReceiptUri: Uri?) -> Unit,
    onReverseExpense: (expenseId: Long, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var periodFilter by remember { mutableStateOf(ExpensePeriodFilter.MONTH) }
    var selectedCategory by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var reversingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var previewReceiptPath by remember { mutableStateOf<String?>(null) }

    val today = MessDateUtils.todayIso()
    val weekRange = remember(today) { MessDateUtils.weekRange(today) }
    val monthPrefix = MessDateUtils.currentMonthPrefix()

    val activeExpenses = remember(uiState.expenses) { uiState.expenses.filter { !it.isReversed } }
    val dailyTotal = remember(activeExpenses, today) { activeExpenses.filter { it.date == today }.sumOf { it.amount } }
    val weeklyTotal = remember(activeExpenses, weekRange) {
        activeExpenses.filter { it.date >= weekRange.first && it.date <= weekRange.second }.sumOf { it.amount }
    }
    val monthlyTotal = remember(activeExpenses, monthPrefix) {
        activeExpenses.filter { it.date.startsWith(monthPrefix) }.sumOf { it.amount }
    }

    val filteredExpenses = remember(uiState.expenses, periodFilter, selectedCategory, today, weekRange, monthPrefix) {
        uiState.expenses.filter { e ->
            val matchesPeriod = when (periodFilter) {
                ExpensePeriodFilter.ALL -> true
                ExpensePeriodFilter.TODAY -> e.date == today
                ExpensePeriodFilter.WEEK -> e.date >= weekRange.first && e.date <= weekRange.second
                ExpensePeriodFilter.MONTH -> e.date.startsWith(monthPrefix)
            }
            val matchesCat = selectedCategory == "All" || e.category == selectedCategory
            matchesPeriod && matchesCat
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Daily, Weekly, Monthly Summary Tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricTile(
                            label = "Today",
                            value = MessDateUtils.formatTaka(dailyTotal),
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            accentColor = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            label = "This Week",
                            value = MessDateUtils.formatTaka(weeklyTotal),
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            accentColor = PurplePrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    KpiMetricTile(
                        label = "This Month (${MessDateUtils.formatMonthLabel(monthPrefix)})",
                        value = MessDateUtils.formatTaka(monthlyTotal),
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accentColor = CrimsonError,
                        sublabel = "Deducted from Mess Cash only — member balances unaffected"
                    )
                }
            }

            // Period Chips
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpensePeriodFilter.entries.forEach { p ->
                        FilterChip(
                            selected = periodFilter == p,
                            onClick = { periodFilter = p },
                            label = { Text(p.label) }
                        )
                    }
                }
            }

            // Category Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == "All",
                            onClick = { selectedCategory = "All" },
                            label = { Text("All Categories") }
                        )
                    }
                    items(ExpenseEntity.DEFAULT_CATEGORIES) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filteredExpenses.isEmpty()) {
                item {
                    MessCard {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No expenses found",
                            message = "Record bazar, rice, fish, utility bills, or cleaning supplies from Mess Cash.",
                            actionText = "Add Expense",
                            onAction = { showAddDialog = true }
                        )
                    }
                }
            } else {
                items(filteredExpenses, key = { it.id }) { exp ->
                    MessCard(modifier = Modifier.testTag("expense_card_${exp.id}")) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusPill(
                                            text = exp.category,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = MessDateUtils.formatDisplayDate(exp.date),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(exp.description, style = MaterialTheme.typography.titleSmall)
                                    if (exp.note.isNotBlank()) {
                                        Text(
                                            text = exp.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MessDateUtils.formatTaka(exp.amount),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            textDecoration = if (exp.isReversed) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = if (exp.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonError
                                    )
                                }
                            }

                            if (!exp.receiptPath.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { previewReceiptPath = exp.receiptPath }
                                        .padding(4.dp)
                                ) {
                                    AsyncImage(
                                        model = File(exp.receiptPath),
                                        contentDescription = "Receipt thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Tap to view receipt photo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (exp.isReversed) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "REVERSED: ${exp.reversalReason.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonError
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { editingExpense = exp }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit expense", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { reversingExpense = exp }) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Reverse expense", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditExpenseDialog(
            initialExpense = null,
            onDismiss = { showAddDialog = false },
            onSave = { cat, amt, date, desc, note, uri ->
                onAddExpense(cat, amt, date, desc, note, uri)
                showAddDialog = false
            }
        )
    }

    editingExpense?.let { exp ->
        AddEditExpenseDialog(
            initialExpense = exp,
            onDismiss = { editingExpense = null },
            onSave = { cat, amt, date, desc, note, uri ->
                onUpdateExpense(exp.copy(category = cat, amount = amt, date = date, description = desc, note = note), uri)
                editingExpense = null
            }
        )
    }

    reversingExpense?.let { exp ->
        ReversalReasonDialog(
            title = "Reverse Expense",
            summary = "Reverse ${exp.category} expense of ${MessDateUtils.formatTaka(exp.amount)} from ${exp.date}?",
            onDismiss = { reversingExpense = null },
            onConfirm = { reason ->
                onReverseExpense(exp.id, reason)
                reversingExpense = null
            }
        )
    }

    previewReceiptPath?.let { path ->
        AlertDialog(
            onDismissRequest = { previewReceiptPath = null },
            title = { Text("Receipt Photo") },
            text = {
                AsyncImage(
                    model = File(path),
                    contentDescription = "Receipt photo full view",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(320.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = { previewReceiptPath = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditExpenseDialog(
    initialExpense: ExpenseEntity?,
    onDismiss: () -> Unit,
    onSave: (category: String, amount: Double, date: String, description: String, note: String, receiptUri: Uri?) -> Unit
) {
    var category by remember { mutableStateOf(initialExpense?.category ?: ExpenseEntity.DEFAULT_CATEGORIES.first()) }
    var catExpanded by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf(initialExpense?.let { MessDateUtils.formatCompactAmount(it.amount) } ?: "") }
    var date by remember { mutableStateOf(initialExpense?.date ?: MessDateUtils.todayIso()) }
    var description by remember { mutableStateOf(initialExpense?.description ?: "") }
    var note by remember { mutableStateOf(initialExpense?.note ?: "") }
    var pickedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var amountError by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedReceiptUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialExpense == null) "Add Mess Expense" else "Edit Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        ExpenseEntity.DEFAULT_CATEGORIES.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c) },
                                onClick = { category = c; catExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = false },
                    label = { Text("Amount (৳) *") },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )

                DatePickerField(label = "Expense Date", isoDate = date, onDateSelected = { date = it })

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g., 25kg Miniket Rice)") },
                    modifier = Modifier.fillMaxWidth().testTag("expense_description_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (pickedReceiptUri != null || initialExpense?.receiptPath != null) Icons.Default.Image else Icons.Default.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            pickedReceiptUri != null -> "Receipt Photo Selected (Tap to change)"
                            initialExpense?.receiptPath != null -> "Replace Existing Receipt Photo"
                            else -> "Attach Receipt Photo (Optional)"
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        amountError = true
                    } else {
                        onSave(category, amt, date, description.ifBlank { category }, note, pickedReceiptUri)
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text("Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
