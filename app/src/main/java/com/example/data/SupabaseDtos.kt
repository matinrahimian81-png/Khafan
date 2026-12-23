package com.example.data

import com.squareup.moshi.Json

data class SupabaseProfileDto(
    val id: Int = 1,
    @Json(name = "base_name") val baseName: String = "پ۵",
    val district: String = "",
    @Json(name = "commander_name") val commanderName: String = "",
    @Json(name = "phone_number") val phoneNumber: String = "",
    val address: String = "",
    @Json(name = "dark_mode") val darkMode: Boolean = false,
    @Json(name = "admin_password_salt") val adminPasswordSalt: String = "",
    @Json(name = "admin_password_hash") val adminPasswordHash: String = "",
    @Json(name = "using_default_admin_password") val usingDefaultAdminPassword: Boolean = true,
    @Json(name = "hero_image_url") val heroImageUrl: String = ""
)

data class SupabaseMemberDto(
    val id: Long? = null,
    @Json(name = "full_name") val fullName: String,
    @Json(name = "membership_code") val membershipCode: String = "",
    @Json(name = "phone_number") val phoneNumber: String = "",
    val rank: String = MemberRank.ORDINARY.name,
    val responsibility: String = "",
    @Json(name = "attendance_status") val attendanceStatus: String = AttendanceStatus.PRESENT.name,
    @Json(name = "join_date_fa") val joinDateFa: String = "",
    val notes: String = "",
    @Json(name = "access_address") val accessAddress: String = "",
    @Json(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

data class SupabaseProgramDto(
    val id: Long? = null,
    val title: String,
    val category: String = ProgramCategory.CULTURAL.name,
    @Json(name = "date_fa") val dateFa: String = "",
    @Json(name = "time_fa") val timeFa: String = "",
    val location: String = "پ۵",
    val organizer: String = "",
    val description: String = "",
    @Json(name = "registered_count") val registeredCount: Int = 0,
    val capacity: Int = 40,
    @Json(name = "cover_key") val coverKey: String = "cultural",
    @Json(name = "cover_image_url") val coverImageUrl: String = "",
    @Json(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

data class SupabaseRegistrationDto(
    val id: Long? = null,
    @Json(name = "program_id") val programId: Long,
    @Json(name = "member_id") val memberId: Long = 0L,
    @Json(name = "member_name") val memberName: String,
    @Json(name = "member_phone") val memberPhone: String = "",
    @Json(name = "member_rank") val memberRank: String = MemberRank.ORDINARY.name,
    @Json(name = "registered_at") val registeredAt: Long = System.currentTimeMillis()
)

data class SupabaseShiftDto(
    val id: Long? = null,
    @Json(name = "member_name") val memberName: String,
    @Json(name = "member_phone") val memberPhone: String = "",
    @Json(name = "date_fa") val dateFa: String = "",
    val period: String = ShiftPeriod.EVENING.name,
    @Json(name = "post_name") val postName: String = "",
    val status: String = ShiftStatus.SCHEDULED.name,
    val notes: String = "",
    @Json(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

data class SupabaseNoticeDto(
    val id: Long? = null,
    val title: String,
    val body: String,
    val priority: String = NoticePriority.NORMAL.name,
    val author: String = "",
    @Json(name = "date_fa") val dateFa: String = "",
    val pinned: Boolean = false,
    @Json(name = "is_read") val isRead: Boolean = false,
    @Json(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

// Mappers: DTO <-> Room Entity
fun SupabaseProfileDto.toEntity() = BaseProfileEntity(
    id = 1,
    baseName = baseName.ifBlank { "پ۵" },
    district = district,
    commanderName = commanderName,
    phoneNumber = phoneNumber,
    address = address,
    darkMode = darkMode,
    adminPasswordSalt = adminPasswordSalt,
    adminPasswordHash = adminPasswordHash,
    usingDefaultAdminPassword = usingDefaultAdminPassword,
    heroImageUrl = heroImageUrl
)

fun BaseProfileEntity.toDto() = SupabaseProfileDto(
    id = 1,
    baseName = baseName,
    district = district,
    commanderName = commanderName,
    phoneNumber = phoneNumber,
    address = address,
    darkMode = darkMode,
    adminPasswordSalt = adminPasswordSalt,
    adminPasswordHash = adminPasswordHash,
    usingDefaultAdminPassword = usingDefaultAdminPassword,
    heroImageUrl = heroImageUrl
)

fun SupabaseMemberDto.toEntity() = MemberEntity(
    id = id ?: 0L,
    fullName = fullName,
    membershipCode = membershipCode,
    phoneNumber = phoneNumber,
    rank = rank,
    responsibility = responsibility,
    attendanceStatus = attendanceStatus,
    joinDateFa = joinDateFa,
    notes = notes,
    accessAddress = accessAddress,
    createdAt = createdAt
)

fun MemberEntity.toDto(includeId: Boolean = id > 0L) = SupabaseMemberDto(
    id = if (includeId) id else null,
    fullName = fullName,
    membershipCode = membershipCode,
    phoneNumber = phoneNumber,
    rank = rank,
    responsibility = responsibility,
    attendanceStatus = attendanceStatus,
    joinDateFa = joinDateFa,
    notes = notes,
    accessAddress = accessAddress,
    createdAt = createdAt
)

fun SupabaseProgramDto.toEntity(userCheckedIn: Boolean = false) = ProgramEntity(
    id = id ?: 0L,
    title = title,
    category = category,
    dateFa = dateFa,
    timeFa = timeFa,
    location = location,
    organizer = organizer,
    description = description,
    registeredCount = registeredCount,
    capacity = capacity.coerceAtLeast(1),
    userCheckedIn = userCheckedIn,
    coverKey = coverKey,
    coverImageUrl = coverImageUrl,
    createdAt = createdAt
)

fun ProgramEntity.toDto(includeId: Boolean = id > 0L) = SupabaseProgramDto(
    id = if (includeId) id else null,
    title = title,
    category = category,
    dateFa = dateFa,
    timeFa = timeFa,
    location = location,
    organizer = organizer,
    description = description,
    registeredCount = registeredCount,
    capacity = capacity.coerceAtLeast(1),
    coverKey = coverKey,
    coverImageUrl = coverImageUrl,
    createdAt = createdAt
)

fun SupabaseRegistrationDto.toEntity() = ProgramRegistrationEntity(
    id = id ?: 0L,
    programId = programId,
    memberId = memberId,
    memberName = memberName,
    memberPhone = memberPhone,
    memberRank = memberRank,
    registeredAt = registeredAt
)

fun ProgramRegistrationEntity.toDto(includeId: Boolean = id > 0L) = SupabaseRegistrationDto(
    id = if (includeId) id else null,
    programId = programId,
    memberId = memberId,
    memberName = memberName,
    memberPhone = memberPhone,
    memberRank = memberRank,
    registeredAt = registeredAt
)

fun SupabaseShiftDto.toEntity() = ShiftEntity(
    id = id ?: 0L,
    memberName = memberName,
    memberPhone = memberPhone,
    dateFa = dateFa,
    period = period,
    postName = postName,
    status = status,
    notes = notes,
    createdAt = createdAt
)

fun ShiftEntity.toDto(includeId: Boolean = id > 0L) = SupabaseShiftDto(
    id = if (includeId) id else null,
    memberName = memberName,
    memberPhone = memberPhone,
    dateFa = dateFa,
    period = period,
    postName = postName,
    status = status,
    notes = notes,
    createdAt = createdAt
)

fun SupabaseNoticeDto.toEntity() = NoticeEntity(
    id = id ?: 0L,
    title = title,
    body = body,
    priority = priority,
    author = author,
    dateFa = dateFa,
    pinned = pinned,
    read = isRead,
    createdAt = createdAt
)

fun NoticeEntity.toDto(includeId: Boolean = id > 0L) = SupabaseNoticeDto(
    id = if (includeId) id else null,
    title = title,
    body = body,
    priority = priority,
    author = author,
    dateFa = dateFa,
    pinned = pinned,
    isRead = read,
    createdAt = createdAt
)
