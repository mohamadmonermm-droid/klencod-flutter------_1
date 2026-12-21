package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class WeldRepository(
    private val dao: WeldDao,
    val imageStorage: PrivateImageStorage
) {
    val allSamples: Flow<List<WeldSampleEntity>> = dao.observeAllSamples()
    val allHistory: Flow<List<InspectionHistoryEntity>> = dao.observeAllHistory()
    val allModels: Flow<List<ModelMetadataEntity>> = dao.observeAllModels()
    val activeModel: Flow<ModelMetadataEntity?> = dao.observeActiveModel()

    val dashboardStats: Flow<DashboardStats> = combine(allSamples, allHistory) { samples, history ->
        DashboardStats(
            totalSamples = samples.size,
            manufacturerCount = samples.count { it.category == WeldCategory.MANUFACTURER.code },
            externalCount = samples.count { it.category == WeldCategory.EXTERNAL.code },
            uncertainCount = samples.count { it.category == WeldCategory.UNCERTAIN.code },
            trainingReadyCount = samples.count { it.datasetSplit == DatasetSplit.TRAINING.code },
            validationCount = samples.count { it.datasetSplit == DatasetSplit.VALIDATION.code },
            totalHistoryEvents = history.size,
            storageUsedBytes = imageStorage.calculateStorageUsedBytes()
        )
    }

    fun observeSampleById(id: Long): Flow<WeldSampleEntity?> = dao.observeSampleById(id)

    fun observeHistoryForSample(sampleId: Long): Flow<List<InspectionHistoryEntity>> =
        dao.observeHistoryForSample(sampleId)

    suspend fun getSampleById(id: Long): WeldSampleEntity? = dao.getSampleById(id)

    suspend fun getSampleByCode(code: String): WeldSampleEntity? =
        dao.getSampleByCode(code.trim().uppercase())

    suspend fun getReferenceSamples(): List<WeldSampleEntity> = dao.getReferenceSamples()

    suspend fun getAllSamplesOnce(): List<WeldSampleEntity> = dao.getAllSamplesOnce()

    suspend fun getAllHistoryOnce(): List<InspectionHistoryEntity> = dao.getAllHistoryOnce()

    suspend fun getActiveModelOnce(): ModelMetadataEntity? = dao.getActiveModelOnce()

    suspend fun registerSample(sample: WeldSampleEntity): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = sample.copy(
                    cylinderCode = sample.cylinderCode.trim().uppercase(),
                    updatedAt = System.currentTimeMillis()
                )
                val id = dao.insertSample(normalized)
                dao.insertHistory(
                    InspectionHistoryEntity(
                        sampleId = id,
                        cylinderCode = normalized.cylinderCode,
                        actionType = InspectionActionType.REGISTER.code,
                        newCategory = normalized.category,
                        confidenceScore = normalized.aiConfidenceScore,
                        analysisMode = normalized.analysisMode,
                        summary = "تم تسجيل العينة بسعة ${normalized.capacityKg} كجم وتصنيف: ${WeldCategory.fromCode(normalized.category).labelAr}",
                        reason = normalized.verificationSource
                    )
                )
                id
            }
        }

    suspend fun updateSample(sample: WeldSampleEntity, summary: String = "تم تحديث بيانات العينة") =
        withContext(Dispatchers.IO) {
            val updated = sample.copy(
                cylinderCode = sample.cylinderCode.trim().uppercase(),
                updatedAt = System.currentTimeMillis()
            )
            dao.updateSample(updated)
            dao.insertHistory(
                InspectionHistoryEntity(
                    sampleId = updated.id,
                    cylinderCode = updated.cylinderCode,
                    actionType = InspectionActionType.EDIT.code,
                    newCategory = updated.category,
                    confidenceScore = updated.aiConfidenceScore,
                    analysisMode = updated.analysisMode,
                    summary = summary
                )
            )
        }

    suspend fun correctClassification(
        sample: WeldSampleEntity,
        newCategory: WeldCategory,
        newSplit: DatasetSplit,
        reviewerName: String,
        verificationSource: String,
        reason: String
    ) = withContext(Dispatchers.IO) {
        val oldCategory = WeldCategory.fromCode(sample.category)
        val updated = sample.copy(
            category = newCategory.code,
            datasetSplit = newSplit.code,
            isReferenceSample = newCategory != WeldCategory.UNCERTAIN,
            verificationSource = verificationSource.trim().ifBlank { sample.verificationSource },
            inspectorName = reviewerName.trim().ifBlank { sample.inspectorName },
            updatedAt = System.currentTimeMillis()
        )
        dao.updateSample(updated)
        dao.insertHistory(
            InspectionHistoryEntity(
                sampleId = updated.id,
                cylinderCode = updated.cylinderCode,
                actionType = InspectionActionType.CLASSIFICATION_CORRECTION.code,
                previousCategory = oldCategory.code,
                newCategory = newCategory.code,
                analysisMode = sample.analysisMode,
                summary = "تصحيح التصنيف من (${oldCategory.shortLabelAr}) إلى (${newCategory.shortLabelAr}) بواسطة $reviewerName",
                reason = reason.trim()
            )
        )
    }

    suspend fun deleteSample(sample: WeldSampleEntity) = withContext(Dispatchers.IO) {
        dao.deleteSample(sample)
        imageStorage.deleteImage(sample.externalImagePath)
        imageStorage.deleteImage(sample.internalImagePath)
    }

    suspend fun logHistory(
        sampleId: Long?,
        cylinderCode: String,
        actionType: InspectionActionType,
        summary: String,
        previousCategory: String? = null,
        newCategory: String? = null,
        confidenceScore: Double? = null,
        analysisMode: AnalysisMode = AnalysisMode.DATA_COLLECTION_ONLY,
        reason: String = ""
    ) {
        dao.insertHistory(
            InspectionHistoryEntity(
                sampleId = sampleId,
                cylinderCode = cylinderCode.trim().uppercase().ifBlank { "—" },
                actionType = actionType.code,
                previousCategory = previousCategory,
                newCategory = newCategory,
                confidenceScore = confidenceScore,
                analysisMode = analysisMode.code,
                summary = summary,
                reason = reason
            )
        )
    }

    suspend fun activateNewModel(metadata: ModelMetadataEntity): Long =
        withContext(Dispatchers.IO) {
            dao.deactivateAllModels()
            val id = dao.insertModel(metadata.copy(isActive = true))
            logHistory(
                sampleId = null,
                cylinderCode = metadata.version,
                actionType = InspectionActionType.MODEL_IMPORT,
                summary = "استيراد نموذج TFLite: ${metadata.modelName} (إصدار ${metadata.version}) - حالة التحقق: ${if (metadata.isValidated) "تم التحقق" else "غير مختبر"}",
                analysisMode = if (metadata.isValidated) AnalysisMode.TRAINED_TFLITE else AnalysisMode.VISUAL_SIMILARITY,
                reason = metadata.notes
            )
            id
        }

    suspend fun deleteModel(model: ModelMetadataEntity) = withContext(Dispatchers.IO) {
        dao.deleteModelById(model.id)
        imageStorage.deleteModel(model.fileName)
    }

    suspend fun replaceAllFromBackup(
        samples: List<WeldSampleEntity>,
        history: List<InspectionHistoryEntity>
    ) = withContext(Dispatchers.IO) {
        dao.clearAllHistory()
        dao.clearAllSamples()
        val idMap = mutableMapOf<Long, Long>()
        samples.forEach { sample ->
            val oldId = sample.id
            val newId = dao.upsertSample(sample.copy(id = 0))
            idMap[oldId] = newId
        }
        history.forEach { entry ->
            val mappedSampleId = entry.sampleId?.let { idMap[it] }
            dao.insertHistory(entry.copy(id = 0, sampleId = mappedSampleId))
        }
    }
}
