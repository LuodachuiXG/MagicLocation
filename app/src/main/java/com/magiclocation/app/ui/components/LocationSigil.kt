package com.magiclocation.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun LocationSigil(
    active: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val container = MaterialTheme.colorScheme.primaryContainer
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.39f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(container.copy(alpha = 0.9f), container.copy(alpha = 0f)),
                    center = center,
                    radius = radius * 1.35f
                ),
                radius = radius * 1.35f
            )
            drawCircle(outline, radius = radius, style = Stroke(width = 1.dp.toPx()))
            drawArc(
                color = if (active) secondary else primary,
                startAngle = -74f,
                sweepAngle = 112f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = primary.copy(alpha = 0.6f),
                startAngle = 118f,
                sweepAngle = 92f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = outline,
                radius = radius * 0.72f,
                style = Stroke(width = 1.dp.toPx())
            )
            val tick = 8.dp.toPx()
            drawLine(primary, Offset(center.x, center.y - radius - tick), Offset(center.x, center.y - radius + tick), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(primary, Offset(center.x, center.y + radius - tick), Offset(center.x, center.y + radius + tick), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(primary, Offset(center.x - radius - tick, center.y), Offset(center.x - radius + tick, center.y), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(primary, Offset(center.x + radius - tick, center.y), Offset(center.x + radius + tick, center.y), 1.5.dp.toPx(), StrokeCap.Round)
            val sparkleCenter = Offset(center.x + radius * 0.72f, center.y - radius * 0.72f)
            val sparkleRadius = 7.dp.toPx()
            val sparkle = Path().apply {
                moveTo(sparkleCenter.x, sparkleCenter.y - sparkleRadius)
                quadraticTo(
                    sparkleCenter.x + sparkleRadius * 0.18f,
                    sparkleCenter.y - sparkleRadius * 0.18f,
                    sparkleCenter.x + sparkleRadius,
                    sparkleCenter.y
                )
                quadraticTo(
                    sparkleCenter.x + sparkleRadius * 0.18f,
                    sparkleCenter.y + sparkleRadius * 0.18f,
                    sparkleCenter.x,
                    sparkleCenter.y + sparkleRadius
                )
                quadraticTo(
                    sparkleCenter.x - sparkleRadius * 0.18f,
                    sparkleCenter.y + sparkleRadius * 0.18f,
                    sparkleCenter.x - sparkleRadius,
                    sparkleCenter.y
                )
                quadraticTo(
                    sparkleCenter.x - sparkleRadius * 0.18f,
                    sparkleCenter.y - sparkleRadius * 0.18f,
                    sparkleCenter.x,
                    sparkleCenter.y - sparkleRadius
                )
                close()
            }
            drawPath(sparkle, secondary)
        }
        Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = contentDescription,
            tint = if (active) secondary else primary,
            modifier = Modifier.fillMaxSize(0.23f)
        )
    }
}
