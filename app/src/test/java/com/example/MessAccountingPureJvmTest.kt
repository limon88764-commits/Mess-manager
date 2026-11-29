package com.example

import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.AccountingCalculator
import com.example.domain.MessDateUtils
import com.example.export.CsvDatasetType
import com.example.export.CsvExporter
import com.example.export.XlsxExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class MessAccountingPureJvmTest {

    @Test
    fun `taka formatting and date utilities work accurately`() {
        assertEquals("৳1,650", MessDateUtils.formatTaka(1650.0))
        assertEquals("-৳150.50", MessDateUtils.formatTaka(-150.5))
        assertEquals("2026-11-01" to "2026-11-30", MessDateUtils.monthRange("2026-11"))
        assertEquals(30, MessDateUtils.daysInMonth("2026-11").size)
    }

    @Test
    fun `member running balance and monthly summaries compute exact values`() {
        val m = MemberEntity(id = 1, name = "Kamal", openingBalance = 500.0, joinedDate = "2026-11-01")
        val deposits = listOf(
            DepositEntity(id = 1, memberId = 1, amount = 2000.0, date = "2026-11-05", note = "Cash"),
            DepositEntity(id = 2, memberId = 1, amount = 300.0, date = "2026-11-06", note = "Error", isReversed = true)
        )
        val attendance = (1..20).map { d ->
            AttendanceEntity(
                id = d.toLong(),
                memberId = 1,
                date = "2026-11-${d.toString().padStart(2, '0')}",
                status = AttendanceEntity.STATUS_PRESENT,
                mealCharge = 35.0,
                absenceFine = 0.0
            )
        } + (21..30).map { d ->
            AttendanceEntity(
                id = d.toLong(),
                memberId = 1,
                date = "2026-11-${d.toString().padStart(2, '0')}",
                status = AttendanceEntity.STATUS_ABSENT,
                mealCharge = 0.0,
                absenceFine = 10.0
            )
        }
        val fines = listOf(
            FineEntity(id = 1, memberId = 1, categoryName = "Other violations", amount = 50.0, date = "2026-11-10", description = "Late")
        )
        val adjustments = listOf(
            AdjustmentEntity(id = 1, memberId = 1, type = AdjustmentEntity.TYPE_CREDIT, amount = 100.0, date = "2026-11-12", description = "Bonus"),
            AdjustmentEntity(id = 2, memberId = 1, type = AdjustmentEntity.TYPE_OTHER_CHARGE, amount = 100.0, date = "2026-11-13", description = "Gas fee")
        )
        val expenses = listOf(
            ExpenseEntity(id = 1, category = "Rice", amount = 1500.0, date = "2026-11-03", description = "Rice sack")
        )

        val summary = AccountingCalculator.calculateMemberSummary(m, deposits, attendance, fines, adjustments)
        assertEquals(1650.0, summary.availableBalance, 0.01)

        val monthly = AccountingCalculator.buildMonthlySummaries(deposits, attendance, fines, expenses, adjustments)
        assertEquals(1, monthly.size)
        assertEquals(2000.0, monthly.first().deposits, 0.01)
        assertEquals(700.0, monthly.first().mealCharges, 0.01)
        assertEquals(100.0, monthly.first().absenceFines, 0.01)
        assertEquals(50.0, monthly.first().additionalFines, 0.01)
        assertEquals(1500.0, monthly.first().expenses, 0.01)
        assertEquals(500.0, monthly.first().netCashFlow, 0.01)

        val xlsxOut = ByteArrayOutputStream()
        XlsxExporter.exportWorkbook(
            xlsxOut, "November 2026", null, null, null,
            listOf(m), deposits, attendance, fines, emptyList(), expenses, adjustments, AppSettingsEntity()
        )
        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries.add(e.name)
                e = zis.nextEntry
            }
        }
        assertEquals(9, entries.count { it.startsWith("xl/worksheets/sheet") })

        val csvOut = ByteArrayOutputStream()
        CsvExporter.exportCsv(
            csvOut, CsvDatasetType.TRANSACTIONS, 1L, null, null,
            listOf(m), deposits, attendance, fines, expenses, adjustments
        )
        assertTrue(csvOut.toString(Charsets.UTF_8.name()).contains("Kamal"))
    }
}
