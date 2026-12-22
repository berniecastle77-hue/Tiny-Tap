package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: String = "General",
    val allowedPackage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val coordinateSpace: String = "SCREEN",
    val screenWidth: Int = 1080,
    val screenHeight: Int = 2400,
)

@Entity(
    tableName = "macro_steps",
    foreignKeys = [
        ForeignKey(
            entity = MacroEntity::class,
            parentColumns = ["id"],
            childColumns = ["macroId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("macroId")],
)
data class MacroStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val macroId: Long,
    val orderIndex: Int,
    val type: String,
    val startX: Float,
    val startY: Float,
    val endX: Float? = null,
    val endY: Float? = null,
    val delayBeforeMs: Long,
    val durationMs: Long,
    val coordinateSpace: String = "SCREEN",
    val normStartX: Float = 0.5f,
    val normStartY: Float = 0.5f,
    val normEndX: Float? = null,
    val normEndY: Float? = null,
)

data class MacroWithSteps(
    @Embedded val macro: MacroEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "macroId",
    )
    val steps: List<MacroStepEntity>,
)
