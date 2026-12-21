package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.WeldAnalysisResult
import com.example.data.AnalysisMode
import com.example.data.ModelMetadataEntity
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950
import com.example.util.FormatUtils

@Composable
fun SmartInspectScreen(
    state: PendingInspectionState,
    activeModel: ModelMetadataEntity?,
    referenceCount: Int,
    imageStorage: PrivateImageStorage,
    onExternalSelected: (android.net.Uri) -> Unit,
    onInternalSelected: (android.net.Uri) -> Unit,
    onRunAnalysis: () -> Unit,
    onToggleOverlay: () -> Unit,
    onClear: () -> Unit,
    onSaveAsSample: () -> Unit,
    onOpenSampleDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val weldColors = LocalWeldColors.current
    val hasValidatedModel = activeModel?.isValidated == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Honest Analysis Mode Status Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(
                        title = "تحليل اللحام دون إنترنت",
                        subtitle = when {
                            hasValidatedModel -> "نموذج TFLite معتمد + تحليل هندسي ومقارنة مرجعية"
                            referenceCount > 0 -> "مقارنة تشابه بصري مع $referenceCount عينة مرجعية (دون نموذج مدرّب)"
                            else -> "تحليل جودة الصور ومؤشرات عدم الانتظام فقط (لا توجد مراجع أو نموذج)"
                        },
                        icon = Icons.Filled.Analytics
                    )
                    TransparencyBadgeRow(
                        hasReferences = referenceCount > 0,
                        hasValidatedModel = hasValidatedModel
                    )
                }
            }
        }

        // Photo Inputs
        item {
            ImageCaptureSlot(
                title = "1. صورة اللحام الخارجي",
                subtitle = "التقط صورة قريبة وواضحة لخط اللحام المحيطي الخارجي",
                imageModel = state.externalUri,
                tagPrefix = "inspect_ext",
                imageStorage = imageStorage,
                onImageSelected = onExternalSelected,
                heightDp = 160
            )
        }

        item {
            ImageCaptureSlot(
                title = "2. صورة اللحام الداخلي (داخل الطوق)",
                subtitle = "وجّه الكاميرا داخل طوق الحماية مع إضاءة مساعدة واضحة",
                imageModel = state.internalUri,
                tagPrefix = "inspect_int",
                imageStorage = imageStorage,
                onImageSelected = onInternalSelected,
                heightDp = 160
            )
        }

        // Error message if any
        if (!state.errorMessage.isNullOrBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = weldColors.externalContainer)
                ) {
                    Text(
                        text = state.errorMessage,
                        color = weldColors.external,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Run & Clear buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunAnalysis,
                    enabled = !state.isAnalyzing,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("run_inspection_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = weldColors.accentAmber,
                        contentColor = SteelNavy950
                    )
                ) {
                    if (state.isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = SteelNavy950
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ التحليل...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.Analytics, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تحليل الصورتين الآن", fontWeight = FontWeight.Bold)
                    }
                }
                if (state.externalUri != null || state.internalUri != null || state.result != null) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("clear_inspection_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "إعادة ضبط")
                    }
                }
            }
        }

        // Analysis Result Section
        item {
            AnimatedVisibility(visible = state.result != null) {
                state.result?.let { result ->
                    AnalysisResultPanel(
                        result = result,
                        externalUri = state.externalUri,
                        internalUri = state.internalUri,
                        showOverlay = state.showHeatmapOverlay,
                        onToggleOverlay = onToggleOverlay,
                        onSaveAsSample = onSaveAsSample,
                        onOpenSampleDetail = onOpenSampleDetail
                    )
                }
            }
        }

        item { SafetyDisclaimerCard(compact = true) }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AnalysisResultPanel(
    result: WeldAnalysisResult,
    externalUri: android.net.Uri?,
    internalUri: android.net.Uri?,
    showOverlay: Boolean,
    onToggleOverlay: () -> Unit,
    onSaveAsSample: () -> Unit,
    onOpenSampleDetail: (Long) -> Unit
) {
    val weldColors = LocalWeldColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Result Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(
                1.5.dp,
                when (result.suggestedCategory) {
                    WeldCategory.MANUFACTURER -> weldColors.manufacturer
                    WeldCategory.EXTERNAL -> weldColors.external
                    WeldCategory.UNCERTAIN -> weldColors.uncertain
                }.copy(alpha = 0.65f)
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WeldCategoryBadge(category = result.suggestedCategory)
                    AnalysisModeChip(mode = result.analysisMode)
                }

                Text(
                    text = result.headlineAr,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Quantitative meters (strictly honest labels!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox(
                        label = if (result.analysisMode == AnalysisMode.TRAINED_TFLITE) "ثقة النموذج" else "التشابه المرجعي",
                        value = when {
                            result.confidenceScore != null -> FormatUtils.formatPercent(result.confidenceScore)
                            result.topSimilarityScore != null -> FormatUtils.formatPercent(result.topSimilarityScore)
                            else -> "غير متاح"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "عدم انتظام السطح",
                        value = "${((result.externalAnalysis.anomalies.overallIrregularityPercent + result.internalAnalysis.anomalies.overallIrregularityPercent) / 2.0).toInt()}%",
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "جودة الصور",
                        value = if (result.externalAnalysis.quality.isAcceptable && result.internalAnalysis.quality.isAcceptable) {
                            "جيدة"
                        } else {
                            "منخفضة"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Heatmap toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خريطة المناطق غير المنتظمة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FilterChip(
                        selected = showOverlay,
                        onClick = onToggleOverlay,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (showOverlay) "إظهار الخريطة" else "الصورة الأصلية") },
                        modifier = Modifier.testTag("toggle_heatmap_chip")
                    )
                }

                // Dual comparison preview with optional overlay bitmap
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayImageCard(
                        title = "خارجي (${result.externalAnalysis.anomalies.overallIrregularityPercent.toInt()}%)",
                        overlayBitmap = if (showOverlay) result.externalAnalysis.overlayBitmap else null,
                        originalUri = externalUri,
                        modifier = Modifier.weight(1f)
                    )
                    OverlayImageCard(
                        title = "داخلي (${result.internalAnalysis.anomalies.overallIrregularityPercent.toInt()}%)",
                        overlayBitmap = if (showOverlay) result.internalAnalysis.overlayBitmap else null,
                        originalUri = internalUri,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (showOverlay) {
                    Text(
                        text = "ملاحظة: المربعات الحمراء/العنبرية توضح مناطق ارتفاع تباين الحواف أو الرذاذ أو التغير اللوني فقط.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Explanation bullets
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "التفسير الفني للتحليل:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    result.explanationBulletsAr.forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (bullet.contains("تحذير") || bullet.contains("ضبابية") || bullet.contains("منخفضة")) {
                                    Icons.Filled.Warning
                                } else {
                                    Icons.Filled.CheckCircle
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Button(
                    onClick = onSaveAsSample,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_analyzed_sample_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تسجيل هذه الصورتين كعينة في قاعدة البيانات", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Top Reference Matches (Visual Similarity)
        if (result.topMatches.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "أقرب العينات المرجعية في الجهاز",
                        subtitle = "ترتيب حسب تشابه الخصائص البصرية (Cosine Similarity)"
                    )
                    result.topMatches.forEach { match ->
                        val cat = WeldCategory.fromCode(match.sample.category)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSampleDetail(match.sample.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MonoCodeText(text = match.sample.cylinderCode, fontSize = 13)
                                    WeldCategoryBadge(category = cat, compact = true)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "تشابه إجمالي: ${FormatUtils.formatPercent(match.combinedSimilarity)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "خارجي ${FormatUtils.formatPercent(match.externalSimilarity)} | داخلي ${FormatUtils.formatPercent(match.internalSimilarity)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { match.combinedSimilarity.toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = when (cat) {
                                        WeldCategory.MANUFACTURER -> weldColors.manufacturer
                                        WeldCategory.EXTERNAL -> weldColors.external
                                        WeldCategory.UNCERTAIN -> weldColors.uncertain
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OverlayImageCard(
    title: String,
    overlayBitmap: Bitmap?,
    originalUri: android.net.Uri?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        if (overlayBitmap != null) {
            Image(
                bitmap = overlayBitmap.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (originalUri != null) {
            AsyncImage(
                model = originalUri,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
            shape = RoundedCornerShape(6.dp),
            color = SteelNavy950.copy(alpha = 0.80f)
        ) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
