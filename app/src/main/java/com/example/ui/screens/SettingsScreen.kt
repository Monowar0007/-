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
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.core.ExportHelper
import com.example.core.Formatters
import com.example.data.AuditLog
import com.example.data.RepaymentMethod
import com.example.data.SocietySettings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MintContainer

@Composable
fun SettingsScreen(
    settings: SocietySettings,
    auditLogs: List<AuditLog>,
    isBusy: Boolean,
    onSaveSettings: (
        societyName: String,
        englishName: String,
        address: String,
        phone: String,
        defaultInterestRate: Double,
        defaultMethod: RepaymentMethod,
        defaultDurationMonths: Int
    ) -> Unit,
    onExportBackup: (onReady: (String) -> Unit) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current

    var societyName by remember(settings) { mutableStateOf(settings.societyName) }
    var englishName by remember(settings) { mutableStateOf(settings.englishName) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var rateText by remember(settings) { mutableStateOf(settings.defaultInterestRate.toString()) }
    var durationText by remember(settings) { mutableStateOf(settings.defaultDurationMonths.toString()) }
    var method by remember(settings) { mutableStateOf(RepaymentMethod.fromRaw(settings.defaultRepaymentMethod)) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "সেটিংস ও নিরাপত্তা",
                subtitle = "সমিতির তথ্য, ঋণের সুদের হার, ব্যাকআপ এবং অডিট লগ"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "সমিতি ও ঋণ নীতিমালা কনফিগারেশন",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDeep,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = societyName,
                        onValueChange = { societyName = it },
                        label = { Text("সমিতির নাম (বাংলা)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = englishName,
                        onValueChange = { englishName = it },
                        label = { Text("সমিতির ইংরেজি নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("ঠিকানা") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("অফিস মোবাইল নম্বর") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("ডিফল্ট সুদের হার (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("ডিফল্ট মেয়াদ (মাস)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("ডিফল্ট ঋণ পরিশোধ পদ্ধতি", style = MaterialTheme.typography.labelLarge)
                    Column {
                        RepaymentMethod.entries.forEach { rm ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = method == rm, onClick = { method = rm })
                                Text(rm.bnLabel)
                            }
                        }
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(validationError!!, color = ErrorRed)
                    }

                    Button(
                        enabled = !isBusy,
                        onClick = {
                            val r = Formatters.parseAmount(rateText)
                            val d = Formatters.parseIntInput(durationText)
                            when {
                                societyName.trim().length < 2 -> validationError = "সমিতির নাম লিখুন।"
                                r == null || r < 0.0 || r > 100.0 -> validationError = "সুদের হার ০ থেকে ১০০% হতে হবে।"
                                d == null || d !in 1..240 -> validationError = "মেয়াদ ১ থেকে ২৪০ মাসের মধ্যে হতে হবে।"
                                else -> {
                                    validationError = null
                                    onSaveSettings(societyName, englishName, address, phone, r, method, d)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_settings_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("সেটিংস সংরক্ষণ করুন")
                    }
                }
            }
        }

        // Backup & Recovery
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ডাটা ব্যাকআপ ও পুনরুদ্ধার নীতিমালা",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDeep,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "সমিতির সকল সদস্য, সঞ্চয়, ঋণ ও লেনদেনের JSON ব্যাকআপ ডাউনলোড করে নিরাপদে সংরক্ষণ করুন। Cloud Firestore-এ সকল আর্থিক রেকর্ড স্বয়ংক্রিয়ভাবে অ্যাটমিক ট্রানজেকশন ও অডিট লগসহ সংরক্ষিত থাকে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            onExportBackup { json ->
                                try {
                                    val file = ExportHelper.writeBackupJsonFile(context, json)
                                    ExportHelper.shareFile(context, file, "application/json", "সমিতির ব্যাকআপ সংরক্ষণ")
                                    onFeedback("সম্পূর্ণ ব্যাকআপ JSON তৈরি হয়েছে")
                                } catch (_: Exception) {
                                    onFeedback("ব্যাকআপ সংরক্ষণে সমস্যা হয়েছে")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("পূর্ণ ডাটা ব্যাকআপ (JSON) এক্সপোর্ট করুন")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "অডিট লগ (আর্থিক ও প্রশাসনিক রেকর্ড)",
                subtitle = "প্রতিটি পরিবর্তনের সময় ও ব্যবহারকারীর প্রমাণ"
            )
        }

        if (auditLogs.isEmpty()) {
            item {
                EmptyStateView(
                    message = "এখনো কোনো অডিট লগ নেই",
                    hint = "প্রথম লেনদেন বা সদস্য যুক্ত হলে এখানে রেকর্ড প্রদর্শিত হবে।"
                )
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(color = MintContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = log.action,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldDeep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = Formatters.formatDateTimeDhaka(log.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "ব্যবহারকারী: ${log.actorEmail.ifBlank { log.actorUid }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
