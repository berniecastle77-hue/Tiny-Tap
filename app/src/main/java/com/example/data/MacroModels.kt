package com.example.data

import com.squareup.moshi.JsonClass

enum class GestureActionType {
    TAP,
    LONG_PRESS,
    SWIPE,
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class MacroCoordinateSpace {
    SCREEN,
    CANVAS,
}

object MacroCategories {
    const val GENERAL = "General"
    const val GAMES = "Juegos"
    const val WORK = "Trabajo"
    const val TESTING = "Pruebas"
    const val SHOPPING = "Compras"

    val ALL = listOf(GENERAL, GAMES, WORK, TESTING, SHOPPING)
}

@JsonClass(generateAdapter = true)
data class MacroStep(
    val id: Long = 0L,
    val orderIndex: Int = 0,
    val type: GestureActionType = GestureActionType.TAP,
    val startX: Float,
    val startY: Float,
    val endX: Float? = null,
    val endY: Float? = null,
    val delayBeforeMs: Long = 250L,
    val durationMs: Long = 65L,
    val coordinateSpace: MacroCoordinateSpace = MacroCoordinateSpace.SCREEN,
    val normStartX: Float = 0.5f,
    val normStartY: Float = 0.5f,
    val normEndX: Float? = null,
    val normEndY: Float? = null,
)

data class Macro(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: String = MacroCategories.GENERAL,
    val allowedPackage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val coordinateSpace: MacroCoordinateSpace = MacroCoordinateSpace.SCREEN,
    val screenWidth: Int = 1080,
    val screenHeight: Int = 2400,
    val steps: List<MacroStep> = emptyList(),
) {
    val totalDurationMs: Long
        get() = steps.sumOf { (it.delayBeforeMs + it.durationMs).coerceAtLeast(0L) }

    val scaledDurationMs: Long
        get() {
            val speed = speedMultiplier.coerceIn(0.25f, 20f)
            return (totalDurationMs / speed).toLong()
        }
}

enum class OverlaySize(val scale: Float, val labelEs: String) {
    SMALL(0.80f, "Pequeña"),
    NORMAL(1.0f, "Normal"),
    LARGE(1.22f, "Grande"),
}

data class PlaybackSettings(
    val speedMultiplier: Float = 1.0f,
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val loopIntervalMs: Long = 0L,
    val countdownSeconds: Int = 3,
    val useFixedDelay: Boolean = false,
    val fixedDelayMs: Long = 300L,
    val tapDurationMs: Long = 65L,
    val randomOffsetPx: Int = 0,
    val randomDelayPercent: Int = 0,
    val maxRuntimeMinutes: Int = 0,
    val hapticFeedback: Boolean = true,
    val showTouchMarkers: Boolean = true,
    val volumeDownEmergencyStop: Boolean = true,
    val overlayOpacity: Float = 0.94f,
    val overlaySize: OverlaySize = OverlaySize.NORMAL,
    val overlayScale: Float = 1.0f,
    val compactOverlay: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
)

enum class EngineMode {
    IDLE,
    SCHEDULED,
    COUNTDOWN,
    RECORDING,
    PLAYING,
    PAUSED,
}

data class EngineStatus(
    val isServiceConnected: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val mode: EngineMode = EngineMode.IDLE,
    val activeMacroName: String = "",
    val allowedPackage: String = "",
    val currentForegroundPackage: String = "",
    val recordedStepCount: Int = 0,
    val targetPinCount: Int = 0,
    val currentStepIndex: Int = -1,
    val totalSteps: Int = 0,
    val currentLoop: Int = 0,
    val targetLoops: Int = 1,
    val infiniteLoop: Boolean = false,
    val countdownRemaining: Int = 0,
    val elapsedMs: Long = 0L,
    val statusMessage: String = "",
    val lastRecordedStep: MacroStep? = null,
)
