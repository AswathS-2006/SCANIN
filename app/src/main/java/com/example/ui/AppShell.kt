package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.auth.signOut
import com.example.ui.components.StatusBadge
import com.example.ui.screens.AttendanceConfirmationScreen
import com.example.ui.screens.AttendanceHistoryScreen
import com.example.ui.screens.AttendanceReportScreen
import com.example.ui.screens.ClassManagementScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.QRGeneratorScreen
import com.example.ui.screens.QRScannerScreen
import com.example.ui.screens.StudentDashboardScreen
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber700
import com.example.ui.viewmodel.SmartAttendanceViewModel

private enum class TeacherTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Dashboard),
    CLASSES("Classes", Icons.Rounded.Class),
    QR("QR Code", Icons.Rounded.QrCode2),
    REPORTS("Reports", Icons.Rounded.Assessment)
}

private enum class StudentTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Dashboard),
    SCAN("Scan", Icons.Rounded.QrCodeScanner),
    HISTORY("History", Icons.Rounded.History)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartAttendanceAppShell(
    viewModel: SmartAttendanceViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val classesState by viewModel.classesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val studentAttendanceState by viewModel.studentAttendanceState.collectAsStateWithLifecycle()
    val teacherAttendanceState by viewModel.teacherAttendanceState.collectAsStateWithLifecycle()
    val activeQr by viewModel.activeQrState.collectAsStateWithLifecycle()
    val confirmationResult by viewModel.confirmationResult.collectAsStateWithLifecycle()
    val preselectedClassId by viewModel.selectedClassIdForQr.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var editingProfile by remember { mutableStateOf(false) }
    var teacherTab by remember { mutableStateOf(TeacherTab.HOME) }
    var studentTab by remember { mutableStateOf(StudentTab.HOME) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading workspace...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Unable to load profile", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = pState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                signOut(credentialManager, scope, onSignedOut)
                            }
                        ) {
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null || editingProfile) {
                BackHandler(enabled = editingProfile && profile != null) {
                    editingProfile = false
                }
                ProfileSetupScreen(
                    initialName = profile?.name ?: viewModel.userDisplayName,
                    email = profile?.email ?: viewModel.userEmail,
                    initialStudentId = profile?.studentId ?: "",
                    initialRole = profile?.resolvedRole ?: UserRole.STUDENT,
                    isBusy = isBusy,
                    isEditing = profile != null,
                    onSave = { name, studentId, role ->
                        viewModel.saveProfile(
                            name = name,
                            studentId = studentId,
                            role = role,
                            isExisting = profile != null,
                            onDone = { editingProfile = false }
                        )
                    }
                )
                return
            }

            // Show confirmation screen over student tabs right after QR scan
            val currentConfirmation = confirmationResult
            if (currentConfirmation != null) {
                AttendanceConfirmationScreen(
                    result = currentConfirmation,
                    onDone = {
                        viewModel.clearConfirmation()
                        studentTab = StudentTab.HOME
                    },
                    onScanAnother = {
                        viewModel.clearConfirmation()
                        studentTab = StudentTab.SCAN
                    }
                )
                return
            }

            val role = profile.resolvedRole
            val classes = (classesState as? UiState.Success)?.data.orEmpty()
            val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
            val studentRecords = (studentAttendanceState as? UiState.Success)?.data.orEmpty()
            val teacherRecords = (teacherAttendanceState as? UiState.Success)?.data.orEmpty()

            // BackHandler returns to HOME tab from secondary tabs
            if (role == UserRole.TEACHER && teacherTab != TeacherTab.HOME) {
                BackHandler { teacherTab = TeacherTab.HOME }
            } else if (role == UserRole.STUDENT && studentTab != StudentTab.HOME) {
                BackHandler { studentTab = StudentTab.HOME }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusBadge(
                                        text = if (viewModel.isGuestMode) "GUEST · ${role.label.uppercase()}" else role.label.uppercase(),
                                        containerColor = if (viewModel.isGuestMode) Amber100 else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (viewModel.isGuestMode) Amber700 else MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            actions = {
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.testTag("profile_menu_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = "Account menu",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = profile.email,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        HorizontalDivider()
                                        val otherRole = if (role == UserRole.TEACHER) UserRole.STUDENT else UserRole.TEACHER
                                        DropdownMenuItem(
                                            text = { Text("Switch to ${otherRole.label}") },
                                            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                viewModel.switchRole(otherRole)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Edit Profile") },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                editingProfile = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (viewModel.isGuestMode) "Exit Guest Mode" else "Sign Out")
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.Logout,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                if (viewModel.isGuestMode) {
                                                    onSignedOut()
                                                } else {
                                                    signOut(credentialManager, scope, onSignedOut)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                if (role == UserRole.TEACHER) {
                                    TeacherTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = teacherTab == tab,
                                            onClick = { teacherTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_teacher_${tab.name.lowercase()}")
                                        )
                                    }
                                } else {
                                    StudentTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = studentTab == tab,
                                            onClick = { studentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_student_${tab.name.lowercase()}")
                                        )
                                    }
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
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))
                                if (role == UserRole.TEACHER) {
                                    TeacherTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = teacherTab == tab,
                                            onClick = { teacherTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                } else {
                                    StudentTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = studentTab == tab,
                                            onClick = { studentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                            ) {
                                if (role == UserRole.TEACHER) {
                                    when (teacherTab) {
                                        TeacherTab.HOME -> TeacherDashboardScreen(
                                            profile = profile,
                                            classes = classes,
                                            sessions = sessions,
                                            records = teacherRecords,
                                            onOpenClasses = { teacherTab = TeacherTab.CLASSES },
                                            onOpenQrGenerator = { classId ->
                                                if (classId != null) viewModel.preselectClassForQr(classId)
                                                teacherTab = TeacherTab.QR
                                            },
                                            onOpenReports = { teacherTab = TeacherTab.REPORTS },
                                            onEndSession = { viewModel.endSessionById(it) }
                                        )

                                        TeacherTab.CLASSES -> ClassManagementScreen(
                                            classes = classes,
                                            isBusy = isBusy,
                                            onCreateClass = { cls, sub, code, onDone ->
                                                viewModel.createClass(cls, sub, code, onDone)
                                            },
                                            onDeleteClass = { viewModel.deleteClass(it) },
                                            onStartQrForClass = { cls ->
                                                viewModel.preselectClassForQr(cls.id)
                                                teacherTab = TeacherTab.QR
                                            }
                                        )

                                        TeacherTab.QR -> QRGeneratorScreen(
                                            classes = classes,
                                            preselectedClassId = preselectedClassId,
                                            activeQr = activeQr,
                                            records = teacherRecords,
                                            isBusy = isBusy,
                                            onGenerateQr = { cls, mins ->
                                                viewModel.startQrSession(cls, mins)
                                            },
                                            onEndActiveSession = { viewModel.endActiveSession() },
                                            onCopiedNotice = { msg ->
                                                showErrorDialog = msg
                                            },
                                            onGoToClasses = { teacherTab = TeacherTab.CLASSES }
                                        )

                                        TeacherTab.REPORTS -> AttendanceReportScreen(
                                            classes = classes,
                                            sessions = sessions,
                                            records = teacherRecords
                                        )
                                    }
                                } else {
                                    when (studentTab) {
                                        StudentTab.HOME -> StudentDashboardScreen(
                                            profile = profile,
                                            records = studentRecords,
                                            onScanQr = { studentTab = StudentTab.SCAN },
                                            onOpenHistory = { studentTab = StudentTab.HISTORY }
                                        )

                                        StudentTab.SCAN -> QRScannerScreen(
                                            isBusy = isBusy,
                                            onQrDecoded = { raw ->
                                                viewModel.processScannedQr(raw, profile) {}
                                            }
                                        )

                                        StudentTab.HISTORY -> AttendanceHistoryScreen(
                                            records = studentRecords
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showErrorDialog != null) {
                AlertDialog(
                    onDismissRequest = { showErrorDialog = null },
                    title = { Text("QR Code Ready") },
                    text = { Text(showErrorDialog!!) },
                    confirmButton = {
                        TextButton(onClick = { showErrorDialog = null }) {
                            Text("OK")
                        }
                    }
                )
            }
        }
    }
}
