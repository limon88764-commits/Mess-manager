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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.MemberEntity
import com.example.domain.MessDateUtils
import com.example.ui.components.AddEditDepositDialog
import com.example.ui.components.AddEditMemberDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.MessUiState

@Composable
fun MembersScreen(
    uiState: MessUiState,
    onOpenMemberDetail: (Long) -> Unit,
    onAddMember: (name: String, phone: String, openingBalance: Double, customMealRate: Double?) -> Unit,
    onAddDeposit: (memberId: Long, amount: Double, date: String, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showInactive by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var depositMember by remember { mutableStateOf<MemberEntity?>(null) }

    val filteredMembers = remember(uiState.members, searchQuery, showInactive) {
        uiState.members.filter { member ->
            val matchesActive = showInactive || member.isActive
            val matchesQuery = searchQuery.isBlank() ||
                member.name.contains(searchQuery.trim(), ignoreCase = true) ||
                member.phone.contains(searchQuery.trim(), ignoreCase = true)
            matchesActive && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddMemberDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Add Member")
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search members by name or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !showInactive,
                        onClick = { showInactive = false },
                        label = { Text("Active (${uiState.members.count { it.isActive }})") }
                    )
                    FilterChip(
                        selected = showInactive,
                        onClick = { showInactive = true },
                        label = { Text("All (${uiState.members.size})") }
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Net: ${MessDateUtils.formatTaka(uiState.dashboard.totalMemberBalances)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (filteredMembers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        icon = Icons.Default.Groups,
                        title = if (uiState.members.isEmpty()) "No members added yet" else "No matching members",
                        message = if (uiState.members.isEmpty()) {
                            "Add your mess members with their opening balances to begin tracking attendance and deposits."
                        } else {
                            "Try a different name or toggle inactive members."
                        },
                        actionText = if (uiState.members.isEmpty()) "Add First Member" else null,
                        onAction = if (uiState.members.isEmpty()) { { showAddMemberDialog = true } } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredMembers, key = { it.id }) { member ->
                        val summary = uiState.memberSummaries[member.id]
                        val balance = summary?.availableBalance ?: member.openingBalance
                        val isPositive = balance >= 0.0

                        MessCard(
                            onClick = { onOpenMemberDetail(member.id) },
                            modifier = Modifier.testTag("member_card_${member.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (member.isActive) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = member.name.trim().take(2).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (member.isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!member.isActive) {
                                            StatusPill(
                                                text = "Inactive",
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(member.phone.ifBlank { "No phone" })
                                            if (summary != null) {
                                                append(" • ${summary.totalPresentDays}P/${summary.totalAbsentDays}A")
                                            }
                                            if (member.customMealRate != null) {
                                                append(" • Meal ${MessDateUtils.formatTaka(member.customMealRate)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MessDateUtils.formatTaka(balance),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPositive) EmeraldSuccess else CrimsonError
                                    )
                                    Text(
                                        text = if (isPositive) "Available" else "Due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPositive) EmeraldSuccess else CrimsonError
                                    )
                                }

                                if (member.isActive) {
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { depositMember = member },
                                        modifier = Modifier.testTag("quick_deposit_${member.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddCard,
                                            contentDescription = "Add money for ${member.name}",
                                            tint = MaterialTheme.colorScheme.primary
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

    if (showAddMemberDialog) {
        AddEditMemberDialog(
            defaultMealCharge = uiState.settings.defaultMealCharge,
            onDismiss = { showAddMemberDialog = false },
            onSave = { name, phone, opening, customRate ->
                onAddMember(name, phone, opening, customRate)
                showAddMemberDialog = false
            }
        )
    }

    depositMember?.let { target ->
        AddEditDepositDialog(
            members = uiState.members,
            fixedMember = target,
            onDismiss = { depositMember = null },
            onSave = { memberId, amount, date, note ->
                onAddDeposit(memberId, amount, date, note)
                depositMember = null
            }
        )
    }
}
