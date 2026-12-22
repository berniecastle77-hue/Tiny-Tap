package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.service.MacroEngineController
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.ScheduleMacroDialog
import com.example.ui.screens.ControlDeckScreen
import com.example.ui.screens.MacroEditorScreen
import com.example.ui.screens.MacrosScreen
import com.example.ui.screens.PracticeCanvasScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.TinyTapTheme
import com.example.ui.theme.TinyTapThemeExtras
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.coroutines.flow.MutableStateFlow

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CONTROL(
        route = "control",
        label = "Grabador",
        selectedIcon = Icons.Rounded.RadioButtonChecked,
        unselectedIcon = Icons.Outlined.RadioButtonChecked,
    ),
    MACROS(
        route = "macros",
        label = "Macros",
        selectedIcon = Icons.Rounded.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy,
    ),
    CANVAS(
        route = "canvas",
        label = "Lienzo",
        selectedIcon = Icons.Rounded.TouchApp,
        unselectedIcon = Icons.Outlined.TouchApp,
    ),
}

class MainActivity : ComponentActivity() {
    private val pendingNavTarget = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingNavTarget.value = intent?.getStringExtra(MacroEngineController.EXTRA_NAV_TARGET)
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val navTarget by pendingNavTarget.collectAsStateWithLifecycle()
            TinyTapTheme(themeMode = settings.themeMode) {
                TinyTapApp(
                    viewModel = vm,
                    pendingNavTarget = navTarget,
                    onConsumeNavTarget = { pendingNavTarget.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNavTarget.value = intent.getStringExtra(MacroEngineController.EXTRA_NAV_TARGET)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TinyTapApp(
    viewModel: MainViewModel,
    pendingNavTarget: String? = null,
    onConsumeNavTarget: () -> Unit = {},
) {
    val context = LocalContext.current
    val extras = TinyTapThemeExtras.colors

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabledInSettings.collectAsStateWithLifecycle()
    val macros by viewModel.macros.collectAsStateWithLifecycle()
    val selectedMacro by viewModel.selectedMacro.collectAsStateWithLifecycle()
    val activeSteps by viewModel.activeSteps.collectAsStateWithLifecycle()
    val recentPackages by viewModel.recentPackages.collectAsStateWithLifecycle()
    val editorMacroId by viewModel.editorMacroId.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.CONTROL) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importMacroFromUri(uri)
        }
    }

    // Re-check Accessibility Service state whenever the user returns from system settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAccessibilityStatus(context)
    }

    LaunchedEffect(pendingNavTarget) {
        when (pendingNavTarget) {
            MacroEngineController.NAV_TARGET_EDITOR -> {
                showSettingsSheet = false
                viewModel.openEditorForActiveMacro()
                onConsumeNavTarget()
            }

            MacroEngineController.NAV_TARGET_SETTINGS -> {
                viewModel.closeMacroEditor()
                showSettingsSheet = true
                onConsumeNavTarget()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.RequestAccessibilityDisclosure -> showDisclosureDialog = true
                is UiEvent.ShareMacroJson -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, event.fileName)
                        putExtra(Intent.EXTRA_TEXT, event.json)
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Exportar ${event.fileName}"),
                        )
                    }.onFailure {
                        snackbarHostState.showSnackbar("No hay apps disponibles para compartir JSON")
                    }
                }
            }
        }
    }

    // If editing a macro, show full-screen editor with BackHandler
    val macroBeingEdited = editorMacroId?.let { id -> macros.firstOrNull { it.id == id } }
    if (macroBeingEdited != null) {
        MacroEditorScreen(
            macro = macroBeingEdited,
            recentPackages = recentPackages,
            onSave = { updated -> viewModel.updateMacro(updated) },
            onBack = { viewModel.closeMacroEditor() },
        )
        return
    }

    if (currentTab != AppTab.CONTROL) {
        BackHandler { currentTab = AppTab.CONTROL }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = extras.playAccent,
                                selectedTextColor = extras.playAccent,
                                indicatorColor = extras.playContainer,
                            ),
                            modifier = Modifier.testTag("nav_item_${tab.route}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(extras.recAccent),
                                )
                                Text(
                                    text = "TinyTap",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Ajustes",
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = extras.playAccent,
                                        selectedTextColor = extras.playAccent,
                                        indicatorColor = extras.playContainer,
                                    ),
                                    modifier = Modifier.testTag("nav_item_${tab.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    label = "tab_content",
                ) { tab ->
                    when (tab) {
                        AppTab.CONTROL -> ControlDeckScreen(
                            engineStatus = engineStatus,
                            isAccessibilityEnabledInSettings = isAccessibilityEnabled,
                            settings = settings,
                            activeMacro = selectedMacro,
                            activeSteps = activeSteps,
                            onOpenAccessibilitySetup = { showDisclosureDialog = true },
                            onRecordClick = { viewModel.onDeckRecordClick() },
                            onPlayClick = { viewModel.onDeckPlayClick() },
                            onStopClick = { viewModel.onDeckStopClick() },
                            onToggleOverlay = { viewModel.toggleFloatingOverlay() },
                            onScheduleClick = { showScheduleDialog = true },
                            onAddFloatingTarget = { viewModel.onAddFloatingTarget() },
                            onSpeedSelected = { viewModel.setSpeed(it) },
                            onLoopCountChange = { viewModel.setLoopCount(it) },
                            onToggleInfiniteLoop = { viewModel.toggleInfiniteLoop() },
                            onCountdownSelected = { viewModel.setCountdown(it) },
                            onOpenEditor = { id -> viewModel.openMacroEditor(id) },
                            onOpenCanvas = { currentTab = AppTab.CANVAS },
                            onShareActive = { macro -> viewModel.exportMacro(macro) },
                        )

                        AppTab.MACROS -> MacrosScreen(
                            macros = macros,
                            selectedMacroId = selectedMacro?.id ?: 0L,
                            onSelectMacro = { macro ->
                                viewModel.selectMacro(macro)
                                currentTab = AppTab.CONTROL
                            },
                            onEditMacro = { id -> viewModel.openMacroEditor(id) },
                            onDuplicateMacro = { viewModel.duplicateMacro(it) },
                            onDeleteMacro = { viewModel.deleteMacro(it) },
                            onExportMacro = { viewModel.exportMacro(it) },
                            onCreateMacro = { name, desc, cat -> viewModel.createEmptyMacro(name, desc, cat) },
                            onImportJsonClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onOpenCanvas = { currentTab = AppTab.CANVAS },
                        )

                        AppTab.CANVAS -> PracticeCanvasScreen(
                            settings = settings,
                            loadedSteps = activeSteps,
                            onSaveRecording = { name, steps, w, h ->
                                viewModel.saveCanvasRecordingAsMacro(name, steps, w, h)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = settings,
            onThemeChange = { viewModel.setThemeMode(it) },
            onLoopIntervalChange = { viewModel.setLoopIntervalMs(it) },
            onUseFixedDelayChange = { viewModel.setUseFixedDelay(it) },
            onFixedDelayMsChange = { viewModel.setFixedDelayMs(it) },
            onTapDurationMsChange = { viewModel.setTapDurationMs(it) },
            onRandomOffsetPxChange = { viewModel.setRandomOffsetPx(it) },
            onRandomDelayPercentChange = { viewModel.setRandomDelayPercent(it) },
            onMaxRuntimeMinutesChange = { viewModel.setMaxRuntimeMinutes(it) },
            onHapticFeedbackChange = { viewModel.setHapticFeedback(it) },
            onShowMarkersChange = { viewModel.setShowTouchMarkers(it) },
            onVolumeStopChange = { viewModel.setVolumeDownStop(it) },
            onCompactOverlayChange = { viewModel.setCompactOverlay(it) },
            onOverlaySizeChange = { viewModel.setOverlaySize(it) },
            onOverlayScaleChange = { viewModel.setOverlayScale(it) },
            onOpacityChange = { viewModel.setOverlayOpacity(it) },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showScheduleDialog) {
        ScheduleMacroDialog(
            onSchedule = { delaySec, label ->
                showScheduleDialog = false
                viewModel.onScheduleMacro(delaySec, label)
            },
            onDismiss = { showScheduleDialog = false },
        )
    }

    if (showDisclosureDialog) {
        AccessibilityDisclosureDialog(
            onConfirm = {
                showDisclosureDialog = false
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
            onDismiss = { showDisclosureDialog = false },
        )
    }
}
