package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.EngineMode
import com.example.data.EngineStatus
import com.example.data.OverlaySize
import com.example.data.PlaybackSettings
import com.example.ui.util.formatDurationMs
import com.example.ui.util.formatSpeed
import kotlin.math.abs

data class OverlayBarCallbacks(
    val onRecClick: () -> Unit,
    val onPlayPauseClick: () -> Unit,
    val onStopClick: () -> Unit,
    val onToggleConfigClick: () -> Unit,
    val onCollapseClick: () -> Unit,
    val onExpandClick: () -> Unit,
    val onCloseClick: () -> Unit,
    val onSpeedSelected: (Float) -> Unit,
    val onLoopMinus: () -> Unit,
    val onLoopPlus: () -> Unit,
    val onLoopInfiniteToggle: () -> Unit,
    val onCountdownCycle: () -> Unit,
    val onFixedDelayToggle: () -> Unit,
    val onFixedDelayCycle: () -> Unit,
    val onHumanizeToggle: () -> Unit,
    val onScaleMinus: () -> Unit,
    val onScalePlus: () -> Unit,
    val onOverlaySizePreset: (OverlaySize) -> Unit,
    val onAddTargetClick: () -> Unit,
    val onRemoveTargetClick: () -> Unit,
    val onSaveTargetsClick: () -> Unit,
    val onOpenEditorClick: () -> Unit,
    val onOpenSettingsClick: () -> Unit,
)

data class OverlayBarHandles(
    val root: LinearLayout,
    val collapsedBubble: TextView,
    val toolbarRow: LinearLayout,
    val dragHandle: TextView,
    val recButton: ImageButton,
    val playPauseButton: ImageButton,
    val stopButton: ImageButton,
    val configButton: ImageButton,
    val collapseButton: ImageButton,
    val statusBadge: TextView,
    val closeButton: ImageButton,
    val configDrawer: LinearLayout,
    val speedChips: Map<Float, TextView>,
    val loopValueText: TextView,
    val loopInfChip: TextView,
    val countdownChip: TextView,
    val fixedToggleChip: TextView,
    val fixedValueChip: TextView,
    val humanizeChip: TextView,
    val scaleValueText: TextView,
    val sizePresetChips: Map<OverlaySize, TextView>,
    val targetCountText: TextView,
    val saveTargetsBtn: TextView,
    val activeMacroLabel: TextView,
)

object OverlayBarViewFactory {

    private const val BG_GRAPHITE = 0xFF161B22.toInt()
    private const val BG_DRAWER = 0xFF11161E.toInt()
    private const val BG_OLED = 0xFF090C10.toInt()
    private const val BORDER_SLATE = 0xFF2E3744.toInt()
    private const val ACCENT_REC = 0xFFFF5A52.toInt()
    private const val ACCENT_REC_BG = 0xFF3E1918.toInt()
    private const val ACCENT_PLAY = 0xFF2EE59D.toInt()
    private const val ACCENT_PLAY_BG = 0xFF103329.toInt()
    private const val ACCENT_AMBER = 0xFFFFB74D.toInt()
    private const val ACCENT_AMBER_BG = 0xFF3A2910.toInt()
    private const val SURFACE_BTN = 0xFF222933.toInt()
    private const val TEXT_PRIMARY = 0xFFF3F6FA.toInt()
    private const val TEXT_MUTED = 0xFF9AA7B8.toInt()

    private val SPEED_OPTIONS = listOf(0.5f, 1.0f, 2.0f, 5.0f, 10.0f)

    fun create(
        context: Context,
        callbacks: OverlayBarCallbacks,
    ): OverlayBarHandles {
        val dp = { v: Float ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v,
                context.resources.displayMetrics,
            ).toInt()
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(12f).toFloat()
        }

        // Collapsed sleek floating bubble (tap to expand, drag to move)
        val collapsedBubble = TextView(context).apply {
            text = "●"
            setTextColor(ACCENT_PLAY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            contentDescription = "Expandir menú flotante TinyTap"
            visibility = View.GONE
            background = circleBg(BG_GRAPHITE, ACCENT_PLAY, dp(2f))
            layoutParams = LinearLayout.LayoutParams(dp(46f), dp(46f))
        }

        // Expanded compact toolbar row
        val toolbarRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(6f), dp(6f), dp(6f))
        }

        val dragHandle = TextView(context).apply {
            text = "⋮⋮"
            setTextColor(TEXT_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            contentDescription = "Mover barra flotante"
            layoutParams = LinearLayout.LayoutParams(dp(24f), dp(40f))
        }

        val recButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.presence_busy)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_REC)
            contentDescription = "Grabar o detener grabación"
            background = circleBg(SURFACE_BTN, ACCENT_REC, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                marginStart = dp(4f)
            }
            setOnClickListener { callbacks.onRecClick() }
        }

        val playPauseButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_media_play)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_PLAY)
            contentDescription = "Reproducir, pausar o reanudar"
            background = circleBg(SURFACE_BTN, ACCENT_PLAY, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                marginStart = dp(5f)
            }
            setOnClickListener { callbacks.onPlayPauseClick() }
        }

        val stopButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_delete)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_REC)
            contentDescription = "Detener por completo"
            visibility = View.GONE
            background = circleBg(ACCENT_REC_BG, ACCENT_REC, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f)).apply {
                marginStart = dp(5f)
            }
            setOnClickListener { callbacks.onStopClick() }
        }

        val statusBadge = TextView(context).apply {
            text = "0"
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(38f)
            setPadding(dp(7f), dp(4f), dp(7f), dp(4f))
            background = pillBg(BG_OLED, BORDER_SLATE, dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(30f),
            ).apply {
                marginStart = dp(5f)
            }
        }

        val configButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_AMBER)
            contentDescription = "Configurar y editar macro"
            background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f)).apply {
                marginStart = dp(5f)
            }
            setOnClickListener { callbacks.onToggleConfigClick() }
        }

        val collapseButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.arrow_up_float)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(TEXT_MUTED)
            contentDescription = "Contraer barra flotante"
            background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(34f), dp(34f)).apply {
                marginStart = dp(4f)
            }
            setOnClickListener { callbacks.onCollapseClick() }
        }

        val closeButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(TEXT_MUTED)
            contentDescription = "Cerrar barra flotante"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
            layoutParams = LinearLayout.LayoutParams(dp(32f), dp(32f)).apply {
                marginStart = dp(2f)
            }
            setOnClickListener { callbacks.onCloseClick() }
        }

        toolbarRow.addView(dragHandle)
        toolbarRow.addView(recButton)
        toolbarRow.addView(playPauseButton)
        toolbarRow.addView(stopButton)
        toolbarRow.addView(statusBadge)
        toolbarRow.addView(configButton)
        toolbarRow.addView(collapseButton)
        toolbarRow.addView(closeButton)

        // Expandable quick-config & edit drawer
        val configDrawer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10f), dp(8f), dp(10f), dp(10f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    0f, 0f, 0f, 0f,
                    dp(22f).toFloat(), dp(22f).toFloat(),
                    dp(22f).toFloat(), dp(22f).toFloat(),
                )
                setColor(BG_DRAWER)
                setStroke(dp(1f), BORDER_SLATE)
            }
        }

        val activeMacroLabel = TextView(context).apply {
            text = "Sin macro activo"
            setTextColor(TEXT_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setSingleLine(true)
            setPadding(dp(2f), 0, dp(2f), dp(6f))
        }
        configDrawer.addView(activeMacroLabel)

        // Floating menu size controls (live resize)
        configDrawer.addView(sectionLabel(context, "TAMAÑO DEL MENÚ"))
        val sizeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(4f)
                bottomMargin = dp(8f)
            }
        }
        val scaleMinusBtn = makeMiniBtn(context, "−", dp) { callbacks.onScaleMinus() }
        val scaleValueText = TextView(context).apply {
            text = "100%"
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(44f)
        }
        val scalePlusBtn = makeMiniBtn(context, "+", dp) { callbacks.onScalePlus() }
        sizeRow.addView(scaleMinusBtn)
        sizeRow.addView(scaleValueText)
        sizeRow.addView(scalePlusBtn)

        val sizePresetChips = linkedMapOf<OverlaySize, TextView>()
        OverlaySize.entries.forEach { preset ->
            val shortLabel = when (preset) {
                OverlaySize.SMALL -> "Peq"
                OverlaySize.NORMAL -> "Norm"
                OverlaySize.LARGE -> "Gde"
            }
            val chip = makeChip(context, shortLabel, dp).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f).apply {
                    marginStart = dp(4f)
                }
                setOnClickListener { callbacks.onOverlaySizePreset(preset) }
            }
            sizePresetChips[preset] = chip
            sizeRow.addView(chip)
        }
        configDrawer.addView(sizeRow)

        // Multi-point target pins row
        configDrawer.addView(sectionLabel(context, "OBJETIVOS MULTI-PUNTO"))
        val targetRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(4f)
                bottomMargin = dp(8f)
            }
        }
        val addTargetBtn = makeChip(context, "+ Punto", dp).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f)
            setOnClickListener { callbacks.onAddTargetClick() }
        }
        styleChip(addTargetBtn, true, ACCENT_PLAY, ACCENT_PLAY_BG, dp)

        val removeTargetBtn = makeMiniBtn(context, "−", dp) { callbacks.onRemoveTargetClick() }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(30f), dp(30f)).apply { marginStart = dp(4f) }
        }
        val targetCountText = TextView(context).apply {
            text = "0 pts"
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(44f)
            setPadding(dp(4f), 0, dp(4f), 0)
        }
        val saveTargetsBtn = makeChip(context, "Guardar", dp).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64f), dp(30f)).apply { marginStart = dp(4f) }
            setOnClickListener { callbacks.onSaveTargetsClick() }
        }
        targetRow.addView(addTargetBtn)
        targetRow.addView(removeTargetBtn)
        targetRow.addView(targetCountText)
        targetRow.addView(saveTargetsBtn)
        configDrawer.addView(targetRow)

        // Speed row
        configDrawer.addView(sectionLabel(context, "VELOCIDAD"))
        val speedRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(4f)
                bottomMargin = dp(8f)
            }
        }
        val speedChips = linkedMapOf<Float, TextView>()
        SPEED_OPTIONS.forEachIndexed { idx, speed ->
            val chip = makeChip(context, formatSpeed(speed), dp).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f).apply {
                    if (idx > 0) marginStart = dp(4f)
                }
                setOnClickListener { callbacks.onSpeedSelected(speed) }
            }
            speedChips[speed] = chip
            speedRow.addView(chip)
        }
        configDrawer.addView(speedRow)

        // Loops & Countdown row
        val loopRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(8f)
            }
        }
        val minusBtn = makeMiniBtn(context, "−", dp) { callbacks.onLoopMinus() }
        val loopValueText = TextView(context).apply {
            text = "1x"
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(38f)
            setPadding(dp(4f), 0, dp(4f), 0)
        }
        val plusBtn = makeMiniBtn(context, "+", dp) { callbacks.onLoopPlus() }
        val loopInfChip = makeChip(context, "∞", dp).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(30f)).apply {
                marginStart = dp(6f)
            }
            setOnClickListener { callbacks.onLoopInfiniteToggle() }
        }
        val countdownChip = makeChip(context, "Inicio 3s", dp).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f).apply {
                marginStart = dp(8f)
            }
            setOnClickListener { callbacks.onCountdownCycle() }
        }

        loopRow.addView(minusBtn)
        loopRow.addView(loopValueText)
        loopRow.addView(plusBtn)
        loopRow.addView(loopInfChip)
        loopRow.addView(countdownChip)
        configDrawer.addView(loopRow)

        // Fixed delay & Humanize row
        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(10f)
            }
        }
        val fixedToggleChip = makeChip(context, "Fijo OFF", dp).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f)
            setOnClickListener { callbacks.onFixedDelayToggle() }
        }
        val fixedValueChip = makeChip(context, "300ms", dp).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64f), dp(30f)).apply {
                marginStart = dp(4f)
            }
            setOnClickListener { callbacks.onFixedDelayCycle() }
        }
        val humanizeChip = makeChip(context, "Humano", dp).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(30f), 1f).apply {
                marginStart = dp(6f)
            }
            setOnClickListener { callbacks.onHumanizeToggle() }
        }
        modeRow.addView(fixedToggleChip)
        modeRow.addView(fixedValueChip)
        modeRow.addView(humanizeChip)
        configDrawer.addView(modeRow)

        // Deep-link actions
        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val editBtn = TextView(context).apply {
            text = "✎ Editar macro"
            setTextColor(ACCENT_PLAY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = pillBg(ACCENT_PLAY_BG, ACCENT_PLAY, dp(10f))
            layoutParams = LinearLayout.LayoutParams(0, dp(36f), 1f)
            setOnClickListener { callbacks.onOpenEditorClick() }
        }
        val settingsBtn = TextView(context).apply {
            text = "⚙ Ajustes"
            setTextColor(ACCENT_AMBER)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = pillBg(ACCENT_AMBER_BG, ACCENT_AMBER, dp(10f))
            layoutParams = LinearLayout.LayoutParams(0, dp(36f), 1f).apply {
                marginStart = dp(6f)
            }
            setOnClickListener { callbacks.onOpenSettingsClick() }
        }
        actionsRow.addView(editBtn)
        actionsRow.addView(settingsBtn)
        configDrawer.addView(actionsRow)

        root.addView(collapsedBubble)
        root.addView(toolbarRow)
        root.addView(configDrawer)

        return OverlayBarHandles(
            root = root,
            collapsedBubble = collapsedBubble,
            toolbarRow = toolbarRow,
            dragHandle = dragHandle,
            recButton = recButton,
            playPauseButton = playPauseButton,
            stopButton = stopButton,
            configButton = configButton,
            collapseButton = collapseButton,
            statusBadge = statusBadge,
            closeButton = closeButton,
            configDrawer = configDrawer,
            speedChips = speedChips,
            loopValueText = loopValueText,
            loopInfChip = loopInfChip,
            countdownChip = countdownChip,
            fixedToggleChip = fixedToggleChip,
            fixedValueChip = fixedValueChip,
            humanizeChip = humanizeChip,
            scaleValueText = scaleValueText,
            sizePresetChips = sizePresetChips,
            targetCountText = targetCountText,
            saveTargetsBtn = saveTargetsBtn,
            activeMacroLabel = activeMacroLabel,
        )
    }

    fun bindStatus(
        handles: OverlayBarHandles,
        status: EngineStatus,
        settings: PlaybackSettings,
        isConfigExpanded: Boolean,
        isCollapsed: Boolean,
    ) {
        val context = handles.root.context
        val scale = settings.overlayScale.coerceIn(0.70f, 1.35f)
        val dp = { v: Float ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v,
                context.resources.displayMetrics,
            ).toInt()
        }
        val sdp = { v: Float -> dp(v * scale).coerceAtLeast(1) }

        handles.root.alpha = settings.overlayOpacity.coerceIn(0.45f, 1.0f)

        // Apply real layout dimensions instead of View.scaleX/scaleY so WindowManager bounds stay sharp & clickable!
        if (isCollapsed) {
            handles.root.background = null
            handles.collapsedBubble.visibility = View.VISIBLE
            handles.toolbarRow.visibility = View.GONE
            handles.configDrawer.visibility = View.GONE

            val bubbleSize = sdp(48f)
            handles.collapsedBubble.layoutParams = LinearLayout.LayoutParams(bubbleSize, bubbleSize)
            handles.collapsedBubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * scale)
            val (bubbleLabel, bubbleColor, bubbleFill) = when (status.mode) {
                EngineMode.RECORDING -> Triple("REC", ACCENT_REC, ACCENT_REC_BG)
                EngineMode.PLAYING -> Triple("▶", ACCENT_PLAY, ACCENT_PLAY_BG)
                EngineMode.PAUSED -> Triple("⏸", ACCENT_AMBER, ACCENT_AMBER_BG)
                EngineMode.COUNTDOWN, EngineMode.SCHEDULED -> Triple("${status.countdownRemaining}s", ACCENT_AMBER, ACCENT_AMBER_BG)
                EngineMode.IDLE -> Triple("TT", ACCENT_PLAY, BG_GRAPHITE)
            }
            handles.collapsedBubble.text = bubbleLabel
            handles.collapsedBubble.setTextColor(bubbleColor)
            handles.collapsedBubble.background = circleBg(bubbleFill, bubbleColor, dp(2f))
            return
        }

        // Expanded toolbar styling & dynamic sizing
        handles.collapsedBubble.visibility = View.GONE
        handles.toolbarRow.visibility = View.VISIBLE
        handles.root.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = sdp(22f).toFloat()
            setColor(BG_GRAPHITE)
            setStroke(dp(1f), BORDER_SLATE)
        }

        handles.toolbarRow.setPadding(sdp(7f), sdp(5f), sdp(5f), sdp(5f))
        handles.dragHandle.layoutParams = LinearLayout.LayoutParams(sdp(22f), sdp(38f))
        handles.dragHandle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f * scale)

        handles.recButton.layoutParams = LinearLayout.LayoutParams(sdp(38f), sdp(38f)).apply {
            marginStart = sdp(4f)
        }
        handles.playPauseButton.layoutParams = LinearLayout.LayoutParams(sdp(38f), sdp(38f)).apply {
            marginStart = sdp(4f)
        }
        handles.stopButton.layoutParams = LinearLayout.LayoutParams(sdp(35f), sdp(35f)).apply {
            marginStart = sdp(4f)
        }
        handles.configButton.layoutParams = LinearLayout.LayoutParams(sdp(35f), sdp(35f)).apply {
            marginStart = sdp(4f)
        }
        handles.collapseButton.layoutParams = LinearLayout.LayoutParams(sdp(33f), sdp(33f)).apply {
            marginStart = sdp(4f)
        }
        handles.closeButton.layoutParams = LinearLayout.LayoutParams(sdp(30f), sdp(30f)).apply {
            marginStart = sdp(2f)
        }
        handles.statusBadge.minWidth = sdp(36f)
        handles.statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f * scale)
        handles.statusBadge.setPadding(sdp(6f), sdp(3f), sdp(6f), sdp(3f))
        handles.statusBadge.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            sdp(28f),
        ).apply {
            marginStart = sdp(4f)
        }

        handles.statusBadge.visibility = if (settings.compactOverlay && !isConfigExpanded) View.GONE else View.VISIBLE
        handles.configDrawer.visibility = if (isConfigExpanded) View.VISIBLE else View.GONE

        handles.configButton.background = circleBg(
            if (isConfigExpanded) ACCENT_AMBER_BG else SURFACE_BTN,
            if (isConfigExpanded) ACCENT_AMBER else BORDER_SLATE,
            dp(1f),
        )
        handles.configButton.setColorFilter(if (isConfigExpanded) ACCENT_AMBER else TEXT_PRIMARY)

        val guardSuffix = if (status.allowedPackage.isNotBlank()) " · 🔒" else ""
        handles.activeMacroLabel.text =
            "MACRO: ${status.activeMacroName.ifBlank { "Sin macro" }} (${status.totalSteps})$guardSuffix"

        handles.targetCountText.text = "${status.targetPinCount} pts"
        handles.saveTargetsBtn.alpha = if (status.targetPinCount > 0) 1f else 0.45f
        styleChip(handles.saveTargetsBtn, status.targetPinCount > 0, ACCENT_AMBER, ACCENT_AMBER_BG, dp)

        handles.scaleValueText.text = "${(scale * 100).toInt()}%"
        handles.sizePresetChips.forEach { (preset, chip) ->
            val selected = abs(scale - preset.scale) < 0.04f
            styleChip(chip, selected, ACCENT_PLAY, ACCENT_PLAY_BG, dp)
        }

        when (status.mode) {
            EngineMode.IDLE -> {
                handles.recButton.background = circleBg(SURFACE_BTN, ACCENT_REC, dp(1f))
                handles.recButton.setColorFilter(ACCENT_REC)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_play)
                handles.playPauseButton.background = circleBg(SURFACE_BTN, ACCENT_PLAY, dp(1f))
                handles.playPauseButton.setColorFilter(ACCENT_PLAY)
                handles.stopButton.visibility = View.GONE
                val count = if (status.targetPinCount > 0) status.targetPinCount else status.totalSteps
                handles.statusBadge.text = "$count"
                handles.statusBadge.setTextColor(TEXT_PRIMARY)
            }

            EngineMode.RECORDING -> {
                handles.recButton.background = circleBg(ACCENT_REC, TEXT_PRIMARY, dp(2f))
                handles.recButton.setColorFilter(TEXT_PRIMARY)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_play)
                handles.playPauseButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.playPauseButton.setColorFilter(TEXT_MUTED)
                handles.stopButton.visibility = View.GONE
                handles.statusBadge.text = "REC ${status.recordedStepCount}"
                handles.statusBadge.setTextColor(ACCENT_REC)
            }

            EngineMode.SCHEDULED -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_play)
                handles.playPauseButton.background = circleBg(ACCENT_AMBER_BG, ACCENT_AMBER, dp(1f))
                handles.playPauseButton.setColorFilter(ACCENT_AMBER)
                handles.stopButton.visibility = View.VISIBLE
                val mins = status.countdownRemaining / 60
                val secs = status.countdownRemaining % 60
                handles.statusBadge.text = String.format("%d:%02d", mins, secs)
                handles.statusBadge.setTextColor(ACCENT_AMBER)
            }

            EngineMode.COUNTDOWN -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_pause)
                handles.playPauseButton.background = circleBg(ACCENT_AMBER_BG, ACCENT_AMBER, dp(1f))
                handles.playPauseButton.setColorFilter(ACCENT_AMBER)
                handles.stopButton.visibility = View.VISIBLE
                handles.statusBadge.text = "${status.countdownRemaining}s"
                handles.statusBadge.setTextColor(ACCENT_AMBER)
            }

            EngineMode.PLAYING -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_pause)
                handles.playPauseButton.background = circleBg(ACCENT_AMBER_BG, ACCENT_AMBER, dp(1f))
                handles.playPauseButton.setColorFilter(ACCENT_AMBER)
                handles.stopButton.visibility = View.VISIBLE
                handles.statusBadge.text = if (settings.infiniteLoop) {
                    "∞"
                } else {
                    "${status.currentLoop}/${settings.loopCount}"
                }
                handles.statusBadge.setTextColor(ACCENT_PLAY)
            }

            EngineMode.PAUSED -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playPauseButton.setImageResource(android.R.drawable.ic_media_play)
                handles.playPauseButton.background = circleBg(ACCENT_PLAY_BG, ACCENT_PLAY, dp(1.5f))
                handles.playPauseButton.setColorFilter(ACCENT_PLAY)
                handles.stopButton.visibility = View.VISIBLE
                handles.statusBadge.text = "PAUSA"
                handles.statusBadge.setTextColor(ACCENT_AMBER)
            }
        }

        handles.speedChips.forEach { (speed, chip) ->
            val selected = abs(settings.speedMultiplier - speed) < 0.05f
            styleChip(chip, selected, ACCENT_PLAY, ACCENT_PLAY_BG, dp)
        }

        handles.loopValueText.text = if (settings.infiniteLoop) "∞" else "${settings.loopCount}x"
        styleChip(handles.loopInfChip, settings.infiniteLoop, ACCENT_REC, ACCENT_REC_BG, dp)

        handles.countdownChip.text = "Inicio ${settings.countdownSeconds}s"
        styleChip(handles.countdownChip, settings.countdownSeconds > 0, ACCENT_AMBER, ACCENT_AMBER_BG, dp)

        handles.fixedToggleChip.text = if (settings.useFixedDelay) "Fijo ON" else "Fijo OFF"
        styleChip(handles.fixedToggleChip, settings.useFixedDelay, ACCENT_AMBER, ACCENT_AMBER_BG, dp)
        handles.fixedValueChip.text = formatDurationMs(settings.fixedDelayMs)
        handles.fixedValueChip.alpha = if (settings.useFixedDelay) 1f else 0.45f
        styleChip(handles.fixedValueChip, settings.useFixedDelay, ACCENT_PLAY, ACCENT_PLAY_BG, dp)

        val isHumanized = settings.randomOffsetPx > 0 || settings.randomDelayPercent > 0
        handles.humanizeChip.text = if (isHumanized) "±${settings.randomOffsetPx}px" else "Humano OFF"
        styleChip(handles.humanizeChip, isHumanized, ACCENT_PLAY, ACCENT_PLAY_BG, dp)
    }

    fun createTargetPinView(context: Context, indexNumber: Int): TextView {
        val sizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            46f,
            context.resources.displayMetrics,
        ).toInt()
        val strokePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            2.5f,
            context.resources.displayMetrics,
        ).toInt()
        return TextView(context).apply {
            text = "$indexNumber"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            contentDescription = "Objetivo $indexNumber"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x66103329)
                setStroke(strokePx, ACCENT_PLAY)
            }
            elevation = 8f
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
    }

    fun createMarkerView(context: Context): View {
        val sizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            34f,
            context.resources.displayMetrics,
        ).toInt()
        return View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x552EE59D)
                setStroke(
                    TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        2.5f,
                        context.resources.displayMetrics,
                    ).toInt(),
                    ACCENT_PLAY,
                )
            }
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
    }

    private fun sectionLabel(context: Context, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(TEXT_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.MONOSPACE
        }
    }

    private fun makeChip(context: Context, label: String, dp: (Float) -> Int): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            background = pillBg(SURFACE_BTN, BORDER_SLATE, dp(8f))
            setPadding(dp(4f), 0, dp(4f), 0)
        }
    }

    private fun makeMiniBtn(context: Context, label: String, dp: (Float) -> Int, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            background = pillBg(SURFACE_BTN, BORDER_SLATE, dp(8f))
            layoutParams = LinearLayout.LayoutParams(dp(30f), dp(30f))
            setOnClickListener { onClick() }
        }
    }

    private fun styleChip(
        chip: TextView,
        selected: Boolean,
        accent: Int,
        container: Int,
        dp: (Float) -> Int,
    ) {
        chip.background = pillBg(
            if (selected) container else SURFACE_BTN,
            if (selected) accent else BORDER_SLATE,
            dp(8f),
        )
        chip.setTextColor(if (selected) accent else TEXT_MUTED)
    }

    private fun pillBg(fillColor: Int, strokeColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(fillColor)
            setStroke(2, strokeColor)
        }
    }

    private fun circleBg(fillColor: Int, strokeColor: Int, strokeWidthPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            setStroke(strokeWidthPx, strokeColor)
        }
    }
}
