package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LocalSyncState
import com.example.data.model.ParentRecord
import com.example.data.model.ParentRelationship
import com.example.data.model.PreferredChannel
import com.example.data.model.SnapshotResult
import com.example.data.model.StaffRecord
import com.example.data.model.StaffStatus
import com.example.data.model.UiState
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.ProfilePhotoThumbnail
import com.example.ui.components.RecordSyncBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusLate
import com.example.ui.theme.StatusPresent

enum class DirectoryTab(val label: String) {
    STAFF("Teaching Staff"),
    PARENTS("Parents & Children")
}

@Composable
fun DirectoryScreen(
    selectedTab: DirectoryTab,
    onTabSelected: (DirectoryTab) -> Unit,
    staffState: UiState<SnapshotResult<StaffRecord>>,
    parentsState: UiState<SnapshotResult<ParentRecord>>,
    onSaveStaff: (StaffRecord) -> Unit,
    onSaveParent: (ParentRecord) -> Unit,
    onDeleteRecord: (collection: String, id: String, label: String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingStaff by remember { mutableStateOf<StaffRecord?>(null) }
    var showStaffSheet by remember { mutableStateOf(false) }

    var editingParent by remember { mutableStateOf<ParentRecord?>(null) }
    var showParentSheet by remember { mutableStateOf(false) }

    var pendingDelete by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val staffList = (staffState as? UiState.Success)?.data?.items.orEmpty()
    val parentsList = (parentsState as? UiState.Success)?.data?.items.orEmpty()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == DirectoryTab.STAFF) {
                        editingStaff = null
                        showStaffSheet = true
                    } else {
                        editingParent = null
                        showParentSheet = true
                    }
                },
                modifier = Modifier.testTag("directory_fab")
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
                DirectoryTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        shape = SegmentedButtonDefaults.itemShape(idx, DirectoryTab.entries.size),
                        modifier = Modifier.testTag("dir_tab_${tab.name.lowercase()}")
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

            if (selectedTab == DirectoryTab.STAFF) {
                val filtered = staffList.filter {
                    searchQuery.isBlank() ||
                        it.fullName.contains(searchQuery, ignoreCase = true) ||
                        it.department.contains(searchQuery, ignoreCase = true) ||
                        it.role.contains(searchQuery, ignoreCase = true) ||
                        it.employeeId.contains(searchQuery, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Badge,
                        title = "No teaching staff records",
                        description = "Add teachers, heads of department, qualifications, room assignments, and staff portraits.",
                        primaryActionLabel = "Add Teacher",
                        onPrimaryAction = {
                            editingStaff = null
                            showStaffSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { member ->
                            StaffItemCard(
                                record = member,
                                onEdit = {
                                    editingStaff = member
                                    showStaffSheet = true
                                },
                                onDelete = {
                                    pendingDelete = Triple("staff", member.id, member.fullName)
                                }
                            )
                        }
                    }
                }
            } else {
                val filtered = parentsList.filter {
                    searchQuery.isBlank() ||
                        it.parentName.contains(searchQuery, ignoreCase = true) ||
                        it.studentName.contains(searchQuery, ignoreCase = true) ||
                        it.grade.contains(searchQuery, ignoreCase = true) ||
                        it.phone.contains(searchQuery, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.FamilyRestroom,
                        title = "No parent records yet",
                        description = "Capture parent and guardian contact info along with both parent and child photos.",
                        primaryActionLabel = "Add Parent Record",
                        onPrimaryAction = {
                            editingParent = null
                            showParentSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { parent ->
                            ParentItemCard(
                                record = parent,
                                onEdit = {
                                    editingParent = parent
                                    showParentSheet = true
                                },
                                onDelete = {
                                    pendingDelete = Triple("parents", parent.id, parent.parentName)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStaffSheet) {
        StaffFormSheet(
            initial = editingStaff,
            onDismiss = { showStaffSheet = false },
            onSave = {
                onSaveStaff(it)
                showStaffSheet = false
            }
        )
    }

    if (showParentSheet) {
        ParentFormSheet(
            initial = editingParent,
            onDismiss = { showParentSheet = false },
            onSave = {
                onSaveParent(it)
                showParentSheet = false
            }
        )
    }

    pendingDelete?.let { (collection, id, label) ->
        DeleteConfirmDialog(
            title = "Delete Record",
            message = "Remove $label from the directory?",
            onConfirm = {
                onDeleteRecord(collection, id, label)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun StaffItemCard(
    record: StaffRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val status = record.statusEnum()
    val statusColor = if (status == StaffStatus.ACTIVE) StatusPresent else StatusLate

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfilePhotoThumbnail(
                    photoData = record.photoData,
                    fallbackLabel = record.fullName,
                    size = 52.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "${record.role} • ${record.department}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${record.employeeId} • ${record.qualification} • Joined ${record.joinedYear}" +
                            (if (!record.room.isNullOrBlank()) " • ${record.room}" else ""),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.syncStateEnum() != LocalSyncState.SYNCED) {
                        Spacer(modifier = Modifier.height(4.dp))
                        RecordSyncBadge(syncState = record.syncStateEnum())
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (record.phone.isNotBlank()) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${record.phone}")))
                            }
                        }) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call")
                        }
                    }
                    if (record.email.isNotBlank()) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${record.email}")))
                            }
                        }) {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Email")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${record.fullName}")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${record.fullName}", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentItemCard(
    record: ParentRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current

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
                // Parent photo + linked child photo side by side
                Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    ProfilePhotoThumbnail(
                        photoData = record.photoData,
                        fallbackLabel = record.parentName,
                        size = 48.dp
                    )
                    ProfilePhotoThumbnail(
                        photoData = record.childPhotoData,
                        fallbackLabel = record.studentName,
                        size = 38.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.align(Alignment.Bottom)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.parentName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        RecordSyncBadge(syncState = record.syncStateEnum())
                    }
                    Text(
                        text = "${record.relationshipEnum().label} of ${record.studentName} (${record.grade})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Home,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = record.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${record.phone}")))
                        }
                    }) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(record.phone)
                    }
                    if (!record.email.isNullOrBlank()) {
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${record.email}")))
                            }
                        }) {
                            Icon(Icons.Rounded.Email, contentDescription = "Email ${record.parentName}")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${record.parentName}")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${record.parentName}", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffFormSheet(
    initial: StaffRecord?,
    onDismiss: () -> Unit,
    onSave: (StaffRecord) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var employeeId by remember { mutableStateOf(initial?.employeeId ?: "TCH-") }
    var department by remember { mutableStateOf(initial?.department ?: "Sciences") }
    var role by remember { mutableStateOf(initial?.role ?: "Class Teacher") }
    var qualification by remember { mutableStateOf(initial?.qualification ?: "B.Ed.") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var room by remember { mutableStateOf(initial?.room ?: "") }
    var joinedYearStr by remember { mutableStateOf(initial?.joinedYear?.toString() ?: "2024") }
    var status by remember { mutableStateOf(initial?.statusEnum() ?: StaffStatus.ACTIVE) }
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
                text = if (initial == null) "Add Teaching Staff" else "Edit Teaching Staff",
                style = MaterialTheme.typography.headlineSmall
            )
            PhotoPickerField(
                label = "Teacher Portrait (Optional)",
                photoData = photoData,
                onPhotoChanged = { photoData = it }
            )
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = employeeId,
                    onValueChange = { employeeId = it },
                    label = { Text("Staff ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = joinedYearStr,
                    onValueChange = { joinedYearStr = it },
                    label = { Text("Year Joined") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Role / Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = qualification,
                onValueChange = { qualification = it },
                label = { Text("Qualification") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Classroom / Office") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Duty Status", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StaffStatus.entries.forEach { option ->
                    FilterChip(
                        selected = status == option,
                        onClick = { status = option },
                        label = { Text(option.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            StaffRecord(
                                id = initial?.id ?: "",
                                fullName = fullName,
                                employeeId = employeeId,
                                department = department,
                                role = role,
                                qualification = qualification,
                                email = email,
                                phone = phone,
                                room = room.ifBlank { null },
                                status = status.name,
                                joinedYear = (joinedYearStr.toLongOrNull() ?: 2024L).coerceIn(1950L, 2100L),
                                photoData = photoData
                            )
                        )
                    },
                    enabled = fullName.isNotBlank() && employeeId.isNotBlank() && department.isNotBlank() && role.isNotBlank()
                ) {
                    Text("Save Staff")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParentFormSheet(
    initial: ParentRecord?,
    onDismiss: () -> Unit,
    onSave: (ParentRecord) -> Unit
) {
    var parentName by remember { mutableStateOf(initial?.parentName ?: "") }
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var grade by remember { mutableStateOf(initial?.grade ?: "Primary 5") }
    var relationship by remember { mutableStateOf(initial?.relationshipEnum() ?: ParentRelationship.MOTHER) }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var emergencyContact by remember { mutableStateOf(initial?.emergencyContact ?: "") }
    var preferredChannel by remember { mutableStateOf(initial?.channelEnum() ?: PreferredChannel.PHONE) }
    var parentPhotoData by remember { mutableStateOf(initial?.photoData) }
    var childPhotoData by remember { mutableStateOf(initial?.childPhotoData) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add Parent & Child Record" else "Edit Parent Record",
                style = MaterialTheme.typography.headlineSmall
            )
            PhotoPickerField(
                label = "Parent / Guardian Photo (Optional)",
                photoData = parentPhotoData,
                onPhotoChanged = { parentPhotoData = it }
            )
            PhotoPickerField(
                label = "Child / Student Photo (Optional)",
                photoData = childPhotoData,
                onPhotoChanged = { childPhotoData = it }
            )
            OutlinedTextField(
                value = parentName,
                onValueChange = { parentName = it },
                label = { Text("Parent / Guardian Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("Child / Student Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = grade,
                    onValueChange = { grade = it },
                    label = { Text("Grade / Class") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Relationship", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParentRelationship.entries.forEach { rel ->
                    FilterChip(
                        selected = relationship == rel,
                        onClick = { relationship = rel },
                        label = { Text(rel.label) }
                    )
                }
            }
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Primary Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email (Optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Home Address / Village") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = emergencyContact,
                onValueChange = { emergencyContact = it },
                label = { Text("Emergency Contact (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Preferred Contact Channel", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreferredChannel.entries.forEach { ch ->
                    FilterChip(
                        selected = preferredChannel == ch,
                        onClick = { preferredChannel = ch },
                        label = { Text(ch.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            ParentRecord(
                                id = initial?.id ?: "",
                                parentName = parentName,
                                studentName = studentName,
                                grade = grade,
                                relationship = relationship.name,
                                phone = phone,
                                email = email.ifBlank { null },
                                address = address,
                                emergencyContact = emergencyContact.ifBlank { null },
                                preferredChannel = preferredChannel.name,
                                photoData = parentPhotoData,
                                childPhotoData = childPhotoData
                            )
                        )
                    },
                    enabled = parentName.isNotBlank() && studentName.isNotBlank() && phone.isNotBlank() && address.isNotBlank()
                ) {
                    Text("Save Parent")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
