package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.screens.AiDeveloperAndBaseEngineeringScreen
import com.example.ui.screens.AiStudioAssistantScreen
import com.example.ui.screens.AnikaPhoneScreen
import com.example.ui.screens.AnikaToolsScreen
import com.example.ui.screens.AppBuilderCommandScreen
import com.example.ui.screens.BaseDevWorkspaceScreen
import com.example.ui.screens.BaseRpcTelemetryVerifierScreen
import com.example.ui.screens.BaseWalletScreen
import com.example.ui.screens.ChainStateSyncScreen
import com.example.ui.screens.CloudAndOpsHubScreen
import com.example.ui.screens.CrossProjectBridgeScreen
import com.example.ui.screens.DiagnosticsAndDossierScreen
import com.example.ui.screens.FacebookPostStudioScreen
import com.example.ui.screens.FinanceDepartmentScreen
import com.example.ui.screens.FinancialInstrumentsScreen
import com.example.ui.screens.GarciaSoundsAudioScreen
import com.example.ui.screens.GoogleBackendToolsScreen
import com.example.ui.screens.HdVideoToolsScreen
import com.example.ui.screens.InternalStorageToolsScreen
import com.example.ui.screens.MainnetExecutionHubScreen
import com.example.ui.screens.MetaMuseCommandScreen
import com.example.ui.MetaMuseCommandViewModel
import com.example.ui.screens.NexusEcosystemScreen
import com.example.ui.screens.RegistryScreen
import com.example.ui.screens.RevenueEngineScreen
import com.example.ui.screens.StudioWorkbenchScreen
import com.example.ui.screens.SunoCatalogAndVideoScreen
import com.example.ui.screens.SuperBuildScreen
import com.example.ui.screens.VerifierAndQrScreen
import com.example.ui.screens.Web3BrowserAndDriveScreen
import com.example.ui.screens.Web3ToolkitScreen

const val ROUTE_AI_STUDIO = "ai_studio"
const val ROUTE_GARCIA_SOUNDS = "garcia_sounds"
const val ROUTE_REGISTRY = "registry"
const val ROUTE_BASE_DEV = "base_dev"
const val ROUTE_CLOUD_OPS = "cloud_ops"
const val ROUTE_WORKBENCH = "studio_workbench"
const val ROUTE_FINANCE_DEPT = "finance_department"
const val ROUTE_NEXUS_ECOSYSTEM = "nexus_ecosystem"
const val ROUTE_META_MUSE_V9 = "meta_muse_v9"
const val ROUTE_APP_BUILDER = "app_builder_command"
const val ROUTE_FINANCIAL_INSTRUMENTS = "financial_instruments"
const val ROUTE_SUPER_BUILD = "super_build_hub"
const val ROUTE_REVENUE_ENGINE = "revenue_engine"
const val ROUTE_WALLET = "base_wallet"
const val ROUTE_VERIFIER = "verifier_qr"
const val ROUTE_DIAGNOSTICS = "diagnostics_dossier"
const val ROUTE_SUNO = "suno_catalog"
const val ROUTE_BRIDGE = "cross_project_bridge"
const val ROUTE_PHONE = "anika_phone"
const val ROUTE_WEB3_TOOLS = "web3_tools"
const val ROUTE_ANIKA_TOOLS = "anika_tools"
const val ROUTE_GOOGLE_BACKEND_TOOLS = "google_backend_tools"
const val ROUTE_HD_VIDEO_TOOLS = "hd_video_tools"
const val ROUTE_INTERNAL_STORAGE_TOOLS = "internal_storage_tools"
const val ROUTE_CHAIN_STATE_SYNC = "chain_state_sync"
const val ROUTE_FACEBOOK_STUDIO = "ai_facebook_studio"
const val ROUTE_MAINNET_EXECUTION = "mainnet_execution_hub"
const val ROUTE_WEB3_BROWSER_DRIVE = "web3_browser_drive"
const val ROUTE_RPC_TELEMETRY_VERIFIER = "base_rpc_telemetry_verifier"
const val ROUTE_AI_DEVELOPER_CENTER = "ai_developer_center"

private data class AnikaDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    AnikaDestination(
        route = ROUTE_AI_STUDIO,
        labelRes = R.string.nav_ai_studio,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_ai_studio"
    ),
    AnikaDestination(
        route = ROUTE_GARCIA_SOUNDS,
        labelRes = R.string.nav_garcia_sounds,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_garcia_sounds"
    ),
    AnikaDestination(
        route = ROUTE_REGISTRY,
        labelRes = R.string.nav_registry,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_tab_registry"
    ),
    AnikaDestination(
        route = ROUTE_BASE_DEV,
        labelRes = R.string.nav_base_dev,
        selectedIcon = Icons.Filled.Code,
        unselectedIcon = Icons.Outlined.Code,
        testTag = "nav_tab_base_dev"
    ),
    AnikaDestination(
        route = ROUTE_CLOUD_OPS,
        labelRes = R.string.nav_cloud_ops,
        selectedIcon = Icons.Filled.Cloud,
        unselectedIcon = Icons.Outlined.Cloud,
        testTag = "nav_tab_cloud_ops"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnikaApp(
    viewModel: AnikaViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val garciaSoundsState by viewModel.garciaSoundsState.collectAsStateWithLifecycle()
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
    val baseDevState by viewModel.baseDevState.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val workspaceProjects by viewModel.workspaceProjects.collectAsStateWithLifecycle()
    val solidityContracts by viewModel.solidityContracts.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val workbenchState by viewModel.workbenchState.collectAsStateWithLifecycle()
    val financeState by viewModel.financeState.collectAsStateWithLifecycle()
    val livePlaybackState by viewModel.livePlaybackState.collectAsStateWithLifecycle()
    val liveTrackPlayCounts by viewModel.liveTrackPlayCounts.collectAsStateWithLifecycle()
    val nexusEcosystemViewModel: NexusEcosystemViewModel = viewModel()
    val nexusEcosystemState by nexusEcosystemViewModel.uiState.collectAsStateWithLifecycle()
    val mainnetViewModel: MainnetExecutionViewModel = viewModel()
    val mainnetState by mainnetViewModel.state.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_AI_STUDIO
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.chain.statusBanner) {
        val banner = uiState.chain.statusBanner
        if (banner != null) {
            snackbarHostState.showSnackbar(banner)
            viewModel.dismissBanner()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_brand_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.org_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_GOOGLE_BACKEND_TOOLS) {
                                    navController.navigate(ROUTE_GOOGLE_BACKEND_TOOLS) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_google_backend_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_GOOGLE_BACKEND_TOOLS) Icons.Filled.Cloud else Icons.Outlined.Cloud,
                                contentDescription = stringResource(R.string.google_backend_tools_cd),
                                tint = if (currentRoute == ROUTE_GOOGLE_BACKEND_TOOLS) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_ANIKA_TOOLS) {
                                    navController.navigate(ROUTE_ANIKA_TOOLS) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_anika_tools_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_ANIKA_TOOLS) Icons.Filled.Handyman else Icons.Outlined.Handyman,
                                contentDescription = stringResource(R.string.anika_tools_cd),
                                tint = if (currentRoute == ROUTE_ANIKA_TOOLS) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_WEB3_TOOLS) {
                                    navController.navigate(ROUTE_WEB3_TOOLS) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_web3_tools_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_WEB3_TOOLS) Icons.Filled.Build else Icons.Outlined.Build,
                                contentDescription = stringResource(R.string.web3_tools_cd),
                                tint = if (currentRoute == ROUTE_WEB3_TOOLS) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_PHONE) {
                                    navController.navigate(ROUTE_PHONE) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_phone_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_PHONE) Icons.Filled.Phone else Icons.Outlined.Phone,
                                contentDescription = stringResource(R.string.phone_system_title),
                                tint = if (currentRoute == ROUTE_PHONE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_FINANCE_DEPT) {
                                    navController.navigate(ROUTE_FINANCE_DEPT) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_finance_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_FINANCE_DEPT) Icons.Filled.Assessment else Icons.Outlined.Assessment,
                                contentDescription = stringResource(R.string.finance_dept_cd),
                                tint = if (currentRoute == ROUTE_FINANCE_DEPT) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_WORKBENCH) {
                                    navController.navigate(ROUTE_WORKBENCH) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_workbench_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_WORKBENCH) Icons.Filled.Tune else Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.workbench_tools_cd),
                                tint = if (currentRoute == ROUTE_WORKBENCH) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_RPC_TELEMETRY_VERIFIER) {
                                    navController.navigate(ROUTE_RPC_TELEMETRY_VERIFIER) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_rpc_telemetry_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_RPC_TELEMETRY_VERIFIER) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                contentDescription = "Base RPC Telemetry & Verifier",
                                tint = if (currentRoute == ROUTE_RPC_TELEMETRY_VERIFIER) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        StatusPill(
                            label = "CHAIN ${baseDevState.activeNetwork.chainId}",
                            tone = if (baseDevState.activeNetwork.isTestnet) StatusTone.SUCCESS else StatusTone.VOLT,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_AI_STUDIO) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0))
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_AI_STUDIO) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_AI_STUDIO,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .widthIn(max = 840.dp)
                    ) {
                        composable(ROUTE_AI_STUDIO) {
                            AiStudioAssistantScreen(
                                uiState = uiState,
                                aiStudioState = aiStudioState,
                                chatMessages = aiChatMessages,
                                workspaceProjects = workspaceProjects,
                                activeNetworkLabel = baseDevState.activeNetwork.shortLabel,
                                wavExportsCount = garciaSoundsState.localExports.size,
                                onSelectMode = viewModel::selectAiStudioMode,
                                onPromptChanged = viewModel::updateAiStudioPrompt,
                                onSendPrompt = viewModel::sendAiStudioPrompt,
                                onClearChatHistory = viewModel::clearAiChatHistory,
                                onCreateProject = viewModel::createWorkspaceProject,
                                onSelectProject = viewModel::selectWorkspaceProject,
                                onDeleteProject = viewModel::deleteWorkspaceProject,
                                onOpenGarciaSounds = {
                                    navController.navigate(ROUTE_GARCIA_SOUNDS) { launchSingleTop = true }
                                },
                                onOpenBaseDev = {
                                    navController.navigate(ROUTE_BASE_DEV) { launchSingleTop = true }
                                },
                                onOpenCloudOps = {
                                    navController.navigate(ROUTE_CLOUD_OPS) { launchSingleTop = true }
                                },
                                onOpenWorkbench = {
                                    navController.navigate(ROUTE_WORKBENCH) { launchSingleTop = true }
                                },
                                onOpenFinanceDept = {
                                    navController.navigate(ROUTE_FINANCE_DEPT) { launchSingleTop = true }
                                },
                                onOpenNexusEcosystem = {
                                    navController.navigate(ROUTE_NEXUS_ECOSYSTEM) { launchSingleTop = true }
                                },
                                onOpenMetaMuseV9 = {
                                    navController.navigate(ROUTE_META_MUSE_V9) { launchSingleTop = true }
                                },
                                onOpenAppBuilder = {
                                    navController.navigate(ROUTE_APP_BUILDER) { launchSingleTop = true }
                                },
                                onOpenFinancialInstruments = {
                                    navController.navigate(ROUTE_FINANCIAL_INSTRUMENTS) { launchSingleTop = true }
                                },
                                onOpenSuperBuild = {
                                    navController.navigate(ROUTE_SUPER_BUILD) { launchSingleTop = true }
                                },
                                onOpenRevenueEngine = {
                                    navController.navigate(ROUTE_REVENUE_ENGINE) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_GARCIA_SOUNDS) {
                            GarciaSoundsAudioScreen(
                                state = garciaSoundsState,
                                onInspectAudioUri = viewModel::inspectGarciaAudioUri,
                                onSelectSampleRate = viewModel::selectGarciaSampleRate,
                                onSelectChannels = viewModel::selectGarciaChannels,
                                onStartConversion = viewModel::startGarciaWavConversion,
                                onCancelConversion = viewModel::cancelGarciaWavConversion,
                                onRefreshExports = viewModel::refreshGarciaExports,
                                onExportToSafUri = viewModel::exportGarciaWavToSafUri,
                                onDeleteExport = viewModel::deleteGarciaExport,
                                onOpenSunoCatalog = {
                                    navController.navigate(ROUTE_SUNO) { launchSingleTop = true }
                                },
                                onOpenHdVideoStudio = {
                                    navController.navigate(ROUTE_HD_VIDEO_TOOLS) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_BASE_DEV) {
                            BaseDevWorkspaceScreen(
                                uiState = uiState,
                                devState = baseDevState,
                                savedContracts = solidityContracts,
                                onSelectNetwork = viewModel::selectBaseDevNetwork,
                                onRefreshNetworkStatus = viewModel::refreshBaseDevNetworkStatus,
                                onInspectContractAddressChanged = viewModel::updateInspectContractAddress,
                                onInspectContract = viewModel::inspectBaseDevContract,
                                onReadCallChanged = viewModel::updateReadCallFields,
                                onRunReadOnlyCall = viewModel::runBaseDevReadCall,
                                onLoadTemplate = viewModel::loadSolidityTemplate,
                                onEditorChanged = viewModel::updateSolidityEditor,
                                onSaveContractDraft = viewModel::saveSolidityContractDraft,
                                onLoadSavedContract = viewModel::loadSavedSolidityContract,
                                onDeleteSavedContract = viewModel::deleteSavedSolidityContract,
                                onBytecodeChanged = viewModel::updateDeployBytecodeHex,
                                onPrepareDeploymentPlan = viewModel::prepareBaseDeploymentPlan,
                                onExecuteApprovedDeployment = viewModel::executeApprovedBaseDeployment,
                                onOpenWalletScreen = {
                                    navController.navigate(ROUTE_WALLET) { launchSingleTop = true }
                                },
                                onOpenVerifierScreen = {
                                    navController.navigate(ROUTE_VERIFIER) { launchSingleTop = true }
                                },
                                onOpenWeb3Tools = {
                                    navController.navigate(ROUTE_WEB3_TOOLS) { launchSingleTop = true }
                                },
                                onOpenChainSync = {
                                    navController.navigate(ROUTE_CHAIN_STATE_SYNC) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_CLOUD_OPS) {
                            CloudAndOpsHubScreen(
                                uiState = uiState,
                                auditLogs = auditLogs,
                                onFirebaseUserChanged = viewModel::onFirebaseUserChanged,
                                onSyncAllToFirestore = viewModel::syncAllToFirestore,
                                onClearAuditLogs = viewModel::clearLocalAuditLogs,
                                onOpenGoogleBackendTools = {
                                    navController.navigate(ROUTE_GOOGLE_BACKEND_TOOLS) { launchSingleTop = true }
                                },
                                onOpenDiagnostics = {
                                    navController.navigate(ROUTE_DIAGNOSTICS) { launchSingleTop = true }
                                },
                                onOpenCrossProjectBridge = {
                                    navController.navigate(ROUTE_BRIDGE) { launchSingleTop = true }
                                },
                                onOpenAnikaTools = {
                                    navController.navigate(ROUTE_ANIKA_TOOLS) { launchSingleTop = true }
                                },
                                onOpenInternalStorage = {
                                    navController.navigate(ROUTE_INTERNAL_STORAGE_TOOLS) { launchSingleTop = true }
                                },
                                onOpenPhoneSwitchboard = {
                                    navController.navigate(ROUTE_PHONE) { launchSingleTop = true }
                                },
                                onOpenFacebookStudio = {
                                    navController.navigate(ROUTE_FACEBOOK_STUDIO) { launchSingleTop = true }
                                },
                                onOpenWorkbench = {
                                    navController.navigate(ROUTE_WORKBENCH) { launchSingleTop = true }
                                },
                                onOpenFinanceDept = {
                                    navController.navigate(ROUTE_FINANCE_DEPT) { launchSingleTop = true }
                                },
                                onOpenNexusEcosystem = {
                                    navController.navigate(ROUTE_NEXUS_ECOSYSTEM) { launchSingleTop = true }
                                },
                                onOpenMetaMuseV9 = {
                                    navController.navigate(ROUTE_META_MUSE_V9) { launchSingleTop = true }
                                },
                                onOpenAppBuilder = {
                                    navController.navigate(ROUTE_APP_BUILDER) { launchSingleTop = true }
                                },
                                onOpenFinancialInstruments = {
                                    navController.navigate(ROUTE_FINANCIAL_INSTRUMENTS) { launchSingleTop = true }
                                },
                                onOpenSuperBuild = {
                                    navController.navigate(ROUTE_SUPER_BUILD) { launchSingleTop = true }
                                },
                                onOpenRevenueEngine = {
                                    navController.navigate(ROUTE_REVENUE_ENGINE) { launchSingleTop = true }
                                },
                                onOpenMainnetExecution = {
                                    navController.navigate(ROUTE_MAINNET_EXECUTION) { launchSingleTop = true }
                                },
                                onOpenWeb3BrowserDrive = {
                                    navController.navigate(ROUTE_WEB3_BROWSER_DRIVE) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_NEXUS_ECOSYSTEM) {
                            NexusEcosystemScreen(
                                state = nexusEcosystemState,
                                onNavigateBack = { navController.popBackStack() },
                                onRunFullSweep = nexusEcosystemViewModel::runFullStatusCheck,
                                onSelectFilter = nexusEcosystemViewModel::setFilter,
                                onSearchQueryChanged = nexusEcosystemViewModel::setSearchQuery,
                                onRefreshMarket = nexusEcosystemViewModel::refreshMarketData,
                                onAddressInputChanged = nexusEcosystemViewModel::setAddressInput,
                                onLookupBaseAddress = { nexusEcosystemViewModel.lookupBaseAddress() },
                                onCustomIpfsUrlChanged = nexusEcosystemViewModel::setCustomIpfsUrl,
                                onProbeCustomIpfs = nexusEcosystemViewModel::probeCustomIpfs,
                                onCustomBridgeUrlChanged = nexusEcosystemViewModel::setCustomBridgeUrl,
                                onProbeCustomBridge = nexusEcosystemViewModel::probeCustomWorkspaceBridge,
                                onPlayStoreQueryChanged = nexusEcosystemViewModel::setPlayStoreQuery,
                                onToggleOwnerAction = nexusEcosystemViewModel::toggleOwnerActionAcknowledged,
                                onBuildExportReport = nexusEcosystemViewModel::buildExportReport,
                                onOpenBaseDev = {
                                    navController.navigate(ROUTE_BASE_DEV) { launchSingleTop = true }
                                },
                                onOpenBaseWallet = {
                                    navController.navigate(ROUTE_WALLET) { launchSingleTop = true }
                                },
                                onOpenWeb3Tools = {
                                    navController.navigate(ROUTE_WEB3_TOOLS) { launchSingleTop = true }
                                },
                                onOpenVerifier = {
                                    navController.navigate(ROUTE_VERIFIER) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_FINANCE_DEPT) {
                            FinanceDepartmentScreen(
                                state = financeState,
                                onNavigateBack = { navController.popBackStack() },
                                onSeedBaselineFinance = viewModel::initializeBaselineFinanceWorkspace,
                                onAddLedgerEntry = viewModel::addFinanceLedgerEntry,
                                onUpdateLedgerStatus = viewModel::updateFinanceLedgerStatus,
                                onDeleteLedgerEntry = viewModel::deleteFinanceLedgerEntry,
                                onCreateInvoice = viewModel::createFinanceInvoice,
                                onUpdateInvoiceStatus = viewModel::updateFinanceInvoiceStatus,
                                onDeleteInvoice = viewModel::deleteFinanceInvoice,
                                onUpsertBudget = viewModel::upsertFinanceBudget,
                                onUpdateForecastParams = viewModel::updateFinanceForecastParameters,
                                onCalculateWaterfall = viewModel::calculateFinanceRoyaltyWaterfall,
                                onRecalculateTax = viewModel::updateTaxProvisionParameters,
                                onAskGeminiCfo = viewModel::askGeminiCfoAdvisor,
                                onDismissMessage = viewModel::dismissFinanceMessages
                            )
                        }
                        composable(ROUTE_WORKBENCH) {
                            StudioWorkbenchScreen(
                                uiState = uiState,
                                workbenchState = workbenchState,
                                activeNetwork = baseDevState.activeNetwork,
                                liveGasGwei = baseDevState.networkStatus?.gasPriceGwei,
                                localWavExports = garciaSoundsState.localExports,
                                onNavigateBack = { navController.popBackStack() },
                                onSelectLiquidatorClass = viewModel::selectLiquidatorClass,
                                onCalculateValuation = viewModel::calculateLiquidatorValuation,
                                onCreateGoal = viewModel::createLiquidatorGoal,
                                onRecordPledge = viewModel::recordLiquidatorPledge,
                                onRecordTokenizationMetadata = viewModel::recordLiquidatorTokenization,
                                onResetLiquidatorSession = viewModel::resetLiquidatorSession,
                                onInspectLocalWav = viewModel::inspectLocalWavForDsp,
                                onInspectSafWavUri = viewModel::inspectSafWavForDsp,
                                onEstimateBaseL2Gas = viewModel::estimateBaseL2GasFee,
                                onSelectGsmc2Action = viewModel::selectGsmc2Action,
                                onEncodeGsmc2Calldata = viewModel::encodeGsmc2Calldata,
                                onRefreshDeviceTelemetry = viewModel::refreshDeviceTelemetrySnapshot,
                                rpcLatencyMs = baseDevState.networkStatus?.latencyMs,
                                onRefreshBuildProvenance = viewModel::refreshBuildProvenanceSnapshot,
                                onRefreshHardwareLab = viewModel::refreshHardwareLabSnapshot,
                                onUpdateConnectorAddress = viewModel::updateIpLiquidatorConnectorAddress,
                                onSelectConnectorCurrency = viewModel::selectIpLiquidatorCurrency,
                                onVerifyAssetOnBaseCatalog = viewModel::verifyAssetOnBaseCatalog,
                                onLockConnectorCollateral = viewModel::lockConnectorCollateral,
                                onDrawConnectorLoan = viewModel::drawConnectorLoan,
                                onRepayConnectorLoan = viewModel::repayConnectorLoan,
                                onReleaseConnectorCollateral = viewModel::releaseConnectorCollateral,
                                onLiquidateConnectorCollateral = viewModel::liquidateConnectorCollateral,
                                onCaptureConnectorReceiptTx = { txHash, assetId, note ->
                                    viewModel.captureSendTimeTransaction(
                                        sendTimeTxHash = txHash,
                                        coinbaseTxId = null,
                                        assetId = assetId,
                                        note = note
                                    )
                                },
                                onSyncPublicSunoCatalog = viewModel::syncPublicSunoCatalogToRegistry,
                                onBulkImportSunoCatalog = viewModel::bulkImportSunoCatalogText,
                                livePlaybackState = livePlaybackState,
                                livePlayCounts = liveTrackPlayCounts,
                                onStartFreshVault = viewModel::startFreshNexusStellarVault,
                                onSyncAllAssetsAndSongs = viewModel::syncAllAssetsAndSongsToVaultAndLedger,
                                onConnectAndSyncLovable = viewModel::connectAndSyncLovableIpLiquidator,
                                onDisconnectLovable = viewModel::disconnectLovableIpLiquidator,
                                onPlayOrToggleTrack = viewModel::playOrToggleSunoTrack,
                                onPauseTrack = viewModel::pauseLiveSong,
                                onStopTrack = viewModel::stopLiveSong,
                                onUnlockAllVaultPositions = viewModel::unlockAllVaultPositionsGlobal
                            )
                        }
                        composable(ROUTE_REGISTRY) {
                            RegistryScreen(
                                uiState = uiState,
                                onRegisterAsset = viewModel::registerAsset,
                                onLoadPresets = viewModel::loadFounderPresets,
                                onDeleteAsset = viewModel::deleteAsset,
                                onAnchorAssetViaHash = { asset, txHash ->
                                    val label = asset.tokenSymbol.ifBlank { asset.title }
                                    viewModel.captureSendTimeTransaction(
                                        sendTimeTxHash = txHash,
                                        coinbaseTxId = null,
                                        assetId = asset.id,
                                        note = "Anchor verification for $label"
                                    )
                                },
                                onPublishAssetToContract = { asset ->
                                    viewModel.publishAssetToSmartContract(asset, userApproved = true)
                                },
                                onUpdateAssetValuation = viewModel::updateAssetTokenValuation,
                                onDismissPreflightMessages = viewModel::dismissAssetPreflightMessages,
                                onCapitalizeAppraisedAsset = viewModel::capitalizeAppraisedAsset,
                                onAskGeminiAppraisalRationale = viewModel::askGeminiAppraisalRationale,
                                onRefreshWallet = viewModel::refreshWalletAndContracts
                            )
                        }
                        composable(ROUTE_WALLET) {
                            BaseWalletScreen(
                                uiState = uiState,
                                onAddressChanged = viewModel::updateActiveWalletAddress,
                                onCustomContractChanged = viewModel::updateCustomContractAddress,
                                onRefreshWalletAndContracts = viewModel::refreshWalletAndContracts,
                                onGenerateEip191 = viewModel::generateEip191Challenge,
                                onCaptureTransaction = { hash, uuid, note ->
                                    viewModel.captureSendTimeTransaction(hash, uuid, null, note)
                                },
                                onEvaluateGuardrails = viewModel::evaluateAgentGuardrailOrder,
                                onGenerateNativeWallet = viewModel::generateNativeWallet,
                                onImportNativeWallet = viewModel::importNativeWallet,
                                onRefreshNativeWallet = viewModel::refreshNativeWalletBalance,
                                onSendNativeTransfer = viewModel::sendNativeEthTransfer,
                                onDeployNativeContract = viewModel::deployNativeFactoryContract,
                                onRunDiagnosticProbe = viewModel::runWalletAndEip6963Diagnostic,
                                onSyncUiToSdkAddress = viewModel::syncUiAccountToSdkAddress,
                                onClearEip6963Logs = viewModel::clearEip6963EventLogs,
                                onLaunchCoinbaseWallet = viewModel::logCoinbaseLaunchRequest,
                                onOpenWeb3Tools = {
                                    navController.navigate(ROUTE_WEB3_TOOLS) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(ROUTE_VERIFIER) {
                            VerifierAndQrScreen(
                                uiState = uiState,
                                onVerifierInputChanged = viewModel::updateVerifierInput,
                                onVerifyTransaction = viewModel::verifyBaseTransaction,
                                onClearLogs = viewModel::clearVerificationLogs,
                                onRefreshQr = viewModel::refreshLocalNetworkQr
                            )
                        }
                        composable(ROUTE_DIAGNOSTICS) {
                            DiagnosticsAndDossierScreen(
                                uiState = uiState,
                                onPingAllNodes = viewModel::pingAllRpcNodes,
                                onRefreshTelemetry = viewModel::refreshBaseTelemetry,
                                onRunDiagnosticProbe = viewModel::runWalletAndEip6963Diagnostic,
                                onSyncUiToSdkAddress = viewModel::syncUiAccountToSdkAddress,
                                onClearEip6963Logs = viewModel::clearEip6963EventLogs,
                                onLaunchCoinbaseWallet = viewModel::logCoinbaseLaunchRequest,
                                onSelectSplitTier = viewModel::selectSplitTier,
                                onBuildJsonDossier = viewModel::buildPartnerDossierJson,
                                onBuildMarkdownDossier = viewModel::buildPartnerDossierMarkdown,
                                onOpenInternalStorageTools = {
                                    navController.navigate(ROUTE_INTERNAL_STORAGE_TOOLS) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenChainStateSync = {
                                    navController.navigate(ROUTE_CHAIN_STATE_SYNC) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(ROUTE_SUNO) {
                            SunoCatalogAndVideoScreen(
                                uiState = uiState,
                                geminiPrompt = uiState.chain.geminiPrompt,
                                onGeminiPromptChanged = viewModel::updateGeminiPrompt,
                                onAskGemini = viewModel::askGemini,
                                isAskingGemini = uiState.chain.isAskingGemini,
                                geminiAnswer = uiState.chain.geminiAnswer,
                                geminiError = uiState.chain.geminiError,
                                onAnchorVideoToBasePath = viewModel::anchorVideoToBasePath,
                                onOpenHdVideoTools = {
                                    navController.navigate(ROUTE_HD_VIDEO_TOOLS) {
                                        launchSingleTop = true
                                    }
                                },
                                onSyncPublicSunoCatalog = viewModel::syncPublicSunoCatalogToRegistry,
                                onImportSunoCatalogFileUri = viewModel::bulkImportSunoCatalogFromUri,
                                isBulkImporting = workbenchState.connector.isBulkImporting,
                                bulkImportSummary = workbenchState.connector.bulkImportSummary,
                                livePlaybackState = livePlaybackState,
                                livePlayCounts = liveTrackPlayCounts,
                                onPlayOrToggleTrack = viewModel::playOrToggleSunoTrack,
                                onPauseTrack = viewModel::pauseLiveSong,
                                onStopTrack = viewModel::stopLiveSong,
                                onAttachAudioToTrack = viewModel::attachAudioSourceToTrack,
                                mainnetState = mainnetState,
                                sunoIpActions = remember(mainnetViewModel) { mainnetViewModel.buildSunoIpTechActions() },
                                onSaveReportToDrive = { title, cat, body ->
                                    mainnetViewModel.saveEncryptedDriveDocument(title, cat, body)
                                }
                            )
                        }
                        composable(ROUTE_BRIDGE) {
                            CrossProjectBridgeScreen(
                                uiState = uiState,
                                onSyncToFirestore = viewModel::syncAllToFirestore,
                                onBaseExecuteInputChanged = viewModel::updateBaseExecuteInput,
                                onLoadSampleBaseExecute = viewModel::loadSampleBaseExecuteInput,
                                onExecuteBaseToLedger = { viewModel.executeBaseToLedgerSinglePass() },
                                onOpenGoogleBackendTools = {
                                    navController.navigate(ROUTE_GOOGLE_BACKEND_TOOLS) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(ROUTE_FACEBOOK_STUDIO) {
                            FacebookPostStudioScreen(uiState = uiState)
                        }
                        composable(ROUTE_PHONE) {
                            AnikaPhoneScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onSelectExtension = viewModel::selectPhoneExtension,
                                onDialedNumberChanged = viewModel::updateDialedNumber,
                                onAppendDigit = viewModel::appendDialDigit,
                                onBackspaceDigit = viewModel::backspaceDialDigit,
                                onClearNumber = viewModel::clearDialedNumber,
                                onInquiryChanged = viewModel::updatePhoneInquiry,
                                onRouteInquiryWithGemini = { viewModel.routeCallWithGemini() },
                                onRecordIntentAction = viewModel::recordPhoneIntentAction,
                                onClearLogs = viewModel::clearPhoneLogs
                            )
                        }
                        composable(ROUTE_WEB3_TOOLS) {
                            Web3ToolkitScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onEncodeAbiOnly = viewModel::encodeAbiOnly,
                                onRunAbiEthCall = viewModel::runAbiEthCall,
                                onInspectErc20 = viewModel::inspectErc20OnBase,
                                onFetchLatestBlock = viewModel::fetchLatestBaseBlock,
                                onSignCustomMessageEip191 = viewModel::signCustomMessageEip191,
                                onRecoverEip191Signer = viewModel::recoverEip191Signer
                            )
                        }
                        composable(ROUTE_ANIKA_TOOLS) {
                            AnikaToolsScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onGenerateIpProofFromText = viewModel::generateIpProofFromText,
                                onGenerateIpProofFromUri = viewModel::generateIpProofFromUri,
                                onInspectContractBytecode = viewModel::inspectContractBytecode,
                                onRunBatchBaseAudit = viewModel::runBatchBaseAudit
                            )
                        }
                        composable(ROUTE_GOOGLE_BACKEND_TOOLS) {
                            GoogleBackendToolsScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onFirebaseUserChanged = viewModel::onFirebaseUserChanged,
                                onRefreshTokens = viewModel::refreshGoogleAuthAndAppCheckTokens,
                                onGatewayUrlChanged = viewModel::updateGatewayUrl,
                                onGatewayMethodChanged = viewModel::updateGatewayMethod,
                                onGatewayBodyChanged = viewModel::updateGatewayBody,
                                onProbeGateway = viewModel::probeCloudRunGateway,
                                onSyncAllToFirestore = viewModel::syncAllToFirestore,
                                onFetchCloudSnapshot = viewModel::fetchFirestoreCloudSnapshot,
                                onSaveSplitAgreementToFirestore = viewModel::saveActiveSplitAgreementToFirestore,
                                onRunBackendAiAudit = viewModel::runGoogleBackendAiAudit
                            )
                        }
                        composable(ROUTE_HD_VIDEO_TOOLS) {
                            HdVideoToolsScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onSelectTrack = viewModel::selectHdVideoTrack,
                                onRenderRealHdMp4 = viewModel::renderRealHdMp4,
                                onInspectVideoUri = viewModel::inspectPickedVideoUri,
                                onScanDeviceCodecs = viewModel::scanDeviceVideoCodecs,
                                onGenerateStoryboard = viewModel::generateHdStoryboardWithGemini,
                                onAnchorVideoToBasePath = viewModel::anchorVideoToBasePath
                            )
                        }
                        composable(ROUTE_INTERNAL_STORAGE_TOOLS) {
                            InternalStorageToolsScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onScanStorage = viewModel::scanInternalStorage,
                                onSaveVaultDoc = viewModel::saveDocumentToInternalVault,
                                onImportUriToVault = viewModel::importUriToInternalVault,
                                onPreviewFile = viewModel::previewInternalSandboxFile,
                                onDismissPreview = viewModel::dismissInternalPreview,
                                onDeleteSafeFile = viewModel::deleteSafeInternalFile,
                                onClearCache = viewModel::clearAppInternalCache,
                                onCreateRoomBackup = viewModel::createInternalRoomBackup,
                                onRestoreBackupUri = viewModel::verifyAndRestoreBackupFromUri
                            )
                        }
                        composable(ROUTE_CHAIN_STATE_SYNC) {
                            ChainStateSyncScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onRunReconciliation = viewModel::runChainStateReconciliation,
                                onSelectFilter = viewModel::selectChainSyncFilter
                            )
                        }
                        composable(ROUTE_META_MUSE_V9) {
                            val metaMuseVm: MetaMuseCommandViewModel = viewModel()
                            MetaMuseCommandScreen(
                                viewModel = metaMuseVm,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToRoute = { targetRoute ->
                                    navController.navigate(targetRoute) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(ROUTE_APP_BUILDER) {
                            val appBuilderVm: AppBuilderViewModel = viewModel()
                            AppBuilderCommandScreen(
                                viewModel = appBuilderVm,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_FINANCIAL_INSTRUMENTS) {
                            val finVm: FinancialInstrumentsViewModel = viewModel()
                            FinancialInstrumentsScreen(
                                viewModel = finVm,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_SUPER_BUILD) {
                            val superVm: SuperBuildViewModel = viewModel()
                            SuperBuildScreen(
                                viewModel = superVm,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToRoute = { route ->
                                    runCatching { navController.navigate(route) { launchSingleTop = true } }
                                }
                            )
                        }
                        composable(ROUTE_REVENUE_ENGINE) {
                            val revVm: RevenueEngineViewModel = viewModel()
                            RevenueEngineScreen(
                                viewModel = revVm,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToRoute = { route ->
                                    runCatching { navController.navigate(route) { launchSingleTop = true } }
                                }
                            )
                        }
                        composable(ROUTE_RPC_TELEMETRY_VERIFIER) {
                            BaseRpcTelemetryVerifierScreen(
                                state = mainnetState,
                                assets = uiState.assets,
                                vaultPositions = workbenchState.connector.positions,
                                trackedTransactions = uiState.transactions,
                                onVerifyReceipt = mainnetViewModel::verifyTransactionReceipt,
                                onInspectBaseMainnet = mainnetViewModel::inspectBaseMainnetAndWallet,
                                onPingAllEndpoints = mainnetViewModel::inspectBaseMainnetAndWallet,
                                onBuildAndSimulateTx = mainnetViewModel::buildAndSimulateTransaction,
                                onAuthorizeTx = mainnetViewModel::authorizeActiveDraft,
                                onSignAndBroadcastLocal = mainnetViewModel::signAndBroadcastWithLocalKeystore,
                                onNavigateBack = { navController.popBackStack() },
                                connectorState = workbenchState.connector,
                                livePlaybackState = livePlaybackState,
                                livePlayCounts = liveTrackPlayCounts,
                                onStartFreshVault = viewModel::startFreshNexusStellarVault,
                                onSyncAllAssetsAndSongs = viewModel::syncAllAssetsAndSongsToVaultAndLedger,
                                onConnectAndSyncLovable = viewModel::connectAndSyncLovableIpLiquidator,
                                onDisconnectLovable = viewModel::disconnectLovableIpLiquidator,
                                onPlayOrToggleTrack = viewModel::playOrToggleSunoTrack,
                                onPauseTrack = viewModel::pauseLiveSong,
                                onStopTrack = viewModel::stopLiveSong
                            )
                        }
                        composable(ROUTE_MAINNET_EXECUTION) {
                            val effectiveWallet = mainnetState.walletActivation.checksumAddress
                                .ifBlank { uiState.chain.activeWalletAddress }
                            MainnetExecutionHubScreen(
                                state = mainnetState,
                                assets = uiState.assets,
                                vaultPositions = workbenchState.connector.positions,
                                trackedTransactions = uiState.transactions,
                                walletAddress = effectiveWallet,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenWeb3BrowserDrive = {
                                    navController.navigate(ROUTE_WEB3_BROWSER_DRIVE) { launchSingleTop = true }
                                },
                                onRecomputeReport = {
                                    mainnetViewModel.recomputeIpAndVaultReport(
                                        assets = uiState.assets,
                                        vaultPositions = workbenchState.connector.positions,
                                        trackedTransactions = uiState.transactions,
                                        walletAddress = effectiveWallet
                                    )
                                },
                                onInspectBaseMainnet = mainnetViewModel::inspectBaseMainnetAndWallet,
                                onRecordAppraisal = { assetId, usdRaw, appraiser, dateIso, notes ->
                                    mainnetViewModel.recordIndependentAppraisal(
                                        assetId = assetId,
                                        appraisedUsdRaw = usdRaw,
                                        appraiserName = appraiser,
                                        appraisalDateIso = dateIso,
                                        notes = notes,
                                        assets = uiState.assets,
                                        vaultPositions = workbenchState.connector.positions,
                                        trackedTransactions = uiState.transactions
                                    )
                                },
                                onBuildAndSimulateTx = mainnetViewModel::buildAndSimulateTransaction,
                                onAuthorizeTx = mainnetViewModel::authorizeActiveDraft,
                                onSignAndBroadcastLocal = mainnetViewModel::signAndBroadcastWithLocalKeystore,
                                onVerifyReceipt = mainnetViewModel::verifyTransactionReceipt,
                                onRunMuseAudit = {
                                    mainnetViewModel.runMuseFullIpAndVaultAudit(
                                        assets = uiState.assets,
                                        vaultPositions = workbenchState.connector.positions,
                                        trackedTransactions = uiState.transactions
                                    )
                                },
                                onRunMuseReceiptSweep = {
                                    mainnetViewModel.runMuseVerifyPendingReceipts(uiState.transactions)
                                },
                                onSaveReportToDrive = { title, cat, body ->
                                    mainnetViewModel.saveEncryptedDriveDocument(title, cat, body)
                                },
                                onConnectEmbeddedKeystore = mainnetViewModel::connectEmbeddedKeystoreWallet,
                                onGenerateSealedKeystore = mainnetViewModel::generateAndActivateKeystoreWallet,
                                onConnectExternalAddress = mainnetViewModel::connectExternalWalletAddress,
                                onVerifyEmbeddedOwnership = mainnetViewModel::verifyEmbeddedOwnershipProof,
                                onVerifyExternalSignature = mainnetViewModel::verifyExternalOwnershipSignature,
                                onDisconnectWallet = mainnetViewModel::disconnectWallet,
                                onNavigateRoute = { route ->
                                    runCatching { navController.navigate(route) { launchSingleTop = true } }
                                },
                                onAnalyzeContractTemplate = mainnetViewModel::analyzeContractTemplate,
                                onStageContractManifest = mainnetViewModel::stageContractDeploymentManifest,
                                onPostJournalEntry = mainnetViewModel::postUniversalJournalEntry,
                                onComputeRoyaltySplit = mainnetViewModel::computeSampleRoyaltyWaterfall,
                                onSchedulePayout = mainnetViewModel::scheduleTreasuryPayout,
                                onSelectRbacRole = mainnetViewModel::selectRbacRole,
                                onToggleMfa = mainnetViewModel::setMfaVerified,
                                onDispatchAgentHandoff = mainnetViewModel::dispatchAgentHandoff,
                                onSpeedUpPendingTx = mainnetViewModel::prepareSpeedUpForPendingTx,
                                onCancelPendingTx = mainnetViewModel::prepareCancelForPendingTx,
                                onRunMuseMissingDocsAudit = mainnetViewModel::runMuseMissingDocsAudit,
                                onQueueUpgradeTimelock = mainnetViewModel::queueContractUpgradeTimelock,
                                onRouteScheduledPayout = mainnetViewModel::routeScheduledPayoutToTxEngine,
                                onStageTokenIssuance = mainnetViewModel::stageIpTokenIssuance,
                                onStageTokenRedemption = mainnetViewModel::stageIpTokenRedemption,
                                onCreateCustomAgent = mainnetViewModel::createCustomAiAgent,
                                onAddDevTask = mainnetViewModel::addDevTask,
                                onAdvanceDevTask = mainnetViewModel::advanceDevTaskStatus,
                                onExportRecoverySnapshot = mainnetViewModel::exportDisasterRecoverySnapshot,
                                onRestoreRecoverySnapshot = mainnetViewModel::restoreLatestDisasterRecoverySnapshot,
                                socActions = remember(mainnetViewModel) { mainnetViewModel.buildSocActions() },
                                toolCenterActions = remember(mainnetViewModel) { mainnetViewModel.buildToolCenterActions() },
                                portfolioActions = remember(mainnetViewModel) { mainnetViewModel.buildAssetPortfolioActions() },
                                ifsActions = remember(mainnetViewModel) { mainnetViewModel.buildIfsConnectorActions() },
                                cdpFactoryActions = remember(mainnetViewModel) { mainnetViewModel.buildCoinbaseFactoryActions() },
                                universalActions = remember(mainnetViewModel) { mainnetViewModel.buildUniversalPlatformActions() },
                                sunoIpActions = remember(mainnetViewModel) { mainnetViewModel.buildSunoIpTechActions() },
                                aiDevActions = remember(mainnetViewModel) { mainnetViewModel.buildAiDeveloperWorkbenchActions() }
                            )
                        }
                        composable(ROUTE_AI_DEVELOPER_CENTER) {
                            AiDeveloperAndBaseEngineeringScreen(
                                state = mainnetState,
                                actions = remember(mainnetViewModel) { mainnetViewModel.buildAiDeveloperWorkbenchActions() },
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_WEB3_BROWSER_DRIVE) {
                            Web3BrowserAndDriveScreen(
                                state = mainnetState,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateUrl = mainnetViewModel::navigateBrowserTo,
                                onToggleOriginAddressPermission = mainnetViewModel::toggleOriginAddressPermission,
                                onRevokeOrigin = mainnetViewModel::revokeOriginPermissions,
                                onSaveDocument = { title, cat, body ->
                                    mainnetViewModel.saveEncryptedDriveDocument(title, cat, body)
                                },
                                onSaveDocumentWithMetadata = { title, cat, body, ipRecordId, mime ->
                                    mainnetViewModel.saveEncryptedDriveDocument(title, cat, body, ipRecordId, mime)
                                },
                                onOpenDocument = mainnetViewModel::openEncryptedDriveDocument,
                                onClosePreview = mainnetViewModel::closeDecryptedPreview,
                                onDeleteDocument = mainnetViewModel::deleteEncryptedDriveDocument,
                                onCreateBackupBundle = {
                                    mainnetViewModel.createEncryptedBackupBundle(
                                        assets = uiState.assets,
                                        vaultPositions = workbenchState.connector.positions,
                                        trackedTransactions = uiState.transactions
                                    )
                                },
                                onVerifyDriveIntegrity = mainnetViewModel::verifyDriveBackupIntegrity,
                                onEnqueueDAppRequest = mainnetViewModel::enqueueDAppBridgeRequest,
                                onDismissDAppRequest = mainnetViewModel::dismissDAppBridgeRequest,
                                onInspectAddress = mainnetViewModel::inspectBrowserAddressOrToken,
                                onInspectErc20Token = mainnetViewModel::inspectBrowserErc20Token,
                                onValidateWalletConnect = mainnetViewModel::validateWalletConnectPairingUri,
                                onSelectDriveFolder = mainnetViewModel::setDriveFolderFilter,
                                onDriveSearchChanged = mainnetViewModel::setDriveSearchQuery,
                                onSaveDocumentInFolder = mainnetViewModel::saveEncryptedDriveDocumentInFolder
                            )
                        }
                    }
                }
            }
        }
    }
}
