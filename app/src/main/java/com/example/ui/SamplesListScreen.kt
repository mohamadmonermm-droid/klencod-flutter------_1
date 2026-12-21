package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DatasetSplit
import com.example.data.PrivateImageStorage
import com.example.data.WeldCategory
import com.example.data.WeldSampleEntity
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950
import com.example.util.FormatUtils

@Composable
fun SamplesListScreen(
    samples: List<WeldSampleEntity>,
    searchQuery: String,
    selectedFilter: WeldCategory?,
    imageStorage: PrivateImageStorage,
    onSearchChange: (String) -> Unit,
    onFilterChange: (WeldCategory?) -> Unit,
    onSampleClick: (Long) -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weldColors = LocalWeldColors.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("ابحث بالرمز التعريفي أو الملاحظات أو المصدر...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("samples_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { onFilterChange(null) },
                        label = { Text("الكل") },
                        modifier = Modifier.testTag("filter_all")
                    )
                    FilterChip(
                        selected = selectedFilter == WeldCategory.MANUFACTURER,
                        onClick = { onFilterChange(WeldCategory.MANUFACTURER) },
                        label = { Text(WeldCategory.MANUFACTURER.shortLabelAr) },
                        modifier = Modifier.testTag("filter_manufacturer")
                    )
                    FilterChip(
                        selected = selectedFilter == WeldCategory.EXTERNAL,
                        onClick = { onFilterChange(WeldCategory.EXTERNAL) },
                        label = { Text(WeldCategory.EXTERNAL.shortLabelAr) },
                        modifier = Modifier.testTag("filter_external")
                    )
                    FilterChip(
                        selected = selectedFilter == WeldCategory.UNCERTAIN,
                        onClick = { onFilterChange(WeldCategory.UNCERTAIN) },
                        label = { Text(WeldCategory.UNCERTAIN.shortLabelAr) },
                        modifier = Modifier.testTag("filter_uncertain")
                    )
                }
            }

            if (samples.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    IndustrialEmptyState(
                        icon = Icons.Filled.Inventory2,
                        title = if (searchQuery.isBlank() && selectedFilter == null) {
                            "قاعدة العينات فارغة حالياً"
                        } else {
                            "لا توجد عينات مطابقة للبحث"
                        },
                        message = if (searchQuery.isBlank() && selectedFilter == null) {
                            "سجّل أول أسطوانة مرجعية بإرفاق صورتي اللحام الخارجي والداخلي لبناء قاعدة البيانات المحلية ومجموعة التدريب."
                        } else {
                            "جرّب تغيير كلمة البحث أو اختيار تصنيف آخر."
                        },
                        actionContent = if (searchQuery.isBlank() && selectedFilter == null) {
                            {
                                Button(
                                    onClick = onRegisterClick,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = weldColors.accentAmber,
                                        contentColor = SteelNavy950
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_register_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تسجيل عينة مرجعية", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(samples, key = { it.id }) { sample ->
                        SampleListCard(
                            sample = sample,
                            imageStorage = imageStorage,
                            onClick = { onSampleClick(sample.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onRegisterClick,
            containerColor = weldColors.accentAmber,
            contentColor = SteelNavy950,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomStart) // RTL: Bottom-left feels natural for FAB
                .padding(16.dp)
                .testTag("samples_fab_register")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "تسجيل عينة جديدة"
            )
        }
    }
}

@Composable
private fun SampleListCard(
    sample: WeldSampleEntity,
    imageStorage: PrivateImageStorage,
    onClick: () -> Unit
) {
    val category = WeldCategory.fromCode(sample.category)
    val split = DatasetSplit.fromCode(sample.datasetSplit)
    val extFile = imageStorage.resolveImageFile(sample.externalImagePath)
    val intFile = imageStorage.resolveImageFile(sample.internalImagePath)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("sample_card_${sample.cylinderCode}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MonoCodeText(
                        text = sample.cylinderCode,
                        fontSize = 15
                    )
                    Text(
                        text = "${FormatUtils.formatCapacityKg(sample.capacityKg)} • ${FormatUtils.formatDateOnly(sample.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                WeldCategoryBadge(category = category, compact = true)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SampleThumbnail(
                    file = extFile,
                    label = "خارجي",
                    modifier = Modifier.weight(1f)
                )
                SampleThumbnail(
                    file = intFile,
                    label = "داخلي",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sample.verificationSource.ifBlank { "مصدر غير محدد" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = split.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SampleThumbnail(
    file: java.io.File?,
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(88.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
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
                .padding(6.dp),
            shape = RoundedCornerShape(6.dp),
            color = SteelNavy950.copy(alpha = 0.78f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
