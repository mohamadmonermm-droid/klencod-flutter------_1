package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.ai.WeldAnalysisResult
import com.example.data.AnalysisMode
import com.example.data.DatasetSplit
import com.example.data.InspectionHistoryEntity
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SampleDetailScreen(
    sample: WeldSampleEntity?,
    history: List<InspectionHistoryEntity>,
    defaultInspectorName: String,
    imageStorage: PrivateImageStorage,
    isBusy: Boolean,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (WeldSampleEntity) -> Unit,
    onCorrectClassification: (WeldSampleEntity, WeldCategory, DatasetSplit, String, String, String) -> Unit,
    onReanalyze: (WeldSampleEntity, (WeldAnalysisResult) -> Unit) -> Unit,
    onExportPdf: (WeldSampleEntity, List<InspectionHistoryEntity>, (File) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val weldColors = LocalWeldColors.current

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var latestAnalysis by remember { mutableStateOf<WeldAnalysisResult?>(null) }
    var previewImageFile by remember { mutableStateOf<File?>(null) }
    var pendingSavePdfFile by remember { mutableStateOf<File?>(null) }
    var readyPdfFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val srcFile = pendingSavePdfFile
        if (destUri != null && srcFile != null && srcFile.exists()) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(srcFile).use { input -> input.copyTo(out) }
                    }
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "تم حفظ ملف PDF في الموقع المختار.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun sharePdfFile(file: File) {
        val uri = imageStorage.getFileProviderUri(file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "تقرير فحص لحام - ${sample?.cylinderCode.orEmpty()}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة تقرير PDF"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (sample != null) {
                        MonoCodeText(text = sample.cylinderCode, fontSize = 17)
                    } else {
                        Text("تفاصيل العينة")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (sample != null) {
                        IconButton(
                            onClick = { onEdit(sample.id) },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = weldColors.external)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (sample == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("العينة غير موجودة أو تم حذفها.")
            }
            return@Scaffold
        }

        val category = WeldCategory.fromCode(sample.category)
        val split = DatasetSplit.fromCode(sample.datasetSplit)
        val analysisMode = AnalysisMode.fromCode(sample.analysisMode)
        val extFile = imageStorage.resolveImageFile(sample.externalImagePath)
        val intFile = imageStorage.resolveImageFile(sample.internalImagePath)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Status & Metadata Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            WeldCategoryBadge(category = category)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = split.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        AnalysisModeChip(mode = analysisMode)

                        MetaRow("السعة الاسمية", FormatUtils.formatCapacityKg(sample.capacityKg))
                        MetaRow("مصدر التحقق", sample.verificationSource.ifBlank { "غير محدد" })
                        MetaRow("المفتش / المراجع", sample.inspectorName.ifBlank { "غير محدد" })
                        MetaRow("تاريخ التسجيل", FormatUtils.formatDateTime(sample.createdAt))
                        MetaRow("آخر تحديث", FormatUtils.formatDateTime(sample.updatedAt))
                        if (sample.aiConfidenceScore != null) {
                            MetaRow("ثقة نموذج TFLite", FormatUtils.formatPercent(sample.aiConfidenceScore))
                        }
                        if (sample.visualSimilarityScore != null) {
                            MetaRow("التشابه المرجعي البصري", FormatUtils.formatPercent(sample.visualSimilarityScore))
                        }
                        if (sample.irregularityScore != null) {
                            MetaRow("مؤشر عدم الانتظام السطحي", "${sample.irregularityScore.toInt()}%")
                        }
                    }
                }
            }

            // Dual Full Images
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailPhotoCard(
                        label = "اللحام الخارجي",
                        file = extFile,
                        onClick = { if (extFile?.exists() == true) previewImageFile = extFile },
                        modifier = Modifier.weight(1f)
                    )
                    DetailPhotoCard(
                        label = "اللحام الداخلي",
                        file = intFile,
                        onClick = { if (intFile?.exists() == true) previewImageFile = intFile },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Inspection Notes
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ملاحظات الفحص الفني",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = sample.inspectionNotes.ifBlank { "لا توجد ملاحظات مسجلة." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Action Controls (PDF, Re-analyze, Authorized Correction)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onExportPdf(sample, history) { file ->
                                    readyPdfFile = file
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_pdf_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = weldColors.accentAmber,
                                contentColor = SteelNavy950
                            )
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تقرير PDF", fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = {
                                onReanalyze(sample) { res ->
                                    latestAnalysis = res
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("reanalyze_sample_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحليل الصور", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { showCorrectionDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("correct_classification_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصحيح التصنيف (مراجع معتمد)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Latest PDF Ready Card
            readyPdfFile?.let { file ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = weldColors.manufacturerContainer),
                        border = BorderStroke(1.dp, weldColors.manufacturer.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "تقرير PDF جاهز: ${file.name}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = weldColors.manufacturer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { sharePdfFile(file) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("مشاركة / فتح")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingSavePdfFile = file
                                        savePdfLauncher.launch(file.name)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("حفظ في الجهاز")
                                }
                            }
                        }
                    }
                }
            }

            // Inline Re-analysis Heatmap Overlay Result
            latestAnalysis?.let { result ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "نتيجة إعادة التحليل",
                                subtitle = result.headlineAr,
                                icon = Icons.Filled.Analytics
                            )
                            AnalysisModeChip(mode = result.analysisMode)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                result.externalAnalysis.overlayBitmap?.let { bmp ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "خريطة الخارجي",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                result.internalAnalysis.overlayBitmap?.let { bmp ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "خريطة الداخلي",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                            result.explanationBulletsAr.forEach { b ->
                                Text("• $b", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // Sample Audit History Trail
            item {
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
                            title = "سجل تاريخ هذه العينة",
                            icon = Icons.Filled.History
                        )
                        if (history.isEmpty()) {
                            Text(
                                text = "لا توجد أحداث إضافية مسجلة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            history.forEach { entry ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = entry.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (entry.reason.isNotBlank()) {
                                            Text(
                                                text = "السبب / المصدر: ${entry.reason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = FormatUtils.formatDateTime(entry.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { SafetyDisclaimerCard(compact = true) }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirm && sample != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف العينة نهائياً؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف سجل الأسطوانة (${sample.cylinderCode}) وصورها المحفوظة داخل الجهاز بشكل نهائي.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(sample)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = weldColors.external)
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Authorized Classification Correction Dialog
    if (showCorrectionDialog && sample != null) {
        CorrectionDialog(
            currentCategory = WeldCategory.fromCode(sample.category),
            currentSplit = DatasetSplit.fromCode(sample.datasetSplit),
            defaultReviewer = defaultInspectorName,
            defaultSource = sample.verificationSource,
            onDismiss = { showCorrectionDialog = false },
            onConfirm = { newCat, newSplit, reviewer, source, reason ->
                showCorrectionDialog = false
                onCorrectClassification(sample, newCat, newSplit, reviewer, source, reason)
            }
        )
    }

    // Full-screen Image Preview Dialog
    previewImageFile?.let { file ->
        Dialog(onDismissRequest = { previewImageFile = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SteelNavy950
            ) {
                Box(modifier = Modifier.padding(8.dp)) {
                    AsyncImage(
                        model = file,
                        contentDescription = "معاينة الصورة",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    IconButton(
                        onClick = { previewImageFile = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(SteelNavy950.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CorrectionDialog(
    currentCategory: WeldCategory,
    currentSplit: DatasetSplit,
    defaultReviewer: String,
    defaultSource: String,
    onDismiss: () -> Unit,
    onConfirm: (WeldCategory, DatasetSplit, String, String, String) -> Unit
) {
    var selectedCat by remember { mutableStateOf(currentCategory) }
    var selectedSplit by remember { mutableStateOf(currentSplit) }
    var reviewer by remember { mutableStateOf(defaultReviewer) }
    var source by remember { mutableStateOf(defaultSource) }
    var reason by remember { mutableStateOf("") }
    var authorized by remember { mutableStateOf(false) }

    val canSubmit = reviewer.isNotBlank() && reason.isNotBlank() && authorized

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصحيح تصنيف العينة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("اختر التصنيف المعتمد الجديد:", style = MaterialTheme.typography.labelMedium)
                WeldCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(cat.labelAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reviewer,
                    onValueChange = { reviewer = it },
                    label = { Text("اسم المراجع المخوّل *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("مصدر التحقق") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب التصحيح (إلزامي للسجل) *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { authorized = !authorized }
                ) {
                    Checkbox(checked = authorized, onCheckedChange = { authorized = it })
                    Text(
                        text = "أؤكد أنني مراجع مخوّل بتعديل التصنيف الفني.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCat, selectedSplit, reviewer, source, reason) },
                enabled = canSubmit
            ) {
                Text("اعتماد التصحيح")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DetailPhotoCard(
    label: String,
    file: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(168.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (file != null && file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = SteelNavy950.copy(alpha = 0.82f)
            ) {
                Text(
                    text = "$label (اضغط للتكبير)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
