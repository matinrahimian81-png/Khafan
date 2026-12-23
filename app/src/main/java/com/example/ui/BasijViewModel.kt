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
import com.example.data.ShiftEntity
import com.example.data.ShiftStatus
import com.example.data.StorageUploadResult
import com.example.data.attendanceStatusOf
import com.example.data.shiftStatusOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
    data class Member(val memberId: Long, val enteredFromAdmin: Boolean = false) : UserSession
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
}

class BasijViewModel(private val repository: BasijRepository) : ViewModel() {

    private val _session = MutableStateFlow<UserSession>(UserSession.Entry)
    val session: StateFlow<UserSession> = _session.asStateFlow()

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

    val uiState: StateFlow<BasijUiState> = combine(
        repository.profile,
        repository.members,
        repository.programs,
        repository.shifts,
        repository.notices
    ) { profile, members, programs, shifts, notices ->
        BasijUiState(
            isLoading = false,
            profile = profile ?: BaseProfileEntity(),
            members = members,
            programs = programs,
            shifts = shifts,
            notices = notices
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BasijUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
            if (repository.isCloudConfigured) {
                syncWithCloud(silent = true)
            } else {
                _cloudStatus.value = CloudStatusUi(
                    isConfigured = false,
                    isSyncing = false,
                    lastMessage = "کلید SUPABASE_API_KEY در پنل Secrets تنظیم نشده است؛ برنامه فعلاً محلی کار می‌کند.",
                    isError = false
                )
            }
        }
    }

    fun syncWithCloud(silent: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            _cloudStatus.value = _cloudStatus.value.copy(
                isConfigured = repository.isCloudConfigured,
                isSyncing = true,
                isError = false
            )
            when (val result = repository.syncFromCloud()) {
                CloudSyncResult.NotConfigured -> {
                    val msg = "کلید SUPABASE_API_KEY در پنل Secrets تنظیم نشده است."
                    _cloudStatus.value = CloudStatusUi(
                        isConfigured = false,
                        isSyncing = false,
                        lastMessage = msg,
                        isError = false
                    )
                    if (!silent) _messages.emit(msg)
                }
                is CloudSyncResult.Synced -> {
                    _cloudStatus.value = CloudStatusUi(
                        isConfigured = true,
                        isSyncing = false,
                        lastMessage = result.message,
                        isError = false
                    )
                    if (!silent) _messages.emit(result.message)
                }
                is CloudSyncResult.Error -> {
                    _cloudStatus.value = CloudStatusUi(
                        isConfigured = true,
                        isSyncing = false,
                        lastMessage = result.message,
                        isError = true
                    )
                    _messages.emit(result.message)
                }
            }
        }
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
                _session.value = UserSession.Admin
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
                _session.value = UserSession.Member(memberId = member.id, enteredFromAdmin = false)
                _messages.emit("خوش آمدید، ${member.fullName}")
            } else {
                _authError.value = "عضوی با این نشانی ورود یافت نشد. نشانی را بررسی کنید."
            }
        }
    }

    fun openMemberPanelFromAdmin(member: MemberEntity) {
        viewModelScope.launch {
            _authError.value = null
            _session.value = UserSession.Member(memberId = member.id, enteredFromAdmin = true)
            _messages.emit("پیش‌نمایش پنل کاربری: ${member.fullName}")
        }
    }

    fun returnToAdminFromPreview() {
        _session.value = UserSession.Admin
    }

    fun logout() {
        _authError.value = null
        _showSettingsSheet.value = false
        _showAddMemberSheet.value = false
        _showAddProgramSheet.value = false
        _showAddShiftSheet.value = false
        _showAddNoticeSheet.value = false
        _session.value = UserSession.Entry
    }

    fun handleDeepLink(rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        if (!rawUri.lowercase().startsWith("basij://member/")) return
        loginAsMemberByAddress(rawUri)
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String, confirmPassword: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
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

    // Member Actions (Admin only)
    fun saveMember(member: MemberEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val result = repository.saveMember(member)
            val msg = if (member.id == 0L) "عضو ثبت شد • نشانی: ${result.value.accessAddress}"
            else "اطلاعات عضو به‌روزرسانی شد"
            handleCloudError(result.cloudError, msg)
        }
    }

    fun regenerateMemberAddress(member: MemberEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val result = repository.regenerateMemberAccessAddress(member)
            handleCloudError(result.cloudError, "نشانی ورود جدید ساخته شد: ${result.value.accessAddress}")
        }
    }

    fun cycleMemberAttendance(member: MemberEntity) {
        if (_session.value != UserSession.Admin) return
        val current = attendanceStatusOf(member.attendanceStatus)
        val next = when (current) {
            AttendanceStatus.PRESENT -> AttendanceStatus.EXCUSED
            AttendanceStatus.EXCUSED -> AttendanceStatus.ABSENT
            AttendanceStatus.ABSENT -> AttendanceStatus.PRESENT
        }
        viewModelScope.launch {
            val result = repository.saveMember(member.copy(attendanceStatus = next.name))
            handleCloudError(result.cloudError, "وضعیت حضور ${member.fullName}: ${next.labelFa}")
        }
    }

    fun deleteMember(member: MemberEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.deleteMember(member)
            handleCloudError(cloudErr, "عضو حذف شد")
        }
    }

    // Program Actions
    fun saveProgram(program: ProgramEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.saveProgram(program)
            handleCloudError(cloudErr, if (program.id == 0L) "برنامه جدید ثبت شد" else "برنامه ویرایش شد")
        }
    }

    fun toggleProgramCheckIn(program: ProgramEntity) {
        val checkedIn = !program.userCheckedIn
        if (checkedIn && program.registeredCount >= program.capacity) {
            viewModelScope.launch {
                _messages.emit("ظرفیت این برنامه تکمیل شده است (${program.registeredCount} از ${program.capacity} نفر)")
            }
            return
        }
        val nextCount = if (checkedIn) {
            (program.registeredCount + 1).coerceAtMost(program.capacity)
        } else {
            (program.registeredCount - 1).coerceAtLeast(0)
        }
        viewModelScope.launch {
            val cloudErr = repository.saveProgram(
                program.copy(userCheckedIn = checkedIn, registeredCount = nextCount)
            )
            val msg = if (checkedIn) "حضور شما ثبت شد ($nextCount از ${program.capacity} نفر)"
            else "ثبت حضور لغو شد ($nextCount از ${program.capacity} نفر)"
            handleCloudError(cloudErr, msg)
        }
    }

    fun deleteProgram(program: ProgramEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.deleteProgram(program)
            handleCloudError(cloudErr, "برنامه حذف شد")
        }
    }

    // Shift Actions
    fun saveShift(shift: ShiftEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.saveShift(shift)
            handleCloudError(cloudErr, if (shift.id == 0L) "کشیک جدید ثبت شد" else "کشیک به‌روزرسانی شد")
        }
    }

    fun cycleShiftStatus(shift: ShiftEntity) {
        if (_session.value != UserSession.Admin) return
        val current = shiftStatusOf(shift.status)
        val next = when (current) {
            ShiftStatus.SCHEDULED -> ShiftStatus.COMPLETED
            ShiftStatus.COMPLETED -> ShiftStatus.ABSENT
            ShiftStatus.ABSENT -> ShiftStatus.SCHEDULED
        }
        viewModelScope.launch {
            val cloudErr = repository.saveShift(shift.copy(status = next.name))
            handleCloudError(cloudErr, "وضعیت کشیک: ${next.labelFa}")
        }
    }

    fun deleteShift(shift: ShiftEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.deleteShift(shift)
            handleCloudError(cloudErr, "کشیک حذف شد")
        }
    }

    // Notice Actions
    fun saveNotice(notice: NoticeEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.saveNotice(notice)
            handleCloudError(cloudErr, if (notice.id == 0L) "اطلاعیه منتشر شد" else "اطلاعیه ویرایش شد")
        }
    }

    fun toggleNoticePinned(notice: NoticeEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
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
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.deleteNotice(notice)
            handleCloudError(cloudErr, "اطلاعیه حذف شد")
        }
    }

    // Media Upload Actions (Admin only)
    fun uploadHeroImage(context: Context, uri: Uri) {
        if (_session.value != UserSession.Admin) return
        if (_isUploadingHeroImage.value) return
        viewModelScope.launch {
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
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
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
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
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
        if (_session.value != UserSession.Admin || url.isBlank()) return
        viewModelScope.launch {
            repository.deleteStorageImageIfUnused(url)
        }
    }

    // Profile & Settings
    fun saveProfile(profile: BaseProfileEntity) {
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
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
        if (_session.value != UserSession.Admin) return
        viewModelScope.launch {
            val cloudErr = repository.resetToSampleData()
            handleCloudError(cloudErr, "اطلاعات نمونه بازیابی شد")
        }
    }

    class Factory(private val repository: BasijRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BasijViewModel(repository) as T
        }
    }
}
