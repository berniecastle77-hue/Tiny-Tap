package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EngineMode
import com.example.data.EngineStatus
import com.example.data.Macro
import com.example.data.MacroStep
import com.example.data.PlaybackSettings
import com.example.ui.components.GestureTypeBadge
import com.example.ui.components.OledReadoutStrip
import com.example.ui.components.ServiceStatusBanner
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import com.example.ui.util.formatDurationMs
import com.example.ui.util.formatSpeed

private val SPEED_PRESETS = listOf(0.5f, 1.0f, 2.0f, 5.0f, 10.0f)
private val COUNTDOWN_PRESETS = listOf(0, 1, 3, 5)

@Composable
fun ControlDeckScreen(
    engineStatus: EngineStatus,
    isAccessibilityEnabledInSettings: Boolean,
    settings: PlaybackSettings,
    activeMacro: Macro?,
    activeSteps: List<MacroStep>,
    onOpenAccessibilitySetup: () -> Unit,
    onRecordClick: () -> Unit,
    onPlayClick: () -> Unit,
    onStopClick: () -> Unit,
    onToggleOverlay: () -> Unit,
    onScheduleClick: () -> Unit,
    onAddFloatingTarget: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onLoopCountChange: (Int) -> Unit,
    onToggleInfiniteLoop: () -> Unit,
    onCountdownSelected: (Int) -> Unit,
    onOpenEditor: (Long) -> Unit,
    onOpenCanvas: () -> Unit,
    onShareActive: (Macro) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ServiceStatusBanner(
                    isServiceConnected = engineStatus.isServiceConnected,
                    isEnabledInSettings = isAccessibilityEnabledInSettings,
                    onActionClick = onOpenAccessibilitySetup,
                )
            }

            // Hero TinyTask-style hardware transport deck
            item {
                val deckGradient = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.surface,
                    ),
                )
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, extras.hairline),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(deckGradient, RoundedCornerShape(24.dp))
                        .testTag("tinytask_deck_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "PANEL TINYTASK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Control de grabación",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (engineStatus.isOverlayVisible) extras.playContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                border = BorderStroke(
                                    1.dp,
                                    if (engineStatus.isOverlayVisible) extras.playAccent.copy(alpha = 0.5f)
                                    else extras.hairline,
                                ),
                            ) {
                                Text(
                                    text = if (engineStatus.isOverlayVisible) "BARRA ON" else "BARRA OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (engineStatus.isOverlayVisible) extras.playAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        OledReadoutStrip(
                            status = engineStatus.copy(
                                targetLoops = settings.loopCount,
                                infiniteLoop = settings.infiniteLoop,
                            ),
                            fallbackMacroName = activeMacro?.name ?: "",
                            fallbackStepCount = activeSteps.size,
                        )

                        // Iconic 4-key tactile hardware toolbar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DeckTransportKey(
                                label = if (engineStatus.mode == EngineMode.RECORDING) "Listo" else "Grabar",
                                icon = Icons.Rounded.FiberManualRecord,
                                accent = extras.recAccent,
                                container = extras.recContainer,
                                isActive = engineStatus.mode == EngineMode.RECORDING,
                                onClick = onRecordClick,
                                testTag = "deck_record_button",
                                modifier = Modifier.weight(1f),
                            )
                            val isRunning = engineStatus.mode == EngineMode.PLAYING
                            val isPaused = engineStatus.mode == EngineMode.PAUSED
                            val isWaiting = engineStatus.mode == EngineMode.COUNTDOWN || engineStatus.mode == EngineMode.SCHEDULED
                            DeckTransportKey(
                                label = when {
                                    isRunning -> "Pausa"
                                    isPaused -> "Seguir"
                                    isWaiting -> "Espera"
                                    else -> "Repro"
                                },
                                icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                accent = if (isPaused || isWaiting) extras.timingAccent else extras.playAccent,
                                container = if (isPaused || isWaiting) extras.timingContainer else extras.playContainer,
                                isActive = isRunning || isPaused || isWaiting,
                                onClick = onPlayClick,
                                testTag = "deck_play_button",
                                modifier = Modifier.weight(1f),
                            )
                            DeckTransportKey(
                                label = "Parar",
                                icon = Icons.Rounded.Stop,
                                accent = MaterialTheme.colorScheme.onSurface,
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                isActive = false,
                                onClick = onStopClick,
                                testTag = "deck_stop_button",
                                modifier = Modifier.weight(1f),
                            )
                            DeckTransportKey(
                                label = if (engineStatus.isOverlayVisible) "Ocultar" else "Flotar",
                                icon = Icons.Rounded.Layers,
                                accent = extras.timingAccent,
                                container = extras.timingContainer,
                                isActive = engineStatus.isOverlayVisible,
                                onClick = onToggleOverlay,
                                testTag = "deck_overlay_button",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Secondary pro shortcuts: Schedule start & Multi-point floating target
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onScheduleClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deck_schedule_button"),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Programar")
                            }
                            FilledTonalButton(
                                onClick = onAddFloatingTarget,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = extras.playContainer,
                                    contentColor = extras.playAccent,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deck_add_target_button"),
                            ) {
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (engineStatus.targetPinCount > 0) "+ Punto (${engineStatus.targetPinCount})"
                                    else "+ Multi-punto",
                                )
                            }
                        }
                    }
                }
            }

            // Playback Preferences Strip (TinyTask Prefs)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Speed selector
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = extras.playAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Velocidad de reproducción",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatSpeed(settings.speedMultiplier),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.playAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SPEED_PRESETS.forEach { speed ->
                                val selected = kotlin.math.abs(settings.speedMultiplier - speed) < 0.05f
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSpeedSelected(speed) },
                                    label = {
                                        Text(
                                            text = formatSpeed(speed),
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = extras.playContainer,
                                        selectedLabelColor = extras.playAccent,
                                    ),
                                    modifier = Modifier.testTag("speed_chip_${speed}"),
                                )
                            }
                        }

                        // Loops stepper + infinite toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Repeticiones",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (settings.infiniteLoop) "Bucle continuo (Vol- detiene)"
                                    else "Se ejecutará ${settings.loopCount} vez/veces",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                IconButton(
                                    onClick = { onLoopCountChange((settings.loopCount - 1).coerceAtLeast(1)) },
                                    enabled = !settings.infiniteLoop && settings.loopCount > 1,
                                    modifier = Modifier.testTag("loop_minus_button"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Disminuir ciclos")
                                }
                                Text(
                                    text = if (settings.infiniteLoop) "∞" else "${settings.loopCount}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                IconButton(
                                    onClick = { onLoopCountChange(settings.loopCount + 1) },
                                    enabled = !settings.infiniteLoop,
                                    modifier = Modifier.testTag("loop_plus_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Aumentar ciclos")
                                }
                                FilterChip(
                                    selected = settings.infiniteLoop,
                                    onClick = onToggleInfiniteLoop,
                                    label = {
                                        Icon(
                                            imageVector = Icons.Rounded.AllInclusive,
                                            contentDescription = "Bucle infinito",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = extras.recContainer,
                                        selectedLabelColor = extras.recAccent,
                                    ),
                                    modifier = Modifier.testTag("loop_infinite_chip"),
                                )
                            }
                        }

                        // Countdown selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = extras.timingAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Retardo inicial",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                COUNTDOWN_PRESETS.forEach { sec ->
                                    FilterChip(
                                        selected = settings.countdownSeconds == sec,
                                        onClick = { onCountdownSelected(sec) },
                                        label = {
                                            Text(
                                                text = "${sec}s",
                                                fontFamily = MonoFontFamily,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.timingContainer,
                                            selectedLabelColor = extras.timingAccent,
                                        ),
                                        modifier = Modifier.testTag("countdown_chip_${sec}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active sequence preview or quick start
            item {
                if (activeSteps.isNotEmpty()) {
                    ActiveSequenceCard(
                        macro = activeMacro,
                        steps = activeSteps,
                        speedMultiplier = settings.speedMultiplier,
                        onOpenEditor = { activeMacro?.id?.let(onOpenEditor) },
                        onOpenCanvas = onOpenCanvas,
                        onShare = { activeMacro?.let(onShareActive) },
                    )
                } else {
                    QuickStartCard(onOpenCanvas = onOpenCanvas)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DeckTransportKey(
    label: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (isActive) accent else container,
        animationSpec = spring(),
        label = "transport_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (isActive) Color(0xFF0E1116) else accent,
        animationSpec = spring(),
        label = "transport_fg",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = accent.copy(alpha = if (isActive) 1f else 0.45f),
        ),
        modifier = modifier
            .height(76.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActiveSequenceCard(
    macro: Macro?,
    steps: List<MacroStep>,
    speedMultiplier: Float,
    onOpenEditor: () -> Unit,
    onOpenCanvas: () -> Unit,
    onShare: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    val rawDuration = steps.sumOf { it.delayBeforeMs + it.durationMs }
    val scaledDuration = (rawDuration / speedMultiplier.coerceIn(0.25f, 20f)).toLong()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SECUENCIA CARGADA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = macro?.name ?: "Macro actual",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${steps.size} pasos · ${formatDurationMs(scaledDuration)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = extras.playAccent,
                )
            }

            // Compact preview strip of first 6 actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                steps.take(6).forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(1.dp, extras.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        GestureTypeBadge(type = step.type)
                        Text(
                            text = formatDurationMs(step.delayBeforeMs),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (steps.size > 6) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+${steps.size - 6}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (macro != null && macro.id != 0L) {
                    FilledTonalButton(
                        onClick = onOpenEditor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("active_edit_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Editar")
                    }
                }
                OutlinedButton(
                    onClick = onOpenCanvas,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("active_canvas_button"),
                ) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Probar")
                }
                if (macro != null && macro.id != 0L) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("active_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Compartir macro JSON")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStartCard(
    onOpenCanvas: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "CÓMO FUNCIONA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            QuickStepRow(
                number = "01",
                title = "Graba tus clics",
                subtitle = "Pulsa Grabar desde la barra flotante o prueba ahora en el lienzo.",
                accent = extras.recAccent,
            )
            QuickStepRow(
                number = "02",
                title = "Ajusta velocidad y ciclos",
                subtitle = "Multiplica la velocidad o activa el bucle infinito ∞.",
                accent = extras.timingAccent,
            )
            QuickStepRow(
                number = "03",
                title = "Reproduce automáticamente",
                subtitle = "Usa Volumen − en cualquier momento como parada de emergencia.",
                accent = extras.playAccent,
            )
            FilledTonalButton(
                onClick = onOpenCanvas,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = extras.playContainer,
                    contentColor = extras.playAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_start_canvas_button"),
            ) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Probar en el lienzo interactivo")
            }
        }
    }
}

@Composable
private fun QuickStepRow(
    number: String,
    title: String,
    subtitle: String,
    accent: Color,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
