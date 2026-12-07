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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.CoordinatorTaskStatus
import com.example.domain.KnowledgeAccessScope
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SmartContractTemplate
import com.example.domain.TypeScriptSdkPattern
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.WorkshopLanguage
import com.example.ui.MainnetExecutionUiState
import com.example.ui.ToolCenterUiActions
import java.util.Locale

@Composable
internal fun RagKnowledgeSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    val allowedScopes = remember(state.activeRole, state.mfaVerified) {
        UniversalDevToolCenterEngine.allowedScopesForRole(state.activeRole, state.mfaVerified)
    }
    var query by rememberSaveable { mutableStateOf("Base Mainnet 8453 policy") }
    var docTitle by rememberSaveable { mutableStateOf("") }
    var docUri by rememberSaveable { mutableStateOf("repo://docs/notes.md") }
    var docTags by rememberSaveable { mutableStateOf("engineering,base") }
    var docContent by rememberSaveable { mutableStateOf("") }
    var docScope by rememberSaveable { mutableStateOf(KnowledgeAccessScope.BUILDER) }

    val visibleDocs = remember(state.tcKnowledgeDocs, allowedScopes) {
        state.tcKnowledgeDocs.filter { it.accessScope in allowedScopes }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "RAG Engine", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("4. Knowledge & RAG Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Permission-aware TF-IDF cosine retrieval with SHA-256 hashes & source citations. Role ${state.activeRole.label} (MFA=${state.mfaVerified}) sees: ${allowedScopes.joinToString { it.label }}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Semantic search query") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_rag_query")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { actions.onQueryRag(query) },
                enabled = query.trim().length >= 2,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_rag_search")
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retrieve Grounded Citations")
            }
            if (state.tcRagResults.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Text("Ranked Citations (${state.tcRagResults.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                state.tcRagResults.forEach { hit ->
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(hit.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill("cos=${String.format(Locale.US, "%.3f", hit.score)}", StatusTone.VOLT)
                    }
                    Text(
                        "${hit.docId}#${hit.chunkIndex} · ${hit.accessScope.label} · ${hit.sourceUri}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(hit.excerpt, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        TerminalCard {
            Text("Ingest Knowledge Document", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Blocks private/loopback/metadata and trygravity.ai URIs. Sensitive credentials are automatically redacted prior to indexing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = docTitle,
                onValueChange = { docTitle = it },
                label = { Text("Document Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_rag_title")
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = docUri,
                onValueChange = { docUri = it },
                label = { Text("Source URI (repo://, internal://, or https://)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_rag_uri")
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KnowledgeAccessScope.entries.forEach { scope ->
                    FilterChip(
                        selected = docScope == scope,
                        onClick = { docScope = scope },
                        label = { Text(scope.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = docTags,
                onValueChange = { docTags = it },
                label = { Text("Tags (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = docContent,
                onValueChange = { docContent = it },
                label = { Text("Document Content (>=10 chars)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_rag_content")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    actions.onIngestRagDocument(
                        docTitle,
                        docContent,
                        docUri,
                        docScope,
                        docTags,
                        SharedBuilderIdentity.FOUNDER_HUMAN
                    )
                    docTitle = ""
                    docContent = ""
                },
                enabled = docTitle.trim().length >= 2 && docContent.trim().length >= 10,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_rag_ingest")
            ) {
                Text("Index & Seal Document")
            }
        }

        TerminalCard {
            Text(
                "Accessible Knowledge Inventory (${visibleDocs.size}/${state.tcKnowledgeDocs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            visibleDocs.forEachIndexed { idx, doc ->
                if (idx > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(doc.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        doc.accessScope.label,
                        when (doc.accessScope) {
                            KnowledgeAccessScope.PUBLIC -> StatusTone.SUCCESS
                            KnowledgeAccessScope.BUILDER -> StatusTone.VOLT
                            KnowledgeAccessScope.FOUNDER_ONLY -> StatusTone.WARNING
                        }
                    )
                }
                Text(
                    "${doc.docId} · sha=${doc.contentSha256.take(12)}… · ${doc.sourceUri}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun TypeScriptAndCodeWorkshopSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions
) {
    val context = LocalContext.current
    var sdkPattern by rememberSaveable { mutableStateOf(TypeScriptSdkPattern.STREAMING) }
    var sdkProvider by rememberSaveable { mutableStateOf("google") }
    var workshopLang by rememberSaveable { mutableStateOf(WorkshopLanguage.TYPESCRIPT) }
    var moduleName by rememberSaveable { mutableStateOf("AnikaAgent") }
    var codeText by rememberSaveable {
        mutableStateOf(AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(TypeScriptSdkPattern.STREAMING, "google"))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Code, contentDescription = "TypeScript AI SDK Workshop", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("5. TypeScript AI SDK v7+ & Code Workshop", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Generates provider-independent adapters targeting official Vercel AI SDK v7+ (npm ai, ai-sdk.dev). Zero trygravity.ai references; flags legacy generateObject() & maxSteps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text("Vercel AI SDK v7+ Pattern", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypeScriptSdkPattern.entries.forEach { pat ->
                    FilterChip(
                        selected = sdkPattern == pat,
                        onClick = {
                            sdkPattern = pat
                            workshopLang = WorkshopLanguage.TYPESCRIPT
                            codeText = AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(pat, sdkProvider)
                        },
                        label = { Text(pat.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tc_sdk_${pat.id}")
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("google" to "@ai-sdk/google", "openai" to "@ai-sdk/openai").forEach { (id, pkg) ->
                    FilterChip(
                        selected = sdkProvider == id,
                        onClick = {
                            sdkProvider = id
                            workshopLang = WorkshopLanguage.TYPESCRIPT
                            codeText = AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(sdkPattern, id)
                        },
                        label = { Text(pkg) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text("Multi-Language AI Code Workshop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkshopLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = workshopLang == lang,
                        onClick = { workshopLang = lang },
                        label = { Text(lang.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = moduleName,
                    onValueChange = { moduleName = it },
                    label = { Text("Module Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        codeText = if (workshopLang == WorkshopLanguage.TYPESCRIPT) {
                            AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(sdkPattern, sdkProvider)
                        } else {
                            AiCodeAndCoordinatorEngine.generateMultiLanguageTemplate(workshopLang, moduleName)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_gen_template")
                ) {
                    Text("Generate")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = codeText,
                onValueChange = { codeText = it },
                label = { Text("Editable Source (.${workshopLang.ext})") },
                minLines = 7,
                maxLines = 14,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().testTag("input_tc_workshop_code")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { actions.onValidateWorkshopCode(workshopLang, codeText) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_tc_validate_code")
                ) {
                    Text("Validate Code")
                }
                IconButton(
                    onClick = { socCopyClip(context, "ANIKA ${workshopLang.label}", codeText) },
                    modifier = Modifier.size(48.dp).testTag("btn_tc_copy_code")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy generated code")
                }
            }
        }

        state.tcLastCodeValidation?.let { rep ->
            TerminalCard(highlightBorder = rep.passed) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${rep.language.label} · ${rep.lineCount} lines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(if (rep.passed) "PASSED" else "BLOCKED", if (rep.passed) StatusTone.SUCCESS else StatusTone.ERROR)
                }
                Text("SHA-256: ${rep.sha256.take(20)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                if (rep.findings.isEmpty()) {
                    Text("Zero syntax, secret-leak, deprecated-API, or ad-intermediary findings.", style = MaterialTheme.typography.bodySmall)
                } else {
                    rep.findings.forEach { f ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(f.ruleId, severityTone(f.severity))
                            Spacer(Modifier.width(8.dp))
                            Text(f.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CoordinatorAndContractWorkshopSection(
    state: MainnetExecutionUiState,
    actions: ToolCenterUiActions,
    onAnalyzeContractTemplate: (SmartContractTemplate, String) -> Unit,
    onStageContractManifest: (SmartContractTemplate, String, Boolean) -> Unit,
    onInspectNftContract: (String, String, String) -> Unit
) {
    var taskTitle by rememberSaveable { mutableStateOf("") }
    var taskModule by rememberSaveable { mutableStateOf("ui/components") }
    var taskVersion by rememberSaveable { mutableStateOf("3.0.1") }
    var taskFiles by rememberSaveable { mutableStateOf("") }
    var taskSpec by rememberSaveable { mutableStateOf("") }
    var taskBuilder by rememberSaveable { mutableStateOf(SharedBuilderIdentity.META_MUSE) }

    var diffBefore by rememberSaveable { mutableStateOf("const result = await generateObject({ model, schema, prompt });") }
    var diffAfter by rememberSaveable { mutableStateOf("const { output } = await generateText({ model, output: Output.object({ schema }), prompt });") }

    var stdFilter by rememberSaveable { mutableStateOf("ALL") }
    val filteredTemplates = remember(stdFilter) {
        AiCodeAndCoordinatorEngine.templatesForStandard(stdFilter)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.tcBuildConflicts.isNotEmpty()) {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = "Conflict Warning", tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Active File Conflicts (${state.tcBuildConflicts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(6.dp))
                state.tcBuildConflicts.forEach { c ->
                    Text(
                        "• ${c.filePath} — tasks: ${c.taskIds.joinToString(", ")} (${c.builders.joinToString { it.label }})",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SyncAlt, contentDescription = "Universal Build Coordinator", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("6. Universal Build Coordinator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Shared Gemini + Muse task registry with overlapping-file conflict detection and build history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = taskTitle,
                onValueChange = { taskTitle = it },
                label = { Text("Task Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_task_title")
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taskModule,
                    onValueChange = { taskModule = it },
                    label = { Text("Module") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = taskVersion,
                    onValueChange = { taskVersion = it },
                    label = { Text("Version") },
                    singleLine = true,
                    modifier = Modifier.width(104.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SharedBuilderIdentity.entries.forEach { b ->
                    FilterChip(
                        selected = taskBuilder == b,
                        onClick = { taskBuilder = b },
                        label = { Text(b.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = taskFiles,
                onValueChange = { taskFiles = it },
                label = { Text("Touched Files (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_tc_task_files")
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = taskSpec,
                onValueChange = { taskSpec = it },
                label = { Text("Spec Summary") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    actions.onCreateCoordinatorTask(taskTitle, taskModule, taskBuilder, taskVersion, taskFiles, taskSpec)
                    taskTitle = ""
                    taskFiles = ""
                    taskSpec = ""
                },
                enabled = taskTitle.trim().length >= 2,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_add_task")
            ) {
                Text("Register Shared Build Task")
            }
            Spacer(Modifier.height(10.dp))
            state.tcCoordinatorTasks.forEachIndexed { idx, task ->
                if (idx > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${task.taskId} · ${task.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${task.assignedBuilder.label} · v${task.versionTag} · ${task.moduleName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        task.status.label,
                        when (task.status) {
                            CoordinatorTaskStatus.VERIFIED, CoordinatorTaskStatus.DEPLOYED -> StatusTone.SUCCESS
                            CoordinatorTaskStatus.BLOCKED_CONFLICT -> StatusTone.ERROR
                            CoordinatorTaskStatus.IN_REVIEW -> StatusTone.WARNING
                            else -> StatusTone.VOLT
                        }
                    )
                }
                if (task.touchedFiles.isNotEmpty()) {
                    Text(
                        task.touchedFiles.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (task.status != CoordinatorTaskStatus.DEPLOYED) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { actions.onAdvanceCoordinatorTask(task.taskId) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_advance_${task.taskId}")
                    ) {
                        Text("Advance Stage")
                    }
                }
            }
        }

        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = "Diff Comparator", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Unified Version Diff Comparator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = diffBefore,
                onValueChange = { diffBefore = it },
                label = { Text("Before (a/module)") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = diffAfter,
                onValueChange = { diffAfter = it },
                label = { Text("After (b/module)") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { actions.onCompareVersions(diffBefore, diffAfter, "adapter.ts") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tc_compare_diff")
            ) {
                Text("Compute Unified Line Diff")
            }
            state.tcLastDiff?.let { diff ->
                Spacer(Modifier.height(8.dp))
                Text("+${diff.linesAdded} / -${diff.linesRemoved} · ${diff.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(diff.diffText, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            }
        }

        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = "Smart Contract Workshop", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("7. Smart Contract Workshop (Base 8453)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Reuses existing SmartContractFactoryEngine.TEMPLATES & 7-dimension NFT Security Gate with zero duplicate templates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "ERC-20", "ERC-721", "ERC-1155").forEach { std ->
                    FilterChip(
                        selected = stdFilter == std,
                        onClick = { stdFilter = std },
                        label = { Text(std) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            filteredTemplates.forEachIndexed { idx, tpl ->
                if (idx > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("${tpl.type.standard} · ${tpl.compilerPragma}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill("v${tpl.version}", StatusTone.NEUTRAL)
                }
                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onAnalyzeContractTemplate(tpl, tpl.name)
                            onInspectNftContract(tpl.name, tpl.soliditySource, tpl.type.standard)
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_audit_${tpl.id}")
                    ) {
                        Text("7-Dim Audit")
                    }
                    Button(
                        onClick = { onStageContractManifest(tpl, tpl.name, false) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_tc_stage_${tpl.id}")
                    ) {
                        Text("Stage Manifest")
                    }
                }
            }
        }
    }
}
