package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import com.example.data.firestore.FirestoreAuditLog
import com.example.data.firestore.FirestoreCloudSnapshot
import com.example.data.firestore.FirestoreRepository
import com.example.data.firestore.FirestoreSplitAgreement
import com.example.data.firestore.FirestoreTransactionRecord
import com.example.data.firestore.FirestoreUserProfile
import com.example.data.firestore.FirestoreVaultAsset
import com.example.data.firestore.FirestoreWorkspaceProject
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.FinanceBudgetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.PhoneDispatchLogEntity
import com.example.data.local.RpcHealthMetricEntity
import com.example.data.local.SolidityContractEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.data.local.VerificationLogEntity
import com.example.data.local.WorkspaceProjectEntity
import com.example.data.repository.AnikaRepository
import com.example.domain.AbiCalldataTool
import com.example.domain.AbiEncodedPayload
import com.example.domain.AgentWalletGuardrails
import com.example.domain.AiStudioEngine
import com.example.domain.AiStudioMode
import com.example.domain.AnikaConstants
import com.example.domain.AnikaExtension
import com.example.domain.AnikaOperationalToolsEngine
import com.example.domain.AssetDigestUtils
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AudioTargetChannels
import com.example.domain.AudioTargetSampleRate
import com.example.domain.BaseBlockSummary
import com.example.domain.BaseDevWorkspaceEngine
import com.example.domain.BaseExecuteLedgerEntry
import com.example.domain.BaseExecuteToLedgerHandler
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.BatchAddressAuditItem
import com.example.domain.BytecodeAnalysisReport
import com.example.domain.CoinbaseWalletLinks
import com.example.domain.Eip191RecoveryResult
import com.example.domain.Eip191SignatureTool
import com.example.domain.ChainStateSyncEngine
import com.example.domain.ChainStateSyncReport
import com.example.domain.Erc20InspectionSnapshot
import com.example.domain.FinanceCfoStructuredAdvice
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryStatus
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.domain.GoogleBackendAuditResult
import com.example.domain.GoogleBackendToolsEngine
import com.example.domain.GuardrailCheckResult
import com.example.domain.HdCodecStandard
import com.example.domain.HdResolutionPreset
import com.example.domain.HdStoryboardPlan
import com.example.domain.HdStoryboardScene
import com.example.domain.HdVideoToolsEngine
import com.example.domain.InternalFileEntry
import com.example.domain.InternalStorageTelemetry
import com.example.domain.InternalStorageToolsEngine
import com.example.domain.IpAppraisalReport
import com.example.domain.IpProofCertificate
import com.example.domain.JwtClaimsSnapshot
import com.example.domain.PartnerDossierBuilder
import com.example.domain.PhoneDirectory
import com.example.domain.ProjectionSummary
import com.example.domain.RoomBackupSnapshot
import com.example.domain.RoyaltyProjectionEngine
import com.example.domain.RoyaltyWaterfallResult
import com.example.domain.SplitAgreementEngine
import com.example.domain.SplitTier
import com.example.domain.StudioWorkbenchEngine
import com.example.domain.SunoCatalog
import com.example.domain.SunoTrack
import com.example.domain.TokenizationMetadataRecord
import com.example.domain.VaultDocumentMeta
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.BaseL2GasOperation
import com.example.domain.Gsmc2CalldataAction
import com.example.domain.IpLiquidatorAssetClass
import com.example.domain.LiquidatorGoal
import com.example.domain.LoanAuditEvent
import com.example.audio.LivePlaybackState
import com.example.audio.LiveSongPlaybackEngine
import com.example.domain.LoanCurrency
import com.example.domain.NexusStellarVaultAndLovableEngine
import com.example.domain.SunoCatalogBulkImporter
import com.example.domain.TxHashValidator
import com.example.network.BaseRpcMetricsStore
import com.example.network.CloudBridgeProbeResult
import com.example.network.ContractInspectionResult
import com.example.network.FactoryDeployPreflight
import com.example.network.GoogleCloudBridgeProbeClient
import com.example.network.LovablePlatformAdapter
import com.example.network.RpcNetworkObservation
import com.example.network.WalletChainSnapshot
import com.example.ui.screens.AiStudioUiState
import com.example.ui.screens.BaseDevWorkspaceUiState
import com.example.ui.screens.FinanceCfoAiService
import com.example.ui.screens.FinanceDepartmentUiState
import com.example.ui.screens.GarciaSoundsUiState
import com.example.ui.screens.GeminiFailoverHelper
import com.example.ui.screens.StudioWorkbenchUiState
import com.example.util.AndroidAudioConverter
import com.example.util.AndroidBuildProvenanceInspector
import com.example.util.AndroidDeviceAndAudioInspector
import com.example.util.AndroidHardwareLabInspector
import com.example.util.AppBuilderCredentialVault
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.example.util.CredentialProviderKey
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import com.example.util.AndroidHdVideoProcessor
import com.example.util.AndroidInternalStorageManager
import com.example.util.DeviceVideoCodecCapability
import com.example.util.InspectedVideoMetadata
import com.example.util.LocalNetworkQrUtils
import com.example.util.RenderedHdMp4Artifact
import com.example.wallet.AccountMatchStatus
import com.example.wallet.BaseMainnetWalletActivator
import com.example.wallet.BaseTelemetryResult
import com.example.wallet.CoinbaseConnectionStatus
import com.example.wallet.CoinbaseEip6963Probe
import com.example.wallet.Eip6963EventType
import com.example.wallet.SdkAccountMatcher
import com.example.wallet.SharedWalletSession
import com.example.wallet.WalletConnection
import com.example.wallet.WalletConnectionStateStore
import com.example.wallet.WalletManager
import com.example.wallet.WalletProviderSource
import com.example.wallet.WalletSdkDiagnosticState
import com.example.wallet.WalletSessionState
import com.example.worker.BaseRpcPingWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class PhoneRoutingResult(
    val targetExtension: String,
    val departmentName: String,
    val priority: String,
    val autoAttendantScript: String,
    val followUpSmsBody: String
)

data class PhoneSystemUiState(
    val dialedNumber: String = PhoneDirectory.SWITCHBOARD_MAIN_NUMBER,
    val selectedExtension: AnikaExtension = PhoneDirectory.extensions.first(),
    val inquiryInput: String = "Incoming partner inquiry regarding 44-track Suno licensing & Base 8453 split settlement.",
    val isRoutingCall: Boolean = false,
    val routingResult: PhoneRoutingResult? = null,
    val routingError: String? = null
)

data class Web3ToolsUiState(
    val isRunningEthCall: Boolean = false,
    val encodedPayload: AbiEncodedPayload? = null,
    val ethCallRawHex: String? = null,
    val ethCallDecoded: String? = null,
    val ethCallGasEstimate: Long? = null,
    val ethCallEndpoint: String? = null,
    val ethCallError: String? = null,
    val isInspectingErc20: Boolean = false,
    val erc20Snapshot: Erc20InspectionSnapshot? = null,
    val erc20Error: String? = null,
    val isFetchingBlock: Boolean = false,
    val latestBlockSummary: BaseBlockSummary? = null,
    val blockError: String? = null,
    val eip191ToolResult: Eip191RecoveryResult? = null,
    val eip191ToolError: String? = null
)

data class OperationalToolsUiState(
    val isHashingFile: Boolean = false,
    val ipProofCertificate: IpProofCertificate? = null,
    val ipProofError: String? = null,
    val isAnalyzingBytecode: Boolean = false,
    val bytecodeReport: BytecodeAnalysisReport? = null,
    val bytecodeError: String? = null,
    val isRunningBatchAudit: Boolean = false,
    val batchAuditItems: List<BatchAddressAuditItem> = emptyList(),
    val batchAuditError: String? = null
)

data class GoogleBackendToolsUiState(
    val isRefreshingTokens: Boolean = false,
    val firebaseProjectId: String = GoogleBackendToolsEngine.DEFAULT_PROJECT_ID,
    val firestoreDatabaseId: String = "",
    val jwtClaims: JwtClaimsSnapshot? = null,
    val rawIdTokenForCopy: String? = null,
    val appCheckTokenPreview: String? = null,
    val rawAppCheckTokenForCopy: String? = null,
    val tokenError: String? = null,
    val gatewayUrlInput: String = "https://anika-google-bridge-uc.a.run.app/health",
    val gatewayMethod: String = "GET",
    val gatewayBodyInput: String = "{\"prompt\":\"Verify Anika Nexus Base 8453 gateway\",\"projectId\":\"gen-lang-client-0554885419\"}",
    val isProbingGateway: Boolean = false,
    val gatewayProbeResult: CloudBridgeProbeResult? = null,
    val gatewayError: String? = null,
    val isLoadingCloudSnapshot: Boolean = false,
    val cloudSnapshot: FirestoreCloudSnapshot? = null,
    val cloudSnapshotError: String? = null,
    val isRunningBackendAiAudit: Boolean = false,
    val backendAiAuditResult: GoogleBackendAuditResult? = null,
    val backendAiAuditError: String? = null
)

data class HdVideoToolsUiState(
    val selectedTrack: SunoTrack = SunoCatalog.tracks.first(),
    val isRenderingMp4: Boolean = false,
    val renderedMp4: RenderedHdMp4Artifact? = null,
    val renderError: String? = null,
    val isInspectingVideo: Boolean = false,
    val inspectedVideo: InspectedVideoMetadata? = null,
    val inspectError: String? = null,
    val isScanningCodecs: Boolean = false,
    val deviceCodecs: List<DeviceVideoCodecCapability> = emptyList(),
    val isGeneratingStoryboard: Boolean = false,
    val storyboardPlan: HdStoryboardPlan? = null,
    val storyboardError: String? = null
)

data class InternalStorageUiState(
    val isScanning: Boolean = false,
    val telemetry: InternalStorageTelemetry? = null,
    val files: List<InternalFileEntry> = emptyList(),
    val vaultDocuments: List<VaultDocumentMeta> = emptyList(),
    val selectedPreviewName: String? = null,
    val selectedPreviewText: String? = null,
    val lastBackupSnapshot: RoomBackupSnapshot? = null,
    val lastBackupFileName: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class ChainStateSyncUiState(
    val isReconciling: Boolean = false,
    val syncReport: ChainStateSyncReport? = null,
    val selectedFilter: String = "ALL", // "ALL", "SYNCHRONIZED", "OUT_OF_SYNC", "PENDING_ANCHOR"
    val errorMessage: String? = null
)

data class LiveChainUiState(
    val activeWalletAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val customContractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
    val walletSnapshot: WalletChainSnapshot? = null,
    val isRefreshingWallet: Boolean = false,
    val walletError: String? = null,
    val garciaContract: ContractInspectionResult? = null,
    val entryPointContract: ContractInspectionResult? = null,
    val customContractResult: ContractInspectionResult? = null,
    val factoryPreflight: FactoryDeployPreflight? = null,
    val isEvaluatingContracts: Boolean = false,
    val eip191Challenge: String? = null,
    val isPingingRpc: Boolean = false,
    val verifierInput: String = AnikaConstants.PROTOCOL_REF_TX_HASH,
    val verifierError: String? = null,
    val verifierMessage: String? = null,
    val isVerifyingTx: Boolean = false,
    val localIpv4: String = "10.0.0.245",
    val localPayUrl: String = LocalNetworkQrUtils.buildLocalPayUrl("10.0.0.245"),
    val qrBitmap: Bitmap? = null,
    val guardrailResult: GuardrailCheckResult? = null,
    val spentTodayUsd: Double = 0.0,
    val statusBanner: String? = null,
    val nativeWalletSession: WalletSessionState = WalletSessionState(),
    val telemetry: BaseTelemetryResult? = null,
    val isFetchingTelemetry: Boolean = false,
    val geminiPrompt: String = "Give me three hook ideas for a song about a giant pearl.",
    val isAskingGemini: Boolean = false,
    val geminiAnswer: String? = null,
    val geminiError: String? = null,
    val phone: PhoneSystemUiState = PhoneSystemUiState(),
    val assetPreflightError: String? = null,
    val assetAdvisoryWarning: String? = null,
    val assetContractStatus: String? = null,
    val pendingContractGasSummary: String? = null,
    val pendingEip681ContractUri: String? = null,
    val isPublishingAssetContract: Boolean = false,
    val coinbaseSessionAddress: String? = null,
    val walletDiagnostic: WalletSdkDiagnosticState = WalletSdkDiagnosticState(),
    val selectedSplitTier: SplitTier = SplitAgreementEngine.TIER_GOOGLE_NEXUS,
    val isAppraisingWithGemini: Boolean = false,
    val geminiAppraisalRationale: String? = null,
    val firebaseUser: FirebaseUser? = null,
    val isSyncingToFirestore: Boolean = false,
    val firestoreSyncMessage: String? = null,
    val baseExecuteInput: String = BaseExecuteToLedgerHandler.sampleToolOutputJson(),
    val ledgerEntries: List<BaseExecuteLedgerEntry> = emptyList(),
    val ledgerModulePreview: String = BaseExecuteToLedgerHandler.renderChainLedgerJs(emptyList()),
    val lastLedgerHandlerResponseJson: String? = null,
    val lastLedgerHandlerError: String? = null,
    val web3Tools: Web3ToolsUiState = Web3ToolsUiState(),
    val opsTools: OperationalToolsUiState = OperationalToolsUiState(),
    val googleBackendTools: GoogleBackendToolsUiState = GoogleBackendToolsUiState(),
    val hdVideoTools: HdVideoToolsUiState = HdVideoToolsUiState(),
    val internalStorage: InternalStorageUiState = InternalStorageUiState(),
    val chainStateSync: ChainStateSyncUiState = ChainStateSyncUiState()
)

data class AnikaUiState(
    val assets: List<AssetEntity> = emptyList(),
    val projection: ProjectionSummary = RoyaltyProjectionEngine.compute(emptyList()),
    val transactions: List<TrackedTransactionEntity> = emptyList(),
    val verificationLogs: List<VerificationLogEntity> = emptyList(),
    val rpcHealthMetrics: List<RpcHealthMetricEntity> = emptyList(),
    val phoneLogs: List<PhoneDispatchLogEntity> = emptyList(),
    val rpcObservations: List<RpcNetworkObservation> = emptyList(),
    val totalRpcRequests: Int = 0,
    val gatewayTimeouts: Int = 0,
    val chain: LiveChainUiState = LiveChainUiState()
)

class AnikaViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AnikaDatabase.getInstance(application)
    private val auditFileLogger = AppPrivateAuditFileLogger(application)
    private val repository = AnikaRepository(
        database = database,
        onAuditFileAppend = { category, action, detail, severity ->
            auditFileLogger.append(category, action, detail, severity)
        }
    )
    private val walletConnection = WalletConnection("https://mainnet.base.org")
    private val walletManager = WalletManager("https://mainnet.base.org")
    private val firestoreRepository = FirestoreRepository(application)
    private val cloudBridgeProbeClient = GoogleCloudBridgeProbeClient()
    private val appCredentialVault = AppBuilderCredentialVault(application)
    private val lovableAdapter = LovablePlatformAdapter()
    private val liveSongPlayer = LiveSongPlaybackEngine(application)
    val livePlaybackState: StateFlow<LivePlaybackState> = liveSongPlayer.playbackState
    val liveTrackPlayCounts: StateFlow<Map<String, Int>> = liveSongPlayer.livePlayCounts
    val attachedTrackAudioUris: StateFlow<Map<String, String>> = liveSongPlayer.attachedAudioUris
    private val liveChainState = MutableStateFlow(
        LiveChainUiState(
            firebaseUser = Firebase.auth.currentUser,
            googleBackendTools = GoogleBackendToolsUiState(
                firestoreDatabaseId = runCatching { application.getString(R.string.firestore_database_id) }
                    .getOrDefault("default")
            )
        )
    )

    private val localDataFlow = combine(
        repository.assets,
        repository.transactions,
        repository.verificationLogs,
        repository.rpcHealthMetrics,
        repository.phoneDispatchLogs
    ) { assets, txs, logs, metrics, phoneLogs ->
        LocalDataTuple(assets, txs, logs, metrics, phoneLogs)
    }

    private val rpcObserverFlow = combine(
        BaseRpcMetricsStore.observations,
        BaseRpcMetricsStore.totalRequests,
        BaseRpcMetricsStore.gatewayTimeouts
    ) { obs, total, timeouts ->
        Triple(obs, total, timeouts)
    }

    val uiState: StateFlow<AnikaUiState> = combine(
        localDataFlow,
        rpcObserverFlow,
        liveChainState
    ) { local, rpcObs, chain ->
        AnikaUiState(
            assets = local.assets,
            projection = RoyaltyProjectionEngine.compute(local.assets, chain.selectedSplitTier),
            transactions = local.transactions,
            verificationLogs = local.logs,
            rpcHealthMetrics = local.metrics,
            phoneLogs = local.phoneLogs,
            rpcObservations = rpcObs.first,
            totalRpcRequests = rpcObs.second,
            gatewayTimeouts = rpcObs.third,
            chain = chain
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnikaUiState()
    )

    private val _garciaSoundsState = MutableStateFlow(GarciaSoundsUiState())
    val garciaSoundsState: StateFlow<GarciaSoundsUiState> = _garciaSoundsState.asStateFlow()

    private val _aiStudioState = MutableStateFlow(AiStudioUiState())
    val aiStudioState: StateFlow<AiStudioUiState> = _aiStudioState.asStateFlow()

    private val _baseDevState = MutableStateFlow(BaseDevWorkspaceUiState())
    val baseDevState: StateFlow<BaseDevWorkspaceUiState> = _baseDevState.asStateFlow()

    private val _workbenchState = MutableStateFlow(StudioWorkbenchUiState())
    val workbenchState: StateFlow<StudioWorkbenchUiState> = _workbenchState.asStateFlow()

    private val _financeControlState = MutableStateFlow(FinanceControlParams())

    val financeState: StateFlow<FinanceDepartmentUiState> = combine(
        repository.financeLedgerEntries,
        repository.financeInvoices,
        repository.financeBudgets,
        repository.assets,
        _financeControlState
    ) { entries, invoices, budgets, assets, ctrl ->
        val pnl = FinanceDepartmentEngine.computeIncomeStatement(entries)
        val bs = FinanceDepartmentEngine.computeBalanceSheet(
            entries = entries,
            invoices = invoices,
            vaultAssets = assets,
            openingCashUsd = ctrl.openingCashUsd
        )
        val variances = FinanceDepartmentEngine.computeBudgetVariances(budgets, entries)
        val runway = FinanceDepartmentEngine.computeCashFlowRunway(
            startingTreasuryUsd = bs.cashAndTreasuryUsd,
            avgMonthlyRevenueUsd = ctrl.avgMonthlyRevenueUsd,
            avgMonthlyBurnUsd = ctrl.avgMonthlyBurnUsd
        )
        val taxEst = FinanceDepartmentEngine.estimateQuarterlyTaxProvision(
            grossRevenueUsd = pnl.grossRevenueUsd,
            deductibleExpensesUsd = pnl.operatingExpensesUsd,
            federalRatePct = ctrl.federalRatePct,
            waStateBoRatePct = ctrl.waStateBoRatePct,
            selfEmploymentPct = ctrl.selfEmploymentPct,
            alreadyReservedUsd = pnl.taxAndReservesUsd
        )
        FinanceDepartmentUiState(
            entries = entries,
            invoices = invoices,
            budgets = budgets,
            incomeStatement = pnl,
            balanceSheet = bs,
            budgetVariances = variances,
            openingCashUsd = ctrl.openingCashUsd,
            avgMonthlyRevenueUsd = ctrl.avgMonthlyRevenueUsd,
            avgMonthlyBurnUsd = ctrl.avgMonthlyBurnUsd,
            runwayForecast = runway,
            taxEstimate = taxEst,
            royaltyWaterfall = ctrl.royaltyWaterfall,
            isGeneratingCfoAdvice = ctrl.isGeneratingCfoAdvice,
            cfoStreamingText = ctrl.cfoStreamingText,
            cfoStructuredAdvice = ctrl.cfoStructuredAdvice,
            cfoModelUsed = ctrl.cfoModelUsed,
            cfoError = ctrl.cfoError,
            statusMessage = ctrl.statusMessage,
            errorMessage = ctrl.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FinanceDepartmentUiState()
    )

    val aiChatMessages: StateFlow<List<AiChatMessageEntity>> = repository.aiChatMessages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val workspaceProjects: StateFlow<List<WorkspaceProjectEntity>> = repository.workspaceProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val solidityContracts: StateFlow<List<SolidityContractEntity>> = repository.solidityContracts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private var garciaConversionJob: Job? = null
    private var walletRefreshJob: Job? = null
    private var diagnosticProbeJob: Job? = null
    private val diagnosticProbeSeq = java.util.concurrent.atomic.AtomicLong(0L)

    init {
        val initialSession = WalletConnectionStateStore.restorePersistedSession(application)
        applySharedWalletSession(initialSession)
        observeSharedWalletSession()
        BaseRpcPingWorker.schedulePeriodicPing(application)
        refreshLocalNetworkQr()
        refreshWalletAndContracts()
        pingAllRpcNodes()
        refreshBaseTelemetry()
        refreshLovableConnectorPreviewFromVault()
        syncAllAssetsAndSongsToVaultAndLedger()
    }

    private fun observeSharedWalletSession() {
        viewModelScope.launch {
            WalletConnectionStateStore.session.collect { shared ->
                applySharedWalletSession(shared)
            }
        }
    }

    private fun applySharedWalletSession(shared: SharedWalletSession) {
        val targetAddr = shared.activeAddress
        val nativeAddr = walletManager.getActiveAddress()?.let {
            BaseMainnetWalletActivator.normalizeAndChecksumAddress(it).getOrDefault(it)
        }
        val effectiveSdkAddr = shared.coinbaseSessionAddress
            ?: shared.connectedProviderAddress
            ?: nativeAddr
        val effectiveSourceLabel = when {
            shared.coinbaseSessionAddress != null -> WalletProviderSource.COINBASE_CALLBACK.label
            shared.connectedProviderAddress != null -> shared.providerSource.label
            nativeAddr != null -> WalletProviderSource.NATIVE_WEB3J_SIGNER.label
            else -> "No active SDK session"
        }
        liveChainState.update { state ->
            val nextSnapshot = when {
                shared.rpcSnapshot != null &&
                    shared.rpcSnapshot.address.equals(targetAddr, ignoreCase = true) -> shared.rpcSnapshot
                state.walletSnapshot != null &&
                    state.walletSnapshot.address.equals(targetAddr, ignoreCase = true) -> state.walletSnapshot
                else -> null
            }
            val nextMatch = SdkAccountMatcher.evaluateAccountMatch(targetAddr, effectiveSdkAddr)
            val nextCoinbaseStatus = when {
                shared.coinbaseSessionAddress != null -> CoinbaseConnectionStatus.CONNECTED_READY
                state.walletDiagnostic.coinbaseStatus == CoinbaseConnectionStatus.CONNECTED_READY &&
                    shared.connectedProviderAddress == null -> {
                    if (state.walletDiagnostic.coinbaseInstalled) {
                        CoinbaseConnectionStatus.INSTALLED_AWAITING_SESSION
                    } else {
                        CoinbaseConnectionStatus.NOT_INSTALLED_WEB_BRIDGE
                    }
                }
                else -> state.walletDiagnostic.coinbaseStatus
            }
            state.copy(
                activeWalletAddress = targetAddr,
                coinbaseSessionAddress = shared.coinbaseSessionAddress,
                walletSnapshot = nextSnapshot,
                walletDiagnostic = state.walletDiagnostic.copy(
                    uiActiveAccount = targetAddr,
                    sdkReportedAddress = effectiveSdkAddr,
                    sdkSourceLabel = effectiveSourceLabel,
                    matchStatus = nextMatch,
                    coinbaseStatus = nextCoinbaseStatus,
                    activeChainId = shared.chainId
                )
            )
        }
    }

    fun refreshBaseTelemetry() {
        viewModelScope.launch {
            liveChainState.update { it.copy(isFetchingTelemetry = true) }
            val res = walletConnection.getBaseTelemetry()
            res.fold(
                onSuccess = { telemetryResult ->
                    liveChainState.update { it.copy(telemetry = telemetryResult, isFetchingTelemetry = false) }
                },
                onFailure = {
                    liveChainState.update { it.copy(isFetchingTelemetry = false) }
                }
            )
        }
    }

    fun refreshLocalNetworkQr() {
        viewModelScope.launch(Dispatchers.Default) {
            val ip = LocalNetworkQrUtils.discoverLocalIpv4Address()
            val payUrl = LocalNetworkQrUtils.buildLocalPayUrl(ip)
            val bitmap = LocalNetworkQrUtils.generateQrBitmap(payUrl, 480)
            liveChainState.update {
                it.copy(localIpv4 = ip, localPayUrl = payUrl, qrBitmap = bitmap)
            }
        }
    }

    fun updateActiveWalletAddress(address: String) {
        val shared = WalletConnectionStateStore.onUiAddressEdited(address)
        val normalized = shared.activeAddress
        android.util.Log.i("CoinbaseWallet", "[AnikaViewModel] updateActiveWalletAddress: '$normalized'")
        liveChainState.update { state ->
            val sdkAddr = shared.connectedProviderAddress ?: state.walletDiagnostic.sdkReportedAddress
            val match = SdkAccountMatcher.evaluateAccountMatch(
                uiAddress = normalized,
                sdkAddress = sdkAddr
            )
            val newEvent = CoinbaseEip6963Probe.nextEvent(
                eventType = if (match == AccountMatchStatus.MISMATCH) {
                    Eip6963EventType.ADDRESS_MISMATCH
                } else {
                    Eip6963EventType.ACCOUNTS_CHANGED
                },
                providerRdns = "ui:activeAccount",
                detail = "UI active account set to ${normalized.ifBlank { "<empty>" }} (${match.label})",
                accountAddress = normalized
            )
            val keepSnap = state.walletSnapshot?.takeIf {
                it.address.equals(normalized, ignoreCase = true)
            }
            state.copy(
                activeWalletAddress = normalized,
                walletSnapshot = keepSnap,
                walletError = if (keepSnap == null) null else state.walletError,
                walletDiagnostic = state.walletDiagnostic.copy(
                    uiActiveAccount = normalized,
                    sdkReportedAddress = sdkAddr,
                    matchStatus = match,
                    eventLogs = (listOf(newEvent) + state.walletDiagnostic.eventLogs).take(50)
                )
            )
        }
        if (SdkAccountMatcher.isValidEvmAddress(normalized)) {
            refreshWalletAndContracts()
        }
    }

    fun updateCustomContractAddress(address: String) {
        liveChainState.update { it.copy(customContractAddress = address.trim()) }
    }

    fun refreshWalletAndContracts() {
        val requestedAddress = liveChainState.value.activeWalletAddress.trim()
        val expectedRev = WalletConnectionStateStore.currentRevision()
        val customAddr = liveChainState.value.customContractAddress
        walletRefreshJob?.cancel()
        walletRefreshJob = viewModelScope.launch {
            liveChainState.update {
                val keepSnap = it.walletSnapshot?.takeIf { snap ->
                    snap.address.equals(requestedAddress, ignoreCase = true)
                }
                it.copy(
                    isRefreshingWallet = true,
                    isEvaluatingContracts = true,
                    walletSnapshot = keepSnap,
                    walletError = null
                )
            }
            // Route through BaseMainnetRpcClient (4-endpoint failover + pinned reads + metrics)
            val walletResult = repository.fetchWalletSnapshot(requestedAddress)
            val fetchedSnapshot = walletResult.getOrNull()
            val walletError = walletResult.exceptionOrNull()?.localizedMessage
            if (fetchedSnapshot != null) {
                WalletConnectionStateStore.onRpcSnapshotFetched(expectedRev, fetchedSnapshot)
            }

            val garciaRes = repository.inspectContract(
                "Garcia Technology · Anika Inc",
                AnikaConstants.GARCIA_CONTRACT_ADDRESS
            )
            val entryRes = repository.inspectContract(
                "EntryPoint v0.6.0",
                AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS
            )
            val customRes = if (customAddr.equals(AnikaConstants.GARCIA_CONTRACT_ADDRESS, ignoreCase = true)) {
                garciaRes
            } else {
                repository.inspectContract("Custom Contract", customAddr)
            }
            val factoryPreflight = repository.estimateFactoryDeployment(requestedAddress)
            var addressStillCurrent = false
            liveChainState.update { current ->
                val stillMatches = current.activeWalletAddress.trim()
                    .equals(requestedAddress, ignoreCase = true)
                addressStillCurrent = stillMatches
                val nextWalletSnapshot = if (stillMatches) {
                    fetchedSnapshot ?: current.walletSnapshot?.takeIf { snap ->
                        snap.address.equals(requestedAddress, ignoreCase = true)
                    }
                } else {
                    current.walletSnapshot?.takeIf { snap ->
                        snap.address.equals(current.activeWalletAddress.trim(), ignoreCase = true)
                    }
                }
                current.copy(
                    isRefreshingWallet = if (stillMatches) false else current.isRefreshingWallet,
                    isEvaluatingContracts = false,
                    walletSnapshot = nextWalletSnapshot,
                    walletError = if (stillMatches) walletError else current.walletError,
                    garciaContract = garciaRes.getOrNull() ?: current.garciaContract,
                    entryPointContract = entryRes.getOrNull() ?: current.entryPointContract,
                    customContractResult = customRes.getOrNull(),
                    factoryPreflight = if (stillMatches) factoryPreflight else current.factoryPreflight
                )
            }
            if (addressStillCurrent) {
                runWalletAndEip6963Diagnostic()
            }
        }
    }

    fun generateEip191Challenge() {
        val addr = liveChainState.value.activeWalletAddress
        val challenge = CoinbaseWalletLinks.buildEip191ChallengeMessage(addr, System.currentTimeMillis())
        liveChainState.update {
            it.copy(
                eip191Challenge = challenge,
                statusBanner = "Generated EIP-191 personal_sign challenge for $addr"
            )
        }
    }

    fun pingAllRpcNodes() {
        viewModelScope.launch {
            liveChainState.update { it.copy(isPingingRpc = true) }
            repository.pingAllRpcNodes()
            liveChainState.update { it.copy(isPingingRpc = false) }
        }
    }

    fun registerAsset(
        title: String,
        category: String,
        valuationUsd: Double,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double,
        publishToContract: Boolean = false
    ) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    assetPreflightError = null,
                    assetAdvisoryWarning = null,
                    assetContractStatus = null,
                    pendingContractGasSummary = null,
                    pendingEip681ContractUri = null
                )
            }
            val advisory = AssetPreFlightValidator.validateParameters(
                tokenSymbol = tokenSymbol,
                tokenSupply = tokenSupply,
                tokenUnitPriceUsd = tokenUnitPriceUsd,
                title = title,
                requireTitle = true
            )
            val insertedRes = repository.registerAsset(
                title = title,
                category = category,
                valuationUsd = valuationUsd,
                tokenSymbol = tokenSymbol,
                tokenSupply = tokenSupply,
                tokenUnitPriceUsd = tokenUnitPriceUsd
            )
            insertedRes.fold(
                onSuccess = { rowId ->
                    val symbolLabel = tokenSymbol.trim().uppercase().ifBlank { "NO SYMBOL" }
                    val warningMsg = if (!advisory.isValid) advisory.summaryMessage else null
                    liveChainState.update {
                        it.copy(
                            assetAdvisoryWarning = warningMsg,
                            statusBanner = if (warningMsg != null) {
                                "Registered $title [$symbolLabel] with advisory metadata warnings."
                            } else {
                                "Registered $title [$symbolLabel] in Room ledger."
                            }
                        )
                    }
                    if (publishToContract) {
                        val cleanTitle = title.trim()
                        val cleanSymbol = tokenSymbol.trim().uppercase()
                        val entity = AssetEntity(
                            id = rowId,
                            title = cleanTitle,
                            category = category.trim().ifBlank { "Intellectual Property" },
                            valuationUsd = valuationUsd,
                            tokenSymbol = cleanSymbol,
                            tokenSupply = tokenSupply,
                            tokenUnitPriceUsd = tokenUnitPriceUsd,
                            tokenValueUsd = tokenSupply * tokenUnitPriceUsd,
                            sha256Digest = AssetDigestUtils.computeAssetDigest(
                                cleanTitle,
                                cleanSymbol,
                                tokenSupply,
                                tokenUnitPriceUsd,
                                valuationUsd
                            )
                        )
                        publishAssetToSmartContract(entity, userApproved = true)
                    }
                },
                onFailure = { err ->
                    val errMsg = err.message ?: "Unable to save asset record."
                    liveChainState.update {
                        it.copy(assetPreflightError = errMsg, statusBanner = errMsg)
                    }
                }
            )
        }
    }

    fun publishAssetToSmartContract(
        asset: AssetEntity,
        userApproved: Boolean = true
    ) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    isPublishingAssetContract = true,
                    assetPreflightError = null,
                    assetAdvisoryWarning = null,
                    assetContractStatus = null,
                    pendingContractGasSummary = null,
                    pendingEip681ContractUri = null
                )
            }
            if (!userApproved) {
                val errMsg = "Transaction rejected: explicit user authorization is required before submitting to Base Mainnet."
                liveChainState.update {
                    it.copy(
                        isPublishingAssetContract = false,
                        assetPreflightError = errMsg,
                        statusBanner = errMsg
                    )
                }
                return@launch
            }

            // Advisory metadata check — generates warnings only; never blocks user transactions.
            val advisory = com.example.domain.AssetValidationScanner.assessAdvisory(asset)
            val warningText = advisory.advisorySummary

            // Enforce actual EVM ABI / contract address invariants only.
            val payloadRes = AssetPreFlightValidator.prepareRegisterAssetPayload(asset)
            if (payloadRes.isFailure) {
                val errMsg = payloadRes.exceptionOrNull()?.message
                    ?: "Smart-contract ABI invariant check failed."
                liveChainState.update {
                    it.copy(
                        isPublishingAssetContract = false,
                        assetAdvisoryWarning = warningText,
                        assetPreflightError = errMsg,
                        statusBanner = errMsg
                    )
                }
                return@launch
            }
            val payload = payloadRes.getOrThrow()
            val activeFrom = walletManager.getActiveAddress()
                ?: liveChainState.value.activeWalletAddress
            val estimatedGasUnits = runCatching {
                repository.estimateRegisterAssetGas(
                    calldata = payload.calldata,
                    targetContractAddress = payload.targetContractAddress,
                    fromAddress = activeFrom
                ).getOrNull()
            }.getOrNull()
            val gasSummary = if (estimatedGasUnits != null) {
                "Chain: Base Mainnet (8453) · Contract: ${payload.targetContractAddress.take(10)}...${payload.targetContractAddress.takeLast(6)} · RPC Est. Gas: %,d units · Value: 0 ETH".format(
                    java.util.Locale.US,
                    estimatedGasUnits
                )
            } else {
                "Chain: Base Mainnet (8453) · Contract: ${payload.targetContractAddress.take(10)}...${payload.targetContractAddress.takeLast(6)} · Gas Limit Cap: %,d units (live estimate pending wallet) · Value: 0 ETH".format(
                    java.util.Locale.US,
                    payload.recommendedGasLimit
                )
            }
            val assetLabel = asset.tokenSymbol.ifBlank { asset.title.ifBlank { "Asset #${asset.id}" } }

            if (walletManager.getActiveAddress() != null) {
                val txRes = walletManager.publishAssetToContract(
                    asset = asset,
                    targetContractAddress = payload.targetContractAddress,
                    userAuthorized = true
                )
                txRes.fold(
                    onSuccess = { txHash ->
                        repository.captureTransactionAndPoll(
                            sendTimeTxHash = txHash,
                            coinbaseTxId = null,
                            targetAddress = payload.targetContractAddress,
                            assetId = asset.id.takeIf { it > 0L },
                            note = "Contract publish $assetLabel (${asset.tokenSupply} @ $${asset.tokenUnitPriceUsd})",
                            pollingScope = viewModelScope
                        )
                        liveChainState.update {
                            it.copy(
                                isPublishingAssetContract = false,
                                assetAdvisoryWarning = warningText,
                                pendingContractGasSummary = gasSummary,
                                assetContractStatus = "Broadcasted $assetLabel to Base Contract ${payload.targetContractAddress.take(12)}... Tx: $txHash",
                                pendingEip681ContractUri = payload.eip681Uri,
                                statusBanner = "Published $assetLabel to Base Mainnet: ${txHash.take(14)}..."
                            )
                        }
                    },
                    onFailure = { err ->
                        liveChainState.update {
                            it.copy(
                                isPublishingAssetContract = false,
                                assetAdvisoryWarning = warningText,
                                pendingContractGasSummary = gasSummary,
                                assetPreflightError = "Smart contract broadcast error: ${err.message}",
                                pendingEip681ContractUri = payload.eip681Uri,
                                statusBanner = "Contract call failed: ${err.message}"
                            )
                        }
                    }
                )
            } else {
                liveChainState.update {
                    it.copy(
                        isPublishingAssetContract = false,
                        assetAdvisoryWarning = warningText,
                        pendingContractGasSummary = gasSummary,
                        pendingEip681ContractUri = payload.eip681Uri,
                        assetContractStatus = "Transaction payload ready for $assetLabel (Supply: ${asset.tokenSupply}, Unit Price: $${asset.tokenUnitPriceUsd}). Wallet signature required — sign via Coinbase Wallet EIP-681 or load a local signer on Base L2 tab.",
                        statusBanner = "Prepared $assetLabel for Base Mainnet wallet authorization."
                    )
                }
            }
        }
    }

    fun dismissAssetPreflightMessages() {
        liveChainState.update {
            it.copy(
                assetPreflightError = null,
                assetAdvisoryWarning = null,
                assetContractStatus = null,
                pendingContractGasSummary = null,
                pendingEip681ContractUri = null
            )
        }
    }

    fun selectSplitTier(tier: SplitTier) {
        liveChainState.update {
            it.copy(
                selectedSplitTier = tier,
                statusBanner = "Applied split agreement: ${tier.shortLabel}"
            )
        }
    }

    fun capitalizeAppraisedAsset(report: IpAppraisalReport) {
        registerAsset(
            title = report.title,
            category = report.category.label,
            valuationUsd = report.appraisedValuationUsd,
            tokenSymbol = report.tokenSymbol,
            tokenSupply = report.recommendedTokenSupply,
            tokenUnitPriceUsd = report.tokenUnitPriceUsd,
            publishToContract = true
        )
    }

    fun askGeminiAppraisalRationale(report: IpAppraisalReport) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(isAppraisingWithGemini = true, geminiAppraisalRationale = null)
            }
            val prompt = """
                You are a senior intellectual property valuation auditor for Anika Incorporated, Garcia Holdings LLC, and Google Anika Nexus.
                Provide an executive valuation appraisal rationale memo for the following IP asset:
                - Title: ${report.title}
                - Category: ${report.category.label}
                - Annual Gross Royalty Cash Flow: $${String.format(java.util.Locale.US, "%,.2f", report.annualGrossRoyaltyUsd)}
                - Market Valuation Multiple: ${report.valuationMultiple}x
                - Sync & Commercial Licensing Upside: ${if (report.syncLicensingUpside) "+25% Applied" else "Standard"}
                - Quality Grade: ${report.qualityGrade.code} (${report.qualityGrade.label})
                - Final Appraised Valuation: $${String.format(java.util.Locale.US, "%,.2f", report.appraisedValuationUsd)}
                - Token Supply: ${String.format(java.util.Locale.US, "%,.0f", report.recommendedTokenSupply)} ${report.tokenSymbol} @ $${report.tokenUnitPriceUsd}/unit
                - Split Waterfall: ${report.splitBreakdown.tier.name}
                
                Write a concise 3-4 sentence appraisal memo verifying comparable multiples, streaming/publishing catalog durability, and smart contract tokenization alignment on Base Mainnet (8453).
            """.trimIndent()

            try {
                val (text, _) = GeminiFailoverHelper.streamText(
                    primary = geminiModel,
                    fallback = geminiFallbackModel,
                    prompt = prompt
                ) { _, _ -> }
                liveChainState.update {
                    it.copy(
                        isAppraisingWithGemini = false,
                        geminiAppraisalRationale = text.ifBlank { "Gemini completed appraisal audit." }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        isAppraisingWithGemini = false,
                        geminiAppraisalRationale = "Gemini appraisal error: ${e.localizedMessage ?: "App Check / AI Logic request failed"}"
                    )
                }
            }
        }
    }

    fun loadFounderPresets() {
        viewModelScope.launch {
            val inserted = repository.loadFounderPresetsIfEmpty()
            val msg = if (inserted > 0) {
                "Loaded $inserted Founder Sovereign Assets (Connected to Base Wallet)."
            } else {
                "Registry already contains capitalized assets."
            }
            liveChainState.update { it.copy(statusBanner = msg) }
        }
    }

    fun deleteAsset(assetId: Long) {
        viewModelScope.launch {
            repository.deleteAsset(assetId)
        }
    }

    fun updateAssetTokenValuation(
        assetId: Long,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double
    ) {
        viewModelScope.launch {
            repository.updateAssetTokenValuation(
                assetId = assetId,
                tokenSymbol = tokenSymbol,
                tokenSupply = tokenSupply,
                tokenUnitPriceUsd = tokenUnitPriceUsd
            ).fold(
                onSuccess = { updated ->
                    val advisory = com.example.domain.AssetValidationScanner.assessAdvisory(updated)
                    val symLabel = updated.tokenSymbol.ifBlank { "UNSET" }
                    liveChainState.update {
                        it.copy(
                            assetPreflightError = null,
                            assetAdvisoryWarning = advisory.advisorySummary,
                            assetContractStatus = if (advisory.isMetadataComplete) {
                                "Metadata verified for '${updated.title}' ($symLabel · 100% quality score)."
                            } else {
                                "Metadata updated for '${updated.title}' ($symLabel · ${advisory.dataQualityScorePercent}% quality score)."
                            },
                            statusBanner = "Updated token metadata for ${updated.title}."
                        )
                    }
                },
                onFailure = { err ->
                    val msg = err.message ?: "Failed to update token valuation fields."
                    liveChainState.update {
                        it.copy(assetPreflightError = msg, statusBanner = msg)
                    }
                }
            )
        }
    }

    fun captureSendTimeTransaction(
        sendTimeTxHash: String?,
        coinbaseTxId: String?,
        assetId: Long?,
        note: String
    ) {
        val target = liveChainState.value.activeWalletAddress
        viewModelScope.launch {
            // Advisory metadata check only — never prevents recording or polling a Base transaction receipt.
            val advisoryWarning = if (assetId != null) {
                repository.inspectAssetMetadataAdvisory(assetId).getOrNull()?.advisorySummary
            } else {
                null
            }
            val saved = repository.captureTransactionAndPoll(
                sendTimeTxHash = sendTimeTxHash,
                coinbaseTxId = coinbaseTxId,
                targetAddress = target,
                assetId = assetId,
                note = note,
                pollingScope = viewModelScope
            )
            val msg = if (saved.status == "HASH_MISSING") {
                "Recorded entry flagged: ${AnikaConstants.HASH_MISSING_SENTINEL}"
            } else {
                "Captured ${saved.txHash.take(12)}... (${saved.status}); polling Base receipt."
            }
            liveChainState.update {
                it.copy(
                    assetPreflightError = null,
                    assetAdvisoryWarning = advisoryWarning,
                    statusBanner = msg
                )
            }
        }
    }

    fun updateVerifierInput(input: String) {
        liveChainState.update { it.copy(verifierInput = input, verifierError = null) }
    }

    fun verifyBaseTransaction(rawInput: String = liveChainState.value.verifierInput) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(isVerifyingTx = true, verifierError = null, verifierMessage = null)
            }
            val result = repository.verifyBaseTransaction(rawInput)
            if (result.isFailure) {
                liveChainState.update {
                    it.copy(
                        isVerifyingTx = false,
                        verifierError = result.exceptionOrNull()?.message
                            ?: "Invalid Base transaction hash"
                    )
                }
            } else {
                val entry = result.getOrThrow()
                val msg = if (entry.isSuccess) {
                    "Confirmed on Base Mainnet via ${entry.rpcEndpoint}."
                } else {
                    entry.missReason ?: "Logged RPC response from ${entry.rpcEndpoint}."
                }
                liveChainState.update {
                    it.copy(isVerifyingTx = false, verifierMessage = msg)
                }
            }
        }
    }

    fun clearVerificationLogs() {
        viewModelScope.launch {
            repository.clearVerificationLogs()
        }
    }

    fun evaluateAgentGuardrailOrder(
        orderUsd: Double,
        slippageBps: Int,
        routerAddress: String,
        humanApproved: Boolean
    ) {
        val result = AgentWalletGuardrails.evaluateOrder(
            orderUsd = orderUsd,
            spentTodayUsd = liveChainState.value.spentTodayUsd,
            slippageBps = slippageBps,
            routerAddress = routerAddress,
            humanApproved = humanApproved
        )
        liveChainState.update { it.copy(guardrailResult = result) }
    }

    fun buildPartnerDossierJson(): String {
        val state = uiState.value
        return PartnerDossierBuilder.buildJson(
            assets = state.assets,
            projection = state.projection,
            rpcHealth = state.rpcHealthMetrics
        )
    }

    fun buildPartnerDossierMarkdown(): String {
        val state = uiState.value
        return PartnerDossierBuilder.buildMarkdown(
            assets = state.assets,
            projection = state.projection
        )
    }

    fun dismissBanner() {
        liveChainState.update { it.copy(statusBanner = null) }
    }

    fun generateNativeWallet() {
        viewModelScope.launch {
            val (rawAddress, _) = walletManager.generateNewWallet()
            val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress)
                .getOrDefault(rawAddress)
            WalletConnectionStateStore.onLocalSignerActivated(
                rawAddress = checksum,
                source = WalletProviderSource.NATIVE_WEB3J_SIGNER,
                context = getApplication()
            )
            liveChainState.update {
                it.copy(
                    activeWalletAddress = checksum,
                    nativeWalletSession = WalletSessionState(
                        address = checksum,
                        hasPrivateKey = true,
                        statusMessage = "Generated new native Web3j keypair for $checksum (private key held in memory only)."
                    )
                )
            }
            refreshNativeWalletBalance()
            refreshWalletAndContracts()
        }
    }

    fun importNativeWallet(privateKeyHex: String) {
        viewModelScope.launch {
            val res = walletManager.loadCredentialsFromPrivateKey(privateKeyHex)
            res.fold(
                onSuccess = { rawAddress ->
                    val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress)
                        .getOrDefault(rawAddress)
                    WalletConnectionStateStore.onLocalSignerActivated(
                        rawAddress = checksum,
                        source = WalletProviderSource.NATIVE_WEB3J_SIGNER,
                        context = getApplication()
                    )
                    liveChainState.update {
                        it.copy(
                            activeWalletAddress = checksum,
                            nativeWalletSession = WalletSessionState(
                                address = checksum,
                                hasPrivateKey = true,
                                statusMessage = "Successfully imported signer for $checksum (private key held in memory only)."
                            )
                        )
                    }
                    refreshNativeWalletBalance()
                    refreshWalletAndContracts()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                statusMessage = "Import failed: ${err.message}"
                            )
                        )
                    }
                }
            )
        }
    }

    fun runWalletAndEip6963Diagnostic() {
        diagnosticProbeJob?.cancel()
        val seq = diagnosticProbeSeq.incrementAndGet()
        diagnosticProbeJob = viewModelScope.launch(Dispatchers.IO) {
            liveChainState.update {
                it.copy(walletDiagnostic = it.walletDiagnostic.copy(isProbing = true))
            }
            val beforeState = liveChainState.value
            val probeAddress = beforeState.activeWalletAddress.trim()
                .takeIf { SdkAccountMatcher.isValidEvmAddress(it) }
                ?: AnikaConstants.FOUNDER_WALLET_ADDRESS
            val hasMatchingSnapshot = beforeState.walletSnapshot != null &&
                beforeState.walletSnapshot.address.equals(probeAddress, ignoreCase = true)
            val rpcReachable = hasMatchingSnapshot ||
                repository.fetchWalletSnapshot(probeAddress).isSuccess

            if (diagnosticProbeSeq.get() != seq) return@launch

            // Re-read fresh state AFTER network I/O so an incoming Coinbase callback
            // or wallet switch is never overwritten by a stale pre-I/O capture.
            val latest = liveChainState.value
            val shared = WalletConnectionStateStore.session.value
            val effectiveCoinbase = shared.coinbaseSessionAddress ?: latest.coinbaseSessionAddress
            val effectiveExternal = shared.externalConnectedAddress
            val probe = CoinbaseEip6963Probe.probeDeviceEnvironment(
                context = getApplication(),
                uiActiveAccount = latest.activeWalletAddress,
                coinbaseSessionAddress = effectiveCoinbase,
                nativeSignerAddress = walletManager.getActiveAddress(),
                baseRpcReachable = rpcReachable,
                activeChainId = shared.chainId,
                externalConnectedAddress = effectiveExternal
            )
            android.util.Log.i(
                "CoinbaseWallet",
                "[AnikaViewModel] runWalletAndEip6963Diagnostic probe #$seq completed. sdkReportedAddress='${probe.sdkReportedAddress}', uiActiveAccount='${latest.activeWalletAddress}', matchStatus='${probe.matchStatus.label}'"
            )
            liveChainState.update { state ->
                if (diagnosticProbeSeq.get() != seq) return@update state
                val liveShared = WalletConnectionStateStore.session.value
                val liveCoinbase = liveShared.coinbaseSessionAddress ?: state.coinbaseSessionAddress
                val liveSdkAddress = liveCoinbase
                    ?: liveShared.connectedProviderAddress
                    ?: probe.sdkReportedAddress
                val liveSourceLabel = when {
                    liveCoinbase != null -> WalletProviderSource.COINBASE_CALLBACK.label
                    liveShared.connectedProviderAddress != null -> liveShared.providerSource.label
                    else -> probe.sdkSourceLabel
                }
                val liveCoinbaseStatus = if (liveCoinbase != null) {
                    CoinbaseConnectionStatus.CONNECTED_READY
                } else {
                    probe.coinbaseStatus
                }
                val combinedLogs = (probe.emittedEvents.reversed() + state.walletDiagnostic.eventLogs).take(50)
                val targetAddress = if (
                    state.activeWalletAddress.isBlank() &&
                    !liveSdkAddress.isNullOrBlank() &&
                    SdkAccountMatcher.isValidEvmAddress(liveSdkAddress)
                ) {
                    android.util.Log.i("CoinbaseWallet", "[AnikaViewModel] Auto-propagating discovered SDK address '$liveSdkAddress' to activeWalletAddress")
                    liveSdkAddress
                } else {
                    state.activeWalletAddress
                }
                state.copy(
                    activeWalletAddress = targetAddress,
                    coinbaseSessionAddress = liveCoinbase,
                    walletDiagnostic = state.walletDiagnostic.copy(
                        coinbaseStatus = liveCoinbaseStatus,
                        coinbaseInstalled = probe.coinbaseInstalled,
                        coinbasePackageName = probe.coinbasePackageName,
                        coinbaseVersionName = probe.coinbaseVersionName,
                        canResolveDeepLink = probe.canResolveDeepLink,
                        baseRpcReachable = rpcReachable,
                        activeChainId = liveShared.chainId,
                        uiActiveAccount = targetAddress,
                        sdkReportedAddress = liveSdkAddress,
                        sdkSourceLabel = liveSourceLabel,
                        matchStatus = SdkAccountMatcher.evaluateAccountMatch(targetAddress, liveSdkAddress),
                        announcedProviders = probe.announcedProviders,
                        eventLogs = combinedLogs,
                        lastCheckedAtMs = System.currentTimeMillis(),
                        isProbing = false
                    )
                )
            }
        }
    }

    fun handleCoinbaseCallbackAddress(address: String?) {
        val raw = address?.trim().orEmpty()
        android.util.Log.i("CoinbaseWallet", "[AnikaViewModel] handleCoinbaseCallbackAddress received: '$address'")
        val session = WalletConnectionStateStore.onCoinbaseCallbackConnected(
            rawAddress = raw,
            context = getApplication()
        ).getOrElse { err ->
            android.util.Log.e("CoinbaseWallet", "[AnikaViewModel] Address '$raw' rejected: ${err.message}")
            return
        }
        val checksum = session.activeAddress
        diagnosticProbeJob?.cancel()
        diagnosticProbeSeq.incrementAndGet()
        val connectEvent = CoinbaseEip6963Probe.nextEvent(
            eventType = Eip6963EventType.CONNECT,
            providerRdns = CoinbaseEip6963Probe.COINBASE_RDNS,
            detail = "Coinbase Wallet callback linked address $checksum",
            accountAddress = checksum
        )
        android.util.Log.i("CoinbaseWallet", "[AnikaViewModel] Propagating checksum address '$checksum' to shared store and UI state.")
        liveChainState.update { state ->
            val keepSnap = state.walletSnapshot?.takeIf {
                it.address.equals(checksum, ignoreCase = true)
            }
            state.copy(
                activeWalletAddress = checksum,
                coinbaseSessionAddress = checksum,
                walletSnapshot = keepSnap,
                walletError = null,
                statusBanner = "Coinbase Wallet session linked: ${checksum.take(10)}...",
                walletDiagnostic = state.walletDiagnostic.copy(
                    coinbaseStatus = CoinbaseConnectionStatus.CONNECTED_READY,
                    uiActiveAccount = checksum,
                    sdkReportedAddress = checksum,
                    sdkSourceLabel = WalletProviderSource.COINBASE_CALLBACK.label,
                    matchStatus = AccountMatchStatus.MATCH,
                    eventLogs = (listOf(connectEvent) + state.walletDiagnostic.eventLogs).take(50)
                )
            )
        }
        // refreshWalletAndContracts() fetches pinned RPC snapshot and chains runWalletAndEip6963Diagnostic() once
        refreshWalletAndContracts()
    }

    fun logCoinbaseLaunchRequest() {
        val event = CoinbaseEip6963Probe.nextEvent(
            eventType = Eip6963EventType.REQUEST_PROVIDER,
            providerRdns = CoinbaseEip6963Probe.COINBASE_RDNS,
            detail = "Launched Coinbase Wallet dApp bridge (go.cb-w.com) requesting Base 8453 session"
        )
        liveChainState.update { state ->
            state.copy(
                walletDiagnostic = state.walletDiagnostic.copy(
                    eventLogs = (listOf(event) + state.walletDiagnostic.eventLogs).take(50)
                )
            )
        }
    }

    fun syncUiAccountToSdkAddress() {
        val rawSdkAddr = WalletConnectionStateStore.session.value.connectedProviderAddress
            ?: liveChainState.value.walletDiagnostic.sdkReportedAddress
            ?: return
        val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawSdkAddr)
            .getOrDefault(rawSdkAddr.trim())
        WalletConnectionStateStore.onUiAddressEdited(checksum)
        val syncEvent = CoinbaseEip6963Probe.nextEvent(
            eventType = Eip6963EventType.SDK_ACCOUNT_SYNC,
            providerRdns = "ui:sync",
            detail = "Synchronized UI active account to SDK-reported address $checksum",
            accountAddress = checksum
        )
        liveChainState.update { state ->
            val keepSnap = state.walletSnapshot?.takeIf {
                it.address.equals(checksum, ignoreCase = true)
            }
            state.copy(
                activeWalletAddress = checksum,
                walletSnapshot = keepSnap,
                statusBanner = "Synced UI wallet address to SDK: ${checksum.take(10)}...",
                walletDiagnostic = state.walletDiagnostic.copy(
                    uiActiveAccount = checksum,
                    sdkReportedAddress = checksum,
                    matchStatus = SdkAccountMatcher.evaluateAccountMatch(checksum, checksum),
                    eventLogs = (listOf(syncEvent) + state.walletDiagnostic.eventLogs).take(50)
                )
            )
        }
        refreshWalletAndContracts()
    }

    fun clearEip6963EventLogs() {
        liveChainState.update { state ->
            state.copy(
                walletDiagnostic = state.walletDiagnostic.copy(eventLogs = emptyList())
            )
        }
    }

    fun refreshNativeWalletBalance() {
        viewModelScope.launch {
            liveChainState.update { it.copy(nativeWalletSession = it.nativeWalletSession.copy(isBusy = true)) }
            val res = walletManager.refreshBalanceAndNonce()
            res.fold(
                onSuccess = { session ->
                    liveChainState.update { it.copy(nativeWalletSession = session) }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                isBusy = false,
                                statusMessage = "Balance sync error: ${err.message}"
                            )
                        )
                    }
                }
            )
        }
    }

    fun sendNativeEthTransfer(toAddress: String, amountEth: Double) {
        viewModelScope.launch {
            liveChainState.update { it.copy(nativeWalletSession = it.nativeWalletSession.copy(isBusy = true, statusMessage = "Signing & broadcasting ETH transfer on Base...")) }
            val res = walletManager.sendEthTransfer(toAddress, amountEth.toBigDecimal())
            res.fold(
                onSuccess = { txHash ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                isBusy = false,
                                lastTxHash = txHash,
                                statusMessage = "Transfer confirmed! Tx: $txHash"
                            ),
                            statusBanner = "Transfer broadcasted: ${txHash.take(12)}..."
                        )
                    }
                    refreshNativeWalletBalance()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                isBusy = false,
                                statusMessage = "Transfer failed: ${err.message}"
                            )
                        )
                    }
                }
            )
        }
    }

    fun deployNativeFactoryContract(initCodeHex: String) {
        viewModelScope.launch {
            liveChainState.update { it.copy(nativeWalletSession = it.nativeWalletSession.copy(isBusy = true, statusMessage = "Deploying contract via native Web3J signer...")) }
            val res = walletManager.deploySmartContract(initCodeHex)
            res.fold(
                onSuccess = { (txHash, contractAddr) ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                isBusy = false,
                                lastTxHash = txHash,
                                deployedContractAddress = contractAddr,
                                statusMessage = "Contract deployed at $contractAddr!"
                            ),
                            statusBanner = "Contract deployed on Base: ${contractAddr.take(12)}..."
                        )
                    }
                    refreshNativeWalletBalance()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            nativeWalletSession = it.nativeWalletSession.copy(
                                isBusy = false,
                                statusMessage = "Deployment failed: ${err.message}"
                            )
                        )
                    }
                }
            )
        }
    }

    private val geminiModel by lazy {
        GeminiFailoverHelper.createTextModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW
        )
    }

    private val geminiFallbackModel by lazy {
        GeminiFailoverHelper.createTextModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL
        )
    }

    fun updateGeminiPrompt(prompt: String) {
        liveChainState.update { it.copy(geminiPrompt = prompt, geminiError = null) }
    }

    fun askGemini(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            liveChainState.update { it.copy(isAskingGemini = true, geminiError = null, geminiAnswer = null) }
            try {
                val (text, _) = GeminiFailoverHelper.streamText(
                    primary = geminiModel,
                    fallback = geminiFallbackModel,
                    prompt = prompt
                ) { partial, _ ->
                    liveChainState.update { it.copy(geminiAnswer = partial) }
                }
                if (text.isNotBlank()) {
                    liveChainState.update { it.copy(isAskingGemini = false, geminiAnswer = text) }
                } else {
                    liveChainState.update { it.copy(isAskingGemini = false, geminiError = "Gemini returned an empty response.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AnikaViewModel", "Gemini timed out", e)
                liveChainState.update { it.copy(isAskingGemini = false, geminiError = "Request timed out after failover attempt.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AnikaViewModel", "Gemini query failed", e)
                liveChainState.update { it.copy(isAskingGemini = false, geminiError = e.localizedMessage ?: "Failed to query Gemini API.") }
            }
        }
    }

    fun anchorVideoToBasePath(track: SunoTrack, videoHash: String, renderSpec: String) {
        viewModelScope.launch {
            repository.captureTransactionAndPoll(
                sendTimeTxHash = videoHash,
                coinbaseTxId = null,
                targetAddress = liveChainState.value.activeWalletAddress,
                assetId = null,
                note = "Hi-Res Video Render [${track.title} by ${track.artist}] — $renderSpec",
                pollingScope = viewModelScope
            )
            liveChainState.update {
                it.copy(statusBanner = "Anchored video for '${track.title}' to Base Mainnet (8453): ${videoHash.take(12)}...")
            }
        }
    }

    private val phoneRouterSchema = Schema.obj(
        properties = mapOf(
            "targetExtension" to Schema.string(description = "Recommended Anika extension number (e.g. 100, 201, 301, 401, 501)"),
            "departmentName" to Schema.string(description = "Department name matching the recommended extension"),
            "priority" to Schema.enumeration(
                values = listOf("URGENT", "PARTNER", "STUDIO", "STANDARD"),
                description = "Call routing priority level"
            ),
            "autoAttendantScript" to Schema.string(description = "Concise spoken greeting script for the Anika AI Switchboard"),
            "followUpSmsBody" to Schema.string(description = "Ready-to-send SMS confirmation summary for the caller")
        )
    )

    private val phoneRouterModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = phoneRouterSchema
        )
    }

    private val phoneRouterFallbackModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = phoneRouterSchema
        )
    }

    fun selectPhoneExtension(extension: AnikaExtension) {
        liveChainState.update {
            it.copy(
                phone = it.phone.copy(
                    selectedExtension = extension,
                    dialedNumber = extension.dialNumber
                )
            )
        }
    }

    fun updateDialedNumber(number: String) {
        liveChainState.update {
            it.copy(phone = it.phone.copy(dialedNumber = number))
        }
    }

    fun appendDialDigit(digit: String) {
        liveChainState.update {
            val current = it.phone.dialedNumber
            if (current.length < 22) {
                it.copy(phone = it.phone.copy(dialedNumber = current + digit))
            } else {
                it
            }
        }
    }

    fun backspaceDialDigit() {
        liveChainState.update {
            val current = it.phone.dialedNumber
            it.copy(
                phone = it.phone.copy(
                    dialedNumber = if (current.isNotEmpty()) current.dropLast(1) else ""
                )
            )
        }
    }

    fun clearDialedNumber() {
        liveChainState.update {
            it.copy(phone = it.phone.copy(dialedNumber = ""))
        }
    }

    fun updatePhoneInquiry(inquiry: String) {
        liveChainState.update {
            it.copy(phone = it.phone.copy(inquiryInput = inquiry, routingError = null))
        }
    }

    fun recordPhoneIntentAction(actionType: String, notes: String = "") {
        val phoneState = liveChainState.value.phone
        val number = phoneState.dialedNumber.ifBlank { phoneState.selectedExtension.dialNumber }
        val extLabel = "Ext. ${phoneState.selectedExtension.extNumber} · ${phoneState.selectedExtension.department}"
        viewModelScope.launch {
            repository.recordPhoneDispatch(
                dialedNumber = number,
                extensionLabel = extLabel,
                actionType = actionType,
                notes = notes
            )
            liveChainState.update {
                it.copy(statusBanner = "Logged $actionType for $number ($extLabel)")
            }
        }
    }

    fun routeCallWithGemini(inquiry: String = liveChainState.value.phone.inquiryInput) {
        val cleanInquiry = inquiry.trim()
        if (cleanInquiry.isEmpty()) return
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    phone = it.phone.copy(
                        isRoutingCall = true,
                        routingError = null
                    )
                )
            }
            val directoryContext = PhoneDirectory.extensions.joinToString("\n") {
                "Ext ${it.extNumber} (${it.department}, Lead: ${it.leadContact}, Dial: ${it.dialNumber}): ${it.roleSummary}"
            }
            val prompt = """
                You are the Anika Incorporated & Garcia Holdings LLC (Elk Plain, WA) AI Phone Switchboard Operator.
                Available corporate extensions:
                $directoryContext
                
                Incoming caller inquiry / dispatch note:
                "$cleanInquiry"
                
                Route this caller to the single best extension, assign a priority, write a short crisp executive auto-attendant spoken greeting script, and write a concise SMS follow-up message.
            """.trimIndent()

            try {
                val (jsonString, _) = GeminiFailoverHelper.streamText(
                    primary = phoneRouterModel,
                    fallback = phoneRouterFallbackModel,
                    prompt = prompt
                ) { _, _ -> }
                val json = org.json.JSONObject(jsonString)
                val targetExt = json.getString("targetExtension")
                val deptName = json.getString("departmentName")
                val priority = json.getString("priority")
                val script = json.getString("autoAttendantScript")
                val smsBody = json.getString("followUpSmsBody")

                val matchedExtension = PhoneDirectory.extensions.find {
                    targetExt.contains(it.extNumber) || deptName.contains(it.department, ignoreCase = true)
                } ?: liveChainState.value.phone.selectedExtension

                val result = PhoneRoutingResult(
                    targetExtension = targetExt,
                    departmentName = deptName,
                    priority = priority,
                    autoAttendantScript = script,
                    followUpSmsBody = smsBody
                )

                repository.recordPhoneDispatch(
                    dialedNumber = matchedExtension.dialNumber,
                    extensionLabel = "Ext. ${matchedExtension.extNumber} · $deptName",
                    actionType = "AI_ROUTED",
                    notes = cleanInquiry,
                    aiRoutingSummary = script,
                    priority = priority
                )

                liveChainState.update {
                    it.copy(
                        phone = it.phone.copy(
                            isRoutingCall = false,
                            selectedExtension = matchedExtension,
                            dialedNumber = matchedExtension.dialNumber,
                            routingResult = result
                        ),
                        statusBanner = "Anika AI routed caller to Ext. ${matchedExtension.extNumber} ($priority)"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AnikaViewModel", "Phone routing timed out", e)
                liveChainState.update {
                    it.copy(
                        phone = it.phone.copy(
                            isRoutingCall = false,
                            routingError = "AI switchboard timed out after 60 seconds. Please retry."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AnikaViewModel", "Phone routing failed", e)
                liveChainState.update {
                    it.copy(
                        phone = it.phone.copy(
                            isRoutingCall = false,
                            routingError = e.localizedMessage ?: "Failed to route inquiry via Gemini AI."
                        )
                    )
                }
            }
        }
    }

    fun clearPhoneLogs() {
        viewModelScope.launch {
            repository.clearPhoneDispatches()
        }
    }

    fun onFirebaseUserChanged(user: FirebaseUser?) {
        liveChainState.update { it.copy(firebaseUser = user) }
        if (user != null) {
            viewModelScope.launch {
                firestoreRepository.saveUserProfile(
                    FirestoreUserProfile(
                        userId = user.uid,
                        displayName = user.displayName,
                        email = user.email,
                        cashAppTag = "\$leonardgg100",
                        walletAddress = liveChainState.value.activeWalletAddress
                    )
                )
            }
        }
    }

    fun syncAllToFirestore() {
        val user = liveChainState.value.firebaseUser ?: Firebase.auth.currentUser
        if (user == null) {
            liveChainState.update { it.copy(firestoreSyncMessage = "Sign in with Google required to sync.") }
            return
        }
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    isSyncingToFirestore = true,
                    firestoreSyncMessage = "Syncing vault assets and Base L2 ledger to Firestore..."
                )
            }
            try {
                val currentAssets = uiState.value.assets
                for (a in currentAssets) {
                    firestoreRepository.saveVaultAsset(
                        FirestoreVaultAsset(
                            id = "asset_${a.id}",
                            userId = user.uid,
                            title = a.title,
                            category = a.category,
                            valuationUsd = a.valuationUsd,
                            tokenSupply = a.tokenSupply,
                            tokenUnitPriceUSD = a.tokenUnitPriceUsd,
                            tokenSymbol = a.tokenSymbol,
                            status = if (a.isAnchored) "ANCHORED" else "REGISTERED",
                            txHash = a.onChainTxHash
                        )
                    )
                }
                val currentTxs = uiState.value.transactions
                for (tx in currentTxs) {
                    firestoreRepository.recordTransaction(
                        FirestoreTransactionRecord(
                            id = "tx_${tx.id}",
                            userId = user.uid,
                            txHash = tx.txHash,
                            status = tx.status,
                            assetId = tx.assetId?.toString(),
                            network = "Base Mainnet (${tx.chainId})",
                            amountUsd = 0.0,
                            memo = tx.note
                        )
                    )
                }
                val currentProjects = workspaceProjects.value
                for (p in currentProjects) {
                    firestoreRepository.saveWorkspaceProject(
                        FirestoreWorkspaceProject(
                            id = "proj_${p.id}",
                            userId = user.uid,
                            name = p.name,
                            moduleType = p.moduleType,
                            targetNetwork = p.targetNetwork,
                            notes = p.notes
                        )
                    )
                }
                val recentAudits = auditLogs.value.take(20)
                for (a in recentAudits) {
                    firestoreRepository.recordAuditLog(
                        FirestoreAuditLog(
                            id = "audit_${a.id}",
                            userId = user.uid,
                            category = a.category,
                            action = a.action,
                            detail = a.detail,
                            severity = a.severity
                        )
                    )
                }
                repository.logAuditEvent(
                    category = "FIRESTORE",
                    action = "SYNC_ALL",
                    detail = "Synced ${currentAssets.size} assets, ${currentTxs.size} txs, ${currentProjects.size} projects"
                )
                liveChainState.update {
                    it.copy(
                        isSyncingToFirestore = false,
                        firestoreSyncMessage = "Successfully synced ${currentAssets.size} assets, ${currentTxs.size} txs, and ${currentProjects.size} projects to Firestore."
                    )
                }
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        isSyncingToFirestore = false,
                        firestoreSyncMessage = "Sync failed: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun updateBaseExecuteInput(raw: String) {
        liveChainState.update {
            it.copy(baseExecuteInput = raw, lastLedgerHandlerError = null)
        }
    }

    fun loadSampleBaseExecuteInput() {
        val sample = BaseExecuteToLedgerHandler.sampleToolOutputJson(
            walletAddress = liveChainState.value.activeWalletAddress
        )
        liveChainState.update {
            it.copy(baseExecuteInput = sample, lastLedgerHandlerError = null)
        }
    }

    /**
     * Single-pass `base_execute_to_ledger` handler: normalizes the entry,
     * updates the `chain/ledger.js` ES module preview, and appends once to Room
     * (plus Firestore if signed in). No spend caps or timer loops.
     */
    fun executeBaseToLedgerSinglePass(toolOutputJson: String = liveChainState.value.baseExecuteInput) {
        viewModelScope.launch {
            val currentEntries = liveChainState.value.ledgerEntries
            val result = BaseExecuteToLedgerHandler.handleBaseExecuteToolResponse(
                toolOutputJson = toolOutputJson,
                existingEntries = currentEntries
            )
            result.fold(
                onSuccess = { handled ->
                    repository.appendSinglePassLedgerEntry(handled.ledgerEntry)
                    val user = liveChainState.value.firebaseUser ?: Firebase.auth.currentUser
                    if (user != null) {
                        firestoreRepository.recordTransaction(
                            FirestoreTransactionRecord(
                                id = "mcp_${handled.ledgerEntry.requestId}",
                                userId = user.uid,
                                txHash = handled.ledgerEntry.txHash ?: AnikaConstants.HASH_MISSING_SENTINEL,
                                status = handled.ledgerEntry.status.uppercase(),
                                assetId = handled.ledgerEntry.actionType,
                                network = "Base Mainnet (${handled.ledgerEntry.chainId})",
                                amountUsd = 0.0,
                                memo = "MCP single-pass append to ${handled.ledgerEntry.toAddress}"
                            )
                        )
                    }
                    liveChainState.update {
                        it.copy(
                            ledgerEntries = listOf(handled.ledgerEntry) + currentEntries,
                            ledgerModulePreview = handled.ledgerModuleJs,
                            lastLedgerHandlerResponseJson = handled.responseJson,
                            lastLedgerHandlerError = null,
                            statusBanner = "Appended ${handled.ledgerEntry.requestId} to chain/ledger.js (Base ${handled.ledgerEntry.chainId})."
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            lastLedgerHandlerError = err.localizedMessage
                                ?: "Invalid base_execute_to_ledger JSON payload.",
                            lastLedgerHandlerResponseJson = null
                        )
                    }
                }
            )
        }
    }

    fun encodeAbiOnly(signature: String, argsCsv: String) {
        val encodedRes = AbiCalldataTool.encodeFunctionCall(signature, argsCsv)
        encodedRes.fold(
            onSuccess = { payload ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            encodedPayload = payload,
                            ethCallError = null
                        )
                    )
                }
            },
            onFailure = { err ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            ethCallError = err.message ?: "ABI encoding error."
                        )
                    )
                }
            }
        )
    }

    fun runAbiEthCall(
        contractAddress: String,
        signature: String,
        argsCsv: String,
        rawHexOverride: String,
        useRawHex: Boolean,
        returnTypeHint: String
    ) {
        val cleanContract = contractAddress.trim()
        if (!SdkAccountMatcher.isValidEvmAddress(cleanContract)) {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        ethCallError = "Invalid contract address: must be 42 characters starting with 0x."
                    )
                )
            }
            return
        }

        val calldataHex: String
        val encodedPayload: AbiEncodedPayload?
        if (useRawHex) {
            val cleanRaw = rawHexOverride.trim()
            if (!cleanRaw.startsWith("0x") || cleanRaw.length < 10) {
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            ethCallError = "Raw calldata must start with 0x and include at least a 4-byte selector."
                        )
                    )
                }
                return
            }
            calldataHex = cleanRaw
            encodedPayload = AbiEncodedPayload(
                signature = "raw_hex",
                selectorHex = cleanRaw.take(10),
                calldataHex = cleanRaw
            )
        } else {
            val encodedRes = AbiCalldataTool.encodeFunctionCall(signature, argsCsv)
            if (encodedRes.isFailure) {
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            ethCallError = encodedRes.exceptionOrNull()?.message ?: "Invalid ABI signature or arguments."
                        )
                    )
                }
                return
            }
            encodedPayload = encodedRes.getOrThrow()
            calldataHex = encodedPayload.calldataHex
        }

        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        isRunningEthCall = true,
                        encodedPayload = encodedPayload,
                        ethCallError = null,
                        ethCallRawHex = null,
                        ethCallDecoded = null,
                        ethCallGasEstimate = null
                    )
                )
            }
            val fromAddr = liveChainState.value.activeWalletAddress
            val callRes = repository.executeEthCall(cleanContract, calldataHex, fromAddr)
            val gasEst = repository.estimateCallGas(cleanContract, calldataHex, fromAddr).getOrNull()
            callRes.fold(
                onSuccess = { (rawHex, endpoint) ->
                    val decoded = AbiCalldataTool.decodeReturnHex(rawHex, returnTypeHint)
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isRunningEthCall = false,
                                ethCallRawHex = rawHex,
                                ethCallDecoded = decoded,
                                ethCallGasEstimate = gasEst,
                                ethCallEndpoint = endpoint
                            ),
                            statusBanner = "eth_call succeeded on Base 8453 ($endpoint)"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isRunningEthCall = false,
                                ethCallGasEstimate = gasEst,
                                ethCallError = err.localizedMessage ?: "eth_call reverted or failed."
                            )
                        )
                    }
                }
            )
        }
    }

    fun inspectErc20OnBase(contractAddress: String, holderAddress: String) {
        val cleanContract = contractAddress.trim()
        val cleanHolder = holderAddress.trim()
        if (!SdkAccountMatcher.isValidEvmAddress(cleanContract) || !SdkAccountMatcher.isValidEvmAddress(cleanHolder)) {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        erc20Error = "Both token contract and holder address must be valid 42-char 0x addresses."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        isInspectingErc20 = true,
                        erc20Error = null
                    )
                )
            }
            val res = repository.inspectErc20Token(cleanContract, cleanHolder)
            res.fold(
                onSuccess = { snapshot ->
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isInspectingErc20 = false,
                                erc20Snapshot = snapshot,
                                erc20Error = null
                            ),
                            statusBanner = "${snapshot.symbol}: ${snapshot.formattedHolderBalance} held on Base 8453"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isInspectingErc20 = false,
                                erc20Error = err.localizedMessage ?: "ERC-20 inspection failed."
                            )
                        )
                    }
                }
            )
        }
    }

    fun fetchLatestBaseBlock() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        isFetchingBlock = true,
                        blockError = null
                    )
                )
            }
            val res = repository.fetchLatestBaseBlockSummary()
            res.fold(
                onSuccess = { summary ->
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isFetchingBlock = false,
                                latestBlockSummary = summary,
                                blockError = null
                            ),
                            statusBanner = "Synced Base Block #${summary.blockNumber}"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            web3Tools = it.web3Tools.copy(
                                isFetchingBlock = false,
                                blockError = err.localizedMessage ?: "Failed to query latest Base block."
                            )
                        )
                    }
                }
            )
        }
    }

    fun signCustomMessageEip191(message: String) {
        if (message.isEmpty()) {
            liveChainState.update {
                it.copy(
                    web3Tools = it.web3Tools.copy(
                        eip191ToolError = "Enter a message to sign with EIP-191."
                    )
                )
            }
            return
        }
        val res = walletManager.signCustomMessageEip191(message)
        res.fold(
            onSuccess = { signed ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            eip191ToolResult = signed,
                            eip191ToolError = null
                        ),
                        statusBanner = "Signed EIP-191 message with ${signed.signerAddress.take(10)}..."
                    )
                }
            },
            onFailure = { err ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            eip191ToolError = err.message ?: "Failed to sign EIP-191 message."
                        )
                    )
                }
            }
        )
    }

    fun recoverEip191Signer(message: String, signatureHex: String, expectedAddress: String) {
        val res = Eip191SignatureTool.recoverSignerAddress(message, signatureHex, expectedAddress)
        res.fold(
            onSuccess = { recovered ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            eip191ToolResult = recovered,
                            eip191ToolError = null
                        ),
                        statusBanner = "Recovered signer: ${recovered.signerAddress.take(10)}..."
                    )
                }
            },
            onFailure = { err ->
                liveChainState.update {
                    it.copy(
                        web3Tools = it.web3Tools.copy(
                            eip191ToolError = err.message ?: "Failed to recover EIP-191 signer."
                        )
                    )
                }
            }
        )
    }

    fun generateIpProofFromText(label: String, textContent: String) {
        if (textContent.trim().isEmpty()) {
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        ipProofError = "Enter contract text, lyrics, or metadata before generating a proof."
                    )
                )
            }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val cert = AnikaOperationalToolsEngine.generateIpProofCertificate(
                sourceLabel = label.ifBlank { "Anika IP Text Statement" },
                bytes = textContent.toByteArray(Charsets.UTF_8)
            )
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        ipProofCertificate = cert,
                        ipProofError = null
                    ),
                    statusBanner = "Generated SHA-256 IP Proof Certificate (${cert.sha256Hex.take(12)}...)"
                )
            }
        }
    }

    fun generateIpProofFromUri(uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            liveChainState.update {
                it.copy(opsTools = it.opsTools.copy(isHashingFile = true, ipProofError = null))
            }
            try {
                val app = getApplication<Application>()
                val resolver = app.contentResolver
                val displayName = resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                } ?: (uri.lastPathSegment ?: "Selected File")

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0
                    val maxBytes = 25 * 1024 * 1024 // 25 MB safety bound
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            throw IllegalStateException("File exceeds 25 MB in-memory proof limit.")
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: throw IllegalStateException("Unable to read selected file.")

                val cert = AnikaOperationalToolsEngine.generateIpProofCertificate(
                    sourceLabel = displayName,
                    bytes = bytes
                )
                liveChainState.update {
                    it.copy(
                        opsTools = it.opsTools.copy(
                            isHashingFile = false,
                            ipProofCertificate = cert,
                            ipProofError = null
                        ),
                        statusBanner = "Computed SHA-256 proof for $displayName (${cert.byteSize} bytes)"
                    )
                }
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        opsTools = it.opsTools.copy(
                            isHashingFile = false,
                            ipProofError = e.localizedMessage ?: "Failed to hash file."
                        )
                    )
                }
            }
        }
    }

    fun inspectContractBytecode(address: String) {
        val clean = address.trim()
        if (!SdkAccountMatcher.isValidEvmAddress(clean)) {
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        bytecodeError = "Enter a valid 42-character EVM address (0x...)."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        isAnalyzingBytecode = true,
                        bytecodeError = null
                    )
                )
            }
            val res = repository.fetchRawContractBytecode(clean)
            res.fold(
                onSuccess = { report ->
                    liveChainState.update {
                        it.copy(
                            opsTools = it.opsTools.copy(
                                isAnalyzingBytecode = false,
                                bytecodeReport = report,
                                bytecodeError = null
                            ),
                            statusBanner = "Analyzed ${report.byteLength} bytes of Base bytecode"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            opsTools = it.opsTools.copy(
                                isAnalyzingBytecode = false,
                                bytecodeError = err.localizedMessage ?: "Bytecode inspection failed."
                            )
                        )
                    }
                }
            )
        }
    }

    fun runBatchBaseAudit(rawBatchText: String) {
        val items = AnikaOperationalToolsEngine.parseBatchInputs(rawBatchText)
        if (items.isEmpty()) {
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        batchAuditError = "Paste at least one 0x Base address or 66-char tx hash."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        isRunningBatchAudit = true,
                        batchAuditError = null
                    )
                )
            }
            val audited = repository.auditBatchAddressesAndTxHashes(items)
            liveChainState.update {
                it.copy(
                    opsTools = it.opsTools.copy(
                        isRunningBatchAudit = false,
                        batchAuditItems = audited,
                        batchAuditError = null
                    ),
                    statusBanner = "Audited ${audited.size} Base 8453 item(s)"
                )
            }
        }
    }

    private val backendAuditSchema = Schema.obj(
        properties = mapOf(
            "healthStatus" to Schema.enumeration(
                values = listOf("READY", "NEEDS_AUTH", "NEEDS_DEPLOY", "DEGRADED"),
                description = "Overall readiness of the Google Backend & Base Mainnet integration"
            ),
            "authGateStatus" to Schema.string(description = "Assessment of Firebase Auth & App Check status"),
            "firestoreReadiness" to Schema.string(description = "Assessment of Firestore database rules and sync readiness"),
            "aiLogicStatus" to Schema.string(description = "Assessment of Firebase AI Logic Gemini 3.8 Flash availability"),
            "recommendedNextGate" to Schema.string(description = "Single highest-priority concrete engineering step next"),
            "securityChecklist" to Schema.array(
                items = Schema.string(description = "Short security or compliance verification check"),
                description = "3 to 5 concise backend verification checks"
            ),
            "summary" to Schema.string(description = "Concise 2-3 sentence executive technical summary")
        )
    )

    private val backendAuditGeminiModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = backendAuditSchema
        )
    }

    private val backendAuditFallbackModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = backendAuditSchema
        )
    }

    fun refreshGoogleAuthAndAppCheckTokens() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    googleBackendTools = it.googleBackendTools.copy(
                        isRefreshingTokens = true,
                        tokenError = null
                    )
                )
            }
            try {
                val user = Firebase.auth.currentUser
                val idTokenResult = user?.getIdToken(false)?.await()
                val rawIdToken = idTokenResult?.token
                val decodedClaims = if (!rawIdToken.isNullOrBlank()) {
                    GoogleBackendToolsEngine.decodeJwtPayloadClaims(rawIdToken).getOrNull()
                } else null

                val appCheckToken = runCatching {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
                }.getOrNull()

                val appCheckPreview = appCheckToken?.takeIf { it.isNotBlank() }?.let { tok ->
                    if (tok.length > 28) "${tok.take(16)}...${tok.takeLast(8)}" else "***"
                }

                val errMsg = if (user == null) {
                    "No Google user signed in yet. Tap Sign in with Google to mint a Firebase ID Token."
                } else null

                liveChainState.update {
                    it.copy(
                        firebaseUser = user,
                        googleBackendTools = it.googleBackendTools.copy(
                            isRefreshingTokens = false,
                            jwtClaims = decodedClaims,
                            rawIdTokenForCopy = rawIdToken,
                            appCheckTokenPreview = appCheckPreview,
                            rawAppCheckTokenForCopy = appCheckToken,
                            tokenError = errMsg
                        ),
                        statusBanner = if (rawIdToken != null) {
                            "Refreshed Firebase ID & App Check tokens"
                        } else {
                            "App Check inspected (Google Sign-In required for ID token)"
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        googleBackendTools = it.googleBackendTools.copy(
                            isRefreshingTokens = false,
                            tokenError = e.localizedMessage ?: "Failed to refresh Firebase tokens."
                        )
                    )
                }
            }
        }
    }

    fun updateGatewayUrl(url: String) {
        liveChainState.update {
            it.copy(
                googleBackendTools = it.googleBackendTools.copy(
                    gatewayUrlInput = url,
                    gatewayError = null
                )
            )
        }
    }

    fun updateGatewayMethod(method: String) {
        liveChainState.update {
            it.copy(
                googleBackendTools = it.googleBackendTools.copy(
                    gatewayMethod = if (method.equals("POST", ignoreCase = true)) "POST" else "GET",
                    gatewayError = null
                )
            )
        }
    }

    fun updateGatewayBody(body: String) {
        liveChainState.update {
            it.copy(
                googleBackendTools = it.googleBackendTools.copy(
                    gatewayBodyInput = body,
                    gatewayError = null
                )
            )
        }
    }

    fun probeCloudRunGateway() {
        viewModelScope.launch {
            val gState = liveChainState.value.googleBackendTools
            liveChainState.update {
                it.copy(
                    googleBackendTools = it.googleBackendTools.copy(
                        isProbingGateway = true,
                        gatewayError = null
                    )
                )
            }
            val idToken = gState.rawIdTokenForCopy ?: runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()
            val appCheckToken = gState.rawAppCheckTokenForCopy ?: runCatching {
                FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
            }.getOrNull()

            val res = cloudBridgeProbeClient.probeGateway(
                rawUrl = gState.gatewayUrlInput,
                method = gState.gatewayMethod,
                jsonBody = gState.gatewayBodyInput,
                idToken = idToken,
                appCheckToken = appCheckToken
            )
            res.fold(
                onSuccess = { probe ->
                    liveChainState.update {
                        it.copy(
                            googleBackendTools = it.googleBackendTools.copy(
                                isProbingGateway = false,
                                gatewayProbeResult = probe,
                                rawIdTokenForCopy = idToken ?: it.googleBackendTools.rawIdTokenForCopy,
                                rawAppCheckTokenForCopy = appCheckToken ?: it.googleBackendTools.rawAppCheckTokenForCopy,
                                gatewayError = null
                            ),
                            statusBanner = "Cloud Run Probe HTTP ${probe.statusCode} (${probe.latencyMs}ms)"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            googleBackendTools = it.googleBackendTools.copy(
                                isProbingGateway = false,
                                gatewayError = err.localizedMessage ?: "Cloud Run gateway probe failed."
                            )
                        )
                    }
                }
            )
        }
    }

    fun fetchFirestoreCloudSnapshot() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    googleBackendTools = it.googleBackendTools.copy(
                        isLoadingCloudSnapshot = true,
                        cloudSnapshotError = null
                    )
                )
            }
            val res = firestoreRepository.fetchCloudLedgerSnapshot()
            res.fold(
                onSuccess = { snap ->
                    liveChainState.update {
                        it.copy(
                            googleBackendTools = it.googleBackendTools.copy(
                                isLoadingCloudSnapshot = false,
                                cloudSnapshot = snap,
                                cloudSnapshotError = null
                            ),
                            statusBanner = "Pulled ${snap.vaultAssets.size} assets, ${snap.transactions.size} txs, ${snap.splitAgreements.size} splits from Firestore"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            googleBackendTools = it.googleBackendTools.copy(
                                isLoadingCloudSnapshot = false,
                                cloudSnapshotError = err.localizedMessage ?: "Failed to pull Firestore snapshot."
                            )
                        )
                    }
                }
            )
        }
    }

    fun saveActiveSplitAgreementToFirestore() {
        val user = liveChainState.value.firebaseUser ?: Firebase.auth.currentUser
        if (user == null) {
            liveChainState.update {
                it.copy(
                    googleBackendTools = it.googleBackendTools.copy(
                        cloudSnapshotError = "Sign in with Google before writing SplitAgreement to Firestore."
                    )
                )
            }
            return
        }
        val tier = liveChainState.value.selectedSplitTier
        viewModelScope.launch {
            val res = firestoreRepository.saveSplitAgreement(
                FirestoreSplitAgreement(
                    id = "tier_${tier.id}",
                    userId = user.uid,
                    tierId = tier.id,
                    tierName = tier.name,
                    leonardSplitPct = tier.leonardPct,
                    anikaSplitPct = tier.anikaPct,
                    googleSplitPct = tier.googlePlatformPct,
                    leonardTag = AnikaConstants.PAYMENT_TAG
                )
            )
            res.fold(
                onSuccess = {
                    liveChainState.update {
                        it.copy(
                            firestoreSyncMessage = "Saved ${tier.shortLabel} SplitAgreement to Firestore.",
                            statusBanner = "Synced SplitAgreement (${tier.shortLabel}) to Firestore"
                        )
                    }
                    fetchFirestoreCloudSnapshot()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            googleBackendTools = it.googleBackendTools.copy(
                                cloudSnapshotError = err.localizedMessage ?: "Failed to save SplitAgreement."
                            )
                        )
                    }
                }
            )
        }
    }

    fun runGoogleBackendAiAudit(customOperatorFocus: String) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    googleBackendTools = it.googleBackendTools.copy(
                        isRunningBackendAiAudit = true,
                        backendAiAuditError = null
                    )
                )
            }
            val startMs = System.currentTimeMillis()
            val snapshot = uiState.value
            val gState = snapshot.chain.googleBackendTools
            val prompt = """
                You are the Google Cloud & Firebase Principal Solutions Architect auditing Anika Nexus (Garcia Holdings LLC, Base Mainnet 8453).
                Current telemetry:
                - Firebase Project ID: ${gState.firebaseProjectId}
                - Firestore Database ID: ${gState.firestoreDatabaseId}
                - Google Auth Signed In: ${snapshot.chain.firebaseUser != null} (${snapshot.chain.firebaseUser?.email ?: "unauthenticated"})
                - App Check Token Available: ${!gState.appCheckTokenPreview.isNullOrBlank()}
                - Target Cloud Run Gateway URL: ${gState.gatewayUrlInput}
                - Local Vault Assets Count: ${snapshot.assets.size} (Capitalized: $${snapshot.projection.totalCapitalizedUsd})
                - Tracked Base 8453 Txs: ${snapshot.transactions.size}
                - Operator Focus Notes: ${customOperatorFocus.trim().ifEmpty { "Full backend integration readiness & security audit" }}

                Evaluate the architecture, auth gate, Firestore readiness, AI Logic status, and give the concrete next engineering gate and 3-5 security checklist items.
            """.trimIndent()

            try {
                val (rawJson, _) = GeminiFailoverHelper.streamText(
                    primary = backendAuditGeminiModel,
                    fallback = backendAuditFallbackModel,
                    prompt = prompt
                ) { _, _ -> }
                val elapsed = System.currentTimeMillis() - startMs
                if (rawJson.isBlank()) throw IllegalStateException("Gemini returned empty backend audit JSON.")
                val json = org.json.JSONObject(rawJson)
                val checklistArr = json.optJSONArray("securityChecklist")
                val checklist = buildList {
                    if (checklistArr != null) {
                        for (i in 0 until checklistArr.length()) {
                            add(checklistArr.optString(i))
                        }
                    }
                }.filter { it.isNotBlank() }

                val audit = GoogleBackendAuditResult(
                    healthStatus = json.optString("healthStatus", "READY"),
                    authGateStatus = json.optString("authGateStatus", "Verified"),
                    firestoreReadiness = json.optString("firestoreReadiness", "Configured"),
                    aiLogicStatus = json.optString("aiLogicStatus", "Active via Firebase AI Logic"),
                    recommendedNextGate = json.optString("recommendedNextGate", "Verify Cloud Run gateway endpoint"),
                    securityChecklist = checklist,
                    summary = json.optString("summary", "Audit completed."),
                    latencyMs = elapsed,
                    rawJson = rawJson
                )
                liveChainState.update {
                    it.copy(
                        googleBackendTools = it.googleBackendTools.copy(
                            isRunningBackendAiAudit = false,
                            backendAiAuditResult = audit,
                            backendAiAuditError = null
                        ),
                        statusBanner = "Gemini Backend Audit complete (${audit.healthStatus} · ${elapsed}ms)"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                liveChainState.update {
                    it.copy(
                        googleBackendTools = it.googleBackendTools.copy(
                            isRunningBackendAiAudit = false,
                            backendAiAuditError = "Gemini backend audit timed out after 60 seconds."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        googleBackendTools = it.googleBackendTools.copy(
                            isRunningBackendAiAudit = false,
                            backendAiAuditError = e.localizedMessage ?: "Gemini backend audit failed."
                        )
                    )
                }
            }
        }
    }

    private val hdStoryboardSchema = Schema.obj(
        properties = mapOf(
            "visualTheme" to Schema.string(description = "Overall high-definition visual aesthetic and narrative concept"),
            "colorGradeLut" to Schema.string(description = "Recommended film color grade LUT and dynamic range profile"),
            "cameraLensSpec" to Schema.string(description = "Camera sensor, resolution, frame rate, and cinema lens pairing"),
            "lightingSetup" to Schema.string(description = "Key, fill, rim, and practical lighting direction"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestampRange" to Schema.string(description = "Timestamp window e.g. 00:00 - 00:25"),
                        "shotType" to Schema.string(description = "Camera framing and movement e.g. 4K Anamorphic Dolly-In"),
                        "visualDirection" to Schema.string(description = "Detailed visual action and atmosphere")
                    )
                ),
                description = "4 to 6 timestamped music video storyboard scenes"
            )
        )
    )

    private val hdStoryboardGeminiModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = hdStoryboardSchema
        )
    }

    private val hdStoryboardFallbackModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = hdStoryboardSchema
        )
    }

    fun selectHdVideoTrack(track: SunoTrack) {
        liveChainState.update {
            it.copy(
                hdVideoTools = it.hdVideoTools.copy(
                    selectedTrack = track,
                    renderError = null,
                    storyboardError = null
                )
            )
        }
    }

    fun renderRealHdMp4(
        track: SunoTrack,
        preset: HdResolutionPreset,
        styleLabel: String,
        fps: Int = 30,
        durationSeconds: Int = 4
    ) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    hdVideoTools = it.hdVideoTools.copy(
                        selectedTrack = track,
                        isRenderingMp4 = true,
                        renderError = null
                    )
                )
            }
            val result = kotlinx.coroutines.withContext(Dispatchers.Default) {
                AndroidHdVideoProcessor.renderRealHdMp4Visualizer(
                    context = getApplication(),
                    trackTitle = track.title,
                    artistHandle = track.artist,
                    styleLabel = styleLabel,
                    width = preset.width,
                    height = preset.height,
                    fps = fps,
                    durationSeconds = durationSeconds
                )
            }
            result.fold(
                onSuccess = { artifact ->
                    liveChainState.update {
                        it.copy(
                            hdVideoTools = it.hdVideoTools.copy(
                                isRenderingMp4 = false,
                                renderedMp4 = artifact,
                                renderError = null
                            ),
                            statusBanner = "Rendered ${artifact.width}x${artifact.height} MP4 (${artifact.fileSizeBytes / 1024} KB)"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            hdVideoTools = it.hdVideoTools.copy(
                                isRenderingMp4 = false,
                                renderError = err.localizedMessage ?: "Hardware H.264 encoder failed at ${preset.width}x${preset.height}. Try 1080p or 720p."
                            )
                        )
                    }
                }
            )
        }
    }

    fun inspectPickedVideoUri(uri: android.net.Uri) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    hdVideoTools = it.hdVideoTools.copy(
                        isInspectingVideo = true,
                        inspectError = null
                    )
                )
            }
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidHdVideoProcessor.inspectVideoUri(getApplication(), uri)
            }
            res.fold(
                onSuccess = { meta ->
                    liveChainState.update {
                        it.copy(
                            hdVideoTools = it.hdVideoTools.copy(
                                isInspectingVideo = false,
                                inspectedVideo = meta,
                                inspectError = null
                            ),
                            statusBanner = "Inspected ${meta.resolutionTier} (${meta.width}x${meta.height})"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            hdVideoTools = it.hdVideoTools.copy(
                                isInspectingVideo = false,
                                inspectError = err.localizedMessage ?: "Failed to inspect selected video."
                            )
                        )
                    }
                }
            )
        }
    }

    fun scanDeviceVideoCodecs() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(hdVideoTools = it.hdVideoTools.copy(isScanningCodecs = true))
            }
            val codecs = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidHdVideoProcessor.queryDeviceVideoCodecs()
            }
            liveChainState.update {
                it.copy(
                    hdVideoTools = it.hdVideoTools.copy(
                        isScanningCodecs = false,
                        deviceCodecs = codecs
                    ),
                    statusBanner = "Scanned ${codecs.size} hardware/software video codecs"
                )
            }
        }
    }

    fun generateHdStoryboardWithGemini(
        track: SunoTrack,
        preset: HdResolutionPreset,
        styleLabel: String,
        customNotes: String
    ) {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    hdVideoTools = it.hdVideoTools.copy(
                        selectedTrack = track,
                        isGeneratingStoryboard = true,
                        storyboardError = null
                    )
                )
            }
            val startMs = System.currentTimeMillis()
            val prompt = """
                You are the 4K Cinematography & Music Video Director for Garcia Holdings LLC / Anika Inc.
                Generate a high-definition music video production storyboard for:
                - Track Title: ${track.title}
                - Artist: ${track.artist} (ISRC ${AnikaConstants.ISRC_CODE})
                - Audio Duration: ${track.duration}
                - Musical Style: ${track.stylePrompt}
                - Target Mastering Format: ${preset.label} (${preset.width}x${preset.height})
                - Visual Preset: $styleLabel
                - Director Notes: ${customNotes.trim().ifEmpty { "Crisp cinema-grade 4K visual storytelling ready for Base 8453 IP anchoring" }}

                Return 4 to 6 timestamped scenes, camera & lens specification, color grade LUT, and lighting setup.
            """.trimIndent()

            try {
                val (rawJson, _) = GeminiFailoverHelper.streamText(
                    primary = hdStoryboardGeminiModel,
                    fallback = hdStoryboardFallbackModel,
                    prompt = prompt
                ) { _, _ -> }
                val elapsed = System.currentTimeMillis() - startMs
                if (rawJson.isBlank()) throw IllegalStateException("Gemini returned empty storyboard JSON.")
                val json = org.json.JSONObject(rawJson)
                val scenesArr = json.optJSONArray("scenes")
                val scenes = buildList {
                    if (scenesArr != null) {
                        for (i in 0 until scenesArr.length()) {
                            val obj = scenesArr.optJSONObject(i) ?: continue
                            add(
                                HdStoryboardScene(
                                    timestampRange = obj.optString("timestampRange", "00:00 - 00:30"),
                                    shotType = obj.optString("shotType", "Wide Establishing"),
                                    visualDirection = obj.optString("visualDirection", "")
                                )
                            )
                        }
                    }
                }
                val plan = HdStoryboardPlan(
                    trackTitle = track.title,
                    visualTheme = json.optString("visualTheme", styleLabel),
                    colorGradeLut = json.optString("colorGradeLut", "Rec.2020 Cinema LUT"),
                    cameraLensSpec = json.optString("cameraLensSpec", "${preset.width}x${preset.height} Anamorphic"),
                    lightingSetup = json.optString("lightingSetup", "High-contrast practical key + neon rim"),
                    scenes = scenes,
                    latencyMs = elapsed,
                    rawJson = rawJson
                )
                liveChainState.update {
                    it.copy(
                        hdVideoTools = it.hdVideoTools.copy(
                            isGeneratingStoryboard = false,
                            storyboardPlan = plan,
                            storyboardError = null
                        ),
                        statusBanner = "4K Storyboard generated for '${track.title}' (${elapsed}ms)"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                liveChainState.update {
                    it.copy(
                        hdVideoTools = it.hdVideoTools.copy(
                            isGeneratingStoryboard = false,
                            storyboardError = "Gemini 4K Director timed out after 60 seconds."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                liveChainState.update {
                    it.copy(
                        hdVideoTools = it.hdVideoTools.copy(
                            isGeneratingStoryboard = false,
                            storyboardError = e.localizedMessage ?: "Failed to generate 4K storyboard."
                        )
                    )
                }
            }
        }
    }

    fun scanInternalStorage() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    internalStorage = it.internalStorage.copy(
                        isScanning = true,
                        errorMessage = null
                    )
                )
            }
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { AndroidInternalStorageManager.scanInternalStorage(getApplication(), database) }
            }
            res.fold(
                onSuccess = { bundle ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                isScanning = false,
                                telemetry = bundle.telemetry,
                                files = bundle.entries,
                                vaultDocuments = bundle.vaultDocuments,
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                isScanning = false,
                                errorMessage = err.localizedMessage ?: "Failed to scan internal storage."
                            )
                        )
                    }
                }
            )
        }
    }

    fun saveDocumentToInternalVault(title: String, extension: String, content: String) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.writeVaultTextFile(
                    context = getApplication(),
                    title = title,
                    extension = extension,
                    content = content
                )
            }
            res.fold(
                onSuccess = { doc ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                statusMessage = "Saved '${doc.fileName}' (${InternalStorageToolsEngine.formatByteSize(doc.sizeBytes)}) to app-private vault.",
                                errorMessage = null
                            ),
                            statusBanner = "Saved ${doc.fileName} to Private Vault"
                        )
                    }
                    scanInternalStorage()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Failed to save vault document."
                            )
                        )
                    }
                }
            )
        }
    }

    fun importUriToInternalVault(uri: android.net.Uri) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.importDocumentIntoAppVault(getApplication(), uri)
            }
            res.fold(
                onSuccess = { doc ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                statusMessage = "Imported '${doc.fileName}' into app-private vault (SHA-256 ${doc.sha256Hex.take(14)}...).",
                                errorMessage = null
                            ),
                            statusBanner = "Imported ${doc.fileName} to Private Vault"
                        )
                    }
                    scanInternalStorage()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Failed to import file to private vault."
                            )
                        )
                    }
                }
            )
        }
    }

    fun previewInternalSandboxFile(entry: InternalFileEntry) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.readSandboxTextPreview(getApplication(), entry)
            }
            res.fold(
                onSuccess = { text ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                selectedPreviewName = entry.name,
                                selectedPreviewText = text,
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Unable to preview file."
                            )
                        )
                    }
                }
            )
        }
    }

    fun dismissInternalPreview() {
        liveChainState.update {
            it.copy(
                internalStorage = it.internalStorage.copy(
                    selectedPreviewName = null,
                    selectedPreviewText = null
                )
            )
        }
    }

    fun deleteSafeInternalFile(entry: InternalFileEntry) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.deleteSafeSandboxFile(getApplication(), entry)
            }
            res.fold(
                onSuccess = { deleted ->
                    val msg = if (deleted) "Deleted ${entry.name} (${InternalStorageToolsEngine.formatByteSize(entry.sizeBytes)})." else "Could not remove ${entry.name}."
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                statusMessage = msg,
                                errorMessage = null
                            ),
                            statusBanner = msg
                        )
                    }
                    scanInternalStorage()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Delete rejected."
                            )
                        )
                    }
                }
            )
        }
    }

    fun clearAppInternalCache() {
        viewModelScope.launch {
            val summary = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.clearAppCacheSafe(getApplication())
            }
            val formatted = InternalStorageToolsEngine.formatByteSize(summary.bytesReclaimed)
            val msg = "Cleared ${summary.filesRemoved} cached file(s), reclaiming $formatted."
            liveChainState.update {
                it.copy(
                    internalStorage = it.internalStorage.copy(
                        statusMessage = msg,
                        errorMessage = null
                    ),
                    statusBanner = msg
                )
            }
            scanInternalStorage()
        }
    }

    fun createInternalRoomBackup() {
        viewModelScope.launch {
            val current = uiState.value
            val backup = kotlinx.coroutines.withContext(Dispatchers.Default) {
                InternalStorageToolsEngine.buildRoomBackupSnapshot(
                    assets = current.assets,
                    transactions = current.transactions,
                    verificationLogs = current.verificationLogs,
                    rpcMetrics = current.rpcHealthMetrics,
                    phoneLogs = current.phoneLogs
                )
            }
            val savedFile = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AndroidInternalStorageManager.saveBackupFileLocally(getApplication(), backup.jsonPayload)
            }
            savedFile.fold(
                onSuccess = { file ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                lastBackupSnapshot = backup,
                                lastBackupFileName = file.name,
                                statusMessage = "Created Room backup '${file.name}' (${backup.assetsCount} assets, SHA-256 verified).",
                                errorMessage = null
                            ),
                            statusBanner = "Room SQLite backup saved: ${file.name}"
                        )
                    }
                    scanInternalStorage()
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Failed to persist backup file."
                            )
                        )
                    }
                }
            )
        }
    }

    fun verifyAndRestoreBackupFromUri(uri: android.net.Uri) {
        viewModelScope.launch {
            val rawRes = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    val appContext = getApplication<Application>()
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Unable to read selected backup file.")
                }
            }
            rawRes.fold(
                onSuccess = { rawJson ->
                    val parsed = InternalStorageToolsEngine.verifyAndParseBackupJson(rawJson)
                    parsed.fold(
                        onSuccess = { snapshot ->
                            val restoredCount = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                repository.restoreAssetsFromBackup(snapshot.parsedAssets)
                            }
                            val msg = "Verified SHA-256 backup (${snapshot.assetsCount} assets in snapshot, $restoredCount new asset(s) restored to Room)."
                            liveChainState.update {
                                it.copy(
                                    internalStorage = it.internalStorage.copy(
                                        lastBackupSnapshot = snapshot,
                                        statusMessage = msg,
                                        errorMessage = null
                                    ),
                                    statusBanner = msg
                                )
                            }
                            scanInternalStorage()
                        },
                        onFailure = { err ->
                            liveChainState.update {
                                it.copy(
                                    internalStorage = it.internalStorage.copy(
                                        errorMessage = err.localizedMessage ?: "Backup SHA-256 verification failed."
                                    )
                                )
                            }
                        }
                    )
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            internalStorage = it.internalStorage.copy(
                                errorMessage = err.localizedMessage ?: "Failed to read backup file."
                            )
                        )
                    }
                }
            )
        }
    }

    fun runChainStateReconciliation() {
        viewModelScope.launch {
            liveChainState.update {
                it.copy(
                    chainStateSync = it.chainStateSync.copy(
                        isReconciling = true,
                        errorMessage = null
                    )
                )
            }
            val current = uiState.value
            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    ChainStateSyncEngine.compareAssetState(
                        assets = current.assets,
                        garciaContract = current.chain.garciaContract,
                        chainId = 8453L
                    )
                }
            }
            res.fold(
                onSuccess = { report ->
                    liveChainState.update {
                        it.copy(
                            chainStateSync = it.chainStateSync.copy(
                                isReconciling = false,
                                syncReport = report,
                                errorMessage = null
                            ),
                            statusBanner = "Reconciled ${report.totalAssets} asset(s) with Base Mainnet (8453)"
                        )
                    }
                },
                onFailure = { err ->
                    liveChainState.update {
                        it.copy(
                            chainStateSync = it.chainStateSync.copy(
                                isReconciling = false,
                                errorMessage = err.localizedMessage ?: "Chain state reconciliation failed."
                            )
                        )
                    }
                }
            )
        }
    }

    fun selectChainSyncFilter(filter: String) {
        liveChainState.update {
            it.copy(
                chainStateSync = it.chainStateSync.copy(selectedFilter = filter)
            )
        }
    }

    // ==================== GARCIA SOUNDS AUDIO ENGINE ====================

    fun inspectGarciaAudioUri(uri: android.net.Uri) {
        viewModelScope.launch {
            _garciaSoundsState.update {
                it.copy(isInspecting = true, errorMessage = null, statusMessage = null)
            }
            val res = AndroidAudioConverter.inspectAudioUri(getApplication(), uri)
            res.fold(
                onSuccess = { meta ->
                    repository.logAuditEvent(
                        category = "AUDIO_ENGINE",
                        action = "IMPORT_AUDIO",
                        detail = "Loaded ${meta.displayName} (${meta.sourceSampleRateHz} Hz, ${meta.sourceChannels}ch)"
                    )
                    _garciaSoundsState.update {
                        it.copy(
                            isInspecting = false,
                            selectedMetadata = meta,
                            statusMessage = "Loaded ${meta.displayName} locally via Android SAF."
                        )
                    }
                },
                onFailure = { err ->
                    _garciaSoundsState.update {
                        it.copy(
                            isInspecting = false,
                            errorMessage = err.localizedMessage ?: "Failed to inspect selected audio file."
                        )
                    }
                }
            )
        }
    }

    fun selectGarciaSampleRate(rate: AudioTargetSampleRate) {
        _garciaSoundsState.update {
            it.copy(config = it.config.copy(targetSampleRate = rate), errorMessage = null)
        }
    }

    fun selectGarciaChannels(channels: AudioTargetChannels) {
        _garciaSoundsState.update {
            it.copy(config = it.config.copy(targetChannels = channels), errorMessage = null)
        }
    }

    fun startGarciaWavConversion() {
        val current = _garciaSoundsState.value
        val meta = current.selectedMetadata ?: return
        val uri = runCatching { android.net.Uri.parse(meta.uriString) }.getOrNull() ?: return
        garciaConversionJob?.cancel()
        garciaConversionJob = viewModelScope.launch {
            _garciaSoundsState.update {
                it.copy(
                    isConverting = true,
                    progressPercent = 2,
                    progressStage = "Starting MediaCodec decoder...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val result = AndroidAudioConverter.convertAudioUriToWav(
                context = getApplication(),
                sourceUri = uri,
                metadata = meta,
                config = current.config
            ) { pct, stage ->
                _garciaSoundsState.update {
                    it.copy(progressPercent = pct, progressStage = stage)
                }
            }
            result.fold(
                onSuccess = { exported ->
                    val refreshed = AndroidAudioConverter.listLocalWavExports(getApplication())
                    repository.logAuditEvent(
                        category = "AUDIO_ENGINE",
                        action = "ENCODE_WAV",
                        detail = "Exported ${exported.outputFileName} (${exported.sampleRateHz} Hz, ${exported.channels}ch, ${exported.fileSizeBytes} B)"
                    )
                    _garciaSoundsState.update {
                        it.copy(
                            isConverting = false,
                            progressPercent = 100,
                            lastResult = exported,
                            localExports = refreshed,
                            statusMessage = "Saved ${exported.outputFileName} locally."
                        )
                    }
                    liveChainState.update {
                        it.copy(statusBanner = "Garcia Sounds WAV ready: ${exported.outputFileName}")
                    }
                },
                onFailure = { err ->
                    _garciaSoundsState.update {
                        it.copy(
                            isConverting = false,
                            errorMessage = err.localizedMessage ?: "Audio conversion failed."
                        )
                    }
                }
            )
        }
    }

    fun cancelGarciaWavConversion() {
        garciaConversionJob?.cancel()
        garciaConversionJob = null
        _garciaSoundsState.update {
            it.copy(
                isConverting = false,
                progressPercent = 0,
                progressStage = "",
                statusMessage = "Conversion cancelled; partial file cleaned up."
            )
        }
    }

    fun refreshGarciaExports() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = AndroidAudioConverter.listLocalWavExports(getApplication())
            _garciaSoundsState.update { it.copy(localExports = list) }
        }
    }

    fun exportGarciaWavToSafUri(exportPath: String, targetUri: android.net.Uri) {
        viewModelScope.launch {
            val res = AndroidAudioConverter.copyExportToSafUri(getApplication(), exportPath, targetUri)
            res.fold(
                onSuccess = { bytes ->
                    repository.logAuditEvent(
                        category = "AUDIO_ENGINE",
                        action = "SAF_EXPORT_WAV",
                        detail = "Copied $bytes bytes to user-selected SAF destination."
                    )
                    liveChainState.update {
                        it.copy(statusBanner = "Exported WAV master ($bytes bytes) via system Save-As.")
                    }
                },
                onFailure = { err ->
                    _garciaSoundsState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to export WAV file.")
                    }
                }
            )
        }
    }

    fun deleteGarciaExport(exportPath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AndroidAudioConverter.deleteLocalWavExport(exportPath)
            val list = AndroidAudioConverter.listLocalWavExports(getApplication())
            _garciaSoundsState.update {
                it.copy(localExports = list, statusMessage = "Deleted local WAV export.")
            }
        }
    }

    // ==================== GEMINI AI STUDIO & PROJECTS ====================

    fun selectAiStudioMode(mode: AiStudioMode) {
        _aiStudioState.update { it.copy(selectedMode = mode, errorMessage = null) }
    }

    fun updateAiStudioPrompt(prompt: String) {
        _aiStudioState.update { it.copy(promptInput = prompt, errorMessage = null) }
    }

    fun sendAiStudioPrompt() {
        val state = _aiStudioState.value
        val rawPrompt = state.promptInput.trim()
        if (rawPrompt.isEmpty() || state.isGenerating) return

        val activeProject = workspaceProjects.value.firstOrNull { it.id == state.activeProjectId }
            ?: workspaceProjects.value.firstOrNull()
        val devNet = _baseDevState.value.activeNetwork.networkName
        val contextualPrompt = AiStudioEngine.buildContextualPrompt(
            mode = state.selectedMode,
            userPrompt = rawPrompt,
            activeProjectName = activeProject?.name,
            activeNetworkLabel = devNet,
            assetCount = uiState.value.assets.size,
            wavExportCount = _garciaSoundsState.value.localExports.size
        )

        viewModelScope.launch {
            _aiStudioState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    errorMessage = null
                )
            }
            try {
                val historyContents = repository.getAiChatHistoryChronological()
                    .takeLast(12)
                    .map { GeminiFailoverHelper.buildChatContent(it.role, it.content) }

                repository.saveAiChatMessage(
                    modeId = state.selectedMode.id,
                    modeLabel = state.selectedMode.label,
                    role = "user",
                    content = rawPrompt,
                    modelUsed = "operator"
                )
                _aiStudioState.update { it.copy(promptInput = "") }

                val (fullReply, modelUsed) = GeminiFailoverHelper.streamChatTurn(
                    primary = geminiModel,
                    fallback = geminiFallbackModel,
                    history = historyContents,
                    userPrompt = contextualPrompt
                ) { partial, activeModel ->
                    _aiStudioState.update {
                        it.copy(
                            streamingText = partial,
                            activeModelLabel = activeModel
                        )
                    }
                }

                if (fullReply.isBlank()) {
                    _aiStudioState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = "Gemini returned an empty response."
                        )
                    }
                    return@launch
                }

                repository.saveAiChatMessage(
                    modeId = state.selectedMode.id,
                    modeLabel = state.selectedMode.label,
                    role = "model",
                    content = fullReply,
                    modelUsed = modelUsed
                )
                repository.logAuditEvent(
                    category = "AI_STUDIO",
                    action = state.selectedMode.id.uppercase(),
                    detail = "Prompt (${rawPrompt.take(60)}) answered via $modelUsed"
                )
                _aiStudioState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        activeModelLabel = modelUsed,
                        errorMessage = null
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AnikaViewModel", "AI Studio Gemini timed out", e)
                _aiStudioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Gemini request timed out after primary/fallback window. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AnikaViewModel", "AI Studio Gemini failed", e)
                repository.logAuditEvent(
                    category = "AI_STUDIO",
                    action = "ERROR",
                    detail = e.localizedMessage ?: "Gemini failure",
                    severity = "ERROR"
                )
                _aiStudioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Failed to query Firebase AI Logic."
                    )
                }
            }
        }
    }

    fun clearAiChatHistory() {
        viewModelScope.launch {
            repository.clearAiChatHistory()
            _aiStudioState.update { it.copy(streamingText = "", errorMessage = null) }
        }
    }

    fun createWorkspaceProject(name: String, moduleType: String, targetNetwork: String, notes: String) {
        viewModelScope.launch {
            val id = repository.saveWorkspaceProject(name, moduleType, targetNetwork, notes)
            _aiStudioState.update { it.copy(activeProjectId = id) }
            repository.logAuditEvent(
                category = "WORKSPACE",
                action = "CREATE_PROJECT",
                detail = "Created project '$name' ($moduleType / $targetNetwork)"
            )
            liveChainState.update { it.copy(statusBanner = "Created workspace project: $name") }
        }
    }

    fun selectWorkspaceProject(id: Long?) {
        _aiStudioState.update { it.copy(activeProjectId = id) }
    }

    fun deleteWorkspaceProject(id: Long) {
        viewModelScope.launch {
            repository.deleteWorkspaceProject(id)
        }
    }

    // ==================== BASE SEPOLIA (84532) / MAINNET (8453) DEV WORKSPACE ====================

    fun selectBaseDevNetwork(network: BaseNetworkEnvironment) {
        _baseDevState.update {
            it.copy(
                activeNetwork = network,
                networkStatus = null,
                networkError = null,
                deploymentPlan = null
            )
        }
        refreshBaseDevNetworkStatus()
    }

    fun refreshBaseDevNetworkStatus() {
        val net = _baseDevState.value.activeNetwork
        viewModelScope.launch {
            _baseDevState.update { it.copy(isRefreshingNetwork = true, networkError = null) }
            repository.fetchNetworkStatus(net).fold(
                onSuccess = { snap ->
                    _baseDevState.update {
                        it.copy(isRefreshingNetwork = false, networkStatus = snap, networkError = null)
                    }
                },
                onFailure = { err ->
                    _baseDevState.update {
                        it.copy(
                            isRefreshingNetwork = false,
                            networkError = err.localizedMessage ?: "Failed to reach ${net.networkName} RPC."
                        )
                    }
                }
            )
        }
    }

    fun updateInspectContractAddress(addr: String) {
        _baseDevState.update { it.copy(contractAddressInput = addr, inspectionError = null) }
    }

    fun inspectBaseDevContract() {
        val net = _baseDevState.value.activeNetwork
        val addr = _baseDevState.value.contractAddressInput.trim()
        if (!SdkAccountMatcher.isValidEvmAddress(addr)) {
            _baseDevState.update { it.copy(inspectionError = "Enter a valid 42-char 0x contract address.") }
            return
        }
        viewModelScope.launch {
            _baseDevState.update { it.copy(isInspectingContract = true, inspectionError = null) }
            repository.inspectContractOnNetwork(net, addr).fold(
                onSuccess = { res ->
                    _baseDevState.update {
                        it.copy(isInspectingContract = false, contractInspection = res)
                    }
                },
                onFailure = { err ->
                    _baseDevState.update {
                        it.copy(
                            isInspectingContract = false,
                            inspectionError = err.localizedMessage ?: "Contract inspection failed."
                        )
                    }
                }
            )
        }
    }

    fun updateReadCallFields(target: String, sig: String, args: String) {
        _baseDevState.update {
            it.copy(
                readCallTargetAddress = target,
                readCallFunctionSig = sig,
                readCallArgsCsv = args,
                readCallError = null
            )
        }
    }

    fun runBaseDevReadCall() {
        val st = _baseDevState.value
        val target = st.readCallTargetAddress.trim()
        if (!SdkAccountMatcher.isValidEvmAddress(target)) {
            _baseDevState.update { it.copy(readCallError = "Target address must be a valid 42-char 0x address.") }
            return
        }
        val encoded = AbiCalldataTool.encodeFunctionCall(st.readCallFunctionSig, st.readCallArgsCsv)
        if (encoded.isFailure) {
            _baseDevState.update {
                it.copy(readCallError = encoded.exceptionOrNull()?.message ?: "Invalid ABI signature/args.")
            }
            return
        }
        viewModelScope.launch {
            _baseDevState.update { it.copy(isRunningReadCall = true, readCallError = null, readCallResultHex = null) }
            repository.executeEthCallOnNetwork(
                network = st.activeNetwork,
                toAddress = target,
                dataHex = encoded.getOrThrow().calldataHex,
                fromAddress = liveChainState.value.activeWalletAddress
            ).fold(
                onSuccess = { (hex, endpoint) ->
                    _baseDevState.update {
                        it.copy(
                            isRunningReadCall = false,
                            readCallResultHex = "$hex\n(via $endpoint)"
                        )
                    }
                },
                onFailure = { err ->
                    _baseDevState.update {
                        it.copy(
                            isRunningReadCall = false,
                            readCallError = err.localizedMessage ?: "eth_call failed."
                        )
                    }
                }
            )
        }
    }

    fun loadSolidityTemplate(templateId: String) {
        val tpl = BaseDevWorkspaceEngine.TEMPLATES.firstOrNull { it.id == templateId } ?: return
        updateSolidityEditor(tpl.name, tpl.sourceCode, tpl.abiJson)
    }

    fun updateSolidityEditor(name: String, source: String, abi: String) {
        val report = BaseDevWorkspaceEngine.analyzeSoliditySource(source)
        val parsedAbi = BaseDevWorkspaceEngine.parseAbiJson(abi)
        _baseDevState.update {
            it.copy(
                editorContractName = name,
                editorSourceCode = source,
                editorAbiJson = abi,
                analysisReport = report,
                parsedAbiFunctions = parsedAbi.getOrDefault(emptyList()),
                abiParseError = parsedAbi.exceptionOrNull()?.message
            )
        }
    }

    fun saveSolidityContractDraft() {
        val st = _baseDevState.value
        viewModelScope.launch {
            repository.saveSolidityContractDraft(
                name = st.editorContractName.ifBlank { "UntitledContract" },
                chainId = st.activeNetwork.chainId,
                sourceCode = st.editorSourceCode,
                abiJson = st.editorAbiJson
            )
            repository.logAuditEvent(
                category = "BASE_DEV",
                action = "SAVE_SOLIDITY",
                detail = "Saved '${st.editorContractName}' for Chain ${st.activeNetwork.chainId}"
            )
            liveChainState.update { it.copy(statusBanner = "Saved Solidity contract draft '${st.editorContractName}'") }
        }
    }

    fun loadSavedSolidityContract(entity: SolidityContractEntity) {
        val targetNet = BaseNetworkEnvironment.entries.firstOrNull { it.chainId == entity.networkChainId }
            ?: BaseNetworkEnvironment.BASE_SEPOLIA
        _baseDevState.update { it.copy(activeNetwork = targetNet) }
        updateSolidityEditor(entity.name, entity.sourceCode, entity.abiJson)
    }

    fun deleteSavedSolidityContract(id: Long) {
        viewModelScope.launch {
            repository.deleteSolidityContractDraft(id)
        }
    }

    fun updateDeployBytecodeHex(hex: String) {
        _baseDevState.update { it.copy(bytecodeHexInput = hex, deploymentError = null, deploymentPlan = null) }
    }

    fun prepareBaseDeploymentPlan(humanApproved: Boolean) {
        val st = _baseDevState.value
        viewModelScope.launch {
            _baseDevState.update { it.copy(isEstimatingDeploy = true, deploymentError = null, deploymentPlan = null) }
            val gasPair = repository.estimateDeployGasOnNetwork(
                network = st.activeNetwork,
                bytecodeHex = st.bytecodeHexInput,
                fromAddress = liveChainState.value.activeWalletAddress
            ).getOrElse { 450_000L to BigDecimal("0.015") }

            val estGas = gasPair.first
            val gasGwei = gasPair.second
            val costEth = BigDecimal.valueOf(estGas)
                .multiply(gasGwei)
                .divide(BigDecimal.TEN.pow(9), 8, java.math.RoundingMode.HALF_UP)

            val planRes = BaseDevWorkspaceEngine.validateDeploymentPreflight(
                network = st.activeNetwork,
                contractName = st.editorContractName,
                bytecodeHex = st.bytecodeHexInput,
                abiJson = st.editorAbiJson,
                estimatedGas = estGas,
                gasPriceGwei = gasGwei.toPlainString(),
                estimatedCostEth = costEth.toPlainString(),
                humanApproved = humanApproved
            )
            planRes.fold(
                onSuccess = { plan ->
                    repository.logAuditEvent(
                        category = "BASE_DEV",
                        action = "APPROVE_PLAN",
                        detail = "Prepared ${plan.contractName} deploy plan on ${plan.network.shortLabel}"
                    )
                    _baseDevState.update {
                        it.copy(isEstimatingDeploy = false, deploymentPlan = plan, deploymentError = null)
                    }
                },
                onFailure = { err ->
                    _baseDevState.update {
                        it.copy(
                            isEstimatingDeploy = false,
                            deploymentError = err.message ?: "Deployment preflight validation failed."
                        )
                    }
                }
            )
        }
    }

    fun executeApprovedBaseDeployment() {
        val st = _baseDevState.value
        val plan = st.deploymentPlan ?: return
        if (!plan.humanApproved) {
            _baseDevState.update { it.copy(deploymentError = "Human confirmation is required.") }
            return
        }
        viewModelScope.launch {
            if (walletManager.getActiveAddress() != null && !plan.network.isTestnet) {
                val deployRes = walletManager.deploySmartContract(st.bytecodeHexInput)
                deployRes.fold(
                    onSuccess = { (txHash, addr) ->
                        repository.captureTransactionAndPoll(
                            sendTimeTxHash = txHash,
                            coinbaseTxId = null,
                            targetAddress = addr,
                            assetId = null,
                            note = "Deployed ${plan.contractName} on ${plan.network.shortLabel}",
                            pollingScope = viewModelScope
                        )
                        repository.logAuditEvent(
                            category = "BASE_DEV",
                            action = "DEPLOY_BROADCAST",
                            detail = "Broadcasted ${plan.contractName} ($txHash)"
                        )
                        liveChainState.update { it.copy(statusBanner = "Broadcasted ${plan.contractName} tx: ${txHash.take(14)}...") }
                    },
                    onFailure = { err ->
                        _baseDevState.update { it.copy(deploymentError = err.localizedMessage ?: "Deployment broadcast failed.") }
                    }
                )
            } else {
                repository.logAuditEvent(
                    category = "BASE_DEV",
                    action = "TESTNET_WORKFLOW_APPROVED",
                    detail = "Approved ${plan.contractName} (${plan.bytecodeBytes} B) for ${plan.network.networkName} (Chain ${plan.network.chainId}). Awaiting external wallet signature."
                )
                liveChainState.update {
                    it.copy(statusBanner = "Approved ${plan.network.shortLabel} deployment plan for ${plan.contractName}. Load signer or external wallet to sign.")
                }
            }
        }
    }

    fun clearLocalAuditLogs() {
        viewModelScope.launch {
            repository.clearAuditLogs()
        }
    }

    // ==================== STUDIO WORKBENCH (NEW TOOLS) ====================

    fun selectLiquidatorClass(assetClass: IpLiquidatorAssetClass) {
        _workbenchState.update {
            it.copy(selectedClass = assetClass, valuationError = null)
        }
    }

    fun calculateLiquidatorValuation(
        trailingRoyalties: String,
        streams: String,
        monthlyRevenue: String,
        spotPrice: String,
        quantity: String,
        ownerEstimate: String
    ) {
        val st = _workbenchState.value
        val res = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = st.selectedClass,
            trailingRoyaltiesUsd = trailingRoyalties.toDoubleOrNull() ?: 0.0,
            streamCount = streams.toLongOrNull() ?: 0L,
            monthlySoftwareRevenueUsd = monthlyRevenue.toDoubleOrNull() ?: 0.0,
            cryptoSpotPriceUsd = spotPrice.toDoubleOrNull() ?: 0.0,
            cryptoQuantity = quantity.toDoubleOrNull() ?: 0.0,
            ownerEstimateUsd = ownerEstimate.toDoubleOrNull() ?: 0.0
        )
        res.fold(
            onSuccess = { out ->
                _workbenchState.update { it.copy(valuationResult = out, valuationError = null) }
            },
            onFailure = { err ->
                _workbenchState.update { it.copy(valuationError = err.message ?: "Invalid valuation input.") }
            }
        )
    }

    fun createLiquidatorGoal(name: String, targetUsdRaw: String) {
        val cleanName = name.trim()
        val target = targetUsdRaw.toDoubleOrNull() ?: 0.0
        if (cleanName.isEmpty() || target <= 0.0) {
            _workbenchState.update {
                it.copy(liquidatorError = "Goal name and positive target USD are required.")
            }
            return
        }
        val goal = LiquidatorGoal(
            id = "goal-${System.currentTimeMillis()}",
            name = cleanName,
            targetUsd = target
        )
        _workbenchState.update {
            it.copy(
                goals = listOf(goal) + it.goals,
                liquidatorMessage = "Created goal '${goal.name}'.",
                liquidatorError = null
            )
        }
    }

    fun recordLiquidatorPledge(asset: AssetEntity, goal: LiquidatorGoal, amountUsdRaw: String) {
        val amount = amountUsdRaw.toDoubleOrNull() ?: 0.0
        val cls = StudioWorkbenchEngine.inferAssetClass(asset.category)
        val res = StudioWorkbenchEngine.validateAndCreatePledge(
            assetId = asset.id,
            assetTitle = asset.title,
            assetValuationUsd = asset.valuationUsd,
            assetClass = cls,
            goal = goal,
            amountUsd = amount,
            existingPledges = _workbenchState.value.pledges
        )
        res.fold(
            onSuccess = { pledge ->
                _workbenchState.update {
                    it.copy(
                        pledges = listOf(pledge) + it.pledges,
                        liquidatorMessage = "Pledged $${String.format(java.util.Locale.US, "%.2f", pledge.amountUsd)} from ${asset.tokenSymbol} toward ${goal.name}.",
                        liquidatorError = null
                    )
                }
            },
            onFailure = { err ->
                _workbenchState.update {
                    it.copy(liquidatorError = err.message ?: "Pledge rejected.", liquidatorMessage = null)
                }
            }
        )
    }

    fun recordLiquidatorTokenization(asset: AssetEntity, networkLabel: String, tokenId: String, txHash: String) {
        val cleanToken = tokenId.trim().ifBlank { "1" }
        val cleanTx = txHash.trim().ifBlank { "0x" }
        val rec = TokenizationMetadataRecord(
            id = "tok-${System.currentTimeMillis()}",
            assetId = asset.id,
            assetTitle = asset.title,
            networkLabel = networkLabel,
            tokenId = cleanToken,
            txHash = cleanTx
        )
        _workbenchState.update {
            it.copy(
                tokenizationRecords = listOf(rec) + it.tokenizationRecords,
                liquidatorMessage = "Recorded metadata for ${asset.tokenSymbol} #$cleanToken (not-verified-by-app).",
                liquidatorError = null
            )
        }
    }

    fun resetLiquidatorSession() {
        _workbenchState.update {
            it.copy(
                goals = emptyList(),
                pledges = emptyList(),
                tokenizationRecords = emptyList(),
                liquidatorMessage = "Cleared workbench goals, pledges, and tokenization metadata.",
                liquidatorError = null
            )
        }
    }

    // ==================== IP-LIQUIDATOR CONNECTOR & 1,000-SONG BULK IMPORT ====================

    fun updateIpLiquidatorConnectorAddress(address: String) {
        val clean = address.trim()
        if (clean.isNotEmpty() && !AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(clean)) {
            _workbenchState.update { st ->
                st.copy(
                    connector = st.connector.copy(
                        errorMessage = "Invalid contract address. Expected 42-char 0x hex address on Base Mainnet.",
                        statusMessage = null
                    )
                )
            }
            return
        }
        _workbenchState.update { st ->
            st.copy(
                connector = st.connector.copy(
                    connectorContractAddress = clean,
                    statusMessage = if (clean.isEmpty()) {
                        "Cleared connector address (ready for Foundry deployment)."
                    } else {
                        "Bound AnikaIPLiquidatorConnector at $clean on Base 8453."
                    },
                    errorMessage = null
                )
            )
        }
    }

    fun selectIpLiquidatorCurrency(currency: LoanCurrency) {
        _workbenchState.update { st ->
            st.copy(connector = st.connector.copy(selectedCurrency = currency, errorMessage = null))
        }
    }

    fun verifyAssetOnBaseCatalog(asset: AssetEntity) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val recordId = resolveAssetRecordId(asset)
            val wallet = uiState.value.chain.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val network = _baseDevState.value.activeNetwork
            val useConnector = AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(st.connectorContractAddress)
            val target = if (useConnector) st.connectorContractAddress else st.catalogContractAddress
            val callDataResult = if (useConnector) {
                AnikaIpLiquidatorConnectorEngine.encodeIsCollateralEligibleCall(recordId, wallet)
            } else {
                Result.success(AnikaIpLiquidatorConnectorEngine.encodeCatalogRecordsCall(recordId))
            }
            val calldata = callDataResult.getOrElse { err ->
                _workbenchState.update { cur ->
                    cur.copy(connector = cur.connector.copy(errorMessage = err.message, isVerifyingOnChain = false))
                }
                return@launch
            }
            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        isVerifyingOnChain = true,
                        errorMessage = null,
                        lastEncodedCalldata = calldata,
                        lastEncodedAction = if (useConnector) "isCollateralEligible(bytes32,address)" else "AnikaIPCatalog.records(bytes32)",
                        lastEip681Uri = null
                    )
                )
            }
            repository.executeEthCallOnNetwork(
                network = network,
                toAddress = target,
                dataHex = calldata,
                fromAddress = wallet
            ).fold(
                onSuccess = { (rawHex, endpoint) ->
                    val nonZero = rawHex.removePrefix("0x").any { it != '0' }
                    val msg = if (nonZero) {
                        "RPC OK ($endpoint · chain ${network.chainId}): non-empty response (${rawHex.take(42)}…)"
                    } else {
                        "RPC OK ($endpoint · chain ${network.chainId}): recordId not yet registered on ${target.take(10)}… (empty bytes)."
                    }
                    val audit = LoanAuditEvent(
                        id = "rpc-${System.currentTimeMillis()}",
                        recordId = recordId,
                        assetTitle = asset.title,
                        eventType = "RPC_VERIFY",
                        currency = st.selectedCurrency,
                        amountDisplay = if (nonZero) "ON-CHAIN DATA" else "UNREGISTERED",
                        amountUsd = 0.0,
                        remainingDebtUsd = 0.0,
                        detail = "eth_call -> ${target.take(12)}…"
                    )
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                isVerifyingOnChain = false,
                                onChainVerificationResult = msg,
                                auditEvents = listOf(audit) + cur.connector.auditEvents
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                isVerifyingOnChain = false,
                                onChainVerificationResult = "RPC call returned: ${err.localizedMessage ?: "unreachable"} (calldata ready above)."
                            )
                        )
                    }
                }
            )
        }
    }

    fun lockConnectorCollateral(asset: AssetEntity, valuationUsdRaw: String, txHashRaw: String) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val valuationUsd = valuationUsdRaw.toDoubleOrNull() ?: asset.valuationUsd
            val recordId = resolveAssetRecordId(asset)
            val audioHash = AnikaIpLiquidatorConnectorEngine.normalizeBytes32(asset.sha256Digest.ifBlank { asset.title })
            val owner = uiState.value.chain.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val cleanTx = txHashRaw.trim()
            val hasConfirmedOnChainProof =
                AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(st.connectorContractAddress) &&
                    TxHashValidator.isValidBaseTxHash(cleanTx)

            val positionRes = if (hasConfirmedOnChainProof) {
                AnikaIpLiquidatorConnectorEngine.lockPosition(
                    existingPositions = st.positions,
                    recordId = recordId,
                    assetTitle = asset.title,
                    assetRowId = asset.id,
                    audioHash = audioHash,
                    ownerAddress = owner,
                    valuationUsd = valuationUsd,
                    currency = st.selectedCurrency,
                    ethUsdPrice = st.ethUsdPrice,
                    txHash = cleanTx
                )
            } else {
                AnikaIpLiquidatorConnectorEngine.registerUnlockedCollateral(
                    existingPositions = st.positions,
                    recordId = recordId,
                    assetTitle = asset.title,
                    assetRowId = asset.id,
                    audioHash = audioHash,
                    ownerAddress = owner,
                    valuationUsd = valuationUsd,
                    currency = st.selectedCurrency,
                    ethUsdPrice = st.ethUsdPrice,
                    txHash = cleanTx.ifBlank { null }
                )
            }
            positionRes.fold(
                onSuccess = { pos ->
                    val calldata = AnikaIpLiquidatorConnectorEngine.encodeVerifyAndLockIp(recordId, pos.valuationWei).getOrNull()
                    val target = st.connectorContractAddress.ifBlank { st.catalogContractAddress }
                    val eip681 = calldata?.let {
                        AnikaIpLiquidatorConnectorEngine.buildEip681Uri(target, it, chainId = _baseDevState.value.activeNetwork.chainId)
                    }
                    val actionCode = if (pos.isLocked) "LOCK" else "EVALUATE"
                    val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal(actionCode, pos, pos.valuationUsd)
                    repository.postDoubleEntryJournal(plan)

                    val ev = LoanAuditEvent(
                        id = "eval-${System.currentTimeMillis()}",
                        recordId = pos.recordId,
                        assetTitle = pos.assetTitle,
                        eventType = actionCode,
                        currency = pos.currency,
                        amountDisplay = "$${String.format(java.util.Locale.US, "%.2f", pos.valuationUsd)}",
                        amountUsd = pos.valuationUsd,
                        remainingDebtUsd = pos.loanDrawnUsd,
                        txHash = pos.onChainTxHash,
                        detail = if (pos.isLocked) {
                            "Verified on-chain collateral lock · DR 1410 / CR 1400 · Max 50% LTV $${String.format(java.util.Locale.US, "%.2f", AnikaIpLiquidatorConnectorEngine.computeLoanToValueLimit(pos.valuationUsd))}"
                        } else {
                            "UNLOCKED · AVAILABLE (no auto-lock) · Max 50% LTV $${String.format(java.util.Locale.US, "%.2f", AnikaIpLiquidatorConnectorEngine.computeLoanToValueLimit(pos.valuationUsd))} · Calldata staged for optional owner signature"
                        }
                    )
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                positions = listOf(pos) + cur.connector.positions.filterNot { it.recordId.equals(pos.recordId, ignoreCase = true) },
                                auditEvents = listOf(ev) + cur.connector.auditEvents,
                                lastEncodedCalldata = calldata,
                                lastEncodedAction = "verifyAndLockIP(bytes32,uint256)",
                                lastEip681Uri = eip681,
                                statusMessage = if (pos.isLocked) {
                                    "Recorded verified on-chain lock for '${pos.assetTitle}' (${pos.currency.symbol}) & posted journal (${plan.referenceCode})."
                                } else {
                                    "Evaluated '${pos.assetTitle}' as UNLOCKED · AVAILABLE (${pos.currency.symbol}) with zero off-chain lock; EIP-681 calldata staged (${plan.referenceCode})."
                                },
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _workbenchState.update { cur ->
                        cur.copy(connector = cur.connector.copy(errorMessage = err.message, statusMessage = null))
                    }
                }
            )
        }
    }

    fun drawConnectorLoan(recordId: String, amountUsdRaw: String) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val pos = st.positions.firstOrNull { it.recordId.equals(recordId, ignoreCase = true) } ?: return@launch
            val amountUsd = amountUsdRaw.toDoubleOrNull() ?: 0.0
            AnikaIpLiquidatorConnectorEngine.drawLoan(pos, amountUsd, st.ethUsdPrice).fold(
                onSuccess = { updated ->
                    val drawWei = AnikaIpLiquidatorConnectorEngine.usdToWei(amountUsd, st.ethUsdPrice)
                    val calldata = AnikaIpLiquidatorConnectorEngine.encodeDrawLoan(recordId, drawWei).getOrNull()
                    val target = st.connectorContractAddress.ifBlank { st.catalogContractAddress }
                    val eip681 = calldata?.let {
                        AnikaIpLiquidatorConnectorEngine.buildEip681Uri(target, it, chainId = _baseDevState.value.activeNetwork.chainId)
                    }
                    val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal("DRAW", updated, amountUsd)
                    repository.postDoubleEntryJournal(plan)

                    val ev = LoanAuditEvent(
                        id = "draw-${System.currentTimeMillis()}",
                        recordId = updated.recordId,
                        assetTitle = updated.assetTitle,
                        eventType = "DRAW",
                        currency = updated.currency,
                        amountDisplay = "$${String.format(java.util.Locale.US, "%.2f", amountUsd)} ${updated.currency.symbol}",
                        amountUsd = amountUsd,
                        remainingDebtUsd = updated.loanDrawnUsd,
                        detail = "90d term + 14d grace · Journal ${plan.referenceCode}"
                    )
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                positions = cur.connector.positions.map { if (it.recordId.equals(recordId, ignoreCase = true)) updated else it },
                                auditEvents = listOf(ev) + cur.connector.auditEvents,
                                lastEncodedCalldata = calldata,
                                lastEncodedAction = "drawLoan(bytes32,uint256)",
                                lastEip681Uri = eip681,
                                statusMessage = "Recorded $${String.format(java.util.Locale.US, "%.2f", amountUsd)} ${updated.currency.symbol} loan drawdown & balanced journal.",
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _workbenchState.update { cur ->
                        cur.copy(connector = cur.connector.copy(errorMessage = err.message, statusMessage = null))
                    }
                }
            )
        }
    }

    fun repayConnectorLoan(recordId: String, amountUsdRaw: String) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val pos = st.positions.firstOrNull { it.recordId.equals(recordId, ignoreCase = true) } ?: return@launch
            val paymentUsd = amountUsdRaw.toDoubleOrNull() ?: 0.0
            AnikaIpLiquidatorConnectorEngine.repayLoan(pos, paymentUsd, st.ethUsdPrice).fold(
                onSuccess = { (updated, refundUsd) ->
                    val appliedUsd = (paymentUsd - refundUsd).coerceAtLeast(0.0)
                    val payWei = AnikaIpLiquidatorConnectorEngine.usdToWei(appliedUsd, st.ethUsdPrice)
                    val calldata = AnikaIpLiquidatorConnectorEngine.encodeRepayLoan(recordId)
                    val target = st.connectorContractAddress.ifBlank { st.catalogContractAddress }
                    val eip681 = AnikaIpLiquidatorConnectorEngine.buildEip681Uri(
                        targetContract = target,
                        calldataHex = calldata,
                        valueWei = if (updated.currency == LoanCurrency.ETH) payWei else java.math.BigInteger.ZERO,
                        chainId = _baseDevState.value.activeNetwork.chainId
                    )
                    val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal("REPAY", updated, appliedUsd)
                    repository.postDoubleEntryJournal(plan)

                    val refundNote = if (refundUsd > 0.004) " (refunded $${String.format(java.util.Locale.US, "%.2f", refundUsd)})" else ""
                    val ev = LoanAuditEvent(
                        id = "repay-${System.currentTimeMillis()}",
                        recordId = updated.recordId,
                        assetTitle = updated.assetTitle,
                        eventType = "REPAY",
                        currency = updated.currency,
                        amountDisplay = "$${String.format(java.util.Locale.US, "%.2f", appliedUsd)} ${updated.currency.symbol}",
                        amountUsd = appliedUsd,
                        remainingDebtUsd = updated.loanDrawnUsd,
                        detail = "Rem debt $${String.format(java.util.Locale.US, "%.2f", updated.loanDrawnUsd)}$refundNote"
                    )
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                positions = cur.connector.positions.map { if (it.recordId.equals(recordId, ignoreCase = true)) updated else it },
                                auditEvents = listOf(ev) + cur.connector.auditEvents,
                                lastEncodedCalldata = calldata,
                                lastEncodedAction = "repayLoan(bytes32)",
                                lastEip681Uri = eip681,
                                statusMessage = "Applied $${String.format(java.util.Locale.US, "%.2f", appliedUsd)} repayment$refundNote. Remaining debt: $${String.format(java.util.Locale.US, "%.2f", updated.loanDrawnUsd)}.",
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _workbenchState.update { cur ->
                        cur.copy(connector = cur.connector.copy(errorMessage = err.message, statusMessage = null))
                    }
                }
            )
        }
    }

    fun releaseConnectorCollateral(recordId: String) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val pos = st.positions.firstOrNull { it.recordId.equals(recordId, ignoreCase = true) } ?: return@launch
            if (pos.loanDrawnUsd > 0.004 || pos.loanDrawnWei > java.math.BigInteger.ZERO) {
                _workbenchState.update { cur ->
                    cur.copy(
                        connector = cur.connector.copy(
                            errorMessage = "Active loan balance of $${String.format(java.util.Locale.US, "%.2f", pos.loanDrawnUsd)} must be repaid before on-chain collateral release.",
                            statusMessage = null
                        )
                    )
                }
                return@launch
            }
            val calldata = AnikaIpLiquidatorConnectorEngine.encodeReleaseIpCollateral(recordId)
            val target = st.connectorContractAddress.ifBlank { st.catalogContractAddress }
            val eip681 = AnikaIpLiquidatorConnectorEngine.buildEip681Uri(target, calldata, chainId = _baseDevState.value.activeNetwork.chainId)
            val updated = pos.copy(isLocked = false)
            if (pos.isLocked) {
                val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal("RELEASE", updated, updated.valuationUsd)
                repository.postDoubleEntryJournal(plan)
            }
            val ev = LoanAuditEvent(
                id = "rel-${System.currentTimeMillis()}",
                recordId = updated.recordId,
                assetTitle = updated.assetTitle,
                eventType = "RELEASE",
                currency = updated.currency,
                amountDisplay = "$${String.format(java.util.Locale.US, "%.2f", updated.valuationUsd)}",
                amountUsd = updated.valuationUsd,
                remainingDebtUsd = 0.0,
                detail = if (pos.isLocked) "Debt cleared · DR 1400 / CR 1410 · EIP-681 releaseIPCollateral staged" else "Already unlocked off-chain · EIP-681 releaseIPCollateral staged for owner signature"
            )
            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        positions = cur.connector.positions.map { if (it.recordId.equals(recordId, ignoreCase = true)) updated else it },
                        auditEvents = listOf(ev) + cur.connector.auditEvents,
                        lastEncodedCalldata = calldata,
                        lastEncodedAction = "releaseIPCollateral(bytes32)",
                        lastEip681Uri = eip681,
                        statusMessage = if (pos.isLocked) {
                            "Unlocked '${updated.assetTitle}' off-chain & staged releaseIPCollateral(bytes32) for owner wallet signature."
                        } else {
                            "'${updated.assetTitle}' is UNLOCKED · AVAILABLE off-chain; staged releaseIPCollateral(bytes32) calldata if an on-chain contract lock exists."
                        },
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun unlockAllVaultPositionsGlobal() {
        viewModelScope.launch(Dispatchers.IO) {
            val st = _workbenchState.value.connector
            val (unlockedPositions, unlockedCount) = AnikaIpLiquidatorConnectorEngine.unlockAllPositionsOffChain(st.positions)
            val note = if (unlockedCount > 0) {
                "Global Asset Unlock: unlocked $unlockedCount vaulted position(s) to UNLOCKED · AVAILABLE (all IDs, valuations, debt & history preserved)."
            } else {
                "All ${unlockedPositions.size} vaulted position(s) are already UNLOCKED · AVAILABLE (zero auto-lock active)."
            }
            repository.recordVaultAuditEvent(
                action = "GLOBAL_ASSET_UNLOCK",
                detail = note
            )
            val ev = LoanAuditEvent(
                id = "unlock-all-${System.currentTimeMillis()}",
                recordId = st.vaultDisplayId,
                assetTitle = "${unlockedPositions.size} Vault Assets",
                eventType = "GLOBAL_UNLOCK",
                currency = st.selectedCurrency,
                amountDisplay = "$unlockedCount unlocked",
                amountUsd = unlockedPositions.sumOf { it.valuationUsd },
                remainingDebtUsd = unlockedPositions.sumOf { it.loanDrawnUsd },
                detail = note
            )
            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        positions = unlockedPositions,
                        auditEvents = listOf(ev) + cur.connector.auditEvents.take(40),
                        statusMessage = note,
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun liquidateConnectorCollateral(recordId: String, beneficiary: String) {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val pos = st.positions.firstOrNull { it.recordId.equals(recordId, ignoreCase = true) } ?: return@launch
            val eval = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(pos)
            if (!eval.eligible) {
                _workbenchState.update { cur ->
                    cur.copy(connector = cur.connector.copy(errorMessage = "Repayment protection active: ${eval.reason}."))
                }
                return@launch
            }
            val calldata = AnikaIpLiquidatorConnectorEngine.encodeLiquidateCollateral(recordId, beneficiary).getOrElse { err ->
                _workbenchState.update { cur -> cur.copy(connector = cur.connector.copy(errorMessage = err.message)) }
                return@launch
            }
            val settled = pos.loanDrawnUsd
            val updated = pos.copy(isLocked = false, isLiquidated = true, loanDrawnUsd = 0.0, loanDrawnWei = java.math.BigInteger.ZERO, ownerAddress = beneficiary.trim())
            val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal("LIQUIDATE", updated, settled)
            repository.postDoubleEntryJournal(plan)

            val ev = LoanAuditEvent(
                id = "liq-${System.currentTimeMillis()}",
                recordId = updated.recordId,
                assetTitle = updated.assetTitle,
                eventType = "LIQUIDATE",
                currency = updated.currency,
                amountDisplay = "$${String.format(java.util.Locale.US, "%.2f", settled)}",
                amountUsd = settled,
                remainingDebtUsd = 0.0,
                detail = "${eval.reason} -> ${beneficiary.take(10)}…"
            )
            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        positions = cur.connector.positions.map { if (it.recordId.equals(recordId, ignoreCase = true)) updated else it },
                        auditEvents = listOf(ev) + cur.connector.auditEvents,
                        lastEncodedCalldata = calldata,
                        lastEncodedAction = "liquidateCollateral(bytes32,address)",
                        lastEip681Uri = AnikaIpLiquidatorConnectorEngine.buildEip681Uri(
                            st.connectorContractAddress.ifBlank { st.catalogContractAddress },
                            calldata,
                            chainId = _baseDevState.value.activeNetwork.chainId
                        ),
                        statusMessage = "Recorded liquidation for '${updated.assetTitle}' (${eval.reason}).",
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun syncPublicSunoCatalogToRegistry() {
        viewModelScope.launch {
            _workbenchState.update { st -> st.copy(connector = st.connector.copy(isBulkImporting = true)) }
            val owner = uiState.value.chain.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val result = repository.syncPublicSunoCatalogToRegistry(ownerWallet = owner)
            val summary = "Synced ${result.importedEntities.size} public Suno tracks to Asset Registry (${result.skippedDuplicateCount} already registered)."
            _workbenchState.update { st ->
                st.copy(
                    connector = st.connector.copy(
                        isBulkImporting = false,
                        bulkImportSummary = summary
                    )
                )
            }
            syncAllAssetsAndSongsToVaultAndLedger()
        }
    }

    fun bulkImportSunoCatalogText(rawPayload: String, defaultValuationRaw: String = "250") {
        viewModelScope.launch {
            _workbenchState.update { st -> st.copy(connector = st.connector.copy(isBulkImporting = true)) }
            val defaultVal = defaultValuationRaw.toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: SunoCatalogBulkImporter.DEFAULT_TRACK_VALUATION_USD
            val owner = uiState.value.chain.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val result = repository.bulkImportSunoCatalogFromText(
                rawPayload = rawPayload,
                defaultValuationUsd = defaultVal,
                ownerWallet = owner
            )
            val summary = "Imported ${result.importedEntities.size} tracks [${result.formatDetected}] · ${result.skippedDuplicateCount} duplicates skipped · ${result.skippedInvalidCount} invalid rows."
            _workbenchState.update { st ->
                st.copy(
                    connector = st.connector.copy(
                        isBulkImporting = false,
                        bulkImportSummary = summary
                    )
                )
            }
            syncAllAssetsAndSongsToVaultAndLedger()
        }
    }

    fun bulkImportSunoCatalogFromUri(uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _workbenchState.update { st -> st.copy(connector = st.connector.copy(isBulkImporting = true)) }
            val text = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                _workbenchState.update { st ->
                    st.copy(
                        connector = st.connector.copy(
                            isBulkImporting = false,
                            bulkImportSummary = "Could not read selected catalog file (empty or unreadable)."
                        )
                    )
                }
                return@launch
            }
            val owner = uiState.value.chain.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val result = repository.bulkImportSunoCatalogFromText(rawPayload = text, ownerWallet = owner)
            val summary = "File import [${result.formatDetected}]: ${result.importedEntities.size} tracks added · ${result.skippedDuplicateCount} duplicates skipped · ${result.skippedInvalidCount} invalid."
            _workbenchState.update { st ->
                st.copy(
                    connector = st.connector.copy(
                        isBulkImporting = false,
                        bulkImportSummary = summary
                    )
                )
            }
            syncAllAssetsAndSongsToVaultAndLedger()
        }
    }

    fun startFreshNexusStellarVault() {
        viewModelScope.launch {
            val st = _workbenchState.value.connector
            val archive = NexusStellarVaultAndLovableEngine.buildSessionArchive(
                sessionNumber = st.vaultSessionNumber,
                positions = st.positions,
                boundFullContractAddress = st.connectorContractAddress
            )
            val nextSession = st.vaultSessionNumber + 1
            val auditEv = LoanAuditEvent(
                id = "fresh-${System.currentTimeMillis()}",
                recordId = AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID,
                assetTitle = "${AnikaConstants.NEXUS_STELLAR_VAULT_NAME} #$nextSession",
                eventType = "START_FRESH_VAULT",
                currency = st.selectedCurrency,
                amountDisplay = "${archive.archivedPositionCount} archived",
                amountUsd = archive.archivedCollateralUsd,
                remainingDebtUsd = 0.0,
                detail = "Archived Session #${archive.sessionNumber} (${archive.archivedPositionCount} pos, $${String.format(java.util.Locale.US, "%.2f", archive.archivedCollateralUsd)}); initialized Fresh Vault #$nextSession."
            )
            repository.recordVaultAuditEvent(
                action = "START_FRESH_VAULT",
                detail = auditEv.detail
            )
            _workbenchState.update { cur ->
                cur.copy(
                    goals = emptyList(),
                    pledges = emptyList(),
                    tokenizationRecords = emptyList(),
                    liquidatorMessage = "Started Fresh ${AnikaConstants.NEXUS_STELLAR_VAULT_NAME} Session #$nextSession (${AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID}).",
                    liquidatorError = null,
                    connector = cur.connector.copy(
                        vaultSessionNumber = nextSession,
                        archivedSessions = listOf(archive) + cur.connector.archivedSessions,
                        positions = emptyList(),
                        auditEvents = listOf(auditEv) + cur.connector.auditEvents,
                        lastVaultSyncSummary = "Fresh Vault #$nextSession active · Tap 'Sync All Assets & Songs' to populate all songs & IP into the fresh vault.",
                        statusMessage = "Started fresh ${AnikaConstants.NEXUS_STELLAR_VAULT_NAME} (#$nextSession · ${AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID}).",
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun syncAllAssetsAndSongsToVaultAndLedger() {
        viewModelScope.launch(Dispatchers.IO) {
            _workbenchState.update { st ->
                st.copy(connector = st.connector.copy(isSyncingAllVaultAndTxs = true, errorMessage = null))
            }
            val owner = liveChainState.value.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            repository.loadFounderPresetsIfEmpty()
            repository.syncPublicSunoCatalogToRegistry(ownerWallet = owner)

            val allAssets = repository.getAssetsOnce()
            val allTxs = repository.getTrackedTransactionsOnce()
            val conn = _workbenchState.value.connector
            val targetContract = conn.connectorContractAddress.takeIf {
                AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(it)
            } ?: conn.catalogContractAddress

            val plan = NexusStellarVaultAndLovableEngine.planFullSyncToVaultAndTransactions(
                assets = allAssets,
                existingPositions = conn.positions,
                existingTransactions = allTxs,
                ownerWallet = owner,
                targetContractAddress = targetContract,
                currency = conn.selectedCurrency,
                ethUsdPrice = conn.ethUsdPrice
            )

            val insertedTxs = repository.insertTrackedTransactionsBatch(plan.missingTransactionRows)
            val totalTxsAfter = allTxs.size + insertedTxs
            val unlockSuffix = if (plan.unlockedExistingCount > 0) {
                " · ${plan.unlockedExistingCount} legacy lock(s) unlocked"
            } else {
                ""
            }
            val summary = "Synced ${allAssets.size} total assets (${plan.totalMusicAssets} songs) into ${conn.vaultName} #${conn.vaultSessionNumber} (${plan.mergedPositions.size} unlocked & available · zero auto-lock$unlockSuffix · $totalTxsAfter tx records)."

            if (plan.newlyVaultedCount > 0 || insertedTxs > 0) {
                repository.recordVaultAuditEvent(
                    action = "SYNC_ALL_ASSETS_AND_SONGS",
                    detail = summary
                )
            }
            if (plan.unlockedExistingCount > 0) {
                repository.recordVaultAuditEvent(
                    action = "GLOBAL_ASSET_UNLOCK",
                    detail = "Unlocked ${plan.unlockedExistingCount} off-chain VAULT LOCK position(s) to UNLOCKED · AVAILABLE while preserving all valuations & history."
                )
            }

            val ev = LoanAuditEvent(
                id = "sync-${System.currentTimeMillis()}",
                recordId = conn.vaultDisplayId,
                assetTitle = "${allAssets.size} Assets & ${plan.totalMusicAssets} Songs",
                eventType = if (plan.unlockedExistingCount > 0) "GLOBAL_UNLOCK_SYNC" else "VAULT_FULL_SYNC",
                currency = conn.selectedCurrency,
                amountDisplay = "${plan.mergedPositions.size} unlocked",
                amountUsd = plan.totalPortfolioValuationUsd,
                remainingDebtUsd = plan.mergedPositions.sumOf { it.loanDrawnUsd },
                detail = "+${plan.newlyVaultedCount} available, ${plan.unlockedExistingCount} unlocked, +$insertedTxs txs staged"
            )

            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        isSyncingAllVaultAndTxs = false,
                        positions = plan.mergedPositions,
                        auditEvents = listOf(ev) + cur.connector.auditEvents.take(40),
                        lastVaultSyncSummary = summary,
                        statusMessage = summary,
                        errorMessage = null
                    )
                )
            }
        }
    }

    private fun refreshLovableConnectorPreviewFromVault() {
        val endpoint = appCredentialVault.getEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT)
        val masked = appCredentialVault.getMaskedPreview(CredentialProviderKey.LOVABLE_TOKEN)
        val hasCreds = appCredentialVault.hasSecret(CredentialProviderKey.LOVABLE_TOKEN) && endpoint.isNotBlank()
        _workbenchState.update { st ->
            st.copy(
                connector = st.connector.copy(
                    lovableEndpointUrl = endpoint,
                    lovableMaskedToken = masked,
                    lovableStatusLabel = if (hasCreds) "Configured (ready to sync)" else "Awaiting Lovable credentials"
                )
            )
        }
    }

    fun connectAndSyncLovableIpLiquidator(
        endpointUrl: String,
        tokenInput: String,
        toolNameInput: String = "sync_ip_liquidator"
    ) {
        viewModelScope.launch {
            val cleanUrlInput = endpointUrl.trim().ifBlank {
                appCredentialVault.getEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT)
            }
            val savedUrl = appCredentialVault.storeEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT, cleanUrlInput)
            if (savedUrl.isFailure) {
                _workbenchState.update { st ->
                    st.copy(
                        connector = st.connector.copy(
                            isSyncingLovable = false,
                            errorMessage = savedUrl.exceptionOrNull()?.message ?: "Invalid HTTPS Lovable endpoint."
                        )
                    )
                }
                return@launch
            }
            val validUrl = savedUrl.getOrThrow()
            val tokenToUse = tokenInput.trim().ifBlank {
                appCredentialVault.getSecret(CredentialProviderKey.LOVABLE_TOKEN).orEmpty()
            }
            if (validUrl.isBlank() || tokenToUse.isBlank()) {
                _workbenchState.update { st ->
                    st.copy(
                        connector = st.connector.copy(
                            isSyncingLovable = false,
                            lovableStatusLabel = "Awaiting Lovable credentials",
                            errorMessage = "Provide both your HTTPS Lovable IP-Liquidator MCP URL and Bearer token."
                        )
                    )
                }
                return@launch
            }

            appCredentialVault.storeSecret(CredentialProviderKey.LOVABLE_TOKEN, tokenToUse)
            _workbenchState.update { st ->
                st.copy(
                    connector = st.connector.copy(
                        isSyncingLovable = true,
                        lovableEndpointUrl = validUrl,
                        lovableMaskedToken = appCredentialVault.getMaskedPreview(CredentialProviderKey.LOVABLE_TOKEN),
                        lovableStatusLabel = "Handshaking Lovable MCP...",
                        errorMessage = null
                    )
                )
            }

            val handshake = lovableAdapter.verifyMcpConnection(validUrl, tokenToUse)
            handshake.fold(
                onSuccess = { hs ->
                    val currentConn = _workbenchState.value.connector
                    val argsJson = NexusStellarVaultAndLovableEngine.buildLovableSyncArgumentsJson(
                        vaultSessionNumber = currentConn.vaultSessionNumber,
                        boundVaultContractAddress = currentConn.connectorContractAddress,
                        activeWalletAddress = liveChainState.value.activeWalletAddress,
                        assets = uiState.value.assets,
                        positions = currentConn.positions,
                        trackedTransactions = uiState.value.transactions,
                        livePlayCounts = liveTrackPlayCounts.value
                    )
                    val chosenTool = toolNameInput.trim().takeIf { it.isNotBlank() && it in hs.toolNames }
                        ?: hs.toolNames.firstOrNull {
                            it.contains("liquidator", true) || it.contains("vault", true) || it.contains("sync", true)
                        }
                        ?: toolNameInput.trim().ifBlank { hs.toolNames.firstOrNull().orEmpty() }

                    var discoveredAddr: String? = null
                    var toolResultNote = "MCP ${hs.protocolVersion} connected to ${hs.serverName} (${hs.toolNames.size} tools, ${hs.latencyMs}ms)."

                    if (chosenTool.isNotBlank()) {
                        val toolCall = lovableAdapter.invokeMcpTool(validUrl, tokenToUse, chosenTool, argsJson)
                        toolCall.onSuccess { rawPayload ->
                            val parsed = NexusStellarVaultAndLovableEngine.parseLovableSyncResponse(rawPayload)
                            discoveredAddr = parsed.discoveredContractAddress
                            toolResultNote = "Synced with Lovable tool '$chosenTool' (${hs.latencyMs}ms): ${parsed.responseSummary ?: "OK"}"
                        }.onFailure { err ->
                            toolResultNote = "Lovable MCP handshake OK (${hs.toolNames.size} tools), tool '$chosenTool' note: ${AppBuilderSecurityGuard.redactSecrets(err.message.orEmpty())}"
                        }
                    }

                    val nextBoundAddress = discoveredAddr ?: currentConn.connectorContractAddress
                    repository.recordVaultAuditEvent(
                        action = "LOVABLE_IP_LIQUIDATOR_SYNC",
                        detail = toolResultNote
                    )
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                isSyncingLovable = false,
                                connectorContractAddress = nextBoundAddress,
                                lovableStatusLabel = "LOVABLE CONNECTED (${hs.toolNames.size} tools)",
                                lovableMcpTools = hs.toolNames,
                                lovableLastSyncSummary = toolResultNote,
                                statusMessage = toolResultNote,
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    val safeMsg = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Lovable MCP handshake failed.")
                    _workbenchState.update { cur ->
                        cur.copy(
                            connector = cur.connector.copy(
                                isSyncingLovable = false,
                                lovableStatusLabel = "Connection error",
                                lovableLastSyncSummary = safeMsg,
                                errorMessage = safeMsg
                            )
                        )
                    }
                }
            )
        }
    }

    fun disconnectLovableIpLiquidator() {
        viewModelScope.launch {
            appCredentialVault.clear(CredentialProviderKey.LOVABLE_TOKEN)
            appCredentialVault.clear(CredentialProviderKey.LOVABLE_ENDPOINT)
            repository.recordVaultAuditEvent(
                action = "LOVABLE_CREDENTIAL_CLEARED",
                detail = "Cleared Lovable IP-Liquidator endpoint and token from Keystore vault."
            )
            _workbenchState.update { cur ->
                cur.copy(
                    connector = cur.connector.copy(
                        lovableEndpointUrl = "",
                        lovableMaskedToken = "Not connected",
                        lovableStatusLabel = "Awaiting Lovable credentials",
                        lovableMcpTools = emptyList(),
                        lovableLastSyncSummary = "Lovable credentials removed from Keystore vault.",
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun playOrToggleSunoTrack(track: SunoTrack, overrideSource: String? = null) {
        val wasPlayingThisTrack = liveSongPlayer.playbackState.value.trackId == track.id &&
            liveSongPlayer.playbackState.value.isPlaying
        liveSongPlayer.playOrToggleTrack(track, overrideSource)
        if (!wasPlayingThisTrack) {
            val updatedCount = liveSongPlayer.livePlayCounts.value[track.id] ?: (track.plays + 1)
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordVaultAuditEvent(
                    action = "LIVE_SONG_PLAY",
                    detail = "Live in-app playback started for '${track.title}' (${track.artist}) · live plays=$updatedCount"
                )
            }
        }
    }

    fun pauseLiveSong() = liveSongPlayer.pause()

    fun resumeLiveSong() = liveSongPlayer.resume()

    fun stopLiveSong() = liveSongPlayer.stop()

    fun attachAudioSourceToTrack(trackId: String, uriOrPath: String) {
        liveSongPlayer.attachAudioSource(trackId, uriOrPath)
    }

    private fun resolveAssetRecordId(asset: AssetEntity): String {
        return if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(asset.assetId)) {
            asset.assetId
        } else {
            AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", asset.id.toString(), asset.title)
        }
    }

    fun inspectLocalWavForDsp(path: String) {
        viewModelScope.launch {
            _workbenchState.update { it.copy(isInspectingWav = true, wavDspError = null) }
            AndroidDeviceAndAudioInspector.inspectLocalWavFile(path).fold(
                onSuccess = { report ->
                    _workbenchState.update { it.copy(isInspectingWav = false, wavDspReport = report) }
                },
                onFailure = { err ->
                    _workbenchState.update {
                        it.copy(isInspectingWav = false, wavDspError = err.localizedMessage ?: "Failed to inspect WAV.")
                    }
                }
            )
        }
    }

    fun inspectSafWavForDsp(uri: android.net.Uri) {
        viewModelScope.launch {
            _workbenchState.update { it.copy(isInspectingWav = true, wavDspError = null) }
            AndroidDeviceAndAudioInspector.inspectSafWavUri(getApplication(), uri).fold(
                onSuccess = { report ->
                    _workbenchState.update { it.copy(isInspectingWav = false, wavDspReport = report) }
                },
                onFailure = { err ->
                    _workbenchState.update {
                        it.copy(isInspectingWav = false, wavDspError = err.localizedMessage ?: "Failed to inspect selected WAV.")
                    }
                }
            )
        }
    }

    fun estimateBaseL2GasFee(
        op: BaseL2GasOperation,
        gasGweiRaw: String,
        ethUsdRaw: String,
        calldataBytesRaw: String
    ) {
        val gwei = gasGweiRaw.trim().toBigDecimalOrNull() ?: BigDecimal("0.02")
        val ethUsd = ethUsdRaw.trim().toBigDecimalOrNull() ?: BigDecimal("3200")
        val bytes = calldataBytesRaw.trim().toIntOrNull() ?: op.defaultCalldataBytes
        StudioWorkbenchEngine.estimateBaseL2Fee(op, gwei, ethUsd, bytes).onSuccess { est ->
            _workbenchState.update { it.copy(selectedGasOp = op, gasFeeEstimate = est) }
        }
    }

    fun selectGsmc2Action(action: Gsmc2CalldataAction) {
        _workbenchState.update { it.copy(selectedGsmc2Action = action, gsmc2Error = null) }
    }

    fun encodeGsmc2Calldata(arg1: String, arg2: String, arg3: String) {
        val action = _workbenchState.value.selectedGsmc2Action
        StudioWorkbenchEngine.encodeGsmc2Calldata(action, arg1, arg2, arg3).fold(
            onSuccess = { payload ->
                _workbenchState.update { it.copy(gsmc2EncodedPayload = payload, gsmc2Error = null) }
            },
            onFailure = { err ->
                _workbenchState.update { it.copy(gsmc2Error = err.message ?: "Failed to encode GSMC2 calldata.") }
            }
        )
    }

    fun refreshDeviceTelemetrySnapshot() {
        viewModelScope.launch {
            _workbenchState.update { it.copy(isScanningDevice = true) }
            val snap = AndroidDeviceAndAudioInspector.collectDeviceSnapshot(getApplication())
            _workbenchState.update { it.copy(isScanningDevice = false, hardwareSnapshot = snap) }
        }
    }

    fun refreshBuildProvenanceSnapshot() {
        viewModelScope.launch {
            _workbenchState.update { it.copy(isScanningBuild = true) }
            val prov = AndroidBuildProvenanceInspector.collectBuildProvenance(getApplication())
            _workbenchState.update { it.copy(isScanningBuild = false, buildProvenance = prov) }
        }
    }

    fun refreshHardwareLabSnapshot() {
        viewModelScope.launch {
            _workbenchState.update { it.copy(isScanningHardwareLab = true) }
            val snap = AndroidHardwareLabInspector.collectHardwareSnapshot(getApplication())
            _workbenchState.update { it.copy(isScanningHardwareLab = false, hardwareLabSnapshot = snap) }
        }
    }

    // ─── GOOGLE ANIKA INC FINANCE DEPARTMENT ─────────────────────────────────────────

    fun initializeBaselineFinanceWorkspace() {
        viewModelScope.launch {
            val (bCount, eCount) = repository.seedBaselineFinanceIfEmpty()
            val msg = if (bCount == 0 && eCount == 0) {
                "Finance workspace already populated."
            } else {
                "Loaded $bCount departmental budgets & $eCount baseline general ledger entries."
            }
            _financeControlState.update { it.copy(statusMessage = msg, errorMessage = null) }
        }
    }

    fun addFinanceLedgerEntry(
        entryType: FinanceEntryType,
        accountCode: String,
        accountName: String,
        department: String,
        counterparty: String,
        amountRaw: String,
        memo: String,
        referenceCode: String
    ) {
        val amount = amountRaw.trim().toDoubleOrNull() ?: -1.0
        viewModelScope.launch {
            repository.addFinanceLedgerEntry(
                entryType = entryType,
                accountCode = accountCode,
                accountName = accountName,
                department = department,
                counterparty = counterparty,
                amountUsd = amount,
                memo = memo,
                referenceCode = referenceCode
            ).fold(
                onSuccess = {
                    _financeControlState.update {
                        it.copy(
                            statusMessage = "Posted ${entryType.label} entry for ${counterparty.trim()}.",
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _financeControlState.update {
                        it.copy(errorMessage = err.message ?: "Failed to post ledger entry.")
                    }
                }
            )
        }
    }

    fun updateFinanceLedgerStatus(id: Long, status: FinanceEntryStatus) {
        viewModelScope.launch {
            repository.updateFinanceLedgerStatus(id, status)
            _financeControlState.update {
                it.copy(statusMessage = "Ledger entry #$id marked ${status.label}.", errorMessage = null)
            }
        }
    }

    fun deleteFinanceLedgerEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteFinanceLedgerEntry(id)
            _financeControlState.update {
                it.copy(statusMessage = "Deleted ledger entry #$id.", errorMessage = null)
            }
        }
    }

    fun createFinanceInvoice(
        clientName: String,
        clientEmail: String,
        department: String,
        lineItemDescription: String,
        subtotalRaw: String,
        taxRateRaw: String,
        paymentTerms: String
    ) {
        val subtotal = subtotalRaw.trim().toDoubleOrNull() ?: -1.0
        val taxPct = taxRateRaw.trim().toDoubleOrNull() ?: 0.0
        viewModelScope.launch {
            repository.createFinanceInvoice(
                clientName = clientName,
                clientEmail = clientEmail,
                department = department,
                lineItemDescription = lineItemDescription,
                subtotalUsd = subtotal,
                taxRatePct = taxPct,
                paymentTerms = paymentTerms
            ).fold(
                onSuccess = { inv ->
                    _financeControlState.update {
                        it.copy(
                            statusMessage = "Created invoice ${inv.invoiceNumber} for ${inv.clientName}.",
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _financeControlState.update {
                        it.copy(errorMessage = err.message ?: "Failed to create invoice.")
                    }
                }
            )
        }
    }

    fun updateFinanceInvoiceStatus(invoice: FinanceInvoiceEntity, newStatus: FinanceInvoiceStatus) {
        viewModelScope.launch {
            repository.updateFinanceInvoiceStatus(invoice, newStatus)
            val note = if (newStatus == FinanceInvoiceStatus.PAID) {
                "Invoice ${invoice.invoiceNumber} marked PAID & posted to General Ledger."
            } else {
                "Invoice ${invoice.invoiceNumber} updated to ${newStatus.name}."
            }
            _financeControlState.update { it.copy(statusMessage = note, errorMessage = null) }
        }
    }

    fun deleteFinanceInvoice(id: Long) {
        viewModelScope.launch {
            repository.deleteFinanceInvoice(id)
            _financeControlState.update { it.copy(statusMessage = "Deleted invoice #$id.", errorMessage = null) }
        }
    }

    fun upsertFinanceBudget(department: String, fiscalQuarter: String, allocatedRaw: String, notes: String) {
        val amount = allocatedRaw.trim().toDoubleOrNull() ?: -1.0
        viewModelScope.launch {
            repository.upsertFinanceBudget(department, fiscalQuarter, amount, notes).fold(
                onSuccess = {
                    _financeControlState.update {
                        it.copy(statusMessage = "Updated budget for $department ($fiscalQuarter).", errorMessage = null)
                    }
                },
                onFailure = { err ->
                    _financeControlState.update { it.copy(errorMessage = err.message ?: "Invalid budget amount.") }
                }
            )
        }
    }

    fun updateFinanceForecastParameters(openingCashRaw: String, monthlyRevRaw: String, monthlyBurnRaw: String) {
        val opening = openingCashRaw.trim().toDoubleOrNull() ?: 25_000.0
        val rev = monthlyRevRaw.trim().toDoubleOrNull() ?: 18_500.0
        val burn = monthlyBurnRaw.trim().toDoubleOrNull() ?: 8_500.0
        _financeControlState.update {
            it.copy(
                openingCashUsd = opening.coerceAtLeast(0.0),
                avgMonthlyRevenueUsd = rev.coerceAtLeast(0.0),
                avgMonthlyBurnUsd = burn.coerceAtLeast(0.0),
                statusMessage = "Updated treasury runway assumptions.",
                errorMessage = null
            )
        }
    }

    fun calculateFinanceRoyaltyWaterfall(
        grossPoolRaw: String,
        distFeePctRaw: String,
        reservePctRaw: String,
        tier: SplitTier
    ) {
        val gross = grossPoolRaw.trim().toDoubleOrNull() ?: 0.0
        val distPct = distFeePctRaw.trim().toDoubleOrNull() ?: 0.0
        val resPct = reservePctRaw.trim().toDoubleOrNull() ?: 0.0
        val waterfall = FinanceDepartmentEngine.computeRoyaltyWaterfall(gross, distPct, resPct, tier)
        _financeControlState.update {
            it.copy(
                royaltyWaterfall = waterfall,
                statusMessage = "Computed payout waterfall (${tier.shortLabel}).",
                errorMessage = null
            )
        }
    }

    fun updateTaxProvisionParameters(federalRateRaw: String, waBoRateRaw: String, seRateRaw: String) {
        val fed = federalRateRaw.trim().toDoubleOrNull() ?: 21.0
        val wa = waBoRateRaw.trim().toDoubleOrNull() ?: 1.5
        val se = seRateRaw.trim().toDoubleOrNull() ?: 7.65
        _financeControlState.update {
            it.copy(
                federalRatePct = fed.coerceIn(0.0, 45.0),
                waStateBoRatePct = wa.coerceIn(0.0, 5.0),
                selfEmploymentPct = se.coerceIn(0.0, 20.0),
                statusMessage = "Recalculated tax & reserve parameters.",
                errorMessage = null
            )
        }
    }

    fun askGeminiCfoAdvisor(question: String, requestStructuredBrief: Boolean = false) {
        val cleanQuestion = question.trim().ifBlank {
            "Provide an executive P&L, cash runway, departmental budget, and quarterly tax reserve brief for Anika Incorporated."
        }
        val snap = financeState.value
        val prompt = FinanceCfoAiService.buildLiveFinanceContextPrompt(
            userQuestion = cleanQuestion,
            pnl = snap.incomeStatement,
            balanceSheet = snap.balanceSheet,
            runway = snap.runwayForecast,
            variances = snap.budgetVariances,
            invoices = snap.invoices,
            taxEstimate = snap.taxEstimate
        )

        viewModelScope.launch {
            _financeControlState.update {
                it.copy(
                    isGeneratingCfoAdvice = true,
                    cfoError = null,
                    cfoStreamingText = if (requestStructuredBrief) it.cfoStreamingText else ""
                )
            }
            try {
                if (requestStructuredBrief) {
                    val (jsonString, modelUsed) = GeminiFailoverHelper.streamText(
                        primary = FinanceCfoAiService.primaryJsonModel,
                        fallback = FinanceCfoAiService.fallbackJsonModel,
                        prompt = prompt
                    ) { _, _ -> }
                    if (jsonString.isBlank()) {
                        _financeControlState.update {
                            it.copy(
                                isGeneratingCfoAdvice = false,
                                cfoError = "Gemini CFO returned an empty structured response."
                            )
                        }
                        return@launch
                    }
                    val parsed = FinanceCfoAiService.parseStructuredAdviceJson(jsonString)
                    repository.logAuditEvent(
                        category = "FINANCE_AI",
                        action = "GEMINI_CFO_STRUCTURED",
                        detail = "Score ${parsed.treasuryHealthScore}/100 via $modelUsed"
                    )
                    _financeControlState.update {
                        it.copy(
                            isGeneratingCfoAdvice = false,
                            cfoStructuredAdvice = parsed,
                            cfoModelUsed = modelUsed,
                            cfoError = null
                        )
                    }
                } else {
                    val (fullText, modelUsed) = GeminiFailoverHelper.streamText(
                        primary = FinanceCfoAiService.primaryTextModel,
                        fallback = FinanceCfoAiService.fallbackTextModel,
                        prompt = prompt
                    ) { accumulated, used ->
                        _financeControlState.update {
                            it.copy(cfoStreamingText = accumulated, cfoModelUsed = used)
                        }
                    }
                    if (fullText.isBlank()) {
                        _financeControlState.update {
                            it.copy(
                                isGeneratingCfoAdvice = false,
                                cfoError = "Gemini CFO returned an empty response."
                            )
                        }
                    } else {
                        repository.logAuditEvent(
                            category = "FINANCE_AI",
                            action = "GEMINI_CFO_BRIEF",
                            detail = "Generated executive finance advisory (${fullText.length} chars) via $modelUsed"
                        )
                        _financeControlState.update {
                            it.copy(
                                isGeneratingCfoAdvice = false,
                                cfoStreamingText = fullText,
                                cfoModelUsed = modelUsed,
                                cfoError = null
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AnikaViewModel", "Gemini CFO analysis timed out", e)
                _financeControlState.update {
                    it.copy(
                        isGeneratingCfoAdvice = false,
                        cfoError = "Gemini CFO analysis timed out after failover. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AnikaViewModel", "Gemini CFO analysis failed", e)
                _financeControlState.update {
                    it.copy(
                        isGeneratingCfoAdvice = false,
                        cfoError = e.localizedMessage ?: "Gemini CFO analysis failed."
                    )
                }
            }
        }
    }

    fun dismissFinanceMessages() {
        _financeControlState.update { it.copy(statusMessage = null, errorMessage = null, cfoError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        garciaConversionJob?.cancel()
        liveSongPlayer.release()
        walletConnection.shutdown()
        walletManager.shutdown()
    }

    private data class FinanceControlParams(
        val openingCashUsd: Double = 25_000.0,
        val avgMonthlyRevenueUsd: Double = 18_500.0,
        val avgMonthlyBurnUsd: Double = 8_500.0,
        val federalRatePct: Double = 21.0,
        val waStateBoRatePct: Double = 1.5,
        val selfEmploymentPct: Double = 7.65,
        val royaltyWaterfall: RoyaltyWaterfallResult = FinanceDepartmentEngine.computeRoyaltyWaterfall(10_000.0, 12.0, 15.0),
        val isGeneratingCfoAdvice: Boolean = false,
        val cfoStreamingText: String = "",
        val cfoStructuredAdvice: FinanceCfoStructuredAdvice? = null,
        val cfoModelUsed: String? = null,
        val cfoError: String? = null,
        val statusMessage: String? = null,
        val errorMessage: String? = null
    )

    private data class LocalDataTuple(
        val assets: List<AssetEntity>,
        val transactions: List<TrackedTransactionEntity>,
        val logs: List<VerificationLogEntity>,
        val metrics: List<RpcHealthMetricEntity>,
        val phoneLogs: List<PhoneDispatchLogEntity>
    )
}
