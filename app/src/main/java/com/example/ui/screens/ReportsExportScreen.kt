package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingCalculator
import com.example.domain.MessDateUtils
import com.example.export.CsvDatasetType
import com.example.export.PdfReportType
import com.example.ui.components.DatePickerField
import com.example.ui.components.MessCard
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.MessUiState

private enum class ReportPeriodType(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    ALL_TIME("All-Time"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsExportScreen(
    uiState: MessUiState,
    onBack: () -> Unit,
    onExportExcel: (Uri, String, String?, String?, Long?) -> Unit,
    onExportPdf: (Uri, PdfReportType, String, String?, String?, Long?) -> Unit,
    onExportCsv: (Uri, CsvDatasetType, Long?, String?, String?) -> Unit,
    onShareExport: (
        format: String,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMemberId: Long?,
        pdfReportType: PdfReportType,
        csvDatasetType: CsvDatasetType,
        onIntentReady: (Intent) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var periodType by remember { mutableStateOf(ReportPeriodType.MONTHLY) }
    var selectedDate by remember { mutableStateOf(MessDateUtils.todayIso()) }
    var selectedMonth by remember { mutableStateOf(MessDateUtils.currentMonthPrefix()) }
    var customStart by remember { mutableStateOf(MessDateUtils.monthRange().first) }
    var customEnd by remember { mutableStateOf(MessDateUtils.todayIso()) }

    var selectedMemberId by remember { mutableStateOf<Long?>(null) } // null = All Members (Full Mess Report)
    var memberDropdownExpanded by remember { mutableStateOf(false) }

    var selectedPdfType by remember { mutableStateOf(PdfReportType.FULL_MESS) }
    var pdfTypeExpanded by remember { mutableStateOf(false) }

    var selectedCsvDataset by remember { mutableStateOf(CsvDatasetType.TRANSACTIONS) }
    var csvTypeExpanded by remember { mutableStateOf(false) }

    val (startDate, endDate, periodLabel) = remember(
        periodType, selectedDate, selectedMonth, customStart, customEnd
    ) {
        when (periodType) {
            ReportPeriodType.DAILY -> Triple(selectedDate, selectedDate, "Daily (${MessDateUtils.formatDisplayDate(selectedDate)})")
            ReportPeriodType.WEEKLY -> {
                val range = MessDateUtils.weekRange(selectedDate)
                Triple(range.first, range.second, "Weekly (${range.first} to ${range.second})")
            }
            ReportPeriodType.MONTHLY -> {
                val range = MessDateUtils.monthRange(selectedMonth)
                Triple(range.first, range.second, MessDateUtils.formatMonthLabel(selectedMonth))
            }
            ReportPeriodType.ALL_TIME -> Triple(null, null, "All-Time")
            ReportPeriodType.CUSTOM -> {
                val s = minOf(customStart, customEnd)
                val e = maxOf(customStart, customEnd)
                Triple(s, e, "Custom ($s to $e)")
            }
        }
    }

    val selectedMember = remember(selectedMemberId, uiState.members) {
        selectedMemberId?.let { id -> uiState.members.find { it.id == id } }
    }

    val messReport = remember(
        periodLabel, uiState.members, uiState.deposits, uiState.attendance,
        uiState.fines, uiState.expenses, uiState.adjustments, uiState.settings, startDate, endDate
    ) {
        AccountingCalculator.calculateMessReport(
            periodLabel = periodLabel,
            members = uiState.members,
            deposits = uiState.deposits,
            attendance = uiState.attendance,
            fines = uiState.fines,
            expenses = uiState.expenses,
            adjustments = uiState.adjustments,
            settings = uiState.settings,
            startDate = startDate,
            endDate = endDate
        )
    }

    val memberReport = remember(
        selectedMember, uiState.deposits, uiState.attendance, uiState.fines, uiState.adjustments, startDate, endDate
    ) {
        selectedMember?.let {
            AccountingCalculator.calculateMemberSummary(
                member = it,
                deposits = uiState.deposits,
                attendance = uiState.attendance,
                fines = uiState.fines,
                adjustments = uiState.adjustments,
                startDate = startDate,
                endDate = endDate
            )
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        uri?.let { onExportExcel(it, periodLabel, startDate, endDate, selectedMemberId) }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { onExportPdf(it, selectedPdfType, periodLabel, startDate, endDate, selectedMemberId) }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { onExportCsv(it, selectedCsvDataset, selectedMemberId, startDate, endDate) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Reports & Exports") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Period & Scope Selector
            item {
                MessCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Report Scope & Period", style = MaterialTheme.typography.titleMedium)

                        ExposedDropdownMenuBox(
                            expanded = memberDropdownExpanded,
                            onExpandedChange = { memberDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedMember?.name ?: "All Members (Full Mess Report)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Scope") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberDropdownExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = memberDropdownExpanded,
                                onDismissRequest = { memberDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Members (Full Mess Report)") },
                                    onClick = {
                                        selectedMemberId = null
                                        if (selectedPdfType == PdfReportType.INDIVIDUAL_MEMBER) {
                                            selectedPdfType = PdfReportType.FULL_MESS
                                        }
                                        memberDropdownExpanded = false
                                    }
                                )
                                uiState.members.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.name}${if (!m.isActive) " (Inactive)" else ""}") },
                                        onClick = {
                                            selectedMemberId = m.id
                                            selectedPdfType = PdfReportType.INDIVIDUAL_MEMBER
                                            memberDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ReportPeriodType.entries) { p ->
                                FilterChip(
                                    selected = periodType == p,
                                    onClick = { periodType = p },
                                    label = { Text(p.label) }
                                )
                            }
                        }

                        when (periodType) {
                            ReportPeriodType.DAILY, ReportPeriodType.WEEKLY -> {
                                DatePickerField(
                                    label = if (periodType == ReportPeriodType.DAILY) "Date" else "Week Containing",
                                    isoDate = selectedDate,
                                    onDateSelected = { selectedDate = it }
                                )
                            }
                            ReportPeriodType.MONTHLY -> {
                                MonthNavigatorBar(yearMonth = selectedMonth, onMonthChange = { selectedMonth = it })
                            }
                            ReportPeriodType.CUSTOM -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DatePickerField(label = "From", isoDate = customStart, onDateSelected = { customStart = it }, modifier = Modifier.weight(1f))
                                    DatePickerField(label = "To", isoDate = customEnd, onDateSelected = { customEnd = it }, modifier = Modifier.weight(1f))
                                }
                            }
                            ReportPeriodType.ALL_TIME -> Unit
                        }
                    }
                }
            }

            // Live Report Summary Card
            item {
                MessCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (memberReport != null) {
                            Text("Individual Member Report • ${memberReport.member.name}", style = MaterialTheme.typography.titleMedium)
                            Text("Period: $periodLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider()
                            ReportLine("Opening Balance", MessDateUtils.formatTaka(memberReport.openingBalance))
                            ReportLine("Total Money Added", MessDateUtils.formatTaka(memberReport.totalDeposits), EmeraldSuccess)
                            ReportLine("Present Days", "${memberReport.totalPresentDays} days")
                            ReportLine("Absent Days", "${memberReport.totalAbsentDays} days")
                            ReportLine("Total Meal Charges", MessDateUtils.formatTaka(memberReport.totalMealCharges), CrimsonError)
                            ReportLine("Total Absence Fines", MessDateUtils.formatTaka(memberReport.totalAbsenceFines), CrimsonError)
                            ReportLine("Total Additional Fines", MessDateUtils.formatTaka(memberReport.totalAdditionalFines), CrimsonError)
                            ReportLine("Total Fines", MessDateUtils.formatTaka(memberReport.totalFines), CrimsonError)
                            ReportLine("Total Charges", MessDateUtils.formatTaka(memberReport.totalCharges), CrimsonError)
                            ReportLine("Adjustments & Credits", MessDateUtils.formatTaka(memberReport.totalCredits + memberReport.totalAdjustments))
                            HorizontalDivider()
                            ReportLine(
                                "Closing Balance",
                                MessDateUtils.formatTaka(memberReport.availableBalance),
                                if (memberReport.availableBalance >= 0) EmeraldSuccess else CrimsonError,
                                bold = true
                            )
                        } else {
                            Text("Full Mess Accounting Report", style = MaterialTheme.typography.titleMedium)
                            Text("Period: $periodLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider()
                            ReportLine("Total Active Members", "${messReport.totalActiveMembers} (${messReport.totalMembers} total)")
                            ReportLine("Total Money Deposited", MessDateUtils.formatTaka(messReport.totalDeposits), EmeraldSuccess)
                            ReportLine("Total Present / Absent Days", "${messReport.totalPresentDays} P / ${messReport.totalAbsentDays} A")
                            ReportLine("Total Meal Charges", MessDateUtils.formatTaka(messReport.totalMealCharges))
                            ReportLine("Total Absence Fines", MessDateUtils.formatTaka(messReport.totalAbsenceFines))
                            ReportLine("Total Additional Fines", MessDateUtils.formatTaka(messReport.totalAdditionalFines))
                            ReportLine("Total Fines", MessDateUtils.formatTaka(messReport.totalFines))
                            ReportLine("Total Member Charges", MessDateUtils.formatTaka(messReport.totalMemberCharges))
                            ReportLine("Total Mess Expenses", MessDateUtils.formatTaka(messReport.totalExpenses), CrimsonError)
                            HorizontalDivider()
                            ReportLine("Total Member Balances", MessDateUtils.formatTaka(messReport.totalMemberBalances))
                            ReportLine("Outstanding Negative Balances", MessDateUtils.formatTaka(messReport.totalOutstandingNegativeBalances), CrimsonError)
                            ReportLine(
                                "Actual Recorded Mess Cash",
                                MessDateUtils.formatTaka(messReport.actualMessCashBalance),
                                if (messReport.actualMessCashBalance >= 0) EmeraldSuccess else CrimsonError,
                                bold = true
                            )
                        }
                    }
                }
            }

            // Export System: Excel (.xlsx)
            item {
                MessCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = EmeraldSuccess)
                            Spacer(Modifier.width(8.dp))
                            Text("Excel Workbook (.xlsx)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Includes 9 structured sheets: Dashboard Summary, Member Balances, Deposit History, Daily Attendance, Meal Charges, Fine History, Duty History, Expense History, and Monthly Summary.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { xlsxLauncher.launch("mess_report_${MessDateUtils.todayIso()}.xlsx") },
                                modifier = Modifier.weight(1f).testTag("export_excel_button")
                            ) {
                                Text("Save .xlsx")
                            }
                            OutlinedButton(
                                onClick = {
                                    onShareExport("xlsx", periodLabel, startDate, endDate, selectedMemberId, selectedPdfType, selectedCsvDataset) { intent ->
                                        context.startActivity(intent)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Excel", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Export System: PDF
            item {
                MessCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = CrimsonError)
                            Spacer(Modifier.width(8.dp))
                            Text("Printable PDF Report", style = MaterialTheme.typography.titleMedium)
                        }
                        ExposedDropdownMenuBox(
                            expanded = pdfTypeExpanded,
                            onExpandedChange = { pdfTypeExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedPdfType.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("PDF Report Template") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pdfTypeExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = pdfTypeExpanded, onDismissRequest = { pdfTypeExpanded = false }) {
                                PdfReportType.entries.forEach { t ->
                                    DropdownMenuItem(text = { Text(t.label) }, onClick = { selectedPdfType = t; pdfTypeExpanded = false })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { pdfLauncher.launch("mess_${selectedPdfType.name.lowercase()}_${MessDateUtils.todayIso()}.pdf") },
                                modifier = Modifier.weight(1f).testTag("export_pdf_button")
                            ) {
                                Text("Save PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    onShareExport("pdf", periodLabel, startDate, endDate, selectedMemberId, selectedPdfType, selectedCsvDataset) { intent ->
                                        context.startActivity(intent)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share PDF", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Export System: CSV
            item {
                MessCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("CSV Dataset Export", style = MaterialTheme.typography.titleMedium)
                        }
                        ExposedDropdownMenuBox(
                            expanded = csvTypeExpanded,
                            onExpandedChange = { csvTypeExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedCsvDataset.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Dataset") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = csvTypeExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = csvTypeExpanded, onDismissRequest = { csvTypeExpanded = false }) {
                                CsvDatasetType.entries.forEach { t ->
                                    DropdownMenuItem(text = { Text(t.label) }, onClick = { selectedCsvDataset = t; csvTypeExpanded = false })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { csvLauncher.launch("mess_${selectedCsvDataset.name.lowercase()}_${MessDateUtils.todayIso()}.csv") },
                                modifier = Modifier.weight(1f).testTag("export_csv_button")
                            ) {
                                Text("Save CSV")
                            }
                            OutlinedButton(
                                onClick = {
                                    onShareExport("csv", periodLabel, startDate, endDate, selectedMemberId, selectedPdfType, selectedCsvDataset) { intent ->
                                        context.startActivity(intent)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share CSV", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMonoFontFamily),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = color
        )
    }
}
