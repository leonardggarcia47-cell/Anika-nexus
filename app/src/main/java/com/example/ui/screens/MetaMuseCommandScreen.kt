package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MuseTaskEntity
import com.example.domain.MetaMuseBackbone
import com.example.domain.MuseCapabilityStatus
import com.example.domain.MuseModuleCategory
import com.example.ui.MetaMuseCommandViewModel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetaMuseCommandScreen(
    viewModel: MetaMuseCommandViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToRoute: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        uiState.infoMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    val tabTitles = listOf(
        "1 · Registry & Map",
        "2 · Task Queue",
        "3 · Memory & Sentinel",
        "4 · Sprint & Export"
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_meta_muse_command"),
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Meta Muse v9.1 Command Center",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Consolidated Backbone · App Builder Engine · Sentinel Gate",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricVolt,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_meta_muse_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.generateExecutiveAuditReport() },
                        modifier = Modifier.testTag("btn_export_audit_top")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = "Audit Report",
                            tint = ElectricVolt
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ConsoleSurface)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Baseline Honest Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141A23))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Live Baseline: com.aistudio.anikanexus.osckyd · Room v5->v10 Non-Destructive · Motorola moto g (2025)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9CA3AF),
                    fontFamily = FontFamily.Monospace
                )
            }

            // Quick-launch to App Builder & Financial Instruments Command Centers
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onNavigateToRoute("app_builder_command") },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_muse_open_app_builder")
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = "Open App Builder Command Center",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open App Builder Command Center (Lovable · Replit · GitHub)",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = { onNavigateToRoute("financial_instruments") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_muse_open_fin_instruments")
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Open Financial Instruments and Universal Vault Engine",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Financial Instruments & Universal Vault Engine",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = { onNavigateToRoute("super_build_hub") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_muse_open_super_build")
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = "Open ANIKA Meta Muse Super Build Hub",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ANIKA / Meta Muse Super Build (UCC · LOIS · BI)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = { onNavigateToRoute("revenue_engine") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_muse_open_revenue_engine")
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Open Revenue Generation Engine v1.0",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Revenue Engine v1.0 · ANIKA AI Business Automation",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            // Top KPI Summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "VERIFIED",
                    value = "${MetaMuseBackbone.canonicalServiceRegistry.count { it.currentStatus == MuseCapabilityStatus.VERIFIED }} / ${MetaMuseBackbone.canonicalServiceRegistry.size}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "QUEUE TASKS",
                    value = "${uiState.tasks.size}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "REALIZED CASH",
                    value = "$${String.format("%.0f", uiState.realizedRevenueUsd)}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "PAPER ASSETS",
                    value = "$${String.format("%.0f", uiState.assetAppraisalUsd)}",
                    modifier = Modifier.weight(1f)
                )
            }

            // Tab Selector
            ScrollableTabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = ConsoleSurface,
                contentColor = ElectricVolt,
                edgePadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = uiState.selectedTab == index,
                        onClick = { viewModel.selectTab(index) },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (uiState.selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (uiState.selectedTab == index) ElectricVolt else Color(0xFF9CA3AF),
                                fontSize = 13.sp
                            )
                        },
                        modifier = Modifier.testTag("tab_meta_muse_$index")
                    )
                }
            }

            // Tab Content
            when (uiState.selectedTab) {
                0 -> RegistryAndMapTab(uiState, viewModel, onNavigateToRoute)
                1 -> TaskQueueTab(uiState, viewModel)
                2 -> MemoryAndSentinelTab(uiState, viewModel)
                3 -> SprintAndExportTab(uiState, viewModel, clipboardManager, context)
            }
        }
    }
}

@Composable
private fun RegistryAndMapTab(
    uiState: com.example.ui.MetaMuseUiState,
    viewModel: MetaMuseCommandViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "CANONICAL SERVICE REGISTRY (${MetaMuseBackbone.canonicalServiceRegistry.size} SERVICES)",
                subtitle = "Unified v9.1 inventory mapping core modules & App Builder engines"
            )
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text("All (${MetaMuseBackbone.canonicalServiceRegistry.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricVolt,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
                items(MuseModuleCategory.entries.toTypedArray()) { cat ->
                    val count = MetaMuseBackbone.canonicalServiceRegistry.count { it.category == cat }
                    FilterChip(
                        selected = uiState.selectedCategory == cat,
                        onClick = { viewModel.selectCategory(cat) },
                        label = { Text("${cat.displayName} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricVolt,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }

        val filteredRegistry = if (uiState.selectedCategory == null) {
            MetaMuseBackbone.canonicalServiceRegistry
        } else {
            MetaMuseBackbone.canonicalServiceRegistry.filter { it.category == uiState.selectedCategory }
        }

        items(filteredRegistry, key = { it.id }) { entry ->
            ServiceRegistryItemCard(
                entry = entry,
                onNavigateToRoute = onNavigateToRoute
            )
        }

        item {
            Spacer(modifier = Modifier.height(14.dp))
            SectionHeader(
                title = "DUPLICATE & CONFLICT RESOLUTION MAP",
                subtitle = "5 identified overlapping orchestrator clusters unified under v9.0"
            )
        }

        items(MetaMuseBackbone.duplicateClusters, key = { it.clusterId }) { cluster ->
            DuplicateClusterCard(cluster = cluster)
        }
    }
}

@Composable
private fun TaskQueueTab(
    uiState: com.example.ui.MetaMuseUiState,
    viewModel: MetaMuseCommandViewModel
) {
    var showNewTaskForm by remember { mutableStateOf(false) }
    var taskTitle by remember { mutableStateOf("") }
    var taskModule by remember { mutableStateOf("Command Center") }
    var taskRoute by remember { mutableStateOf("ai_studio") }
    var taskPriority by remember { mutableStateOf("NORMAL") }
    var taskStatus by remember { mutableStateOf("PLANNED") }
    var taskEvidence by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "PERSISTENT TASK QUEUE",
                    subtitle = "One persistent queue across all v9.0 domains"
                )
                Button(
                    onClick = { showNewTaskForm = !showNewTaskForm },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                    modifier = Modifier.testTag("btn_toggle_new_task")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New",
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Task", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showNewTaskForm) {
            item {
                TerminalCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Add Task to Persistent Queue",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = taskTitle,
                            onValueChange = { taskTitle = it },
                            label = { Text("Task Title") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_task_title"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = taskModule,
                                onValueChange = { taskModule = it },
                                label = { Text("Module") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_task_module"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            OutlinedTextField(
                                value = taskRoute,
                                onValueChange = { taskRoute = it },
                                label = { Text("Route") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_task_route"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = taskPriority,
                                onValueChange = { taskPriority = it },
                                label = { Text("Priority (NORMAL/HIGH/CRITICAL)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_task_priority"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            OutlinedTextField(
                                value = taskStatus,
                                onValueChange = { taskStatus = it },
                                label = { Text("Status (PLANNED/TESTED/VERIFIED)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_task_status"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = taskEvidence,
                            onValueChange = { taskEvidence = it },
                            label = { Text("Evidence Note (Required for TESTED/VERIFIED, min 8 chars)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_task_evidence"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.addTask(
                                        title = taskTitle,
                                        domainModule = taskModule,
                                        targetRoute = taskRoute,
                                        priority = taskPriority,
                                        statusStr = taskStatus,
                                        requiresApproval = false,
                                        evidenceNote = taskEvidence
                                    )
                                    taskTitle = ""
                                    taskEvidence = ""
                                    showNewTaskForm = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald),
                                modifier = Modifier.testTag("btn_submit_new_task")
                            ) {
                                Text("Add Task", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { showNewTaskForm = false }) {
                                Text("Cancel", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        items(uiState.tasks, key = { it.id }) { task ->
            TaskQueueItemCard(task = task, viewModel = viewModel)
        }
    }
}

@Composable
private fun TaskQueueItemCard(
    task: MuseTaskEntity,
    viewModel: MetaMuseCommandViewModel
) {
    var showEvidenceUpdateDialog by remember { mutableStateOf(false) }
    var newEvidence by remember { mutableStateOf(task.evidenceNote) }
    var selectedTargetStatus by remember { mutableStateOf("VERIFIED") }

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = task.status,
                    tone = when (task.status) {
                        "VERIFIED" -> StatusTone.SUCCESS
                        "TESTED" -> StatusTone.WARNING
                        "OPERATIONAL" -> StatusTone.VOLT
                        "IMPLEMENTED" -> StatusTone.NEUTRAL
                        "PLANNED" -> StatusTone.NEUTRAL
                        else -> StatusTone.ERROR
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Module: ${task.domainModule} · Route: /${task.targetRoute} · Priority: ${task.priority}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricVolt,
                fontFamily = FontFamily.Monospace
            )

            if (task.evidenceNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Evidence: ${task.evidenceNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD1D5DB)
                )
            }

            if (task.approvedByHuman) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Approved",
                        tint = ConfirmedEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Approved by: ${task.approverIdentity ?: "Human Approver"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ConfirmedEmerald
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showEvidenceUpdateDialog = !showEvidenceUpdateDialog },
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Promote / Update", fontSize = 12.sp, color = ElectricVolt)
                }

                if (!task.approvedByHuman) {
                    Button(
                        onClick = { viewModel.approveTask(task.id, "Leonard Garcia") },
                        colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("btn_approve_task_${task.id}")
                    ) {
                        Text("Approve", fontSize = 12.sp, color = Color.Black)
                    }
                }

                IconButton(
                    onClick = { viewModel.deleteTask(task.id) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color(0xFF9CA3AF),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showEvidenceUpdateDialog) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "Status update strictly requires execution evidence for TESTED/VERIFIED.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PendingAmber
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = newEvidence,
                        onValueChange = { newEvidence = it },
                        label = { Text("Evidence (test report / log hash)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_update_evidence_${task.id}"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                viewModel.updateTaskStatus(task.id, "TESTED", newEvidence)
                                showEvidenceUpdateDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PendingAmber)
                        ) {
                            Text("Set TESTED", color = Color.Black, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                viewModel.updateTaskStatus(task.id, "VERIFIED", newEvidence)
                                showEvidenceUpdateDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald)
                        ) {
                            Text("Set VERIFIED", color = Color.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryAndSentinelTab(
    uiState: com.example.ui.MetaMuseUiState,
    viewModel: MetaMuseCommandViewModel
) {
    val adGate = uiState.governanceGates.find { it.gateKey == "PAID_ADS_GOVERNANCE" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "SENTINEL PERMISSION & GOVERNANCE GATE",
                subtitle = "Strict policy controls, zero ad SDKs, and segregation of duties"
            )
        }

        item {
            SentinelAdGovernanceCard(
                gate = adGate,
                onTogglePause = { key, isPaused, approver, rationale ->
                    viewModel.toggleAdGovernance(key, isPaused, approver, rationale)
                }
            )
        }

        item {
            FinancialSegregationCard(
                realizedRevenue = uiState.realizedRevenueUsd,
                realizedExpense = uiState.realizedExpenseUsd,
                appraisedAssets = uiState.assetAppraisalUsd,
                tokenValuation = uiState.tokenValuationUsd
            )
        }

        item {
            SectionHeader(
                title = "SHARED PERSISTENT MEMORY FABRIC",
                subtitle = "Room-backed key-value registry for cross-engine coordination"
            )
        }

        item {
            PersistentMemoryFabricCard(
                memoryItems = uiState.memoryItems,
                onAddKey = { k, ns, v, m -> viewModel.setMemoryKey(k, ns, v, m) },
                onDeleteKey = { k -> viewModel.deleteMemoryKey(k) }
            )
        }
    }
}

@Composable
private fun SprintAndExportTab(
    uiState: com.example.ui.MetaMuseUiState,
    viewModel: MetaMuseCommandViewModel,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    context: android.content.Context
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SPRINT WINDOW ROLLOUT (DEC 5–25, 2026)",
                subtitle = "Active Window: Dec 5–7 (Baseline Map & Migration Plan)"
            )
        }

        items(MetaMuseBackbone.sprintWindows, key = { it.windowId }) { window ->
            SprintWindowCard(window = window)
        }

        item {
            Spacer(modifier = Modifier.height(10.dp))
            SectionHeader(
                title = "EXECUTIVE AUDIT REPORT EXPORTER",
                subtitle = "Generates verified Markdown report for distribution"
            )
        }

        item {
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { viewModel.generateExecutiveAuditReport() },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                            modifier = Modifier.testTag("btn_generate_report")
                        ) {
                            Text("Generate Audit Report", color = Color.Black, fontWeight = FontWeight.Bold)
                        }

                        if (uiState.exportReportMarkdown != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(uiState.exportReportMarkdown ?: ""))
                                    },
                                    modifier = Modifier.testTag("btn_copy_report")
                                ) {
                                    Text("Copy", color = ElectricVolt)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, uiState.exportReportMarkdown ?: "")
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Share Executive Audit Report")
                                        context.startActivity(shareIntent)
                                    },
                                    modifier = Modifier.testTag("btn_share_report")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.exportReportMarkdown != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0A0C10), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = uiState.exportReportMarkdown ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE2E8F0),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
