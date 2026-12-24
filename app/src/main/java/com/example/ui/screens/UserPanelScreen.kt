package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatus
import com.example.data.MemberEntity
import com.example.data.MemberRank
import com.example.data.NoticeEntity
import com.example.data.NoticePriority
import com.example.data.ProgramCategory
import com.example.data.ProgramEntity
import com.example.data.RolePermissions
import com.example.data.ShiftEntity
import com.example.data.ShiftStatus
import com.example.data.StorageUploadResult
import com.example.data.attendanceStatusOf
import com.example.data.memberRankOf
import com.example.data.shiftPeriodOf
import com.example.data.shiftStatusOf
import com.example.ui.BasijUiState
import com.example.ui.components.GeometricStarPattern
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.initialsOf
import com.example.ui.components.toPersianDigits
import com.example.ui.theme.GoldAccentBorder
import com.example.ui.theme.HeroOverlayDark
import com.example.ui.theme.HeroOverlayMid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.VazirmatnFontFamily

@Composable
fun UserPanelScreen(
    state: BasijUiState,
    member: MemberEntity,
    permissions: RolePermissions,
    enteredFromAdmin: Boolean,
    notificationsEnabled: Boolean,
    instantNotificationsEnabled: Boolean = true,
    snackbarHostState: SnackbarHostState,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleInstantNotifications: (Boolean) -> Unit = {},
    onMarkNoticeRead: (NoticeEntity) -> Unit,
    onToggleProgramCheckIn: (ProgramEntity) -> Unit,
    onToggleDarkMode: () -> Unit,
    onBackToAdmin: () -> Unit,
    onLogout: () -> Unit,
    onSaveMember: (MemberEntity) -> Unit,
    onCycleMemberAttendance: (MemberEntity) -> Unit,
    onDeleteMember: (MemberEntity) -> Unit,
    onRegenerateMemberAddress: (MemberEntity) -> Unit,
    onSaveProgram: (ProgramEntity) -> Unit,
    onUploadProgramImage: (Uri, (StorageUploadResult) -> Unit) -> Unit,
    onCleanupUnusedImage: (String) -> Unit,
    onDeleteProgram: (ProgramEntity) -> Unit,
    onSaveShift: (ShiftEntity) -> Unit,
    onCycleShiftStatus: (ShiftEntity) -> Unit,
    onDeleteShift: (ShiftEntity) -> Unit,
    onSaveNotice: (NoticeEntity) -> Unit,
    onToggleNoticePin: (NoticeEntity) -> Unit,
    onDeleteNotice: (NoticeEntity) -> Unit
) {
    // Tabs: 0 = Notices, 1 = Programs (& Shifts), 2 = Members (only if canViewMembers), 3 = Profile
    var selectedTab by remember { mutableIntStateOf(0) }
    var programsTab by remember { mutableIntStateOf(0) }
    var memberSearch by remember { mutableStateOf("") }
    var memberRankFilter by remember { mutableStateOf<MemberRank?>(null) }
    var programCategoryFilter by remember { mutableStateOf<ProgramCategory?>(null) }
    var noticePriorityFilter by remember { mutableStateOf<NoticePriority?>(null) }

    var showAddMemberSheet by remember { mutableStateOf(false) }
    var showAddProgramSheet by remember { mutableStateOf(false) }
    var showAddShiftSheet by remember { mutableStateOf(false) }
    var showAddNoticeSheet by remember { mutableStateOf(false) }

    val memberShifts = remember(state.shifts, member) {
        state.shifts.filter { it.memberName.trim() == member.fullName.trim() }
    }

    val panelTitle = if (permissions.hasAnyManagementAccess) {
        "پنل ${permissions.roleLabelFa}"
    } else {
        "پنل کاربری عضو"
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            if (selectedTab == 0) Icons.Filled.Campaign else Icons.Outlined.Campaign,
                            contentDescription = "اطلاعیه‌ها"
                        )
                    },
                    label = { Text("اطلاعیه‌ها") },
                    modifier = Modifier.testTag("user_nav_notices")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(
                            if (selectedTab == 1) Icons.Filled.EventAvailable else Icons.Outlined.EventAvailable,
                            contentDescription = "برنامه‌ها"
                        )
                    },
                    label = { Text("برنامه‌ها") },
                    modifier = Modifier.testTag("user_nav_programs")
                )
                if (permissions.canViewMembers) {
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                if (selectedTab == 2) Icons.Filled.Groups else Icons.Outlined.Groups,
                                contentDescription = "اعضا"
                            )
                        },
                        label = { Text("اعضا") },
                        modifier = Modifier.testTag("user_nav_members")
                    )
                }
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = {
                        Icon(
                            if (selectedTab == 3) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "حساب من"
                        )
                    },
                    label = { Text("حساب من") },
                    modifier = Modifier.testTag("user_nav_profile")
                )
            }
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> if (permissions.canManageNotices) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddNoticeSheet = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = "اطلاعیه جدید") },
                        text = { Text("اطلاعیه جدید") },
                        modifier = Modifier.testTag("user_fab_add_notice")
                    )
                }
                1 -> {
                    val canAdd = if (programsTab == 0) permissions.canManagePrograms else permissions.canManageShifts
                    if (canAdd) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (programsTab == 0) showAddProgramSheet = true
                                else showAddShiftSheet = true
                            },
                            icon = { Icon(Icons.Default.Add, contentDescription = "افزودن") },
                            text = { Text(if (programsTab == 0) "برنامه جدید" else "کشیک جدید") },
                            modifier = Modifier.testTag("user_fab_add_program")
                        )
                    }
                }
                2 -> if (permissions.canManageMembers) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddMemberSheet = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = "عضو جدید") },
                        text = { Text("عضو جدید") },
                        modifier = Modifier.testTag("user_fab_add_member")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                if (enteredFromAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "پیش‌نمایش پنل: ${member.fullName} (${permissions.roleLabelFa})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                onClick = onBackToAdmin,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.testTag("return_to_admin_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "بازگشت به مدیریت",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = panelTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${member.fullName} • ${state.profile.baseName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("user_logout_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "خروج از حساب کاربری",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                when (selectedTab) {
                    0 -> NoticesScreen(
                        notices = state.notices,
                        selectedPriority = noticePriorityFilter,
                        showAddSheet = showAddNoticeSheet,
                        onPrioritySelect = { noticePriorityFilter = it },
                        onShowAddSheetChange = { showAddNoticeSheet = it },
                        onOpenSettings = {},
                        onSaveNotice = onSaveNotice,
                        onTogglePin = onToggleNoticePin,
                        onMarkRead = onMarkNoticeRead,
                        onDeleteNotice = onDeleteNotice,
                        canManageNotices = permissions.canManageNotices,
                        showSettingsButton = false,
                        defaultAuthor = permissions.roleLabelFa
                    )

                    1 -> ProgramsScreen(
                        programs = state.programs,
                        shifts = if (permissions.canManageShifts) state.shifts else memberShifts,
                        selectedTabIndex = programsTab,
                        selectedCategory = programCategoryFilter,
                        showAddProgramSheet = showAddProgramSheet,
                        showAddShiftSheet = showAddShiftSheet,
                        onTabChange = { programsTab = it },
                        onCategorySelect = { programCategoryFilter = it },
                        onShowAddProgramSheetChange = { showAddProgramSheet = it },
                        onShowAddShiftSheetChange = { showAddShiftSheet = it },
                        onSaveProgram = onSaveProgram,
                        onUploadProgramImage = onUploadProgramImage,
                        onCleanupUnusedImage = onCleanupUnusedImage,
                        onToggleCheckIn = onToggleProgramCheckIn,
                        onDeleteProgram = onDeleteProgram,
                        onSaveShift = onSaveShift,
                        onCycleShiftStatus = onCycleShiftStatus,
                        onDeleteShift = onDeleteShift,
                        registrations = state.registrations,
                        currentMemberId = member.id,
                        canManagePrograms = permissions.canManagePrograms,
                        canManageShifts = permissions.canManageShifts,
                        canViewParticipants = permissions.canViewParticipants
                    )

                    2 -> if (permissions.canViewMembers) {
                        MembersScreen(
                            members = state.members,
                            searchQuery = memberSearch,
                            selectedRank = memberRankFilter,
                            showAddSheet = showAddMemberSheet,
                            onSearchChange = { memberSearch = it },
                            onRankSelect = { memberRankFilter = it },
                            onShowAddSheetChange = { showAddMemberSheet = it },
                            onSaveMember = onSaveMember,
                            onCycleAttendance = onCycleMemberAttendance,
                            onDeleteMember = onDeleteMember,
                            onRegenerateAddress = onRegenerateMemberAddress,
                            onOpenMemberPanel = {},
                            canManageMembers = permissions.canManageMembers,
                            canDeleteMembers = permissions.canDeleteMembers,
                            showAccessAddresses = permissions.canManageMembers
                        )
                    }

                    3 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            MemberIdentityCard(member = member, baseName = state.profile.baseName)
                        }
                        item {
                            PermissionsSummaryCard(permissions = permissions)
                        }
                        item {
                            SectionHeader(title = "کشیک‌های ثبت‌شده شما (${memberShifts.size.toPersianDigits()})")
                        }
                        if (memberShifts.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "در حال حاضر کشیکی برای شما ثبت نشده است.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(memberShifts, key = { it.id }) { shift ->
                                UserShiftCard(shift = shift)
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Text("حالت تاریک (شب)", style = MaterialTheme.typography.bodyLarge)
                                        }
                                        Switch(
                                            checked = state.profile.darkMode,
                                            onCheckedChange = { onToggleDarkMode() }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Text("اعلان اطلاعیه‌ها و برنامه‌ها", style = MaterialTheme.typography.bodyLarge)
                                        }
                                        Switch(
                                            checked = notificationsEnabled,
                                            onCheckedChange = onToggleNotifications,
                                            modifier = Modifier.testTag("user_notifications_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = if (notificationsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Column {
                                                Text(
                                                    text = "اعلان لحظه‌ای (مثل تلگرام)",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = if (notificationsEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "اتصال زنده در پس‌زمینه حتی وقتی برنامه بسته است",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = instantNotificationsEnabled && notificationsEnabled,
                                            enabled = notificationsEnabled,
                                            onCheckedChange = onToggleInstantNotifications,
                                            modifier = Modifier.testTag("user_instant_notifications_switch")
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
}

@Composable
private fun MemberIdentityCard(member: MemberEntity, baseName: String) {
    val rank = memberRankOf(member.rank)
    val attendance = attendanceStatusOf(member.attendanceStatus)
    val (attText, attBg) = when (attendance) {
        AttendanceStatus.PRESENT -> StatusGreen to StatusGreenBg
        AttendanceStatus.EXCUSED -> StatusAmber to StatusAmberBg
        AttendanceStatus.ABSENT -> StatusRed to StatusRedBg
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, GoldAccentBorder.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(HeroOverlayDark, HeroOverlayMid)))
        ) {
            GeometricStarPattern(
                modifier = Modifier.matchParentSize(),
                color = Color.White.copy(alpha = 0.14f)
            )
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initialsOf(member.fullName),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${rank.labelFa} • ${member.responsibility}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFE5B5)
                        )
                        Text(
                            text = baseName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = Color(0xFFFFE5B5), modifier = Modifier.size(16.dp))
                        Text(
                            text = "کد عضویت: ${member.membershipCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    StatusPill(label = attendance.labelFa, textColor = attText, backgroundColor = attBg)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFFFFE5B5), modifier = Modifier.size(16.dp))
                        Text(
                            text = member.accessAddress,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VazirmatnFontFamily),
                            color = Color.White,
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
private fun PermissionsSummaryCard(permissions: RolePermissions) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "دسترسی‌های سمت «${permissions.roleLabelFa}»",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            permissions.summaryItemsFa.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = StatusGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UserShiftCard(shift: ShiftEntity) {
    val period = shiftPeriodOf(shift.period)
    val status = shiftStatusOf(shift.status)
    val (stText, stBg) = when (status) {
        ShiftStatus.SCHEDULED -> StatusAmber to StatusAmberBg
        ShiftStatus.COMPLETED -> StatusGreen to StatusGreenBg
        ShiftStatus.ABSENT -> StatusRed to StatusRedBg
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column {
                    Text(shift.postName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${period.labelFa} • ${shift.dateFa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatusPill(label = status.labelFa, textColor = stText, backgroundColor = stBg)
        }
    }
}
