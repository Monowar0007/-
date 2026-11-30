package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.Formatters
import com.example.core.LoanCalculator
import com.example.data.FinancialTransaction
import com.example.data.Loan
import com.example.data.LoanStatus
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.RepaymentMethod
import com.example.data.TransactionType
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.JannatSamityTheme
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xhdpi")
class CooperativeSocietyTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app_name matches Bengali society name`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("জান্নাত সমবায় সমিতি", context.getString(R.string.app_name))
    }

    @Test
    fun `deposit withdrawal and dashboard cash balance calculations are exact`() {
        val members = listOf(
            Member(
                id = "m1",
                memberCode = "JSS-1001",
                name = "করিম",
                status = MemberStatus.ACTIVE.name,
                totalSavings = 5000.0,
                totalWithdrawals = 1500.0,
                savingsBalance = 3500.0
            ),
            Member(
                id = "m2",
                memberCode = "JSS-1002",
                name = "সালমা",
                status = MemberStatus.INACTIVE.name,
                totalSavings = 3000.0,
                totalWithdrawals = 0.0,
                savingsBalance = 3000.0
            )
        )
        val loans = listOf(
            Loan(
                id = "l1",
                principalAmount = 4000.0,
                totalPayable = 4400.0,
                totalPaid = 1100.0,
                remainingBalance = 3300.0,
                status = LoanStatus.ACTIVE.name
            )
        )
        val today = "30-11-2026"
        val transactions = listOf(
            FinancialTransaction(id = "t1", type = TransactionType.DEPOSIT.name, amount = 2000.0, dateStr = today, monthKey = "2026-11"),
            FinancialTransaction(id = "t2", type = TransactionType.WITHDRAWAL.name, amount = 500.0, dateStr = today, monthKey = "2026-11"),
            FinancialTransaction(id = "t3", type = TransactionType.INSTALLMENT.name, amount = 1100.0, dateStr = today, monthKey = "2026-11"),
            FinancialTransaction(id = "t4", type = TransactionType.INCOME.name, amount = 300.0, dateStr = today, monthKey = "2026-11"),
            FinancialTransaction(id = "t5", type = TransactionType.EXPENSE.name, amount = 100.0, dateStr = today, monthKey = "2026-11")
        )

        val summary = MainViewModel.computeDashboardSummary(members, transactions, loans, todayStr = today)

        assertEquals(2, summary.totalMembers)
        assertEquals(1, summary.activeMembers)
        assertEquals(8000.0, summary.totalSavings, 0.01)
        assertEquals(1500.0, summary.totalWithdrawals, 0.01)
        assertEquals(4000.0, summary.totalLoanDisbursed, 0.01)
        assertEquals(1100.0, summary.totalLoanCollected, 0.01)
        assertEquals(3300.0, summary.totalOutstandingLoan, 0.01)
        assertEquals(2000.0, summary.todayDeposit, 0.01)
        assertEquals(500.0, summary.todayWithdrawal, 0.01)
        // Cash = (8000 + 1100 + 300) - (1500 + 4000 + 100) = 9400 - 5600 = 3800
        assertEquals(3800.0, summary.currentCashBalance, 0.01)
    }

    @Test
    fun `flat and reducing loan calculations produce exact schedules without drift`() {
        val flat = LoanCalculator.calculateLoan(
            principalAmount = 12000.0,
            annualInterestRatePercent = 10.0,
            durationMonths = 12,
            method = RepaymentMethod.FLAT,
            startDateStr = "30-11-2026"
        )
        assertEquals(1200.0, flat.totalInterest, 0.01)
        assertEquals(13200.0, flat.totalPayable, 0.01)
        assertEquals(1100.0, flat.installmentAmount, 0.01)
        assertEquals(12, flat.schedule.size)
        assertEquals(12000.0, flat.schedule.sumOf { it.principalComponent }, 0.01)
        assertEquals(13200.0, flat.schedule.sumOf { it.dueAmount }, 0.01)

        val reducing = LoanCalculator.calculateLoan(
            principalAmount = 10000.0,
            annualInterestRatePercent = 12.0,
            durationMonths = 10,
            method = RepaymentMethod.REDUCING,
            startDateStr = "30-11-2026"
        )
        assertEquals(10, reducing.schedule.size)
        assertEquals(10000.0, reducing.schedule.sumOf { it.principalComponent }, 0.01)
        assertTrue(reducing.totalInterest < 1000.0)
        assertEquals(reducing.totalPayable, reducing.schedule.sumOf { it.dueAmount }, 0.02)
    }

    @Test
    fun `bengali currency and date formatters handle bengali and english inputs`() {
        assertEquals("৳ ১২,৫০০", Formatters.formatTaka(12500.0))
        assertEquals(2500.0, Formatters.parseAmount("২৫০০")!!, 0.001)
        assertTrue(Formatters.isValidDateStr("30-11-2026"))
        assertTrue(Formatters.isValidDateStr("৩০-১১-২০২৬"))
    }

    @Test
    fun `auth screen renders email password admin member and google sign in on mobile`() {
        composeTestRule.setContent {
            JannatSamityTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("জান্নাত সমবায় সমিতি").assertIsDisplayed()
        composeTestRule.onNodeWithTag("email_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("password_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_login_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("member_login_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()

        // Verify empty submission shows inline Bengali validation errors
        composeTestRule.onNodeWithTag("admin_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("email_input").performScrollTo()
        composeTestRule.onNodeWithTag("email_error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("password_input").performScrollTo()
        composeTestRule.onNodeWithTag("password_error", useUnmergedTree = true).assertIsDisplayed()

        // Verify valid input clears inline errors
        composeTestRule.onNodeWithTag("email_input").performScrollTo().performTextInput("member@example.com")
        composeTestRule.onNodeWithTag("password_input").performScrollTo().performTextInput("123456")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("email_error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("password_error", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `dashboard screen displays live cash balance on mobile viewport`() {
        val summary = MainViewModel.computeDashboardSummary(
            members = listOf(
                Member(id = "m1", status = MemberStatus.ACTIVE.name, totalSavings = 10000.0, savingsBalance = 10000.0)
            ),
            transactions = emptyList(),
            loans = emptyList()
        )
        composeTestRule.setContent {
            JannatSamityTheme {
                DashboardScreen(
                    summary = summary,
                    recentTransactions = emptyList(),
                    onNavigateRoute = {},
                    onOpenReceipt = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_cash_balance").assertIsDisplayed()
        composeTestRule.onNodeWithText("সমিতির বর্তমান নগদ ব্যালেন্স").assertIsDisplayed()
    }
}
