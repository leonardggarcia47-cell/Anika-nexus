package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AuthorityTier
import com.example.domain.BusinessIntelligenceSnapshot
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.SuperBuildPhaseItem
import com.example.domain.SuperBuildStatus
import com.example.domain.UnifiedSystemNode
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PendingAmber
import kotlin.math.max

@Composable
fun AuthorityTierBadge(tier: AuthorityTier, modifier: Modifier = Modifier) {
    val tone = when (tier) {
        AuthorityTier.VERIFIED_LEGAL_AUTHORITY -> StatusTone.SUCCESS
        AuthorityTier.AI_INTERPRETATION -> StatusTone.VOLT
        AuthorityTier.UNVERIFIED_INFORMATION -> StatusTone.WARNING
        AuthorityTier.REQUIRES_ATTORNEY_REVIEW -> StatusTone.ERROR
    }
    StatusPill(label = tier.badge, tone = tone, modifier = modifier)
}

fun SuperBuildStatus.toTone(): StatusTone = when (this) {
    SuperBuildStatus.TESTED -> StatusTone.SUCCESS
    SuperBuildStatus.IMPLEMENTED -> StatusTone.VOLT
    SuperBuildStatus.PLANNED -> StatusTone.WARNING
}

@Composable
fun SuperBuildEcosystemGrid(
    nodes: List<UnifiedSystemNode>,
    onNavigateToRoute: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        nodes.forEach { node ->
            val route = node.route
            val isExternal = route != null && route != "super_build_hub"
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (isExternal) ElectricVolt.copy(alpha = 0.35f) else HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .then(
                        if (isExternal && route != null) {
                            Modifier.clickable { onNavigateToRoute(route) }
                        } else Modifier
                    )
                    .testTag("super_node_${node.number}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "%02d".format(node.number),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = ElectricVolt,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = node.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = CrispLabel,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = node.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = BrightSilver
                        )
                        Text(
                            text = "Service: ${node.serviceId}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = BrightSilver.copy(alpha = 0.72f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(label = node.status.label, tone = node.status.toTone())
                        if (isExternal) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open ${node.title}",
                                tint = ElectricVolt,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom Compose Canvas visualizing strict segregation between liquid operating cash,
 * restricted holds, unpaid receivables, paper IP valuations, collateral, and instrument face value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiCashVsValuationCanvas(snapshot: BusinessIntelligenceSnapshot) {
    val buckets = listOf(
        Triple("Operating Cash", max(0L, snapshot.operatingCashCents), ConfirmedEmerald),
        Triple("Restricted Cash", max(0L, snapshot.restrictedCashCents), PendingAmber),
        Triple("Receivables (Unpaid)", max(0L, snapshot.receivablesCents), ElectricVolt),
        Triple("Paper IP Assets", max(0L, snapshot.estimatedAssetsValuationCents), Color(0xFF818CF8)),
        Triple("Pledged Collateral", max(0L, snapshot.collateralValueCents), Color(0xFFF472B6)),
        Triple("Instrument Face", max(0L, snapshot.outstandingInstrumentsFaceCents), AlertCrimson)
    )
    val maxVal = max(1L, buckets.maxOf { it.second })

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Business Intelligence bar chart separating cleared cash from non-cash valuations"
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
            Text(
                text = "CASH VS. NON-CASH VALUATION ISOLATION",
                style = MaterialTheme.typography.labelLarge,
                color = CrispLabel,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Only Operating Cash is withdrawable. Receivables, IP appraisals, collateral, and instrument face value are strictly excluded from cash.",
            style = MaterialTheme.typography.bodySmall,
            color = BrightSilver
        )
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val rowH = size.height / buckets.size
            val barH = rowH * 0.56f
            buckets.forEachIndexed { idx, (_, cents, color) ->
                val y = idx * rowH + (rowH - barH) / 2f
                drawRoundRect(
                    color = Color(0xFF1F242D),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                val frac = if (cents == 0L) 0.015f else (cents.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, y),
                    size = Size(size.width * frac, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            buckets.forEach { (label, cents, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = color, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.size(10.dp)) {}
                    Text(
                        text = "$label: ${FinancialInstrumentEngine.formatUsdFromCents(cents)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = CrispLabel
                    )
                }
            }
        }
    }
}

@Composable
fun PhaseRolloutCard(phases: List<SuperBuildPhaseItem>) {
    TerminalCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Gavel, contentDescription = null, tint = ConfirmedEmerald, modifier = Modifier.size(18.dp))
            Text(
                text = "HONEST STATUS MATRIX (IMPLEMENTED / TESTED / PLANNED)",
                style = MaterialTheme.typography.labelLarge,
                color = CrispLabel,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(10.dp))
        phases.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (item.status == SuperBuildStatus.PLANNED) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (item.status == SuperBuildStatus.PLANNED) PendingAmber else ConfirmedEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Phase ${item.phase}: ${item.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispLabel,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = item.evidence,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrightSilver
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(label = item.status.label, tone = item.status.toTone())
            }
        }
    }
}
