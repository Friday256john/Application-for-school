package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.ImageCompressionHelper
import com.example.data.model.LocalSyncState
import com.example.data.model.SchoolProfile
import com.example.data.model.SnapshotResult
import com.example.data.model.UiState
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.RecordSyncBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun SchoolProfileScreen(
    profileState: UiState<SnapshotResult<SchoolProfile>>,
    onSaveProfile: (SchoolProfile, existsInStore: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storedProfile = (profileState as? UiState.Success)?.data?.items?.firstOrNull()
    val existsInStore = storedProfile != null

    val displayProfile = storedProfile ?: defaultKyarusoziProfile()
    var showEditSheet by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageCompressionHelper.compressUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimension = 480,
                    maxBase64Chars = 130_000
                ).getOrNull()
                if (encoded != null) {
                    val updated = displayProfile.copy(
                        galleryPhotos = (displayProfile.galleryPhotos + encoded).take(4)
                    )
                    onSaveProfile(updated, existsInStore)
                }
            }
        }
    }

    val campusBitmap = remember(displayProfile.campusPhotoData) {
        ImageCompressionHelper.decodeBase64ToImageBitmap(displayProfile.campusPhotoData)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("school_profile_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Campus Hero Banner with School Name & Edit Button
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    if (campusBitmap != null) {
                        Image(
                            bitmap = campusBitmap,
                            contentDescription = "${displayProfile.schoolName} campus photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_campus_hero),
                            contentDescription = "${displayProfile.schoolName} illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x330E1E30), Color(0xEC12263C))
                                )
                            )
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        IconButton(
                            onClick = { showEditSheet = true },
                            modifier = Modifier.testTag("edit_school_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit school profile",
                                tint = Color.White
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "EST. ${displayProfile.foundedYear}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(0xFFF4B942)
                        )
                        Text(
                            text = displayProfile.schoolName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "\"${displayProfile.motto}\"",
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // 2. School Photo Gallery (Upload up to 4 Campus Photos)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Campus Photo Gallery", style = MaterialTheme.typography.titleMedium)
                        }
                        if (displayProfile.galleryPhotos.size < 4) {
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("add_school_gallery_photo")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Photo")
                            }
                        }
                    }

                    if (displayProfile.galleryPhotos.isEmpty()) {
                        Text(
                            text = "Add campus buildings, classrooms, assembly grounds, or school event photos. Images compress automatically and sync offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(displayProfile.galleryPhotos) { index, photoBase64 ->
                                val bmp = remember(photoBase64) {
                                    ImageCompressionHelper.decodeBase64ToImageBitmap(photoBase64)
                                }
                                Box(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .height(104.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "School campus photo ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(28.dp)
                                    ) {
                                        IconButton(onClick = {
                                            val updatedList = displayProfile.galleryPhotos.toMutableList().also {
                                                it.removeAt(index)
                                            }
                                            onSaveProfile(displayProfile.copy(galleryPhotos = updatedList), existsInStore)
                                        }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Location & Contact Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("School Location & Contact", style = MaterialTheme.typography.titleMedium)
                        }
                        if (existsInStore && displayProfile.syncStateEnum() != LocalSyncState.SYNCED) {
                            RecordSyncBadge(syncState = displayProfile.syncStateEnum())
                        }
                    }

                    Text(
                        text = "${displayProfile.address}\n${displayProfile.cityRegion}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "GPS: ${displayProfile.latitude}°, ${displayProfile.longitude}°",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Leadership: ${displayProfile.principalName}", style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val geoUri = Uri.parse(
                                    "geo:${displayProfile.latitude},${displayProfile.longitude}?q=${Uri.encode(displayProfile.schoolName + ", " + displayProfile.address)}"
                                )
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Map")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${displayProfile.phone}")))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${displayProfile.email}")))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = "Email school office", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 4. Mission & Vision
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Our Mission", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = displayProfile.mission,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (displayProfile.vision.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text("Our Vision", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(
                            text = displayProfile.vision,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 5. School History & Milestones Timeline
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.HistoryEdu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Heritage & History", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = displayProfile.historySummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (displayProfile.milestones.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            displayProfile.milestones.forEach { entry ->
                                val parts = entry.split("|")
                                val year = parts.getOrNull(0)?.trim().orEmpty()
                                val title = parts.getOrNull(1)?.trim().orEmpty()
                                val detail = parts.getOrNull(2)?.trim().orEmpty()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = year.ifBlank { "•" },
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (title.isNotBlank()) {
                                            Text(title, style = MaterialTheme.typography.titleSmall)
                                        }
                                        if (detail.isNotBlank()) {
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showEditSheet = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Update School Location, Mission & History")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showEditSheet) {
        SchoolProfileEditSheet(
            initial = displayProfile,
            onDismiss = { showEditSheet = false },
            onSave = { updated ->
                onSaveProfile(updated, existsInStore)
                showEditSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SchoolProfileEditSheet(
    initial: SchoolProfile,
    onDismiss: () -> Unit,
    onSave: (SchoolProfile) -> Unit
) {
    var schoolName by remember { mutableStateOf(initial.schoolName) }
    var motto by remember { mutableStateOf(initial.motto) }
    var address by remember { mutableStateOf(initial.address) }
    var cityRegion by remember { mutableStateOf(initial.cityRegion) }
    var latStr by remember { mutableStateOf(initial.latitude.toString()) }
    var lngStr by remember { mutableStateOf(initial.longitude.toString()) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var website by remember { mutableStateOf(initial.website ?: "") }
    var foundedYearStr by remember { mutableStateOf(initial.foundedYear.toString()) }
    var principalName by remember { mutableStateOf(initial.principalName) }
    var mission by remember { mutableStateOf(initial.mission) }
    var vision by remember { mutableStateOf(initial.vision) }
    var historySummary by remember { mutableStateOf(initial.historySummary) }
    var milestonesText by remember { mutableStateOf(initial.milestones.joinToString("\n")) }
    var campusPhotoData by remember { mutableStateOf(initial.campusPhotoData) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit School Profile", style = MaterialTheme.typography.headlineSmall)

            PhotoPickerField(
                label = "Main School Cover Photo",
                photoData = campusPhotoData,
                onPhotoChanged = { campusPhotoData = it },
                maxDimension = 560,
                maxBase64Chars = 170_000,
                isBanner = true
            )

            OutlinedTextField(
                value = schoolName,
                onValueChange = { schoolName = it },
                label = { Text("School Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = motto,
                onValueChange = { motto = it },
                label = { Text("School Motto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Campus Street Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = cityRegion,
                onValueChange = { cityRegion = it },
                label = { Text("District / City & Region") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = latStr,
                    onValueChange = { latStr = it },
                    label = { Text("Latitude") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lngStr,
                    onValueChange = { lngStr = it },
                    label = { Text("Longitude") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = foundedYearStr,
                    onValueChange = { foundedYearStr = it },
                    label = { Text("Founded Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = principalName,
                    onValueChange = { principalName = it },
                    label = { Text("Head Teacher / Principal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Office Phone") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Office Email") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = website,
                onValueChange = { website = it },
                label = { Text("Website (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mission,
                onValueChange = { mission = it },
                label = { Text("Mission Statement") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = vision,
                onValueChange = { vision = it },
                label = { Text("Vision Statement") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = historySummary,
                onValueChange = { historySummary = it },
                label = { Text("School History") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = milestonesText,
                onValueChange = { milestonesText = it },
                label = { Text("Milestones (one per line: Year|Title|Summary)") },
                minLines = 3,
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
                            initial.copy(
                                schoolName = schoolName,
                                motto = motto,
                                address = address,
                                cityRegion = cityRegion,
                                latitude = (latStr.toDoubleOrNull() ?: initial.latitude).coerceIn(-90.0, 90.0),
                                longitude = (lngStr.toDoubleOrNull() ?: initial.longitude).coerceIn(-180.0, 180.0),
                                phone = phone,
                                email = email,
                                website = website.ifBlank { null },
                                foundedYear = (foundedYearStr.toLongOrNull() ?: initial.foundedYear).coerceIn(1800L, 2100L),
                                principalName = principalName,
                                mission = mission,
                                vision = vision,
                                historySummary = historySummary,
                                milestones = milestonesText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(15),
                                campusPhotoData = campusPhotoData
                            )
                        )
                    },
                    enabled = schoolName.isNotBlank() && address.isNotBlank() && mission.isNotBlank() && historySummary.isNotBlank()
                ) {
                    Text("Save School Profile")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun defaultKyarusoziProfile(): SchoolProfile = SchoolProfile(
    id = "main",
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
    historySummary = "Founded in 2004 in Kyarusozi Town Council, Kyarusozi Golden Star School began as a community-driven learning center and steadily grew into a vibrant campus serving families across Kyenjojo District.",
    milestones = listOf(
        "2004|School Founded|Opened in Kyarusozi with 3 classrooms and pioneer learners.",
        "2011|Main Academic Block|Completed permanent classroom wing and school library.",
        "2018|Science & Computer Hall|Introduced practical science kits and digital literacy.",
        "2026|CampusHub Digital Sync|Unified attendance, fees, requirements, staff, and parent records."
    )
)
