package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MemberRank(val labelFa: String) {
    COMMANDER("فرمانده پایگاه"),
    COUNCIL("شورای پایگاه"),
    ACTIVE("بسیجی فعال"),
    ORDINARY("بسیجی عادی"),
    BATTALION("عضو گردان")
}

enum class AttendanceStatus(val labelFa: String) {
    PRESENT("حاضر"),
    ABSENT("غایب"),
    EXCUSED("مرخصی")
}

enum class ProgramCategory(val labelFa: String) {
    CULTURAL("فرهنگی"),
    EDUCATIONAL("آموزشی"),
    VOLUNTEER("جهادی"),
    RELIGIOUS("مذهبی"),
    SPORTS("ورزشی"),
    RELIEF("امدادی")
}

enum class ShiftPeriod(val labelFa: String, val hoursLabel: String) {
    MORNING("شیفت صبح", "۰۶:۰۰ تا ۱۴:۰۰"),
    EVENING("شیفت عصر", "۱۴:۰۰ تا ۲۲:۰۰"),
    NIGHT("شیفت شب", "۲۲:۰۰ تا ۰۶:۰۰")
}

enum class ShiftStatus(val labelFa: String) {
    SCHEDULED("در انتظار"),
    COMPLETED("انجام‌شده"),
    ABSENT("عدم حضور")
}

enum class NoticePriority(val labelFa: String) {
    URGENT("فوری"),
    IMPORTANT("مهم"),
    NORMAL("عادی")
}

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val membershipCode: String,
    val phoneNumber: String,
    val rank: String,
    val responsibility: String,
    val attendanceStatus: String = AttendanceStatus.PRESENT.name,
    val joinDateFa: String = "",
    val notes: String = "",
    val accessAddress: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val dateFa: String,
    val timeFa: String,
    val location: String,
    val organizer: String,
    val description: String,
    val registeredCount: Int = 0,
    val capacity: Int = 50,
    val userCheckedIn: Boolean = false,
    val coverKey: String = "cultural",
    val coverImageUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shifts")
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberName: String,
    val memberPhone: String = "",
    val dateFa: String,
    val period: String,
    val postName: String,
    val status: String = ShiftStatus.SCHEDULED.name,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val priority: String,
    val author: String,
    val dateFa: String,
    val pinned: Boolean = false,
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "base_profile")
data class BaseProfileEntity(
    @PrimaryKey val id: Int = 1,
    val baseName: String = "پ۵",
    val district: String = "ناحیه مقاومت قدس • حوزه ۳ امام رضا (ع)",
    val commanderName: String = "حسین کریمی",
    val phoneNumber: String = "021-44556677",
    val address: String = "تهران، خیابان شهید مطهری، مسجد جامع نور",
    val darkMode: Boolean = false,
    val adminPasswordSalt: String = "",
    val adminPasswordHash: String = "",
    val usingDefaultAdminPassword: Boolean = true,
    val heroImageUrl: String = ""
)

fun memberRankOf(value: String): MemberRank =
    MemberRank.entries.firstOrNull { it.name == value } ?: MemberRank.ORDINARY

fun attendanceStatusOf(value: String): AttendanceStatus =
    AttendanceStatus.entries.firstOrNull { it.name == value } ?: AttendanceStatus.PRESENT

fun programCategoryOf(value: String): ProgramCategory =
    ProgramCategory.entries.firstOrNull { it.name == value } ?: ProgramCategory.CULTURAL

fun shiftPeriodOf(value: String): ShiftPeriod =
    ShiftPeriod.entries.firstOrNull { it.name == value } ?: ShiftPeriod.EVENING

fun shiftStatusOf(value: String): ShiftStatus =
    ShiftStatus.entries.firstOrNull { it.name == value } ?: ShiftStatus.SCHEDULED

fun noticePriorityOf(value: String): NoticePriority =
    NoticePriority.entries.firstOrNull { it.name == value } ?: NoticePriority.NORMAL
