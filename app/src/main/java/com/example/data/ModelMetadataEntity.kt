package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "model_metadata")
data class ModelMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelName: String,
    val version: String,
    val fileName: String,
    val sha256Hash: String,
    val inputWidth: Int = 224,
    val inputHeight: Int = 224,
    val numClasses: Int = 3,
    val labelsCsv: String = "MANUFACTURER,EXTERNAL,UNCERTAIN",
    val trainingSampleCount: Int = 0,
    val validationSampleCount: Int = 0,
    val validationAccuracy: Double = 0.0,
    val isValidated: Boolean = false,
    val isActive: Boolean = true,
    val notes: String = "",
    val importedAt: Long = System.currentTimeMillis()
)
