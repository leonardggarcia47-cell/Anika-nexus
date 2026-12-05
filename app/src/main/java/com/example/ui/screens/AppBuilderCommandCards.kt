package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExternalAppRegistryEntity
import com.example.domain.BuilderPlatformOrigin
import com.example.domain.ConnectorAuthState
import com.example.domain.ConnectorStatusSnapshot
import com.example.domain.DiscoveredSourceFile
import com.example.domain.MuseCapabilityStatus
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.PendingAmber

fun authStateToTone(state: ConnectorAuthState): StatusTone = when (state) {
    ConnectorAuthState.AUTHENTICATED -> StatusTone.SUCCESS
    ConnectorAuthState.REPO_WORKFLOW_ONLY -> StatusTone.VOLT
    ConnectorAuthState.CONFIGURED_UNVERIFIED -> StatusTone.WARNING
    ConnectorAuthState.AUTH_ERROR -> StatusTone.ERROR
    ConnectorAuthState.DISCONNECTED -> StatusTone.NEUTRAL
}

fun capabilityStatusToTone(status: MuseCapabilityStatus): StatusTone = when (status) {
    MuseCapabilityStatus.VERIFIED -> StatusTone.SUCCESS
    MuseCapabilityStatus.OPERATIONAL -> StatusTone.VOLT
    MuseCapabilityStatus.TESTED -> StatusTone.WARNING
    MuseCapabilityStatus.BLOCKED -> StatusTone.ERROR
    MuseCapabilityStatus.IMPLEMENTED, MuseCapabilityStatus.PLANNED -> StatusTone.NEUTRAL
}

@Composable
fun PlatformDistributionBar(
    apps: List<ExternalAppRegistryEntity>,
    modifier: Modifier = Modifier
) {
    val lovable = apps.count { it.platformOrigin == BuilderPlatformOrigin.LOVABLE.name }
    val replit = apps.count { it.platformOrigin == BuilderPlatformOrigin.REPLIT.name }
    val github = apps.count { it.platformOrigin == BuilderPlatformOrigin.GITHUB.name }
    val gitlab = apps.count { it.platformOrigin == BuilderPlatformOrigin.GITLAB.name }
    val hybrid = apps.count { it.platformOrigin == BuilderPlatformOrigin.HYBRID_SYNCED.name }
    val total = maxOf(1, apps.size)

    val segments = listOf(
        Triple("Lovable", lovable, Color(0xFFFF6B9D)),
        Triple("Replit", replit, Color(0xFFFB923C)),
        Triple("GitHub", github, ElectricVolt),
        Triple("GitLab", gitlab, Color(0xFFA78BFA)),
        Triple("Hybrid", hybrid, ConfirmedEmerald)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            drawRoundRect(
                color = Color(0xFF1F242D),
                cornerRadius = CornerRadius(12f, 12f),
                size = size
            )
            if (apps.isNotEmpty()) {
                var offsetX = 0f
                segments.filter { it.second > 0 }.forEach { (_, count, color) ->
                    val segWidth = (count.toFloat() / total.toFloat()) * size.width
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(offsetX, 0f),
                        size = Size(segWidth.coerceAtLeast(6f), size.height),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    offsetX += segWidth
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            segments.forEach { (label, count, color) ->
                Text(
                    text = "$label:$count",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (count > 0) color else Color(0xFF6B7280),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun HealthRadialGauge(
    score: Int,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color(0xFF1F2937),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = accentColor,
                    startAngle = 135f,
                    sweepAngle = 270f * (score.coerceIn(0, 100) / 100f),
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = "$score",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD1D5DB),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AnikaFiveLayerArchitectureCard(
    lovableState: ConnectorAuthState,
    replitState: ConnectorAuthState,
    githubState: ConnectorAuthState,
    registeredAppCount: Int,
    modifier: Modifier = Modifier
) {
    val layers = listOf(
        Triple("1. Lovable", "Existing project discovery & management", lovableState.label to authStateToTone(lovableState)),
        Triple("2. Replit", "Application development & deployment connector", replitState.label to authStateToTone(replitState)),
        Triple("3. GitHub", "Shared source-code synchronization", githubState.label to authStateToTone(githubState)),
        Triple("4. Meta Muse", "Central development intelligence & orchestration", "ACTIVE" to StatusTone.VOLT),
        Triple("5. ANIKA NEXUS", "Unified application registry ($registeredAppCount apps)", "ROOM v7" to StatusTone.SUCCESS)
    )
    TerminalCard(modifier = modifier.testTag("card_anika_five_layer_architecture")) {
        Text(
            text = "ANIKA INC 5-LAYER INTEGRATION ARCHITECTURE",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ElectricVolt,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))
        layers.forEach { (layer, role, badge) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(layer, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(role, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = badge.first, tone = badge.second)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Strict vendor boundary: external sponsored listings and third-party agencies are excluded from ANIKA integrations.",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF6B7280)
        )
    }
}

@Composable
fun PlatformConnectorCard(
    snapshot: ConnectorStatusSnapshot,
    showEndpointField: Boolean,
    endpointPlaceholder: String,
    tokenPlaceholder: String,
    primaryActionLabel: String,
    testTagPrefix: String,
    onConnect: (endpoint: String, token: String) -> Unit,
    onDisconnect: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    tertiaryActionLabel: String? = null,
    onTertiaryAction: (() -> Unit)? = null,
    onInvokeMcpTool: ((String) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var endpointInput by remember(snapshot.endpointUrl) { mutableStateOf(snapshot.endpointUrl) }
    var tokenInput by remember { mutableStateOf("") }

    TerminalCard(
        highlightBorder = snapshot.authState == ConnectorAuthState.AUTHENTICATED,
        modifier = Modifier.testTag("connector_card_$testTagPrefix")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = snapshot.platformName.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = snapshot.serviceId,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricVolt,
                    fontFamily = FontFamily.Monospace
                )
            }
            StatusPill(label = snapshot.authState.label, tone = authStateToTone(snapshot.authState))
            IconButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag("btn_expand_$testTagPrefix")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle ${snapshot.platformName} settings",
                    tint = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = snapshot.connectionMode,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF93C5FD),
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = snapshot.honestStatusNote,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD1D5DB)
        )
        if (!snapshot.grantedScopes.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Scopes: ${snapshot.grantedScopes} · Vault: ${snapshot.maskedTokenPreview}",
                style = MaterialTheme.typography.labelSmall,
                color = ConfirmedEmerald,
                fontFamily = FontFamily.Monospace
            )
        } else if (snapshot.maskedTokenPreview != "Not connected") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Vault token: ${snapshot.maskedTokenPreview}",
                style = MaterialTheme.typography.labelSmall,
                color = PendingAmber,
                fontFamily = FontFamily.Monospace
            )
        }
        if (snapshot.availableMcpTools.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (onInvokeMcpTool != null) {
                    "MCP Tools (${snapshot.availableMcpTools.size}) — tap to run (redacted):"
                } else {
                    "MCP Tools (${snapshot.availableMcpTools.size}): ${snapshot.availableMcpTools.take(6).joinToString(", ")}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = ConfirmedEmerald,
                fontFamily = FontFamily.Monospace
            )
            if (onInvokeMcpTool != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(snapshot.availableMcpTools.take(12)) { toolName ->
                        AssistChip(
                            onClick = { onInvokeMcpTool(toolName) },
                            label = { Text(toolName, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Run $toolName",
                                    tint = ConfirmedEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
        if (!snapshot.lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = snapshot.lastError,
                style = MaterialTheme.typography.labelSmall,
                color = AlertCrimson
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Capabilities: ${snapshot.capabilitySummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9CA3AF)
                )
                if (showEndpointField) {
                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = { endpointInput = it },
                        label = { Text(endpointPlaceholder) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_endpoint_$testTagPrefix")
                    )
                }
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(tokenPlaceholder) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_token_$testTagPrefix")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onConnect(endpointInput, tokenInput)
                            tokenInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_connect_$testTagPrefix")
                    ) {
                        Text(primaryActionLabel, color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (snapshot.maskedTokenPreview != "Not connected") {
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_disconnect_$testTagPrefix")
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = "Disconnect ${snapshot.platformName}", tint = AlertCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_secondary_$testTagPrefix")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(secondaryActionLabel)
                    }
                }
                if (tertiaryActionLabel != null && onTertiaryAction != null) {
                    OutlinedButton(
                        onClick = onTertiaryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_tertiary_$testTagPrefix")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tertiaryActionLabel)
                    }
                }
            }
        }
    }
}

@Composable
fun RegisteredExternalAppCard(
    app: ExternalAppRegistryEntity,
    isSelected: Boolean,
    sampleFiles: List<DiscoveredSourceFile>,
    onSelect: () -> Unit,
    onReInspect: () -> Unit,
    onProbeDeploy: () -> Unit,
    onCompareBranches: (base: String, head: String) -> Unit,
    onOpenFile: (String) -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(isSelected) { mutableStateOf(isSelected) }
    var headBranchInput by remember { mutableStateOf("") }

    TerminalCard(
        highlightBorder = isSelected,
        modifier = Modifier.testTag("registry_app_card_${app.applicationId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onSelect()
                    expanded = !expanded
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.applicationName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "${app.platformOrigin} · ${app.primaryLanguage} · Health ${app.healthScore}/100",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricVolt,
                    fontFamily = FontFamily.Monospace
                )
            }
            StatusPill(
                label = app.securityStatus,
                tone = when (app.securityStatus) {
                    "VERIFIED_CLEAN" -> StatusTone.SUCCESS
                    "REVIEW_WARNINGS" -> StatusTone.WARNING
                    "ACTION_REQUIRED" -> StatusTone.ERROR
                    else -> StatusTone.NEUTRAL
                }
            )
            IconButton(onClick = { onSelect(); expanded = !expanded }) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand ${app.applicationName}",
                    tint = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${app.frontendFramework} · ${app.backendFramework} · ${app.databaseTechnology}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD1D5DB),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RegistryFieldRow("App ID", app.applicationId)
                RegistryFieldRow("Workspace / Project", "${app.workspaceId.ifBlank { "—" }} / ${app.projectId.ifBlank { "—" }}")
                RegistryFieldRow("Repository", app.repositoryUrl.ifBlank { "Not linked" })
                RegistryFieldRow("Auth Provider", app.authProvider)
                RegistryFieldRow("Deployment", "${app.deploymentProvider} (${app.applicationUrl.ifBlank { "no URL" }})")
                RegistryFieldRow("Synced Commit", "${app.lastSyncedCommit} (${app.defaultBranch})")
                RegistryFieldRow("Last Inspected", if (app.lastInspectionDateMs > 0) formatTimestamp(app.lastInspectionDateMs) else "Pending")
                RegistryFieldRow("Build / Test", "${app.buildStatus} · ${app.testStatus}")
                RegistryFieldRow("Permissions", app.ownershipPermissions)
                if (app.detectionSignals.isNotBlank()) {
                    RegistryFieldRow("Signals", app.detectionSignals)
                }
                Text(
                    text = app.sourceOfTruthNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = ConfirmedEmerald,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onReInspect,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Inspect", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onProbeDeploy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Probe URL", fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove from local registry", tint = AlertCrimson)
                    }
                }

                if (app.repositoryUrl.contains("github.com", true)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        OutlinedTextField(
                            value = headBranchInput,
                            onValueChange = { headBranchInput = it },
                            label = { Text("Compare branch/SHA vs ${app.defaultBranch}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onCompareBranches(app.defaultBranch, headBranchInput) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Diff", fontSize = 12.sp)
                        }
                    }
                }

                if (sampleFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Inspect Source Files (${sampleFiles.size} sampled, auto-redacted):",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricVolt,
                        fontWeight = FontWeight.Bold
                    )
                    sampleFiles.take(8).forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .background(Color(0xFF0A0D12), RoundedCornerShape(6.dp))
                                .border(0.5.dp, Color(0xFF28303E), RoundedCornerShape(6.dp))
                                .clickable { onOpenFile(file.path) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = file.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE5E7EB),
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${file.sizeBytes} B",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9CA3AF),
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistryFieldRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9CA3AF),
            modifier = Modifier.width(120.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
    }
}
