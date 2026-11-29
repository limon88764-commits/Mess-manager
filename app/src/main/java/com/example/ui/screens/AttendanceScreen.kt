package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.repository.AttendanceEntryInput
import com.example.domain.MessDateUtils
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.MessUiState

private data class DraftMemberAttendance(
    val status: String,
    val mealCharge: Double,
    val absenceFine: Double,
    val note: String = "",
    val hasCustomRate: Boolean = false
)

@Composable
fun AttendanceScreen(
    uiState: MessUiState,
    onSaveAttendance: (date: String, entries: List<AttendanceEntryInput>) -> Unit,
    onNavigateMembers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDate by remember { mutableStateOf(MessDateUtils.todayIso()) }
    var dayMealRateText by remember {
        mutableStateOf(MessDateUtils.formatCompactAmount(uiState.settings.defaultMealCharge))
    }
    var dayAbsenceFineText by remember {
        mutableStateOf(MessDateUtils.formatCompactAmount(uiState.settings.defaultAbsenceFine))
    }

    val existingForDate = remember(uiState.attendance, selectedDate) {
        uiState.attendance.filter { it.date == selectedDate }.associateBy { it.memberId }
    }
    val isAlreadySaved = existingForDate.isNotEmpty()

    val visibleMembers = remember(uiState.members, existingForDate) {
        uiState.members.filter { it.isActive || existingForDate.containsKey(it.id) }
    }

    val draftMap = remember { mutableStateMapOf<Long, DraftMemberAttendance>() }
    var customEditMember by remember { mutableStateOf<MemberEntity?>(null) }

    // Synchronize draft state whenever selected date, saved attendance, or members change
    LaunchedEffect(selectedDate, uiState.attendance, uiState.members, uiState.settings) {
        val defaultMeal = uiState.settings.defaultMealCharge
        val defaultFine = uiState.settings.defaultAbsenceFine
        dayMealRateText = MessDateUtils.formatCompactAmount(defaultMeal)
        dayAbsenceFineText = MessDateUtils.formatCompactAmount(defaultFine)
        draftMap.clear()
        visibleMembers.forEach { member ->
            val saved = existingForDate[member.id]
            if (saved != null) {
                draftMap[member.id] = DraftMemberAttendance(
                    status = saved.status,
                    mealCharge = if (saved.status == AttendanceEntity.STATUS_PRESENT) saved.mealCharge else (member.customMealRate ?: defaultMeal),
                    absenceFine = if (saved.status == AttendanceEntity.STATUS_ABSENT) saved.absenceFine else defaultFine,
                    note = saved.note,
                    hasCustomRate = true
                )
            } else {
                draftMap[member.id] = DraftMemberAttendance(
                    status = AttendanceEntity.STATUS_PRESENT,
                    mealCharge = member.customMealRate ?: defaultMeal,
                    absenceFine = defaultFine,
                    hasCustomRate = member.customMealRate != null
                )
            }
        }
    }

    val dayMealRate = dayMealRateText.toDoubleOrNull() ?: uiState.settings.defaultMealCharge
    val dayAbsenceFine = dayAbsenceFineText.toDoubleOrNull() ?: uiState.settings.defaultAbsenceFine

    val presentCount = visibleMembers.count {
        draftMap[it.id]?.status == AttendanceEntity.STATUS_PRESENT
    }
    val absentCount = visibleMembers.size - presentCount
    val projectedMeals = visibleMembers.sumOf { m ->
        val d = draftMap[m.id]
        if (d?.status == AttendanceEntity.STATUS_PRESENT) d.mealCharge else 0.0
    }
    val projectedAbsFines = visibleMembers.sumOf { m ->
        val d = draftMap[m.id]
        if (d?.status == AttendanceEntity.STATUS_ABSENT) d.absenceFine else 0.0
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            if (visibleMembers.isNotEmpty()) {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$presentCount Present • $absentCount Absent",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Meals ${MessDateUtils.formatTaka(projectedMeals)} • Fines ${MessDateUtils.formatTaka(projectedAbsFines)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                val entries = visibleMembers.map { m ->
                                    val d = draftMap[m.id] ?: DraftMemberAttendance(
                                        status = AttendanceEntity.STATUS_PRESENT,
                                        mealCharge = m.customMealRate ?: dayMealRate,
                                        absenceFine = dayAbsenceFine
                                    )
                                    AttendanceEntryInput(
                                        memberId = m.id,
                                        status = d.status,
                                        mealCharge = d.mealCharge,
                                        absenceFine = d.absenceFine,
                                        note = d.note
                                    )
                                }
                                onSaveAttendance(selectedDate, entries)
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("save_attendance_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAlreadySaved) "Update" else "Save")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (visibleMembers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Default.EventAvailable,
                    title = "No active members",
                    message = "Add active members first to mark daily attendance and meal charges.",
                    actionText = "Go to Members",
                    onAction = onNavigateMembers
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Date Navigation & Rate Controls
                item {
                    MessCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { selectedDate = MessDateUtils.addDays(selectedDate, -1) },
                                    modifier = Modifier.testTag("prev_day_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Day")
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    DatePickerField(
                                        label = "Date",
                                        isoDate = selectedDate,
                                        onDateSelected = { selectedDate = it },
                                        testTag = "attendance_date_picker"
                                    )
                                }
                                IconButton(
                                    onClick = { selectedDate = MessDateUtils.addDays(selectedDate, 1) },
                                    modifier = Modifier.testTag("next_day_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Day")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (isAlreadySaved) "Saved for $selectedDate" else "Not saved yet",
                                    containerColor = if (isAlreadySaved) EmeraldContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isAlreadySaved) EmeraldSuccess else MaterialTheme.colorScheme.primary
                                )
                                if (selectedDate != MessDateUtils.todayIso()) {
                                    TextButton(onClick = { selectedDate = MessDateUtils.todayIso() }) {
                                        Text("Jump to Today")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = dayMealRateText,
                                    onValueChange = { txt ->
                                        dayMealRateText = txt
                                        val parsed = txt.toDoubleOrNull()
                                        if (parsed != null && parsed >= 0) {
                                            visibleMembers.forEach { m ->
                                                val curr = draftMap[m.id]
                                                if (curr != null && !curr.hasCustomRate && m.customMealRate == null) {
                                                    draftMap[m.id] = curr.copy(mealCharge = parsed)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text("Day Meal Charge (৳)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("day_meal_charge_input")
                                )
                                OutlinedTextField(
                                    value = dayAbsenceFineText,
                                    onValueChange = { txt ->
                                        dayAbsenceFineText = txt
                                        val parsed = txt.toDoubleOrNull()
                                        if (parsed != null && parsed >= 0) {
                                            visibleMembers.forEach { m ->
                                                val curr = draftMap[m.id]
                                                if (curr != null && !curr.hasCustomRate) {
                                                    draftMap[m.id] = curr.copy(absenceFine = parsed)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text("Day Absence Fine (৳)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("day_absence_fine_input")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        visibleMembers.forEach { m ->
                                            val curr = draftMap[m.id]
                                            draftMap[m.id] = (curr ?: DraftMemberAttendance(
                                                status = AttendanceEntity.STATUS_PRESENT,
                                                mealCharge = m.customMealRate ?: dayMealRate,
                                                absenceFine = dayAbsenceFine
                                            )).copy(status = AttendanceEntity.STATUS_PRESENT)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("mark_all_present_button")
                                ) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mark All Present")
                                }
                                OutlinedButton(
                                    onClick = {
                                        visibleMembers.forEach { m ->
                                            val curr = draftMap[m.id]
                                            draftMap[m.id] = (curr ?: DraftMemberAttendance(
                                                status = AttendanceEntity.STATUS_ABSENT,
                                                mealCharge = m.customMealRate ?: dayMealRate,
                                                absenceFine = dayAbsenceFine
                                            )).copy(status = AttendanceEntity.STATUS_ABSENT)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("mark_all_absent_button")
                                ) {
                                    Text("Mark All Absent")
                                }
                            }
                        }
                    }
                }

                // Member Attendance Rows
                items(visibleMembers, key = { it.id }) { member ->
                    val draft = draftMap[member.id] ?: DraftMemberAttendance(
                        status = AttendanceEntity.STATUS_PRESENT,
                        mealCharge = member.customMealRate ?: dayMealRate,
                        absenceFine = dayAbsenceFine
                    )
                    val isPresent = draft.status == AttendanceEntity.STATUS_PRESENT

                    MessCard(modifier = Modifier.testTag("attendance_row_${member.id}")) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, style = MaterialTheme.typography.titleMedium)
                                    val rateInfo = if (isPresent) {
                                        "Meal: ${MessDateUtils.formatTaka(draft.mealCharge)}" +
                                            if (member.customMealRate != null) " (Custom)" else ""
                                    } else {
                                        "Absence fine: ${MessDateUtils.formatTaka(draft.absenceFine)}"
                                    }
                                    Text(
                                        text = rateInfo,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (isPresent) EmeraldSuccess else CrimsonError
                                    )
                                }

                                IconButton(
                                    onClick = { customEditMember = member },
                                    modifier = Modifier.testTag("customize_rate_${member.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Customize rate for ${member.name}",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val presentBtnColors = if (isPresent) {
                                    ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color.White)
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                }
                                val absentBtnColors = if (!isPresent) {
                                    ButtonDefaults.buttonColors(containerColor = CrimsonError, contentColor = Color.White)
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                }

                                if (isPresent) {
                                    Button(
                                        onClick = { draftMap[member.id] = draft.copy(status = AttendanceEntity.STATUS_PRESENT) },
                                        colors = presentBtnColors,
                                        modifier = Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("present_btn_${member.id}")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Present (P${MessDateUtils.formatCompactAmount(draft.mealCharge)})")
                                    }
                                    OutlinedButton(
                                        onClick = { draftMap[member.id] = draft.copy(status = AttendanceEntity.STATUS_ABSENT) },
                                        modifier = Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("absent_btn_${member.id}")
                                    ) {
                                        Text("Absent")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { draftMap[member.id] = draft.copy(status = AttendanceEntity.STATUS_PRESENT) },
                                        modifier = Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("present_btn_${member.id}")
                                    ) {
                                        Text("Present")
                                    }
                                    Button(
                                        onClick = { draftMap[member.id] = draft.copy(status = AttendanceEntity.STATUS_ABSENT) },
                                        colors = absentBtnColors,
                                        modifier = Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("absent_btn_${member.id}")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Absent (A${MessDateUtils.formatCompactAmount(draft.absenceFine)})")
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    customEditMember?.let { member ->
        val current = draftMap[member.id] ?: DraftMemberAttendance(
            status = AttendanceEntity.STATUS_PRESENT,
            mealCharge = member.customMealRate ?: dayMealRate,
            absenceFine = dayAbsenceFine
        )
        var mealTxt by remember(member.id) { mutableStateOf(MessDateUtils.formatCompactAmount(current.mealCharge)) }
        var fineTxt by remember(member.id) { mutableStateOf(MessDateUtils.formatCompactAmount(current.absenceFine)) }
        var noteTxt by remember(member.id) { mutableStateOf(current.note) }

        AlertDialog(
            onDismissRequest = { customEditMember = null },
            title = { Text("Custom Day Rate • ${member.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Applies only to ${MessDateUtils.formatDisplayDate(selectedDate)}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = mealTxt,
                        onValueChange = { mealTxt = it },
                        label = { Text("Meal Charge (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fineTxt,
                        onValueChange = { fineTxt = it },
                        label = { Text("Absence Fine (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteTxt,
                        onValueChange = { noteTxt = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    draftMap[member.id] = current.copy(
                        mealCharge = mealTxt.toDoubleOrNull() ?: current.mealCharge,
                        absenceFine = fineTxt.toDoubleOrNull() ?: current.absenceFine,
                        note = noteTxt.trim(),
                        hasCustomRate = true
                    )
                    customEditMember = null
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { customEditMember = null }) { Text("Cancel") }
            }
        )
    }
}
