package com.example.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.example.data.BasijDatabase
import com.example.data.BasijRepository
import com.example.data.CloudSyncResult
import com.example.data.NoticePriority
import com.example.data.RolePermissions
import com.example.data.SavedSession
import com.example.data.SessionManager
import com.example.data.SupabaseClient
import com.example.data.SupabaseConfig
import com.example.data.memberRankOf
import com.example.ui.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Foreground service maintaining a persistent Supabase Realtime WebSocket connection
 * so new notices, programs, and participant sign-ups notify the user immediately,
 * even when the app is completely closed, and reconnects automatically when internet returns.
 */
class RealtimeNotificationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var sessionManager: SessionManager
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var repository: BasijRepository
    private lateinit var connectivityManager: ConnectivityManager

    private val wsClient: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var activeWebSocket: WebSocket? = null

    @Volatile
    private var isConnected: Boolean = false

    @Volatile
    private var isNetworkAvailable: Boolean = false

    @Volatile
    private var isDestroyedFlag: Boolean = false

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var catchUpJob: Job? = null

    private val refCounter = AtomicInteger(1)
    private val reconnectAttempt = AtomicInteger(0)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            isNetworkAvailable = true
            reconnectAttempt.set(0)
            reconnectJob?.cancel()
            if (!isConnected) {
                connectWebSocket()
            } else {
                triggerCatchUpSync()
            }
        }

        override fun onLost(network: Network) {
            val stillOnline = hasActiveInternet()
            isNetworkAvailable = stillOnline
            if (!stillOnline) {
                reconnectJob?.cancel()
                updateServiceStatus("در انتظار اتصال اینترنت...")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sessionManager = SessionManager(applicationContext)
        notificationHelper = NotificationHelper(applicationContext)
        val database = BasijDatabase.getInstance(applicationContext)
        repository = BasijRepository(
            dao = database.basijDao(),
            runInTransaction = { block -> database.withTransaction(block) }
        )
        connectivityManager = getSystemService(ConnectivityManager::class.java)

        startForegroundCompat("در حال اتصال به سرور اعلان‌ها...")

        isNetworkAvailable = hasActiveInternet()
        registerNetworkCallbackSafe()

        if (shouldRun()) {
            if (isNetworkAvailable) {
                connectWebSocket()
            } else {
                updateServiceStatus("در انتظار اتصال اینترنت...")
            }
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!shouldRun()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat(
            when {
                isConnected -> "متصل • دریافت لحظه‌ای اعلان‌ها فعال"
                !isNetworkAvailable -> "در انتظار اتصال اینترنت..."
                else -> "در حال اتصال به سرور اعلان‌ها..."
            }
        )

        isNetworkAvailable = hasActiveInternet()
        if (isNetworkAvailable && activeWebSocket == null) {
            connectWebSocket()
        } else if (isConnected) {
            triggerCatchUpSync()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        isDestroyedFlag = true
        unregisterNetworkCallbackSafe()
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        catchUpJob?.cancel()
        try {
            activeWebSocket?.close(1000, "service stopped")
        } catch (_: Exception) {
        }
        activeWebSocket = null
        serviceScope.cancel()
        wsClient.dispatcher.executorService.shutdown()
        wsClient.connectionPool.evictAll()
        super.onDestroy()
    }

    private fun shouldRun(): Boolean = canStartService(
        sessionManager = sessionManager,
        notificationHelper = notificationHelper
    )

    private fun startForegroundCompat(statusText: String) {
        val notification = notificationHelper.buildServiceNotification(statusText)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else {
                startForeground(NotificationHelper.SERVICE_NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enter foreground: ${e.message}")
            stopSelf()
        }
    }

    private fun updateServiceStatus(statusText: String) {
        if (isDestroyedFlag || !notificationHelper.hasNotificationPermission()) return
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(
                NotificationHelper.SERVICE_NOTIFICATION_ID,
                notificationHelper.buildServiceNotification(statusText)
            )
        } catch (_: Exception) {
        }
    }

    private fun hasActiveInternet(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkCallbackSafe() {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback: ${e.message}")
        }
    }

    private fun unregisterNetworkCallbackSafe() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    private fun connectWebSocket() {
        if (isDestroyedFlag || !shouldRun()) return
        if (!isNetworkAvailable) {
            updateServiceStatus("در انتظار اتصال اینترنت...")
            return
        }

        val wsUrl = SupabaseConfig.REALTIME_WS_URL
        if (!wsUrl.startsWith("wss://") && !wsUrl.startsWith("ws://")) return

        heartbeatJob?.cancel()
        try {
            activeWebSocket?.cancel()
        } catch (_: Exception) {
        }
        activeWebSocket = null
        isConnected = false

        val request = Request.Builder()
            .url(wsUrl)
            .build()

        activeWebSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (isDestroyedFlag) {
                    webSocket.close(1000, "destroyed")
                    return
                }
                isConnected = true
                reconnectAttempt.set(0)
                updateServiceStatus("متصل • دریافت لحظه‌ای اعلان‌ها فعال")
                sendJoinPayload(webSocket)
                startHeartbeat(webSocket)
                triggerCatchUpSync()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (isDestroyedFlag) return
                handleRealtimeMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Realtime WebSocket failure: ${t.message}")
                handleDisconnect(webSocket)
            }
        })
    }

    @Synchronized
    private fun handleDisconnect(socket: WebSocket) {
        if (activeWebSocket !== socket) return
        activeWebSocket = null
        isConnected = false
        heartbeatJob?.cancel()

        if (isDestroyedFlag || !shouldRun()) return
        if (!hasActiveInternet()) {
            isNetworkAvailable = false
            updateServiceStatus("در انتظار اتصال اینترنت...")
            return
        }

        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val attempt = reconnectAttempt.getAndIncrement().coerceAtMost(6)
        val delayMs = when (attempt) {
            0 -> 2_000L
            1 -> 4_000L
            2 -> 8_000L
            3 -> 15_000L
            4 -> 30_000L
            else -> 60_000L
        }
        updateServiceStatus("تلاش برای اتصال مجدد...")
        reconnectJob = serviceScope.launch {
            delay(delayMs)
            if (isActive && !isDestroyedFlag && shouldRun() && hasActiveInternet()) {
                isNetworkAvailable = true
                connectWebSocket()
            }
        }
    }

    private fun sendJoinPayload(webSocket: WebSocket) {
        val changes = JSONArray().apply {
            put(JSONObject().apply {
                put("event", "INSERT")
                put("schema", "public")
                put("table", "notices")
            })
            put(JSONObject().apply {
                put("event", "INSERT")
                put("schema", "public")
                put("table", "programs")
            })
            put(JSONObject().apply {
                put("event", "INSERT")
                put("schema", "public")
                put("table", "program_registrations")
            })
        }

        val join = JSONObject().apply {
            put("topic", REALTIME_TOPIC)
            put("event", "phx_join")
            put("payload", JSONObject().apply {
                put("config", JSONObject().apply {
                    put("broadcast", JSONObject().put("self", false))
                    put("presence", JSONObject().put("key", ""))
                    put("postgres_changes", changes)
                })
            })
            put("ref", refCounter.getAndIncrement().toString())
        }

        webSocket.send(join.toString())
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            while (isActive && !isDestroyedFlag && activeWebSocket === webSocket) {
                delay(HEARTBEAT_INTERVAL_MS)
                val beat = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                if (!webSocket.send(beat.toString())) {
                    break
                }
            }
        }
    }

    private fun handleRealtimeMessage(raw: String) {
        serviceScope.launch {
            try {
                val root = JSONObject(raw)
                val event = root.optString("event")
                if (event != "postgres_changes") return@launch

                val data = root.optJSONObject("payload")?.optJSONObject("data") ?: return@launch
                if (!data.optString("type").equals("INSERT", ignoreCase = true)) return@launch

                val table = data.optString("table")
                val record = data.optJSONObject("record") ?: return@launch

                if (!shouldRun()) {
                    stopSelf()
                    return@launch
                }

                if (!sessionManager.hasBaselineNotificationSnapshot()) {
                    triggerCatchUpSync()
                    return@launch
                }

                when (table) {
                    "notices" -> handleNoticeInsert(record)
                    "programs" -> handleProgramInsert(record)
                    "program_registrations" -> handleRegistrationInsert(record)
                }

                // Refresh local Room cache quietly so opening the app shows the new item immediately
                repository.syncFromCloud()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse realtime event: ${e.message}")
            }
        }
    }

    private fun handleNoticeInsert(record: JSONObject) {
        val id = record.optLong("id", 0L)
        if (id <= 0L) return
        if (sessionManager.getNotifiedNoticeIds().contains(id)) return

        val title = record.optString("title").ifBlank { "اطلاعیه جدید" }
        val body = record.optString("body").ifBlank { "برای مشاهده جزئیات وارد برنامه شوید." }
        val isUrgent = record.optString("priority").equals(NoticePriority.URGENT.name, ignoreCase = true)

        notificationHelper.notifyNewNotice(
            id = id,
            title = title,
            body = body,
            isUrgent = isUrgent
        )
        sessionManager.addNotifiedNoticeIds(listOf(id))
    }

    private fun handleProgramInsert(record: JSONObject) {
        val id = record.optLong("id", 0L)
        if (id <= 0L) return
        if (sessionManager.getNotifiedProgramIds().contains(id)) return

        val title = record.optString("title").ifBlank { "برنامه جدید" }
        val dateFa = record.optString("date_fa")
        val location = record.optString("location")

        notificationHelper.notifyNewProgram(
            id = id,
            title = title,
            dateFa = dateFa,
            location = location
        )
        sessionManager.addNotifiedProgramIds(listOf(id))
    }

    private suspend fun handleRegistrationInsert(record: JSONObject) {
        val id = record.optLong("id", 0L)
        if (id <= 0L) return
        if (sessionManager.getNotifiedRegistrationIds().contains(id)) return

        val programId = record.optLong("program_id", 0L)
        val memberId = record.optLong("member_id", -1L)
        val memberName = record.optString("member_name").ifBlank { "یکی از اعضا" }

        val savedSession = sessionManager.loadSession()
        val (canViewParticipants, currentMemberId) = resolveRoleAccess(savedSession)
        if (canViewParticipants && memberId != currentMemberId) {
            val programTitle = repository.getAllProgramsOnce()
                .firstOrNull { it.id == programId }
                ?.title ?: "برنامه پایگاه"
            notificationHelper.notifyParticipantJoined(
                programId = programId,
                programTitle = programTitle,
                participantName = memberName
            )
        }
        sessionManager.addNotifiedRegistrationIds(listOf(id))
    }

    private fun triggerCatchUpSync() {
        if (catchUpJob?.isActive == true) return
        catchUpJob = serviceScope.launch {
            if (!shouldRun()) return@launch
            when (repository.syncFromCloud()) {
                is CloudSyncResult.Synced -> checkAndNotifyMissedItems()
                else -> Unit
            }
        }
    }

    private suspend fun checkAndNotifyMissedItems() {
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

        val (canViewParticipants, currentMemberId) = resolveRoleAccess(sessionManager.loadSession())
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

    private suspend fun resolveRoleAccess(savedSession: SavedSession): Pair<Boolean, Long> {
        return when (savedSession) {
            SavedSession.Admin -> true to 0L
            is SavedSession.Member -> {
                val members = repository.getAllMembersOnce()
                val activeMember = members.firstOrNull { it.id == savedSession.memberId }
                    ?: if (savedSession.accessAddress.isNotBlank()) {
                        members.firstOrNull {
                            it.accessAddress.equals(savedSession.accessAddress, ignoreCase = true)
                        }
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
    }

    companion object {
        private const val TAG = "RealtimeNotifService"
        private const val REALTIME_TOPIC = "realtime:p5-live"
        private const val HEARTBEAT_INTERVAL_MS = 25_000L

        private fun canStartService(
            sessionManager: SessionManager,
            notificationHelper: NotificationHelper
        ): Boolean {
            return SupabaseClient.isConfigured &&
                sessionManager.loadSession() != SavedSession.None &&
                sessionManager.isNotificationsEnabled() &&
                sessionManager.isInstantNotificationsEnabled() &&
                notificationHelper.hasNotificationPermission()
        }

        fun startIfAllowed(context: Context) {
            val appContext = context.applicationContext
            val sessionManager = SessionManager(appContext)
            val notificationHelper = NotificationHelper(appContext)
            if (!canStartService(sessionManager, notificationHelper)) {
                stop(appContext)
                return
            }
            try {
                val intent = Intent(appContext, RealtimeNotificationService::class.java)
                ContextCompat.startForegroundService(appContext, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Cannot start RealtimeNotificationService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context.applicationContext, RealtimeNotificationService::class.java)
                context.applicationContext.stopService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
