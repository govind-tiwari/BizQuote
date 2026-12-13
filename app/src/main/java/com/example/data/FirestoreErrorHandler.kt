package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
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

internal fun maskEmailForLogs(email: String?): String? {
    val trimmed = email?.trim().orEmpty()
    if (trimmed.isBlank()) return null
    val atIndex = trimmed.indexOf('@')
    if (atIndex <= 1 || atIndex == trimmed.lastIndex) return "***"
    return "${trimmed.first()}***${trimmed.substring(atIndex)}"
}

internal fun maskUidForLogs(uid: String?): String? {
    val trimmed = uid?.trim().orEmpty()
    if (trimmed.isBlank()) return null
    return if (trimmed.length <= 6) "***" else "${trimmed.take(4)}***${trimmed.takeLast(2)}"
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", maskEmailForLogs(provider.email))
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", maskUidForLogs(currentUser?.uid))
        put("email", maskEmailForLogs(currentUser?.email))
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
