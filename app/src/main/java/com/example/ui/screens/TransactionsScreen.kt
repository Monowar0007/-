package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.FinancialTransaction
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader

@Composable
fun TransactionsScreen(
    transactions: List<FinancialTransaction>,
    onOpenReceipt: (FinancialTransaction) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }

    val filtered = remember(transactions, searchQuery, dateFilter, typeFilter) {
        val q = Formatters.toEnglishDigits(searchQuery.trim().lowercase())
        val d = Formatters.toEnglishDigits(dateFilter.trim())
        transactions.filter { tx ->
            val tOk = typeFilter == null || tx.txType == typeFilter
            val dOk = d.isBlank() || tx.dateStr.contains(d)
            val qOk = q.isBlank() ||
                tx.memberName.lowercase().contains(q) ||
                tx.memberCode.lowercase().contains(q) ||
                tx.receiptNumber.lowercase().contains(q) ||
                tx.transactionCode.lowercase().contains(q)
            tOk && dOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "সকল লেনদেন",
                subtitle = "মোট ${Formatters.toBengaliDigits(filtered.size.toString())}টি লেনদেন (রশিদ দেখতে লেনদেনে চাপ দিন)"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("সদস্য, রশিদ বা লেনদেন আইডি দিয়ে খুঁজুন") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    label = { Text("তারিখ ফিল্টার (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { typeFilter = null },
                    label = { Text("সকল") }
                )
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = typeFilter == t,
                        onClick = { typeFilter = t },
                        label = { Text(t.bnLabel) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    message = "কোনো লেনদেন পাওয়া যায়নি",
                    hint = "অন্য ফিল্টার বা তারিখ দিয়ে চেষ্টা করুন।"
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                TransactionSummaryCard(tx = tx, onClick = { onOpenReceipt(tx) })
            }
        }
    }
}
