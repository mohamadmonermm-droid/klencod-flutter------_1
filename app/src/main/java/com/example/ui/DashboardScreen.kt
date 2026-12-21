package com.example.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DashboardStats
import com.example.data.ModelMetadataEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalWeldColors
import com.example.ui.theme.SteelNavy950
import com.example.util.FormatUtils

private data class GuideItem(
    val title: String,
    val subtitle: String,
    val imageRes: Int,
    val badge: String
)

@Composable
fun DashboardScreen(
    stats: DashboardStats,
    activeModel: ModelMetadataEntity?,
    onRegisterClick: () -> Unit,
    onInspectClick: () -> Unit,
    onSamplesClick: () -> Unit,
    onAiHubClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weldColors = LocalWeldColors.current
    val hasReferences = (stats.manufacturerCount + stats.externalCount) > 0
    val hasValidatedModel = activeModel?.isValidated == true

    val guideItems = listOf(
        GuideItem(
            title = "اللحام الخارجي للمصنع",
            subtitle = "خرزة منتظمة الحواف ومتناسقة التموجات حول المحيط",
            imageRes = R.drawable.img_guide_external_weld,
            badge = "دليل إرشادي"
        ),
        GuideItem(
            title = "فحص اللحام داخل الطوق",
            subtitle = "استخدم إضاءة مساعدة واضحة لإبراز حافة اللحام الداخلية",
            imageRes = R.drawable.img_guide_internal_weld,
            badge = "دليل إرشادي"
        ),
        GuideItem(
            title = "مؤشرات اللحام غير المنتظم",
            subtitle = "تفاوت العرض أو رذاذ اللحام أو التغير اللوني الحراري",
            imageRes = R.drawable.img_guide_irregular_weld,
            badge = "دليل إرشادي"
        )
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Industrial Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SteelNavy950)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_inspection),
                        contentDescription = stringResource(R.string.app_full_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        SteelNavy950.copy(alpha = 0.55f),
                                        SteelNavy950.copy(alpha = 0.78f),
                                        SteelNavy950.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OfflineStatusPill()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "≥ 12.5 كجم",
                                    color = Color.White,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.app_full_title),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "تحليل مساعد للحامات أسطوانات الغاز المنزلي (LPG) وتوثيق العينات المرجعية محلياً",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }
        }

        // Primary Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRegisterClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("dashboard_register_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = weldColors.accentAmber,
                        contentColor = SteelNavy950
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تسجيل عينة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                FilledTonalButton(
                    onClick = onInspectClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("dashboard_inspect_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "فحص بصري",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Honest 3-Stage AI System Status Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAiHubClick() }
                    .testTag("dashboard_ai_status_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "حالة محرك الذكاء الاصطناعي",
                        subtitle = when {
                            hasValidatedModel -> "نموذج TFLite معتمد نشط: ${activeModel?.modelName} (${activeModel?.version})"
                            activeModel != null -> "نموذج TFLite مستورد (غير مختبر على عينات تحقق مستقلة)"
                            hasReferences -> "مقارنة تشابه بصري فقط — بانتظار نموذج مدرّب"
                            else -> "جمع بيانات مرجعية فقط — لا يوجد نموذج مدرّب بعد"
                        },
                        icon = Icons.Filled.Memory
                    )
                    TransparencyBadgeRow(
                        hasReferences = hasReferences,
                        hasValidatedModel = hasValidatedModel
                    )
                }
            }
        }

        // Statistics KPI Grid
        item {
            SectionHeader(
                title = "إحصائيات قاعدة البيانات المحلية",
                subtitle = "تحديث فوري من تخزين Room داخل الجهاز",
                icon = Icons.Filled.Storage
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "إجمالي العينات",
                        value = stats.totalSamples.toString(),
                        subtitle = "سجل موثّق",
                        icon = Icons.Filled.FolderCopy,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = onSamplesClick,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "لحام مصنع مؤكد",
                        value = stats.manufacturerCount.toString(),
                        subtitle = "عينة أصلية",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = weldColors.manufacturer,
                        onClick = onSamplesClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "لحام خارجي مؤكد",
                        value = stats.externalCount.toString(),
                        subtitle = "إصلاح غير أصلي",
                        icon = Icons.Filled.ReportProblem,
                        accentColor = weldColors.external,
                        onClick = onSamplesClick,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "غير مؤكد / للمراجعة",
                        value = stats.uncertainCount.toString(),
                        subtitle = "يتطلب تحققاً",
                        icon = Icons.Filled.HelpOutline,
                        accentColor = weldColors.uncertain,
                        onClick = onSamplesClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Database readiness summary strip
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactStatusMetric(
                        label = "جاهزة للتدريب",
                        value = "${stats.trainingReadyCount}"
                    )
                    CompactStatusMetric(
                        label = "مجموعة تحقق",
                        value = "${stats.validationCount}"
                    )
                    CompactStatusMetric(
                        label = "حجم الصور والبيانات",
                        value = FormatUtils.formatStorageSize(stats.storageUsedBytes)
                    )
                }
            }
        }

        // Visual Inspection Guide (Explicitly labeled illustrative — NOT fake user samples!)
        item {
            SectionHeader(
                title = "الدليل البصري الإرشادي للتصوير",
                subtitle = "صور توضيحية فقط — ليست جزءاً من بيانات قاعدة المستخدم",
                icon = Icons.Outlined.Info
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(guideItems.size) { idx ->
                    val item = guideItems[idx]
                    Card(
                        modifier = Modifier.width(238.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = item.imageRes),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = SteelNavy950.copy(alpha = 0.80f)
                                ) {
                                    Text(
                                        text = item.badge,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Safety Disclaimer
        item {
            SafetyDisclaimerCard()
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CompactStatusMetric(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
