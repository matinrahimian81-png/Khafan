package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.material3.CircularProgressIndicator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.RealtimeNotificationService
import com.example.ui.components.toPersianDigits
import com.example.ui.screens.BaseSettingsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.NoticesScreen
import com.example.ui.screens.ProgramsScreen
import com.example.ui.screens.UserPanelScreen

@Composable
fun BasijApp(
    viewModel: BasijViewModel,
    state: BasijUiState
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val cloudStatus by viewModel.cloudStatus.collectAsStateWithLifecycle()
    val initialSyncFinished by viewModel.initialSyncFinished.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val instantNotificationsEnabled by viewModel.instantNotificationsEnabled.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setAppForeground(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.setAppForeground(true)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setAppForeground(false)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            RealtimeNotificationService.startIfAllowed(context)
        }
    }

    LaunchedEffect(session, notificationsEnabled) {
        if (session != UserSession.Entry && notificationsEnabled && !askedNotificationPermission) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    askedNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val currentSession = session) {
        UserSession.Entry -> {
            LoginScreen(
                profile = state.profile,
                cloudStatus = cloudStatus,
                errorMessage = authError,
                onClearError = viewModel::clearAuthError,
                onLoginAdmin = viewModel::loginAsAdmin,
                onLoginMember = viewModel::loginAsMemberByAddress,
                onToggleDarkMode = { viewModel.toggleDarkMode(state.profile) },
                onSyncCloud = { viewModel.syncWithCloud(silent = false) }
            )
        }

        is UserSession.Member -> {
            val activeMember = viewModel.resolveMember(currentSession, state.members)
            if (activeMember == null) {
                if (state.isLoading || !initialSyncFinished) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LaunchedEffect(currentSession) {
                        viewModel.logout()
                    }
                }
            } else {
                val permissions = remember(activeMember.rank) {
                    viewModel.resolvePermissions(currentSession, state.members)
                }
                BackHandler(enabled = currentSession.enteredFromAdmin) {
                    viewModel.returnToAdminFromPreview()
                }
                UserPanelScreen(
                    state = state,
                    member = activeMember,
                    permissions = permissions,
                    enteredFromAdmin = currentSession.enteredFromAdmin,
                    notificationsEnabled = notificationsEnabled,
                    instantNotificationsEnabled = instantNotificationsEnabled,
                    snackbarHostState = snackbarHostState,
                    onToggleNotifications = viewModel::setNotificationsEnabled,
                    onToggleInstantNotifications = viewModel::setInstantNotificationsEnabled,
                    onMarkNoticeRead = viewModel::markNoticeRead,
                    onToggleProgramCheckIn = viewModel::toggleProgramCheckIn,
                    onToggleDarkMode = { viewModel.toggleDarkMode(state.profile) },
                    onBackToAdmin = viewModel::returnToAdminFromPreview,
                    onLogout = viewModel::logout,
                    onSaveMember = viewModel::saveMember,
                    onCycleMemberAttendance = viewModel::cycleMemberAttendance,
                    onDeleteMember = viewModel::deleteMember,
                    onRegenerateMemberAddress = viewModel::regenerateMemberAddress,
                    onSaveProgram = viewModel::saveProgram,
                    onUploadProgramImage = { uri, onResult ->
                        viewModel.uploadProgramCoverImage(context, uri, onResult)
                    },
                    onCleanupUnusedImage = viewModel::cleanupUnusedProgramImage,
                    onDeleteProgram = viewModel::deleteProgram,
                    onSaveShift = viewModel::saveShift,
                    onCycleShiftStatus = viewModel::cycleShiftStatus,
                    onDeleteShift = viewModel::deleteShift,
                    onSaveNotice = viewModel::saveNotice,
                    onToggleNoticePin = viewModel::toggleNoticePinned,
                    onDeleteNotice = viewModel::deleteNotice
                )
            }
        }

        UserSession.Admin -> {
            AdminPanelContent(
                viewModel = viewModel,
                state = state,
                cloudStatus = cloudStatus,
                notificationsEnabled = notificationsEnabled,
                instantNotificationsEnabled = instantNotificationsEnabled,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

@Composable
private fun AdminPanelContent(
    viewModel: BasijViewModel,
    state: BasijUiState,
    cloudStatus: CloudStatusUi,
    notificationsEnabled: Boolean,
    instantNotificationsEnabled: Boolean,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val destination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val programsTab by viewModel.programsTabIndex.collectAsStateWithLifecycle()
    val memberSearch by viewModel.memberSearch.collectAsStateWithLifecycle()
    val memberRankFilter by viewModel.memberRankFilter.collectAsStateWithLifecycle()
    val programCategoryFilter by viewModel.programCategoryFilter.collectAsStateWithLifecycle()
    val noticePriorityFilter by viewModel.noticePriorityFilter.collectAsStateWithLifecycle()
    val isUploadingHeroImage by viewModel.isUploadingHeroImage.collectAsStateWithLifecycle()

    val showAddMember by viewModel.showAddMemberSheet.collectAsStateWithLifecycle()
    val showAddProgram by viewModel.showAddProgramSheet.collectAsStateWithLifecycle()
    val showAddShift by viewModel.showAddShiftSheet.collectAsStateWithLifecycle()
    val showAddNotice by viewModel.showAddNoticeSheet.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()

    BackHandler(enabled = destination != AppDestination.HOME) {
        viewModel.navigateTo(AppDestination.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    AppDestination.entries.forEach { dest ->
                        val selected = destination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(dest) },
                            icon = {
                                NavIcon(
                                    destination = dest,
                                    selected = selected,
                                    unreadNotices = state.unreadNoticesCount
                                )
                            },
                            label = { Text(dest.labelFa) },
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = destination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(dest) },
                                    icon = {
                                        NavIcon(
                                            destination = dest,
                                            selected = selected,
                                            unreadNotices = state.unreadNoticesCount
                                        )
                                    },
                                    label = { Text(dest.labelFa) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    when (destination) {
                        AppDestination.MEMBERS -> {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.setShowAddMemberSheet(true) },
                                icon = { Icon(Icons.Default.Add, contentDescription = "افزودن عضو") },
                                text = { Text("عضو جدید") },
                                modifier = Modifier.testTag("fab_add_member")
                            )
                        }
                        AppDestination.PROGRAMS -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    if (programsTab == 0) viewModel.setShowAddProgramSheet(true)
                                    else viewModel.setShowAddShiftSheet(true)
                                },
                                icon = { Icon(Icons.Default.Add, contentDescription = "افزودن") },
                                text = { Text(if (programsTab == 0) "برنامه جدید" else "کشیک جدید") },
                                modifier = Modifier.testTag("fab_add_program_or_shift")
                            )
                        }
                        AppDestination.NOTICES -> {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.setShowAddNoticeSheet(true) },
                                icon = { Icon(Icons.Default.Add, contentDescription = "اطلاعیه جدید") },
                                text = { Text("اطلاعیه جدید") },
                                modifier = Modifier.testTag("fab_add_notice")
                            )
                        }
                        AppDestination.HOME -> Unit
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Crossfade(targetState = destination, label = "main_nav") { dest ->
                        when (dest) {
                            AppDestination.HOME -> HomeScreen(
                                state = state,
                                isUploadingHeroImage = isUploadingHeroImage,
                                onUploadHeroImage = { uri -> viewModel.uploadHeroImage(context, uri) },
                                onOpenSettings = { viewModel.setShowSettingsSheet(true) },
                                onGoMembers = { viewModel.navigateTo(AppDestination.MEMBERS) },
                                onGoPrograms = {
                                    viewModel.setProgramsTabIndex(0)
                                    viewModel.navigateTo(AppDestination.PROGRAMS)
                                },
                                onGoShifts = { viewModel.navigateToShifts() },
                                onGoNotices = { viewModel.navigateTo(AppDestination.NOTICES) },
                                onQuickAddMember = {
                                    viewModel.navigateTo(AppDestination.MEMBERS)
                                    viewModel.setShowAddMemberSheet(true)
                                },
                                onQuickAddProgram = {
                                    viewModel.setProgramsTabIndex(0)
                                    viewModel.navigateTo(AppDestination.PROGRAMS)
                                    viewModel.setShowAddProgramSheet(true)
                                },
                                onQuickAddShift = {
                                    viewModel.navigateToShifts()
                                    viewModel.setShowAddShiftSheet(true)
                                },
                                onQuickAddNotice = {
                                    viewModel.navigateTo(AppDestination.NOTICES)
                                    viewModel.setShowAddNoticeSheet(true)
                                },
                                onToggleCheckIn = { viewModel.toggleProgramCheckIn(it) },
                                onNoticeClick = { viewModel.markNoticeRead(it) },
                                currentMemberId = 0L,
                                canViewParticipants = true
                            )
                            AppDestination.MEMBERS -> MembersScreen(
                                members = state.members,
                                searchQuery = memberSearch,
                                selectedRank = memberRankFilter,
                                showAddSheet = showAddMember,
                                onSearchChange = viewModel::setMemberSearch,
                                onRankSelect = viewModel::setMemberRankFilter,
                                onShowAddSheetChange = viewModel::setShowAddMemberSheet,
                                onSaveMember = viewModel::saveMember,
                                onCycleAttendance = viewModel::cycleMemberAttendance,
                                onDeleteMember = viewModel::deleteMember,
                                onRegenerateAddress = viewModel::regenerateMemberAddress,
                                onOpenMemberPanel = viewModel::openMemberPanelFromAdmin
                            )
                            AppDestination.PROGRAMS -> ProgramsScreen(
                                programs = state.programs,
                                shifts = state.shifts,
                                selectedTabIndex = programsTab,
                                selectedCategory = programCategoryFilter,
                                showAddProgramSheet = showAddProgram,
                                showAddShiftSheet = showAddShift,
                                onTabChange = viewModel::setProgramsTabIndex,
                                onCategorySelect = viewModel::setProgramCategoryFilter,
                                onShowAddProgramSheetChange = viewModel::setShowAddProgramSheet,
                                onShowAddShiftSheetChange = viewModel::setShowAddShiftSheet,
                                onSaveProgram = viewModel::saveProgram,
                                onUploadProgramImage = { uri, onResult ->
                                    viewModel.uploadProgramCoverImage(context, uri, onResult)
                                },
                                onCleanupUnusedImage = viewModel::cleanupUnusedProgramImage,
                                onToggleCheckIn = viewModel::toggleProgramCheckIn,
                                onDeleteProgram = viewModel::deleteProgram,
                                onSaveShift = viewModel::saveShift,
                                onCycleShiftStatus = viewModel::cycleShiftStatus,
                                onDeleteShift = viewModel::deleteShift,
                                registrations = state.registrations,
                                currentMemberId = 0L,
                                canManagePrograms = true,
                                canManageShifts = true,
                                canViewParticipants = true
                            )
                            AppDestination.NOTICES -> NoticesScreen(
                                notices = state.notices,
                                selectedPriority = noticePriorityFilter,
                                showAddSheet = showAddNotice,
                                onPrioritySelect = viewModel::setNoticePriorityFilter,
                                onShowAddSheetChange = viewModel::setShowAddNoticeSheet,
                                onOpenSettings = { viewModel.setShowSettingsSheet(true) },
                                onSaveNotice = viewModel::saveNotice,
                                onTogglePin = viewModel::toggleNoticePinned,
                                onMarkRead = viewModel::markNoticeRead,
                                onDeleteNotice = viewModel::deleteNotice
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        BaseSettingsSheet(
            profile = state.profile,
            cloudStatus = cloudStatus,
            isUploadingHeroImage = isUploadingHeroImage,
            onUploadHeroImage = { uri -> viewModel.uploadHeroImage(context, uri) },
            onRemoveHeroImage = viewModel::removeHeroImage,
            onSyncCloud = { viewModel.syncWithCloud(silent = false) },
            onDismiss = { viewModel.setShowSettingsSheet(false) },
            onSaveProfile = viewModel::saveProfile,
            onToggleDarkMode = { viewModel.toggleDarkMode(state.profile) },
            onResetSampleData = viewModel::resetSampleData,
            onChangePassword = viewModel::changeAdminPassword,
            onLogout = viewModel::logout,
            notificationsEnabled = notificationsEnabled,
            onToggleNotifications = viewModel::setNotificationsEnabled,
            instantNotificationsEnabled = instantNotificationsEnabled,
            onToggleInstantNotifications = viewModel::setInstantNotificationsEnabled
        )
    }
}

@Composable
private fun NavIcon(
    destination: AppDestination,
    selected: Boolean,
    unreadNotices: Int
) {
    val icon = when (destination) {
        AppDestination.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        AppDestination.MEMBERS -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
        AppDestination.PROGRAMS -> if (selected) Icons.Filled.EventAvailable else Icons.Outlined.EventAvailable
        AppDestination.NOTICES -> if (selected) Icons.Filled.Campaign else Icons.Outlined.Campaign
    }

    if (destination == AppDestination.NOTICES && unreadNotices > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(unreadNotices.toPersianDigits())
                }
            }
        ) {
            Icon(icon, contentDescription = destination.labelFa)
        }
    } else {
        Icon(icon, contentDescription = destination.labelFa)
    }
}
