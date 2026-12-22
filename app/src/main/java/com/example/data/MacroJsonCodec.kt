package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class ExportedMacroPayload(
    val formatVersion: Int = 2,
    val app: String = "TinyTap",
    val name: String,
    val description: String = "",
    val category: String = MacroCategories.GENERAL,
    val allowedPackage: String = "",
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val coordinateSpace: String = MacroCoordinateSpace.SCREEN.name,
    val screenWidth: Int = 1080,
    val screenHeight: Int = 2400,
    val steps: List<ExportedStepPayload> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ExportedStepPayload(
    val type: String,
    val startX: Float,
    val startY: Float,
    val endX: Float? = null,
    val endY: Float? = null,
    val delayBeforeMs: Long,
    val durationMs: Long,
    val coordinateSpace: String = MacroCoordinateSpace.SCREEN.name,
    val normStartX: Float = 0.5f,
    val normStartY: Float = 0.5f,
    val normEndX: Float? = null,
    val normEndY: Float? = null,
)

object MacroJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(ExportedMacroPayload::class.java).indent("  ")

    fun encode(macro: Macro): String {
        val payload = ExportedMacroPayload(
            name = macro.name,
            description = macro.description,
            category = macro.category.ifBlank { MacroCategories.GENERAL },
            allowedPackage = macro.allowedPackage.trim(),
            loopCount = macro.loopCount.coerceIn(1, 9999),
            infiniteLoop = macro.infiniteLoop,
            speedMultiplier = macro.speedMultiplier.coerceIn(0.25f, 20f),
            coordinateSpace = macro.coordinateSpace.name,
            screenWidth = macro.screenWidth.coerceAtLeast(1),
            screenHeight = macro.screenHeight.coerceAtLeast(1),
            steps = macro.steps.sortedBy { it.orderIndex }.map { step ->
                ExportedStepPayload(
                    type = step.type.name,
                    startX = step.startX,
                    startY = step.startY,
                    endX = step.endX,
                    endY = step.endY,
                    delayBeforeMs = step.delayBeforeMs.coerceIn(0L, 600_000L),
                    durationMs = step.durationMs.coerceIn(10L, 30_000L),
                    coordinateSpace = step.coordinateSpace.name,
                    normStartX = step.normStartX.coerceIn(0f, 1f),
                    normStartY = step.normStartY.coerceIn(0f, 1f),
                    normEndX = step.normEndX?.coerceIn(0f, 1f),
                    normEndY = step.normEndY?.coerceIn(0f, 1f),
                )
            },
        )
        return adapter.toJson(payload)
    }

    fun decode(json: String): Result<Macro> = runCatching {
        val payload = adapter.fromJson(json)
            ?: throw IllegalArgumentException("El archivo JSON no tiene un formato válido.")
        val safeName = payload.name.trim().ifEmpty { "Macro importado" }.take(60)
        val safeCategory = payload.category.trim().ifEmpty { MacroCategories.GENERAL }.take(24)
        val space = runCatching { MacroCoordinateSpace.valueOf(payload.coordinateSpace) }
            .getOrDefault(MacroCoordinateSpace.SCREEN)
        val steps = payload.steps.take(500).mapIndexed { index, raw ->
            val type = runCatching { GestureActionType.valueOf(raw.type) }
                .getOrDefault(GestureActionType.TAP)
            val stepSpace = runCatching { MacroCoordinateSpace.valueOf(raw.coordinateSpace) }
                .getOrDefault(space)
            MacroStep(
                orderIndex = index,
                type = type,
                startX = raw.startX.coerceIn(0f, 10_000f),
                startY = raw.startY.coerceIn(0f, 10_000f),
                endX = raw.endX?.coerceIn(0f, 10_000f),
                endY = raw.endY?.coerceIn(0f, 10_000f),
                delayBeforeMs = raw.delayBeforeMs.coerceIn(0L, 600_000L),
                durationMs = raw.durationMs.coerceIn(10L, 30_000L),
                coordinateSpace = stepSpace,
                normStartX = raw.normStartX.coerceIn(0f, 1f),
                normStartY = raw.normStartY.coerceIn(0f, 1f),
                normEndX = raw.normEndX?.coerceIn(0f, 1f),
                normEndY = raw.normEndY?.coerceIn(0f, 1f),
            )
        }
        Macro(
            name = safeName,
            description = payload.description.trim().take(200),
            category = safeCategory,
            allowedPackage = payload.allowedPackage.trim().take(120),
            loopCount = payload.loopCount.coerceIn(1, 9999),
            infiniteLoop = payload.infiniteLoop,
            speedMultiplier = payload.speedMultiplier.coerceIn(0.25f, 20f),
            coordinateSpace = space,
            screenWidth = payload.screenWidth.coerceIn(1, 10_000),
            screenHeight = payload.screenHeight.coerceIn(1, 10_000),
            steps = steps,
        )
    }
}
