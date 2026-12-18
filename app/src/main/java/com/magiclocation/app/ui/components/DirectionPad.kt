package com.magiclocation.app.ui.components

import android.view.ViewConfiguration
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.magiclocation.app.model.Direction
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DirectionPad(
    enabled: Boolean,
    onDirection: (Direction) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 52.dp,
    compact: Boolean = false
) {
    val spacing = if (compact) 2.dp else 8.dp
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        RepeatingDirectionButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDescription = "向北移动",
            enabled = enabled,
            size = buttonSize,
            onStep = { onDirection(Direction.NORTH) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
            RepeatingDirectionButton(
                icon = Icons.Rounded.KeyboardArrowLeft,
                contentDescription = "向西移动",
                enabled = enabled,
                size = buttonSize,
                onStep = { onDirection(Direction.WEST) }
            )
            Box(modifier = Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline
                )
            }
            RepeatingDirectionButton(
                icon = Icons.Rounded.KeyboardArrowRight,
                contentDescription = "向东移动",
                enabled = enabled,
                size = buttonSize,
                onStep = { onDirection(Direction.EAST) }
            )
        }
        RepeatingDirectionButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "向南移动",
            enabled = enabled,
            size = buttonSize,
            onStep = { onDirection(Direction.SOUTH) }
        )
    }
}

@Composable
private fun RepeatingDirectionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    onStep: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val repeatScope = rememberCoroutineScope()
    val background = if (enabled) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .indication(interactionSource, LocalIndication.current)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = contentDescription
                onClick {
                    if (enabled) onStep()
                    enabled
                }
            }
            .focusable(enabled, interactionSource)
            .pointerInput(enabled, onStep) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val press = PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)
                    var repeated = false
                    val repeatJob = repeatScope.launch {
                        delay(ViewConfiguration.getLongPressTimeout().toLong())
                        repeated = true
                        while (true) {
                            onStep()
                            delay(140L)
                        }
                    }
                    val up = waitForUpOrCancellation()
                    repeatJob.cancel()
                    if (up == null) {
                        interactionSource.tryEmit(PressInteraction.Cancel(press))
                    } else {
                        interactionSource.tryEmit(PressInteraction.Release(press))
                        if (!repeated) onStep()
                    }
                    down.consume()
                    up?.consume()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}
