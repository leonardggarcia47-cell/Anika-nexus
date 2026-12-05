package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BuildInfraToolsEngine
import com.example.domain.BuildProvenanceSnapshot
import com.example.domain.InternalStorageToolsEngine
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard

@Composable
fun BuildInfraTab(
    snapshot: BuildProvenanceSnapshot?,
    isScanning: Boolean,
    onRefreshProvenance: () -> Unit
) {
    val context = LocalContext.current
    var releaseTagInput by rememberSaveable { mutableStateOf("v2.0-xt2513v") }

    LaunchedEffect(Unit) {
        if (snapshot == null && !isScanning) {
            onRefreshProvenance()
        }
    }

    val gates = remember(snapshot) {
        snapshot?.let { BuildInfraToolsEngine.evaluateBuildGates(it) }.orEmpty()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_build_infra_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ANIKA BUILD PIPELINE & APK PROVENANCE",
                subtitle = "Runtime BuildConfig, signing cert SHA-256, ProGuard & Gradle CI verification",
                trailing = {
                    StatusPill(
                        label = snapshot?.buildType?.uppercase() ?: "SCANNING",
                        tone = StatusTone.VOLT
                    )
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BuildCircle, contentDescription = "Build provenance", tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = snapshot?.applicationId ?: "Inspecting Package...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshProvenance,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("btn_refresh_build_provenance")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh build provenance", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Inspect")
                    }
                }

                if (snapshot != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "VERSION", value = "${snapshot.versionName} (${snapshot.versionCode})", modifier = Modifier.weight(1f))
                        MetricTile(label = "TARGET SDK", value = "API ${snapshot.targetSdk}", modifier = Modifier.weight(1f))
                        MetricTile(
                            label = "APK SIZE",
                            value = if (snapshot.apkSizeBytes > 0) InternalStorageToolsEngine.formatByteSize(snapshot.apkSizeBytes) else "JVM Test",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Target: ${snapshot.targetDeviceProfile}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Cert SHA-256: ${snapshot.signingCertSha256}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = releaseTagInput,
                        onValueChange = { releaseTagInput = it },
                        label = { Text("Release Tag / Build Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val json = BuildInfraToolsEngine.exportBuildProvenanceJson(snapshot, gates, releaseTagInput)
                                copyProvenanceText(context, "ANIKA Build Provenance JSON", json)
                            },
                            modifier = Modifier.weight(1f).testTag("btn_copy_build_provenance")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy provenance JSON", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                val json = BuildInfraToolsEngine.exportBuildProvenanceJson(snapshot, gates, releaseTagInput)
                                shareProvenanceText(context, "ANIKA Build Provenance ($releaseTagInput)", json)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share provenance JSON", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        items(gates, key = { it.id }) { gate ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (gate.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = if (gate.passed) "Gate passed" else "Gate pending",
                            tint = if (gate.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(gate.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        label = if (gate.passed) "PASS" else "CHECK",
                        tone = if (gate.passed) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(gate.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            TerminalCard {
                Text("CLI BUILD & VERIFICATION COMMANDS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                val cliCmds = """
                    gradle verifyAnikaAll
                    gradle :app:assembleDebug
                    ./scripts/verify_build_infra.sh
                """.trimIndent()
                Text(
                    text = cliCmds,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CryptoAttestorAndBatchQaTab() {
    val context = LocalContext.current
    var payloadInput by rememberSaveable { mutableStateOf("ANIKA INCORPORATED · Garcia Sounds · Release v2.0") }
    var peerDigestInput by rememberSaveable { mutableStateOf("") }
    var batchLinesInput by rememberSaveable {
        mutableStateOf(
            "US-ANI-26-00401\n0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF\n036000291452"
        )
    }

    val digestBundle = remember(payloadInput, peerDigestInput) {
        BuildInfraToolsEngine.computeArtifactDigests(payloadInput, peerDigestInput)
    }
    val batchResults = remember(batchLinesInput) {
        BuildInfraToolsEngine.auditBatchRecords(batchLinesInput)
    }
    val validCount = batchResults.count { it.isValid }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_crypto_batch_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ARTIFACT ATTESTOR & BATCH QA",
                subtitle = "Dual SHA-256/SHA-512/Keccak-256 attestor + bulk ISRC/0x/GS1 validator",
                trailing = { StatusPill(label = "$validCount/${batchResults.size} VALID", tone = StatusTone.SUCCESS) }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = "Artifact attestor", tint = MaterialTheme.colorScheme.primary)
                    Text("1. CRYPTOGRAPHIC ARTIFACT ATTESTOR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = payloadInput,
                    onValueChange = { payloadInput = it },
                    label = { Text("Artifact / ABI / Manifest Payload") },
                    modifier = Modifier.fillMaxWidth().testTag("input_attestor_payload")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = peerDigestInput,
                    onValueChange = { peerDigestInput = it },
                    label = { Text("Optional Expected Digest (0x... compare)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "SHA-256: ${digestBundle.sha256Hex}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Keccak-256: ${digestBundle.keccak256Hex}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                digestBundle.isDigestMatchWithPeer?.let { matched ->
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                        label = if (matched) "DIGEST MATCH VERIFIED" else "DIGEST MISMATCH",
                        tone = if (matched) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val summary = "Payload (${digestBundle.byteLength} bytes)\nSHA-256: ${digestBundle.sha256Hex}\nKeccak-256: ${digestBundle.keccak256Hex}\nSHA-512: ${digestBundle.sha512Hex}"
                        copyProvenanceText(context, "ANIKA Digest Bundle", summary)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_copy_attestor_digests")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy digest bundle", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Digest Bundle (${digestBundle.byteLength} B)")
                }
            }
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAddCheck, contentDescription = "Batch QA", tint = MaterialTheme.colorScheme.primary)
                    Text("2. BATCH ISRC / EVM 0x / GS1 BARCODE QA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = batchLinesInput,
                    onValueChange = { batchLinesInput = it },
                    label = { Text("One ISRC, 0x Address, or UPC/EAN per line") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("input_batch_qa_lines")
                )
            }
        }

        items(batchResults, key = { "${it.lineNumber}-${it.rawInput}" }) { row ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "L${row.lineNumber} · ${row.detectedType}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        label = if (row.isValid) "VALID" else "INVALID",
                        tone = if (row.isValid) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = row.normalizedValue,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = row.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun copyProvenanceText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun shareProvenanceText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
