package com.example.core

import com.example.data.RepaymentMethod
import kotlin.math.pow
import kotlin.math.round

data class InstallmentScheduleItem(
    val installmentNumber: Int,
    val dueDate: String,
    val dueEpochDays: Long,
    val principalComponent: Double,
    val interestComponent: Double,
    val dueAmount: Double
)

data class LoanCalculationResult(
    val principalAmount: Double,
    val interestRatePercent: Double,
    val durationMonths: Int,
    val repaymentMethod: RepaymentMethod,
    val totalInterest: Double,
    val totalPayable: Double,
    val installmentAmount: Double,
    val schedule: List<InstallmentScheduleItem>
)

object LoanCalculator {

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    /**
     * Calculates a cooperative loan schedule using either:
     * - FLAT: Interest = principal * (rate/100) * (durationMonths/12.0) (or flat rate per term when annual rate applied over months)
     * - REDUCING: Standard monthly reducing-balance EMI amortization.
     */
    fun calculateLoan(
        principalAmount: Double,
        annualInterestRatePercent: Double,
        durationMonths: Int,
        method: RepaymentMethod,
        startDateStr: String = Formatters.todayDateStr()
    ): LoanCalculationResult {
        require(principalAmount > 0.0) { "ঋণের পরিমাণ শূন্যের বেশি হতে হবে" }
        require(annualInterestRatePercent >= 0.0) { "সুদের হার ঋণাত্মক হতে পারবে না" }
        require(durationMonths in 1..240) { "মেয়াদ ১ থেকে ২৪০ মাসের মধ্যে হতে হবে" }

        val schedule = mutableListOf<InstallmentScheduleItem>()

        if (method == RepaymentMethod.FLAT || annualInterestRatePercent == 0.0) {
            val totalInterest = round2(principalAmount * (annualInterestRatePercent / 100.0) * (durationMonths / 12.0))
            val totalPayable = round2(principalAmount + totalInterest)
            val basePrincipal = round2(principalAmount / durationMonths)
            val baseInterest = round2(totalInterest / durationMonths)

            var accPrincipal = 0.0
            var accInterest = 0.0

            for (i in 1..durationMonths) {
                val isLast = i == durationMonths
                val p = if (isLast) round2(principalAmount - accPrincipal) else basePrincipal
                val intr = if (isLast) round2(totalInterest - accInterest) else baseInterest
                accPrincipal = round2(accPrincipal + p)
                accInterest = round2(accInterest + intr)
                val due = round2(p + intr)
                val (dueDate, epochDays) = Formatters.addMonthsDhaka(startDateStr, i)
                schedule.add(
                    InstallmentScheduleItem(
                        installmentNumber = i,
                        dueDate = dueDate,
                        dueEpochDays = epochDays,
                        principalComponent = p,
                        interestComponent = intr,
                        dueAmount = due
                    )
                )
            }
            val emi = if (schedule.isNotEmpty()) schedule.first().dueAmount else totalPayable
            return LoanCalculationResult(
                principalAmount = round2(principalAmount),
                interestRatePercent = annualInterestRatePercent,
                durationMonths = durationMonths,
                repaymentMethod = method,
                totalInterest = totalInterest,
                totalPayable = totalPayable,
                installmentAmount = emi,
                schedule = schedule
            )
        } else {
            // Reducing Balance EMI
            val monthlyRate = (annualInterestRatePercent / 100.0) / 12.0
            val factor = (1.0 + monthlyRate).pow(durationMonths.toDouble())
            val rawEmi = principalAmount * monthlyRate * factor / (factor - 1.0)
            val emi = round2(rawEmi)

            var remainingPrincipal = principalAmount
            var totalInterestAcc = 0.0
            var totalPayableAcc = 0.0

            for (i in 1..durationMonths) {
                val isLast = i == durationMonths
                val interestPart = round2(remainingPrincipal * monthlyRate)
                val principalPart = if (isLast) {
                    round2(remainingPrincipal)
                } else {
                    round2(emi - interestPart).coerceAtLeast(0.0)
                }
                val due = round2(principalPart + interestPart)
                remainingPrincipal = round2((remainingPrincipal - principalPart).coerceAtLeast(0.0))
                totalInterestAcc = round2(totalInterestAcc + interestPart)
                totalPayableAcc = round2(totalPayableAcc + due)

                val (dueDate, epochDays) = Formatters.addMonthsDhaka(startDateStr, i)
                schedule.add(
                    InstallmentScheduleItem(
                        installmentNumber = i,
                        dueDate = dueDate,
                        dueEpochDays = epochDays,
                        principalComponent = principalPart,
                        interestComponent = interestPart,
                        dueAmount = due
                    )
                )
            }

            return LoanCalculationResult(
                principalAmount = round2(principalAmount),
                interestRatePercent = annualInterestRatePercent,
                durationMonths = durationMonths,
                repaymentMethod = method,
                totalInterest = totalInterestAcc,
                totalPayable = totalPayableAcc,
                installmentAmount = emi,
                schedule = schedule
            )
        }
    }
}
