package com.magiclocation.app.location

import com.magiclocation.app.model.GeoPoint

/** Calls are serialized by AndroidMockLocationEngine; kept Android-free for fault tests. */
internal interface MockProviderBackend {
    fun register(provider: String)
    fun publish(provider: String, point: GeoPoint, speed: Float, bearing: Float)
    fun readback(provider: String): ProviderReadback
    fun remove(provider: String)
}

internal data class ProviderReadback(val healthy: Boolean, val detail: String)

internal data class InjectionReport(
    val publishedCount: Int,
    val providerCount: Int,
    val verifiedCount: Int,
    val details: String
) {
    val degraded: Boolean get() = publishedCount < providerCount || verifiedCount < providerCount
}

/** One healthy provider must never hide another provider's failure. */
internal class MockProviderSession(
    private val backend: MockProviderBackend,
    providerNames: List<String>
) {
    private data class ProviderState(
        val name: String,
        var registered: Boolean = false,
        var retryAt: Long = 0L,
        var failures: Int = 0,
        var recoveries: Int = 0,
        var badReadbacks: Int = 0,
        var verified: Boolean = false,
        var detail: String = "等待注入"
    )

    private val providers = providerNames.distinct().map(::ProviderState)
    private var lastAnySuccess = 0L
    private var nextReadbackAt = 0L

    fun start(now: Long) {
        stop()
        lastAnySuccess = now
        nextReadbackAt = now + READBACK_INTERVAL_MS
        providers.forEach {
            it.failures = 0
            it.recoveries = 0
            it.retryAt = now
            it.badReadbacks = 0
            it.verified = false
            it.detail = "等待注入"
        }
    }

    fun publish(point: GeoPoint, speed: Float, bearing: Float, now: Long): InjectionReport {
        var published = 0
        val shouldRead = now >= nextReadbackAt
        if (shouldRead) nextReadbackAt = now + READBACK_INTERVAL_MS
        providers.forEach { state ->
            if (!state.registered && now < state.retryAt) return@forEach
            try {
                if (!state.registered) {
                    backend.register(state.name)
                    state.registered = true
                    if (state.failures > 0) state.recoveries++
                    state.detail = "已注入，等待回读"
                }
                backend.publish(state.name, point, speed, bearing)
                published++
                if (shouldRead) {
                    val readback = backend.readback(state.name)
                    state.verified = readback.healthy
                    state.detail = readback.detail
                    if (readback.healthy) {
                        state.badReadbacks = 0
                        state.failures = 0
                    } else {
                        state.badReadbacks++
                        if (state.badReadbacks >= BAD_READBACK_LIMIT) {
                            scheduleRetry(state, now, readback.detail)
                        }
                    }
                }
            } catch (error: SecurityException) {
                throw error // Permission revocation must stop the session immediately.
            } catch (error: Exception) {
                scheduleRetry(state, now, error.message ?: error.javaClass.simpleName)
            }
        }
        if (published > 0) lastAnySuccess = now
        if (now - lastAnySuccess >= TOTAL_FAILURE_TIMEOUT_MS) {
            throw IllegalStateException("所有模拟提供器持续不可用：${diagnostics()}")
        }
        return InjectionReport(
            publishedCount = published,
            providerCount = providers.size,
            verifiedCount = providers.count { it.registered && it.verified },
            details = diagnostics()
        )
    }

    fun stop() {
        // Include partially completed registrations (add succeeded, enable/listen failed).
        providers.forEach {
            runCatching { backend.remove(it.name) }
            it.registered = false
            it.verified = false
        }
    }

    private fun scheduleRetry(state: ProviderState, now: Long, reason: String) {
        state.registered = false
        state.verified = false
        state.badReadbacks = 0
        state.failures++
        val backoff = (INITIAL_RETRY_MS * (1L shl (state.failures - 1).coerceAtMost(4)))
            .coerceAtMost(MAX_RETRY_MS)
        state.retryAt = now + backoff
        state.detail = "${backoff}ms 后重试：${reason.take(160)}"
        // Keep the mock installed during backoff; remove/add would expose the real provider.
    }

    private fun diagnostics(): String = providers.joinToString("\n") {
        "${it.name}: ${it.detail}（重试 ${it.failures}，恢复 ${it.recoveries}）"
    }

    private companion object {
        const val INITIAL_RETRY_MS = 500L
        const val MAX_RETRY_MS = 5_000L
        const val READBACK_INTERVAL_MS = 2_000L
        const val BAD_READBACK_LIMIT = 3
        const val TOTAL_FAILURE_TIMEOUT_MS = 15_000L
    }
}
