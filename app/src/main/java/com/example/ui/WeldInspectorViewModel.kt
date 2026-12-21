package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.WeldAnalysisCoordinator
import com.example.ai.WeldAnalysisResult
import com.example.ai.WeldModelManager
import com.example.ai.WeldVisualAnalyzer
import com.example.data.AnalysisMode
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.DashboardStats
import com.example.data.DatasetSplit
import com.example.data.InspectionActionType
import com.example.data.InspectionHistoryEntity
import com.example.data.ModelMetadataEntity
import com.example.data.PrivateImageStorage
import com.example.data.ThemeMode
import com.example.data.WeldCategory
import com.example.data.WeldRepository
import com.example.data.WeldSampleEntity
import com.example.util.BackupAndDatasetManager
import com.example.util.PdfReportGenerator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class PendingInspectionState(
    val externalUri: Uri? = null,
    val internalUri: Uri? = null,
    val externalSavedName: String? = null,
    val internalSavedName: String? = null,
    val isAnalyzing: Boolean = false,
    val result: WeldAnalysisResult? = null,
    val showHeatmapOverlay: Boolean = true,
    val errorMessage: String? = null
)

sealed interface UiFeedback {
    data class Success(val message: String) : UiFeedback
    data class Error(val message: String) : UiFeedback
}

class WeldInspectorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    val imageStorage = PrivateImageStorage(application)
    val repository = WeldRepository(database.weldDao(), imageStorage)
    private val preferences = AppPreferences(application)
    private val modelManager = WeldModelManager(application, imageStorage)
    private val analysisCoordinator = WeldAnalysisCoordinator(modelManager)
    val pdfGenerator = PdfReportGenerator(application, imageStorage)
    private val backupManager = BackupAndDatasetManager(application, imageStorage)

    val allSamples: StateFlow<List<WeldSampleEntity>> = repository.allSamples
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHistory: StateFlow<List<InspectionHistoryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allModels: StateFlow<List<ModelMetadataEntity>> = repository.allModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeModel: StateFlow<ModelMetadataEntity?> = repository.activeModel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dashboardStats: StateFlow<DashboardStats> = repository.dashboardStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val themeMode: StateFlow<ThemeMode> = preferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.LIGHT)

    val defaultInspectorName: StateFlow<String> = preferences.defaultInspectorNameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val defaultVerificationSource: StateFlow<String> = preferences.defaultVerificationSourceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "فحص ميداني معتمد")

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<WeldCategory?>(null)
    val selectedCategoryFilter: StateFlow<WeldCategory?> = _selectedCategoryFilter.asStateFlow()

    val filteredSamples: StateFlow<List<WeldSampleEntity>> = combine(
        allSamples,
        searchQuery,
        selectedCategoryFilter
    ) { samples, query, category ->
        val q = query.trim().lowercase()
        samples.filter { s ->
            val matchesCat = category == null || s.category == category.code
            val matchesQuery = q.isEmpty() ||
                s.cylinderCode.lowercase().contains(q) ||
                s.verificationSource.lowercase().contains(q) ||
                s.inspectionNotes.lowercase().contains(q) ||
                s.inspectorName.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _inspectionState = MutableStateFlow(PendingInspectionState())
    val inspectionState: StateFlow<PendingInspectionState> = _inspectionState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    // Pre-filled image filenames when user transitions from Smart Inspection -> Register Sample
    private val _prefillExternalPath = MutableStateFlow<String?>(null)
    val prefillExternalPath: StateFlow<String?> = _prefillExternalPath.asStateFlow()
    private val _prefillInternalPath = MutableStateFlow<String?>(null)
    val prefillInternalPath: StateFlow<String?> = _prefillInternalPath.asStateFlow()
    private val _prefillCategory = MutableStateFlow<WeldCategory>(WeldCategory.UNCERTAIN)
    val prefillCategory: StateFlow<WeldCategory> = _prefillCategory.asStateFlow()

    fun consumePrefillImages() {
        _prefillExternalPath.value = null
        _prefillInternalPath.value = null
        _prefillCategory.value = WeldCategory.UNCERTAIN
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(category: WeldCategory?) {
        _selectedCategoryFilter.value = category
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun saveInspectorDefaults(name: String, source: String) {
        viewModelScope.launch {
            preferences.setDefaultInspectorName(name)
            preferences.setDefaultVerificationSource(source)
            _feedback.tryEmit(UiFeedback.Success("تم حفظ إعدادات المفتش الافتراضية."))
        }
    }

    fun setInspectionExternalUri(uri: Uri) {
        _inspectionState.value = _inspectionState.value.copy(
            externalUri = uri,
            externalSavedName = null,
            result = null,
            errorMessage = null
        )
    }

    fun setInspectionInternalUri(uri: Uri) {
        _inspectionState.value = _inspectionState.value.copy(
            internalUri = uri,
            internalSavedName = null,
            result = null,
            errorMessage = null
        )
    }

    fun toggleInspectionOverlay() {
        _inspectionState.value = _inspectionState.value.copy(
            showHeatmapOverlay = !_inspectionState.value.showHeatmapOverlay
        )
    }

    fun clearInspection() {
        _inspectionState.value = PendingInspectionState()
    }

    fun runSmartInspection() {
        val current = _inspectionState.value
        val extUri = current.externalUri
        val intUri = current.internalUri
        if (extUri == null || intUri == null) {
            _inspectionState.value = current.copy(
                errorMessage = "يرجى التقاط أو اختيار صورتي اللحام الخارجي والداخلي أولاً."
            )
            return
        }
        viewModelScope.launch {
            _inspectionState.value = current.copy(isAnalyzing = true, errorMessage = null)
            val extBmp = imageStorage.loadBitmapFromUri(extUri, maxDimension = 900)
            val intBmp = imageStorage.loadBitmapFromUri(intUri, maxDimension = 900)
            if (extBmp == null || intBmp == null) {
                extBmp?.recycle()
                intBmp?.recycle()
                _inspectionState.value = _inspectionState.value.copy(
                    isAnalyzing = false,
                    errorMessage = "تعذر قراءة إحدى الصور. يرجى المحاولة بصورة أخرى."
                )
                return@launch
            }
            val refs = repository.getReferenceSamples()
            val model = repository.getActiveModelOnce()
            val result = analysisCoordinator.analyzePair(extBmp, intBmp, refs, model)
            extBmp.recycle()
            intBmp.recycle()

            _inspectionState.value = _inspectionState.value.copy(
                isAnalyzing = false,
                result = result,
                errorMessage = null
            )

            repository.logHistory(
                sampleId = null,
                cylinderCode = "INSPECT",
                actionType = InspectionActionType.AI_ANALYSIS,
                newCategory = result.suggestedCategory.code,
                confidenceScore = result.confidenceScore,
                analysisMode = result.analysisMode,
                summary = result.headlineAr
            )
        }
    }

    fun prepareRegisterFromInspection(onReady: () -> Unit) {
        val current = _inspectionState.value
        val extUri = current.externalUri ?: return
        val intUri = current.internalUri ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val extSaved = imageStorage.saveImageFromUri(extUri, "ext").getOrNull()
            val intSaved = imageStorage.saveImageFromUri(intUri, "int").getOrNull()
            _isBusy.value = false
            if (extSaved != null && intSaved != null) {
                _prefillExternalPath.value = extSaved
                _prefillInternalPath.value = intSaved
                _prefillCategory.value = current.result?.suggestedCategory ?: WeldCategory.UNCERTAIN
                onReady()
            } else {
                _feedback.tryEmit(UiFeedback.Error("تعذر حفظ صور الفحص مؤقتاً."))
            }
        }
    }

    fun saveNewOrEditedSample(
        existingSampleId: Long?,
        cylinderCode: String,
        capacityKg: Double,
        externalImagePathOrUri: String?,
        externalNewUri: Uri?,
        internalImagePathOrUri: String?,
        internalNewUri: Uri?,
        category: WeldCategory,
        datasetSplit: DatasetSplit,
        verificationSource: String,
        inspectorName: String,
        inspectionNotes: String,
        onSuccess: (Long) -> Unit
    ) {
        val cleanCode = cylinderCode.trim().uppercase()
        if (cleanCode.isBlank()) {
            _feedback.tryEmit(UiFeedback.Error("يرجى إدخال الرمز التعريفي الفريد للأسطوانة."))
            return
        }
        if (capacityKg < 12.5) {
            _feedback.tryEmit(UiFeedback.Error("يجب أن تكون سعة الأسطوانة 12.5 كجم أو أكثر."))
            return
        }
        val hasExt = !externalImagePathOrUri.isNullOrBlank() || externalNewUri != null
        val hasInt = !internalImagePathOrUri.isNullOrBlank() || internalNewUri != null
        if (!hasExt || !hasInt) {
            _feedback.tryEmit(UiFeedback.Error("يرجى إرفاق صورتي اللحام الخارجي والداخلي معاً."))
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val duplicate = repository.getSampleByCode(cleanCode)
            if (duplicate != null && duplicate.id != existingSampleId) {
                _isBusy.value = false
                _feedback.tryEmit(UiFeedback.Error("هذا الرمز التعريفي مسجّل مسبقاً. استخدم رمزاً فريداً."))
                return@launch
            }

            val extFileName = when {
                externalNewUri != null -> {
                    imageStorage.saveImageFromUri(externalNewUri, "ext").getOrElse {
                        _isBusy.value = false
                        _feedback.tryEmit(UiFeedback.Error("تعذر حفظ صورة اللحام الخارجي."))
                        return@launch
                    }
                }
                !externalImagePathOrUri.isNullOrBlank() -> externalImagePathOrUri
                else -> {
                    _isBusy.value = false
                    return@launch
                }
            }

            val intFileName = when {
                internalNewUri != null -> {
                    imageStorage.saveImageFromUri(internalNewUri, "int").getOrElse {
                        _isBusy.value = false
                        _feedback.tryEmit(UiFeedback.Error("تعذر حفظ صورة اللحام الداخلي."))
                        return@launch
                    }
                }
                !internalImagePathOrUri.isNullOrBlank() -> internalImagePathOrUri
                else -> {
                    _isBusy.value = false
                    return@launch
                }
            }

            // Extract deterministic feature vectors for offline similarity matching
            val extBmp = imageStorage.loadBitmap(extFileName, maxDimension = 640)
            val intBmp = imageStorage.loadBitmap(intFileName, maxDimension = 640)
            val extAnalysis = extBmp?.let { WeldVisualAnalyzer.analyzeImage(it, generateOverlay = false) }
            val intAnalysis = intBmp?.let { WeldVisualAnalyzer.analyzeImage(it, generateOverlay = false) }
            extBmp?.recycle()
            intBmp?.recycle()

            val extVec = extAnalysis?.let { WeldVisualAnalyzer.serializeVector(it.featureVector) }.orEmpty()
            val intVec = intAnalysis?.let { WeldVisualAnalyzer.serializeVector(it.featureVector) }.orEmpty()
            val irregularity = if (extAnalysis != null && intAnalysis != null) {
                (extAnalysis.anomalies.overallIrregularityPercent + intAnalysis.anomalies.overallIrregularityPercent) / 2.0
            } else null

            if (existingSampleId != null && existingSampleId > 0L) {
                val existing = repository.getSampleById(existingSampleId)
                if (existing != null) {
                    val updated = existing.copy(
                        cylinderCode = cleanCode,
                        capacityKg = capacityKg,
                        externalImagePath = extFileName,
                        internalImagePath = intFileName,
                        category = category.code,
                        datasetSplit = datasetSplit.code,
                        isReferenceSample = category != WeldCategory.UNCERTAIN,
                        verificationSource = verificationSource.trim(),
                        inspectorName = inspectorName.trim(),
                        inspectionNotes = inspectionNotes.trim(),
                        irregularityScore = irregularity ?: existing.irregularityScore,
                        featureVectorExternal = extVec.ifBlank { existing.featureVectorExternal },
                        featureVectorInternal = intVec.ifBlank { existing.featureVectorInternal }
                    )
                    repository.updateSample(updated)
                    if (externalNewUri != null && existing.externalImagePath != extFileName) {
                        imageStorage.deleteImage(existing.externalImagePath)
                    }
                    if (internalNewUri != null && existing.internalImagePath != intFileName) {
                        imageStorage.deleteImage(existing.internalImagePath)
                    }
                    _isBusy.value = false
                    _feedback.tryEmit(UiFeedback.Success("تم تحديث سجل العينة بنجاح."))
                    onSuccess(existingSampleId)
                    return@launch
                }
            }

            val sample = WeldSampleEntity(
                cylinderCode = cleanCode,
                capacityKg = capacityKg,
                externalImagePath = extFileName,
                internalImagePath = intFileName,
                category = category.code,
                datasetSplit = datasetSplit.code,
                isReferenceSample = category != WeldCategory.UNCERTAIN,
                verificationSource = verificationSource.trim(),
                inspectorName = inspectorName.trim(),
                inspectionNotes = inspectionNotes.trim(),
                analysisMode = AnalysisMode.DATA_COLLECTION_ONLY.code,
                irregularityScore = irregularity,
                featureVectorExternal = extVec,
                featureVectorInternal = intVec
            )
            val result = repository.registerSample(sample)
            _isBusy.value = false
            result.onSuccess { id ->
                _feedback.tryEmit(UiFeedback.Success("تم حفظ العينة المرجعية بنجاح."))
                onSuccess(id)
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error(err.message ?: "تعذر حفظ العينة."))
            }
        }
    }

    fun deleteSample(sample: WeldSampleEntity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteSample(sample)
            _isBusy.value = false
            _feedback.tryEmit(UiFeedback.Success("تم حذف العينة وصورها من الجهاز."))
            onDeleted()
        }
    }

    fun correctSampleClassification(
        sample: WeldSampleEntity,
        newCategory: WeldCategory,
        newSplit: DatasetSplit,
        reviewerName: String,
        verificationSource: String,
        reason: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.correctClassification(
                sample = sample,
                newCategory = newCategory,
                newSplit = newSplit,
                reviewerName = reviewerName,
                verificationSource = verificationSource,
                reason = reason
            )
            _isBusy.value = false
            _feedback.tryEmit(UiFeedback.Success("تم تسجيل التصحيح وإضافته إلى سجل الفحص."))
        }
    }

    fun analyzeSavedSample(
        sample: WeldSampleEntity,
        onCompleted: (WeldAnalysisResult) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val extBmp = imageStorage.loadBitmap(sample.externalImagePath, maxDimension = 900)
            val intBmp = imageStorage.loadBitmap(sample.internalImagePath, maxDimension = 900)
            if (extBmp == null || intBmp == null) {
                extBmp?.recycle()
                intBmp?.recycle()
                _isBusy.value = false
                _feedback.tryEmit(UiFeedback.Error("تعذر فتح صور العينة للتحليل."))
                return@launch
            }
            val refs = repository.getReferenceSamples().filter { it.id != sample.id }
            val model = repository.getActiveModelOnce()
            val result = analysisCoordinator.analyzePair(extBmp, intBmp, refs, model)
            extBmp.recycle()
            intBmp.recycle()

            val updated = sample.copy(
                analysisMode = result.analysisMode.code,
                aiConfidenceScore = result.confidenceScore,
                visualSimilarityScore = result.topSimilarityScore,
                irregularityScore = (result.externalAnalysis.anomalies.overallIrregularityPercent +
                    result.internalAnalysis.anomalies.overallIrregularityPercent) / 2.0,
                featureVectorExternal = WeldVisualAnalyzer.serializeVector(result.externalAnalysis.featureVector),
                featureVectorInternal = WeldVisualAnalyzer.serializeVector(result.internalAnalysis.featureVector),
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSample(updated, summary = "إعادة تحليل الصور: ${result.headlineAr}")
            repository.logHistory(
                sampleId = sample.id,
                cylinderCode = sample.cylinderCode,
                actionType = InspectionActionType.AI_ANALYSIS,
                newCategory = result.suggestedCategory.code,
                confidenceScore = result.confidenceScore,
                analysisMode = result.analysisMode,
                summary = result.headlineAr
            )
            _isBusy.value = false
            onCompleted(result)
        }
    }

    fun exportPdfReport(
        sample: WeldSampleEntity,
        history: List<InspectionHistoryEntity>,
        onFileReady: (File) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = pdfGenerator.generateSampleReport(sample, history)
            _isBusy.value = false
            result.onSuccess { file ->
                repository.logHistory(
                    sampleId = sample.id,
                    cylinderCode = sample.cylinderCode,
                    actionType = InspectionActionType.PDF_EXPORT,
                    newCategory = sample.category,
                    confidenceScore = sample.aiConfidenceScore,
                    analysisMode = AnalysisMode.fromCode(sample.analysisMode),
                    summary = "تم إنشاء وتصدير تقرير PDF: ${file.name}"
                )
                _feedback.tryEmit(UiFeedback.Success("تم إنشاء تقرير PDF بنجاح."))
                onFileReady(file)
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error("فشل إنشاء تقرير PDF: ${err.message}"))
            }
        }
    }

    fun exportBackup(destinationUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val samples = repository.getAllSamplesOnce()
            val history = repository.getAllHistoryOnce()
            val res = backupManager.exportBackupToUri(destinationUri, samples, history)
            _isBusy.value = false
            res.onSuccess { count ->
                repository.logHistory(
                    sampleId = null,
                    cylinderCode = "BACKUP",
                    actionType = InspectionActionType.BACKUP_EXPORT,
                    summary = "تصدير نسخة احتياطية كاملة تتضمن $count عينة."
                )
                _feedback.tryEmit(UiFeedback.Success("تم تصدير النسخة الاحتياطية ($count عينة) بنجاح."))
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error("تعذر تصدير النسخة الاحتياطية: ${err.message}"))
            }
        }
    }

    fun restoreBackup(sourceUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = backupManager.importBackupFromUri(sourceUri)
            res.onSuccess { payload ->
                repository.replaceAllFromBackup(payload.samples, payload.history)
                repository.logHistory(
                    sampleId = null,
                    cylinderCode = "RESTORE",
                    actionType = InspectionActionType.BACKUP_RESTORE,
                    summary = "استعادة نسخة احتياطية (${payload.samples.size} عينة و${payload.restoredImageCount} صورة)."
                )
                _feedback.tryEmit(
                    UiFeedback.Success("تمت استعادة ${payload.samples.size} عينة و${payload.restoredImageCount} صورة بنجاح.")
                )
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error("فشلت الاستعادة: ${err.message}"))
            }
            _isBusy.value = false
        }
    }

    fun exportTrainingDataset(destinationUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val samples = repository.getAllSamplesOnce()
            val res = backupManager.exportTrainingDatasetToUri(destinationUri, samples)
            _isBusy.value = false
            res.onSuccess { imgCount ->
                repository.logHistory(
                    sampleId = null,
                    cylinderCode = "DATASET",
                    actionType = InspectionActionType.DATASET_EXPORT,
                    summary = "تصدير حزمة بيانات التدريب ($imgCount صورة في مجلدات مصنفة + manifest.csv)."
                )
                _feedback.tryEmit(UiFeedback.Success("تم تصدير حزمة التدريب ($imgCount صورة) بنجاح."))
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error("تعذر تصدير بيانات التدريب: ${err.message}"))
            }
        }
    }

    fun importTfliteModel(
        sourceUri: Uri,
        modelName: String,
        version: String,
        trainingCount: Int,
        validationCount: Int,
        validationAccuracyPercent: Double,
        isIndependentlyValidated: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = modelManager.importAndValidateModel(
                sourceUri = sourceUri,
                modelName = modelName,
                version = version,
                trainingSampleCount = trainingCount,
                validationSampleCount = validationCount,
                validationAccuracy = (validationAccuracyPercent / 100.0).coerceIn(0.0, 1.0),
                isValidatedByIndependentTest = isIndependentlyValidated,
                notes = notes
            )
            res.onSuccess { meta ->
                repository.activateNewModel(meta)
                val statusMsg = if (meta.isValidated) {
                    "تم استيراد واعتماد نموذج TFLite بنجاح."
                } else {
                    "تم استيراد النموذج بوضع تجريبي غير معتمد (يتطلب ≥10 عينات تحقق مستقلة)."
                }
                _feedback.tryEmit(UiFeedback.Success(statusMsg))
            }.onFailure { err ->
                _feedback.tryEmit(UiFeedback.Error("فشل استيراد النموذج: ${err.message}"))
            }
            _isBusy.value = false
        }
    }

    fun removeModel(model: ModelMetadataEntity) {
        viewModelScope.launch {
            repository.deleteModel(model)
            _feedback.tryEmit(UiFeedback.Success("تمت إزالة نموذج TFLite من الجهاز."))
        }
    }
}
