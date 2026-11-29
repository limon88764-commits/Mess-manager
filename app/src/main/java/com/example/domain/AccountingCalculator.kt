package com.example.domain

import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity

data class MemberFinancialSummary(
    val member: MemberEntity,
    val periodStart: String?,
    val periodEnd: String?,
    val openingBalance: Double,
    val totalDeposits: Double,
    val totalCredits: Double,
    val totalMealCharges: Double,
    val totalAbsenceFines: Double,
    val totalAdditionalFines: Double,
    val totalOtherCharges: Double,
    val totalAdjustments: Double,
    val totalPresentDays: Int,
    val totalAbsentDays: Int
) {
    val totalFines: Double get() = totalAbsenceFines + totalAdditionalFines
    val totalCharges: Double get() = totalMealCharges + totalAbsenceFines + totalAdditionalFines + totalOtherCharges
    val availableBalance: Double
        get() = openingBalance +
            totalDeposits +
            totalCredits +
            totalAdjustments -
            totalMealCharges -
            totalAbsenceFines -
            totalAdditionalFines -
            totalOtherCharges
}

data class DailyMemberRecord(
    val date: String,
    val attendance: AttendanceEntity?,
    val fines: List<FineEntity>,
    val compactCode: String,
    val mealCharge: Double,
    val absenceFine: Double,
    val additionalFinesTotal: Double,
    val totalDayCharge: Double
)

data class DepositWithRunningBalance(
    val deposit: DepositEntity,
    val memberName: String,
    val balanceAfterTransaction: Double
)

data class MessReportSummary(
    val periodLabel: String,
    val periodStart: String?,
    val periodEnd: String?,
    val totalActiveMembers: Int,
    val totalMembers: Int,
    val totalOpeningBalances: Double,
    val totalDeposits: Double,
    val totalCredits: Double,
    val totalPresentDays: Int,
    val totalAbsentDays: Int,
    val totalMealCharges: Double,
    val totalAbsenceFines: Double,
    val totalAdditionalFines: Double,
    val totalOtherCharges: Double,
    val totalAdjustments: Double,
    val totalExpenses: Double,
    val totalMemberBalances: Double,
    val totalOutstandingNegativeBalances: Double,
    val actualMessCashBalance: Double
) {
    val totalFines: Double get() = totalAbsenceFines + totalAdditionalFines
    val totalMemberCharges: Double get() = totalMealCharges + totalFines + totalOtherCharges
}

data class MonthlySummaryRow(
    val yearMonth: String,
    val monthLabel: String,
    val deposits: Double,
    val presentDays: Int,
    val absentDays: Int,
    val mealCharges: Double,
    val absenceFines: Double,
    val additionalFines: Double,
    val otherCharges: Double,
    val expenses: Double
) {
    val totalFines: Double get() = absenceFines + additionalFines
    val netCashFlow: Double get() = deposits - expenses
}

data class RecentTransactionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val date: String,
    val amount: Double,
    val isPositive: Boolean,
    val category: String,
    val timestamp: Long
)

object AccountingCalculator {

    fun calculateMemberSummary(
        member: MemberEntity,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        adjustments: List<AdjustmentEntity>,
        startDate: String? = null,
        endDate: String? = null
    ): MemberFinancialSummary {
        val mDeposits = deposits.filter { it.memberId == member.id && !it.isReversed }
        val mAttendance = attendance.filter { it.memberId == member.id }
        val mFines = fines.filter { it.memberId == member.id && !it.isReversed }
        val mAdjustments = adjustments.filter { it.memberId == member.id && !it.isReversed }

        val openingAtStart = if (startDate == null) {
            member.openingBalance
        } else {
            val priorDeposits = mDeposits.filter { it.date < startDate }.sumOf { it.amount }
            val priorAttendance = mAttendance.filter { it.date < startDate }
            val priorMeals = priorAttendance.filter { it.status == AttendanceEntity.STATUS_PRESENT }.sumOf { it.mealCharge }
            val priorAbsFines = priorAttendance.filter { it.status == AttendanceEntity.STATUS_ABSENT }.sumOf { it.absenceFine }
            val priorAddFines = mFines.filter { it.date < startDate }.sumOf { it.amount }
            val priorAdj = mAdjustments.filter { it.date < startDate }
            val priorCredits = priorAdj.filter { it.type == AdjustmentEntity.TYPE_CREDIT }.sumOf { it.amount }
            val priorOther = priorAdj.filter { it.type == AdjustmentEntity.TYPE_OTHER_CHARGE }.sumOf { it.amount }
            val priorManual = priorAdj.filter { it.type == AdjustmentEntity.TYPE_ADJUSTMENT }.sumOf { it.amount }
            member.openingBalance + priorDeposits + priorCredits + priorManual - priorMeals - priorAbsFines - priorAddFines - priorOther
        }

        val pDeposits = mDeposits.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pAttendance = mAttendance.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pFines = mFines.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pAdjustments = mAdjustments.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }

        val presentRows = pAttendance.filter { it.status == AttendanceEntity.STATUS_PRESENT }
        val absentRows = pAttendance.filter { it.status == AttendanceEntity.STATUS_ABSENT }

        return MemberFinancialSummary(
            member = member,
            periodStart = startDate,
            periodEnd = endDate,
            openingBalance = openingAtStart,
            totalDeposits = pDeposits.sumOf { it.amount },
            totalCredits = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_CREDIT }.sumOf { it.amount },
            totalMealCharges = presentRows.sumOf { it.mealCharge },
            totalAbsenceFines = absentRows.sumOf { it.absenceFine },
            totalAdditionalFines = pFines.sumOf { it.amount },
            totalOtherCharges = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_OTHER_CHARGE }.sumOf { it.amount },
            totalAdjustments = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_ADJUSTMENT }.sumOf { it.amount },
            totalPresentDays = presentRows.size,
            totalAbsentDays = absentRows.size
        )
    }

    fun buildDailyMemberRecords(
        memberId: Long,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        startDate: String? = null,
        endDate: String? = null
    ): List<DailyMemberRecord> {
        val mAttendance = attendance
            .filter { it.memberId == memberId && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
            .associateBy { it.date }
        val mFines = fines
            .filter { it.memberId == memberId && !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
            .groupBy { it.date }

        val allDates = (mAttendance.keys + mFines.keys).toSortedSet(compareByDescending { it })

        return allDates.map { date ->
            val att = mAttendance[date]
            val dayFines = mFines[date].orEmpty()
            val meal = if (att?.status == AttendanceEntity.STATUS_PRESENT) att.mealCharge else 0.0
            val absFine = if (att?.status == AttendanceEntity.STATUS_ABSENT) att.absenceFine else 0.0
            val addFines = dayFines.sumOf { it.amount }

            val parts = mutableListOf<String>()
            if (att != null) {
                if (att.status == AttendanceEntity.STATUS_PRESENT) {
                    parts.add("P${MessDateUtils.formatCompactAmount(meal)}")
                } else {
                    parts.add("A${MessDateUtils.formatCompactAmount(absFine)}")
                }
            }
            dayFines.forEach { fine ->
                parts.add("F${MessDateUtils.formatCompactAmount(fine.amount)}")
            }
            val code = parts.joinToString(" + ").ifEmpty { "—" }

            DailyMemberRecord(
                date = date,
                attendance = att,
                fines = dayFines,
                compactCode = code,
                mealCharge = meal,
                absenceFine = absFine,
                additionalFinesTotal = addFines,
                totalDayCharge = meal + absFine + addFines
            )
        }
    }

    /**
     * Computes the exact member available balance immediately after each deposit
     * in chronological order (accounting for all deposits, charges, fines, and adjustments
     * occurring on or before that deposit).
     */
    fun buildDepositHistoryWithRunningBalance(
        member: MemberEntity,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        adjustments: List<AdjustmentEntity>
    ): List<DepositWithRunningBalance> {
        val memberDeposits = deposits
            .filter { it.memberId == member.id }
            .sortedWith(compareBy<DepositEntity> { it.date }.thenBy { it.createdAt })

        val mAttendance = attendance.filter { it.memberId == member.id }
        val mFines = fines.filter { it.memberId == member.id && !it.isReversed }
        val mAdjustments = adjustments.filter { it.memberId == member.id && !it.isReversed }

        val result = memberDeposits.map { dep ->
            val depositsUpToHere = memberDeposits.filter {
                !it.isReversed && (it.date < dep.date || (it.date == dep.date && it.createdAt <= dep.createdAt))
            }.sumOf { it.amount }

            val attUpToDate = mAttendance.filter { it.date <= dep.date }
            val meals = attUpToDate.filter { it.status == AttendanceEntity.STATUS_PRESENT }.sumOf { it.mealCharge }
            val absFines = attUpToDate.filter { it.status == AttendanceEntity.STATUS_ABSENT }.sumOf { it.absenceFine }
            val addFines = mFines.filter { it.date < dep.date || (it.date == dep.date && it.createdAt <= dep.createdAt) }
                .sumOf { it.amount }
            val adj = mAdjustments.filter { it.date < dep.date || (it.date == dep.date && it.createdAt <= dep.createdAt) }
            val credits = adj.filter { it.type == AdjustmentEntity.TYPE_CREDIT }.sumOf { it.amount }
            val otherCharges = adj.filter { it.type == AdjustmentEntity.TYPE_OTHER_CHARGE }.sumOf { it.amount }
            val manualAdj = adj.filter { it.type == AdjustmentEntity.TYPE_ADJUSTMENT }.sumOf { it.amount }

            val runningBal = member.openingBalance + depositsUpToHere + credits + manualAdj -
                meals - absFines - addFines - otherCharges

            DepositWithRunningBalance(
                deposit = dep,
                memberName = member.name,
                balanceAfterTransaction = runningBal
            )
        }
        return result.reversed()
    }

    fun calculateMessReport(
        periodLabel: String,
        members: List<MemberEntity>,
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<AdjustmentEntity>,
        settings: AppSettingsEntity,
        startDate: String? = null,
        endDate: String? = null
    ): MessReportSummary {
        val activeMembers = members.filter { it.isActive }
        val pDeposits = deposits.filter { !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pAttendance = attendance.filter { MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pFines = fines.filter { !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pExpenses = expenses.filter { !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }
        val pAdjustments = adjustments.filter { !it.isReversed && MessDateUtils.isWithinRange(it.date, startDate, endDate) }

        val presentRows = pAttendance.filter { it.status == AttendanceEntity.STATUS_PRESENT }
        val absentRows = pAttendance.filter { it.status == AttendanceEntity.STATUS_ABSENT }

        // Member closing balances as of endDate (or current if endDate == null)
        val closingSummaries = members.map { m ->
            calculateMemberSummary(
                member = m,
                deposits = deposits,
                attendance = attendance,
                fines = fines,
                adjustments = adjustments,
                startDate = null,
                endDate = endDate
            )
        }
        val totalMemberBalances = closingSummaries.sumOf { it.availableBalance }
        val totalNegative = closingSummaries.filter { it.availableBalance < 0.0 }.sumOf { -it.availableBalance }

        // Actual physical mess cash: initialMessCash + openingBalances + cumulative deposits - cumulative expenses (up to endDate)
        val cumulativeDeposits = deposits.filter { !it.isReversed && (endDate == null || it.date <= endDate) }.sumOf { it.amount }
        val cumulativeExpenses = expenses.filter { !it.isReversed && (endDate == null || it.date <= endDate) }.sumOf { it.amount }
        val openingTotal = members.sumOf { it.openingBalance }
        val actualCash = settings.initialMessCash + openingTotal + cumulativeDeposits - cumulativeExpenses

        return MessReportSummary(
            periodLabel = periodLabel,
            periodStart = startDate,
            periodEnd = endDate,
            totalActiveMembers = activeMembers.size,
            totalMembers = members.size,
            totalOpeningBalances = openingTotal,
            totalDeposits = pDeposits.sumOf { it.amount },
            totalCredits = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_CREDIT }.sumOf { it.amount },
            totalPresentDays = presentRows.size,
            totalAbsentDays = absentRows.size,
            totalMealCharges = presentRows.sumOf { it.mealCharge },
            totalAbsenceFines = absentRows.sumOf { it.absenceFine },
            totalAdditionalFines = pFines.sumOf { it.amount },
            totalOtherCharges = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_OTHER_CHARGE }.sumOf { it.amount },
            totalAdjustments = pAdjustments.filter { it.type == AdjustmentEntity.TYPE_ADJUSTMENT }.sumOf { it.amount },
            totalExpenses = pExpenses.sumOf { it.amount },
            totalMemberBalances = totalMemberBalances,
            totalOutstandingNegativeBalances = totalNegative,
            actualMessCashBalance = actualCash
        )
    }

    fun buildMonthlySummaries(
        deposits: List<DepositEntity>,
        attendance: List<AttendanceEntity>,
        fines: List<FineEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<AdjustmentEntity>
    ): List<MonthlySummaryRow> {
        val months = sortedSetOf<String>(compareByDescending { it })
        deposits.filter { !it.isReversed && it.date.length >= 7 }.forEach { months.add(it.date.substring(0, 7)) }
        attendance.filter { it.date.length >= 7 }.forEach { months.add(it.date.substring(0, 7)) }
        fines.filter { !it.isReversed && it.date.length >= 7 }.forEach { months.add(it.date.substring(0, 7)) }
        expenses.filter { !it.isReversed && it.date.length >= 7 }.forEach { months.add(it.date.substring(0, 7)) }
        adjustments.filter { !it.isReversed && it.date.length >= 7 }.forEach { months.add(it.date.substring(0, 7)) }

        return months.map { ym ->
            val mDep = deposits.filter { !it.isReversed && it.date.startsWith(ym) }.sumOf { it.amount }
            val mAtt = attendance.filter { it.date.startsWith(ym) }
            val mPres = mAtt.filter { it.status == AttendanceEntity.STATUS_PRESENT }
            val mAbs = mAtt.filter { it.status == AttendanceEntity.STATUS_ABSENT }
            val mFines = fines.filter { !it.isReversed && it.date.startsWith(ym) }.sumOf { it.amount }
            val mOther = adjustments.filter { !it.isReversed && it.date.startsWith(ym) && it.type == AdjustmentEntity.TYPE_OTHER_CHARGE }.sumOf { it.amount }
            val mExp = expenses.filter { !it.isReversed && it.date.startsWith(ym) }.sumOf { it.amount }

            MonthlySummaryRow(
                yearMonth = ym,
                monthLabel = MessDateUtils.formatMonthLabel(ym),
                deposits = mDep,
                presentDays = mPres.size,
                absentDays = mAbs.size,
                mealCharges = mPres.sumOf { it.mealCharge },
                absenceFines = mAbs.sumOf { it.absenceFine },
                additionalFines = mFines,
                otherCharges = mOther,
                expenses = mExp
            )
        }
    }
}
