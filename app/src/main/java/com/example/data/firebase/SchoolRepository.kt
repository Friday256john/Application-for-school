package com.example.data.firebase

import android.content.Context
import androidx.room.withTransaction
import com.example.R
import com.example.data.local.OutboxStatus
import com.example.data.local.SchoolDatabase
import com.example.data.local.SyncEntityType
import com.example.data.local.SyncOperation
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.toDomain
import com.example.data.local.toLocalEntity
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeCategory
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.LocalSyncState
import com.example.data.model.ParentRecord
import com.example.data.model.ParentRelationship
import com.example.data.model.PreferredChannel
import com.example.data.model.PriorityLevel
import com.example.data.model.RequirementCategory
import com.example.data.model.RequirementRecord
import com.example.data.model.RequirementStatus
import com.example.data.model.SchoolProfile
import com.example.data.model.SnapshotResult
import com.example.data.model.StaffRecord
import com.example.data.model.StaffStatus
import com.example.data.model.SyncMetadata
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val localDb: SchoolDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = createConfiguredFirestore(context.applicationContext),
        localDb = SchoolDatabase.getInstance(context.applicationContext)
    )

    private val dao = localDb.schoolDao()
    private val syncMutex = Mutex()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing school records.")
    }

    private fun newRecordId(): String = UUID.randomUUID().toString()

    // --- LOCAL-FIRST SQLITE REACTIVE STREAMS ---

    fun observeAttendance(userId: String): Flow<SnapshotResult<AttendanceRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeAttendance(uid).map { rows ->
                val domain = rows.map { it.toDomain() }
                SnapshotResult(
                    items = domain,
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeFees(userId: String): Flow<SnapshotResult<FeeRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeFees(uid).map { rows ->
                SnapshotResult(
                    items = rows.map { it.toDomain() },
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeRequirements(userId: String): Flow<SnapshotResult<RequirementRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeRequirements(uid).map { rows ->
                SnapshotResult(
                    items = rows.map { it.toDomain() },
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeStaff(userId: String): Flow<SnapshotResult<StaffRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeStaff(uid).map { rows ->
                SnapshotResult(
                    items = rows.map { it.toDomain() },
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeParents(userId: String): Flow<SnapshotResult<ParentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeParents(uid).map { rows ->
                SnapshotResult(
                    items = rows.map { it.toDomain() },
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeSchoolProfile(userId: String): Flow<SnapshotResult<SchoolProfile>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(
            dao.observeSchoolProfile(uid).map { rows ->
                SnapshotResult(
                    items = rows.map { it.toDomain() },
                    syncMeta = SyncMetadata(
                        hasPendingWrites = rows.any { it.syncState != LocalSyncState.SYNCED.name },
                        isFromCache = false
                    )
                )
            }
        )
    }

    fun observeOutbox(userId: String): Flow<List<SyncOutboxEntity>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale stream." }
        emitAll(dao.observeOutbox(uid))
    }

    // --- OFFLINE-FIRST LOCAL WRITES + OUTBOX ENQUEUE ---

    suspend fun saveAttendance(record: AttendanceRecord, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val name = record.studentName.trim().take(100)
            val grade = record.grade.trim().take(30)
            val date = record.date.trim().take(20)
            require(name.isNotBlank()) { "Student name is required" }
            require(grade.isNotBlank()) { "Grade/class is required" }
            require(date.length >= 8) { "Valid date is required" }

            val docId = record.id.ifBlank { newRecordId() }
            val now = System.currentTimeMillis()
            val cleanNotes = record.notes?.trim()?.take(250)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = record.photoData?.takeIf { it.isNotBlank() && it.length <= 120_000 }

            localDb.withTransaction {
                val existing = dao.getAttendanceById(uid, docId)
                val entity = record.copy(
                    id = docId,
                    userId = uid,
                    studentName = name,
                    grade = grade,
                    date = date,
                    status = record.statusEnum().name,
                    notes = cleanNotes,
                    photoData = cleanPhoto
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: false,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertAttendance(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.ATTENDANCE,
                    entityId = docId,
                    displayLabel = "$name ($grade • ${record.statusEnum().label})",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }

            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_attendance")
            Result.failure(e)
        }
    }

    suspend fun updateAttendanceStatus(
        recordId: String,
        newStatus: AttendanceStatus,
        isOnline: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank())
            val now = System.currentTimeMillis()
            localDb.withTransaction {
                val existing = dao.getAttendanceById(uid, recordId)
                    ?: throw IllegalStateException("Attendance record not found locally")
                val updated = existing.copy(
                    status = newStatus.name,
                    updatedAtMs = now,
                    syncState = LocalSyncState.PENDING.name
                )
                dao.upsertAttendance(updated)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.ATTENDANCE,
                    entityId = recordId,
                    displayLabel = "${existing.studentName} (${newStatus.label})",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "local_attendance/$recordId")
            Result.failure(e)
        }
    }

    suspend fun saveFee(record: FeeRecord, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val studentName = record.studentName.trim().take(100)
            val grade = record.grade.trim().take(30)
            val dueDate = record.dueDate.trim().take(25)
            val total = record.totalAmount.coerceIn(0.01, 1_000_000.0)
            val paid = record.paidAmount.coerceIn(0.0, total)
            val computedStatus = when {
                paid >= total -> FeeStatus.PAID
                paid > 0.0 -> FeeStatus.PARTIAL
                else -> FeeStatus.PENDING
            }
            require(studentName.isNotBlank()) { "Student name is required" }
            require(grade.isNotBlank()) { "Grade is required" }
            require(dueDate.isNotBlank()) { "Due date is required" }

            val docId = record.id.ifBlank { newRecordId() }
            val now = System.currentTimeMillis()
            val cleanReceipt = record.receiptNo?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val cleanNotes = record.notes?.trim()?.take(250)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = record.photoData?.takeIf { it.isNotBlank() && it.length <= 120_000 }

            localDb.withTransaction {
                val existing = dao.getFeeById(uid, docId)
                val entity = record.copy(
                    id = docId,
                    userId = uid,
                    studentName = studentName,
                    grade = grade,
                    category = record.categoryEnum().name,
                    totalAmount = total,
                    paidAmount = paid,
                    dueDate = dueDate,
                    status = computedStatus.name,
                    receiptNo = cleanReceipt,
                    notes = cleanNotes,
                    photoData = cleanPhoto
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: false,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertFee(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.FEES,
                    entityId = docId,
                    displayLabel = "$studentName • ${record.categoryEnum().label} (${computedStatus.label})",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_fees")
            Result.failure(e)
        }
    }

    suspend fun saveRequirement(record: RequirementRecord, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val title = record.title.trim().take(120)
            val targetGrade = record.targetGrade.trim().take(40)
            val needed = record.quantityNeeded.coerceIn(1L, 100_000L)
            val fulfilled = record.quantityFulfilled.coerceIn(0L, 100_000L)
            val status = when {
                fulfilled >= needed -> RequirementStatus.FULFILLED
                fulfilled > 0L -> RequirementStatus.IN_PROGRESS
                else -> RequirementStatus.PENDING
            }
            require(title.isNotBlank()) { "Requirement title is required" }
            require(targetGrade.isNotBlank()) { "Target grade is required" }

            val docId = record.id.ifBlank { newRecordId() }
            val now = System.currentTimeMillis()
            val cleanNotes = record.notes?.trim()?.take(250)?.takeIf { it.isNotEmpty() }

            localDb.withTransaction {
                val existing = dao.getRequirementById(uid, docId)
                val entity = record.copy(
                    id = docId,
                    userId = uid,
                    title = title,
                    category = record.categoryEnum().name,
                    targetGrade = targetGrade,
                    quantityNeeded = needed,
                    quantityFulfilled = fulfilled,
                    priority = record.priorityEnum().name,
                    status = status.name,
                    notes = cleanNotes
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: false,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertRequirement(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.REQUIREMENTS,
                    entityId = docId,
                    displayLabel = "$title ($fulfilled/$needed)",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_requirements")
            Result.failure(e)
        }
    }

    suspend fun saveStaff(record: StaffRecord, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val fullName = record.fullName.trim().take(100)
            val empId = record.employeeId.trim().take(30)
            val dept = record.department.trim().take(60)
            val role = record.role.trim().take(80)
            val qualification = record.qualification.trim().take(100)
            require(fullName.isNotBlank()) { "Full name is required" }
            require(empId.isNotBlank()) { "Employee ID is required" }
            require(dept.isNotBlank()) { "Department is required" }
            require(role.isNotBlank()) { "Role is required" }
            require(qualification.isNotBlank()) { "Qualification is required" }

            val docId = record.id.ifBlank { newRecordId() }
            val now = System.currentTimeMillis()
            val cleanRoom = record.room?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = record.photoData?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val joinedYear = record.joinedYear.coerceIn(1950L, 2100L)

            localDb.withTransaction {
                val existing = dao.getStaffById(uid, docId)
                val entity = record.copy(
                    id = docId,
                    userId = uid,
                    fullName = fullName,
                    employeeId = empId,
                    department = dept,
                    role = role,
                    qualification = qualification,
                    email = record.email.trim().take(120),
                    phone = record.phone.trim().take(30),
                    room = cleanRoom,
                    status = record.statusEnum().name,
                    joinedYear = joinedYear,
                    photoData = cleanPhoto
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: false,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertStaff(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.STAFF,
                    entityId = docId,
                    displayLabel = "$fullName • $dept",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_staff")
            Result.failure(e)
        }
    }

    suspend fun saveParent(record: ParentRecord, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val parentName = record.parentName.trim().take(100)
            val studentName = record.studentName.trim().take(100)
            val grade = record.grade.trim().take(30)
            val phone = record.phone.trim().take(30)
            val address = record.address.trim().take(200)
            require(parentName.isNotBlank()) { "Parent/guardian name is required" }
            require(studentName.isNotBlank()) { "Student name is required" }
            require(grade.isNotBlank()) { "Grade is required" }
            require(phone.isNotBlank()) { "Phone number is required" }
            require(address.isNotBlank()) { "Address is required" }

            val docId = record.id.ifBlank { newRecordId() }
            val now = System.currentTimeMillis()
            val cleanEmail = record.email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val cleanEmergency = record.emergencyContact?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            val cleanParentPhoto = record.photoData?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val cleanChildPhoto = record.childPhotoData?.takeIf { it.isNotBlank() && it.length <= 120_000 }

            localDb.withTransaction {
                val existing = dao.getParentById(uid, docId)
                val entity = record.copy(
                    id = docId,
                    userId = uid,
                    parentName = parentName,
                    studentName = studentName,
                    grade = grade,
                    relationship = record.relationshipEnum().name,
                    phone = phone,
                    email = cleanEmail,
                    address = address,
                    emergencyContact = cleanEmergency,
                    preferredChannel = record.channelEnum().name,
                    photoData = cleanParentPhoto,
                    childPhotoData = cleanChildPhoto
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: false,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertParent(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.PARENTS,
                    entityId = docId,
                    displayLabel = "$parentName (Parent of $studentName)",
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_parents")
            Result.failure(e)
        }
    }

    suspend fun saveSchoolProfile(
        profile: SchoolProfile,
        existsInStore: Boolean,
        isOnline: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val schoolName = profile.schoolName.trim().take(120)
            val address = profile.address.trim().take(240)
            val cityRegion = profile.cityRegion.trim().take(100)
            val phone = profile.phone.trim().take(40)
            val email = profile.email.trim().take(120)
            val principalName = profile.principalName.trim().take(100)
            val mission = profile.mission.trim().take(1000)
            val historySummary = profile.historySummary.trim().take(2500)
            require(schoolName.isNotBlank()) { "School name is required" }
            require(address.isNotBlank()) { "Address is required" }
            require(mission.isNotBlank()) { "Mission statement is required" }
            require(historySummary.isNotBlank()) { "School history is required" }

            val docId = profile.id.ifBlank { "main" }
            val now = System.currentTimeMillis()
            val cleanWebsite = profile.website?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
            val cleanCampusPhoto = profile.campusPhotoData?.takeIf { it.isNotBlank() && it.length <= 180_000 }
            val cleanGallery = profile.galleryPhotos.filter { it.isNotBlank() && it.length <= 140_000 }.take(4)
            val cleanMilestones = profile.milestones.map { it.trim() }.filter { it.isNotEmpty() }.take(15)

            localDb.withTransaction {
                val existing = dao.getSchoolProfileById(uid, docId)
                val entity = profile.copy(
                    id = docId,
                    userId = uid,
                    schoolName = schoolName,
                    motto = profile.motto.trim().take(160),
                    address = address,
                    cityRegion = cityRegion,
                    latitude = profile.latitude.coerceIn(-90.0, 90.0),
                    longitude = profile.longitude.coerceIn(-180.0, 180.0),
                    phone = phone,
                    email = email,
                    website = cleanWebsite,
                    foundedYear = profile.foundedYear.coerceIn(1800L, 2100L),
                    principalName = principalName,
                    mission = mission,
                    vision = profile.vision.trim().take(1000),
                    historySummary = historySummary,
                    milestones = cleanMilestones,
                    campusPhotoData = cleanCampusPhoto,
                    galleryPhotos = cleanGallery
                ).toLocalEntity(
                    userId = uid,
                    syncedToCloud = existing?.syncedToCloud ?: existsInStore,
                    syncState = LocalSyncState.PENDING,
                    nowMs = now
                ).let {
                    if (existing != null) it.copy(createdAtMs = existing.createdAtMs, updatedAtMs = now) else it
                }
                dao.upsertSchoolProfile(entity)
                enqueueOutboxLocked(
                    uid = uid,
                    entityType = SyncEntityType.SCHOOL_PROFILE,
                    entityId = docId,
                    displayLabel = schoolName,
                    operation = SyncOperation.UPSERT,
                    nowMs = now
                )
            }
            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "local_school_profile")
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(collectionName: String, docId: String, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val now = System.currentTimeMillis()
            val outboxId = "${uid}_${collectionName}_${docId}"

            localDb.withTransaction {
                val wasSyncedToCloud = when (collectionName) {
                    SyncEntityType.ATTENDANCE -> {
                        val existing = dao.getAttendanceById(uid, docId)
                        dao.deleteAttendanceById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    SyncEntityType.FEES -> {
                        val existing = dao.getFeeById(uid, docId)
                        dao.deleteFeeById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    SyncEntityType.REQUIREMENTS -> {
                        val existing = dao.getRequirementById(uid, docId)
                        dao.deleteRequirementById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    SyncEntityType.STAFF -> {
                        val existing = dao.getStaffById(uid, docId)
                        dao.deleteStaffById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    SyncEntityType.PARENTS -> {
                        val existing = dao.getParentById(uid, docId)
                        dao.deleteParentById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    SyncEntityType.SCHOOL_PROFILE -> {
                        val existing = dao.getSchoolProfileById(uid, docId)
                        dao.deleteSchoolProfileById(uid, docId)
                        existing?.syncedToCloud ?: true
                    }
                    else -> false
                }

                if (!wasSyncedToCloud) {
                    // Never reached cloud; remove pending create/update from outbox directly
                    dao.deleteOutboxItem(outboxId)
                } else {
                    enqueueOutboxLocked(
                        uid = uid,
                        entityType = collectionName,
                        entityId = docId,
                        displayLabel = "Delete $collectionName record",
                        operation = SyncOperation.DELETE,
                        nowMs = now
                    )
                }
            }

            if (isOnline) {
                withTimeoutOrNull(3000L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$collectionName/$docId")
            Result.failure(e)
        }
    }

    private suspend fun enqueueOutboxLocked(
        uid: String,
        entityType: String,
        entityId: String,
        displayLabel: String,
        operation: String,
        nowMs: Long
    ) {
        val outboxId = "${uid}_${entityType}_${entityId}"
        dao.upsertOutbox(
            SyncOutboxEntity(
                outboxId = outboxId,
                userId = uid,
                entityType = entityType,
                entityId = entityId,
                displayLabel = displayLabel,
                operation = operation,
                status = OutboxStatus.PENDING,
                retryCount = 0,
                lastError = null,
                enqueuedAtMs = nowMs,
                updatedAtMs = nowMs
            )
        )
    }

    // --- OUTBOX SYNC ENGINE (SQLITE QUEUE -> CLOUD FIRESTORE) ---

    suspend fun syncPendingQueue(userId: String): Result<Int> = syncMutex.withLock {
        val currentUid = auth.currentUser?.uid ?: return@withLock Result.failure(
            IllegalStateException("Not authenticated")
        )
        if (currentUid != userId) {
            return@withLock Result.failure(IllegalStateException("User mismatch"))
        }

        val queue = dao.getAllOutboxItems(currentUid)
        if (queue.isEmpty()) return@withLock Result.success(0)

        var syncedCount = 0
        for (item in queue) {
            val now = System.currentTimeMillis()
            dao.updateOutboxStatus(
                outboxId = item.outboxId,
                status = OutboxStatus.SYNCING,
                retryCount = item.retryCount,
                lastError = item.lastError,
                updatedAtMs = now
            )

            try {
                pushOutboxItemToCloud(currentUid, item)
                localDb.withTransaction {
                    if (item.operation == SyncOperation.UPSERT) {
                        markLocalEntitySyncState(
                            uid = currentUid,
                            entityType = item.entityType,
                            entityId = item.entityId,
                            syncState = LocalSyncState.SYNCED,
                            syncedToCloud = true
                        )
                    }
                    dao.deleteOutboxItem(item.outboxId)
                }
                syncedCount++
            } catch (e: CancellationException) {
                // Restore to PENDING on coroutine cancellation before rethrowing
                dao.updateOutboxStatus(
                    outboxId = item.outboxId,
                    status = OutboxStatus.PENDING,
                    retryCount = item.retryCount,
                    lastError = item.lastError,
                    updatedAtMs = System.currentTimeMillis()
                )
                throw e
            } catch (e: Exception) {
                val path = "users/$currentUid/${item.entityType}/${item.entityId}"
                handleFirestoreError(e, OperationType.WRITE, path)
                localDb.withTransaction {
                    dao.updateOutboxStatus(
                        outboxId = item.outboxId,
                        status = OutboxStatus.FAILED,
                        retryCount = item.retryCount + 1,
                        lastError = e.localizedMessage ?: "Sync error",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    if (item.operation == SyncOperation.UPSERT) {
                        markLocalEntitySyncState(
                            uid = currentUid,
                            entityType = item.entityType,
                            entityId = item.entityId,
                            syncState = LocalSyncState.FAILED,
                            syncedToCloud = false
                        )
                    }
                }
            }
        }
        Result.success(syncedCount)
    }

    private suspend fun markLocalEntitySyncState(
        uid: String,
        entityType: String,
        entityId: String,
        syncState: LocalSyncState,
        syncedToCloud: Boolean
    ) {
        when (entityType) {
            SyncEntityType.ATTENDANCE -> dao.updateAttendanceSyncMeta(uid, entityId, syncState.name, syncedToCloud)
            SyncEntityType.FEES -> dao.updateFeeSyncMeta(uid, entityId, syncState.name, syncedToCloud)
            SyncEntityType.REQUIREMENTS -> dao.updateRequirementSyncMeta(uid, entityId, syncState.name, syncedToCloud)
            SyncEntityType.STAFF -> dao.updateStaffSyncMeta(uid, entityId, syncState.name, syncedToCloud)
            SyncEntityType.PARENTS -> dao.updateParentSyncMeta(uid, entityId, syncState.name, syncedToCloud)
            SyncEntityType.SCHOOL_PROFILE -> dao.updateSchoolProfileSyncMeta(uid, entityId, syncState.name, syncedToCloud)
        }
    }

    private suspend fun pushOutboxItemToCloud(uid: String, item: SyncOutboxEntity) {
        val docRef = db.collection("users").document(uid)
            .collection(item.entityType).document(item.entityId)

        if (item.operation == SyncOperation.DELETE) {
            docRef.delete().await()
            return
        }

        val existsOnServer = when (item.entityType) {
            SyncEntityType.ATTENDANCE -> dao.getAttendanceById(uid, item.entityId)?.syncedToCloud
            SyncEntityType.FEES -> dao.getFeeById(uid, item.entityId)?.syncedToCloud
            SyncEntityType.REQUIREMENTS -> dao.getRequirementById(uid, item.entityId)?.syncedToCloud
            SyncEntityType.STAFF -> dao.getStaffById(uid, item.entityId)?.syncedToCloud
            SyncEntityType.PARENTS -> dao.getParentById(uid, item.entityId)?.syncedToCloud
            SyncEntityType.SCHOOL_PROFILE -> dao.getSchoolProfileById(uid, item.entityId)?.syncedToCloud
            else -> null
        } ?: false

        val remoteExists = existsOnServer || runCatching {
            docRef.get(Source.SERVER).await().exists()
        }.getOrDefault(false)

        when (item.entityType) {
            SyncEntityType.ATTENDANCE -> {
                val local = dao.getAttendanceById(uid, item.entityId) ?: return
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "date" to local.date,
                        "status" to local.status,
                        "notes" to local.notes,
                        "photoData" to local.photoData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "date" to local.date,
                        "status" to local.status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["notes"] = local.notes ?: FieldValue.delete()
                    updates["photoData"] = local.photoData ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }

            SyncEntityType.FEES -> {
                val local = dao.getFeeById(uid, item.entityId) ?: return
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "category" to local.category,
                        "totalAmount" to local.totalAmount,
                        "paidAmount" to local.paidAmount,
                        "dueDate" to local.dueDate,
                        "status" to local.status,
                        "receiptNo" to local.receiptNo,
                        "notes" to local.notes,
                        "photoData" to local.photoData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "category" to local.category,
                        "totalAmount" to local.totalAmount,
                        "paidAmount" to local.paidAmount,
                        "dueDate" to local.dueDate,
                        "status" to local.status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["receiptNo"] = local.receiptNo ?: FieldValue.delete()
                    updates["notes"] = local.notes ?: FieldValue.delete()
                    updates["photoData"] = local.photoData ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }

            SyncEntityType.REQUIREMENTS -> {
                val local = dao.getRequirementById(uid, item.entityId) ?: return
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to local.title,
                        "category" to local.category,
                        "targetGrade" to local.targetGrade,
                        "quantityNeeded" to local.quantityNeeded,
                        "quantityFulfilled" to local.quantityFulfilled,
                        "priority" to local.priority,
                        "status" to local.status,
                        "notes" to local.notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "title" to local.title,
                        "category" to local.category,
                        "targetGrade" to local.targetGrade,
                        "quantityNeeded" to local.quantityNeeded,
                        "quantityFulfilled" to local.quantityFulfilled,
                        "priority" to local.priority,
                        "status" to local.status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["notes"] = local.notes ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }

            SyncEntityType.STAFF -> {
                val local = dao.getStaffById(uid, item.entityId) ?: return
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "fullName" to local.fullName,
                        "employeeId" to local.employeeId,
                        "department" to local.department,
                        "role" to local.role,
                        "qualification" to local.qualification,
                        "email" to local.email,
                        "phone" to local.phone,
                        "room" to local.room,
                        "status" to local.status,
                        "joinedYear" to local.joinedYear,
                        "photoData" to local.photoData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "fullName" to local.fullName,
                        "employeeId" to local.employeeId,
                        "department" to local.department,
                        "role" to local.role,
                        "qualification" to local.qualification,
                        "email" to local.email,
                        "phone" to local.phone,
                        "status" to local.status,
                        "joinedYear" to local.joinedYear,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["room"] = local.room ?: FieldValue.delete()
                    updates["photoData"] = local.photoData ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }

            SyncEntityType.PARENTS -> {
                val local = dao.getParentById(uid, item.entityId) ?: return
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "parentName" to local.parentName,
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "relationship" to local.relationship,
                        "phone" to local.phone,
                        "email" to local.email,
                        "address" to local.address,
                        "emergencyContact" to local.emergencyContact,
                        "preferredChannel" to local.preferredChannel,
                        "photoData" to local.photoData,
                        "childPhotoData" to local.childPhotoData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "parentName" to local.parentName,
                        "studentName" to local.studentName,
                        "grade" to local.grade,
                        "relationship" to local.relationship,
                        "phone" to local.phone,
                        "address" to local.address,
                        "preferredChannel" to local.preferredChannel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["email"] = local.email ?: FieldValue.delete()
                    updates["emergencyContact"] = local.emergencyContact ?: FieldValue.delete()
                    updates["photoData"] = local.photoData ?: FieldValue.delete()
                    updates["childPhotoData"] = local.childPhotoData ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }

            SyncEntityType.SCHOOL_PROFILE -> {
                val local = dao.getSchoolProfileById(uid, item.entityId) ?: return
                val domain = local.toDomain()
                if (!remoteExists) {
                    val payload = mapOf(
                        "userId" to uid,
                        "schoolName" to domain.schoolName,
                        "motto" to domain.motto,
                        "address" to domain.address,
                        "cityRegion" to domain.cityRegion,
                        "latitude" to domain.latitude,
                        "longitude" to domain.longitude,
                        "phone" to domain.phone,
                        "email" to domain.email,
                        "website" to domain.website,
                        "foundedYear" to domain.foundedYear,
                        "principalName" to domain.principalName,
                        "mission" to domain.mission,
                        "vision" to domain.vision,
                        "historySummary" to domain.historySummary,
                        "milestones" to domain.milestones,
                        "campusPhotoData" to domain.campusPhotoData,
                        "galleryPhotos" to domain.galleryPhotos,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "schoolName" to domain.schoolName,
                        "motto" to domain.motto,
                        "address" to domain.address,
                        "cityRegion" to domain.cityRegion,
                        "latitude" to domain.latitude,
                        "longitude" to domain.longitude,
                        "phone" to domain.phone,
                        "email" to domain.email,
                        "foundedYear" to domain.foundedYear,
                        "principalName" to domain.principalName,
                        "mission" to domain.mission,
                        "vision" to domain.vision,
                        "historySummary" to domain.historySummary,
                        "milestones" to domain.milestones,
                        "galleryPhotos" to domain.galleryPhotos,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updates["website"] = domain.website ?: FieldValue.delete()
                    updates["campusPhotoData"] = domain.campusPhotoData ?: FieldValue.delete()
                    docRef.update(updates).await()
                }
            }
        }
    }

    // --- REMOTE FIRESTORE -> LOCAL SQLITE RECONCILIATION ---

    fun startRemoteMirroring(userId: String): Flow<Unit> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing stale remote mirror." }

        val attendanceStream = remoteCollectionFlow(uid, SyncEntityType.ATTENDANCE, AttendanceRecord::class.java)
            .map { remote -> reconcileRemoteAttendance(uid, remote) }
        val feesStream = remoteCollectionFlow(uid, SyncEntityType.FEES, FeeRecord::class.java)
            .map { remote -> reconcileRemoteFees(uid, remote) }
        val reqStream = remoteCollectionFlow(uid, SyncEntityType.REQUIREMENTS, RequirementRecord::class.java)
            .map { remote -> reconcileRemoteRequirements(uid, remote) }
        val staffStream = remoteCollectionFlow(uid, SyncEntityType.STAFF, StaffRecord::class.java)
            .map { remote -> reconcileRemoteStaff(uid, remote) }
        val parentsStream = remoteCollectionFlow(uid, SyncEntityType.PARENTS, ParentRecord::class.java)
            .map { remote -> reconcileRemoteParents(uid, remote) }
        val profileStream = remoteCollectionFlow(uid, SyncEntityType.SCHOOL_PROFILE, SchoolProfile::class.java)
            .map { remote -> reconcileRemoteSchoolProfile(uid, remote) }

        emitAll(
            merge(
                attendanceStream,
                feesStream,
                reqStream,
                staffStream,
                parentsStream,
                profileStream
            )
        )
    }

    private fun <T> remoteCollectionFlow(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> {
        val path = "users/$uid/$collectionName"
        return db.collection("users").document(uid).collection(collectionName)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
            }
    }

    private suspend fun reconcileRemoteAttendance(uid: String, remote: List<AttendanceRecord>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.ATTENDANCE).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertAttendanceAll(toUpsert)

            dao.getSyncedAttendanceIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteAttendanceById(uid, localId)
                }
            }
        }
    }

    private suspend fun reconcileRemoteFees(uid: String, remote: List<FeeRecord>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.FEES).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertFeeAll(toUpsert)

            dao.getSyncedFeeIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteFeeById(uid, localId)
                }
            }
        }
    }

    private suspend fun reconcileRemoteRequirements(uid: String, remote: List<RequirementRecord>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.REQUIREMENTS).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertRequirementAll(toUpsert)

            dao.getSyncedRequirementIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteRequirementById(uid, localId)
                }
            }
        }
    }

    private suspend fun reconcileRemoteStaff(uid: String, remote: List<StaffRecord>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.STAFF).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertStaffAll(toUpsert)

            dao.getSyncedStaffIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteStaffById(uid, localId)
                }
            }
        }
    }

    private suspend fun reconcileRemoteParents(uid: String, remote: List<ParentRecord>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.PARENTS).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertParentAll(toUpsert)

            dao.getSyncedParentIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteParentById(uid, localId)
                }
            }
        }
    }

    private suspend fun reconcileRemoteSchoolProfile(uid: String, remote: List<SchoolProfile>) {
        localDb.withTransaction {
            val queuedIds = dao.getQueuedEntityIds(uid, SyncEntityType.SCHOOL_PROFILE).toSet()
            val remoteIds = remote.map { it.id }.toSet()
            val toUpsert = remote.filter { it.id.isNotBlank() && it.id !in queuedIds }
                .map { it.toLocalEntity(uid, syncedToCloud = true, syncState = LocalSyncState.SYNCED) }
            if (toUpsert.isNotEmpty()) dao.upsertSchoolProfileAll(toUpsert)

            dao.getSyncedSchoolProfileIds(uid).forEach { localId ->
                if (localId !in remoteIds && localId !in queuedIds) {
                    dao.deleteSchoolProfileById(uid, localId)
                }
            }
        }
    }

    // --- DEMO SEEDING (QUEUED LOCALLY IN SQLITE + SYNCED) ---

    suspend fun seedDemoSchoolRecords(todayDate: String, isOnline: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()

            val attendanceSamples = listOf(
                AttendanceRecord(id = newRecordId(), studentName = "Maya Lin", grade = "Grade 6A", date = todayDate, status = AttendanceStatus.PRESENT.name, notes = "Morning assembly lead"),
                AttendanceRecord(id = newRecordId(), studentName = "Liam Patel", grade = "Grade 6A", date = todayDate, status = AttendanceStatus.PRESENT.name),
                AttendanceRecord(id = newRecordId(), studentName = "Daniel Okafor", grade = "Grade 7B", date = todayDate, status = AttendanceStatus.LATE.name, notes = "Bus route delayed 8 mins"),
                AttendanceRecord(id = newRecordId(), studentName = "Sofia Morales", grade = "Grade 8A", date = todayDate, status = AttendanceStatus.PRESENT.name),
                AttendanceRecord(id = newRecordId(), studentName = "Ethan Brooks", grade = "Grade 5B", date = todayDate, status = AttendanceStatus.ABSENT.name, notes = "Parent called in sick")
            )

            val feeSamples = listOf(
                FeeRecord(id = newRecordId(), studentName = "Maya Lin", grade = "Grade 6A", category = FeeCategory.TUITION.name, totalAmount = 1450.0, paidAmount = 1450.0, dueDate = "2026-12-15", status = FeeStatus.PAID.name, receiptNo = "RCP-4012"),
                FeeRecord(id = newRecordId(), studentName = "Daniel Okafor", grade = "Grade 7B", category = FeeCategory.TUITION.name, totalAmount = 1450.0, paidAmount = 800.0, dueDate = "2026-12-20", status = FeeStatus.PARTIAL.name, receiptNo = "RCP-4019"),
                FeeRecord(id = newRecordId(), studentName = "Ethan Brooks", grade = "Grade 5B", category = FeeCategory.TRANSPORT.name, totalAmount = 320.0, paidAmount = 0.0, dueDate = "2026-12-18", status = FeeStatus.PENDING.name)
            )

            val reqSamples = listOf(
                RequirementRecord(id = newRecordId(), title = "Chemistry Lab Glassware Set", category = RequirementCategory.LAB_SUPPLIES.name, targetGrade = "Grade 8", quantityNeeded = 24, quantityFulfilled = 18, priority = PriorityLevel.HIGH.name, status = RequirementStatus.IN_PROGRESS.name),
                RequirementRecord(id = newRecordId(), title = "Geometry Compass Kits", category = RequirementCategory.STATIONERY.name, targetGrade = "Grade 6", quantityNeeded = 40, quantityFulfilled = 40, priority = PriorityLevel.MEDIUM.name, status = RequirementStatus.FULFILLED.name),
                RequirementRecord(id = newRecordId(), title = "Winter Blazer Uniform Stock", category = RequirementCategory.UNIFORM.name, targetGrade = "All Grades", quantityNeeded = 30, quantityFulfilled = 10, priority = PriorityLevel.HIGH.name, status = RequirementStatus.IN_PROGRESS.name)
            )

            val staffSamples = listOf(
                StaffRecord(id = newRecordId(), fullName = "Dr. Elena Vance", employeeId = "TCH-104", department = "Sciences", role = "Head of Physics", qualification = "Ph.D. Applied Physics", email = "e.vance@kyarusozigoldenstar.ac.ug", phone = "+256 772 210 881", room = "Lab 204", status = StaffStatus.ACTIVE.name, joinedYear = 2018L),
                StaffRecord(id = newRecordId(), fullName = "Marcus Sterling", employeeId = "TCH-112", department = "Mathematics", role = "Senior Algebra Teacher", qualification = "M.Ed. Mathematics", email = "m.sterling@kyarusozigoldenstar.ac.ug", phone = "+256 772 210 883", room = "Room 108", status = StaffStatus.ACTIVE.name, joinedYear = 2020L),
                StaffRecord(id = newRecordId(), fullName = "Priya Nair", employeeId = "TCH-119", department = "Humanities", role = "Literature & History", qualification = "M.A. English Literature", email = "p.nair@kyarusozigoldenstar.ac.ug", phone = "+256 772 210 884", room = "Hall 302", status = StaffStatus.ON_LEAVE.name, joinedYear = 2021L)
            )

            val parentSamples = listOf(
                ParentRecord(id = newRecordId(), parentName = "Grace Okafor", studentName = "Daniel Okafor", grade = "Grade 7B", relationship = ParentRelationship.MOTHER.name, phone = "+256 772 480 992", email = "grace.okafor@example.com", address = "Kyarusozi Central Ward", emergencyContact = "+256 772 480 110", preferredChannel = PreferredChannel.PHONE.name),
                ParentRecord(id = newRecordId(), parentName = "David Lin", studentName = "Maya Lin", grade = "Grade 6A", relationship = ParentRelationship.FATHER.name, phone = "+256 772 391 774", email = "david.lin@example.com", address = "Buhumba Road, Kyarusozi", preferredChannel = PreferredChannel.EMAIL.name)
            )

            val profileSample = SchoolProfile(
                id = "main",
                userId = uid,
                schoolName = "Kyarusozi Golden Star School",
                motto = "Strive for Excellence, Shine with Integrity",
                address = "Kyarusozi Town Council, Main Campus Road",
                cityRegion = "Kyenjojo District, Western Uganda",
                latitude = 0.6167,
                longitude = 30.6500,
                phone = "+256 772 410 820",
                email = "office@kyarusozigoldenstar.ac.ug",
                website = "https://kyarusozigoldenstar.ac.ug",
                foundedYear = 2004L,
                principalName = "Head Teacher",
                mission = "To nurture disciplined, curious, and compassionate learners at Kyarusozi Golden Star School through holistic academics, strong community values, and dedicated mentorship.",
                vision = "A leading center of academic excellence and character formation empowering every child in Kyarusozi and beyond.",
                historySummary = "Founded in 2004 in Kyarusozi Town Council, Kyarusozi Golden Star School began as a community-driven primary learning center and steadily grew into a vibrant campus serving families across Kyenjojo District with strong academic results, active parent partnerships, and modern learning spaces.",
                milestones = listOf(
                    "2004|School Founded|Opened in Kyarusozi with 3 classrooms and pioneer learners.",
                    "2011|Main Academic Block|Completed permanent classroom wing and school library.",
                    "2018|Science & Computer Hall|Introduced practical science kits and digital literacy.",
                    "2026|CampusHub Digital Sync|Unified attendance, fees, requirements, staff, and parent records."
                )
            )

            localDb.withTransaction {
                attendanceSamples.forEachIndexed { idx, item ->
                    dao.upsertAttendance(item.toLocalEntity(uid, false, LocalSyncState.PENDING, now + idx))
                    enqueueOutboxLocked(uid, SyncEntityType.ATTENDANCE, item.id, "${item.studentName} (${item.grade})", SyncOperation.UPSERT, now + idx)
                }
                feeSamples.forEachIndexed { idx, fee ->
                    dao.upsertFee(fee.toLocalEntity(uid, false, LocalSyncState.PENDING, now + idx))
                    enqueueOutboxLocked(uid, SyncEntityType.FEES, fee.id, "${fee.studentName} • ${fee.categoryEnum().label}", SyncOperation.UPSERT, now + idx)
                }
                reqSamples.forEachIndexed { idx, req ->
                    dao.upsertRequirement(req.toLocalEntity(uid, false, LocalSyncState.PENDING, now + idx))
                    enqueueOutboxLocked(uid, SyncEntityType.REQUIREMENTS, req.id, req.title, SyncOperation.UPSERT, now + idx)
                }
                staffSamples.forEachIndexed { idx, staff ->
                    dao.upsertStaff(staff.toLocalEntity(uid, false, LocalSyncState.PENDING, now + idx))
                    enqueueOutboxLocked(uid, SyncEntityType.STAFF, staff.id, "${staff.fullName} • ${staff.department}", SyncOperation.UPSERT, now + idx)
                }
                parentSamples.forEachIndexed { idx, parent ->
                    dao.upsertParent(parent.toLocalEntity(uid, false, LocalSyncState.PENDING, now + idx))
                    enqueueOutboxLocked(uid, SyncEntityType.PARENTS, parent.id, parent.parentName, SyncOperation.UPSERT, now + idx)
                }
                val existingProf = dao.getSchoolProfileById(uid, "main")
                dao.upsertSchoolProfile(
                    profileSample.toLocalEntity(uid, existingProf?.syncedToCloud ?: false, LocalSyncState.PENDING, now)
                )
                enqueueOutboxLocked(uid, SyncEntityType.SCHOOL_PROFILE, "main", profileSample.schoolName, SyncOperation.UPSERT, now)
            }

            if (isOnline) {
                withTimeoutOrNull(4500L) { syncPendingQueue(uid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed_demo_local")
            Result.failure(e)
        }
    }

    companion object {
        private fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val dbId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (_: IllegalStateException) {
            }
            return instance
        }
    }
}
