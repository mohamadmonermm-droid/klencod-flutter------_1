package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class ImageQualityReport(
    val sharpnessScore: Double,
    val exposureMean: Double,
    val contrastStd: Double,
    val isAcceptable: Boolean,
    val issuesAr: List<String>
)

data class SurfaceAnomalyReport(
    val beadIrregularity: Double,      // 0..1
    val heatDiscolorationRatio: Double,// 0..1
    val spatterDensity: Double,        // 0..1
    val overallIrregularityPercent: Double, // 0..100
    val anomalyGridScores: FloatArray, // 8x8 normalized scores
    val findingsAr: List<String>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SurfaceAnomalyReport) return false
        return overallIrregularityPercent == other.overallIrregularityPercent &&
            anomalyGridScores.contentEquals(other.anomalyGridScores)
    }

    override fun hashCode(): Int {
        var result = overallIrregularityPercent.hashCode()
        result = 31 * result + anomalyGridScores.contentHashCode()
        return result
    }
}

data class SingleImageAnalysis(
    val featureVector: FloatArray,
    val quality: ImageQualityReport,
    val anomalies: SurfaceAnomalyReport,
    val overlayBitmap: Bitmap?
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SingleImageAnalysis) return false
        return featureVector.contentEquals(other.featureVector) && quality == other.quality
    }

    override fun hashCode(): Int = featureVector.contentHashCode()
}

data class ReferenceMatch(
    val sample: WeldSampleEntity,
    val externalSimilarity: Double,
    val internalSimilarity: Double,
    val combinedSimilarity: Double
)

/**
 * Deterministic, 100% offline computer vision analyzer built with Android Bitmap pixel math.
 * Performs image quality validation, surface irregularity & discoloration scoring,
 * visual heatmap overlay generation, and cosine-similarity matching against stored references.
 *
 * NOTE: This is NOT a trained neural network classifier. All UI labels must clearly
 * distinguish visual similarity analysis from trained TensorFlow Lite classification.
 */
object WeldVisualAnalyzer {

    private const val WORK_SIZE = 160
    const val VECTOR_SIZE = 48
    private const val GRID_CELLS = 8

    fun analyzeImage(bitmap: Bitmap, generateOverlay: Boolean = true): SingleImageAnalysis {
        val scaled = if (bitmap.width != WORK_SIZE || bitmap.height != WORK_SIZE) {
            Bitmap.createScaledBitmap(bitmap, WORK_SIZE, WORK_SIZE, true)
        } else {
            bitmap
        }

        val pixels = IntArray(WORK_SIZE * WORK_SIZE)
        scaled.getPixels(pixels, 0, WORK_SIZE, 0, 0, WORK_SIZE, WORK_SIZE)

        val luma = FloatArray(WORK_SIZE * WORK_SIZE)
        val sat = FloatArray(WORK_SIZE * WORK_SIZE)
        val hsv = FloatArray(3)

        var lumaSum = 0.0
        var heatPixels = 0
        val lumaHist = FloatArray(12)
        val satHist = FloatArray(8)

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF

            val y = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            luma[i] = y
            lumaSum += y

            val lBin = (y * 11.99f).toInt().coerceIn(0, 11)
            lumaHist[lBin] += 1f

            Color.RGBToHSV(r, g, b, hsv)
            val s = hsv[1]
            sat[i] = s
            val sBin = (s * 7.99f).toInt().coerceIn(0, 7)
            satHist[sBin] += 1f

            // Detect weld heat-affected-zone tinting (amber/orange/straw or blue/violet oxide tint)
            val hue = hsv[0]
            val isHeatAmber = hue in 18f..52f && s > 0.24f && hsv[2] in 0.18f..0.88f
            val isHeatBlue = hue in 195f..265f && s > 0.20f && hsv[2] in 0.15f..0.72f
            if (isHeatAmber || isHeatBlue) {
                heatPixels++
            }
        }

        val n = pixels.size.toDouble()
        val exposureMean = lumaSum / n
        var varianceSum = 0.0
        for (y in luma) {
            val d = y - exposureMean
            varianceSum += d * d
        }
        val contrastStd = sqrt(varianceSum / n)

        // Sobel gradient, orientation histogram, 4x4 energy, and 8x8 anomaly grid
        val orientHist = FloatArray(8)
        val energy4x4 = FloatArray(16)
        val gridEdge = FloatArray(GRID_CELLS * GRID_CELLS)
        val gridHeat = FloatArray(GRID_CELLS * GRID_CELLS)
        val gridDarkSpots = FloatArray(GRID_CELLS * GRID_CELLS)
        val rowEdge = FloatArray(WORK_SIZE)

        var laplacianSum = 0.0
        var laplacianSqSum = 0.0
        var edgeCount = 0
        var darkSpotPixels = 0

        for (y in 1 until WORK_SIZE - 1) {
            for (x in 1 until WORK_SIZE - 1) {
                val idx = y * WORK_SIZE + x
                val tl = luma[(y - 1) * WORK_SIZE + (x - 1)]
                val tc = luma[(y - 1) * WORK_SIZE + x]
                val tr = luma[(y - 1) * WORK_SIZE + (x + 1)]
                val ml = luma[y * WORK_SIZE + (x - 1)]
                val mc = luma[idx]
                val mr = luma[y * WORK_SIZE + (x + 1)]
                val bl = luma[(y + 1) * WORK_SIZE + (x - 1)]
                val bc = luma[(y + 1) * WORK_SIZE + x]
                val br = luma[(y + 1) * WORK_SIZE + (x + 1)]

                val gx = -tl + tr - 2f * ml + 2f * mr - bl + br
                val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                val mag = sqrt((gx * gx + gy * gy).toDouble()).toFloat()

                // Laplacian sharpness proxy
                val lap = (tc + bc + ml + mr - 4f * mc).toDouble()
                laplacianSum += lap
                laplacianSqSum += lap * lap

                // Small high-contrast dark dot (possible spatter or pore)
                val neighborMean = (tc + bc + ml + mr + tl + tr + bl + br) / 8f
                val isDarkSpot = (neighborMean - mc) > 0.16f && mag > 0.35f
                if (isDarkSpot) {
                    darkSpotPixels++
                }

                rowEdge[y] += mag

                val cell4 = ((y * 4) / WORK_SIZE) * 4 + ((x * 4) / WORK_SIZE)
                energy4x4[cell4] += mag

                val cell8 = ((y * GRID_CELLS) / WORK_SIZE) * GRID_CELLS + ((x * GRID_CELLS) / WORK_SIZE)
                gridEdge[cell8] += mag
                if (isDarkSpot) gridDarkSpots[cell8] += 1f

                val c = pixels[idx]
                Color.RGBToHSV((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsv)
                val isHeat = (hsv[0] in 18f..52f && hsv[1] > 0.24f && hsv[2] in 0.18f..0.88f) ||
                    (hsv[0] in 195f..265f && hsv[1] > 0.20f && hsv[2] in 0.15f..0.72f)
                if (isHeat) gridHeat[cell8] += 1f

                if (mag > 0.12f) {
                    var angle = atan2(gy.toDouble(), gx.toDouble())
                    if (angle < 0) angle += PI
                    val bin = ((angle / PI) * 7.999).toInt().coerceIn(0, 7)
                    orientHist[bin] += mag
                }
                edgeCount++
            }
        }

        val lapMean = laplacianSum / edgeCount.coerceAtLeast(1)
        val lapVar = (laplacianSqSum / edgeCount.coerceAtLeast(1)) - (lapMean * lapMean)
        val sharpnessScore = (lapVar * 1000.0).coerceIn(0.0, 100.0)

        // Evaluate image quality
        val qualityIssues = mutableListOf<String>()
        if (sharpnessScore < 4.5) {
            qualityIssues += "الصورة ضبابية أو غير حادة — يُنصح بإعادة التصوير بثبات."
        }
        if (exposureMean < 0.14) {
            qualityIssues += "الإضاءة منخفضة جداً (خاصة داخل الطوق) — استخدم إضاءة مساعدة."
        } else if (exposureMean > 0.90) {
            qualityIssues += "الإضاءة مفرطة أو يوجد انعكاس شديد قد يخفي تفاصيل اللحام."
        }
        if (contrastStd < 0.08) {
            qualityIssues += "تباين الصورة ضعيف جداً مما يقلل دقة التحليل البصري."
        }
        val quality = ImageQualityReport(
            sharpnessScore = sharpnessScore,
            exposureMean = exposureMean,
            contrastStd = contrastStd,
            isAcceptable = qualityIssues.isEmpty(),
            issuesAr = qualityIssues
        )

        // Measure bead irregularity along the central band (vertical + horizontal variance)
        val meanRowEdge = rowEdge.average().coerceAtLeast(1e-5)
        var rowVar = 0.0
        for (y in 20 until WORK_SIZE - 20) {
            val d = (rowEdge[y] - meanRowEdge) / meanRowEdge
            rowVar += d * d
        }
        val beadIrregularity = (sqrt(rowVar / (WORK_SIZE - 40)) * 0.65).coerceIn(0.0, 1.0)
        val heatRatio = (heatPixels.toDouble() / n).coerceIn(0.0, 1.0)
        val spatterDensity = ((darkSpotPixels.toDouble() / n) * 28.0).coerceIn(0.0, 1.0)

        val gridScores = FloatArray(GRID_CELLS * GRID_CELLS)
        val pixelsPerCell = (WORK_SIZE / GRID_CELLS) * (WORK_SIZE / GRID_CELLS)
        val maxGridEdge = gridEdge.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val meanGridEdge = gridEdge.average().toFloat().coerceAtLeast(1e-4f)

        for (i in gridScores.indices) {
            val edgeDev = (abs(gridEdge[i] - meanGridEdge) / maxGridEdge).coerceIn(0f, 1f)
            val heatCell = (gridHeat[i] / pixelsPerCell * 3.5f).coerceIn(0f, 1f)
            val spotCell = (gridDarkSpots[i] / pixelsPerCell * 35f).coerceIn(0f, 1f)
            gridScores[i] = (edgeDev * 0.40f + heatCell * 0.30f + spotCell * 0.30f).coerceIn(0f, 1f)
        }

        val overallIrregularity = (
            beadIrregularity * 38.0 +
                (heatRatio * 2.4).coerceIn(0.0, 1.0) * 32.0 +
                spatterDensity * 30.0
            ).coerceIn(0.0, 100.0)

        val findings = mutableListOf<String>()
        if (beadIrregularity > 0.50) {
            findings += "تباين واضح في انتظام خط اللحام والحواف (احتمال تفاوت في عرض الخرزة)."
        } else {
            findings += "توزيع الحواف متقارب نسبياً على طول مسار اللحام."
        }
        if (heatRatio > 0.14) {
            findings += "رصد تغير لوني حراري واضح (${(heatRatio * 100).toInt()}%) قد يشير لتعرض حراري موضعي."
        }
        if (spatterDensity > 0.32) {
            findings += "رصد نقاط داكنة عالية التباين (احتمال رذاذ لحام أو مسامية سطحية)."
        }
        if (overallIrregularity >= 58.0) {
            findings += "مؤشر عدم الانتظام مرتفع — يُنصح بفحص فني مباشر دون الاعتماد على الصورة وحدها."
        }

        val anomalies = SurfaceAnomalyReport(
            beadIrregularity = beadIrregularity,
            heatDiscolorationRatio = heatRatio,
            spatterDensity = spatterDensity,
            overallIrregularityPercent = overallIrregularity,
            anomalyGridScores = gridScores,
            findingsAr = findings
        )

        // Assemble 48-dim feature vector
        val vector = FloatArray(VECTOR_SIZE)
        var cursor = 0
        val lumaMax = lumaHist.sum().coerceAtLeast(1f)
        for (v in lumaHist) vector[cursor++] = v / lumaMax
        val satMax = satHist.sum().coerceAtLeast(1f)
        for (v in satHist) vector[cursor++] = v / satMax
        val oriMax = orientHist.sum().coerceAtLeast(1f)
        for (v in orientHist) vector[cursor++] = v / oriMax
        val eneMax = energy4x4.sum().coerceAtLeast(1f)
        for (v in energy4x4) vector[cursor++] = v / eneMax
        vector[cursor++] = beadIrregularity.toFloat()
        vector[cursor++] = contrastStd.toFloat()
        vector[cursor++] = spatterDensity.toFloat()
        vector[cursor++] = heatRatio.toFloat()

        // L2 normalize for clean cosine similarity
        var normSq = 0.0
        for (v in vector) normSq += (v * v).toDouble()
        val norm = sqrt(normSq).toFloat().coerceAtLeast(1e-6f)
        for (i in vector.indices) vector[i] /= norm

        val overlay = if (generateOverlay) {
            buildAnomalyOverlay(bitmap, gridScores)
        } else null

        if (scaled !== bitmap) scaled.recycle()

        return SingleImageAnalysis(
            featureVector = vector,
            quality = quality,
            anomalies = anomalies,
            overlayBitmap = overlay
        )
    }

    private fun buildAnomalyOverlay(source: Bitmap, gridScores: FloatArray): Bitmap {
        val targetW = 480
        val targetH = ((source.height.toFloat() / source.width.coerceAtLeast(1)) * targetW)
            .toInt().coerceIn(240, 560)
        val output = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val cellW = targetW.toFloat() / GRID_CELLS
        val cellH = targetH.toFloat() / GRID_CELLS

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        for (r in 0 until GRID_CELLS) {
            for (c in 0 until GRID_CELLS) {
                val score = gridScores[r * GRID_CELLS + c]
                if (score < 0.34f) continue
                val rect = RectF(
                    c * cellW + 2f,
                    r * cellH + 2f,
                    (c + 1) * cellW - 2f,
                    (r + 1) * cellH - 2f
                )
                val isHigh = score >= 0.56f
                val alpha = ((score - 0.25f) * 140f).toInt().coerceIn(30, 115)
                fillPaint.color = if (isHigh) {
                    Color.argb(alpha, 220, 38, 38) // Alert red
                } else {
                    Color.argb(alpha, 217, 119, 6) // Safety amber
                }
                strokePaint.color = if (isHigh) {
                    Color.argb(180, 248, 113, 113)
                } else {
                    Color.argb(150, 251, 191, 36)
                }
                canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
                canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
            }
        }
        return output
    }

    fun serializeVector(vector: FloatArray): String =
        vector.joinToString(",") { "%.5f".format(java.util.Locale.US, it) }

    fun deserializeVector(csv: String): FloatArray? {
        if (csv.isBlank()) return null
        val parts = csv.split(",")
        if (parts.size != VECTOR_SIZE) return null
        val arr = FloatArray(VECTOR_SIZE)
        for (i in parts.indices) {
            val v = parts[i].trim().toFloatOrNull() ?: return null
            arr[i] = v
        }
        return arr
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        if (denom < 1e-9) return 0.0
        return (dot / denom).coerceIn(0.0, 1.0)
    }

    fun findTopReferenceMatches(
        extVector: FloatArray,
        intVector: FloatArray,
        references: List<WeldSampleEntity>,
        limit: Int = 5
    ): List<ReferenceMatch> {
        return references
            .filter {
                it.isReferenceSample &&
                    it.category != WeldCategory.UNCERTAIN.code &&
                    it.featureVectorExternal.isNotBlank() &&
                    it.featureVectorInternal.isNotBlank()
            }
            .mapNotNull { sample ->
                val refExt = deserializeVector(sample.featureVectorExternal) ?: return@mapNotNull null
                val refInt = deserializeVector(sample.featureVectorInternal) ?: return@mapNotNull null
                val extSim = cosineSimilarity(extVector, refExt)
                val intSim = cosineSimilarity(intVector, refInt)
                val combined = extSim * 0.52 + intSim * 0.48
                ReferenceMatch(
                    sample = sample,
                    externalSimilarity = extSim,
                    internalSimilarity = intSim,
                    combinedSimilarity = combined
                )
            }
            .sortedByDescending { it.combinedSimilarity }
            .take(limit)
    }
}
