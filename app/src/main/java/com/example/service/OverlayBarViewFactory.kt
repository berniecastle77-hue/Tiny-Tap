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
import com.example.data.PlaybackSettings
import com.example.ui.util.formatDurationMs
import com.example.ui.util.formatSpeed
import kotlin.math.abs

data class OverlayBarCallbacks(
    val onRecClick: () -> Unit,
    val onPlayStopClick: () -> Unit,
    val onToggleConfigClick: () -> Unit,
    val onCloseClick: () -> Unit,
    val onSpeedSelected: (Float) -> Unit,
    val onLoopMinus: () -> Unit,
    val onLoopPlus: () -> Unit,
    val onLoopInfiniteToggle: () -> Unit,
    val onCountdownCycle: () -> Unit,
    val onFixedDelayToggle: () -> Unit,
    val onFixedDelayCycle: () -> Unit,
    val onHumanizeToggle: () -> Unit,
    val onOpenEditorClick: () -> Unit,
    val onOpenSettingsClick: () -> Unit,
)

data class OverlayBarHandles(
    val root: LinearLayout,
    val toolbarRow: LinearLayout,
    val dragHandle: View,
    val recButton: ImageButton,
    val playStopButton: ImageButton,
    val configButton: ImageButton,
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
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22f).toFloat()
                setColor(BG_GRAPHITE)
                setStroke(dp(1f), BORDER_SLATE)
            }
            elevation = dp(12f).toFloat()
        }

        // Top compact toolbar row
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
            layoutParams = LinearLayout.LayoutParams(dp(26f), dp(40f))
        }

        val recButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.presence_busy)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_REC)
            contentDescription = "Grabar o detener grabación"
            background = circleBg(SURFACE_BTN, ACCENT_REC, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f)).apply {
                marginStart = dp(4f)
            }
            setOnClickListener { callbacks.onRecClick() }
        }

        val playStopButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_media_play)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_PLAY)
            contentDescription = "Reproducir o detener"
            background = circleBg(SURFACE_BTN, ACCENT_PLAY, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f)).apply {
                marginStart = dp(6f)
            }
            setOnClickListener { callbacks.onPlayStopClick() }
        }

        val statusBadge = TextView(context).apply {
            text = "0"
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(40f)
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            background = pillBg(BG_OLED, BORDER_SLATE, dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(30f),
            ).apply {
                marginStart = dp(6f)
            }
        }

        val configButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(ACCENT_AMBER)
            contentDescription = "Configurar y editar macro"
            background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(38f)).apply {
                marginStart = dp(6f)
            }
            setOnClickListener { callbacks.onToggleConfigClick() }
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
            layoutParams = LinearLayout.LayoutParams(dp(34f), dp(34f)).apply {
                marginStart = dp(2f)
            }
            setOnClickListener { callbacks.onCloseClick() }
        }

        toolbarRow.addView(dragHandle)
        toolbarRow.addView(recButton)
        toolbarRow.addView(playStopButton)
        toolbarRow.addView(statusBadge)
        toolbarRow.addView(configButton)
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

        // Speed row
        val speedTitle = sectionLabel(context, "VELOCIDAD")
        configDrawer.addView(speedTitle)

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

        // Deep-link actions: Edit Macro & Full Settings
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

        root.addView(toolbarRow)
        root.addView(configDrawer)

        return OverlayBarHandles(
            root = root,
            toolbarRow = toolbarRow,
            dragHandle = dragHandle,
            recButton = recButton,
            playStopButton = playStopButton,
            configButton = configButton,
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
            activeMacroLabel = activeMacroLabel,
        )
    }

    fun bindStatus(
        handles: OverlayBarHandles,
        status: EngineStatus,
        settings: PlaybackSettings,
        isConfigExpanded: Boolean,
    ) {
        val context = handles.root.context
        val dp = { v: Float ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v,
                context.resources.displayMetrics,
            ).toInt()
        }

        handles.root.alpha = settings.overlayOpacity.coerceIn(0.45f, 1.0f)
        val scale = settings.overlaySize.scale
        handles.root.scaleX = scale
        handles.root.scaleY = scale
        handles.root.pivotX = 0f
        handles.root.pivotY = 0f

        handles.statusBadge.visibility = if (settings.compactOverlay && !isConfigExpanded) View.GONE else View.VISIBLE
        handles.configDrawer.visibility = if (isConfigExpanded) View.VISIBLE else View.GONE

        handles.configButton.background = circleBg(
            if (isConfigExpanded) ACCENT_AMBER_BG else SURFACE_BTN,
            if (isConfigExpanded) ACCENT_AMBER else BORDER_SLATE,
            dp(1f),
        )
        handles.configButton.setColorFilter(if (isConfigExpanded) ACCENT_AMBER else TEXT_PRIMARY)

        handles.activeMacroLabel.text = "MACRO: ${status.activeMacroName.ifBlank { "Sin macro" }} (${status.totalSteps})"

        when (status.mode) {
            EngineMode.IDLE -> {
                handles.recButton.background = circleBg(SURFACE_BTN, ACCENT_REC, dp(1f))
                handles.recButton.setColorFilter(ACCENT_REC)
                handles.playStopButton.setImageResource(android.R.drawable.ic_media_play)
                handles.playStopButton.background = circleBg(SURFACE_BTN, ACCENT_PLAY, dp(1f))
                handles.playStopButton.setColorFilter(ACCENT_PLAY)
                handles.statusBadge.text = "${status.totalSteps}"
                handles.statusBadge.setTextColor(TEXT_PRIMARY)
            }

            EngineMode.RECORDING -> {
                handles.recButton.background = circleBg(ACCENT_REC, TEXT_PRIMARY, dp(2f))
                handles.recButton.setColorFilter(TEXT_PRIMARY)
                handles.playStopButton.setImageResource(android.R.drawable.ic_media_pause)
                handles.playStopButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.playStopButton.setColorFilter(TEXT_MUTED)
                handles.statusBadge.text = "REC ${status.recordedStepCount}"
                handles.statusBadge.setTextColor(ACCENT_REC)
            }

            EngineMode.COUNTDOWN -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playStopButton.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                handles.playStopButton.background = circleBg(ACCENT_AMBER, TEXT_PRIMARY, dp(1f))
                handles.playStopButton.setColorFilter(BG_GRAPHITE)
                handles.statusBadge.text = "${status.countdownRemaining}s"
                handles.statusBadge.setTextColor(ACCENT_AMBER)
            }

            EngineMode.PLAYING -> {
                handles.recButton.background = circleBg(SURFACE_BTN, BORDER_SLATE, dp(1f))
                handles.recButton.setColorFilter(TEXT_MUTED)
                handles.playStopButton.setImageResource(android.R.drawable.ic_media_pause)
                handles.playStopButton.background = circleBg(ACCENT_REC, TEXT_PRIMARY, dp(1f))
                handles.playStopButton.setColorFilter(TEXT_PRIMARY)
                handles.statusBadge.text = if (settings.infiniteLoop) {
                    "∞"
                } else {
                    "${status.currentLoop}/${settings.loopCount}"
                }
                handles.statusBadge.setTextColor(ACCENT_PLAY)
            }
        }

        // Bind quick-config drawer controls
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
