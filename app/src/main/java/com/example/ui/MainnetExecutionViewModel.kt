package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.AppraisalAnnotation
import com.example.domain.BaseMainnetTransactionEngine
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.EthSpendLogEntry
import com.example.domain.IpAccountingAndReconciliationEngine
import com.example.domain.IpCollateralPosition
import com.example.domain.MainnetTxPipelineState
import com.example.domain.MasterIpAccountingReport
import com.example.domain.MuseAuditTrailEntry
import com.example.domain.ReceiptVerificationInput
import com.example.domain.TxHashValidator
import com.example.domain.TxStageOutcome
import com.example.domain.ValuationSource
import com.example.network.BaseMainnetRpcClient
import com.example.network.ContractInspectionResult
import com.example.network.NetworkStatusSnapshot
import com.example.network.WalletChainSnapshot
import com.example.domain.AgentHandoffMessage
import com.example.domain.ContractDeploymentManifest
import com.example.domain.ContractUpgradeTimelock
import com.example.domain.DAppTransactionAndContractTools
import com.example.domain.JournalLine
import com.example.domain.JournalSettlementStatus
import com.example.domain.MuseDevTask
import com.example.domain.MuseDevTaskStatus
import com.example.domain.NexusAiAgentIdentity
import com.example.domain.NexusRole
import com.example.domain.NexusSecurityAndAgentEngine
import com.example.domain.PrivilegedAction
import com.example.domain.ScheduledTreasuryPayout
import com.example.domain.SlidingWindowRateLimiter
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.SmartContractTemplate
import com.example.domain.SoliditySecurityReport
import com.example.domain.UniversalDoubleEntryLedgerEngine
import com.example.domain.UniversalJournalEntry
import com.example.util.AnikaEncryptedDriveManager
import com.example.util.DAppOriginPermission
import com.example.util.DriveAccessLevel
import com.example.util.DriveDocumentCategory
import com.example.util.DriveFilenameGuard
import com.example.util.DriveFolder
import com.example.util.EncryptedDriveItem
import com.example.util.NexusOperationalSnapshot
import com.example.util.NexusOperationalStateStore
import com.example.util.NexusSnapshotCodec
import com.example.util.Web3DAppUrlGuard
import com.example.wallet.BaseMainnetWalletActivator
import com.example.wallet.WalletActivationSession
import com.example.wallet.WalletActivationStatus
import com.example.wallet.WalletConnectionMode
import com.example.wallet.WalletManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.BigInteger
import java.util.Locale

data class PendingDAppRequest(
    val requestId: String,
    val origin: String,
    val method: String,
    val paramsJson: String,
    val receivedAtMillis: Long = System.currentTimeMillis()
)

data class MainnetExecutionUiState(
    val activeWalletAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val hasLocalKeystoreSigner: Boolean = false,
    val walletActivation: WalletActivationSession = WalletActivationSession(),
    val networkStatus: NetworkStatusSnapshot? = null,
    val walletSnapshot: WalletChainSnapshot? = null,
    val catalogContractInspection: ContractInspectionResult? = null,
    val isRefreshingChain: Boolean = false,
    val chainError: String? = null,
    // 10-step Transaction Engine
    val pipeline: MainnetTxPipelineState = MainnetTxPipelineState(),
    val spendHistory: List<EthSpendLogEntry> = emptyList(),
    val pendingNonceEntries: List<BaseMainnetTransactionEngine.PendingNonceEntry> = emptyList(),
    val isRunningPipelineStep: Boolean = false,
    val pipelineBanner: String? = null,
    val pipelineError: String? = null,
    // IP Accounting & Appraisals (owner-defined vs independent appraisal strictly separated)
    val appraisalAnnotations: Map<Long, AppraisalAnnotation> = emptyMap(),
    val masterReport: MasterIpAccountingReport? = null,
    // Meta Muse Chained Immutable Audit Trail
    val museAuditTrail: List<MuseAuditTrailEntry> = emptyList(),
    val museAuditChainValid: Boolean = true,
    val museAgentBusy: Boolean = false,
    val museLastReport: String? = null,
    // Web3 Browser & Encrypted Drive (Phases 2 & 3)
    val currentBrowserUrl: String = "https://basescan.org/address/${AnikaConstants.GARCIA_CONTRACT_ADDRESS}",
    val browserRiskAssessment: Web3DAppUrlGuard.DAppRiskAssessment = Web3DAppUrlGuard.assessDAppRisk("https://basescan.org"),
    val browserError: String? = null,
    val originPermissions: Map<String, DAppOriginPermission> = emptyMap(),
    val pendingDAppRequests: List<PendingDAppRequest> = emptyList(),
    val inspectedAddressSummary: String? = null,
    val inspectedTokenSummary: String? = null,
    val walletConnectStatus: String? = null,
    val driveDocuments: List<EncryptedDriveItem> = emptyList(),
    val selectedDriveFolder: DriveFolder? = null,
    val driveSearchQuery: String = "",
    val decryptedPreviewTitle: String? = null,
    val decryptedPreviewContent: String? = null,
    val driveStatusMessage: String? = null,
    val driveError: String? = null,
    // Smart Contract Factory (Phase 7)
    val lastSecurityReport: SoliditySecurityReport? = null,
    val deploymentManifests: List<ContractDeploymentManifest> = emptyList(),
    val upgradeTimelocks: List<ContractUpgradeTimelock> = emptyList(),
    val factoryStatusMessage: String? = null,
    // Universal Double-Entry Ledger, IP Token Lifecycle & Treasury (Phases 5, 6 & 10)
    val universalJournalEntries: List<UniversalJournalEntry> = emptyList(),
    val scheduledPayouts: List<ScheduledTreasuryPayout> = emptyList(),
    val tokenIssuances: List<AnikaIpLiquidatorConnectorEngine.IpTokenIssuanceRecord> = emptyList(),
    val tokenRedemptions: List<AnikaIpLiquidatorConnectorEngine.IpTokenRedemptionRecord> = emptyList(),
    val lastRoyaltyPlan: AnikaIpLiquidatorConnectorEngine.RoyaltyDistributionPlan? = null,
    val ledgerStatusMessage: String? = null,
    // AI Development Lab, Meta Muse Tasks & Security RBAC (Phases 8, 9 & 11)
    val activeRole: NexusRole = NexusRole.FOUNDER_ADMIN,
    val mfaVerified: Boolean = true,
    val rateLimitRemaining: Int = 30,
    val aiAgents: List<NexusAiAgentIdentity> = NexusSecurityAndAgentEngine.defaultAgents(),
    val agentHandoffs: List<AgentHandoffMessage> = emptyList(),
    val devTasks: List<MuseDevTask> = DAppTransactionAndContractTools.defaultDevTasks(),
    val recoveryStatusMessage: String? = null,
    val lastLoadedFromEncryptedStore: Boolean = false
)

class MainnetExecutionViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AnikaDatabase.getInstance(application)
    private val rpcClient = BaseMainnetRpcClient(database.rpcHealthMetricDao())
    private val driveManager = AnikaEncryptedDriveManager(application)
    private val opsStore = NexusOperationalStateStore(application)
    private val localWallet = WalletManager(BaseNetworkEnvironment.BASE_MAINNET.primaryRpcUrl)
    private val bridgeRateLimiter = SlidingWindowRateLimiter(maxRequests = 30, windowMillis = 60_000L)

    private var signedRawTxCache: String? = null // Held strictly in-memory for the active draft only

    private val _state = MutableStateFlow(MainnetExecutionUiState())
    val state: StateFlow<MainnetExecutionUiState> = _state.asStateFlow()

    init {
        refreshDriveDocuments()
        loadOperationalState()
        loadKeystoreSignerPresence()
        recordMuseAudit(
            action = "ENGINE_INIT",
            classification = "IMPLEMENTED",
            summary = "Base Mainnet (Chain ID 8453) execution engine initialized. Policy: 0.05 ETH/tx · 0.10 ETH/24h. Non-autonomous mode active."
        )
    }

    private fun loadOperationalState() {
        viewModelScope.launch(Dispatchers.IO) {
            opsStore.load().onSuccess { snap ->
                if (snap != null) {
                    _state.update { cur ->
                        cur.copy(
                            universalJournalEntries = snap.journalEntries,
                            scheduledPayouts = snap.scheduledPayouts,
                            deploymentManifests = snap.deploymentManifests,
                            upgradeTimelocks = snap.upgradeTimelocks,
                            tokenIssuances = snap.tokenIssuances,
                            tokenRedemptions = snap.tokenRedemptions,
                            originPermissions = snap.originPermissions,
                            aiAgents = snap.aiAgents.ifEmpty { NexusSecurityAndAgentEngine.defaultAgents() },
                            agentHandoffs = snap.agentHandoffs,
                            devTasks = snap.devTasks.ifEmpty { DAppTransactionAndContractTools.defaultDevTasks() },
                            lastLoadedFromEncryptedStore = true
                        )
                    }
                }
            }
        }
    }

    private fun persistOperationalState() {
        val cur = _state.value
        val snapshot = NexusOperationalSnapshot(
            savedAtMillis = System.currentTimeMillis(),
            journalEntries = cur.universalJournalEntries,
            scheduledPayouts = cur.scheduledPayouts,
            deploymentManifests = cur.deploymentManifests,
            upgradeTimelocks = cur.upgradeTimelocks,
            tokenIssuances = cur.tokenIssuances,
            tokenRedemptions = cur.tokenRedemptions,
            originPermissions = cur.originPermissions,
            aiAgents = cur.aiAgents,
            agentHandoffs = cur.agentHandoffs,
            devTasks = cur.devTasks
        )
        viewModelScope.launch(Dispatchers.IO) {
            opsStore.save(snapshot)
        }
    }

    private fun loadKeystoreSignerPresence() {
        viewModelScope.launch(Dispatchers.IO) {
            val hasStored = WalletManager.hasStoredEncryptedKey(getApplication())
            _state.update { cur ->
                cur.copy(
                    hasLocalKeystoreSigner = localWallet.hasActiveSigner(),
                    walletActivation = cur.walletActivation.copy(hasStoredKeystoreKey = hasStored)
                )
            }
        }
    }

    // ==================== PHASE 1: BASE MAINNET WALLET ACTIVATION ====================

    fun connectEmbeddedKeystoreWallet() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isRefreshingChain = true, chainError = null) }
            val unlockRes = localWallet.unlockSealedKeystoreWallet(getApplication())
            unlockRes.fold(
                onSuccess = { checksumAddr ->
                    val proofRes = BaseMainnetWalletActivator.verifyEmbeddedWalletOwnershipAndSigning(localWallet)
                    val chainIdRes = rpcClient.fetchChainIdOnNetwork(BaseNetworkEnvironment.BASE_MAINNET)
                    val reportedChainId = chainIdRes.getOrNull()?.first
                    val chainValid = BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(reportedChainId).isSuccess
                    val walletSnap = if (chainValid) rpcClient.fetchWalletSnapshot(checksumAddr).getOrNull() else null
                    val proof = proofRes.getOrNull()

                    val rawSession = WalletActivationSession(
                        mode = WalletConnectionMode.EMBEDDED_KEYSTORE,
                        address = checksumAddr,
                        checksumAddress = checksumAddr,
                        hasStoredKeystoreKey = true,
                        hasUnlockedSigner = localWallet.hasActiveSigner(),
                        signingCapabilityVerified = proof?.verified == true,
                        ownershipVerified = proof?.verified == true,
                        verifiedChainId = reportedChainId,
                        chainIdVerified = chainValid,
                        lastOwnershipProof = proof,
                        connectedAtMillis = System.currentTimeMillis()
                    )
                    val evaluated = BaseMainnetWalletActivator.evaluateSessionStatus(rawSession)
                    val err = listOfNotNull(
                        proofRes.exceptionOrNull()?.localizedMessage,
                        chainIdRes.exceptionOrNull()?.localizedMessage,
                        if (reportedChainId != null && !chainValid) {
                            "Network mismatch: RPC reported chain ID $reportedChainId; Base Mainnet (8453) required."
                        } else null
                    ).firstOrNull()

                    _state.update {
                        it.copy(
                            activeWalletAddress = checksumAddr,
                            hasLocalKeystoreSigner = localWallet.hasActiveSigner(),
                            walletActivation = evaluated,
                            walletSnapshot = walletSnap ?: it.walletSnapshot,
                            isRefreshingChain = false,
                            chainError = err
                        )
                    }
                    recordMuseAudit(
                        action = "WALLET_ACTIVATE_EMBEDDED",
                        classification = if (evaluated.status == WalletActivationStatus.CONNECTED_VERIFIED) "CONFIRMED" else "PENDING",
                        summary = "Embedded Keystore wallet ${checksumAddr.take(10)}… ${evaluated.status.label} (ownership=${proof?.verified == true}, chainId=${reportedChainId ?: "unreachable"})."
                    )
                    persistRoomAudit("WALLET_PHASE1", "CONNECT_EMBEDDED", "${checksumAddr.take(12)}… · ${evaluated.status.label}")
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isRefreshingChain = false,
                            chainError = err.localizedMessage ?: "No sealed Keystore wallet available."
                        )
                    }
                }
            )
        }
    }

    /**
     * Generates a fresh secp256k1 wallet sealed inside Android Keystore AES-256-GCM.
     * NEVER exposes, logs, or stores private keys or seed phrases in UI state.
     */
    fun generateAndActivateKeystoreWallet() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isRefreshingChain = true, chainError = null) }
            val genRes = localWallet.generateAndSealWalletInKeystore(getApplication())
            genRes.fold(
                onSuccess = { checksumAddr ->
                    val proofRes = BaseMainnetWalletActivator.verifyEmbeddedWalletOwnershipAndSigning(localWallet)
                    val chainIdRes = rpcClient.fetchChainIdOnNetwork(BaseNetworkEnvironment.BASE_MAINNET)
                    val reportedChainId = chainIdRes.getOrNull()?.first
                    val chainValid = BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(reportedChainId).isSuccess
                    val proof = proofRes.getOrNull()
                    val evaluated = BaseMainnetWalletActivator.evaluateSessionStatus(
                        WalletActivationSession(
                            mode = WalletConnectionMode.EMBEDDED_KEYSTORE,
                            address = checksumAddr,
                            checksumAddress = checksumAddr,
                            hasStoredKeystoreKey = true,
                            hasUnlockedSigner = true,
                            signingCapabilityVerified = proof?.verified == true,
                            ownershipVerified = proof?.verified == true,
                            verifiedChainId = reportedChainId,
                            chainIdVerified = chainValid,
                            lastOwnershipProof = proof,
                            connectedAtMillis = System.currentTimeMillis()
                        )
                    )
                    _state.update {
                        it.copy(
                            activeWalletAddress = checksumAddr,
                            hasLocalKeystoreSigner = true,
                            walletActivation = evaluated,
                            isRefreshingChain = false,
                            chainError = chainIdRes.exceptionOrNull()?.localizedMessage
                        )
                    }
                    recordMuseAudit(
                        action = "WALLET_GENERATE_SEALED",
                        classification = "IMPLEMENTED",
                        summary = "Generated new Android Keystore-sealed wallet ${checksumAddr.take(10)}… (private key never exposed; EIP-191 proof=${proof?.verified == true})."
                    )
                    persistRoomAudit("WALLET_PHASE1", "GENERATE_SEALED", "Address ${checksumAddr.take(12)}… sealed in Android Keystore")
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isRefreshingChain = false,
                            chainError = err.localizedMessage ?: "Failed to generate sealed wallet."
                        )
                    }
                }
            )
        }
    }

    fun connectExternalWalletAddress(rawAddress: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress).getOrElse { err ->
                _state.update { it.copy(chainError = err.message ?: "Invalid EVM address.") }
                return@launch
            }
            // Clear any in-memory local signer when switching to an external watch-only address
            localWallet.disconnectWallet()
            signedRawTxCache = null
            val (challenge, nonce) = BaseMainnetWalletActivator.buildOwnershipChallenge(checksum)
            val hasStored = WalletManager.hasStoredEncryptedKey(getApplication())

            _state.update { it.copy(isRefreshingChain = true, chainError = null) }
            val chainIdRes = rpcClient.fetchChainIdOnNetwork(BaseNetworkEnvironment.BASE_MAINNET)
            val reportedChainId = chainIdRes.getOrNull()?.first
            val chainValid = BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(reportedChainId).isSuccess
            val walletSnap = if (chainValid) rpcClient.fetchWalletSnapshot(checksum).getOrNull() else null

            val evaluated = BaseMainnetWalletActivator.evaluateSessionStatus(
                WalletActivationSession(
                    mode = WalletConnectionMode.EXTERNAL_WALLET,
                    address = checksum,
                    checksumAddress = checksum,
                    hasStoredKeystoreKey = hasStored,
                    hasUnlockedSigner = false,
                    signingCapabilityVerified = false,
                    ownershipVerified = false,
                    verifiedChainId = reportedChainId,
                    chainIdVerified = chainValid,
                    activeChallenge = challenge,
                    activeChallengeNonce = nonce,
                    connectedAtMillis = System.currentTimeMillis()
                )
            )
            _state.update {
                it.copy(
                    activeWalletAddress = checksum,
                    hasLocalKeystoreSigner = false,
                    walletActivation = evaluated,
                    walletSnapshot = walletSnap ?: it.walletSnapshot,
                    isRefreshingChain = false,
                    chainError = chainIdRes.exceptionOrNull()?.localizedMessage
                )
            }
            recordMuseAudit(
                action = "WALLET_CONNECT_EXTERNAL",
                classification = "IMPLEMENTED",
                summary = "Connected external wallet ${checksum.take(10)}… (watch-only until EIP-191 challenge signed; chainId=${reportedChainId ?: "pending"})."
            )
        }
    }

    fun verifyEmbeddedOwnershipProof() {
        viewModelScope.launch(Dispatchers.IO) {
            val proofRes = BaseMainnetWalletActivator.verifyEmbeddedWalletOwnershipAndSigning(localWallet)
            proofRes.fold(
                onSuccess = { proof ->
                    _state.update { cur ->
                        val updated = BaseMainnetWalletActivator.evaluateSessionStatus(
                            cur.walletActivation.copy(
                                hasUnlockedSigner = true,
                                signingCapabilityVerified = true,
                                ownershipVerified = true,
                                lastOwnershipProof = proof
                            )
                        )
                        cur.copy(walletActivation = updated, chainError = null)
                    }
                    recordMuseAudit(
                        action = "WALLET_EIP191_VERIFIED",
                        classification = "CONFIRMED",
                        summary = "Embedded wallet EIP-191 ownership & signing verified (${proof.recoveredAddress.take(10)}…, nonce ${proof.nonceHex.take(10)}…)."
                    )
                },
                onFailure = { err ->
                    _state.update { it.copy(chainError = err.message ?: "EIP-191 ownership proof failed.") }
                }
            )
        }
    }

    fun verifyExternalOwnershipSignature(signatureHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val session = _state.value.walletActivation
            val challenge = session.activeChallenge
            val nonce = session.activeChallengeNonce.orEmpty()
            if (challenge.isNullOrBlank() || session.checksumAddress.isBlank()) {
                _state.update { it.copy(chainError = "Connect an external address first to generate an EIP-191 challenge.") }
                return@launch
            }
            BaseMainnetWalletActivator.verifyExternalWalletOwnershipProof(
                expectedAddress = session.checksumAddress,
                challengeMessage = challenge,
                signatureHex = signatureHex,
                nonceHex = nonce
            ).fold(
                onSuccess = { proof ->
                    _state.update { cur ->
                        val updated = BaseMainnetWalletActivator.evaluateSessionStatus(
                            cur.walletActivation.copy(
                                ownershipVerified = true,
                                signingCapabilityVerified = true,
                                activeChallenge = null,
                                activeChallengeNonce = null,
                                lastOwnershipProof = proof
                            )
                        )
                        cur.copy(walletActivation = updated, chainError = null)
                    }
                    recordMuseAudit(
                        action = "WALLET_EXTERNAL_EIP191_VERIFIED",
                        classification = "CONFIRMED",
                        summary = "External wallet EIP-191 ownership verified via ECDSA recovery (${proof.recoveredAddress.take(10)}…)."
                    )
                    persistRoomAudit("WALLET_PHASE1", "VERIFY_EXTERNAL_SIG", "Verified ${proof.recoveredAddress.take(12)}…")
                },
                onFailure = { err ->
                    _state.update { it.copy(chainError = err.message ?: "External signature verification failed.") }
                    recordMuseAudit("WALLET_EIP191_REJECTED", "BLOCKED", err.message ?: "Signature mismatch")
                }
            )
        }
    }

    fun disconnectWallet() {
        localWallet.disconnectWallet()
        signedRawTxCache = null
        val hasStored = WalletManager.hasStoredEncryptedKey(getApplication())
        val disconnected = BaseMainnetWalletActivator.buildDisconnectedSession(hasStoredKeystoreKey = hasStored)
        _state.update { cur ->
            cur.copy(
                hasLocalKeystoreSigner = false,
                walletActivation = disconnected,
                walletSnapshot = null,
                pipeline = cur.pipeline.copy(userAuthorized = false, authorizedAtMillis = null),
                chainError = null,
                pipelineBanner = "Wallet disconnected. In-memory signer cleared and draft authorization reset."
            )
        }
        recordMuseAudit(
            action = "WALLET_DISCONNECTED",
            classification = "IMPLEMENTED",
            summary = "Wallet disconnected by user. In-memory signer & pending authorization cleared."
        )
        persistRoomAudit("WALLET_PHASE1", "DISCONNECT", "Session disconnected and in-memory signer cleared")
    }

    fun syncWalletAddress(address: String) {
        val clean = address.trim()
        if (AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(clean)) {
            _state.update { it.copy(activeWalletAddress = clean) }
        }
    }

    fun recomputeIpAndVaultReport(
        assets: List<AssetEntity>,
        vaultPositions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>,
        walletAddress: String = _state.value.activeWalletAddress
    ) {
        val report = IpAccountingAndReconciliationEngine.buildMasterReport(
            assets = assets,
            vaultPositions = vaultPositions,
            trackedTransactions = trackedTransactions,
            appraisals = _state.value.appraisalAnnotations,
            expectedOwnerWallet = walletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS },
            catalogContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS
        )
        _state.update { it.copy(masterReport = report) }
    }

    fun recordIndependentAppraisal(
        assetId: Long,
        appraisedUsdRaw: String,
        appraiserName: String,
        appraisalDateIso: String,
        notes: String,
        assets: List<AssetEntity>,
        vaultPositions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>
    ) {
        val usd = appraisedUsdRaw.trim().toDoubleOrNull()
        if (usd == null || !usd.isFinite() || usd < 0.0) {
            _state.update { it.copy(pipelineError = "Enter a valid non-negative independent appraisal USD value.") }
            return
        }
        val cleanAppraiser = appraiserName.trim().ifBlank { "Third-Party Appraiser" }
        val annotation = AppraisalAnnotation(
            assetId = assetId,
            source = ValuationSource.INDEPENDENT_APPRAISAL,
            independentAppraisalUsd = usd,
            appraiserName = cleanAppraiser,
            appraisalDateIso = appraisalDateIso.trim().ifBlank { "2026-12-06" },
            notes = notes.trim()
        )
        val updatedMap = _state.value.appraisalAnnotations + (assetId to annotation)
        _state.update { it.copy(appraisalAnnotations = updatedMap, pipelineError = null) }
        recomputeIpAndVaultReport(assets, vaultPositions, trackedTransactions)
        recordMuseAudit(
            action = "RECORD_INDEPENDENT_APPRAISAL",
            classification = "IMPLEMENTED",
            summary = "Asset #$assetId independent appraisal recorded ($${String.format(Locale.US, "%.2f", usd)} by $cleanAppraiser); owner-defined value preserved separately."
        )
        persistRoomAudit("IP_ACCOUNTING", "INDEPENDENT_APPRAISAL", "Asset #$assetId appraised at $${String.format(Locale.US, "%.2f", usd)} by $cleanAppraiser")
    }

    // ==================== BASE MAINNET RPC & WALLET INSPECTION ====================

    fun inspectBaseMainnetAndWallet() {
        viewModelScope.launch(Dispatchers.IO) {
            val wallet = _state.value.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            _state.update { it.copy(isRefreshingChain = true, chainError = null) }
            val netRes = rpcClient.fetchNetworkStatus(BaseNetworkEnvironment.BASE_MAINNET)
            val walRes = rpcClient.fetchWalletSnapshot(wallet)
            val conRes = rpcClient.inspectContractOnNetwork(
                BaseNetworkEnvironment.BASE_MAINNET,
                AnikaConstants.GARCIA_CONTRACT_ADDRESS
            )
            val err = listOfNotNull(
                netRes.exceptionOrNull()?.localizedMessage,
                walRes.exceptionOrNull()?.localizedMessage,
                conRes.exceptionOrNull()?.localizedMessage
            ).firstOrNull()

            _state.update { cur ->
                val reportedChain = netRes.getOrNull()?.reportedChainId
                val chainOk = BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(reportedChain).isSuccess
                val refreshedActivation = if (cur.walletActivation.mode != WalletConnectionMode.NONE) {
                    BaseMainnetWalletActivator.evaluateSessionStatus(
                        cur.walletActivation.copy(
                            verifiedChainId = reportedChain ?: cur.walletActivation.verifiedChainId,
                            chainIdVerified = if (reportedChain != null) chainOk else cur.walletActivation.chainIdVerified
                        )
                    )
                } else {
                    cur.walletActivation.copy(
                        verifiedChainId = reportedChain ?: cur.walletActivation.verifiedChainId,
                        chainIdVerified = if (reportedChain != null) chainOk else cur.walletActivation.chainIdVerified
                    )
                }
                cur.copy(
                    isRefreshingChain = false,
                    walletActivation = refreshedActivation,
                    networkStatus = netRes.getOrNull() ?: cur.networkStatus,
                    walletSnapshot = walRes.getOrNull() ?: cur.walletSnapshot,
                    catalogContractInspection = conRes.getOrNull() ?: cur.catalogContractInspection,
                    chainError = err
                )
            }
            val blockStr = netRes.getOrNull()?.let { "block #${it.blockNumber} (${it.gasPriceGwei} gwei, chain ${it.reportedChainId ?: it.expectedChainId})" }
                ?: "RPC unreachable ($err)"
            val balStr = walRes.getOrNull()?.let { "${it.ethBalance.stripTrailingZeros().toPlainString()} ETH, nonce ${it.transactionCount}" }
                ?: "balance unavailable"
            val codeStr = conRes.getOrNull()?.let { if (it.isDeployed) "${it.bytecodeBytes}B bytecode deployed" else "0B bytecode (EOA / undeployed)" }
                ?: "contract check pending"
            recordMuseAudit(
                action = "INSPECT_BASE_MAINNET",
                classification = if (netRes.isSuccess) "CONFIRMED" else "PENDING",
                summary = "Base 8453: $blockStr · Wallet ${wallet.take(10)}…: $balStr · Catalog: $codeStr"
            )
            _state.update { it.copy(museLastReport = "Base Mainnet 8453: $blockStr\nWallet ${wallet.take(14)}…: $balStr\nAnikaIPCatalog (${AnikaConstants.GARCIA_CONTRACT_ADDRESS.take(14)}…): $codeStr") }
        }
    }

    // ==================== 10-STEP MAINNET TRANSACTION ENGINE ====================

    fun buildAndSimulateTransaction(
        toAddress: String,
        valueEthRaw: String,
        calldataHexRaw: String,
        note: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            signedRawTxCache = null
            val from = _state.value.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
            val draft = BaseMainnetTransactionEngine.buildAndValidateDraft(
                fromAddress = from,
                toAddress = toAddress,
                valueEthRaw = valueEthRaw,
                calldataHexRaw = calldataHexRaw,
                note = note,
                spendHistory = _state.value.spendHistory,
                chainId = BaseMainnetTransactionEngine.REQUIRED_CHAIN_ID
            )
            _state.update {
                it.copy(
                    pipeline = draft,
                    isRunningPipelineStep = draft.finalStatus != TxStageOutcome.FAILED,
                    pipelineError = null,
                    pipelineBanner = "Built & validated draft ${draft.draftId}."
                )
            }
            if (draft.finalStatus == TxStageOutcome.FAILED) {
                recordMuseAudit("TX_VALIDATE_FAILED", "BLOCKED", "Draft ${draft.draftId} failed parameter validation.")
                return@launch
            }

            val simRes = rpcClient.simulateTransactionOnNetwork(
                network = BaseNetworkEnvironment.BASE_MAINNET,
                fromAddress = from,
                toAddress = draft.toAddress,
                valueWei = draft.valueWei,
                dataHex = draft.calldataHex
            )
            val updated = simRes.fold(
                onSuccess = { sim ->
                    BaseMainnetTransactionEngine.applySimulationResult(
                        state = draft,
                        succeeded = sim.succeeded,
                        endpointUsed = sim.endpointUsed,
                        returnDataHex = sim.returnDataHex,
                        estimatedGasUnits = sim.estimatedGasUnits,
                        gasPriceWei = sim.gasPriceWei,
                        estimatedFeeEth = sim.estimatedFeeEth,
                        failureReason = sim.failureReason
                    )
                },
                onFailure = { err ->
                    BaseMainnetTransactionEngine.applySimulationResult(
                        state = draft,
                        succeeded = false,
                        endpointUsed = BaseNetworkEnvironment.BASE_MAINNET.primaryRpcUrl,
                        returnDataHex = "0x",
                        estimatedGasUnits = 0L,
                        gasPriceWei = BigInteger.ZERO,
                        estimatedFeeEth = BigDecimal.ZERO,
                        failureReason = err.localizedMessage ?: "RPC simulation error"
                    )
                }
            )
            _state.update {
                it.copy(
                    pipeline = updated,
                    isRunningPipelineStep = false,
                    pipelineBanner = when (updated.finalStatus) {
                        TxStageOutcome.AWAITING_AUTH -> "Simulation passed (${updated.estimatedGasUnits} gas). Explicit user authorization required before signing."
                        TxStageOutcome.BLOCKED_POLICY -> updated.policyVerdict?.reason
                        else -> "Simulation did not pass — review details below."
                    }
                )
            }
            recordMuseAudit(
                action = "TX_SIMULATE",
                classification = if (updated.finalStatus == TxStageOutcome.BLOCKED_POLICY) "BLOCKED" else "SIMULATED",
                summary = "Draft ${updated.draftId}: to=${updated.toAddress.take(12)}… val=${updated.valueEth.stripTrailingZeros().toPlainString()} ETH gas=${updated.estimatedGasUnits} outcome=${updated.finalStatus.label}"
            )
        }
    }

    fun authorizeActiveDraft() {
        val current = _state.value.pipeline
        BaseMainnetTransactionEngine.grantExplicitUserAuthorization(current).fold(
            onSuccess = { authorized ->
                _state.update {
                    it.copy(
                        pipeline = authorized,
                        pipelineBanner = "Explicit operator authorization recorded. Ready to sign via connected wallet.",
                        pipelineError = null
                    )
                }
                recordMuseAudit(
                    action = "TX_USER_AUTHORIZED",
                    classification = "IMPLEMENTED",
                    summary = "Operator explicitly authorized draft ${authorized.draftId} (${authorized.valueEth.stripTrailingZeros().toPlainString()} ETH to ${authorized.toAddress.take(12)}…)."
                )
            },
            onFailure = { err ->
                _state.update { it.copy(pipelineError = err.message ?: "Authorization rejected.") }
            }
        )
    }

    fun signAndBroadcastWithLocalKeystore() {
        viewModelScope.launch(Dispatchers.IO) {
            val current = _state.value.pipeline
            if (!current.userAuthorized) {
                _state.update { it.copy(pipelineError = "Blocked: explicit user authorization (Step 5) is required before signing.") }
                return@launch
            }
            val verdict = BaseMainnetTransactionEngine.evaluatePolicy(current.valueEth, _state.value.spendHistory)
            if (!verdict.allowed) {
                _state.update { it.copy(pipelineError = verdict.reason) }
                recordMuseAudit("TX_POLICY_BLOCKED", "BLOCKED", verdict.reason)
                return@launch
            }
            if (_state.value.walletActivation.status == WalletActivationStatus.DISCONNECTED || !localWallet.hasActiveSigner()) {
                _state.update {
                    it.copy(
                        pipelineError = "Wallet disconnected or locked. Unlock your embedded Keystore signer on the Wallet Activation tab, or use 'Send to External Wallet (EIP-681)'."
                    )
                }
                return@launch
            }
            val liveChainId = rpcClient.fetchChainIdOnNetwork(BaseNetworkEnvironment.BASE_MAINNET).getOrNull()?.first
            BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(liveChainId).onFailure { err ->
                _state.update { it.copy(pipelineError = err.message ?: "Base Mainnet (Chain ID 8453) check failed.") }
                recordMuseAudit("TX_CHAIN_BLOCKED", "BLOCKED", err.message ?: "Chain ID mismatch")
                return@launch
            }

            _state.update { it.copy(isRunningPipelineStep = true, pipelineError = null) }
            val signerAddr = localWallet.getActiveAddress() ?: current.fromAddress
            val onChainNonce = rpcClient.fetchNonceOnNetwork(BaseNetworkEnvironment.BASE_MAINNET, signerAddr)
                .getOrElse { err ->
                    _state.update { it.copy(isRunningPipelineStep = false, pipelineError = "Nonce fetch failed: ${err.localizedMessage}") }
                    return@launch
                }
            val nonce = current.nonce ?: BaseMainnetTransactionEngine.resolveNextNonce(
                onChainNonce = onChainNonce,
                pendingEntries = _state.value.pendingNonceEntries
            )
            val gasLimit = BigInteger.valueOf((current.estimatedGasUnits.takeIf { it > 0L } ?: 21_000L) * 12L / 10L)
            val gasPrice = current.gasPriceWei.takeIf { it > BigInteger.ZERO } ?: BigInteger.valueOf(15_000_000L)

            val signedHex = localWallet.signEip155TransactionHex(
                toAddress = current.toAddress,
                valueWei = current.valueWei,
                dataHex = current.calldataHex,
                nonce = nonce,
                gasPriceWei = gasPrice,
                gasLimit = gasLimit,
                chainId = BaseMainnetTransactionEngine.REQUIRED_CHAIN_ID,
                userAuthorized = true
            ).getOrElse { err ->
                _state.update { it.copy(isRunningPipelineStep = false, pipelineError = "Signing failed: ${err.localizedMessage}") }
                return@launch
            }

            signedRawTxCache = signedHex
            val signedState = BaseMainnetTransactionEngine.recordSignedTransaction(current, nonce, signedHex)
                .getOrElse { err ->
                    _state.update { it.copy(isRunningPipelineStep = false, pipelineError = err.message) }
                    return@launch
                }
            _state.update { it.copy(pipeline = signedState, pipelineBanner = "Signed EIP-155 tx (nonce $nonce). Broadcasting…") }

            val broadcastRes = rpcClient.broadcastRawTransactionOnNetwork(BaseNetworkEnvironment.BASE_MAINNET, signedHex)
            signedRawTxCache = null
            broadcastRes.fold(
                onSuccess = { (txHash, endpoint) ->
                    val afterBroadcast = BaseMainnetTransactionEngine.recordBroadcastSubmitted(signedState, txHash, endpoint)
                        .getOrThrow()
                    val rowId = persistTrackedTx(
                        txHash = txHash,
                        target = afterBroadcast.toAddress,
                        note = afterBroadcast.note.ifBlank { "10-step Mainnet tx (${afterBroadcast.draftId})" },
                        status = "PENDING",
                        blockNumber = null
                    )
                    val spendEntry = EthSpendLogEntry(txHash, afterBroadcast.valueEth, System.currentTimeMillis(), "PENDING")
                    val nonceEntry = BaseMainnetTransactionEngine.PendingNonceEntry(
                        nonce = nonce,
                        txHash = txHash,
                        gasPriceWei = gasPrice,
                        toAddress = afterBroadcast.toAddress,
                        valueEth = afterBroadcast.valueEth,
                        calldataHex = afterBroadcast.calldataHex
                    )
                    _state.update {
                        it.copy(
                            pipeline = afterBroadcast,
                            spendHistory = listOf(spendEntry) + it.spendHistory,
                            pendingNonceEntries = listOf(nonceEntry) + it.pendingNonceEntries.filterNot { p -> p.nonce == nonce },
                            isRunningPipelineStep = false,
                            pipelineBanner = "Broadcast submitted ($txHash, nonce $nonce). Logged as PENDING (#$rowId) until actual Base Mainnet receipt arrives."
                        )
                    }
                    recordMuseAudit("TX_BROADCAST", "PENDING", "Broadcast $txHash (nonce $nonce) via $endpoint (awaiting receipt).")
                    verifyTransactionReceipt(txHash)
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isRunningPipelineStep = false,
                            pipelineError = "Broadcast rejected by Base Mainnet RPC: ${err.localizedMessage}"
                        )
                    }
                    recordMuseAudit("TX_BROADCAST_FAILED", "BLOCKED", "RPC rejected broadcast: ${err.localizedMessage}")
                }
            )
        }
    }

    /**
     * Executes Steps 8, 9, and 10: fetches actual Base Mainnet eth_getTransactionReceipt,
     * verifies status (0x1 confirmed / 0x0 reverted / null pending), and updates Room ledger.
     */
    fun verifyTransactionReceipt(txHashRaw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val validHash = TxHashValidator.validateForVerification(txHashRaw).getOrElse { err ->
                _state.update { it.copy(pipelineError = err.message) }
                return@launch
            }
            _state.update { it.copy(isRunningPipelineStep = true, pipelineError = null) }
            val call = rpcClient.fetchTransactionReceipt(validHash)
            val parsed = rpcClient.parseReceipt(validHash, call)
            val gasUsed = call.jsonResult?.optJSONObject("result")?.optString("gasUsed")
                ?.removePrefix("0x")?.toLongOrNull(16)

            val receiptInput = parsed?.let {
                ReceiptVerificationInput(
                    txHash = validHash,
                    statusHex = it.statusHex,
                    blockNumber = it.blockNumber,
                    gasUsed = gasUsed,
                    endpointUsed = it.endpointUsed
                )
            }
            val current = _state.value.pipeline.let { st ->
                if (st.broadcastTxHash.isNullOrBlank()) {
                    BaseMainnetTransactionEngine.recordBroadcastSubmitted(st, validHash, call.endpointUrl)
                        .getOrDefault(st.copy(broadcastTxHash = validHash))
                } else st
            }
            val afterReceipt = BaseMainnetTransactionEngine.applyReceipt(current, receiptInput)
            val dbStatus = when (afterReceipt.finalStatus) {
                TxStageOutcome.CONFIRMED -> "CONFIRMED"
                TxStageOutcome.REVERTED -> "REVERTED"
                else -> "PENDING"
            }
            val rowId = persistTrackedTx(
                txHash = validHash,
                target = afterReceipt.toAddress,
                note = afterReceipt.note.ifBlank { "Verified via 10-step Mainnet engine" },
                status = dbStatus,
                blockNumber = afterReceipt.receiptBlockNumber
            )
            val recorded = BaseMainnetTransactionEngine.markLedgerRecorded(
                afterReceipt,
                "Recorded in tracked_transactions (#$rowId) as $dbStatus" +
                    (afterReceipt.receiptBlockNumber?.let { " · block #$it" } ?: " (awaiting mining)")
            )
            persistRoomAudit(
                "MAINNET_TX",
                "RECEIPT_$dbStatus",
                "$validHash -> $dbStatus" + (afterReceipt.receiptBlockNumber?.let { " in block #$it" } ?: "")
            )
            recordMuseAudit(
                action = "VERIFY_RECEIPT",
                classification = if (dbStatus == "CONFIRMED") "CONFIRMED" else "PENDING",
                summary = "Tx ${validHash.take(14)}… -> $dbStatus" + (afterReceipt.receiptBlockNumber?.let { " (Base block #$it)" } ?: " (no mined receipt yet)")
            )
            var ledgerReconciledCount = 0
            _state.update { cur ->
                val updatedJournal = if (receiptInput != null) {
                    cur.universalJournalEntries.map { je ->
                        if (je.onChainTxHash.equals(validHash, ignoreCase = true) &&
                            je.settlementStatus == JournalSettlementStatus.PENDING_UNSETTLED
                        ) {
                            val next = UniversalDoubleEntryLedgerEngine.applyMainnetReceiptToEntry(je, receiptInput)
                            if (next.settlementStatus != je.settlementStatus) ledgerReconciledCount++
                            next
                        } else je
                    }
                } else cur.universalJournalEntries
                val updatedPendingNonces = if (dbStatus == "CONFIRMED" || dbStatus == "REVERTED") {
                    cur.pendingNonceEntries.filterNot { it.txHash.equals(validHash, ignoreCase = true) }
                } else cur.pendingNonceEntries
                cur.copy(
                    pipeline = recorded,
                    universalJournalEntries = updatedJournal,
                    pendingNonceEntries = updatedPendingNonces,
                    spendHistory = cur.spendHistory.map {
                        if (it.txHash.equals(validHash, ignoreCase = true)) it.copy(status = dbStatus) else it
                    },
                    isRunningPipelineStep = false,
                    pipelineBanner = "Receipt verification result: $dbStatus" +
                        (afterReceipt.receiptBlockNumber?.let { " · Base block #$it" } ?: " (not yet mined on Base 8453)") +
                        (if (ledgerReconciledCount > 0) " · Reconciled $ledgerReconciledCount ledger entry(ies)." else "")
                )
            }
            if (ledgerReconciledCount > 0) {
                persistOperationalState()
                recordMuseAudit("LEDGER_RECEIPT_RECONCILED", if (dbStatus == "CONFIRMED") "CONFIRMED" else "BLOCKED", "Reconciled $ledgerReconciledCount journal entry(ies) for $validHash -> $dbStatus.")
            }
        }
    }

    fun prepareSpeedUpForPendingTx(txHash: String) {
        val stuck = _state.value.pendingNonceEntries.firstOrNull { it.txHash.equals(txHash, ignoreCase = true) }
            ?: run {
                _state.update { it.copy(pipelineError = "No active pending nonce metadata for ${txHash.take(12)}…; only current-session pending broadcasts can be sped up automatically.") }
                return
            }
        val from = _state.value.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
        val replacement = BaseMainnetTransactionEngine.buildSpeedUpReplacementDraft(
            fromAddress = from,
            stuck = stuck,
            networkGasPriceWei = _state.value.pipeline.gasPriceWei,
            spendHistory = _state.value.spendHistory
        )
        _state.update {
            it.copy(
                pipeline = replacement,
                pipelineError = null,
                pipelineBanner = "Prepared SPEED-UP draft reusing nonce ${stuck.nonce} with >= +15% gas bump. Explicit authorization required before signing."
            )
        }
        recordMuseAudit("TX_NONCE_SPEEDUP_DRAFT", "PENDING", "Prepared replacement for nonce ${stuck.nonce} (${txHash.take(12)}…).")
    }

    fun prepareCancelForPendingTx(txHash: String) {
        val stuck = _state.value.pendingNonceEntries.firstOrNull { it.txHash.equals(txHash, ignoreCase = true) }
            ?: run {
                _state.update { it.copy(pipelineError = "No active pending nonce metadata for ${txHash.take(12)}….") }
                return
            }
        val from = _state.value.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
        val replacement = BaseMainnetTransactionEngine.buildCancelReplacementDraft(
            fromAddress = from,
            stuck = stuck,
            networkGasPriceWei = _state.value.pipeline.gasPriceWei
        )
        _state.update {
            it.copy(
                pipeline = replacement,
                pipelineError = null,
                pipelineBanner = "Prepared 0 ETH self-transfer CANCEL draft reusing nonce ${stuck.nonce}. Explicit authorization required before signing."
            )
        }
        recordMuseAudit("TX_NONCE_CANCEL_DRAFT", "PENDING", "Prepared cancel draft for nonce ${stuck.nonce} (${txHash.take(12)}…).")
    }

    // ==================== META MUSE INTEGRATED AGENT ACTIONS ====================

    fun runMuseFullIpAndVaultAudit(
        assets: List<AssetEntity>,
        vaultPositions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>
    ) {
        recomputeIpAndVaultReport(assets, vaultPositions, trackedTransactions)
        val report = _state.value.masterReport ?: return
        val summary = buildString {
            appendLine("META MUSE AUDIT COMPLETE · BASE 8453")
            appendLine("Assets: ${report.totalAssets} (0 omitted) · Receipt-Anchored: ${report.totalAnchored}")
            appendLine("Owner-Defined: $${String.format(Locale.US, "%.2f", report.totalOwnerDefinedUsd)} | Independent: $${String.format(Locale.US, "%.2f", report.totalIndependentAppraisedUsd)} (${report.independentAppraisedAssetCount} appraised)")
            appendLine("Music Catalog: ${report.musicReport.registeredMusicAssetCount} registered / ${report.musicReport.bundledPublicSunoCount} bundled public Suno")
            appendLine("Vault Positions: ${report.vaultReport.activeLockedPositions} locked · Debt $${String.format(Locale.US, "%.2f", report.vaultReport.totalOutstandingDebtUsd)} · Orphans ${report.vaultReport.orphanVaultPositions.size}")
            appendLine("Duplicates: ${report.duplicates.size} groups · Discrepancies: ${report.vaultReport.discrepancies.size}")
        }.trim()
        recordMuseAudit("MUSE_IP_VAULT_AUDIT", "IMPLEMENTED", "Audited ${report.totalAssets} assets, ${report.vaultReport.totalVaultPositions} vault positions, ${report.vaultReport.discrepancies.size} discrepancies.")
        persistRoomAudit("META_MUSE", "FULL_IP_VAULT_AUDIT", "${report.totalAssets} assets · ${report.vaultReport.discrepancies.size} discrepancies")
        _state.update { it.copy(museLastReport = summary) }
    }

    fun runMuseVerifyPendingReceipts(trackedTransactions: List<TrackedTransactionEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            val pending = trackedTransactions.filter {
                it.status.equals("PENDING", ignoreCase = true) && TxHashValidator.isValidBaseTxHash(it.txHash)
            }
            if (pending.isEmpty()) {
                _state.update { it.copy(museLastReport = "No PENDING Base Mainnet transactions awaiting receipt verification.") }
                return@launch
            }
            _state.update { it.copy(museAgentBusy = true) }
            var confirmed = 0
            var reverted = 0
            var stillPending = 0
            for (tx in pending.take(10)) {
                val call = rpcClient.fetchTransactionReceipt(tx.txHash)
                val parsed = rpcClient.parseReceipt(tx.txHash, call)
                when {
                    parsed?.statusHex.equals("0x1", ignoreCase = true) && (parsed?.blockNumber ?: 0L) > 0L -> {
                        database.trackedTransactionDao().updateReceiptStatus(tx.id, "CONFIRMED", parsed?.blockNumber)
                        val rec = ReceiptVerificationInput(tx.txHash, "0x1", parsed?.blockNumber, null, parsed?.endpointUsed.orEmpty())
                        _state.update { cur ->
                            cur.copy(
                                universalJournalEntries = cur.universalJournalEntries.map { je ->
                                    if (je.onChainTxHash.equals(tx.txHash, ignoreCase = true)) {
                                        UniversalDoubleEntryLedgerEngine.applyMainnetReceiptToEntry(je, rec)
                                    } else je
                                }
                            )
                        }
                        confirmed++
                    }
                    parsed?.statusHex.equals("0x0", ignoreCase = true) && (parsed?.blockNumber ?: 0L) > 0L -> {
                        database.trackedTransactionDao().updateReceiptStatus(tx.id, "REVERTED", parsed?.blockNumber)
                        val rec = ReceiptVerificationInput(tx.txHash, "0x0", parsed?.blockNumber, null, parsed?.endpointUsed.orEmpty())
                        _state.update { cur ->
                            cur.copy(
                                universalJournalEntries = cur.universalJournalEntries.map { je ->
                                    if (je.onChainTxHash.equals(tx.txHash, ignoreCase = true)) {
                                        UniversalDoubleEntryLedgerEngine.applyMainnetReceiptToEntry(je, rec)
                                    } else je
                                }
                            )
                        }
                        reverted++
                    }
                    else -> stillPending++
                }
            }
            if (confirmed > 0 || reverted > 0) persistOperationalState()
            val msg = "Receipt sweep checked ${pending.take(10).size} pending tx(s): $confirmed CONFIRMED · $reverted REVERTED · $stillPending still PENDING."
            recordMuseAudit("MUSE_RECEIPT_SWEEP", if (confirmed > 0) "CONFIRMED" else "PENDING", msg)
            _state.update { it.copy(museAgentBusy = false, museLastReport = msg) }
        }
    }

    fun runMuseMissingDocsAudit() {
        val report = _state.value.masterReport
        if (report == null) {
            _state.update { it.copy(museLastReport = "Run IP & Vault audit first to load registry records.") }
            return
        }
        val docCounts = DriveFilenameGuard.indexDocumentsByIpRecord(_state.value.driveDocuments)
            .mapValues { it.value.size }
        val missing = IpAccountingAndReconciliationEngine.findAssetsMissingOwnershipDocs(report, docCounts)
        val eligibleCount = report.records.count { r ->
            val dupIds = report.duplicates.flatMap { it.assetRowIds }.toSet()
            IpAccountingAndReconciliationEngine.evaluateTokenizationEligibility(
                record = r,
                duplicateRowIds = dupIds,
                linkedDriveDocCount = docCounts[r.recordIdHex.lowercase(Locale.US)] ?: 0
            ).eligible
        }
        val summary = buildString {
            appendLine("OWNERSHIP DOC & TOKENIZATION READINESS AUDIT")
            appendLine("Registry Assets: ${report.totalAssets} · Tokenization-Ready: $eligibleCount · Missing Drive Docs: ${missing.size}")
            missing.take(5).forEach { m ->
                appendLine("• #${m.rowId} ${m.title} (${m.recordIdHex.take(12)}…)")
            }
            if (missing.size > 5) append("…and ${missing.size - 5} more asset(s) awaiting ownership documentation in Nexus Drive.")
        }.trim()
        recordMuseAudit("MUSE_DOC_GAP_AUDIT", "IMPLEMENTED", "Scanned ${report.totalAssets} assets: ${missing.size} missing Nexus Drive ownership docs.")
        _state.update { it.copy(museLastReport = summary) }
    }

    // ==================== WEB3 BROWSER & ENCRYPTED DRIVE ====================

    fun navigateBrowserTo(rawUrl: String) {
        Web3DAppUrlGuard.validateDAppUrl(rawUrl).fold(
            onSuccess = { validUrl ->
                val origin = Web3DAppUrlGuard.extractOrigin(validUrl)
                val risk = Web3DAppUrlGuard.assessDAppRisk(validUrl)
                _state.update { cur ->
                    val perms = if (origin in cur.originPermissions) {
                        cur.originPermissions
                    } else {
                        cur.originPermissions + (origin to DAppOriginPermission(origin = origin))
                    }
                    cur.copy(
                        currentBrowserUrl = validUrl,
                        browserRiskAssessment = risk,
                        browserError = null,
                        originPermissions = perms
                    )
                }
                val riskTag = if (risk.level == Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING) "BLOCKED" else "IMPLEMENTED"
                recordMuseAudit("WEB3_BROWSER_NAV", riskTag, "Loaded $origin (${risk.level.label}).")
            },
            onFailure = { err ->
                _state.update { it.copy(browserError = err.message ?: "Unsafe URL blocked.") }
                recordMuseAudit("WEB3_BROWSER_BLOCKED", "BLOCKED", "Blocked URL attempt: ${err.message}")
            }
        )
    }

    fun enqueueDAppBridgeRequest(requestId: String, method: String, paramsJson: String) {
        val origin = Web3DAppUrlGuard.extractOrigin(_state.value.currentBrowserUrl)
        if (!bridgeRateLimiter.tryAcquire("dapp:$origin")) {
            _state.update {
                it.copy(
                    browserError = "Rate limit exceeded for $origin (max 30 requests/min).",
                    rateLimitRemaining = bridgeRateLimiter.remaining("dapp:$origin")
                )
            }
            recordMuseAudit("DAPP_RATE_LIMITED", "BLOCKED", "Throttled $method from $origin")
            return
        }
        val safeMethod = method.trim()
        if (safeMethod != "eth_sendTransaction" && safeMethod != "personal_sign") return
        val req = PendingDAppRequest(
            requestId = requestId.take(64),
            origin = origin,
            method = safeMethod,
            paramsJson = paramsJson.take(4096)
        )
        _state.update { cur ->
            cur.copy(
                pendingDAppRequests = (listOf(req) + cur.pendingDAppRequests).take(10),
                rateLimitRemaining = bridgeRateLimiter.remaining("dapp:$origin")
            )
        }
        recordMuseAudit("DAPP_BRIDGE_REQ", "PENDING", "Queued $safeMethod from $origin awaiting explicit approval.")
    }

    fun dismissDAppBridgeRequest(requestId: String, approvedForSimulation: Boolean) {
        val target = _state.value.pendingDAppRequests.firstOrNull { it.requestId == requestId }
        _state.update { cur ->
            cur.copy(pendingDAppRequests = cur.pendingDAppRequests.filterNot { it.requestId == requestId })
        }
        if (target != null) {
            if (approvedForSimulation && target.method == "eth_sendTransaction") {
                DAppTransactionAndContractTools.parseEthSendTransactionParams(target.paramsJson).fold(
                    onSuccess = { parsed ->
                        buildAndSimulateTransaction(
                            toAddress = parsed.toAddress,
                            valueEthRaw = parsed.valueEth.toPlainString(),
                            calldataHexRaw = parsed.calldataHex,
                            note = "DApp ${target.origin}: ${parsed.summary}"
                        )
                        _state.update { it.copy(browserError = null, pipelineBanner = "Loaded dApp request from ${target.origin} into 10-step engine (${parsed.summary}).") }
                        recordMuseAudit("DAPP_TX_SIMULATED", "SIMULATED", "${target.origin} -> ${parsed.summary}")
                    },
                    onFailure = { err ->
                        _state.update { it.copy(browserError = "Invalid dApp eth_sendTransaction payload: ${err.message}") }
                        recordMuseAudit("DAPP_TX_INVALID", "BLOCKED", "${target.origin}: ${err.message}")
                    }
                )
            } else {
                recordMuseAudit(
                    action = if (approvedForSimulation) "DAPP_REQ_ROUTED" else "DAPP_REQ_REJECTED",
                    classification = if (approvedForSimulation) "PENDING" else "BLOCKED",
                    summary = "${target.method} from ${target.origin} ${if (approvedForSimulation) "routed to native authorization engine" else "rejected (EIP-1193 4001)"}."
                )
            }
        }
    }

    fun inspectBrowserAddressOrToken(rawAddress: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = rawAddress.trim()
            if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(clean)) {
                _state.update { it.copy(inspectedAddressSummary = "Invalid EVM address format (expected 0x + 40 hex chars).", inspectedTokenSummary = null) }
                return@launch
            }
            val walRes = rpcClient.fetchWalletSnapshot(clean)
            val codeRes = rpcClient.inspectContractOnNetwork(BaseNetworkEnvironment.BASE_MAINNET, clean)
            val summary = buildString {
                appendLine("BASE MAINNET (8453) INSPECTOR · ${clean.take(14)}…${clean.takeLast(4)}")
                walRes.getOrNull()?.let {
                    appendLine("ETH Balance: ${it.ethBalance.stripTrailingZeros().toPlainString()} ETH · Nonce: ${it.transactionCount}")
                } ?: appendLine("ETH Balance: RPC unavailable (${walRes.exceptionOrNull()?.localizedMessage ?: "offline"})")
                codeRes.getOrNull()?.let {
                    append(if (it.isDeployed) "Type: SMART CONTRACT (${it.bytecodeBytes} bytes deployed bytecode)" else "Type: EOA / Undeployed Address (0 bytes code)")
                } ?: append("Type: Contract check pending")
            }
            _state.update { it.copy(inspectedAddressSummary = summary) }
        }
    }

    fun inspectBrowserErc20Token(rawTokenContract: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = rawTokenContract.trim()
            if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(clean)) {
                _state.update { it.copy(inspectedTokenSummary = "Enter a valid 0x ERC-20 / token contract address on Base 8453.") }
                return@launch
            }
            val holder = _state.value.walletActivation.checksumAddress.ifBlank { _state.value.activeWalletAddress }
            rpcClient.inspectErc20Token(clean, holder).fold(
                onSuccess = { tok ->
                    _state.update {
                        it.copy(
                            inspectedTokenSummary = "ERC-20 ${tok.name} (${tok.symbol}) · decimals=${tok.decimals}\nTotal Supply: ${tok.formattedTotalSupply} ${tok.symbol}\nWallet Balance (${holder.take(10)}…): ${tok.formattedHolderBalance} ${tok.symbol}"
                        )
                    }
                    recordMuseAudit("BROWSER_TOKEN_INSPECT", "IMPLEMENTED", "Inspected ${tok.symbol} at ${clean.take(12)}… on Base 8453.")
                },
                onFailure = { err ->
                    _state.update { it.copy(inspectedTokenSummary = "Token query failed: ${err.localizedMessage ?: "Not an ERC-20 or RPC offline."}") }
                }
            )
        }
    }

    fun validateWalletConnectPairingUri(rawUri: String): Result<String> {
        val res = Web3DAppUrlGuard.validateWalletConnectUri(rawUri)
        _state.update {
            it.copy(
                walletConnectStatus = res.fold(
                    onSuccess = { "Valid WalletConnect v2 URI verified. Ready to hand off to installed external wallet app." },
                    onFailure = { err -> "Invalid WalletConnect URI: ${err.message}" }
                )
            )
        }
        return res
    }

    fun setDriveFolderFilter(folder: DriveFolder?) {
        _state.update { it.copy(selectedDriveFolder = folder) }
    }

    fun setDriveSearchQuery(query: String) {
        _state.update { it.copy(driveSearchQuery = query) }
    }

    fun saveEncryptedDriveDocumentInFolder(
        title: String,
        category: DriveDocumentCategory,
        content: String,
        ipRecordId: String = "",
        mimeType: String = "text/plain",
        folder: DriveFolder = DriveFilenameGuard.defaultFolderForCategory(category)
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val ownerWallet = _state.value.walletActivation.checksumAddress
                .ifBlank { _state.value.activeWalletAddress }
            driveManager.saveEncryptedDocument(
                title = title,
                category = category,
                plaintextContent = content,
                ownerWalletAddress = ownerWallet,
                ipRecordId = ipRecordId,
                mimeType = mimeType,
                folder = folder,
                accessLevel = DriveAccessLevel.OWNER_ONLY
            ).fold(
                onSuccess = { saved ->
                    _state.update {
                        it.copy(
                            driveDocuments = driveManager.listDocuments(),
                            driveStatusMessage = "Encrypted '${saved.title}' v${saved.version} in ${saved.folder.label} (${saved.plaintextBytes}B · ${saved.sha256Plaintext.take(14)}…).",
                            driveError = null
                        )
                    }
                    recordMuseAudit("DRIVE_SAVE_ENCRYPTED", "IMPLEMENTED", "Saved ${saved.folder.name}/${saved.title} v${saved.version}")
                },
                onFailure = { err ->
                    _state.update { it.copy(driveError = err.localizedMessage ?: "Failed to encrypt document.") }
                }
            )
        }
    }

    // ==================== PHASE 7: SMART CONTRACT FACTORY ====================

    fun analyzeContractTemplate(template: SmartContractTemplate, source: String) {
        val report = SmartContractFactoryEngine.analyzeSoliditySecurity(template.name, source)
        _state.update {
            it.copy(
                lastSecurityReport = report,
                factoryStatusMessage = if (report.passedDeploymentGate) {
                    "Security scan PASSED (${report.findings.size} advisory findings, 0 HIGH)."
                } else {
                    "Security scan BLOCKED: ${report.highCount} HIGH finding(s) must be fixed before staging."
                }
            )
        }
        recordMuseAudit("CONTRACT_SECURITY_SCAN", if (report.passedDeploymentGate) "IMPLEMENTED" else "BLOCKED", "${template.name}: high=${report.highCount}, med=${report.mediumCount}")
    }

    fun stageContractDeploymentManifest(template: SmartContractTemplate, source: String, userAuthorized: Boolean) {
        val cur = _state.value
        val rbac = NexusSecurityAndAgentEngine.checkPermission(
            role = cur.activeRole,
            action = PrivilegedAction.DEPLOY_OR_UPGRADE_CONTRACT,
            founderApprovalGranted = userAuthorized,
            mfaVerified = cur.mfaVerified
        )
        if (!rbac.allowed) {
            _state.update { it.copy(factoryStatusMessage = rbac.reason) }
            recordMuseAudit("CONTRACT_MANIFEST_BLOCKED", "BLOCKED", rbac.reason)
            return
        }
        val deployer = cur.walletActivation.checksumAddress.ifBlank { cur.activeWalletAddress }
        SmartContractFactoryEngine.stageDeploymentManifest(template, deployer, userAuthorized, source).fold(
            onSuccess = { manifest ->
                _state.update {
                    it.copy(
                        deploymentManifests = listOf(manifest) + it.deploymentManifests,
                        lastSecurityReport = SmartContractFactoryEngine.analyzeSoliditySecurity(template.name, source),
                        factoryStatusMessage = "Staged ${manifest.manifestId} (${manifest.contractName} · PENDING_DEPLOYMENT on Base 8453)."
                    )
                }
                persistOperationalState()
                recordMuseAudit("CONTRACT_MANIFEST_STAGED", "PENDING", "${manifest.manifestId} ${manifest.contractName} sha=${manifest.sourceSha256.take(14)}…")
            },
            onFailure = { err ->
                _state.update { it.copy(factoryStatusMessage = err.message ?: "Manifest rejected.") }
            }
        )
    }

    fun queueContractUpgradeTimelock(contractName: String, targetAddress: String, description: String) {
        val cur = _state.value
        val rbac = NexusSecurityAndAgentEngine.checkPermission(
            role = cur.activeRole,
            action = PrivilegedAction.DEPLOY_OR_UPGRADE_CONTRACT,
            founderApprovalGranted = true,
            mfaVerified = cur.mfaVerified
        )
        if (!rbac.allowed) {
            _state.update { it.copy(factoryStatusMessage = rbac.reason) }
            return
        }
        DAppTransactionAndContractTools.queueContractUpgrade(contractName, targetAddress, description).fold(
            onSuccess = { tl ->
                _state.update {
                    it.copy(
                        upgradeTimelocks = listOf(tl) + it.upgradeTimelocks,
                        factoryStatusMessage = "Queued 24h upgrade timelock ${tl.operationId} for ${tl.contractName}."
                    )
                }
                persistOperationalState()
                recordMuseAudit("CONTRACT_UPGRADE_QUEUED", "PENDING", "${tl.operationId}: ${tl.contractName} (24h delay enforced).")
            },
            onFailure = { err ->
                _state.update { it.copy(factoryStatusMessage = err.message ?: "Timelock rejected.") }
            }
        )
    }

    // ==================== PHASES 6 & 10: DOUBLE-ENTRY LEDGER & TREASURY ====================

    fun postUniversalJournalEntry(
        referenceCode: String,
        description: String,
        debitAccount: String,
        creditAccount: String,
        amountUsdRaw: String,
        txHashRaw: String
    ) {
        val amt = amountUsdRaw.trim().toBigDecimalOrNull()
        if (amt == null || amt <= BigDecimal.ZERO) {
            _state.update { it.copy(ledgerStatusMessage = "Enter a valid positive USD amount.") }
            return
        }
        val cleanHash = txHashRaw.trim().takeIf { it.isNotEmpty() }
        val lines = listOf(
            JournalLine(accountCode = debitAccount.trim(), debit = amt, memo = description),
            JournalLine(accountCode = creditAccount.trim(), credit = amt, memo = description)
        )
        UniversalDoubleEntryLedgerEngine.postJournalEntry(
            existingEntries = _state.value.universalJournalEntries,
            referenceCode = referenceCode,
            description = description,
            lines = lines,
            onChainTxHash = cleanHash,
            confirmedBlockNumber = null, // Never settled without verified Base Mainnet receipt
            receiptStatusHex = null,
            isOffChainConfirmedAccounting = cleanHash == null
        ).fold(
            onSuccess = { entry ->
                _state.update {
                    it.copy(
                        universalJournalEntries = it.universalJournalEntries + entry,
                        ledgerStatusMessage = "Posted ${entry.entryId} (${entry.settlementStatus.label}): DR $debitAccount / CR $creditAccount $${entry.totalDebits}."
                    )
                }
                persistOperationalState()
                recordMuseAudit("LEDGER_POST_JE", if (cleanHash == null) "IMPLEMENTED" else "PENDING", "${entry.entryId} $${entry.totalDebits} (${entry.settlementStatus.name})")
            },
            onFailure = { err ->
                _state.update { it.copy(ledgerStatusMessage = err.message ?: "Journal entry rejected.") }
            }
        )
    }

    fun computeSampleRoyaltyWaterfall(referenceId: String, amountUsdRaw: String) {
        val amt = amountUsdRaw.trim().toBigDecimalOrNull()
        if (amt == null || amt <= BigDecimal.ZERO) {
            _state.update { it.copy(ledgerStatusMessage = "Enter a valid positive gross royalty amount.") }
            return
        }
        val founder = _state.value.walletActivation.checksumAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
        val stakeholders = listOf(
            AnikaIpLiquidatorConnectorEngine.RoyaltyStakeholder("ANIKA INC Treasury", founder, 7000),
            AnikaIpLiquidatorConnectorEngine.RoyaltyStakeholder("Garcia Sounds Production", founder, 2000),
            AnikaIpLiquidatorConnectorEngine.RoyaltyStakeholder("IP Vault Debt Reserve", AnikaConstants.GARCIA_CONTRACT_ADDRESS, 1000)
        )
        AnikaIpLiquidatorConnectorEngine.distributeRoyaltiesExact(
            referenceId = referenceId.ifBlank { "ROY-SPLIT" },
            ipRecordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", referenceId, "royalty"),
            grossRevenueUsd = amt,
            stakeholders = stakeholders
        ).fold(
            onSuccess = { plan ->
                _state.update {
                    it.copy(
                        lastRoyaltyPlan = plan,
                        ledgerStatusMessage = "Calculated exact 70/20/10 split totaling $${plan.totalDistributedUsd} (zero rounding drift)."
                    )
                }
            },
            onFailure = { err ->
                _state.update { it.copy(ledgerStatusMessage = err.message ?: "Split calculation failed.") }
            }
        )
    }

    fun scheduleTreasuryPayout(recipientName: String, recipientAddress: String, amountEthRaw: String, memo: String) {
        val eth = amountEthRaw.trim().toBigDecimalOrNull()
        if (eth == null || eth <= BigDecimal.ZERO) {
            _state.update { it.copy(ledgerStatusMessage = "Enter a valid positive ETH amount (<= 0.05 ETH).") }
            return
        }
        UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
            recipientName = recipientName,
            recipientAddress = recipientAddress,
            amountEth = eth,
            amountUsdReference = BigDecimal.ZERO,
            memo = memo,
            scheduledForMillis = System.currentTimeMillis() + 3_600_000L,
            spendHistory = _state.value.spendHistory,
            requestAutoExecute = false
        ).fold(
            onSuccess = { payout ->
                _state.update {
                    it.copy(
                        scheduledPayouts = listOf(payout) + it.scheduledPayouts,
                        ledgerStatusMessage = "Queued ${payout.scheduleId} (${payout.amountEth} ETH · manual approval required; no auto-withdrawal)."
                    )
                }
                persistOperationalState()
                recordMuseAudit("TREASURY_SCHEDULE_PAYOUT", "PENDING", "${payout.scheduleId} ${payout.amountEth} ETH to ${payout.recipientAddress.take(10)}…")
            },
            onFailure = { err ->
                _state.update { it.copy(ledgerStatusMessage = err.message ?: "Payout blocked by policy.") }
            }
        )
    }

    fun routeScheduledPayoutToTxEngine(scheduleId: String) {
        val target = _state.value.scheduledPayouts.firstOrNull { it.scheduleId == scheduleId } ?: return
        buildAndSimulateTransaction(
            toAddress = target.recipientAddress,
            valueEthRaw = target.amountEth.toPlainString(),
            calldataHexRaw = "0x",
            note = "Treasury ${target.scheduleId}: ${target.recipientName} — ${target.memo}"
        )
        _state.update {
            it.copy(ledgerStatusMessage = "Loaded ${target.scheduleId} into 10-Step Tx Engine for simulation & explicit signing.")
        }
        recordMuseAudit("TREASURY_PAYOUT_ROUTED", "PENDING", "Routed ${target.scheduleId} (${target.amountEth} ETH) to 10-step authorization pipeline.")
    }

    fun stageIpTokenIssuance(
        ipRecordIdRaw: String,
        symbol: String,
        standard: String,
        supplyRaw: String,
        valuationRaw: String,
        isIndependent: Boolean,
        userAuthorized: Boolean
    ) {
        val supply = supplyRaw.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
        val valuation = valuationRaw.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
        val cur = _state.value
        val rbac = NexusSecurityAndAgentEngine.checkPermission(
            role = cur.activeRole,
            action = PrivilegedAction.ISSUE_OR_REDEEM_TOKENS,
            founderApprovalGranted = userAuthorized,
            mfaVerified = cur.mfaVerified
        )
        if (!rbac.allowed) {
            _state.update { it.copy(ledgerStatusMessage = rbac.reason) }
            return
        }
        val cleanId = ipRecordIdRaw.trim()
        val reconciled = cur.masterReport?.records?.any { it.recordIdHex.equals(cleanId, ignoreCase = true) } == true
        val issuer = cur.walletActivation.checksumAddress.ifBlank { cur.activeWalletAddress }
        AnikaIpLiquidatorConnectorEngine.stageTokenIssuance(
            ipRecordId = cleanId,
            tokenSymbol = symbol,
            tokenStandard = standard,
            totalSupply = supply,
            backingValuationUsd = valuation,
            valuationIsIndependent = isIndependent,
            issuerWallet = issuer,
            registryReconciled = reconciled,
            userAuthorized = userAuthorized
        ).fold(
            onSuccess = { rec ->
                _state.update {
                    it.copy(
                        tokenIssuances = listOf(rec) + it.tokenIssuances,
                        ledgerStatusMessage = "Staged ${rec.issuanceId}: ${rec.totalSupply} ${rec.tokenSymbol} (${rec.tokenStandard} · ${rec.status})."
                    )
                }
                persistOperationalState()
                recordMuseAudit("TOKEN_ISSUANCE_STAGED", "PENDING", "${rec.issuanceId} ${rec.totalSupply} ${rec.tokenSymbol} for ${rec.ipRecordId.take(12)}…")
            },
            onFailure = { err ->
                _state.update { it.copy(ledgerStatusMessage = err.message ?: "Token issuance blocked.") }
            }
        )
    }

    fun stageIpTokenRedemption(issuanceId: String, tokensRaw: String, userAuthorized: Boolean) {
        val cur = _state.value
        val issuance = cur.tokenIssuances.firstOrNull { it.issuanceId == issuanceId } ?: return
        val amount = tokensRaw.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
        val already = cur.tokenRedemptions
            .filter { it.issuanceId == issuanceId }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.tokensRedeemed) }
        AnikaIpLiquidatorConnectorEngine.stageTokenRedemption(
            issuance = issuance,
            tokensToRedeem = amount,
            alreadyRedeemed = already,
            userAuthorized = userAuthorized
        ).fold(
            onSuccess = { red ->
                _state.update {
                    it.copy(
                        tokenRedemptions = listOf(red) + it.tokenRedemptions,
                        ledgerStatusMessage = "Staged redemption ${red.redemptionId}: ${red.tokensRedeemed} ${issuance.tokenSymbol} ($${red.redemptionValueUsd}, remaining ${red.remainingSupply})."
                    )
                }
                persistOperationalState()
                recordMuseAudit("TOKEN_REDEMPTION_STAGED", "PENDING", "${red.redemptionId} burned ${red.tokensRedeemed} ${issuance.tokenSymbol} (awaiting burn receipt).")
            },
            onFailure = { err ->
                _state.update { it.copy(ledgerStatusMessage = err.message ?: "Redemption rejected.") }
            }
        )
    }

    // ==================== PHASES 8, 9 & 11: AI LAB, DEV TASKS, SECURITY RBAC & RECOVERY ====================

    fun selectRbacRole(role: NexusRole) {
        _state.update { it.copy(activeRole = role) }
        recordMuseAudit("RBAC_ROLE_SET", "IMPLEMENTED", "Active session role switched to ${role.label}.")
    }

    fun setMfaVerified(verified: Boolean) {
        _state.update { it.copy(mfaVerified = verified) }
    }

    fun createCustomAiAgent(displayName: String, modelBinding: String, toolsCsv: String) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) {
            _state.update { it.copy(recoveryStatusMessage = "Enter a display name for the new AI agent.") }
            return
        }
        val slug = cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24)
        val tools = toolsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("audit_reader") }
        val agent = NexusSecurityAndAgentEngine.createAgent(
            agentId = "agent-$slug-${System.currentTimeMillis() % 1000}",
            displayName = cleanName,
            modelBinding = modelBinding.trim().ifBlank { "Gemini (Firebase AI Logic)" },
            tools = tools,
            role = NexusRole.AI_AGENT_AUDITOR // Strictly non-custodial
        )
        _state.update {
            it.copy(
                aiAgents = listOf(agent) + it.aiAgents,
                recoveryStatusMessage = "Created non-custodial agent '${agent.displayName}' (${agent.identityFingerprintSha256.take(14)}…)."
            )
        }
        persistOperationalState()
        recordMuseAudit("AI_AGENT_CREATED", "IMPLEMENTED", "Registered ${agent.agentId} (${agent.role.label}, ${tools.size} tools).")
    }

    fun dispatchAgentHandoff(fromId: String, toId: String, taskTitle: String, action: PrivilegedAction) {
        val cur = _state.value
        val from = cur.aiAgents.firstOrNull { it.agentId == fromId } ?: cur.aiAgents.first()
        val to = cur.aiAgents.firstOrNull { it.agentId == toId } ?: cur.aiAgents.last()
        val handoff = NexusSecurityAndAgentEngine.dispatchAgentHandoff(
            fromAgent = from,
            toAgent = to,
            taskTitle = taskTitle.ifBlank { "Automated verification task" },
            payloadSummary = "Role=${cur.activeRole.name}, MFA=${cur.mfaVerified}",
            requestedAction = action,
            founderApproved = false // Agents never self-approve privileged actions
        )
        _state.update {
            it.copy(
                agentHandoffs = listOf(handoff) + it.agentHandoffs,
                aiAgents = it.aiAgents.map { a ->
                    if (a.agentId == to.agentId && handoff.status == "COMPLETED") a.copy(runsCompleted = a.runsCompleted + 1) else a
                }
            )
        }
        persistOperationalState()
        recordMuseAudit("AGENT_HANDOFF", if (handoff.status == "COMPLETED") "IMPLEMENTED" else "BLOCKED", "${handoff.handoffId}: ${handoff.taskTitle} -> ${handoff.status}")
    }

    fun addDevTask(title: String, category: String, requiresFounderApproval: Boolean) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val task = MuseDevTask(
            taskId = "TASK-${(System.currentTimeMillis() % 10_000).toString().padStart(4, '0')}",
            title = clean,
            category = category.trim().ifBlank { "Ops" },
            requiresFounderApproval = requiresFounderApproval
        )
        _state.update { it.copy(devTasks = listOf(task) + it.devTasks) }
        persistOperationalState()
        recordMuseAudit("DEV_TASK_ADDED", "IMPLEMENTED", "${task.taskId}: ${task.title}")
    }

    fun advanceDevTaskStatus(taskId: String) {
        _state.update { cur ->
            cur.copy(
                devTasks = cur.devTasks.map { t ->
                    if (t.taskId != taskId) t else {
                        val next = when (t.status) {
                            MuseDevTaskStatus.OPEN -> MuseDevTaskStatus.IN_PROGRESS
                            MuseDevTaskStatus.IN_PROGRESS -> if (t.requiresFounderApproval) MuseDevTaskStatus.AWAITING_APPROVAL else MuseDevTaskStatus.DONE
                            MuseDevTaskStatus.AWAITING_APPROVAL -> if (cur.activeRole == NexusRole.FOUNDER_ADMIN && cur.mfaVerified) MuseDevTaskStatus.DONE else MuseDevTaskStatus.AWAITING_APPROVAL
                            MuseDevTaskStatus.DONE -> MuseDevTaskStatus.OPEN
                        }
                        t.copy(status = next)
                    }
                }
            )
        }
        persistOperationalState()
    }

    fun exportDisasterRecoverySnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = _state.value
            val snap = NexusOperationalSnapshot(
                savedAtMillis = System.currentTimeMillis(),
                journalEntries = cur.universalJournalEntries,
                scheduledPayouts = cur.scheduledPayouts,
                deploymentManifests = cur.deploymentManifests,
                upgradeTimelocks = cur.upgradeTimelocks,
                tokenIssuances = cur.tokenIssuances,
                tokenRedemptions = cur.tokenRedemptions,
                originPermissions = cur.originPermissions,
                aiAgents = cur.aiAgents,
                agentHandoffs = cur.agentHandoffs,
                devTasks = cur.devTasks
            )
            val sealedJson = NexusSnapshotCodec.encodeSealedJson(snap)
            val ownerWallet = cur.walletActivation.checksumAddress.ifBlank { cur.activeWalletAddress }
            driveManager.saveEncryptedDocument(
                title = "Ops Recovery Snapshot (${snap.journalEntries.size} JE · ${snap.deploymentManifests.size} manifests)",
                category = DriveDocumentCategory.BACKUP_BUNDLE,
                plaintextContent = sealedJson,
                ownerWalletAddress = ownerWallet,
                mimeType = "application/json",
                folder = DriveFolder.BACKUPS,
                tags = listOf("ops-snapshot", "sha256-sealed")
            ).fold(
                onSuccess = { item ->
                    _state.update {
                        it.copy(
                            driveDocuments = driveManager.listDocuments(),
                            recoveryStatusMessage = "Exported sealed encrypted backup '${item.title}' v${item.version} (${item.sha256Plaintext.take(14)}…). Zero private keys included."
                        )
                    }
                    recordMuseAudit("DISASTER_RECOVERY_EXPORT", "IMPLEMENTED", "Saved ${item.title} v${item.version} to encrypted Drive.")
                },
                onFailure = { err ->
                    _state.update { it.copy(recoveryStatusMessage = "Backup export failed: ${err.localizedMessage}") }
                }
            )
        }
    }

    fun restoreLatestDisasterRecoverySnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = _state.value
            val latest = driveManager.listDocuments().firstOrNull {
                it.category == DriveDocumentCategory.BACKUP_BUNDLE && "ops-snapshot" in it.tags
            }
            if (latest == null) {
                _state.update { it.copy(recoveryStatusMessage = "No sealed Ops Recovery Snapshot found in Nexus Drive Backups folder.") }
                return@launch
            }
            val callerWallet = cur.walletActivation.checksumAddress.ifBlank { cur.activeWalletAddress }
            val decrypted = driveManager.readDecryptedDocument(latest, callerWalletAddress = callerWallet)
                .getOrElse { err ->
                    _state.update { it.copy(recoveryStatusMessage = "Restore decryption failed: ${err.localizedMessage}") }
                    return@launch
                }
            NexusSnapshotCodec.decodeAndVerifySealedJson(decrypted).fold(
                onSuccess = { snap ->
                    opsStore.save(snap)
                    _state.update {
                        it.copy(
                            universalJournalEntries = snap.journalEntries,
                            scheduledPayouts = snap.scheduledPayouts,
                            deploymentManifests = snap.deploymentManifests,
                            upgradeTimelocks = snap.upgradeTimelocks,
                            tokenIssuances = snap.tokenIssuances,
                            tokenRedemptions = snap.tokenRedemptions,
                            originPermissions = snap.originPermissions,
                            aiAgents = snap.aiAgents,
                            agentHandoffs = snap.agentHandoffs,
                            devTasks = snap.devTasks.ifEmpty { DAppTransactionAndContractTools.defaultDevTasks() },
                            recoveryStatusMessage = "Verified SHA-256 seal & restored ${snap.journalEntries.size} journal entries, ${snap.deploymentManifests.size} manifests, ${snap.tokenIssuances.size} token issuances from '${latest.title}'."
                        )
                    }
                    recordMuseAudit("DISASTER_RECOVERY_RESTORE", "CONFIRMED", "Verified & restored operational snapshot ${latest.title}.")
                },
                onFailure = { err ->
                    _state.update { it.copy(recoveryStatusMessage = "Restore rejected: ${err.message}") }
                    recordMuseAudit("DISASTER_RECOVERY_REJECTED", "BLOCKED", "Tampered/invalid backup rejected: ${err.message}")
                }
            )
        }
    }

    fun toggleOriginAddressPermission(origin: String, allow: Boolean) {
        _state.update { cur ->
            val prev = cur.originPermissions[origin] ?: DAppOriginPermission(origin = origin)
            cur.copy(
                originPermissions = cur.originPermissions + (
                    origin to prev.copy(allowPublicAddress = allow, updatedAtMillis = System.currentTimeMillis())
                )
            )
        }
        persistOperationalState()
        recordMuseAudit("DAPP_PERMISSION", "IMPLEMENTED", "Origin $origin public address access set to $allow.")
    }

    fun revokeOriginPermissions(origin: String) {
        _state.update { cur ->
            cur.copy(originPermissions = cur.originPermissions - origin)
        }
        persistOperationalState()
        recordMuseAudit("DAPP_PERMISSION_REVOKE", "IMPLEMENTED", "Revoked all permissions for $origin.")
    }

    fun refreshDriveDocuments() {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = driveManager.listDocuments()
            _state.update { it.copy(driveDocuments = docs) }
        }
    }

    fun saveEncryptedDriveDocument(
        title: String,
        category: DriveDocumentCategory,
        content: String,
        ipRecordId: String = "",
        mimeType: String = "text/plain"
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val ownerWallet = _state.value.walletActivation.checksumAddress
                .ifBlank { _state.value.activeWalletAddress }
            driveManager.saveEncryptedDocument(
                title = title,
                category = category,
                plaintextContent = content,
                ownerWalletAddress = ownerWallet,
                ipRecordId = ipRecordId,
                mimeType = mimeType
            ).fold(
                onSuccess = { saved ->
                    _state.update {
                        it.copy(
                            driveDocuments = driveManager.listDocuments(),
                            driveStatusMessage = "Encrypted '${saved.title}' v${saved.version} with Android Keystore AES-256-GCM (${saved.plaintextBytes}B · ${saved.sha256Plaintext.take(14)}…).",
                            driveError = null
                        )
                    }
                    recordMuseAudit("DRIVE_SAVE_ENCRYPTED", "IMPLEMENTED", "Saved encrypted ${saved.category.name} v${saved.version}: ${saved.title}")
                },
                onFailure = { err ->
                    _state.update { it.copy(driveError = err.localizedMessage ?: "Failed to encrypt document.") }
                }
            )
        }
    }

    fun openEncryptedDriveDocument(item: EncryptedDriveItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val callerWallet = _state.value.walletActivation.checksumAddress
                .ifBlank { _state.value.activeWalletAddress }
            driveManager.readDecryptedDocument(item, callerWalletAddress = callerWallet).fold(
                onSuccess = { text ->
                    _state.update {
                        it.copy(
                            decryptedPreviewTitle = "${item.title} (v${item.version})",
                            decryptedPreviewContent = text,
                            driveError = null
                        )
                    }
                },
                onFailure = { err ->
                    _state.update { it.copy(driveError = err.localizedMessage ?: "Decryption failed.") }
                }
            )
        }
    }

    fun closeDecryptedPreview() {
        _state.update { it.copy(decryptedPreviewTitle = null, decryptedPreviewContent = null) }
    }

    fun deleteEncryptedDriveDocument(item: EncryptedDriveItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val callerWallet = _state.value.walletActivation.checksumAddress
                .ifBlank { _state.value.activeWalletAddress }
            driveManager.deleteDocument(item, callerWalletAddress = callerWallet).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            driveDocuments = driveManager.listDocuments(),
                            decryptedPreviewTitle = if (it.decryptedPreviewTitle?.startsWith(item.title) == true) null else it.decryptedPreviewTitle,
                            decryptedPreviewContent = if (it.decryptedPreviewTitle?.startsWith(item.title) == true) null else it.decryptedPreviewContent,
                            driveStatusMessage = "Deleted '${item.title}' v${item.version} from encrypted local drive.",
                            driveError = null
                        )
                    }
                    recordMuseAudit("DRIVE_DELETE_ENCRYPTED", "IMPLEMENTED", "Deleted ${item.title} v${item.version} (owner authorized)")
                },
                onFailure = { err ->
                    _state.update { it.copy(driveError = err.localizedMessage ?: "Delete failed.") }
                }
            )
        }
    }

    fun createEncryptedBackupBundle(
        assets: List<AssetEntity>,
        vaultPositions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>
    ) {
        val report = IpAccountingAndReconciliationEngine.buildMasterReport(
            assets = assets,
            vaultPositions = vaultPositions,
            trackedTransactions = trackedTransactions,
            appraisals = _state.value.appraisalAnnotations,
            expectedOwnerWallet = _state.value.activeWalletAddress
        )
        val payload = buildString {
            appendLine("{")
            appendLine("  \"backupSchema\": \"anika-nexus-recovery-v1\",")
            appendLine("  \"containsPrivateKeys\": false,")
            appendLine("  \"chainId\": ${AnikaConstants.BASE_CHAIN_ID},")
            appendLine("  \"trackedTransactionsCount\": ${trackedTransactions.size},")
            appendLine("  \"ipAccounting\": ${IpAccountingAndReconciliationEngine.exportJsonReport(report)}")
            appendLine("}")
        }
        saveEncryptedDriveDocument(
            title = "Recovery Backup (${assets.size} assets · ${trackedTransactions.size} txs)",
            category = DriveDocumentCategory.BACKUP_BUNDLE,
            content = payload
        )
    }

    fun verifyDriveBackupIntegrity() {
        viewModelScope.launch(Dispatchers.IO) {
            val (valid, total) = driveManager.verifyDriveIntegrity()
            _state.update {
                it.copy(driveStatusMessage = "Encrypted Drive integrity verified: $valid / $total documents decrypted & matched SHA-256.")
            }
        }
    }

    private suspend fun persistTrackedTx(
        txHash: String,
        target: String,
        note: String,
        status: String,
        blockNumber: Long?
    ): Long {
        val dao = database.trackedTransactionDao()
        val existing = dao.findByHashAndAsset(txHash, null)
        return if (existing != null) {
            dao.updateReceiptStatus(existing.id, status, blockNumber)
            existing.id
        } else {
            dao.insert(
                TrackedTransactionEntity(
                    txHash = txHash,
                    chainId = AnikaConstants.BASE_CHAIN_ID,
                    targetAddress = target,
                    assetId = null,
                    note = note,
                    status = status,
                    receiptBlock = blockNumber
                )
            )
        }
    }

    private fun persistRoomAudit(category: String, action: String, detail: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                database.auditLogDao().insert(
                    AuditLogEntity(category = category, action = action, detail = detail)
                )
            }
        }
    }

    private fun recordMuseAudit(action: String, classification: String, summary: String) {
        _state.update { cur ->
            val next = BaseMainnetTransactionEngine.appendChainedAuditEntry(
                existing = cur.museAuditTrail,
                action = action,
                classification = classification,
                summary = summary
            )
            val updatedList = listOf(next) + cur.museAuditTrail
            cur.copy(
                museAuditTrail = updatedList,
                museAuditChainValid = BaseMainnetTransactionEngine.verifyAuditChain(updatedList)
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        signedRawTxCache = null
        localWallet.shutdown()
    }
}
