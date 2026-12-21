package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "weld_samples",
    indices = [
        Index(value = ["cylinderCode"], unique = true),
        Index(value = ["category"]),
        Index(value = ["updatedAt"])
    ]
)
data class WeldSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cylinderCode: String,
    val capacityKg: Double,
    val externalImagePath: String,
    val internalImagePath: String,
    val category: String = WeldCategory.UNCERTAIN.code,
    val verificationSource: String = "",
    val inspectorName: String = "",
    val inspectionNotes: String = "",
    val datasetSplit: String = DatasetSplit.PENDING_REVIEW.code,
    val isReferenceSample: Boolean = true,
    val analysisMode: String = AnalysisMode.DATA_COLLECTION_ONLY.code,
    val aiConfidenceScore: Double? = null,
    val visualSimilarityScore: Double? = null,
    val irregularityScore: Double? = null,
    val featureVectorExternal: String = "",
    val featureVectorInternal: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
