package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.FinancialTransaction
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.TransactionType
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MintContainer

@Composable
fun SavingsScreen(
    isWithdrawalMode: Boolean,
    members: List<Member>,
    transactions: List<FinancialTransaction>,
    isBusy: Boolean,
    onRecordTransaction: (
        memberId: String,
        type: TransactionType,
        amount: Double,
        dateStr: String,
        note: String,
        onDone: () -> Unit
    ) -> Unit,
    onReverseTransaction: (String, String) -> Unit,
    onOpenReceipt: (FinancialTransaction) -> Unit
) {
    var searchMemberId by remember { mutableStateOf("") }
    var searchDate by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var reverseTarget by remember { mutableStateOf<FinancialTransaction?>(null) }

    val targetType = if (isWithdrawalMode) TransactionType.WITHDRAWAL else TransactionType.DEPOSIT
    val totalSocietySavings = remember(members) { members.sumOf { it.totalSavings } }
    val totalSocietyWithdrawals = remember(members) { members.sumOf { it.totalWithdrawals } }
    val currentNetSavings = remember(members) { members.sumOf { it.savingsBalance } }

    val filteredTx = remember(transactions, searchMemberId, searchDate, isWithdrawalMode) {
        val qMember = Formatters.toEnglishDigits(searchMemberId.trim().lowercase())
        val qDate = Formatters.toEnglishDigits(searchDate.trim())
        transactions.filter { tx ->
            val typeOk = if (isWithdrawalMode) {
                tx.txType == TransactionType.WITHDRAWAL
            } else {
                tx.txType == TransactionType.DEPOSIT || tx.txType == TransactionType.WITHDRAWAL
            }
            val memberOk = qMember.isBlank() ||
                tx.memberCode.lowercase().contains(qMember) ||
                tx.memberName.lowercase().contains(qMember)
            val dateOk = qDate.isBlank() || tx.dateStr.contains(qDate)
            typeOk && memberOk && dateOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = if (isWithdrawalMode) "টাকা উত্তোলন" else "সঞ্চয় ব্যবস্থাপনা",
                subtitle = if (isWithdrawalMode) "সদস্যদের সঞ্চয় থেকে উত্তোলন রেকর্ড করুন" else "সঞ্চয় জমা, উত্তোলন ও ব্যালেন্স হিসাব",
                trailing = {
                    Button(
                        onClick = { showForm = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isWithdrawalMode) ErrorRed else EmeraldPrimary
                        ),
                        modifier = Modifier.testTag(if (isWithdrawalMode) "new_withdrawal_button" else "new_deposit_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isWithdrawalMode) "নতুন উত্তোলন" else "নতুন জমা")
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "মোট সঞ্চয় জমা",
                    value = Formatters.formatTaka(totalSocietySavings),
                    icon = Icons.Outlined.Savings,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = if (isWithdrawalMode) "মোট উত্তোলন" else "নিট সঞ্চয় স্থিতি",
                    value = Formatters.formatTaka(if (isWithdrawalMode) totalSocietyWithdrawals else currentNetSavings),
                    icon = Icons.Outlined.Receipt,
                    accentColor = if (isWithdrawalMode) ErrorRed else EmeraldDeep,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchMemberId,
                    onValueChange = { searchMemberId = it },
                    label = { Text("সদস্য আইডি / নাম") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = searchDate,
                    onValueChange = { searchDate = it },
                    label = { Text("তারিখ (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filteredTx.isEmpty()) {
            item {
                EmptyStateView(
                    message = "কোনো সঞ্চয় লেনদেন পাওয়া যায়নি",
                    hint = "নতুন লেনদেন যোগ করতে উপরের বাটনে ট্যাপ করুন।"
                )
            }
        } else {
            items(filteredTx, key = { it.id }) { tx ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = if (tx.reversed) MaterialTheme.colorScheme.errorContainer
                                    else if (tx.txType == TransactionType.WITHDRAWAL) MaterialTheme.colorScheme.errorContainer
                                    else MintContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (tx.reversed) "বাতিল" else tx.txType.bnLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (tx.reversed || tx.txType == TransactionType.WITHDRAWAL) ErrorRed else EmeraldDeep,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = Formatters.toBengaliDigits(tx.receiptNumber),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Text(
                                text = "${tx.memberName} (${Formatters.toBengaliDigits(tx.memberCode)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "তারিখ: ${Formatters.toBengaliDigits(tx.dateStr)} • নতুন ব্যালেন্স: ${Formatters.formatTaka(tx.newBalance)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (tx.note.isNotBlank()) {
                                Text(
                                    text = tx.note,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatTaka(tx.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (tx.reversed) MaterialTheme.colorScheme.onSurfaceVariant
                                else if (tx.txType == TransactionType.WITHDRAWAL) ErrorRed else EmeraldDeep
                            )
                            Row {
                                IconButton(onClick = { onOpenReceipt(tx) }) {
                                    Icon(Icons.Outlined.Receipt, contentDescription = "রশিদ দেখুন")
                                }
                                if (!tx.reversed) {
                                    IconButton(onClick = { reverseTarget = tx }) {
                                        Icon(
                                            Icons.Outlined.Undo,
                                            contentDescription = "লেনদেন বাতিল",
                                            tint = ErrorRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        SavingsTransactionDialog(
            type = targetType,
            members = members.filter { it.memberStatus == MemberStatus.ACTIVE },
            isBusy = isBusy,
            onDismiss = { showForm = false },
            onSubmit = { memberId, amount, dateStr, note ->
                onRecordTransaction(memberId, targetType, amount, dateStr, note) {
                    showForm = false
                }
            }
        )
    }

    reverseTarget?.let { tx ->
        ConfirmationDialog(
            title = "লেনদেন বাতিল নিশ্চিতকরণ",
            message = "আপনি কি নিশ্চিতভাবে ${tx.memberName}-এর ${Formatters.formatTaka(tx.amount)} (${tx.txType.bnLabel}) লেনদেনটি বাতিল ও ব্যালেন্স সমন্বয় করতে চান?",
            onConfirm = {
                onReverseTransaction(tx.id, "প্রশাসক কর্তৃক বাতিল")
                reverseTarget = null
            },
            onDismiss = { reverseTarget = null }
        )
    }
}

@Composable
private fun SavingsTransactionDialog(
    type: TransactionType,
    members: List<Member>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (memberId: String, amount: Double, dateStr: String, note: String) -> Unit
) {
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (type == TransactionType.DEPOSIT) "সঞ্চয় জমা করুন" else "টাকা উত্তোলন করুন",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDeep
                )

                if (members.isEmpty()) {
                    Text(
                        text = "কোনো সক্রিয় সদস্য পাওয়া যায়নি। প্রথমে একজন সক্রিয় সদস্য নিবন্ধন করুন।",
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Box {
                        OutlinedButton(
                            onClick = { memberMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedMember?.let { "${it.name} (${Formatters.toBengaliDigits(it.memberCode)})" }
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
                                    text = {
                                        Text("${m.name} (${Formatters.toBengaliDigits(m.memberCode)}) • ব্যালেন্স: ${Formatters.formatTaka(m.savingsBalance)}")
                                    },
                                    onClick = {
                                        selectedMember = m
                                        memberMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedMember?.let { m ->
                        Surface(
                            color = MintContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "বর্তমান সঞ্চয় ব্যালেন্স: ${Formatters.formatTaka(m.savingsBalance)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldDeep,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("টাকার পরিমাণ (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("savings_amount_input")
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
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(text = errorMsg!!, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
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
                            val amt = Formatters.parseAmount(amountText)
                            when {
                                amt == null || amt <= 0.0 -> errorMsg = "সঠিক টাকার পরিমাণ লিখুন।"
                                !Formatters.isValidDateStr(dateStr) -> errorMsg = "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।"
                                type == TransactionType.WITHDRAWAL && amt > member.savingsBalance + 0.001 ->
                                    errorMsg = "অপর্যাপ্ত ব্যালেন্স! সর্বোচ্চ ${Formatters.formatTaka(member.savingsBalance)} উত্তোলন করা যাবে।"
                                else -> {
                                    errorMsg = null
                                    onSubmit(member.id, amt, dateStr, note)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("submit_savings_button")
                    ) {
                        Text("সংরক্ষণ করুন")
                    }
                }
            }
        }
    }
}
