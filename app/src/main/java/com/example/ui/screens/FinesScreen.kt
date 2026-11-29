package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.FineCategoryEntity
import com.example.data.local.entity.FineEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.ApplyEditFineDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessCard
import com.example.ui.components.ReversalReasonDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.MessUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinesScreen(
    uiState: MessUiState,
    onBack: () -> Unit,
    onApplyFine: (Long, Long?, String, Double, String, String, String) -> Unit,
    onUpdateFine: (FineEntity) -> Unit,
    onReverseFine: (Long, String) -> Unit,
    onAddCategory: (String, Double) -> Unit,
    onUpdateCategory: (FineCategoryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showApplyFine by remember { mutableStateOf(false) }
    var editingFine by remember { mutableStateOf<FineEntity?>(null) }
    var reversingFine by remember { mutableStateOf<FineEntity?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<FineCategoryEntity?>(null) }

    val memberMap = remember(uiState.members) { uiState.members.associateBy { it.id } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Fine Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showApplyFine = true else showAddCategory = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fines_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (selectedTab == 0) "Apply Fine" else "Add Category")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Fines (${uiState.fines.count { !it.isReversed }})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Categories (${uiState.fineCategories.size})") })
            }

            if (selectedTab == 0) {
                if (uiState.fines.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.Gavel,
                        title = "No additional fines yet",
                        message = "Tap + to apply a fine to a member with category, custom amount, and description.",
                        actionText = if (uiState.members.isNotEmpty()) "Apply Fine" else null,
                        onAction = if (uiState.members.isNotEmpty()) { { showApplyFine = true } } else null
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.fines, key = { it.id }) { fine ->
                            val memberName = memberMap[fine.memberId]?.name ?: "Member #${fine.memberId}"
                            MessCard {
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
                                                Text(memberName, style = MaterialTheme.typography.titleMedium)
                                                StatusPill(
                                                    text = fine.categoryName,
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${MessDateUtils.formatDisplayDate(fine.date)} • ${fine.description}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!fine.relatedDutyTitle.isNullOrBlank()) {
                                                Text(
                                                    text = "Duty: ${fine.relatedDutyTitle}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (fine.note.isNotBlank()) {
                                                Text("Note: ${fine.note}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        Text(
                                            text = MessDateUtils.formatTaka(fine.amount),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                textDecoration = if (fine.isReversed) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = if (fine.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonError
                                        )
                                    }

                                    if (fine.isReversed) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "REVERSED: ${fine.reversalReason.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonError
                                        )
                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            IconButton(onClick = { editingFine = fine }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit fine", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { reversingFine = fine }) {
                                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Reverse fine", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.fineCategories, key = { it.id }) { cat ->
                        MessCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Category,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Default fine: ${MessDateUtils.formatTaka(cat.defaultAmount)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit category")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApplyFine && uiState.members.isNotEmpty()) {
        ApplyEditFineDialog(
            members = uiState.members,
            categories = uiState.fineCategories,
            onDismiss = { showApplyFine = false },
            onSave = { mId, catId, catName, amt, date, desc, note ->
                onApplyFine(mId, catId, catName, amt, date, desc, note)
                showApplyFine = false
            }
        )
    }

    editingFine?.let { fine ->
        ApplyEditFineDialog(
            members = uiState.members,
            categories = uiState.fineCategories,
            initialFine = fine,
            onDismiss = { editingFine = null },
            onSave = { _, catId, catName, amt, date, desc, note ->
                onUpdateFine(fine.copy(categoryId = catId, categoryName = catName, amount = amt, date = date, description = desc, note = note))
                editingFine = null
            }
        )
    }

    reversingFine?.let { fine ->
        ReversalReasonDialog(
            title = "Reverse Fine",
            summary = "Reverse '${fine.categoryName}' (${MessDateUtils.formatTaka(fine.amount)})?",
            onDismiss = { reversingFine = null },
            onConfirm = { reason ->
                onReverseFine(fine.id, reason)
                reversingFine = null
            }
        )
    }

    if (showAddCategory || editingCategory != null) {
        val cat = editingCategory
        var name by remember(cat) { mutableStateOf(cat?.name ?: "") }
        var amount by remember(cat) { mutableStateOf(cat?.let { MessDateUtils.formatCompactAmount(it.defaultAmount) } ?: "50") }
        var error by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddCategory = false; editingCategory = null },
            title = { Text(if (cat == null) "Add Fine Category" else "Edit Fine Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = false },
                        label = { Text("Category Name *") },
                        isError = error,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it; error = false },
                        label = { Text("Default Fine Amount (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (name.isBlank() || amt == null || amt < 0) {
                        error = true
                    } else {
                        if (cat == null) {
                            onAddCategory(name.trim(), amt)
                        } else {
                            onUpdateCategory(cat.copy(name = name.trim(), defaultAmount = amt))
                        }
                        showAddCategory = false
                        editingCategory = null
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategory = false; editingCategory = null }) { Text("Cancel") }
            }
        )
    }
}
