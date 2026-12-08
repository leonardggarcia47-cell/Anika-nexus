package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.GatewayConnectionStatus
import com.example.domain.GatewayProtocol
import com.example.domain.GatewayProviderState
import com.example.ui.MainnetExecutionUiState
import com.example.ui.UniversalPlatformUiActions

@Composable
fun LiveIntegrationGatewayTab(
    state: MainnetExecutionUiState,
    actions: UniversalPlatformUiActions
) {
    var filterMode by rememberSaveable { mutableStateOf("ALL") }
    val providers = state.universalGatewayProviders
    val liveCount = providers.count { it.status == GatewayConnectionStatus.CONNECTED_LIVE }
    val stagedCount = providers.count { it.status == GatewayConnectionStatus.CREDENTIALS_STAGED }
    val awaitingCount = providers.count {
        it.status == GatewayConnectionStatus.AWAITING_CREDENTIALS || it.status == GatewayConnectionStatus.AWAITING_OAUTH
    }

    val visibleProviders = remember(providers, filterMode) {
        when (filterMode) {
            "LIVE" -> providers.filter { it.status == GatewayConnectionStatus.CONNECTED_LIVE }
            "STAGED" -> providers.filter { it.status == GatewayConnectionStatus.CREDENTIALS_STAGED }
            "AWAITING" -> providers.filter {
                it.status == GatewayConnectionStatus.AWAITING_CREDENTIALS || it.status == GatewayConnectionStatus.AWAITING_OAUTH
            }
            else -> providers
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_live_integration_gateway"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.live_integration_center_title),
                subtitle = "13 protocols · Per-provider HTTPS & Android Keystore credential vault",
                trailing = {
                    StatusPill(
                        label = "$liveCount/${providers.size} LIVE",
                        tone = if (liveCount > 0) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        item {
            TerminalCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        MetricTile("CONNECTED", "$liveCount")
                        Text("Verified live", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        MetricTile("STAGED", "$stagedCount")
                        Text("Ready to probe", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        MetricTile("AWAITING", "$awaitingCount")
                        Text("Needs creds/OAuth", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            TerminalCard {
                Text("SUPPORTED PROTOCOLS (${GatewayProtocol.entries.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    GatewayProtocol.entries.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "External keys are encrypted inside isolated Android Keystore files (never written to JSON snapshots). Public Base RPC probes run real eth_blockNumber calls; authenticated API probes require verified Founder MFA.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        state.universalStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss message")
                        }
                    }
                }
            }
        }
        state.universalErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss error")
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All (${providers.size})", "LIVE" to "Live ($liveCount)", "STAGED" to "Staged ($stagedCount)", "AWAITING" to "Awaiting ($awaitingCount)").forEach { (k, lbl) ->
                    FilterChip(
                        selected = filterMode == k,
                        onClick = { filterMode = k },
                        label = { Text(lbl) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        items(visibleProviders, key = { it.providerId }) { provider ->
            GatewayProviderCard(
                provider = provider,
                isProbing = state.universalProbingProviderId == provider.providerId,
                actions = actions
            )
        }
    }
}

@Composable
private fun GatewayProviderCard(
    provider: GatewayProviderState,
    isProbing: Boolean,
    actions: UniversalPlatformUiActions
) {
    var expanded by rememberSaveable(provider.providerId) { mutableStateOf(false) }
    var urlInput by rememberSaveable(provider.providerId, provider.lastHealthCheckAtMillis) { mutableStateOf(provider.endpointUrl) }
    var accountInput by rememberSaveable(provider.providerId, provider.lastHealthCheckAtMillis) { mutableStateOf(provider.oauthAccountLabel) }
    var refreshMin by rememberSaveable(provider.providerId) { mutableStateOf(provider.tokenRefreshIntervalMinutes.toString()) }
    var secretInput by rememberSaveable(provider.providerId) { mutableStateOf("") }

    val tone = when (provider.status) {
        GatewayConnectionStatus.CONNECTED_LIVE -> StatusTone.SUCCESS
        GatewayConnectionStatus.CREDENTIALS_STAGED -> StatusTone.VOLT
        GatewayConnectionStatus.AWAITING_CREDENTIALS, GatewayConnectionStatus.AWAITING_OAUTH -> StatusTone.WARNING
        GatewayConnectionStatus.DEGRADED, GatewayConnectionStatus.SUSPENDED -> StatusTone.ERROR
    }

    TerminalCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(provider.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${provider.category} · ${provider.protocols.joinToString("/") { it.name }}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            }
            StatusPill(provider.status.label, tone)
        }
        Spacer(Modifier.height(4.dp))
        Text(provider.statusNote.ifBlank { provider.authMode }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        provider.lastErrorMessage?.let { err ->
            Spacer(Modifier.height(3.dp))
            Text("Last error: $err", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Auth: ${provider.authMode} | Calls: ${provider.totalRequests} (${provider.errorCount} err)" +
                (provider.lastLatencyMs?.let { " | ${it}ms" } ?: "") +
                " | Depts: ${provider.allowedDepartments.joinToString(",")}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { actions.onProbeProvider(provider.providerId) },
                enabled = !isProbing,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_probe_${provider.providerId}")
            ) {
                if (isProbing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Probe Live")
                }
            }
            OutlinedButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = "Configure ${provider.displayName}")
                Spacer(Modifier.width(2.dp))
                Text("Config")
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Endpoint URL (HTTPS required)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = accountInput,
                        onValueChange = { accountInput = it },
                        label = { Text("Account / Tenant Label") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = refreshMin,
                        onValueChange = { refreshMin = it },
                        label = { Text("Refresh (m)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!provider.isBuiltInLocalOrFirebase) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        label = { Text(if (provider.hasSealedCredential) "Sealed key set (enter to rotate)" else "API Key / Secret (min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            actions.onConfigureProvider(
                                provider.providerId, urlInput, accountInput,
                                refreshMin.toIntOrNull() ?: 60, secretInput
                            )
                            secretInput = ""
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Save & Seal") }
                    if (provider.hasSealedCredential) {
                        OutlinedButton(
                            onClick = { actions.onClearProviderCredential(provider.providerId) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear sealed credential")
                        }
                    }
                }
            }
        }
    }
}
