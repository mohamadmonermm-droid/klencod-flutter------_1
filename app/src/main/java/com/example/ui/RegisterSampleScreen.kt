package com.example.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DatasetSplit
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterSampleScreen(
    existingSample: WeldSampleEntity?,
    prefillExternalPath: String?,
    prefillInternalPath: String?,
    prefillCategory: WeldCategory,
    defaultInspectorName: String,
    defaultVerificationSource: String,
    imageStorage: PrivateImageStorage,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        existingSampleId: Long?,
        code: String,
        capacityKg: Double,
        extExistingPath: String?,
        extNewUri: Uri?,
        intExistingPath: String?,
        intNewUri: Uri?,
        category: WeldCategory,
        datasetSplit: DatasetSplit,
        source: String,
        inspector: String,
        notes: String
    ) -> Unit
) {
    val isEditing = existingSample != null
    val weldColors = LocalWeldColors.current

    var cylinderCode by remember(existingSample?.id) {
        mutableStateOf(existingSample?.cylinderCode.orEmpty())
    }
    var capacityText by remember(existingSample?.id) {
        mutableStateOf(
            existingSample?.capacityKg?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            } ?: "12.5"
        )
    }
    var selectedCategory by remember(existingSample?.id, prefillCategory) {
        mutableStateOf(
            existingSample?.let { WeldCategory.fromCode(it.category) } ?: prefillCategory
        )
    }
    var selectedSplit by remember(existingSample?.id) {
        mutableStateOf(
            existingSample?.let { DatasetSplit.fromCode(it.datasetSplit) } ?: DatasetSplit.TRAINING
        )
    }
    var verificationSource by remember(existingSample?.id, defaultVerificationSource) {
        mutableStateOf(existingSample?.verificationSource?.ifBlank { defaultVerificationSource } ?: defaultVerificationSource)
    }
    var inspectorName by remember(existingSample?.id, defaultInspectorName) {
        mutableStateOf(existingSample?.inspectorName?.ifBlank { defaultInspectorName } ?: defaultInspectorName)
    }
    var inspectionNotes by remember(existingSample?.id) {
        mutableStateOf(existingSample?.inspectionNotes.orEmpty())
    }

    var extExistingPath by remember(existingSample?.id, prefillExternalPath) {
        mutableStateOf(existingSample?.externalImagePath ?: prefillExternalPath)
    }
    var intExistingPath by remember(existingSample?.id, prefillInternalPath) {
        mutableStateOf(existingSample?.internalImagePath ?: prefillInternalPath)
    }
    var extNewUri by remember { mutableStateOf<Uri?>(null) }
    var intNewUri by remember { mutableStateOf<Uri?>(null) }

    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedCategory) {
        // Uncertain samples shouldn't automatically enter the training split without review
        if (selectedCategory == WeldCategory.UNCERTAIN && !isEditing) {
            selectedSplit = DatasetSplit.PENDING_REVIEW
        }
    }

    val quickCapacities = listOf("12.5", "15", "25", "45", "50")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "تعديل العينة المرجعية" else "تسجيل عينة مرجعية جديدة",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("register_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!validationError.isNullOrBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = weldColors.externalContainer)
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            color = weldColors.external,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Cylinder Identity Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "بيانات الأسطوانة الأساسية",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = cylinderCode,
                            onValueChange = {
                                cylinderCode = it
                                validationError = null
                            },
                            label = { Text("الرمز التعريفي الفريد للأسطوانة *") },
                            placeholder = { Text("مثال: LPG-2026-0041") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cylinder_code_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = capacityText,
                            onValueChange = {
                                capacityText = it
                                validationError = null
                            },
                            label = { Text("سعة الأسطوانة بالكيلوجرام (12.5 كجم فأكثر) *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cylinder_capacity_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickCapacities.forEach { cap ->
                                FilterChip(
                                    selected = capacityText == cap,
                                    onClick = {
                                        capacityText = cap
                                        validationError = null
                                    },
                                    label = { Text("$cap كجم") }
                                )
                            }
                        }
                    }
                }
            }

            // Dual Weld Photo Inputs
            item {
                val extDisplay: Any? = extNewUri ?: extExistingPath?.let { imageStorage.resolveImageFile(it) }
                ImageCaptureSlot(
                    title = "صورة اللحام الخارجي *",
                    subtitle = "التقط محيط اللحام الخارجي بوضوح دون انعكاس ضوئي",
                    imageModel = extDisplay,
                    tagPrefix = "reg_ext",
                    imageStorage = imageStorage,
                    onImageSelected = { uri ->
                        extNewUri = uri
                        validationError = null
                    },
                    heightDp = 165
                )
            }

            item {
                val intDisplay: Any? = intNewUri ?: intExistingPath?.let { imageStorage.resolveImageFile(it) }
                ImageCaptureSlot(
                    title = "صورة اللحام الداخلي (داخل الطوق) *",
                    subtitle = "صوّر حافة اللحام الداخلية أسفل طوق الحماية مع إضاءة جيدة",
                    imageModel = intDisplay,
                    tagPrefix = "reg_int",
                    imageStorage = imageStorage,
                    onImageSelected = { uri ->
                        intNewUri = uri
                        validationError = null
                    },
                    heightDp = 165
                )
            }

            // Category Selector
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "التصنيف الموثق للعينة *",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        CategoryChoiceCard(
                            category = WeldCategory.MANUFACTURER,
                            description = "لحام أصلي معتمد من خط تصنيع الأسطوانة",
                            selected = selectedCategory == WeldCategory.MANUFACTURER,
                            onClick = { selectedCategory = WeldCategory.MANUFACTURER }
                        )
                        CategoryChoiceCard(
                            category = WeldCategory.EXTERNAL,
                            description = "لحام خارجي أو إصلاح غير مصرح به تم تأكيده",
                            selected = selectedCategory == WeldCategory.EXTERNAL,
                            onClick = { selectedCategory = WeldCategory.EXTERNAL }
                        )
                        CategoryChoiceCard(
                            category = WeldCategory.UNCERTAIN,
                            description = "غير متحقق — تبقى قيد المراجعة ولا تُستخدم كمرجع حاسم",
                            selected = selectedCategory == WeldCategory.UNCERTAIN,
                            onClick = { selectedCategory = WeldCategory.UNCERTAIN }
                        )
                    }
                }
            }

            // Dataset split & verification details
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "التوثيق ومجموعة التدريب",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DatasetSplit.entries.forEach { split ->
                                FilterChip(
                                    selected = selectedSplit == split,
                                    onClick = { selectedSplit = split },
                                    label = { Text(split.labelAr) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = verificationSource,
                            onValueChange = { verificationSource = it },
                            label = { Text("مصدر التحقق") },
                            placeholder = { Text("مثال: مصنع معتمد / مختبر فحص / مفتش ميداني") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_source_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = inspectorName,
                            onValueChange = { inspectorName = it },
                            label = { Text("اسم المفتش / المراجع") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inspector_name_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = inspectionNotes,
                            onValueChange = { inspectionNotes = it },
                            label = { Text("ملاحظات الفحص الفني") },
                            placeholder = { Text("سجّل أي ملاحظات بصرية حول الخرزة أو الطلاء أو آثار الحرارة...") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inspection_notes_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val cap = capacityText.replace(',', '.').toDoubleOrNull()
                        when {
                            cylinderCode.isBlank() -> validationError = "يرجى إدخال الرمز التعريفي الفريد للأسطوانة."
                            cap == null || cap < 12.5 -> validationError = "يجب أن تكون سعة الأسطوانة 12.5 كجم أو أكثر."
                            (extNewUri == null && extExistingPath.isNullOrBlank()) ||
                                (intNewUri == null && intExistingPath.isNullOrBlank()) -> {
                                validationError = "يرجى إرفاق صورتي اللحام الخارجي والداخلي معاً."
                            }
                            else -> {
                                validationError = null
                                onSave(
                                    existingSample?.id,
                                    cylinderCode,
                                    cap,
                                    extExistingPath,
                                    extNewUri,
                                    intExistingPath,
                                    intNewUri,
                                    selectedCategory,
                                    selectedSplit,
                                    verificationSource,
                                    inspectorName,
                                    inspectionNotes
                                )
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_sample_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = weldColors.accentAmber,
                        contentColor = SteelNavy950
                    )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = SteelNavy950
                        )
                    } else {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEditing) "حفظ التعديلات" else "حفظ العينة المرجعية",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item { SafetyDisclaimerCard(compact = true) }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun CategoryChoiceCard(
    category: WeldCategory,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val weldColors = LocalWeldColors.current
    val (accent, container, icon) = when (category) {
        WeldCategory.MANUFACTURER -> Triple(weldColors.manufacturer, weldColors.manufacturerContainer, Icons.Filled.CheckCircle)
        WeldCategory.EXTERNAL -> Triple(weldColors.external, weldColors.externalContainer, Icons.Filled.ReportProblem)
        WeldCategory.UNCERTAIN -> Triple(weldColors.uncertain, weldColors.uncertainContainer, Icons.Filled.HelpOutline)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("category_choice_${category.code}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) container else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.labelAr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
