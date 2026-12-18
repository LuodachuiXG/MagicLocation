package com.magiclocation.app.location

import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.magiclocation.app.MainActivity
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.MovementMode
import com.magiclocation.app.model.SessionStatus
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in hardware tests: selected mock app + precise location permission are required. */
@RunWith(AndroidJUnit4::class)
class MockLocationDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val beijing = GeoPoint(39.9042, 116.4074)
    private val shanghai = GeoPoint(31.2304, 121.4737)

    @Test fun threeProvidersRecoverAndReadbackMatchesAfterTeleport() {
        assumeTrue(AppPermissions.read(context).readyToStart)
        val engine = AndroidMockLocationEngine(context)
        val manager = context.getSystemService(LocationManager::class.java)
        ActivityScenario.launch(MainActivity::class.java).use {
        try {
            engine.start()
            assertEquals(3, injectFor(engine, beijing, 3_000).verifiedCount)
            manager.removeTestProvider(LocationManager.NETWORK_PROVIDER)
            val recovered = injectFor(engine, beijing, 4_000)
            assertEquals(recovered.details, 3, recovered.verifiedCount)
            assertTrue(recovered.details, recovered.details.contains("恢复 1"))
            val jumped = injectFor(engine, shanghai, 3_000)
            assertEquals(jumped.details, 3, jumped.verifiedCount)
            listOf("gps", "network", "fused").forEach { name ->
                @Suppress("MissingPermission")
                val actual = manager.getLastKnownLocation(name)
                assertNotNull(name, actual)
                assertEquals(name, shanghai.latitude, actual!!.latitude, 0.000001)
                assertEquals(name, shanghai.longitude, actual.longitude, 0.000001)
            }
        } finally {
            engine.release()
        }
        }
    }

    @Test fun foregroundServiceJumpRouteRestartAndStop() {
        assumeTrue(AppPermissions.read(context).readyToStart)
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
                onMain { MagicLocationService.start(context, beijing, beijing, MovementMode.JUMP, 5, 100) }
                await("initial service readback", 10_000) {
                    MagicLocationService.state.value.let {
                        it.status == SessionStatus.RUNNING && it.verifiedProviderCount == 3
                    }
                }
                onMain { MagicLocationService.jump(context, shanghai) }
                await("teleport") { MagicLocationService.state.value.currentPoint == shanghai }
                onMain { MagicLocationService.fly(context, beijing, 5) }
                await("route arrival", 10_000) {
                    MagicLocationService.state.value.let {
                        (it.currentPoint?.distanceTo(beijing) ?: Double.MAX_VALUE) < 0.1 &&
                            it.routeTarget == null
                    }
                }
                // Cancel an in-flight session and immediately replace it twice.
                onMain {
                    MagicLocationService.start(context, shanghai, shanghai, MovementMode.JUMP, 5, 100)
                    MagicLocationService.start(context, beijing, beijing, MovementMode.JUMP, 5, 100)
                }
                await("restarted service", 10_000) {
                    MagicLocationService.state.value.let {
                        it.status == SessionStatus.RUNNING && it.currentPoint == beijing &&
                            it.verifiedProviderCount == 3
                    }
                }
            } finally {
                onMain { MagicLocationService.stop(context) }
                await("service stopped") { MagicLocationService.state.value.status == SessionStatus.STOPPED }
            }
        }
    }

    private fun injectFor(engine: AndroidMockLocationEngine, point: GeoPoint, duration: Long): InjectionReport {
        val end = SystemClock.elapsedRealtime() + duration
        var report: InjectionReport
        do {
            report = engine.publish(point, 0f, 1f)
            SystemClock.sleep(10)
        } while (SystemClock.elapsedRealtime() < end)
        return report
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun await(label: String, timeout: Long = 5_000, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeout
        while (!condition() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50)
        assertTrue("$label: ${MagicLocationService.state.value}", condition())
    }
}
