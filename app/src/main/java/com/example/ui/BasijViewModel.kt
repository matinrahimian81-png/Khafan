package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceStatus
import com.example.data.BaseProfileEntity
import com.example.data.BasijRepository
import com.example.data.CloudSyncResult
import com.example.data.MemberEntity
import com.example.data.MemberRank
import com.example.data.NoticeEntity
import com.example.data.NoticePriority
import com.example.data.ProgramCategory
import com.example.data.ProgramEntity
import com.example.data.ProgramRegistrationEntity
import com.example.data.RolePermissions
import com.example.data.SavedSession
import com.example.data.SessionManager
import com.example.data.ShiftEntity
import com.example.data.ShiftStatus
import com.example.data.StorageUploadResult
import com.example.data.attendanceStatusOf
import com.example.data.memberRankOf
import com.example.data.shiftStatusOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppDestination(val route: String, val labelFa: String) {
    HOME("home", "خانه"),
    MEMBERS("members", "اعضا"),
    PROGRAMS("programs", "برنامه‌ها"),
    NOTICES("notices", "اطلاعیه‌ها")
}

sealed interface UserSession {
    data object Entry : UserSession
    data object Admin : UserSession
    data class Member(
        val memberId: Long,
        val accessAddress: String = "",
        val enteredFromAdmin: Boolean = false
    ) : UserSession
}

data class CloudStatusUi(
    val isConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val lastMessage: String? = null,
    val isError: Boolean = false
)

data class BasijUiState(
    val isLoading: Boolean = true,
    val profile: BaseProfileEntity = BaseProfileEntity(),
    val members: List<MemberEntity> = emptyList(),
    val programs: List<ProgramEntity> = emptyList(),
    val registrations: List<ProgramRegistrationEntity> = emptyList(),
    val shifts: List<ShiftEntity> = emptyList(),
    val notices: List<NoticeEntity> = emptyList()
) {
    val activeMembersCount: Int
        get() = members.count {
            it.attendanceStatus == AttendanceStatus.PRESENT.name
        }
    val unreadNoticesCount: Int
        get() = notices.count { !it.read }
    val pendingShiftsCount: Int
        get() = shifts.count { it.status == ShiftStatus.SCHEDULED.name }

    fun participantsForProgram(programId: Long): List<ProgramRegistrationEntity> =
        registrations.filter { it.programId == programId }

    fun isUserRegistered(programId: Long, memberId: Long): Boolean =
        registrations.any { it.programId == programId && it.memberId == memberId }
}

private data class CoreLists(
    val profile: BaseProfileEntity,
    val members: List<MemberEntity>,
    val programs: List<ProgramEntity>,
    val shifts: List<ShiftEntity>,
    val notices: List<NoticeEntity>
)

class BasijViewModel(
    private val repository: BasijRepository,
    private val sessionManager: SessionManager,
    private val notificationHelper: NotificationHelper,
    private val onNotificationsToggleChanged: (Boolean) -> Unit = {},
    private val onInstantNotificationsToggleChanged: (Boolean) -> Unit = {},
    private val onSessionActiveChanged: (Boolean) -> Unit = {}
) : ViewModel() {

    private var liveSyncJob: Job? = null
    private var lastSyncHealthy: Boolean = true
    private var isAppForeground: Boolean = false

    private val _session = MutableStateFlow<UserSession>(restoreInitialSession())
    val session: StateFlow<UserSession> = _session.asStateFlow()

    private val _initialSyncFinished = MutableStateFlow(!repository.isCloudConfigured)
    val initialSyncFinished: StateFlow<Boolean> = _initialSyncFinished.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(sessionManager.isNotificationsEnabled())
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _instantNotificationsEnabled = MutableStateFlow(sessionManager.isInstantNotificationsEnabled())
    val instantNotificationsEnabled: StateFlow<Boolean> = _instantNotificationsEnabled.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _cloudStatus = MutableStateFlow(CloudStatusUi(isConfigured = repository.isCloudConfigured))
    val cloudStatus: StateFlow<CloudStatusUi> = _cloudStatus.asStateFlow()

    private val _isUploadingHeroImage = MutableStateFlow(false)
    val isUploadingHeroImage: StateFlow<Boolean> = _isUploadingHeroImage.asStateFlow()

    private val _selectedDestination = MutableStateFlow(AppDestination.HOME)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _programsTabIndex = MutableStateFlow(0)
    val programsTabIndex: StateFlow<Int> = _programsTabIndex.asStateFlow()

    private val _memberSearch = MutableStateFlow("")
    val memberSearch: StateFlow<String> = _memberSearch.asStateFlow()

    private val _memberRankFilter = MutableStateFlow<MemberRank?>(null)
    val memberRankFilter: StateFlow<MemberRank?> = _memberRankFilter.asStateFlow()

    private val _programCategoryFilter = MutableStateFlow<ProgramCategory?>(null)
    val programCategoryFilter: StateFlow<ProgramCategory?> = _programCategoryFilter.asStateFlow()

    private val _noticePriorityFilter = MutableStateFlow<NoticePriority?>(null)
    val noticePriorityFilter: StateFlow<NoticePriority?> = _noticePriorityFilter.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _showAddMemberSheet = MutableStateFlow(false)
    val showAddMemberSheet: StateFlow<Boolean> = _showAddMemberSheet.asStateFlow()

    private val _showAddProgramSheet = MutableStateFlow(false)
    val showAddProgramSheet: StateFlow<Boolean> = _showAddProgramSheet.asStateFlow()

    private val _showAddShiftSheet = MutableStateFlow(false)
    val showAddShiftSheet: StateFlow<Boolean> = _showAddShiftSheet.asStateFlow()

    private val _showAddNoticeSheet = MutableStateFlow(false)
    val showAddNoticeSheet: StateFlow<Boolean> = _showAddNoticeSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val coreListsFlow = combine(
        repository.profile,
        repository.members,
        repository.programs,
        repository.shifts,
        repository.notices
    ) { profile, members, programs, shifts, notices ->
        CoreLists(
            profile = profile ?: BaseProfileEntity(),
            members = members,
            programs = programs,
            shifts = shifts,
            notices = notices
        )
    }

    val uiState: StateFlow<BasijUiState> = combine(
        coreListsFlow,
        repository.registrations
    ) { core, registrations ->
        BasijUiState(
            isLoading = false,
            profile = core.profile,
            members = core.members,
            programs = core.programs,
            registrations = registrations,
            shifts = core.shifts,
            notices = core.notices
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BasijUiState()
    )

    private fun restoreInitialSession(): UserSession {
        return when (val saved = sessionManager.loadSession()) {
            SavedSession.None -> UserSession.Entry
            SavedSession.Admin -> UserSession.Admin
            is SavedSession.Member -> UserSession.Member(
                memberId = saved.memberId,
                accessAddress = saved.accessAddress,
                enteredFromAdmin = saved.enteredFromAdmin
            )
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
            initializeNotificationBaselineIfNeeded()
            if (repository.isCloudConfigured) {
                syncWithCloud(silent = true)
            } else {
                _initialSyncFinished.value = true
                _cloudStatus.value = CloudStatusUi(
                    isConfigured = false,
                    isSyncing = false,
                    lastMessage = "فایل supabase_config.properties تنظیم نشده است؛ برنامه فعلاً محلی کار می‌کند.",
                    isError = false
                )
            }
        }
    }

    private suspend fun initializeNotificationBaselineIfNeeded() {
        if (!sessionManager.hasBaselineNotificationSnapshot()) {
            val notices = repository.getAllNoticesOnce()
            val programs = repository.getAllProgramsOnce()
            val registrations = repository.getAllRegistrationsOnce()
            sessionManager.addNotifiedNoticeIds(notices.map { it.id })
            sessionManager.addNotifiedProgramIds(programs.map { it.id })
            sessionManager.addNotifiedRegistrationIds(registrations.map { it.id })
            sessionManager.markBaselineNotificationSnapshotDone()
        }
    }

    private suspend fun notifyNewSyncedItemsIfEnabled() {
        val notices = repository.getAllNoticesOnce()
        val programs = repository.getAllProgramsOnce()
        val registrations = repository.getAllRegistrationsOnce()

        if (!sessionManager.hasBaselineNotificationSnapshot()) {
            sessionManager.addNotifiedNoticeIds(notices.map { it.id })
            sessionManager.addNotifiedProgramIds(programs.map { it.id })
            sessionManager.addNotifiedRegistrationIds(registrations.map { it.id })
            sessionManager.markBaselineNotificationSnapshotDone()
            return
        }

        val knownNotices = sessionManager.getNotifiedNoticeIds()
        val knownPrograms = sessionManager.getNotifiedProgramIds()
        val knownRegistrations = sessionManager.getNotifiedRegistrationIds()

        val newNotices = notices.filter { it.id > 0L && !knownNotices.contains(it.id) }
        val newPrograms = programs.filter { it.id > 0L && !knownPrograms.contains(it.id) }
        val newRegistrations = registrations.filter { it.id > 0L && !knownRegistrations.contains(it.id) }

        if (_notificationsEnabled.value && _session.value != UserSession.Entry) {
            newNotices.take(3).forEach { notice ->
                notificationHelper.notifyNewNotice(
                    id = notice.id,
                    title = notice.title,
                    body = notice.body,
                    isUrgent = notice.priority == NoticePriority.URGENT.name
                )
            }
            newPrograms.take(3).forEach { program ->
                notificationHelper.notifyNewProgram(
                    id = program.id,
                    title = program.title,
                    dateFa = program.dateFa,
                    location = program.location
                )
            }
            val currentPerms = currentPermissions()
            if (currentPerms.canViewParticipants) {
                val currentMemberId = when (val s = _session.value) {
                    UserSession.Admin -> 0L
                    is UserSession.Member -> resolveMember(s, uiState.value.members)?.id ?: -1L
                    UserSession.Entry -> -1L
                }
                val programsById = programs.associateBy { it.id }
                newRegistrations
                    .filter { it.memberId != currentMemberId }
                    .take(3)
                    .forEach { reg ->
                        val title = programsById[reg.programId]?.title ?: "برنامه پایگاه"
                        notificationHelper.notifyParticipantJoined(
                            programId = reg.programId,
                            programTitle = title,
                            participantName = reg.memberName
                        )
                    }
            }
        }

        sessionManager.addNotifiedNoticeIds(newNotices.map { it.id })
        sessionManager.addNotifiedProgramIds(newPrograms.map { it.id })
        sessionManager.addNotifiedRegistrationIds(newRegistrations.map { it.id })
    }

    fun setAppForeground(foreground: Boolean) {
        if (isAppForeground == foreground) return
        isAppForeground = foreground
        if (foreground) {
            startLiveSyncLoop()
        } else {
            liveSyncJob?.cancel()
            liveSyncJob = null
        }
    }

    private fun startLiveSyncLoop() {
        if (!repository.isCloudConfigured) return
        liveSyncJob?.cancel()
        liveSyncJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                performSyncInternal(silent = true)
                val waitMs = if (lastSyncHealthy) LIVE_POLL_INTERVAL_MS else ERROR_BACKOFF_INTERVAL_MS
                delay(waitMs)
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        sessionManager.setNotificationsEnabled(enabled)
        onNotificationsToggleChanged(enabled)
        viewModelScope.launch {
            _messages.emit(if (enabled) "اعلان‌های برنامه (حتی در پس‌زمینه) فعال شد" else "اعلان‌های برنامه غیرفعال شد")
        }
    }

    fun setInstantNotificationsEnabled(enabled: Boolean) {
        _instantNotificationsEnabled.value = enabled
        sessionManager.setInstantNotificationsEnabled(enabled)
        onInstantNotificationsToggleChanged(enabled)
        viewModelScope.launch {
            _messages.emit(
                if (enabled) "دریافت لحظه‌ای اعلان‌ها در پس‌زمینه فعال شد"
                else "دریافت لحظه‌ای متوقف شد؛ بررسی دوره‌ای فعال می‌ماند"
            )
        }
    }

    fun currentPermissions(): RolePermissions {
        return resolvePermissions(_session.value, uiState.value.members)
    }

    fun resolvePermissions(session: UserSession, members: List<MemberEntity>): RolePermissions {
        return when (session) {
            UserSession.Entry -> RolePermissions()
            UserSession.Admin -> RolePermissions.Admin
            is UserSession.Member -> {
                val member = resolveMember(session, members) ?: return RolePermissions()
                RolePermissions.forRank(memberRankOf(member.rank))
            }
        }
    }

    fun resolveMember(session: UserSession.Member, members: List<MemberEntity>): MemberEntity? {
        return members.firstOrNull { it.id == session.memberId }
            ?: if (session.accessAddress.isNotBlank()) {
                members.firstOrNull { it.accessAddress.equals(session.accessAddress, ignoreCase = true) }
            } else null
    }

    private suspend fun requirePermission(check: (RolePermissions) -> Boolean): Boolean {
        val perms = currentPermissions()
        if (!check(perms)) {
            _messages.emit("سطح دسترسی رده شما مجاز به انجام این عملیات نیست.")
            return false
        }
        return true
    }

    fun syncWithCloud(silent: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            performSyncInternal(silent)
        }
    }

    private suspend fun performSyncInternal(silent: Boolean) {
        if (!silent) {
            _cloudStatus.value = _cloudStatus.value.copy(
                isConfigured = repository.isCloudConfigured,
                isSyncing = true,
                isError = false
            )
        }
        when (val result = repository.syncFromCloud()) {
            CloudSyncResult.NotConfigured -> {
                lastSyncHealthy = false
                val msg = "تنظیمات Supabase در فایل supabase_config.properties یافت نشد."
                _cloudStatus.value = CloudStatusUi(
                    isConfigured = false,
                    isSyncing = false,
                    lastMessage = msg,
                    isError = false
                )
                if (!silent) _messages.emit(msg)
            }
            is CloudSyncResult.Synced -> {
                lastSyncHealthy = true
                notifyNewSyncedItemsIfEnabled()
                if (!silent || !_initialSyncFinished.value || _cloudStatus.value.isError) {
                    _cloudStatus.value = CloudStatusUi(
                        isConfigured = true,
                        isSyncing = false,
                        lastMessage = result.message,
                        isError = false
                    )
                }
                if (!silent) _messages.emit(result.message)
            }
            is CloudSyncResult.Error -> {
                lastSyncHealthy = false
                _cloudStatus.value = CloudStatusUi(
                    isConfigured = true,
                    isSyncing = false,
                    lastMessage = result.message,
                    isError = true
                )
                if (!silent) _messages.emit(result.message)
            }
        }
        _initialSyncFinished.value = true
    }

    private suspend fun handleCloudError(cloudError: String?, successMessage: String? = null) {
        if (cloudError != null) {
            _cloudStatus.value = _cloudStatus.value.copy(
                isConfigured = repository.isCloudConfigured,
                isSyncing = false,
                lastMessage = cloudError,
                isError = true
            )
            val prefix = if (successMessage != null) "$successMessage • " else ""
            _messages.emit("${prefix}خطای همگام‌سازی Supabase: $cloudError")
        } else {
            if (repository.isCloudConfigured && _cloudStatus.value.isError) {
                _cloudStatus.value = _cloudStatus.value.copy(
                    isError = false,
                    lastMessage = "متصل به Supabase"
                )
            }
            successMessage?.let { _messages.emit(it) }
        }
    }

    // Auth / Session Actions
    fun clearAuthError() {
        _authError.value = null
    }

    fun loginAsAdmin(password: String) {
        if (password.isBlank()) {
            _authError.value = "لطفاً رمز عبور مدیریت را وارد کنید."
            return
        }
        viewModelScope.launch {
            repository.ensureSeeded()
            val ok = repository.verifyAdminPassword(password)
            if (ok) {
                _authError.value = null
                _selectedDestination.value = AppDestination.HOME
                sessionManager.saveAdminSession()
                _session.value = UserSession.Admin
                onSessionActiveChanged(true)
                _messages.emit("با موفقیت وارد پنل مدیریت شدید")
            } else {
                _authError.value = "رمز عبور مدیریت اشتباه است."
            }
        }
    }

    fun loginAsMemberByAddress(rawAddress: String) {
        if (rawAddress.isBlank()) {
            _authError.value = "لطفاً نشانی ورود اختصاصی عضو را وارد کنید."
            return
        }
        viewModelScope.launch {
            repository.ensureSeeded()
            val member = repository.findMemberByAddress(rawAddress)
            if (member != null) {
                _authError.value = null
                sessionManager.saveMemberSession(
                    memberId = member.id,
                    accessAddress = member.accessAddress,
                    enteredFromAdmin = false
                )
                _session.value = UserSession.Member(
                    memberId = member.id,
                    accessAddress = member.accessAddress,
                    enteredFromAdmin = false
                )
                onSessionActiveChanged(true)
                _messages.emit("خوش آمدید، ${member.fullName}")
            } else {
                _authError.value = "عضوی با این نشانی ورود یافت نشد. نشانی را بررسی کنید."
            }
        }
    }

    fun openMemberPanelFromAdmin(member: MemberEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            _authError.value = null
            sessionManager.saveMemberSession(
                memberId = member.id,
                accessAddress = member.accessAddress,
                enteredFromAdmin = true
            )
            _session.value = UserSession.Member(
                memberId = member.id,
                accessAddress = member.accessAddress,
                enteredFromAdmin = true
            )
            _messages.emit("پیش‌نمایش پنل کاربری: ${member.fullName}")
        }
    }

    fun returnToAdminFromPreview() {
        sessionManager.saveAdminSession()
        _session.value = UserSession.Admin
    }

    fun logout() {
        _authError.value = null
        _showSettingsSheet.value = false
        _showAddMemberSheet.value = false
        _showAddProgramSheet.value = false
        _showAddShiftSheet.value = false
        _showAddNoticeSheet.value = false
        sessionManager.clearSession()
        _session.value = UserSession.Entry
        onSessionActiveChanged(false)
    }

    fun handleDeepLink(rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        if (!rawUri.lowercase().startsWith("basij://member/")) return
        loginAsMemberByAddress(rawUri)
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String, confirmPassword: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageBaseSettings }) {
                onResult(false, "فقط مدیریت کل اجازه تغییر رمز را دارد.")
                return@launch
            }
            if (newPassword.trim().length < 4) {
                onResult(false, "رمز جدید باید حداقل ۴ کاراکتر باشد.")
                return@launch
            }
            if (newPassword != confirmPassword) {
                onResult(false, "تکرار رمز جدید مطابقت ندارد.")
                return@launch
            }
            val valid = repository.verifyAdminPassword(currentPassword)
            if (!valid) {
                onResult(false, "رمز عبور فعلی اشتباه است.")
                return@launch
            }
            val cloudError = repository.updateAdminPassword(newPassword)
            if (cloudError == null) {
                _messages.emit("رمز عبور مدیریت با موفقیت تغییر یافت")
                onResult(true, "رمز عبور با موفقیت تغییر یافت")
            } else {
                handleCloudError(cloudError, "رمز عبور به‌صورت محلی تغییر یافت")
                onResult(true, "رمز عبور محلی تغییر یافت؛ همگام‌سازی ناموفق بود")
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun navigateToShifts() {
        _programsTabIndex.value = 1
        _selectedDestination.value = AppDestination.PROGRAMS
    }

    fun setProgramsTabIndex(index: Int) {
        _programsTabIndex.value = index
    }

    fun setMemberSearch(query: String) {
        _memberSearch.value = query
    }

    fun setMemberRankFilter(rank: MemberRank?) {
        _memberRankFilter.value = rank
    }

    fun setProgramCategoryFilter(category: ProgramCategory?) {
        _programCategoryFilter.value = category
    }

    fun setNoticePriorityFilter(priority: NoticePriority?) {
        _noticePriorityFilter.value = priority
    }

    fun setShowAddMemberSheet(show: Boolean) { _showAddMemberSheet.value = show }
    fun setShowAddProgramSheet(show: Boolean) { _showAddProgramSheet.value = show }
    fun setShowAddShiftSheet(show: Boolean) { _showAddShiftSheet.value = show }
    fun setShowAddNoticeSheet(show: Boolean) { _showAddNoticeSheet.value = show }
    fun setShowSettingsSheet(show: Boolean) { _showSettingsSheet.value = show }

    // Member Actions (Admin & Commander)
    fun saveMember(member: MemberEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageMembers }) return@launch
            val result = repository.saveMember(member)
            val msg = if (member.id == 0L) "عضو ثبت شد • نشانی: ${result.value.accessAddress}"
            else "اطلاعات عضو به‌روزرسانی شد"
            handleCloudError(result.cloudError, msg)
        }
    }

    fun regenerateMemberAddress(member: MemberEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageMembers }) return@launch
            val result = repository.regenerateMemberAccessAddress(member)
            handleCloudError(result.cloudError, "نشانی ورود جدید ساخته شد: ${result.value.accessAddress}")
        }
    }

    fun cycleMemberAttendance(member: MemberEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageMembers }) return@launch
            val current = attendanceStatusOf(member.attendanceStatus)
            val next = when (current) {
                AttendanceStatus.PRESENT -> AttendanceStatus.EXCUSED
                AttendanceStatus.EXCUSED -> AttendanceStatus.ABSENT
                AttendanceStatus.ABSENT -> AttendanceStatus.PRESENT
            }
            val result = repository.saveMember(member.copy(attendanceStatus = next.name))
            handleCloudError(result.cloudError, "وضعیت حضور ${member.fullName}: ${next.labelFa}")
        }
    }

    fun deleteMember(member: MemberEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canDeleteMembers }) return@launch
            val cloudErr = repository.deleteMember(member)
            handleCloudError(cloudErr, "عضو حذف شد")
        }
    }

    // Program Actions (Admin, Commander, Council)
    fun saveProgram(program: ProgramEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManagePrograms }) return@launch
            val isNew = program.id == 0L
            val cloudErr = repository.saveProgram(program)
            if (isNew && _notificationsEnabled.value) {
                notificationHelper.notifyNewProgram(
                    id = System.currentTimeMillis() and 0x7FFF,
                    title = program.title,
                    dateFa = program.dateFa,
                    location = program.location
                )
            }
            handleCloudError(cloudErr, if (isNew) "برنامه جدید ثبت شد" else "برنامه ویرایش شد")
        }
    }

    fun toggleProgramCheckIn(program: ProgramEntity) {
        val currentSession = _session.value
        val state = uiState.value
        val (memberId, memberName, memberPhone, memberRank) = when (currentSession) {
            UserSession.Entry -> return
            UserSession.Admin -> Quadruple(
                0L,
                "مدیریت پایگاه",
                state.profile.phoneNumber,
                "ADMIN"
            )
            is UserSession.Member -> {
                val member = resolveMember(currentSession, state.members) ?: return
                Quadruple(member.id, member.fullName, member.phoneNumber, member.rank)
            }
        }

        val alreadyRegistered = state.isUserRegistered(program.id, memberId)
        if (!alreadyRegistered && program.registeredCount >= program.capacity) {
            viewModelScope.launch {
                _messages.emit("ظرفیت این برنامه تکمیل شده است (${program.registeredCount} از ${program.capacity} نفر)")
            }
            return
        }

        viewModelScope.launch {
            if (!alreadyRegistered) {
                val result = repository.registerForProgram(
                    program = program,
                    memberId = memberId,
                    memberName = memberName,
                    memberPhone = memberPhone,
                    memberRank = memberRank
                )
                val nextCount = (program.registeredCount + 1).coerceAtMost(program.capacity)
                handleCloudError(result.cloudError, "حضور شما ثبت شد ($nextCount از ${program.capacity} نفر)")
            } else {
                val result = repository.unregisterFromProgram(program = program, memberId = memberId)
                val nextCount = (program.registeredCount - 1).coerceAtLeast(0)
                handleCloudError(result.cloudError, "ثبت حضور لغو شد ($nextCount از ${program.capacity} نفر)")
            }
        }
    }

    fun deleteProgram(program: ProgramEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManagePrograms }) return@launch
            val cloudErr = repository.deleteProgram(program)
            handleCloudError(cloudErr, "برنامه حذف شد")
        }
    }

    // Shift Actions (Admin, Commander, Council)
    fun saveShift(shift: ShiftEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageShifts }) return@launch
            val cloudErr = repository.saveShift(shift)
            handleCloudError(cloudErr, if (shift.id == 0L) "کشیک جدید ثبت شد" else "کشیک به‌روزرسانی شد")
        }
    }

    fun cycleShiftStatus(shift: ShiftEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageShifts }) return@launch
            val current = shiftStatusOf(shift.status)
            val next = when (current) {
                ShiftStatus.SCHEDULED -> ShiftStatus.COMPLETED
                ShiftStatus.COMPLETED -> ShiftStatus.ABSENT
                ShiftStatus.ABSENT -> ShiftStatus.SCHEDULED
            }
            val cloudErr = repository.saveShift(shift.copy(status = next.name))
            handleCloudError(cloudErr, "وضعیت کشیک: ${next.labelFa}")
        }
    }

    fun deleteShift(shift: ShiftEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageShifts }) return@launch
            val cloudErr = repository.deleteShift(shift)
            handleCloudError(cloudErr, "کشیک حذف شد")
        }
    }

    // Notice Actions (Admin, Commander, Council)
    fun saveNotice(notice: NoticeEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageNotices }) return@launch
            val isNew = notice.id == 0L
            val cloudErr = repository.saveNotice(notice)
            if (isNew && _notificationsEnabled.value) {
                notificationHelper.notifyNewNotice(
                    id = System.currentTimeMillis() and 0x7FFF,
                    title = notice.title,
                    body = notice.body,
                    isUrgent = notice.priority == NoticePriority.URGENT.name
                )
            }
            handleCloudError(cloudErr, if (isNew) "اطلاعیه منتشر شد" else "اطلاعیه ویرایش شد")
        }
    }

    fun toggleNoticePinned(notice: NoticeEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageNotices }) return@launch
            val cloudErr = repository.saveNotice(notice.copy(pinned = !notice.pinned))
            handleCloudError(cloudErr, if (!notice.pinned) "اطلاعیه سنجاق شد" else "سنجاق برداشته شد")
        }
    }

    fun markNoticeRead(notice: NoticeEntity) {
        if (notice.read) return
        viewModelScope.launch {
            val cloudErr = repository.saveNotice(notice.copy(read = true))
            if (cloudErr != null) {
                handleCloudError(cloudErr, null)
            }
        }
    }

    fun deleteNotice(notice: NoticeEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageNotices }) return@launch
            val cloudErr = repository.deleteNotice(notice)
            handleCloudError(cloudErr, "اطلاعیه حذف شد")
        }
    }

    // Media Upload Actions
    fun uploadHeroImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageBaseSettings }) return@launch
            if (_isUploadingHeroImage.value) return@launch
            _isUploadingHeroImage.value = true
            when (val result = repository.uploadHeroImage(context.applicationContext, uri)) {
                is StorageUploadResult.Success -> {
                    _messages.emit("تصویر بنر اصلی در Supabase ذخیره و به‌روزرسانی شد")
                }
                is StorageUploadResult.Error -> {
                    handleCloudError(result.message, null)
                }
            }
            _isUploadingHeroImage.value = false
        }
    }

    fun removeHeroImage() {
        viewModelScope.launch {
            if (!requirePermission { it.canManageBaseSettings }) return@launch
            _isUploadingHeroImage.value = true
            val cloudErr = repository.removeHeroImage()
            handleCloudError(cloudErr, "تصویر بنر به حالت پیش‌فرض بازگشت")
            _isUploadingHeroImage.value = false
        }
    }

    fun uploadProgramCoverImage(
        context: Context,
        uri: Uri,
        onResult: (StorageUploadResult) -> Unit
    ) {
        viewModelScope.launch {
            if (!requirePermission { it.canManagePrograms }) return@launch
            val result = repository.uploadProgramCoverImage(context.applicationContext, uri)
            if (result is StorageUploadResult.Error) {
                _messages.emit(result.message)
            } else {
                _messages.emit("تصویر برنامه در Supabase آپلود شد؛ برای ثبت نهایی دکمه ذخیره را بزنید")
            }
            onResult(result)
        }
    }

    fun cleanupUnusedProgramImage(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            if (!currentPermissions().canManagePrograms) return@launch
            repository.deleteStorageImageIfUnused(url)
        }
    }

    // Profile & Settings (Admin only)
    fun saveProfile(profile: BaseProfileEntity) {
        viewModelScope.launch {
            if (!requirePermission { it.canManageBaseSettings }) return@launch
            val cloudErr = repository.saveProfile(profile)
            handleCloudError(cloudErr, "مشخصات پایگاه ذخیره شد")
        }
    }

    fun toggleDarkMode(current: BaseProfileEntity) {
        viewModelScope.launch {
            val cloudErr = repository.saveProfile(current.copy(darkMode = !current.darkMode))
            if (cloudErr != null) {
                handleCloudError(cloudErr, null)
            }
        }
    }

    fun resetSampleData() {
        viewModelScope.launch {
            if (!requirePermission { it.canManageBaseSettings }) return@launch
            sessionManager.resetNotificationHistory()
            val cloudErr = repository.resetToSampleData()
            handleCloudError(cloudErr, "اطلاعات نمونه بازیابی شد")
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private const val LIVE_POLL_INTERVAL_MS = 1_000L
        private const val ERROR_BACKOFF_INTERVAL_MS = 4_000L
    }

    class Factory(
        private val repository: BasijRepository,
        private val sessionManager: SessionManager,
        private val notificationHelper: NotificationHelper,
        private val onNotificationsToggleChanged: (Boolean) -> Unit = {},
        private val onInstantNotificationsToggleChanged: (Boolean) -> Unit = {},
        private val onSessionActiveChanged: (Boolean) -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BasijViewModel(
                repository,
                sessionManager,
                notificationHelper,
                onNotificationsToggleChanged,
                onInstantNotificationsToggleChanged,
                onSessionActiveChanged
            ) as T
        }
    }
}
