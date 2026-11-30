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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.DashboardSummary
import com.example.data.FinancialTransaction
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonthlyFinancialChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatCard
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MintContainer
import com.example.ui.theme.TealSecondary

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    recentTransactions: List<FinancialTransaction>,
    onNavigateRoute: (String) -> Unit,
    onOpenReceipt: (FinancialTransaction) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Highlighted Society Cash Balance Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldDeep),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalance,
                            contentDescription = "নগদ ব্যালেন্স",
                            tint = MintContainer
                        )
                        Text(
                            text = "সমিতির বর্তমান নগদ ব্যালেন্স",
                            style = MaterialTheme.typography.titleMedium,
                            color = MintContainer
                        )
                    }
                    Text(
                        text = Formatters.formatTaka(summary.currentCashBalance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.testTag("dashboard_cash_balance")
                    )
                    Text(
                        text = "তারিখ: ${Formatters.toBengaliDigits(Formatters.todayDateStr())} (এশিয়া/ঢাকা)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onNavigateRoute("members") },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_members_button")
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("সদস্য")
                }
                OutlinedButton(
                    onClick = { onNavigateRoute("savings") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_savings_button")
                ) {
                    Icon(Icons.Outlined.Savings, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("সঞ্চয় জমা")
                }
                OutlinedButton(
                    onClick = { onNavigateRoute("installments") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_installments_button")
                ) {
                    Icon(Icons.Outlined.Payments, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("কিস্তি")
                }
            }
        }

        // 10 Required Dashboard Metrics in 2-column grid
        item {
            SectionHeader(
                title = "আর্থিক সারসংক্ষেপ",
                subtitle = "সকল হিসাব যাচাইকৃত ডাটাবেস থেকে সরাসরি সংকলিত"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "মোট সদস্য সংখ্যা",
                    value = Formatters.toBengaliDigits(summary.totalMembers.toString()),
                    icon = Icons.Outlined.Group,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("members") }
                )
                StatCard(
                    title = "সক্রিয় সদস্য",
                    value = Formatters.toBengaliDigits(summary.activeMembers.toString()),
                    icon = Icons.Outlined.VerifiedUser,
                    accentColor = TealSecondary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("members") }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "মোট সঞ্চয়",
                    value = Formatters.formatTaka(summary.totalSavings),
                    icon = Icons.Outlined.Savings,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("savings") }
                )
                StatCard(
                    title = "মোট উত্তোলন",
                    value = Formatters.formatTaka(summary.totalWithdrawals),
                    icon = Icons.Outlined.AccountBalanceWallet,
                    accentColor = ErrorRed,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("withdrawals") }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "মোট ঋণ বিতরণ",
                    value = Formatters.formatTaka(summary.totalLoanDisbursed),
                    icon = Icons.Outlined.RequestQuote,
                    accentColor = GoldAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("loans") }
                )
                StatCard(
                    title = "মোট ঋণ আদায়",
                    value = Formatters.formatTaka(summary.totalLoanCollected),
                    icon = Icons.Outlined.Payments,
                    accentColor = EmeraldDeep,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("installments") }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "মোট বকেয়া ঋণ",
                    value = Formatters.formatTaka(summary.totalOutstandingLoan),
                    icon = Icons.Outlined.ReceiptLong,
                    accentColor = ErrorRed,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("loans") }
                )
                StatCard(
                    title = "আজকের মোট জমা",
                    value = Formatters.formatTaka(summary.todayDeposit),
                    icon = Icons.Outlined.ArrowDownward,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("savings") }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "আজকের মোট উত্তোলন",
                    value = Formatters.formatTaka(summary.todayWithdrawal),
                    icon = Icons.Outlined.ArrowUpward,
                    accentColor = ErrorRed,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("withdrawals") }
                )
                StatCard(
                    title = "আজকের তারিখ",
                    value = Formatters.toBengaliDigits(Formatters.todayDateStr()),
                    icon = Icons.Outlined.Today,
                    accentColor = TealSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Chart
        item {
            MonthlyFinancialChart(series = summary.monthlySeries)
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "সাম্প্রতিক লেনদেন",
                trailing = {
                    OutlinedButton(onClick = { onNavigateRoute("transactions") }) {
                        Text("সব দেখুন")
                    }
                }
            )
        }

        if (recentTransactions.isEmpty()) {
            item {
                EmptyStateView(
                    message = "এখনো কোনো লেনদেন রেকর্ড হয়নি",
                    hint = "নতুন সদস্য যুক্ত করে বা সঞ্চয় জমা দিয়ে শুরু করুন।"
                )
            }
        } else {
            items(recentTransactions.take(6), key = { it.id }) { tx ->
                TransactionSummaryCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}

@Composable
fun TransactionSummaryCard(
    tx: FinancialTransaction,
    onClick: () -> Unit
) {
    val isOutflow = tx.txType == TransactionType.WITHDRAWAL ||
        tx.txType == TransactionType.LOAN_DISBURSEMENT ||
        tx.txType == TransactionType.EXPENSE
    val amountColor = if (tx.reversed) MaterialTheme.colorScheme.onSurfaceVariant
    else if (isOutflow) ErrorRed else EmeraldDeep

    Card(
        onClick = onClick,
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
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (tx.reversed) MaterialTheme.colorScheme.errorContainer else MintContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (tx.reversed) "বাতিল" else tx.txType.bnLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tx.reversed) ErrorRed else EmeraldDeep,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = Formatters.toBengaliDigits(tx.receiptNumber),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = tx.memberName + if (tx.memberCode.isNotBlank()) " (${Formatters.toBengaliDigits(tx.memberCode)})" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${Formatters.toBengaliDigits(tx.dateStr)} • ${tx.note.ifBlank { tx.transactionCode }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = Formatters.formatTaka(tx.amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}
