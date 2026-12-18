package com.magiclocation.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.magiclocation.app.MainViewModel
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationBookmark
import com.magiclocation.app.model.MovementMode
import com.magiclocation.app.model.SessionStatus
import java.util.Locale

private enum class AppTab { LOCATION, BOOKMARKS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MagicLocationApp(
    viewModel: MainViewModel,
    onStartRequest: (() -> Unit) -> Unit,
    onLocationPermission: () -> Unit,
    onMockLocationSettings: () -> Unit,
    onOverlayRequest: (Boolean) -> Unit
) {
    val session by viewModel.session.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val savedLocation by viewModel.savedLocation.collectAsState()
    val savedStep by viewModel.stepMeters.collectAsState()
    val overlayEnabled by viewModel.overlayEnabled.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.LOCATION.name) }
    var latitude by rememberSaveable { mutableStateOf(savedLocation.latitude.toString()) }
    var longitude by rememberSaveable { mutableStateOf(savedLocation.longitude.toString()) }
    var modeName by rememberSaveable { mutableStateOf(session.mode.name) }
    var durationSeconds by rememberSaveable { mutableIntStateOf(60) }
    var stepMeters by rememberSaveable { mutableIntStateOf(savedStep) }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var showBookmarkDialog by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<LocationBookmark?>(null) }

    val mode = MovementMode.valueOf(modeName)
    val targetPoint = GeoPoint.parse(latitude, longitude)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    fun submitTarget() {
        val target = targetPoint ?: return
        if (session.isRunning) {
            viewModel.updateTarget(target, mode, durationSeconds)
        } else {
            viewModel.start(
                target = target,
                origin = session.currentPoint ?: savedLocation,
                mode = mode,
                durationSeconds = durationSeconds
            )
        }
    }

    fun requestBookmark() {
        if (targetPoint == null) {
            viewModel.showMessage("请先输入有效的纬度和经度")
        } else {
            showBookmarkDialog = true
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(if (selectedTab == AppTab.LOCATION.name) "魔法定位" else "收藏坐标")
                },
                navigationIcon = {
                    if (selectedTab == AppTab.LOCATION.name) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                },
                actions = {
                    if (selectedTab == AppTab.LOCATION.name) {
                        IconButton(onClick = { showGuide = true }) {
                            Icon(Icons.Rounded.HelpOutline, contentDescription = "使用指南")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column {
                if (selectedTab == AppTab.LOCATION.name) {
                    BottomActionBar(
                        status = session.status,
                        isRunning = session.isRunning,
                        mode = mode,
                        enabled = targetPoint != null && session.status != SessionStatus.STARTING,
                        onPrimary = {
                            if (session.isRunning) {
                                submitTarget()
                            } else {
                                onStartRequest(::submitTarget)
                            }
                        },
                        onStop = viewModel::stop
                    )
                }
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == AppTab.LOCATION.name,
                        onClick = { selectedTab = AppTab.LOCATION.name },
                        icon = { Icon(Icons.Rounded.NearMe, contentDescription = null) },
                        label = { Text("定位") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == AppTab.BOOKMARKS.name,
                        onClick = { selectedTab = AppTab.BOOKMARKS.name },
                        icon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                        label = { Text("收藏") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == AppTab.BOOKMARKS.name) {
                ExtendedFloatingActionButton(
                    onClick = ::requestBookmark,
                    icon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                    text = { Text("收藏目标坐标") }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { contentPadding ->
        if (selectedTab == AppTab.LOCATION.name) {
            LocationScreen(
                session = session,
                permissions = permissions,
                savedLocation = savedLocation,
                latitude = latitude,
                longitude = longitude,
                onLatitudeChange = { latitude = it },
                onLongitudeChange = { longitude = it },
                mode = mode,
                onModeChange = { modeName = it.name },
                durationSeconds = durationSeconds,
                onDurationChange = { durationSeconds = it },
                stepMeters = stepMeters,
                onStepChange = { stepMeters = it },
                onStepChangeFinished = { viewModel.updateStep(stepMeters) },
                overlayEnabled = overlayEnabled,
                onOverlayChange = onOverlayRequest,
                onDirection = viewModel::move,
                onCancelRoute = viewModel::cancelRoute,
                onLocationPermission = onLocationPermission,
                onMockLocationSettings = onMockLocationSettings,
                onSaveTarget = ::requestBookmark,
                onShowDemos = { selectedTab = AppTab.BOOKMARKS.name },
                onMessage = viewModel::showMessage,
                modifier = Modifier.padding(contentPadding)
            )
        } else {
            BookmarkScreen(
                bookmarks = bookmarks,
                onUse = { bookmark ->
                    latitude = bookmark.point.latitude.toString()
                    longitude = bookmark.point.longitude.toString()
                    selectedTab = AppTab.LOCATION.name
                    viewModel.showMessage("已填入 ${bookmark.name}")
                },
                onDelete = { deleteCandidate = it },
                modifier = Modifier.padding(contentPadding)
            )
        }
    }

    if (showBookmarkDialog && targetPoint != null) {
        var bookmarkName by remember { mutableStateOf("我的地点") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            icon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
            title = { Text("收藏目标坐标") },
            text = {
                Column {
                    Text(targetPoint.coordinates(), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = bookmarkName,
                        onValueChange = { bookmarkName = it },
                        label = { Text("地点名称") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = bookmarkName.isNotBlank(),
                    onClick = {
                        viewModel.addBookmark(bookmarkName, targetPoint)
                        showBookmarkDialog = false
                    }
                ) {
                    Text("收藏")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("取消") }
            }
        )
    }

    deleteCandidate?.let { bookmark ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("删除“${bookmark.name}”？") },
            text = { Text("此收藏坐标将从本机移除。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteBookmark(bookmark)
                    deleteCandidate = null
                }) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("取消") }
            }
        )
    }

    if (showGuide) {
        AlertDialog(
            onDismissRequest = { showGuide = false },
            icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
            title = { Text("第一次使用？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    GuideStep(1, "开启开发者选项", "在系统“关于手机”中连续点击版本号，直到提示已开启。")
                    GuideStep(2, "选择模拟位置信息应用", "在开发者选项中找到该设置，选择“魔法定位”。")
                    GuideStep(3, "允许系统权限", "允许精确位置权限；悬浮窗权限用于在其他应用上显示方向键。")
                    GuideStep(4, "开始模拟定位", "输入目标坐标并启动。停止前会由前台服务持续发送位置。")
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuide = false }) { Text("知道了") }
            },
            dismissButton = if (!permissions.mockLocationApp) {
                {
                    TextButton(onClick = {
                        showGuide = false
                        onMockLocationSettings()
                    }) {
                        Text("打开开发者选项")
                    }
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun BottomActionBar(
    status: SessionStatus,
    isRunning: Boolean,
    mode: MovementMode,
    enabled: Boolean,
    onPrimary: () -> Unit,
    onStop: () -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Button(
                onClick = onPrimary,
                enabled = enabled,
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Icon(
                    imageVector = when {
                        isRunning && mode == MovementMode.JUMP -> Icons.Rounded.LocationOn
                        isRunning -> Icons.Rounded.Route
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        status == SessionStatus.STARTING -> "正在启动"
                        isRunning && mode == MovementMode.JUMP -> "传送到此位置"
                        isRunning -> "向此位置移动"
                        mode == MovementMode.JUMP -> "开始模拟定位"
                        else -> "开始平滑移动"
                    }
                )
            }
            if (isRunning) {
                FilledTonalButton(onClick = onStop, modifier = Modifier.height(52.dp)) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("停止")
                }
            }
        }
    }
}

@Composable
private fun GuideStep(number: Int, title: String, description: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(28.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
