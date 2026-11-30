package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.ExportHelper
import com.example.core.Formatters
import com.example.data.FinancialTransaction
import com.example.data.InstallmentStatus
import com.example.data.Loan
import com.example.data.LoanInstallment
import com.example.data.LoanStatus
import com.example.data.Member
import com.example.data.ReportType
import com.example.data.SocietySettings
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MintContainer

private data class BuiltReport(
    val headers: List<String>,
    val rows: List<List<String>>,
    val summary: List<Pair<String, String>>
)

@Composable
fun ReportsScreen(
    members: List<Member>,
    transactions: List<FinancialTransaction>,
    loans: List<Loan>,
    installments: List<LoanInstallment>,
    settings: SocietySettings,
    isBusy: Boolean,
    onRecordIncomeExpense: (
        type: TransactionType,
        title: String,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedReport by remember { mutableStateOf(ReportType.DAILY) }
    var dateFilter by remember { mutableStateOf(Formatters.todayDateStr()) }
    var monthFilter by remember { mutableStateOf(Formatters.nowMonthKey()) }
    var yearFilter by remember { mutableStateOf(Formatters.nowYearKey()) }
    var showIncomeExpenseDialog by remember { mutableStateOf(false) }

    val activeTx = remember(transactions) { transactions.filter { !it.reversed } }

    val builtReport = remember(
        selectedReport, members, activeTx, loans, installments, dateFilter, monthFilter, yearFilter
    ) {
        buildReportData(
            type = selectedReport,
            members = members,
            transactions = activeTx,
            loans = loans,
            installments = installments,
            dateFilter = Formatters.toEnglishDigits(dateFilter.trim()),
            monthFilter = Formatters.toEnglishDigits(monthFilter.trim()),
            yearFilter = Formatters.toEnglishDigits(yearFilter.trim())
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "আর্থিক প্রতিবেদন",
                subtitle = "১০ ধরনের বিশ্লেষণধর্মী রিপোর্ট ও PDF/Excel এক্সপোর্ট",
                trailing = {
                    OutlinedButton(
                        onClick = { showIncomeExpenseDialog = true },
                        modifier = Modifier.testTag("add_income_expense_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("আয়/ব্যয়")
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportType.entries.forEach { rt ->
                    FilterChip(
                        selected = selectedReport == rt,
                        onClick = { selectedReport = rt },
                        label = { Text(rt.bnTitle) }
                    )
                }
            }
        }

        item {
            when (selectedReport) {
                ReportType.DAILY -> OutlinedTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    label = { Text("তারিখ (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ReportType.MONTHLY -> OutlinedTextField(
                    value = monthFilter,
                    onValueChange = { monthFilter = it },
                    label = { Text("মাস (YYYY-MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ReportType.YEARLY -> OutlinedTextField(
                    value = yearFilter,
                    onValueChange = { yearFilter = it },
                    label = { Text("বছর (YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                else -> {}
            }
        }

        // Export Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        try {
                            val file = ExportHelper.generateTableReportPdf(
                                context = context,
                                title = selectedReport.bnTitle,
                                subtitle = "রিপোর্ট",
                                settings = settings,
                                headers = builtReport.headers,
                                rows = builtReport.rows,
                                summaryLines = builtReport.summary
                            )
                            ExportHelper.shareFile(context, file, "application/pdf", "PDF রিপোর্ট এক্সপোর্ট")
                            onFeedback("PDF রিপোর্ট তৈরি হয়েছে")
                        } catch (_: Exception) {
                            onFeedback("PDF তৈরি করতে সমস্যা হয়েছে")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("PDF এক্সপোর্ট")
                }

                OutlinedButton(
                    onClick = {
                        try {
                            val file = ExportHelper.generateCsvFile(
                                context = context,
                                fileNamePrefix = selectedReport.name.lowercase(),
                                headers = builtReport.headers,
                                rows = builtReport.rows
                            )
                            ExportHelper.shareFile(context, file, "text/csv", "Excel (CSV) এক্সপোর্ট")
                            onFeedback("Excel (CSV) ফাইল তৈরি হয়েছে")
                        } catch (_: Exception) {
                            onFeedback("CSV তৈরি করতে সমস্যা হয়েছে")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_excel_button")
                ) {
                    Icon(Icons.Outlined.TableView, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Excel (CSV)")
                }
            }
        }

        // Summary box
        if (builtReport.summary.isNotEmpty()) {
            item {
                Surface(
                    color = MintContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selectedReport.bnTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldDeep,
                            fontWeight = FontWeight.Bold
                        )
                        builtReport.summary.forEach { (k, v) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(k, style = MaterialTheme.typography.bodyMedium)
                                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = EmeraldDeep)
                            }
                        }
                    }
                }
            }
        }

        if (builtReport.rows.isEmpty()) {
            item {
                EmptyStateView(
                    message = "এই প্রতিবেদনে কোনো তথ্য নেই",
                    hint = "অন্য তারিখ বা প্রতিবেদন নির্বাচন করে দেখুন।"
                )
            }
        } else {
            items(builtReport.rows) { row ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        builtReport.headers.zip(row).forEach { (header, cell) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = cell,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIncomeExpenseDialog) {
        IncomeExpenseDialog(
            isBusy = isBusy,
            onDismiss = { showIncomeExpenseDialog = false },
            onSubmit = { type, title, amt, date, note ->
                onRecordIncomeExpense(type, title, amt, date, note) {
                    showIncomeExpenseDialog = false
                }
            }
        )
    }
}

private fun buildReportData(
    type: ReportType,
    members: List<Member>,
    transactions: List<FinancialTransaction>,
    loans: List<Loan>,
    installments: List<LoanInstallment>,
    dateFilter: String,
    monthFilter: String,
    yearFilter: String
): BuiltReport {
    return when (type) {
        ReportType.DAILY -> {
            val filtered = transactions.filter { dateFilter.isBlank() || it.dateStr == dateFilter }
            buildPeriodReport("তারিখ: ${Formatters.toBengaliDigits(dateFilter)}", filtered)
        }
        ReportType.MONTHLY -> {
            val filtered = transactions.filter { monthFilter.isBlank() || it.monthKey == monthFilter }
            buildPeriodReport("মাস: ${Formatters.toBengaliDigits(monthFilter)}", filtered)
        }
        ReportType.YEARLY -> {
            val filtered = transactions.filter { yearFilter.isBlank() || it.yearKey == yearFilter }
            buildPeriodReport("বছর: ${Formatters.toBengaliDigits(yearFilter)}", filtered)
        }
        ReportType.MEMBER_SAVINGS -> {
            val headers = listOf("সদস্য আইডি", "নাম", "মোট জমা", "মোট উত্তোলন", "বর্তমান ব্যালেন্স")
            val rows = members.map { m ->
                listOf(
                    Formatters.toBengaliDigits(m.memberCode),
                    m.name,
                    Formatters.formatTaka(m.totalSavings),
                    Formatters.formatTaka(m.totalWithdrawals),
                    Formatters.formatTaka(m.savingsBalance)
                )
            }
            val summary = listOf(
                "মোট সদস্য" to Formatters.toBengaliDigits(members.size.toString()),
                "মোট সঞ্চয়" to Formatters.formatTaka(members.sumOf { it.totalSavings }),
                "নিট সঞ্চয় ব্যালেন্স" to Formatters.formatTaka(members.sumOf { it.savingsBalance })
            )
            BuiltReport(headers, rows, summary)
        }
        ReportType.MEMBER_LOAN -> {
            val headers = listOf("ঋণ নং", "সদস্য", "মূল ঋণ", "পরিশোধিত", "বকেয়া", "অবস্থা")
            val rows = loans.map { l ->
                listOf(
                    Formatters.toBengaliDigits(l.loanCode),
                    "${l.memberName} (${Formatters.toBengaliDigits(l.memberCode)})",
                    Formatters.formatTaka(l.principalAmount),
                    Formatters.formatTaka(l.totalPaid),
                    Formatters.formatTaka(l.remainingBalance),
                    l.loanStatus.bnLabel
                )
            }
            val summary = listOf(
                "মোট ঋণ" to Formatters.toBengaliDigits(loans.size.toString()),
                "মোট বিতরণ" to Formatters.formatTaka(loans.filter { it.status == "ACTIVE" || it.status == "COMPLETED" }.sumOf { it.principalAmount }),
                "মোট বকেয়া" to Formatters.formatTaka(loans.sumOf { it.remainingBalance })
            )
            BuiltReport(headers, rows, summary)
        }
        ReportType.INSTALLMENT_COLLECTION -> {
            val paid = installments.filter { it.installmentStatus == InstallmentStatus.PAID }
            val headers = listOf("তারিখ", "সদস্য", "ঋণ নং", "কিস্তি নং", "আদায় পরিমাণ")
            val rows = paid.map { i ->
                listOf(
                    Formatters.toBengaliDigits(i.paidDate),
                    i.memberName,
                    Formatters.toBengaliDigits(i.loanCode),
                    "#${Formatters.toBengaliDigits(i.installmentNumber.toString())}",
                    Formatters.formatTaka(i.paidAmount)
                )
            }
            val summary = listOf(
                "আদায়কৃত কিস্তি" to Formatters.toBengaliDigits(paid.size.toString()),
                "মোট আদায়" to Formatters.formatTaka(paid.sumOf { it.paidAmount })
            )
            BuiltReport(headers, rows, summary)
        }
        ReportType.OUTSTANDING_LOAN -> {
            val activeLoans = loans.filter { it.loanStatus == LoanStatus.ACTIVE && it.remainingBalance > 0.0 }
            val headers = listOf("ঋণ নং", "সদস্য", "মোট প্রদেয়", "পরিশোধিত", "বকেয়া")
            val rows = activeLoans.map { l ->
                listOf(
                    Formatters.toBengaliDigits(l.loanCode),
                    "${l.memberName} (${Formatters.toBengaliDigits(l.memberCode)})",
                    Formatters.formatTaka(l.totalPayable),
                    Formatters.formatTaka(l.totalPaid),
                    Formatters.formatTaka(l.remainingBalance)
                )
            }
            val summary = listOf(
                "চলমান ঋণ" to Formatters.toBengaliDigits(activeLoans.size.toString()),
                "মোট বকেয়া ঋণ" to Formatters.formatTaka(activeLoans.sumOf { it.remainingBalance })
            )
            BuiltReport(headers, rows, summary)
        }
        ReportType.INCOME_EXPENSE -> {
            val ie = transactions.filter { it.txType == TransactionType.INCOME || it.txType == TransactionType.EXPENSE }
            val totalInc = ie.filter { it.txType == TransactionType.INCOME }.sumOf { it.amount }
            val totalExp = ie.filter { it.txType == TransactionType.EXPENSE }.sumOf { it.amount }
            val headers = listOf("তারিখ", "ধরন", "বিবরণ", "পরিমাণ")
            val rows = ie.map { t ->
                listOf(
                    Formatters.toBengaliDigits(t.dateStr),
                    t.txType.bnLabel,
                    t.memberName,
                    Formatters.formatTaka(t.amount)
                )
            }
            val summary = listOf(
                "মোট আয়" to Formatters.formatTaka(totalInc),
                "মোট ব্যয়" to Formatters.formatTaka(totalExp),
                "নিট ফলাফল" to Formatters.formatTaka(totalInc - totalExp)
            )
            BuiltReport(headers, rows, summary)
        }
        ReportType.CASHBOOK -> {
            val sorted = transactions.sortedBy { it.createdAt?.seconds ?: 0L }
            var running = 0.0
            val headers = listOf("তারিখ", "বিবরণ", "জমা (+)", "খরচ (-)", "নগদ স্থিতি")
            val rows = sorted.map { t ->
                val isIn = t.txType == TransactionType.DEPOSIT ||
                    t.txType == TransactionType.INSTALLMENT ||
                    t.txType == TransactionType.INCOME
                if (isIn) running += t.amount else if (t.txType != TransactionType.REVERSAL) running -= t.amount
                listOf(
                    Formatters.toBengaliDigits(t.dateStr),
                    "${t.txType.bnLabel}: ${t.memberName}",
                    if (isIn) Formatters.formatTaka(t.amount) else "-",
                    if (!isIn) Formatters.formatTaka(t.amount) else "-",
                    Formatters.formatTaka(running)
                )
            }
            val summary = listOf("সমাপনী নগদ ব্যালেন্স" to Formatters.formatTaka(running))
            BuiltReport(headers, rows, summary)
        }
        ReportType.ALL_TRANSACTIONS -> {
            buildPeriodReport("সর্বমোট লেনদেন", transactions)
        }
    }
}

private fun buildPeriodReport(label: String, filtered: List<FinancialTransaction>): BuiltReport {
    val deposits = filtered.filter { it.txType == TransactionType.DEPOSIT }.sumOf { it.amount }
    val withdrawals = filtered.filter { it.txType == TransactionType.WITHDRAWAL }.sumOf { it.amount }
    val disbursed = filtered.filter { it.txType == TransactionType.LOAN_DISBURSEMENT }.sumOf { it.amount }
    val installments = filtered.filter { it.txType == TransactionType.INSTALLMENT }.sumOf { it.amount }
    val headers = listOf("তারিখ", "রশিদ", "সদস্য/বিবরণ", "ধরন", "পরিমাণ")
    val rows = filtered.map { t ->
        listOf(
            Formatters.toBengaliDigits(t.dateStr),
            Formatters.toBengaliDigits(t.receiptNumber),
            t.memberName,
            t.txType.bnLabel,
            Formatters.formatTaka(t.amount)
        )
    }
    val summary = listOf(
        "সময়কাল" to label,
        "সঞ্চয় জমা" to Formatters.formatTaka(deposits),
        "উত্তোলন" to Formatters.formatTaka(withdrawals),
        "ঋণ বিতরণ" to Formatters.formatTaka(disbursed),
        "কিস্তি আদায়" to Formatters.formatTaka(installments)
    )
    return BuiltReport(headers, rows, summary)
}

@Composable
private fun IncomeExpenseDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (TransactionType, String, Double, String, String) -> Unit
) {
    var type by remember { mutableStateOf(TransactionType.INCOME) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(Formatters.todayDateStr()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("সমিতির আয় / ব্যয় লিপিবদ্ধ", style = MaterialTheme.typography.headlineSmall, color = EmeraldDeep)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == TransactionType.INCOME, onClick = { type = TransactionType.INCOME })
                        Text("আয়")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == TransactionType.EXPENSE, onClick = { type = TransactionType.EXPENSE })
                        Text("ব্যয়")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("খাতের নাম / বিবরণ *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("টাকার পরিমাণ (৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("তারিখ (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("মন্তব্য") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = ErrorRed)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("বাতিল") }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            val amt = Formatters.parseAmount(amountText)
                            when {
                                title.trim().isBlank() -> errorMsg = "বিবরণ লিখুন।"
                                amt == null || amt <= 0.0 -> errorMsg = "সঠিক টাকার পরিমাণ দিন।"
                                !Formatters.isValidDateStr(dateStr) -> errorMsg = "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।"
                                else -> onSubmit(type, title, amt, dateStr, note)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) { Text("সংরক্ষণ") }
                }
            }
        }
    }
}
