package com.example.ai

import android.graphics.Bitmap
import com.example.data.AnalysisMode
import com.example.data.ModelMetadataEntity
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WeldAnalysisResult(
    val suggestedCategory: WeldCategory,
    val analysisMode: AnalysisMode,
    val confidenceScore: Double?, // Null when in pure visual comparison or data collection
    val topSimilarityScore: Double?,
    val externalAnalysis: SingleImageAnalysis,
    val internalAnalysis: SingleImageAnalysis,
    val topMatches: List<ReferenceMatch>,
    val tflitePrediction: TflitePrediction?,
    val headlineAr: String,
    val explanationBulletsAr: List<String>,
    val safetyNoteAr: String
)

/**
 * Coordinates image quality checks, surface irregularity overlays, visual similarity
 * comparison against local verified samples, and optional validated TFLite inference.
 *
 * Strictly enforces honest distinction between:
 *  1. Data collection (no references, no model)
 *  2. Visual similarity comparison (references exist, no validated model)
 *  3. Trained TFLite AI classification (validated model installed)
 */
class WeldAnalysisCoordinator(
    private val modelManager: WeldModelManager
) {
    suspend fun analyzePair(
        externalBitmap: Bitmap,
        internalBitmap: Bitmap,
        referenceSamples: List<WeldSampleEntity>,
        activeModel: ModelMetadataEntity?
    ): WeldAnalysisResult = withContext(Dispatchers.Default) {
        val extAnalysis = WeldVisualAnalyzer.analyzeImage(externalBitmap, generateOverlay = true)
        val intAnalysis = WeldVisualAnalyzer.analyzeImage(internalBitmap, generateOverlay = true)

        val validRefs = referenceSamples.filter {
            it.isReferenceSample && it.category != WeldCategory.UNCERTAIN.code
        }
        val topMatches = WeldVisualAnalyzer.findTopReferenceMatches(
            extVector = extAnalysis.featureVector,
            intVector = intAnalysis.featureVector,
            references = validRefs,
            limit = 5
        )
        val bestMatch = topMatches.firstOrNull()

        val avgIrregularity = (extAnalysis.anomalies.overallIrregularityPercent +
            intAnalysis.anomalies.overallIrregularityPercent) / 2.0
        val qualityOk = extAnalysis.quality.isAcceptable && intAnalysis.quality.isAcceptable

        // Run real TFLite model ONLY if one is installed
        val tfliteResult = if (activeModel != null) {
            modelManager.runDualImageInference(activeModel, externalBitmap, internalBitmap).getOrNull()
        } else null

        val bullets = mutableListOf<String>()

        if (!qualityOk) {
            bullets += "تم رصد ملاحظات على جودة الصورة تؤثر على موثوقية المقارنة."
            extAnalysis.quality.issuesAr.forEach { bullets += "الصورة الخارجية: $it" }
            intAnalysis.quality.issuesAr.forEach { bullets += "الصورة الداخلية: $it" }
        }

        bullets += "متوسط مؤشر عدم انتظام السطح (تحليل هندسي ولوني): ${avgIrregularity.toInt()}%."

        if (tfliteResult != null && activeModel != null) {
            val mode = if (activeModel.isValidated) {
                AnalysisMode.TRAINED_TFLITE
            } else {
                AnalysisMode.VISUAL_SIMILARITY
            }

            if (activeModel.isValidated) {
                bullets += "تم تنفيذ استدلال فعلي عبر نموذج TensorFlow Lite المعتمد (${activeModel.modelName} - ${activeModel.version})."
                bullets += "دقة التحقق المستقل المسجلة للنموذج: ${(activeModel.validationAccuracy * 100).toInt()}% على ${activeModel.validationSampleCount} عينة."
            } else {
                bullets += "تنبيه: نموذج TFLite المحمّل (${activeModel.modelName}) غير مختبر على عينات تحقق مستقلة كافية — لذا لا تُعتمد نتيجته كتصنيف نهائي."
            }

            if (bestMatch != null) {
                bullets += "أقرب عينة مرجعية محلية: ${bestMatch.sample.cylinderCode} بنسبة تشابه ${(bestMatch.combinedSimilarity * 100).toInt()}%."
            }

            val finalCategory = if (!qualityOk || !activeModel.isValidated) {
                WeldCategory.UNCERTAIN
            } else {
                tfliteResult.predictedCategory
            }

            val headline = when {
                !activeModel.isValidated ->
                    "تحليل تجريبي: النموذج غير معتمد — النتيجة غير مؤكدة"
                !qualityOk ->
                    "جودة الصور غير كافية — غير مؤكد"
                finalCategory == WeldCategory.MANUFACTURER ->
                    "ترجيح النموذج: لحام مصنع (بنسبة ${(tfliteResult.confidence * 100).toInt()}%)"
                finalCategory == WeldCategory.EXTERNAL ->
                    "تحذير: اشتباه لحام خارجي (بنسبة ${(tfliteResult.confidence * 100).toInt()}%)"
                else ->
                    "نتيجة غير مؤكدة — يتطلب فحصاً فنياً مختصاً"
            }

            return@withContext WeldAnalysisResult(
                suggestedCategory = finalCategory,
                analysisMode = mode,
                confidenceScore = tfliteResult.confidence,
                topSimilarityScore = bestMatch?.combinedSimilarity,
                externalAnalysis = extAnalysis,
                internalAnalysis = intAnalysis,
                topMatches = topMatches,
                tflitePrediction = tfliteResult,
                headlineAr = headline,
                explanationBulletsAr = bullets,
                safetyNoteAr = "لا يجوز اعتبار نتيجة النموذج بديلاً عن الفحص الفني المعتمد من مهندس أو مفتش مؤهل."
            )
        }

        // No trained TFLite model installed — be 100% honest!
        if (validRefs.isEmpty()) {
            bullets += "لا يوجد نموذج ذكاء اصطناعي مدرّب ولا عينات مرجعية مؤكدة بعد في قاعدة البيانات."
            bullets += "الوضع الحالي: جمع بيانات مرجعية وتحليل مؤشرات عدم انتظام السطح فقط."
            return@withContext WeldAnalysisResult(
                suggestedCategory = WeldCategory.UNCERTAIN,
                analysisMode = AnalysisMode.DATA_COLLECTION_ONLY,
                confidenceScore = null,
                topSimilarityScore = null,
                externalAnalysis = extAnalysis,
                internalAnalysis = intAnalysis,
                topMatches = emptyList(),
                tflitePrediction = null,
                headlineAr = "وضع جمع البيانات: لا توجد عينات مرجعية أو نموذج مدرّب",
                explanationBulletsAr = bullets,
                safetyNoteAr = "سجّل عينات مرجعية مؤكدة أولاً لتفعيل مقارنة التشابه البصري وبناء مجموعة تدريب."
            )
        }

        // Visual similarity comparison against stored verified reference samples
        bullets += "الوضع الحالي: مقارنة تشابه بصري (لا يوجد نموذج ذكاء اصطناعي مدرّب ومعتمد بعد)."
        if (bestMatch != null) {
            val matchCat = WeldCategory.fromCode(bestMatch.sample.category)
            bullets += "أعلى تشابه مع العينة المرجعية (${bestMatch.sample.cylinderCode}) المصنفة (${matchCat.shortLabelAr}) بنسبة ${(bestMatch.combinedSimilarity * 100).toInt()}%."
            bullets += "تشابه اللحام الخارجي: ${(bestMatch.externalSimilarity * 100).toInt()}% | الداخلي: ${(bestMatch.internalSimilarity * 100).toInt()}%."
        }
        bullets += "تنبيه أمان: مقارنة التشابه البصري لا تصنّف العينات كمؤكدة تلقائياً وتُبقي الحالة (غير مؤكد) لحين التحقق البشري."

        val headline = if (bestMatch != null) {
            "تشابه بصري أعلى مع (${WeldCategory.fromCode(bestMatch.sample.category).shortLabelAr}) — غير مؤكد"
        } else {
            "مقارنة بصرية غير حاسمة — غير مؤكد"
        }

        WeldAnalysisResult(
            suggestedCategory = WeldCategory.UNCERTAIN, // NEVER classify similarity-only as confirmed!
            analysisMode = AnalysisMode.VISUAL_SIMILARITY,
            confidenceScore = null,
            topSimilarityScore = bestMatch?.combinedSimilarity,
            externalAnalysis = extAnalysis,
            internalAnalysis = intAnalysis,
            topMatches = topMatches,
            tflitePrediction = null,
            headlineAr = headline,
            explanationBulletsAr = bullets,
            safetyNoteAr = "مقارنة التشابه البصري أداة استرشادية فقط ولا تُثبت سلامة الأسطوانة أو أصلية اللحام."
        )
    }
}
