package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.Formatters
import com.example.data.AuditLog
import com.example.data.CooperativeRepository
import com.example.data.DashboardSummary
import com.example.data.FinancialTransaction
import com.example.data.Loan
import com.example.data.LoanInstallment
import com.example.data.LoanStatus
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MonthlyChartPoint
import com.example.data.RepaymentMethod
import com.example.data.SocietySettings
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.toBengaliErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: CooperativeRepository,
    private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _roleState = MutableStateFlow<UiState<Pair<UserRole, Member?>>>(UiState.Loading)
    val roleState: StateFlow<UiState<Pair<UserRole, Member?>>> = _roleState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<Pair<String, Boolean>?>(null)
    val feedbackMessage: StateFlow<Pair<String, Boolean>?> = _feedbackMessage.asStateFlow()

    private val _latestReceipt = MutableStateFlow<FinancialTransaction?>(null)
    val latestReceipt: StateFlow<FinancialTransaction?> = _latestReceipt.asStateFlow()

    init {
        refreshRole()
    }

    fun refreshRole() {
        viewModelScope.launch {
            _roleState.value = UiState.Loading
            repository.resolveUserRole()
                .onSuccess { _roleState.value = UiState.Success(it) }
                .onFailure { _roleState.value = UiState.Error(toBengaliErrorMessage(it)) }
        }
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(toBengaliErrorMessage(firestoreError ?: error).ifBlank { defaultError }))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UiState<SocietySettings>> =
        roleState.flatMapLatest { state ->
            if (state is UiState.Success && state.data.first != UserRole.UNLINKED) {
                repository.observeSettings()
            } else {
                flowOf(SocietySettings())
            }
        }.toUiState("সেটিংস লোড করা যায়নি।")

    val membersState: StateFlow<UiState<List<Member>>> =
        roleState.flatMapLatest { state ->
            when {
                state is UiState.Success && state.data.first == UserRole.ADMIN ->
                    repository.observeAllMembers()
                state is UiState.Success && state.data.first == UserRole.MEMBER ->
                    repository.observeMyMember(currentUserId, currentUserEmail)
                        .map { listOfNotNull(it) }
                else -> flowOf(emptyList())
            }
        }.toUiState("সদস্য তালিকা লোড করা যায়নি।")

    val transactionsState: StateFlow<UiState<List<FinancialTransaction>>> =
        roleState.flatMapLatest { state ->
            when {
                state is UiState.Success && state.data.first == UserRole.ADMIN ->
                    repository.observeAllTransactions()
                state is UiState.Success && state.data.first == UserRole.MEMBER ->
                    repository.observeMemberTransactions(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiState("লেনদেন লোড করা যায়নি।")

    val loansState: StateFlow<UiState<List<Loan>>> =
        roleState.flatMapLatest { state ->
            when {
                state is UiState.Success && state.data.first == UserRole.ADMIN ->
                    repository.observeAllLoans()
                state is UiState.Success && state.data.first == UserRole.MEMBER ->
                    repository.observeMemberLoans(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiState("ঋণের তালিকা লোড করা যায়নি।")

    val installmentsState: StateFlow<UiState<List<LoanInstallment>>> =
        roleState.flatMapLatest { state ->
            when {
                state is UiState.Success && state.data.first == UserRole.ADMIN ->
                    repository.observeAllInstallments()
                state is UiState.Success && state.data.first == UserRole.MEMBER ->
                    repository.observeMemberInstallments(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiState("কিস্তির তথ্য লোড করা যায়নি।")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        roleState.flatMapLatest { state ->
            if (state is UiState.Success && state.data.first == UserRole.ADMIN) {
                repository.observeAuditLogs()
            } else {
                flowOf(emptyList())
            }
        }.toUiState("অডিট লগ লোড করা যায়নি।")

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        membersState,
        transactionsState,
        loansState
    ) { mState, tState, lState ->
        val members = (mState as? UiState.Success)?.data ?: emptyList()
        val transactions = (tState as? UiState.Success)?.data?.filter { !it.reversed } ?: emptyList()
        val loans = (lState as? UiState.Success)?.data ?: emptyList()

        computeDashboardSummary(members, transactions, loans)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardSummary()
    )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showSuccess(message: String) {
        _feedbackMessage.value = message to false
    }

    fun showError(message: String) {
        _feedbackMessage.value = message to true
    }

    fun openReceipt(transaction: FinancialTransaction) {
        _latestReceipt.value = transaction
    }

    fun dismissReceipt() {
        _latestReceipt.value = null
    }

    fun registerMember(
        name: String,
        fatherName: String,
        motherName: String,
        phone: String,
        email: String,
        address: String,
        joinDate: String,
        initialDeposit: Double,
        photoBase64: String,
        status: MemberStatus,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.registerMember(
                name, fatherName, motherName, phone, email, address,
                joinDate, initialDeposit, photoBase64, status
            ).onSuccess { (member, tx) ->
                _isBusy.value = false
                showSuccess("সদস্য ${member.name} (${member.memberCode}) সফলভাবে নিবন্ধিত হয়েছেন।")
                if (tx != null) _latestReceipt.value = tx
                onDone()
            }.onFailure {
                _isBusy.value = false
                showError(toBengaliErrorMessage(it))
            }
        }
    }

    fun updateMember(
        memberId: String,
        name: String,
        fatherName: String,
        motherName: String,
        phone: String,
        email: String,
        address: String,
        photoBase64: String,
        status: MemberStatus,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateMember(
                memberId, name, fatherName, motherName, phone, email, address, photoBase64, status
            ).onSuccess {
                _isBusy.value = false
                showSuccess("সদস্যের তথ্য সফলভাবে হালনাগাদ হয়েছে।")
                onDone()
            }.onFailure {
                _isBusy.value = false
                showError(toBengaliErrorMessage(it))
            }
        }
    }

    fun toggleMemberStatus(member: Member) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleMemberStatus(member)
                .onSuccess {
                    _isBusy.value = false
                    showSuccess("সদস্যের অবস্থা পরিবর্তন করা হয়েছে।")
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun recordSavingsTransaction(
        memberId: String,
        type: TransactionType,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordSavingsTransaction(memberId, type, amount, dateStr, note)
                .onSuccess { tx ->
                    _isBusy.value = false
                    showSuccess("${type.bnLabel} সফলভাবে সম্পন্ন হয়েছে।")
                    _latestReceipt.value = tx
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun recordIncomeOrExpense(
        type: TransactionType,
        title: String,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordSocietyIncomeOrExpense(type, title, amount, dateStr, note)
                .onSuccess { tx ->
                    _isBusy.value = false
                    showSuccess("${type.bnLabel} সফলভাবে লিপিবদ্ধ হয়েছে।")
                    _latestReceipt.value = tx
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun reverseTransaction(transactionId: String, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reverseTransaction(transactionId, reason)
                .onSuccess {
                    _isBusy.value = false
                    showSuccess("লেনদেনটি বাতিল ও সমন্বয় করা হয়েছে।")
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun submitLoanApplication(
        member: Member,
        principalAmount: Double,
        interestRatePercent: Double,
        method: RepaymentMethod,
        durationMonths: Int,
        purpose: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitLoanApplication(
                member, principalAmount, interestRatePercent, method, durationMonths, purpose
            ).onSuccess { loan ->
                _isBusy.value = false
                showSuccess("ঋণের আবেদন (${loan.loanCode}) সফলভাবে জমা হয়েছে।")
                onDone()
            }.onFailure {
                _isBusy.value = false
                showError(toBengaliErrorMessage(it))
            }
        }
    }

    fun approveOrRejectLoan(loan: Loan, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.approveOrRejectLoan(loan, approve)
                .onSuccess {
                    _isBusy.value = false
                    showSuccess(if (approve) "ঋণ অনুমোদিত হয়েছে।" else "ঋণ প্রত্যাখ্যান করা হয়েছে।")
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun disburseLoan(loan: Loan, dateStr: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.disburseLoan(loan, dateStr)
                .onSuccess { tx ->
                    _isBusy.value = false
                    showSuccess("ঋণ সফলভাবে বিতরণ করা হয়েছে এবং কিস্তির সময়সূচি তৈরি হয়েছে।")
                    _latestReceipt.value = tx
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun payInstallment(
        installment: LoanInstallment,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.payInstallment(installment, amount, dateStr, note)
                .onSuccess { tx ->
                    _isBusy.value = false
                    showSuccess("কিস্তি #${installment.installmentNumber} সফলভাবে আদায় হয়েছে।")
                    _latestReceipt.value = tx
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    showError(toBengaliErrorMessage(it))
                }
        }
    }

    fun updateSettings(
        societyName: String,
        englishName: String,
        address: String,
        phone: String,
        defaultInterestRate: Double,
        defaultRepaymentMethod: RepaymentMethod,
        defaultDurationMonths: Int
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateSettings(
                societyName, englishName, address, phone,
                defaultInterestRate, defaultRepaymentMethod, defaultDurationMonths
            ).onSuccess {
                _isBusy.value = false
                showSuccess("সেটিংস সফলভাবে সংরক্ষণ করা হয়েছে।")
            }.onFailure {
                _isBusy.value = false
                showError(toBengaliErrorMessage(it))
            }
        }
    }

    fun createBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val members = (membersState.value as? UiState.Success)?.data ?: emptyList()
            val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
            val loans = (loansState.value as? UiState.Success)?.data ?: emptyList()
            val installments = (installmentsState.value as? UiState.Success)?.data ?: emptyList()
            val settings = (settingsState.value as? UiState.Success)?.data ?: SocietySettings()
            repository.exportFullBackupJson(members, transactions, loans, installments, settings)
                .onSuccess { onReady(it) }
                .onFailure { showError("ব্যাকআপ তৈরি করতে সমস্যা হয়েছে।") }
        }
    }

    companion object {
        fun computeDashboardSummary(
            members: List<Member>,
            transactions: List<FinancialTransaction>,
            loans: List<Loan>,
            todayStr: String = Formatters.todayDateStr()
        ): DashboardSummary {
            val totalMembers = members.size
            val activeMembers = members.count { it.memberStatus == MemberStatus.ACTIVE }
            val totalSavings = members.sumOf { it.totalSavings }
            val totalWithdrawals = members.sumOf { it.totalWithdrawals }

            val activeOrDoneLoans = loans.filter {
                it.status == LoanStatus.ACTIVE.name || it.status == LoanStatus.COMPLETED.name
            }
            val totalLoanDisbursed = activeOrDoneLoans.sumOf { it.principalAmount }
            val totalLoanCollected = activeOrDoneLoans.sumOf { it.totalPaid }
            val totalOutstandingLoan = activeOrDoneLoans.sumOf { it.remainingBalance }

            val activeTx = transactions.filter { !it.reversed }
            val todayDeposit = activeTx
                .filter { it.dateStr == todayStr && it.type == TransactionType.DEPOSIT.name }
                .sumOf { it.amount }
            val todayWithdrawal = activeTx
                .filter { it.dateStr == todayStr && it.type == TransactionType.WITHDRAWAL.name }
                .sumOf { it.amount }

            val otherIncome = activeTx
                .filter { it.type == TransactionType.INCOME.name }
                .sumOf { it.amount }
            val otherExpense = activeTx
                .filter { it.type == TransactionType.EXPENSE.name }
                .sumOf { it.amount }

            val currentCashBalance = (totalSavings + totalLoanCollected + otherIncome) -
                (totalWithdrawals + totalLoanDisbursed + otherExpense)

            val groupedByMonth = activeTx.groupBy { it.monthKey }
            val monthKeys = groupedByMonth.keys.sorted().takeLast(6)
            val monthlySeries = monthKeys.map { mKey ->
                val txs = groupedByMonth[mKey].orEmpty()
                MonthlyChartPoint(
                    monthKey = mKey,
                    label = Formatters.bengaliMonthLabel(mKey),
                    deposits = txs.filter { it.type == TransactionType.DEPOSIT.name }.sumOf { it.amount },
                    withdrawals = txs.filter { it.type == TransactionType.WITHDRAWAL.name }.sumOf { it.amount },
                    loanCollections = txs.filter { it.type == TransactionType.INSTALLMENT.name }.sumOf { it.amount }
                )
            }

            return DashboardSummary(
                totalMembers = totalMembers,
                activeMembers = activeMembers,
                totalSavings = totalSavings,
                totalWithdrawals = totalWithdrawals,
                totalLoanDisbursed = totalLoanDisbursed,
                totalLoanCollected = totalLoanCollected,
                totalOutstandingLoan = totalOutstandingLoan,
                todayDeposit = todayDeposit,
                todayWithdrawal = todayWithdrawal,
                currentCashBalance = currentCashBalance,
                monthlySeries = monthlySeries
            )
        }
    }
}
