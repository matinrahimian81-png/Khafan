package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.VazirmatnFontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatus
import com.example.data.MemberEntity
import com.example.data.NoticeEntity
import com.example.data.NoticePriority
import com.example.data.ProgramEntity
import com.example.data.ShiftEntity
import com.example.data.ShiftStatus
import com.example.data.attendanceStatusOf
import com.example.data.memberRankOf
import com.example.data.noticePriorityOf
import com.example.data.programCategoryOf
import com.example.data.shiftPeriodOf
import com.example.data.shiftStatusOf
import com.example.ui.BasijUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GeometricStarPattern
import com.example.ui.components.ManagedImage
import com.example.ui.components.ProgramCapacityBanner
import com.example.ui.components.ProgramCheckInDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.initialsOf
import com.example.ui.components.shareText
import com.example.ui.components.toPersianDigits
import com.example.ui.theme.GoldAccentBorder
import com.example.ui.theme.HeroOverlayDark
import com.example.ui.theme.HeroOverlayMid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg

@Composable
fun UserPanelScreen(
    state: BasijUiState,
    member: MemberEntity,
    enteredFromAdmin: Boolean,
    snackbarHostState: SnackbarHostState,
    onMarkNoticeRead: (NoticeEntity) -> Unit,
    onToggleProgramCheckIn: (ProgramEntity) -> Unit,
    onToggleDarkMode: () -> Unit,
    onBackToAdmin: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Notices, 1 = Programs, 2 = Profile & Shifts
    var checkInDialogProgram by remember { mutableStateOf<ProgramEntity?>(null) }
    val memberShifts = remember(state.shifts, member) {
        state.shifts.filter { it.memberName.trim() == member.fullName.trim() }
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
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(
                            if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "حساب من"
                        )
                    },
                    label = { Text("حساب من") },
                    modifier = Modifier.testTag("user_nav_profile")
                )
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
                // Admin Preview Banner if Admin entered using the member's link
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
                                text = "حالت پیش‌نمایش پنل کاربری (${member.fullName})",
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

                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "پنل کاربری عضو",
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
                    0 -> {
                        if (state.notices.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.Campaign,
                                title = "اطلاعیه‌ای منتشر نشده است",
                                subtitle = "هر اطلاعیه‌ای که مدیر پایگاه ثبت کند اینجا نمایش داده می‌شود."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.notices, key = { it.id }) { notice ->
                                    UserNoticeCard(
                                        notice = notice,
                                        onRead = { onMarkNoticeRead(notice) },
                                        onShare = {
                                            shareText(
                                                context,
                                                notice.title,
                                                "${notice.title}\n\n${notice.body}\n— ${notice.author} (${notice.dateFa})"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.programs.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.EventAvailable,
                                title = "برنامه‌ای تعریف نشده",
                                subtitle = "برنامه‌های جدید پایگاه در این بخش نمایش داده خواهند شد."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.programs, key = { it.id }) { program ->
                                    UserProgramCard(
                                        program = program,
                                        onToggleCheckIn = { checkInDialogProgram = program }
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                MemberIdentityCard(member = member, baseName = state.profile.baseName)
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
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    checkInDialogProgram?.let { target ->
        ProgramCheckInDialog(
            program = target,
            onConfirm = {
                onToggleProgramCheckIn(target)
                checkInDialogProgram = null
            },
            onDismiss = { checkInDialogProgram = null }
        )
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
private fun UserNoticeCard(
    notice: NoticeEntity,
    onRead: () -> Unit,
    onShare: () -> Unit
) {
    val priority = noticePriorityOf(notice.priority)
    val (pText, pBg) = when (priority) {
        NoticePriority.URGENT -> StatusRed to StatusRedBg
        NoticePriority.IMPORTANT -> StatusAmber to StatusAmberBg
        NoticePriority.NORMAL -> StatusGreen to StatusGreenBg
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRead),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (!notice.read) 1.5.dp else 1.dp,
            if (!notice.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = priority.labelFa, textColor = pText, backgroundColor = pBg)
                    if (notice.pinned) {
                        StatusPill(
                            label = "مهم",
                            textColor = MaterialTheme.colorScheme.secondary,
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            icon = Icons.Default.PushPin
                        )
                    }
                }
                Text(notice.dateFa, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = notice.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (!notice.read) FontWeight.Bold else FontWeight.SemiBold
            )
            Text(
                text = notice.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("از طرف: ${notice.author}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun UserProgramCard(
    program: ProgramEntity,
    onToggleCheckIn: () -> Unit
) {
    val category = programCategoryOf(program.category)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                ManagedImage(
                    imageUrl = program.coverImageUrl,
                    fallbackRes = programCoverRes(program.coverKey),
                    contentDescription = program.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                StatusPill(
                    label = category.labelFa,
                    textColor = Color(0xFF042A1B),
                    backgroundColor = Color(0xFFFFE5B5),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
            }
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(program.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(program.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${program.dateFa} • ${program.timeFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(program.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ProgramCapacityBanner(
                    registeredCount = program.registeredCount,
                    capacity = program.capacity
                )
                Button(
                    onClick = onToggleCheckIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (program.userCheckedIn) StatusGreen else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (program.userCheckedIn) Icons.Default.CheckCircle else Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (program.userCheckedIn) "حضور شما ثبت شده"
                        else if (program.registeredCount >= program.capacity) "تکمیل ظرفیت"
                        else "ثبت حضور من"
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
