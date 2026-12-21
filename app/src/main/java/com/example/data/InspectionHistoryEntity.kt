package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "inspection_history",
    foreignKeys = [
        ForeignKey(
            entity = WeldSampleEntity::class,
            parentColumns = ["id"],
            childColumns = ["sampleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["sampleId"]),
        Index(value = ["timestamp"])
    ]
)
data class InspectionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sampleId: Long? = null,
    val cylinderCode: String,
    val actionType: String,
    val previousCategory: String? = null,
    val newCategory: String? = null,
    val confidenceScore: Double? = null,
    val analysisMode: String = AnalysisMode.DATA_COLLECTION_ONLY.code,
    val summary: String,
    val reason: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
