package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.VazirmatnFontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatus
import com.example.data.MemberEntity
import com.example.data.MemberRank
import com.example.data.attendanceStatusOf
import com.example.data.memberRankOf
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.JalaliDateHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.dialPhone
import com.example.ui.components.initialsOf
import com.example.ui.components.sendSms
import com.example.ui.components.shareText
import com.example.ui.components.toPersianDigits
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg

@Composable
fun MembersScreen(
    members: List<MemberEntity>,
    searchQuery: String,
    selectedRank: MemberRank?,
    showAddSheet: Boolean,
    onSearchChange: (String) -> Unit,
    onRankSelect: (MemberRank?) -> Unit,
    onShowAddSheetChange: (Boolean) -> Unit,
    onSaveMember: (MemberEntity) -> Unit,
    onCycleAttendance: (MemberEntity) -> Unit,
    onDeleteMember: (MemberEntity) -> Unit,
    onRegenerateAddress: (MemberEntity) -> Unit,
    onOpenMemberPanel: (MemberEntity) -> Unit,
    canManageMembers: Boolean = true,
    canDeleteMembers: Boolean = true,
    showAccessAddresses: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var deletingMember by remember { mutableStateOf<MemberEntity?>(null) }

    val filteredMembers = remember(members, searchQuery, selectedRank) {
        val q = searchQuery.trim().lowercase()
        members.filter { member ->
            val rankMatch = selectedRank == null || member.rank == selectedRank.name
            val queryMatch = q.isEmpty() ||
                member.fullName.lowercase().contains(q) ||
                member.responsibility.lowercase().contains(q) ||
                member.membershipCode.lowercase().contains(q) ||
                member.accessAddress.lowercase().contains(q) ||
                member.phoneNumber.contains(q)
            rankMatch && queryMatch
        }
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
                        text = "اعضا و نشانی‌های ورود",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (showAccessAddresses) {
                            "${members.size.toPersianDigits()} عضو • زیر هر حساب نشانی اختصاصی ورود کاربری نمایش داده می‌شود"
                        } else {
                            "${members.size.toPersianDigits()} عضو • نمایش فهرست اعضای پایگاه (فقط مشاهده)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("member_search_input"),
                placeholder = { Text("جست‌وجو نام، کد عضویت یا نشانی ورود...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "جست‌وجو")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "پاک کردن")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedRank == null,
                        onClick = { onRankSelect(null) },
                        label = { Text("همه") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                items(MemberRank.entries) { rank ->
                    FilterChip(
                        selected = selectedRank == rank,
                        onClick = { onRankSelect(if (selectedRank == rank) null else rank) },
                        label = { Text(rank.labelFa) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredMembers.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Groups,
                    title = "عضوی یافت نشد",
                    subtitle = if (canManageMembers) {
                        "فیلتر جست‌وجو را تغییر دهید یا عضو جدیدی اضافه کنید تا نشانی ورود او ساخته شود."
                    } else {
                        "با فیلتر جست‌وجوی فعلی عضوی پیدا نشد."
                    },
                    actionLabel = if (canManageMembers) "ثبت عضو جدید" else null,
                    onAction = if (canManageMembers) ({ onShowAddSheetChange(true) }) else null
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredMembers, key = { it.id }) { member ->
                        MemberCard(
                            member = member,
                            canManageMembers = canManageMembers,
                            canDeleteMembers = canDeleteMembers,
                            showAccessAddresses = showAccessAddresses,
                            onEdit = { editingMember = member },
                            onDelete = { deletingMember = member },
                            onToggleAttendance = { onCycleAttendance(member) },
                            onCall = { dialPhone(context, member.phoneNumber) },
                            onSms = { sendSms(context, member.phoneNumber) },
                            onCopyAddress = {
                                clipboard.setText(AnnotatedString(member.accessAddress))
                                Toast.makeText(context, "نشانی ورود کپی شد", Toast.LENGTH_SHORT).show()
                            },
                            onShareAddress = {
                                shareText(
                                    context,
                                    "نشانی ورود پنل کاربری ${member.fullName}",
                                    "سلام ${member.fullName} عزیز،\nنشانی ورود اختصاصی شما به پنل کاربری پ۵:\n${member.accessAddress}"
                                )
                            },
                            onRegenerateAddress = { onRegenerateAddress(member) },
                            onOpenMemberPanel = { onOpenMemberPanel(member) }
                        )
                    }
                }
            }
        }
    }

    if (canManageMembers && (showAddSheet || editingMember != null)) {
        MemberFormSheet(
            initial = editingMember,
            onDismiss = {
                onShowAddSheetChange(false)
                editingMember = null
            },
            onSave = { saved ->
                onSaveMember(saved)
                onShowAddSheetChange(false)
                editingMember = null
            }
        )
    }

    deletingMember?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف عضو",
            message = "آیا از حذف «${target.fullName}» و ابطال نشانی ورود او مطمئن هستید؟",
            onConfirm = {
                onDeleteMember(target)
                deletingMember = null
            },
            onDismiss = { deletingMember = null }
        )
    }
}

@Composable
private fun MemberCard(
    member: MemberEntity,
    canManageMembers: Boolean,
    canDeleteMembers: Boolean,
    showAccessAddresses: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAttendance: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onCopyAddress: () -> Unit,
    onShareAddress: () -> Unit,
    onRegenerateAddress: () -> Unit,
    onOpenMemberPanel: () -> Unit
) {
    val rank = memberRankOf(member.rank)
    val attendance = attendanceStatusOf(member.attendanceStatus)
    val (attText, attBg) = when (attendance) {
        AttendanceStatus.PRESENT -> StatusGreen to StatusGreenBg
        AttendanceStatus.EXCUSED -> StatusAmber to StatusAmberBg
        AttendanceStatus.ABSENT -> StatusRed to StatusRedBg
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canManageMembers) Modifier.clickable(onClick = onEdit) else Modifier)
            .testTag("member_card_${member.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialsOf(member.fullName),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${member.responsibility} • ${member.membershipCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    onClick = { if (canManageMembers) onToggleAttendance() },
                    enabled = canManageMembers,
                    shape = RoundedCornerShape(50),
                    color = attBg,
                    modifier = Modifier.testTag("member_attendance_toggle_${member.id}")
                ) {
                    Text(
                        text = attendance.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = attText,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = rank.labelFa,
                        textColor = StatusBlue,
                        backgroundColor = StatusBlueBg
                    )
                    if (member.joinDateFa.isNotBlank()) {
                        Text(
                            text = "عضویت: ${member.joinDateFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCall) {
                        Icon(
                            Icons.Default.Call,
                            contentDescription = "تماس با ${member.fullName}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onSms) {
                        Icon(
                            Icons.Default.Sms,
                            contentDescription = "پیامک به ${member.fullName}",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (canManageMembers) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "ویرایش ${member.fullName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (canDeleteMembers) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "حذف ${member.fullName}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            if (showAccessAddresses) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                // Dedicated Member Login Address Box shown directly under the account card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_access_box_${member.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "نشانی ورود به پنل کاربری:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = onCopyAddress,
                                    modifier = Modifier.testTag("copy_address_${member.id}")
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "کپی نشانی ورود",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onShareAddress,
                                    modifier = Modifier.testTag("share_address_${member.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Share,
                                        contentDescription = "ارسال نشانی ورود",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onRegenerateAddress,
                                    modifier = Modifier.testTag("regen_address_${member.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = "ساخت نشانی جدید",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = member.accessAddress.ifBlank { "در حال صدور..." },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = VazirmatnFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenMemberPanel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_member_panel_${member.id}")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ورود به پنل کاربری با این نشانی")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberFormSheet(
    initial: MemberEntity?,
    onDismiss: () -> Unit,
    onSave: (MemberEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fullName by remember(initial) { mutableStateOf(initial?.fullName ?: "") }
    var membershipCode by remember(initial) { mutableStateOf(initial?.membershipCode ?: "BSJ-1405-") }
    var phone by remember(initial) { mutableStateOf(initial?.phoneNumber ?: "") }
    var responsibility by remember(initial) { mutableStateOf(initial?.responsibility ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var selectedRank by remember(initial) { mutableStateOf(memberRankOf(initial?.rank ?: MemberRank.ORDINARY.name)) }
    var selectedStatus by remember(initial) { mutableStateOf(attendanceStatusOf(initial?.attendanceStatus ?: AttendanceStatus.PRESENT.name)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "ثبت عضو جدید" else "ویرایش اطلاعات عضو",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (initial == null) {
                            "پس از ذخیره، یک نشانی اختصاصی ورود به پنل کاربری به‌صورت خودکار زیر نام این عضو نمایش داده می‌شود."
                        } else {
                            "نشانی ورود فعلی: ${initial.accessAddress}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("نام و نام خانوادگی *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_name_input")
            )
            OutlinedTextField(
                value = responsibility,
                onValueChange = { responsibility = it },
                label = { Text("سمت / مسئولیت در پایگاه") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره تماس") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = membershipCode,
                    onValueChange = { membershipCode = it },
                    label = { Text("کد عضویت") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("رده عضویت", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MemberRank.entries) { rank ->
                    FilterChip(
                        selected = selectedRank == rank,
                        onClick = { selectedRank = rank },
                        label = { Text(rank.labelFa) }
                    )
                }
            }

            Text("وضعیت حضور", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AttendanceStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(st.labelFa) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("توضیحات") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("انصراف")
                }
                Button(
                    onClick = {
                        if (fullName.trim().isEmpty()) {
                            errorMsg = "لطفاً نام و نام خانوادگی را وارد کنید."
                            return@Button
                        }
                        onSave(
                            MemberEntity(
                                id = initial?.id ?: 0L,
                                fullName = fullName.trim(),
                                membershipCode = membershipCode.trim().ifEmpty { "BSJ-1405" },
                                phoneNumber = phone.trim(),
                                rank = selectedRank.name,
                                responsibility = responsibility.trim().ifEmpty { selectedRank.labelFa },
                                attendanceStatus = selectedStatus.name,
                                joinDateFa = initial?.joinDateFa?.ifBlank { JalaliDateHelper.todayShortFa() }
                                    ?: JalaliDateHelper.todayShortFa(),
                                notes = notes.trim(),
                                accessAddress = initial?.accessAddress ?: "",
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_member_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ذخیره")
                }
            }
        }
    }
}
