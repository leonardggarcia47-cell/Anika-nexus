package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.LiveAudioDspUtils
import com.example.audio.LivePlaybackState
import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.NexusStellarVaultAndLovableEngine
import com.example.domain.SunoCatalog
import com.example.domain.SunoTrack
import java.util.Locale

@Composable
fun NexusStellarVaultAndLovableCard(
    assets: List<AssetEntity>,
    connectorState: IpLiquidatorConnectorUiState,
    trackedTransactions: List<TrackedTransactionEntity>,
    activeWalletAddress: String,
    livePlaybackState: LivePlaybackState,
    livePlayCounts: Map<String, Int>,
    onStartFreshVault: () -> Unit,
    onSyncAllAssetsAndSongs: () -> Unit,
    onConnectAndSyncLovable: (endpointUrl: String, token: String, toolName: String) -> Unit,
    onDisconnectLovable: () -> Unit,
    onPlayOrToggleTrack: (SunoTrack) -> Unit,
    onPauseTrack: () -> Unit,
    onStopTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var lovableUrlInput by rememberSaveable(connectorState.lovableEndpointUrl) {
        mutableStateOf(connectorState.lovableEndpointUrl)
    }
    var lovableTokenInput by rememberSaveable { mutableStateOf("") }
    var lovableToolInput by rememberSaveable { mutableStateOf("sync_ip_liquidator") }

    val totalLivePlays = remember(livePlayCounts) {
        if (livePlayCounts.isEmpty()) SunoCatalog.tracks.sumOf { it.plays } else livePlayCounts.values.sum()
    }
    val songAssetCount = remember(assets) {
        assets.count { NexusStellarVaultAndLovableEngine.isMusicOrSongAsset(it) }
    }
    val matchesStellarFull = remember(connectorState.connectorContractAddress) {
        NexusStellarVaultAndLovableEngine.matchesStellarVaultDisplayPattern(connectorState.connectorContractAddress)
    }
    val isBoundFull = AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(connectorState.connectorContractAddress)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // NEXUS STELLAR VAULT Header & Fresh Vault / Full Sync Controls
        TerminalCard(highlightBorder = true, modifier = Modifier.testTag("card_nexus_stellar_vault")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = "Nexus Stellar Vault",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ANIKA INCORPORATED // BASE NETWORK",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "IP-LIQUIDATOR · ${connectorState.vaultName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusPill(
                    label = "SESSION #${connectorState.vaultSessionNumber}",
                    tone = StatusTone.VOLT
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = connectorState.vaultDisplayId, tone = StatusTone.VOLT)
                StatusPill(
                    label = when {
                        matchesStellarFull -> "STELLAR FULL 0x VERIFIED"
                        isBoundFull -> "CONTRACT BOUND"
                        else -> "AWAITING FULL 0x ADDRESS"
                    },
                    tone = if (isBoundFull) StatusTone.SUCCESS else StatusTone.WARNING
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(label = "ASSETS", value = "${assets.size} ($songAssetCount🎵)", modifier = Modifier.weight(1f))
                MetricTile(label = "VAULTED", value = connectorState.positions.size.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "TXS", value = trackedTransactions.size.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "LIVE PLAYS", value = totalLivePlays.toString(), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onStartFreshVault,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_start_fresh_vault")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "Start fresh vault",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start fresh vault", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onSyncAllAssetsAndSongs,
                    enabled = !connectorState.isSyncingAllVaultAndTxs,
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_sync_all_assets_songs_vault")
                ) {
                    if (connectorState.isSyncingAllVaultAndTxs) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Syncing…", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = "Sync all assets and songs to vaults and transactions",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync All Assets & Songs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            connectorState.lastVaultSyncSummary?.let { summary ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (connectorState.archivedSessions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val latestArchive = connectorState.archivedSessions.first()
                Text(
                    text = "Archived (${connectorState.archivedSessions.size}): Session #${latestArchive.sessionNumber} · ${latestArchive.archivedPositionCount} pos · $${String.format(Locale.US, "%.2f", latestArchive.archivedCollateralUsd)} collateral",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live In-App Song Player Deck
        TerminalCard(modifier = Modifier.testTag("card_vault_live_song_deck")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Live Audio Playback",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LIVE IN-APP SONG PLAYER (${SunoCatalog.tracks.size} TRACKS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(
                    label = if (livePlaybackState.isPlaying) livePlaybackState.sourceMode.label else "READY",
                    tone = if (livePlaybackState.isPlaying) StatusTone.SUCCESS else StatusTone.NEUTRAL
                )
            }

            if (livePlaybackState.trackId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${livePlaybackState.trackTitle.orEmpty()} (${livePlaybackState.artist.orEmpty()})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val progress = if (livePlaybackState.totalSeconds > 0) {
                    (livePlaybackState.elapsedSeconds.toFloat() / livePlaybackState.totalSeconds.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${LiveAudioDspUtils.formatSecondsClock(livePlaybackState.elapsedSeconds)} / ${LiveAudioDspUtils.formatSecondsClock(livePlaybackState.totalSeconds)} · Plays: ${livePlayCounts[livePlaybackState.trackId] ?: 0}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (livePlaybackState.isPlaying) {
                                    onPauseTrack()
                                } else {
                                    val activeTrack = SunoCatalog.tracks.firstOrNull { it.id == livePlaybackState.trackId }
                                    if (activeTrack != null) onPlayOrToggleTrack(activeTrack)
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_live_player_toggle")
                        ) {
                            Icon(
                                imageVector = if (livePlaybackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (livePlaybackState.isPlaying) "Pause" else "Resume",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (livePlaybackState.isPlaying) "Pause" else "Resume")
                        }
                        OutlinedButton(
                            onClick = onStopTrack,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_live_player_stop")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop playback",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap any song below to play live audio inside the app and record live play counts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SunoCatalog.tracks.take(15).forEach { track ->
                    val isCurrent = livePlaybackState.trackId == track.id && livePlaybackState.isPlaying
                    val count = livePlayCounts[track.id] ?: track.plays
                    OutlinedButton(
                        onClick = { onPlayOrToggleTrack(track) },
                        colors = if (isCurrent) {
                            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        } else {
                            ButtonDefaults.outlinedButtonColors()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_vault_quick_play_${track.id}")
                    ) {
                        Icon(
                            imageVector = if (isCurrent) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play ${track.title}",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${track.title.take(18)} ($count)", maxLines = 1)
                    }
                }
            }
        }

        // Lovable IP-Liquidator MCP / API Connector Card
        TerminalCard(modifier = Modifier.testTag("card_lovable_ip_liquidator")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Lovable IP-Liquidator Integration",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LOVABLE IP-LIQUIDATOR INTEGRATION",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    label = connectorState.lovableStatusLabel,
                    tone = if (connectorState.lovableStatusLabel.contains("CONNECTED", true)) StatusTone.SUCCESS else StatusTone.WARNING
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Connects `lovable.platform.adapter` (HTTPS MCP JSON-RPC 2.0) to sync NEXUS STELLAR VAULT (${connectorState.vaultDisplayId}), assets, songs & live plays. Token preview: ${connectorState.lovableMaskedToken}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = lovableUrlInput,
                onValueChange = { lovableUrlInput = it },
                label = { Text("Lovable IP-Liquidator HTTPS / MCP URL") },
                placeholder = { Text("https://your-project.lovable.app/api/mcp") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_lovable_ip_endpoint")
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = lovableTokenInput,
                    onValueChange = { lovableTokenInput = it },
                    label = { Text("Bearer Token") },
                    placeholder = { Text("Encrypted via AndroidKeyStore") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("input_lovable_ip_token")
                )
                OutlinedTextField(
                    value = lovableToolInput,
                    onValueChange = { lovableToolInput = it },
                    label = { Text("MCP Tool") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_lovable_ip_tool")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onConnectAndSyncLovable(lovableUrlInput, lovableTokenInput, lovableToolInput)
                        lovableTokenInput = ""
                    },
                    enabled = !connectorState.isSyncingLovable,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_connect_sync_lovable_ip")
                ) {
                    if (connectorState.isSyncingLovable) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Syncing Lovable…", maxLines = 1)
                    } else {
                        Icon(Icons.Filled.CloudSync, contentDescription = "Connect and sync Lovable", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Connect & Sync Lovable", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val payload = NexusStellarVaultAndLovableEngine.buildLovableSyncArgumentsJson(
                            vaultSessionNumber = connectorState.vaultSessionNumber,
                            boundVaultContractAddress = connectorState.connectorContractAddress,
                            activeWalletAddress = activeWalletAddress,
                            assets = assets,
                            positions = connectorState.positions,
                            trackedTransactions = trackedTransactions,
                            livePlayCounts = livePlayCounts
                        )
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lovable IP-Liquidator Sync JSON", payload))
                        Toast.makeText(context, "Lovable Vault Sync JSON copied (${assets.size} assets)", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_copy_lovable_vault_json")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Lovable Sync JSON", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy JSON", maxLines = 1)
                }
            }
            if (connectorState.lovableMaskedToken != "Not connected" || connectorState.lovableEndpointUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onDisconnectLovable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_disconnect_lovable_ip")
                ) {
                    Icon(Icons.Filled.LinkOff, contentDescription = "Clear Lovable credentials", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Stored Lovable Credentials")
                }
            }
            if (connectorState.lovableMcpTools.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MCP Tools: ${connectorState.lovableMcpTools.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            connectorState.lovableLastSyncSummary?.let { note ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
