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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AgentDepartment
import com.example.domain.AgentRuntimeStatus
import com.example.domain.AnikaConstants
import com.example.domain.DelegationTaskStatus
import com.example.domain.GatewayConnectionStatus
import com.example.domain.KnowledgeVerificationTier
import com.example.domain.MemoryScope
import com.example.domain.UniversalDepartmentRegistry
import com.example.ui.MainnetExecutionUiState
import com.example.ui.UniversalPlatformUiActions

@Composable
fun UniversalAgentRuntimeTab(
    state: MainnetExecutionUiState,
    actions: UniversalPlatformUiActions
) {
    var subView by rememberSaveable { mutableIntStateOf(0) } // 0=Directory, 1=Tasks, 2=A2A Mail, 3=Memory
    var selectedDeptCode by rememberSaveable { mutableStateOf("ALL") }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val connectedIds = remember(state.universalGatewayProviders) {
        state.universalGatewayProviders
            .filter { it.status == GatewayConnectionStatus.CONNECTED_LIVE }
            .map { it.providerId }
            .toSet()
    }
    val allAgents = UniversalDepartmentRegistry.ALL_AGENTS
    val operationalCount = remember(connectedIds, state.socEmergencyPauseActive) {
        allAgents.count { it.runtimeStatus(connectedIds, state.socEmergencyPauseActive) == AgentRuntimeStatus.OPERATIONAL }
    }
    val filteredAgents = remember(selectedDeptCode, searchQuery) {
        allAgents.filter { a ->
            (selectedDeptCode == "ALL" || a.department.code == selectedDeptCode) &&
                (searchQuery.isBlank() ||
                    a.displayName.contains(searchQuery, ignoreCase = true) ||
                    a.agentId.contains(searchQuery, ignoreCase = true) ||
                    a.summary.contains(searchQuery, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_universal_agent_runtime"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.universal_agent_network_title),
                subtitle = "${allAgents.size} agents · 8 departments · ${AnikaConstants.PRIMARY_IDENTITY_ENS}",
                trailing = {
                    StatusPill(
                        label = "$operationalCount/${allAgents.size} ACTIVE",
                        tone = if (state.socEmergencyPauseActive) StatusTone.ERROR else StatusTone.SUCCESS
                    )
                }
            )
        }

        item {
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        MetricTile("TOTAL AGENTS", "${allAgents.size}")
                        Text("8 departments", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        MetricTile("OPERATIONAL", "$operationalCount")
                        Text("Local / AI ready", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        MetricTile("TASKS", "${state.universalAgentTasks.size}")
                        Text("${state.universalAgentMessages.size} A2A msgs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        state.universalStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss error")
                        }
                    }
                }
            }
        }

        item {
            val modes = listOf("70 Agents (8 Depts)", "Task Delegation", "A2A / MCP Mail", "Memory & Knowledge")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modes.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = subView == idx,
                        onClick = { subView = idx },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_agent_mode_$idx")
                    )
                }
            }
        }

        when (subView) {
            0 -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search agent name, ID, or capability") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_agent_search")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedDeptCode == "ALL",
                            onClick = { selectedDeptCode = "ALL" },
                            label = { Text("All (${allAgents.size})") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        AgentDepartment.entries.forEach { dept ->
                            val count = UniversalDepartmentRegistry.byDepartment(dept).size
                            FilterChip(
                                selected = selectedDeptCode == dept.code,
                                onClick = { selectedDeptCode = dept.code },
                                label = { Text("${dept.code} ($count)") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                items(filteredAgents, key = { it.agentId }) { agent ->
                    val status = agent.runtimeStatus(connectedIds, state.socEmergencyPauseActive)
                    val tone = when (status) {
                        AgentRuntimeStatus.OPERATIONAL -> StatusTone.SUCCESS
                        AgentRuntimeStatus.AWAITING_PROVIDER_CREDENTIALS -> StatusTone.WARNING
                        AgentRuntimeStatus.PAUSED -> StatusTone.ERROR
                    }
                    TerminalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(agent.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${agent.agentId} · ${agent.department.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            StatusPill(status.label, tone)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(agent.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Protocols: ${agent.protocols.joinToString(" · ")} | Role: ${agent.minRole.label} | Wallet: ${agent.walletTier.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Subscriptions: ${agent.subscribedEvents.size} event topics · Portfolio: ${agent.portfolioAccess} · Non-autonomous gate",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            1 -> {
                item {
                    AgentTaskDelegationCard(state = state, actions = actions)
                }
                items(state.universalAgentTasks, key = { it.taskId }) { task ->
                    val tone = when (task.status) {
                        DelegationTaskStatus.COMPLETED -> StatusTone.SUCCESS
                        DelegationTaskStatus.FAILED -> StatusTone.ERROR
                        DelegationTaskStatus.AWAITING_FOUNDER_APPROVAL -> StatusTone.WARNING
                        DelegationTaskStatus.IN_PROGRESS -> StatusTone.VOLT
                        DelegationTaskStatus.QUEUED -> StatusTone.NEUTRAL
                    }
                    TerminalCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${task.taskId} · ${task.fromAgentId} → ${task.toAgentId}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                            }
                            StatusPill(task.status.label, tone)
                        }
                        if (task.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (task.dependsOnTaskId != null || task.linkedUniversalAssetId != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                listOfNotNull(
                                    task.dependsOnTaskId?.let { "Depends on: $it" },
                                    task.linkedUniversalAssetId?.let { "Asset: $it" }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (task.status != DelegationTaskStatus.COMPLETED) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { actions.onAdvanceTask(task.taskId, DelegationTaskStatus.IN_PROGRESS, "Started by operator") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Start") }
                                Button(
                                    onClick = { actions.onAdvanceTask(task.taskId, DelegationTaskStatus.COMPLETED, "Completed & emitted to Event Bus") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Complete") }
                            }
                        }
                    }
                }
            }

            2 -> {
                item { AgentMessageComposerCard(actions = actions) }
                items(state.universalAgentMessages, key = { it.messageId }) { msg ->
                    TerminalCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${msg.fromAgentId} → ${msg.toAgentId}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                            StatusPill(msg.protocol, StatusTone.NEUTRAL)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(msg.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(msg.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("SHA-256: ${msg.payloadSha256.take(16)}… · ${formatTimestamp(msg.timestampMillis)}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            else -> {
                item { UniversalMemoryComposerCard(actions = actions) }
                items(state.universalMemories, key = { it.memoryId }) { mem ->
                    val tone = when (mem.verificationTier) {
                        KnowledgeVerificationTier.VERIFIED_RECORD -> StatusTone.SUCCESS
                        KnowledgeVerificationTier.GENERATED_ANALYSIS -> StatusTone.VOLT
                        KnowledgeVerificationTier.UNVERIFIED_NOTE -> StatusTone.WARNING
                    }
                    TerminalCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(mem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${mem.memoryId} · ${mem.scope.label} · v${mem.version} · ${mem.ownerAgentId}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                            }
                            StatusPill(mem.verificationTier.label, tone)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("Citation: ${mem.sourceCitation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentTaskDelegationCard(
    state: MainnetExecutionUiState,
    actions: UniversalPlatformUiActions
) {
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var fromId by rememberSaveable { mutableStateOf("AGT-EXEC-01") }
    var toId by rememberSaveable { mutableStateOf("AGT-UAM-02") }
    var assetId by rememberSaveable { mutableStateOf("") }
    var depTaskId by rememberSaveable { mutableStateOf("") }
    var privileged by rememberSaveable { mutableStateOf(false) }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text("DELEGATE CROSS-DEPARTMENT TASK", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Instructions / deliverable") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = fromId, onValueChange = { fromId = it }, label = { Text("From Agent ID") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = toId, onValueChange = { toId = it }, label = { Text("To Agent ID") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = assetId, onValueChange = { assetId = it }, label = { Text("Universal Asset ID (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = depTaskId, onValueChange = { depTaskId = it }, label = { Text("Depends on Task ID") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = privileged, onCheckedChange = { privileged = it })
            Text("Privileged (requires Founder Admin + MFA)", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                actions.onDelegateTask(title, desc, fromId, toId, assetId.ifBlank { null }, depTaskId.ifBlank { null }, privileged)
                title = ""; desc = ""
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_delegate_agent_task")
        ) { Text("Queue Task (${state.universalAgentTasks.size} tracked)") }
    }
}

@Composable
private fun AgentMessageComposerCard(actions: UniversalPlatformUiActions) {
    var fromId by rememberSaveable { mutableStateOf("AGT-EXEC-01") }
    var toId by rememberSaveable { mutableStateOf("AGT-WEB3-03") }
    var protocol by rememberSaveable { mutableStateOf("A2A") }
    var subject by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }

    TerminalCard {
        Text("SEND A2A / MCP AGENT ENVELOPE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = fromId, onValueChange = { fromId = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = toId, onValueChange = { toId = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("A2A", "MCP", "REST", "EVENT_BUS").forEach { p ->
                FilterChip(selected = protocol == p, onClick = { protocol = p }, label = { Text(p) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Structured message payload") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                actions.onSendAgentMessage(fromId, toId, protocol, subject, body, null)
                subject = ""; body = ""
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_send_a2a_message")
        ) {
            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Dispatch Signed Envelope")
        }
    }
}

@Composable
private fun UniversalMemoryComposerCard(actions: UniversalPlatformUiActions) {
    var scope by rememberSaveable { mutableStateOf(MemoryScope.ORGANIZATION_SHARED.name) }
    var tier by rememberSaveable { mutableStateOf(KnowledgeVerificationTier.VERIFIED_RECORD.name) }
    var ownerId by rememberSaveable { mutableStateOf("AGT-AIRD-07") }
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var citation by rememberSaveable { mutableStateOf("") }

    TerminalCard {
        Text("RECORD KNOWLEDGE & MEMORY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Verified records are strictly separated from generated analysis and unverified info.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KnowledgeVerificationTier.entries.forEach { t ->
                FilterChip(selected = tier == t.name, onClick = { tier = t.name }, label = { Text(t.label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MemoryScope.entries.forEach { s ->
                FilterChip(selected = scope == s.name, onClick = { scope = s.name }, label = { Text(s.label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = citation, onValueChange = { citation = it }, label = { Text("Source citation (req. if verified)") }, singleLine = true, modifier = Modifier.weight(1.5f))
            OutlinedTextField(value = ownerId, onValueChange = { ownerId = it }, label = { Text("Agent") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                actions.onRecordMemory(
                    MemoryScope.valueOf(scope),
                    KnowledgeVerificationTier.valueOf(tier),
                    ownerId, title, content, citation, null
                )
                title = ""; content = ""; citation = ""
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_universal_memory")
        ) { Text("Save Versioned Memory Entry") }
    }
}
