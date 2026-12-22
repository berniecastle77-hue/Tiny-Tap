package com.example.ui.util

import com.example.data.GestureActionType
import java.util.Locale

fun formatDurationMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    return when {
        safe < 1_000L -> "${safe}ms"
        safe < 60_000L -> String.format(Locale.US, "%.1fs", safe / 1000f)
        else -> {
            val mins = safe / 60_000L
            val secs = (safe % 60_000L) / 1_000L
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }
}

fun formatTimerOled(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val mins = (safe / 60_000L) % 60L
    val secs = (safe / 1_000L) % 60L
    val tenths = (safe % 1_000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatSpeed(speed: Float): String {
    return when {
        speed >= 9.5f -> "Máx"
        speed == speed.toInt().toFloat() -> "${speed.toInt()}x"
        else -> String.format(Locale.US, "%.1fx", speed)
    }
}

fun GestureActionType.labelEs(): String = when (this) {
    GestureActionType.TAP -> "Toque"
    GestureActionType.LONG_PRESS -> "Mantener"
    GestureActionType.SWIPE -> "Deslizar"
}

fun GestureActionType.shortCode(): String = when (this) {
    GestureActionType.TAP -> "TAP"
    GestureActionType.LONG_PRESS -> "HOLD"
    GestureActionType.SWIPE -> "SWIPE"
}
