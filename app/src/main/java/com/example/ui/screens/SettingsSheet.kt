package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OverlaySize
import com.example.data.PlaybackSettings
import com.example.data.ThemeMode
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import com.example.ui.util.formatDurationMs

private val LOOP_INTERVAL_PRESETS = listOf(0L, 250L, 500L, 1000L, 2000L, 5000L)
private val MAX_RUNTIME_PRESETS = listOf(0, 5, 15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: PlaybackSettings,
    onThemeChange: (ThemeMode) -> Unit,
    onLoopIntervalChange: (Long) -> Unit,
    onUseFixedDelayChange: (Boolean) -> Unit,
    onFixedDelayMsChange: (Long) -> Unit,
    onTapDurationMsChange: (Long) -> Unit,
    onRandomOffsetPxChange: (Int) -> Unit,
    onRandomDelayPercentChange: (Int) -> Unit,
    onMaxRuntimeMinutesChange: (Int) -> Unit,
    onHapticFeedbackChange: (Boolean) -> Unit,
    onShowMarkersChange: (Boolean) -> Unit,
    onVolumeStopChange: (Boolean) -> Unit,
    onCompactOverlayChange: (Boolean) -> Unit,
    onOverlaySizeChange: (OverlaySize) -> Unit,
    onOverlayScaleChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall,
            )

            // 1. Apariencia
            SectionHeader("APARIENCIA")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.DARK to "Oscuro",
                    ThemeMode.LIGHT to "Claro",
                    ThemeMode.SYSTEM to "Sistema",
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeChange(mode) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extras.playContainer,
                            selectedLabelColor = extras.playAccent,
                        ),
                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider(color = extras.hairline)

            // 2. Tiempos y reproducción
            SectionHeader("TIEMPOS Y REPRODUCCIÓN")

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Pausa entre ciclos",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LOOP_INTERVAL_PRESETS.take(5).forEach { interval ->
                        FilterChip(
                            selected = settings.loopIntervalMs == interval,
                            onClick = { onLoopIntervalChange(interval) },
                            label = {
                                Text(
                                    text = if (interval == 0L) "0" else formatDurationMs(interval),
                                    fontFamily = MonoFontFamily,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.timingContainer,
                                selectedLabelColor = extras.timingAccent,
                            ),
                            modifier = Modifier.testTag("loop_interval_chip_$interval"),
                        )
                    }
                }
            }

            SettingSwitchRow(
                title = "Usar retraso fijo",
                subtitle = "Reemplaza los tiempos grabados por un intervalo constante entre clics.",
                checked = settings.useFixedDelay,
                onCheckedChange = onUseFixedDelayChange,
                testTag = "switch_fixed_delay",
            )

            if (settings.useFixedDelay) {
                SettingSliderRow(
                    title = "Intervalo fijo",
                    valueLabel = formatDurationMs(settings.fixedDelayMs),
                    value = settings.fixedDelayMs.toFloat(),
                    valueRange = 40f..2500f,
                    onValueChange = { onFixedDelayMsChange(it.toLong()) },
                    testTag = "fixed_delay_slider",
                )
            }

            SettingSliderRow(
                title = "Duración del toque",
                valueLabel = "${settings.tapDurationMs}ms",
                value = settings.tapDurationMs.toFloat(),
                valueRange = 30f..300f,
                onValueChange = { onTapDurationMsChange(it.toLong()) },
                testTag = "tap_duration_slider",
            )

            HorizontalDivider(color = extras.hairline)

            // 3. Aleatoriedad / Humanizar
            SectionHeader("HUMANIZAR CLICS")

            SettingSliderRow(
                title = "Variación de posición",
                valueLabel = if (settings.randomOffsetPx == 0) "Exacto" else "±${settings.randomOffsetPx}px",
                value = settings.randomOffsetPx.toFloat(),
                valueRange = 0f..24f,
                onValueChange = { onRandomOffsetPxChange(it.toInt()) },
                testTag = "random_offset_slider",
            )

            SettingSliderRow(
                title = "Variación de tiempo",
                valueLabel = if (settings.randomDelayPercent == 0) "Exacto" else "±${settings.randomDelayPercent}%",
                value = settings.randomDelayPercent.toFloat(),
                valueRange = 0f..35f,
                onValueChange = { onRandomDelayPercentChange(it.toInt()) },
                testTag = "random_delay_slider",
            )

            HorizontalDivider(color = extras.hairline)

            // 4. Barra flotante
            SectionHeader("BARRA FLOTANTE")

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tamaño de la barra",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OverlaySize.entries.forEach { size ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.overlayScale - size.scale) < 0.04f,
                            onClick = { onOverlaySizeChange(size) },
                            label = { Text(size.labelEs) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.playContainer,
                                selectedLabelColor = extras.playAccent,
                            ),
                            modifier = Modifier.testTag("overlay_size_chip_${size.name.lowercase()}"),
                        )
                    }
                }
            }

            SettingSliderRow(
                title = "Escala exacta del menú",
                valueLabel = "${(settings.overlayScale * 100).toInt()}%",
                value = settings.overlayScale,
                valueRange = 0.70f..1.35f,
                onValueChange = onOverlayScaleChange,
                testTag = "overlay_scale_slider",
            )

            SettingSwitchRow(
                title = "Barra flotante compacta",
                subtitle = "Oculta el contador numérico cuando el panel rápido está cerrado.",
                checked = settings.compactOverlay,
                onCheckedChange = onCompactOverlayChange,
                testTag = "switch_compact_overlay",
            )

            SettingSliderRow(
                title = "Opacidad de barra flotante",
                valueLabel = "${(settings.overlayOpacity * 100).toInt()}%",
                value = settings.overlayOpacity,
                valueRange = 0.5f..1.0f,
                onValueChange = onOpacityChange,
                testTag = "overlay_opacity_slider",
            )

            SettingSwitchRow(
                title = "Mostrar indicadores de toque",
                subtitle = "Dibuja un punto luminoso donde ocurre cada clic al reproducir.",
                checked = settings.showTouchMarkers,
                onCheckedChange = onShowMarkersChange,
                testTag = "switch_touch_markers",
            )

            HorizontalDivider(color = extras.hairline)

            // 5. Seguridad y respuesta
            SectionHeader("SEGURIDAD Y RESPUESTA")

            SettingSwitchRow(
                title = "Parada con Volumen −",
                subtitle = "Detiene al instante la grabación o reproducción al bajar el volumen.",
                checked = settings.volumeDownEmergencyStop,
                onCheckedChange = onVolumeStopChange,
                testTag = "switch_volume_stop",
            )

            SettingSwitchRow(
                title = "Vibración háptica",
                subtitle = "Pequeño pulso al iniciar, terminar o detener una macro.",
                checked = settings.hapticFeedback,
                onCheckedChange = onHapticFeedbackChange,
                testTag = "switch_haptic_feedback",
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Límite automático de ejecución",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MAX_RUNTIME_PRESETS.forEach { mins ->
                        FilterChip(
                            selected = settings.maxRuntimeMinutes == mins,
                            onClick = { onMaxRuntimeMinutesChange(mins) },
                            label = {
                                Text(
                                    text = if (mins == 0) "Sin" else "${mins}m",
                                    fontFamily = MonoFontFamily,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.recContainer,
                                selectedLabelColor = extras.recAccent,
                            ),
                            modifier = Modifier.testTag("max_runtime_chip_$mins"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SettingSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    val extras = TinyTapThemeExtras.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = valueLabel,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = extras.playAccent,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
