package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.DutyEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.MessCard
import com.example.ui.components.PurpleHeroBanner
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.PurplePrimary
import com.example.ui.theme.SkyInfo
import com.example.ui.viewmodel.MessUiState

@Composable
fun MoreScreen(
    uiState: MessUiState,
    onNavigateFines: () -> Unit,
    onNavigateDuties: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pendingDuties = uiState.duties.count { it.status == DutyEntity.STATUS_PENDING }
    val activeFinesMonth = uiState.fines
        .filter { !it.isReversed && it.date.startsWith(MessDateUtils.currentMonthPrefix()) }
        .sumOf { it.amount }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PurpleHeroBanner {
                Column {
                    Text(
                        text = uiState.settings.messName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Default Meal: ${MessDateUtils.formatTaka(uiState.settings.defaultMealCharge)} • Absence Fine: ${MessDateUtils.formatTaka(uiState.settings.defaultAbsenceFine)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item {
            MoreMenuCard(
                title = "Fine Management",
                subtitle = "Apply fines, manage categories & default rates (${MessDateUtils.formatTaka(activeFinesMonth)} this month)",
                icon = Icons.Default.Gavel,
                accentColor = CrimsonError,
                tag = "more_fines",
                onClick = onNavigateFines
            )
        }

        item {
            MoreMenuCard(
                title = "Duty Schedule",
                subtitle = "Assign & rotate bazar/cleaning duties ($pendingDuties pending)",
                icon = Icons.Default.AssignmentTurnedIn,
                accentColor = SkyInfo,
                tag = "more_duties",
                onClick = onNavigateDuties
            )
        }

        item {
            MoreMenuCard(
                title = "Reports & Exports",
                subtitle = "Accounting statements, Excel (.xlsx), PDF & CSV exports",
                icon = Icons.Default.Assessment,
                accentColor = PurplePrimary,
                tag = "more_reports",
                onClick = onNavigateReports
            )
        }

        item {
            MoreMenuCard(
                title = "Settings, Backup & Audit Log",
                subtitle = "Mess rates, Light/Dark theme, JSON backup & restore, ${uiState.auditLogs.size} audit entries",
                icon = Icons.Default.Settings,
                accentColor = EmeraldSuccess,
                tag = "more_settings",
                onClick = onNavigateSettings
            )
        }
    }
}

@Composable
private fun MoreMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    MessCard(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
