package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import com.example.data.EngineMode
import com.example.data.GestureActionType
import com.example.data.MacroCoordinateSpace
import com.example.data.MacroStep
import com.example.data.PlaybackSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlin.random.Random

private data class FloatingTargetPin(
    val view: TextView,
    val params: WindowManager.LayoutParams,
    val sizePx: Int,
)

class MacroAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var overlayHandles: OverlayBarHandles? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var captureLayerView: View? = null
    private var captureLayerParams: WindowManager.LayoutParams? = null
    private var touchMarkerView: View? = null
    private var touchMarkerParams: WindowManager.LayoutParams? = null

    private val targetPins = mutableListOf<FloatingTargetPin>()

    private var isConfigExpanded: Boolean = false
    private var isCollapsed: Boolean = false
    private var playbackJob: Job? = null
    private var timerJob: Job? = null
    private var recordingStartTimeMs: Long = 0L
    private var lastEventEndTimeMs: Long = 0L
    private val recordedSteps = mutableListOf<MacroStep>()

    // Pause/resume snapshot
    private var isPaused: Boolean = false
    private var pausedLoop: Int = 1
    private var pausedStepIndex: Int = 0
    private var pausedSteps: List<MacroStep> = emptyList()

    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchDownTimeMs = 0L
    private var touchSlopPx = 24

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop.coerceAtLeast(16)
        MacroEngineController.attachService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()?.trim().orEmpty()
            if (pkg.isNotEmpty() && pkg != "com.android.systemui") {
                MacroEngineController.recordObservedPackage(pkg)

                // Safety app guard: auto-pause if the active macro is locked to a different app
                val requiredPkg = MacroEngineController.activeAllowedPackage
                if (
                    requiredPkg.isNotEmpty() &&
                    MacroEngineController.status.value.mode == EngineMode.PLAYING &&
                    pkg != requiredPkg &&
                    pkg != packageName
                ) {
                    isPaused = true
                    MacroEngineController.updateStatus {
                        it.copy(
                            mode = EngineMode.PAUSED,
                            statusMessage = "Pausado: fuera de $requiredPkg",
                        )
                    }
                    refreshOverlayUi()
                }
            }
        }
    }

    override fun onInterrupt() {
        stopAllActions()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val settings = MacroEngineController.currentSettings
        val mode = MacroEngineController.status.value.mode
        if (
            settings.volumeDownEmergencyStop &&
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN &&
            event.action == KeyEvent.ACTION_DOWN &&
            mode != EngineMode.IDLE
        ) {
            stopAllActions()
            vibratePulse(45L)
            MacroEngineController.updateStatus {
                it.copy(statusMessage = "Detenido con botón de volumen")
            }
            refreshOverlayUi()
            return true
        }
        return false
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        stopAllActions()
        hideOverlayBar()
        MacroEngineController.detachService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopAllActions()
        hideOverlayBar()
        MacroEngineController.detachService()
        serviceScope.cancel()
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showOverlayBar() {
        if (overlayHandles != null) {
            refreshOverlayUi()
            return
        }

        val callbacks = OverlayBarCallbacks(
            onRecClick = {
                if (MacroEngineController.status.value.mode == EngineMode.RECORDING) {
                    stopRecording()
                } else {
                    isConfigExpanded = false
                    startRecording()
                }
            },
            onPlayPauseClick = {
                when (MacroEngineController.status.value.mode) {
                    EngineMode.IDLE -> {
                        isConfigExpanded = false
                        playOrResume()
                    }
                    EngineMode.PLAYING, EngineMode.PAUSED -> togglePauseResume()
                    EngineMode.COUNTDOWN, EngineMode.SCHEDULED -> stopAllActions()
                    EngineMode.RECORDING -> stopRecording()
                }
            },
            onStopClick = { stopAllActions() },
            onToggleConfigClick = {
                isCollapsed = false
                isConfigExpanded = !isConfigExpanded
                refreshOverlayUi()
                clampOverlayIntoBounds()
            },
            onCollapseClick = {
                isConfigExpanded = false
                isCollapsed = true
                refreshOverlayUi()
                clampOverlayIntoBounds()
            },
            onExpandClick = {
                isCollapsed = false
                refreshOverlayUi()
                clampOverlayIntoBounds()
            },
            onCloseClick = {
                stopAllActions()
                hideOverlayBar()
            },
            onSpeedSelected = { speed ->
                MacroEngineController.mutateSettingsFromOverlay { it.copy(speedMultiplier = speed) }
            },
            onLoopMinus = {
                MacroEngineController.mutateSettingsFromOverlay {
                    it.copy(loopCount = (it.loopCount - 1).coerceAtLeast(1), infiniteLoop = false)
                }
            },
            onLoopPlus = {
                MacroEngineController.mutateSettingsFromOverlay {
                    it.copy(loopCount = (it.loopCount + 1).coerceAtMost(999), infiniteLoop = false)
                }
            },
            onLoopInfiniteToggle = {
                MacroEngineController.mutateSettingsFromOverlay { it.copy(infiniteLoop = !it.infiniteLoop) }
            },
            onCountdownCycle = {
                val presets = listOf(0, 1, 3, 5)
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    val nextIdx = (presets.indexOf(current.countdownSeconds) + 1) % presets.size
                    current.copy(countdownSeconds = presets[nextIdx])
                }
            },
            onFixedDelayToggle = {
                MacroEngineController.mutateSettingsFromOverlay { it.copy(useFixedDelay = !it.useFixedDelay) }
            },
            onFixedDelayCycle = {
                val presets = listOf(100L, 250L, 500L, 1000L, 2000L)
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    val idx = presets.indexOfFirst { it >= current.fixedDelayMs }
                    val next = presets[(idx + 1) % presets.size]
                    current.copy(useFixedDelay = true, fixedDelayMs = next)
                }
            },
            onHumanizeToggle = {
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    val currentlyOn = current.randomOffsetPx > 0 || current.randomDelayPercent > 0
                    if (currentlyOn) current.copy(randomOffsetPx = 0, randomDelayPercent = 0)
                    else current.copy(randomOffsetPx = 8, randomDelayPercent = 12)
                }
            },
            onScaleMinus = {
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    current.copy(overlayScale = (current.overlayScale - 0.10f).coerceIn(0.70f, 1.35f))
                }
                clampOverlayIntoBounds()
            },
            onScalePlus = {
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    current.copy(overlayScale = (current.overlayScale + 0.10f).coerceIn(0.70f, 1.35f))
                }
                clampOverlayIntoBounds()
            },
            onOverlaySizePreset = { preset ->
                MacroEngineController.mutateSettingsFromOverlay { current ->
                    current.copy(overlaySize = preset, overlayScale = preset.scale)
                }
                clampOverlayIntoBounds()
            },
            onAddTargetClick = { addTargetPin() },
            onRemoveTargetClick = { removeLastTargetPin() },
            onSaveTargetsClick = { saveTargetPinsAsMacro() },
            onOpenEditorClick = {
                isConfigExpanded = false
                refreshOverlayUi()
                MacroEngineController.openMainActivity(this, MacroEngineController.NAV_TARGET_EDITOR)
            },
            onOpenSettingsClick = {
                isConfigExpanded = false
                refreshOverlayUi()
                MacroEngineController.openMainActivity(this, MacroEngineController.NAV_TARGET_SETTINGS)
            },
        )

        val handles = OverlayBarViewFactory.create(this, callbacks)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 220
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        handles.dragHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = (initialX + (event.rawX - initialTouchX)).toInt()
                    params.y = (initialY + (event.rawY - initialTouchY)).toInt()
                    runCatching { windowManager.updateViewLayout(handles.root, params) }
                    true
                }

                else -> false
            }
        }

        // Tap-to-expand or drag-to-move on the collapsed floating bubble
        var bubbleInitX = 0
        var bubbleInitY = 0
        var bubbleDownX = 0f
        var bubbleDownY = 0f
        var bubbleMoved = false
        handles.collapsedBubble.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    bubbleInitX = params.x
                    bubbleInitY = params.y
                    bubbleDownX = event.rawX
                    bubbleDownY = event.rawY
                    bubbleMoved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - bubbleDownX
                    val dy = event.rawY - bubbleDownY
                    if (!bubbleMoved && hypot(dx.toDouble(), dy.toDouble()) > touchSlopPx * 0.6) {
                        bubbleMoved = true
                    }
                    if (bubbleMoved) {
                        params.x = (bubbleInitX + dx).toInt()
                        params.y = (bubbleInitY + dy).toInt()
                        runCatching { windowManager.updateViewLayout(handles.root, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!bubbleMoved) {
                        isCollapsed = false
                        refreshOverlayUi()
                        clampOverlayIntoBounds()
                    }
                    true
                }

                else -> false
            }
        }

        runCatching {
            windowManager.addView(handles.root, params)
            overlayHandles = handles
            overlayParams = params
            MacroEngineController.updateStatus { it.copy(isOverlayVisible = true) }
            refreshOverlayUi()
        }.onFailure {
            MacroEngineController.updateStatus {
                it.copy(statusMessage = "No se pudo mostrar la barra flotante")
            }
        }
    }

    fun hideOverlayBar() {
        isConfigExpanded = false
        isCollapsed = false
        clearTargetPins()
        removeCaptureLayer()
        removeTouchMarker()
        overlayHandles?.let { handles ->
            runCatching { windowManager.removeView(handles.root) }
        }
        overlayHandles = null
        overlayParams = null
        MacroEngineController.updateStatus { it.copy(isOverlayVisible = false) }
    }

    fun applyOverlaySettings(settings: PlaybackSettings) {
        val handles = overlayHandles ?: return
        OverlayBarViewFactory.bindStatus(
            handles = handles,
            status = MacroEngineController.status.value,
            settings = settings,
            isConfigExpanded = isConfigExpanded,
            isCollapsed = isCollapsed,
        )
        runCatching {
            overlayParams?.let { windowManager.updateViewLayout(handles.root, it) }
        }
    }

    fun refreshOverlayUi() {
        applyOverlaySettings(MacroEngineController.currentSettings)
    }

    // --- Multi-point floating target pins ---

    @SuppressLint("ClickableViewAccessibility")
    fun addTargetPin() {
        showOverlayBar()
        val (screenW, screenH) = getScreenDimensions()
        val number = targetPins.size + 1
        val view = OverlayBarViewFactory.createTargetPinView(this, number)
        val sizePx = (46f * resources.displayMetrics.density).toInt()
        val offsetStep = ((number - 1) % 6) * 56

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW / 2 - sizePx / 2 + (offsetStep - 120)).coerceIn(20, screenW - sizePx - 20)
            y = (screenH / 2 - sizePx / 2 + ((number - 1) / 3) * 110).coerceIn(120, screenH - sizePx - 120)
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = (initialX + (event.rawX - touchX)).toInt().coerceIn(0, screenW - sizePx)
                    params.y = (initialY + (event.rawY - touchY)).toInt().coerceIn(0, screenH - sizePx)
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }

                else -> false
            }
        }

        runCatching {
            windowManager.addView(view, params)
            targetPins.add(FloatingTargetPin(view, params, sizePx))
            MacroEngineController.updateStatus {
                it.copy(
                    targetPinCount = targetPins.size,
                    statusMessage = "Objetivo #$number añadido (arrástralo)",
                )
            }
            bringOverlayBarToFront()
            refreshOverlayUi()
        }
    }

    fun removeLastTargetPin() {
        val last = targetPins.removeLastOrNull() ?: return
        runCatching { windowManager.removeView(last.view) }
        MacroEngineController.updateStatus {
            it.copy(
                targetPinCount = targetPins.size,
                statusMessage = "Objetivos: ${targetPins.size}",
            )
        }
        refreshOverlayUi()
    }

    fun clearTargetPins() {
        targetPins.forEach { pin -> runCatching { windowManager.removeView(pin.view) } }
        targetPins.clear()
        MacroEngineController.updateStatus { it.copy(targetPinCount = 0) }
        refreshOverlayUi()
    }

    private fun buildStepsFromTargetPins(): List<MacroStep> {
        val (screenW, screenH) = getScreenDimensions()
        val settings = MacroEngineController.currentSettings
        val delayMs = if (settings.useFixedDelay) settings.fixedDelayMs else 350L
        return targetPins.mapIndexed { idx, pin ->
            val cx = (pin.params.x + pin.sizePx / 2f).coerceIn(1f, screenW.toFloat() - 1f)
            val cy = (pin.params.y + pin.sizePx / 2f).coerceIn(1f, screenH.toFloat() - 1f)
            MacroStep(
                orderIndex = idx,
                type = GestureActionType.TAP,
                startX = cx,
                startY = cy,
                delayBeforeMs = delayMs,
                durationMs = settings.tapDurationMs,
                coordinateSpace = MacroCoordinateSpace.SCREEN,
                normStartX = (cx / screenW).coerceIn(0f, 1f),
                normStartY = (cy / screenH).coerceIn(0f, 1f),
            )
        }
    }

    private fun saveTargetPinsAsMacro() {
        if (targetPins.isEmpty()) return
        val steps = buildStepsFromTargetPins()
        MacroEngineController.emitRecordedMacro(steps)
        MacroEngineController.updateStatus {
            it.copy(
                totalSteps = steps.size,
                statusMessage = "Multi-punto guardado (${steps.size} clics)",
            )
        }
        vibratePulse(35L)
        refreshOverlayUi()
    }

    private fun setTargetPinsVisible(visible: Boolean) {
        val visibility = if (visible) View.VISIBLE else View.GONE
        targetPins.forEach { it.view.visibility = visibility }
    }

    private fun clampOverlayIntoBounds() {
        val handles = overlayHandles ?: return
        val params = overlayParams ?: return
        val (w, h) = getScreenDimensions()
        handles.root.post {
            val viewW = handles.root.width.coerceAtLeast(100)
            val maxX = (w - viewW - 12).coerceAtLeast(0)
            val maxY = (h - 240).coerceAtLeast(0)
            params.x = params.x.coerceIn(0, maxX)
            params.y = params.y.coerceIn(48, maxY)
            runCatching { windowManager.updateViewLayout(handles.root, params) }
        }
    }

    fun startRecording() {
        stopPlaybackOnly()
        showOverlayBar()
        recordedSteps.clear()
        val now = SystemClock.uptimeMillis()
        recordingStartTimeMs = now
        lastEventEndTimeMs = now

        installCaptureLayer()
        bringOverlayBarToFront()
        vibratePulse(30L)

        MacroEngineController.updateStatus {
            it.copy(
                mode = EngineMode.RECORDING,
                recordedStepCount = 0,
                elapsedMs = 0L,
                statusMessage = "Grabando toques y deslizamientos…",
            )
        }
        startElapsedTimer(recordingStartTimeMs)
        refreshOverlayUi()
    }

    fun stopRecording() {
        if (MacroEngineController.status.value.mode != EngineMode.RECORDING) return
        removeCaptureLayer()
        timerJob?.cancel()
        timerJob = null
        vibratePulse(45L)

        val result = recordedSteps.toList()
        MacroEngineController.updateStatus {
            it.copy(
                mode = EngineMode.IDLE,
                recordedStepCount = result.size,
                totalSteps = result.size,
                statusMessage = if (result.isNotEmpty()) {
                    "Grabación lista: ${result.size} acciones"
                } else {
                    "No se grabó ninguna acción"
                },
            )
        }
        if (result.isNotEmpty()) {
            MacroEngineController.emitRecordedMacro(result)
        }
        refreshOverlayUi()
    }

    fun playOrResume() {
        if (isPaused && pausedSteps.isNotEmpty()) {
            isPaused = false
            MacroEngineController.updateStatus {
                it.copy(
                    mode = EngineMode.PLAYING,
                    statusMessage = "Reanudado en paso ${pausedStepIndex + 1}",
                )
            }
            refreshOverlayUi()
            return
        }

        val steps = if (targetPins.isNotEmpty()) {
            buildStepsFromTargetPins()
        } else {
            MacroEngineController.activeSteps.value
        }

        if (steps.isEmpty()) {
            MacroEngineController.updateStatus {
                it.copy(statusMessage = "Graba un macro o añade puntos")
            }
            refreshOverlayUi()
            return
        }

        startPlayback(steps, skipCountdown = false)
    }

    fun togglePauseResume() {
        when (MacroEngineController.status.value.mode) {
            EngineMode.PLAYING -> {
                isPaused = true
                MacroEngineController.updateStatus {
                    it.copy(
                        mode = EngineMode.PAUSED,
                        statusMessage = "En pausa (paso ${pausedStepIndex + 1})",
                    )
                }
                vibratePulse(20L)
                refreshOverlayUi()
            }

            EngineMode.PAUSED -> {
                isPaused = false
                MacroEngineController.updateStatus {
                    it.copy(
                        mode = EngineMode.PLAYING,
                        statusMessage = "Reanudando…",
                    )
                }
                vibratePulse(20L)
                refreshOverlayUi()
            }

            EngineMode.IDLE -> playOrResume()
            else -> Unit
        }
    }

    fun startScheduledPlayback(delaySeconds: Long, label: String): Boolean {
        val steps = if (targetPins.isNotEmpty()) buildStepsFromTargetPins()
        else MacroEngineController.activeSteps.value
        if (steps.isEmpty()) return false

        stopPlaybackOnly()
        showOverlayBar()
        val totalWait = delaySeconds.coerceIn(1L, 86_400L)

        playbackJob = serviceScope.launch {
            for (remaining in totalWait downTo 1L) {
                MacroEngineController.updateStatus {
                    it.copy(
                        mode = EngineMode.SCHEDULED,
                        countdownRemaining = remaining.toInt(),
                        totalSteps = steps.size,
                        statusMessage = "Programado: $label",
                    )
                }
                refreshOverlayUi()
                delay(1000L)
            }
            startPlayback(steps, skipCountdown = true)
        }
        return true
    }

    private fun startPlayback(steps: List<MacroStep>, skipCountdown: Boolean) {
        if (steps.isEmpty()) return
        removeCaptureLayer()
        playbackJob?.cancel()
        timerJob?.cancel()
        isPaused = false
        pausedSteps = steps
        pausedLoop = 1
        pausedStepIndex = 0

        val (screenW, screenH) = getScreenDimensions()

        // Hide draggable target pins during clicks so gestures hit the underlying app cleanly
        val hadPins = targetPins.isNotEmpty()
        if (hadPins) setTargetPinsVisible(false)

        playbackJob = serviceScope.launch {
            val startSettings = MacroEngineController.currentSettings
            if (!skipCountdown && startSettings.countdownSeconds > 0) {
                for (sec in startSettings.countdownSeconds downTo 1) {
                    MacroEngineController.updateStatus {
                        it.copy(
                            mode = EngineMode.COUNTDOWN,
                            countdownRemaining = sec,
                            totalSteps = steps.size,
                            targetLoops = MacroEngineController.currentSettings.loopCount,
                            infiniteLoop = MacroEngineController.currentSettings.infiniteLoop,
                            statusMessage = "Iniciando en ${sec}s…",
                        )
                    }
                    refreshOverlayUi()
                    delay(1000L)
                }
            }

            val startUptime = SystemClock.uptimeMillis()
            startElapsedTimer(startUptime)
            vibratePulse(25L)
            var currentLoop = 1
            var stoppedByLimit = false

            while (true) {
                val live = MacroEngineController.currentSettings
                if (!live.infiniteLoop && currentLoop > live.loopCount.coerceAtLeast(1)) break

                if (live.maxRuntimeMinutes > 0) {
                    val maxMs = live.maxRuntimeMinutes * 60_000L
                    if (SystemClock.uptimeMillis() - startUptime >= maxMs) {
                        stoppedByLimit = true
                        break
                    }
                }

                for ((index, step) in steps.withIndex()) {
                    pausedLoop = currentLoop
                    pausedStepIndex = index

                    // Hold loop while paused
                    while (isPaused) {
                        delay(120L)
                    }

                    val s = MacroEngineController.currentSettings
                    if (s.maxRuntimeMinutes > 0) {
                        val maxMs = s.maxRuntimeMinutes * 60_000L
                        if (SystemClock.uptimeMillis() - startUptime >= maxMs) {
                            stoppedByLimit = true
                            break
                        }
                    }

                    val speed = s.speedMultiplier.coerceIn(0.25f, 20f)
                    val baseDelay = if (s.useFixedDelay) s.fixedDelayMs else step.delayBeforeMs
                    val jitteredDelay = applyDelayJitter(baseDelay, s.randomDelayPercent)
                    val waitMs = (jitteredDelay / speed).toLong().coerceAtLeast(0L)
                    if (waitMs > 0L) delay(waitMs)

                    while (isPaused) {
                        delay(120L)
                    }

                    MacroEngineController.updateStatus {
                        it.copy(
                            mode = EngineMode.PLAYING,
                            currentStepIndex = index,
                            totalSteps = steps.size,
                            currentLoop = currentLoop,
                            targetLoops = s.loopCount,
                            infiniteLoop = s.infiniteLoop,
                            countdownRemaining = 0,
                            statusMessage = "Paso ${index + 1}/${steps.size}",
                        )
                    }
                    refreshOverlayUi()

                    val rawStartX = if (step.coordinateSpace == MacroCoordinateSpace.CANVAS) {
                        step.normStartX * screenW
                    } else {
                        step.startX
                    }
                    val rawStartY = if (step.coordinateSpace == MacroCoordinateSpace.CANVAS) {
                        step.normStartY * screenH
                    } else {
                        step.startY
                    }
                    val jitterX = if (s.randomOffsetPx > 0) Random.nextInt(-s.randomOffsetPx, s.randomOffsetPx + 1) else 0
                    val jitterY = if (s.randomOffsetPx > 0) Random.nextInt(-s.randomOffsetPx, s.randomOffsetPx + 1) else 0
                    val mappedStartX = (rawStartX + jitterX).coerceIn(1f, screenW.toFloat() - 1f)
                    val mappedStartY = (rawStartY + jitterY).coerceIn(1f, screenH.toFloat() - 1f)

                    val mappedEndX = if (step.coordinateSpace == MacroCoordinateSpace.CANVAS) {
                        step.normEndX?.let { (it * screenW + jitterX).coerceIn(1f, screenW.toFloat() - 1f) }
                    } else {
                        step.endX?.let { (it + jitterX).coerceIn(1f, screenW.toFloat() - 1f) }
                    }
                    val mappedEndY = if (step.coordinateSpace == MacroCoordinateSpace.CANVAS) {
                        step.normEndY?.let { (it * screenH + jitterY).coerceIn(1f, screenH.toFloat() - 1f) }
                    } else {
                        step.endY?.let { (it + jitterY).coerceIn(1f, screenH.toFloat() - 1f) }
                    }

                    val baseDuration = if (step.type == GestureActionType.TAP) s.tapDurationMs else step.durationMs
                    val scaledDuration = (baseDuration / speed).toLong().coerceIn(20L, 15_000L)

                    if (s.showTouchMarkers) {
                        showTouchMarkerAt(mappedStartX, mappedStartY)
                    }

                    dispatchSingleGesture(
                        type = step.type,
                        startX = mappedStartX,
                        startY = mappedStartY,
                        endX = mappedEndX,
                        endY = mappedEndY,
                        durationMs = scaledDuration,
                    )

                    if (s.showTouchMarkers) {
                        hideTouchMarker()
                    }
                }

                if (stoppedByLimit) break

                val afterLoopSettings = MacroEngineController.currentSettings
                val hasNextLoop = afterLoopSettings.infiniteLoop || currentLoop < afterLoopSettings.loopCount
                if (hasNextLoop && afterLoopSettings.loopIntervalMs > 0L) {
                    delay(afterLoopSettings.loopIntervalMs)
                }
                currentLoop++
            }

            timerJob?.cancel()
            if (hadPins) setTargetPinsVisible(true)
            isPaused = false
            vibratePulse(45L)
            MacroEngineController.updateStatus {
                it.copy(
                    mode = EngineMode.IDLE,
                    currentStepIndex = -1,
                    statusMessage = if (stoppedByLimit) "Límite de tiempo alcanzado" else "Reproducción finalizada",
                )
            }
            refreshOverlayUi()
        }
    }

    private fun applyDelayJitter(baseMs: Long, percent: Int): Long {
        if (percent <= 0 || baseMs <= 0L) return baseMs
        val delta = (baseMs * percent) / 100L
        if (delta <= 0L) return baseMs
        val offset = Random.nextLong(-delta, delta + 1L)
        return (baseMs + offset).coerceAtLeast(10L)
    }

    private fun vibratePulse(durationMs: Long) {
        if (!MacroEngineController.currentSettings.hapticFeedback) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    fun stopAllActions() {
        val wasRecording = MacroEngineController.status.value.mode == EngineMode.RECORDING
        if (wasRecording) {
            stopRecording()
            return
        }
        isPaused = false
        pausedSteps = emptyList()
        stopPlaybackOnly()
        setTargetPinsVisible(true)
        removeCaptureLayer()
        removeTouchMarker()
        MacroEngineController.updateStatus {
            it.copy(
                mode = EngineMode.IDLE,
                currentStepIndex = -1,
                countdownRemaining = 0,
                statusMessage = "Detenido",
            )
        }
        refreshOverlayUi()
    }

    private fun stopPlaybackOnly() {
        playbackJob?.cancel()
        playbackJob = null
        timerJob?.cancel()
        timerJob = null
        removeTouchMarker()
    }

    private fun startElapsedTimer(originUptimeMs: Long) {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (true) {
                if (!isPaused) {
                    val elapsed = (SystemClock.uptimeMillis() - originUptimeMs).coerceAtLeast(0L)
                    MacroEngineController.updateStatus { it.copy(elapsedMs = elapsed) }
                }
                delay(150L)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installCaptureLayer() {
        removeCaptureLayer()
        val (screenW, screenH) = getScreenDimensions()

        val view = View(this).apply {
            setBackgroundColor(Color.argb(26, 255, 90, 82))
            setOnTouchListener { _, event ->
                handleCaptureTouch(event, screenW, screenH)
                true
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )

        runCatching {
            windowManager.addView(view, params)
            captureLayerView = view
            captureLayerParams = params
        }
    }

    private fun removeCaptureLayer() {
        captureLayerView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        captureLayerView = null
        captureLayerParams = null
    }

    private fun bringOverlayBarToFront() {
        val handles = overlayHandles ?: return
        val params = overlayParams ?: return
        runCatching {
            windowManager.removeView(handles.root)
            windowManager.addView(handles.root, params)
        }
    }

    private fun handleCaptureTouch(event: MotionEvent, screenW: Int, screenH: Int) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.rawX
                touchDownY = event.rawY
                touchDownTimeMs = SystemClock.uptimeMillis()
            }

            MotionEvent.ACTION_UP -> {
                val upX = event.rawX
                val upY = event.rawY
                val upTime = SystemClock.uptimeMillis()
                val duration = (upTime - touchDownTimeMs).coerceIn(40L, 10_000L)
                val delayBefore = (touchDownTimeMs - lastEventEndTimeMs).coerceAtLeast(0L)
                val distance = hypot((upX - touchDownX).toDouble(), (upY - touchDownY).toDouble())

                val type = when {
                    distance > touchSlopPx * 1.5 -> GestureActionType.SWIPE
                    duration >= 450L -> GestureActionType.LONG_PRESS
                    else -> GestureActionType.TAP
                }

                val step = MacroStep(
                    orderIndex = recordedSteps.size,
                    type = type,
                    startX = touchDownX,
                    startY = touchDownY,
                    endX = if (type == GestureActionType.SWIPE) upX else null,
                    endY = if (type == GestureActionType.SWIPE) upY else null,
                    delayBeforeMs = if (recordedSteps.isEmpty()) 150L else delayBefore,
                    durationMs = if (type == GestureActionType.TAP) duration.coerceIn(45L, 200L) else duration,
                    coordinateSpace = MacroCoordinateSpace.SCREEN,
                    normStartX = (touchDownX / screenW.coerceAtLeast(1)).coerceIn(0f, 1f),
                    normStartY = (touchDownY / screenH.coerceAtLeast(1)).coerceIn(0f, 1f),
                    normEndX = if (type == GestureActionType.SWIPE) {
                        (upX / screenW.coerceAtLeast(1)).coerceIn(0f, 1f)
                    } else null,
                    normEndY = if (type == GestureActionType.SWIPE) {
                        (upY / screenH.coerceAtLeast(1)).coerceIn(0f, 1f)
                    } else null,
                )

                recordedSteps.add(step)
                lastEventEndTimeMs = upTime
                MacroEngineController.updateStatus {
                    it.copy(
                        recordedStepCount = recordedSteps.size,
                        totalSteps = recordedSteps.size,
                        lastRecordedStep = step,
                        statusMessage = "Grabado #${recordedSteps.size}: ${type.name}",
                    )
                }
                refreshOverlayUi()

                serviceScope.launch {
                    val layer = captureLayerView ?: return@launch
                    layer.visibility = View.GONE
                    delay(20L)
                    dispatchSingleGesture(
                        type = step.type,
                        startX = step.startX,
                        startY = step.startY,
                        endX = step.endX,
                        endY = step.endY,
                        durationMs = step.durationMs.coerceIn(40L, 1200L),
                    )
                    if (MacroEngineController.status.value.mode == EngineMode.RECORDING) {
                        layer.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun showTouchMarkerAt(x: Float, y: Float) {
        val view = touchMarkerView ?: OverlayBarViewFactory.createMarkerView(this).also {
            touchMarkerView = it
        }
        val halfPx = (34f * resources.displayMetrics.density / 2f).toInt()
        val params = touchMarkerParams ?: WindowManager.LayoutParams(
            halfPx * 2,
            halfPx * 2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }.also {
            touchMarkerParams = it
        }

        params.x = (x - halfPx).toInt()
        params.y = (y - halfPx).toInt()
        runCatching {
            if (view.parent == null) {
                windowManager.addView(view, params)
            } else {
                view.visibility = View.VISIBLE
                windowManager.updateViewLayout(view, params)
            }
        }
    }

    private fun hideTouchMarker() {
        touchMarkerView?.visibility = View.GONE
    }

    private fun removeTouchMarker() {
        touchMarkerView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        touchMarkerView = null
        touchMarkerParams = null
    }

    private suspend fun dispatchSingleGesture(
        type: GestureActionType,
        startX: Float,
        startY: Float,
        endX: Float?,
        endY: Float?,
        durationMs: Long,
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        val safeStartX = startX.coerceAtLeast(1f)
        val safeStartY = startY.coerceAtLeast(1f)
        val path = Path().apply {
            moveTo(safeStartX, safeStartY)
            if (type == GestureActionType.SWIPE && endX != null && endY != null) {
                lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
            }
        }
        val safeDuration = durationMs.coerceIn(20L, 15_000L)
        val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        suspendCancellableCoroutine { continuation ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
                null,
            )
            if (!dispatched && continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    private fun getScreenDimensions(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        } else {
            val displayManager = getSystemService(DisplayManager::class.java)
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(1080) to metrics.heightPixels.coerceAtLeast(2400)
        }
    }
}
