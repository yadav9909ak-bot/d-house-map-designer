package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.geometry.SpacePlanReport
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.ui.theme.BlueprintCobalt
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.StructuralEmerald
import com.example.ui.theme.WarmAmber

/**
 * Displays the live Intelligent Automatic House Space Planning report:
 * - Auto-calculated bedroom count & room mix (no manual room count required)
 * - Total Built-Up Area, Net Carpet Area, Remaining Open/Setback Area, Wall Thickness Deduction
 * - Architectural explanation of why more bedrooms cannot fit when area is limited
 * - Every room's exact width × length (ft) and area (sq.ft)
 * - Regenerate & Mirror Layout controls
 */
@Composable
fun SmartSpacePlanCard(
    report: SpacePlanReport,
    language: AppLanguage,
    onRegenerate: () -> Unit,
    onFlipOrientation: () -> Unit,
    onOpen2DPlan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .testTag("smart_space_plan_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Title + Auto Plan Tier Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = StructuralEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = AppStrings.tr(language, "Smart Space Planner", "स्मार्ट स्पेस प्लानर"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = StructuralEmerald,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("space_plan_tier_badge")
                ) {
                    Text(
                        text = if (language == AppLanguage.HI) report.planBadgeHi else report.planBadgeEn,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 2x2 Area Breakdown Metrics (Built-Up, Open/Setback, Net Carpet, Wall Allowance)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AreaMetricBox(
                    label = AppStrings.tr(language, "Built-Up Area", "बिल्ट-अप एरिया"),
                    value = "${"%.0f".format(report.builtUpAreaSqFt)} sq.ft",
                    sub = "${"%.1f".format(report.buildableWidthFt)}' × ${"%.1f".format(report.buildableDepthFt)}' envelope",
                    accent = BlueprintCobalt,
                    modifier = Modifier.weight(1f)
                )
                AreaMetricBox(
                    label = AppStrings.tr(language, "Open & Setback", "खुली जगह / सेटबैक"),
                    value = "${"%.0f".format(report.remainingOpenAreaSqFt)} sq.ft",
                    sub = "F:${"%.1f".format(report.frontSetbackFt)}' R:${"%.1f".format(report.rearSetbackFt)}' S:${"%.1f".format(report.sideSetbackFt)}'",
                    accent = StructuralEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AreaMetricBox(
                    label = AppStrings.tr(language, "Net Carpet Area", "नेट कारपेट एरिया"),
                    value = "${"%.0f".format(report.netCarpetAreaSqFt)} sq.ft",
                    sub = AppStrings.tr(language, "${report.bedroomCount} Practical Bedrooms", "${report.bedroomCount} व्यावहारिक बेडरूम"),
                    accent = BlueprintNavy,
                    modifier = Modifier.weight(1f)
                )
                AreaMetricBox(
                    label = AppStrings.tr(language, "Wall Thickness", "दीवार का क्षेत्र"),
                    value = "${"%.0f".format(report.wallAllowanceSqFt)} sq.ft",
                    sub = "${"%.1f".format(report.wallThicknessInches)}\" outer + 4.5\" inner",
                    accent = Color(0xFFB45309),
                    modifier = Modifier.weight(1f)
                )
            }

            // Architectural Capacity Explanation Callout (Why max N bedrooms fit & why more cannot fit)
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("space_plan_explanation")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = BlueprintCobalt,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = if (language == AppLanguage.HI) report.capacityExplanationHi else report.capacityExplanationEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Room-by-Room Dimension & Area Schedule
            if (report.roomBreakdown.isNotEmpty()) {
                Text(
                    text = AppStrings.tr(
                        language,
                        "Auto-Planned Rooms (${report.roomBreakdown.size})",
                        "ऑटो-प्लान किए गए कमरे (${report.roomBreakdown.size})"
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    report.roomBreakdown.forEachIndexed { idx, room ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(Color(room.type.colorHex), CircleShape)
                                        .border(0.8.dp, Color(0xFF475569), CircleShape)
                                )
                                Text(
                                    text = room.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${"%.1f".format(room.widthFt)}' × ${"%.1f".format(room.lengthFt)}'  (${"%.0f".format(room.areaSqFt)} sq.ft)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (idx < report.roomBreakdown.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        }
                    }
                }
            }

            // Action Buttons: Regenerate, Flip Orientation, Edit in 2D Plan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRegenerate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("regenerate_space_plan_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = AppStrings.tr(language, "Regenerate", "रीजेनरेट"),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onFlipOrientation,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("flip_space_plan_button")
                ) {
                    Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = AppStrings.tr(language, "Flip Plan", "दिशा बदलें"),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            if (onOpen2DPlan != null) {
                FilledTonalButton(
                    onClick = onOpen2DPlan,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("open_2d_from_planner_button")
                ) {
                    Icon(Icons.Default.GridView, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = AppStrings.tr(language, "Inspect & Edit 2D Floor Plan", "2D फ्लोर प्लान देखें और बदलें"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AreaMetricBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
