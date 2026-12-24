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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BaseProfileEntity
import com.example.data.NoticeEntity
import com.example.data.NoticePriority
import com.example.data.noticePriorityOf
import com.example.ui.CloudStatusUi
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.JalaliDateHelper
import com.example.ui.components.ManagedImage
import com.example.ui.components.StatusPill
import com.example.ui.components.shareText
import com.example.ui.components.toPersianDigits
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg

@Composable
fun NoticesScreen(
    notices: List<NoticeEntity>,
    selectedPriority: NoticePriority?,
    showAddSheet: Boolean,
    onPrioritySelect: (NoticePriority?) -> Unit,
    onShowAddSheetChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onSaveNotice: (NoticeEntity) -> Unit,
    onTogglePin: (NoticeEntity) -> Unit,
    onMarkRead: (NoticeEntity) -> Unit,
    onDeleteNotice: (NoticeEntity) -> Unit,
    canManageNotices: Boolean = true,
    showSettingsButton: Boolean = true,
    defaultAuthor: String = "فرمانده پایگاه",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingNotice by remember { mutableStateOf<NoticeEntity?>(null) }
    var deletingNotice by remember { mutableStateOf<NoticeEntity?>(null) }

    val filteredNotices = remember(notices, selectedPriority) {
        if (selectedPriority == null) notices
        else notices.filter { it.priority == selectedPriority.name }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "اطلاعیه‌ها و اعلانات",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${notices.count { !it.read }.toPersianDigits()} اطلاعیه خوانده‌نشده",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showSettingsButton) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("notices_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "تنظیمات پایگاه")
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedPriority == null,
                        onClick = { onPrioritySelect(null) },
                        label = { Text("همه") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                items(NoticePriority.entries) { priority ->
                    FilterChip(
                        selected = selectedPriority == priority,
                        onClick = { onPrioritySelect(if (selectedPriority == priority) null else priority) },
                        label = { Text(priority.labelFa) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredNotices.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Campaign,
                    title = "اطلاعیه‌ای موجود نیست",
                    subtitle = if (canManageNotices) "اطلاعیه یا فراخوان جدیدی برای اعضای پایگاه منتشر کنید." else "اطلاعیه‌ای در این دسته ثبت نشده است.",
                    actionLabel = if (canManageNotices) "انتشار اطلاعیه" else null,
                    onAction = if (canManageNotices) ({ onShowAddSheetChange(true) }) else null
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredNotices, key = { it.id }) { notice ->
                        NoticeCard(
                            notice = notice,
                            canManageNotices = canManageNotices,
                            onMarkRead = { onMarkRead(notice) },
                            onTogglePin = { onTogglePin(notice) },
                            onShare = {
                                shareText(
                                    context,
                                    notice.title,
                                    "${notice.title}\n\n${notice.body}\n\n— ${notice.author} (${notice.dateFa})"
                                )
                            },
                            onEdit = { editingNotice = notice },
                            onDelete = { deletingNotice = notice }
                        )
                    }
                }
            }
        }
    }

    if (canManageNotices && (showAddSheet || editingNotice != null)) {
        NoticeFormSheet(
            initial = editingNotice,
            defaultAuthor = defaultAuthor,
            onDismiss = {
                onShowAddSheetChange(false)
                editingNotice = null
            },
            onSave = { saved ->
                onSaveNotice(saved)
                onShowAddSheetChange(false)
                editingNotice = null
            }
        )
    }

    deletingNotice?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف اطلاعیه",
            message = "آیا از حذف اطلاعیه «${target.title}» مطمئن هستید؟",
            onConfirm = {
                onDeleteNotice(target)
                deletingNotice = null
            },
            onDismiss = { deletingNotice = null }
        )
    }
}

@Composable
private fun NoticeCard(
    notice: NoticeEntity,
    canManageNotices: Boolean,
    onMarkRead: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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
            .clickable(onClick = onMarkRead)
            .testTag("notice_card_${notice.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (!notice.read) 1.5.dp else 1.dp,
            color = if (!notice.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (notice.pinned) 2.dp else 1.dp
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = priority.labelFa, textColor = pText, backgroundColor = pBg)
                    if (notice.pinned) {
                        StatusPill(
                            label = "سنجاق‌شده",
                            textColor = MaterialTheme.colorScheme.secondary,
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            icon = Icons.Default.PushPin
                        )
                    }
                    if (!notice.read) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Text(
                    text = notice.dateFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = notice.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (!notice.read) FontWeight.Bold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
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
                Text(
                    text = "ارسال‌کننده: ${notice.author}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    if (canManageNotices) {
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                if (notice.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (notice.pinned) "برداشتن سنجاق" else "سنجاق کردن",
                                tint = if (notice.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "اشتراک‌گذاری اطلاعیه",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (canManageNotices) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "ویرایش اطلاعیه", modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "حذف اطلاعیه",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoticeFormSheet(
    initial: NoticeEntity?,
    defaultAuthor: String,
    onDismiss: () -> Unit,
    onSave: (NoticeEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var body by remember(initial) { mutableStateOf(initial?.body ?: "") }
    var author by remember(initial) { mutableStateOf(initial?.author ?: defaultAuthor) }
    var priority by remember(initial) { mutableStateOf(noticePriorityOf(initial?.priority ?: NoticePriority.IMPORTANT.name)) }
    var pinned by remember(initial) { mutableStateOf(initial?.pinned ?: false) }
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
                text = if (initial == null) "انتشار اطلاعیه جدید" else "ویرایش اطلاعیه",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("عنوان اطلاعیه *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("notice_title_input")
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it; errorMsg = null },
                label = { Text("متن اطلاعیه *") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("notice_body_input")
            )
            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text("واحد / ارسال‌کننده") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("اولویت", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoticePriority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.labelFa) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سنجاق در بالای فهرست", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }

            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(
                    onClick = {
                        if (title.trim().isEmpty() || body.trim().isEmpty()) {
                            errorMsg = "عنوان و متن اطلاعیه الزامی است."
                            return@Button
                        }
                        onSave(
                            NoticeEntity(
                                id = initial?.id ?: 0L,
                                title = title.trim(),
                                body = body.trim(),
                                priority = priority.name,
                                author = author.trim().ifEmpty { "شورای پایگاه" },
                                dateFa = initial?.dateFa?.ifBlank { JalaliDateHelper.todayShortFa() }
                                    ?: JalaliDateHelper.todayShortFa(),
                                pinned = pinned,
                                read = initial?.read ?: false,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("save_notice_button")
                ) { Text("انتشار") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BaseSettingsSheet(
    profile: BaseProfileEntity,
    cloudStatus: CloudStatusUi,
    isUploadingHeroImage: Boolean,
    onUploadHeroImage: (Uri) -> Unit,
    onRemoveHeroImage: () -> Unit,
    onSyncCloud: () -> Unit,
    onDismiss: () -> Unit,
    onSaveProfile: (BaseProfileEntity) -> Unit,
    onToggleDarkMode: () -> Unit,
    onResetSampleData: () -> Unit,
    onChangePassword: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onLogout: () -> Unit,
    notificationsEnabled: Boolean = true,
    onToggleNotifications: (Boolean) -> Unit = {},
    instantNotificationsEnabled: Boolean = true,
    onToggleInstantNotifications: (Boolean) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var baseName by remember(profile) { mutableStateOf(profile.baseName) }
    var district by remember(profile) { mutableStateOf(profile.district) }
    var commanderName by remember(profile) { mutableStateOf(profile.commanderName) }
    var phone by remember(profile) { mutableStateOf(profile.phoneNumber) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var confirmReset by remember { mutableStateOf(false) }

    val heroPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUploadHeroImage(uri)
    }

    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var passMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "مشخصات و تنظیمات مدیریت",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            val statusContainerColor = when {
                cloudStatus.isError -> StatusRedBg
                cloudStatus.isConfigured -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else -> StatusAmberBg
            }
            val statusBorderColor = when {
                cloudStatus.isError -> StatusRed.copy(alpha = 0.4f)
                cloudStatus.isConfigured -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else -> StatusAmber.copy(alpha = 0.4f)
            }
            val statusTint = when {
                cloudStatus.isError -> StatusRed
                cloudStatus.isConfigured -> MaterialTheme.colorScheme.primary
                else -> StatusAmber
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = statusContainerColor,
                border = BorderStroke(1.dp, statusBorderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (cloudStatus.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = statusTint
                            )
                        } else {
                            Icon(
                                imageVector = if (cloudStatus.isConfigured && !cloudStatus.isError) {
                                    Icons.Default.CloudDone
                                } else {
                                    Icons.Default.CloudOff
                                },
                                contentDescription = "وضعیت اتصال Supabase",
                                tint = statusTint
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    cloudStatus.isSyncing -> "در حال همگام‌سازی با Supabase..."
                                    !cloudStatus.isConfigured -> "حالت آفلاین (منتظر تنظیم کلید Supabase)"
                                    cloudStatus.isError -> "خطا در همگام‌سازی با Supabase"
                                    else -> "متصل به پایگاه‌داده ابری Supabase"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = cloudStatus.lastMessage ?: "داده‌ها به‌صورت خودکار با سرور همگام و روی دستگاه ذخیره می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (cloudStatus.isConfigured) {
                        OutlinedButton(
                            onClick = onSyncCloud,
                            enabled = !cloudStatus.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_cloud_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("همگام‌سازی با Supabase")
                        }
                    }
                }
            }

            OutlinedTextField(value = baseName, onValueChange = { baseName = it }, label = { Text("نام پایگاه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("ناحیه / حوزه مقاومت") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = commanderName, onValueChange = { commanderName = it }, label = { Text("نام فرمانده پایگاه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("شماره تماس پایگاه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("نشانی پایگاه") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "تصویر بنر اصلی (ورود و خانه)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                ManagedImage(
                    imageUrl = profile.heroImageUrl,
                    fallbackRes = R.drawable.img_base_hero_1797978347586,
                    contentDescription = "پیش‌نمایش تصویر بنر اصلی",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (isUploadingHeroImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        heroPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploadingHeroImage,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_upload_hero_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (profile.heroImageUrl.isBlank()) "آپلود بنر" else "تغییر بنر")
                }
                if (profile.heroImageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onRemoveHeroImage,
                        enabled = !isUploadingHeroImage,
                        modifier = Modifier.testTag("settings_remove_hero_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "بازگشت به پیش‌فرض", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("پیش‌فرض", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "تغییر رمز عبور پنل مدیریت",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = currentPass,
                onValueChange = { currentPass = it; passMessage = null },
                label = { Text("رمز عبور فعلی") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("current_admin_pass_input")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; passMessage = null },
                    label = { Text("رمز جدید") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("new_admin_pass_input")
                )
                OutlinedTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it; passMessage = null },
                    label = { Text("تکرار رمز جدید") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("confirm_admin_pass_input")
                )
            }
            passMessage?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) StatusGreen else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            OutlinedButton(
                onClick = {
                    onChangePassword(currentPass, newPass, confirmPass) { ok, msg ->
                        passMessage = ok to msg
                        if (ok) {
                            currentPass = ""
                            newPass = ""
                            confirmPass = ""
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("change_admin_pass_button")
            ) {
                Text("ثبت رمز عبور جدید")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("حالت تاریک (شب)", style = MaterialTheme.typography.bodyLarge)
                }
                Switch(
                    checked = profile.darkMode,
                    onCheckedChange = { onToggleDarkMode() },
                    modifier = Modifier.testTag("dark_mode_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("اعلان‌های اطلاعیه‌ها و برنامه‌ها", style = MaterialTheme.typography.bodyLarge)
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    modifier = Modifier.testTag("notifications_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    modifier = Modifier.testTag("instant_notifications_switch")
                )
            }

            OutlinedButton(
                onClick = { confirmReset = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("بازنشانی به اطلاعات نمونه")
            }

            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().testTag("admin_logout_button")
            ) {
                Text("خروج از پنل مدیریت", color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("بستن") }
                Button(
                    onClick = {
                        onSaveProfile(
                            profile.copy(
                                baseName = baseName.trim().ifEmpty { "پ۵" },
                                district = district.trim(),
                                commanderName = commanderName.trim(),
                                phoneNumber = phone.trim(),
                                address = address.trim()
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("save_settings_button")
                ) { Text("ذخیره مشخصات") }
            }
        }
    }

    if (confirmReset) {
        ConfirmDeleteDialog(
            title = "بازنشانی اطلاعات",
            message = "تمامی تغییرات فعلی حذف شده و داده‌های نمونه اولیه بازیابی می‌شوند. ادامه می‌دهید؟",
            onConfirm = {
                onResetSampleData()
                confirmReset = false
                onDismiss()
            },
            onDismiss = { confirmReset = false }
        )
    }
}
