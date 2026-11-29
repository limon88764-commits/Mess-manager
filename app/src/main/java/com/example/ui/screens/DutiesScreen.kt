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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.DutyEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.ApplyEditFineDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.MessUiState

private enum class DutyViewFilter(val label: String) {
    DAILY("Today"),
    WEEKLY("This Week"),
    HISTORY("All History")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DutiesScreen(
    uiState: MessUiState,
    onBack: () -> Unit,
    onAssignDuty: (title: String, dutyType: String, memberId: Long, memberName: String, date: String, note: String) -> Unit,
    onRotateDuties: (dutyType: String, title: String, startDate: String, daysCount: Int, activeMembers: List<MemberEntity>) -> Unit,
    onUpdateDutyStatus: (dutyId: Long, status: String) -> Unit,
    onDeleteDuty: (dutyId: Long) -> Unit,
    onApplyFineForDuty: (memberId: Long, categoryId: Long?, categoryName: String, amount: Double, date: String, description: String, dutyId: Long, dutyTitle: String, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var viewFilter by remember { mutableStateOf(DutyViewFilter.WEEKLY) }
    var selectedDate by remember { mutableStateOf(MessDateUtils.todayIso()) }
    var showAssignDialog by remember { mutableStateOf(false) }
    var showRotateDialog by remember { mutableStateOf(false) }
    var missedDutyConfirmFine by remember { mutableStateOf<DutyEntity?>(null) }
    var fineDialogDuty by remember { mutableStateOf<DutyEntity?>(null) }

    val activeMembers = remember(uiState.members) { uiState.members.filter { it.isActive } }
    val weekRange = remember(selectedDate) { MessDateUtils.weekRange(selectedDate) }

    val visibleDuties = remember(uiState.duties, viewFilter, selectedDate, weekRange) {
        when (viewFilter) {
            DutyViewFilter.DAILY -> uiState.duties.filter { it.date == selectedDate }
            DutyViewFilter.WEEKLY -> uiState.duties.filter { it.date >= weekRange.first && it.date <= weekRange.second }
                .sortedBy { it.date }
            DutyViewFilter.HISTORY -> uiState.duties
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Duty Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showRotateDialog = true }, modifier = Modifier.testTag("rotate_duties_button")) {
                        Icon(Icons.Default.Autorenew, contentDescription = "Rotate Duties")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAssignDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("assign_duty_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Assign Duty")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DutyViewFilter.entries.forEach { f ->
                        FilterChip(
                            selected = viewFilter == f,
                            onClick = { viewFilter = f },
                            label = { Text(f.label) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { showRotateDialog = true }) {
                        Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rotate")
                    }
                }
                if (viewFilter != DutyViewFilter.HISTORY) {
                    DatePickerField(
                        label = if (viewFilter == DutyViewFilter.DAILY) "Schedule Date" else "Week Containing",
                        isoDate = selectedDate,
                        onDateSelected = { selectedDate = it }
                    )
                }
            }

            if (visibleDuties.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.AssignmentTurnedIn,
                    title = "No duties scheduled",
                    message = "Assign individual bazar/cleaning duties or auto-rotate across active members.",
                    actionText = if (activeMembers.isNotEmpty()) "Assign Duty" else null,
                    onAction = if (activeMembers.isNotEmpty()) { { showAssignDialog = true } } else null
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleDuties, key = { it.id }) { duty ->
                        val (pillBg, pillFg) = when (duty.status) {
                            DutyEntity.STATUS_COMPLETED -> EmeraldContainer to EmeraldSuccess
                            DutyEntity.STATUS_MISSED -> CrimsonContainer to CrimsonError
                            else -> AmberContainer to AmberWarning
                        }
                        MessCard(modifier = Modifier.testTag("duty_card_${duty.id}")) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(duty.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${duty.assignedMemberName} • ${MessDateUtils.formatDisplayDate(duty.date)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (duty.note.isNotBlank()) {
                                            Text(duty.note, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    StatusPill(
                                        text = duty.status,
                                        containerColor = pillBg,
                                        contentColor = pillFg
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (duty.status != DutyEntity.STATUS_COMPLETED) {
                                        TextButton(onClick = { onUpdateDutyStatus(duty.id, DutyEntity.STATUS_COMPLETED) }) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Completed")
                                        }
                                    }
                                    if (duty.status != DutyEntity.STATUS_MISSED) {
                                        TextButton(onClick = {
                                            onUpdateDutyStatus(duty.id, DutyEntity.STATUS_MISSED)
                                            missedDutyConfirmFine = duty
                                        }) {
                                            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Missed")
                                        }
                                    }
                                    if (duty.status == DutyEntity.STATUS_MISSED) {
                                        if (duty.fineAppliedId == null) {
                                            TextButton(onClick = { fineDialogDuty = duty }) {
                                                Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Charge Fine")
                                            }
                                        } else {
                                            StatusPill(
                                                text = "Fine Charged",
                                                containerColor = CrimsonContainer,
                                                contentColor = CrimsonError
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteDuty(duty.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete duty", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAssignDialog) {
        AssignDutyDialog(
            members = activeMembers.ifEmpty { uiState.members },
            initialDate = selectedDate,
            onDismiss = { showAssignDialog = false },
            onSave = { title, type, mId, mName, date, note ->
                onAssignDuty(title, type, mId, mName, date, note)
                showAssignDialog = false
            }
        )
    }

    if (showRotateDialog) {
        RotateDutiesDialog(
            activeMembers = activeMembers,
            initialDate = selectedDate,
            onDismiss = { showRotateDialog = false },
            onRotate = { type, title, start, days ->
                onRotateDuties(type, title, start, days, activeMembers)
                showRotateDialog = false
            }
        )
    }

    // Manager confirmation before charging any fine for a missed duty!
    missedDutyConfirmFine?.let { duty ->
        AlertDialog(
            onDismissRequest = { missedDutyConfirmFine = null },
            title = { Text("Duty Marked Missed") },
            text = {
                Text(
                    "\"${duty.title}\" assigned to ${duty.assignedMemberName} was marked missed. No fine has been charged automatically. Would you like to apply a fine now?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    fineDialogDuty = duty
                    missedDutyConfirmFine = null
                }) {
                    Text("Apply Fine")
                }
            },
            dismissButton = {
                TextButton(onClick = { missedDutyConfirmFine = null }) {
                    Text("Skip Fine")
                }
            }
        )
    }

    fineDialogDuty?.let { duty ->
        val suggestedCategory = when {
            duty.dutyType.contains("Bazar", ignoreCase = true) -> "Didn't do bazar"
            duty.dutyType.contains("Toilet", ignoreCase = true) -> "Didn't clean toilet"
            duty.dutyType.contains("Kitchen", ignoreCase = true) -> "Didn't clean kitchen"
            duty.dutyType.contains("Room", ignoreCase = true) -> "Didn't clean common room"
            duty.dutyType.contains("Garbage", ignoreCase = true) -> "Didn't dispose of garbage"
            else -> "Other violations"
        }
        ApplyEditFineDialog(
            members = uiState.members,
            categories = uiState.fineCategories,
            fixedMemberId = duty.assignedMemberId,
            defaultCategoryName = suggestedCategory,
            relatedDutyId = duty.id,
            relatedDutyTitle = "${duty.title} (${duty.date})",
            onDismiss = { fineDialogDuty = null },
            onSave = { mId, catId, catName, amt, date, desc, note ->
                onApplyFineForDuty(mId, catId, catName, amt, date, desc, duty.id, "${duty.title} (${duty.date})", note)
                fineDialogDuty = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignDutyDialog(
    members: List<MemberEntity>,
    initialDate: String,
    onDismiss: () -> Unit,
    onSave: (title: String, dutyType: String, memberId: Long, memberName: String, date: String, note: String) -> Unit
) {
    val types = DutyEntity.DEFAULT_DUTY_TYPES + "Custom"
    var dutyType by remember { mutableStateOf(types.first()) }
    var typeExpanded by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var memberExpanded by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(initialDate) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Duty") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = dutyType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Duty Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        types.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { dutyType = t; typeExpanded = false })
                        }
                    }
                }
                if (dutyType == "Custom") {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Custom Duty Title *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ExposedDropdownMenuBox(expanded = memberExpanded, onExpandedChange = { memberExpanded = it }) {
                    OutlinedTextField(
                        value = selectedMember?.name ?: "Select Member",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign To *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = memberExpanded, onDismissRequest = { memberExpanded = false }) {
                        members.forEach { m ->
                            DropdownMenuItem(text = { Text(m.name) }, onClick = { selectedMember = m; memberExpanded = false })
                        }
                    }
                }
                DatePickerField(label = "Duty Date", isoDate = date, onDateSelected = { date = it })
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedMember != null && (dutyType != "Custom" || customTitle.isNotBlank()),
                onClick = {
                    val m = selectedMember ?: return@Button
                    val title = if (dutyType == "Custom") customTitle.trim() else dutyType
                    onSave(title, dutyType, m.id, m.name, date, note)
                }
            ) {
                Text("Assign")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RotateDutiesDialog(
    activeMembers: List<MemberEntity>,
    initialDate: String,
    onDismiss: () -> Unit,
    onRotate: (dutyType: String, title: String, startDate: String, daysCount: Int) -> Unit
) {
    val types = DutyEntity.DEFAULT_DUTY_TYPES + "Custom"
    var dutyType by remember { mutableStateOf(types.first()) }
    var typeExpanded by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(initialDate) }
    var daysText by remember { mutableStateOf("7") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rotate Duties Among Members") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Automatically assigns one active member per day in round-robin order (${activeMembers.size} active members).",
                    style = MaterialTheme.typography.bodySmall
                )
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = dutyType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Duty Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        types.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { dutyType = t; typeExpanded = false })
                        }
                    }
                }
                if (dutyType == "Custom") {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Custom Duty Title *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                DatePickerField(label = "Start Date", isoDate = startDate, onDateSelected = { startDate = it })
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it },
                    label = { Text("Number of Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = activeMembers.isNotEmpty() && (daysText.toIntOrNull() ?: 0) > 0,
                onClick = {
                    val title = if (dutyType == "Custom") customTitle.trim().ifBlank { "Custom Duty" } else dutyType
                    val days = (daysText.toIntOrNull() ?: 7).coerceIn(1, 90)
                    onRotate(dutyType, title, startDate, days)
                }
            ) {
                Text("Generate Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
