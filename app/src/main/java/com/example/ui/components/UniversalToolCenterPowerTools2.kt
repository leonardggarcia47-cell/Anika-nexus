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
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Web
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
import androidx.compose.ui.unit.dp
import com.example.domain.NexusPowerTools2Category
import com.example.domain.NexusPowerTools2Engine

@Composable
internal fun PowerTools2WorkbenchSection() {
    var activeCategory by rememberSaveable { mutableStateOf(NexusPowerTools2Category.API_ENGINEERING) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = "Power Tools 2.0", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("9. Power Tools 2.0 (AI Engineering & Security Center)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Advanced API specs, webhook signing, SBOM scans, threat modeling, Web3 contract compliance, build diagnostics, and cryptographic build attestations.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusPowerTools2Category.entries.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(cat.label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_pt2_cat_${cat.id}")
                    )
                }
            }
        }

        when (activeCategory) {
            NexusPowerTools2Category.API_ENGINEERING -> ApiEngineeringSuiteCard()
            NexusPowerTools2Category.SECURITY_SUITE -> AdvancedSecuritySuiteCard()
            NexusPowerTools2Category.WEB3_ENGINEERING -> Web3EngineeringSuiteCard()
            NexusPowerTools2Category.BUILD_AUTOMATION -> BuildAutomationSuiteCard()
            NexusPowerTools2Category.TRUST_PROVENANCE -> TrustProvenanceSuiteCard()
        }
    }
}

@Composable
private fun ApiEngineeringSuiteCard() {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf("ANIKA Nexus Tool Center API") }
    var version by rememberSaveable { mutableStateOf("3.0.0") }
    var baseUrl by rememberSaveable { mutableStateOf("https://nexus.anika.example/v1") }
    var endpoints by rememberSaveable { mutableStateOf("/v1/contract, /v1/ai/stream, /v1/rag/query, /v1/tools/execute") }

    var webhookPayload by rememberSaveable { mutableStateOf("{\"event\":\"contract.deployed\",\"chainId\":8453}") }
    var webhookSig by rememberSaveable { mutableStateOf("sha256=a1b2c3d4e5f6") }
    var webhookSecret by rememberSaveable { mutableStateOf("anika-shared-secret") }

    val openApi = remember(title, version, baseUrl, endpoints) {
        NexusPowerTools2Engine.generateOpenApiSpec(title, version, baseUrl, endpoints)
    }
    val webhook = remember(webhookPayload, webhookSig, webhookSecret) {
        NexusPowerTools2Engine.inspectWebhookPayload(webhookPayload, webhookSig, webhookSecret)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Api, contentDescription = "API Engineering", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("API Engineering Suite", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("API Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = version,
                onValueChange = { version = it },
                label = { Text("Version") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base HTTPS URL") },
                singleLine = true,
                modifier = Modifier.weight(2f)
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = endpoints,
            onValueChange = { endpoints = it },
            label = { Text("Endpoints (comma-separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (openApi.validationPassed) "OPENAPI VALID" else "WARN", if (openApi.validationPassed) StatusTone.SUCCESS else StatusTone.WARNING)
            IconButton(
                onClick = { socCopyClip(context, "OpenAPI 3.1 Spec", openApi.openApiYamlOrJson) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy OpenAPI Spec")
            }
        }
        Text("OpenAPI 3.1 Spec Preview (${openApi.endpointsCount} paths):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(openApi.openApiYamlOrJson.take(350) + "\n…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)

        Spacer(Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Text("Webhook Inspector & Signature Verifier", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = webhookPayload,
            onValueChange = { webhookPayload = it },
            label = { Text("Webhook JSON Payload") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = webhookSig,
                onValueChange = { webhookSig = it },
                label = { Text("Signature Header") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = webhookSecret,
                onValueChange = { webhookSecret = it },
                label = { Text("Secret Key") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        StatusPill(if (webhook.signatureValid) "SIGNATURE MATCH" else "SIGNATURE MISMATCH", if (webhook.signatureValid) StatusTone.SUCCESS else StatusTone.ERROR)
        Text("SHA-256: ${webhook.payloadSha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        Text("Computed HMAC: ${webhook.computedHmacHex}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun AdvancedSecuritySuiteCard() {
    var sbomDeps by rememberSaveable {
        mutableStateOf("com.google.firebase:firebase-ai:16.0.0, com.squareup.okhttp3:okhttp:4.12.0, org.web3j:core:4.10.3")
    }
    var threatSystem by rememberSaveable { mutableStateOf("ANIKA Nexus Universal Tool Center & Base Mainnet Bridge") }

    val sbom = remember(sbomDeps) { NexusPowerTools2Engine.scanDependencySbom(sbomDeps) }
    val threat = remember(threatSystem) { NexusPowerTools2Engine.generateThreatModel(threatSystem) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Security, contentDescription = "Advanced Security", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Advanced Security Suite (SBOM & Threat Model)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = sbomDeps,
            onValueChange = { sbomDeps = it },
            label = { Text("Dependencies (comma-separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (sbom.vulnerableCount == 0) "SBOM CLEAN" else "${sbom.vulnerableCount} VULN", if (sbom.vulnerableCount == 0) StatusTone.SUCCESS else StatusTone.ERROR)
            Text("${sbom.scannedDependenciesCount} packages analyzed", style = MaterialTheme.typography.labelSmall)
        }
        sbom.findings.forEach { f ->
            Text("• $f", style = MaterialTheme.typography.bodySmall, color = if (f.contains("CRITICAL")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Text("Automated Threat Model Generator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = threatSystem,
            onValueChange = { threatSystem = it },
            label = { Text("System Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        StatusPill("Risk Score: ${threat.riskScore} / 100", StatusTone.VOLT)
        Spacer(Modifier.height(4.dp))
        Text("Identified Threats (${threat.identifiedThreats.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        threat.identifiedThreats.forEach { t -> Text("• $t", style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(4.dp))
        Text("Mandatory Mitigations (${threat.recommendedMitigations.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        threat.recommendedMitigations.forEach { m -> Text("✓ $m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun Web3EngineeringSuiteCard() {
    var standard by rememberSaveable { mutableStateOf("ERC-721") }
    var solSource by rememberSaveable {
        mutableStateOf("pragma solidity 0.8.23;\ncontract GarciaNFT is ERC721, Ownable {\n  function balanceOf(address) external view returns (uint256) {}\n  function ownerOf(uint256) external view returns (address) {}\n  function safeTransferFrom(address,address,uint256) external {}\n  function transferFrom(address,address,uint256) external {}\n  function approve(address,uint256) external {}\n  function setApprovalForAll(address,bool) external {}\n  function isApprovedForAll(address,address) external view returns (bool) {}\n}")
    }

    val comp = remember(standard, solSource) { NexusPowerTools2Engine.checkWeb3Compliance(standard, solSource) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Web, contentDescription = "Web3 Engineering", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Web3 Engineering & Compliance Suite", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ERC-20", "ERC-721", "ERC-1155").forEach { std ->
                FilterChip(
                    selected = standard == std,
                    onClick = { standard = std },
                    label = { Text(std) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = solSource,
            onValueChange = { solSource = it },
            label = { Text("Solidity Source Code") },
            minLines = 5,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (comp.passedCompliance) "$standard COMPLIANT" else "MISSING SELECTORS", if (comp.passedCompliance) StatusTone.SUCCESS else StatusTone.ERROR)
            Text("Missing: ${comp.missingMandatorySelectors.size}", style = MaterialTheme.typography.labelSmall)
        }
        comp.recommendations.forEach { r ->
            Text("• $r", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BuildAutomationSuiteCard() {
    var fromVer by rememberSaveable { mutableStateOf("9") }
    var toVer by rememberSaveable { mutableStateOf("10") }
    var errLogInput by rememberSaveable { mutableStateOf("e: Task :app:kspDebugKotlin FAILED\nsymbol not found for Room DAO query") }

    val fromV = fromVer.toIntOrNull() ?: 9
    val toV = toVer.toIntOrNull() ?: 10
    val migration = remember(fromV, toV) { NexusPowerTools2Engine.planDatabaseMigration(fromV, toV) }
    val diagnosis = remember(errLogInput) { NexusPowerTools2Engine.diagnoseBuildFailure(errLogInput) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Build, contentDescription = "Build Automation", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Build Automation & Diagnostics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text("Database Migration Planner (Room v${migration.fromVersion} -> v${migration.toVersion}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = fromVer, onValueChange = { fromVer = it.filter { c -> c.isDigit() } }, label = { Text("From") }, singleLine = true, modifier = Modifier.width(90.dp))
            OutlinedTextField(value = toVer, onValueChange = { toVer = it.filter { c -> c.isDigit() } }, label = { Text("To") }, singleLine = true, modifier = Modifier.width(90.dp))
        }
        Spacer(Modifier.height(4.dp))
        migration.migrationSqlSteps.forEach { step ->
            Text(step, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Text("Build Failure Diagnostic Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = errLogInput,
            onValueChange = { errLogInput = it },
            label = { Text("Gradle Build Error Log") },
            minLines = 2,
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        StatusPill(diagnosis.errorCode, StatusTone.ERROR)
        Text("Module: ${diagnosis.failingModule}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text("Root Cause: ${diagnosis.rootCauseSummary}", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        diagnosis.recommendedFixSteps.forEach { fix ->
            Text("✓ $fix", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TrustProvenanceSuiteCard() {
    val context = LocalContext.current
    var releaseTag by rememberSaveable { mutableStateOf("v3.0.0") }
    var artifactName by rememberSaveable { mutableStateOf("anika-nexus-osckyd.apk") }
    var contentHash by rememberSaveable { mutableStateOf("ANIKA-NEXUS-BUILD-ATTESTATION-PAYLOAD-SHA256-SEALED") }

    val attestation = remember(releaseTag, artifactName, contentHash) {
        NexusPowerTools2Engine.generateBuildAttestation(releaseTag, artifactName, contentHash)
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = "Trust & Provenance", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Trust & Provenance Center (Build Attestations)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = releaseTag,
            onValueChange = { releaseTag = it },
            label = { Text("Release Tag") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = artifactName,
            onValueChange = { artifactName = it },
            label = { Text("Artifact Filename") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = contentHash,
            onValueChange = { contentHash = it },
            label = { Text("Artifact Content / Hash Seed") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill("CRYPTOGRAPHICALLY SIGNED", StatusTone.SUCCESS)
            IconButton(
                onClick = {
                    socCopyClip(
                        context,
                        "Build Attestation Manifest",
                        "Tag: ${attestation.releaseTag}\nSHA256: ${attestation.sha256Checksum}\nKeccak256: ${attestation.keccak256Checksum}\nToken: ${attestation.provenanceToken}"
                    )
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Manifest")
            }
        }
        Text("SHA-256 Checksum:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(attestation.sha256Checksum, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Text("Keccak-256 Checksum (EVM):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(attestation.keccak256Checksum, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Text("Provenance Token: ${attestation.provenanceToken}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
    }
}
