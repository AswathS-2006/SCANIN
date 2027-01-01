package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerArray = JSONArray()
    currentUser?.providerData?.forEach { profile ->
        providerArray.put(
            JSONObject()
                .put("providerId", profile.providerId)
                .put("email", profile.email ?: JSONObject.NULL)
                .put("displayName", profile.displayName ?: JSONObject.NULL)
        )
    }

    val errJson = JSONObject()
        .put("error", error.message ?: error.javaClass.simpleName)
        .put("operationType", operationType.value)
        .put("path", path ?: JSONObject.NULL)
        .put(
            "authInfo",
            JSONObject()
                .put("userId", currentUser?.uid ?: JSONObject.NULL)
                .put("email", currentUser?.email ?: JSONObject.NULL)
                .put("emailVerified", currentUser?.isEmailVerified ?: false)
                .put("providerInfo", providerArray)
        )

    Log.e("FirestoreError", errJson.toString(), error)
}
