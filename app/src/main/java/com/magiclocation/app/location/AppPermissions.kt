package com.magiclocation.app.location

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat

data class AppPermissionState(
    val fineLocation: Boolean = false,
    val notifications: Boolean = true,
    val overlay: Boolean = false,
    val mockLocationApp: Boolean = false
) {
    val readyToStart: Boolean
        get() = fineLocation && mockLocationApp
}

object AppPermissions {
    fun read(context: Context): AppPermissionState {
        val fineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        return AppPermissionState(
            fineLocation = fineLocation,
            notifications = notifications,
            overlay = Settings.canDrawOverlays(context),
            mockLocationApp = isMockLocationApp(context)
        )
    }

    private fun isMockLocationApp(context: Context): Boolean {
        val selectedApp = Settings.Secure.getString(
            context.contentResolver,
            "mock_location_app"
        )
        if (selectedApp == context.packageName) return true
        val appOps = context.getSystemService(AppOpsManager::class.java)
        return try {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_MOCK_LOCATION,
                Process.myUid(),
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }
}
