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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProgramCategory
import com.example.data.ProgramEntity
import com.example.data.ProgramRegistrationEntity
import com.example.data.ShiftEntity
import com.example.data.ShiftPeriod
import com.example.data.ShiftStatus
import com.example.data.StorageUploadResult
import com.example.data.programCategoryOf
import com.example.data.shiftPeriodOf
import com.example.data.shiftStatusOf
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.JalaliDateHelper
import com.example.ui.components.ManagedImage
import com.example.ui.components.ProgramCapacityBanner
import com.example.ui.components.ProgramCheckInDialog
import com.example.ui.components.ProgramParticipantsSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.dialPhone
import com.example.ui.components.toPersianDigits
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramsScreen(
    programs: List<ProgramEntity>,
    shifts: List<ShiftEntity>,
    selectedTabIndex: Int,
    selectedCategory: ProgramCategory?,
    showAddProgramSheet: Boolean,
    showAddShiftSheet: Boolean,
    onTabChange: (Int) -> Unit,
    onCategorySelect: (ProgramCategory?) -> Unit,
    onShowAddProgramSheetChange: (Boolean) -> Unit,
    onShowAddShiftSheetChange: (Boolean) -> Unit,
    onSaveProgram: (ProgramEntity) -> Unit,
    onUploadProgramImage: (Uri, (StorageUploadResult) -> Unit) -> Unit,
    onCleanupUnusedImage: (String) -> Unit,
    onToggleCheckIn: (ProgramEntity) -> Unit,
    onDeleteProgram: (ProgramEntity) -> Unit,
    onSaveShift: (ShiftEntity) -> Unit,
    onCycleShiftStatus: (ShiftEntity) -> Unit,
    onDeleteShift: (ShiftEntity) -> Unit,
    registrations: List<ProgramRegistrationEntity> = emptyList(),
    currentMemberId: Long = 0L,
    canManagePrograms: Boolean = true,
    canManageShifts: Boolean = true,
    canViewParticipants: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingProgram by remember { mutableStateOf<ProgramEntity?>(null) }
    var deletingProgram by remember { mutableStateOf<ProgramEntity?>(null) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var deletingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var checkInDialogProgram by remember { mutableStateOf<ProgramEntity?>(null) }
    var participantsProgram by remember { mutableStateOf<ProgramEntity?>(null) }

    val filteredPrograms = remember(programs, selectedCategory) {
        if (selectedCategory == null) programs
        else programs.filter { it.category == selectedCategory.name }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (selectedTabIndex == 0) "برنامه‌ها و رویدادها" else "کشیک‌ها و نگهبانی",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTabIndex == 0,
                        onClick = { onTabChange(0) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_programs")
                    ) {
                        Text("برنامه‌ها (${programs.size.toPersianDigits()})")
                    }
                    SegmentedButton(
                        selected = selectedTabIndex == 1,
                        onClick = { onTabChange(1) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_shifts")
                    ) {
                        Text("کشیک‌ها (${shifts.size.toPersianDigits()})")
                    }
                }
            }

            if (selectedTabIndex == 0) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("همه") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    items(ProgramCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { onCategorySelect(if (selectedCategory == cat) null else cat) },
                            label = { Text(cat.labelFa) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredPrograms.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.EventAvailable,
                        title = "برنامه‌ای در این دسته ثبت نشده",
                        subtitle = if (canManagePrograms) "برنامه فرهنگی، جهادی یا آموزشی جدیدی ایجاد کنید." else "برنامه‌ای در این دسته تعریف نشده است.",
                        actionLabel = if (canManagePrograms) "ثبت برنامه جدید" else null,
                        onAction = if (canManagePrograms) ({ onShowAddProgramSheetChange(true) }) else null
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredPrograms, key = { it.id }) { program ->
                            val isCheckedIn = registrations.any { it.programId == program.id && it.memberId == currentMemberId }
                            val participantCount = registrations.count { it.programId == program.id }
                            ProgramCard(
                                program = program.copy(userCheckedIn = isCheckedIn),
                                participantCount = participantCount,
                                canManagePrograms = canManagePrograms,
                                canViewParticipants = canViewParticipants,
                                onViewParticipants = { participantsProgram = program },
                                onToggleCheckIn = { checkInDialogProgram = program.copy(userCheckedIn = isCheckedIn) },
                                onEdit = { editingProgram = program },
                                onDelete = { deletingProgram = program }
                            )
                        }
                    }
                }
            } else {
                if (shifts.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.Schedule,
                        title = "کشیکی ثبت نشده است",
                        subtitle = if (canManageShifts) "شیفت‌های نگهبانی و گشت محله را برنامه‌ریزی کنید." else "کشیکی ثبت نشده است.",
                        actionLabel = if (canManageShifts) "ثبت کشیک جدید" else null,
                        onAction = if (canManageShifts) ({ onShowAddShiftSheetChange(true) }) else null
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(shifts, key = { it.id }) { shift ->
                            ShiftCard(
                                shift = shift,
                                canManageShifts = canManageShifts,
                                onToggleStatus = { onCycleShiftStatus(shift) },
                                onCall = { dialPhone(context, shift.memberPhone) },
                                onEdit = { editingShift = shift },
                                onDelete = { deletingShift = shift }
                            )
                        }
                    }
                }
            }
        }
    }

    if (canManagePrograms && (showAddProgramSheet || editingProgram != null)) {
        ProgramFormSheet(
            initial = editingProgram,
            onUploadImage = onUploadProgramImage,
            onCleanupUnusedImage = onCleanupUnusedImage,
            onDismiss = {
                onShowAddProgramSheetChange(false)
                editingProgram = null
            },
            onSave = { saved ->
                onSaveProgram(saved)
                onShowAddProgramSheetChange(false)
                editingProgram = null
            }
        )
    }

    if (canManageShifts && (showAddShiftSheet || editingShift != null)) {
        ShiftFormSheet(
            initial = editingShift,
            onDismiss = {
                onShowAddShiftSheetChange(false)
                editingShift = null
            },
            onSave = { saved ->
                onSaveShift(saved)
                onShowAddShiftSheetChange(false)
                editingShift = null
            }
        )
    }

    deletingProgram?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف برنامه",
            message = "آیا از حذف برنامه «${target.title}» مطمئن هستید؟",
            onConfirm = {
                onDeleteProgram(target)
                deletingProgram = null
            },
            onDismiss = { deletingProgram = null }
        )
    }

    deletingShift?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف کشیک",
            message = "آیا از حذف کشیک «${target.memberName}» مطمئن هستید؟",
            onConfirm = {
                onDeleteShift(target)
                deletingShift = null
            },
            onDismiss = { deletingShift = null }
        )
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
            participants = registrations.filter { it.programId == target.id },
            onDismiss = { participantsProgram = null }
        )
    }
}

@Composable
private fun ProgramCard(
    program: ProgramEntity,
    participantCount: Int,
    canManagePrograms: Boolean,
    canViewParticipants: Boolean,
    onViewParticipants: () -> Unit,
    onToggleCheckIn: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = programCategoryOf(program.category)
    val coverRes = programCoverRes(program.coverKey)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canManagePrograms) Modifier.clickable(onClick = onEdit) else Modifier)
            .testTag("program_card_${program.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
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
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                StatusPill(
                    label = category.labelFa,
                    textColor = Color(0xFF042A1B),
                    backgroundColor = Color(0xFFFFE5B5),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = program.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${program.dateFa} • ${program.timeFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text("${program.location} • مسئول: ${program.organizer}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                ProgramCapacityBanner(
                    registeredCount = program.registeredCount,
                    capacity = program.capacity
                )

                if (canViewParticipants) {
                    OutlinedButton(
                        onClick = onViewParticipants,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("program_participants_button_${program.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "مشاهده شرکت‌کنندگان",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاهده شرکت‌کنندگان (${participantCount.toPersianDigits()} نفر)")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onToggleCheckIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (program.userCheckedIn) StatusGreen else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .then(if (canManagePrograms) Modifier else Modifier.fillMaxWidth())
                            .testTag("program_checkin_${program.id}")
                    ) {
                        Icon(
                            if (program.userCheckedIn) Icons.Default.CheckCircle else Icons.Default.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (program.userCheckedIn) "حاضر هستید"
                            else if (program.registeredCount >= program.capacity) "تکمیل ظرفیت"
                            else "ثبت حضور"
                        )
                    }
                    if (canManagePrograms) {
                        Row {
                            IconButton(onClick = onEdit) {
                                Icon(Icons.Default.Edit, contentDescription = "ویرایش برنامه", modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف برنامه", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftCard(
    shift: ShiftEntity,
    canManageShifts: Boolean,
    onToggleStatus: () -> Unit,
    onCall: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val period = shiftPeriodOf(shift.period)
    val status = shiftStatusOf(shift.status)
    val (stText, stBg) = when (status) {
        ShiftStatus.SCHEDULED -> StatusAmber to StatusAmberBg
        ShiftStatus.COMPLETED -> StatusGreen to StatusGreenBg
        ShiftStatus.ABSENT -> StatusRed to StatusRedBg
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canManageShifts) Modifier.clickable(onClick = onEdit) else Modifier)
            .testTag("shift_card_${shift.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = period.labelFa,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(shift.postName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(shift.memberName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    onClick = { if (canManageShifts) onToggleStatus() },
                    enabled = canManageShifts,
                    shape = RoundedCornerShape(50),
                    color = stBg,
                    modifier = Modifier.testTag("shift_status_toggle_${shift.id}")
                ) {
                    Text(
                        text = status.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = stText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = period.labelFa, textColor = StatusBlue, backgroundColor = StatusBlueBg)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(shift.dateFa, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    if (shift.memberPhone.isNotBlank()) {
                        IconButton(onClick = onCall) {
                            Icon(Icons.Default.Call, contentDescription = "تماس", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (canManageShifts) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "ویرایش کشیک", modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف کشیک", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            if (shift.notes.isNotBlank()) {
                Text(
                    text = shift.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgramFormSheet(
    initial: ProgramEntity?,
    onUploadImage: (Uri, (StorageUploadResult) -> Unit) -> Unit,
    onCleanupUnusedImage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ProgramEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var dateFa by remember(initial) { mutableStateOf(initial?.dateFa ?: JalaliDateHelper.todayFullFa()) }
    var timeFa by remember(initial) { mutableStateOf(initial?.timeFa ?: "۱۸:۰۰") }
    var location by remember(initial) { mutableStateOf(initial?.location ?: "سالن اجتماعات پایگاه") }
    var organizer by remember(initial) { mutableStateOf(initial?.organizer ?: "") }
    var capacityText by remember(initial) { mutableStateOf((initial?.capacity ?: 40).toString()) }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var selectedCategory by remember(initial) {
        mutableStateOf(programCategoryOf(initial?.category ?: ProgramCategory.CULTURAL.name))
    }
    var coverImageUrl by remember(initial) { mutableStateOf(initial?.coverImageUrl ?: "") }
    var uploadedUrlsInSession by remember(initial) { mutableStateOf<List<String>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val previewCoverKey = when (selectedCategory) {
        ProgramCategory.VOLUNTEER, ProgramCategory.RELIEF -> "volunteer"
        ProgramCategory.CULTURAL, ProgramCategory.EDUCATIONAL -> "cultural"
        else -> "hero"
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isUploading = true
            errorMsg = null
            onUploadImage(uri) { result ->
                isUploading = false
                when (result) {
                    is StorageUploadResult.Success -> {
                        val previousInSession = coverImageUrl
                        if (previousInSession.isNotBlank() && uploadedUrlsInSession.contains(previousInSession)) {
                            onCleanupUnusedImage(previousInSession)
                        }
                        coverImageUrl = result.publicUrl
                        uploadedUrlsInSession = uploadedUrlsInSession + result.publicUrl
                    }
                    is StorageUploadResult.Error -> {
                        errorMsg = result.message
                    }
                }
            }
        }
    }

    val handleDismiss = {
        uploadedUrlsInSession.forEach { onCleanupUnusedImage(it) }
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = handleDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "ثبت برنامه جدید" else "ویرایش برنامه",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Program Cover Image Picker & Preview
            Text("تصویر برنامه (ذخیره در Supabase)", style = MaterialTheme.typography.labelLarge)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                ManagedImage(
                    imageUrl = coverImageUrl,
                    fallbackRes = programCoverRes(previewCoverKey),
                    contentDescription = "پیش‌نمایش تصویر برنامه",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (isUploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                            Text(
                                text = "در حال آپلود تصویر...",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_program_image_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (coverImageUrl.isBlank()) "آپلود تصویر" else "تغییر تصویر")
                }
                if (coverImageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val current = coverImageUrl
                            if (uploadedUrlsInSession.contains(current)) {
                                onCleanupUnusedImage(current)
                            }
                            coverImageUrl = ""
                        },
                        enabled = !isUploading,
                        modifier = Modifier.testTag("remove_program_image_button")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "حذف تصویر",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("عنوان برنامه *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("program_title_input")
            )
            Text("دسته‌بندی", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ProgramCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.labelFa) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = dateFa, onValueChange = { dateFa = it }, label = { Text("تاریخ") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = timeFa, onValueChange = { timeFa = it }, label = { Text("ساعت") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("مکان برگزاری") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = organizer, onValueChange = { organizer = it }, label = { Text("مسئول اجرا") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = capacityText, onValueChange = { capacityText = it.filter { ch -> ch.isDigit() } }, label = { Text("ظرفیت") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("توضیحات برنامه") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = handleDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            errorMsg = "عنوان برنامه الزامی است."
                            return@Button
                        }
                        val oldUrl = initial?.coverImageUrl.orEmpty()
                        if (oldUrl.isNotBlank() && oldUrl != coverImageUrl) {
                            onCleanupUnusedImage(oldUrl)
                        }
                        uploadedUrlsInSession
                            .filter { it != coverImageUrl }
                            .forEach { onCleanupUnusedImage(it) }
                        onSave(
                            ProgramEntity(
                                id = initial?.id ?: 0L,
                                title = title.trim(),
                                category = selectedCategory.name,
                                dateFa = dateFa.trim(),
                                timeFa = timeFa.trim(),
                                location = location.trim().ifEmpty { "پ۵" },
                                organizer = organizer.trim().ifEmpty { "شورای پایگاه" },
                                description = description.trim().ifEmpty { "بدون توضیحات تکمیلی" },
                                registeredCount = initial?.registeredCount ?: 0,
                                capacity = capacityText.toIntOrNull()?.coerceAtLeast(1) ?: 40,
                                userCheckedIn = initial?.userCheckedIn ?: false,
                                coverKey = previewCoverKey,
                                coverImageUrl = coverImageUrl,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    enabled = !isUploading,
                    modifier = Modifier.weight(1f).testTag("save_program_button")
                ) { Text("ذخیره") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShiftFormSheet(
    initial: ShiftEntity?,
    onDismiss: () -> Unit,
    onSave: (ShiftEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var memberName by remember(initial) { mutableStateOf(initial?.memberName ?: "") }
    var memberPhone by remember(initial) { mutableStateOf(initial?.memberPhone ?: "") }
    var postName by remember(initial) { mutableStateOf(initial?.postName ?: "پست نگهبانی ورودی") }
    var dateFa by remember(initial) { mutableStateOf(initial?.dateFa ?: JalaliDateHelper.todayFullFa()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var selectedPeriod by remember(initial) { mutableStateOf(shiftPeriodOf(initial?.period ?: ShiftPeriod.EVENING.name)) }
    var selectedStatus by remember(initial) { mutableStateOf(shiftStatusOf(initial?.status ?: ShiftStatus.SCHEDULED.name)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "ثبت کشیک جدید" else "ویرایش کشیک",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = memberName,
                onValueChange = { memberName = it; errorMsg = null },
                label = { Text("نام عضو مسئول *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shift_member_input")
            )
            OutlinedTextField(value = postName, onValueChange = { postName = it }, label = { Text("عنوان پست / محل کشیک") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = dateFa, onValueChange = { dateFa = it }, label = { Text("تاریخ") }, singleLine = true, modifier = Modifier.weight(1.2f))
                OutlinedTextField(value = memberPhone, onValueChange = { memberPhone = it }, label = { Text("شماره تماس") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("نوبت کشیک", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShiftPeriod.entries) { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text("${period.labelFa} (${period.hoursLabel})") }
                    )
                }
            }
            Text("وضعیت", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(st.labelFa) }
                    )
                }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("یادداشت") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(
                    onClick = {
                        if (memberName.trim().isEmpty()) {
                            errorMsg = "لطفاً نام عضو مسئول را وارد کنید."
                            return@Button
                        }
                        onSave(
                            ShiftEntity(
                                id = initial?.id ?: 0L,
                                memberName = memberName.trim(),
                                memberPhone = memberPhone.trim(),
                                dateFa = dateFa.trim(),
                                period = selectedPeriod.name,
                                postName = postName.trim().ifEmpty { "نگهبانی پایگاه" },
                                status = selectedStatus.name,
                                notes = notes.trim(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("save_shift_button")
                ) { Text("ذخیره") }
            }
        }
    }
}
