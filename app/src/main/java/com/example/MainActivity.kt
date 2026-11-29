package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DutiesScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.FinesScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MessManagerTheme
import com.example.ui.viewmodel.MessViewModel

object Routes {
    const val HOME = "home"
    const val MEMBERS = "members"
    const val ATTENDANCE = "attendance"
    const val EXPENSES = "expenses"
    const val MORE = "more"
    const val MEMBER_DETAIL = "member_detail/{memberId}"
    const val FINES = "fines"
    const val DUTIES = "duties"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"

    fun memberDetail(memberId: Long) = "member_detail/$memberId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val BOTTOM_TABS = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(Routes.MEMBERS, "Members", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_members"),
    BottomTab(Routes.ATTENDANCE, "Attendance", Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable, "nav_attendance"),
    BottomTab(Routes.EXPENSES, "Expenses", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_expenses"),
    BottomTab(Routes.MORE, "More", Icons.Filled.Menu, Icons.Outlined.Menu, "nav_more")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MessViewModel = viewModel()
            MessManagerApp(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessManagerApp(viewModel: MessViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val darkTheme = when (uiState.settings.themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    MessManagerTheme(darkTheme = darkTheme) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        val isTopLevelTab = BOTTOM_TABS.any { it.route == currentRoute }

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (isTopLevelTab) {
                        val title = when (currentRoute) {
                            Routes.HOME -> uiState.settings.messName
                            Routes.MEMBERS -> "Members"
                            Routes.ATTENDANCE -> "Daily Attendance"
                            Routes.EXPENSES -> "Mess Expenses"
                            Routes.MORE -> "More Tools"
                            else -> "Mess Manager"
                        }
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevelTab && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            BOTTOM_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevelTab && useNavRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            BOTTOM_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME,
                            modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()
                        ) {
                            composable(Routes.HOME) {
                                DashboardScreen(
                                    uiState = uiState,
                                    onNavigateMembers = { navigateTopLevel(Routes.MEMBERS) },
                                    onNavigateAttendance = { navigateTopLevel(Routes.ATTENDANCE) },
                                    onNavigateFines = { navController.navigate(Routes.FINES) },
                                    onNavigateDuties = { navController.navigate(Routes.DUTIES) },
                                    onNavigateExpenses = { navigateTopLevel(Routes.EXPENSES) },
                                    onNavigateReports = { navController.navigate(Routes.REPORTS) },
                                    onNavigateSettings = { navController.navigate(Routes.SETTINGS) },
                                    onAddDeposit = viewModel::addDeposit,
                                    onMarkDutyCompleted = { id ->
                                        viewModel.updateDutyStatus(id, com.example.data.local.entity.DutyEntity.STATUS_COMPLETED)
                                    }
                                )
                            }

                            composable(Routes.MEMBERS) {
                                MembersScreen(
                                    uiState = uiState,
                                    onOpenMemberDetail = { id -> navController.navigate(Routes.memberDetail(id)) },
                                    onAddMember = viewModel::addMember,
                                    onAddDeposit = viewModel::addDeposit
                                )
                            }

                            composable(Routes.ATTENDANCE) {
                                AttendanceScreen(
                                    uiState = uiState,
                                    onSaveAttendance = viewModel::saveDailyAttendance,
                                    onNavigateMembers = { navigateTopLevel(Routes.MEMBERS) }
                                )
                            }

                            composable(Routes.EXPENSES) {
                                ExpensesScreen(
                                    uiState = uiState,
                                    onAddExpense = viewModel::addExpense,
                                    onUpdateExpense = viewModel::updateExpense,
                                    onReverseExpense = viewModel::reverseExpense
                                )
                            }

                            composable(Routes.MORE) {
                                MoreScreen(
                                    uiState = uiState,
                                    onNavigateFines = { navController.navigate(Routes.FINES) },
                                    onNavigateDuties = { navController.navigate(Routes.DUTIES) },
                                    onNavigateReports = { navController.navigate(Routes.REPORTS) },
                                    onNavigateSettings = { navController.navigate(Routes.SETTINGS) }
                                )
                            }

                            composable(
                                route = Routes.MEMBER_DETAIL,
                                arguments = listOf(navArgument("memberId") { type = NavType.LongType })
                            ) { entry ->
                                val memberId = entry.arguments?.getLong("memberId") ?: 0L
                                MemberDetailScreen(
                                    memberId = memberId,
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onUpdateMember = viewModel::updateMember,
                                    onToggleActive = viewModel::setMemberActive,
                                    onAddDeposit = viewModel::addDeposit,
                                    onUpdateDeposit = viewModel::updateDeposit,
                                    onReverseDeposit = viewModel::reverseDeposit,
                                    onApplyFine = { mId, catId, catName, amt, date, desc, note ->
                                        viewModel.applyFine(mId, catId, catName, amt, date, desc, note = note)
                                    },
                                    onUpdateFine = viewModel::updateFine,
                                    onReverseFine = viewModel::reverseFine,
                                    onAddAdjustment = viewModel::addAdjustment,
                                    onReverseAdjustment = viewModel::reverseAdjustment,
                                    onExportPdf = viewModel::exportPdfToUri,
                                    onExportCsv = viewModel::exportCsvToUri,
                                    onExportExcel = viewModel::exportExcelToUri
                                )
                            }

                            composable(Routes.FINES) {
                                FinesScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onApplyFine = { mId, catId, catName, amt, date, desc, note ->
                                        viewModel.applyFine(mId, catId, catName, amt, date, desc, note = note)
                                    },
                                    onUpdateFine = viewModel::updateFine,
                                    onReverseFine = viewModel::reverseFine,
                                    onAddCategory = viewModel::addFineCategory,
                                    onUpdateCategory = viewModel::updateFineCategory
                                )
                            }

                            composable(Routes.DUTIES) {
                                DutiesScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onAssignDuty = viewModel::assignDuty,
                                    onRotateDuties = viewModel::rotateDuties,
                                    onUpdateDutyStatus = viewModel::updateDutyStatus,
                                    onDeleteDuty = viewModel::deleteDuty,
                                    onApplyFineForDuty = { mId, catId, catName, amt, date, desc, dutyId, dutyTitle, note ->
                                        viewModel.applyFine(mId, catId, catName, amt, date, desc, dutyId, dutyTitle, note)
                                    }
                                )
                            }

                            composable(Routes.REPORTS) {
                                ReportsExportScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onExportExcel = viewModel::exportExcelToUri,
                                    onExportPdf = viewModel::exportPdfToUri,
                                    onExportCsv = viewModel::exportCsvToUri,
                                    onShareExport = viewModel::createShareIntentForExport
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    uiState = uiState,
                                    pendingBackupPreview = pendingBackupPreview,
                                    onBack = { navController.popBackStack() },
                                    onSaveSettings = viewModel::updateSettings,
                                    onNavigateFines = { navController.navigate(Routes.FINES) },
                                    onCreateBackup = viewModel::exportBackupToUri,
                                    onInspectBackup = viewModel::inspectBackupUri,
                                    onConfirmRestore = viewModel::confirmBackupRestore,
                                    onCancelRestore = viewModel::cancelBackupRestore
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
