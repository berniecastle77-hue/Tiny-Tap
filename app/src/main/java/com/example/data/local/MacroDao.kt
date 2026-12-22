package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MacroDao {

    @Transaction
    @Query("SELECT * FROM macros ORDER BY updatedAt DESC")
    fun observeAllMacros(): Flow<List<MacroWithSteps>>

    @Transaction
    @Query("SELECT * FROM macros WHERE id = :id LIMIT 1")
    fun observeMacroById(id: Long): Flow<MacroWithSteps?>

    @Transaction
    @Query("SELECT * FROM macros WHERE id = :id LIMIT 1")
    suspend fun getMacroById(id: Long): MacroWithSteps?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacro(macro: MacroEntity): Long

    @Update
    suspend fun updateMacro(macro: MacroEntity)

    @Query("DELETE FROM macros WHERE id = :id")
    suspend fun deleteMacroById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<MacroStepEntity>)

    @Query("DELETE FROM macro_steps WHERE macroId = :macroId")
    suspend fun deleteStepsForMacro(macroId: Long)

    @Transaction
    suspend fun saveMacroWithSteps(
        macro: MacroEntity,
        steps: List<MacroStepEntity>,
    ): Long {
        val id = if (macro.id == 0L) {
            insertMacro(macro)
        } else {
            updateMacro(macro)
            deleteStepsForMacro(macro.id)
            macro.id
        }
        if (steps.isNotEmpty()) {
            val normalized = steps.mapIndexed { index, step ->
                step.copy(id = 0L, macroId = id, orderIndex = index)
            }
            insertSteps(normalized)
        }
        return id
    }
}
