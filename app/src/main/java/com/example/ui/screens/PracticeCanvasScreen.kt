package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GestureActionType
import com.example.data.MacroCoordinateSpace
import com.example.data.MacroStep
import com.example.data.PlaybackSettings
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.hypot

private data class RippleEffect(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val color: Color,
    val createdAtMs: Long,
)

@Composable
fun PracticeCanvasScreen(
    settings: PlaybackSettings,
    loadedSteps: List<MacroStep>,
    onSaveRecording: (name: String, steps: List<MacroStep>, widthPx: Int, heightPx: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var replayJob by remember { mutableStateOf<Job?>(null) }

    val canvasSteps = remember { mutableStateListOf<MacroStep>() }
    val ripples = remember { mutableStateListOf<RippleEffect>() }

    var canvasSize by remember { mutableStateOf(IntSize(1080, 1400)) }
    var lastEventEndMs by remember { mutableLongStateOf(0L) }
    var hitCount by remember { mutableIntStateOf(0) }
    var playStartMs by remember { mutableLongStateOf(0L) }
    var activeCursorNorm by remember { mutableStateOf<Offset?>(null) }
    var activeStepIdx by remember { mutableIntStateOf(-1) }
    var currentLoopDisplay by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var animTick by remember { mutableLongStateOf(0L) }
    val cursorPulse = remember { Animatable(0f) }

    // Seed visual preview from currently active macro if canvas is empty
    LaunchedEffect(loadedSteps) {
        if (canvasSteps.isEmpty() && !isRecording && loadedSteps.isNotEmpty()) {
            canvasSteps.addAll(loadedSteps)
        }
    }

    // Drive smooth ripple fade animation while ripples exist
    LaunchedEffect(ripples.size) {
        while (ripples.isNotEmpty()) {
            val now = SystemClock.uptimeMillis()
            animTick = now
            ripples.removeAll { now - it.createdAtMs > 580L }
            delay(16L)
        }
    }

    fun triggerRipple(normX: Float, normY: Float, color: Color) {
        val now = SystemClock.uptimeMillis()
        ripples.add(RippleEffect(now, normX, normY, color, now))
        animTick = now
    }

    fun stopPlayback() {
        replayJob?.cancel()
        replayJob = null
        isPlaying = false
        activeStepIdx = -1
        activeCursorNorm = null
    }

    fun startPlayback() {
        if (canvasSteps.isEmpty()) return
        stopPlayback()
        isRecording = false
        isPlaying = true
        hitCount = 0
        playStartMs = SystemClock.uptimeMillis()

        val speed = settings.speedMultiplier.coerceIn(0.25f, 20f)
        val stepsSnapshot = canvasSteps.toList()

        replayJob = scope.launch {
            var loop = 1
            while (settings.infiniteLoop || loop <= settings.loopCount.coerceAtLeast(1)) {
                currentLoopDisplay = loop
                for ((idx, step) in stepsSnapshot.withIndex()) {
                    val baseDelay = if (settings.useFixedDelay) settings.fixedDelayMs else step.delayBeforeMs
                    val jitteredDelay = if (settings.randomDelayPercent > 0 && baseDelay > 0L) {
                        val delta = (baseDelay * settings.randomDelayPercent) / 100L
                        if (delta > 0L) (baseDelay + kotlin.random.Random.nextLong(-delta, delta + 1L)).coerceAtLeast(10L) else baseDelay
                    } else baseDelay
                    val waitMs = (jitteredDelay / speed).toLong().coerceAtLeast(0L)
                    if (waitMs > 0L) delay(waitMs)

                    activeStepIdx = idx
                    val jitterNormX = if (settings.randomOffsetPx > 0) {
                        kotlin.random.Random.nextInt(-settings.randomOffsetPx, settings.randomOffsetPx + 1).toFloat() / canvasSize.width.coerceAtLeast(1)
                    } else 0f
                    val jitterNormY = if (settings.randomOffsetPx > 0) {
                        kotlin.random.Random.nextInt(-settings.randomOffsetPx, settings.randomOffsetPx + 1).toFloat() / canvasSize.height.coerceAtLeast(1)
                    } else 0f
                    val startPos = Offset(
                        (step.normStartX + jitterNormX).coerceIn(0.02f, 0.98f),
                        (step.normStartY + jitterNormY).coerceIn(0.02f, 0.98f),
                    )
                    activeCursorNorm = startPos

                    val rippleColor = when (step.type) {
                        GestureActionType.TAP -> extras.playAccent
                        GestureActionType.LONG_PRESS -> extras.timingAccent
                        GestureActionType.SWIPE -> extras.recAccent
                    }
                    triggerRipple(startPos.x, startPos.y, rippleColor)
                    hitCount++

                    scope.launch {
                        cursorPulse.snapTo(1f)
                        cursorPulse.animateTo(0f, animationSpec = tween(220))
                    }

                    val baseDur = if (step.type == GestureActionType.TAP) settings.tapDurationMs else step.durationMs
                    val dur = (baseDur / speed).toLong().coerceIn(30L, 4_000L)
                    if (step.type == GestureActionType.SWIPE && step.normEndX != null && step.normEndY != null) {
                        val endPos = Offset(
                            (step.normEndX + jitterNormX).coerceIn(0.02f, 0.98f),
                            (step.normEndY + jitterNormY).coerceIn(0.02f, 0.98f),
                        )
                        val frameMs = 16L
                        val frames = (dur / frameMs).coerceAtLeast(1L)
                        for (f in 1..frames) {
                            val t = f.toFloat() / frames.toFloat()
                            activeCursorNorm = Offset(
                                x = startPos.x + (endPos.x - startPos.x) * t,
                                y = startPos.y + (endPos.y - startPos.y) * t,
                            )
                            delay(frameMs)
                        }
                        triggerRipple(endPos.x, endPos.y, extras.recAccent)
                    } else {
                        delay(dur)
                    }
                }
                val hasNext = settings.infiniteLoop || loop < settings.loopCount
                if (hasNext && settings.loopIntervalMs > 0L) {
                    delay(settings.loopIntervalMs)
                }
                loop++
            }
            isPlaying = false
            activeStepIdx = -1
            activeCursorNorm = null
        }
    }

    val elapsedPlaySec = if (playStartMs > 0L && hitCount > 0) {
        ((SystemClock.uptimeMillis() - playStartMs) / 1000f).coerceAtLeast(0.1f)
    } else 1f
    val cpsValue = if (hitCount > 0 && isPlaying) hitCount / elapsedPlaySec else 0f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact telemetry strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CanvasStat("PASOS", "${canvasSteps.size}", MaterialTheme.colorScheme.onSurface)
                    CanvasStat("CLICS", "$hitCount", extras.playAccent)
                    CanvasStat(
                        "CPS",
                        String.format(Locale.US, "%.1f", cpsValue),
                        extras.timingAccent,
                    )
                    CanvasStat(
                        "CICLO",
                        when {
                            isPlaying && settings.infiniteLoop -> "∞"
                            isPlaying -> "$currentLoopDisplay/${settings.loopCount}"
                            settings.infiniteLoop -> "∞"
                            else -> "0/${settings.loopCount}"
                        },
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Interactive Recording & Replay Grid Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(extras.oledSurface)
                    .testTag("practice_canvas_surface"),
            ) {
                val borderColor = when {
                    isRecording -> extras.recAccent
                    isPlaying -> extras.playAccent
                    else -> extras.hairline
                }
                var swipeStartPx by remember { mutableStateOf<Offset?>(null) }
                var swipeCurrentPx by remember { mutableStateOf<Offset?>(null) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(isRecording, isPlaying) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (isPlaying) return@awaitEachGesture

                                val downPos = down.position
                                val downTime = SystemClock.uptimeMillis()
                                swipeStartPx = downPos
                                swipeCurrentPx = downPos

                                var latestPos = downPos
                                var upTime = downTime
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) break
                                    latestPos = change.position
                                    swipeCurrentPx = latestPos
                                    if (!change.pressed) {
                                        upTime = SystemClock.uptimeMillis()
                                        change.consume()
                                        break
                                    }
                                }

                                swipeStartPx = null
                                swipeCurrentPx = null

                                val w = canvasSize.width.coerceAtLeast(1)
                                val h = canvasSize.height.coerceAtLeast(1)
                                val normStartX = (downPos.x / w).coerceIn(0f, 1f)
                                val normStartY = (downPos.y / h).coerceIn(0f, 1f)
                                val normEndX = (latestPos.x / w).coerceIn(0f, 1f)
                                val normEndY = (latestPos.y / h).coerceIn(0f, 1f)
                                val dist = hypot(
                                    (latestPos.x - downPos.x).toDouble(),
                                    (latestPos.y - downPos.y).toDouble(),
                                )
                                val duration = (upTime - downTime).coerceIn(50L, 6_000L)

                                if (isRecording) {
                                    val type = when {
                                        dist > 42.0 -> GestureActionType.SWIPE
                                        duration >= 450L -> GestureActionType.LONG_PRESS
                                        else -> GestureActionType.TAP
                                    }
                                    val delayBefore = if (canvasSteps.isEmpty()) 180L
                                    else (downTime - lastEventEndMs).coerceIn(40L, 8_000L)
                                    lastEventEndMs = upTime

                                    canvasSteps.add(
                                        MacroStep(
                                            orderIndex = canvasSteps.size,
                                            type = type,
                                            startX = downPos.x,
                                            startY = downPos.y,
                                            endX = if (type == GestureActionType.SWIPE) latestPos.x else null,
                                            endY = if (type == GestureActionType.SWIPE) latestPos.y else null,
                                            delayBeforeMs = delayBefore,
                                            durationMs = if (type == GestureActionType.TAP) 70L else duration,
                                            coordinateSpace = MacroCoordinateSpace.CANVAS,
                                            normStartX = normStartX,
                                            normStartY = normStartY,
                                            normEndX = if (type == GestureActionType.SWIPE) normEndX else null,
                                            normEndY = if (type == GestureActionType.SWIPE) normEndY else null,
                                        ),
                                    )
                                    triggerRipple(
                                        normStartX,
                                        normStartY,
                                        when (type) {
                                            GestureActionType.TAP -> extras.playAccent
                                            GestureActionType.LONG_PRESS -> extras.timingAccent
                                            GestureActionType.SWIPE -> extras.recAccent
                                        },
                                    )
                                    hitCount++
                                } else {
                                    hitCount++
                                    triggerRipple(normStartX, normStartY, extras.playAccent)
                                }
                            }
                        },
                ) {
                    // Read animTick to re-draw smoothly for ripples
                    val now = animTick

                    // Subtle dotted studio grid
                    val spacing = 28.dp.toPx()
                    var gx = spacing
                    while (gx < size.width) {
                        var gy = spacing
                        while (gy < size.height) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = 1.5.dp.toPx(),
                                center = Offset(gx, gy),
                            )
                            gy += spacing
                        }
                        gx += spacing
                    }

                    // Dashed connectors between steps
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    for (i in 0 until canvasSteps.size - 1) {
                        val a = canvasSteps[i]
                        val b = canvasSteps[i + 1]
                        val ax = (a.normEndX ?: a.normStartX) * size.width
                        val ay = (a.normEndY ?: a.normStartY) * size.height
                        val bx = b.normStartX * size.width
                        val by = b.normStartY * size.height
                        drawLine(
                            color = Color.White.copy(alpha = 0.16f),
                            start = Offset(ax, ay),
                            end = Offset(bx, by),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                    }

                    // Draw live swipe preview while dragging
                    val ds = swipeStartPx
                    val dc = swipeCurrentPx
                    if (isRecording && ds != null && dc != null && hypot((dc.x - ds.x).toDouble(), (dc.y - ds.y).toDouble()) > 24.0) {
                        drawLine(
                            color = extras.recAccent.copy(alpha = 0.7f),
                            start = ds,
                            end = dc,
                            strokeWidth = 3.dp.toPx(),
                        )
                    }

                    // Draw recorded step markers
                    canvasSteps.forEachIndexed { idx, step ->
                        val sx = step.normStartX * size.width
                        val sy = step.normStartY * size.height
                        val stepColor = when (step.type) {
                            GestureActionType.TAP -> extras.playAccent
                            GestureActionType.LONG_PRESS -> extras.timingAccent
                            GestureActionType.SWIPE -> extras.recAccent
                        }
                        val isCurrent = idx == activeStepIdx

                        if (step.type == GestureActionType.SWIPE && step.normEndX != null && step.normEndY != null) {
                            val ex = step.normEndX * size.width
                            val ey = step.normEndY * size.height
                            drawLine(
                                color = stepColor.copy(alpha = if (isCurrent) 0.95f else 0.55f),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = if (isCurrent) 4.dp.toPx() else 2.5.dp.toPx(),
                            )
                            drawCircle(
                                color = stepColor,
                                radius = 5.dp.toPx(),
                                center = Offset(ex, ey),
                            )
                        }

                        drawCircle(
                            color = stepColor.copy(alpha = if (isCurrent) 0.35f else 0.16f),
                            radius = if (isCurrent) 22.dp.toPx() else 15.dp.toPx(),
                            center = Offset(sx, sy),
                        )
                        drawCircle(
                            color = stepColor,
                            radius = 12.dp.toPx(),
                            center = Offset(sx, sy),
                            style = Stroke(width = 2.dp.toPx()),
                        )

                        val label = "${idx + 1}"
                        val measured = textMeasurer.measure(
                            text = label,
                            style = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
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

                    // Draw expanding ripple feedback rings
                    ripples.forEach { ripple ->
                        val age = (now - ripple.createdAtMs).coerceIn(0L, 580L)
                        val progress = age / 580f
                        val cx = ripple.normX * size.width
                        val cy = ripple.normY * size.height
                        drawCircle(
                            color = ripple.color.copy(alpha = (1f - progress) * 0.7f),
                            radius = (12f + progress * 46f).dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = (3f * (1f - progress)).coerceAtLeast(0.8f).dp.toPx()),
                        )
                    }

                    // Draw animated playback cursor reticle
                    activeCursorNorm?.let { norm ->
                        val cx = norm.x * size.width
                        val cy = norm.y * size.height
                        val extraR = cursorPulse.value * 10.dp.toPx()
                        drawCircle(
                            color = extras.playAccent.copy(alpha = 0.28f),
                            radius = 20.dp.toPx() + extraR,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 7.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                    }
                }

                // Helper overlay when canvas is empty
                if (canvasSteps.isEmpty() && !isRecording) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Lienzo de prueba",
                            style = MaterialTheme.typography.titleLarge,
                            color = extras.oledTextPrimary,
                        )
                        Text(
                            text = "Pulsa «Grabar» y toca, mantén o desliza aquí para capturar una secuencia al instante.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.oledTextMuted,
                        )
                    }
                }

                // Border frame + mode pill
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = borderColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Text(
                        text = when {
                            isRecording -> "● GRABANDO EN LIENZO"
                            isPlaying -> "▶ REPRODUCIENDO"
                            else -> "SIN PERMISOS · LISTO"
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isRecording -> extras.recAccent
                            isPlaying -> extras.playAccent
                            else -> extras.oledTextMuted
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // Subtle perimeter stroke matching mode
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    Surface(
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = if (isRecording || isPlaying) 2.dp else 1.dp,
                            color = borderColor,
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                }
            }

            // Bottom canvas action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (isPlaying) stopPlayback()
                        isRecording = !isRecording
                        if (isRecording) {
                            lastEventEndMs = SystemClock.uptimeMillis()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) extras.recAccent else extras.recContainer,
                        contentColor = if (isRecording) Color.White else extras.recAccent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("canvas_record_button"),
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRecording) "Listo" else "Grabar")
                }

                Button(
                    onClick = {
                        if (isPlaying) stopPlayback() else startPlayback()
                    },
                    enabled = canvasSteps.isNotEmpty() || isPlaying,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlaying) extras.recAccent else extras.playAccent,
                        contentColor = if (isPlaying) Color.White else Color(0xFF042217),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("canvas_play_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPlaying) "Parar" else "Repro")
                }

                FilledTonalButton(
                    onClick = { showSaveDialog = true },
                    enabled = canvasSteps.isNotEmpty() && !isPlaying,
                    modifier = Modifier.testTag("canvas_save_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Guardar macro", modifier = Modifier.size(18.dp))
                }

                IconButton(
                    onClick = {
                        stopPlayback()
                        isRecording = false
                        canvasSteps.clear()
                        hitCount = 0
                    },
                    enabled = canvasSteps.isNotEmpty() || hitCount > 0,
                    modifier = Modifier.testTag("canvas_clear_button"),
                ) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = "Limpiar lienzo",
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Guardar secuencia") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Nombre del macro") },
                    placeholder = { Text("Ej. Combo rápido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveDialog = false
                        onSaveRecording(
                            name.ifBlank { "Secuencia táctil" },
                            canvasSteps.toList(),
                            canvasSize.width,
                            canvasSize.height,
                        )
                    },
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun CanvasStat(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
