package com.example.worker

import android.content.Context
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.BasijDatabase
import com.example.data.BasijRepository
import com.example.data.CloudSyncResult
import com.example.data.NoticePriority
import com.example.data.RolePermissions
import com.example.data.SavedSession
import com.example.data.SessionManager
import com.example.data.memberRankOf
import com.example.ui.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * Periodically syncs Supabase in the background (even when the app is completely closed)
 * and posts local Android notifications for new notices, programs, and participant sign-ups.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val sessionManager = SessionManager(applicationContext)
        if (!sessionManager.isNotificationsEnabled()) return Result.success()

        val savedSession = sessionManager.loadSession()
        if (savedSession == SavedSession.None) return Result.success()

        val database = BasijDatabase.getInstance(applicationContext)
        val repository = BasijRepository(
            dao = database.basijDao(),
            runInTransaction = { block -> database.withTransaction(block) }
        )

        if (!repository.isCloudConfigured) return Result.success()

        return when (repository.syncFromCloud()) {
            is CloudSyncResult.Synced -> {
                checkAndNotifyNewItems(repository, sessionManager, savedSession)
                Result.success()
            }
            is CloudSyncResult.Error -> Result.retry()
            CloudSyncResult.NotConfigured -> Result.success()
        }
    }

    private suspend fun checkAndNotifyNewItems(
        repository: BasijRepository,
        sessionManager: SessionManager,
        savedSession: SavedSession
    ) {
        val notificationHelper = NotificationHelper(applicationContext)
        val notices = repository.getAllNoticesOnce()
        val programs = repository.getAllProgramsOnce()
        val registrations = repository.getAllRegistrationsOnce()
        val members = repository.getAllMembersOnce()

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

        newNotices.take(4).forEach { notice ->
            notificationHelper.notifyNewNotice(
                id = notice.id,
                title = notice.title,
                body = notice.body,
                isUrgent = notice.priority == NoticePriority.URGENT.name
            )
        }

        newPrograms.take(4).forEach { program ->
            notificationHelper.notifyNewProgram(
                id = program.id,
                title = program.title,
                dateFa = program.dateFa,
                location = program.location
            )
        }

        val (canViewParticipants, currentMemberId) = when (savedSession) {
            SavedSession.Admin -> true to 0L
            is SavedSession.Member -> {
                val activeMember = members.firstOrNull { it.id == savedSession.memberId }
                    ?: if (savedSession.accessAddress.isNotBlank()) {
                        members.firstOrNull { it.accessAddress.equals(savedSession.accessAddress, ignoreCase = true) }
                    } else null
                if (activeMember != null) {
                    val perms = RolePermissions.forRank(memberRankOf(activeMember.rank))
                    perms.canViewParticipants to activeMember.id
                } else {
                    false to -1L
                }
            }
            SavedSession.None -> false to -1L
        }

        if (canViewParticipants) {
            val programsById = programs.associateBy { it.id }
            newRegistrations
                .filter { it.memberId != currentMemberId }
                .take(4)
                .forEach { reg ->
                    val title = programsById[reg.programId]?.title ?: "برنامه پایگاه"
                    notificationHelper.notifyParticipantJoined(
                        programId = reg.programId,
                        programTitle = title,
                        participantName = reg.memberName
                    )
                }
        }

        sessionManager.addNotifiedNoticeIds(newNotices.map { it.id })
        sessionManager.addNotifiedProgramIds(newPrograms.map { it.id })
        sessionManager.addNotifiedRegistrationIds(newRegistrations.map { it.id })
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "p5_background_cloud_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
