package com.magiclocation.app.location

import com.magiclocation.app.model.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class MockProviderSessionTest {
    private class FakeBackend : MockProviderBackend {
        val registrations = mutableMapOf<String, Int>()
        val publications = mutableMapOf<String, Int>()
        val removed = mutableListOf<String>()
        val registerErrors = mutableMapOf<String, Exception>()
        val publishErrors = mutableMapOf<String, Exception>()
        val readbacks = mutableMapOf<String, ProviderReadback>()
        override fun register(provider: String) {
            registrations[provider] = (registrations[provider] ?: 0) + 1
            registerErrors[provider]?.let { throw it }
        }
        override fun publish(provider: String, point: GeoPoint, speed: Float, bearing: Float) {
            publishErrors[provider]?.let { throw it }
            publications[provider] = (publications[provider] ?: 0) + 1
        }
        override fun readback(provider: String) = readbacks[provider] ?: ProviderReadback(true, "正常")
        override fun remove(provider: String) { removed += provider }
    }

    private val backend = FakeBackend()
    private val names = listOf("gps", "network", "fused")
    private val session = MockProviderSession(backend, names).apply { start(0L) }
    private fun tick(now: Long) = session.publish(GeoPoint.Default, 0f, 1f, now)

    @Test fun allThreeProvidersRequireReadbackBeforeHealthy() {
        assertTrue(tick(0).degraded)
        val report = tick(2_000)
        assertFalse(report.degraded)
        assertEquals(3, report.verifiedCount)
        names.forEach { assertEquals(1, backend.registrations[it]) }
    }

    @Test fun failedNetworkRetriesEvenWhileGpsWorks() {
        backend.registerErrors["network"] = IllegalStateException("unavailable")
        assertEquals(2, tick(0).publishedCount)
        for (now in 10L until 500L step 10L) tick(now)
        assertEquals(1, backend.registrations["network"])
        backend.registerErrors.remove("network")
        assertEquals(3, tick(500).publishedCount)
        assertEquals(2, backend.registrations["network"])
        assertTrue(tick(2_000).details.contains("恢复 1"))
    }

    @Test fun retryBackoffIsExponentialAndCapped() {
        backend.registerErrors["fused"] = IllegalStateException("unsupported")
        listOf(0L, 500L, 1_500L, 3_500L, 7_500L, 12_500L).forEach(::tick)
        assertEquals(6, backend.registrations["fused"])
        tick(17_499)
        assertEquals(6, backend.registrations["fused"])
        tick(17_500)
        assertEquals(7, backend.registrations["fused"])
        assertEquals(1, backend.registrations["gps"])
    }

    @Test fun publishFailureTriggersIndependentReRegistration() {
        tick(0)
        backend.publishErrors["gps"] = IllegalArgumentException("provider removed")
        assertEquals(2, tick(10).publishedCount)
        backend.publishErrors.clear()
        tick(509)
        assertEquals(1, backend.registrations["gps"])
        tick(510)
        assertEquals(2, backend.registrations["gps"])
        assertEquals(1, backend.registrations["network"])
    }

    @Test fun threeBadReadbacksCauseRepairWithoutRemovingInstalledMock() {
        tick(0)
        backend.removed.clear()
        backend.readbacks["fused"] = ProviderReadback(false, "non-mock")
        listOf(2_000L, 4_000L, 6_000L).forEach(::tick)
        assertEquals(1, backend.registrations["fused"])
        assertTrue(backend.removed.isEmpty())
        tick(6_500)
        assertEquals(2, backend.registrations["fused"])
    }

    @Test fun occasionalDelayedReadbackDoesNotRebuildHealthyProvider() {
        tick(0)
        backend.readbacks["network"] = ProviderReadback(false, "cache pending")
        tick(2_000)
        tick(4_000)
        backend.readbacks.clear()
        assertFalse(tick(6_000).degraded)
        backend.readbacks["network"] = ProviderReadback(false, "cache pending")
        tick(8_000)
        assertEquals(1, backend.registrations["network"])
    }

    @Test fun allProvidersTemporarilyFailThenRecover() {
        names.forEach { backend.registerErrors[it] = IllegalStateException("binder unavailable") }
        assertEquals(0, tick(0).publishedCount)
        backend.registerErrors.clear()
        assertEquals(3, tick(500).publishedCount)
    }

    @Test(expected = IllegalStateException::class)
    fun allProvidersFailForFifteenSecondsStopsSession() {
        names.forEach { backend.registerErrors[it] = IllegalStateException("binder unavailable") }
        listOf(0L, 500L, 1_500L, 3_500L, 7_500L, 12_500L, 15_000L).forEach(::tick)
    }

    @Test(expected = SecurityException::class)
    fun revokedMockPermissionIsNeverSilentlyRetried() {
        tick(0)
        backend.publishErrors["network"] = SecurityException("mock permission revoked")
        tick(10)
    }

    @Test fun stopCleansPartialRegistrationsAndOtherProvidersAfterCleanupFailure() {
        val removed = mutableListOf<String>()
        val partialBackend = object : MockProviderBackend {
            override fun register(provider: String) { throw IllegalStateException("enable failed") }
            override fun publish(provider: String, point: GeoPoint, speed: Float, bearing: Float) = Unit
            override fun readback(provider: String) = ProviderReadback(false, "pending")
            override fun remove(provider: String) {
                removed += provider
                if (provider == "gps") throw IllegalStateException("remove failed")
            }
        }
        val partialSession = MockProviderSession(partialBackend, names)
        partialSession.start(0)
        removed.clear()
        partialSession.publish(GeoPoint.Default, 0f, 1f, 0)
        partialSession.stop()
        assertEquals(names, removed)
    }

    @Test fun newSessionDoesNotInheritFailureTimeoutOrReadbackStatus() {
        tick(0)
        assertFalse(tick(2_000).degraded)
        session.start(60_000)
        assertTrue(tick(60_000).degraded)
        assertFalse(tick(62_000).degraded)
    }
}
