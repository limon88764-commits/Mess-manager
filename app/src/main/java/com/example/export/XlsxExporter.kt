package com.example.export

import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.DutyEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.AccountingCalculator
import com.example.domain.MessDateUtils
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class XlsxCell {
    data class Str(val value: String) : XlsxCell()
    data class Num(val value: Double) : XlsxCell()
}

data class XlsxSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<XlsxCell>>
)

object XlsxExporter {

    fun exportWorkbook(
        outputStream: OutputStream,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMemberId: Long?,
        members: List<MemberEntity>,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        duties: List<DutyEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<AdjustmentEntity>,
        settings: AppSettingsEntity
    ) {
        val memberMap = members.associateBy { it.id }
        val filteredMembers = if (selectedMemberId != null) {
            members.filter { it.id == selectedMemberId }
        } else {
            members
        }

        val messReport = AccountingCalculator.calculateMessReport(
            periodLabel = periodLabel,
            members = filteredMembers,
            deposits = deposits,
            attendance = attendance,
            fines = fines,
            expenses = expenses,
            adjustments = adjustments,
            settings = settings,
            startDate = startDate,
            endDate = endDate
        )

        val pDeposits = deposits.filter {
            (selectedMemberId == null || it.memberId == selectedMemberId) &&
                MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
        val pAttendance = attendance.filter {
            (selectedMemberId == null || it.memberId == selectedMemberId) &&
                MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
        val pFines = fines.filter {
            (selectedMemberId == null || it.memberId == selectedMemberId) &&
                MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
        val pDuties = duties.filter {
            (selectedMemberId == null || it.assignedMemberId == selectedMemberId) &&
                MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
        val pExpenses = expenses.filter {
            MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }

        // Sheet 1: Dashboard Summary
        val sheet1 = XlsxSheet(
            name = "Dashboard Summary",
            headers = listOf("Metric", "Value", "Notes"),
            rows = listOf(
                listOf(XlsxCell.Str("Mess Name"), XlsxCell.Str(settings.messName), XlsxCell.Str("Generated ${MessDateUtils.todayIso()}")),
                listOf(XlsxCell.Str("Reporting Period"), XlsxCell.Str(periodLabel), XlsxCell.Str("${startDate ?: "All"} to ${endDate ?: "Present"}")),
                listOf(XlsxCell.Str("Active Members"), XlsxCell.Num(messReport.totalActiveMembers.toDouble()), XlsxCell.Str("Total members: ${messReport.totalMembers}")),
                listOf(XlsxCell.Str("Total Opening Balances (BDT)"), XlsxCell.Num(messReport.totalOpeningBalances), XlsxCell.Str("Starting member balances")),
                listOf(XlsxCell.Str("Total Deposits (BDT)"), XlsxCell.Num(messReport.totalDeposits), XlsxCell.Str("Active deposits in period")),
                listOf(XlsxCell.Str("Total Present Days"), XlsxCell.Num(messReport.totalPresentDays.toDouble()), XlsxCell.Str("Across selected members")),
                listOf(XlsxCell.Str("Total Absent Days"), XlsxCell.Num(messReport.totalAbsentDays.toDouble()), XlsxCell.Str("Across selected members")),
                listOf(XlsxCell.Str("Total Meal Charges (BDT)"), XlsxCell.Num(messReport.totalMealCharges), XlsxCell.Str("Default rate: ${settings.defaultMealCharge}")),
                listOf(XlsxCell.Str("Total Absence Fines (BDT)"), XlsxCell.Num(messReport.totalAbsenceFines), XlsxCell.Str("Default fine: ${settings.defaultAbsenceFine}")),
                listOf(XlsxCell.Str("Total Additional Fines (BDT)"), XlsxCell.Num(messReport.totalAdditionalFines), XlsxCell.Str("Custom/duty fines")),
                listOf(XlsxCell.Str("Total Other Charges (BDT)"), XlsxCell.Num(messReport.totalOtherCharges), XlsxCell.Str("Non-meal member charges")),
                listOf(XlsxCell.Str("Total Member Balances (BDT)"), XlsxCell.Num(messReport.totalMemberBalances), XlsxCell.Str("Closing sum of member accounts")),
                listOf(XlsxCell.Str("Outstanding Negative Balances (BDT)"), XlsxCell.Num(messReport.totalOutstandingNegativeBalances), XlsxCell.Str("Total owed by members")),
                listOf(XlsxCell.Str("Total Mess Expenses (BDT)"), XlsxCell.Num(messReport.totalExpenses), XlsxCell.Str("Separate from member balances")),
                listOf(XlsxCell.Str("Actual Mess Cash Balance (BDT)"), XlsxCell.Num(messReport.actualMessCashBalance), XlsxCell.Str("Initial Cash + Opening + Deposits - Expenses"))
            )
        )

        // Sheet 2: Member Balances
        val sheet2 = XlsxSheet(
            name = "Member Balances",
            headers = listOf(
                "Member ID", "Name", "Phone", "Status", "Opening Balance",
                "Total Deposits", "Credits", "Present Days", "Absent Days",
                "Meal Charges", "Absence Fines", "Additional Fines", "Other Charges",
                "Adjustments", "Closing Available Balance"
            ),
            rows = filteredMembers.map { m ->
                val s = AccountingCalculator.calculateMemberSummary(
                    member = m,
                    deposits = deposits,
                    attendance = attendance,
                    fines = fines,
                    adjustments = adjustments,
                    startDate = startDate,
                    endDate = endDate
                )
                listOf(
                    XlsxCell.Num(m.id.toDouble()),
                    XlsxCell.Str(m.name),
                    XlsxCell.Str(m.phone),
                    XlsxCell.Str(if (m.isActive) "Active" else "Inactive"),
                    XlsxCell.Num(s.openingBalance),
                    XlsxCell.Num(s.totalDeposits),
                    XlsxCell.Num(s.totalCredits),
                    XlsxCell.Num(s.totalPresentDays.toDouble()),
                    XlsxCell.Num(s.totalAbsentDays.toDouble()),
                    XlsxCell.Num(s.totalMealCharges),
                    XlsxCell.Num(s.totalAbsenceFines),
                    XlsxCell.Num(s.totalAdditionalFines),
                    XlsxCell.Num(s.totalOtherCharges),
                    XlsxCell.Num(s.totalAdjustments),
                    XlsxCell.Num(s.availableBalance)
                )
            }
        )

        // Sheet 3: Deposit History
        val sheet3 = XlsxSheet(
            name = "Deposit History",
            headers = listOf("ID", "Date", "Member", "Amount (BDT)", "Note", "Status", "Reversal Reason"),
            rows = pDeposits.map { d ->
                listOf(
                    XlsxCell.Num(d.id.toDouble()),
                    XlsxCell.Str(d.date),
                    XlsxCell.Str(memberMap[d.memberId]?.name ?: "Member #${d.memberId}"),
                    XlsxCell.Num(d.amount),
                    XlsxCell.Str(d.note),
                    XlsxCell.Str(if (d.isReversed) "Reversed" else "Active"),
                    XlsxCell.Str(d.reversalReason.orEmpty())
                )
            }
        )

        // Sheet 4: Daily Attendance
        val sheet4 = XlsxSheet(
            name = "Daily Attendance",
            headers = listOf("ID", "Date", "Member", "Status", "Meal Charge (BDT)", "Absence Fine (BDT)", "Compact Code", "Note"),
            rows = pAttendance.map { a ->
                val code = if (a.status == AttendanceEntity.STATUS_PRESENT) {
                    "P${MessDateUtils.formatCompactAmount(a.mealCharge)}"
                } else {
                    "A${MessDateUtils.formatCompactAmount(a.absenceFine)}"
                }
                listOf(
                    XlsxCell.Num(a.id.toDouble()),
                    XlsxCell.Str(a.date),
                    XlsxCell.Str(memberMap[a.memberId]?.name ?: "Member #${a.memberId}"),
                    XlsxCell.Str(a.status),
                    XlsxCell.Num(a.mealCharge),
                    XlsxCell.Num(a.absenceFine),
                    XlsxCell.Str(code),
                    XlsxCell.Str(a.note)
                )
            }
        )

        // Sheet 5: Meal Charges
        val mealRows = pAttendance.filter { it.status == AttendanceEntity.STATUS_PRESENT }
        val sheet5 = XlsxSheet(
            name = "Meal Charges",
            headers = listOf("Attendance ID", "Date", "Member", "Meal Charge (BDT)", "Note"),
            rows = mealRows.map { a ->
                listOf(
                    XlsxCell.Num(a.id.toDouble()),
                    XlsxCell.Str(a.date),
                    XlsxCell.Str(memberMap[a.memberId]?.name ?: "Member #${a.memberId}"),
                    XlsxCell.Num(a.mealCharge),
                    XlsxCell.Str(a.note)
                )
            }
        )

        // Sheet 6: Fine History
        val sheet6 = XlsxSheet(
            name = "Fine History",
            headers = listOf("ID", "Date", "Member", "Category", "Amount (BDT)", "Description", "Related Duty", "Note", "Status"),
            rows = pFines.map { f ->
                listOf(
                    XlsxCell.Num(f.id.toDouble()),
                    XlsxCell.Str(f.date),
                    XlsxCell.Str(memberMap[f.memberId]?.name ?: "Member #${f.memberId}"),
                    XlsxCell.Str(f.categoryName),
                    XlsxCell.Num(f.amount),
                    XlsxCell.Str(f.description),
                    XlsxCell.Str(f.relatedDutyTitle.orEmpty()),
                    XlsxCell.Str(f.note),
                    XlsxCell.Str(if (f.isReversed) "Reversed" else "Active")
                )
            }
        )

        // Sheet 7: Duty History
        val sheet7 = XlsxSheet(
            name = "Duty History",
            headers = listOf("ID", "Date", "Duty Title", "Duty Type", "Assigned Member", "Status", "Fine Applied ID", "Note"),
            rows = pDuties.map { d ->
                listOf(
                    XlsxCell.Num(d.id.toDouble()),
                    XlsxCell.Str(d.date),
                    XlsxCell.Str(d.title),
                    XlsxCell.Str(d.dutyType),
                    XlsxCell.Str(d.assignedMemberName),
                    XlsxCell.Str(d.status),
                    XlsxCell.Str(d.fineAppliedId?.toString().orEmpty()),
                    XlsxCell.Str(d.note)
                )
            }
        )

        // Sheet 8: Expense History
        val sheet8 = XlsxSheet(
            name = "Expense History",
            headers = listOf("ID", "Date", "Category", "Description", "Amount (BDT)", "Note", "Receipt Attached", "Status"),
            rows = pExpenses.map { e ->
                listOf(
                    XlsxCell.Num(e.id.toDouble()),
                    XlsxCell.Str(e.date),
                    XlsxCell.Str(e.category),
                    XlsxCell.Str(e.description),
                    XlsxCell.Num(e.amount),
                    XlsxCell.Str(e.note),
                    XlsxCell.Str(if (e.receiptPath != null) "Yes" else "No"),
                    XlsxCell.Str(if (e.isReversed) "Reversed" else "Active")
                )
            }
        )

        // Sheet 9: Monthly Summary
        val monthlyRows = AccountingCalculator.buildMonthlySummaries(
            deposits = deposits.filter { selectedMemberId == null || it.memberId == selectedMemberId },
            attendance = attendance.filter { selectedMemberId == null || it.memberId == selectedMemberId },
            fines = fines.filter { selectedMemberId == null || it.memberId == selectedMemberId },
            expenses = expenses,
            adjustments = adjustments.filter { selectedMemberId == null || it.memberId == selectedMemberId }
        )
        val sheet9 = XlsxSheet(
            name = "Monthly Summary",
            headers = listOf(
                "Month", "Deposits (BDT)", "Present Days", "Absent Days",
                "Meal Charges (BDT)", "Absence Fines (BDT)", "Additional Fines (BDT)",
                "Other Charges (BDT)", "Mess Expenses (BDT)", "Net Cash Flow (BDT)"
            ),
            rows = monthlyRows.map { r ->
                listOf(
                    XlsxCell.Str(r.monthLabel),
                    XlsxCell.Num(r.deposits),
                    XlsxCell.Num(r.presentDays.toDouble()),
                    XlsxCell.Num(r.absentDays.toDouble()),
                    XlsxCell.Num(r.mealCharges),
                    XlsxCell.Num(r.absenceFines),
                    XlsxCell.Num(r.additionalFines),
                    XlsxCell.Num(r.otherCharges),
                    XlsxCell.Num(r.expenses),
                    XlsxCell.Num(r.netCashFlow)
                )
            }
        )

        writeXlsxZip(
            outputStream = outputStream,
            sheets = listOf(sheet1, sheet2, sheet3, sheet4, sheet5, sheet6, sheet7, sheet8, sheet9)
        )
    }

    internal fun writeXlsxZip(outputStream: OutputStream, sheets: List<XlsxSheet>) {
        ZipOutputStream(outputStream).use { zip ->
            // 1. [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            val sheetOverrides = sheets.indices.joinToString("\n") { i ->
                """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$sheetOverrides
</Types>""".toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // 2. _rels/.rels
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // 3. xl/workbook.xml
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            val sheetTags = sheets.mapIndexed { i, sheet ->
                val safeName = xmlEscape(sheet.name.take(31))
                """    <sheet name="$safeName" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("\n")
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetTags
  </sheets>
</workbook>""".toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // 4. xl/_rels/workbook.xml.rels
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            val relTags = sheets.indices.joinToString("\n") { i ->
                """  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$relTags
  <Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""".toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // 5. xl/styles.xml (style 0 = normal, style 1 = purple header with white bold text)
            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF5B21B6"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>""".toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // 6. xl/worksheets/sheetN.xml
            sheets.forEachIndexed { index, sheet ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet${index + 1}.xml"))
                zip.write(buildSheetXml(sheet).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    private fun buildSheetXml(sheet: XlsxSheet): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.append("""<cols>""")
        sheet.headers.indices.forEach { col ->
            sb.append("""<col min="${col + 1}" max="${col + 1}" width="18" customWidth="1"/>""")
        }
        sb.append("""</cols>""")
        sb.append("""<sheetData>""")

        // Header row (r=1)
        sb.append("""<row r="1">""")
        sheet.headers.forEachIndexed { colIdx, title ->
            val ref = "${colLetter(colIdx)}1"
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t>${xmlEscape(title)}</t></is></c>""")
        }
        sb.append("""</row>""")

        // Data rows
        sheet.rows.forEachIndexed { rowIdx, row ->
            val rNum = rowIdx + 2
            sb.append("""<row r="$rNum">""")
            row.forEachIndexed { colIdx, cell ->
                val ref = "${colLetter(colIdx)}$rNum"
                when (cell) {
                    is XlsxCell.Str -> {
                        sb.append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cell.value)}</t></is></c>""")
                    }
                    is XlsxCell.Num -> {
                        val safeNum = if (cell.value.isNaN() || cell.value.isInfinite()) 0.0 else cell.value
                        sb.append("""<c r="$ref"><v>$safeNum</v></c>""")
                    }
                }
            }
            sb.append("""</row>""")
        }

        sb.append("""</sheetData></worksheet>""")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.append(('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
            }
        }
        return sb.toString()
    }
}
