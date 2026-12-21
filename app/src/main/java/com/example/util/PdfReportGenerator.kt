package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.AnalysisMode
import com.example.data.InspectionHistoryEntity
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates professional Arabic RTL PDF inspection reports completely offline
 * using Android's native PdfDocument and StaticLayout (proper Arabic shaping + bidi).
 */
class PdfReportGenerator(
    private val context: Context,
    private val imageStorage: PrivateImageStorage
) {

    suspend fun generateSampleReport(
        sample: WeldSampleEntity,
        history: List<InspectionHistoryEntity>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cairoTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.cairo)
            }.getOrNull() ?: Typeface.DEFAULT

            val pageWidth = 595 // A4 width in points
            val pageHeight = 842 // A4 height in points
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F1B2A")
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D97706")
            }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4F6F9")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.parseColor("#CBD5E1")
            }

            // Header banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerPaint)
            canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, accentPaint)

            drawRtlText(
                canvas = canvas,
                text = "تقرير فحص لحام أسطوانة غاز مسال (LPG)",
                x = margin,
                y = 20f,
                width = contentWidth.toInt(),
                textSize = 18f,
                color = Color.WHITE,
                bold = true,
                typeface = cairoTypeface
            )
            drawRtlText(
                canvas = canvas,
                text = "تطبيق فحص لحام الأسطوانات • نظام محلي غير متصل بالإنترنت • تاريخ الإصدار: ${FormatUtils.formatDateTime(System.currentTimeMillis())}",
                x = margin,
                y = 54f,
                width = contentWidth.toInt(),
                textSize = 10f,
                color = Color.parseColor("#CBD5E1"),
                bold = false,
                typeface = cairoTypeface
            )

            var y = 114f

            // Metadata Card
            val category = WeldCategory.fromCode(sample.category)
            val analysisMode = AnalysisMode.fromCode(sample.analysisMode)
            val badgeBg = when (category) {
                WeldCategory.MANUFACTURER -> Color.parseColor("#D1FAE5")
                WeldCategory.EXTERNAL -> Color.parseColor("#FEE2E2")
                WeldCategory.UNCERTAIN -> Color.parseColor("#FEF3C7")
            }
            val badgeFg = when (category) {
                WeldCategory.MANUFACTURER -> Color.parseColor("#065F46")
                WeldCategory.EXTERNAL -> Color.parseColor("#991B1B")
                WeldCategory.UNCERTAIN -> Color.parseColor("#92400E")
            }

            val metaRect = RectF(margin, y, pageWidth - margin, y + 128f)
            canvas.drawRoundRect(metaRect, 10f, 10f, cardPaint)
            canvas.drawRoundRect(metaRect, 10f, 10f, borderPaint)

            val pillRect = RectF(margin + 14f, y + 14f, margin + 190f, y + 42f)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg }
            canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
            drawRtlText(
                canvas = canvas,
                text = category.labelAr,
                x = margin + 18f,
                y = y + 19f,
                width = 168,
                textSize = 10.5f,
                color = badgeFg,
                bold = true,
                typeface = cairoTypeface,
                align = Layout.Alignment.ALIGN_CENTER
            )

            drawRtlText(
                canvas = canvas,
                text = "الرمز التعريفي: ${sample.cylinderCode}",
                x = margin + 200f,
                y = y + 14f,
                width = (contentWidth - 214f).toInt(),
                textSize = 13f,
                color = Color.parseColor("#0F1B2A"),
                bold = true,
                typeface = cairoTypeface
            )

            val scoreText = when {
                sample.aiConfidenceScore != null ->
                    "درجة الثقة (نموذج TFLite): ${FormatUtils.formatPercent(sample.aiConfidenceScore)}"
                sample.visualSimilarityScore != null ->
                    "نسبة التشابه البصري المرجعي: ${FormatUtils.formatPercent(sample.visualSimilarityScore)}"
                else -> "درجة الثقة: غير متاحة (وضع جمع بيانات)"
            }

            val detailsLines = listOf(
                "السعة الاسمية: ${FormatUtils.formatCapacityKg(sample.capacityKg)}   |   مصدر التحقق: ${sample.verificationSource.ifBlank { "غير محدد" }}",
                "وضع التحليل: ${analysisMode.labelAr}",
                "$scoreText   |   مؤشر عدم الانتظام: ${sample.irregularityScore?.let { "${it.toInt()}%" } ?: "—"}",
                "المفتش / المراجع: ${sample.inspectorName.ifBlank { "غير محدد" }}   |   تاريخ التسجيل: ${FormatUtils.formatDateTime(sample.createdAt)}"
            )
            var ly = y + 48f
            detailsLines.forEach { line ->
                drawRtlText(
                    canvas = canvas,
                    text = line,
                    x = margin + 14f,
                    y = ly,
                    width = (contentWidth - 28f).toInt(),
                    textSize = 9.5f,
                    color = Color.parseColor("#334155"),
                    bold = false,
                    typeface = cairoTypeface
                )
                ly += 19f
            }

            y += 144f

            // Images Section
            drawRtlText(
                canvas = canvas,
                text = "الصور الموثقة للحام (الخارجي والداخلي داخل الطوق)",
                x = margin,
                y = y,
                width = contentWidth.toInt(),
                textSize = 12f,
                color = Color.parseColor("#0F1B2A"),
                bold = true,
                typeface = cairoTypeface
            )
            y += 24f

            val gap = 14f
            val imgBoxW = (contentWidth - gap) / 2f
            val imgBoxH = 195f

            val extBmp = imageStorage.loadBitmap(sample.externalImagePath, maxDimension = 900)
            val intBmp = imageStorage.loadBitmap(sample.internalImagePath, maxDimension = 900)

            // Draw right = External (RTL reading order), left = Internal
            val rightBox = RectF(margin + imgBoxW + gap, y, pageWidth - margin, y + imgBoxH)
            val leftBox = RectF(margin, y, margin + imgBoxW, y + imgBoxH)

            drawImageFrame(canvas, rightBox, extBmp, "صورة اللحام الخارجي", cairoTypeface, borderPaint)
            drawImageFrame(canvas, leftBox, intBmp, "صورة اللحام الداخلي (داخل الطوق)", cairoTypeface, borderPaint)

            extBmp?.recycle()
            intBmp?.recycle()

            y += imgBoxH + 22f

            // Notes section
            drawRtlText(
                canvas = canvas,
                text = "ملاحظات الفحص الفني",
                x = margin,
                y = y,
                width = contentWidth.toInt(),
                textSize = 12f,
                color = Color.parseColor("#0F1B2A"),
                bold = true,
                typeface = cairoTypeface
            )
            y += 22f

            val notesRect = RectF(margin, y, pageWidth - margin, y + 72f)
            canvas.drawRoundRect(notesRect, 8f, 8f, cardPaint)
            canvas.drawRoundRect(notesRect, 8f, 8f, borderPaint)
            drawRtlText(
                canvas = canvas,
                text = sample.inspectionNotes.ifBlank { "لا توجد ملاحظات إضافية مسجلة." },
                x = margin + 12f,
                y = y + 10f,
                width = (contentWidth - 24f).toInt(),
                textSize = 9.5f,
                color = Color.parseColor("#1E293B"),
                bold = false,
                typeface = cairoTypeface,
                maxLines = 4
            )
            y += 88f

            // Recent History section
            drawRtlText(
                canvas = canvas,
                text = "سجل الإجراءات والتصحيحات (آخر 4 أحداث)",
                x = margin,
                y = y,
                width = contentWidth.toInt(),
                textSize = 11.5f,
                color = Color.parseColor("#0F1B2A"),
                bold = true,
                typeface = cairoTypeface
            )
            y += 20f

            val recent = history.take(4)
            if (recent.isEmpty()) {
                drawRtlText(
                    canvas = canvas,
                    text = "لا توجد أحداث مسجلة بعد.",
                    x = margin,
                    y = y,
                    width = contentWidth.toInt(),
                    textSize = 9f,
                    color = Color.parseColor("#64748B"),
                    bold = false,
                    typeface = cairoTypeface
                )
                y += 18f
            } else {
                recent.forEach { entry ->
                    drawRtlText(
                        canvas = canvas,
                        text = "• [${FormatUtils.formatDateTime(entry.timestamp)}] ${entry.summary}",
                        x = margin + 4f,
                        y = y,
                        width = (contentWidth - 8f).toInt(),
                        textSize = 8.8f,
                        color = Color.parseColor("#334155"),
                        bold = false,
                        typeface = cairoTypeface,
                        maxLines = 2
                    )
                    y += 20f
                }
            }

            // Safety Disclaimer footer box (always prominent at bottom!)
            val footerTop = pageHeight - 108f
            val warnBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF3C7") }
            val warnBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                color = Color.parseColor("#D97706")
            }
            val warnRect = RectF(margin, footerTop, pageWidth - margin, pageHeight - 30f)
            canvas.drawRoundRect(warnRect, 8f, 8f, warnBg)
            canvas.drawRoundRect(warnRect, 8f, 8f, warnBorder)

            drawRtlText(
                canvas = canvas,
                text = "تنبيه وإخلاء مسؤولية السلامة الفنية",
                x = margin + 12f,
                y = footerTop + 9f,
                width = (contentWidth - 24f).toInt(),
                textSize = 10f,
                color = Color.parseColor("#92400E"),
                bold = true,
                typeface = cairoTypeface
            )
            drawRtlText(
                canvas = canvas,
                text = "هذا التقرير صادر عن أداة مساعدة للفحص البصري فقط، ولا يجوز استخدام تحليل الصور وحده أساساً لاعتماد أو رفض أو تشغيل أسطوانة غاز مسال (LPG). أي اشتباه بوجود لحام غير مصرح به أو إصلاح خارجي يجب إحالته فوراً إلى جهة أو فني فحص مؤهل ومعتمد.",
                x = margin + 12f,
                y = footerTop + 28f,
                width = (contentWidth - 24f).toInt(),
                textSize = 8.6f,
                color = Color.parseColor("#78350F"),
                bold = false,
                typeface = cairoTypeface,
                maxLines = 3
            )

            pdf.finishPage(page)

            val safeCode = sample.cylinderCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(imageStorage.reportsDir, "report_${safeCode}_${FormatUtils.fileTimestamp()}.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()
            file
        }
    }

    private fun drawImageFrame(
        canvas: Canvas,
        box: RectF,
        bitmap: Bitmap?,
        caption: String,
        typeface: Typeface,
        borderPaint: Paint
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
        canvas.drawRoundRect(box, 8f, 8f, bg)

        val imgArea = RectF(box.left + 6f, box.top + 6f, box.right - 6f, box.bottom - 26f)
        if (bitmap != null) {
            // Fit center preserving aspect ratio
            val scale = minOf(imgArea.width() / bitmap.width, imgArea.height() / bitmap.height)
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val left = imgArea.left + (imgArea.width() - drawW) / 2f
            val top = imgArea.top + (imgArea.height() - drawH) / 2f
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), null)
        } else {
            drawRtlText(
                canvas = canvas,
                text = "الصورة غير متوفرة",
                x = imgArea.left,
                y = imgArea.centerY() - 8f,
                width = imgArea.width().toInt(),
                textSize = 9.5f,
                color = Color.parseColor("#64748B"),
                bold = false,
                typeface = typeface,
                align = Layout.Alignment.ALIGN_CENTER
            )
        }

        drawRtlText(
            canvas = canvas,
            text = caption,
            x = box.left + 6f,
            y = box.bottom - 22f,
            width = (box.width() - 12f).toInt(),
            textSize = 9f,
            color = Color.parseColor("#0F1B2A"),
            bold = true,
            typeface = typeface,
            align = Layout.Alignment.ALIGN_CENTER
        )
        canvas.drawRoundRect(box, 8f, 8f, borderPaint)
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        textSize: Float,
        color: Int,
        bold: Boolean,
        typeface: Typeface,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = 2
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(maxLines)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
