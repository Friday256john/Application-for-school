package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.NetworkMonitor
import com.example.data.firebase.SchoolRepository
import com.example.data.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.SyncQueueSheet
import com.example.ui.components.SyncStatusPill
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.DirectoryTab
import com.example.ui.screens.OperationsScreen
import com.example.ui.screens.OperationsTab
import com.example.ui.screens.SchoolProfileScreen
import com.example.ui.theme.CampusHubTheme
import com.example.ui.viewmodel.SchoolViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_OPERATIONS = "operations"
const val ROUTE_DIRECTORY = "directory"
const val ROUTE_SCHOOL = "school_profile"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestinationItem(ROUTE_DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, "nav_dashboard"),
    NavDestinationItem(ROUTE_OPERATIONS, "Records", Icons.Rounded.FactCheck, "nav_operations"),
    NavDestinationItem(ROUTE_DIRECTORY, "Directory", Icons.Rounded.Groups, "nav_directory"),
    NavDestinationItem(ROUTE_SCHOOL, "Campus", Icons.Rounded.School, "nav_school")
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampusHubTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            CampusHubShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusHubShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SchoolViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = SchoolRepository(app)
                val monitor = NetworkMonitor(app)
                SchoolViewModel(
                    repository = repo,
                    networkMonitor = monitor,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val feesState by viewModel.feesState.collectAsStateWithLifecycle()
    val requirementsState by viewModel.requirementsState.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val parentsState by viewModel.parentsState.collectAsStateWithLifecycle()
    val schoolProfileState by viewModel.schoolProfileState.collectAsStateWithLifecycle()
    val outboxItems by viewModel.outboxItems.collectAsStateWithLifecycle()
    val syncState by viewModel.syncBannerState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    var operationsTab by rememberSaveable { mutableStateOf(OperationsTab.ATTENDANCE) }
    var directoryTab by rememberSaveable { mutableStateOf(DirectoryTab.STAFF) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showSyncSheet by remember { mutableStateOf(false) }

    val schoolName = (schoolProfileState as? UiState.Success)?.data?.items?.firstOrNull()?.schoolName
        ?.takeIf { it.isNotBlank() } ?: "Kyarusozi Golden Star"

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = schoolName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (currentRoute) {
                                    ROUTE_DASHBOARD -> "Administrative Dashboard"
                                    ROUTE_OPERATIONS -> "Attendance, Fees & Requirements"
                                    ROUTE_DIRECTORY -> "Staff & Parent Directory"
                                    ROUTE_SCHOOL -> "Location, Mission & History"
                                    else -> "CampusHub"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        SyncStatusPill(
                            syncState = syncState,
                            onClick = { showSyncSheet = true }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        TopDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        TopDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                attendanceState = attendanceState,
                                feesState = feesState,
                                requirementsState = requirementsState,
                                staffState = staffState,
                                parentsState = parentsState,
                                schoolProfileState = schoolProfileState,
                                syncState = syncState,
                                isBusy = isBusy,
                                onNavigateToAttendance = {
                                    operationsTab = OperationsTab.ATTENDANCE
                                    navigateTopLevel(ROUTE_OPERATIONS)
                                },
                                onNavigateToFees = {
                                    operationsTab = OperationsTab.FEES
                                    navigateTopLevel(ROUTE_OPERATIONS)
                                },
                                onNavigateToRequirements = {
                                    operationsTab = OperationsTab.REQUIREMENTS
                                    navigateTopLevel(ROUTE_OPERATIONS)
                                },
                                onNavigateToStaff = {
                                    directoryTab = DirectoryTab.STAFF
                                    navigateTopLevel(ROUTE_DIRECTORY)
                                },
                                onNavigateToParents = {
                                    directoryTab = DirectoryTab.PARENTS
                                    navigateTopLevel(ROUTE_DIRECTORY)
                                },
                                onNavigateToSchoolProfile = {
                                    navigateTopLevel(ROUTE_SCHOOL)
                                },
                                onLoadDemoData = { viewModel.seedDemoSchoolRecords() }
                            )
                        }

                        composable(ROUTE_OPERATIONS) {
                            OperationsScreen(
                                selectedTab = operationsTab,
                                onTabSelected = { operationsTab = it },
                                attendanceState = attendanceState,
                                feesState = feesState,
                                requirementsState = requirementsState,
                                onSaveAttendance = { viewModel.saveAttendance(it) },
                                onToggleAttendanceStatus = { id, status ->
                                    viewModel.toggleAttendanceStatus(id, status)
                                },
                                onSaveFee = { viewModel.saveFee(it) },
                                onMarkFeePaid = { viewModel.recordFullFeePayment(it) },
                                onSaveRequirement = { viewModel.saveRequirement(it) },
                                onIncrementRequirement = { viewModel.incrementRequirementFulfilled(it) },
                                onDeleteRecord = { col, id, label ->
                                    viewModel.deleteRecord(col, id, label)
                                }
                            )
                        }

                        composable(ROUTE_DIRECTORY) {
                            DirectoryScreen(
                                selectedTab = directoryTab,
                                onTabSelected = { directoryTab = it },
                                staffState = staffState,
                                parentsState = parentsState,
                                onSaveStaff = { viewModel.saveStaff(it) },
                                onSaveParent = { viewModel.saveParent(it) },
                                onDeleteRecord = { col, id, label ->
                                    viewModel.deleteRecord(col, id, label)
                                }
                            )
                        }

                        composable(ROUTE_SCHOOL) {
                            SchoolProfileScreen(
                                profileState = schoolProfileState,
                                onSaveProfile = { profile, exists ->
                                    viewModel.saveSchoolProfile(profile, exists)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign Out") },
            text = {
                Text(
                    "Signed in as ${userEmail ?: "administrator"}. Unsynced offline edits remain cached until re-authenticated, or wait until sync completes before signing out."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOutUser(credentialManager = credentialManager, scope = scope)
                    }
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Stay Signed In")
                }
            }
        )
    }

    if (showSyncSheet) {
        SyncQueueSheet(
            syncState = syncState,
            outboxItems = outboxItems,
            onSyncNow = { viewModel.syncNow() },
            onDismiss = { showSyncSheet = false }
        )
    }
}
