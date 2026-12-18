package com.magiclocation.app.data

import android.content.Context
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationBookmark
import org.json.JSONArray
import org.json.JSONObject

class LocationRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "magic_location_preferences",
        Context.MODE_PRIVATE
    )

    fun lastLocation(): GeoPoint {
        val latitude = preferences.getString(KEY_LATITUDE, null)?.toDoubleOrNull()
        val longitude = preferences.getString(KEY_LONGITUDE, null)?.toDoubleOrNull()
        return if (latitude != null && longitude != null) {
            runCatching { GeoPoint(latitude, longitude) }.getOrDefault(GeoPoint.Default)
        } else {
            GeoPoint.Default
        }
    }

    fun saveLastLocation(point: GeoPoint) {
        preferences.edit()
            .putString(KEY_LATITUDE, point.latitude.toString())
            .putString(KEY_LONGITUDE, point.longitude.toString())
            .apply()
    }

    fun stepMeters(): Int = preferences.getInt(KEY_STEP_METERS, 100).coerceIn(10, 500)

    fun saveStepMeters(value: Int) {
        preferences.edit().putInt(KEY_STEP_METERS, value.coerceIn(10, 500)).apply()
    }

    fun overlayEnabled(): Boolean = preferences.getBoolean(KEY_OVERLAY_ENABLED, true)

    fun saveOverlayEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()
    }

    @Synchronized
    fun bookmarks(): List<LocationBookmark> {
        val raw = preferences.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val json = JSONArray(raw)
            buildList {
                for (index in 0 until json.length()) {
                    val item = json.getJSONObject(index)
                    add(
                        LocationBookmark(
                            id = item.getLong("id"),
                            name = item.getString("name"),
                            point = GeoPoint(
                                item.getDouble("latitude"),
                                item.getDouble("longitude")
                            )
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun addBookmark(name: String, point: GeoPoint): LocationBookmark {
        val bookmarks = bookmarks().toMutableList()
        val nextId = maxOf(System.currentTimeMillis(), (bookmarks.maxOfOrNull { it.id } ?: 0L) + 1)
        val bookmark = LocationBookmark(nextId, name.trim(), point)
        bookmarks.add(0, bookmark)
        saveBookmarks(bookmarks)
        return bookmark
    }

    @Synchronized
    fun deleteBookmark(id: Long) {
        saveBookmarks(bookmarks().filterNot { it.id == id })
    }

    private fun saveBookmarks(bookmarks: List<LocationBookmark>) {
        val json = JSONArray()
        bookmarks.forEach { bookmark ->
            json.put(
                JSONObject()
                    .put("id", bookmark.id)
                    .put("name", bookmark.name)
                    .put("latitude", bookmark.point.latitude)
                    .put("longitude", bookmark.point.longitude)
            )
        }
        preferences.edit().putString(KEY_BOOKMARKS, json.toString()).apply()
    }

    companion object {
        private const val KEY_LATITUDE = "last_latitude"
        private const val KEY_LONGITUDE = "last_longitude"
        private const val KEY_STEP_METERS = "step_meters"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_BOOKMARKS = "bookmarks"
    }
}
