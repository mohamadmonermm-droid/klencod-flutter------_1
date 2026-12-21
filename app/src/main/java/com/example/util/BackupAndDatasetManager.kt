package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.AnalysisMode
import com.example.data.DatasetSplit
import com.example.data.InspectionHistoryEntity
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupRestorePayload(
    val samples: List<WeldSampleEntity>,
    val history: List<InspectionHistoryEntity>,
    val restoredImageCount: Int
)

/**
 * Handles 100% offline ZIP backups/restores (with zip-slip path traversal protection)
 * and structured training dataset exports ready for external TensorFlow/Keras training.
 */
class BackupAndDatasetManager(
    private val context: Context,
    private val imageStorage: PrivateImageStorage
) {

    suspend fun exportBackupToUri(
        destinationUri: Uri,
        samples: List<WeldSampleEntity>,
        history: List<InspectionHistoryEntity>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rootJson = JSONObject().apply {
                put("schemaVersion", 1)
                put("appName", "Cylinder Weld Inspector")
                put("exportedAt", System.currentTimeMillis())

                val samplesArray = JSONArray()
                samples.forEach { s ->
                    samplesArray.put(JSONObject().apply {
                        put("id", s.id)
                        put("cylinderCode", s.cylinderCode)
                        put("capacityKg", s.capacityKg)
                        put("externalImagePath", s.externalImagePath)
                        put("internalImagePath", s.internalImagePath)
                        put("category", s.category)
                        put("verificationSource", s.verificationSource)
                        put("inspectorName", s.inspectorName)
                        put("inspectionNotes", s.inspectionNotes)
                        put("datasetSplit", s.datasetSplit)
                        put("isReferenceSample", s.isReferenceSample)
                        put("analysisMode", s.analysisMode)
                        put("aiConfidenceScore", s.aiConfidenceScore ?: JSONObject.NULL)
                        put("visualSimilarityScore", s.visualSimilarityScore ?: JSONObject.NULL)
                        put("irregularityScore", s.irregularityScore ?: JSONObject.NULL)
                        put("featureVectorExternal", s.featureVectorExternal)
                        put("featureVectorInternal", s.featureVectorInternal)
                        put("createdAt", s.createdAt)
                        put("updatedAt", s.updatedAt)
                    })
                }
                put("samples", samplesArray)

                val historyArray = JSONArray()
                history.forEach { h ->
                    historyArray.put(JSONObject().apply {
                        put("id", h.id)
                        put("sampleId", h.sampleId ?: JSONObject.NULL)
                        put("cylinderCode", h.cylinderCode)
                        put("actionType", h.actionType)
                        put("previousCategory", h.previousCategory ?: JSONObject.NULL)
                        put("newCategory", h.newCategory ?: JSONObject.NULL)
                        put("confidenceScore", h.confidenceScore ?: JSONObject.NULL)
                        put("analysisMode", h.analysisMode)
                        put("summary", h.summary)
                        put("reason", h.reason)
                        put("timestamp", h.timestamp)
                    })
                }
                put("history", historyArray)
            }

            context.contentResolver.openOutputStream(destinationUri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    // Write metadata JSON
                    zos.putNextEntry(ZipEntry("database_backup.json"))
                    zos.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // Write all referenced images
                    val imageNames = mutableSetOf<String>()
                    samples.forEach {
                        if (it.externalImagePath.isNotBlank()) imageNames += it.externalImagePath
                        if (it.internalImagePath.isNotBlank()) imageNames += it.internalImagePath
                    }
                    imageNames.forEach { name ->
                        val file = imageStorage.resolveImageFile(name) ?: return@forEach
                        if (!file.exists()) return@forEach
                        zos.putNextEntry(ZipEntry("images/${file.name}"))
                        FileInputStream(file).use { fis -> fis.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            } ?: error("تعذر فتح مسار الحفظ المختار.")
            samples.size
        }
    }

    suspend fun importBackupFromUri(sourceUri: Uri): Result<BackupRestorePayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                var backupJsonStr: String? = null
                var restoredImages = 0
                val canonicalImagesDir = imageStorage.imagesDir.canonicalPath

                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    ZipInputStream(BufferedInputStream(input)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val name = entry.name
                            if (!entry.isDirectory) {
                                when {
                                    name == "database_backup.json" -> {
                                        backupJsonStr = zis.readBytes().toString(Charsets.UTF_8)
                                    }
                                    name.startsWith("images/") -> {
                                        val safeFileName = File(name).name
                                        if (safeFileName.isNotBlank() && !safeFileName.contains("..")) {
                                            val destFile = File(imageStorage.imagesDir, safeFileName)
                                            if (destFile.canonicalPath.startsWith(canonicalImagesDir + File.separator)) {
                                                FileOutputStream(destFile).use { fos ->
                                                    zis.copyTo(fos)
                                                }
                                                restoredImages++
                                            }
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } ?: error("تعذر فتح ملف النسخة الاحتياطية.")

                val jsonText = backupJsonStr ?: error("ملف النسخة الاحتياطية لا يحتوي على database_backup.json")
                val root = JSONObject(jsonText)
                val samplesArr = root.optJSONArray("samples") ?: JSONArray()
                val historyArr = root.optJSONArray("history") ?: JSONArray()

                val samples = buildList {
                    for (i in 0 until samplesArr.length()) {
                        val obj = samplesArr.getJSONObject(i)
                        add(
                            WeldSampleEntity(
                                id = obj.optLong("id", 0L),
                                cylinderCode = obj.getString("cylinderCode"),
                                capacityKg = obj.optDouble("capacityKg", 12.5),
                                externalImagePath = File(obj.optString("externalImagePath", "")).name,
                                internalImagePath = File(obj.optString("internalImagePath", "")).name,
                                category = WeldCategory.fromCode(obj.optString("category")).code,
                                verificationSource = obj.optString("verificationSource", ""),
                                inspectorName = obj.optString("inspectorName", ""),
                                inspectionNotes = obj.optString("inspectionNotes", ""),
                                datasetSplit = DatasetSplit.fromCode(obj.optString("datasetSplit")).code,
                                isReferenceSample = obj.optBoolean("isReferenceSample", true),
                                analysisMode = AnalysisMode.fromCode(obj.optString("analysisMode")).code,
                                aiConfidenceScore = if (obj.isNull("aiConfidenceScore")) null else obj.optDouble("aiConfidenceScore"),
                                visualSimilarityScore = if (obj.isNull("visualSimilarityScore")) null else obj.optDouble("visualSimilarityScore"),
                                irregularityScore = if (obj.isNull("irregularityScore")) null else obj.optDouble("irregularityScore"),
                                featureVectorExternal = obj.optString("featureVectorExternal", ""),
                                featureVectorInternal = obj.optString("featureVectorInternal", ""),
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val history = buildList {
                    for (i in 0 until historyArr.length()) {
                        val obj = historyArr.getJSONObject(i)
                        add(
                            InspectionHistoryEntity(
                                id = obj.optLong("id", 0L),
                                sampleId = if (obj.isNull("sampleId")) null else obj.optLong("sampleId"),
                                cylinderCode = obj.optString("cylinderCode", "—"),
                                actionType = obj.optString("actionType", "EDIT"),
                                previousCategory = if (obj.isNull("previousCategory")) null else obj.optString("previousCategory"),
                                newCategory = if (obj.isNull("newCategory")) null else obj.optString("newCategory"),
                                confidenceScore = if (obj.isNull("confidenceScore")) null else obj.optDouble("confidenceScore"),
                                analysisMode = obj.optString("analysisMode", AnalysisMode.DATA_COLLECTION_ONLY.code),
                                summary = obj.optString("summary", ""),
                                reason = obj.optString("reason", ""),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }

                BackupRestorePayload(
                    samples = samples,
                    history = history,
                    restoredImageCount = restoredImages
                )
            }
        }

    /**
     * Exports a structured labeled dataset ZIP ready for TensorFlow / Keras retraining.
     * Folder layout:
     *   train/{manufacturer,external,uncertain}/...
     *   validation/{manufacturer,external,uncertain}/...
     *   manifest.csv
     *   dataset_info.json
     */
    suspend fun exportTrainingDatasetToUri(
        destinationUri: Uri,
        samples: List<WeldSampleEntity>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val csvBuilder = StringBuilder()
            csvBuilder.appendLine("cylinder_code,capacity_kg,category,dataset_split,view,filename,verification_source,created_at")

            var exportedImageCount = 0

            context.contentResolver.openOutputStream(destinationUri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    samples.forEach { s ->
                        val splitFolder = when (DatasetSplit.fromCode(s.datasetSplit)) {
                            DatasetSplit.TRAINING -> "train"
                            DatasetSplit.VALIDATION -> "validation"
                            DatasetSplit.PENDING_REVIEW -> "pending_review"
                        }
                        val classFolder = when (WeldCategory.fromCode(s.category)) {
                            WeldCategory.MANUFACTURER -> "manufacturer"
                            WeldCategory.EXTERNAL -> "external"
                            WeldCategory.UNCERTAIN -> "uncertain"
                        }
                        val safeCode = s.cylinderCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")

                        val extFile = imageStorage.resolveImageFile(s.externalImagePath)
                        if (extFile != null && extFile.exists()) {
                            val zipName = "$splitFolder/$classFolder/${safeCode}_ext.jpg"
                            zos.putNextEntry(ZipEntry(zipName))
                            FileInputStream(extFile).use { fis -> fis.copyTo(zos) }
                            zos.closeEntry()
                            csvBuilder.appendLine("${s.cylinderCode},${s.capacityKg},${s.category},${s.datasetSplit},external,$zipName,\"${s.verificationSource.replace("\"", "'")}\",${s.createdAt}")
                            exportedImageCount++
                        }

                        val intFile = imageStorage.resolveImageFile(s.internalImagePath)
                        if (intFile != null && intFile.exists()) {
                            val zipName = "$splitFolder/$classFolder/${safeCode}_int.jpg"
                            zos.putNextEntry(ZipEntry(zipName))
                            FileInputStream(intFile).use { fis -> fis.copyTo(zos) }
                            zos.closeEntry()
                            csvBuilder.appendLine("${s.cylinderCode},${s.capacityKg},${s.category},${s.datasetSplit},internal,$zipName,\"${s.verificationSource.replace("\"", "'")}\",${s.createdAt}")
                            exportedImageCount++
                        }
                    }

                    zos.putNextEntry(ZipEntry("manifest.csv"))
                    zos.write(csvBuilder.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val info = JSONObject().apply {
                        put("datasetName", "LPG Cylinder Weld Inspection Dataset")
                        put("exportedAt", System.currentTimeMillis())
                        put("totalSamples", samples.size)
                        put("totalImages", exportedImageCount)
                        put("manufacturerCount", samples.count { it.category == WeldCategory.MANUFACTURER.code })
                        put("externalCount", samples.count { it.category == WeldCategory.EXTERNAL.code })
                        put("uncertainCount", samples.count { it.category == WeldCategory.UNCERTAIN.code })
                        put("trainingSamples", samples.count { it.datasetSplit == DatasetSplit.TRAINING.code })
                        put("validationSamples", samples.count { it.datasetSplit == DatasetSplit.VALIDATION.code })
                        put("classes", JSONArray(listOf("MANUFACTURER", "EXTERNAL", "UNCERTAIN")))
                        put("recommendedInputShape", JSONArray(listOf(1, 224, 224, 3)))
                    }
                    zos.putNextEntry(ZipEntry("dataset_info.json"))
                    zos.write(info.toString(2).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: error("تعذر فتح مسار تصدير حزمة البيانات.")
            exportedImageCount
        }
    }
}
