package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.example.data.GestureActionType
import com.example.data.MacroStep
import com.example.ui.theme.TinyTapThemeExtras

@Composable
fun MacroMiniTrajectory(
    steps: List<MacroStep>,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors

    Box(
        modifier = modifier
            .size(width = 62.dp, height = 84.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(extras.oledSurface)
            .border(1.dp, extras.hairline, RoundedCornerShape(12.dp)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val pad = 7.dp.toPx()
            val innerW = (size.width - pad * 2f).coerceAtLeast(1f)
            val innerH = (size.height - pad * 2f).coerceAtLeast(1f)

            // Subtle corner dots
            drawCircle(Color.White.copy(alpha = 0.08f), 1.dp.toPx(), Offset(pad, pad))
            drawCircle(Color.White.copy(alpha = 0.08f), 1.dp.toPx(), Offset(size.width - pad, pad))
            drawCircle(Color.White.copy(alpha = 0.08f), 1.dp.toPx(), Offset(pad, size.height - pad))
            drawCircle(Color.White.copy(alpha = 0.08f), 1.dp.toPx(), Offset(size.width - pad, size.height - pad))

            val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
            for (i in 0 until steps.size - 1) {
                val a = steps[i]
                val b = steps[i + 1]
                val ax = pad + (a.normEndX ?: a.normStartX).coerceIn(0f, 1f) * innerW
                val ay = pad + (a.normEndY ?: a.normStartY).coerceIn(0f, 1f) * innerH
                val bx = pad + b.normStartX.coerceIn(0f, 1f) * innerW
                val by = pad + b.normStartY.coerceIn(0f, 1f) * innerH
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(ax, ay),
                    end = Offset(bx, by),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                )
            }

            steps.take(16).forEach { step ->
                val sx = pad + step.normStartX.coerceIn(0f, 1f) * innerW
                val sy = pad + step.normStartY.coerceIn(0f, 1f) * innerH
                val dotColor = when (step.type) {
                    GestureActionType.TAP -> extras.playAccent
                    GestureActionType.LONG_PRESS -> extras.timingAccent
                    GestureActionType.SWIPE -> extras.recAccent
                }
                if (step.type == GestureActionType.SWIPE && step.normEndX != null && step.normEndY != null) {
                    val ex = pad + step.normEndX.coerceIn(0f, 1f) * innerW
                    val ey = pad + step.normEndY.coerceIn(0f, 1f) * innerH
                    drawLine(dotColor.copy(alpha = 0.8f), Offset(sx, sy), Offset(ex, ey), 1.8.dp.toPx())
                    drawCircle(dotColor, 2.dp.toPx(), Offset(ex, ey))
                }
                drawCircle(dotColor.copy(alpha = 0.28f), 4.5.dp.toPx(), Offset(sx, sy))
                drawCircle(dotColor, 2.5.dp.toPx(), Offset(sx, sy))
            }
        }
    }
}
