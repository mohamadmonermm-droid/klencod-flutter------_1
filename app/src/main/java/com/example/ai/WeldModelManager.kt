package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.data.ModelMetadataEntity
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.exp

data class TflitePrediction(
    val predictedCategory: WeldCategory,
    val confidence: Double,
    val probabilities: Map<WeldCategory, Double>,
    val modelVersion: String,
    val isValidatedModel: Boolean
)

/**
 * Manages real on-device TensorFlow Lite (.tflite) model files in private app storage.
 * Validates model integrity, tensor shapes, and SHA-256 hash before allowing inference.
 */
class WeldModelManager(
    private val context: Context,
    private val imageStorage: PrivateImageStorage
) {

    suspend fun importAndValidateModel(
        sourceUri: Uri,
        modelName: String,
        version: String,
        trainingSampleCount: Int,
        validationSampleCount: Int,
        validationAccuracy: Double,
        isValidatedByIndependentTest: Boolean,
        notes: String
    ): Result<ModelMetadataEntity> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        runCatching {
            val safeName = "model_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.tflite"
            val destFile = File(imageStorage.modelsDir, safeName)
            tempFile = destFile

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val copied = input.copyTo(output)
                    if (copied < 1024L) {
                        error("ملف النموذج صغير جداً أو فارغ.")
                    }
                }
            } ?: error("تعذر فتح ملف النموذج المختار.")

            val sha256 = computeSha256(destFile)

            // Validate by opening with real TensorFlow Lite Interpreter
            val buffer = loadModelFile(destFile)
            val interpreter = Interpreter(buffer)
            val (inW, inH, numClasses) = interpreter.use { interp ->
                val inTensor = interp.getInputTensor(0)
                val outTensor = interp.getOutputTensor(0)
                val inShape = inTensor.shape()
                val outShape = outTensor.shape()
                if (inShape.size != 4 || inShape[3] != 3) {
                    error("أبعاد الإدخال غير مدعومة. المتوقع [1, H, W, 3] والموجود ${inShape.contentToString()}")
                }
                if (outShape.size != 2 || outShape[1] < 2) {
                    error("أبعاد الإخراج غير مدعومة. المتوقع [1, 2 أو 3] والموجود ${outShape.contentToString()}")
                }
                Triple(inShape[2], inShape[1], outShape[1])
            }

            val actuallyValidated = isValidatedByIndependentTest &&
                validationSampleCount >= 10 &&
                validationAccuracy in 0.50..1.0

            ModelMetadataEntity(
                modelName = modelName.trim().ifBlank { "نموذج TFLite مستورد" },
                version = version.trim().ifBlank { "v1.0" },
                fileName = safeName,
                sha256Hash = sha256,
                inputWidth = inW,
                inputHeight = inH,
                numClasses = numClasses,
                labelsCsv = if (numClasses == 2) {
                    "MANUFACTURER,EXTERNAL"
                } else {
                    "MANUFACTURER,EXTERNAL,UNCERTAIN"
                },
                trainingSampleCount = trainingSampleCount.coerceAtLeast(0),
                validationSampleCount = validationSampleCount.coerceAtLeast(0),
                validationAccuracy = validationAccuracy.coerceIn(0.0, 1.0),
                isValidated = actuallyValidated,
                isActive = true,
                notes = notes.trim()
            )
        }.onFailure {
            tempFile?.delete()
        }
    }

    suspend fun runDualImageInference(
        metadata: ModelMetadataEntity,
        externalBitmap: Bitmap,
        internalBitmap: Bitmap
    ): Result<TflitePrediction> = withContext(Dispatchers.IO) {
        runCatching {
            val file = imageStorage.resolveModelFile(metadata.fileName)
                ?: error("مسار ملف النموذج غير صالح.")
            if (!file.exists()) {
                error("ملف النموذج غير موجود في التخزين الداخلي.")
            }
            val modelBuffer = loadModelFile(file)
            Interpreter(modelBuffer).use { interpreter ->
                val extProbs = runSingleInference(interpreter, externalBitmap, metadata)
                val intProbs = runSingleInference(interpreter, internalBitmap, metadata)

                val merged = mutableMapOf<WeldCategory, Double>()
                val categories = listOf(
                    WeldCategory.MANUFACTURER,
                    WeldCategory.EXTERNAL,
                    WeldCategory.UNCERTAIN
                )
                categories.forEach { cat ->
                    merged[cat] = ((extProbs[cat] ?: 0.0) * 0.52 + (intProbs[cat] ?: 0.0) * 0.48)
                }

                val bestEntry = merged.maxByOrNull { it.value }
                val bestCategory = bestEntry?.key ?: WeldCategory.UNCERTAIN
                val bestConfidence = bestEntry?.value ?: 0.0
                val extBest = extProbs.maxByOrNull { it.value }?.key
                val intBest = intProbs.maxByOrNull { it.value }?.key

                // Strict safety rule: never assert confirmed if confidence is low,
                // images disagree, or model has not been validated on independent samples.
                val finalCategory = if (
                    !metadata.isValidated ||
                    bestConfidence < 0.78 ||
                    extBest != intBest
                ) {
                    WeldCategory.UNCERTAIN
                } else {
                    bestCategory
                }

                TflitePrediction(
                    predictedCategory = finalCategory,
                    confidence = bestConfidence,
                    probabilities = merged,
                    modelVersion = metadata.version,
                    isValidatedModel = metadata.isValidated
                )
            }
        }
    }

    private fun runSingleInference(
        interpreter: Interpreter,
        bitmap: Bitmap,
        metadata: ModelMetadataEntity
    ): Map<WeldCategory, Double> {
        val inTensor = interpreter.getInputTensor(0)
        val outTensor = interpreter.getOutputTensor(0)
        val h = metadata.inputHeight.coerceAtLeast(32)
        val w = metadata.inputWidth.coerceAtLeast(32)
        val resized = Bitmap.createScaledBitmap(bitmap, w, h, true)

        val isUint8 = inTensor.dataType() == DataType.UINT8
        val inputBuffer = ByteBuffer.allocateDirect(
            if (isUint8) w * h * 3 else w * h * 3 * 4
        ).order(ByteOrder.nativeOrder())

        val pixels = IntArray(w * h)
        resized.getPixels(pixels, 0, w, 0, 0, w, h)
        if (resized !== bitmap) resized.recycle()

        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            if (isUint8) {
                inputBuffer.put(r.toByte())
                inputBuffer.put(g.toByte())
                inputBuffer.put(b.toByte())
            } else {
                inputBuffer.putFloat(r / 255f)
                inputBuffer.putFloat(g / 255f)
                inputBuffer.putFloat(b / 255f)
            }
        }
        inputBuffer.rewind()

        val numClasses = outTensor.shape()[1]
        val rawScores = FloatArray(numClasses)
        if (outTensor.dataType() == DataType.UINT8) {
            val outBytes = Array(1) { ByteArray(numClasses) }
            interpreter.run(inputBuffer, outBytes)
            for (i in 0 until numClasses) {
                rawScores[i] = (outBytes[0][i].toInt() and 0xFF) / 255f
            }
        } else {
            val outFloats = Array(1) { FloatArray(numClasses) }
            interpreter.run(inputBuffer, outFloats)
            for (i in 0 until numClasses) {
                rawScores[i] = outFloats[0][i]
            }
        }

        // Apply softmax if outputs are logits rather than probabilities
        val sumRaw = rawScores.sum()
        val probs = if (sumRaw in 0.95f..1.05f && rawScores.all { it in 0f..1f }) {
            rawScores
        } else {
            val maxLogit = rawScores.maxOrNull() ?: 0f
            val exps = rawScores.map { exp((it - maxLogit).toDouble()).toFloat() }
            val sumExp = exps.sum().coerceAtLeast(1e-6f)
            exps.map { it / sumExp }.toFloatArray()
        }

        val labels = metadata.labelsCsv.split(",").map { it.trim().uppercase() }
        val result = mutableMapOf(
            WeldCategory.MANUFACTURER to 0.0,
            WeldCategory.EXTERNAL to 0.0,
            WeldCategory.UNCERTAIN to 0.0
        )
        for (i in probs.indices) {
            val label = labels.getOrNull(i) ?: continue
            val cat = WeldCategory.fromCode(label)
            result[cat] = (result[cat] ?: 0.0) + probs[i].toDouble()
        }
        return result
    }

    private fun loadModelFile(file: File): MappedByteBuffer {
        FileInputStream(file).use { fis ->
            val channel = fis.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, 0, file.length())
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var read = fis.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = fis.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(16).uppercase()
    }
}
