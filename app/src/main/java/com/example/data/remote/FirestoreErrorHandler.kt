package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

fun handleFirestoreError(
    exception: Exception,
    operationType: OperationType,
    path: String?,
) {
    val user = Firebase.auth.currentUser
    val providerIds = JSONArray().apply {
        user?.providerData?.forEach { info ->
            put(info.providerId)
        }
    }
    val authInfo = JSONObject().apply {
        put("userId", user?.uid ?: JSONObject.NULL)
        put("email", user?.email ?: JSONObject.NULL)
        put("emailVerified", user?.isEmailVerified ?: false)
        put("providerIds", providerIds)
    }
    val payload = JSONObject().apply {
        put("error", exception.message ?: exception.javaClass.simpleName)
        put("operationType", operationType.name)
        put("path", path ?: JSONObject.NULL)
        put("authInfo", authInfo)
    }
    Log.e("FirestoreError", payload.toString(), exception)
}
