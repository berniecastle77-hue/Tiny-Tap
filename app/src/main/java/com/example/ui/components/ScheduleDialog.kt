package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import java.util.Calendar

private val SCHEDULE_DELAY_PRESETS = listOf(
    30L to "30s",
    60L to "1m",
    300L to "5m",
    600L to "10m",
    1800L to "30m",
)

@Composable
fun ScheduleMacroDialog(
    onSchedule: (delaySeconds: Long, label: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    var useClockTime by remember { mutableStateOf(false) }
    var selectedDelaySec by remember { mutableStateOf(60L) }
    var hourText by remember {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 5) }
        mutableStateOf(cal.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0'))
    }
    var minuteText by remember {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 5) }
        mutableStateOf(cal.get(Calendar.MINUTE).toString().padStart(2, '0'))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Programar inicio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useClockTime,
                        onClick = { useClockTime = false },
                        label = { Text("Cuenta atrás") },
                    )
                    FilterChip(
                        selected = useClockTime,
                        onClick = { useClockTime = true },
                        label = { Text("Hora exacta") },
                    )
                }

                if (!useClockTime) {
                    Text(
                        text = "El macro iniciará automáticamente después de:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SCHEDULE_DELAY_PRESETS.forEach { (secs, label) ->
                            FilterChip(
                                selected = selectedDelaySec == secs,
                                onClick = { selectedDelaySec = secs },
                                label = { Text(label, fontFamily = MonoFontFamily) },
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Formato 24h. Si ya pasó hoy, se programará para mañana.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Hora (00-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Min (00-59)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!useClockTime) {
                        val label = SCHEDULE_DELAY_PRESETS.firstOrNull { it.first == selectedDelaySec }?.second
                            ?: "${selectedDelaySec}s"
                        onSchedule(selectedDelaySec, "en $label")
                    } else {
                        val h = (hourText.toIntOrNull() ?: 0).coerceIn(0, 23)
                        val m = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                        val now = Calendar.getInstance()
                        val target = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, h)
                            set(Calendar.MINUTE, m)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            if (timeInMillis <= now.timeInMillis) {
                                add(Calendar.DAY_OF_YEAR, 1)
                            }
                        }
                        val diffSec = ((target.timeInMillis - now.timeInMillis) / 1000L).coerceAtLeast(1L)
                        val label = String.format("%02d:%02d", h, m)
                        onSchedule(diffSec, "a las $label")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = extras.timingAccent,
                    contentColor = Color(0xFF281800),
                ),
                modifier = Modifier.testTag("confirm_schedule_button"),
            ) {
                Text("Programar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
