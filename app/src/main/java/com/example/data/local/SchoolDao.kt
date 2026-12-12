package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {

    // --- REACTIVE OBSERVATION FLOWS ---
    @Query("SELECT * FROM local_attendance WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeAttendance(userId: String): Flow<List<LocalAttendanceEntity>>

    @Query("SELECT * FROM local_fees WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeFees(userId: String): Flow<List<LocalFeeEntity>>

    @Query("SELECT * FROM local_requirements WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeRequirements(userId: String): Flow<List<LocalRequirementEntity>>

    @Query("SELECT * FROM local_staff WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeStaff(userId: String): Flow<List<LocalStaffEntity>>

    @Query("SELECT * FROM local_parents WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeParents(userId: String): Flow<List<LocalParentEntity>>

    @Query("SELECT * FROM local_school_profile WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeSchoolProfile(userId: String): Flow<List<LocalSchoolProfileEntity>>

    @Query("SELECT * FROM sync_outbox WHERE userId = :userId ORDER BY enqueuedAtMs ASC")
    fun observeOutbox(userId: String): Flow<List<SyncOutboxEntity>>

    // --- SINGLE-ITEM ACCESSORS ---
    @Query("SELECT * FROM local_attendance WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getAttendanceById(userId: String, id: String): LocalAttendanceEntity?

    @Query("SELECT * FROM local_fees WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getFeeById(userId: String, id: String): LocalFeeEntity?

    @Query("SELECT * FROM local_requirements WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getRequirementById(userId: String, id: String): LocalRequirementEntity?

    @Query("SELECT * FROM local_staff WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getStaffById(userId: String, id: String): LocalStaffEntity?

    @Query("SELECT * FROM local_parents WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getParentById(userId: String, id: String): LocalParentEntity?

    @Query("SELECT * FROM local_school_profile WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getSchoolProfileById(userId: String, id: String): LocalSchoolProfileEntity?

    // --- LOCAL UPSERTS & DELETES ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entity: LocalAttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendanceAll(entities: List<LocalAttendanceEntity>)

    @Query("DELETE FROM local_attendance WHERE userId = :userId AND id = :id")
    suspend fun deleteAttendanceById(userId: String, id: String)

    @Query("UPDATE local_attendance SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateAttendanceSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFee(entity: LocalFeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeeAll(entities: List<LocalFeeEntity>)

    @Query("DELETE FROM local_fees WHERE userId = :userId AND id = :id")
    suspend fun deleteFeeById(userId: String, id: String)

    @Query("UPDATE local_fees SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateFeeSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequirement(entity: LocalRequirementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequirementAll(entities: List<LocalRequirementEntity>)

    @Query("DELETE FROM local_requirements WHERE userId = :userId AND id = :id")
    suspend fun deleteRequirementById(userId: String, id: String)

    @Query("UPDATE local_requirements SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateRequirementSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaff(entity: LocalStaffEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffAll(entities: List<LocalStaffEntity>)

    @Query("DELETE FROM local_staff WHERE userId = :userId AND id = :id")
    suspend fun deleteStaffById(userId: String, id: String)

    @Query("UPDATE local_staff SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateStaffSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParent(entity: LocalParentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParentAll(entities: List<LocalParentEntity>)

    @Query("DELETE FROM local_parents WHERE userId = :userId AND id = :id")
    suspend fun deleteParentById(userId: String, id: String)

    @Query("UPDATE local_parents SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateParentSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchoolProfile(entity: LocalSchoolProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchoolProfileAll(entities: List<LocalSchoolProfileEntity>)

    @Query("DELETE FROM local_school_profile WHERE userId = :userId AND id = :id")
    suspend fun deleteSchoolProfileById(userId: String, id: String)

    @Query("UPDATE local_school_profile SET syncState = :syncState, syncedToCloud = :synced WHERE userId = :userId AND id = :id")
    suspend fun updateSchoolProfileSyncMeta(userId: String, id: String, syncState: String, synced: Boolean)

    // --- SYNC OUTBOX OPERATIONS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutbox(item: SyncOutboxEntity)

    @Query("SELECT * FROM sync_outbox WHERE userId = :userId ORDER BY enqueuedAtMs ASC")
    suspend fun getAllOutboxItems(userId: String): List<SyncOutboxEntity>

    @Query("SELECT entityId FROM sync_outbox WHERE userId = :userId AND entityType = :entityType")
    suspend fun getQueuedEntityIds(userId: String, entityType: String): List<String>

    @Query("UPDATE sync_outbox SET status = :status, retryCount = :retryCount, lastError = :lastError, updatedAtMs = :updatedAtMs WHERE outboxId = :outboxId")
    suspend fun updateOutboxStatus(
        outboxId: String,
        status: String,
        retryCount: Int,
        lastError: String?,
        updatedAtMs: Long
    )

    @Query("DELETE FROM sync_outbox WHERE outboxId = :outboxId")
    suspend fun deleteOutboxItem(outboxId: String)

    // --- REMOTE RECONCILIATION CLEANUP ---
    @Query("SELECT id FROM local_attendance WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedAttendanceIds(userId: String): List<String>

    @Query("SELECT id FROM local_fees WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedFeeIds(userId: String): List<String>

    @Query("SELECT id FROM local_requirements WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedRequirementIds(userId: String): List<String>

    @Query("SELECT id FROM local_staff WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedStaffIds(userId: String): List<String>

    @Query("SELECT id FROM local_parents WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedParentIds(userId: String): List<String>

    @Query("SELECT id FROM local_school_profile WHERE userId = :userId AND syncedToCloud = 1")
    suspend fun getSyncedSchoolProfileIds(userId: String): List<String>
}
