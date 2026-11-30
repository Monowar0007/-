package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.Formatters
import com.example.core.LoanCalculator
import com.example.data.Loan
import com.example.data.LoanInstallment
import com.example.data.LoanStatus
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.RepaymentMethod
import com.example.data.SocietySettings
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MintContainer

@Composable
fun LoansScreen(
    isAdmin: Boolean,
    loans: List<Loan>,
    members: List<Member>,
    installments: List<LoanInstallment>,
    settings: SocietySettings,
    isBusy: Boolean,
    onApplyLoan: (
        member: Member,
        principal: Double,
        interestRate: Double,
        method: RepaymentMethod,
        durationMonths: Int,
        purpose: String,
        onDone: () -> Unit
    ) -> Unit,
    onApproveOrReject: (Loan, Boolean) -> Unit,
    onDisburse: (Loan, String) -> Unit
) {
    var statusFilter by remember { mutableStateOf<LoanStatus?>(null) }
    var showApplyDialog by remember { mutableStateOf(false) }
    var selectedScheduleLoan by remember { mutableStateOf<Loan?>(null) }
    var confirmAction by remember { mutableStateOf<Pair<Loan, String>?>(null) }

    val filteredLoans = remember(loans, statusFilter) {
        loans.filter { statusFilter == null || it.loanStatus == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ঋণ ব্যবস্থাপনা",
                subtitle = "ঋণ আবেদন, অনুমোদন, বিতরণ ও পরিশোধ সময়সূচি",
                trailing = {
                    Button(
                        onClick = { showApplyDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.testTag("apply_loan_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("ঋণের আবেদন")
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("সকল (${Formatters.toBengaliDigits(loans.size.toString())})") }
                )
                LoanStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.bnLabel) }
                    )
                }
            }
        }

        if (filteredLoans.isEmpty()) {
            item {
                EmptyStateView(
                    message = "কোনো ঋণের তথ্য পাওয়া যায়নি",
                    hint = "নতুন ঋণের আবেদন করতে 'ঋণের আবেদন' বাটনে চাপ দিন।"
                )
            }
        } else {
            items(filteredLoans, key = { it.id }) { loan ->
                LoanCard(
                    loan = loan,
                    isAdmin = isAdmin,
                    onViewSchedule = { selectedScheduleLoan = loan },
                    onApprove = { confirmAction = loan to "APPROVE" },
                    onReject = { confirmAction = loan to "REJECT" },
                    onDisburse = { confirmAction = loan to "DISBURSE" }
                )
            }
        }
    }

    if (showApplyDialog) {
        LoanApplicationDialog(
            members = members.filter { it.memberStatus == MemberStatus.ACTIVE },
            settings = settings,
            isBusy = isBusy,
            onDismiss = { showApplyDialog = false },
            onSubmit = { member, principal, rate, method, months, purpose ->
                onApplyLoan(member, principal, rate, method, months, purpose) {
                    showApplyDialog = false
                }
            }
        )
    }

    selectedScheduleLoan?.let { loan ->
        val loanInst = installments.filter { it.loanId == loan.id }
            .sortedBy { it.installmentNumber }
        LoanScheduleDialog(
            loan = loan,
            persistedInstallments = loanInst,
            onDismiss = { selectedScheduleLoan = null }
        )
    }

    confirmAction?.let { (loan, action) ->
        val (title, msg) = when (action) {
            "APPROVE" -> "ঋণ অনুমোদন" to "আপনি কি ${loan.memberName}-এর ${Formatters.formatTaka(loan.principalAmount)} ঋণ আবেদন অনুমোদন করতে চান?"
            "REJECT" -> "ঋণ প্রত্যাখ্যান" to "আপনি কি ${loan.memberName}-এর ঋণ আবেদন প্রত্যাখ্যান করতে চান?"
            else -> "ঋণ বিতরণ নিশ্চিতকরণ" to "আপনি কি ${loan.memberName}-কে ${Formatters.formatTaka(loan.principalAmount)} ঋণ বিতরণ করতে চান? এতে কিস্তির সময়সূচি স্বয়ংক্রিয়ভাবে তৈরি হবে।"
        }
        ConfirmationDialog(
            title = title,
            message = msg,
            onConfirm = {
                when (action) {
                    "APPROVE" -> onApproveOrReject(loan, true)
                    "REJECT" -> onApproveOrReject(loan, false)
                    "DISBURSE" -> onDisburse(loan, Formatters.todayDateStr())
                }
                confirmAction = null
            },
            onDismiss = { confirmAction = null }
        )
    }
}

@Composable
private fun LoanCard(
    loan: Loan,
    isAdmin: Boolean,
    onViewSchedule: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDisburse: () -> Unit
) {
    val badgeBg = when (loan.loanStatus) {
        LoanStatus.PENDING -> GoldContainer
        LoanStatus.APPROVED -> MintContainer
        LoanStatus.ACTIVE -> MintContainer
        LoanStatus.COMPLETED -> MintContainer
        LoanStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when (loan.loanStatus) {
        LoanStatus.PENDING -> GoldAccent
        LoanStatus.REJECTED -> ErrorRed
        else -> EmeraldDeep
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${loan.memberName} (${Formatters.toBengaliDigits(loan.memberCode)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ঋণ নং: ${Formatters.toBengaliDigits(loan.loanCode)} • আবেদন: ${Formatters.toBengaliDigits(loan.applicationDate)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = loan.loanStatus.bnLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("মূল ঋণ", style = MaterialTheme.typography.labelSmall)
                    Text(Formatters.formatTaka(loan.principalAmount), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("মোট পরিশোধযোগ্য", style = MaterialTheme.typography.labelSmall)
                    Text(Formatters.formatTaka(loan.totalPayable), fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("বকেয়া স্থিতি", style = MaterialTheme.typography.labelSmall)
                    Text(
                        Formatters.formatTaka(loan.remainingBalance),
                        fontWeight = FontWeight.Bold,
                        color = if (loan.remainingBalance > 0) ErrorRed else EmeraldDeep
                    )
                }
            }

            Text(
                text = "সুদের হার: ${Formatters.toBengaliDigits(loan.interestRatePercent.toString())}% (${loan.method.bnLabel}) • মেয়াদ: ${Formatters.toBengaliDigits(loan.durationMonths.toString())} মাস • মাসিক কিস্তি: ${Formatters.formatTaka(loan.installmentAmount)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (loan.approvalDate.isNotBlank() || loan.disbursementDate.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        loan.approvalDate.takeIf { it.isNotBlank() }?.let { "অনুমোদন: ${Formatters.toBengaliDigits(it)}" },
                        loan.disbursementDate.takeIf { it.isNotBlank() }?.let { "বিতরণ: ${Formatters.toBengaliDigits(it)}" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewSchedule,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("সময়সূচি")
                }

                if (isAdmin && loan.loanStatus == LoanStatus.PENDING) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("অনুমোদন")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = ErrorRed)
                        Spacer(Modifier.width(4.dp))
                        Text("বাতিল", color = ErrorRed)
                    }
                }

                if (isAdmin && loan.loanStatus == LoanStatus.APPROVED) {
                    Button(
                        onClick = onDisburse,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Payments, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ঋণ বিতরণ")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanApplicationDialog(
    members: List<Member>,
    settings: SocietySettings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        member: Member,
        principal: Double,
        interestRate: Double,
        method: RepaymentMethod,
        durationMonths: Int,
        purpose: String
    ) -> Unit
) {
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
    var principalText by remember { mutableStateOf("") }
    var interestRateText by remember { mutableStateOf(settings.defaultInterestRate.toString()) }
    var durationText by remember { mutableStateOf(settings.defaultDurationMonths.toString()) }
    var method by remember { mutableStateOf(RepaymentMethod.fromRaw(settings.defaultRepaymentMethod)) }
    var purpose by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val previewQuote = remember(principalText, interestRateText, durationText, method) {
        val p = Formatters.parseAmount(principalText) ?: 0.0
        val r = Formatters.parseAmount(interestRateText) ?: 0.0
        val m = Formatters.parseIntInput(durationText) ?: 0
        if (p > 0.0 && r >= 0.0 && m in 1..240) {
            LoanCalculator.calculateLoan(p, r, m, method)
        } else null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "নতুন ঋণের আবেদন",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDeep
                )

                if (members.isEmpty()) {
                    Text(
                        text = "কোনো সক্রিয় সদস্য পাওয়া যায়নি।",
                        color = ErrorRed
                    )
                } else {
                    if (members.size > 1) {
                        Box {
                            OutlinedButton(
                                onClick = { memberMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    selectedMember?.let { "${it.name} (${Formatters.toBengaliDigits(it.memberCode)})" }
                                        ?: "সদস্য নির্বাচন করুন",
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = memberMenuExpanded,
                                onDismissRequest = { memberMenuExpanded = false }
                            ) {
                                members.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.name} (${Formatters.toBengaliDigits(m.memberCode)})") },
                                        onClick = {
                                            selectedMember = m
                                            memberMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = MintContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "আবেদনকারী: ${selectedMember?.name} (${Formatters.toBengaliDigits(selectedMember?.memberCode ?: "")})",
                                modifier = Modifier.padding(10.dp),
                                color = EmeraldDeep
                            )
                        }
                    }

                    OutlinedTextField(
                        value = principalText,
                        onValueChange = { principalText = it },
                        label = { Text("ঋণের পরিমাণ (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_amount_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = interestRateText,
                            onValueChange = { interestRateText = it },
                            label = { Text("সুদের হার (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("মেয়াদ (মাস)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("পরিশোধ পদ্ধতি", style = MaterialTheme.typography.labelLarge)
                    Column {
                        RepaymentMethod.entries.forEach { rm ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = method == rm, onClick = { method = rm })
                                Text(rm.bnLabel)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = purpose,
                        onValueChange = { purpose = it },
                        label = { Text("ঋণের উদ্দেশ্য") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    previewQuote?.let { q ->
                        Surface(
                            color = MintContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("হিসাবের পূর্বাভাস", style = MaterialTheme.typography.labelLarge, color = EmeraldDeep)
                                Text("মোট সুদ: ${Formatters.formatTaka(q.totalInterest)}")
                                Text("মোট পরিশোধযোগ্য: ${Formatters.formatTaka(q.totalPayable)}", fontWeight = FontWeight.Bold)
                                Text("মাসিক কিস্তি: ${Formatters.formatTaka(q.installmentAmount)}", fontWeight = FontWeight.Bold, color = EmeraldDeep)
                            }
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("বাতিল")
                    }
                    Button(
                        enabled = !isBusy && selectedMember != null,
                        onClick = {
                            val member = selectedMember ?: return@Button
                            val p = Formatters.parseAmount(principalText)
                            val r = Formatters.parseAmount(interestRateText)
                            val m = Formatters.parseIntInput(durationText)
                            when {
                                p == null || p <= 0.0 -> errorMsg = "সঠিক ঋণের পরিমাণ দিন।"
                                r == null || r < 0.0 || r > 100.0 -> errorMsg = "সুদের হার ০ থেকে ১০০% হতে হবে।"
                                m == null || m !in 1..240 -> errorMsg = "মেয়াদ ১ থেকে ২৪০ মাসের মধ্যে হতে হবে।"
                                else -> {
                                    errorMsg = null
                                    onSubmit(member, p, r, method, m, purpose)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("submit_loan_button")
                    ) {
                        Text("আবেদন জমা দিন")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanScheduleDialog(
    loan: Loan,
    persistedInstallments: List<LoanInstallment>,
    onDismiss: () -> Unit
) {
    val previewSchedule = remember(loan, persistedInstallments) {
        if (persistedInstallments.isEmpty()) {
            LoanCalculator.calculateLoan(
                principalAmount = loan.principalAmount,
                annualInterestRatePercent = loan.interestRatePercent,
                durationMonths = loan.durationMonths,
                method = loan.method,
                startDateStr = loan.disbursementDate.ifBlank { loan.applicationDate }
            ).schedule
        } else emptyList()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ঋণ পরিশোধ সময়সূচি (${Formatters.toBengaliDigits(loan.loanCode)})",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldDeep
                )
                Text(
                    text = "${loan.memberName} • মোট পরিশোধযোগ্য: ${Formatters.formatTaka(loan.totalPayable)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider()

                if (persistedInstallments.isNotEmpty()) {
                    persistedInstallments.forEach { inst ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("কিস্তি #${Formatters.toBengaliDigits(inst.installmentNumber.toString())} (${Formatters.toBengaliDigits(inst.dueDate)})")
                            Text(
                                "${Formatters.formatTaka(inst.dueAmount)} • ${inst.installmentStatus.bnLabel}",
                                color = if (inst.status == "PAID") EmeraldDeep else ErrorRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    previewSchedule.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("কিস্তি #${Formatters.toBengaliDigits(item.installmentNumber.toString())} (${Formatters.toBengaliDigits(item.dueDate)})")
                            Text(Formatters.formatTaka(item.dueAmount), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("বন্ধ করুন")
                }
            }
        }
    }
}
