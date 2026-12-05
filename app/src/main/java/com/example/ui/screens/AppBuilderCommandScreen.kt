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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.BuilderPlatformOrigin
import com.example.domain.ConnectorAuthState
import com.example.ui.AppBuilderUiState
import com.example.ui.AppBuilderViewModel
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
fun AppBuilderCommandScreen(
    viewModel: AppBuilderViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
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

    val tabs = listOf(
        "1 · Connectors",
        "2 · App Registry",
        "3 · Intelligence",
        "4 · Bridge & Dev",
        "5 · Approvals & Audit"
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_app_builder_command"),
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "App Builder Command Center",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Meta Muse v9.1 · Lovable · Replit · GitHub · GitLab",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricVolt,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_app_builder_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from App Builder Command Center",
                            tint = Color.White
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
            // Security & vault banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121822))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = ConfirmedEmerald, modifier = Modifier.size(14.dp))
                Text(
                    text = if (uiState.vaultEncryptedByKeystore) {
                        "AES-256-GCM Android Keystore Vault · HTTPS-Only · Secrets Redacted"
                    } else {
                        "Volatile Memory Vault (No Plaintext Disk) · HTTPS-Only · Secrets Redacted"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ConfirmedEmerald,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }

            if (uiState.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricVolt)
                Text(
                    text = uiState.busyLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricVolt,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            // KPI row
            val activeConnectors = uiState.allConnectors.count { it.authState == ConnectorAuthState.AUTHENTICATED }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(label = "APPS", value = "${uiState.registeredApps.size}", modifier = Modifier.weight(1f))
                MetricTile(label = "AVG HEALTH", value = if (uiState.averageHealthScore > 0) "${uiState.averageHealthScore}%" else "—", modifier = Modifier.weight(1f))
                MetricTile(label = "APPROVALS", value = "${uiState.pendingApprovalCount}", modifier = Modifier.weight(1f))
                MetricTile(label = "CONNECTED", value = "$activeConnectors/4", modifier = Modifier.weight(1f))
            }

            PlatformDistributionBar(
                apps = uiState.registeredApps,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            ScrollableTabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = ConsoleSurface,
                contentColor = ElectricVolt,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = uiState.selectedTab == idx,
                        onClick = { viewModel.selectTab(idx) },
                        text = {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (uiState.selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                                color = if (uiState.selectedTab == idx) ElectricVolt else Color(0xFF9CA3AF)
                            )
                        },
                        modifier = Modifier.testTag("tab_app_builder_$idx")
                    )
                }
            }

            when (uiState.selectedTab) {
                0 -> ConnectorsAndDiscoveryTab(uiState, viewModel)
                1 -> UnifiedRegistryTab(uiState, viewModel)
                2 -> AppIntelligenceTab(uiState, viewModel)
                3 -> BridgeAndDevTab(uiState, viewModel)
                4 -> ApprovalsAndAuditTab(uiState, viewModel, clipboard, context)
            }
        }
    }

    // Sanitized source file inspector modal
    if (uiState.viewedFilePath != null && uiState.viewedFileContent != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissFileViewer() },
            containerColor = ConsoleSurface,
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = uiState.viewedFilePath.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ElectricVolt,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.dismissFileViewer() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close file viewer", tint = Color.White)
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .background(ObsidianVoid, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = uiState.viewedFileContent.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFE5E7EB)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissFileViewer() }) {
                    Text("Close", color = ElectricVolt)
                }
            }
        )
    }

    // Replit Connector Specification modal (Copy / Share)
    val replitSpec = uiState.replitConnectorSpecMarkdown
    if (replitSpec != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissReplitConnectorSpec() },
            containerColor = ConsoleSurface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Replit Connector Specification",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ElectricVolt,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.dismissReplitConnectorSpec() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close specification", tint = Color.White)
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .background(ObsidianVoid, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = replitSpec,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFE5E7EB)
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(replitSpec)) },
                        modifier = Modifier.testTag("btn_copy_replit_spec")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy spec", tint = ElectricVolt, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", color = ElectricVolt)
                    }
                    TextButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "ANIKA INC Replit Connector Specification")
                                putExtra(Intent.EXTRA_TEXT, replitSpec)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Replit Connector Specification"))
                        },
                        modifier = Modifier.testTag("btn_share_replit_spec")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share spec", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissReplitConnectorSpec() }) {
                    Text("Done", color = ElectricVolt)
                }
            }
        )
    }
}

@Composable
private fun ConnectorsAndDiscoveryTab(
    uiState: AppBuilderUiState,
    viewModel: AppBuilderViewModel
) {
    var quickRepoInput by remember { mutableStateOf("") }
    var publicOwnerInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AnikaFiveLayerArchitectureCard(
                lovableState = uiState.lovableStatus.authState,
                replitState = uiState.replitStatus.authState,
                githubState = uiState.githubStatus.authState,
                registeredAppCount = uiState.registeredApps.size
            )
        }

        item {
            SectionHeader(
                title = "QUICK REPOSITORY INSPECTION",
                subtitle = "Inspect any synced Lovable, Replit, or GitHub repo via live API"
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                OutlinedTextField(
                    value = quickRepoInput,
                    onValueChange = { quickRepoInput = it },
                    label = { Text("GitHub URL or owner/repo") },
                    placeholder = { Text("leonardggarcia47-cell/Anika-inc") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_quick_github_repo")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.inspectAndRegisterGitHubRepo(quickRepoInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_quick_inspect_repo")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspect & Register", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = publicOwnerInput,
                        onValueChange = { publicOwnerInput = it },
                        label = { Text("Discover repos for GitHub user (blank = yours)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_github_owner_discover")
                    )
                    OutlinedButton(
                        onClick = { viewModel.discoverGitHubRepos(publicOwnerInput) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_discover_github_repos")
                    ) {
                        Text("Scan")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "PLATFORM ADAPTERS (REAL CONNECTIONS)",
                subtitle = "No undocumented endpoints · no fake connected states"
            )
        }

        item {
            PlatformConnectorCard(
                snapshot = uiState.lovableStatus,
                showEndpointField = true,
                endpointPlaceholder = "Lovable HTTPS MCP / API Endpoint URL",
                tokenPlaceholder = "Lovable Bearer / API Token (encrypted in vault)",
                primaryActionLabel = "Verify Lovable MCP",
                testTagPrefix = "lovable",
                onConnect = { url, tok -> viewModel.connectAndVerifyLovableMcp(url, tok) },
                onDisconnect = { viewModel.disconnectProvider("LOVABLE") },
                secondaryActionLabel = "Discover Synced Lovable Projects via GitHub",
                onSecondaryAction = { viewModel.discoverLovableSyncedRepos(publicOwnerInput) },
                onInvokeMcpTool = { toolName -> viewModel.invokeLovableMcpTool(toolName) }
            )
        }

        item {
            PlatformConnectorCard(
                snapshot = uiState.replitStatus,
                showEndpointField = true,
                endpointPlaceholder = "Optional Official Replit MCP HTTPS URL",
                tokenPlaceholder = "Optional Replit MCP Bearer Token",
                primaryActionLabel = "Verify Official MCP",
                testTagPrefix = "replit",
                onConnect = { url, tok -> viewModel.connectAndVerifyReplitMcp(url, tok) },
                onDisconnect = { viewModel.disconnectProvider("REPLIT") },
                secondaryActionLabel = "Scan Replit Repos (.replit / replit.nix) via GitHub",
                onSecondaryAction = { viewModel.discoverReplitWorkflowRepos(publicOwnerInput) },
                tertiaryActionLabel = "View Replit Connector Specification",
                onTertiaryAction = { viewModel.openReplitConnectorSpec() },
                onInvokeMcpTool = { toolName -> viewModel.invokeReplitMcpTool(toolName) }
            )
        }

        item {
            PlatformConnectorCard(
                snapshot = uiState.githubStatus,
                showEndpointField = false,
                endpointPlaceholder = "",
                tokenPlaceholder = "GitHub OAuth / Fine-Grained PAT (least privilege)",
                primaryActionLabel = "Verify GitHub Token",
                testTagPrefix = "github",
                onConnect = { _, tok -> viewModel.connectAndVerifyGitHub(tok) },
                onDisconnect = { viewModel.disconnectProvider("GITHUB") },
                secondaryActionLabel = "Discover Accessible Repositories",
                onSecondaryAction = { viewModel.discoverGitHubRepos("") }
            )
        }

        item {
            PlatformConnectorCard(
                snapshot = uiState.gitlabStatus,
                showEndpointField = true,
                endpointPlaceholder = "GitLab API v4 Base URL (default gitlab.com)",
                tokenPlaceholder = "GitLab Personal Access Token (PRIVATE-TOKEN)",
                primaryActionLabel = "Verify GitLab Token",
                testTagPrefix = "gitlab",
                onConnect = { url, tok -> viewModel.connectAndVerifyGitLab(url, tok) },
                onDisconnect = { viewModel.disconnectProvider("GITLAB") },
                secondaryActionLabel = "Discover GitLab Projects",
                onSecondaryAction = { viewModel.discoverGitLabProjects() }
            )
        }

        if (uiState.discoveredRepos.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "DISCOVERED REPOSITORIES (${uiState.discoveredRepos.size})",
                    subtitle = "Tap Import to inspect architecture & register in Meta Muse"
                )
            }
            items(uiState.discoveredRepos, key = { it.repositoryUrl }) { repo ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${repo.platformHint.label} · ${repo.primaryLanguage} · ${repo.permissionsSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricVolt,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Button(
                            onClick = { viewModel.inspectAndRegisterGitHubRepo(repo.repositoryUrl) },
                            enabled = repo.repositoryUrl.contains("github.com", true),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Import ${repo.name}", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Import", fontSize = 12.sp)
                        }
                    }
                    if (repo.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(repo.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD1D5DB), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedRegistryTab(
    uiState: AppBuilderUiState,
    viewModel: AppBuilderViewModel
) {
    var showManualForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf(BuilderPlatformOrigin.LOVABLE) }
    var workspaceId by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf("") }
    var repoUrl by remember { mutableStateOf("") }
    var appUrl by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("TypeScript") }

    val filtered = remember(uiState.registeredApps, uiState.selectedOriginFilter) {
        val f = uiState.selectedOriginFilter
        if (f == null) uiState.registeredApps else uiState.registeredApps.filter { it.platformOrigin == f.name }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionHeader(
                    title = "UNIFIED APP REGISTRY (${uiState.registeredApps.size})",
                    subtitle = "anika.external.app.registry · 19 tracked fields"
                )
                Button(
                    onClick = { showManualForm = !showManualForm },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_toggle_manual_register")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Text("Register", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            AnimatedVisibility(visible = showManualForm) {
                TerminalCard(highlightBorder = true) {
                    Text("Register External Application Metadata", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BuilderPlatformOrigin.entries.toTypedArray()) { o ->
                            FilterChip(selected = origin == o, onClick = { origin = o }, label = { Text(o.label) })
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Application Name *") }, modifier = Modifier.fillMaxWidth().testTag("input_manual_app_name"))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = workspaceId, onValueChange = { workspaceId = it }, label = { Text("Workspace ID") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = projectId, onValueChange = { projectId = it }, label = { Text("Project ID") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = repoUrl, onValueChange = { repoUrl = it }, label = { Text("HTTPS Repository URL") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = appUrl, onValueChange = { appUrl = it }, label = { Text("Published HTTPS URL") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, modifier = Modifier.width(120.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.registerManualExternalApp(name, origin, workspaceId, projectId, repoUrl, appUrl, language)
                            name = ""; workspaceId = ""; projectId = ""; repoUrl = ""; appUrl = ""
                            showManualForm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_manual_app")
                    ) {
                        Text("Save to Registry", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (uiState.duplicates.isNotEmpty()) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = PendingAmber, modifier = Modifier.size(18.dp))
                        Text("DUPLICATE / OVERLAP ALERT (${uiState.duplicates.size})", style = MaterialTheme.typography.titleSmall, color = PendingAmber, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    uiState.duplicates.forEach { d ->
                        Text(
                            text = "• ${d.appNameA} [${d.originA}] ↔ ${d.appNameB} [${d.originB}] (${d.similarityScorePct}%): ${d.matchReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFDE68A)
                        )
                    }
                }
            }
        }

        if (uiState.lastCommitComparison != null) {
            item {
                val cmp = uiState.lastCommitComparison
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("COMMIT DIFF: ${cmp.baseBranch}…${cmp.headBranch}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        StatusPill(label = cmp.status, tone = if (cmp.hasPotentialConflict) StatusTone.WARNING else StatusTone.SUCCESS)
                    }
                    Text(cmp.summary, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD1D5DB))
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedOriginFilter == null,
                        onClick = { viewModel.selectOriginFilter(null) },
                        label = { Text("All (${uiState.registeredApps.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricVolt, selectedLabelColor = Color.Black)
                    )
                }
                items(BuilderPlatformOrigin.entries.toTypedArray()) { o ->
                    val cnt = uiState.registeredApps.count { it.platformOrigin == o.name }
                    FilterChip(
                        selected = uiState.selectedOriginFilter == o,
                        onClick = { viewModel.selectOriginFilter(o) },
                        label = { Text("${o.label} ($cnt)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricVolt, selectedLabelColor = Color.Black)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                TerminalCard {
                    Text("No registered applications match this filter.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "No fake sample projects are preloaded. Connect GitHub, GitLab, or Lovable MCP in Tab 1 to inspect real projects, or use Register above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
        } else {
            items(filtered, key = { it.applicationId }) { app ->
                RegisteredExternalAppCard(
                    app = app,
                    isSelected = uiState.selectedApp?.applicationId == app.applicationId,
                    sampleFiles = uiState.sampleFilesByAppId[app.applicationId].orEmpty(),
                    onSelect = { viewModel.selectApp(app.applicationId) },
                    onReInspect = { viewModel.inspectAndRegisterGitHubRepo(app.repositoryUrl) },
                    onProbeDeploy = { viewModel.probeAppDeployment(app) },
                    onCompareBranches = { base, head -> viewModel.compareAppBranches(app, base, head) },
                    onOpenFile = { path -> viewModel.inspectSourceFile(app, path) },
                    onDelete = { viewModel.removeRegisteredApp(app.applicationId) }
                )
            }
        }
    }
}
