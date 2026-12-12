package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties

enum class LocalSyncState(val label: String) {
    SYNCED("Synced"),
    PENDING("Queued locally"),
    FAILED("Sync retry needed");

    companion object {
        fun fromRaw(raw: String?): LocalSyncState =
            entries.firstOrNull { it.name == raw } ?: SYNCED
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    LATE("Late"),
    EXCUSED("Excused");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class FeeCategory(val label: String) {
    TUITION("Tuition"),
    TRANSPORT("Transport"),
    LAB("Lab & Tech"),
    UNIFORM("Uniform"),
    LIBRARY("Library"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): FeeCategory =
            entries.firstOrNull { it.name == raw } ?: TUITION
    }
}

enum class FeeStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    PENDING("Pending");

    companion object {
        fun fromRaw(raw: String?): FeeStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RequirementCategory(val label: String) {
    TEXTBOOKS("Textbooks"),
    UNIFORM("Uniform"),
    LAB_SUPPLIES("Lab Supplies"),
    STATIONERY("Stationery"),
    FACILITY("Facility"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): RequirementCategory =
            entries.firstOrNull { it.name == raw } ?: TEXTBOOKS
    }
}

enum class PriorityLevel(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String?): PriorityLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RequirementStatus(val label: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    FULFILLED("Fulfilled");

    companion object {
        fun fromRaw(raw: String?): RequirementStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class StaffStatus(val label: String) {
    ACTIVE("Active"),
    ON_LEAVE("On Leave");

    companion object {
        fun fromRaw(raw: String?): StaffStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ParentRelationship(val label: String) {
    MOTHER("Mother"),
    FATHER("Father"),
    GUARDIAN("Guardian"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): ParentRelationship =
            entries.firstOrNull { it.name == raw } ?: GUARDIAN
    }
}

enum class PreferredChannel(val label: String) {
    PHONE("Phone Call"),
    SMS("SMS"),
    EMAIL("Email");

    companion object {
        fun fromRaw(raw: String?): PreferredChannel =
            entries.firstOrNull { it.name == raw } ?: PHONE
    }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val grade: String = "",
    val date: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val notes: String? = null,
    val photoData: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun statusEnum(): AttendanceStatus = AttendanceStatus.fromRaw(status)
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
}

@Keep
@IgnoreExtraProperties
data class FeeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val grade: String = "",
    val category: String = FeeCategory.TUITION.name,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueDate: String = "",
    val status: String = FeeStatus.PENDING.name,
    val receiptNo: String? = null,
    val notes: String? = null,
    val photoData: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun categoryEnum(): FeeCategory = FeeCategory.fromRaw(category)
    fun statusEnum(): FeeStatus = FeeStatus.fromRaw(status)
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
    val balanceDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class RequirementRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = RequirementCategory.TEXTBOOKS.name,
    val targetGrade: String = "",
    val quantityNeeded: Long = 1L,
    val quantityFulfilled: Long = 0L,
    val priority: String = PriorityLevel.MEDIUM.name,
    val status: String = RequirementStatus.PENDING.name,
    val notes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun categoryEnum(): RequirementCategory = RequirementCategory.fromRaw(category)
    fun priorityEnum(): PriorityLevel = PriorityLevel.fromRaw(priority)
    fun statusEnum(): RequirementStatus = RequirementStatus.fromRaw(status)
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
}

@Keep
@IgnoreExtraProperties
data class StaffRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val employeeId: String = "",
    val department: String = "",
    val role: String = "",
    val qualification: String = "",
    val email: String = "",
    val phone: String = "",
    val room: String? = null,
    val status: String = StaffStatus.ACTIVE.name,
    val joinedYear: Long = 2024L,
    val photoData: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun statusEnum(): StaffStatus = StaffStatus.fromRaw(status)
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
}

@Keep
@IgnoreExtraProperties
data class ParentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val parentName: String = "",
    val studentName: String = "",
    val grade: String = "",
    val relationship: String = ParentRelationship.GUARDIAN.name,
    val phone: String = "",
    val email: String? = null,
    val address: String = "",
    val emergencyContact: String? = null,
    val preferredChannel: String = PreferredChannel.PHONE.name,
    val photoData: String? = null,
    val childPhotoData: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun relationshipEnum(): ParentRelationship = ParentRelationship.fromRaw(relationship)
    fun channelEnum(): PreferredChannel = PreferredChannel.fromRaw(preferredChannel)
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
}

@Keep
@IgnoreExtraProperties
data class SchoolProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schoolName: String = "",
    val motto: String = "",
    val address: String = "",
    val cityRegion: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val phone: String = "",
    val email: String = "",
    val website: String? = null,
    val foundedYear: Long = 1975L,
    val principalName: String = "",
    val mission: String = "",
    val vision: String = "",
    val historySummary: String = "",
    val milestones: List<String> = emptyList(),
    val campusPhotoData: String? = null,
    val galleryPhotos: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:Exclude val localSyncState: String = LocalSyncState.SYNCED.name
) {
    fun syncStateEnum(): LocalSyncState = LocalSyncState.fromRaw(localSyncState)
}

data class SyncMetadata(
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = false
)

data class SnapshotResult<T>(
    val items: List<T>,
    val syncMeta: SyncMetadata
)

data class SyncBannerState(
    val isOnline: Boolean = true,
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = false,
    val queuedCount: Int = 0,
    val failedCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
