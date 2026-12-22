package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EngineMode
import com.example.data.EngineStatus
import com.example.data.GestureActionType
import com.example.data.Macro
import com.example.data.MacroCategories
import com.example.data.MacroCoordinateSpace
import com.example.data.MacroRepository
import com.example.data.MacroStep
import com.example.data.OverlaySize
import com.example.data.PlaybackSettings
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.local.AppDatabase
import com.example.service.MacroEngineController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class ShareMacroJson(val fileName: String, val json: String) : UiEvent
    data object RequestAccessibilityDisclosure : UiEvent
}

data class SandboxMacroDraft(
    val name: String = "Grabación rápida",
    val steps: List<MacroStep> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val macroRepository = MacroRepository(database.macroDao())
    private val prefsRepository = PreferencesRepository(application)

    val settings: StateFlow<PlaybackSettings> = prefsRepository.settings
    val engineStatus: StateFlow<EngineStatus> = MacroEngineController.status
    val activeSteps: StateFlow<List<MacroStep>> = MacroEngineController.activeSteps
    val recentPackages: StateFlow<List<String>> = MacroEngineController.recentPackages

    val macros: StateFlow<List<Macro>> = macroRepository.allMacros
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    private val _selectedMacroId = MutableStateFlow(prefsRepository.getLastActiveMacroId())
    val selectedMacroId: StateFlow<Long> = _selectedMacroId.asStateFlow()

    val selectedMacro: StateFlow<Macro?> = combine(macros, _selectedMacroId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    private val _isAccessibilityEnabledInSettings = MutableStateFlow(
        MacroEngineController.isAccessibilityEnabledInSettings(application),
    )
    val isAccessibilityEnabledInSettings: StateFlow<Boolean> =
        _isAccessibilityEnabledInSettings.asStateFlow()

    private val _editorMacroId = MutableStateFlow<Long?>(null)
    val editorMacroId: StateFlow<Long?> = _editorMacroId.asStateFlow()

    private val _unsavedDraft = MutableStateFlow<Macro?>(null)
    val unsavedDraft: StateFlow<Macro?> = _unsavedDraft.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        MacroEngineController.updateSettings(settings.value)
        MacroEngineController.bindSettingsUpdater { transform ->
            prefsRepository.updateSettings(transform)
        }

        viewModelScope.launch {
            settings.collect { current ->
                MacroEngineController.updateSettings(current)
            }
        }

        // Sync newly recorded system-wide macro into Room automatically or as active draft
        viewModelScope.launch {
            MacroEngineController.recordedFinished.collect { steps ->
                if (steps.isNotEmpty()) {
                    val timestamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val newMacro = Macro(
                        name = "Macro $timestamp",
                        description = "Grabado en pantalla",
                        loopCount = settings.value.loopCount,
                        infiniteLoop = settings.value.infiniteLoop,
                        speedMultiplier = settings.value.speedMultiplier,
                        coordinateSpace = MacroCoordinateSpace.SCREEN,
                        steps = steps,
                    )
                    val id = macroRepository.saveMacro(newMacro)
                    _selectedMacroId.value = id
                    prefsRepository.saveLastActiveMacroId(id)
                    MacroEngineController.updateActiveSteps(steps, newMacro.name)
                    _events.tryEmit(
                        UiEvent.Snackbar("Macro guardado: ${newMacro.name} (${steps.size} acciones)"),
                    )
                }
            }
        }

        // Hydrate active macro into engine when database loads
        viewModelScope.launch {
            selectedMacro.collect { macro ->
                if (
                    macro != null &&
                    engineStatus.value.mode == EngineMode.IDLE &&
                    activeSteps.value.isEmpty()
                ) {
                    MacroEngineController.loadMacro(macro)
                }
            }
        }
    }

    fun refreshAccessibilityStatus(context: Context) {
        _isAccessibilityEnabledInSettings.value =
            MacroEngineController.isAccessibilityEnabledInSettings(context)
    }

    fun selectMacro(macro: Macro) {
        _selectedMacroId.value = macro.id
        prefsRepository.saveLastActiveMacroId(macro.id)
        MacroEngineController.loadMacro(macro)
        _events.tryEmit(UiEvent.Snackbar("Cargado: ${macro.name}"))
    }

    fun openMacroEditor(macroId: Long) {
        _editorMacroId.value = macroId
    }

    fun closeMacroEditor() {
        _editorMacroId.value = null
    }

    fun createEmptyMacro(
        name: String,
        description: String = "",
        category: String = MacroCategories.GENERAL,
        openEditor: Boolean = true,
    ) {
        viewModelScope.launch {
            val macro = Macro(
                name = name.trim().ifEmpty { "Nuevo macro" },
                description = description.trim(),
                category = category.ifBlank { MacroCategories.GENERAL },
                loopCount = settings.value.loopCount,
                infiniteLoop = settings.value.infiniteLoop,
                speedMultiplier = settings.value.speedMultiplier,
                coordinateSpace = MacroCoordinateSpace.SCREEN,
                steps = listOf(
                    MacroStep(
                        orderIndex = 0,
                        type = GestureActionType.TAP,
                        startX = 540f,
                        startY = 1200f,
                        delayBeforeMs = 300L,
                        durationMs = 65L,
                        normStartX = 0.5f,
                        normStartY = 0.5f,
                    ),
                ),
            )
            val id = macroRepository.saveMacro(macro)
            _selectedMacroId.value = id
            prefsRepository.saveLastActiveMacroId(id)
            if (openEditor) {
                _editorMacroId.value = id
            }
            MacroEngineController.loadMacro(macro.copy(id = id))
            _events.tryEmit(UiEvent.Snackbar("Macro creado"))
        }
    }

    fun saveCanvasRecordingAsMacro(
        name: String,
        steps: List<MacroStep>,
        canvasWidthPx: Int,
        canvasHeightPx: Int,
    ) {
        if (steps.isEmpty()) return
        viewModelScope.launch {
            val macro = Macro(
                name = name.trim().ifEmpty { "Secuencia táctil" },
                description = "Grabado en el lienzo interactivo",
                loopCount = settings.value.loopCount,
                infiniteLoop = settings.value.infiniteLoop,
                speedMultiplier = settings.value.speedMultiplier,
                coordinateSpace = MacroCoordinateSpace.CANVAS,
                screenWidth = canvasWidthPx.coerceAtLeast(1),
                screenHeight = canvasHeightPx.coerceAtLeast(1),
                steps = steps.mapIndexed { idx, s -> s.copy(orderIndex = idx) },
            )
            val id = macroRepository.saveMacro(macro)
            _selectedMacroId.value = id
            prefsRepository.saveLastActiveMacroId(id)
            MacroEngineController.loadMacro(macro.copy(id = id))
            _events.tryEmit(UiEvent.Snackbar("Guardado \"${macro.name}\" (${steps.size} pasos)"))
        }
    }

    fun updateMacro(macro: Macro, showFeedback: Boolean = true) {
        viewModelScope.launch {
            val savedId = macroRepository.saveMacro(macro)
            val updated = macro.copy(id = savedId)
            if (_selectedMacroId.value == savedId || _selectedMacroId.value == 0L) {
                _selectedMacroId.value = savedId
                prefsRepository.saveLastActiveMacroId(savedId)
                MacroEngineController.loadMacro(updated)
            }
            if (showFeedback) {
                _events.tryEmit(UiEvent.Snackbar("Cambios guardados"))
            }
        }
    }

    fun duplicateMacro(macro: Macro) {
        viewModelScope.launch {
            macroRepository.duplicateMacro(macro)
            _events.tryEmit(UiEvent.Snackbar("Macro duplicado"))
        }
    }

    fun deleteMacro(macro: Macro) {
        viewModelScope.launch {
            macroRepository.deleteMacro(macro.id)
            if (_selectedMacroId.value == macro.id) {
                _selectedMacroId.value = 0L
                MacroEngineController.updateActiveSteps(emptyList(), "")
            }
            if (_editorMacroId.value == macro.id) {
                _editorMacroId.value = null
            }
            _events.tryEmit(UiEvent.Snackbar("Macro eliminado"))
        }
    }

    fun exportMacro(macro: Macro) {
        val json = macroRepository.exportMacroToJson(macro)
        val safeFile = macro.name
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "macro" }
        _events.tryEmit(UiEvent.ShareMacroJson("${safeFile}.tinytap.json", json))
    }

    fun importMacroFromUri(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                _events.tryEmit(UiEvent.Snackbar("No se pudo leer el archivo seleccionado"))
                return@launch
            }
            val result = macroRepository.importMacroFromJson(content)
            result.onSuccess { newId ->
                _selectedMacroId.value = newId
                prefsRepository.saveLastActiveMacroId(newId)
                macroRepository.getMacro(newId)?.let { MacroEngineController.loadMacro(it) }
                _events.tryEmit(UiEvent.Snackbar("Macro importado correctamente"))
            }.onFailure {
                _events.tryEmit(UiEvent.Snackbar("Archivo JSON no válido para TinyTap"))
            }
        }
    }

    // --- System-wide Accessibility Controls ---

    fun toggleFloatingOverlay() {
        if (!MacroEngineController.isServiceReady()) {
            _events.tryEmit(UiEvent.RequestAccessibilityDisclosure)
            return
        }
        if (engineStatus.value.isOverlayVisible) {
            MacroEngineController.hideFloatingOverlay()
        } else {
            MacroEngineController.showFloatingOverlay()
            _events.tryEmit(UiEvent.Snackbar("Barra flotante activada"))
        }
    }

    fun onDeckRecordClick() {
        if (engineStatus.value.mode == EngineMode.RECORDING) {
            MacroEngineController.stopSystemRecording()
            return
        }
        if (!MacroEngineController.isServiceReady()) {
            _events.tryEmit(UiEvent.RequestAccessibilityDisclosure)
            return
        }
        MacroEngineController.startSystemRecording()
    }

    fun onDeckPlayClick() {
        when (engineStatus.value.mode) {
            EngineMode.PLAYING, EngineMode.PAUSED -> {
                MacroEngineController.pauseOrResumePlayback()
                return
            }

            EngineMode.COUNTDOWN, EngineMode.SCHEDULED -> {
                MacroEngineController.stopAll()
                return
            }

            else -> Unit
        }
        if (!MacroEngineController.isServiceReady()) {
            _events.tryEmit(UiEvent.RequestAccessibilityDisclosure)
            return
        }
        if (activeSteps.value.isEmpty() && engineStatus.value.targetPinCount == 0) {
            val loaded = selectedMacro.value
            if (loaded != null && loaded.steps.isNotEmpty()) {
                MacroEngineController.loadMacro(loaded)
            } else {
                _events.tryEmit(UiEvent.Snackbar("Graba un macro o añade puntos primero"))
                return
            }
        }
        MacroEngineController.startSystemPlayback()
    }

    fun onScheduleMacro(delaySeconds: Long, label: String) {
        if (!MacroEngineController.isServiceReady()) {
            _events.tryEmit(UiEvent.RequestAccessibilityDisclosure)
            return
        }
        if (activeSteps.value.isEmpty() && engineStatus.value.targetPinCount == 0) {
            val loaded = selectedMacro.value
            if (loaded != null && loaded.steps.isNotEmpty()) {
                MacroEngineController.loadMacro(loaded)
            } else {
                _events.tryEmit(UiEvent.Snackbar("Graba o carga un macro primero"))
                return
            }
        }
        val started = MacroEngineController.startScheduledPlayback(delaySeconds, label)
        if (started) {
            _events.tryEmit(UiEvent.Snackbar("Inicio programado $label"))
        }
    }

    fun onAddFloatingTarget() {
        if (!MacroEngineController.isServiceReady()) {
            _events.tryEmit(UiEvent.RequestAccessibilityDisclosure)
            return
        }
        MacroEngineController.addFloatingTarget()
        _events.tryEmit(UiEvent.Snackbar("Objetivo añadido: arrástralo al botón deseado"))
    }

    fun onDeckStopClick() {
        MacroEngineController.stopAll()
    }

    fun clearActiveDraft() {
        MacroEngineController.updateActiveSteps(emptyList(), "")
        _unsavedDraft.value = null
    }

    // --- Settings Updates ---

    fun setSpeed(multiplier: Float) {
        prefsRepository.updateSettings { it.copy(speedMultiplier = multiplier.coerceIn(0.25f, 20f)) }
    }

    fun setLoopCount(count: Int) {
        prefsRepository.updateSettings {
            it.copy(loopCount = count.coerceIn(1, 999), infiniteLoop = false)
        }
    }

    fun toggleInfiniteLoop() {
        prefsRepository.updateSettings { it.copy(infiniteLoop = !it.infiniteLoop) }
    }

    fun openEditorForActiveMacro() {
        val current = selectedMacro.value
        if (current != null && current.id != 0L) {
            _editorMacroId.value = current.id
        } else {
            val steps = activeSteps.value
            if (steps.isNotEmpty()) {
                viewModelScope.launch {
                    val draft = Macro(
                        name = engineStatus.value.activeMacroName.ifBlank { "Macro actual" },
                        steps = steps,
                    )
                    val id = macroRepository.saveMacro(draft)
                    _selectedMacroId.value = id
                    prefsRepository.saveLastActiveMacroId(id)
                    _editorMacroId.value = id
                }
            } else {
                createEmptyMacro("Nuevo macro")
            }
        }
    }

    fun setCountdown(seconds: Int) {
        prefsRepository.updateSettings { it.copy(countdownSeconds = seconds.coerceIn(0, 10)) }
    }

    fun setLoopIntervalMs(ms: Long) {
        prefsRepository.updateSettings { it.copy(loopIntervalMs = ms.coerceIn(0L, 60_000L)) }
    }

    fun setUseFixedDelay(enabled: Boolean) {
        prefsRepository.updateSettings { it.copy(useFixedDelay = enabled) }
    }

    fun setFixedDelayMs(ms: Long) {
        prefsRepository.updateSettings { it.copy(fixedDelayMs = ms.coerceIn(20L, 10_000L)) }
    }

    fun setTapDurationMs(ms: Long) {
        prefsRepository.updateSettings { it.copy(tapDurationMs = ms.coerceIn(25L, 500L)) }
    }

    fun setRandomOffsetPx(px: Int) {
        prefsRepository.updateSettings { it.copy(randomOffsetPx = px.coerceIn(0, 32)) }
    }

    fun setRandomDelayPercent(percent: Int) {
        prefsRepository.updateSettings { it.copy(randomDelayPercent = percent.coerceIn(0, 40)) }
    }

    fun setMaxRuntimeMinutes(minutes: Int) {
        prefsRepository.updateSettings { it.copy(maxRuntimeMinutes = minutes.coerceIn(0, 120)) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        prefsRepository.updateSettings { it.copy(hapticFeedback = enabled) }
    }

    fun setOverlaySize(size: OverlaySize) {
        prefsRepository.updateSettings { it.copy(overlaySize = size, overlayScale = size.scale) }
    }

    fun setOverlayScale(scale: Float) {
        prefsRepository.updateSettings { it.copy(overlayScale = scale.coerceIn(0.70f, 1.35f)) }
    }

    fun setShowTouchMarkers(enabled: Boolean) {
        prefsRepository.updateSettings { it.copy(showTouchMarkers = enabled) }
    }

    fun setVolumeDownStop(enabled: Boolean) {
        prefsRepository.updateSettings { it.copy(volumeDownEmergencyStop = enabled) }
    }

    fun setOverlayOpacity(opacity: Float) {
        prefsRepository.updateSettings { it.copy(overlayOpacity = opacity.coerceIn(0.45f, 1.0f)) }
    }

    fun setCompactOverlay(compact: Boolean) {
        prefsRepository.updateSettings { it.copy(compactOverlay = compact) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefsRepository.updateSettings { it.copy(themeMode = mode) }
    }
}
