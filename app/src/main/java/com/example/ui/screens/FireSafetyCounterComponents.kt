package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FireExtinguisher
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FireAlarmFloor
import com.example.data.FireSafetyInventorySummary
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.SecurityNavy

@Composable
fun FireSafetyOverallSummaryCard(
    summary: FireSafetyInventorySummary,
    floors: List<FireAlarmFloor>,
    modifier: Modifier = Modifier
) {
    var showFloorBreakdown by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (showFloorBreakdown) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "fire_summary_breakdown_chevron"
    )
    val hydrantAccent = MaterialTheme.colorScheme.primary

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("fire_safety_overall_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(FireCrimson.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = FireCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Rekap Proteksi Kebakaran Gedung",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Keseluruhan ${summary.floorCount} lantai • ${summary.zoneCount} zona • ${summary.grandTotalAssets} titik",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SafetyKpiTile(
                    label = "APAR",
                    count = summary.totalApar,
                    icon = Icons.Filled.FireExtinguisher,
                    accentColor = FireCrimson,
                    countTestTag = "overall_apar_count",
                    modifier = Modifier.weight(1f)
                )
                SafetyKpiTile(
                    label = "Hidran",
                    count = summary.totalHydrant,
                    icon = Icons.Filled.WaterDrop,
                    accentColor = hydrantAccent,
                    countTestTag = "overall_hydrant_count",
                    modifier = Modifier.weight(1f)
                )
                SafetyKpiTile(
                    label = "Evakuasi",
                    count = summary.totalEvacuationRoutes,
                    icon = Icons.AutoMirrored.Filled.DirectionsRun,
                    accentColor = MedicalTeal,
                    countTestTag = "overall_evacuation_count",
                    modifier = Modifier.weight(1f)
                )
            }

            if (floors.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                TextButton(
                    onClick = { showFloorBreakdown = !showFloorBreakdown },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_floor_recap_button")
                ) {
                    Text(
                        text = if (showFloorBreakdown) {
                            "Sembunyikan Rincian Per Lantai"
                        } else {
                            "Lihat Rincian Per Lantai (${floors.size} Lantai)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }

                AnimatedVisibility(
                    visible = showFloorBreakdown,
                    enter = expandVertically(
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                    exit = shrinkVertically(
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(durationMillis = 140))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Column Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lantai",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1.4f)
                            )
                            Text(
                                text = "APAR",
                                style = MaterialTheme.typography.labelSmall,
                                color = FireCrimson,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.65f)
                            )
                            Text(
                                text = "Hidran",
                                style = MaterialTheme.typography.labelSmall,
                                color = hydrantAccent,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.65f)
                            )
                            Text(
                                text = "Evakuasi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MedicalTeal,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                        }

                        floors.forEach { floor ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("floor_recap_row_${floor.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1.4f)) {
                                        Text(
                                            text = floor.floorName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${floor.zones.size} zona",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = floor.totalAparCount.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = FireCrimson,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(0.65f)
                                            .testTag("recap_floor_apar_${floor.id}")
                                    )
                                    Text(
                                        text = floor.totalHydrantCount.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = hydrantAccent,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(0.65f)
                                            .testTag("recap_floor_hydrant_${floor.id}")
                                    )
                                    Text(
                                        text = floor.totalEvacuationRouteCount.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MedicalTeal,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .testTag("recap_floor_evac_${floor.id}")
                                    )
                                }
                            }
                        }

                        // Grand Total Footer Row
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SecurityNavy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TOTAL GEDUNG",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1.4f)
                                )
                                Text(
                                    text = summary.totalApar.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFCA5A5),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.65f)
                                )
                                Text(
                                    text = summary.totalHydrant.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF93C5FD),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.65f)
                                )
                                Text(
                                    text = summary.totalEvacuationRoutes.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF5EEAD4),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.75f)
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
private fun SafetyKpiTile(
    label: String,
    count: Long,
    icon: ImageVector,
    accentColor: Color,
    countTestTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.10f),
        modifier = modifier.border(
            width = 1.dp,
            color = accentColor.copy(alpha = 0.24f),
            shape = RoundedCornerShape(14.dp)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                modifier = Modifier.testTag(countTestTag)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafetyCounterBadgesRow(
    aparCount: Long,
    hydrantCount: Long,
    evacuationRouteCount: Long,
    onDarkSurface: Boolean = false,
    tagPrefix: String = "",
    modifier: Modifier = Modifier
) {
    val hydrantAccent = MaterialTheme.colorScheme.primary
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SafetyCountBadge(
            label = "APAR",
            count = aparCount,
            icon = Icons.Filled.FireExtinguisher,
            accentColor = if (onDarkSurface) Color(0xFFFDE68A) else FireCrimson,
            onDarkSurface = onDarkSurface,
            badgeTag = if (tagPrefix.isNotBlank()) "${tagPrefix}_apar_badge" else ""
        )
        SafetyCountBadge(
            label = "Hidran",
            count = hydrantCount,
            icon = Icons.Filled.WaterDrop,
            accentColor = if (onDarkSurface) Color(0xFFBAE6FD) else hydrantAccent,
            onDarkSurface = onDarkSurface,
            badgeTag = if (tagPrefix.isNotBlank()) "${tagPrefix}_hydrant_badge" else ""
        )
        SafetyCountBadge(
            label = "Evakuasi",
            count = evacuationRouteCount,
            icon = Icons.AutoMirrored.Filled.DirectionsRun,
            accentColor = if (onDarkSurface) Color(0xFF99F6E4) else MedicalTeal,
            onDarkSurface = onDarkSurface,
            badgeTag = if (tagPrefix.isNotBlank()) "${tagPrefix}_evac_badge" else ""
        )
    }
}

@Composable
private fun SafetyCountBadge(
    label: String,
    count: Long,
    icon: ImageVector,
    accentColor: Color,
    onDarkSurface: Boolean,
    badgeTag: String
) {
    val containerColor = if (onDarkSurface) {
        Color.Black.copy(alpha = 0.24f)
    } else {
        accentColor.copy(alpha = 0.12f)
    }
    val textColor = if (onDarkSurface) Color.White else accentColor
    val tagModifier = if (badgeTag.isNotBlank()) Modifier.testTag(badgeTag) else Modifier

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$label: $count",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = tagModifier
            )
        }
    }
}

@Composable
fun SafetyCounterStepperField(
    label: String,
    value: Long,
    accentColor: Color,
    icon: ImageVector,
    tagPrefix: String,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = 0.25f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onValueChange((value - 1L).coerceIn(0L, 999L)) },
                    enabled = value > 0L,
                    modifier = Modifier.testTag("${tagPrefix}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Kurangi $label",
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .width(84.dp)
                        .height(40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    ) {
                        BasicTextField(
                            value = value.toString(),
                            onValueChange = { raw ->
                                val digitsOnly = raw.filter { it.isDigit() }
                                val parsed = digitsOnly.toLongOrNull() ?: 0L
                                onValueChange(parsed.coerceIn(0L, 999L))
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(accentColor),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${tagPrefix}_input")
                        )
                    }
                }

                IconButton(
                    onClick = { onValueChange((value + 1L).coerceIn(0L, 999L)) },
                    enabled = value < 999L,
                    modifier = Modifier.testTag("${tagPrefix}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Tambah $label",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
