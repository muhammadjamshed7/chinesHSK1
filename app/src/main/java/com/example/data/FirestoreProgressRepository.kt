package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreProgressRepository(private val db: FirebaseFirestore, private val uid: String) {
    constructor(context: Context, uid: String) : this(
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)), uid)

    private fun requireOwner() {
        check(Firebase.auth.currentUser?.uid == uid) { "The signed-in account changed." }
    }

    private val doc get() = db.collection("users").document(uid).collection("progress").document("current")

    fun serverChanges(): Flow<Unit> = doc.snapshots(MetadataChanges.INCLUDE)
        .filter { !it.metadata.isFromCache && !it.metadata.hasPendingWrites() }
        .map { requireOwner() }

    suspend fun readServer(): CloudProgressSnapshot? {
        requireOwner()
        return CloudProgressSnapshot.fromDocumentSnapshot(doc.get(Source.SERVER).await())
            ?.also { check(it.userId == uid) }
    }

    suspend fun commit(
        baseline: CloudProgressSnapshot?,
        pending: CloudLocalStore.Pending,
        deviceId: String
    ): CloudProgressSnapshot {
        requireOwner()
        check(pending.target.userId == uid)
        val result = db.runTransaction { transaction ->
            requireOwner()
            val document = transaction.get(doc)
            val remote = CloudProgressSnapshot.fromDocumentSnapshot(document)?.also { check(it.userId == uid) }
            if (remote != null && remote.appliedOperations[deviceId] == pending.id) return@runTransaction remote
            val merged = CloudProgressMerge.combine(if (remote == null) null else baseline, pending.target, remote)
            // Do not evict receipts: losing one can cause a retried operation to be applied twice.
            val receipts = (remote?.appliedOperations.orEmpty() + (deviceId to pending.id))
            check(receipts.size <= 100) { "This account has too many synced installations." }
            val final = merged.copy(userId = uid, appliedOperations = receipts)
            if (document.exists()) transaction.update(doc, final.toUpdateMap())
            else transaction.set(doc, final.toCreateMap(uid))
            final
        }.await()
        requireOwner()
        return result
    }

    suspend fun deleteProgress() {
        requireOwner()
        doc.delete().await()
    }
}
