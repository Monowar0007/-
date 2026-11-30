package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.core.Formatters
import com.example.data.FinancialTransaction
import com.example.data.Loan
import com.example.data.LoanInstallment
import com.example.data.Member
import com.example.data.SocietySettings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MintContainer

@Composable
fun MemberPortalHomeScreen(
    member: Member,
    loans: List<Loan>,
    transactions: List<FinancialTransaction>,
    settings: SocietySettings,
    onOpenReceipt: (FinancialTransaction) -> Unit,
    onNavigateLoans: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldDeep),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MemberAvatar(name = member.name, photoBase64 = member.photoBase64, sizeDp = 62)
                        Column {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "সদস্য আইডি: ${Formatters.toBengaliDigits(member.memberCode)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MintContainer
                            )
                            Text(
                                text = "অবস্থা: ${member.memberStatus.bnLabel} • যোগদান: ${Formatters.toBengaliDigits(member.joinDate)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MintContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Text(
                        text = "মোবাইল: ${Formatters.toBengaliDigits(member.phone)} • ঠিকানা: ${member.address.ifBlank { "নির্ধারিত নয়" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Personal Balances
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "বর্তমান সঞ্চয় ব্যালেন্স",
                    value = Formatters.formatTaka(member.savingsBalance),
                    icon = Icons.Outlined.Savings,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "বকেয়া ঋণ ব্যালেন্স",
                    value = Formatters.formatTaka(member.outstandingLoanBalance),
                    icon = Icons.Outlined.RequestQuote,
                    accentColor = if (member.outstandingLoanBalance > 0) ErrorRed else EmeraldDeep,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "মোট সঞ্চয় জমা",
                    value = Formatters.formatTaka(member.totalSavings),
                    icon = Icons.Outlined.Savings,
                    accentColor = EmeraldDeep,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "মোট উত্তোলন",
                    value = Formatters.formatTaka(member.totalWithdrawals),
                    icon = Icons.Outlined.AccountBalanceWallet,
                    accentColor = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Statement & Loan Application quick actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        try {
                            val pdf = ExportHelper.generateMemberStatementPdf(
                                context, member, loans, transactions.filter { !it.reversed }, settings
                            )
                            ExportHelper.shareFile(context, pdf, "application/pdf", "ব্যক্তিগত হিসাব বিবরণী")
                            onFeedback("ব্যক্তিগত হিসাব বিবরণী PDF তৈরি হয়েছে")
                        } catch (_: Exception) {
                            onFeedback("বিবরণী তৈরি করতে সমস্যা হয়েছে")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("download_statement_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("বিবরণী ডাউনলোড")
                }

                OutlinedButton(
                    onClick = onNavigateLoans,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("ঋণের আবেদন / বিবরণ")
                }
            }
        }

        item {
            SectionHeader(
                title = "আমার সাম্প্রতিক লেনদেন",
                subtitle = "আপনার ব্যক্তিগত সঞ্চয় ও কিস্তির রেকর্ড"
            )
        }

        if (transactions.isEmpty()) {
            item {
                EmptyStateView(
                    message = "কোনো লেনদেন পাওয়া যায়নি",
                    hint = "সমিতির মাধ্যমে জমা বা কিস্তি প্রদান করলে এখানে দেখা যাবে।"
                )
            }
        } else {
            items(transactions.take(10), key = { it.id }) { tx ->
                TransactionSummaryCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}

@Composable
fun MemberSavingsHistoryScreen(
    member: Member,
    transactions: List<FinancialTransaction>,
    onOpenReceipt: (FinancialTransaction) -> Unit
) {
    val savingsTx = transactions.filter {
        it.type == "DEPOSIT" || it.type == "WITHDRAWAL"
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "আমার সঞ্চয় বিবরণী",
                subtitle = "বর্তমান ব্যালেন্স: ${Formatters.formatTaka(member.savingsBalance)}"
            )
        }
        if (savingsTx.isEmpty()) {
            item {
                EmptyStateView(message = "কোনো সঞ্চয় লেনদেন নেই")
            }
        } else {
            items(savingsTx, key = { it.id }) { tx ->
                TransactionSummaryCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}

@Composable
fun UnlinkedAccountScreen(
    email: String,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "সদস্য প্রোফাইল সংযুক্ত নয়",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDeep,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = MintContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "লগইনকৃত ইমেইল: $email",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDeep,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "নিরাপত্তার স্বার্থে শুধুমাত্র প্রশাসক কর্তৃক নিবন্ধিত সদস্যরাই পোর্টালে প্রবেশ করতে পারেন। অনুগ্রহ করে জান্নাত সমবায় সমিতির প্রশাসককে আপনার উপরের Google ইমেইলটি আপনার সদস্য প্রোফাইলে যুক্ত করতে বলুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f)) {
                        Text("লগআউট")
                    }
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("পুনরায় যাচাই")
                    }
                }
            }
        }
    }
}
