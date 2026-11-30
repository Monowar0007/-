package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun toBengaliErrorMessage(exception: Throwable): String {
    val causes = generateSequence(exception) { it.cause }
    val firestoreEx = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rawMsg = (firestoreEx?.message ?: exception.message ?: "").lowercase()
    return when {
        firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "অনুমতি নেই: এই কাজটি করার জন্য আপনার অনুমোদন নেই।"
        firestoreEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            rawMsg.contains("network") || rawMsg.contains("unavailable") ->
            "ইন্টারনেট সংযোগ বিচ্ছিন্ন। অনুগ্রহ করে সংযোগ পরীক্ষা করুন।"
        rawMsg.contains("quota") ->
            "দৈনিক ডাটাবেস সীমা অতিক্রম করেছে। আগামীকাল পুনরায় চেষ্টা করুন।"
        !exception.message.isNullOrBlank() && exception is IllegalArgumentException ->
            exception.message!!
        !exception.message.isNullOrBlank() && exception is IllegalStateException ->
            exception.message!!
        else -> "তথ্য প্রক্রিয়াকরণে ত্রুটি হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    }
}
