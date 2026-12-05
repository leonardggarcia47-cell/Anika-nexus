package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnikaConstants
import com.example.domain.ProjectionSummary
import com.example.domain.SplitAgreementEngine
import com.example.domain.SplitTier

@Composable
fun SplitAgreementCard(
    projection: ProjectionSummary,
    selectedTier: SplitTier,
    onSelectTier: (SplitTier) -> Unit,
    modifier: Modifier = Modifier
) {
    TerminalCard(
        modifier = modifier.testTag("split_agreement_card"),
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Handshake,
                    contentDescription = stringResource(R.string.split_agreement_title),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.split_agreement_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            StatusPill(label = selectedTier.shortLabel, tone = StatusTone.SUCCESS)
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Irrevocable sovereign royalty split and waterfall distribution for all intellectual property capitalized in the Anika Nexus vault.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "SELECT SPLIT AGREEMENT SCHEDULE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SplitAgreementEngine.ALL_TIERS.forEach { tier ->
                FilterChip(
                    selected = selectedTier.id == tier.id,
                    onClick = { onSelectTier(tier) },
                    label = { Text(tier.shortLabel, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = selectedTier.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(12.dp))
        // Visual Proportional Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        ) {
            Box(
                modifier = Modifier
                    .weight((selectedTier.leonardPct / 100.0).toFloat().coerceAtLeast(0.01f))
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier
                    .weight((selectedTier.anikaPct / 100.0).toFloat().coerceAtLeast(0.01f))
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.secondary)
            )
            if (selectedTier.googlePlatformPct > 0.0) {
                Box(
                    modifier = Modifier
                        .weight((selectedTier.googlePlatformPct / 100.0).toFloat().coerceAtLeast(0.01f))
                        .height(16.dp)
                        .background(MaterialTheme.colorScheme.tertiary)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "■ Leonard G. Garcia: ${selectedTier.leonardPct.toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "■ Anika Inc: ${selectedTier.anikaPct.toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (selectedTier.googlePlatformPct > 0.0) {
                Text(
                    text = "■ Google Platform: ${selectedTier.googlePlatformPct.toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "ACTIVE VAULT CAPITALIZATION WATERFALL (${projection.totalAssetsCount} ASSETS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "TOTAL CAPITALIZED",
                        value = formatUsd(projection.totalCapitalizedUsd),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "12M RUN-RATE",
                        value = formatUsd(projection.twelveMonthCompoundedUsd),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                // Party shares
                PartySplitRow(
                    party = "Leonard G. Garcia (Founder)",
                    percentage = selectedTier.leonardPct,
                    annualUsd = projection.leonardAnnualSplitUsd,
                    walletOrTag = AnikaConstants.PAYMENT_TAG,
                    tone = StatusTone.VOLT
                )
                Spacer(modifier = Modifier.height(6.dp))
                PartySplitRow(
                    party = "Anika Incorporated (Studio Rights)",
                    percentage = selectedTier.anikaPct,
                    annualUsd = projection.anikaAnnualSplitUsd,
                    walletOrTag = "Anika Studio Reserve",
                    tone = StatusTone.SUCCESS
                )
                if (selectedTier.googlePlatformPct > 0.0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    PartySplitRow(
                        party = "Google Cloud & AI Platform Reserve",
                        percentage = selectedTier.googlePlatformPct,
                        annualUsd = projection.googlePlatformAnnualSplitUsd,
                        walletOrTag = "Gemini AI & Cloud Run Relay",
                        tone = StatusTone.NEUTRAL
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Legal Covenant",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Settlement Routing: Payouts route non-custodially to founder address ${AnikaConstants.FOUNDER_WALLET_ADDRESS}. Google Platform allocations support server-side Firebase AI Logic (gemini-3.8-flash) inference and Base L2 gas subsidies.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PartySplitRow(
    party: String,
    percentage: Double,
    annualUsd: Double,
    walletOrTag: String,
    tone: StatusTone
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$party (${percentage.toInt()}%)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = walletOrTag,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${formatUsd(annualUsd)}/yr",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
