package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ToggleOff
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.core.ImageUtils
import com.example.data.FinancialTransaction
import com.example.data.Loan
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.SocietySettings
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MintContainer

@Composable
fun MembersScreen(
    members: List<Member>,
    loans: List<Loan>,
    transactions: List<FinancialTransaction>,
    settings: SocietySettings,
    isBusy: Boolean,
    onRegisterMember: (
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
    ) -> Unit,
    onUpdateMember: (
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
    ) -> Unit,
    onToggleStatus: (Member) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<MemberStatus?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var confirmToggleMember by remember { mutableStateOf<Member?>(null) }

    val filteredMembers = remember(members, searchQuery, statusFilter) {
        val q = Formatters.toEnglishDigits(searchQuery.trim().lowercase())
        members.filter { m ->
            val statusOk = statusFilter == null || m.memberStatus == statusFilter
            val searchOk = q.isBlank() ||
                m.name.lowercase().contains(q) ||
                m.memberCode.lowercase().contains(q) ||
                m.phone.lowercase().contains(q) ||
                m.email.lowercase().contains(q)
            statusOk && searchOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "সদস্য ব্যবস্থাপনা",
                subtitle = "মোট ${Formatters.toBengaliDigits(members.size.toString())} জন • সক্রিয় ${Formatters.toBengaliDigits(members.count { it.memberStatus == MemberStatus.ACTIVE }.toString())} জন",
                trailing = {
                    Button(
                        onClick = {
                            editingMember = null
                            showFormDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.testTag("add_member_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "নতুন সদস্য")
                        Spacer(Modifier.width(6.dp))
                        Text("নতুন সদস্য")
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("সদস্য নাম, আইডি বা মোবাইল নম্বর দিয়ে খুঁজুন") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_search_input")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("সকল") }
                )
                FilterChip(
                    selected = statusFilter == MemberStatus.ACTIVE,
                    onClick = { statusFilter = MemberStatus.ACTIVE },
                    label = { Text("সক্রিয়") }
                )
                FilterChip(
                    selected = statusFilter == MemberStatus.INACTIVE,
                    onClick = { statusFilter = MemberStatus.INACTIVE },
                    label = { Text("নিষ্ক্রিয়") }
                )
            }
        }

        if (filteredMembers.isEmpty()) {
            item {
                EmptyStateView(
                    message = "কোনো সদস্য পাওয়া যায়নি",
                    hint = "নতুন সদস্য যুক্ত করতে উপরের 'নতুন সদস্য' বাটনে চাপ দিন।"
                )
            }
        } else {
            items(filteredMembers, key = { it.id }) { member ->
                val active = member.memberStatus == MemberStatus.ACTIVE
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MemberAvatar(name = member.name, photoBase64 = member.photoBase64, sizeDp = 52)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = if (active) MintContainer else MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = member.memberStatus.bnLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) EmeraldDeep else ErrorRed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "আইডি: ${Formatters.toBengaliDigits(member.memberCode)} • মোবাইল: ${Formatters.toBengaliDigits(member.phone)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (member.email.isNotBlank()) {
                                    Text(
                                        text = "ইমেইল: ${member.email}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MintContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("বর্তমান সঞ্চয়", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        Formatters.formatTaka(member.savingsBalance),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldDeep,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("বকেয়া ঋণ", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        Formatters.formatTaka(member.outstandingLoanBalance),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (member.outstandingLoanBalance > 0) ErrorRed else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    val mTx = transactions.filter { it.memberId == member.id && !it.reversed }
                                    val mLoans = loans.filter { it.memberId == member.id }
                                    try {
                                        val pdf = ExportHelper.generateMemberStatementPdf(
                                            context, member, mLoans, mTx, settings
                                        )
                                        ExportHelper.shareFile(context, pdf, "application/pdf", "হিসাব বিবরণী")
                                    } catch (_: Exception) {
                                        onFeedback("হিসাব বিবরণী তৈরি করতে সমস্যা হয়েছে")
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = "সদস্য হিসাব বিবরণী")
                            }
                            IconButton(
                                onClick = {
                                    editingMember = member
                                    showFormDialog = true
                                }
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "সম্পাদনা")
                            }
                            IconButton(
                                onClick = { confirmToggleMember = member }
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Outlined.ToggleOn else Icons.Outlined.ToggleOff,
                                    contentDescription = if (active) "নিষ্ক্রিয় করুন" else "সক্রিয় করুন",
                                    tint = if (active) EmeraldPrimary else ErrorRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        MemberFormDialog(
            existing = editingMember,
            isBusy = isBusy,
            onDismiss = { showFormDialog = false },
            onSave = { name, father, mother, phone, email, address, joinDate, initDep, photo, status ->
                val ex = editingMember
                if (ex == null) {
                    onRegisterMember(name, father, mother, phone, email, address, joinDate, initDep, photo, status) {
                        showFormDialog = false
                    }
                } else {
                    onUpdateMember(ex.id, name, father, mother, phone, email, address, photo, status) {
                        showFormDialog = false
                    }
                }
            }
        )
    }

    confirmToggleMember?.let { m ->
        val nextLabel = if (m.memberStatus == MemberStatus.ACTIVE) "নিষ্ক্রিয়" else "সক্রিয়"
        ConfirmationDialog(
            title = "সদস্যের অবস্থা পরিবর্তন",
            message = "আপনি কি নিশ্চিতভাবে ${m.name} (${Formatters.toBengaliDigits(m.memberCode)}) কে '$nextLabel' করতে চান?",
            onConfirm = {
                onToggleStatus(m)
                confirmToggleMember = null
            },
            onDismiss = { confirmToggleMember = null }
        )
    }
}

@Composable
private fun MemberFormDialog(
    existing: Member?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        fatherName: String,
        motherName: String,
        phone: String,
        email: String,
        address: String,
        joinDate: String,
        initialDeposit: Double,
        photoBase64: String,
        status: MemberStatus
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var fatherName by remember { mutableStateOf(existing?.fatherName ?: "") }
    var motherName by remember { mutableStateOf(existing?.motherName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var joinDate by remember { mutableStateOf(existing?.joinDate ?: Formatters.todayDateStr()) }
    var initialDepositText by remember { mutableStateOf(if (existing == null) "500" else existing.initialDeposit.toString()) }
    var photoBase64 by remember { mutableStateOf(existing?.photoBase64 ?: "") }
    var status by remember { mutableStateOf(existing?.memberStatus ?: MemberStatus.ACTIVE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.uriToCompressedBase64(context, uri)
            if (encoded != null) {
                photoBase64 = encoded
            } else {
                validationError = "ছবি প্রক্রিয়াকরণ করা যায়নি।"
            }
        }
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
                    text = if (existing == null) "নতুন সদস্য নিবন্ধন ফর্ম" else "সদস্যের তথ্য সম্পাদনা",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDeep
                )

                Surface(
                    color = MintContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (existing == null) "সদস্য আইডি: স্বয়ংক্রিয়ভাবে তৈরি হবে (JSS-...)" else "সদস্য আইডি: ${Formatters.toBengaliDigits(existing.memberCode)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldDeep,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Photo Picker row (Zero-Permission Android Photo Picker)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(name = name.ifBlank { "স" }, photoBase64 = photoBase64, sizeDp = 58)
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_member_photo_button")
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = "সদস্যের ছবি নির্বাচন")
                        Spacer(Modifier.width(6.dp))
                        Text("সদস্যের ছবি নির্বাচন করুন")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("সদস্যের নাম *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_name_input")
                )
                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text("পিতার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = motherName,
                    onValueChange = { motherName = it },
                    label = { Text("মাতার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google ইমেইল (সদস্য লগইনের জন্য)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ঠিকানা") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existing == null) {
                    OutlinedTextField(
                        value = joinDate,
                        onValueChange = { joinDate = it },
                        label = { Text("যোগদানের তারিখ (DD-MM-YYYY)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = initialDepositText,
                        onValueChange = { initialDepositText = it },
                        label = { Text("প্রাথমিক জমা (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_initial_deposit_input")
                    )
                }

                Text("সদস্যের অবস্থা", style = MaterialTheme.typography.labelLarge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = status == MemberStatus.ACTIVE,
                            onClick = { status = MemberStatus.ACTIVE }
                        )
                        Text("সক্রিয়")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = status == MemberStatus.INACTIVE,
                            onClick = { status = MemberStatus.INACTIVE }
                        )
                        Text("নিষ্ক্রিয়")
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium
                    )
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
                            val initDep = Formatters.parseAmount(initialDepositText) ?: 0.0
                            when {
                                name.trim().isBlank() -> validationError = "সদস্যের নাম লিখুন।"
                                Formatters.toEnglishDigits(phone.trim()).length < 5 -> validationError = "সঠিক মোবাইল নম্বর দিন।"
                                existing == null && !Formatters.isValidDateStr(joinDate) ->
                                    validationError = "তারিখ DD-MM-YYYY ফরম্যাটে লিখুন।"
                                existing == null && initDep < 0.0 ->
                                    validationError = "প্রাথমিক জমা ঋণাত্মক হতে পারবে না।"
                                else -> {
                                    validationError = null
                                    onSave(name, fatherName, motherName, phone, email, address, joinDate, initDep, photoBase64, status)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_member_button")
                    ) {
                        Text(if (existing == null) "নিবন্ধন করুন" else "সংরক্ষণ করুন")
                    }
                }
            }
        }
    }
}
