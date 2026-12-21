package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DashboardStats
import com.example.data.ModelMetadataEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950
import com.example.util.FormatUtils

@Composable
fun AiHubScreen(
    stats: DashboardStats,
    activeModel: ModelMetadataEntity?,
    allModels: List<ModelMetadataEntity>,
    isBusy: Boolean,
    onExportDataset: (Uri) -> Unit,
    onImportModel: (
        uri: Uri,
        name: String,
        version: String,
        trainCount: Int,
        valCount: Int,
        valAccuracyPercent: Double,
        isValidated: Boolean,
        notes: String
    ) -> Unit,
    onRemoveModel: (ModelMetadataEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val weldColors = LocalWeldColors.current
    var pendingModelUri by remember { mutableStateOf<Uri?>(null) }

    val datasetExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportDataset(uri)
        }
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingModelUri = uri
        }
    }

    val hasReferences = (stats.manufacturerCount + stats.externalCount) > 0
    val hasValidatedModel = activeModel?.isValidated == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Honest 3-stage AI Pipeline Card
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
                    SectionHeader(
                        title = "مسار التعلم المستمر والذكاء الاصطناعي",
                        subtitle = "يفصل التطبيق بوضوح بين جمع البيانات والتشابه البصري والذكاء المدرّب",
                        icon = Icons.Filled.Memory
                    )
                    TransparencyBadgeRow(
                        hasReferences = hasReferences,
                        hasValidatedModel = hasValidatedModel
                    )
                    StageExplanationRow(
                        step = "1",
                        title = "جمع البيانات المرجعية",
                        detail = "حفظ صور اللحام الخارجي والداخلي مع تصنيف موثّق ومصدر تحقق محلياً."
                    )
                    StageExplanationRow(
                        step = "2",
                        title = "مقارنة التشابه البصري",
                        detail = "تحليل هندسي ولوني (Cosine Similarity) أمام العينات المرجعية دون ادّعاء تدريب."
                    )
                    StageExplanationRow(
                        step = "3",
                        title = "تصنيف نموذج TensorFlow Lite",
                        detail = "يُفعّل فقط بعد استيراد نموذج .tflite مختبر ومعتمد على عينات تحقق مستقلة."
                    )
                }
            }
        }

        // Active Model Status Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (hasValidatedModel) weldColors.manufacturer.copy(alpha = 0.6f)
                    else weldColors.uncertain.copy(alpha = 0.5f)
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
                        Text(
                            text = "نموذج TensorFlow Lite النشط",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasValidatedModel) weldColors.manufacturerContainer else weldColors.uncertainContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasValidatedModel) Icons.Filled.Verified else Icons.Filled.Pending,
                                    contentDescription = null,
                                    tint = if (hasValidatedModel) weldColors.manufacturer else weldColors.uncertain,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (hasValidatedModel) "معتمد ومختبر" else "غير مدرّب / بانتظار نموذج",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasValidatedModel) weldColors.manufacturer else weldColors.uncertain
                                )
                            }
                        }
                    }

                    if (activeModel == null) {
                        Text(
                            text = "لا يوجد نموذج ذكاء اصطناعي مدرّب محمّل على الجهاز حالياً. يعمل التطبيق بوضع جمع البيانات ومقارنة التشابه البصري فقط ولا يصنّف أي عينة غير مؤكدة كمؤكدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ModelSpecRow("الاسم والإصدار", "${activeModel.modelName} (${activeModel.version})")
                        ModelSpecRow("البصمة (SHA-256)", activeModel.sha256Hash)
                        ModelSpecRow("أبعاد الإدخال", "[1, ${activeModel.inputHeight}, ${activeModel.inputWidth}, 3]")
                        ModelSpecRow("عدد الفئات", "${activeModel.numClasses} فئات")
                        ModelSpecRow("عينات التدريب / التحقق", "${activeModel.trainingSampleCount} / ${activeModel.validationSampleCount}")
                        ModelSpecRow("دقة التحقق المستقل", FormatUtils.formatPercent(activeModel.validationAccuracy))
                        if (activeModel.notes.isNotBlank()) {
                            Text(
                                text = activeModel.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_tflite_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = weldColors.accentAmber,
                                contentColor = SteelNavy950
                            )
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("استيراد .tflite", fontWeight = FontWeight.Bold)
                        }
                        if (activeModel != null) {
                            OutlinedButton(
                                onClick = { onRemoveModel(activeModel) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("remove_tflite_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "إزالة النموذج", tint = weldColors.external)
                            }
                        }
                    }
                }
            }
        }

        // Dataset Readiness & Export Card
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
                    SectionHeader(
                        title = "جاهزية مجموعة بيانات التدريب",
                        subtitle = "تُصدّر الصور في مجلدات train/ و validation/ مع ملف manifest.csv",
                        icon = Icons.Filled.Dataset
                    )

                    val total = stats.totalSamples.coerceAtLeast(1)
                    DistributionBar(
                        label = "لحام مصنع مؤكد (${stats.manufacturerCount})",
                        fraction = stats.manufacturerCount.toFloat() / total,
                        color = weldColors.manufacturer
                    )
                    DistributionBar(
                        label = "لحام خارجي مؤكد (${stats.externalCount})",
                        fraction = stats.externalCount.toFloat() / total,
                        color = weldColors.external
                    )
                    DistributionBar(
                        label = "غير متحقق / مراجعة (${stats.uncertainCount})",
                        fraction = stats.uncertainCount.toFloat() / total,
                        color = weldColors.uncertain
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "مجموعة تدريب: ${stats.trainingReadyCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "مجموعة تحقق مستقلة: ${stats.validationCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            datasetExportLauncher.launch("weld_dataset_${FormatUtils.fileTimestamp()}.zip")
                        },
                        enabled = !isBusy && stats.totalSamples > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_dataset_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (stats.totalSamples > 0) "تصدير حزمة التدريب (ZIP)" else "سجّل عينات أولاً لتصديرها",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Imported Model History
        if (allModels.size > 1) {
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
                        Text(
                            text = "سجل النماذج المستوردة سابقاً",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        allModels.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${m.modelName} (${m.version})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (m.isActive) "نشط حالياً" else FormatUtils.formatDateOnly(m.importedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.isActive) weldColors.manufacturer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!m.isActive) {
                                    IconButton(onClick = { onRemoveModel(m) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف النموذج", tint = weldColors.external)
                                    }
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

    pendingModelUri?.let { uri ->
        ImportModelMetadataDialog(
            onDismiss = { pendingModelUri = null },
            onConfirm = { name, version, trainCount, valCount, valAcc, isValidated, notes ->
                pendingModelUri = null
                onImportModel(uri, name, version, trainCount, valCount, valAcc, isValidated, notes)
            }
        )
    }
}

@Composable
private fun ImportModelMetadataDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, Int, Double, Boolean, String) -> Unit
) {
    var name by remember { mutableStateOf("WeldNet-MobileNet") }
    var version by remember { mutableStateOf("v1.0") }
    var trainCountText by remember { mutableStateOf("0") }
    var valCountText by remember { mutableStateOf("0") }
    var valAccText by remember { mutableStateOf("0") }
    var confirmedValidated by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بيانات نموذج TensorFlow Lite", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم النموذج") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("رقم الإصدار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = trainCountText,
                        onValueChange = { trainCountText = it },
                        label = { Text("عينات التدريب") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = valCountText,
                        onValueChange = { valCountText = it },
                        label = { Text("عينات التحقق") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = valAccText,
                    onValueChange = { valAccText = it },
                    label = { Text("دقة التحقق المستقل (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات التدريب والاختبار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = confirmedValidated,
                        onCheckedChange = { confirmedValidated = it }
                    )
                    Text(
                        text = "أؤكد أن النموذج اختُبر على عينات مستقلة (≥ 10 عينات تحقق).",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name,
                        version,
                        trainCountText.toIntOrNull() ?: 0,
                        valCountText.toIntOrNull() ?: 0,
                        valAccText.toDoubleOrNull() ?: 0.0,
                        confirmedValidated,
                        notes
                    )
                }
            ) {
                Text("فحص واستيراد")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun StageExplanationRow(step: String, title: String, detail: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = step,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModelSpecRow(label: String, value: String) {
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
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DistributionBar(
    label: String,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}
