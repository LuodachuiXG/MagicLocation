package com.magiclocation.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Optional Google FLP support using its public mock API; no Play Services install prompts. */
internal class GoogleMockLocationBridge(context: Context) {
    private val appContext = context.applicationContext
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val latest = AtomicReference<Location?>(null)
    private var job: Job? = null
    @Volatile private var generation = 0L
    @Volatile var diagnostic = "Google FLP: 未启动"
        private set

    @Synchronized
    fun start() {
        stop()
        val availability = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
        if (availability != ConnectionResult.SUCCESS) {
            diagnostic = "Google FLP: 不可用（$availability），使用系统提供器"
            return
        }
        val token = generation
        diagnostic = "Google FLP: 正在启动"
        job = worker.launch {
            lifecycle.withLock {
                if (!isActive || generation != token) return@withLock
                val client = LocationServices.getFusedLocationProviderClient(appContext)
                var mockEnabled = false
                var failures = 0
                var nextReadAt = 0L
                val publishedTimes = ArrayDeque<Long>()
                try {
                    while (isActive && generation == token) {
                        try {
                            if (!mockEnabled) {
                                await(client.setMockMode(true))
                                mockEnabled = true
                            }
                            val location = latest.get()
                            if (location != null) {
                                await(client.setMockLocation(Location(location)))
                                publishedTimes.addLast(location.elapsedRealtimeNanos)
                                while (publishedTimes.size > 30) publishedTimes.removeFirst()
                                failures = 0
                                if (SystemClock.elapsedRealtime() >= nextReadAt) {
                                    nextReadAt = SystemClock.elapsedRealtime() + 2_000L
                                    @SuppressLint("MissingPermission")
                                    val readback = await(client.lastLocation)
                                    @Suppress("DEPRECATION")
                                    val verified = readback != null && readback.isFromMockProvider &&
                                        readback.elapsedRealtimeNanos in publishedTimes &&
                                        SystemClock.elapsedRealtimeNanos() - readback.elapsedRealtimeNanos in
                                        0L..3_000_000_000L
                                    if (generation == token) {
                                        diagnostic = if (verified) "Google FLP: 模拟回读正常（200ms 更新）"
                                            else "Google FLP: 已注入，尚未回读到本次模拟位置"
                                    }
                                }
                            }
                            delay(200L)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: SecurityException) {
                            if (generation == token) diagnostic = "Google FLP: 模拟定位权限不可用"
                            break
                        } catch (error: Exception) {
                            failures++
                            mockEnabled = false
                            if (generation == token) {
                                diagnostic = "Google FLP: 重试 $failures（${error.cause?.javaClass?.simpleName ?: error.javaClass.simpleName}）"
                            }
                            delay((500L * (1L shl failures.coerceAtMost(3))).coerceAtMost(5_000L))
                        }
                    }
                } finally {
                    // Awaited operations are serialized, so a restarted session cannot be disabled by
                    // an older session's cleanup. Even timed-out enable calls need a disable attempt.
                    try {
                        await(client.setMockMode(false))
                    } catch (_: SecurityException) {
                        // Permission was revoked. The core engine also terminates this session.
                    } catch (_: Exception) {
                        // Google API unavailable; the core providers still clean up independently.
                    }
                }
            }
        }
    }

    fun update(location: Location) { latest.set(location) }

    @Synchronized
    fun stop() {
        generation++
        job?.cancel()
        job = null
        latest.set(null)
        diagnostic = "Google FLP: 已停止"
    }

    fun release() {
        stop()
        worker.cancel()
    }

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 2, TimeUnit.SECONDS)

    private companion object {
        // Serialize cleanup across service instances, including a fast stop/start cycle.
        val lifecycle = Mutex()
    }
}
