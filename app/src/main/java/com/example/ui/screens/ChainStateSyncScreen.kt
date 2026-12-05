package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AssetSyncComparisonResult
import com.example.domain.AssetSyncStatus
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.components.formatUsd
import java.util.Locale

@Composable
fun ChainStateSyncScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onRunReconciliation: () -> Unit,
    onSelectFilter: (String) -> Unit
) {
    val syncState = uiState.chain.chainStateSync
    val report = syncState.syncReport

    LaunchedEffect(Unit) {
        if (report == null && !syncState.isReconciling) {
            onRunReconciliation()
        }
    }

    val filteredComparisons = remember(report, syncState.selectedFilter) {
        val list = report?.comparisons ?: emptyList()
        when (syncState.selectedFilter) {
            "SYNCHRONIZED" -> list.filter { it.onChainMatchStatus == AssetSyncStatus.SYNCHRONIZED }
            "OUT_OF_SYNC" -> list.filter { it.onChainMatchStatus == AssetSyncStatus.OUT_OF_SYNC }
            "PENDING_ANCHOR" -> list.filter { it.onChainMatchStatus == AssetSyncStatus.PENDING_ANCHOR }
            else -> list
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chain_state_sync_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_chain_sync_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.chain_state_sync_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chain_state_sync_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.chain_state_sync_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(label = "BASE 8453", tone = StatusTone.VOLT)
        }

        syncState.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = "Chain State Reconciliation",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BASE MAINNET RECONCILIATION",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        StatusPill(
                            label = if (report?.contractDeployed == true) "CONTRACT ACTIVE" else "NO CONTRACT",
                            tone = if (report?.contractDeployed == true) StatusTone.SUCCESS else StatusTone.VOLT
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Compares local Room asset registry entries against Base Mainnet (Chain ID 8453) contract verification status and anchoring transaction state.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (report != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricTile(
                                label = "SYNCHRONIZED",
                                value = "${report.synchronizedCount} / ${report.totalAssets}",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "PENDING ANCHOR",
                                value = report.pendingAnchorCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "OUT-OF-SYNC",
                                value = report.outOfSyncCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last Reconciled: ${formatTimestamp(report.scannedAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRunReconciliation,
                        enabled = !syncState.isReconciling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_run_chain_reconciliation")
                    ) {
                        if (syncState.isReconciling) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reconciling with Base Mainnet...")
                        } else {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Run Reconciliation")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("RUN CHAIN-STATE RECONCILIATION")
                        }
                    }
                }
            }

            if (report != null) {
                item {
                    SectionHeader(
                        title = "Asset Reconciliation Status (${filteredComparisons.size} / ${report.totalAssets})",
                        subtitle = "Select filter to resolve mismatches"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = syncState.selectedFilter == "ALL",
                            onClick = { onSelectFilter("ALL") },
                            label = { Text("ALL (${report.totalAssets})") }
                        )
                        FilterChip(
                            selected = syncState.selectedFilter == "SYNCHRONIZED",
                            onClick = { onSelectFilter("SYNCHRONIZED") },
                            label = { Text("Synchronized (${report.synchronizedCount})") }
                        )
                        FilterChip(
                            selected = syncState.selectedFilter == "PENDING_ANCHOR",
                            onClick = { onSelectFilter("PENDING_ANCHOR") },
                            label = { Text("Pending Anchor (${report.pendingAnchorCount})") }
                        )
                        FilterChip(
                            selected = syncState.selectedFilter == "OUT_OF_SYNC",
                            onClick = { onSelectFilter("OUT_OF_SYNC") },
                            label = { Text("Out-of-Sync (${report.outOfSyncCount})") }
                        )
                    }
                }

                items(filteredComparisons, key = { it.assetId }) { comp ->
                    AssetSyncCard(comparison = comp)
                }
            }
        }
    }
}

@Composable
private fun AssetSyncCard(comparison: AssetSyncComparisonResult) {
    val tone = when (comparison.onChainMatchStatus) {
        AssetSyncStatus.SYNCHRONIZED -> StatusTone.SUCCESS
        AssetSyncStatus.OUT_OF_SYNC -> StatusTone.ERROR
        AssetSyncStatus.PENDING_ANCHOR -> StatusTone.VOLT
    }
    val icon = when (comparison.onChainMatchStatus) {
        AssetSyncStatus.SYNCHRONIZED -> Icons.Filled.CheckCircle
        AssetSyncStatus.OUT_OF_SYNC -> Icons.Filled.Error
        AssetSyncStatus.PENDING_ANCHOR -> Icons.Filled.HourglassTop
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = icon,
                            contentDescription = comparison.onChainMatchStatus.label,
                            tint = when (comparison.onChainMatchStatus) {
                                AssetSyncStatus.SYNCHRONIZED -> MaterialTheme.colorScheme.primary
                                AssetSyncStatus.OUT_OF_SYNC -> MaterialTheme.colorScheme.error
                                AssetSyncStatus.PENDING_ANCHOR -> MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = comparison.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${comparison.tokenSymbol} · ${formatUsd(comparison.localValuationUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(label = comparison.onChainMatchStatus.label, tone = tone)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "SHA-256: ${comparison.localSha256.take(24)}...",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
            if (!comparison.anchorTxHash.isNullOrBlank()) {
                Text(
                    text = "Anchor Tx: ${comparison.anchorTxHash.take(20)}...",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Discrepancy: ${comparison.discrepancySummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Resolution: ${comparison.recommendedResolution}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
