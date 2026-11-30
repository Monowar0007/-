package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.InstallmentStatus
import com.example.data.LoanInstallment
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MintContainer

@Composable
fun InstallmentsScreen(
    isAdmin: Boolean,
    installments: List<LoanInstallment>,
    isBusy: Boolean,
    onPayInstallment: (
        installment: LoanInstallment,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) -> Unit
) {
    val todayEpoch = remember { Formatters.todayEpochDaysDhaka() }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("DUE") } // ALL, DUE, OVERDUE, PAID
    var payingInstallment by remember { mutableStateOf<LoanInstallment?>(null) }

    val overdueCount = remember(installments, todayEpoch) {
        installments.count { it.installmentStatus == InstallmentStatus.DUE && it.dueEpochDays < todayEpoch }
    }
    val dueCount = remember(installments) {
        installments.count { it.installmentStatus == InstallmentStatus.DUE }
    }
    val paidCount = remember(installments) {
        installments.count { it.installmentStatus == InstallmentStatus.PAID }
    }

    val filtered = remember(installments, searchQuery, filterMode, todayEpoch) {
        val q = Formatters.toEnglishDigits(searchQuery.trim().lowercase())
        installments.filter { inst ->
            val modeOk = when (filterMode) {
                "DUE" -> inst.installmentStatus == InstallmentStatus.DUE
                "OVERDUE" -> inst.installmentStatus == InstallmentStatus.DUE && inst.dueEpochDays < todayEpoch
                "PAID" -> inst.installmentStatus == InstallmentStatus.PAID
                else -> true
            }
            val searchOk = q.isBlank() ||
                inst.memberName.lowercase().contains(q) ||
                inst.memberCode.lowercase().contains(q) ||
                inst.loanCode.lowercase().contains(q)
            modeOk && searchOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "কিস্তি ব্যবস্থাপনা",
                subtitle = "বকেয়া, বকেয়া উত্তীর্ণ (মেয়াদোত্তীর্ণ) ও পরিশোধিত কিস্তির হিসাব"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "বকেয়া কিস্তি",
                    value = Formatters.toBengaliDigits(dueCount.toString()),
                    icon = Icons.Outlined.Payments,
                    accentColor = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "মেয়াদোত্তীর্ণ কিস্তি",
                    value = Formatters.toBengaliDigits(overdueCount.toString()),
                    icon = Icons.Outlined.WarningAmber,
                    accentColor = ErrorRed,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "পরিশোধিত",
                    value = Formatters.toBengaliDigits(paidCount.toString()),
                    icon = Icons.Outlined.CheckCircle,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("সদস্যের নাম, আইডি বা ঋণ নং দিয়ে খুঁজুন") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterMode == "DUE",
                    onClick = { filterMode = "DUE" },
                    label = { Text("বকেয়া") }
                )
                FilterChip(
                    selected = filterMode == "OVERDUE",
                    onClick = { filterMode = "OVERDUE" },
                    label = { Text("মেয়াদোত্তীর্ণ") }
                )
                FilterChip(
                    selected = filterMode == "PAID",
                    onClick = { filterMode = "PAID" },
                    label = { Text("পরিশোধিত") }
                )
                FilterChip(
                    selected = filterMode == "ALL",
                    onClick = { filterMode = "ALL" },
                    label = { Text("সকল") }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    message = "এই বিভাগে কোনো কিস্তি নেই",
                    hint = "সক্রিয় ঋণ বিতরণ করা হলে কিস্তির তালিকা এখানে দেখা যাবে।"
                )
            }
        } else {
            items(filtered, key = { it.id }) { inst ->
                val isOverdue = inst.installmentStatus == InstallmentStatus.DUE && inst.dueEpochDays < todayEpoch
                val isPaid = inst.installmentStatus == InstallmentStatus.PAID
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isOverdue) ErrorRed.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = when {
                                        isPaid -> MintContainer
                                        isOverdue -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.tertiaryContainer
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isPaid -> "পরিশোধিত"
                                            isOverdue -> "মেয়াদোত্তীর্ণ"
                                            else -> "বকেয়া"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPaid) EmeraldDeep else if (isOverdue) ErrorRed else GoldAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "কিস্তি #${Formatters.toBengaliDigits(inst.installmentNumber.toString())} • ${Formatters.toBengaliDigits(inst.loanCode)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Text(
                                text = "${inst.memberName} (${Formatters.toBengaliDigits(inst.memberCode)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isPaid) {
                                    "পরিশোধের তারিখ: ${Formatters.toBengaliDigits(inst.paidDate)} • রশিদ: ${Formatters.toBengaliDigits(inst.receiptNumber)}"
                                } else {
                                    "নির্ধারিত তারিখ: ${Formatters.toBengaliDigits(inst.dueDate)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = Formatters.formatTaka(if (isPaid) inst.paidAmount else inst.dueAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaid) EmeraldDeep else ErrorRed
                            )
                            if (isAdmin && !isPaid) {
                                Button(
                                    onClick = { payingInstallment = inst },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    modifier = Modifier.testTag("pay_installment_btn_${inst.installmentNumber}")
                                ) {
                                    Text("আদায়")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    payingInstallment?.let { inst ->
        PayInstallmentDialog(
            installment = inst,
            isBusy = isBusy,
            onDismiss = { payingInstallment = null },
            onSubmit = { amt, date, note ->
                onPayInstallment(inst, amt, date, note) {
                    payingInstallment = null
                }
            }
        )
    }
}

@Composable
private fun PayInstallmentDialog(
    installment: LoanInstallment,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amount: Double, dateStr: String, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf(installment.dueAmount.toString()) }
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
                Text(
                    text = "কিস্তি আদায় (#${Formatters.toBengaliDigits(installment.installmentNumber.toString())})",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDeep
                )
                Text(
                    text = "${installment.memberName} • ঋণ: ${Formatters.toBengaliDigits(installment.loanCode)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MintContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "নির্ধারিত কিস্তি: ${Formatters.formatTaka(installment.dueAmount)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldDeep,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("আদায়কৃত পরিমাণ (৳)") },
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
                    label = { Text("মন্তব্য (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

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
                        enabled = !isBusy,
                        onClick = {
                            val amt = Formatters.parseAmount(amountText)
                            when {
                                amt == null || amt <= 0.0 -> errorMsg = "সঠিক কিস্তির পরিমাণ দিন।"
                                !Formatters.isValidDateStr(dateStr) -> errorMsg = "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।"
                                else -> {
                                    errorMsg = null
                                    onSubmit(amt, dateStr, note)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_pay_installment_button")
                    ) {
                        Text("জমা নিন")
                    }
                }
            }
        }
    }
}
