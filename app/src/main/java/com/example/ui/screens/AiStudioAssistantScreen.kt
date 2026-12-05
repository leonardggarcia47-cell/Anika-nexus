package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ElectricVolt
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.WorkspaceProjectEntity
import com.example.domain.AcceptanceState
import com.example.domain.AiStudioEngine
import com.example.domain.AiStudioMode
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp

data class AiStudioUiState(
    val selectedMode: AiStudioMode = AiStudioMode.DEV_ASSISTANT,
    val promptInput: String = "",
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val activeModelLabel: String = "gemini-4-hydrogen (Thinking LOW)",
    val errorMessage: String? = null,
    val activeProjectId: Long? = null
)

@Composable
fun AiStudioAssistantScreen(
    uiState: AnikaUiState,
    aiStudioState: AiStudioUiState,
    chatMessages: List<AiChatMessageEntity>,
    workspaceProjects: List<WorkspaceProjectEntity>,
    activeNetworkLabel: String,
    wavExportsCount: Int,
    onSelectMode: (AiStudioMode) -> Unit,
    onPromptChanged: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onClearChatHistory: () -> Unit,
    onCreateProject: (name: String, moduleType: String, targetNetwork: String, notes: String) -> Unit,
    onSelectProject: (Long?) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onOpenGarciaSounds: () -> Unit,
    onOpenBaseDev: () -> Unit,
    onOpenCloudOps: () -> Unit,
    onOpenWorkbench: () -> Unit = {},
    onOpenFinanceDept: () -> Unit = {},
    onOpenNexusEcosystem: () -> Unit = {},
    onOpenMetaMuseV9: () -> Unit = {},
    onOpenAppBuilder: () -> Unit = {},
    onOpenFinancialInstruments: () -> Unit = {},
    onOpenSuperBuild: () -> Unit = {},
    onOpenRevenueEngine: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Dashboard & Projects", "Gemini Studio", "Services & Acceptance", "Settings & Security")

    val activeProject = remember(workspaceProjects, aiStudioState.activeProjectId) {
        workspaceProjects.firstOrNull { it.id == aiStudioState.activeProjectId }
            ?: workspaceProjects.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_studio_assistant_screen")
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("ai_studio_subtab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> DashboardAndProjectsTab(
                uiState = uiState,
                workspaceProjects = workspaceProjects,
                activeProject = activeProject,
                activeNetworkLabel = activeNetworkLabel,
                wavExportsCount = wavExportsCount,
                onCreateProject = onCreateProject,
                onSelectProject = onSelectProject,
                onDeleteProject = onDeleteProject,
                onOpenGeminiChat = { selectedTab = 1 },
                onOpenGarciaSounds = onOpenGarciaSounds,
                onOpenBaseDev = onOpenBaseDev,
                onOpenCloudOps = onOpenCloudOps,
                onOpenWorkbench = onOpenWorkbench,
                onOpenFinanceDept = onOpenFinanceDept,
                onOpenNexusEcosystem = onOpenNexusEcosystem,
                onOpenMetaMuseV9 = onOpenMetaMuseV9,
                onOpenAppBuilder = onOpenAppBuilder,
                onOpenFinancialInstruments = onOpenFinancialInstruments,
                onOpenSuperBuild = onOpenSuperBuild,
                onOpenRevenueEngine = onOpenRevenueEngine
            )
            1 -> GeminiStudioChatTab(
                aiStudioState = aiStudioState,
                chatMessages = chatMessages,
                activeProject = activeProject,
                onSelectMode = onSelectMode,
                onPromptChanged = onPromptChanged,
                onSendPrompt = onSendPrompt,
                onClearChatHistory = onClearChatHistory
            )
            2 -> ServicesAndAcceptanceTab(
                isFirebaseSignedIn = uiState.chain.firebaseUser != null,
                appCheckReady = !uiState.chain.googleBackendTools.appCheckTokenPreview.isNullOrBlank()
            )
            3 -> SecurityAndSettingsTab(
                uiState = uiState,
                activeNetworkLabel = activeNetworkLabel,
                onOpenCloudOps = onOpenCloudOps
            )
        }
    }
}

@Composable
private fun DashboardAndProjectsTab(
    uiState: AnikaUiState,
    workspaceProjects: List<WorkspaceProjectEntity>,
    activeProject: WorkspaceProjectEntity?,
    activeNetworkLabel: String,
    wavExportsCount: Int,
    onCreateProject: (name: String, moduleType: String, targetNetwork: String, notes: String) -> Unit,
    onSelectProject: (Long?) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onOpenGeminiChat: () -> Unit,
    onOpenGarciaSounds: () -> Unit,
    onOpenBaseDev: () -> Unit,
    onOpenCloudOps: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenFinanceDept: () -> Unit,
    onOpenNexusEcosystem: () -> Unit,
    onOpenMetaMuseV9: () -> Unit = {},
    onOpenAppBuilder: () -> Unit = {},
    onOpenFinancialInstruments: () -> Unit = {},
    onOpenSuperBuild: () -> Unit = {},
    onOpenRevenueEngine: () -> Unit = {}
) {
    val hw = AiStudioEngine.hardwareProfile
    var projectName by rememberSaveable { mutableStateOf("") }
    var projectNotes by rememberSaveable { mutableStateOf("") }
    var selectedModule by rememberSaveable { mutableStateOf("Android 16 Studio") }
    var selectedNetwork by rememberSaveable { mutableStateOf("Base Sepolia (84532)") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ANIKA MOBILE AI STUDIO",
                subtitle = "${hw.companyName} · ${hw.audioDivision} · Google Gemini · Base L2",
                trailing = {
                    StatusPill(label = "SDK 36", tone = StatusTone.VOLT)
                }
            )
        }

        // Target Device Profile Card (XT2513V)
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneAndroid,
                        contentDescription = "Target Android device profile",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = hw.deviceModel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${hw.androidVersion} · ${hw.cpuAbi} · ${hw.storageSpec}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (uiState.chain.firebaseUser != null) "AUTH OK" else "LOCAL",
                        tone = if (uiState.chain.firebaseUser != null) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        label = "IP ASSETS",
                        value = uiState.assets.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "LOCAL WAVS",
                        value = wavExportsCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "BASE CHAIN",
                        value = activeNetworkLabel,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenGeminiChat,
                        modifier = Modifier.testTag("btn_dash_open_gemini")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Open Gemini Studio",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gemini Studio")
                    }
                    OutlinedButton(
                        onClick = onOpenGarciaSounds,
                        modifier = Modifier.testTag("btn_dash_open_audio")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "Open Garcia Sounds Audio",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Garcia Sounds")
                    }
                    OutlinedButton(
                        onClick = onOpenBaseDev,
                        modifier = Modifier.testTag("btn_dash_open_base_dev")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = "Open Base Sepolia Dev Workspace",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Base Dev")
                    }
                    OutlinedButton(
                        onClick = onOpenCloudOps,
                        modifier = Modifier.testTag("btn_dash_open_cloud_ops")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = "Open Cloud and Ops Hub",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cloud & Ops")
                    }
                    OutlinedButton(
                        onClick = onOpenWorkbench,
                        modifier = Modifier.testTag("btn_dash_open_workbench")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = "Open Studio Workbench Tools",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Tools")
                    }
                    Button(
                        onClick = onOpenFinanceDept,
                        modifier = Modifier.testTag("btn_dash_open_finance")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Open Anika Inc Finance Department",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Finance Dept")
                    }
                    Button(
                        onClick = onOpenNexusEcosystem,
                        modifier = Modifier.testTag("btn_dash_open_nexus_ecosystem")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Hub,
                            contentDescription = "Open NEXUS Brain Connection Ecosystem",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nexus Brain")
                    }
                    Button(
                        onClick = onOpenMetaMuseV9,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier.testTag("btn_dash_open_meta_muse_v9")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Open Meta Muse v9.1 Command Center",
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Meta Muse v9.1", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenAppBuilder,
                        modifier = Modifier.testTag("btn_dash_open_app_builder")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountTree,
                            contentDescription = "Open App Builder Command Center",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("App Builder v9.1")
                    }
                    OutlinedButton(
                        onClick = onOpenFinancialInstruments,
                        modifier = Modifier.testTag("btn_dash_open_fin_instruments")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = "Open Financial Instruments and Universal Vault Engine",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Instruments & Vaults")
                    }
                    OutlinedButton(
                        onClick = onOpenSuperBuild,
                        modifier = Modifier.testTag("btn_dash_open_super_build")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountTree,
                            contentDescription = "Open ANIKA Meta Muse Super Build Hub",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Super Build")
                    }
                    Button(
                        onClick = onOpenRevenueEngine,
                        modifier = Modifier.testTag("btn_dash_open_revenue_engine")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = "Open ANIKA Revenue Engine v1.0",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Revenue Engine")
                    }
                }
            }
        }

        // Workspace Project Creator
        item {
            TerminalCard {
                Text(
                    text = "PROJECT WORKSPACE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g. Garcia Sounds Master Pipeline v2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workspace_project_name")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Android 16 Studio", "Garcia Sounds", "Base Sepolia", "Firebase Sync").forEach { mod ->
                        FilterChip(
                            selected = selectedModule == mod,
                            onClick = { selectedModule = mod },
                            label = { Text(mod) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Base Sepolia (84532)", "Base Mainnet (8453)").forEach { net ->
                        FilterChip(
                            selected = selectedNetwork == net,
                            onClick = { selectedNetwork = net },
                            label = { Text(net) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = projectNotes,
                    onValueChange = { projectNotes = it },
                    label = { Text("Engineering Scope / Notes") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workspace_project_notes")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (projectName.isNotBlank()) {
                            onCreateProject(projectName, selectedModule, selectedNetwork, projectNotes)
                            projectName = ""
                            projectNotes = ""
                        }
                    },
                    enabled = projectName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_create_workspace_project")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create workspace project",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CREATE WORKSPACE PROJECT")
                }
            }
        }

        item {
            Text(
                text = "SAVED WORKSPACE PROJECTS (${workspaceProjects.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (workspaceProjects.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No custom workspace projects created yet. Create one above to scope Gemini AI prompts and Base Sepolia / Mainnet builds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(workspaceProjects, key = { it.id }) { proj ->
                val isSelected = activeProject?.id == proj.id
                TerminalCard(highlightBorder = isSelected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${proj.moduleType} · ${proj.targetNetwork}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isSelected) {
                            StatusPill(label = "ACTIVE", tone = StatusTone.VOLT)
                        } else {
                            OutlinedButton(onClick = { onSelectProject(proj.id) }) {
                                Text("Select")
                            }
                        }
                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete workspace project",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (proj.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = proj.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiStudioChatTab(
    aiStudioState: AiStudioUiState,
    chatMessages: List<AiChatMessageEntity>,
    activeProject: WorkspaceProjectEntity?,
    onSelectMode: (AiStudioMode) -> Unit,
    onPromptChanged: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onClearChatHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("gemini_studio_chat_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GOOGLE GEMINI STUDIO (AI LOGIC)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "App Check Protected · Zero API Key in APK · ${aiStudioState.activeModelLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (aiStudioState.isGenerating) "STREAMING" else "READY",
                        tone = if (aiStudioState.isGenerating) StatusTone.WARNING else StatusTone.SUCCESS
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiStudioMode.entries.forEach { mode ->
                        FilterChip(
                            selected = aiStudioState.selectedMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("chip_ai_mode_${mode.id}")
                        )
                    }
                }

                if (activeProject != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Active Workspace Context: ${activeProject.name} (${activeProject.targetNetwork})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = aiStudioState.promptInput,
                    onValueChange = onPromptChanged,
                    label = { Text(aiStudioState.selectedMode.label) },
                    placeholder = { Text(aiStudioState.selectedMode.promptPlaceholder) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_ai_studio_prompt")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSendPrompt,
                        enabled = !aiStudioState.isGenerating && aiStudioState.promptInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_send_ai_studio_prompt")
                    ) {
                        if (aiStudioState.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("STREAMING...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Send,
                                contentDescription = "Run Gemini Studio prompt",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("RUN GEMINI")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearChatHistory,
                        enabled = !aiStudioState.isGenerating && chatMessages.isNotEmpty(),
                        modifier = Modifier.testTag("btn_clear_ai_chat")
                    ) {
                        Text("Clear")
                    }
                }

                if (!aiStudioState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = aiStudioState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("text_ai_studio_error")
                    )
                }
            }
        }

        if (aiStudioState.isGenerating && aiStudioState.streamingText.isNotBlank()) {
            item {
                TerminalCard(highlightBorder = true) {
                    Text(
                        text = "GEMINI LIVE RESPONSE (${aiStudioState.selectedMode.label})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = aiStudioState.streamingText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Default
                    )
                }
            }
        }

        item {
            Text(
                text = "CONVERSATION HISTORY (${chatMessages.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (chatMessages.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "Conversation history is empty. Select one of the 6 engineering modes above and send a prompt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(chatMessages, key = { it.id }) { msg ->
                val isUser = msg.role.equals("user", ignoreCase = true)
                TerminalCard(highlightBorder = !isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = if (isUser) "OPERATOR" else "GEMINI · ${msg.modeLabel}",
                            tone = if (isUser) StatusTone.NEUTRAL else StatusTone.VOLT
                        )
                        Text(
                            text = formatTimestamp(msg.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun ServicesAndAcceptanceTab(
    isFirebaseSignedIn: Boolean,
    appCheckReady: Boolean
) {
    val matrix = remember(isFirebaseSignedIn, appCheckReady) {
        AiStudioEngine.getAcceptanceMatrix(isFirebaseSignedIn, appCheckReady)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("services_acceptance_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SERVICE STATUS & ACCEPTANCE",
                subtitle = "Honest verification ledger: Implemented vs Pending vs Failed"
            )
        }

        items(matrix, key = { it.id }) { item ->
            val tone = when (item.state) {
                AcceptanceState.IMPLEMENTED -> StatusTone.SUCCESS
                AcceptanceState.PENDING -> StatusTone.WARNING
                AcceptanceState.FAILED -> StatusTone.ERROR
            }
            TerminalCard(highlightBorder = item.state == AcceptanceState.IMPLEMENTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.component,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(label = item.state.label, tone = tone)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.verificationNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        item {
            TerminalCard {
                Text(
                    text = "BUILD & MOTOROLA XT2513V INSTALL GUIDE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = AiStudioEngine.buildInstallationGuideMarkdown(),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun SecurityAndSettingsTab(
    uiState: AnikaUiState,
    activeNetworkLabel: String,
    onOpenCloudOps: () -> Unit
) {
    val hw = AiStudioEngine.hardwareProfile
    val securityControls = remember {
        listOf(
            "Android Permission Minimization" to "Zero broad storage permissions (READ_EXTERNAL_STORAGE / READ_MEDIA_AUDIO omitted). Audio & document access uses zero-permission Android SAF.",
            "Zero Private Key Exposure" to "Never stores wallet private keys in Firestore or exposes signing credentials to the application frontend.",
            "Explicit Blockchain Approval Gate" to "All Base Sepolia (84532) / Mainnet (8453) deployment and transfer actions require explicit human confirmation; zero auto-financial transactions.",
            "Local-First Audio Privacy" to "Garcia Sounds MP3 -> 16-bit PCM WAV exports stay in app-private filesDir unless explicitly exported via SAF or Share.",
            "Protected AI & Auth" to "Google Gemini routes exclusively via Firebase AI Logic + App Check; zero reusable GEMINI_API_KEY bundled in the APK.",
            "No Auto Social Publishing" to "Facebook & partner copy drafts are user-initiated only with zero background auto-posting."
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_security_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = "Application security posture",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SECURITY & PRIVACY CONTROLS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${hw.deviceModel} · ${hw.compileTargetSdk} · Chain: $activeNetworkLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenCloudOps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_settings_open_cloud_ops")
                ) {
                    Text("OPEN FIREBASE AUTH, FIRESTORE & AUDIT LOGS")
                }
            }
        }

        items(securityControls) { (title, body) ->
            TerminalCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            TerminalCard {
                Text(
                    text = "APP IDENTIFIERS & KERNEL SPEC",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Package ID: com.aistudio.anikanexus.osckyd\nAuth User: ${uiState.chain.firebaseUser?.email ?: "Not signed in (local mode)"}\nKernel: ${hw.kernelSpec}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
