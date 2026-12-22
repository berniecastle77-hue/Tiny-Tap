package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GestureActionType
import com.example.data.MacroStep
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import kotlin.math.hypot

@Composable
fun MacroPathEditorCanvas(
    steps: List<MacroStep>,
    screenWidth: Int,
    screenHeight: Int,
    onStepMoved: (index: Int, updated: MacroStep) -> Unit,
    onEditSelectedStep: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors
    val textMeasurer = rememberTextMeasurer()

    var selectedIndex by remember { mutableIntStateOf(if (steps.isNotEmpty()) 0 else -1) }
    var draggingEndPoint by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize(1000, 1400)) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = extras.oledSurface,
            border = BorderStroke(1.dp, extras.hairline),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(steps) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                val h = canvasSize.height.coerceAtLeast(1).toFloat()

                                // Find nearest draggable node or swipe end-point
                                var hitIdx = -1
                                var hitIsEnd = false
                                var bestDist = 72f

                                steps.forEachIndexed { idx, step ->
                                    val sx = step.normStartX * w
                                    val sy = step.normStartY * h
                                    val dStart = hypot((down.position.x - sx).toDouble(), (down.position.y - sy).toDouble()).toFloat()
                                    if (dStart < bestDist) {
                                        bestDist = dStart
                                        hitIdx = idx
                                        hitIsEnd = false
                                    }
                                    if (step.type == GestureActionType.SWIPE && step.normEndX != null && step.normEndY != null) {
                                        val ex = step.normEndX * w
                                        val ey = step.normEndY * h
                                        val dEnd = hypot((down.position.x - ex).toDouble(), (down.position.y - ey).toDouble()).toFloat()
                                        if (dEnd < bestDist) {
                                            bestDist = dEnd
                                            hitIdx = idx
                                            hitIsEnd = true
                                        }
                                    }
                                }

                                if (hitIdx == -1) return@awaitEachGesture
                                selectedIndex = hitIdx
                                draggingEndPoint = hitIsEnd
                                down.consume()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val nx = (change.position.x / w).coerceIn(0.03f, 0.97f)
                                    val ny = (change.position.y / h).coerceIn(0.03f, 0.97f)
                                    val current = steps.getOrNull(hitIdx) ?: break
                                    val updated = if (draggingEndPoint) {
                                        current.copy(
                                            normEndX = nx,
                                            normEndY = ny,
                                            endX = nx * screenWidth.coerceAtLeast(1),
                                            endY = ny * screenHeight.coerceAtLeast(1),
                                        )
                                    } else {
                                        current.copy(
                                            normStartX = nx,
                                            normStartY = ny,
                                            startX = nx * screenWidth.coerceAtLeast(1),
                                            startY = ny * screenHeight.coerceAtLeast(1),
                                        )
                                    }
                                    onStepMoved(hitIdx, updated)
                                    change.consume()
                                }
                            }
                        },
                ) {
                    // Dotted background grid
                    val spacing = 26.dp.toPx()
                    var gx = spacing
                    while (gx < size.width) {
                        var gy = spacing
                        while (gy < size.height) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = 1.4.dp.toPx(),
                                center = Offset(gx, gy),
                            )
                            gy += spacing
                        }
                        gx += spacing
                    }

                    // Dashed path connectors
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    for (i in 0 until steps.size - 1) {
                        val a = steps[i]
                        val b = steps[i + 1]
                        val ax = (a.normEndX ?: a.normStartX) * size.width
                        val ay = (a.normEndY ?: a.normStartY) * size.height
                        val bx = b.normStartX * size.width
                        val by = b.normStartY * size.height
                        drawLine(
                            color = Color.White.copy(alpha = 0.2f),
                            start = Offset(ax, ay),
                            end = Offset(bx, by),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = dash,
                        )
                    }

                    steps.forEachIndexed { idx, step ->
                        val sx = step.normStartX * size.width
                        val sy = step.normStartY * size.height
                        val isSelected = idx == selectedIndex
                        val color = when (step.type) {
                            GestureActionType.TAP -> extras.playAccent
                            GestureActionType.LONG_PRESS -> extras.timingAccent
                            GestureActionType.SWIPE -> extras.recAccent
                        }

                        if (step.type == GestureActionType.SWIPE && step.normEndX != null && step.normEndY != null) {
                            val ex = step.normEndX * size.width
                            val ey = step.normEndY * size.height
                            drawLine(
                                color = color.copy(alpha = if (isSelected) 0.95f else 0.55f),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 3.dp.toPx(),
                            )
                            drawCircle(
                                color = color,
                                radius = if (isSelected) 11.dp.toPx() else 8.dp.toPx(),
                                center = Offset(ex, ey),
                            )
                        }

                        drawCircle(
                            color = color.copy(alpha = if (isSelected) 0.35f else 0.16f),
                            radius = if (isSelected) 24.dp.toPx() else 18.dp.toPx(),
                            center = Offset(sx, sy),
                        )
                        drawCircle(
                            color = if (isSelected) Color.White else color,
                            radius = 15.dp.toPx(),
                            center = Offset(sx, sy),
                            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 2.dp.toPx()),
                        )

                        val label = "${idx + 1}"
                        val measured = textMeasurer.measure(
                            text = label,
                            style = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White,
                            ),
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                sx - measured.size.width / 2f,
                                sy - measured.size.height / 2f,
                            ),
                        )
                    }
                }

                Text(
                    text = "ARRASTRA CUALQUIER PUNTO PARA AJUSTAR",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.oledTextMuted,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        // Selected node inspector bar
        val selectedStep = steps.getOrNull(selectedIndex)
        if (selectedStep != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "#${selectedIndex + 1}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.playAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    GestureTypeBadge(type = selectedStep.type)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "X: ${selectedStep.startX.toInt()}  Y: ${selectedStep.startY.toInt()}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "Espera ${selectedStep.delayBeforeMs}ms · ${selectedStep.durationMs}ms",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = { onEditSelectedStep(selectedIndex) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ajustar")
                    }
                }
            }
        }
    }
}
