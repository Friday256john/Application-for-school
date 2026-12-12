package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalAttendanceEntity
import com.example.data.local.LocalFeeEntity
import com.example.data.local.LocalStaffEntity
import com.example.data.local.OutboxStatus
import com.example.data.local.SchoolDao
import com.example.data.local.SchoolDatabase
import com.example.data.local.SyncEntityType
import com.example.data.local.SyncOperation
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.LocalSyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineOutboxRobolectricTest {

    private lateinit var db: SchoolDatabase
    private lateinit var dao: SchoolDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SchoolDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.schoolDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `offline writes persist in SQLite and enqueue outbox mutations`() = runTest {
        val uid = "user_123"
        val now = 1_700_000_000_000L

        dao.upsertAttendance(
            LocalAttendanceEntity(
                id = "att-1",
                userId = uid,
                studentName = "Amina Namukasa",
                grade = "Primary 6",
                date = "2026-12-12",
                status = "PRESENT",
                notes = null,
                photoData = null,
                createdAtMs = now,
                updatedAtMs = now,
                syncedToCloud = false,
                syncState = LocalSyncState.PENDING.name
            )
        )
        dao.upsertOutbox(
            SyncOutboxEntity(
                outboxId = "${uid}_attendance_att-1",
                userId = uid,
                entityType = SyncEntityType.ATTENDANCE,
                entityId = "att-1",
                displayLabel = "Amina Namukasa (Primary 6)",
                operation = SyncOperation.UPSERT,
                enqueuedAtMs = now,
                updatedAtMs = now
            )
        )

        dao.upsertFee(
            LocalFeeEntity(
                id = "fee-1",
                userId = uid,
                studentName = "Amina Namukasa",
                grade = "Primary 6",
                category = "TUITION",
                totalAmount = 500.0,
                paidAmount = 250.0,
                dueDate = "2026-12-20",
                status = "PARTIAL",
                receiptNo = "RCP-901",
                notes = null,
                photoData = null,
                createdAtMs = now + 1,
                updatedAtMs = now + 1,
                syncedToCloud = false,
                syncState = LocalSyncState.PENDING.name
            )
        )
        dao.upsertOutbox(
            SyncOutboxEntity(
                outboxId = "${uid}_fees_fee-1",
                userId = uid,
                entityType = SyncEntityType.FEES,
                entityId = "fee-1",
                displayLabel = "Amina Namukasa • Tuition",
                operation = SyncOperation.UPSERT,
                enqueuedAtMs = now + 1,
                updatedAtMs = now + 1
            )
        )

        dao.upsertStaff(
            LocalStaffEntity(
                id = "staff-1",
                userId = uid,
                fullName = "Joseph Mugisha",
                employeeId = "TCH-205",
                department = "Mathematics",
                role = "Senior Teacher",
                qualification = "B.Ed.",
                email = "j.mugisha@kyarusozigoldenstar.ac.ug",
                phone = "+256 772 300 400",
                room = "Room 12",
                status = "ACTIVE",
                joinedYear = 2022L,
                photoData = null,
                createdAtMs = now + 2,
                updatedAtMs = now + 2,
                syncedToCloud = false,
                syncState = LocalSyncState.PENDING.name
            )
        )
        dao.upsertOutbox(
            SyncOutboxEntity(
                outboxId = "${uid}_staff_staff-1",
                userId = uid,
                entityType = SyncEntityType.STAFF,
                entityId = "staff-1",
                displayLabel = "Joseph Mugisha • Mathematics",
                operation = SyncOperation.UPSERT,
                enqueuedAtMs = now + 2,
                updatedAtMs = now + 2
            )
        )

        val outbox = dao.getAllOutboxItems(uid)
        assertEquals(3, outbox.size)
        assertEquals(listOf("att-1", "fee-1", "staff-1"), outbox.map { it.entityId })
        assertTrue(outbox.all { it.status == OutboxStatus.PENDING })

        // Simulate successful cloud push reconciliation for attendance
        dao.updateAttendanceSyncMeta(uid, "att-1", LocalSyncState.SYNCED.name, true)
        dao.deleteOutboxItem("${uid}_attendance_att-1")

        val attendanceList = dao.observeAttendance(uid).first()
        assertEquals(1, attendanceList.size)
        assertEquals(LocalSyncState.SYNCED.name, attendanceList.first().syncState)
        assertTrue(attendanceList.first().syncedToCloud)

        val remainingOutbox = dao.observeOutbox(uid).first()
        assertEquals(2, remainingOutbox.size)
    }
}
