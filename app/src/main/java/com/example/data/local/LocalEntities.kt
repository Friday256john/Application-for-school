package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AttendanceRecord
import com.example.data.model.FeeRecord
import com.example.data.model.LocalSyncState
import com.example.data.model.ParentRecord
import com.example.data.model.RequirementRecord
import com.example.data.model.SchoolProfile
import com.example.data.model.StaffRecord
import com.google.firebase.Timestamp
import org.json.JSONArray
import java.util.Date

object SyncEntityType {
    const val ATTENDANCE = "attendance"
    const val FEES = "fees"
    const val REQUIREMENTS = "requirements"
    const val STAFF = "staff"
    const val PARENTS = "parents"
    const val SCHOOL_PROFILE = "school_profile"
}

object SyncOperation {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
}

object OutboxStatus {
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val FAILED = "FAILED"
}

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val outboxId: String,
    val userId: String,
    val entityType: String,
    val entityId: String,
    val displayLabel: String,
    val operation: String,
    val status: String = OutboxStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val enqueuedAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_attendance")
data class LocalAttendanceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentName: String,
    val grade: String,
    val date: String,
    val status: String,
    val notes: String?,
    val photoData: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

@Entity(tableName = "local_fees")
data class LocalFeeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentName: String,
    val grade: String,
    val category: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val dueDate: String,
    val status: String,
    val receiptNo: String?,
    val notes: String?,
    val photoData: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

@Entity(tableName = "local_requirements")
data class LocalRequirementEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val targetGrade: String,
    val quantityNeeded: Long,
    val quantityFulfilled: Long,
    val priority: String,
    val status: String,
    val notes: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

@Entity(tableName = "local_staff")
data class LocalStaffEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val fullName: String,
    val employeeId: String,
    val department: String,
    val role: String,
    val qualification: String,
    val email: String,
    val phone: String,
    val room: String?,
    val status: String,
    val joinedYear: Long,
    val photoData: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

@Entity(tableName = "local_parents")
data class LocalParentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val parentName: String,
    val studentName: String,
    val grade: String,
    val relationship: String,
    val phone: String,
    val email: String?,
    val address: String,
    val emergencyContact: String?,
    val preferredChannel: String,
    val photoData: String?,
    val childPhotoData: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

@Entity(tableName = "local_school_profile")
data class LocalSchoolProfileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val schoolName: String,
    val motto: String,
    val address: String,
    val cityRegion: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val email: String,
    val website: String?,
    val foundedYear: Long,
    val principalName: String,
    val mission: String,
    val vision: String,
    val historySummary: String,
    val milestonesJson: String,
    val campusPhotoData: String?,
    val galleryPhotosJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val syncedToCloud: Boolean,
    val syncState: String
)

private fun Long.toTimestamp(): Timestamp = Timestamp(Date(this))
private fun Timestamp?.toMillisOrNow(fallback: Long = System.currentTimeMillis()): Long =
    this?.toDate()?.time ?: fallback

fun encodeStringListJson(items: List<String>): String =
    JSONArray(items).toString()

fun decodeStringListJson(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        List(arr.length()) { index -> arr.optString(index, "") }.filter { it.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }
}

fun LocalAttendanceEntity.toDomain(): AttendanceRecord = AttendanceRecord(
    id = id,
    userId = userId,
    studentName = studentName,
    grade = grade,
    date = date,
    status = status,
    notes = notes,
    photoData = photoData,
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun AttendanceRecord.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalAttendanceEntity = LocalAttendanceEntity(
    id = id,
    userId = userId,
    studentName = studentName,
    grade = grade,
    date = date,
    status = status,
    notes = notes,
    photoData = photoData,
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)

fun LocalFeeEntity.toDomain(): FeeRecord = FeeRecord(
    id = id,
    userId = userId,
    studentName = studentName,
    grade = grade,
    category = category,
    totalAmount = totalAmount,
    paidAmount = paidAmount,
    dueDate = dueDate,
    status = status,
    receiptNo = receiptNo,
    notes = notes,
    photoData = photoData,
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun FeeRecord.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalFeeEntity = LocalFeeEntity(
    id = id,
    userId = userId,
    studentName = studentName,
    grade = grade,
    category = category,
    totalAmount = totalAmount,
    paidAmount = paidAmount,
    dueDate = dueDate,
    status = status,
    receiptNo = receiptNo,
    notes = notes,
    photoData = photoData,
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)

fun LocalRequirementEntity.toDomain(): RequirementRecord = RequirementRecord(
    id = id,
    userId = userId,
    title = title,
    category = category,
    targetGrade = targetGrade,
    quantityNeeded = quantityNeeded,
    quantityFulfilled = quantityFulfilled,
    priority = priority,
    status = status,
    notes = notes,
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun RequirementRecord.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalRequirementEntity = LocalRequirementEntity(
    id = id,
    userId = userId,
    title = title,
    category = category,
    targetGrade = targetGrade,
    quantityNeeded = quantityNeeded,
    quantityFulfilled = quantityFulfilled,
    priority = priority,
    status = status,
    notes = notes,
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)

fun LocalStaffEntity.toDomain(): StaffRecord = StaffRecord(
    id = id,
    userId = userId,
    fullName = fullName,
    employeeId = employeeId,
    department = department,
    role = role,
    qualification = qualification,
    email = email,
    phone = phone,
    room = room,
    status = status,
    joinedYear = joinedYear,
    photoData = photoData,
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun StaffRecord.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalStaffEntity = LocalStaffEntity(
    id = id,
    userId = userId,
    fullName = fullName,
    employeeId = employeeId,
    department = department,
    role = role,
    qualification = qualification,
    email = email,
    phone = phone,
    room = room,
    status = status,
    joinedYear = joinedYear,
    photoData = photoData,
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)

fun LocalParentEntity.toDomain(): ParentRecord = ParentRecord(
    id = id,
    userId = userId,
    parentName = parentName,
    studentName = studentName,
    grade = grade,
    relationship = relationship,
    phone = phone,
    email = email,
    address = address,
    emergencyContact = emergencyContact,
    preferredChannel = preferredChannel,
    photoData = photoData,
    childPhotoData = childPhotoData,
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun ParentRecord.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalParentEntity = LocalParentEntity(
    id = id,
    userId = userId,
    parentName = parentName,
    studentName = studentName,
    grade = grade,
    relationship = relationship,
    phone = phone,
    email = email,
    address = address,
    emergencyContact = emergencyContact,
    preferredChannel = preferredChannel,
    photoData = photoData,
    childPhotoData = childPhotoData,
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)

fun LocalSchoolProfileEntity.toDomain(): SchoolProfile = SchoolProfile(
    id = id,
    userId = userId,
    schoolName = schoolName,
    motto = motto,
    address = address,
    cityRegion = cityRegion,
    latitude = latitude,
    longitude = longitude,
    phone = phone,
    email = email,
    website = website,
    foundedYear = foundedYear,
    principalName = principalName,
    mission = mission,
    vision = vision,
    historySummary = historySummary,
    milestones = decodeStringListJson(milestonesJson),
    campusPhotoData = campusPhotoData,
    galleryPhotos = decodeStringListJson(galleryPhotosJson),
    createdAt = createdAtMs.toTimestamp(),
    updatedAt = updatedAtMs.toTimestamp(),
    localSyncState = syncState
)

fun SchoolProfile.toLocalEntity(
    userId: String,
    syncedToCloud: Boolean,
    syncState: LocalSyncState,
    nowMs: Long = System.currentTimeMillis()
): LocalSchoolProfileEntity = LocalSchoolProfileEntity(
    id = id,
    userId = userId,
    schoolName = schoolName,
    motto = motto,
    address = address,
    cityRegion = cityRegion,
    latitude = latitude,
    longitude = longitude,
    phone = phone,
    email = email,
    website = website,
    foundedYear = foundedYear,
    principalName = principalName,
    mission = mission,
    vision = vision,
    historySummary = historySummary,
    milestonesJson = encodeStringListJson(milestones),
    campusPhotoData = campusPhotoData,
    galleryPhotosJson = encodeStringListJson(galleryPhotos),
    createdAtMs = createdAt.toMillisOrNow(nowMs),
    updatedAtMs = updatedAt.toMillisOrNow(nowMs),
    syncedToCloud = syncedToCloud,
    syncState = syncState.name
)
