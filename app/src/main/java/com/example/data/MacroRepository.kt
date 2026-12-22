package com.example.data

import com.example.data.local.MacroDao
import com.example.data.local.MacroEntity
import com.example.data.local.MacroStepEntity
import com.example.data.local.MacroWithSteps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MacroRepository(private val macroDao: MacroDao) {

    val allMacros: Flow<List<Macro>> = macroDao.observeAllMacros().map { list ->
        list.map { it.toDomain() }
    }

    fun observeMacro(id: Long): Flow<Macro?> = macroDao.observeMacroById(id).map { it?.toDomain() }

    suspend fun getMacro(id: Long): Macro? = macroDao.getMacroById(id)?.toDomain()

    suspend fun saveMacro(macro: Macro): Long {
        val now = System.currentTimeMillis()
        val entity = MacroEntity(
            id = macro.id,
            name = macro.name.trim().ifEmpty { "Macro sin título" },
            description = macro.description.trim(),
            category = macro.category.trim().ifEmpty { MacroCategories.GENERAL },
            allowedPackage = macro.allowedPackage.trim(),
            createdAt = if (macro.id == 0L) now else macro.createdAt,
            updatedAt = now,
            loopCount = macro.loopCount.coerceIn(1, 9999),
            infiniteLoop = macro.infiniteLoop,
            speedMultiplier = macro.speedMultiplier.coerceIn(0.25f, 20f),
            coordinateSpace = macro.coordinateSpace.name,
            screenWidth = macro.screenWidth.coerceAtLeast(1),
            screenHeight = macro.screenHeight.coerceAtLeast(1),
        )
        val stepEntities = macro.steps.mapIndexed { index, step ->
            MacroStepEntity(
                macroId = macro.id,
                orderIndex = index,
                type = step.type.name,
                startX = step.startX,
                startY = step.startY,
                endX = step.endX,
                endY = step.endY,
                delayBeforeMs = step.delayBeforeMs.coerceAtLeast(0L),
                durationMs = step.durationMs.coerceAtLeast(10L),
                coordinateSpace = step.coordinateSpace.name,
                normStartX = step.normStartX.coerceIn(0f, 1f),
                normStartY = step.normStartY.coerceIn(0f, 1f),
                normEndX = step.normEndX?.coerceIn(0f, 1f),
                normEndY = step.normEndY?.coerceIn(0f, 1f),
            )
        }
        return macroDao.saveMacroWithSteps(entity, stepEntities)
    }

    suspend fun duplicateMacro(macro: Macro): Long {
        return saveMacro(
            macro.copy(
                id = 0L,
                name = "${macro.name} (copia)",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteMacro(id: Long) {
        macroDao.deleteMacroById(id)
    }

    fun exportMacroToJson(macro: Macro): String = MacroJsonCodec.encode(macro)

    suspend fun importMacroFromJson(json: String): Result<Long> {
        return MacroJsonCodec.decode(json).mapCatching { decoded ->
            saveMacro(decoded)
        }
    }

    private fun MacroWithSteps.toDomain(): Macro {
        val space = runCatching { MacroCoordinateSpace.valueOf(macro.coordinateSpace) }
            .getOrDefault(MacroCoordinateSpace.SCREEN)
        return Macro(
            id = macro.id,
            name = macro.name,
            description = macro.description,
            category = macro.category.ifBlank { MacroCategories.GENERAL },
            allowedPackage = macro.allowedPackage,
            createdAt = macro.createdAt,
            updatedAt = macro.updatedAt,
            loopCount = macro.loopCount,
            infiniteLoop = macro.infiniteLoop,
            speedMultiplier = macro.speedMultiplier,
            coordinateSpace = space,
            screenWidth = macro.screenWidth,
            screenHeight = macro.screenHeight,
            steps = steps.sortedBy { it.orderIndex }.map { entity ->
                val type = runCatching { GestureActionType.valueOf(entity.type) }
                    .getOrDefault(GestureActionType.TAP)
                val stepSpace = runCatching { MacroCoordinateSpace.valueOf(entity.coordinateSpace) }
                    .getOrDefault(space)
                MacroStep(
                    id = entity.id,
                    orderIndex = entity.orderIndex,
                    type = type,
                    startX = entity.startX,
                    startY = entity.startY,
                    endX = entity.endX,
                    endY = entity.endY,
                    delayBeforeMs = entity.delayBeforeMs,
                    durationMs = entity.durationMs,
                    coordinateSpace = stepSpace,
                    normStartX = entity.normStartX,
                    normStartY = entity.normStartY,
                    normEndX = entity.normEndX,
                    normEndY = entity.normEndY,
                )
            },
        )
    }
}
