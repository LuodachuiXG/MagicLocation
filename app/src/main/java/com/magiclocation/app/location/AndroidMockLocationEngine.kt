package com.magiclocation.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.magiclocation.app.model.GeoPoint
import java.util.ArrayDeque

internal class AndroidMockLocationEngine(context: Context) {
    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val ownedProviders = mutableSetOf<String>()
    private val listeners = mutableMapOf<String, LocationListener>()
    private val samples = ArrayDeque<Sample>()
    private val googleBridge = GoogleMockLocationBridge(context)
    private var passiveListener: LocationListener? = null
    private var passiveDetail = "passive: 等待回读"
    private var nextPassiveReadAt = 0L
    private var frameTimeMillis = 0L
    private var frameElapsedNanos = 0L

    private data class Sample(val elapsedNanos: Long, val point: GeoPoint)

    private val backend = object : MockProviderBackend {
        override fun register(provider: String) = registerProvider(provider)

        override fun publish(provider: String, point: GeoPoint, speed: Float, bearing: Float) {
            locationManager.setTestProviderLocation(provider, Location(provider).apply {
                latitude = point.latitude
                longitude = point.longitude
                altitude = 55.0
                accuracy = 2.0f
                time = frameTimeMillis
                elapsedRealtimeNanos = frameElapsedNanos
                this.speed = speed
                this.bearing = bearing
                verticalAccuracyMeters = 2.0f
                speedAccuracyMetersPerSecond = 0.2f
                bearingAccuracyDegrees = 2.0f
                extras = Bundle().apply { putInt("satellites", 7) }
                // Android marks test provider locations as mock. Preserve that flag.
            })
        }

        @SuppressLint("MissingPermission")
        override fun readback(provider: String): ProviderReadback {
            if (!locationManager.isLocationEnabledCompat()) {
                return ProviderReadback(false, "系统位置开关已关闭")
            }
            if (!locationManager.isProviderEnabled(provider)) {
                return ProviderReadback(false, "提供器已禁用")
            }
            return verify(locationManager.getLastKnownLocation(provider))
        }

        override fun remove(provider: String) {
            listeners.remove(provider)?.let { runCatching { locationManager.removeUpdates(it) } }
            if (ownedProviders.contains(provider)) {
                locationManager.removeTestProvider(provider)
                ownedProviders.remove(provider)
            }
        }
    }

    private val session = MockProviderSession(
        backend,
        // Android's system fused provider, distinct from Google Play Services FLP.
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused")
    )

    @Synchronized
    fun start() {
        stop()
        session.start(SystemClock.elapsedRealtime())
        nextPassiveReadAt = 0L
        passiveDetail = "passive: 等待回读"
        googleBridge.start()
        // Passive observes other providers. Replacing it is prohibited by Android.
        passiveListener = newListener().also { listener ->
            try {
                requestUpdates(LocationManager.PASSIVE_PROVIDER, listener)
            } catch (error: SecurityException) {
                throw error
            } catch (error: Exception) {
                passiveDetail = "passive: 无法监听（${error.javaClass.simpleName}）"
            }
        }
    }

    @Synchronized
    fun publish(point: GeoPoint, speedMetersPerSecond: Float, bearingDegrees: Float): InjectionReport {
        frameTimeMillis = System.currentTimeMillis()
        frameElapsedNanos = SystemClock.elapsedRealtimeNanos()
        samples.addLast(Sample(frameElapsedNanos, point))
        while (samples.size > MAX_SAMPLES ||
            samples.first.elapsedNanos < frameElapsedNanos - HISTORY_NANOS
        ) samples.removeFirst()
        val now = SystemClock.elapsedRealtime()
        val report = session.publish(point, speedMetersPerSecond, bearingDegrees, now)
        googleBridge.update(Location("fused").apply {
            latitude = point.latitude
            longitude = point.longitude
            altitude = 55.0
            accuracy = 2f
            time = frameTimeMillis
            elapsedRealtimeNanos = frameElapsedNanos
            speed = speedMetersPerSecond
            bearing = bearingDegrees
            verticalAccuracyMeters = 2f
            speedAccuracyMetersPerSecond = 0.2f
            bearingAccuracyDegrees = 2f
        })
        if (now >= nextPassiveReadAt) {
            nextPassiveReadAt = now + 2_000L
            passiveDetail = readPassive()
        }
        return report.copy(details = "${report.details}\n$passiveDetail\n${googleBridge.diagnostic}")
    }

    @Synchronized
    fun stop() {
        googleBridge.stop()
        session.stop()
        passiveListener?.let { runCatching { locationManager.removeUpdates(it) } }
        passiveListener = null
        samples.clear()
    }

    fun release() {
        stop()
        googleBridge.release()
    }

    @Suppress("DEPRECATION", "WrongConstant")
    private fun registerProvider(provider: String) {
        // Replaces an existing provider without a remove/add gap.
        locationManager.addTestProvider(
            provider,
            provider == LocationManager.NETWORK_PROVIDER,
            provider == LocationManager.GPS_PROVIDER,
            false,
            false,
            true,
            true,
            true,
            Criteria.POWER_LOW,
            Criteria.ACCURACY_FINE
        )
        ownedProviders += provider // Track before enabling/listening can fail.
        locationManager.setTestProviderEnabled(provider, true)
        listeners.remove(provider)?.let { runCatching { locationManager.removeUpdates(it) } }
        val listener = newListener()
        listeners[provider] = listener
        requestUpdates(provider, listener)
    }

    @SuppressLint("MissingPermission")
    private fun requestUpdates(provider: String, listener: LocationListener) {
        // Keep each provider requested on OEMs that otherwise idle unused providers.
        locationManager.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper())
    }

    private fun newListener() = object : LocationListener {
        override fun onLocationChanged(location: Location) = Unit
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    @Suppress("DEPRECATION")
    private fun verify(location: Location?): ProviderReadback {
        if (location == null) return ProviderReadback(false, "尚无系统缓存")
        if (!location.isFromMockProvider) return ProviderReadback(false, "回读为非模拟位置")
        val age = SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos
        if (age < 0L || age > MAX_AGE_NANOS) {
            return ProviderReadback(false, "回读已过期")
        }
        // Compare the matching frame, rather than a newer coordinate on a moving route.
        val sample = samples.firstOrNull { it.elapsedNanos == location.elapsedRealtimeNanos }
            ?: return ProviderReadback(false, "回读不属于本次注入")
        val actual = runCatching { GeoPoint(location.latitude, location.longitude) }.getOrNull()
            ?: return ProviderReadback(false, "回读坐标无效")
        if (sample.point.distanceTo(actual) > 5.0) {
            return ProviderReadback(false, "回读坐标与注入不一致")
        }
        return ProviderReadback(true, "模拟回读正常，延迟 ${age / 1_000_000L}ms")
    }

    @SuppressLint("MissingPermission")
    private fun readPassive(): String = try {
        "passive: ${verify(locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)).detail}"
    } catch (error: SecurityException) {
        throw error
    } catch (error: Exception) {
        "passive: 读取失败（${error.javaClass.simpleName}）"
    }

    private fun LocationManager.isLocationEnabledCompat(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLocationEnabled
        else isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            isProviderEnabled(LocationManager.NETWORK_PROVIDER)

    private companion object {
        const val MAX_SAMPLES = 600
        const val HISTORY_NANOS = 6_000_000_000L
        const val MAX_AGE_NANOS = 3_000_000_000L
    }
}
