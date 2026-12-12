package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.ImageCompressionHelper
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.ParentRecord
import com.example.data.model.RequirementRecord
import com.example.data.model.RequirementStatus
import com.example.data.model.SchoolProfile
import com.example.data.model.SnapshotResult
import com.example.data.model.StaffRecord
import com.example.data.model.StaffStatus
import com.example.data.model.SyncBannerState
import com.example.data.model.UiState
import com.example.ui.components.AttendanceInsightsCard
import com.example.ui.components.FeeAnalyticsCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.ProfilePhotoThumbnail
import com.example.ui.components.RequirementsReadinessCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusLate
import com.example.ui.theme.StatusPresent
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    attendanceState: UiState<SnapshotResult<AttendanceRecord>>,
    feesState: UiState<SnapshotResult<FeeRecord>>,
    requirementsState: UiState<SnapshotResult<RequirementRecord>>,
    staffState: UiState<SnapshotResult<StaffRecord>>,
    parentsState: UiState<SnapshotResult<ParentRecord>>,
    schoolProfileState: UiState<SnapshotResult<SchoolProfile>>,
    syncState: SyncBannerState,
    isBusy: Boolean,
    onNavigateToAttendance: () -> Unit,
    onNavigateToFees: () -> Unit,
    onNavigateToRequirements: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onNavigateToParents: () -> Unit,
    onNavigateToSchoolProfile: () -> Unit,
    onLoadDemoData: () -> Unit
) {
    val attendance = (attendanceState as? UiState.Success)?.data?.items.orEmpty()
    val fees = (feesState as? UiState.Success)?.data?.items.orEmpty()
    val requirements = (requirementsState as? UiState.Success)?.data?.items.orEmpty()
    val staff = (staffState as? UiState.Success)?.data?.items.orEmpty()
    val parents = (parentsState as? UiState.Success)?.data?.items.orEmpty()
    val profile = (schoolProfileState as? UiState.Success)?.data?.items?.firstOrNull()

    val isLoading = attendanceState is UiState.Loading && feesState is UiState.Loading
    val isCompletelyEmpty = attendance.isEmpty() && fees.isEmpty() &&
        requirements.isEmpty() && staff.isEmpty() && parents.isEmpty() && profile == null

    val currency = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 }
    }

    val presentCount = attendance.count { it.statusEnum() == AttendanceStatus.PRESENT || it.statusEnum() == AttendanceStatus.LATE }
    val attendancePct = if (attendance.isEmpty()) 0 else ((presentCount.toFloat() / attendance.size) * 100).roundToInt()
    val pendingFeesTotal = fees.sumOf { it.balanceDue }
    val pendingInvoicesCount = fees.count { it.statusEnum() != FeeStatus.PAID }
    val activeStaffCount = staff.count { it.statusEnum() == StaffStatus.ACTIVE }
    val openReqCount = requirements.count { it.statusEnum() != RequirementStatus.FULFILLED }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. School Identity Banner
            item {
                SchoolHeroCard(
                    profile = profile,
                    syncState = syncState,
                    onClick = onNavigateToSchoolProfile
                )
            }

            // Optional Quick Demo Loader when fresh workspace is empty
            if (!isLoading && isCompletelyEmpty) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Start Managing Kyarusozi Golden Star School",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "Add your own records across Attendance, Fees, Requirements, Staff, and Parents, or load starter records to preview live charts right away.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onLoadDemoData,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("load_demo_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Text("Load Sample School Data")
                                    }
                                }
                                OutlinedButton(onClick = onNavigateToSchoolProfile) {
                                    Text("Edit Campus Info")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Real-time KPI Grid
            item {
                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricKpiCard(
                                title = "ATTENDANCE",
                                value = if (attendance.isEmpty()) "0%" else "$attendancePct%",
                                subtitle = "$presentCount of ${attendance.size} learners present/late",
                                icon = Icons.Rounded.FactCheck,
                                accentColor = StatusPresent,
                                modifier = Modifier.weight(1f).testTag("kpi_attendance"),
                                onClick = onNavigateToAttendance
                            )
                            MetricKpiCard(
                                title = "PENDING FEES",
                                value = currency.format(pendingFeesTotal),
                                subtitle = "$pendingInvoicesCount open invoices awaiting collection",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                accentColor = StatusLate,
                                modifier = Modifier.weight(1f).testTag("kpi_fees"),
                                onClick = onNavigateToFees
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricKpiCard(
                                title = "TEACHING STAFF",
                                value = staff.size.toString(),
                                subtitle = "$activeStaffCount active faculty across departments",
                                icon = Icons.Rounded.Badge,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).testTag("kpi_staff"),
                                onClick = onNavigateToStaff
                            )
                            MetricKpiCard(
                                title = "REQUIREMENTS",
                                value = openReqCount.toString(),
                                subtitle = "${parents.size} registered parents & guardians",
                                icon = Icons.Rounded.Inventory2,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f).testTag("kpi_requirements"),
                                onClick = onNavigateToRequirements
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricKpiCard(
                                title = "ATTENDANCE",
                                value = if (attendance.isEmpty()) "0%" else "$attendancePct%",
                                subtitle = "$presentCount/${attendance.size} present",
                                icon = Icons.Rounded.FactCheck,
                                accentColor = StatusPresent,
                                modifier = Modifier.weight(1f).testTag("kpi_attendance"),
                                onClick = onNavigateToAttendance
                            )
                            MetricKpiCard(
                                title = "PENDING FEES",
                                value = currency.format(pendingFeesTotal),
                                subtitle = "$pendingInvoicesCount open bills",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                accentColor = StatusLate,
                                modifier = Modifier.weight(1f).testTag("kpi_fees"),
                                onClick = onNavigateToFees
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricKpiCard(
                                title = "STAFF",
                                value = staff.size.toString(),
                                subtitle = "$activeStaffCount active teachers",
                                icon = Icons.Rounded.Badge,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).testTag("kpi_staff"),
                                onClick = onNavigateToStaff
                            )
                            MetricKpiCard(
                                title = "PARENTS",
                                value = parents.size.toString(),
                                subtitle = "$openReqCount open needs",
                                icon = Icons.Rounded.FamilyRestroom,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f).testTag("kpi_parents"),
                                onClick = onNavigateToParents
                            )
                        }
                    }
                }
            }

            // 3. Quick Links to Teaching Staff Records
            item {
                SectionHeader(
                    title = "Teaching Staff Quick Links",
                    actionLabel = "All Staff",
                    onActionClick = onNavigateToStaff
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (staff.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToStaff)
                            .testTag("quick_link_staff_empty"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Add Teaching Staff Records", style = MaterialTheme.typography.titleSmall)
                                    Text("Capture faculty departments, qualifications, and contacts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(staff.take(6), key = { it.id }) { member ->
                            Card(
                                modifier = Modifier
                                    .width(210.dp)
                                    .clickable(onClick = onNavigateToStaff),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ProfilePhotoThumbnail(
                                        photoData = member.photoData,
                                        fallbackLabel = member.fullName,
                                        size = 42.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = member.department,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = member.statusEnum().label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (member.statusEnum() == StaffStatus.ACTIVE) StatusPresent else StatusLate
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Administrative Insight Graphs
            item {
                SectionHeader(title = "Administrative Insights")
                Spacer(modifier = Modifier.height(8.dp))
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AttendanceInsightsCard(
                            records = attendance,
                            modifier = Modifier.weight(1f)
                        )
                        FeeAnalyticsCard(
                            fees = fees,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AttendanceInsightsCard(records = attendance)
                        FeeAnalyticsCard(fees = fees)
                    }
                }
            }

            item {
                RequirementsReadinessCard(requirements = requirements)
            }

            // 5. Quick Shortcuts Row
            item {
                SectionHeader(title = "Quick Capture Actions")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Mark Roll",
                        icon = Icons.Rounded.CheckCircle,
                        onClick = onNavigateToAttendance,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Fee Ledger",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = onNavigateToFees,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "School Info",
                        icon = Icons.Rounded.School,
                        onClick = onNavigateToSchoolProfile,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SchoolHeroCard(
    profile: SchoolProfile?,
    syncState: SyncBannerState,
    onClick: () -> Unit
) {
    val campusBitmap = remember(profile?.campusPhotoData) {
        ImageCompressionHelper.decodeBase64ToImageBitmap(profile?.campusPhotoData)
    }
    val schoolName = profile?.schoolName?.ifBlank { "Kyarusozi Golden Star School" }
        ?: "Kyarusozi Golden Star School"
    val motto = profile?.motto?.ifBlank { "Strive for Excellence, Shine with Integrity" }
        ?: "Strive for Excellence, Shine with Integrity"
    val locationLine = if (profile != null) "${profile.address} • ${profile.cityRegion}"
    else "Kyarusozi Town Council • Kyenjojo District"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("school_hero_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            if (campusBitmap != null) {
                Image(
                    bitmap = campusBitmap,
                    contentDescription = "$schoolName campus photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_campus_hero),
                    contentDescription = "$schoolName campus illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x550E1E30),
                                Color(0xE616324F)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (profile != null) "Est. ${profile.foundedYear}" else "School Portal",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (syncState.isOnline) "Cloud Sync Active" else "Offline Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = schoolName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "\"$motto\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFFF4B942),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = locationLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
