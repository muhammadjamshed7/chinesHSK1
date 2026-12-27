package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudProgressSnapshot
import com.example.data.FirestoreProgressRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudSyncUiState {
    data object Loading : CloudSyncUiState
    data class Success(val snapshot: CloudProgressSnapshot?) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    ERROR
}

class CloudSyncViewModel(
    private val userId: String,
    private val repository: FirestoreProgressRepository
) : ViewModel() {

    val cloudState: StateFlow<CloudSyncUiState> = repository.observeProgress(userId)
        .map<CloudProgressSnapshot?, CloudSyncUiState> { CloudSyncUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(CloudSyncUiState.Error(rootError.localizedMessage ?: "Failed to sync cloud progress."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CloudSyncUiState.Loading
        )

    private val _syncStatus = MutableStateFlow(SyncStatus.IDLE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private var uploadJob: Job? = null
    private var lastAppliedUpdatedAtMillis: Long = -1L

    fun shouldApplyCloudSnapshot(snapshot: CloudProgressSnapshot): Boolean {
        val stamp = snapshot.updatedAt?.toDate()?.time ?: return false
        if (stamp <= lastAppliedUpdatedAtMillis) return false
        lastAppliedUpdatedAtMillis = stamp
        return true
    }

    fun uploadProgress(snapshot: CloudProgressSnapshot, silent: Boolean = false) {
        if (userId.isBlank()) return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            if (!silent) {
                _syncStatus.value = SyncStatus.SYNCING
                _syncMessage.value = null
            }
            val result = repository.saveProgress(snapshot.copy(userId = userId))
            result.fold(
                onSuccess = {
                    _syncStatus.value = SyncStatus.SYNCED
                    _syncMessage.value = "Synced to cloud."
                },
                onFailure = { error ->
                    _syncStatus.value = SyncStatus.ERROR
                    _syncMessage.value = error.localizedMessage ?: "Couldn't sync right now."
                }
            )
        }
    }

    fun deleteCloudProgress() {
        if (userId.isBlank()) return
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.SYNCING
            repository.deleteProgress().fold(
                onSuccess = {
                    lastAppliedUpdatedAtMillis = -1L
                    _syncStatus.value = SyncStatus.SYNCED
                    _syncMessage.value = "Cloud backup cleared."
                },
                onFailure = { error ->
                    _syncStatus.value = SyncStatus.ERROR
                    _syncMessage.value = error.localizedMessage ?: "Couldn't clear cloud backup."
                }
            )
        }
    }

    fun prepareForSignOut() {
        uploadJob?.cancel()
        uploadJob = null
    }
}
