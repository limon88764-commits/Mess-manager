package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.AccountingCalculator
import com.example.domain.MessDateUtils
import java.io.OutputStream

enum class PdfReportType(val label: String) {
    INDIVIDUAL_MEMBER("Individual Member Statement"),
    FULL_MESS("Full Mess Report"),
    MONTHLY_ACCOUNTING("Monthly Accounting Report"),
    DAILY_ATTENDANCE("Daily Attendance Report"),
    FINE_HISTORY("Fine History Report")
}

object PdfReportExporter {

    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    fun exportPdf(
        outputStream: OutputStream,
        reportType: PdfReportType,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMember: MemberEntity?,
        members: List<MemberEntity>,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<AdjustmentEntity>,
        settings: AppSettingsEntity
    ) {
        val pdf = PdfDocument()
        val state = PdfPageWriter(pdf, settings.messName, reportType.label, periodLabel)
        val memberMap = members.associateBy { it.id }

        try {
            when (reportType) {
                PdfReportType.INDIVIDUAL_MEMBER -> {
                    val target = selectedMember ?: members.firstOrNull()
                    if (target == null) {
                        state.drawParagraph("No member selected or available.")
                    } else {
                        val summary = AccountingCalculator.calculateMemberSummary(
                            member = target,
                            deposits = deposits,
                            attendance = attendance,
                            fines = fines,
                            adjustments = adjustments,
                            startDate = startDate,
                            endDate = endDate
                        )
                        state.drawSectionTitle("Member Information")
                        state.drawKeyValueRow("Member Name", target.name)
                        state.drawKeyValueRow("Phone", target.phone.ifBlank { "N/A" })
                        state.drawKeyValueRow("Status", if (target.isActive) "Active" else "Inactive")
                        state.drawKeyValueRow("Reporting Period", periodLabel)
                        state.addGap(8f)

                        state.drawSectionTitle("Financial Summary")
                        state.drawKeyValueRow("Opening Balance", MessDateUtils.formatTaka(summary.openingBalance))
                        state.drawKeyValueRow("Total Money Added (Deposits)", MessDateUtils.formatTaka(summary.totalDeposits))
                        state.drawKeyValueRow("Credits", MessDateUtils.formatTaka(summary.totalCredits))
                        state.drawKeyValueRow("Present Days / Absent Days", "${summary.totalPresentDays} P / ${summary.totalAbsentDays} A")
                        state.drawKeyValueRow("Total Meal Charges", MessDateUtils.formatTaka(summary.totalMealCharges))
                        state.drawKeyValueRow("Total Absence Fines", MessDateUtils.formatTaka(summary.totalAbsenceFines))
                        state.drawKeyValueRow("Total Additional Fines", MessDateUtils.formatTaka(summary.totalAdditionalFines))
                        state.drawKeyValueRow("Total Other Charges", MessDateUtils.formatTaka(summary.totalOtherCharges))
                        state.drawKeyValueRow("Manual Adjustments", MessDateUtils.formatTaka(summary.totalAdjustments))
                        state.drawKeyValueRow("Closing Available Balance", MessDateUtils.formatTaka(summary.availableBalance), highlight = true)
                        state.addGap(10f)

                        val daily = AccountingCalculator.buildDailyMemberRecords(
                            memberId = target.id,
                            attendance = attendance,
                            fines = fines,
                            startDate = startDate,
                            endDate = endDate
                        )
                        state.drawSectionTitle("Daily Records (${daily.size} days)")
                        state.drawTableHeader(listOf("Date" to 0.24f, "Code" to 0.24f, "Meal" to 0.16f, "Fines" to 0.18f, "Total" to 0.18f))
                        daily.forEach { d ->
                            state.drawTableRow(
                                listOf(
                                    d.date to 0.24f,
                                    d.compactCode to 0.24f,
                                    MessDateUtils.formatTaka(d.mealCharge) to 0.16f,
                                    MessDateUtils.formatTaka(d.absenceFine + d.additionalFinesTotal) to 0.18f,
                                    MessDateUtils.formatTaka(d.totalDayCharge) to 0.18f
                                )
                            )
                        }
                        state.addGap(10f)

                        val mDeposits = deposits.filter {
                            it.memberId == target.id && !it.isReversed &&
                                MessDateUtils.isWithinRange(it.date, startDate, endDate)
                        }
                        state.drawSectionTitle("Deposit History (${mDeposits.size})")
                        state.drawTableHeader(listOf("Date" to 0.25f, "Amount" to 0.25f, "Note" to 0.50f))
                        mDeposits.forEach { d ->
                            state.drawTableRow(listOf(d.date to 0.25f, MessDateUtils.formatTaka(d.amount) to 0.25f, d.note.ifBlank { "-" } to 0.50f))
                        }
                    }
                }

                PdfReportType.FULL_MESS -> {
                    val report = AccountingCalculator.calculateMessReport(
                        periodLabel = periodLabel,
                        members = members,
                        deposits = deposits,
                        attendance = attendance,
                        fines = fines,
                        expenses = expenses,
                        adjustments = adjustments,
                        settings = settings,
                        startDate = startDate,
                        endDate = endDate
                    )
                    state.drawSectionTitle("Mess Accounting Summary")
                    state.drawKeyValueRow("Active / Total Members", "${report.totalActiveMembers} / ${report.totalMembers}")
                    state.drawKeyValueRow("Total Money Deposited", MessDateUtils.formatTaka(report.totalDeposits))
                    state.drawKeyValueRow("Total Present / Absent Days", "${report.totalPresentDays} P / ${report.totalAbsentDays} A")
                    state.drawKeyValueRow("Total Meal Charges", MessDateUtils.formatTaka(report.totalMealCharges))
                    state.drawKeyValueRow("Total Absence Fines", MessDateUtils.formatTaka(report.totalAbsenceFines))
                    state.drawKeyValueRow("Total Additional Fines", MessDateUtils.formatTaka(report.totalAdditionalFines))
                    state.drawKeyValueRow("Total Member Charges", MessDateUtils.formatTaka(report.totalMemberCharges))
                    state.drawKeyValueRow("Total Mess Expenses", MessDateUtils.formatTaka(report.totalExpenses))
                    state.drawKeyValueRow("Total Member Balances", MessDateUtils.formatTaka(report.totalMemberBalances))
                    state.drawKeyValueRow("Outstanding Negative Balances", MessDateUtils.formatTaka(report.totalOutstandingNegativeBalances))
                    state.drawKeyValueRow("Actual Recorded Mess Cash", MessDateUtils.formatTaka(report.actualMessCashBalance), highlight = true)
                    state.addGap(10f)

                    state.drawSectionTitle("Member Closing Balances")
                    state.drawTableHeader(listOf("Member" to 0.30f, "Deposits" to 0.18f, "Meals" to 0.18f, "Fines" to 0.16f, "Balance" to 0.18f))
                    members.forEach { m ->
                        val s = AccountingCalculator.calculateMemberSummary(m, deposits, attendance, fines, adjustments, startDate, endDate)
                        state.drawTableRow(
                            listOf(
                                m.name to 0.30f,
                                MessDateUtils.formatTaka(s.totalDeposits) to 0.18f,
                                MessDateUtils.formatTaka(s.totalMealCharges) to 0.18f,
                                MessDateUtils.formatTaka(s.totalFines) to 0.16f,
                                MessDateUtils.formatTaka(s.availableBalance) to 0.18f
                            )
                        )
                    }
                }

                PdfReportType.MONTHLY_ACCOUNTING -> {
                    val monthly = AccountingCalculator.buildMonthlySummaries(deposits, attendance, fines, expenses, adjustments)
                    state.drawSectionTitle("Monthly Accounting Breakdown")
                    state.drawTableHeader(
                        listOf(
                            "Month" to 0.22f,
                            "Deposits" to 0.16f,
                            "Meals" to 0.16f,
                            "Fines" to 0.15f,
                            "Expenses" to 0.16f,
                            "Net Cash" to 0.15f
                        )
                    )
                    monthly.forEach { r ->
                        state.drawTableRow(
                            listOf(
                                r.monthLabel to 0.22f,
                                MessDateUtils.formatTaka(r.deposits) to 0.16f,
                                MessDateUtils.formatTaka(r.mealCharges) to 0.16f,
                                MessDateUtils.formatTaka(r.totalFines) to 0.15f,
                                MessDateUtils.formatTaka(r.expenses) to 0.16f,
                                MessDateUtils.formatTaka(r.netCashFlow) to 0.15f
                            )
                        )
                    }
                    state.addGap(10f)
                    val pExpenses = expenses.filter { !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
                    state.drawSectionTitle("Mess Expenses in Period (${pExpenses.size})")
                    state.drawTableHeader(listOf("Date" to 0.20f, "Category" to 0.25f, "Description" to 0.35f, "Amount" to 0.20f))
                    pExpenses.forEach { e ->
                        state.drawTableRow(
                            listOf(e.date to 0.20f, e.category to 0.25f, e.description to 0.35f, MessDateUtils.formatTaka(e.amount) to 0.20f)
                        )
                    }
                }

                PdfReportType.DAILY_ATTENDANCE -> {
                    val pAtt = attendance.filter {
                        (selectedMember == null || it.memberId == selectedMember.id) &&
                            MessDateUtils.isWithinRange(it.date, startDate, endDate)
                    }
                    state.drawSectionTitle("Daily Attendance Log (${pAtt.size} records)")
                    state.drawTableHeader(listOf("Date" to 0.20f, "Member" to 0.30f, "Status" to 0.16f, "Meal" to 0.17f, "Abs Fine" to 0.17f))
                    pAtt.forEach { a ->
                        state.drawTableRow(
                            listOf(
                                a.date to 0.20f,
                                (memberMap[a.memberId]?.name ?: "#${a.memberId}") to 0.30f,
                                a.status to 0.16f,
                                MessDateUtils.formatTaka(a.mealCharge) to 0.17f,
                                MessDateUtils.formatTaka(a.absenceFine) to 0.17f
                            )
                        )
                    }
                }

                PdfReportType.FINE_HISTORY -> {
                    val pFines = fines.filter {
                        !it.isReversed &&
                            (selectedMember == null || it.memberId == selectedMember.id) &&
                            MessDateUtils.isWithinRange(it.date, startDate, endDate)
                    }
                    state.drawSectionTitle("Fine History (${pFines.size} fines | Total ${MessDateUtils.formatTaka(pFines.sumOf { it.amount })})")
                    state.drawTableHeader(listOf("Date" to 0.18f, "Member" to 0.22f, "Category" to 0.24f, "Description" to 0.22f, "Amount" to 0.14f))
                    pFines.forEach { f ->
                        state.drawTableRow(
                            listOf(
                                f.date to 0.18f,
                                (memberMap[f.memberId]?.name ?: "#${f.memberId}") to 0.22f,
                                f.categoryName to 0.24f,
                                f.description to 0.22f,
                                MessDateUtils.formatTaka(f.amount) to 0.14f
                            )
                        )
                    }
                }
            }
            state.finish()
            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }

    private class PdfPageWriter(
        private val pdf: PdfDocument,
        private val messName: String,
        private val reportTitle: String,
        private val periodLabel: String
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = 0f

        private val headerBgPaint = Paint().apply { color = Color.parseColor("#5B21B6") }
        private val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#EDE9FE") }
        private val rowDividerPaint = Paint().apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 0.8f
        }
        private val highlightBgPaint = Paint().apply { color = Color.parseColor("#F5F3FF") }

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDE9FE")
            textSize = 10.5f
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4C1D95")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 10f
        }
        private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4C1D95")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 9.5f
        }
        private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 8.5f
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            currentPage?.let { page ->
                drawFooter()
                pdf.finishPage(page)
            }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = pdf.startPage(info)
            currentPage = page
            canvas = page.canvas

            // Draw branded purple header banner on page 1, compact banner on subsequent pages
            val c = canvas!!
            if (pageNumber == 1) {
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 76f, headerBgPaint)
                c.drawText(messName, MARGIN, 30f, titlePaint)
                c.drawText("$reportTitle  •  $periodLabel", MARGIN, 52f, subTitlePaint)
                y = 98f
            } else {
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 40f, headerBgPaint)
                c.drawText("$messName — $reportTitle (cont.)", MARGIN, 25f, subTitlePaint)
                y = 60f
            }
        }

        private fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 44f) {
                startNewPage()
            }
        }

        private fun drawFooter() {
            val c = canvas ?: return
            c.drawText("Generated by Mess Manager on ${MessDateUtils.todayIso()}  •  Page $pageNumber", MARGIN, PAGE_HEIGHT - 18f, footerPaint)
        }

        fun addGap(gap: Float) {
            y += gap
        }

        fun drawParagraph(text: String) {
            ensureSpace(18f)
            canvas?.drawText(text, MARGIN, y, labelPaint)
            y += 16f
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(26f)
            canvas?.drawText(title, MARGIN, y, sectionPaint)
            y += 6f
            canvas?.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, rowDividerPaint)
            y += 14f
        }

        fun drawKeyValueRow(label: String, value: String, highlight: Boolean = false) {
            ensureSpace(18f)
            val c = canvas ?: return
            if (highlight) {
                c.drawRect(MARGIN, y - 12f, MARGIN + CONTENT_WIDTH, y + 6f, highlightBgPaint)
            }
            c.drawText(label, MARGIN + 4f, y, if (highlight) boldPaint else labelPaint)
            val valWidth = boldPaint.measureText(value)
            c.drawText(value, MARGIN + CONTENT_WIDTH - valWidth - 4f, y, boldPaint)
            y += 17f
        }

        fun drawTableHeader(columns: List<Pair<String, Float>>) {
            ensureSpace(22f)
            val c = canvas ?: return
            c.drawRect(MARGIN, y - 12f, MARGIN + CONTENT_WIDTH, y + 6f, tableHeaderBgPaint)
            var x = MARGIN + 4f
            columns.forEach { (title, weight) ->
                val colW = CONTENT_WIDTH * weight
                c.drawText(fitText(title, colW - 6f, tableHeaderTextPaint), x, y, tableHeaderTextPaint)
                x += colW
            }
            y += 18f
        }

        fun drawTableRow(columns: List<Pair<String, Float>>) {
            ensureSpace(17f)
            val c = canvas ?: return
            var x = MARGIN + 4f
            columns.forEach { (text, weight) ->
                val colW = CONTENT_WIDTH * weight
                c.drawText(fitText(text, colW - 6f, cellPaint), x, y, cellPaint)
                x += colW
            }
            c.drawLine(MARGIN, y + 4f, MARGIN + CONTENT_WIDTH, y + 4f, rowDividerPaint)
            y += 16f
        }

        private fun fitText(text: String, maxWidth: Float, paint: Paint): String {
            if (paint.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
                end--
            }
            return text.substring(0, end) + "…"
        }

        fun finish() {
            currentPage?.let { page ->
                drawFooter()
                pdf.finishPage(page)
            }
            currentPage = null
        }
    }
}
