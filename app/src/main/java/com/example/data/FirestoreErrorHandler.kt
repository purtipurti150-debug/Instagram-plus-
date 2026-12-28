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

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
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

fun toFriendlyHindiError(exception: Throwable?): String {
    val causes = generateSequence(exception) { it.cause }
    val firestoreError = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rawMessage = firestoreError?.message ?: exception?.localizedMessage ?: ""
    return when {
        rawMessage.contains("Quota exceeded", ignoreCase = true) ->
            "आज की क्लाउड सीमा पूरी हो गई है। कृपया कल दोबारा कोशिश करें।"
        firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "इस कार्य की अनुमति नहीं है। कृपया दोबारा लॉगिन करें।"
        firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "इंटरनेट कनेक्शन नहीं है। कृपया नेटवर्क जाँचें।"
        firestoreError?.code == FirebaseFirestoreException.Code.NOT_FOUND ->
            "यह सामग्री अब उपलब्ध नहीं है।"
        else -> "कुछ गलत हो गया। कृपया दोबारा प्रयास करें।"
    }
}
