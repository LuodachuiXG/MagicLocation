package com.magiclocation.app.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.magiclocation.app.MainActivity
import com.magiclocation.app.R
import com.magiclocation.app.data.LocationRepository
import com.magiclocation.app.model.Direction
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationSessionState
import com.magiclocation.app.model.MovementMode
import com.magiclocation.app.model.SessionStatus
import com.magiclocation.app.overlay.JoystickOverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil

class MagicLocationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engineDispatcher = Dispatchers.IO.limitedParallelism(1)
    private lateinit var repository: LocationRepository
    private lateinit var engine: AndroidMockLocationEngine
    private lateinit var overlay: JoystickOverlayController
    private lateinit var wakeLock: PowerManager.WakeLock
    private var ticker: Job? = null
    private var route: ActiveRoute? = null
    private var currentPoint: GeoPoint = GeoPoint.Default
    private var lastTickElapsedMillis = 0L
    private var lastStateUpdateElapsedMillis = 0L
    private var lastNotificationElapsedMillis = 0L
    private var lastBearing = 1f
    private var commandRevision = 0L
    private var forceNextStateUpdate = true
    private var lastWakeLockAcquireElapsedMillis = 0L

    override fun onCreate() {
        super.onCreate()
        repository = LocationRepository(this)
        engine = AndroidMockLocationEngine(this)
        overlay = JoystickOverlayController(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MagicLocation:inject")
            .apply { setReferenceCounted(false) }
        currentPoint = repository.lastLocation()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> runCatching { startSession(intent) }
                .onFailure { fail(it.userMessage()) }
            ACTION_STOP -> stopSession()
            ACTION_JUMP -> ifRunning { jumpTo(intent.pointLatitude(), intent.pointLongitude()) }
            ACTION_FLY -> ifRunning {
                flyTo(
                    target = GeoPoint(intent.pointLatitude(), intent.pointLongitude()),
                    durationSeconds = intent.getIntExtra(EXTRA_DURATION_SECONDS, 60)
                )
            }
            ACTION_MOVE -> ifRunning {
                val direction = intent.getStringExtra(EXTRA_DIRECTION)?.let(Direction::valueOf)
                    ?: return@ifRunning
                move(direction)
            }
            ACTION_CANCEL_ROUTE -> ifRunning { cancelRoute() }
            ACTION_SET_STEP -> ifRunning {
                val step = intent.getIntExtra(EXTRA_STEP_METERS, 100).coerceIn(10, 500)
                repository.saveStepMeters(step)
                mutableState.value = mutableState.value.copy(stepMeters = step)
            }
            ACTION_SET_OVERLAY -> {
                val enabled = intent.getBooleanExtra(EXTRA_OVERLAY_ENABLED, true)
                repository.saveOverlayEnabled(enabled)
                updateOverlay()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        ticker?.cancel()
        try {
            engine.release()
        } finally {
            releaseWakeLock()
        }
        overlay.release()
        serviceScope.cancel()
        if (mutableState.value.isRunning) {
            mutableState.value = mutableState.value.copy(
                status = SessionStatus.STOPPED,
                routeTarget = null,
                joystickVisible = false,
                providerDiagnostics = "",
                verifiedProviderCount = 0
            )
        }
        super.onDestroy()
    }

    private fun startSession(intent: Intent) {
        startForegroundWithNotification()
        ticker?.cancel()
        commandRevision++
        forceNextStateUpdate = true
        lastTickElapsedMillis = 0L
        lastStateUpdateElapsedMillis = 0L
        lastNotificationElapsedMillis = 0L
        lastBearing = 1f
        route = null
        val target = GeoPoint(intent.pointLatitude(), intent.pointLongitude())
        val mode = MovementMode.valueOf(
            intent.getStringExtra(EXTRA_MODE) ?: MovementMode.JUMP.name
        )
        val step = intent.getIntExtra(EXTRA_STEP_METERS, repository.stepMeters()).coerceIn(10, 500)
        repository.saveStepMeters(step)
        currentPoint = if (mode == MovementMode.ROUTE) {
            GeoPoint(
                intent.getDoubleExtra(EXTRA_ORIGIN_LATITUDE, target.latitude),
                intent.getDoubleExtra(EXTRA_ORIGIN_LONGITUDE, target.longitude)
            )
        } else {
            target
        }
        if (mode == MovementMode.ROUTE) {
            val duration = intent.getIntExtra(EXTRA_DURATION_SECONDS, 60).coerceIn(5, 600)
            route = ActiveRoute(
                origin = currentPoint,
                target = target,
                durationMillis = duration * 1_000L,
                startedAt = SystemClock.elapsedRealtime()
            )
        }
        mutableState.value = LocationSessionState(
            status = SessionStatus.STARTING,
            currentPoint = currentPoint,
            mode = mode,
            routeTarget = route?.target,
            routeDurationSeconds = route?.durationMillis?.div(1_000L)?.toInt() ?: 0,
            routeRemainingSeconds = route?.durationMillis?.div(1_000L)?.toInt() ?: 0,
            stepMeters = step
        )
        ticker = serviceScope.launch {
            try {
                withContext(engineDispatcher) { engine.start() }
                acquireWakeLock()
                updateOverlay()
                while (isActive) {
                    publishTick()
                    delay(UPDATE_INTERVAL_MILLIS)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                fail(error.userMessage())
            }
        }
    }

    private fun jumpTo(latitude: Double, longitude: Double) {
        route = null
        currentPoint = GeoPoint(latitude, longitude)
        lastTickElapsedMillis = 0L
        mutableState.value = mutableState.value.copy(
            mode = MovementMode.JUMP,
            routeTarget = null,
            routeRemainingSeconds = 0
        )
        requestPublish()
        mutableEvents.tryEmit("已传送到 ${currentPoint.coordinates()}")
    }

    private fun flyTo(target: GeoPoint, durationSeconds: Int) {
        val duration = durationSeconds.coerceIn(5, 600)
        route = ActiveRoute(
            origin = currentPoint,
            target = target,
            durationMillis = duration * 1_000L,
            startedAt = SystemClock.elapsedRealtime()
        )
        lastTickElapsedMillis = 0L
        mutableState.value = mutableState.value.copy(
            mode = MovementMode.ROUTE,
            routeTarget = target,
            routeDurationSeconds = duration,
            routeRemainingSeconds = duration
        )
        requestPublish()
        mutableEvents.tryEmit("已开始平滑移动，预计 $duration 秒到达")
    }

    private fun move(direction: Direction) {
        route = null
        currentPoint = currentPoint.moved(
            mutableState.value.stepMeters.toDouble(),
            direction.bearingDegrees
        )
        lastTickElapsedMillis = 0L
        mutableState.value = mutableState.value.copy(
            mode = MovementMode.JUMP,
            routeTarget = null,
            routeRemainingSeconds = 0
        )
        requestPublish()
    }

    private fun cancelRoute() {
        if (route == null) return
        route = null
        mutableState.value = mutableState.value.copy(
            routeTarget = null,
            routeRemainingSeconds = 0
        )
        mutableEvents.tryEmit("已停在当前位置")
        requestPublish()
    }

    private fun requestPublish() {
        commandRevision++
        forceNextStateUpdate = true
    }

    private suspend fun publishTick() {
        try {
            val revision = commandRevision
            val now = SystemClock.elapsedRealtime()
            val previousPoint = currentPoint
            val activeRoute = route
            if (activeRoute != null) {
                val elapsed = now - activeRoute.startedAt
                val fraction = elapsed.toDouble() / activeRoute.durationMillis.toDouble()
                currentPoint = activeRoute.origin.interpolateTo(activeRoute.target, fraction)
            }
            val elapsedSeconds = if (lastTickElapsedMillis == 0L) {
                0.0
            } else {
                (now - lastTickElapsedMillis) / 1_000.0
            }
            val distance = previousPoint.distanceTo(currentPoint)
            val speed = if (elapsedSeconds > 0.0) (distance / elapsedSeconds).toFloat() else 0f
            if (distance > 0.01) lastBearing = previousPoint.bearingTo(currentPoint)
            val publishedPoint = currentPoint
            val bearing = lastBearing
            val report = withContext(engineDispatcher) {
                engine.publish(publishedPoint, speed, bearing)
            }
            // A command may arrive while a Binder call is in progress. The next tick publishes it.
            if (revision != commandRevision) return
            lastTickElapsedMillis = now

            val routeCompleted = activeRoute != null &&
                now - activeRoute.startedAt >= activeRoute.durationMillis
            if (forceNextStateUpdate || routeCompleted ||
                now - lastStateUpdateElapsedMillis >= STATE_UPDATE_INTERVAL_MILLIS
            ) {
                val remainingSeconds = activeRoute?.let {
                    ceil((it.durationMillis - (now - it.startedAt)).coerceAtLeast(0L) / 1_000.0).toInt()
                } ?: 0
                repository.saveLastLocation(currentPoint)
                mutableState.value = mutableState.value.copy(
                    status = if (report.publishedCount > 0) SessionStatus.RUNNING
                        else mutableState.value.status,
                    currentPoint = currentPoint,
                    routeRemainingSeconds = remainingSeconds,
                    joystickVisible = overlay.isShowing,
                    providerDiagnostics = report.details,
                    providerWarning = report.degraded,
                    verifiedProviderCount = report.verifiedCount,
                    errorMessage = null
                )
                forceNextStateUpdate = false
                lastStateUpdateElapsedMillis = now
                acquireWakeLock()
            }
            if (routeCompleted) {
                route = null
                mutableState.value = mutableState.value.copy(
                    routeTarget = null,
                    routeRemainingSeconds = 0
                )
                mutableEvents.tryEmit("已抵达 ${currentPoint.coordinates()}")
            }
            if (now - lastNotificationElapsedMillis >= NOTIFICATION_INTERVAL_MILLIS) {
                lastNotificationElapsedMillis = now
                updateNotification()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
    }

    private fun acquireWakeLock() {
        val now = SystemClock.elapsedRealtime()
        if (!wakeLock.isHeld || now - lastWakeLockAcquireElapsedMillis >= WAKE_LOCK_RENEW_MILLIS) {
            wakeLock.acquire(WAKE_LOCK_TIMEOUT_MILLIS)
            lastWakeLockAcquireElapsedMillis = now
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun updateOverlay() {
        if (!mutableState.value.isRunning) {
            overlay.dismiss()
            mutableState.value = mutableState.value.copy(joystickVisible = false)
            return
        }
        if (repository.overlayEnabled() && Settings.canDrawOverlays(this)) {
            runCatching { overlay.show() }
                .onFailure { mutableEvents.tryEmit("悬浮手柄显示失败，请重新检查悬浮窗权限") }
        } else {
            overlay.dismiss()
        }
        mutableState.value = mutableState.value.copy(joystickVisible = overlay.isShowing)
    }

    private fun ifRunning(block: () -> Unit) {
        if (mutableState.value.status == SessionStatus.RUNNING) block()
    }

    private fun stopSession() {
        ticker?.cancel()
        commandRevision++
        route = null
        try {
            engine.stop()
        } finally {
            releaseWakeLock()
        }
        overlay.dismiss()
        repository.saveLastLocation(currentPoint)
        mutableState.value = mutableState.value.copy(
            status = SessionStatus.STOPPED,
            currentPoint = currentPoint,
            routeTarget = null,
            routeRemainingSeconds = 0,
            joystickVisible = false,
            providerDiagnostics = "",
            providerWarning = false,
            verifiedProviderCount = 0,
            errorMessage = null
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        mutableEvents.tryEmit("已停止模拟定位")
    }

    private fun fail(message: String) {
        ticker?.cancel()
        commandRevision++
        route = null
        try {
            engine.stop()
        } finally {
            releaseWakeLock()
        }
        overlay.dismiss()
        mutableState.value = mutableState.value.copy(
            status = SessionStatus.ERROR,
            currentPoint = currentPoint,
            routeTarget = null,
            routeRemainingSeconds = 0,
            joystickVisible = false,
            providerWarning = true,
            verifiedProviderCount = 0,
            errorMessage = message
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        mutableEvents.tryEmit(message)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            lightColor = Color.TRANSPARENT
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun updateNotification() {
        runCatching {
            getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                buildNotification()
            )
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            commandIntent(this, ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.launcher_background))
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(currentPoint.coordinates())
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(R.string.notification_stop), stop)
            .build()
    }

    private fun Throwable.userMessage(): String = when (this) {
        is SecurityException -> message?.takeIf { it.contains("模拟") }
            ?: "没有模拟定位权限，请检查位置权限和开发者选项"
        else -> message ?: "模拟定位运行失败，请重新开始"
    }

    private fun Intent.pointLatitude(): Double = getDoubleExtra(EXTRA_LATITUDE, GeoPoint.Default.latitude)

    private fun Intent.pointLongitude(): Double = getDoubleExtra(EXTRA_LONGITUDE, GeoPoint.Default.longitude)

    private data class ActiveRoute(
        val origin: GeoPoint,
        val target: GeoPoint,
        val durationMillis: Long,
        val startedAt: Long
    )

    companion object {
        private const val CHANNEL_ID = "magic_location_service"
        private const val NOTIFICATION_ID = 42
        private const val UPDATE_INTERVAL_MILLIS = 10L
        private const val STATE_UPDATE_INTERVAL_MILLIS = 1_000L
        private const val NOTIFICATION_INTERVAL_MILLIS = 5_000L
        private const val WAKE_LOCK_TIMEOUT_MILLIS = 10 * 60 * 1_000L
        private const val WAKE_LOCK_RENEW_MILLIS = 5 * 60 * 1_000L

        private const val ACTION_START = "com.magiclocation.app.action.START"
        private const val ACTION_STOP = "com.magiclocation.app.action.STOP"
        private const val ACTION_JUMP = "com.magiclocation.app.action.JUMP"
        private const val ACTION_FLY = "com.magiclocation.app.action.FLY"
        private const val ACTION_MOVE = "com.magiclocation.app.action.MOVE"
        private const val ACTION_CANCEL_ROUTE = "com.magiclocation.app.action.CANCEL_ROUTE"
        private const val ACTION_SET_STEP = "com.magiclocation.app.action.SET_STEP"
        private const val ACTION_SET_OVERLAY = "com.magiclocation.app.action.SET_OVERLAY"

        private const val EXTRA_LATITUDE = "latitude"
        private const val EXTRA_LONGITUDE = "longitude"
        private const val EXTRA_ORIGIN_LATITUDE = "origin_latitude"
        private const val EXTRA_ORIGIN_LONGITUDE = "origin_longitude"
        private const val EXTRA_DURATION_SECONDS = "duration_seconds"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_STEP_METERS = "step_meters"
        private const val EXTRA_DIRECTION = "direction"
        private const val EXTRA_OVERLAY_ENABLED = "overlay_enabled"

        private val mutableState = MutableStateFlow(LocationSessionState())
        val state: StateFlow<LocationSessionState> = mutableState
        private val mutableEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val events: SharedFlow<String> = mutableEvents
        private val mutableBookmarkUpdates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val bookmarkUpdates: SharedFlow<Unit> = mutableBookmarkUpdates

        fun notifyBookmarkChanged() {
            mutableBookmarkUpdates.tryEmit(Unit)
        }

        fun start(
            context: Context,
            target: GeoPoint,
            origin: GeoPoint,
            mode: MovementMode,
            durationSeconds: Int,
            stepMeters: Int
        ) {
            val intent = commandIntent(context, ACTION_START)
                .putPoint(target)
                .putExtra(EXTRA_ORIGIN_LATITUDE, origin.latitude)
                .putExtra(EXTRA_ORIGIN_LONGITUDE, origin.longitude)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
                .putExtra(EXTRA_STEP_METERS, stepMeters)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) = context.startService(commandIntent(context, ACTION_STOP))

        fun jump(context: Context, point: GeoPoint) = context.startService(
            commandIntent(context, ACTION_JUMP).putPoint(point)
        )

        fun fly(context: Context, point: GeoPoint, durationSeconds: Int) = context.startService(
            commandIntent(context, ACTION_FLY)
                .putPoint(point)
                .putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
        )

        fun move(context: Context, direction: Direction) = context.startService(
            commandIntent(context, ACTION_MOVE).putExtra(EXTRA_DIRECTION, direction.name)
        )

        fun cancelRoute(context: Context) =
            context.startService(commandIntent(context, ACTION_CANCEL_ROUTE))

        fun setStep(context: Context, stepMeters: Int) = context.startService(
            commandIntent(context, ACTION_SET_STEP).putExtra(EXTRA_STEP_METERS, stepMeters)
        )

        fun setOverlay(context: Context, enabled: Boolean) = context.startService(
            commandIntent(context, ACTION_SET_OVERLAY).putExtra(EXTRA_OVERLAY_ENABLED, enabled)
        )

        private fun commandIntent(context: Context, action: String) =
            Intent(context, MagicLocationService::class.java).setAction(action)

        private fun Intent.putPoint(point: GeoPoint): Intent =
            putExtra(EXTRA_LATITUDE, point.latitude).putExtra(EXTRA_LONGITUDE, point.longitude)
    }
}
