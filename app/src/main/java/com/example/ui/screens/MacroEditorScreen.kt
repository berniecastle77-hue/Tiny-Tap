package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.GestureActionType
import com.example.data.Macro
import com.example.data.MacroCategories
import com.example.data.MacroStep
import com.example.ui.components.GestureTypeBadge
import com.example.ui.components.MacroPathEditorCanvas
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TinyTapThemeExtras
import com.example.ui.util.formatDurationMs
import com.example.ui.util.labelEs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroEditorScreen(
    macro: Macro,
    recentPackages: List<String>,
    onSave: (Macro) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val extras = TinyTapThemeExtras.colors
    var name by remember(macro.id) { mutableStateOf(macro.name) }
    var description by remember(macro.id) { mutableStateOf(macro.description) }
    var category by remember(macro.id) { mutableStateOf(macro.category.ifBlank { MacroCategories.GENERAL }) }
    var allowedPackage by remember(macro.id) { mutableStateOf(macro.allowedPackage) }
    var steps by remember(macro.id) { mutableStateOf(macro.steps.sortedBy { it.orderIndex }) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var visualMode by remember { mutableStateOf(false) }

    val totalDurationMs = steps.sumOf { (it.delayBeforeMs + it.durationMs).coerceAtLeast(0L) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar macro", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            onSave(
                                macro.copy(
                                    name = name.trim().ifEmpty { "Macro sin título" },
                                    description = description.trim(),
                                    category = category,
                                    allowedPackage = allowedPackage.trim(),
                                    steps = steps.mapIndexed { idx, s -> s.copy(orderIndex = idx) },
                                ),
                            )
                            onBack()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.playAccent,
                            contentColor = Color(0xFF042217),
                        ),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("editor_save_button"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val last = steps.lastOrNull()
                    val newStep = MacroStep(
                        orderIndex = steps.size,
                        type = GestureActionType.TAP,
                        startX = last?.startX ?: 540f,
                        startY = ((last?.startY ?: 1200f) + 80f).coerceAtMost(2200f),
                        delayBeforeMs = 300L,
                        durationMs = 65L,
                        coordinateSpace = macro.coordinateSpace,
                        normStartX = last?.normStartX ?: 0.5f,
                        normStartY = ((last?.normStartY ?: 0.5f) + 0.08f).coerceIn(0.06f, 0.94f),
                    )
                    steps = steps + newStep
                    if (!visualMode) editingStepIndex = steps.lastIndex
                },
                containerColor = extras.recAccent,
                contentColor = Color.White,
                modifier = Modifier.testTag("editor_add_step_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Añadir paso")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Mode switch: List vs Visual Draggable Node Editor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !visualMode,
                        onClick = { visualMode = false },
                        leadingIcon = { Icon(Icons.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Lista (${steps.size})") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = visualMode,
                        onClick = { visualMode = true },
                        leadingIcon = { Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Editor visual") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_visual_mode_chip"),
                    )
                }

                if (visualMode) {
                    MacroPathEditorCanvas(
                        steps = steps,
                        screenWidth = macro.screenWidth.coerceAtLeast(1),
                        screenHeight = macro.screenHeight.coerceAtLeast(1),
                        onStepMoved = { idx, updated ->
                            steps = steps.toMutableList().apply { set(idx, updated) }
                        },
                        onEditSelectedStep = { idx -> editingStepIndex = idx },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extras.hairline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it.take(50) },
                                        label = { Text("Nombre del macro") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = description,
                                        onValueChange = { description = it.take(120) },
                                        label = { Text("Descripción") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    // Category picker
                                    Text(
                                        text = "Categoría / carpeta",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        MacroCategories.ALL.forEach { cat ->
                                            FilterChip(
                                                selected = category == cat,
                                                onClick = { category = cat },
                                                label = { Text(cat) },
                                            )
                                        }
                                    }

                                    // Foreground App Safety Guard
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = extras.playAccent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Solo ejecutar en esta app (seguridad)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedTextField(
                                        value = allowedPackage,
                                        onValueChange = { allowedPackage = it.trim().take(120) },
                                        label = { Text("Paquete de app (vacío = cualquiera)") },
                                        placeholder = { Text("Ej. com.ejemplo.juego") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (recentPackages.isNotEmpty() || allowedPackage.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            FilterChip(
                                                selected = allowedPackage.isBlank(),
                                                onClick = { allowedPackage = "" },
                                                label = { Text("Cualquiera") },
                                            )
                                            recentPackages.take(4).forEach { pkg ->
                                                val shortName = pkg.substringAfterLast('.').ifBlank { pkg }
                                                FilterChip(
                                                    selected = allowedPackage == pkg,
                                                    onClick = { allowedPackage = pkg },
                                                    label = { Text(shortName) },
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${steps.size} acciones",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Text(
                                            text = "Duración: ${formatDurationMs(totalDurationMs)}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extras.playAccent,
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(steps, key = { index, step -> "${index}_${step.id}_${step.delayBeforeMs}" }) { index, step ->
                            EditableStepCard(
                                index = index,
                                totalCount = steps.size,
                                step = step,
                                onEdit = { editingStepIndex = index },
                                onMoveUp = {
                                    if (index > 0) {
                                        val mutable = steps.toMutableList()
                                        val tmp = mutable[index - 1]
                                        mutable[index - 1] = mutable[index]
                                        mutable[index] = tmp
                                        steps = mutable
                                    }
                                },
                                onMoveDown = {
                                    if (index < steps.lastIndex) {
                                        val mutable = steps.toMutableList()
                                        val tmp = mutable[index + 1]
                                        mutable[index + 1] = mutable[index]
                                        mutable[index] = tmp
                                        steps = mutable
                                    }
                                },
                                onDuplicate = {
                                    val mutable = steps.toMutableList()
                                    mutable.add(index + 1, step.copy(id = 0L))
                                    steps = mutable
                                },
                                onDelete = {
                                    steps = steps.toMutableList().apply { removeAt(index) }
                                },
                            )
                        }

                        if (steps.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Sin pasos. Pulsa + para añadir tu primer toque o deslizamiento.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingStepIndex?.let { idx ->
        val current = steps.getOrNull(idx)
        if (current != null) {
            StepEditDialog(
                stepNumber = idx + 1,
                step = current,
                screenWidth = macro.screenWidth.coerceAtLeast(1),
                screenHeight = macro.screenHeight.coerceAtLeast(1),
                onSave = { updated ->
                    steps = steps.toMutableList().apply { set(idx, updated) }
                    editingStepIndex = null
                },
                onDismiss = { editingStepIndex = null },
            )
        }
    }
}

@Composable
private fun EditableStepCard(
    index: Int,
    totalCount: Int,
    step: MacroStep,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val extras = TinyTapThemeExtras.colors
    val accent = when (step.type) {
        GestureActionType.TAP -> extras.playAccent
        GestureActionType.LONG_PRESS -> extras.timingAccent
        GestureActionType.SWIPE -> extras.recAccent
    }

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "#${index + 1}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    GestureTypeBadge(type = step.type)
                    Text(
                        text = "Espera ${formatDurationMs(step.delayBeforeMs)}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.timingAccent,
                    )
                }
                val coordText = if (step.type == GestureActionType.SWIPE && step.endX != null && step.endY != null) {
                    "(${step.startX.toInt()}, ${step.startY.toInt()}) → (${step.endX.toInt()}, ${step.endY.toInt()}) · ${step.durationMs}ms"
                } else {
                    "X: ${step.startX.toInt()}  Y: ${step.startY.toInt()} · ${step.durationMs}ms"
                }
                Text(
                    text = coordText,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row {
                    IconButton(onClick = onMoveUp, enabled = index > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Subir paso", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Bajar paso", modifier = Modifier.size(18.dp))
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar paso", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicar paso", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Eliminar paso", tint = extras.recAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StepEditDialog(
    stepNumber: Int,
    step: MacroStep,
    screenWidth: Int,
    screenHeight: Int,
    onSave: (MacroStep) -> Unit,
    onDismiss: () -> Unit,
) {
    var type by remember { mutableStateOf(step.type) }
    var startX by remember { mutableStateOf(step.startX.toInt().toString()) }
    var startY by remember { mutableStateOf(step.startY.toInt().toString()) }
    var endX by remember { mutableStateOf((step.endX ?: step.startX).toInt().toString()) }
    var endY by remember { mutableStateOf((step.endY ?: (step.startY + 250f)).toInt().toString()) }
    var delayMs by remember { mutableStateOf(step.delayBeforeMs.toString()) }
    var durationMs by remember { mutableStateOf(step.durationMs.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar paso #$stepNumber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GestureActionType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.labelEs()) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startX,
                        onValueChange = { startX = it.filter(Char::isDigit).take(5) },
                        label = { Text("X") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = startY,
                        onValueChange = { startY = it.filter(Char::isDigit).take(5) },
                        label = { Text("Y") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (type == GestureActionType.SWIPE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = endX,
                            onValueChange = { endX = it.filter(Char::isDigit).take(5) },
                            label = { Text("Fin X") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = endY,
                            onValueChange = { endY = it.filter(Char::isDigit).take(5) },
                            label = { Text("Fin Y") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = delayMs,
                        onValueChange = { delayMs = it.filter(Char::isDigit).take(6) },
                        label = { Text("Espera (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = durationMs,
                        onValueChange = { durationMs = it.filter(Char::isDigit).take(5) },
                        label = { Text("Duración (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sx = (startX.toFloatOrNull() ?: step.startX).coerceIn(0f, 10_000f)
                    val sy = (startY.toFloatOrNull() ?: step.startY).coerceIn(0f, 10_000f)
                    val ex = if (type == GestureActionType.SWIPE) {
                        (endX.toFloatOrNull() ?: sx).coerceIn(0f, 10_000f)
                    } else null
                    val ey = if (type == GestureActionType.SWIPE) {
                        (endY.toFloatOrNull() ?: sy).coerceIn(0f, 10_000f)
                    } else null
                    onSave(
                        step.copy(
                            type = type,
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            delayBeforeMs = (delayMs.toLongOrNull() ?: step.delayBeforeMs).coerceIn(0L, 600_000L),
                            durationMs = (durationMs.toLongOrNull() ?: step.durationMs).coerceIn(15L, 30_000L),
                            normStartX = (sx / screenWidth).coerceIn(0f, 1f),
                            normStartY = (sy / screenHeight).coerceIn(0f, 1f),
                            normEndX = ex?.let { (it / screenWidth).coerceIn(0f, 1f) },
                            normEndY = ey?.let { (it / screenHeight).coerceIn(0f, 1f) },
                        ),
                    )
                },
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
