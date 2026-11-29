package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AppSettingsEntity
import com.example.domain.MessDateUtils
import com.example.export.BackupPreview
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.viewmodel.MessUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MessUiState,
    pendingBackupPreview: BackupPreview?,
    onBack: () -> Unit,
    onSaveSettings: (AppSettingsEntity) -> Unit,
    onNavigateFines: () -> Unit,
    onCreateBackup: (Uri) -> Unit,
    onInspectBackup: (Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var messName by remember { mutableStateOf(uiState.settings.messName) }
    var mealChargeText by remember { mutableStateOf(MessDateUtils.formatCompactAmount(uiState.settings.defaultMealCharge)) }
    var absenceFineText by remember { mutableStateOf(MessDateUtils.formatCompactAmount(uiState.settings.defaultAbsenceFine)) }
    var initialCashText by remember { mutableStateOf(MessDateUtils.formatCompactAmount(uiState.settings.initialMessCash)) }
    var themeMode by remember { mutableStateOf(uiState.settings.themeMode) }

    LaunchedEffect(uiState.settings) {
        messName = uiState.settings.messName
        mealChargeText = MessDateUtils.formatCompactAmount(uiState.settings.defaultMealCharge)
        absenceFineText = MessDateUtils.formatCompactAmount(uiState.settings.defaultAbsenceFine)
        initialCashText = MessDateUtils.formatCompactAmount(uiState.settings.initialMessCash)
        themeMode = uiState.settings.themeMode
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let(onCreateBackup)
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onInspectBackup)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Settings & Backup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("General & Backup") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Audit Log (${uiState.auditLogs.size})") })
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        MessCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Mess & Rate Defaults", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Updating default meal or absence fine rates applies only to future entries — historical saved records remain unchanged.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = messName,
                                    onValueChange = { messName = it },
                                    label = { Text("Mess Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("settings_mess_name_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = mealChargeText,
                                        onValueChange = { mealChargeText = it },
                                        label = { Text("Default Meal (৳)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("settings_meal_charge_input")
                                    )
                                    OutlinedTextField(
                                        value = absenceFineText,
                                        onValueChange = { absenceFineText = it },
                                        label = { Text("Absence Fine (৳)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("settings_absence_fine_input")
                                    )
                                }
                                OutlinedTextField(
                                    value = initialCashText,
                                    onValueChange = { initialCashText = it },
                                    label = { Text("Initial Mess Cash Adjustment (৳)") },
                                    supportingText = { Text("Optional starting physical cash not tied to member balances") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text("App Theme", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (key, label) ->
                                        FilterChip(
                                            selected = themeMode == key,
                                            onClick = {
                                                themeMode = key
                                                onSaveSettings(
                                                    uiState.settings.copy(
                                                        messName = messName.trim().ifBlank { "Mess Manager" },
                                                        defaultMealCharge = mealChargeText.toDoubleOrNull() ?: uiState.settings.defaultMealCharge,
                                                        defaultAbsenceFine = absenceFineText.toDoubleOrNull() ?: uiState.settings.defaultAbsenceFine,
                                                        initialMessCash = initialCashText.toDoubleOrNull() ?: uiState.settings.initialMessCash,
                                                        themeMode = key
                                                    )
                                                )
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onSaveSettings(
                                            uiState.settings.copy(
                                                messName = messName.trim().ifBlank { "Mess Manager" },
                                                defaultMealCharge = mealChargeText.toDoubleOrNull() ?: 35.0,
                                                defaultAbsenceFine = absenceFineText.toDoubleOrNull() ?: 10.0,
                                                initialMessCash = initialCashText.toDoubleOrNull() ?: 0.0,
                                                themeMode = themeMode
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Settings")
                                }
                            }
                        }
                    }

                    item {
                        MessCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Fine Categories", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Add custom categories or update default fine amounts.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = onNavigateFines) {
                                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Manage")
                                }
                            }
                        }
                    }

                    item {
                        MessCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Backup & Restore (Offline File)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Save a complete JSON backup of members, deposits, attendance, fines, duties, expenses, settings, and audit logs. Restoring validates the file first and asks for confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { backupCreateLauncher.launch("mess_manager_backup_${MessDateUtils.todayIso()}.json") },
                                        modifier = Modifier.weight(1f).testTag("create_backup_button")
                                    ) {
                                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backup")
                                    }
                                    OutlinedButton(
                                        onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                                        modifier = Modifier.weight(1f).testTag("restore_backup_button")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.auditLogs.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.History,
                        title = "No audit history yet",
                        message = "Every member, deposit, attendance, fine, duty, expense, and settings change is logged here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.auditLogs, key = { it.id }) { log ->
                            MessCard {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = "${log.entityType} • ${log.action}",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = MessDateUtils.formatTimestamp(log.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(log.summary, style = MaterialTheme.typography.titleSmall)
                                    if (log.details.isNotBlank()) {
                                        Text(
                                            text = log.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingBackupPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onCancelRestore,
            title = { Text("Confirm Database Restore") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup validated successfully:", style = MaterialTheme.typography.titleSmall)
                    Text("Mess: ${preview.messName}", style = MaterialTheme.typography.bodySmall)
                    Text("Exported: ${MessDateUtils.formatTimestamp(preview.exportedAt)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Contains ${preview.memberCount} members, ${preview.depositCount} deposits, ${preview.attendanceCount} attendance records, ${preview.fineCount} fines, ${preview.dutyCount} duties, ${preview.expenseCount} expenses.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Warning: Restoring will replace all current records in the app. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    modifier = Modifier.testTag("confirm_restore_button")
                ) {
                    Text("Overwrite & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestore) { Text("Cancel") }
            }
        )
    }
}
