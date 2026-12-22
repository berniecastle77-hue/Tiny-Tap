package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.MainActivity
import com.example.data.EngineMode
import com.example.data.EngineStatus
import com.example.data.Macro
import com.example.data.MacroStep
import com.example.data.PlaybackSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference

object MacroEngineController {

    const val EXTRA_NAV_TARGET = "extra_nav_target"
    const val NAV_TARGET_EDITOR = "editor"
    const val NAV_TARGET_SETTINGS = "settings"

    private var serviceRef: WeakReference<MacroAccessibilityService>? = null
    private var settingsMutationCallback: (((PlaybackSettings) -> PlaybackSettings) -> Unit)? = null

    private val _status = MutableStateFlow(EngineStatus())
    val status: StateFlow<EngineStatus> = _status.asStateFlow()

    private val _activeSteps = MutableStateFlow<List<MacroStep>>(emptyList())
    val activeSteps: StateFlow<List<MacroStep>> = _activeSteps.asStateFlow()

    private val _recordedFinished = MutableSharedFlow<List<MacroStep>>(extraBufferCapacity = 4)
    val recordedFinished: SharedFlow<List<MacroStep>> = _recordedFinished.asSharedFlow()

    private val _settingsFlow = MutableStateFlow(PlaybackSettings())
    val settingsFlow: StateFlow<PlaybackSettings> = _settingsFlow.asStateFlow()

    @Volatile
    var currentSettings: PlaybackSettings = PlaybackSettings()
        private set

    fun attachService(service: MacroAccessibilityService) {
        serviceRef = WeakReference(service)
        _status.update {
            it.copy(
                isServiceConnected = true,
                statusMessage = "Servicio de accesibilidad activo",
            )
        }
    }

    fun detachService() {
        serviceRef = null
        _status.update {
            it.copy(
                isServiceConnected = false,
                isOverlayVisible = false,
                mode = EngineMode.IDLE,
                currentStepIndex = -1,
                countdownRemaining = 0,
                statusMessage = "Servicio desconectado",
            )
        }
    }

    fun bindSettingsUpdater(updater: ((PlaybackSettings) -> PlaybackSettings) -> Unit) {
        settingsMutationCallback = updater
    }

    fun mutateSettingsFromOverlay(transform: (PlaybackSettings) -> PlaybackSettings) {
        val next = transform(currentSettings)
        currentSettings = next
        _settingsFlow.value = next
        settingsMutationCallback?.invoke(transform)
        serviceRef?.get()?.applyOverlaySettings(next)
    }

    fun updateSettings(settings: PlaybackSettings) {
        currentSettings = settings
        _settingsFlow.value = settings
        serviceRef?.get()?.applyOverlaySettings(settings)
    }

    fun loadMacro(macro: Macro) {
        _activeSteps.value = macro.steps.sortedBy { it.orderIndex }
        _status.update {
            it.copy(
                activeMacroName = macro.name,
                totalSteps = macro.steps.size,
                recordedStepCount = macro.steps.size,
            )
        }
        serviceRef?.get()?.refreshOverlayUi()
    }

    fun updateActiveSteps(steps: List<MacroStep>, macroName: String = _status.value.activeMacroName) {
        _activeSteps.value = steps
        _status.update {
            it.copy(
                activeMacroName = macroName,
                totalSteps = steps.size,
                recordedStepCount = steps.size,
            )
        }
        serviceRef?.get()?.refreshOverlayUi()
    }

    fun emitRecordedMacro(steps: List<MacroStep>) {
        if (steps.isNotEmpty()) {
            _activeSteps.value = steps
            _recordedFinished.tryEmit(steps)
        }
    }

    fun updateStatus(transform: (EngineStatus) -> EngineStatus) {
        _status.update(transform)
    }

    fun showFloatingOverlay(): Boolean {
        val service = serviceRef?.get() ?: return false
        service.showOverlayBar()
        return true
    }

    fun hideFloatingOverlay() {
        serviceRef?.get()?.hideOverlayBar()
    }

    fun startSystemRecording(): Boolean {
        val service = serviceRef?.get() ?: return false
        service.startRecording()
        return true
    }

    fun stopSystemRecording() {
        serviceRef?.get()?.stopRecording()
    }

    fun startSystemPlayback(): Boolean {
        val service = serviceRef?.get() ?: return false
        val steps = _activeSteps.value
        if (steps.isEmpty()) return false
        service.startPlayback(steps, currentSettings)
        return true
    }

    fun stopAll() {
        serviceRef?.get()?.stopAllActions()
        _status.update {
            it.copy(
                mode = EngineMode.IDLE,
                currentStepIndex = -1,
                countdownRemaining = 0,
                statusMessage = "Detenido",
            )
        }
    }

    fun openMainActivity(context: Context, target: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_NAV_TARGET, target)
        }
        runCatching { context.startActivity(intent) }
    }

    fun isAccessibilityEnabledInSettings(context: Context): Boolean {
        val expectedComponent = ComponentName(context, MacroAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabledServices
            .split(':')
            .any { entry ->
                ComponentName.unflattenFromString(entry) == expectedComponent
            }
    }

    fun isServiceReady(): Boolean = serviceRef?.get() != null
}
