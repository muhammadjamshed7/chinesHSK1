package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType { GET, WRITE, DELETE }

fun handleFirestoreError(exception: Throwable, operationType: OperationType): String {
    val error = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val code = error?.code
    // Do not log raw exceptions, document paths, names, or account identifiers.
    Log.w("FirestoreError", "Operation ${operationType.name} failed: ${code?.name ?: "LOCAL_ERROR"}")
    return when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Cloud access denied. Check your Firebase setup."
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> "Please sign in again to sync."
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Cloud sync unavailable. Your progress is saved on this device."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> "Cloud sync limit reached. Try again later."
        else -> "Couldn't sync right now. Your local progress is safe."
    }
}
