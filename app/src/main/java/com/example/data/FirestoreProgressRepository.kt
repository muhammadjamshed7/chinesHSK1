package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val PROGRESS_DOC_ID = "current"

class FirestoreProgressRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun progressDoc(uid: String) =
        db.collection("users").document(uid).collection("progress").document(PROGRESS_DOC_ID)

    fun observeProgress(expectedUid: String): Flow<CloudProgressSnapshot?> = flow {
        val uid = requireUserId()
        require(uid == expectedUid) { "Authenticated user does not match requested sync scope." }
        val docRef = progressDoc(uid)
        val path = docRef.path

        emitAll(
            docRef.snapshots()
                .map { snapshot -> CloudProgressSnapshot.fromDocumentSnapshot(snapshot) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProgress(snapshot: CloudProgressSnapshot): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/progress/$PROGRESS_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = progressDoc(uid)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(snapshot.toUpdateMap()).await()
            } else {
                docRef.set(snapshot.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProgress(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/progress/$PROGRESS_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = progressDoc(uid)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
