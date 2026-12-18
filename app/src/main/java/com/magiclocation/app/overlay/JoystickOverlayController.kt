package com.magiclocation.app.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.magiclocation.app.MainActivity
import com.magiclocation.app.data.LocationRepository
import com.magiclocation.app.location.MagicLocationService
import com.magiclocation.app.ui.components.DirectionPad
import com.magiclocation.app.ui.theme.MagicLocationTheme
import kotlin.math.roundToInt

class JoystickOverlayController(private val context: Context) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val repository = LocationRepository(context)
    private val lifecycleOwner = OverlayLifecycleOwner()
    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 24
        y = 480
    }
    private val composeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setContent {
            MagicLocationTheme {
                val session by MagicLocationService.state.collectAsState()
                JoystickContent(
                    stepMeters = session.stepMeters,
                    onOpenApp = ::openApp,
                    onSave = ::saveCurrentLocation,
                    onClose = { MagicLocationService.setOverlay(context, false) },
                    onDrag = ::moveWindow
                )
            }
        }
    }

    var isShowing: Boolean = false
        private set

    fun show() {
        if (isShowing || !Settings.canDrawOverlays(context)) return
        lifecycleOwner.onAttach()
        windowManager.addView(composeView, layoutParams)
        isShowing = true
    }

    fun dismiss() {
        if (!isShowing) return
        windowManager.removeView(composeView)
        isShowing = false
        lifecycleOwner.onDetach()
    }

    fun release() {
        dismiss()
        composeView.disposeComposition()
        lifecycleOwner.onDestroy()
    }

    private fun moveWindow(dx: Float, dy: Float) {
        if (!isShowing) return
        val metrics = context.resources.displayMetrics
        layoutParams.x = (layoutParams.x + dx).roundToInt()
            .coerceIn(0, (metrics.widthPixels - composeView.width).coerceAtLeast(0))
        layoutParams.y = (layoutParams.y + dy).roundToInt()
            .coerceIn(0, (metrics.heightPixels - composeView.height).coerceAtLeast(0))
        windowManager.updateViewLayout(composeView, layoutParams)
    }

    private fun openApp() {
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
    }

    private fun saveCurrentLocation() {
        val point = MagicLocationService.state.value.currentPoint ?: return
        repository.addBookmark("悬浮手柄收藏", point)
        MagicLocationService.notifyBookmarkChanged()
        Toast.makeText(context, "已收藏 ${point.coordinates()}", Toast.LENGTH_SHORT).show()
    }

    @Composable
    private fun JoystickContent(
        stepMeters: Int,
        onOpenApp: () -> Unit,
        onSave: () -> Unit,
        onClose: () -> Unit,
        onDrag: (Float, Float) -> Unit
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .width(216.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    RoundedCornerShape(28.dp)
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .pointerInput(onDrag) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onDrag(dragAmount.x, dragAmount.y)
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "拖动悬浮手柄",
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    IconButton(onClick = onOpenApp, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "打开魔法定位")
                    }
                    IconButton(onClick = onSave, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "收藏当前位置")
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "隐藏悬浮手柄")
                    }
                }
                DirectionPad(
                    enabled = true,
                    onDirection = { MagicLocationService.move(context, it) },
                    buttonSize = 52.dp,
                    compact = true
                )
                Text(
                    text = "每次 $stepMeters 米 · 长按连续移动",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )
            }
        }
    }
}

private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private var created = false

    override val lifecycle: Lifecycle = lifecycleRegistry
    override val viewModelStore: ViewModelStore = store
    override val savedStateRegistry: SavedStateRegistry = savedStateController.savedStateRegistry

    fun onAttach() {
        if (!created) {
            savedStateController.performAttach()
            savedStateController.performRestore(Bundle())
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            created = true
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDetach() {
        if (!created) return
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    fun onDestroy() {
        if (!created) return
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        created = false
    }
}
