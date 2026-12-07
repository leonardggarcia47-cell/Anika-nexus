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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.PowerTool3Category
import com.example.domain.NexusPowerTools3Engine

@Composable
internal fun PowerTools3WorkbenchSection() {
    var activeCategory by rememberSaveable { mutableStateOf(PowerTool3Category.CODE_ENGINEERING) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Power Tools 3.0", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("10. Power Tools 3.0 — Autonomous Software Factory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Autonomous code repairs, live API lab testing, Web3 deployment simulation on Base (8453), build factory packaging, and Gemini + Muse collaboration merge engine.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PowerTool3Category.entries.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(cat.label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_pt3_cat_${cat.id}")
                    )
                }
            }
        }

        when (activeCategory) {
            PowerTool3Category.CODE_ENGINEERING -> AutonomousCodeCard()
            PowerTool3Category.API_LAB -> ApiLabCard()
            PowerTool3Category.WEB3_LAB -> Web3LabCard()
            PowerTool3Category.BUILD_FACTORY -> BuildFactoryCard()
            PowerTool3Category.COLLAB_ENGINE -> CollabEngineCard()
        }
    }
}

@Composable
private fun AutonomousCodeCard() {
    val context = LocalContext.current
    var moduleName by rememberSaveable { mutableStateOf("AnikaRepository.kt") }
    var flaw by rememberSaveable { mutableStateOf("Potential NullPointerException when dao query returns null list") }
    var sourceSnippet by rememberSaveable { mutableStateOf("fun load() { val items = dao.getAll(); process(items); }") }

    val report = remember(moduleName, flaw, sourceSnippet) {
        NexusPowerTools3Engine.generateCodeRepairAndPatch(moduleName, sourceSnippet, flaw)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Code, contentDescription = "Code Engineering", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Autonomous Code Engineering & Repair", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = moduleName,
            onValueChange = { moduleName = it },
            label = { Text("Target Module") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = flaw,
            onValueChange = { flaw = it },
            label = { Text("Detected Flaw Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = sourceSnippet,
            onValueChange = { sourceSnippet = it },
            label = { Text("Source Code Snippet") },
            minLines = 2,
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (report.verifiedSafe) "PATCH VERIFIED SAFE" else "REVIEW REQUIRED", StatusTone.SUCCESS)
            IconButton(
                onClick = { socCopyClip(context, "Autonomous Repair Patch", report.patchDiff) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Patch")
            }
        }
        Text("Generated Patch Diff:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(report.patchDiff, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Text("Generated Regression Test:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(report.generatedRegressionTest, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ApiLabCard() {
    var url by rememberSaveable { mutableStateOf("https://nexus.anika.example/v1/contract") }
    var method by rememberSaveable { mutableStateOf("GET") }
    var auth by rememberSaveable { mutableStateOf("Bearer anika-token-secret") }

    val result = remember(url, method, auth) {
        NexusPowerTools3Engine.runApiLabTest(url, method, auth)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Memory, contentDescription = "API Lab", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("API Engineering Lab & Live Simulation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Endpoint URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = method,
                onValueChange = { method = it },
                label = { Text("Method") },
                singleLine = true,
                modifier = Modifier.width(110.dp)
            )
            OutlinedTextField(
                value = auth,
                onValueChange = { auth = it },
                label = { Text("Auth Header") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill("HTTP ${result.httpStatus}", if (result.passed) StatusTone.SUCCESS else StatusTone.ERROR)
            Text("${result.latencyMs} ms latency", style = MaterialTheme.typography.labelSmall)
        }
        Text("Response Body Preview:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(result.responseBodyPreview, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun Web3LabCard() {
    var cName by rememberSaveable { mutableStateOf("GarciaVault") }
    var argHex by rememberSaveable { mutableStateOf("0x0000000000000000000000002e85106e70b556bc88dd36131a2650b1bd81df16") }
    var ethWei by rememberSaveable { mutableStateOf("10000000000000000") } // 0.01 ETH

    val sim = remember(cName, argHex, ethWei) {
        NexusPowerTools3Engine.simulateWeb3Deployment(cName, argHex, ethWei)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Build, contentDescription = "Web3 Lab", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Web3 Deployment Laboratory (Base 8453)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = cName,
            onValueChange = { cName = it },
            label = { Text("Contract Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = argHex,
            onValueChange = { argHex = it },
            label = { Text("Constructor Args (Hex)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = ethWei,
            onValueChange = { ethWei = it.filter { c -> c.isDigit() } },
            label = { Text("Value (Wei)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (sim.policyCheckPassed) "POLICY PASSED" else "POLICY BLOCKED", if (sim.policyCheckPassed) StatusTone.SUCCESS else StatusTone.ERROR)
            Text("Est. Gas: ${sim.gasEstimated}", style = MaterialTheme.typography.labelSmall)
        }
        Text(sim.summary, style = MaterialTheme.typography.bodySmall)
        if (sim.policyCheckPassed) {
            Spacer(Modifier.height(4.dp))
            Text("Verified Hash: ${sim.verifiedDeploymentHash}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun BuildFactoryCard() {
    val context = LocalContext.current
    var projectName by rememberSaveable { mutableStateOf("AnikaNexusOS") }
    var platform by rememberSaveable { mutableStateOf("Android App Bundle (.aab)") }

    val pkg = remember(projectName, platform) {
        NexusPowerTools3Engine.packageBuildFactoryRelease(projectName, platform)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Memory, contentDescription = "Build Factory", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Autonomous Build Factory", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = projectName,
            onValueChange = { projectName = it },
            label = { Text("Project Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = platform,
            onValueChange = { platform = it },
            label = { Text("Target Platform") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill("PACKAGED (${pkg.packageSizeKb / 1024} MB)", StatusTone.SUCCESS)
            IconButton(
                onClick = { socCopyClip(context, "Build Factory Manifest", "Project: ${pkg.projectName}\nSHA256: ${pkg.checksumSha256}\nArtifacts: ${pkg.artifactsGenerated}") },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Package Details")
            }
        }
        Text("Modules Built: ${pkg.modulesBuilt} · Checksum: ${pkg.checksumSha256.take(20)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Text("Generated Artifacts (${pkg.artifactsGenerated.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        pkg.artifactsGenerated.forEach { art -> Text("• $art", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
    }
}

@Composable
private fun CollabEngineCard() {
    var taskId by rememberSaveable { mutableStateOf("TSK-COLLAB-01") }
    var geminiCode by rememberSaveable { mutableStateOf("val apiLimit = 0.05;\nval activeChain = 8453;") }
    var museCode by rememberSaveable { mutableStateOf("val apiLimit = 0.05;\nval activeChain = 8453;\nval verified = true;") }

    val collab = remember(taskId, geminiCode, museCode) {
        NexusPowerTools3Engine.reconcileGeminiAndMuseProposal(taskId, geminiCode, museCode)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Hub, contentDescription = "Collab Engine", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Gemini + Muse Collaboration & Merge Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = taskId,
            onValueChange = { taskId = it },
            label = { Text("Coordinated Task ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = geminiCode,
            onValueChange = { geminiCode = it },
            label = { Text("Gemini Proposal Code") },
            minLines = 2,
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = museCode,
            onValueChange = { museCode = it },
            label = { Text("Meta Muse Proposal Code") },
            minLines = 2,
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(collab.reconciliationStrategy, if (collab.conflictDetected) StatusTone.WARNING else StatusTone.SUCCESS)
            Text("Conflict: ${collab.conflictDetected}", style = MaterialTheme.typography.labelSmall)
        }
        Text("Reconciled Merge Result:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(collab.mergedContent, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}
