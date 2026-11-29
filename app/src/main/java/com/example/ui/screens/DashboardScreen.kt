package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.DutyEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.AddEditDepositDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.MessCard
import com.example.ui.components.PurpleHeroBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.PurplePrimary
import com.example.ui.theme.SkyInfo
import com.example.ui.viewmodel.MessUiState

@Composable
fun DashboardScreen(
    uiState: MessUiState,
    onNavigateMembers: () -> Unit,
    onNavigateAttendance: () -> Unit,
    onNavigateFines: () -> Unit,
    onNavigateDuties: () -> Unit,
    onNavigateExpenses: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateSettings: () -> Unit,
    onAddDeposit: (memberId: Long, amount: Double, date: String, note: String) -> Unit,
    onMarkDutyCompleted: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddMoneyDialog by remember { mutableStateOf(false) }
    val dash = uiState.dashboard

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Balance Banner
        item {
            PurpleHeroBanner {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = uiState.settings.messName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "Today • ${MessDateUtils.formatDisplayDate(MessDateUtils.todayIso())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${dash.totalActiveMembers} Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Total Mess Cash Balance",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = MessDateUtils.formatTaka(dash.totalMessCashBalance),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color.White,
                        modifier = Modifier.testTag("dashboard_mess_balance")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Member Balances: ${MessDateUtils.formatTaka(dash.totalMemberBalances)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Text(
                            text = "Meal ${MessDateUtils.formatTaka(uiState.settings.defaultMealCharge)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }

        // KPI Metric Grid (2 columns)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricTile(
                        label = "Active Members",
                        value = dash.totalActiveMembers.toString(),
                        icon = Icons.Default.Groups,
                        accentColor = PurplePrimary,
                        sublabel = "${uiState.members.size} total",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateMembers
                    )
                    KpiMetricTile(
                        label = "Monthly Expenses",
                        value = MessDateUtils.formatTaka(dash.monthlyExpenses),
                        icon = Icons.Default.ShoppingBag,
                        accentColor = AmberWarning,
                        sublabel = MessDateUtils.formatMonthLabel(MessDateUtils.currentMonthPrefix()),
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateExpenses
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricTile(
                        label = "Today Present",
                        value = dash.todayPresentCount.toString(),
                        icon = Icons.Default.EventAvailable,
                        accentColor = EmeraldSuccess,
                        sublabel = "Meal: ${MessDateUtils.formatTaka(dash.todayMealCharges)}",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAttendance
                    )
                    KpiMetricTile(
                        label = "Today Absent",
                        value = dash.todayAbsentCount.toString(),
                        icon = Icons.Default.EventBusy,
                        accentColor = CrimsonError,
                        sublabel = "Fines: ${MessDateUtils.formatTaka(dash.todayTotalFines)}",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAttendance
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricTile(
                        label = "Today's Meal Charges",
                        value = MessDateUtils.formatTaka(dash.todayMealCharges),
                        icon = Icons.Default.Restaurant,
                        accentColor = PurpleAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAttendance
                    )
                    KpiMetricTile(
                        label = "Today's Total Fines",
                        value = MessDateUtils.formatTaka(dash.todayTotalFines),
                        icon = Icons.Default.Gavel,
                        accentColor = CrimsonError,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateFines
                    )
                }
            }
        }

        // 8 Quick-Access Actions (4x2 Grid)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(Modifier.height(8.dp))
            val quickActions = listOf(
                QuickActionItem("Members", Icons.Default.Groups, PurplePrimary, "qa_members", onNavigateMembers),
                QuickActionItem("Add Money", Icons.Default.AddCard, EmeraldSuccess, "qa_add_money") { showAddMoneyDialog = true },
                QuickActionItem("Attendance", Icons.Default.EventAvailable, PurpleAccent, "qa_attendance", onNavigateAttendance),
                QuickActionItem("Fines", Icons.Default.Gavel, CrimsonError, "qa_fines", onNavigateFines),
                QuickActionItem("Duties", Icons.Default.AssignmentTurnedIn, SkyInfo, "qa_duties", onNavigateDuties),
                QuickActionItem("Expenses", Icons.AutoMirrored.Filled.ReceiptLong, AmberWarning, "qa_expenses", onNavigateExpenses),
                QuickActionItem("Reports", Icons.Default.Assessment, PurplePrimary, "qa_reports", onNavigateReports),
                QuickActionItem("Settings", Icons.Default.Settings, Color(0xFF6B7280), "qa_settings", onNavigateSettings)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { action ->
                            QuickActionTile(
                                item = action,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Duties
        item {
            SectionHeader(
                title = "Upcoming Duties",
                actionLabel = "View All",
                onActionClick = onNavigateDuties
            )
        }
        if (dash.upcomingDuties.isEmpty()) {
            item {
                MessCard {
                    EmptyStateView(
                        icon = Icons.Default.AssignmentTurnedIn,
                        title = "No upcoming duties",
                        message = "Assign or rotate daily bazar and cleaning duties.",
                        actionText = "Schedule Duties",
                        onAction = onNavigateDuties
                    )
                }
            }
        } else {
            items(dash.upcomingDuties, key = { "duty_${it.id}" }) { duty ->
                MessCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(duty.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${duty.assignedMemberName} • ${MessDateUtils.formatDisplayDate(duty.date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onMarkDutyCompleted(duty.id) }) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Complete", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Done")
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Transactions",
                actionLabel = "Reports",
                onActionClick = onNavigateReports
            )
        }
        if (dash.recentTransactions.isEmpty()) {
            item {
                MessCard {
                    EmptyStateView(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "No transactions yet",
                        message = "Add members and record deposits, meals, or expenses to see activity here."
                    )
                }
            }
        } else {
            items(dash.recentTransactions, key = { it.id }) { tx ->
                MessCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${MessDateUtils.formatDisplayDate(tx.date)} • ${tx.subtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (tx.isPositive) "+" else "-") + MessDateUtils.formatTaka(tx.amount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = if (tx.isPositive) EmeraldSuccess else CrimsonError
                            )
                            StatusPill(
                                text = tx.category,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddMoneyDialog) {
        if (uiState.members.isEmpty()) {
            showAddMoneyDialog = false
            onNavigateMembers()
        } else {
            AddEditDepositDialog(
                members = uiState.members,
                onDismiss = { showAddMoneyDialog = false },
                onSave = { memberId, amount, date, note ->
                    onAddDeposit(memberId, amount, date, note)
                    showAddMoneyDialog = false
                }
            )
        }
    }
}

private data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun QuickActionTile(
    item: QuickActionItem,
    modifier: Modifier = Modifier
) {
    MessCard(
        modifier = modifier.testTag(item.tag),
        onClick = item.onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = item.color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
