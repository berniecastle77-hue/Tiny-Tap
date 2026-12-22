package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("tinytap_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<PlaybackSettings> = _settings.asStateFlow()

    private fun loadSettings(): PlaybackSettings {
        val themeStr = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name) ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.DARK)
        val sizeStr = prefs.getString(KEY_OVERLAY_SIZE, OverlaySize.NORMAL.name) ?: OverlaySize.NORMAL.name
        val overlaySize = runCatching { OverlaySize.valueOf(sizeStr) }.getOrDefault(OverlaySize.NORMAL)

        return PlaybackSettings(
            speedMultiplier = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.25f, 20f),
            loopCount = prefs.getInt(KEY_LOOP_COUNT, 1).coerceIn(1, 9999),
            infiniteLoop = prefs.getBoolean(KEY_INFINITE_LOOP, false),
            loopIntervalMs = prefs.getLong(KEY_LOOP_INTERVAL_MS, 0L).coerceIn(0L, 60_000L),
            countdownSeconds = prefs.getInt(KEY_COUNTDOWN, 3).coerceIn(0, 10),
            useFixedDelay = prefs.getBoolean(KEY_USE_FIXED_DELAY, false),
            fixedDelayMs = prefs.getLong(KEY_FIXED_DELAY_MS, 300L).coerceIn(20L, 10_000L),
            tapDurationMs = prefs.getLong(KEY_TAP_DURATION_MS, 65L).coerceIn(25L, 500L),
            randomOffsetPx = prefs.getInt(KEY_RANDOM_OFFSET_PX, 0).coerceIn(0, 32),
            randomDelayPercent = prefs.getInt(KEY_RANDOM_DELAY_PCT, 0).coerceIn(0, 40),
            maxRuntimeMinutes = prefs.getInt(KEY_MAX_RUNTIME_MIN, 0).coerceIn(0, 120),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            showTouchMarkers = prefs.getBoolean(KEY_SHOW_MARKERS, true),
            volumeDownEmergencyStop = prefs.getBoolean(KEY_VOLUME_STOP, true),
            overlayOpacity = prefs.getFloat(KEY_OVERLAY_OPACITY, 0.94f).coerceIn(0.45f, 1.0f),
            overlaySize = overlaySize,
            overlayScale = prefs.getFloat(KEY_OVERLAY_SCALE, overlaySize.scale).coerceIn(0.70f, 1.35f),
            compactOverlay = prefs.getBoolean(KEY_COMPACT_OVERLAY, false),
            themeMode = theme,
        )
    }

    fun updateSettings(transform: (PlaybackSettings) -> PlaybackSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putFloat(KEY_SPEED, next.speedMultiplier)
            .putInt(KEY_LOOP_COUNT, next.loopCount)
            .putBoolean(KEY_INFINITE_LOOP, next.infiniteLoop)
            .putLong(KEY_LOOP_INTERVAL_MS, next.loopIntervalMs)
            .putInt(KEY_COUNTDOWN, next.countdownSeconds)
            .putBoolean(KEY_USE_FIXED_DELAY, next.useFixedDelay)
            .putLong(KEY_FIXED_DELAY_MS, next.fixedDelayMs)
            .putLong(KEY_TAP_DURATION_MS, next.tapDurationMs)
            .putInt(KEY_RANDOM_OFFSET_PX, next.randomOffsetPx)
            .putInt(KEY_RANDOM_DELAY_PCT, next.randomDelayPercent)
            .putInt(KEY_MAX_RUNTIME_MIN, next.maxRuntimeMinutes)
            .putBoolean(KEY_HAPTIC_FEEDBACK, next.hapticFeedback)
            .putBoolean(KEY_SHOW_MARKERS, next.showTouchMarkers)
            .putBoolean(KEY_VOLUME_STOP, next.volumeDownEmergencyStop)
            .putFloat(KEY_OVERLAY_OPACITY, next.overlayOpacity)
            .putString(KEY_OVERLAY_SIZE, next.overlaySize.name)
            .putFloat(KEY_OVERLAY_SCALE, next.overlayScale.coerceIn(0.70f, 1.35f))
            .putBoolean(KEY_COMPACT_OVERLAY, next.compactOverlay)
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .apply()
    }

    fun saveLastActiveMacroId(id: Long) {
        prefs.edit().putLong(KEY_LAST_MACRO_ID, id).apply()
    }

    fun getLastActiveMacroId(): Long = prefs.getLong(KEY_LAST_MACRO_ID, 0L)

    companion object {
        private const val KEY_SPEED = "speed_multiplier"
        private const val KEY_LOOP_COUNT = "loop_count"
        private const val KEY_INFINITE_LOOP = "infinite_loop"
        private const val KEY_LOOP_INTERVAL_MS = "loop_interval_ms"
        private const val KEY_COUNTDOWN = "countdown_seconds"
        private const val KEY_USE_FIXED_DELAY = "use_fixed_delay"
        private const val KEY_FIXED_DELAY_MS = "fixed_delay_ms"
        private const val KEY_TAP_DURATION_MS = "tap_duration_ms"
        private const val KEY_RANDOM_OFFSET_PX = "random_offset_px"
        private const val KEY_RANDOM_DELAY_PCT = "random_delay_pct"
        private const val KEY_MAX_RUNTIME_MIN = "max_runtime_min"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_SHOW_MARKERS = "show_touch_markers"
        private const val KEY_VOLUME_STOP = "volume_down_stop"
        private const val KEY_OVERLAY_OPACITY = "overlay_opacity"
        private const val KEY_OVERLAY_SIZE = "overlay_size"
        private const val KEY_OVERLAY_SCALE = "overlay_scale"
        private const val KEY_COMPACT_OVERLAY = "compact_overlay"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LAST_MACRO_ID = "last_active_macro_id"
    }
}
