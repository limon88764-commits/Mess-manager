package com.example.export

import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.MessDateUtils
import java.io.OutputStream

enum class CsvDatasetType(val label: String) {
    TRANSACTIONS("Combined Transactions & Charges"),
    DEPOSITS("Deposits Only"),
    ATTENDANCE("Daily Attendance & Meal Charges"),
    FINES("Fine History"),
    EXPENSES("Mess Expenses")
}

object CsvExporter {

    fun exportCsv(
        outputStream: OutputStream,
        datasetType: CsvDatasetType,
        selectedMemberId: Long?,
        startDate: String?,
        endDate: String?,
        members: List<MemberEntity>,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<AdjustmentEntity>
    ) {
        val memberMap = members.associateBy { it.id }
        val lines = mutableListOf<List<String>>()

        when (datasetType) {
            CsvDatasetType.TRANSACTIONS -> {
                lines.add(listOf("Date", "Type", "Member", "Category / Description", "Credit (+BDT)", "Debit (-BDT)", "Status", "Note"))
                val rows = mutableListOf<Pair<String, List<String>>>()
                deposits.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { d ->
                    rows.add(
                        d.date to listOf(
                            d.date, "Deposit", memberMap[d.memberId]?.name ?: "Member #${d.memberId}",
                            "Money Added", MessDateUtils.formatCompactAmount(d.amount), "0",
                            if (d.isReversed) "Reversed" else "Active", d.note
                        )
                    )
                }
                attendance.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { a ->
                    val debit = if (a.status == AttendanceEntity.STATUS_PRESENT) a.mealCharge else a.absenceFine
                    val cat = if (a.status == AttendanceEntity.STATUS_PRESENT) "Meal Charge (Present)" else "Absence Fine (Absent)"
                    rows.add(
                        a.date to listOf(
                            a.date, "Attendance", memberMap[a.memberId]?.name ?: "Member #${a.memberId}",
                            cat, "0", MessDateUtils.formatCompactAmount(debit), "Active", a.note
                        )
                    )
                }
                fines.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { f ->
                    rows.add(
                        f.date to listOf(
                            f.date, "Fine", memberMap[f.memberId]?.name ?: "Member #${f.memberId}",
                            "${f.categoryName}: ${f.description}", "0", MessDateUtils.formatCompactAmount(f.amount),
                            if (f.isReversed) "Reversed" else "Active", f.note
                        )
                    )
                }
                adjustments.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { adj ->
                    val isCredit = adj.type == AdjustmentEntity.TYPE_CREDIT ||
                        (adj.type == AdjustmentEntity.TYPE_ADJUSTMENT && adj.amount >= 0)
                    val amt = kotlin.math.abs(adj.amount)
                    rows.add(
                        adj.date to listOf(
                            adj.date, adj.type, memberMap[adj.memberId]?.name ?: "Member #${adj.memberId}",
                            adj.description,
                            if (isCredit) MessDateUtils.formatCompactAmount(amt) else "0",
                            if (!isCredit) MessDateUtils.formatCompactAmount(amt) else "0",
                            if (adj.isReversed) "Reversed" else "Active", adj.note
                        )
                    )
                }
                rows.sortedByDescending { it.first }.forEach { lines.add(it.second) }
            }

            CsvDatasetType.DEPOSITS -> {
                lines.add(listOf("ID", "Date", "Member", "Amount (BDT)", "Note", "Status", "Reversal Reason"))
                deposits.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { d ->
                    lines.add(
                        listOf(
                            d.id.toString(), d.date, memberMap[d.memberId]?.name ?: "Member #${d.memberId}",
                            MessDateUtils.formatCompactAmount(d.amount), d.note,
                            if (d.isReversed) "Reversed" else "Active", d.reversalReason.orEmpty()
                        )
                    )
                }
            }

            CsvDatasetType.ATTENDANCE -> {
                lines.add(listOf("ID", "Date", "Member", "Status", "Meal Charge (BDT)", "Absence Fine (BDT)", "Compact Code", "Note"))
                attendance.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { a ->
                    val code = if (a.status == AttendanceEntity.STATUS_PRESENT) {
                        "P${MessDateUtils.formatCompactAmount(a.mealCharge)}"
                    } else {
                        "A${MessDateUtils.formatCompactAmount(a.absenceFine)}"
                    }
                    lines.add(
                        listOf(
                            a.id.toString(), a.date, memberMap[a.memberId]?.name ?: "Member #${a.memberId}",
                            a.status, MessDateUtils.formatCompactAmount(a.mealCharge),
                            MessDateUtils.formatCompactAmount(a.absenceFine), code, a.note
                        )
                    )
                }
            }

            CsvDatasetType.FINES -> {
                lines.add(listOf("ID", "Date", "Member", "Category", "Amount (BDT)", "Description", "Related Duty", "Note", "Status"))
                fines.filter {
                    (selectedMemberId == null || it.memberId == selectedMemberId) &&
                        MessDateUtils.isWithinRange(it.date, startDate, endDate)
                }.forEach { f ->
                    lines.add(
                        listOf(
                            f.id.toString(), f.date, memberMap[f.memberId]?.name ?: "Member #${f.memberId}",
                            f.categoryName, MessDateUtils.formatCompactAmount(f.amount), f.description,
                            f.relatedDutyTitle.orEmpty(), f.note, if (f.isReversed) "Reversed" else "Active"
                        )
                    )
                }
            }

            CsvDatasetType.EXPENSES -> {
                lines.add(listOf("ID", "Date", "Category", "Description", "Amount (BDT)", "Note", "Status"))
                expenses.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }.forEach { e ->
                    lines.add(
                        listOf(
                            e.id.toString(), e.date, e.category, e.description,
                            MessDateUtils.formatCompactAmount(e.amount), e.note,
                            if (e.isReversed) "Reversed" else "Active"
                        )
                    )
                }
            }
        }

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            // Write UTF-8 BOM for proper Taka symbol rendering in Excel
            writer.write("\uFEFF")
            lines.forEach { row ->
                writer.write(row.joinToString(",") { escapeCsv(it) })
                writer.newLine()
            }
        }
    }

    private fun escapeCsv(field: String): String {
        val needsQuotes = field.contains(',') || field.contains('"') || field.contains('\n') || field.contains('\r')
        return if (needsQuotes) {
            "\"${field.replace("\"", "\"\"")}\""
        } else {
            field
        }
    }
}
