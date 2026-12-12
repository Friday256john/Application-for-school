package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeCategory
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.LocalSyncState
import com.example.data.model.PriorityLevel
import com.example.data.model.RequirementCategory
import com.example.data.model.RequirementRecord
import com.example.data.model.RequirementStatus
import com.example.data.model.SnapshotResult
import com.example.data.model.UiState
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.ProfilePhotoThumbnail
import com.example.ui.components.RecordSyncBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusLate
import com.example.ui.theme.StatusPresent
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class OperationsTab(val label: String) {
    ATTENDANCE("Attendance"),
    FEES("Fees"),
    REQUIREMENTS("Requirements")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationsScreen(
    selectedTab: OperationsTab,
    onTabSelected: (OperationsTab) -> Unit,
    attendanceState: UiState<SnapshotResult<AttendanceRecord>>,
    feesState: UiState<SnapshotResult<FeeRecord>>,
    requirementsState: UiState<SnapshotResult<RequirementRecord>>,
    onSaveAttendance: (AttendanceRecord) -> Unit,
    onToggleAttendanceStatus: (String, AttendanceStatus) -> Unit,
    onSaveFee: (FeeRecord) -> Unit,
    onMarkFeePaid: (FeeRecord) -> Unit,
    onSaveRequirement: (RequirementRecord) -> Unit,
    onIncrementRequirement: (RequirementRecord) -> Unit,
    onDeleteRecord: (collection: String, id: String, label: String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingAttendance by remember { mutableStateOf<AttendanceRecord?>(null) }
    var showAttendanceSheet by remember { mutableStateOf(false) }

    var editingFee by remember { mutableStateOf<FeeRecord?>(null) }
    var showFeeSheet by remember { mutableStateOf(false) }

    var editingRequirement by remember { mutableStateOf<RequirementRecord?>(null) }
    var showRequirementSheet by remember { mutableStateOf(false) }

    var pendingDelete by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val attendance = (attendanceState as? UiState.Success)?.data?.items.orEmpty()
    val fees = (feesState as? UiState.Success)?.data?.items.orEmpty()
    val requirements = (requirementsState as? UiState.Success)?.data?.items.orEmpty()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        OperationsTab.ATTENDANCE -> {
                            editingAttendance = null
                            showAttendanceSheet = true
                        }
                        OperationsTab.FEES -> {
                            editingFee = null
                            showFeeSheet = true
                        }
                        OperationsTab.REQUIREMENTS -> {
                            editingRequirement = null
                            showRequirementSheet = true
                        }
                    }
                },
                modifier = Modifier.testTag("operations_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add ${selectedTab.label}")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OperationsTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        shape = SegmentedButtonDefaults.itemShape(idx, OperationsTab.entries.size),
                        modifier = Modifier.testTag("ops_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search ${selectedTab.label.lowercase()}...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            when (selectedTab) {
                OperationsTab.ATTENDANCE -> {
                    val filtered = attendance.filter {
                        searchQuery.isBlank() ||
                            it.studentName.contains(searchQuery, ignoreCase = true) ||
                            it.grade.contains(searchQuery, ignoreCase = true) ||
                            it.date.contains(searchQuery, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.FactCheck,
                            title = "No attendance records",
                            description = "Capture daily student attendance with optional student photos. Works offline and syncs automatically.",
                            primaryActionLabel = "Record Attendance",
                            onPrimaryAction = {
                                editingAttendance = null
                                showAttendanceSheet = true
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                AttendanceItemCard(
                                    record = item,
                                    onQuickStatus = { newStatus ->
                                        onToggleAttendanceStatus(item.id, newStatus)
                                    },
                                    onEdit = {
                                        editingAttendance = item
                                        showAttendanceSheet = true
                                    },
                                    onDelete = {
                                        pendingDelete = Triple("attendance", item.id, item.studentName)
                                    }
                                )
                            }
                        }
                    }
                }

                OperationsTab.FEES -> {
                    val filtered = fees.filter {
                        searchQuery.isBlank() ||
                            it.studentName.contains(searchQuery, ignoreCase = true) ||
                            it.grade.contains(searchQuery, ignoreCase = true) ||
                            it.categoryEnum().label.contains(searchQuery, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No fee invoices yet",
                            description = "Track tuition, transport, lab, and uniform fees with student photos and instant payment updates.",
                            primaryActionLabel = "Add Fee Record",
                            onPrimaryAction = {
                                editingFee = null
                                showFeeSheet = true
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { fee ->
                                FeeItemCard(
                                    record = fee,
                                    onMarkPaid = { onMarkFeePaid(fee) },
                                    onEdit = {
                                        editingFee = fee
                                        showFeeSheet = true
                                    },
                                    onDelete = {
                                        pendingDelete = Triple("fees", fee.id, "${fee.studentName} fee")
                                    }
                                )
                            }
                        }
                    }
                }

                OperationsTab.REQUIREMENTS -> {
                    val filtered = requirements.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.targetGrade.contains(searchQuery, ignoreCase = true) ||
                            it.categoryEnum().label.contains(searchQuery, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = "No school requirements tracked",
                            description = "Log textbooks, uniforms, lab supplies, and facility needs to monitor readiness across grades.",
                            primaryActionLabel = "Add Requirement",
                            onPrimaryAction = {
                                editingRequirement = null
                                showRequirementSheet = true
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { req ->
                                RequirementItemCard(
                                    record = req,
                                    onIncrement = { onIncrementRequirement(req) },
                                    onEdit = {
                                        editingRequirement = req
                                        showRequirementSheet = true
                                    },
                                    onDelete = {
                                        pendingDelete = Triple("requirements", req.id, req.title)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAttendanceSheet) {
        AttendanceFormSheet(
            initial = editingAttendance,
            onDismiss = { showAttendanceSheet = false },
            onSave = {
                onSaveAttendance(it)
                showAttendanceSheet = false
            }
        )
    }

    if (showFeeSheet) {
        FeeFormSheet(
            initial = editingFee,
            onDismiss = { showFeeSheet = false },
            onSave = {
                onSaveFee(it)
                showFeeSheet = false
            }
        )
    }

    if (showRequirementSheet) {
        RequirementFormSheet(
            initial = editingRequirement,
            onDismiss = { showRequirementSheet = false },
            onSave = {
                onSaveRequirement(it)
                showRequirementSheet = false
            }
        )
    }

    pendingDelete?.let { (collection, id, label) ->
        DeleteConfirmDialog(
            title = "Delete Record",
            message = "Remove $label from records? This syncs across your devices.",
            onConfirm = {
                onDeleteRecord(collection, id, label)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun AttendanceItemCard(
    record: AttendanceRecord,
    onQuickStatus: (AttendanceStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = record.statusEnum()
    val statusColor = when (status) {
        AttendanceStatus.PRESENT -> StatusPresent
        AttendanceStatus.LATE -> StatusLate
        AttendanceStatus.ABSENT -> StatusAbsent
        AttendanceStatus.EXCUSED -> StatusExcused
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfilePhotoThumbnail(
                    photoData = record.photoData,
                    fallbackLabel = record.studentName,
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.studentName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        RecordSyncBadge(syncState = record.syncStateEnum())
                    }
                    Text(
                        text = "${record.grade} • ${record.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!record.notes.isNullOrBlank()) {
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${record.studentName}")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${record.studentName}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceStatus.entries.forEach { option ->
                    val selected = option == status
                    FilterChip(
                        selected = selected,
                        onClick = { onQuickStatus(option) },
                        label = { Text(option.label) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = statusColor) }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun FeeItemCard(
    record: FeeRecord,
    onMarkPaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 } }
    val status = record.statusEnum()
    val badgeColor = when (status) {
        FeeStatus.PAID -> StatusPresent
        FeeStatus.PARTIAL -> StatusLate
        FeeStatus.PENDING -> StatusAbsent
    }
    val progress = if (record.totalAmount > 0) (record.paidAmount / record.totalAmount).toFloat().coerceIn(0f, 1f) else 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfilePhotoThumbnail(
                    photoData = record.photoData,
                    fallbackLabel = record.studentName,
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.studentName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${record.grade} • ${record.categoryEnum().label} • Due ${record.dueDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (record.syncStateEnum() != LocalSyncState.SYNCED) {
                        Spacer(modifier = Modifier.height(4.dp))
                        RecordSyncBadge(syncState = record.syncStateEnum())
                    }
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = badgeColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Paid ${currency.format(record.paidAmount)} / ${currency.format(record.totalAmount)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                    if (record.balanceDue > 0.0) {
                        Text(
                            text = "Balance: ${currency.format(record.balanceDue)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAbsent
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (status != FeeStatus.PAID) {
                        OutlinedButton(onClick = onMarkPaid) {
                            Text("Mark Paid")
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit fee")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete fee", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun RequirementItemCard(
    record: RequirementRecord,
    onIncrement: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = record.statusEnum()
    val statusColor = when (status) {
        RequirementStatus.FULFILLED -> StatusPresent
        RequirementStatus.IN_PROGRESS -> StatusLate
        RequirementStatus.PENDING -> StatusAbsent
    }
    val progress = if (record.quantityNeeded > 0L) {
        (record.quantityFulfilled.toFloat() / record.quantityNeeded.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${record.categoryEnum().label} • ${record.targetGrade} • ${record.priorityEnum().label} Priority",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (record.syncStateEnum() != LocalSyncState.SYNCED) {
                        Spacer(modifier = Modifier.height(4.dp))
                        RecordSyncBadge(syncState = record.syncStateEnum())
                    }
                }
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${record.quantityFulfilled} / ${record.quantityNeeded} units ready",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (record.quantityFulfilled < record.quantityNeeded) {
                        OutlinedButton(onClick = onIncrement) {
                            Text("+1 Unit")
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit requirement")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete requirement", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceFormSheet(
    initial: AttendanceRecord?,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecord) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var grade by remember { mutableStateOf(initial?.grade ?: "Grade 6A") }
    var date by remember { mutableStateOf(initial?.date ?: today) }
    var status by remember { mutableStateOf(initial?.statusEnum() ?: AttendanceStatus.PRESENT) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var photoData by remember { mutableStateOf(initial?.photoData) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Record Student Attendance" else "Edit Attendance",
                style = MaterialTheme.typography.headlineSmall
            )
            PhotoPickerField(
                label = "Student / Child Photo (Optional)",
                photoData = photoData,
                onPhotoChanged = { photoData = it }
            )
            OutlinedTextField(
                value = studentName,
                onValueChange = { studentName = it },
                label = { Text("Student Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = grade,
                    onValueChange = { grade = it },
                    label = { Text("Grade / Class") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Attendance Status", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AttendanceStatus.entries.forEach { option ->
                    FilterChip(
                        selected = status == option,
                        onClick = { status = option },
                        label = { Text(option.label) }
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            AttendanceRecord(
                                id = initial?.id ?: "",
                                studentName = studentName,
                                grade = grade,
                                date = date,
                                status = status.name,
                                notes = notes.ifBlank { null },
                                photoData = photoData
                            )
                        )
                    },
                    enabled = studentName.isNotBlank() && grade.isNotBlank() && date.length >= 8
                ) {
                    Text("Save Attendance")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeeFormSheet(
    initial: FeeRecord?,
    onDismiss: () -> Unit,
    onSave: (FeeRecord) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var grade by remember { mutableStateOf(initial?.grade ?: "Grade 6A") }
    var category by remember { mutableStateOf(initial?.categoryEnum() ?: FeeCategory.TUITION) }
    var totalStr by remember { mutableStateOf(initial?.totalAmount?.let { if (it > 0) it.toInt().toString() else "" } ?: "") }
    var paidStr by remember { mutableStateOf(initial?.paidAmount?.let { it.toInt().toString() } ?: "0") }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: today) }
    var receiptNo by remember { mutableStateOf(initial?.receiptNo ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var photoData by remember { mutableStateOf(initial?.photoData) }

    val totalVal = totalStr.toDoubleOrNull() ?: 0.0
    val paidVal = (paidStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalVal.coerceAtLeast(0.0))

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "New Fee Record" else "Edit Fee Record",
                style = MaterialTheme.typography.headlineSmall
            )
            PhotoPickerField(
                label = "Student / Child Photo (Optional)",
                photoData = photoData,
                onPhotoChanged = { photoData = it }
            )
            OutlinedTextField(
                value = studentName,
                onValueChange = { studentName = it },
                label = { Text("Student Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = grade,
                    onValueChange = { grade = it },
                    label = { Text("Grade / Class") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due Date") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Fee Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeeCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = totalStr,
                    onValueChange = { totalStr = it },
                    label = { Text("Total Fee") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = paidStr,
                    onValueChange = { paidStr = it },
                    label = { Text("Amount Paid") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = receiptNo,
                onValueChange = { receiptNo = it },
                label = { Text("Receipt Reference (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            FeeRecord(
                                id = initial?.id ?: "",
                                studentName = studentName,
                                grade = grade,
                                category = category.name,
                                totalAmount = totalVal,
                                paidAmount = paidVal,
                                dueDate = dueDate,
                                receiptNo = receiptNo.ifBlank { null },
                                notes = notes.ifBlank { null },
                                photoData = photoData
                            )
                        )
                    },
                    enabled = studentName.isNotBlank() && grade.isNotBlank() && totalVal > 0.0
                ) {
                    Text("Save Fee")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequirementFormSheet(
    initial: RequirementRecord?,
    onDismiss: () -> Unit,
    onSave: (RequirementRecord) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.categoryEnum() ?: RequirementCategory.TEXTBOOKS) }
    var targetGrade by remember { mutableStateOf(initial?.targetGrade ?: "All Grades") }
    var neededStr by remember { mutableStateOf(initial?.quantityNeeded?.toString() ?: "10") }
    var fulfilledStr by remember { mutableStateOf(initial?.quantityFulfilled?.toString() ?: "0") }
    var priority by remember { mutableStateOf(initial?.priorityEnum() ?: PriorityLevel.MEDIUM) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val needed = neededStr.toLongOrNull() ?: 0L
    val fulfilled = (fulfilledStr.toLongOrNull() ?: 0L).coerceAtLeast(0L)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add School Requirement" else "Edit Requirement",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Item / Requirement Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = targetGrade,
                onValueChange = { targetGrade = it },
                label = { Text("Target Grade / Department") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RequirementCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = neededStr,
                    onValueChange = { neededStr = it },
                    label = { Text("Qty Needed") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fulfilledStr,
                    onValueChange = { fulfilledStr = it },
                    label = { Text("Qty Fulfilled") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Priority", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriorityLevel.entries.forEach { level ->
                    FilterChip(
                        selected = priority == level,
                        onClick = { priority = level },
                        label = { Text(level.label) }
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Procurement Notes (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            RequirementRecord(
                                id = initial?.id ?: "",
                                title = title,
                                category = category.name,
                                targetGrade = targetGrade,
                                quantityNeeded = needed,
                                quantityFulfilled = fulfilled,
                                priority = priority.name,
                                notes = notes.ifBlank { null }
                            )
                        )
                    },
                    enabled = title.isNotBlank() && targetGrade.isNotBlank() && needed >= 1L
                ) {
                    Text("Save Requirement")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
