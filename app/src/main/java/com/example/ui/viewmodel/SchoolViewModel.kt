package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.NetworkMonitor
import com.example.data.firebase.SchoolRepository
import com.example.data.local.OutboxStatus
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeRecord
import com.example.data.model.ParentRecord
import com.example.data.model.RequirementRecord
import com.example.data.model.SchoolProfile
import com.example.data.model.SnapshotResult
import com.example.data.model.StaffRecord
import com.example.data.model.SyncBannerState
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SchoolViewModel(
    private val repository: SchoolRepository,
    private val networkMonitor: NetworkMonitor,
    private val currentUserId: String
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncedAtMs = MutableStateFlow<Long?>(null)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = networkMonitor.isCurrentlyOnline()
        )

    private fun <T> Flow<SnapshotResult<T>>.toUiStateFlow(
        fallbackError: String
    ): StateFlow<UiState<SnapshotResult<T>>> =
        map<SnapshotResult<T>, UiState<SnapshotResult<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val attendanceState: StateFlow<UiState<SnapshotResult<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId)
            .toUiStateFlow("Failed to load attendance records")

    val feesState: StateFlow<UiState<SnapshotResult<FeeRecord>>> =
        repository.observeFees(currentUserId)
            .toUiStateFlow("Failed to load fee records")

    val requirementsState: StateFlow<UiState<SnapshotResult<RequirementRecord>>> =
        repository.observeRequirements(currentUserId)
            .toUiStateFlow("Failed to load requirements")

    val staffState: StateFlow<UiState<SnapshotResult<StaffRecord>>> =
        repository.observeStaff(currentUserId)
            .toUiStateFlow("Failed to load teaching staff")

    val parentsState: StateFlow<UiState<SnapshotResult<ParentRecord>>> =
        repository.observeParents(currentUserId)
            .toUiStateFlow("Failed to load parent directory")

    val schoolProfileState: StateFlow<UiState<SnapshotResult<SchoolProfile>>> =
        repository.observeSchoolProfile(currentUserId)
            .toUiStateFlow("Failed to load school profile")

    val outboxItems: StateFlow<List<SyncOutboxEntity>> =
        repository.observeOutbox(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val syncBannerState: StateFlow<SyncBannerState> = combine(
        isOnline,
        outboxItems,
        _isSyncing,
        _lastSyncedAtMs
    ) { online, outbox, syncing, lastSynced ->
        val pendingCount = outbox.size
        val failedCount = outbox.count { it.status == OutboxStatus.FAILED }
        SyncBannerState(
            isOnline = online,
            hasPendingWrites = pendingCount > 0,
            isFromCache = !online,
            queuedCount = pendingCount,
            failedCount = failedCount,
            isSyncing = syncing || outbox.any { it.status == OutboxStatus.SYNCING },
            lastSyncedAtMs = lastSynced
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SyncBannerState(isOnline = networkMonitor.isCurrentlyOnline())
    )

    init {
        // Mirror cloud updates into local SQLite when authenticated
        viewModelScope.launch {
            repository.startRemoteMirroring(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect()
        }

        // Automatically flush SQLite outbox whenever connectivity is restored or online with queued items
        viewModelScope.launch {
            combine(
                isOnline,
                outboxItems.map { items -> items.any { it.status == OutboxStatus.PENDING } }.distinctUntilChanged()
            ) { online, hasPending -> online && hasPending }
                .distinctUntilChanged()
                .collect { shouldSync ->
                    if (shouldSync) {
                        flushSyncQueueInternal(announceIfEmpty = false)
                    }
                }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _actionMessage.value = "Device is offline — ${outboxItems.value.size} item(s) safely queued in SQLite"
                return@launch
            }
            flushSyncQueueInternal(announceIfEmpty = true)
        }
    }

    private suspend fun flushSyncQueueInternal(announceIfEmpty: Boolean) {
        _isSyncing.value = true
        val res = repository.syncPendingQueue(currentUserId)
        _isSyncing.value = false
        res.fold(
            onSuccess = { count ->
                if (count > 0) {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _actionMessage.value = "Synced $count queued record(s) to cloud"
                } else if (announceIfEmpty) {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _actionMessage.value = "All SQLite records are synced with cloud"
                }
            },
            onFailure = { err ->
                if (announceIfEmpty) {
                    _actionMessage.value = err.localizedMessage ?: "Sync paused — items remain queued locally"
                }
            }
        )
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    private fun reportWriteResult(result: Result<Unit>, successText: String) {
        result.fold(
            onSuccess = {
                val pending = outboxItems.value.size
                _actionMessage.value = if (isOnline.value && pending == 0) {
                    "$successText & synced"
                } else if (!isOnline.value) {
                    "$successText locally in SQLite (queued for auto-sync)"
                } else {
                    "$successText (syncing...)"
                }
            },
            onFailure = { error ->
                _actionMessage.value = error.localizedMessage ?: "Unable to save locally"
            }
        )
    }

    fun saveAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveAttendance(record, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Attendance saved")
        }
    }

    fun toggleAttendanceStatus(recordId: String, status: AttendanceStatus) {
        viewModelScope.launch {
            val result = repository.updateAttendanceStatus(recordId, status, isOnline.value)
            reportWriteResult(result, "Marked ${status.label}")
        }
    }

    fun saveFee(record: FeeRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveFee(record, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Fee transaction saved")
        }
    }

    fun recordFullFeePayment(record: FeeRecord) {
        saveFee(record.copy(paidAmount = record.totalAmount))
    }

    fun saveRequirement(record: RequirementRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveRequirement(record, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Requirement saved")
        }
    }

    fun incrementRequirementFulfilled(record: RequirementRecord) {
        val next = (record.quantityFulfilled + 1L).coerceAtMost(record.quantityNeeded)
        saveRequirement(record.copy(quantityFulfilled = next))
    }

    fun saveStaff(record: StaffRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveStaff(record, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Staff record saved")
        }
    }

    fun saveParent(record: ParentRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveParent(record, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Parent record saved")
        }
    }

    fun saveSchoolProfile(profile: SchoolProfile, existsInStore: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSchoolProfile(profile, existsInStore, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "School profile saved")
        }
    }

    fun deleteRecord(collectionName: String, docId: String, label: String) {
        viewModelScope.launch {
            val result = repository.deleteDocument(collectionName, docId, isOnline.value)
            reportWriteResult(result, "$label deleted")
        }
    }

    fun seedDemoSchoolRecords() {
        viewModelScope.launch {
            _isBusy.value = true
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val result = repository.seedDemoSchoolRecords(today, isOnline.value)
            _isBusy.value = false
            reportWriteResult(result, "Sample school data saved")
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
