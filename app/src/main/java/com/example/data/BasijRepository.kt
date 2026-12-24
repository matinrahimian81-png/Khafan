package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface CloudSyncResult {
    data object NotConfigured : CloudSyncResult
    data class Synced(val message: String) : CloudSyncResult
    data class Error(val message: String) : CloudSyncResult
}

data class RepoResult<T>(
    val value: T,
    val cloudError: String? = null
)

class BasijRepository(
    private val dao: BasijDao,
    private val apiProvider: () -> SupabaseApi? = { SupabaseClient.api },
    private val isConfiguredProvider: () -> Boolean = { SupabaseClient.isConfigured },
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() }
) {
    private val syncMutex = Mutex()
    val members: Flow<List<MemberEntity>> = dao.observeMembers()
    val programs: Flow<List<ProgramEntity>> = dao.observePrograms()
    val registrations: Flow<List<ProgramRegistrationEntity>> = dao.observeRegistrations()
    val shifts: Flow<List<ShiftEntity>> = dao.observeShifts()
    val notices: Flow<List<NoticeEntity>> = dao.observeNotices()
    val profile: Flow<BaseProfileEntity?> = dao.observeProfile()

    val isCloudConfigured: Boolean
        get() = isConfiguredProvider()

    private val api: SupabaseApi?
        get() = apiProvider()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val currentProfile = dao.getProfileOnce()
        if (currentProfile == null) {
            dao.upsertProfile(createDefaultProfileWithHashedPassword())
        } else {
            val updatedName = if (currentProfile.baseName == "پایگاه مقاومت بسیج شهید همت" || currentProfile.baseName == "پایگاه بسیج") {
                "پ۵"
            } else {
                currentProfile.baseName
            }
            val needsPasswordSeed = currentProfile.adminPasswordHash.isBlank() || currentProfile.adminPasswordSalt.isBlank()
            if (needsPasswordSeed) {
                val salt = AuthSecurity.generateSalt()
                val hash = AuthSecurity.hashPassword(AuthSecurity.DEFAULT_INITIAL_ADMIN_PASS, salt)
                dao.upsertProfile(
                    currentProfile.copy(
                        baseName = updatedName,
                        adminPasswordSalt = salt,
                        adminPasswordHash = hash,
                        usingDefaultAdminPassword = true
                    )
                )
            } else if (updatedName != currentProfile.baseName) {
                dao.upsertProfile(currentProfile.copy(baseName = updatedName))
            }
        }

        if (dao.countMembers() == 0 && dao.countPrograms() == 0 && dao.countNotices() == 0) {
            seedSampleDataLocal()
        } else {
            dao.getAllMembersOnce().forEach { member ->
                var updated = member
                if (member.accessAddress.isBlank()) {
                    updated = updated.copy(accessAddress = generateUniqueAccessAddress())
                }
                if (member.rank == "BATTALION") {
                    updated = updated.copy(rank = MemberRank.ACTIVE.name)
                }
                if (updated != member) {
                    dao.updateMember(updated)
                }
            }
        }
    }

    suspend fun syncFromCloud(): CloudSyncResult = withContext(Dispatchers.IO) {
        val remote = api ?: return@withContext CloudSyncResult.NotConfigured
        if (!syncMutex.tryLock()) {
            return@withContext CloudSyncResult.Synced("همگام‌سازی در حال انجام است")
        }
        return@withContext try {
            val remoteProfiles = remote.getProfiles()
            val remoteMembers = remote.getMembers()
            val remotePrograms = remote.getPrograms()
            val remoteShifts = remote.getShifts()
            val remoteNotices = remote.getNotices()

            val cloudIsEmpty = remoteMembers.isEmpty() &&
                remotePrograms.isEmpty() &&
                remoteShifts.isEmpty() &&
                remoteNotices.isEmpty()

            if (cloudIsEmpty) {
                // First connection after running SQL schema: push local initial dataset to Supabase
                val localProfile = dao.getProfileOnce() ?: createDefaultProfileWithHashedPassword()
                val profileToPush = if (localProfile.adminPasswordHash.isBlank()) {
                    createDefaultProfileWithHashedPassword()
                } else localProfile
                remote.upsertProfile(profileToPush.toDto())

                val localMembers = dao.getAllMembersOnce()
                val localPrograms = dao.getAllProgramsOnce()
                val localShifts = dao.getAllShiftsOnce()
                val localNotices = dao.getAllNoticesOnce()

                val pushedMembers = localMembers.map { m ->
                    val dto = m.copy(accessAddress = m.accessAddress.ifBlank { generateUniqueAccessAddress() })
                        .toDto(includeId = false)
                    remote.createMember(dto).firstOrNull()?.toEntity() ?: m
                }
                val pushedPrograms = localPrograms.map { p ->
                    remote.createProgram(p.toDto(includeId = false)).firstOrNull()?.toEntity(p.userCheckedIn) ?: p
                }
                val pushedShifts = localShifts.map { s ->
                    remote.createShift(s.toDto(includeId = false)).firstOrNull()?.toEntity() ?: s
                }
                val pushedNotices = localNotices.map { n ->
                    remote.createNotice(n.toDto(includeId = false)).firstOrNull()?.toEntity() ?: n
                }

                runInTransaction {
                    dao.upsertProfile(profileToPush)
                    dao.clearMembers(); dao.insertMembers(pushedMembers)
                    dao.clearPrograms(); dao.insertPrograms(pushedPrograms)
                    dao.clearShifts(); dao.insertShifts(pushedShifts)
                    dao.clearNotices(); dao.insertNotices(pushedNotices)
                }
                return@withContext CloudSyncResult.Synced("اطلاعات اولیه با Supabase همگام شد")
            }

            // Pull live registrations gracefully in case the new table hasn't been created yet
            val remoteRegistrations = try {
                remote.getRegistrations().map { it.toEntity() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            }

            val currentProfile = dao.getProfileOnce()
            val currentMembers = dao.getAllMembersOnce()
            val currentPrograms = dao.getAllProgramsOnce()
            val currentRegistrations = dao.getAllRegistrationsOnce()
            val currentShifts = dao.getAllShiftsOnce()
            val currentNotices = dao.getAllNoticesOnce()

            val localCheckedInIds = currentPrograms
                .filter { it.userCheckedIn }
                .map { it.id }
                .toSet()

            val mappedMembers = remoteMembers.map { dto ->
                val entity = dto.toEntity()
                if (entity.rank == "BATTALION") entity.copy(rank = MemberRank.ACTIVE.name) else entity
            }
            val mappedPrograms = remotePrograms.map { dto ->
                dto.toEntity(userCheckedIn = dto.id != null && localCheckedInIds.contains(dto.id))
            }
            val mappedShifts = remoteShifts.map { it.toEntity() }
            val mappedNotices = remoteNotices.map { it.toEntity() }

            val serverProfile = remoteProfiles.firstOrNull()?.toEntity()
            val profileToSave = if (serverProfile != null) {
                if (serverProfile.adminPasswordHash.isBlank() || serverProfile.adminPasswordSalt.isBlank()) {
                    val salt = AuthSecurity.generateSalt()
                    val hash = AuthSecurity.hashPassword(AuthSecurity.DEFAULT_INITIAL_ADMIN_PASS, salt)
                    val fixed = serverProfile.copy(
                        adminPasswordSalt = salt,
                        adminPasswordHash = hash,
                        usingDefaultAdminPassword = true
                    )
                    remote.upsertProfile(fixed.toDto())
                    fixed
                } else serverProfile
            } else null

            // Atomic diff-based write: avoids empty-list flicker & redundant recompositions during 1s polling
            runInTransaction {
                if (profileToSave != null && profileToSave != currentProfile) {
                    dao.upsertProfile(profileToSave)
                }
                if (mappedMembers.toSet() != currentMembers.toSet()) {
                    dao.clearMembers()
                    dao.insertMembers(mappedMembers)
                }
                if (mappedPrograms.toSet() != currentPrograms.toSet()) {
                    dao.clearPrograms()
                    dao.insertPrograms(mappedPrograms)
                }
                if (remoteRegistrations != null && remoteRegistrations.toSet() != currentRegistrations.toSet()) {
                    dao.clearRegistrations()
                    dao.insertRegistrations(remoteRegistrations)
                }
                if (mappedShifts.toSet() != currentShifts.toSet()) {
                    dao.clearShifts()
                    dao.insertShifts(mappedShifts)
                }
                if (mappedNotices.toSet() != currentNotices.toSet()) {
                    dao.clearNotices()
                    dao.insertNotices(mappedNotices)
                }
            }

            CloudSyncResult.Synced("اطلاعات از Supabase دریافت شد (${remoteMembers.size} عضو)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            CloudSyncResult.Error("خطا در ارتباط با Supabase: ${friendlyNetworkError(e)}")
        } finally {
            syncMutex.unlock()
        }
    }

    private fun friendlyNetworkError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("404") -> "جدول‌ها در Supabase یافت نشدند. فایل supabase_schema.sql را در SQL Editor اجرا کنید."
            msg.contains("401") || msg.contains("403") -> "کلید API یا دسترسی RLS معتبر نیست."
            msg.contains("Unable to resolve host") -> "اتصال اینترنت برقرار نیست."
            else -> msg.take(80).ifBlank { "خطای نامشخص شبکه" }
        }
    }

    private fun createDefaultProfileWithHashedPassword(): BaseProfileEntity {
        val salt = AuthSecurity.generateSalt()
        val hash = AuthSecurity.hashPassword(AuthSecurity.DEFAULT_INITIAL_ADMIN_PASS, salt)
        return BaseProfileEntity(
            baseName = "پ۵",
            adminPasswordSalt = salt,
            adminPasswordHash = hash,
            usingDefaultAdminPassword = true
        )
    }

    private suspend fun generateUniqueAccessAddress(): String {
        repeat(10) {
            val candidate = AuthSecurity.generateMemberAccessAddress()
            if (dao.findMemberByAccessAddress(candidate) == null) return candidate
        }
        return AuthSecurity.generateMemberAccessAddress()
    }

    suspend fun verifyAdminPassword(password: String): Boolean = withContext(Dispatchers.IO) {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) return@withContext false
        val profile = dao.getProfileOnce() ?: createDefaultProfileWithHashedPassword().also {
            dao.upsertProfile(it)
        }
        if (profile.usingDefaultAdminPassword) {
            AuthSecurity.isHiddenAdminCode(trimmed)
        } else {
            AuthSecurity.verifyPassword(trimmed, profile.adminPasswordSalt, profile.adminPasswordHash)
        }
    }

    suspend fun updateAdminPassword(newPassword: String): String? = withContext(Dispatchers.IO) {
        val profile = dao.getProfileOnce() ?: BaseProfileEntity()
        val salt = AuthSecurity.generateSalt()
        val hash = AuthSecurity.hashPassword(newPassword.trim(), salt)
        val updated = profile.copy(
            adminPasswordSalt = salt,
            adminPasswordHash = hash,
            usingDefaultAdminPassword = false
        )
        dao.upsertProfile(updated)
        pushProfileSafely(updated)
    }

    suspend fun findMemberByAddress(rawAddress: String): MemberEntity? = withContext(Dispatchers.IO) {
        val normalized = AuthSecurity.normalizeAccessAddress(rawAddress)
        if (normalized.isEmpty()) return@withContext null
        // Refresh from cloud first when configured so newly added members work immediately across devices
        api?.let {
            try {
                val remoteMembers = it.getMembers()
                if (remoteMembers.isNotEmpty()) {
                    dao.clearMembers()
                    dao.insertMembers(remoteMembers.map { dto -> dto.toEntity() })
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fall back to local cache gracefully if offline
            }
        }
        dao.findMemberByAccessAddress(normalized)
    }

    suspend fun resetToSampleData(): String? = withContext(Dispatchers.IO) {
        val existingProfile = dao.getProfileOnce()
        val nextProfile = if (existingProfile != null && existingProfile.adminPasswordHash.isNotBlank()) {
            BaseProfileEntity(
                baseName = "پ۵",
                darkMode = existingProfile.darkMode,
                adminPasswordSalt = existingProfile.adminPasswordSalt,
                adminPasswordHash = existingProfile.adminPasswordHash,
                usingDefaultAdminPassword = existingProfile.usingDefaultAdminPassword,
                heroImageUrl = existingProfile.heroImageUrl
            )
        } else {
            createDefaultProfileWithHashedPassword()
        }
        dao.clearMembers()
        dao.clearPrograms()
        dao.clearRegistrations()
        dao.clearShifts()
        dao.clearNotices()
        dao.upsertProfile(nextProfile)
        seedSampleDataLocal()

        val remote = api ?: return@withContext null
        try {
            // Clear remote rows safely and push seed rows
            remote.getMembers().forEach { dto -> dto.id?.let { remote.deleteMember("eq.$it") } }
            remote.getPrograms().forEach { dto -> dto.id?.let { remote.deleteProgram("eq.$it") } }
            remote.getShifts().forEach { dto -> dto.id?.let { remote.deleteShift("eq.$it") } }
            remote.getNotices().forEach { dto -> dto.id?.let { remote.deleteNotice("eq.$it") } }
            remote.upsertProfile(nextProfile.toDto())
            syncFromCloud()
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    private suspend fun seedSampleDataLocal() {
        val now = System.currentTimeMillis()
        dao.insertMembers(
            listOf(
                MemberEntity(
                    fullName = "حسین کریمی",
                    membershipCode = "BSJ-1401-01",
                    phoneNumber = "09123456789",
                    rank = MemberRank.COMMANDER.name,
                    responsibility = "فرمانده پایگاه",
                    attendanceStatus = AttendanceStatus.PRESENT.name,
                    joinDateFa = "۱۴۰۱/۰۲/۱۴",
                    notes = "مسئول هماهنگی شورای پایگاه و برنامه‌های هفتگی",
                    accessAddress = "basij://member/hk1401aa",
                    createdAt = now - 5000
                ),
                MemberEntity(
                    fullName = "محمدرضا رضایی",
                    membershipCode = "BSJ-1401-04",
                    phoneNumber = "09124567890",
                    rank = MemberRank.COUNCIL.name,
                    responsibility = "مسئول فرهنگی و هنری",
                    attendanceStatus = AttendanceStatus.PRESENT.name,
                    joinDateFa = "۱۴۰۱/۰۴/۰۳",
                    notes = "برگزاری حلقه‌های مطالعه و مسابقات کتابخوانی",
                    accessAddress = "basij://member/mr1401bb",
                    createdAt = now - 4000
                ),
                MemberEntity(
                    fullName = "علی احمدی",
                    membershipCode = "BSJ-1402-12",
                    phoneNumber = "09125678901",
                    rank = MemberRank.COUNCIL.name,
                    responsibility = "مسئول عملیات و کشیک",
                    attendanceStatus = AttendanceStatus.PRESENT.name,
                    joinDateFa = "۱۴۰۲/۰۱/۲۲",
                    notes = "برنامه‌ریزی شیفت‌های نگهبانی و گشت محله",
                    accessAddress = "basij://member/aa1402cc",
                    createdAt = now - 3000
                ),
                MemberEntity(
                    fullName = "مهدی محمدی",
                    membershipCode = "BSJ-1402-18",
                    phoneNumber = "09126789012",
                    rank = MemberRank.ACTIVE.name,
                    responsibility = "مسئول گروه جهادی",
                    attendanceStatus = AttendanceStatus.PRESENT.name,
                    joinDateFa = "۱۴۰۲/۰۶/۱۱",
                    notes = "هماهنگی بسته‌های معیشتی و خدمات عمرانی",
                    accessAddress = "basij://member/mm1402dd",
                    createdAt = now - 2000
                ),
                MemberEntity(
                    fullName = "سجاد حسینی",
                    membershipCode = "BSJ-1403-07",
                    phoneNumber = "09127890123",
                    rank = MemberRank.ACTIVE.name,
                    responsibility = "سرگروه صالحین",
                    attendanceStatus = AttendanceStatus.EXCUSED.name,
                    joinDateFa = "۱۴۰۳/۰۳/۰۵",
                    notes = "مرخصی سه‌روزه بابت امتحانات دانشگاه",
                    accessAddress = "basij://member/sh1403ee",
                    createdAt = now - 1000
                ),
                MemberEntity(
                    fullName = "امیرحسین مرادی",
                    membershipCode = "BSJ-1403-21",
                    phoneNumber = "09128901234",
                    rank = MemberRank.ORDINARY.name,
                    responsibility = "روابط عمومی و رسانه",
                    attendanceStatus = AttendanceStatus.ABSENT.name,
                    joinDateFa = "۱۴۰۳/۰۸/۱۹",
                    notes = "تولید پوستر و پوشش تصویری مراسمات",
                    accessAddress = "basij://member/am1403ff",
                    createdAt = now
                )
            )
        )

        dao.insertPrograms(
            listOf(
                ProgramEntity(
                    title = "نشست فرهنگی و حلقه کتابخوانی",
                    category = ProgramCategory.CULTURAL.name,
                    dateFa = "پنجشنبه ۴ دی ۱۴۰۵",
                    timeFa = "۱۸:۳۰",
                    location = "سالن اجتماعات مسجد جامع نور",
                    organizer = "محمدرضا رضایی",
                    description = "بررسی و گفت‌وگو پیرامون کتاب‌های منتخب ماه با حضور اساتید فرهنگی و اهدای جوایز به شرکت‌کنندگان فعال.",
                    registeredCount = 28,
                    capacity = 40,
                    userCheckedIn = false,
                    coverKey = "cultural",
                    createdAt = now - 2000
                ),
                ProgramEntity(
                    title = "اردوی جهادی توزیع بسته‌های معیشتی",
                    category = ProgramCategory.VOLUNTEER.name,
                    dateFa = "جمعه ۵ دی ۱۴۰۵",
                    timeFa = "۰۸:۳۰",
                    location = "حیاط مرکزی پ۵",
                    organizer = "مهدی محمدی",
                    description = "بسته‌بندی و توزیع ۱۲۰ بسته کمک معیشتی میان خانواده‌های تحت پوشش در سطح محله با مشارکت گروه‌های جهادی.",
                    registeredCount = 34,
                    capacity = 45,
                    userCheckedIn = false,
                    coverKey = "volunteer",
                    createdAt = now - 1000
                ),
                ProgramEntity(
                    title = "کارگاه آموزش امداد و کمک‌های اولیه",
                    category = ProgramCategory.RELIEF.name,
                    dateFa = "دوشنبه ۸ دی ۱۴۰۵",
                    timeFa = "۱۶:۰۰",
                    location = "کلاس آموزشی شماره ۲ پایگاه",
                    organizer = "علی احمدی",
                    description = "آموزش عملی احیای قلبی، بانداژ و مدیریت بحران برای اعضای فعال پایگاه و گردان‌ها.",
                    registeredCount = 19,
                    capacity = 30,
                    userCheckedIn = false,
                    coverKey = "hero",
                    createdAt = now
                )
            )
        )

        dao.insertShifts(
            listOf(
                ShiftEntity(
                    memberName = "علی احمدی",
                    memberPhone = "09125678901",
                    dateFa = "چهارشنبه ۳ دی ۱۴۰۵",
                    period = ShiftPeriod.MORNING.name,
                    postName = "پست نگهبانی ورودی",
                    status = ShiftStatus.COMPLETED.name,
                    notes = "تحویل به‌موقع و بدون مورد خاص",
                    createdAt = now - 3000
                ),
                ShiftEntity(
                    memberName = "مهدی محمدی",
                    memberPhone = "09126789012",
                    dateFa = "چهارشنبه ۳ دی ۱۴۰۵",
                    period = ShiftPeriod.EVENING.name,
                    postName = "گشت رضویون محله",
                    status = ShiftStatus.SCHEDULED.name,
                    notes = "هماهنگی با سرگروه قبل از حرکت",
                    createdAt = now - 2000
                ),
                ShiftEntity(
                    memberName = "حسین کریمی",
                    memberPhone = "09123456789",
                    dateFa = "پنجشنبه ۴ دی ۱۴۰۵",
                    period = ShiftPeriod.NIGHT.name,
                    postName = "نگهبانی داخلی پایگاه",
                    status = ShiftStatus.SCHEDULED.name,
                    notes = "بررسی سیستم روشنایی و امنیت درها",
                    createdAt = now - 1000
                )
            )
        )

        dao.insertNotices(
            listOf(
                NoticeEntity(
                    title = "فراخوان مشارکت در اردوی جهادی پایان هفته",
                    body = "از تمامی برادران و اعضای فعال دعوت می‌شود جهت آماده‌سازی و توزیع بسته‌های معیشتی، روز جمعه رأس ساعت ۸ صبح در حیاط پایگاه حضور به هم رسانند.",
                    priority = NoticePriority.URGENT.name,
                    author = "فرمانده پایگاه",
                    dateFa = "۱۴۰۵/۱۰/۰۱",
                    pinned = true,
                    read = false,
                    createdAt = now - 3000
                ),
                NoticeEntity(
                    title = "برگزاری جلسه هماهنگی شورای پایگاه",
                    body = "جلسه ماهانه شورای پایگاه برای بررسی تقویم فرهنگی زمستان و برنامه‌ریزی کشیک‌های دی‌ماه روز سه‌شنبه بعد از نماز مغرب برگزار خواهد شد.",
                    priority = NoticePriority.IMPORTANT.name,
                    author = "مسئول فرهنگی",
                    dateFa = "۱۴۰۵/۱۰/۰۱",
                    pinned = false,
                    read = false,
                    createdAt = now - 2000
                ),
                NoticeEntity(
                    title = "تکمیل پرونده و به‌روزرسانی شماره تماس اعضا",
                    body = "اعضای محترم که شماره تماس یا وضعیت عضویت آن‌ها تغییر کرده است، لطفاً اطلاعات خود را در بخش اعضا بررسی و به‌روزرسانی نمایند.",
                    priority = NoticePriority.NORMAL.name,
                    author = "واحد نیروی انسانی",
                    dateFa = "۱۴۰۵/۰۹/۲۹",
                    pinned = false,
                    read = true,
                    createdAt = now - 1000
                )
            )
        )
    }

    // Members CRUD
    suspend fun saveMember(member: MemberEntity): RepoResult<MemberEntity> = withContext(Dispatchers.IO) {
        val withAddress = if (member.accessAddress.isBlank()) {
            member.copy(accessAddress = generateUniqueAccessAddress())
        } else member

        var cloudErr: String? = null
        val remote = api
        val saved = if (remote != null) {
            try {
                if (withAddress.id == 0L) {
                    remote.createMember(withAddress.toDto(includeId = false)).firstOrNull()?.toEntity() ?: withAddress
                } else {
                    remote.updateMember("eq.${withAddress.id}", withAddress.toDto(includeId = false)).firstOrNull()?.toEntity() ?: withAddress
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                cloudErr = friendlyNetworkError(e)
                withAddress
            }
        } else withAddress

        val localSaved = if (saved.id == 0L) {
            val newId = dao.insertMember(saved)
            saved.copy(id = newId)
        } else {
            dao.insertMember(saved)
            saved
        }
        RepoResult(localSaved, cloudErr)
    }

    suspend fun regenerateMemberAccessAddress(member: MemberEntity): RepoResult<MemberEntity> = withContext(Dispatchers.IO) {
        saveMember(member.copy(accessAddress = generateUniqueAccessAddress()))
    }

    suspend fun deleteMember(member: MemberEntity): String? = withContext(Dispatchers.IO) {
        dao.deleteMember(member)
        val remote = api ?: return@withContext null
        try {
            remote.deleteMember("eq.${member.id}")
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    // Programs CRUD
    suspend fun saveProgram(program: ProgramEntity): String? = withContext(Dispatchers.IO) {
        var cloudErr: String? = null
        val remote = api
        val saved = if (remote != null) {
            try {
                if (program.id == 0L) {
                    remote.createProgram(program.toDto(includeId = false)).firstOrNull()?.toEntity(program.userCheckedIn) ?: program
                } else {
                    remote.updateProgram("eq.${program.id}", program.toDto(includeId = false)).firstOrNull()?.toEntity(program.userCheckedIn) ?: program
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                cloudErr = friendlyNetworkError(e)
                program
            }
        } else program

        dao.insertProgram(saved)
        cloudErr
    }

    suspend fun deleteProgram(program: ProgramEntity): String? = withContext(Dispatchers.IO) {
        dao.deleteRegistrationsForProgram(program.id)
        dao.deleteProgram(program)
        if (program.coverImageUrl.isNotBlank()) {
            SupabaseStorage.deleteImageByUrl(program.coverImageUrl)
        }
        val remote = api ?: return@withContext null
        try {
            remote.deleteProgram("eq.${program.id}")
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    suspend fun registerForProgram(
        program: ProgramEntity,
        memberId: Long,
        memberName: String,
        memberPhone: String,
        memberRank: String
    ): RepoResult<Boolean> = withContext(Dispatchers.IO) {
        val existing = dao.findRegistration(program.id, memberId)
        if (existing != null) {
            return@withContext RepoResult(false, null)
        }
        if (program.registeredCount >= program.capacity) {
            return@withContext RepoResult(false, null)
        }

        val registration = ProgramRegistrationEntity(
            programId = program.id,
            memberId = memberId,
            memberName = memberName,
            memberPhone = memberPhone,
            memberRank = memberRank,
            registeredAt = System.currentTimeMillis()
        )
        val nextCount = (program.registeredCount + 1).coerceAtMost(program.capacity)
        val updatedProgram = program.copy(registeredCount = nextCount, userCheckedIn = true)

        var cloudErr: String? = null
        val remote = api
        val savedReg = if (remote != null) {
            try {
                val created = remote.createRegistration(registration.toDto(includeId = false)).firstOrNull()?.toEntity() ?: registration
                remote.updateProgram("eq.${program.id}", updatedProgram.toDto(includeId = false))
                created
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                cloudErr = friendlyNetworkError(e)
                registration
            }
        } else registration

        dao.insertRegistration(savedReg)
        dao.insertProgram(updatedProgram)
        RepoResult(true, cloudErr)
    }

    suspend fun unregisterFromProgram(
        program: ProgramEntity,
        memberId: Long
    ): RepoResult<Boolean> = withContext(Dispatchers.IO) {
        val existing = dao.findRegistration(program.id, memberId)
        val nextCount = (program.registeredCount - 1).coerceAtLeast(0)
        val updatedProgram = program.copy(registeredCount = nextCount, userCheckedIn = false)

        if (existing != null) {
            dao.deleteRegistration(existing)
        }
        dao.insertProgram(updatedProgram)

        val remote = api ?: return@withContext RepoResult(true, null)
        return@withContext try {
            remote.deleteRegistrationByProgramAndMember("eq.${program.id}", "eq.$memberId")
            remote.updateProgram("eq.${program.id}", updatedProgram.toDto(includeId = false))
            RepoResult(true, null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            RepoResult(true, friendlyNetworkError(e))
        }
    }

    suspend fun getAllNoticesOnce(): List<NoticeEntity> = withContext(Dispatchers.IO) {
        dao.getAllNoticesOnce()
    }

    suspend fun getAllProgramsOnce(): List<ProgramEntity> = withContext(Dispatchers.IO) {
        dao.getAllProgramsOnce()
    }

    suspend fun getAllRegistrationsOnce(): List<ProgramRegistrationEntity> = withContext(Dispatchers.IO) {
        dao.getAllRegistrationsOnce()
    }

    suspend fun getAllMembersOnce(): List<MemberEntity> = withContext(Dispatchers.IO) {
        dao.getAllMembersOnce()
    }

    suspend fun uploadProgramCoverImage(context: Context, uri: Uri): StorageUploadResult {
        return SupabaseStorage.uploadImage(context, uri, folder = "programs")
    }

    suspend fun deleteStorageImageIfUnused(url: String?) {
        SupabaseStorage.deleteImageByUrl(url)
    }

    // Shifts CRUD
    suspend fun saveShift(shift: ShiftEntity): String? = withContext(Dispatchers.IO) {
        var cloudErr: String? = null
        val remote = api
        val saved = if (remote != null) {
            try {
                if (shift.id == 0L) {
                    remote.createShift(shift.toDto(includeId = false)).firstOrNull()?.toEntity() ?: shift
                } else {
                    remote.updateShift("eq.${shift.id}", shift.toDto(includeId = false)).firstOrNull()?.toEntity() ?: shift
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                cloudErr = friendlyNetworkError(e)
                shift
            }
        } else shift

        dao.insertShift(saved)
        cloudErr
    }

    suspend fun deleteShift(shift: ShiftEntity): String? = withContext(Dispatchers.IO) {
        dao.deleteShift(shift)
        val remote = api ?: return@withContext null
        try {
            remote.deleteShift("eq.${shift.id}")
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    // Notices CRUD
    suspend fun saveNotice(notice: NoticeEntity): String? = withContext(Dispatchers.IO) {
        var cloudErr: String? = null
        val remote = api
        val saved = if (remote != null) {
            try {
                if (notice.id == 0L) {
                    remote.createNotice(notice.toDto(includeId = false)).firstOrNull()?.toEntity() ?: notice
                } else {
                    remote.updateNotice("eq.${notice.id}", notice.toDto(includeId = false)).firstOrNull()?.toEntity() ?: notice
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                cloudErr = friendlyNetworkError(e)
                notice
            }
        } else notice

        dao.insertNotice(saved)
        cloudErr
    }

    suspend fun deleteNotice(notice: NoticeEntity): String? = withContext(Dispatchers.IO) {
        dao.deleteNotice(notice)
        val remote = api ?: return@withContext null
        try {
            remote.deleteNotice("eq.${notice.id}")
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    // Profile
    suspend fun saveProfile(profile: BaseProfileEntity): String? = withContext(Dispatchers.IO) {
        val existing = dao.getProfileOnce()
        val merged = profile.copy(
            adminPasswordSalt = if (profile.adminPasswordSalt.isBlank()) existing?.adminPasswordSalt ?: "" else profile.adminPasswordSalt,
            adminPasswordHash = if (profile.adminPasswordHash.isBlank()) existing?.adminPasswordHash ?: "" else profile.adminPasswordHash
        )
        dao.upsertProfile(merged)
        pushProfileSafely(merged)
    }

    private suspend fun pushProfileSafely(profile: BaseProfileEntity): String? = withContext(Dispatchers.IO) {
        val remote = api ?: return@withContext null
        try {
            remote.upsertProfile(profile.toDto())
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            friendlyNetworkError(e)
        }
    }

    suspend fun uploadHeroImage(context: Context, uri: Uri): StorageUploadResult = withContext(Dispatchers.IO) {
        val uploadResult = SupabaseStorage.uploadImage(context, uri, folder = "hero")
        if (uploadResult is StorageUploadResult.Success) {
            val current = dao.getProfileOnce() ?: BaseProfileEntity()
            val oldUrl = current.heroImageUrl
            val updated = current.copy(heroImageUrl = uploadResult.publicUrl)
            dao.upsertProfile(updated)
            val profileErr = pushProfileSafely(updated)
            if (oldUrl.isNotBlank() && oldUrl != uploadResult.publicUrl) {
                SupabaseStorage.deleteImageByUrl(oldUrl)
            }
            if (profileErr != null) {
                return@withContext StorageUploadResult.Error("تصویر آپلود شد اما ثبت نشانی در دیتابیس ناموفق بود: $profileErr")
            }
        }
        uploadResult
    }

    suspend fun removeHeroImage(): String? = withContext(Dispatchers.IO) {
        val current = dao.getProfileOnce() ?: return@withContext null
        val oldUrl = current.heroImageUrl
        val updated = current.copy(heroImageUrl = "")
        dao.upsertProfile(updated)
        if (oldUrl.isNotBlank()) {
            SupabaseStorage.deleteImageByUrl(oldUrl)
        }
        pushProfileSafely(updated)
    }
}
