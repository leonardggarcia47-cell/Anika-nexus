package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SmartContractTemplate
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalDevToolCenterEngine
import com.example.ui.AiStreamStatus
import com.example.ui.MainnetExecutionUiState
import com.example.ui.ToolCenterUiActions
import java.util.Locale

@Composable
fun UniversalToolCenterTab(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions,
    onAnalyzeContractTemplate: (SmartContractTemplate, String) -> Unit,
    onStageContractManifest: (SmartContractTemplate, String, Boolean) -> Unit,
    onInspectNftContract: (String, String, String) -> Unit
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val sections = listOf(
        "Overview",
        "AI Streaming",
        "Tool Calling",
        "Structured JSON",
        "RAG Knowledge",
        "TS SDK & Code",
        "Coordinator & ERC",
        "Power Tools",
        "Power Tools 2.0",
        "Power Tools 3.0"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("universal_tool_center_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Universal Developer Tool Center",
                subtitle = "Shared v${UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION} contract · Gemini AI Studio + Meta Muse · Base Mainnet (8453)",
                trailing = {
                    StatusPill(
                        label = if (state.tcBuildConflicts.isEmpty()) "SYNCED" else "${state.tcBuildConflicts.size} CONFLICT",
                        tone = if (state.tcBuildConflicts.isEmpty()) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_tool_center_section_$idx")
                    )
                }
            }
        }

        if (!state.tcStatusMessage.isNullOrBlank()) {
            item {
                TerminalCard(highlightBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Status",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.tcStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (!state.tcErrorMessage.isNullOrBlank()) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.tcErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> item { ToolCenterOverviewSection(state, actions) }
            1 -> item { AiStreamingEngineSection(state, actions) }
            2 -> item { UniversalToolCallingSection(state, actions) }
            3 -> item { StructuredOutputSection(state, actions) }
            4 -> item { RagKnowledgeSection(state, actions) }
            5 -> item { TypeScriptAndCodeWorkshopSection(state, actions) }
            6 -> item {
                CoordinatorAndContractWorkshopSection(
                    state = state,
                    actions = actions,
                    onAnalyzeContractTemplate = onAnalyzeContractTemplate,
                    onStageContractManifest = onStageContractManifest,
                    onInspectNftContract = onInspectNftContract
                )
            }
            7 -> item { PowerToolsWorkbenchSection() }
            8 -> item { PowerTools2WorkbenchSection() }
            9 -> item { PowerTools3WorkbenchSection() }
        }
    }
}

@Composable
private fun ToolCenterOverviewSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    var backendUrl by remember(state.tcBackendUrl) { mutableStateOf(state.tcBackendUrl) }
    // Transient in-memory secret field — never stored via rememberSaveable
    var apiKeyInput by remember { mutableStateOf("") }
    val pendingApprovals = state.tcToolLogs.count { it.status == ToolCallStatus.PENDING_FOUNDER_APPROVAL }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Hub, contentDescription = "Shared Architecture", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "AI Application Toolkit — Contract v${UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "One shared engineering core used by Google AI Studio Gemini, Meta Muse, and the Founder Admin. Role: ${state.activeRole.label} · MFA: ${if (state.mfaVerified) "VERIFIED" else "UNVERIFIED"}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricTile("Shared Tools", "${UniversalDevToolCenterEngine.TOOL_REGISTRY.size}", Modifier.weight(1f))
                MetricTile("Schemas", "${UniversalDevToolCenterEngine.BUILTIN_SCHEMAS.size}", Modifier.weight(1f))
                MetricTile("RAG Docs", "${state.tcKnowledgeDocs.size}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricTile("Tasks", "${state.tcCoordinatorTasks.size}", Modifier.weight(1f))
                MetricTile(
                    "Conflicts",
                    "${state.tcBuildConflicts.size}",
                    Modifier.weight(1f),
                    valueColor = if (state.tcBuildConflicts.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                MetricTile(
                    "Pending MFA",
                    "$pendingApprovals",
                    Modifier.weight(1f),
                    valueColor = if (pendingApprovals == 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }
        }

        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = "Provider Verification", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Provider Verification: trygravity.ai vs Official SDK",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            UniversalDevToolCenterEngine.PROVIDER_VERIFICATION.forEachIndexed { idx, rec ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.cardLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${rec.observedHost} · ${rec.actualProvider}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val tone = when (rec.decision) {
                        "REJECTED_AD_INTERMEDIARY" -> StatusTone.ERROR
                        "APPROVED_OFFICIAL_SDK" -> StatusTone.SUCCESS
                        else -> StatusTone.VOLT
                    }
                    StatusPill(
                        label = when (rec.decision) {
                            "REJECTED_AD_INTERMEDIARY" -> "BLOCKED AD"
                            "APPROVED_OFFICIAL_SDK" -> "OFFICIAL SDK"
                            else -> "NATIVE AI"
                        },
                        tone = tone
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    rec.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Package: ${rec.officialPackageOrSdk} · Docs: ${rec.officialDocsUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        TerminalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudDone, contentDescription = "Remote Toolkit Backend", tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Optional Remote AI Toolkit Backend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                StatusPill(
                    label = if (state.tcBackendKeyConfigured) "KEY SEALED" else "LOCAL ONLY",
                    tone = if (state.tcBackendKeyConfigured) StatusTone.SUCCESS else StatusTone.NEUTRAL
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Connect a deployed HTTPS instance of backend/ai_application_toolkit (Node 22). Blocks private/loopback/metadata and trygravity.ai hosts. X-API-Key is sealed in Android Keystore AES-256-GCM.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text("HTTPS Backend URL (e.g. https://toolkit.anika.example)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_backend_url")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text(if (state.tcBackendKeyConfigured) "Replace X-API-Key (optional)" else "Tenant X-API-Key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("input_tc_backend_api_key")
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        actions.onSaveToolkitBackendConfig(backendUrl, apiKeyInput)
                        apiKeyInput = ""
                    },
                    enabled = !state.tcBusy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_save_backend")
                ) {
                    Text("Save & Seal")
                }
                OutlinedButton(
                    onClick = { actions.onTestToolkitBackendContract() },
                    enabled = !state.tcBusy && state.tcBackendUrl.isNotBlank() && state.tcBackendKeyConfigured,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_test_backend")
                ) {
                    Text("Verify Contract")
                }
                if (state.tcBackendKeyConfigured) {
                    IconButton(
                        onClick = { actions.onClearToolkitApiKey() },
                        modifier = Modifier.size(48.dp).testTag("btn_tc_clear_key")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear sealed API key", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            state.tcBackendContract?.let { summary ->
                Spacer(Modifier.height(8.dp))
                Text(
                    "${summary.detail} · trygravity.ai rejected=${summary.rejectedAdHostFound}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AiStreamingEngineSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    val context = LocalContext.current
    var prompt by rememberSaveable {
        mutableStateOf("Summarize the ANIKA Base Mainnet (8453) execution policy and explain how trygravity.ai differs from the official Vercel AI SDK.")
    }
    var useRag by rememberSaveable { mutableStateOf(true) }
    val isActive = state.tcStreamStatus == AiStreamStatus.LOADING || state.tcStreamStatus == AiStreamStatus.STREAMING

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Streaming Engine", tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("1. AI Streaming Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                StatusPill(
                    label = state.tcStreamStatus.name,
                    tone = when (state.tcStreamStatus) {
                        AiStreamStatus.STREAMING, AiStreamStatus.LOADING -> StatusTone.VOLT
                        AiStreamStatus.SUCCESS -> StatusTone.SUCCESS
                        AiStreamStatus.ERROR -> StatusTone.ERROR
                        AiStreamStatus.IDLE -> StatusTone.NEUTRAL
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Real-time Firebase AI Logic generateContentStream() with automatic failover (gemini-4-hydrogen -> gemini-3.5-flash-lite). Active model: ${state.tcActiveModelName}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Engineering prompt") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_stream_prompt")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ground with permission-aware RAG citations", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = useRag,
                    onCheckedChange = { useRag = it },
                    modifier = Modifier.testTag("switch_tc_stream_rag")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { actions.onStreamGeminiPrompt(prompt, useRag) },
                    enabled = !isActive && prompt.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_stream_gemini")
                ) {
                    if (isActive) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Streaming…")
                    } else {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stream Live")
                    }
                }
                if (isActive) {
                    OutlinedButton(
                        onClick = { actions.onCancelAiStream() },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_stream_stop")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop stream", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else if (state.tcStreamedText.isNotEmpty() || state.tcStreamError != null) {
                    OutlinedButton(
                        onClick = { actions.onClearAiStream() },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_stream_clear")
                    ) {
                        Text("Clear")
                    }
                }
            }
            if (state.tcBackendUrl.isNotBlank() && state.tcBackendKeyConfigured) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { actions.onStreamRemoteBackend(prompt, useRag) },
                    enabled = !isActive && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_stream_remote_sse")
                ) {
                    Text("Stream via Remote Node SSE (/v1/ai/stream)")
                }
            }
        }

        if (!state.tcStreamError.isNullOrBlank()) {
            TerminalCard {
                Text("Streaming Error", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(state.tcStreamError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        if (state.tcStreamedText.isNotEmpty()) {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Output (${state.tcActiveModelName} · ${state.tcStreamedText.length} chars)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { socCopyClip(context, "AI Stream Output", state.tcStreamedText) },
                        modifier = Modifier.size(48.dp).testTag("btn_tc_copy_stream")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy streamed output")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.tcStreamedText,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("text_tc_stream_output")
                )
            }
        }

        if (state.tcStreamCitations.isNotEmpty()) {
            TerminalCard {
                Text(
                    "Retrieved Grounding Citations (${state.tcStreamCitations.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                state.tcStreamCitations.forEach { cit ->
                    Text(
                        "[${cit.docId}#${cit.chunkIndex}] ${cit.title} · score=${String.format(Locale.US, "%.3f", cit.score)} · ${cit.accessScope.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(cit.excerpt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun UniversalToolCallingSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    var selectedBuilder by rememberSaveable { mutableStateOf(SharedBuilderIdentity.GEMINI_AI_STUDIO) }
    var selectedToolIdx by rememberSaveable { mutableIntStateOf(0) }
    val tools = UniversalDevToolCenterEngine.TOOL_REGISTRY
    val currentTool = tools[selectedToolIdx.coerceIn(0, tools.lastIndex)]
    var argsJson by remember(selectedToolIdx) { mutableStateOf(currentTool.sampleArgsJson) }

    val pendingLogs = state.tcToolLogs.filter { it.status == ToolCallStatus.PENDING_FOUNDER_APPROVAL }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Build, contentDescription = "Universal Tool Calling", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("2. Universal Tool Calling", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Shared ${tools.size}-tool registry with RBAC validation & execution audit logs. Privileged tools ALWAYS queue for explicit Founder Human + MFA approval (Gemini/Muse cannot self-approve).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text("Caller Builder Identity", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SharedBuilderIdentity.entries.forEach { builder ->
                    FilterChip(
                        selected = selectedBuilder == builder,
                        onClick = { selectedBuilder = builder },
                        label = { Text(builder.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Registered Tool", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tools.forEachIndexed { idx, spec ->
                    FilterChip(
                        selected = selectedToolIdx == idx,
                        onClick = { selectedToolIdx = idx },
                        label = {
                            Text(if (spec.privileged) "🔒 ${spec.name}" else spec.name, maxLines = 1)
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tc_tool_$idx")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(currentTool.category, if (currentTool.privileged) StatusTone.WARNING else StatusTone.NEUTRAL)
                StatusPill("Min: ${currentTool.minRole.label}", StatusTone.NEUTRAL)
            }
            Spacer(Modifier.height(4.dp))
            Text(currentTool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = argsJson,
                onValueChange = { argsJson = it },
                label = { Text("JSON Arguments") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_tool_args")
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { actions.onExecuteTool(currentTool.name, argsJson, selectedBuilder) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_execute_tool")
            ) {
                Text(if (currentTool.privileged) "Request Privileged Tool (Queues for Founder + MFA)" else "Execute Registered Tool")
            }
        }

        if (pendingLogs.isNotEmpty()) {
            TerminalCard(highlightBorder = true) {
                Text(
                    "Pending Human Founder + MFA Approvals (${pendingLogs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                pendingLogs.forEachIndexed { i, log ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("${log.toolName} · ${log.logId}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Requested by ${log.callerBuilder.label} (${log.callerRole.label}) · ${socFormatTs(log.timestampMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(log.argsJson, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { actions.onReviewToolApproval(log.logId, true) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_approve_${log.logId}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve (MFA)")
                        }
                        OutlinedButton(
                            onClick = { actions.onReviewToolApproval(log.logId, false) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_reject_${log.logId}")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject")
                        }
                    }
                }
            }
        }

        TerminalCard {
            Text("Tool Execution Audit Log (${state.tcToolLogs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (state.tcToolLogs.isEmpty()) {
                Text("No tool calls recorded yet. Execute any registered tool above to populate the Keystore-sealed log.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                state.tcToolLogs.take(15).forEachIndexed { idx, log ->
                    if (idx > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(log.toolName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(
                            label = log.status.label,
                            tone = when (log.status) {
                                ToolCallStatus.EXECUTED, ToolCallStatus.APPROVED_EXECUTED -> StatusTone.SUCCESS
                                ToolCallStatus.PENDING_FOUNDER_APPROVAL -> StatusTone.WARNING
                                ToolCallStatus.DENIED_PERMISSION, ToolCallStatus.REJECTED, ToolCallStatus.INVALID_INPUT -> StatusTone.ERROR
                            }
                        )
                    }
                    Text(
                        "${log.callerBuilder.label} · ${socFormatTs(log.timestampMillis)}${log.approvedBy?.let { " · by $it" }.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(log.outputSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun StructuredOutputSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    val schemas = UniversalDevToolCenterEngine.BUILTIN_SCHEMAS
    var selectedSchemaIdx by rememberSaveable { mutableIntStateOf(0) }
    val schema = schemas[selectedSchemaIdx.coerceIn(0, schemas.lastIndex)]
    var prompt by rememberSaveable { mutableStateOf("Generate a compliant Base Mainnet (8453) record for Garcia Sounds IP Catalog.") }
    var rawJson by remember(selectedSchemaIdx, state.tcStructuredJsonOutput) {
        mutableStateOf(
            state.tcStructuredJsonOutput.takeIf { it.isNotBlank() } ?: schema.sampleJson
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.DataObject, contentDescription = "Structured Output Engine", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("3. Structured Output Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Generates typed JSON via Firebase AI Logic Schema.obj() and validates deterministically against strict schema rules (required fields, enums, ranges, regex patterns).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                schemas.forEachIndexed { idx, def ->
                    FilterChip(
                        selected = selectedSchemaIdx == idx,
                        onClick = {
                            selectedSchemaIdx = idx
                            rawJson = def.sampleJson
                        },
                        label = { Text(def.title, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tc_schema_$idx")
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(schema.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Prompt for typed Gemini generation") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_structured_prompt")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { actions.onGenerateStructuredGemini(schema.id, prompt) },
                enabled = !state.tcStructuredBusy && prompt.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_generate_structured")
            ) {
                if (state.tcStructuredBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Generating via Schema.obj…")
                } else {
                    Text("Generate via Gemini (Schema.obj)")
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                label = { Text("JSON Payload (${schema.id})") },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_structured_json")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { actions.onValidateStructuredJson(schema.id, rawJson) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_tc_validate_json")
                ) {
                    Text("Validate Local Schema")
                }
                OutlinedButton(
                    onClick = { rawJson = schema.sampleJson },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Load Sample")
                }
            }
        }

        state.tcLastStructuredResult?.let { res ->
            TerminalCard(highlightBorder = res.valid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Validation: ${res.schemaId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(if (res.valid) "VALID" else "INVALID", if (res.valid) StatusTone.SUCCESS else StatusTone.ERROR)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "SHA-256: ${res.payloadSha256.take(24)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                if (res.valid) {
                    res.extractedFields.forEach { (k, v) ->
                        Text("$k: $v", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                } else {
                    res.errors.forEach { err ->
                        Text("• $err", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
