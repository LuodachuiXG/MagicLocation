package com.magiclocation.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeveloperMode
import com.magiclocation.app.ui.MagicLocationApp
import com.magiclocation.app.ui.theme.MagicLocationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var pendingAction: (() -> Unit)? = null
    private var notificationRequested = false
    private var showMockLocationDialog by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refresh()
        val action = pendingAction ?: return@registerForActivityResult
        val permissions = viewModel.permissions.value
        when {
            !permissions.fineLocation -> {
                pendingAction = null
                viewModel.showMessage("需要精确位置权限才能启动模拟定位服务")
            }
            !permissions.mockLocationApp -> showMockLocationDialog = true
            else -> {
                pendingAction = null
                runWhenReady(action)
            }
        }
    }

    private val developerSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refresh()
        val action = pendingAction
        if (action != null) {
            if (viewModel.permissions.value.mockLocationApp) {
                pendingAction = null
                runWhenReady(action)
            } else {
                pendingAction = null
                viewModel.showMessage("请在开发者选项中选择魔法定位作为模拟位置信息应用")
            }
        }
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refresh()
        val granted = viewModel.permissions.value.overlay
        viewModel.setOverlayEnabled(granted)
        if (!granted) viewModel.showMessage("未授予悬浮窗权限，仍可使用应用内方向键")
        pendingAction?.let { action ->
            pendingAction = null
            action()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MagicLocationTheme {
                MagicLocationApp(
                    viewModel = viewModel,
                    onStartRequest = ::runWhenReady,
                    onLocationPermission = ::requestLocationPermission,
                    onMockLocationSettings = {
                        pendingAction = null
                        openDeveloperSettings()
                    },
                    onOverlayRequest = ::requestOverlay
                )
                if (showMockLocationDialog) {
                    AlertDialog(
                        onDismissRequest = {
                            showMockLocationDialog = false
                            pendingAction = null
                        },
                        icon = { Icon(Icons.Rounded.DeveloperMode, contentDescription = null) },
                        title = { Text("选择模拟位置信息应用") },
                        text = {
                            Text("在开发者选项中找到“选择模拟位置信息应用”，选择“魔法定位”。返回后即可继续启动。")
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showMockLocationDialog = false
                                openDeveloperSettings()
                            }) {
                                Text("打开开发者选项")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showMockLocationDialog = false
                                pendingAction = null
                            }) {
                                Text("取消")
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun runWhenReady(action: () -> Unit) {
        val permissions = viewModel.permissions.value
        when {
            !permissions.fineLocation -> {
                pendingAction = action
                requestLocationPermission()
            }
            !permissions.mockLocationApp -> {
                pendingAction = action
                showMockLocationDialog = true
            }
            !permissions.notifications && !notificationRequested -> {
                notificationRequested = true
                pendingAction = action
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                } else {
                    pendingAction = null
                    action()
                }
            }
            viewModel.overlayEnabled.value && !permissions.overlay -> {
                pendingAction = action
                requestOverlay(true)
            }
            else -> action()
        }
    }

    private fun requestLocationPermission() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun openDeveloperSettings() {
        try {
            developerSettingsLauncher.launch(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            developerSettingsLauncher.launch(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun requestOverlay(enabled: Boolean) {
        if (!enabled) {
            viewModel.setOverlayEnabled(false)
            return
        }
        if (viewModel.permissions.value.overlay) {
            viewModel.setOverlayEnabled(true)
        } else {
            overlaySettingsLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
