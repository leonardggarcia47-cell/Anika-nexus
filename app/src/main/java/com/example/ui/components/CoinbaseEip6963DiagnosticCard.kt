package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.wallet.AccountMatchStatus
import com.example.wallet.CoinbaseConnectionStatus
import com.example.wallet.Eip6963EventType
import com.example.wallet.WalletSdkDiagnosticState

@Composable
fun CoinbaseEip6963DiagnosticCard(
    diagnostic: WalletSdkDiagnosticState,
    onRunDiagnosticProbe: () -> Unit,
    onSyncUiToSdkAddress: () -> Unit,
    onClearEventLogs: () -> Unit,
    onLaunchCoinbaseWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cbTone = when (diagnostic.coinbaseStatus) {
        CoinbaseConnectionStatus.CONNECTED_READY -> StatusTone.SUCCESS
        CoinbaseConnectionStatus.INSTALLED_AWAITING_SESSION -> StatusTone.VOLT
        CoinbaseConnectionStatus.NOT_INSTALLED_WEB_BRIDGE -> StatusTone.WARNING
        CoinbaseConnectionStatus.RPC_DEGRADED -> StatusTone.ERROR
    }

    val matchTone = when (diagnostic.matchStatus) {
        AccountMatchStatus.MATCH -> StatusTone.SUCCESS
        AccountMatchStatus.MISMATCH, AccountMatchStatus.INVALID_UI_ADDRESS -> StatusTone.ERROR
        AccountMatchStatus.SDK_NOT_CONNECTED -> StatusTone.WARNING
    }

    TerminalCard(
        modifier = modifier.testTag("coinbase_eip6963_diagnostic_panel"),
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
                    imageVector = Icons.Filled.Hub,
                    contentDescription = stringResource(R.string.diagnostic_panel_title),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.diagnostic_panel_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            StatusPill(
                label = diagnostic.coinbaseStatus.label,
                tone = cbTone,
                modifier = Modifier.testTag("coinbase_status_pill")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Last Probe: ${formatTimestamp(diagnostic.lastCheckedAtMs)} · Base Chain ${diagnostic.activeChainId} RPC: ${if (diagnostic.baseRpcReachable) "ONLINE" else "UNVERIFIED"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = "COINBASE APP",
                value = if (diagnostic.coinbaseInstalled) {
                    "Installed (${diagnostic.coinbaseVersionName ?: "APK"})"
                } else {
                    "Deep-Link Mode"
                },
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "EIP-6963 PROVIDERS",
                value = "${diagnostic.announcedProviders.size} Discovered",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = when (diagnostic.matchStatus) {
                    AccountMatchStatus.MATCH -> MaterialTheme.colorScheme.primary
                    AccountMatchStatus.MISMATCH, AccountMatchStatus.INVALID_UI_ADDRESS -> MaterialTheme.colorScheme.error
                    AccountMatchStatus.SDK_NOT_CONNECTED -> MaterialTheme.colorScheme.outline
                }
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            imageVector = if (diagnostic.matchStatus == AccountMatchStatus.MATCH) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.ErrorOutline
                            },
                            contentDescription = "Account match status",
                            tint = if (diagnostic.matchStatus == AccountMatchStatus.MATCH) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UI ACCOUNT vs SDK ADDRESS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    StatusPill(
                        label = diagnostic.matchStatus.label,
                        tone = matchTone,
                        modifier = Modifier.testTag("sdk_address_match_pill")
                    )
                }

                Text(
                    text = "UI Active Account: ${diagnostic.uiActiveAccount.ifBlank { "<empty>" }}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "SDK Reported (${diagnostic.sdkSourceLabel}): ${diagnostic.sdkReportedAddress ?: "NONE (No active SDK session)"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (diagnostic.matchStatus == AccountMatchStatus.MISMATCH) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Text(
                    text = when (diagnostic.matchStatus) {
                        AccountMatchStatus.MATCH ->
                            "Confirmed: Active UI account matches the wallet address reported by the SDK."
                        AccountMatchStatus.MISMATCH ->
                            "Warning: Active UI account differs from the SDK-reported address. Sync before signing."
                        AccountMatchStatus.SDK_NOT_CONNECTED ->
                            "No SDK signer address reported yet. Load a native Web3j keypair or complete a Coinbase Wallet session."
                        AccountMatchStatus.INVALID_UI_ADDRESS ->
                            "Active UI wallet address is not a valid 42-character 0x EVM address."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (diagnostic.matchStatus == AccountMatchStatus.MISMATCH && !diagnostic.sdkReportedAddress.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onSyncUiToSdkAddress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sync_ui_to_sdk_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = "Sync UI address to SDK address"
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync UI Account to SDK Address")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onRunDiagnosticProbe,
                enabled = !diagnostic.isProbing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("run_eip6963_probe_button")
            ) {
                if (diagnostic.isProbing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Run EIP-6963 Diagnostic Probe"
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (diagnostic.isProbing) "PROBING..." else "RUN PROBE")
            }

            OutlinedButton(
                onClick = onLaunchCoinbaseWallet,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("diagnostic_open_coinbase_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = "Connect Coinbase Wallet"
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("COINBASE SDK")
            }
        }

        if (diagnostic.announcedProviders.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "ANNOUNCED EIP-6963 PROVIDERS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            diagnostic.announcedProviders.forEach { provider ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = provider.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            StatusPill(
                                label = if (provider.isInstalledOnDevice) "ACTIVE" else "BRIDGE",
                                tone = if (provider.isInstalledOnDevice) StatusTone.SUCCESS else StatusTone.NEUTRAL
                            )
                        }
                        Text(
                            text = "rdns: ${provider.rdns} · uuid: ${provider.uuid.take(18)}...",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = provider.transport,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EIP-6963 PROVIDER EVENT LOG (${diagnostic.eventLogs.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = onClearEventLogs,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_eip6963_log_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = "Clear EIP-6963 event logs",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (diagnostic.eventLogs.isEmpty()) {
            Text(
                text = "No EIP-6963 events captured yet. Tap RUN PROBE to query providers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eip6963_event_log_container"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    diagnostic.eventLogs.take(15).forEach { entry ->
                        val isAlert = entry.eventType == Eip6963EventType.ADDRESS_MISMATCH ||
                            entry.eventType == Eip6963EventType.DISCONNECT
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${entry.eventType.protocolName} [${entry.providerRdns}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAlert) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formatTimestamp(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = entry.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isAlert) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
