package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NoticeEntity
import com.example.data.NoticePriority
import com.example.data.ProgramEntity
import com.example.data.noticePriorityOf
import com.example.data.programCategoryOf
import com.example.ui.BasijUiState
import com.example.ui.components.GeometricStarPattern
import com.example.ui.components.JalaliDateHelper
import com.example.ui.components.ManagedImage
import com.example.ui.components.ProgramCapacityBanner
import com.example.ui.components.ProgramCheckInDialog
import com.example.ui.components.ProgramParticipantsSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.ui.components.StatusPill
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
fun HomeScreen(
    state: BasijUiState,
    isUploadingHeroImage: Boolean,
    onUploadHeroImage: (Uri) -> Unit,
    onOpenSettings: () -> Unit,
    onGoMembers: () -> Unit,
    onGoPrograms: () -> Unit,
    onGoShifts: () -> Unit,
    onGoNotices: () -> Unit,
    onQuickAddMember: () -> Unit,
    onQuickAddProgram: () -> Unit,
    onQuickAddShift: () -> Unit,
    onQuickAddNotice: () -> Unit,
    onToggleCheckIn: (ProgramEntity) -> Unit,
    onNoticeClick: (NoticeEntity) -> Unit,
    currentMemberId: Long = 0L,
    canViewParticipants: Boolean = true,
    modifier: Modifier = Modifier
) {
    val todayFa = remember { JalaliDateHelper.todayFullFa() }
    val featuredProgram = state.programs.firstOrNull()
    val recentNotices = state.notices.take(3)
    var checkInDialogProgram by remember { mutableStateOf<ProgramEntity?>(null) }
    var participantsProgram by remember { mutableStateOf<ProgramEntity?>(null) }

    val heroPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUploadHeroImage(uri)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero Banner Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .testTag("home_hero_card"),
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, GoldAccentBorder.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ManagedImage(
                            imageUrl = state.profile.heroImageUrl,
                            fallbackRes = R.drawable.img_base_hero_1797978347586,
                            contentDescription = "نمای حیاط پایگاه فرهنگی",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            HeroOverlayMid,
                                            HeroOverlayDark
                                        )
                                    )
                                )
                        )
                        GeometricStarPattern(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.White.copy(alpha = 0.14f)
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
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CalendarToday,
                                            contentDescription = "تاریخ امروز",
                                            tint = Color(0xFFFFE5B5),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = todayFa,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(
                                        onClick = {
                                            heroPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !isUploadingHeroImage,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .testTag("edit_hero_photo_button")
                                    ) {
                                        if (isUploadingHeroImage) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.PhotoCamera,
                                                contentDescription = "تغییر تصویر بنر",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onOpenSettings,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .testTag("open_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "تنظیمات پایگاه",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = Color(0xFFFFE5B5),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = state.profile.baseName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = state.profile.district,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "فرمانده پایگاه: ${state.profile.commanderName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFFE5B5)
                                )
                            }
                        }
                    }
                }
            }

            // KPI Stats Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "اعضای حاضر",
                            value = "${state.activeMembersCount.toPersianDigits()}/${state.members.size.toPersianDigits()}",
                            icon = Icons.Default.Groups,
                            tint = StatusGreen,
                            containerColor = StatusGreenBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_members"),
                            onClick = onGoMembers
                        )
                        StatTile(
                            title = "برنامه‌های فعال",
                            value = state.programs.size.toPersianDigits(),
                            icon = Icons.Default.EventAvailable,
                            tint = StatusBlue,
                            containerColor = StatusBlueBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_programs"),
                            onClick = onGoPrograms
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "کشیک‌های در انتظار",
                            value = state.pendingShiftsCount.toPersianDigits(),
                            icon = Icons.Default.Schedule,
                            tint = StatusAmber,
                            containerColor = StatusAmberBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_shifts"),
                            onClick = onGoShifts
                        )
                        StatTile(
                            title = "اطلاعیه خوانده‌نشده",
                            value = state.unreadNoticesCount.toPersianDigits(),
                            icon = Icons.Default.NotificationsActive,
                            tint = StatusRed,
                            containerColor = StatusRedBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_notices"),
                            onClick = onGoNotices
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "دسترسی سریع")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            QuickActionTile(
                                label = "ثبت عضو",
                                icon = Icons.Default.PersonAdd,
                                onClick = onQuickAddMember,
                                tag = "quick_add_member"
                            )
                        }
                        item {
                            QuickActionTile(
                                label = "برنامه جدید",
                                icon = Icons.Default.AddCircleOutline,
                                onClick = onQuickAddProgram,
                                tag = "quick_add_program"
                            )
                        }
                        item {
                            QuickActionTile(
                                label = "ثبت کشیک",
                                icon = Icons.Default.Schedule,
                                onClick = onQuickAddShift,
                                tag = "quick_add_shift"
                            )
                        }
                        item {
                            QuickActionTile(
                                label = "انتشار اطلاعیه",
                                icon = Icons.Default.Campaign,
                                onClick = onQuickAddNotice,
                                tag = "quick_add_notice"
                            )
                        }
                    }
                }
            }

            // Featured Upcoming Program
            if (featuredProgram != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "برنامه پیش‌روی پایگاه",
                            actionLabel = "همه برنامه‌ها",
                            onAction = onGoPrograms
                        )
                        val isCheckedIn = state.isUserRegistered(featuredProgram.id, currentMemberId)
                        val participantCount = state.participantsForProgram(featuredProgram.id).size
                        FeaturedProgramCard(
                            program = featuredProgram.copy(userCheckedIn = isCheckedIn),
                            participantCount = participantCount,
                            canViewParticipants = canViewParticipants,
                            onViewParticipants = { participantsProgram = featuredProgram },
                            onToggleCheckIn = { checkInDialogProgram = featuredProgram.copy(userCheckedIn = isCheckedIn) },
                            onClick = onGoPrograms
                        )
                    }
                }
            }

            // Recent Notices
            if (recentNotices.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "آخرین اطلاعیه‌ها",
                        actionLabel = "مشاهده همه",
                        onAction = onGoNotices
                    )
                }
                items(recentNotices, key = { it.id }) { notice ->
                    HomeNoticePreviewCard(
                        notice = notice,
                        onClick = {
                            onNoticeClick(notice)
                            onGoNotices()
                        }
                    )
                }
            }
        }
    }

    checkInDialogProgram?.let { target ->
        ProgramCheckInDialog(
            program = target,
            onConfirm = {
                onToggleCheckIn(target)
                checkInDialogProgram = null
            },
            onDismiss = { checkInDialogProgram = null }
        )
    }

    participantsProgram?.let { target ->
        ProgramParticipantsSheet(
            program = target,
            participants = state.participantsForProgram(target.id),
            onDismiss = { participantsProgram = null }
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(106.dp)
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeaturedProgramCard(
    program: ProgramEntity,
    participantCount: Int,
    canViewParticipants: Boolean,
    onViewParticipants: () -> Unit,
    onToggleCheckIn: () -> Unit,
    onClick: () -> Unit
) {
    val coverRes = programCoverRes(program.coverKey)
    val category = programCategoryOf(program.category)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("featured_program_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                ManagedImage(
                    imageUrl = program.coverImageUrl,
                    fallbackRes = coverRes,
                    contentDescription = program.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                StatusPill(
                    label = category.labelFa,
                    textColor = Color(0xFF042A1B),
                    backgroundColor = Color(0xFFFFE5B5),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                )
                Text(
                    text = "${program.registeredCount.toPersianDigits()} / ${program.capacity.toPersianDigits()} نفر",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${program.dateFa} • ${program.timeFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = program.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ProgramCapacityBanner(
                    registeredCount = program.registeredCount,
                    capacity = program.capacity
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onToggleCheckIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (program.userCheckedIn) StatusGreen else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("featured_checkin_button")
                    ) {
                        Icon(
                            imageVector = if (program.userCheckedIn) Icons.Default.CheckCircle else Icons.Default.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (program.userCheckedIn) "حضور ثبت شده"
                            else if (program.registeredCount >= program.capacity) "تکمیل ظرفیت"
                            else "ثبت حضور"
                        )
                    }
                    if (canViewParticipants) {
                        Surface(
                            onClick = onViewParticipants,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("featured_participants_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = "مشاهده شرکت‌کنندگان",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = participantCount.toPersianDigits(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onClick,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "جزئیات برنامه",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeNoticePreviewCard(
    notice: NoticeEntity,
    onClick: () -> Unit
) {
    val priority = noticePriorityOf(notice.priority)
    val (pText, pBg) = when (priority) {
        NoticePriority.URGENT -> StatusRed to StatusRedBg
        NoticePriority.IMPORTANT -> StatusAmber to StatusAmberBg
        NoticePriority.NORMAL -> StatusGreen to StatusGreenBg
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (!notice.read) 1.5.dp else 1.dp,
            color = if (!notice.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (notice.pinned) Icons.Default.PushPin else Icons.Default.Campaign,
                    contentDescription = priority.labelFa,
                    tint = pText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (!notice.read) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!notice.read) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Text(
                    text = notice.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(label = priority.labelFa, textColor = pText, backgroundColor = pBg)
                    Text(
                        text = "${notice.author} • ${notice.dateFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun programCoverRes(coverKey: String): Int = when (coverKey) {
    "cultural" -> R.drawable.img_cultural_event_1797978349700
    "volunteer" -> R.drawable.img_volunteer_service_1797978349315
    else -> R.drawable.img_base_hero_1797978347586
}
