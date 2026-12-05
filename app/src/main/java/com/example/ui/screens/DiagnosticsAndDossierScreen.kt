package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import com.example.domain.AssetLedgerPdfExporter
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.RpcHealthMetricEntity
import com.example.domain.AnikaConstants
import com.example.domain.CoinbaseWalletLinks
import com.example.domain.SplitTier
import com.example.network.RpcNetworkObservation
import com.example.ui.AnikaUiState
import com.example.ui.components.BaseTelemetryDashboardCard
import com.example.ui.components.CoinbaseEip6963DiagnosticCard
import com.example.ui.components.GoogleNexusFeaturesCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SplitAgreementCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.components.formatUsd

@Composable
fun DiagnosticsAndDossierScreen(
    uiState: AnikaUiState,
    onPingAllNodes: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onRunDiagnosticProbe: () -> Unit,
    onSyncUiToSdkAddress: () -> Unit,
    onClearEip6963Logs: () -> Unit,
    onLaunchCoinbaseWallet: () -> Unit,
    onSelectSplitTier: (SplitTier) -> Unit,
    onBuildJsonDossier: () -> String,
    onBuildMarkdownDossier: () -> String,
    onOpenInternalStorageTools: () -> Unit = {},
    onOpenChainStateSync: () -> Unit = {}
) {
    val context = LocalContext.current

    fun shareText(subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            BaseTelemetryDashboardCard(
                telemetry = uiState.chain.telemetry,
                isFetching = uiState.chain.isFetchingTelemetry,
                onRefresh = onRefreshTelemetry
            )
        }

        item {
            CoinbaseEip6963DiagnosticCard(
                diagnostic = uiState.chain.walletDiagnostic,
                onRunDiagnosticProbe = onRunDiagnosticProbe,
                onSyncUiToSdkAddress = onSyncUiToSdkAddress,
                onClearEventLogs = onClearEip6963Logs,
                onLaunchCoinbaseWallet = {
                    onLaunchCoinbaseWallet()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(CoinbaseWalletLinks.buildCoinbaseDappDeepLink()))
                        )
                    }
                }
            )
        }

        item {
            SplitAgreementCard(
                projection = uiState.projection,
                selectedTier = uiState.chain.selectedSplitTier,
                onSelectTier = onSelectSplitTier
            )
        }

        item {
            GoogleNexusFeaturesCard()
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = "Chain-State Sync Monitor",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " CHAIN-STATE SYNCHRONIZATION MONITOR",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Query Base Mainnet contract state and local application registry, compare them, and resolve out-of-sync or pending anchor data discrepancies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenChainStateSync,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_chain_state_sync")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = "Open Chain-State Sync Monitor",
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("OPEN CHAIN-STATE SYNC MONITOR")
                }
            }
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Storage,
                        contentDescription = "Internal Storage Tools",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " INTERNAL STORAGE & VAULT TOOLS",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Inspect app-private sandbox disk usage, manage private vault manifests, clear cached media, and create SHA-256-sealed Room SQLite backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenInternalStorageTools,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_internal_storage_tools")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storage,
                        contentDescription = "Open Internal Storage Tools",
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("OPEN INTERNAL STORAGE & VAULT TOOLS")
                }
            }
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NetworkPing,
                            contentDescription = "Base RPC Diagnostics",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = " ADMIN RPC DIAGNOSTICS",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        label = "502/504: ${uiState.gatewayTimeouts}",
                        tone = if (uiState.gatewayTimeouts > 0) StatusTone.ERROR else StatusTone.SUCCESS
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Total OkHttp RPC Calls: ${uiState.totalRpcRequests} · Periodic WorkManager Ping persists lastSuccessfulPingAt in Room.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onPingAllNodes,
                    enabled = !uiState.chain.isPingingRpc,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("ping_rpc_nodes_button")
                ) {
                    if (uiState.chain.isPingingRpc) {
                        CircularProgressIndicator()
                    } else {
                        Text("PING ALL BASE RPC ENDPOINTS")
                    }
                }
            }
        }

        items(uiState.rpcHealthMetrics, key = { it.endpointUrl }) { metric ->
            RpcHealthCard(metric = metric)
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = "Partner Submission Dossier",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " PARTNER SUBMISSION DOSSIER",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${AnikaConstants.ORG_NAME} (${AnikaConstants.ORG_LOCATION})\n" +
                        "Principal: ${AnikaConstants.PRINCIPAL_EXECUTIVE} (${AnikaConstants.PAYMENT_TAG})\n" +
                        "ISRC: ${AnikaConstants.ISRC_CODE} · UPC: ${AnikaConstants.UPC_CODE} (${AnikaConstants.DISTRIBUTOR})\n" +
                        "6-Browser Stack: ${AnikaConstants.WEB35_BROWSER_STACK.joinToString(", ")}\n" +
                        "Royalty Split: 50% Leonard G. Garcia / 50% Anika Inc -> ${AnikaConstants.FOUNDER_WALLET_ADDRESS}\n" +
                        "Monthly Baseline: ${formatUsd(uiState.projection.monthlyGrossBaselineUsd)} · " +
                        "12-Month (+4%/mo): ${formatUsd(uiState.projection.twelveMonthCompoundedUsd)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val pdfExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/pdf")
                ) { uri ->
                    if (uri != null) {
                        try {
                            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                                AssetLedgerPdfExporter.exportDossierPdf(
                                    assets = uiState.assets,
                                    projection = uiState.projection,
                                    rpcHealth = uiState.rpcHealthMetrics,
                                    outputStream = outputStream
                                )
                            }
                            Toast.makeText(context, "Partner Submission Dossier PDF exported successfully", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "PDF Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            shareText(
                                "Anika Nexus Partner Dossier (JSON)",
                                onBuildJsonDossier()
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("export_dossier_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share JSON Dossier",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("JSON")
                    }
                    OutlinedButton(
                        onClick = {
                            shareText(
                                "Anika Nexus Partner Dossier (Markdown)",
                                onBuildMarkdownDossier()
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("export_dossier_md_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share Markdown Dossier",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("MD")
                    }
                    Button(
                        onClick = { pdfExportLauncher.launch("anika_nexus_partner_dossier.pdf") },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("export_dossier_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "Export PDF Dossier",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("PDF")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "OkHttp RPC Latency Stream",
                subtitle = "Live request observer from BaseMainnetRpcClient"
            )
        }

        items(uiState.rpcObservations.take(12), key = { it.id }) { obs ->
            RpcObservationRow(obs = obs)
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun RpcHealthCard(metric: RpcHealthMetricEntity) {
    val isHealthy = metric.consecutiveFailures == 0 && metric.lastSuccessfulPingAt != null
    TerminalCard(modifier = Modifier.testTag("rpc_health_card_${metric.endpointName}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(metric.endpointName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = metric.endpointUrl,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (isHealthy) "${metric.lastLatencyMs ?: 0} ms" else "FAIL (${metric.consecutiveFailures})",
                tone = if (isHealthy) StatusTone.SUCCESS else StatusTone.ERROR
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Last Ping: ${formatTimestamp(metric.lastSuccessfulPingAt)} · Block #${metric.lastBlockNumber ?: "?"} · Timeouts: ${metric.gatewayTimeoutCount}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RpcObservationRow(obs: RpcNetworkObservation) {
    TerminalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = obs.method,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            StatusPill(
                label = if (obs.isGatewayTimeout) {
                    "TIMEOUT ${obs.httpCode ?: ""}"
                } else {
                    "HTTP ${obs.httpCode ?: "ERR"} · ${obs.latencyMs}ms"
                },
                tone = when {
                    obs.isGatewayTimeout || obs.errorMessage != null -> StatusTone.ERROR
                    else -> StatusTone.SUCCESS
                }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = obs.endpointUrl,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        obs.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
