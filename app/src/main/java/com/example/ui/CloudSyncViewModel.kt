package com.example.ui

import android.content.Context
import com.example.data.CloudLocalStore
import com.example.util.AccountStorage
import com.example.util.reauthenticateForDeletion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.data.CloudProgressMerge
import com.example.data.FirestoreProgressRepository
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withTimeoutOrNull

enum class SyncStatus { IDLE, SYNCING, SYNCED, ERROR }

/** One coordinator for the active account, owned by the signed-in composition. */
class CloudSyncViewModel(
    private val userId: String,
    private val repository: FirestoreProgressRepository,
    private val journal: CloudLocalStore
) {
    private val _syncStatus = MutableStateFlow(SyncStatus.IDLE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()
    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()
    private val manual = MutableStateFlow(0L)
    private var paused = false
    private val mutex = Mutex()

    fun requestSync() { manual.value++ }
    fun prepareForSignOut() { paused = true }

    @OptIn(FlowPreview::class)
    suspend fun run(viewModel: JimiViewModel) {
        val retry = flow {
            while (true) {
                delay(30_000)
                if (_syncStatus.value == SyncStatus.ERROR) emit(Unit)
            }
        }
        val remote = repository.serverChanges().retryWhen { error, attempt ->
            if (error is CancellationException) return@retryWhen false
            _syncMessage.value = handleFirestoreError(error, OperationType.GET)
            _syncStatus.value = SyncStatus.ERROR
            delay((2_000L * (attempt + 1).coerceAtMost(15)).coerceAtMost(30_000L))
            true
        }
        // Debounce edits; collect, not collectLatest, so an in-flight transaction is never replaced
        // by a new local edit. A durable pending operation is retried after process death.
        merge(viewModel.syncRevision.map { Unit }, manual.map { Unit }, remote, retry)
            .debounce(1_000)
            .collect {
                if (!paused && viewModel.accountUid.value == userId) mutex.withLock {
                    if (journal.deletionPending()) {
                        _syncStatus.value = SyncStatus.ERROR
                        _syncMessage.value = "Account deletion pending. Retry Delete account to finish."
                    } else if (!paused) synchronize(viewModel)
                }
            }
    }

    suspend fun deleteAccount(context: Context): Boolean {
        paused = true
        return mutex.withLock {
            _syncStatus.value = SyncStatus.SYNCING
            try {
                reauthenticateForDeletion(context, userId)
                journal.markDeletionPending()
                val user = Firebase.auth.currentUser ?: error("Sign in first.")
                check(user.uid == userId)
                // Delete the user's data before deleting the authenticated identity.
                // Pending marker prevents any subsequent auto-sync from recreating it.
                repository.deleteProgress()
                user.delete().await()
                AccountStorage.clearAccount(context.applicationContext, userId)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncStatus.value = SyncStatus.ERROR
                _syncMessage.value = if (journal.deletionPending())
                    "Account deletion pending. Retry Delete account to finish."
                else "Account deletion cancelled or unavailable. Your account is unchanged."
                paused = false
                false
            } finally {
                if (!journal.deletionPending()) paused = false
            }
        }
    }

    private suspend fun synchronize(viewModel: JimiViewModel) {
        _syncStatus.value = SyncStatus.SYNCING
        try {
            val baseline = journal.baseline()
            val local = viewModel.buildCloudSnapshot(userId).contentOnly()
            val existingPending = journal.pending()
            val pending = existingPending ?: if (baseline == null || local != baseline) journal.begin(local) else null
            val server = withTimeoutOrNull(25_000) {
                if (pending != null) repository.commit(baseline, pending, journal.deviceId)
                else repository.readServer() ?: repository.commit(null, journal.begin(local), journal.deviceId)
            }
            if (server == null) {
                _syncStatus.value = SyncStatus.ERROR
                _syncMessage.value = "Cloud sync timed out. Your progress is saved on this device."
                return
            }
            if (paused || viewModel.accountUid.value != userId) return
            // Keep edits made while the server request was in flight, relative to the submitted
            // local snapshot. A remote reset deliberately discards edits from its old generation.
            val submitted = (pending?.target ?: local).contentOnly()
            val latest = viewModel.buildCloudSnapshot(userId).contentOnly()
            val working = if (baseline == null && submitted.resetId != server.resetId && latest.resetId == submitted.resetId) {
                CloudProgressMerge.combine(submitted.copy(resetId = server.resetId), latest.copy(resetId = server.resetId), server).contentOnly()
            } else CloudProgressMerge.combine(submitted, latest, server).contentOnly()
            journal.acknowledge(server, working)
            viewModel.applyCloudSnapshot(working)
            if (working != server.contentOnly()) requestSync()
            _syncStatus.value = SyncStatus.SYNCED
            _syncMessage.value = if (baseline != null && server.resetId != baseline.resetId && submitted.resetId == baseline.resetId)
                "Progress was reset on another device." else "Synced to cloud."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncStatus.value = SyncStatus.ERROR
            _syncMessage.value = handleFirestoreError(e, OperationType.WRITE)
        }
    }
}
