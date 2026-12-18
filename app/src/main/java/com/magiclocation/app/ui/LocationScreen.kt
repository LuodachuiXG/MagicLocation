package com.magiclocation.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ControlCamera
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magiclocation.app.location.AppPermissionState
import com.magiclocation.app.model.Direction
import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationSessionState
import com.magiclocation.app.model.MovementMode
import com.magiclocation.app.model.SessionStatus
import com.magiclocation.app.ui.components.DirectionPad
import com.magiclocation.app.ui.components.LocationSigil
import com.magiclocation.app.ui.theme.CoordinateTextStyle

@Composable
fun LocationScreen(
    session: LocationSessionState,
    permissions: AppPermissionState,
    savedLocation: GeoPoint,
    latitude: String,
    longitude: String,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    mode: MovementMode,
    onModeChange: (MovementMode) -> Unit,
    durationSeconds: Int,
    onDurationChange: (Int) -> Unit,
    stepMeters: Int,
    onStepChange: (Int) -> Unit,
    onStepChangeFinished: () -> Unit,
    overlayEnabled: Boolean,
    onOverlayChange: (Boolean) -> Unit,
    onDirection: (Direction) -> Unit,
    onCancelRoute: () -> Unit,
    onLocationPermission: () -> Unit,
    onMockLocationSettings: () -> Unit,
    onSaveTarget: () -> Unit,
    onShowDemos: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val latitudeError = latitude.isNotBlank() && GeoPoint.parse(latitude, "0") == null
    val longitudeError = longitude.isNotBlank() && GeoPoint.parse("0", longitude) == null
    val displayPoint = session.currentPoint ?: savedLocation

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 16.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            StatusCard(
                session = session,
                point = displayPoint,
                onCopy = {
                    clipboard.setText(AnnotatedString(displayPoint.coordinates()))
                    onMessage("坐标已复制")
                },
                onCancelRoute = onCancelRoute
            )
        }
        if (session.providerDiagnostics.isNotBlank() || session.errorMessage != null) {
            item {
                ProviderDiagnosticsCard(session) {
                    clipboard.setText(AnnotatedString(
                        listOfNotNull(session.errorMessage, session.providerDiagnostics)
                            .joinToString("\n")
                    ))
                    onMessage("定位诊断已复制")
                }
            }
        }
        if (!permissions.readyToStart) {
            item {
                SetupCard(
                    permissions = permissions,
                    onLocationPermission = onLocationPermission,
                    onMockLocationSettings = onMockLocationSettings
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MovementMode.entries.forEachIndexed { index, itemMode ->
                        SegmentedButton(
                            selected = mode == itemMode,
                            onClick = { onModeChange(itemMode) },
                            shape = SegmentedButtonDefaults.itemShape(index, MovementMode.entries.size),
                            icon = {
                                Icon(
                                    imageVector = if (itemMode == MovementMode.JUMP) {
                                        Icons.Rounded.NearMe
                                    } else {
                                        Icons.Rounded.Route
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(if (itemMode == MovementMode.JUMP) "单点传送" else "平滑移动")
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("目标坐标", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = latitude,
                            onValueChange = onLatitudeChange,
                            modifier = Modifier.weight(1f),
                            label = { Text("纬度") },
                            placeholder = { Text("30.243500") },
                            textStyle = CoordinateTextStyle,
                            singleLine = true,
                            isError = latitudeError,
                            supportingText = if (latitudeError) {
                                { Text("范围 -90～90") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = longitude,
                            onValueChange = onLongitudeChange,
                            modifier = Modifier.weight(1f),
                            label = { Text("经度") },
                            placeholder = { Text("120.150000") },
                            textStyle = CoordinateTextStyle,
                            singleLine = true,
                            isError = longitudeError,
                            supportingText = if (longitudeError) {
                                { Text("范围 -180～180") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            val point = clipboard.getText()?.text?.let(GeoPoint::parseCoordinates)
                            if (point == null) {
                                onMessage("剪贴板中没有“纬度, 经度”格式的坐标")
                            } else {
                                onLatitudeChange(point.latitude.toString())
                                onLongitudeChange(point.longitude.toString())
                                onMessage("已粘贴坐标")
                            }
                        }) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("粘贴坐标")
                        }
                        TextButton(onClick = onSaveTarget) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("收藏目标")
                        }
                        TextButton(onClick = onShowDemos) {
                            Icon(Icons.Rounded.LocationCity, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("示例地点")
                        }
                    }
                }
            }
        }
        if (mode == MovementMode.ROUTE) {
            item {
                RouteSettings(
                    origin = session.currentPoint ?: savedLocation,
                    durationSeconds = durationSeconds,
                    onDurationChange = onDurationChange
                )
            }
        }
        item {
            DirectionControls(
                session = session,
                stepMeters = stepMeters,
                onStepChange = onStepChange,
                onStepChangeFinished = onStepChangeFinished,
                overlayEnabled = overlayEnabled,
                overlayPermissionGranted = permissions.overlay,
                onOverlayChange = onOverlayChange,
                onDirection = onDirection
            )
        }
    }
}

@Composable
private fun StatusCard(
    session: LocationSessionState,
    point: GeoPoint,
    onCopy: () -> Unit,
    onCancelRoute: () -> Unit
) {
    val running = session.status == SessionStatus.RUNNING
    val statusText = when {
        session.status == SessionStatus.STARTING -> "正在启动定位服务"
        session.status == SessionStatus.ERROR -> "模拟定位已中断"
        session.routeTarget != null -> "正在平滑移动"
        running -> "模拟定位已开启"
        else -> "准备就绪"
    }
    val statusDetail = when {
        session.routeTarget != null -> "还剩 ${session.routeRemainingSeconds} 秒到达目标"
        running -> "持续更新 GPS、Network 与系统 Fused"
        session.status == SessionStatus.ERROR -> "请检查系统设置后重新开始"
        else -> "选择坐标，开启你的定位魔法"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LocationSigil(
                    active = running,
                    contentDescription = statusText,
                    modifier = Modifier.size(112.dp)
                )
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (running) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = if (running) "运行中" else "待启动",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (running) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(statusText, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        statusDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (session.isRunning) "当前模拟位置" else "上次位置",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    SelectionContainer {
                        Text(
                            text = point.coordinates(),
                            style = CoordinateTextStyle.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "复制当前坐标")
                }
            }
            if (session.routeTarget != null && session.routeDurationSeconds > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = {
                        1f - session.routeRemainingSeconds.toFloat() / session.routeDurationSeconds
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = onCancelRoute, modifier = Modifier.align(Alignment.End)) {
                    Text("停在当前位置")
                }
            }
        }
    }
}

@Composable
private fun ProviderDiagnosticsCard(session: LocationSessionState, onCopy: () -> Unit) {
    Card(colors = CardDefaults.cardColors(
        containerColor = if (session.providerWarning) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow
    )) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (session.errorMessage != null) "定位诊断：已中断"
                        else "系统定位回读：${session.verifiedProviderCount}/3 路正常",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "复制定位诊断")
                }
            }
            SelectionContainer {
                Text(
                    listOfNotNull(session.errorMessage, session.providerDiagnostics).joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "回读反映 Android 系统定位。其他应用仍可能使用自己的定位服务或缓存。",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SetupCard(
    permissions: AppPermissionState,
    onLocationPermission: () -> Unit,
    onMockLocationSettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SettingsSuggest, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("完成系统准备", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "模拟定位由 Android 开发者功能提供，需要精确位置权限，并将本应用设为模拟位置信息应用。",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(modifier = Modifier.padding(top = 4.dp)) {
                if (!permissions.fineLocation) {
                    TextButton(onClick = onLocationPermission) { Text("授予位置权限") }
                }
                if (!permissions.mockLocationApp) {
                    TextButton(onClick = onMockLocationSettings) { Text("设置模拟位置应用") }
                }
            }
        }
    }
}

@Composable
private fun RouteSettings(
    origin: GeoPoint,
    durationSeconds: Int,
    onDurationChange: (Int) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.TripOrigin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("从当前位置出发", style = MaterialTheme.typography.titleMedium)
                    Text(
                        origin.coordinates(),
                        style = CoordinateTextStyle.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("移动时长", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "$durationSeconds 秒",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = durationSeconds.toFloat(),
                onValueChange = { onDurationChange(it.toInt().coerceIn(5, 300)) },
                valueRange = 5f..300f
            )
            Text(
                "启动后按实际经过时间平滑更新，方向微调会结束当前路线。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DirectionControls(
    session: LocationSessionState,
    stepMeters: Int,
    onStepChange: (Int) -> Unit,
    onStepChangeFinished: () -> Unit,
    overlayEnabled: Boolean,
    overlayPermissionGranted: Boolean,
    onOverlayChange: (Boolean) -> Unit,
    onDirection: (Direction) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ControlCamera, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("方向微调", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    "$stepMeters 米 / 次",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = stepMeters.toFloat(),
                onValueChange = { onStepChange((it / 10).toInt() * 10) },
                onValueChangeFinished = onStepChangeFinished,
                valueRange = 10f..500f,
                steps = 48
            )
            DirectionPad(
                enabled = session.status == SessionStatus.RUNNING,
                onDirection = onDirection,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Text(
                text = if (session.status == SessionStatus.RUNNING) {
                    "单击移动一次，长按连续移动"
                } else {
                    "启动模拟定位后即可使用方向键"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("悬浮方向键", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (overlayPermissionGranted) {
                            "在其他应用上持续控制位置"
                        } else {
                            "启用时前往系统设置授权"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = overlayEnabled, onCheckedChange = onOverlayChange)
            }
        }
    }
}
