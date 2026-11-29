package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MessDatabase
import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DutyEntity
import com.example.data.repository.AttendanceEntryInput
import com.example.data.repository.MessRepository
import com.example.domain.AccountingCalculator
import com.example.export.BackupManager
import com.example.export.BackupValidationResult
import com.example.export.CsvDatasetType
import com.example.export.CsvExporter
import com.example.export.PdfReportExporter
import com.example.export.PdfReportType
import com.example.export.XlsxExporter
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessAccountingAndPersistenceTest {

    private lateinit var context: Context
    private lateinit var db: MessDatabase
    private lateinit var repo: MessRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        MessDatabase.seedDefaults(db)
        repo = MessRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `member balance formula matches exact specification and preserves history on deactivate`() = runTest {
        // Opening: 500, Deposit: 2000, Meal: 700 (20 * 35), Absence Fine: 100 (10 * 10), Other Fine: 50 -> 1650
        val memberId = repo.addMember("Arif Hasan", "01711000000", openingBalance = 500.0, customMealRate = null, joinedDate = "2026-11-01")
        repo.addDeposit(memberId, 2000.0, "2026-11-02", "Monthly deposit")

        for (day in 1..20) {
            val d = "2026-11-${day.toString().padStart(2, '0')}"
            repo.saveDailyAttendance(
                d,
                listOf(AttendanceEntryInput(memberId, AttendanceEntity.STATUS_PRESENT, 35.0, 10.0))
            )
        }
        for (day in 21..30) {
            val d = "2026-11-${day.toString().padStart(2, '0')}"
            repo.saveDailyAttendance(
                d,
                listOf(AttendanceEntryInput(memberId, AttendanceEntity.STATUS_ABSENT, 35.0, 10.0))
            )
        }
        repo.applyFine(memberId, null, "Didn't do bazar", 50.0, "2026-11-15", "Missed morning bazar")

        // Recording a mess expense must NOT deduct from Arif's personal balance
        repo.addExpense("Rice", 1800.0, "2026-11-10", "25kg Miniket Rice")

        // Deactivate Arif and verify all historical records remain intact
        repo.setMemberActive(memberId, false)

        val member = db.memberDao().getMemberById(memberId)!!
        assertFalse(member.isActive)

        val summary = AccountingCalculator.calculateMemberSummary(
            member = member,
            deposits = repo.getAllDepositsOnce(),
            attendance = repo.getAllAttendanceOnce(),
            fines = repo.getAllFinesOnce(),
            adjustments = repo.getAllAdjustmentsOnce()
        )
        assertEquals(500.0, summary.openingBalance, 0.01)
        assertEquals(2000.0, summary.totalDeposits, 0.01)
        assertEquals(700.0, summary.totalMealCharges, 0.01)
        assertEquals(100.0, summary.totalAbsenceFines, 0.01)
        assertEquals(50.0, summary.totalAdditionalFines, 0.01)
        assertEquals(1650.0, summary.availableBalance, 0.01)

        // Check Mess Cash Balance separately: 500 opening + 2000 deposit - 1800 expense = 700
        val report = AccountingCalculator.calculateMessReport(
            periodLabel = "Nov 2026",
            members = repo.getAllMembersOnce(),
            deposits = repo.getAllDepositsOnce(),
            attendance = repo.getAllAttendanceOnce(),
            fines = repo.getAllFinesOnce(),
            expenses = repo.getAllExpensesOnce(),
            adjustments = repo.getAllAdjustmentsOnce(),
            settings = repo.getSettingsOnce()
        )
        assertEquals(700.0, report.actualMessCashBalance, 0.01)
        assertEquals(1650.0, report.totalMemberBalances, 0.01)
    }

    @Test
    fun `prevents duplicate daily attendance charges and preserves historical rates when settings change`() = runTest {
        val mId = repo.addMember("Nayeem", "", 0.0, null, "2026-11-01")
        // Save attendance twice on same date -> should update existing row, not duplicate
        repo.saveDailyAttendance("2026-11-05", listOf(AttendanceEntryInput(mId, AttendanceEntity.STATUS_PRESENT, 35.0, 10.0)))
        repo.saveDailyAttendance("2026-11-05", listOf(AttendanceEntryInput(mId, AttendanceEntity.STATUS_PRESENT, 40.0, 10.0)))

        val allAttendance = repo.getAllAttendanceOnce()
        assertEquals(1, allAttendance.size)
        assertEquals(40.0, allAttendance.first().mealCharge, 0.01)

        // Update settings to new rates -> previously saved row stays 40.0
        repo.updateSettings(AppSettingsEntity(defaultMealCharge = 55.0, defaultAbsenceFine = 20.0))
        val afterSettingsAttendance = repo.getAllAttendanceOnce()
        assertEquals(40.0, afterSettingsAttendance.first().mealCharge, 0.01)
    }

    @Test
    fun `compact daily codes combine attendance and multiple fines accurately`() = runTest {
        val mId = repo.addMember("Tanvir", "", 100.0, null, "2026-11-01")
        repo.saveDailyAttendance("2026-11-12", listOf(AttendanceEntryInput(mId, AttendanceEntity.STATUS_PRESENT, 35.0, 10.0)))
        repo.applyFine(mId, null, "Other violations", 10.0, "2026-11-12", "Late")
        repo.applyFine(mId, null, "Didn't clean kitchen", 50.0, "2026-11-12", "Kitchen dirty")

        val daily = AccountingCalculator.buildDailyMemberRecords(
            memberId = mId,
            attendance = repo.getAllAttendanceOnce(),
            fines = repo.getAllFinesOnce()
        )
        assertEquals(1, daily.size)
        assertEquals("P35 + F10 + F50", daily.first().compactCode)
        assertEquals(95.0, daily.first().totalDayCharge, 0.01)
    }

    @Test
    fun `duties rotate across members and marking missed does not auto-charge fine`() = runTest {
        val m1 = repo.addMember("Member A", "", 0.0, null)
        val m2 = repo.addMember("Member B", "", 0.0, null)
        val members = repo.getAllMembersOnce()

        repo.rotateDuties("Bazar duty", "Bazar duty", "2026-11-01", 4, members)
        val duties = repo.getAllDutiesOnce().sortedBy { it.date }
        assertEquals(4, duties.size)
        assertEquals(m1, duties[0].assignedMemberId)
        assertEquals(m2, duties[1].assignedMemberId)
        assertEquals(m1, duties[2].assignedMemberId)
        assertEquals(m2, duties[3].assignedMemberId)

        // Marking missed must NOT automatically insert any fine
        repo.updateDutyStatus(duties[0].id, DutyEntity.STATUS_MISSED)
        assertTrue(repo.getAllFinesOnce().isEmpty())
        assertNull(db.dutyDao().getDutyById(duties[0].id)?.fineAppliedId)
    }

    @Test
    fun `reversing deposit and adjusting credit updates running and final balances with audit log`() = runTest {
        val mId = repo.addMember("Siam", "", 200.0, null, "2026-11-01")
        val d1 = repo.addDeposit(mId, 1000.0, "2026-11-02", "First")
        val d2 = repo.addDeposit(mId, 500.0, "2026-11-03", "Mistake")
        repo.reverseDeposit(d2, "Duplicate entry")
        repo.addAdjustment(mId, AdjustmentEntity.TYPE_CREDIT, 100.0, "2026-11-04", "Refund")

        val member = db.memberDao().getMemberById(mId)!!
        val summary = AccountingCalculator.calculateMemberSummary(
            member, repo.getAllDepositsOnce(), repo.getAllAttendanceOnce(),
            repo.getAllFinesOnce(), repo.getAllAdjustmentsOnce()
        )
        assertEquals(1000.0, summary.totalDeposits, 0.01)
        assertEquals(1300.0, summary.availableBalance, 0.01)
        assertTrue(repo.getAllAuditLogsOnce().any { it.action == "REVERSE" && it.entityId == d1 + 1 })
    }

    @Test
    fun `excel pdf csv and backup restore roundtrip produce valid verified output`() = runTest {
        val mId = repo.addMember("Rafiq", "01800000000", 300.0, null, "2026-11-01")
        repo.addDeposit(mId, 1200.0, "2026-11-01", "Nov advance")
        repo.saveDailyAttendance("2026-11-01", listOf(AttendanceEntryInput(mId, AttendanceEntity.STATUS_PRESENT, 35.0, 10.0)))
        repo.applyFine(mId, null, "Didn't dispose of garbage", 20.0, "2026-11-01", "Garbage")
        repo.addExpense("Vegetables", 450.0, "2026-11-01", "Morning bazar")

        val members = repo.getAllMembersOnce()
        val deposits = repo.getAllDepositsOnce()
        val attendance = repo.getAllAttendanceOnce()
        val fines = repo.getAllFinesOnce()
        val duties = repo.getAllDutiesOnce()
        val expenses = repo.getAllExpensesOnce()
        val adjustments = repo.getAllAdjustmentsOnce()
        val settings = repo.getSettingsOnce()

        // 1. Excel (.xlsx) 9-sheet verification
        val xlsxOut = ByteArrayOutputStream()
        XlsxExporter.exportWorkbook(
            xlsxOut, "November 2026", null, null, null,
            members, deposits, attendance, fines, duties, expenses, adjustments, settings
        )
        val zipEntries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries.contains("xl/workbook.xml"))
        for (i in 1..9) {
            assertTrue("Missing sheet$i.xml", zipEntries.contains("xl/worksheets/sheet$i.xml"))
        }

        // 2. PDF verification
        val pdfOut = ByteArrayOutputStream()
        PdfReportExporter.exportPdf(
            pdfOut, PdfReportType.FULL_MESS, "November 2026", null, null, null,
            members, deposits, attendance, fines, expenses, adjustments, settings
        )
        val pdfHeader = pdfOut.toByteArray().copyOfRange(0, 4).toString(Charsets.US_ASCII)
        assertEquals("%PDF", pdfHeader)

        // 3. CSV verification
        val csvOut = ByteArrayOutputStream()
        CsvExporter.exportCsv(
            csvOut, CsvDatasetType.TRANSACTIONS, null, null, null,
            members, deposits, attendance, fines, expenses, adjustments
        )
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("Rafiq"))
        assertTrue(csvText.contains("1200"))

        // 4. Backup & Validation & Restore roundtrip
        val backupOut = ByteArrayOutputStream()
        BackupManager.exportBackupJson(db, backupOut)
        val backupJson = backupOut.toString(Charsets.UTF_8.name())

        val badValidation = BackupManager.validateBackupString("{\"app\":\"other\"}")
        assertTrue(badValidation is BackupValidationResult.Invalid)

        val validResult = BackupManager.validateBackupString(backupJson)
        assertTrue(validResult is BackupValidationResult.Valid)
        val preview = (validResult as BackupValidationResult.Valid).preview
        assertEquals(1, preview.memberCount)
        assertEquals(1, preview.depositCount)

        // Wipe and restore
        db.memberDao().clearAll()
        db.depositDao().clearAll()
        assertTrue(repo.getAllMembersOnce().isEmpty())

        BackupManager.restoreFromValidatedBackup(db, preview)
        assertEquals(1, repo.getAllMembersOnce().size)
        assertEquals("Rafiq", repo.getAllMembersOnce().first().name)
        assertEquals(1200.0, repo.getAllDepositsOnce().first().amount, 0.01)
    }
}
