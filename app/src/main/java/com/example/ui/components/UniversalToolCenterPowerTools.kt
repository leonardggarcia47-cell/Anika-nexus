package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.AnikaConstants
import com.example.domain.MerkleHashAlgorithm
import com.example.domain.NexusPowerToolsEngine
import com.example.domain.PowerToolKind
import java.util.Locale

@Composable
internal fun PowerToolsWorkbenchSection() {
    var activeTool by rememberSaveable { mutableStateOf(PowerToolKind.TOKEN_BUDGET) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Handyman, contentDescription = "Power Tools Workbench", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("8. Nexus Power Tools (6 Utilities)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Offline, deterministic developer, IP, security, AI, and Base Mainnet tools. Also registered in the shared v3.0.0 Tool Calling catalog for Gemini & Meta Muse.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PowerToolKind.entries.forEach { kind ->
                    FilterChip(
                        selected = activeTool == kind,
                        onClick = { activeTool = kind },
                        label = { Text(kind.label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_power_tool_${kind.id}")
                    )
                }
            }
        }

        when (activeTool) {
            PowerToolKind.TOKEN_BUDGET -> TokenBudgetToolCard()
            PowerToolKind.MERKLE_PROOF -> MerkleProofToolCard()
            PowerToolKind.JSON_INSPECTOR -> JsonInspectorToolCard()
            PowerToolKind.JWT_INSPECTOR -> JwtSafetyToolCard()
            PowerToolKind.REGEX_TESTER -> RegexTesterToolCard()
            PowerToolKind.CALLDATA_DECODER -> CalldataDecoderToolCard()
        }
    }
}

@Composable
private fun TokenBudgetToolCard() {
    var text by rememberSaveable {
        mutableStateOf(
            "Audit ANIKA IP Catalog contract ${AnikaConstants.GARCIA_CONTRACT_ADDRESS} on Base Mainnet (Chain ID 8453). Enforce 0.05 ETH/tx and 0.10 ETH/24h limits."
        )
    }
    var reserveTokens by rememberSaveable { mutableIntStateOf(2048) }
    val estimate = remember(text, reserveTokens) {
        NexusPowerToolsEngine.estimatePromptTokens(text, reserveTokens)
    }

    TerminalCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Speed, contentDescription = "Token Estimator", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("AI Prompt Token Estimator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            StatusPill(
                label = if (estimate.hasPotentialSecret) "SECRET FLAG" else "SAFE SCAN",
                tone = if (estimate.hasPotentialSecret) StatusTone.ERROR else StatusTone.SUCCESS
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Paste prompt, JSON, or code snippet") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().testTag("input_pt_token_text")
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1024, 2048, 4096, 8192).forEach { res ->
                FilterChip(
                    selected = reserveTokens == res,
                    onClick = { reserveTokens = res },
                    label = { Text("Out ${res / 1024}K") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Est. Tokens", "~${estimate.estimatedTokens}", Modifier.weight(1f))
            MetricTile("Words / Chars", "${estimate.wordCount} / ${estimate.characterCount}", Modifier.weight(1f))
            MetricTile("RAG Chunks", "${estimate.suggestedRagChunks}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("UTF-8 Bytes", "${estimate.utf8ByteCount}", Modifier.weight(1f))
            MetricTile("Lines", "${estimate.lineCount}", Modifier.weight(1f))
            MetricTile("Code Density", "${estimate.codeDensityPercent}%", Modifier.weight(1f))
        }
        if (estimate.warnings.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            estimate.warnings.forEach { w ->
                Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("Context Window Utilization (+$reserveTokens output reserve)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        estimate.windowFits.forEach { fit ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fit.label, style = MaterialTheme.typography.labelSmall)
                Text(
                    "${String.format(Locale.US, "%.2f", fit.usagePercent)}% · ${if (fit.fitsWithOutputReserve) "FITS" else "OVER"}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (fit.fitsWithOutputReserve) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            LinearProgressIndicator(
                progress = { (fit.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
            )
        }
    }
}

@Composable
private fun MerkleProofToolCard() {
    val context = LocalContext.current
    var leavesText by rememberSaveable {
        mutableStateOf("IP-GARCIA-001:master-vol1\nIP-GARCIA-002:master-vol2\nIP-GARCIA-003:anika-nexus-core\nIP-GARCIA-004:trademark-seal")
    }
    var targetIndexText by rememberSaveable { mutableStateOf("0") }
    var algorithm by rememberSaveable { mutableStateOf(MerkleHashAlgorithm.KECCAK_256) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var lastBundle by remember { mutableStateOf(NexusPowerToolsEngine.buildMerkleProof(leavesText.lines(), 0, MerkleHashAlgorithm.KECCAK_256).getOrNull()) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AccountTree, contentDescription = "Merkle Proof Builder", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Merkle IP Catalog Proof Builder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "OpenZeppelin-compatible sorted-pair Merkle root, inclusion proof siblings, and independent self-verification.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MerkleHashAlgorithm.entries.forEach { alg ->
                FilterChip(
                    selected = algorithm == alg,
                    onClick = { algorithm = alg },
                    label = { Text(alg.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = leavesText,
            onValueChange = { leavesText = it },
            label = { Text("Catalog Leaves (one ID or hash per line)") },
            minLines = 4,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_merkle_leaves")
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = targetIndexText,
                onValueChange = { targetIndexText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Leaf Index") },
                singleLine = true,
                modifier = Modifier.width(120.dp)
            )
            Button(
                onClick = {
                    val idx = targetIndexText.toIntOrNull() ?: 0
                    NexusPowerToolsEngine.buildMerkleProof(leavesText.lines(), idx, algorithm).fold(
                        onSuccess = { b ->
                            lastBundle = b
                            errorText = null
                            resultText = "Root: ${b.merkleRoot}\nLeaf[${b.targetIndex}]: ${b.targetLeafHash}\nProof: ${b.proofSiblings.joinToString(",")}"
                        },
                        onFailure = { e -> errorText = e.message }
                    )
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_pt_build_merkle")
            ) {
                Text("Build & Verify Proof")
            }
        }
        errorText?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        lastBundle?.let { b ->
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusPill(if (b.selfVerified) "PROOF VERIFIED" else "MISMATCH", if (b.selfVerified) StatusTone.SUCCESS else StatusTone.ERROR)
                IconButton(
                    onClick = {
                        socCopyClip(
                            context,
                            "ANIKA Merkle Proof",
                            resultText ?: "Root: ${b.merkleRoot}\nProof: ${b.proofSiblings}"
                        )
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Merkle proof")
                }
            }
            Text("Root (${b.leafCount} leaves):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(b.merkleRoot, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(4.dp))
            Text("Target Leaf [${b.targetIndex}] (${b.targetRawLeaf}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(b.targetLeafHash, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(4.dp))
            Text("Proof Siblings (${b.proofSiblings.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            b.proofSiblings.forEachIndexed { i, sib ->
                Text("[$i] $sib", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun JsonInspectorToolCard() {
    val context = LocalContext.current
    var rawJson by rememberSaveable {
        mutableStateOf("""{"network":{"name":"Base","chainId":8453},"caps":{"perTxEth":0.05,"dailyEth":0.10},"assets":["IP-001","IP-002"]}""")
    }
    var compareJson by rememberSaveable {
        mutableStateOf("""{"network":{"name":"Base Mainnet","chainId":8453},"caps":{"perTxEth":0.05,"dailyEth":0.10},"assets":["IP-001","IP-002","IP-003"]}""")
    }
    var queryPath by rememberSaveable { mutableStateOf("$.network.chainId") }
    var outcome by remember { mutableStateOf(NexusPowerToolsEngine.inspectAndDiffJson(rawJson, queryPath, compareJson)) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DataObject, contentDescription = "JSON Tool", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("JSON Canonicalizer, Path & Diff", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = rawJson,
            onValueChange = { rawJson = it },
            label = { Text("Primary JSON") },
            minLines = 3,
            maxLines = 7,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_json_left")
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = queryPath,
            onValueChange = { queryPath = it },
            label = { Text("Path Query (e.g. $.assets[0] or $.network.chainId)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_pt_json_path")
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = compareJson,
            onValueChange = { compareJson = it },
            label = { Text("Compare Against JSON (optional structural diff)") },
            minLines = 2,
            maxLines = 6,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { outcome = NexusPowerToolsEngine.inspectAndDiffJson(rawJson, queryPath, compareJson) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_pt_run_json")
            ) {
                Text("Format, Hash & Diff")
            }
            OutlinedButton(
                onClick = {
                    outcome.getOrNull()?.let { res ->
                        rawJson = res.prettyJson
                        socCopyClip(context, "Canonical JSON", res.prettyJson)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Copy Pretty")
            }
        }
        outcome.fold(
            onSuccess = { res ->
                Spacer(Modifier.height(8.dp))
                Text(
                    "Type: ${res.topLevelType}(${res.keyOrElementCount}) · Canonical SHA-256: ${res.canonicalSha256.take(20)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Query ${res.queryPath} -> ${res.queryMatch ?: "<not found>"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                if (res.diffEntries.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Structural Diff (${res.diffEntries.size} change(s)):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    res.diffEntries.take(15).forEach { d ->
                        Text(
                            "[${d.kind}] ${d.path}: ${d.beforeValue ?: "∅"} -> ${d.afterValue ?: "∅"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            onFailure = { e ->
                Spacer(Modifier.height(6.dp))
                Text(e.message ?: "JSON error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        )
    }
}

@Composable
private fun JwtSafetyToolCard() {
    // Transient remember only — never persist bearer tokens via rememberSaveable
    var tokenInput by remember {
        mutableStateOf("eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJmb3VuZGVyIiwiaXNzIjoiYW5pa2EtbmV4dXMiLCJleHAiOjE5MDAwMDAwMDB9.sampleSignatureMasked0000")
    }
    var reportResult by remember { mutableStateOf(NexusPowerToolsEngine.inspectJwtToken(tokenInput)) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Key, contentDescription = "JWT Safety Inspector", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("JWT & Token Safety Inspector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Strictly offline Base64URL inspection held only in volatile memory. Checks alg:none, embedded keys, expiry, and leaked secret claims.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            label = { Text("JWT (header.payload.signature)") },
            minLines = 3,
            maxLines = 5,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_jwt")
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { reportResult = NexusPowerToolsEngine.inspectJwtToken(tokenInput) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_pt_inspect_jwt")
            ) {
                Text("Inspect Offline")
            }
            OutlinedButton(
                onClick = {
                    tokenInput = ""
                    reportResult = Result.failure(IllegalArgumentException("Cleared from memory."))
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Clear")
            }
        }
        reportResult.fold(
            onSuccess = { rep ->
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("alg=${rep.algorithm} · typ=${rep.tokenType}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                    StatusPill(rep.riskSeverity.name, severityTone(rep.riskSeverity))
                }
                Text("Signature: ${rep.signaturePreviewMasked}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                rep.findings.forEach { f ->
                    Text("• $f", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(6.dp))
                Text("Payload:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(rep.payloadPretty, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            },
            onFailure = { e ->
                Spacer(Modifier.height(6.dp))
                Text(e.message ?: "Invalid JWT", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        )
    }
}

@Composable
private fun RegexTesterToolCard() {
    var pattern by rememberSaveable { mutableStateOf("0x[0-9a-fA-F]{40}") }
    var sampleText by rememberSaveable {
        mutableStateOf("Founder: ${AnikaConstants.FOUNDER_WALLET_ADDRESS}\nCatalog: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS}")
    }
    var ignoreCase by rememberSaveable { mutableStateOf(false) }
    var multiline by rememberSaveable { mutableStateOf(true) }
    val result = remember(pattern, sampleText, ignoreCase, multiline) {
        NexusPowerToolsEngine.testRegexPattern(pattern, sampleText, ignoreCase, multiline)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.FindInPage, contentDescription = "Regex & ReDoS Guard", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Regex Live Tester & ReDoS Guard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = pattern,
            onValueChange = { pattern = it },
            label = { Text("Regular Expression Pattern") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_regex_pattern")
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ignore Case", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(4.dp))
                Switch(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Multiline", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(4.dp))
                Switch(checked = multiline, onCheckedChange = { multiline = it })
            }
        }
        OutlinedTextField(
            value = sampleText,
            onValueChange = { sampleText = it },
            label = { Text("Test Input") },
            minLines = 3,
            maxLines = 6,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_regex_sample")
        )
        Spacer(Modifier.height(8.dp))
        result.fold(
            onSuccess = { rep ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Matches: ${rep.matchCount}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    StatusPill("ReDoS: ${rep.redosSeverity.name}", severityTone(rep.redosSeverity))
                }
                rep.redosWarnings.forEach { w ->
                    Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(4.dp))
                rep.matches.take(12).forEach { m ->
                    Text(
                        "#${m.index} [${m.start}..${m.endExclusive}): ${m.matchedText}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            onFailure = { e ->
                Text(e.message ?: "Regex error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        )
    }
}

@Composable
private fun CalldataDecoderToolCard() {
    val sampleUnlimitedApprove =
        "0x095ea7b30000000000000000000000002e85106e70b556bc88dd36131a2650b1bd81df16ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"
    val sampleSetApprovalAll =
        "0xa22cb46500000000000000000000000094f1a95d6f2c29a4a1ac98e5fe25ffd70e8a64bf0000000000000000000000000000000000000000000000000000000000000001"
    var calldata by rememberSaveable { mutableStateOf(sampleUnlimitedApprove) }
    val decoded = remember(calldata) { NexusPowerToolsEngine.decodeCalldataHex(calldata) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Memory, contentDescription = "EVM Calldata Decoder", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Base Mainnet Calldata Decoder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Decodes 4-byte Keccak selectors across 34 canonical EVM/ERC/Proxy signatures & flags unlimited approvals before signing.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { calldata = sampleUnlimitedApprove },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Max approve()")
            }
            OutlinedButton(
                onClick = { calldata = sampleSetApprovalAll },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("ApprovalForAll")
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = calldata,
            onValueChange = { calldata = it },
            label = { Text("Raw 0x Transaction Calldata") },
            minLines = 3,
            maxLines = 6,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("input_pt_calldata")
        )
        Spacer(Modifier.height(8.dp))
        decoded.fold(
            onSuccess = { rep ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${rep.selector} · ${rep.category}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                    StatusPill(rep.riskSeverity.name, severityTone(rep.riskSeverity))
                }
                Text(
                    rep.matchedSignature ?: "Unknown selector (${rep.selector})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(rep.riskSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                rep.warnings.forEach { w ->
                    Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (rep.words.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("32-Byte ABI Words (${rep.words.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    rep.words.forEach { w ->
                        val interp = when {
                            w.isMaxUint256 -> "MAX_UINT256 (UNLIMITED)"
                            w.asAddressCandidate != null -> "addr: ${w.asAddressCandidate}"
                            else -> "uint256: ${w.asUint256}"
                        }
                        Text(
                            "word[${w.wordIndex}] -> $interp",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            onFailure = { e ->
                Text(e.message ?: "Calldata error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        )
    }
}
