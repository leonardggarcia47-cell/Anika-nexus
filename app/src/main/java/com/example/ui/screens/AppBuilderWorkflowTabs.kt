package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExternalAppApprovalEntity
import com.example.domain.ApprovalActionType
import com.example.domain.ApprovalDecisionStatus
import com.example.domain.BridgeWorkflowPath
import com.example.ui.AppBuilderUiState
import com.example.ui.AppBuilderViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.PendingAmber

@Composable
fun AppIntelligenceTab(
    uiState: AppBuilderUiState,
    viewModel: AppBuilderViewModel
) {
    val app = uiState.selectedApp
    val report = uiState.selectedIntelligence

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "APP INTELLIGENCE ENGINE",
                subtitle = "anika.application.intelligence · architecture, DB schema, security & gaps"
            )
        }

        if (app == null) {
            item {
                TerminalCard {
                    Text(
                        text = "No application inspected yet.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open the Connectors tab to inspect a real GitHub/GitLab repository or synced Lovable/Replit app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
            return@LazyColumn
        }

        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "${app.applicationName} (${app.platformOrigin})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HealthRadialGauge(
                        score = app.healthScore,
                        label = "Health Score",
                        accentColor = if (app.healthScore >= 75) ConfirmedEmerald else if (app.healthScore >= 50) PendingAmber else AlertCrimson
                    )
                    HealthRadialGauge(
                        score = app.backendCompletenessScore,
                        label = "Backend Ready",
                        accentColor = ElectricVolt
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Frontend: ${app.frontendFramework}\nBackend: ${app.backendFramework}\nDatabase: ${app.databaseTechnology}\nAuth: ${app.authProvider}\nDeployment: ${app.deploymentProvider}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFE5E7EB)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.generateSanitizedAiUpgradePlan(app) },
                    enabled = !uiState.isGeneratingAiPlan,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_generate_ai_plan")
                ) {
                    if (uiState.isGeneratingAiPlan) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Sanitized Plan...", color = Color.Black)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gemini Upgrade Plan (Secrets Redacted)", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
                if (!uiState.aiUpgradePlan.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF090C11), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = uiState.aiUpgradePlan,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE5E7EB)
                        )
                    }
                }
            }
        }

        if (report != null) {
            if (report.dotReplitMetadata != null) {
                item {
                    val m = report.dotReplitMetadata
                    TerminalCard {
                        Text("REPLIT RUNTIME (.replit)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFB923C))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Entrypoint: ${m.entrypoint ?: "—"} · Run: ${m.runCommand ?: "—"}\nModules: ${m.modules.joinToString(", ").ifBlank { "—" }}\nDeploy Target: ${m.deploymentTarget ?: "—"} · Ports: ${m.exposedPorts.joinToString(", ").ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFD1D5DB)
                        )
                    }
                }
            }

            item {
                TerminalCard {
                    Text(
                        text = "API ENDPOINTS (${report.detectedApiEndpoints.size}) & DB TABLES (${report.detectedDbTables.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (report.detectedApiEndpoints.isEmpty()) "No API routes matched in sampled manifests." else report.detectedApiEndpoints.joinToString("\n") { "• $it" },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ElectricVolt
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (report.detectedDbTables.isEmpty()) "No Prisma/SQL/Room schemas parsed in sampled files." else "Tables: ${report.detectedDbTables.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF93C5FD)
                    )
                    if (report.detectedIntegrations.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Integrations: ${report.detectedIntegrations.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ConfirmedEmerald
                        )
                    }
                }
            }

            item {
                TerminalCard {
                    Text(
                        text = "SECURITY & DEPENDENCY AUDIT (${report.securityFindings.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (report.securityFindings.isEmpty()) {
                        Text(
                            text = "No risky files, unpinned wildcard deps, or unsafe patterns flagged in sampled configs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ConfirmedEmerald
                        )
                    } else {
                        report.securityFindings.forEach { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${f.severity}] ${f.title}", style = MaterialTheme.typography.labelMedium, color = if (f.severity == "CRITICAL" || f.severity == "HIGH") AlertCrimson else PendingAmber, fontWeight = FontWeight.Bold)
                                    Text("${f.affectedPath} — ${f.remediation}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD1D5DB))
                                }
                            }
                        }
                    }
                }
            }

            item {
                TerminalCard {
                    Text(
                        text = "RECOMMENDATIONS & FEATURE GAPS",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    report.upgradeRecommendations.forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• $rec",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1D5DB),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.createBacklogTaskFromRecommendation(app, rec.take(80)) },
                                modifier = Modifier.padding(start = 6.dp).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.AddTask, contentDescription = "Queue backlog task", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BridgeAndDevTab(
    uiState: AppBuilderUiState,
    viewModel: AppBuilderViewModel
) {
    val app = uiState.selectedApp
    var branchSlug by remember { mutableStateOf("") }
    var approvalSummary by remember { mutableStateOf("") }
    var selectedActionType by remember { mutableStateOf(ApprovalActionType.PRODUCTION_DEPLOY) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "CROSS-PLATFORM DEVELOPMENT BRIDGE",
                subtitle = "anika.app.builder.bridge · 12-step authorized workflow"
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BridgeWorkflowPath.entries.toTypedArray()) { path ->
                    FilterChip(
                        selected = uiState.selectedBridgePath == path,
                        onClick = { viewModel.selectBridgePath(path) },
                        label = { Text(path.title) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricVolt,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }

        item {
            TerminalCard {
                Text(
                    text = uiState.selectedBridgePath.routeSummary,
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricVolt,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = uiState.selectedBridgePath.migrationNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD1D5DB)
                )
            }
        }

        if (app != null) {
            item {
                TerminalCard(highlightBorder = true) {
                    Text(
                        text = "ISOLATED BRANCH & APPROVAL GATE · ${app.applicationName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Branch protection prevents overwrites of '${app.defaultBranch}'. New branches use 'muse/v91-*'.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ConfirmedEmerald
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = branchSlug,
                            onValueChange = { branchSlug = it },
                            label = { Text("Change slug (e.g. auth-hardening)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("input_branch_slug")
                        )
                        Button(
                            onClick = { viewModel.createIsolatedBranchForApp(app, branchSlug) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_create_isolated_branch")
                        ) {
                            Icon(Icons.Default.AccountTree, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Branch", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Queue Human Approval (Required for prod/destructive/credential/financial):", style = MaterialTheme.typography.labelSmall, color = PendingAmber)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ApprovalActionType.entries.toTypedArray()) { act ->
                            FilterChip(
                                selected = selectedActionType == act,
                                onClick = { selectedActionType = act },
                                label = { Text(act.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = approvalSummary,
                        onValueChange = { approvalSummary = it },
                        label = { Text("Change / deployment summary (min 8 chars)") },
                        modifier = Modifier.fillMaxWidth().testTag("input_approval_summary")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.requestHumanApproval(
                                app = app,
                                actionType = selectedActionType,
                                targetPlatform = uiState.selectedBridgePath.title,
                                branchName = uiState.lastCreatedBranchByAppId[app.applicationId].orEmpty(),
                                summary = approvalSummary
                            )
                            approvalSummary = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_queue_approval")
                    ) {
                        Icon(Icons.Default.GppGood, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Submit to Approval Queue")
                    }
                }
            }
        }

        items(uiState.bridgeSteps, key = { it.stepNumber }) { step ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${step.stepNumber}. ${step.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(label = step.status.name, tone = capabilityStatusToTone(step.status))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = step.detail + if (step.requiresHumanApproval) " [HUMAN APPROVAL GATE]" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (step.requiresHumanApproval) PendingAmber else Color(0xFFD1D5DB)
                )
            }
        }

        if (uiState.backlogTasks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "UNIFIED DEVELOPMENT BACKLOG (${uiState.backlogTasks.size})",
                    subtitle = "Persisted in Meta Muse v9.1 Room task queue (muse_tasks)"
                )
            }
            items(uiState.backlogTasks.take(10), key = { it.id }) { task ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(label = task.status, tone = StatusTone.NEUTRAL)
                    }
                    Text("${task.domainModule} · Priority: ${task.priority}", style = MaterialTheme.typography.labelSmall, color = ElectricVolt, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
fun ApprovalsAndAuditTab(
    uiState: AppBuilderUiState,
    viewModel: AppBuilderViewModel,
    clipboard: ClipboardManager,
    context: Context
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "HUMAN APPROVAL QUEUE (${uiState.pendingApprovalCount} PENDING)",
                subtitle = "No automatic production overwrites · signed SHA-256 decisions"
            )
        }

        if (uiState.approvals.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "Approval queue is empty. Submit production deploys, branch merges, or migrations from the Bridge & Dev tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
        } else {
            items(uiState.approvals, key = { it.id }) { item ->
                ApprovalQueueCard(item = item, onDecide = { approved, approver, rationale ->
                    viewModel.decideApproval(item.id, approved, approver, rationale)
                })
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                title = "ACCEPTANCE VERIFICATION MATRIX",
                subtitle = "Independent Lovable, Replit & Shared checks with real evidence"
            )
        }

        items(uiState.acceptanceMatrix, key = { it.id }) { chk ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[${chk.group} · ${chk.id}] ${chk.requirement}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(label = chk.status.name, tone = capabilityStatusToTone(chk.status))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(chk.evidence, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD1D5DB))
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeader(
                title = "SIGNED SYNCHRONIZATION HISTORY (${uiState.syncLogs.size})",
                subtitle = "SHA-256 hash-chained audit trail (secrets stripped)"
            )
        }

        items(uiState.syncLogs.take(15), key = { it.id }) { log ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${log.platform} · ${log.action}", style = MaterialTheme.typography.labelMedium, color = ElectricVolt, fontWeight = FontWeight.Bold)
                    Text(formatTimestamp(log.timestampMs), style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF), fontFamily = FontFamily.Monospace)
                }
                Text(log.detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE5E7EB))
                Text("digest: ${log.auditDigest.take(24)}…", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), fontFamily = FontFamily.Monospace)
            }
        }

        item {
            TerminalCard(highlightBorder = true) {
                Text("EXPORT SANITIZED v9.1 REPORT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.generateExportMarkdown() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_v91_report")
                    ) {
                        Text("Build Report", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    if (!uiState.exportReportMarkdown.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(uiState.exportReportMarkdown)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy report", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, uiState.exportReportMarkdown)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Meta Muse v9.1 Report"))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share report", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (!uiState.exportReportMarkdown.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.exportReportMarkdown,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFD1D5DB)
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalQueueCard(
    item: ExternalAppApprovalEntity,
    onDecide: (approved: Boolean, approver: String, rationale: String) -> Unit
) {
    var approver by remember { mutableStateOf("") }
    var rationale by remember { mutableStateOf("") }
    val isPending = item.decisionStatus == ApprovalDecisionStatus.PENDING_HUMAN_REVIEW.name

    TerminalCard(highlightBorder = isPending) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${item.applicationName} · ${item.actionType}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = item.decisionStatus.replace('_', ' '),
                tone = when (item.decisionStatus) {
                    ApprovalDecisionStatus.APPROVED.name -> StatusTone.SUCCESS
                    ApprovalDecisionStatus.REJECTED.name -> StatusTone.ERROR
                    else -> StatusTone.WARNING
                }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Risk: ${item.riskLevel} · Route: ${item.sourcePlatform} → ${item.targetPlatform}" +
                if (item.branchName.isNotBlank()) " · Branch: ${item.branchName}" else "",
            style = MaterialTheme.typography.labelSmall,
            color = PendingAmber,
            fontFamily = FontFamily.Monospace
        )
        Text(item.summary, style = MaterialTheme.typography.bodySmall, color = Color.White)
        Text("sha256: ${item.auditDigest.take(20)}…", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), fontFamily = FontFamily.Monospace)

        if (isPending) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = approver,
                onValueChange = { approver = it },
                label = { Text("Approver name (min 3 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = rationale,
                onValueChange = { rationale = it },
                label = { Text("Signed rationale (min 10 chars)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onDecide(true, approver, rationale) },
                    colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Approve", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onDecide(false, approver, rationale) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Reject", color = AlertCrimson, fontWeight = FontWeight.Bold)
                }
            }
        } else if (!item.approverName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Decided by ${item.approverName}: ${item.decisionRationale.orEmpty()}",
                style = MaterialTheme.typography.labelSmall,
                color = ConfirmedEmerald
            )
        }
    }
}
