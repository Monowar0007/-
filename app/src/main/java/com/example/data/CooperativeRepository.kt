package com.example.data

import android.content.Context
import com.example.R
import com.example.core.Formatters
import com.example.core.LoanCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.round

class CooperativeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val SETTINGS_DOC_ID = "society_config"
        const val BOOTSTRAP_ADMIN_EMAIL = "mdmonowarhossen007@gmail.com"
        private fun round2(v: Double): Double = round(v * 100.0) / 100.0
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("ব্যবহারকারী লগইন করা অবস্থায় নেই।")

    private fun currentUserEmail(): String =
        auth.currentUser?.email?.trim()?.lowercase() ?: ""

    private fun <T> Flow<T>.logFirestoreErrors(path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exToLog = firestoreError ?: (error as? Exception)
            if (exToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exToLog, OperationType.LIST, path)
            }
            throw error
        }

    suspend fun resolveUserRole(): Result<Pair<UserRole, Member?>> {
        val uid = auth.currentUser?.uid ?: return Result.success(UserRole.UNLINKED to null)
        val user = auth.currentUser
        val email = user?.email?.trim()?.lowercase() ?: ""
        val emailVerified = user?.isEmailVerified == true

        return try {
            if (emailVerified && email == BOOTSTRAP_ADMIN_EMAIL) {
                ensureAdminAndSettings(uid, email, user?.displayName ?: "প্রধান প্রশাসক")
                return Result.success(UserRole.ADMIN to null)
            }

            val adminDoc = db.collection("admins").document(uid).get().await()
            if (adminDoc.exists()) {
                ensureDefaultSettingsInternal(uid)
                return Result.success(UserRole.ADMIN to null)
            }

            // Member lookup: first by authUid, then by verified email
            val byUid = db.collection("members")
                .whereEqualTo("authUid", uid)
                .limit(1)
                .get()
                .await()
                .toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()

            if (byUid != null) {
                return Result.success(UserRole.MEMBER to byUid)
            }

            if (emailVerified && email.isNotBlank()) {
                val byEmail = db.collection("members")
                    .whereEqualTo("email", email)
                    .limit(1)
                    .get()
                    .await()
                    .toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull()

                if (byEmail != null) {
                    if (byEmail.authUid.isBlank()) {
                        db.collection("members").document(byEmail.id)
                            .update(
                                mapOf(
                                    "authUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            .await()
                    }
                    return Result.success(UserRole.MEMBER to byEmail.copy(authUid = uid))
                }
            }

            Result.success(UserRole.UNLINKED to null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            Result.failure(e)
        }
    }

    private suspend fun ensureAdminAndSettings(uid: String, email: String, name: String) {
        val adminRef = db.collection("admins").document(uid)
        val snap = adminRef.get().await()
        if (!snap.exists()) {
            adminRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to email,
                    "name" to name.ifBlank { "প্রশাসক" }.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        ensureDefaultSettingsInternal(uid)
    }

    private suspend fun ensureDefaultSettingsInternal(uid: String) {
        val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
        val snap = settingsRef.get().await()
        if (!snap.exists()) {
            settingsRef.set(
                mapOf(
                    "societyName" to "জান্নাত সমবায় সমিতি",
                    "englishName" to "Jannat Cooperative Society",
                    "address" to "ঢাকা, বাংলাদেশ",
                    "phone" to "01700000000",
                    "defaultInterestRate" to 10.0,
                    "defaultRepaymentMethod" to RepaymentMethod.FLAT.name,
                    "defaultDurationMonths" to 12,
                    "memberSequence" to 1000,
                    "receiptSequence" to 1000,
                    "loanSequence" to 1000,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- Real-Time Observers ---

    fun observeSettings(): Flow<SocietySettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("settings").document(SETTINGS_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(SocietySettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: SocietySettings(id = SETTINGS_DOC_ID)
                }
                .logFirestoreErrors("settings/$SETTINGS_DOC_ID", uid)
        )
    }

    fun observeAllMembers(): Flow<List<Member>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors("members", uid)
        )
    }

    fun observeMyMember(uid: String, email: String): Flow<Member?> = flow {
        val currentUid = requireUserId()
        val query = if (email.isNotBlank()) {
            db.collection("members").whereEqualTo("authUid", currentUid)
        } else {
            db.collection("members").whereEqualTo("authUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }
                .logFirestoreErrors("members", currentUid)
        )
    }

    fun observeAllTransactions(): Flow<List<FinancialTransaction>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors("transactions", uid)
        )
    }

    fun observeMemberTransactions(uid: String): Flow<List<FinancialTransaction>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("transactions")
                .whereEqualTo("memberAuthUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors("transactions", currentUid)
        )
    }

    fun observeAllLoans(): Flow<List<Loan>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("loans")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Loan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors("loans", uid)
        )
    }

    fun observeMemberLoans(uid: String): Flow<List<Loan>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("loans")
                .whereEqualTo("memberAuthUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Loan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors("loans", currentUid)
        )
    }

    fun observeAllInstallments(): Flow<List<LoanInstallment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("installments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LoanInstallment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<LoanInstallment> { it.dueEpochDays }.thenBy { it.installmentNumber })
                }
                .logFirestoreErrors("installments", uid)
        )
    }

    fun observeMemberInstallments(uid: String): Flow<List<LoanInstallment>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("installments")
                .whereEqualTo("memberAuthUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LoanInstallment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<LoanInstallment> { it.dueEpochDays }.thenBy { it.installmentNumber })
                }
                .logFirestoreErrors("installments", currentUid)
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors("audit_logs", uid)
        )
    }

    // --- Atomic Financial & Member Operations ---

    suspend fun registerMember(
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
    ): Result<Pair<Member, FinancialTransaction?>> {
        val path = "members"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val cleanName = name.trim()
            val cleanPhone = Formatters.toEnglishDigits(phone.trim())
            val cleanEmail = email.trim().lowercase()
            val cleanJoinDate = Formatters.toEnglishDigits(joinDate.trim()).ifBlank { Formatters.todayDateStr() }
            require(cleanName.isNotBlank()) { "সদস্যের নাম আবশ্যক।" }
            require(cleanPhone.length >= 5) { "সঠিক মোবাইল নম্বর দিন।" }
            require(Formatters.isValidDateStr(cleanJoinDate)) { "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।" }
            require(initialDeposit >= 0.0) { "প্রাথমিক জমা ঋণাত্মক হতে পারবে না।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val memberRef = db.collection("members").document()
            val txRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            val result = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val currentMemSeq = settingsSnap.getLong("memberSequence") ?: 1000L
                val currentReceiptSeq = settingsSnap.getLong("receiptSequence") ?: 1000L
                val nextMemSeq = currentMemSeq + 1L
                val nextReceiptSeq = if (initialDeposit > 0.0) currentReceiptSeq + 1L else currentReceiptSeq

                val memberCode = "JSS-$nextMemSeq"
                val depositRounded = round2(initialDeposit)

                // Initialize or update settings
                if (!settingsSnap.exists()) {
                    tx.set(
                        settingsRef,
                        mapOf(
                            "societyName" to "জান্নাত সমবায় সমিতি",
                            "englishName" to "Jannat Cooperative Society",
                            "address" to "ঢাকা, বাংলাদেশ",
                            "phone" to "01700000000",
                            "defaultInterestRate" to 10.0,
                            "defaultRepaymentMethod" to RepaymentMethod.FLAT.name,
                            "defaultDurationMonths" to 12,
                            "memberSequence" to nextMemSeq,
                            "receiptSequence" to nextReceiptSeq,
                            "loanSequence" to 1000L,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        settingsRef,
                        mapOf(
                            "memberSequence" to nextMemSeq,
                            "receiptSequence" to nextReceiptSeq,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val memberMap = mapOf(
                    "memberCode" to memberCode,
                    "name" to cleanName.take(120),
                    "fatherName" to fatherName.trim().take(120),
                    "motherName" to motherName.trim().take(120),
                    "phone" to cleanPhone.take(30),
                    "email" to cleanEmail.take(150),
                    "address" to address.trim().take(300),
                    "joinDate" to cleanJoinDate,
                    "initialDeposit" to depositRounded,
                    "photoBase64" to photoBase64.take(180_000),
                    "status" to status.name,
                    "authUid" to "",
                    "totalSavings" to depositRounded,
                    "totalWithdrawals" to 0.0,
                    "savingsBalance" to depositRounded,
                    "totalLoanTaken" to 0.0,
                    "totalLoanPaid" to 0.0,
                    "outstandingLoanBalance" to 0.0,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(memberRef, memberMap)

                var createdTx: FinancialTransaction? = null
                if (depositRounded > 0.0) {
                    val receiptNo = "RCP-$nextReceiptSeq"
                    val txCode = "TXN-${cleanJoinDate.replace("-", "")}-$nextReceiptSeq"
                    val monthKey = Formatters.monthKeyFromDateStr(cleanJoinDate)
                    val yearKey = Formatters.yearKeyFromDateStr(cleanJoinDate)
                    val txMap = mapOf(
                        "transactionCode" to txCode,
                        "receiptNumber" to receiptNo,
                        "memberId" to memberRef.id,
                        "memberCode" to memberCode,
                        "memberName" to cleanName.take(120),
                        "memberAuthUid" to "",
                        "memberEmail" to cleanEmail.take(150),
                        "type" to TransactionType.DEPOSIT.name,
                        "amount" to depositRounded,
                        "previousBalance" to 0.0,
                        "newBalance" to depositRounded,
                        "loanId" to "",
                        "installmentNumber" to 0,
                        "dateStr" to cleanJoinDate,
                        "monthKey" to monthKey,
                        "yearKey" to yearKey,
                        "note" to "সদস্য নিবন্ধন প্রাথমিক জমা",
                        "reversed" to false,
                        "reversedByTxId" to "",
                        "createdByUid" to uid,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(txRef, txMap)
                    createdTx = FinancialTransaction(
                        id = txRef.id,
                        transactionCode = txCode,
                        receiptNumber = receiptNo,
                        memberId = memberRef.id,
                        memberCode = memberCode,
                        memberName = cleanName,
                        memberEmail = cleanEmail,
                        type = TransactionType.DEPOSIT.name,
                        amount = depositRounded,
                        previousBalance = 0.0,
                        newBalance = depositRounded,
                        dateStr = cleanJoinDate,
                        monthKey = monthKey,
                        yearKey = yearKey,
                        note = "সদস্য নিবন্ধন প্রাথমিক জমা",
                        createdByUid = uid,
                        createdByEmail = actorEmail
                    )
                }

                tx.set(
                    logRef,
                    mapOf(
                        "action" to "MEMBER_CREATED",
                        "entityType" to "MEMBER",
                        "entityId" to memberRef.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "নতুন সদস্য নিবন্ধন: $cleanName ($memberCode)",
                        "amount" to depositRounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val memberObj = Member(
                    id = memberRef.id,
                    memberCode = memberCode,
                    name = cleanName,
                    fatherName = fatherName.trim(),
                    motherName = motherName.trim(),
                    phone = cleanPhone,
                    email = cleanEmail,
                    address = address.trim(),
                    joinDate = cleanJoinDate,
                    initialDeposit = depositRounded,
                    photoBase64 = photoBase64,
                    status = status.name,
                    totalSavings = depositRounded,
                    savingsBalance = depositRounded,
                    createdByUid = uid
                )
                memberObj to createdTx
            }.await()

            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMember(
        memberId: String,
        name: String,
        fatherName: String,
        motherName: String,
        phone: String,
        email: String,
        address: String,
        photoBase64: String,
        status: MemberStatus
    ): Result<Unit> {
        val path = "members/$memberId"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            require(memberId.isNotBlank()) { "সদস্য আইডি সঠিক নয়।" }
            require(name.trim().isNotBlank()) { "সদস্যের নাম আবশ্যক।" }
            require(Formatters.toEnglishDigits(phone.trim()).length >= 5) { "সঠিক মোবাইল নম্বর দিন।" }

            val memberRef = db.collection("members").document(memberId)
            val logRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                tx.update(
                    memberRef,
                    mapOf(
                        "name" to name.trim().take(120),
                        "fatherName" to fatherName.trim().take(120),
                        "motherName" to motherName.trim().take(120),
                        "phone" to Formatters.toEnglishDigits(phone.trim()).take(30),
                        "email" to email.trim().lowercase().take(150),
                        "address" to address.trim().take(300),
                        "photoBase64" to photoBase64.take(180_000),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "MEMBER_UPDATED",
                        "entityType" to "MEMBER",
                        "entityId" to memberId,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "সদস্য তথ্য হালনাগাদ: ${name.trim()} (${status.bnLabel})",
                        "amount" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemberStatus(member: Member): Result<Unit> {
        val nextStatus = if (member.memberStatus == MemberStatus.ACTIVE) MemberStatus.INACTIVE else MemberStatus.ACTIVE
        return updateMember(
            memberId = member.id,
            name = member.name,
            fatherName = member.fatherName,
            motherName = member.motherName,
            phone = member.phone,
            email = member.email,
            address = member.address,
            photoBase64 = member.photoBase64,
            status = nextStatus
        )
    }

    suspend fun recordSavingsTransaction(
        memberId: String,
        type: TransactionType,
        amount: Double,
        dateStr: String,
        note: String
    ): Result<FinancialTransaction> {
        require(type == TransactionType.DEPOSIT || type == TransactionType.WITHDRAWAL) {
            "সঞ্চয় লেনদেনের ধরন সঠিক নয়।"
        }
        val path = "transactions"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val roundedAmount = round2(amount)
            val cleanDate = Formatters.toEnglishDigits(dateStr.trim()).ifBlank { Formatters.todayDateStr() }
            require(roundedAmount > 0.0) { "টাকার পরিমাণ শূন্যের বেশি হতে হবে।" }
            require(Formatters.isValidDateStr(cleanDate)) { "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val memberRef = db.collection("members").document(memberId)
            val txRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            val createdTx = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val memberSnap = tx.get(memberRef)
                check(memberSnap.exists()) { "সদস্যের তথ্য পাওয়া যায়নি।" }

                val status = memberSnap.getString("status") ?: MemberStatus.ACTIVE.name
                if (status != MemberStatus.ACTIVE.name) {
                    throw IllegalStateException("নিষ্ক্রিয় সদস্যের জন্য লেনদেন করা যাবে না।")
                }

                val currentSavings = memberSnap.getDouble("totalSavings") ?: 0.0
                val currentWithdrawals = memberSnap.getDouble("totalWithdrawals") ?: 0.0
                val currentBalance = memberSnap.getDouble("savingsBalance") ?: 0.0
                val memberCode = memberSnap.getString("memberCode") ?: ""
                val memberName = memberSnap.getString("name") ?: ""
                val memberAuthUid = memberSnap.getString("authUid") ?: ""
                val memberEmail = memberSnap.getString("email") ?: ""

                if (type == TransactionType.WITHDRAWAL && roundedAmount > currentBalance + 0.001) {
                    throw IllegalStateException("অপর্যাপ্ত সঞ্চয় ব্যালেন্স! বর্তমান ব্যালেন্স: ${Formatters.formatTaka(currentBalance)}")
                }

                val nextSeq = (settingsSnap.getLong("receiptSequence") ?: 1000L) + 1L
                val receiptNo = "RCP-$nextSeq"
                val txCode = "TXN-${cleanDate.replace("-", "")}-$nextSeq"
                val monthKey = Formatters.monthKeyFromDateStr(cleanDate)
                val yearKey = Formatters.yearKeyFromDateStr(cleanDate)

                val newBalance = if (type == TransactionType.DEPOSIT) {
                    round2(currentBalance + roundedAmount)
                } else {
                    round2((currentBalance - roundedAmount).coerceAtLeast(0.0))
                }
                val newTotalSavings = if (type == TransactionType.DEPOSIT) round2(currentSavings + roundedAmount) else currentSavings
                val newTotalWithdrawals = if (type == TransactionType.WITHDRAWAL) round2(currentWithdrawals + roundedAmount) else currentWithdrawals

                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptSequence" to nextSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    memberRef,
                    mapOf(
                        "totalSavings" to newTotalSavings,
                        "totalWithdrawals" to newTotalWithdrawals,
                        "savingsBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txMap = mapOf(
                    "transactionCode" to txCode,
                    "receiptNumber" to receiptNo,
                    "memberId" to memberId,
                    "memberCode" to memberCode,
                    "memberName" to memberName,
                    "memberAuthUid" to memberAuthUid,
                    "memberEmail" to memberEmail,
                    "type" to type.name,
                    "amount" to roundedAmount,
                    "previousBalance" to currentBalance,
                    "newBalance" to newBalance,
                    "loanId" to "",
                    "installmentNumber" to 0,
                    "dateStr" to cleanDate,
                    "monthKey" to monthKey,
                    "yearKey" to yearKey,
                    "note" to note.trim().take(300),
                    "reversed" to false,
                    "reversedByTxId" to "",
                    "createdByUid" to uid,
                    "createdByEmail" to actorEmail,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(txRef, txMap)

                tx.set(
                    logRef,
                    mapOf(
                        "action" to if (type == TransactionType.DEPOSIT) "DEPOSIT_RECORDED" else "WITHDRAWAL_RECORDED",
                        "entityType" to "TRANSACTION",
                        "entityId" to txRef.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "${type.bnLabel}: $memberName ($memberCode) - ${Formatters.formatTaka(roundedAmount)}",
                        "amount" to roundedAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                FinancialTransaction(
                    id = txRef.id,
                    transactionCode = txCode,
                    receiptNumber = receiptNo,
                    memberId = memberId,
                    memberCode = memberCode,
                    memberName = memberName,
                    memberAuthUid = memberAuthUid,
                    memberEmail = memberEmail,
                    type = type.name,
                    amount = roundedAmount,
                    previousBalance = currentBalance,
                    newBalance = newBalance,
                    dateStr = cleanDate,
                    monthKey = monthKey,
                    yearKey = yearKey,
                    note = note.trim(),
                    createdByUid = uid,
                    createdByEmail = actorEmail
                )
            }.await()

            Result.success(createdTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSocietyIncomeOrExpense(
        type: TransactionType,
        title: String,
        amount: Double,
        dateStr: String,
        note: String
    ): Result<FinancialTransaction> {
        require(type == TransactionType.INCOME || type == TransactionType.EXPENSE) {
            "আয় বা ব্যয় ধরন নির্বাচন করুন।"
        }
        val path = "transactions"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val roundedAmount = round2(amount)
            val cleanDate = Formatters.toEnglishDigits(dateStr.trim()).ifBlank { Formatters.todayDateStr() }
            require(title.trim().isNotBlank()) { "বিবরণ আবশ্যক।" }
            require(roundedAmount > 0.0) { "পরিমাণ শূন্যের বেশি হতে হবে।" }
            require(Formatters.isValidDateStr(cleanDate)) { "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val txRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            val createdTx = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val nextSeq = (settingsSnap.getLong("receiptSequence") ?: 1000L) + 1L
                val receiptNo = "RCP-$nextSeq"
                val txCode = "TXN-${cleanDate.replace("-", "")}-$nextSeq"
                val monthKey = Formatters.monthKeyFromDateStr(cleanDate)
                val yearKey = Formatters.yearKeyFromDateStr(cleanDate)

                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptSequence" to nextSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "transactionCode" to txCode,
                        "receiptNumber" to receiptNo,
                        "memberId" to "",
                        "memberCode" to "",
                        "memberName" to title.trim().take(120),
                        "memberAuthUid" to "",
                        "memberEmail" to "",
                        "type" to type.name,
                        "amount" to roundedAmount,
                        "previousBalance" to 0.0,
                        "newBalance" to 0.0,
                        "loanId" to "",
                        "installmentNumber" to 0,
                        "dateStr" to cleanDate,
                        "monthKey" to monthKey,
                        "yearKey" to yearKey,
                        "note" to note.trim().take(300),
                        "reversed" to false,
                        "reversedByTxId" to "",
                        "createdByUid" to uid,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to if (type == TransactionType.INCOME) "INCOME_RECORDED" else "EXPENSE_RECORDED",
                        "entityType" to "TRANSACTION",
                        "entityId" to txRef.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "${type.bnLabel}: ${title.trim()} - ${Formatters.formatTaka(roundedAmount)}",
                        "amount" to roundedAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                FinancialTransaction(
                    id = txRef.id,
                    transactionCode = txCode,
                    receiptNumber = receiptNo,
                    memberName = title.trim(),
                    type = type.name,
                    amount = roundedAmount,
                    dateStr = cleanDate,
                    monthKey = monthKey,
                    yearKey = yearKey,
                    note = note.trim(),
                    createdByUid = uid,
                    createdByEmail = actorEmail
                )
            }.await()

            Result.success(createdTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reverseTransaction(transactionId: String, reason: String): Result<Unit> {
        val path = "transactions/$transactionId"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val origRef = db.collection("transactions").document(transactionId)
            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val revTxRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                val origSnap = tx.get(origRef)
                check(origSnap.exists()) { "লেনদেনটি পাওয়া যায়নি।" }
                val alreadyReversed = origSnap.getBoolean("reversed") ?: false
                check(!alreadyReversed) { "এই লেনদেনটি ইতিমধ্যে বাতিল করা হয়েছে।" }

                val type = TransactionType.fromRaw(origSnap.getString("type") ?: "")
                check(type != TransactionType.REVERSAL) { "সমন্বয় লেনদেন পুনরায় বাতিল করা যায় না।" }

                val amount = origSnap.getDouble("amount") ?: 0.0
                val memberId = origSnap.getString("memberId") ?: ""
                val memberCode = origSnap.getString("memberCode") ?: ""
                val memberName = origSnap.getString("memberName") ?: ""
                val memberAuthUid = origSnap.getString("memberAuthUid") ?: ""
                val memberEmail = origSnap.getString("memberEmail") ?: ""
                val loanId = origSnap.getString("loanId") ?: ""
                val instNum = (origSnap.getLong("installmentNumber") ?: 0L).toInt()

                val settingsSnap = tx.get(settingsRef)
                val memberSnap = if (memberId.isNotBlank()) tx.get(db.collection("members").document(memberId)) else null
                val loanSnap = if (loanId.isNotBlank()) tx.get(db.collection("loans").document(loanId)) else null
                val instRef = if (loanId.isNotBlank() && instNum > 0) {
                    db.collection("installments").document("${loanId}_inst_$instNum")
                } else null
                val instSnap = if (instRef != null) tx.get(instRef) else null

                val nextSeq = (settingsSnap.getLong("receiptSequence") ?: 1000L) + 1L
                val today = Formatters.todayDateStr()
                val receiptNo = "RCP-$nextSeq"
                val revCode = "REV-${today.replace("-", "")}-$nextSeq"

                var prevBal = 0.0
                var newBal = 0.0

                if (memberSnap != null && memberSnap.exists()) {
                    val memberRef = db.collection("members").document(memberId)
                    val totalSavings = memberSnap.getDouble("totalSavings") ?: 0.0
                    val totalWithdrawals = memberSnap.getDouble("totalWithdrawals") ?: 0.0
                    val savingsBalance = memberSnap.getDouble("savingsBalance") ?: 0.0
                    val totalLoanPaid = memberSnap.getDouble("totalLoanPaid") ?: 0.0
                    val outstandingLoan = memberSnap.getDouble("outstandingLoanBalance") ?: 0.0

                    when (type) {
                        TransactionType.DEPOSIT -> {
                            check(savingsBalance >= amount - 0.001) { "উত্তোলন হয়ে যাওয়ায় এই জমা বাতিল করা সম্ভব নয়।" }
                            prevBal = savingsBalance
                            newBal = round2((savingsBalance - amount).coerceAtLeast(0.0))
                            tx.update(
                                memberRef,
                                mapOf(
                                    "totalSavings" to round2((totalSavings - amount).coerceAtLeast(0.0)),
                                    "savingsBalance" to newBal,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        TransactionType.WITHDRAWAL -> {
                            prevBal = savingsBalance
                            newBal = round2(savingsBalance + amount)
                            tx.update(
                                memberRef,
                                mapOf(
                                    "totalWithdrawals" to round2((totalWithdrawals - amount).coerceAtLeast(0.0)),
                                    "savingsBalance" to newBal,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        TransactionType.INSTALLMENT -> {
                            prevBal = outstandingLoan
                            newBal = round2(outstandingLoan + amount)
                            tx.update(
                                memberRef,
                                mapOf(
                                    "totalLoanPaid" to round2((totalLoanPaid - amount).coerceAtLeast(0.0)),
                                    "outstandingLoanBalance" to newBal,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            if (loanSnap != null && loanSnap.exists()) {
                                val loanPaid = loanSnap.getDouble("totalPaid") ?: 0.0
                                val loanRem = loanSnap.getDouble("remainingBalance") ?: 0.0
                                val paidCnt = (loanSnap.getLong("paidInstallments") ?: 0L).toInt()
                                tx.update(
                                    db.collection("loans").document(loanId),
                                    mapOf(
                                        "totalPaid" to round2((loanPaid - amount).coerceAtLeast(0.0)),
                                        "remainingBalance" to round2(loanRem + amount),
                                        "paidInstallments" to (paidCnt - 1).coerceAtLeast(0),
                                        "status" to LoanStatus.ACTIVE.name,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            if (instRef != null && instSnap != null && instSnap.exists()) {
                                tx.update(
                                    instRef,
                                    mapOf(
                                        "status" to InstallmentStatus.DUE.name,
                                        "paidAmount" to 0.0,
                                        "paidDate" to "",
                                        "transactionId" to "",
                                        "receiptNumber" to "",
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }
                        else -> {}
                    }
                }

                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptSequence" to nextSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    origRef,
                    mapOf(
                        "reversed" to true,
                        "reversedByTxId" to revTxRef.id
                    )
                )
                tx.set(
                    revTxRef,
                    mapOf(
                        "transactionCode" to revCode,
                        "receiptNumber" to receiptNo,
                        "memberId" to memberId,
                        "memberCode" to memberCode,
                        "memberName" to memberName,
                        "memberAuthUid" to memberAuthUid,
                        "memberEmail" to memberEmail,
                        "type" to TransactionType.REVERSAL.name,
                        "amount" to amount,
                        "previousBalance" to prevBal,
                        "newBalance" to newBal,
                        "loanId" to loanId,
                        "installmentNumber" to instNum,
                        "dateStr" to today,
                        "monthKey" to Formatters.monthKeyFromDateStr(today),
                        "yearKey" to Formatters.yearKeyFromDateStr(today),
                        "note" to "বাতিল: ${reason.ifBlank { origSnap.getString("transactionCode") ?: "" }}".take(300),
                        "reversed" to false,
                        "reversedByTxId" to "",
                        "createdByUid" to uid,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "TXN_REVERSED",
                        "entityType" to "TRANSACTION",
                        "entityId" to transactionId,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "লেনদেন বাতিল: ${origSnap.getString("transactionCode")} - ${Formatters.formatTaka(amount)}",
                        "amount" to amount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Loan & Installment Operations ---

    suspend fun submitLoanApplication(
        member: Member,
        principalAmount: Double,
        interestRatePercent: Double,
        method: RepaymentMethod,
        durationMonths: Int,
        purpose: String
    ): Result<Loan> {
        val path = "loans"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            require(member.id.isNotBlank()) { "সদস্য নির্বাচন করুন।" }
            require(member.memberStatus == MemberStatus.ACTIVE) { "শুধুমাত্র সক্রিয় সদস্য ঋণের আবেদন করতে পারবেন।" }

            val quote = LoanCalculator.calculateLoan(
                principalAmount = principalAmount,
                annualInterestRatePercent = interestRatePercent,
                durationMonths = durationMonths,
                method = method
            )
            val today = Formatters.todayDateStr()
            val loanRef = db.collection("loans").document()
            val loanCode = "LN-${System.currentTimeMillis().toString().takeLast(6)}"
            val logRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                tx.set(
                    loanRef,
                    mapOf(
                        "loanCode" to loanCode,
                        "memberId" to member.id,
                        "memberCode" to member.memberCode,
                        "memberName" to member.name,
                        "memberAuthUid" to member.authUid,
                        "memberEmail" to member.email,
                        "principalAmount" to quote.principalAmount,
                        "interestRatePercent" to quote.interestRatePercent,
                        "repaymentMethod" to quote.repaymentMethod.name,
                        "durationMonths" to quote.durationMonths,
                        "totalInterest" to quote.totalInterest,
                        "totalPayable" to quote.totalPayable,
                        "installmentAmount" to quote.installmentAmount,
                        "totalPaid" to 0.0,
                        "remainingBalance" to quote.totalPayable,
                        "paidInstallments" to 0,
                        "status" to LoanStatus.PENDING.name,
                        "applicationDate" to today,
                        "approvalDate" to "",
                        "disbursementDate" to "",
                        "purpose" to purpose.trim().take(300),
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "LOAN_APPLIED",
                        "entityType" to "LOAN",
                        "entityId" to loanRef.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "ঋণের আবেদন: ${member.name} (${member.memberCode}) - ${Formatters.formatTaka(quote.principalAmount)}",
                        "amount" to quote.principalAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                Loan(
                    id = loanRef.id,
                    loanCode = loanCode,
                    memberId = member.id,
                    memberCode = member.memberCode,
                    memberName = member.name,
                    principalAmount = quote.principalAmount,
                    interestRatePercent = quote.interestRatePercent,
                    repaymentMethod = quote.repaymentMethod.name,
                    durationMonths = quote.durationMonths,
                    totalInterest = quote.totalInterest,
                    totalPayable = quote.totalPayable,
                    installmentAmount = quote.installmentAmount,
                    remainingBalance = quote.totalPayable,
                    status = LoanStatus.PENDING.name,
                    applicationDate = today,
                    purpose = purpose.trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveOrRejectLoan(loan: Loan, approve: Boolean): Result<Unit> {
        val path = "loans/${loan.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val newStatus = if (approve) LoanStatus.APPROVED else LoanStatus.REJECTED
            val today = Formatters.todayDateStr()
            val loanRef = db.collection("loans").document(loan.id)
            val logRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                val snap = tx.get(loanRef)
                check(snap.exists()) { "ঋণের তথ্য পাওয়া যায়নি।" }
                val currentStatus = snap.getString("status") ?: ""
                check(currentStatus == LoanStatus.PENDING.name) { "শুধুমাত্র অপেক্ষমাণ ঋণ অনুমোদন বা বাতিল করা যায়।" }

                tx.update(
                    loanRef,
                    mapOf(
                        "status" to newStatus.name,
                        "approvalDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to if (approve) "LOAN_APPROVED" else "LOAN_REJECTED",
                        "entityType" to "LOAN",
                        "entityId" to loan.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "ঋণ ${newStatus.bnLabel}: ${loan.memberName} (${loan.loanCode})",
                        "amount" to loan.principalAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun disburseLoan(loan: Loan, disbursementDateStr: String = Formatters.todayDateStr()): Result<FinancialTransaction> {
        val path = "loans/${loan.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val cleanDate = Formatters.toEnglishDigits(disbursementDateStr.trim()).ifBlank { Formatters.todayDateStr() }
            require(Formatters.isValidDateStr(cleanDate)) { "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val loanRef = db.collection("loans").document(loan.id)
            val memberRef = db.collection("members").document(loan.memberId)
            val txRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            val createdTx = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val loanSnap = tx.get(loanRef)
                val memberSnap = tx.get(memberRef)

                check(loanSnap.exists()) { "ঋণের তথ্য পাওয়া যায়নি।" }
                check(memberSnap.exists()) { "সদস্যের তথ্য পাওয়া যায়নি।" }

                val currentStatus = loanSnap.getString("status") ?: ""
                check(currentStatus == LoanStatus.APPROVED.name) { "বিতরণের আগে ঋণ অনুমোদিত হতে হবে।" }

                val principal = loanSnap.getDouble("principalAmount") ?: loan.principalAmount
                val rate = loanSnap.getDouble("interestRatePercent") ?: loan.interestRatePercent
                val duration = (loanSnap.getLong("durationMonths") ?: loan.durationMonths.toLong()).toInt()
                val method = RepaymentMethod.fromRaw(loanSnap.getString("repaymentMethod") ?: loan.repaymentMethod)

                val scheduleResult = LoanCalculator.calculateLoan(
                    principalAmount = principal,
                    annualInterestRatePercent = rate,
                    durationMonths = duration,
                    method = method,
                    startDateStr = cleanDate
                )

                val nextSeq = (settingsSnap.getLong("receiptSequence") ?: 1000L) + 1L
                val receiptNo = "RCP-$nextSeq"
                val txCode = "TXN-${cleanDate.replace("-", "")}-$nextSeq"

                val prevTotalLoanTaken = memberSnap.getDouble("totalLoanTaken") ?: 0.0
                val prevOutstanding = memberSnap.getDouble("outstandingLoanBalance") ?: 0.0
                val newOutstanding = round2(prevOutstanding + scheduleResult.totalPayable)
                val memberAuthUid = memberSnap.getString("authUid") ?: ""
                val memberEmail = memberSnap.getString("email") ?: ""

                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptSequence" to nextSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    loanRef,
                    mapOf(
                        "status" to LoanStatus.ACTIVE.name,
                        "disbursementDate" to cleanDate,
                        "totalInterest" to scheduleResult.totalInterest,
                        "totalPayable" to scheduleResult.totalPayable,
                        "installmentAmount" to scheduleResult.installmentAmount,
                        "remainingBalance" to scheduleResult.totalPayable,
                        "memberAuthUid" to memberAuthUid,
                        "memberEmail" to memberEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    memberRef,
                    mapOf(
                        "totalLoanTaken" to round2(prevTotalLoanTaken + principal),
                        "outstandingLoanBalance" to newOutstanding,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Generate scheduled installments deterministically
                scheduleResult.schedule.forEach { item ->
                    val instRef = db.collection("installments").document("${loan.id}_inst_${item.installmentNumber}")
                    tx.set(
                        instRef,
                        mapOf(
                            "loanId" to loan.id,
                            "loanCode" to loan.loanCode,
                            "memberId" to loan.memberId,
                            "memberCode" to loan.memberCode,
                            "memberName" to loan.memberName,
                            "memberAuthUid" to memberAuthUid,
                            "memberEmail" to memberEmail,
                            "installmentNumber" to item.installmentNumber,
                            "dueDate" to item.dueDate,
                            "dueEpochDays" to item.dueEpochDays,
                            "principalComponent" to item.principalComponent,
                            "interestComponent" to item.interestComponent,
                            "dueAmount" to item.dueAmount,
                            "paidAmount" to 0.0,
                            "paidDate" to "",
                            "status" to InstallmentStatus.DUE.name,
                            "transactionId" to "",
                            "receiptNumber" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    txRef,
                    mapOf(
                        "transactionCode" to txCode,
                        "receiptNumber" to receiptNo,
                        "memberId" to loan.memberId,
                        "memberCode" to loan.memberCode,
                        "memberName" to loan.memberName,
                        "memberAuthUid" to memberAuthUid,
                        "memberEmail" to memberEmail,
                        "type" to TransactionType.LOAN_DISBURSEMENT.name,
                        "amount" to principal,
                        "previousBalance" to prevOutstanding,
                        "newBalance" to newOutstanding,
                        "loanId" to loan.id,
                        "installmentNumber" to 0,
                        "dateStr" to cleanDate,
                        "monthKey" to Formatters.monthKeyFromDateStr(cleanDate),
                        "yearKey" to Formatters.yearKeyFromDateStr(cleanDate),
                        "note" to "ঋণ বিতরণ (${loan.loanCode})",
                        "reversed" to false,
                        "reversedByTxId" to "",
                        "createdByUid" to uid,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "LOAN_DISBURSED",
                        "entityType" to "LOAN",
                        "entityId" to loan.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "ঋণ বিতরণ: ${loan.memberName} (${loan.loanCode}) - ${Formatters.formatTaka(principal)}",
                        "amount" to principal,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                FinancialTransaction(
                    id = txRef.id,
                    transactionCode = txCode,
                    receiptNumber = receiptNo,
                    memberId = loan.memberId,
                    memberCode = loan.memberCode,
                    memberName = loan.memberName,
                    memberAuthUid = memberAuthUid,
                    memberEmail = memberEmail,
                    type = TransactionType.LOAN_DISBURSEMENT.name,
                    amount = principal,
                    previousBalance = prevOutstanding,
                    newBalance = newOutstanding,
                    loanId = loan.id,
                    dateStr = cleanDate,
                    monthKey = Formatters.monthKeyFromDateStr(cleanDate),
                    yearKey = Formatters.yearKeyFromDateStr(cleanDate),
                    note = "ঋণ বিতরণ (${loan.loanCode})",
                    createdByUid = uid,
                    createdByEmail = actorEmail
                )
            }.await()

            Result.success(createdTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun payInstallment(
        installment: LoanInstallment,
        amountPaid: Double,
        paidDateStr: String,
        note: String
    ): Result<FinancialTransaction> {
        val path = "installments/${installment.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            val roundedAmount = round2(amountPaid)
            val cleanDate = Formatters.toEnglishDigits(paidDateStr.trim()).ifBlank { Formatters.todayDateStr() }
            require(roundedAmount > 0.0) { "কিস্তির পরিমাণ শূন্যের বেশি হতে হবে।" }
            require(Formatters.isValidDateStr(cleanDate)) { "তারিখ DD-MM-YYYY ফরম্যাটে হতে হবে।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val instRef = db.collection("installments").document(installment.id)
            val loanRef = db.collection("loans").document(installment.loanId)
            val memberRef = db.collection("members").document(installment.memberId)
            val txRef = db.collection("transactions").document()
            val logRef = db.collection("audit_logs").document()

            val createdTx = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val instSnap = tx.get(instRef)
                val loanSnap = tx.get(loanRef)
                val memberSnap = tx.get(memberRef)

                check(instSnap.exists()) { "কিস্তির তথ্য পাওয়া যায়নি।" }
                check(loanSnap.exists()) { "ঋণের তথ্য পাওয়া যায়নি।" }
                check(memberSnap.exists()) { "সদস্যের তথ্য পাওয়া যায়নি।" }

                // Duplicate payment prevention!
                val instStatus = instSnap.getString("status") ?: ""
                check(instStatus == InstallmentStatus.DUE.name) {
                    "এই কিস্তি ইতিমধ্যে পরিশোধ করা হয়েছে (ডুপ্লিকেট পেমেন্ট অনুমোদিত নয়)।"
                }

                val loanStatus = loanSnap.getString("status") ?: ""
                check(loanStatus == LoanStatus.ACTIVE.name) {
                    "শুধুমাত্র সক্রিয় ঋণের কিস্তি আদায় করা যাবে।"
                }

                val loanRemaining = loanSnap.getDouble("remainingBalance") ?: 0.0
                check(roundedAmount <= loanRemaining + 0.5) {
                    "বকেয়া ঋণের (${Formatters.formatTaka(loanRemaining)}) চেয়ে বেশি টাকা পরিশোধ করা যাবে না।"
                }

                val nextSeq = (settingsSnap.getLong("receiptSequence") ?: 1000L) + 1L
                val receiptNo = "RCP-$nextSeq"
                val txCode = "TXN-${cleanDate.replace("-", "")}-$nextSeq"

                val newLoanPaid = round2((loanSnap.getDouble("totalPaid") ?: 0.0) + roundedAmount)
                val newLoanRemaining = round2((loanRemaining - roundedAmount).coerceAtLeast(0.0))
                val newPaidCount = ((loanSnap.getLong("paidInstallments") ?: 0L).toInt()) + 1
                val newLoanStatus = if (newLoanRemaining <= 0.01) LoanStatus.COMPLETED.name else LoanStatus.ACTIVE.name

                val memberTotalLoanPaid = memberSnap.getDouble("totalLoanPaid") ?: 0.0
                val memberOutstanding = memberSnap.getDouble("outstandingLoanBalance") ?: 0.0
                val newMemberOutstanding = round2((memberOutstanding - roundedAmount).coerceAtLeast(0.0))
                val memberAuthUid = memberSnap.getString("authUid") ?: ""
                val memberEmail = memberSnap.getString("email") ?: ""

                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptSequence" to nextSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    instRef,
                    mapOf(
                        "status" to InstallmentStatus.PAID.name,
                        "paidAmount" to roundedAmount,
                        "paidDate" to cleanDate,
                        "transactionId" to txRef.id,
                        "receiptNumber" to receiptNo,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    loanRef,
                    mapOf(
                        "totalPaid" to newLoanPaid,
                        "remainingBalance" to newLoanRemaining,
                        "paidInstallments" to newPaidCount,
                        "status" to newLoanStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    memberRef,
                    mapOf(
                        "totalLoanPaid" to round2(memberTotalLoanPaid + roundedAmount),
                        "outstandingLoanBalance" to newMemberOutstanding,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "transactionCode" to txCode,
                        "receiptNumber" to receiptNo,
                        "memberId" to installment.memberId,
                        "memberCode" to installment.memberCode,
                        "memberName" to installment.memberName,
                        "memberAuthUid" to memberAuthUid,
                        "memberEmail" to memberEmail,
                        "type" to TransactionType.INSTALLMENT.name,
                        "amount" to roundedAmount,
                        "previousBalance" to loanRemaining,
                        "newBalance" to newLoanRemaining,
                        "loanId" to installment.loanId,
                        "installmentNumber" to installment.installmentNumber,
                        "dateStr" to cleanDate,
                        "monthKey" to Formatters.monthKeyFromDateStr(cleanDate),
                        "yearKey" to Formatters.yearKeyFromDateStr(cleanDate),
                        "note" to note.trim().ifBlank { "কিস্তি #${installment.installmentNumber} (${installment.loanCode})" }.take(300),
                        "reversed" to false,
                        "reversedByTxId" to "",
                        "createdByUid" to uid,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "INSTALLMENT_PAID",
                        "entityType" to "INSTALLMENT",
                        "entityId" to installment.id,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "কিস্তি আদায় (#${installment.installmentNumber}): ${installment.memberName} - ${Formatters.formatTaka(roundedAmount)}",
                        "amount" to roundedAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                FinancialTransaction(
                    id = txRef.id,
                    transactionCode = txCode,
                    receiptNumber = receiptNo,
                    memberId = installment.memberId,
                    memberCode = installment.memberCode,
                    memberName = installment.memberName,
                    memberAuthUid = memberAuthUid,
                    memberEmail = memberEmail,
                    type = TransactionType.INSTALLMENT.name,
                    amount = roundedAmount,
                    previousBalance = loanRemaining,
                    newBalance = newLoanRemaining,
                    loanId = installment.loanId,
                    installmentNumber = installment.installmentNumber,
                    dateStr = cleanDate,
                    monthKey = Formatters.monthKeyFromDateStr(cleanDate),
                    yearKey = Formatters.yearKeyFromDateStr(cleanDate),
                    note = note.trim().ifBlank { "কিস্তি #${installment.installmentNumber} (${installment.loanCode})" },
                    createdByUid = uid,
                    createdByEmail = actorEmail
                )
            }.await()

            Result.success(createdTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Settings & Backup ---

    suspend fun updateSettings(
        societyName: String,
        englishName: String,
        address: String,
        phone: String,
        defaultInterestRate: Double,
        defaultRepaymentMethod: RepaymentMethod,
        defaultDurationMonths: Int
    ): Result<Unit> {
        val path = "settings/$SETTINGS_DOC_ID"
        return try {
            val uid = requireUserId()
            val actorEmail = currentUserEmail()
            require(societyName.trim().length >= 2) { "সমিতির নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(defaultInterestRate in 0.0..100.0) { "সুদের হার ০ থেকে ১০০% এর মধ্যে হতে হবে।" }
            require(defaultDurationMonths in 1..240) { "মেয়াদ ১ থেকে ২৪০ মাসের মধ্যে হতে হবে।" }

            val settingsRef = db.collection("settings").document(SETTINGS_DOC_ID)
            val logRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                val snap = tx.get(settingsRef)
                val memSeq = snap.getLong("memberSequence") ?: 1000L
                val recSeq = snap.getLong("receiptSequence") ?: 1000L
                val loanSeq = snap.getLong("loanSequence") ?: 1000L

                tx.set(
                    settingsRef,
                    mapOf(
                        "societyName" to societyName.trim().take(120),
                        "englishName" to englishName.trim().ifBlank { "Jannat Cooperative Society" }.take(120),
                        "address" to address.trim().take(300),
                        "phone" to Formatters.toEnglishDigits(phone.trim()).take(30),
                        "defaultInterestRate" to round2(defaultInterestRate),
                        "defaultRepaymentMethod" to defaultRepaymentMethod.name,
                        "defaultDurationMonths" to defaultDurationMonths,
                        "memberSequence" to memSeq,
                        "receiptSequence" to recSeq,
                        "loanSequence" to loanSeq,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "action" to "SETTINGS_UPDATED",
                        "entityType" to "SETTINGS",
                        "entityId" to SETTINGS_DOC_ID,
                        "actorUid" to uid,
                        "actorEmail" to actorEmail,
                        "summary" to "সমিতির সেটিংস হালনাগাদ করা হয়েছে",
                        "amount" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun exportFullBackupJson(
        members: List<Member>,
        transactions: List<FinancialTransaction>,
        loans: List<Loan>,
        installments: List<LoanInstallment>,
        settings: SocietySettings
    ): Result<String> {
        return try {
            val root = JSONObject().apply {
                put("backupVersion", 1)
                put("exportedAt", Formatters.todayDateStr())
                put("societyName", settings.societyName)
                put("memberCount", members.size)
                put("transactionCount", transactions.size)
                put("loanCount", loans.size)
                put("installmentCount", installments.size)
                put("members", JSONArray().apply {
                    members.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("memberCode", m.memberCode)
                            put("name", m.name)
                            put("phone", m.phone)
                            put("status", m.status)
                            put("totalSavings", m.totalSavings)
                            put("totalWithdrawals", m.totalWithdrawals)
                            put("savingsBalance", m.savingsBalance)
                            put("outstandingLoanBalance", m.outstandingLoanBalance)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    transactions.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("transactionCode", t.transactionCode)
                            put("receiptNumber", t.receiptNumber)
                            put("memberCode", t.memberCode)
                            put("type", t.type)
                            put("amount", t.amount)
                            put("dateStr", t.dateStr)
                            put("reversed", t.reversed)
                        })
                    }
                })
                put("loans", JSONArray().apply {
                    loans.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id)
                            put("loanCode", l.loanCode)
                            put("memberCode", l.memberCode)
                            put("principalAmount", l.principalAmount)
                            put("totalPayable", l.totalPayable)
                            put("totalPaid", l.totalPaid)
                            put("remainingBalance", l.remainingBalance)
                            put("status", l.status)
                        })
                    }
                })
            }
            Result.success(root.toString(2))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
