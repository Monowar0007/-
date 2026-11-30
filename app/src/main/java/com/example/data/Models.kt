package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    ADMIN,
    MEMBER,
    UNLINKED
}

enum class MemberStatus(val bnLabel: String) {
    ACTIVE("সক্রিয়"),
    INACTIVE("নিষ্ক্রিয়");

    companion object {
        fun fromRaw(raw: String): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class TransactionType(val bnLabel: String) {
    DEPOSIT("সঞ্চয় জমা"),
    WITHDRAWAL("টাকা উত্তোলন"),
    LOAN_DISBURSEMENT("ঋণ বিতরণ"),
    INSTALLMENT("কিস্তি আদায়"),
    INCOME("সমিতির আয়"),
    EXPENSE("সমিতির ব্যয়"),
    REVERSAL("লেনদেন বাতিল / সমন্বয়");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: DEPOSIT
    }
}

enum class LoanStatus(val bnLabel: String) {
    PENDING("অপেক্ষমাণ"),
    APPROVED("অনুমোদিত"),
    REJECTED("প্রত্যাখ্যাত"),
    ACTIVE("সক্রিয়"),
    COMPLETED("পরিশোধিত");

    companion object {
        fun fromRaw(raw: String): LoanStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RepaymentMethod(val bnLabel: String) {
    FLAT("সরল সুদ (ফ্ল্যাট)"),
    REDUCING("ক্রমহ্রাসমান স্থিতি");

    companion object {
        fun fromRaw(raw: String): RepaymentMethod =
            entries.firstOrNull { it.name == raw } ?: FLAT
    }
}

enum class InstallmentStatus(val bnLabel: String) {
    DUE("বকেয়া"),
    PAID("পরিশোধিত");

    companion object {
        fun fromRaw(raw: String): InstallmentStatus =
            entries.firstOrNull { it.name == raw } ?: DUE
    }
}

enum class ReportType(val bnTitle: String) {
    DAILY("দৈনিক আর্থিক প্রতিবেদন"),
    MONTHLY("মাসিক আর্থিক প্রতিবেদন"),
    YEARLY("বাৎসরিক আর্থিক প্রতিবেদন"),
    MEMBER_SAVINGS("সদস্যভিত্তিক সঞ্চয় প্রতিবেদন"),
    MEMBER_LOAN("সদস্যভিত্তিক ঋণ প্রতিবেদন"),
    INSTALLMENT_COLLECTION("কিস্তি আদায় প্রতিবেদন"),
    OUTSTANDING_LOAN("বকেয়া ঋণ প্রতিবেদন"),
    INCOME_EXPENSE("আয়-ব্যয় প্রতিবেদন"),
    CASHBOOK("ক্যাশবুক"),
    ALL_TRANSACTIONS("সম্পূর্ণ লেনদেনের ইতিহাস")
}

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocietySettings(
    @DocumentId val id: String = "",
    val societyName: String = "জান্নাত সমবায় সমিতি",
    val englishName: String = "Jannat Cooperative Society",
    val address: String = "ঢাকা, বাংলাদেশ",
    val phone: String = "01700-000000",
    val defaultInterestRate: Double = 10.0,
    val defaultRepaymentMethod: String = RepaymentMethod.FLAT.name,
    val defaultDurationMonths: Int = 12,
    val memberSequence: Long = 1000L,
    val receiptSequence: Long = 1000L,
    val loanSequence: Long = 1000L,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val memberCode: String = "",
    val name: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val joinDate: String = "",
    val initialDeposit: Double = 0.0,
    val photoBase64: String = "",
    val status: String = MemberStatus.ACTIVE.name,
    val authUid: String = "",
    val totalSavings: Double = 0.0,
    val totalWithdrawals: Double = 0.0,
    val savingsBalance: Double = 0.0,
    val totalLoanTaken: Double = 0.0,
    val totalLoanPaid: Double = 0.0,
    val outstandingLoanBalance: Double = 0.0,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val memberStatus: MemberStatus get() = MemberStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val transactionCode: String = "",
    val receiptNumber: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberAuthUid: String = "",
    val memberEmail: String = "",
    val type: String = TransactionType.DEPOSIT.name,
    val amount: Double = 0.0,
    val previousBalance: Double = 0.0,
    val newBalance: Double = 0.0,
    val loanId: String = "",
    val installmentNumber: Int = 0,
    val dateStr: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    val note: String = "",
    val reversed: Boolean = false,
    val reversedByTxId: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val txType: TransactionType get() = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val loanCode: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberAuthUid: String = "",
    val memberEmail: String = "",
    val principalAmount: Double = 0.0,
    val interestRatePercent: Double = 0.0,
    val repaymentMethod: String = RepaymentMethod.FLAT.name,
    val durationMonths: Int = 12,
    val totalInterest: Double = 0.0,
    val totalPayable: Double = 0.0,
    val installmentAmount: Double = 0.0,
    val totalPaid: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paidInstallments: Int = 0,
    val status: String = LoanStatus.PENDING.name,
    val applicationDate: String = "",
    val approvalDate: String = "",
    val disbursementDate: String = "",
    val purpose: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val loanStatus: LoanStatus get() = LoanStatus.fromRaw(status)
    val method: RepaymentMethod get() = RepaymentMethod.fromRaw(repaymentMethod)
}

@Keep
@IgnoreExtraProperties
data class LoanInstallment(
    @DocumentId val id: String = "",
    val loanId: String = "",
    val loanCode: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberAuthUid: String = "",
    val memberEmail: String = "",
    val installmentNumber: Int = 1,
    val dueDate: String = "",
    val dueEpochDays: Long = 0L,
    val principalComponent: Double = 0.0,
    val interestComponent: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paidDate: String = "",
    val status: String = InstallmentStatus.DUE.name,
    val transactionId: String = "",
    val receiptNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val installmentStatus: InstallmentStatus get() = InstallmentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val summary: String = "",
    val amount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class MonthlyChartPoint(
    val monthKey: String,
    val label: String,
    val deposits: Double,
    val withdrawals: Double,
    val loanCollections: Double
)

data class DashboardSummary(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val totalSavings: Double = 0.0,
    val totalWithdrawals: Double = 0.0,
    val totalLoanDisbursed: Double = 0.0,
    val totalLoanCollected: Double = 0.0,
    val totalOutstandingLoan: Double = 0.0,
    val todayDeposit: Double = 0.0,
    val todayWithdrawal: Double = 0.0,
    val currentCashBalance: Double = 0.0,
    val monthlySeries: List<MonthlyChartPoint> = emptyList()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
