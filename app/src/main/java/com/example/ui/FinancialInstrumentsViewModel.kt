package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.FinancialInstrumentEntity
import com.example.data.local.FinancialInstrumentRepository
import com.example.data.local.InstrumentAuditLogEntity
import com.example.data.local.InstrumentTransferEntity
import com.example.data.local.UniversalVaultAccountEntity
import com.example.data.local.VaultLedgerPostingEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.domain.FinancialFeatureStatusItem
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.NineBucketBalanceSnapshot
import com.example.domain.TransferActionType
import com.example.domain.UniversalVaultType
import com.example.domain.WithdrawalDestinationType
import com.example.domain.WithdrawalPreflightResult
import com.example.domain.WithdrawalStatus
import com.example.ui.screens.GeminiFailoverHelper
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FinancialInstrumentsUiState(
    val selectedTab: Int = 0,
    val divisionFilter: InstrumentMarketDivision? = null,
    val selectedInstrumentId: String? = null,
    val instruments: List<FinancialInstrumentEntity> = emptyList(),
    val transfers: List<InstrumentTransferEntity> = emptyList(),
    val vaults: List<UniversalVaultAccountEntity> = emptyList(),
    val postings: List<VaultLedgerPostingEntity> = emptyList(),
    val withdrawals: List<WithdrawalRequestEntity> = emptyList(),
    val auditLogs: List<InstrumentAuditLogEntity> = emptyList(),
    val balances: NineBucketBalanceSnapshot = NineBucketBalanceSnapshot(),
    val statusMatrix: List<FinancialFeatureStatusItem> = emptyList(),
    val lastPreflight: WithdrawalPreflightResult? = null,
    val aiComplianceNote: String? = null,
    val isGeneratingAi: Boolean = false,
    val exportMarkdown: String? = null,
    val bridgeJson: String? = null,
    val auditChainVerified: Boolean? = null,
    val auditChainCount: Int = 0,
    val isFirebaseSignedIn: Boolean = false,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val selectedInstrument: FinancialInstrumentEntity?
        get() = instruments.firstOrNull { it.instrumentId == selectedInstrumentId }
            ?: instruments.firstOrNull()

    val filteredInstruments: List<FinancialInstrumentEntity>
        get() = if (divisionFilter == null) {
            instruments
        } else {
            instruments.filter { it.marketDivision == divisionFilter.name }
        }
}

private data class FinancialLocalUiState(
    val selectedTab: Int = 0,
    val divisionFilter: InstrumentMarketDivision? = null,
    val selectedInstrumentId: String? = null,
    val lastPreflight: WithdrawalPreflightResult? = null,
    val aiComplianceNote: String? = null,
    val isGeneratingAi: Boolean = false,
    val exportMarkdown: String? = null,
    val bridgeJson: String? = null,
    val auditChainVerified: Boolean? = null,
    val auditChainCount: Int = 0,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

private data class PrimaryLedgerSlice(
    val instruments: List<FinancialInstrumentEntity>,
    val transfers: List<InstrumentTransferEntity>,
    val vaults: List<UniversalVaultAccountEntity>,
    val postings: List<VaultLedgerPostingEntity>,
    val withdrawals: List<WithdrawalRequestEntity>
)

private data class SecondaryLedgerSlice(
    val auditLogs: List<InstrumentAuditLogEntity>,
    val ipAssets: List<AssetEntity>,
    val financeEntries: List<FinanceLedgerEntryEntity>,
    val local: FinancialLocalUiState
)

class FinancialInstrumentsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FinancialInstrumentRepository(
        db = AnikaDatabase.getInstance(application),
        fileAuditLogger = AppPrivateAuditFileLogger(application)
    )

    private val localState = MutableStateFlow(FinancialLocalUiState())

    private val primarySlice = combine(
        repository.instruments,
        repository.transfers,
        repository.vaults,
        repository.postings,
        repository.withdrawals
    ) { instruments, transfers, vaults, postings, withdrawals ->
        PrimaryLedgerSlice(instruments, transfers, vaults, postings, withdrawals)
    }

    private val secondarySlice = combine(
        repository.auditLogs,
        repository.ipAssets,
        repository.financeLedgerEntries,
        localState
    ) { auditLogs, ipAssets, financeEntries, local ->
        SecondaryLedgerSlice(auditLogs, ipAssets, financeEntries, local)
    }

    val uiState: StateFlow<FinancialInstrumentsUiState> = combine(primarySlice, secondarySlice) { p, s ->
        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        val balances = FinancialInstrumentEngine.computeNineBucketBalances(
            vaults = p.vaults,
            instruments = p.instruments,
            financeEntries = s.financeEntries,
            ipAssets = s.ipAssets
        )
        val matrix = FinancialInstrumentEngine.buildImplementationStatusMatrix(
            instrumentCount = p.instruments.size,
            transferCount = p.transfers.size,
            withdrawalCount = p.withdrawals.size,
            isFirebaseSignedIn = signedIn
        )
        FinancialInstrumentsUiState(
            selectedTab = s.local.selectedTab,
            divisionFilter = s.local.divisionFilter,
            selectedInstrumentId = s.local.selectedInstrumentId,
            instruments = p.instruments,
            transfers = p.transfers,
            vaults = p.vaults,
            postings = p.postings,
            withdrawals = p.withdrawals,
            auditLogs = s.auditLogs,
            balances = balances,
            statusMatrix = matrix,
            lastPreflight = s.local.lastPreflight,
            aiComplianceNote = s.local.aiComplianceNote,
            isGeneratingAi = s.local.isGeneratingAi,
            exportMarkdown = s.local.exportMarkdown,
            bridgeJson = s.local.bridgeJson,
            auditChainVerified = s.local.auditChainVerified,
            auditChainCount = s.local.auditChainCount,
            isFirebaseSignedIn = signedIn,
            isBusy = s.local.isBusy,
            busyLabel = s.local.busyLabel,
            errorMessage = s.local.errorMessage,
            infoMessage = s.local.infoMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FinancialInstrumentsUiState()
    )

    init {
        viewModelScope.launch {
            runCatching {
                repository.ensureDefaultVaultsInitialized()
                repository.unlockAllOffChainCollateralLocks("leonardg.base.eth")
            }
        }
    }

    fun selectTab(index: Int) {
        localState.update { it.copy(selectedTab = index.coerceIn(0, 4)) }
    }

    fun setDivisionFilter(filter: InstrumentMarketDivision?) {
        localState.update { it.copy(divisionFilter = filter) }
    }

    fun selectInstrument(instrumentId: String?) {
        localState.update { it.copy(selectedInstrumentId = instrumentId) }
    }

    fun clearMessages() {
        localState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun dismissModals() {
        localState.update { it.copy(exportMarkdown = null, bridgeJson = null, aiComplianceNote = null) }
    }

    fun createInstrument(
        marketDivision: InstrumentMarketDivision,
        family: InstrumentFamily,
        title: String,
        principalDollars: String,
        aprPercent: String,
        currency: String,
        paymentTerms: String,
        issuerName: String,
        issuerVerified: Boolean,
        payeeName: String,
        draweeName: String,
        externalReference: String,
        invoiceRef: String,
        collateralRefId: String,
        collateralDescription: String,
        collateralValueDollars: String,
        pledgeCollateralNow: Boolean,
        hasSecurityAgreement: Boolean,
        hasUcc1FilingRef: Boolean,
        isUnconditional: Boolean,
        isPayableToOrderOrBearer: Boolean,
        hasNoExtraUndertaking: Boolean,
        signerName: String,
        kycAmlVerified: Boolean,
        termDaysText: String,
        notes: String
    ) {
        val principalCents = FinancialInstrumentEngine.dollarsToCents(principalDollars)
        if (principalCents == null || principalCents <= 0L) {
            setError("Enter a valid principal amount greater than $0.00.")
            return
        }
        val aprDouble = aprPercent.trim().ifBlank { "0" }.toDoubleOrNull()
        if (aprDouble == null || aprDouble < 0.0 || aprDouble > 500.0) {
            setError("Enter a valid APR between 0.00 and 500.00.")
            return
        }
        val termDays = termDaysText.trim().ifBlank { "90" }.toLongOrNull()?.coerceIn(1L, 36_500L)
        if (termDays == null) {
            setError("Enter a valid maturity term in days.")
            return
        }
        val collateralCents = if (collateralValueDollars.isBlank()) 0L
        else FinancialInstrumentEngine.dollarsToCents(collateralValueDollars) ?: 0L
        val maturityMs = System.currentTimeMillis() + termDays * 86_400_000L

        launchBusy("Creating instrument draft…") {
            val res = repository.createInstrument(
                marketDivision = marketDivision,
                family = family,
                title = title,
                principalCents = principalCents,
                interestRateBps = (aprDouble * 100.0).toInt(),
                currency = currency,
                paymentTerms = paymentTerms,
                issuerName = issuerName,
                issuerVerified = issuerVerified,
                payeeName = payeeName,
                draweeName = draweeName,
                externalReference = externalReference,
                invoiceRef = invoiceRef,
                collateralRefId = collateralRefId,
                collateralDescription = collateralDescription,
                collateralValueCents = collateralCents,
                pledgeCollateralNow = pledgeCollateralNow,
                hasSecurityAgreement = hasSecurityAgreement,
                hasUcc1FilingRef = hasUcc1FilingRef,
                isUnconditional = isUnconditional,
                isPayableToOrderOrBearer = isPayableToOrderOrBearer,
                hasNoExtraUndertaking = hasNoExtraUndertaking,
                signerName = signerName,
                kycAmlVerified = kycAmlVerified,
                maturityDateMs = maturityMs,
                notes = notes
            )
            res.fold(
                onSuccess = { created ->
                    localState.update {
                        it.copy(
                            selectedInstrumentId = created.instrumentId,
                            selectedTab = 1,
                            infoMessage = "Created draft ${created.instrumentId} (${created.legalClassification})."
                        )
                    }
                },
                onFailure = { setError(it.message ?: "Failed to create instrument.") }
            )
        }
    }

    fun advanceLifecycle(
        instrumentId: String,
        targetState: InstrumentLifecycleState,
        operatorName: String,
        note: String = ""
    ) {
        launchBusy("Updating lifecycle -> ${targetState.label}…") {
            repository.advanceLifecycle(instrumentId, targetState, operatorName, note).fold(
                onSuccess = { setInfo("${it.instrumentId} moved to ${targetState.label}.") },
                onFailure = { setError(it.message ?: "Lifecycle transition failed.") }
            )
        }
    }

    fun releaseCollateralAuthorized(instrumentId: String, approverName: String, rationale: String) {
        launchBusy("Releasing collateral lock…") {
            repository.releaseCollateralAuthorized(instrumentId, approverName, rationale).fold(
                onSuccess = { setInfo("Collateral lock released for ${it.instrumentId}.") },
                onFailure = { setError(it.message ?: "Collateral release failed.") }
            )
        }
    }

    fun recordTransferOrEndorsement(
        instrumentId: String,
        actionType: TransferActionType,
        toParty: String,
        endorsementText: String,
        signerName: String,
        optionalBaseTxHash: String
    ) {
        launchBusy("Recording ${actionType.label}…") {
            repository.recordTransferOrEndorsement(
                instrumentId = instrumentId,
                actionType = actionType,
                toParty = toParty,
                endorsementText = endorsementText,
                signerName = signerName,
                optionalBaseTxHash = optionalBaseTxHash
            ).fold(
                onSuccess = { setInfo("Recorded ${actionType.label} -> ${it.toParty}.") },
                onFailure = { setError(it.message ?: "Transfer failed.") }
            )
        }
    }

    fun attachBaseOnChainReference(
        instrumentId: String,
        chainId: Long,
        contractAddress: String,
        tokenId: String,
        txHash: String
    ) {
        launchBusy("Attaching Base on-chain anchor…") {
            repository.attachBaseOnChainReference(instrumentId, chainId, contractAddress, tokenId, txHash).fold(
                onSuccess = { setInfo("Linked Base anchor to ${it.instrumentId} (legal claim unchanged).") },
                onFailure = { setError(it.message ?: "Base anchor link failed.") }
            )
        }
    }

    fun recordInstrumentPayment(
        instrumentId: String,
        amountDollars: String,
        receiptReference: String,
        creditToVault: UniversalVaultType?
    ) {
        val cents = FinancialInstrumentEngine.dollarsToCents(amountDollars)
        if (cents == null || cents <= 0L) {
            setError("Enter a valid payment amount.")
            return
        }
        launchBusy("Recording verified payment…") {
            repository.recordInstrumentPayment(instrumentId, cents, receiptReference, creditToVault).fold(
                onSuccess = { setInfo("Payment recorded for ${it.instrumentId} (${it.lifecycleState}).") },
                onFailure = { setError(it.message ?: "Payment recording failed.") }
            )
        }
    }

    fun recordVerifiedVaultDeposit(
        vaultType: UniversalVaultType,
        bucket: String,
        amountDollars: String,
        receiptReference: String,
        memo: String
    ) {
        val cents = FinancialInstrumentEngine.dollarsToCents(amountDollars)
        if (cents == null || cents <= 0L) {
            setError("Enter a valid deposit amount greater than $0.00.")
            return
        }
        launchBusy("Posting verified $bucket deposit…") {
            repository.recordVerifiedVaultDeposit(vaultType, bucket, cents, receiptReference, memo).fold(
                onSuccess = { setInfo("Posted ${FinancialInstrumentEngine.formatUsdFromCents(cents)} ($bucket) to ${vaultType.displayName}.") },
                onFailure = { setError(it.message ?: "Deposit failed.") }
            )
        }
    }

    fun previewWithdrawalPreflight(
        operatorIdentity: String,
        sourceVaultType: UniversalVaultType,
        destinationType: WithdrawalDestinationType,
        destinationVaultType: UniversalVaultType?,
        destinationAddress: String,
        amountDollars: String,
        idempotencyKey: String,
        relatedInstrumentId: String,
        useTestnet: Boolean
    ) {
        val cents = FinancialInstrumentEngine.dollarsToCents(amountDollars) ?: 0L
        val current = uiState.value
        val sourceVault = current.vaults.firstOrNull { it.vaultType == sourceVaultType.name }
        val existingKeys = current.withdrawals.map { it.idempotencyKey }.toSet()
        val linkedInst = relatedInstrumentId.trim().takeIf { it.isNotBlank() }?.let { id ->
            current.instruments.firstOrNull { it.instrumentId == id }
        }
        val preflight = FinancialInstrumentEngine.simulateAndAuthorizeWithdrawal(
            operatorIdentity = operatorIdentity,
            sourceVault = sourceVault,
            destinationType = destinationType,
            destinationVaultType = destinationVaultType,
            destinationAddress = destinationAddress,
            amountCents = cents,
            idempotencyKey = idempotencyKey,
            existingIdempotencyKeys = existingKeys,
            linkedInstrument = linkedInst,
            useTestnet = useTestnet
        )
        localState.update { it.copy(lastPreflight = preflight) }
    }

    fun submitWithdrawalRequest(
        operatorIdentity: String,
        sourceVaultType: UniversalVaultType,
        destinationType: WithdrawalDestinationType,
        destinationVaultType: UniversalVaultType?,
        destinationAddress: String,
        assetSymbol: String,
        amountDollars: String,
        idempotencyKey: String,
        relatedInstrumentId: String,
        useTestnet: Boolean
    ) {
        val cents = FinancialInstrumentEngine.dollarsToCents(amountDollars)
        if (cents == null || cents <= 0L) {
            setError("Enter a valid withdrawal amount.")
            return
        }
        launchBusy("Running 8-gate withdrawal reservation…") {
            repository.submitWithdrawalRequest(
                operatorIdentity = operatorIdentity,
                sourceVaultType = sourceVaultType,
                destinationType = destinationType,
                destinationVaultType = destinationVaultType,
                destinationAddress = destinationAddress,
                assetSymbol = assetSymbol,
                amountCents = cents,
                idempotencyKey = idempotencyKey,
                relatedInstrumentId = relatedInstrumentId,
                useTestnet = useTestnet
            ).fold(
                onSuccess = { (req, preflight) ->
                    localState.update {
                        it.copy(
                            lastPreflight = preflight,
                            infoMessage = "Reserved ${req.withdrawalId} (${FinancialInstrumentEngine.formatUsdFromCents(req.amountCents)}). Awaiting human approval."
                        )
                    }
                },
                onFailure = { setError(it.message ?: "Withdrawal blocked.") }
            )
        }
    }

    fun decideWithdrawal(withdrawalId: String, approve: Boolean, approverName: String, rationale: String) {
        launchBusy(if (approve) "Approving withdrawal…" else "Rejecting & rolling back reserve…") {
            repository.decideWithdrawal(withdrawalId, approve, approverName, rationale).fold(
                onSuccess = { updated ->
                    val statusLabel = WithdrawalStatus.fromString(updated.status).label
                    setInfo("${updated.withdrawalId}: $statusLabel.")
                },
                onFailure = { setError(it.message ?: "Decision failed.") }
            )
        }
    }

    fun confirmExternalWithdrawalReceipt(withdrawalId: String, txHashOrReceipt: String, chainId: Long = 8453L) {
        launchBusy("Verifying settlement receipt…") {
            repository.confirmExternalWithdrawalReceipt(withdrawalId, txHashOrReceipt, chainId).fold(
                onSuccess = { setInfo("Confirmed ${it.withdrawalId} with verified receipt.") },
                onFailure = { setError(it.message ?: "Receipt verification failed.") }
            )
        }
    }

    fun verifyAuditChain() {
        launchBusy("Verifying SHA-256 audit chain…") {
            val (valid, count) = repository.verifyAuditChainIntegrity()
            localState.update {
                it.copy(
                    auditChainVerified = valid,
                    auditChainCount = count,
                    infoMessage = if (valid) "Audit chain intact ($count SHA-256 linked entries)." else "Audit chain verification mismatch detected!"
                )
            }
        }
    }

    fun syncToFirestore() {
        launchBusy("Syncing registry to Firebase Firestore…") {
            val dbId = getApplication<Application>().getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            repository.syncRegistryToFirestore(firestore).fold(
                onSuccess = { count -> setInfo("Synced $count instrument(s) to Firestore.") },
                onFailure = { setError(it.message ?: "Firestore sync failed.") }
            )
        }
    }

    fun runGeminiComplianceReview(instrument: FinancialInstrumentEntity) {
        viewModelScope.launch {
            localState.update { it.copy(isGeneratingAi = true, errorMessage = null) }
            try {
                val safePrompt = AppBuilderSecurityGuard.redactSecrets(
                    buildString {
                        appendLine("Provide a concise, neutral operational compliance review checklist (not legal advice) for this financial instrument draft.")
                        appendLine("Remind clearly that a blockchain token does NOT automatically create a legally negotiable instrument.")
                        appendLine("Instrument ID: ${instrument.instrumentId}")
                        appendLine("Market Division: ${instrument.marketDivision}")
                        appendLine("Family: ${instrument.instrumentFamily}")
                        appendLine("Principal: ${FinancialInstrumentEngine.formatUsdFromCents(instrument.principalCents)} ${instrument.currency}")
                        appendLine("APR bps: ${instrument.interestRateBps}")
                        appendLine("Current Classification: ${instrument.legalClassification}")
                        appendLine("Unconditional: ${instrument.isUnconditional}, Order/Bearer: ${instrument.isPayableToOrderOrBearer}, NoExtra: ${instrument.hasNoExtraUndertaking}")
                        appendLine("Collateral Pledged: ${instrument.isCollateralPledged}, Security Agreement: ${instrument.hasSecurityAgreement}, UCC-1 Ref: ${instrument.hasUcc1FilingRef}")
                        appendLine("Base Anchor Linked: ${instrument.baseContractAddress.isNotBlank()}")
                        appendLine("Output 5 short actionable verification bullets for legal counsel & treasury ops.")
                    }
                )
                val primary = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                val (text, usedModel) = GeminiFailoverHelper.runWithFallback(primary, fallback) { model, name ->
                    model.generateContent(safePrompt).text.orEmpty() to name
                }
                val header = "AI OPERATIONAL CHECKLIST ($usedModel) — NOT LEGAL ADVICE. Verify all U.S. UCC Art. 3/9 and securities classifications with licensed counsel before issuance.\n\n"
                localState.update {
                    it.copy(
                        isGeneratingAi = false,
                        aiComplianceNote = header + AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No checklist returned." })
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                localState.update {
                    it.copy(
                        isGeneratingAi = false,
                        errorMessage = AppBuilderSecurityGuard.redactSecrets(e.message ?: "Compliance review failed.")
                    )
                }
            }
        }
    }

    fun openBridgeJsonExport() {
        val current = uiState.value
        val pendingCount = current.withdrawals.count {
            it.status == WithdrawalStatus.PENDING_APPROVAL.name || it.status == WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION.name
        }
        val json = FinancialInstrumentEngine.buildCrossAppBridgeJson(
            balances = current.balances,
            instruments = current.instruments,
            pendingWithdrawalCount = pendingCount
        )
        localState.update { it.copy(bridgeJson = json) }
    }

    fun openExecutiveReport() {
        val current = uiState.value
        val md = FinancialInstrumentEngine.buildExecutiveFinancialReport(
            balances = current.balances,
            instruments = current.instruments,
            matrix = current.statusMatrix,
            auditLogCount = current.auditLogs.size
        )
        localState.update { it.copy(exportMarkdown = md) }
    }

    private fun launchBusy(label: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            localState.update { it.copy(isBusy = true, busyLabel = label, errorMessage = null) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(AppBuilderSecurityGuard.redactSecrets(e.message ?: "Operation failed."))
            } finally {
                localState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    private fun setError(msg: String) {
        localState.update { it.copy(errorMessage = AppBuilderSecurityGuard.redactSecrets(msg)) }
    }

    private fun setInfo(msg: String) {
        localState.update { it.copy(infoMessage = msg) }
    }
}
