package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EngineMode
import com.example.data.EngineStatus
import com.example.data.GestureActionType
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import com.example.ui.util.formatTimerOled
import com.example.ui.util.shortCode

@Composable
fun GestureTypeBadge(
    type: GestureActionType,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors
    val (bg, fg, icon) = when (type) {
        GestureActionType.TAP -> Triple(extras.playContainer, extras.playAccent, Icons.Rounded.TouchApp)
        GestureActionType.LONG_PRESS -> Triple(extras.timingContainer, extras.timingAccent, Icons.Rounded.PanToolAlt)
        GestureActionType.SWIPE -> Triple(extras.recContainer, extras.recAccent, Icons.Rounded.Gesture)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = type.shortCode(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun ServiceStatusBanner(
    isServiceConnected: Boolean,
    isEnabledInSettings: Boolean,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors
    val accentColor by animateColorAsState(
        targetValue = if (isServiceConnected) extras.playAccent else extras.timingAccent,
        label = "service_accent",
    )
    val bgColor = if (isServiceConnected) extras.playContainer.copy(alpha = 0.65f)
    else extras.timingContainer.copy(alpha = 0.65f)

    Surface(
        onClick = onActionClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("service_status_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isServiceConnected) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isServiceConnected -> "Motor de accesibilidad listo"
                        isEnabledInSettings -> "Reconectando servicio…"
                        else -> "Activar control en otras apps"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isServiceConnected) {
                        "Puedes grabar y reproducir en cualquier pantalla"
                    } else {
                        "Necesario para la barra flotante y los clics globales"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Configurar accesibilidad",
                tint = accentColor,
            )
        }
    }
}

@Composable
fun OledReadoutStrip(
    status: EngineStatus,
    fallbackMacroName: String,
    fallbackStepCount: Int,
    modifier: Modifier = Modifier,
) {
    val extras = TinyTapThemeExtras.colors
    val infiniteTransition = rememberInfiniteTransition(label = "oled_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val (modeLabel, modeColor) = when (status.mode) {
        EngineMode.IDLE -> "LISTO" to extras.playAccent
        EngineMode.SCHEDULED -> {
            val mins = status.countdownRemaining / 60
            val secs = status.countdownRemaining % 60
            String.format("PROG %d:%02d", mins, secs) to extras.timingAccent
        }
        EngineMode.COUNTDOWN -> "ESPERA ${status.countdownRemaining}S" to extras.timingAccent
        EngineMode.RECORDING -> "GRABANDO" to extras.recAccent
        EngineMode.PLAYING -> "REPRODUCIENDO" to extras.playAccent
        EngineMode.PAUSED -> "PAUSADO" to extras.timingAccent
    }

    val isPulsing = status.mode == EngineMode.RECORDING ||
        status.mode == EngineMode.PLAYING ||
        status.mode == EngineMode.COUNTDOWN ||
        status.mode == EngineMode.SCHEDULED

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(extras.oledSurface)
            .border(1.dp, extras.hairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .alpha(if (isPulsing) pulseAlpha else 0.85f)
                        .clip(CircleShape)
                        .background(modeColor),
                )
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = modeColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = formatTimerOled(status.elapsedMs),
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                color = extras.oledTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.activeMacroName.ifBlank { fallbackMacroName }.ifBlank { "Sin macro activo" },
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.oledTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (status.statusMessage.isNotBlank()) {
                    Text(
                        text = status.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.oledTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val countValue = if (status.mode == EngineMode.RECORDING) {
                    status.recordedStepCount
                } else {
                    maxOf(status.totalSteps, fallbackStepCount)
                }
                OledMetric(label = "PASOS", value = countValue.toString())
                val loopValue = when {
                    status.mode == EngineMode.PLAYING && status.infiniteLoop -> "∞"
                    status.mode == EngineMode.PLAYING -> "${status.currentLoop}/${status.targetLoops}"
                    status.infiniteLoop -> "∞"
                    else -> "${status.targetLoops}x"
                }
                OledMetric(label = "CICLO", value = loopValue)
            }
        }
    }
}

@Composable
private fun OledMetric(
    label: String,
    value: String,
) {
    val extras = TinyTapThemeExtras.colors
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extras.oledTextMuted,
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleSmall,
            color = extras.oledTextPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun AccessibilityDisclosureDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(extras.playContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = extras.playAccent,
                )
            }
        },
        title = {
            Text(
                text = "Permiso de Accesibilidad",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TinyTap utiliza el Servicio de Accesibilidad de Android únicamente para:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "• Mostrar la barra flotante de grabación y reproducción.\n• Registrar tus toques y deslizamientos cuando pulsas Grabar.\n• Reproducir automáticamente los gestos que configuraste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "Privacidad: no leemos el texto de tu pantalla, contraseñas ni enviamos datos fuera de tu dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Text(
                    text = "También puedes usar la pestaña «Lienzo» sin activar ningún permiso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.playAccent,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extras.playAccent,
                    contentColor = Color(0xFF062015),
                ),
                modifier = Modifier.testTag("disclosure_confirm_button"),
            ) {
                Text("Abrir ajustes")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("disclosure_dismiss_button"),
            ) {
                Text("Ahora no")
            }
        },
    )
}
