package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.FinancialInstrumentServiceIds
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.TransferActionType
import com.example.domain.UniversalVaultType
import com.example.domain.WithdrawalDestinationType
import com.example.domain.WithdrawalPreflightResult
import com.example.domain.WithdrawalStatus
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.max

/**
 * Authoritative local Room v8 repository + optional signed-in Firestore sync
 * for the ANIKA NEXUS Universal Financial Instruments & Vault Engine.
 *
 * All vault balance mutations execute inside Room transactions to prevent double-spend,
 * replay, duplicate issuance, and double-pledging of collateral.
 */
class FinancialInstrumentRepository(
    private val db: AnikaDatabase,
    private val fileAuditLogger: AppPrivateAuditFileLogger? = null
) {
    private val instrumentDao = db.financialInstrumentDao()
    private val transferDao = db.instrumentTransferDao()
    private val vaultDao = db.universalVaultDao()
    private val postingDao = db.vaultLedgerPostingDao()
    private val withdrawalDao = db.withdrawalRequestDao()
    private val auditDao = db.instrumentAuditLogDao()
    private val globalAuditDao = db.auditLogDao()
    private val museTaskDao = db.museTaskDao()
    private val trackedTxDao = db.trackedTransactionDao()

    val instruments: Flow<List<FinancialInstrumentEntity>> = instrumentDao.observeAll()
    val transfers: Flow<List<InstrumentTransferEntity>> = transferDao.observeAll()
    val vaults: Flow<List<UniversalVaultAccountEntity>> = vaultDao.observeAll()
    val postings: Flow<List<VaultLedgerPostingEntity>> = postingDao.observeRecent()
    val withdrawals: Flow<List<WithdrawalRequestEntity>> = withdrawalDao.observeAll()
    val auditLogs: Flow<List<InstrumentAuditLogEntity>> = auditDao.observeRecent()
    val ipAssets: Flow<List<AssetEntity>> = db.assetDao().observeAll()
    val financeLedgerEntries: Flow<List<FinanceLedgerEntryEntity>> = db.financeLedgerDao().observeAll()

    /**
     * Initializes the 4 zero-balance Universal Vault accounts if absent.
     * NEVER seeds fabricated or mock money.
     */
    suspend fun ensureDefaultVaultsInitialized() {
        val defaults = listOf(
            UniversalVaultAccountEntity(UniversalVaultType.INSTRUMENT_VAULT.name, "Instrument Vault", "USD"),
            UniversalVaultAccountEntity(UniversalVaultType.COLLATERAL_VAULT.name, "Collateral Vault", "USD"),
            UniversalVaultAccountEntity(UniversalVaultType.SETTLEMENT_VAULT.name, "Settlement Vault", "USD"),
            UniversalVaultAccountEntity(UniversalVaultType.DIGITAL_ASSET_VAULT.name, "Digital Asset Vault", "USDC")
        )
        defaults.forEach { vaultDao.insertIfAbsent(it) }
    }

    /**
     * Step 1 (CREATE): Creates a new ANIKA proprietary or third-party instrument draft.
     * Rejects duplicate content fingerprints and double-pledged collateral references.
     */
    suspend fun createInstrument(
        marketDivision: InstrumentMarketDivision,
        family: InstrumentFamily,
        title: String,
        principalCents: Long,
        interestRateBps: Int,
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
        collateralValueCents: Long,
        pledgeCollateralNow: Boolean,
        hasSecurityAgreement: Boolean,
        hasUcc1FilingRef: Boolean,
        isUnconditional: Boolean,
        isPayableToOrderOrBearer: Boolean,
        hasNoExtraUndertaking: Boolean,
        signerName: String,
        kycAmlVerified: Boolean,
        maturityDateMs: Long,
        notes: String
    ): Result<FinancialInstrumentEntity> {
        val cleanTitle = title.trim()
        val cleanIssuer = issuerName.trim()
        val cleanPayee = payeeName.trim()
        val cleanDrawee = draweeName.trim()
        val cleanCollateralRef = collateralRefId.trim()
        val cleanCurrency = currency.trim().uppercase().ifBlank { "USD" }
        val now = System.currentTimeMillis()

        if (cleanTitle.length < 3) return Result.failure(IllegalArgumentException("Instrument title must be at least 3 characters."))
        if (cleanIssuer.length < 2) return Result.failure(IllegalArgumentException("Issuer name is required."))
        if (cleanPayee.length < 2) return Result.failure(IllegalArgumentException("Payee name is required."))
        if (family.requiresDrawee && cleanDrawee.length < 2) {
            return Result.failure(IllegalArgumentException("${family.displayName} requires a drawee name."))
        }
        if (principalCents <= 0L) return Result.failure(IllegalArgumentException("Principal amount must be greater than $0.00."))
        if (interestRateBps < 0 || interestRateBps > 50_000) {
            return Result.failure(IllegalArgumentException("Interest rate must be between 0.00% and 500.00% APR."))
        }
        if (maturityDateMs < now - 86_400_000L) {
            return Result.failure(IllegalArgumentException("Maturity date cannot be in the distant past."))
        }

        val fingerprint = FinancialInstrumentEngine.computeInstrumentFingerprint(
            marketDivision = marketDivision,
            family = family,
            issuerName = cleanIssuer,
            payeeName = cleanPayee,
            principalCents = principalCents,
            currency = cleanCurrency,
            maturityDateMs = maturityDateMs,
            externalReference = externalReference
        )

        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()

                // Duplicate issuance prevention
                val dup = instrumentDao.findByFingerprint(fingerprint)
                if (dup != null) {
                    throw IllegalStateException(
                        "Duplicate instrument blocked: identical fingerprint already exists under ${dup.instrumentId} (${dup.title})."
                    )
                }

                // Double-pledging prevention
                val lockCollateral = pledgeCollateralNow && cleanCollateralRef.isNotBlank()
                if (lockCollateral) {
                    val conflict = instrumentDao.findActivePledgeByCollateralRef(cleanCollateralRef)
                    if (conflict != null) {
                        throw IllegalStateException(
                            "Double-pledging blocked: collateral '$cleanCollateralRef' is already pledged to active instrument ${conflict.instrumentId}."
                        )
                    }
                    if (collateralValueCents <= 0L) {
                        throw IllegalArgumentException("Pledged collateral requires a positive valuation.")
                    }
                }

                val eSigHash = if (signerName.isNotBlank()) {
                    FinancialInstrumentEngine.sha256Hex("ESIG|${signerName.trim()}|$fingerprint|$now")
                } else ""

                val compliance = FinancialInstrumentEngine.evaluateUccCompliance(
                    family = family,
                    marketDivision = marketDivision,
                    issuerName = cleanIssuer,
                    issuerVerified = issuerVerified,
                    payeeName = cleanPayee,
                    draweeName = cleanDrawee,
                    principalCents = principalCents,
                    currency = cleanCurrency,
                    isUnconditional = isUnconditional,
                    isPayableToOrderOrBearer = isPayableToOrderOrBearer,
                    hasNoExtraUndertaking = hasNoExtraUndertaking,
                    maturityDateMs = maturityDateMs,
                    issueDateMs = now,
                    hasESignature = eSigHash.isNotBlank(),
                    collateralRefId = cleanCollateralRef,
                    collateralValueCents = collateralValueCents,
                    hasSecurityAgreement = hasSecurityAgreement,
                    hasUcc1FilingRef = hasUcc1FilingRef,
                    kycAmlVerified = kycAmlVerified,
                    hasBaseTokenRepresentation = false
                )

                val prefix = if (marketDivision == InstrumentMarketDivision.ANIKA_PROPRIETARY) "ANK" else "EXT"
                val id = "$prefix-${UUID.randomUUID().toString().take(8).uppercase()}"
                val baseEntity = FinancialInstrumentEntity(
                    instrumentId = id,
                    contentFingerprint = fingerprint,
                    marketDivision = marketDivision.name,
                    instrumentFamily = family.name,
                    title = cleanTitle,
                    lifecycleState = InstrumentLifecycleState.DRAFT.name,
                    legalClassification = compliance.classification.name,
                    principalCents = principalCents,
                    interestRateBps = interestRateBps,
                    currency = cleanCurrency,
                    paymentTerms = paymentTerms.trim().ifBlank { "Fixed principal + simple interest at maturity" },
                    issuerName = cleanIssuer,
                    issuerVerified = issuerVerified,
                    payeeName = cleanPayee,
                    draweeName = cleanDrawee,
                    currentHolderName = cleanPayee,
                    externalReference = externalReference.trim(),
                    invoiceRef = invoiceRef.trim(),
                    collateralRefId = cleanCollateralRef,
                    collateralDescription = collateralDescription.trim(),
                    collateralValueCents = max(0L, collateralValueCents),
                    isCollateralPledged = lockCollateral,
                    hasSecurityAgreement = hasSecurityAgreement,
                    hasUcc1FilingRef = hasUcc1FilingRef,
                    isUnconditional = isUnconditional,
                    isPayableToOrderOrBearer = isPayableToOrderOrBearer,
                    hasNoExtraUndertaking = hasNoExtraUndertaking,
                    eSignatureHash = eSigHash,
                    kycAmlVerified = kycAmlVerified,
                    notes = AppBuilderSecurityGuard.redactSecrets(notes.trim()),
                    issueDateMs = now,
                    maturityDateMs = maturityDateMs,
                    createdAtMs = now,
                    updatedAtMs = now
                )
                val finalEntity = baseEntity.copy(
                    documentHash = FinancialInstrumentEngine.computeDocumentHash(baseEntity)
                )
                instrumentDao.insert(finalEntity)

                if (lockCollateral && collateralValueCents > 0L) {
                    val colVault = vaultDao.getByType(UniversalVaultType.COLLATERAL_VAULT.name)!!
                    val nextLocked = colVault.lockedCollateralCents + collateralValueCents
                    vaultDao.update(colVault.copy(lockedCollateralCents = nextLocked, updatedAtMs = now))
                    val digest = appendAuditLocked(
                        entityId = id,
                        serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
                        action = "COLLATERAL_PLEDGED",
                        severity = "INFO",
                        detail = "Locked collateral '$cleanCollateralRef' (${FinancialInstrumentEngine.formatUsdFromCents(collateralValueCents)}) in Collateral Vault for $id."
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = UniversalVaultType.COLLATERAL_VAULT.name,
                            postingType = "COLLATERAL_LOCK",
                            balanceBucket = "LOCKED_COLLATERAL",
                            deltaCents = collateralValueCents,
                            resultingBalanceCents = nextLocked,
                            relatedInstrumentId = id,
                            memo = "Collateral pledge '$cleanCollateralRef' (non-withdrawable)",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                }

                appendAuditLocked(
                    entityId = id,
                    serviceId = FinancialInstrumentServiceIds.INSTRUMENT_FACTORY,
                    action = "INSTRUMENT_CREATED",
                    severity = "INFO",
                    detail = "Created ${marketDivision.shortBadge} ${family.displayName} '$cleanTitle' for ${FinancialInstrumentEngine.formatUsdFromCents(principalCents)} $cleanCurrency (class: ${compliance.classification.name})."
                )
                finalEntity
            }
        }
    }

    /**
     * Advances instrument lifecycle through VALIDATED -> REGISTERED -> ISSUED -> IN_VAULT -> DISCHARGED/CANCELLED.
     */
    suspend fun advanceLifecycle(
        instrumentId: String,
        targetState: InstrumentLifecycleState,
        operatorName: String,
        note: String = ""
    ): Result<FinancialInstrumentEntity> {
        if (operatorName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Operator identity is required."))
        }
        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val existing = instrumentDao.getById(instrumentId)
                    ?: throw IllegalArgumentException("Instrument $instrumentId not found.")
                val now = System.currentTimeMillis()
                val family = InstrumentFamily.fromString(existing.instrumentFamily)
                val division = InstrumentMarketDivision.fromString(existing.marketDivision)

                var updated = existing
                when (targetState) {
                    InstrumentLifecycleState.VALIDATED -> {
                        val comp = FinancialInstrumentEngine.evaluateUccCompliance(
                            family = family,
                            marketDivision = division,
                            issuerName = existing.issuerName,
                            issuerVerified = true,
                            payeeName = existing.payeeName,
                            draweeName = existing.draweeName,
                            principalCents = existing.principalCents,
                            currency = existing.currency,
                            isUnconditional = existing.isUnconditional,
                            isPayableToOrderOrBearer = existing.isPayableToOrderOrBearer,
                            hasNoExtraUndertaking = existing.hasNoExtraUndertaking,
                            maturityDateMs = existing.maturityDateMs,
                            issueDateMs = existing.issueDateMs,
                            hasESignature = existing.eSignatureHash.isNotBlank(),
                            collateralRefId = existing.collateralRefId,
                            collateralValueCents = existing.collateralValueCents,
                            hasSecurityAgreement = existing.hasSecurityAgreement,
                            hasUcc1FilingRef = existing.hasUcc1FilingRef,
                            kycAmlVerified = existing.kycAmlVerified,
                            hasBaseTokenRepresentation = existing.baseContractAddress.isNotBlank()
                        )
                        if (existing.eSignatureHash.isBlank()) {
                            throw IllegalStateException("Validation failed: electronic signature hash is required before validation.")
                        }
                        if (existing.isCollateralPledged && !existing.hasSecurityAgreement) {
                            throw IllegalStateException("Validation failed: pledged collateral requires an authenticated UCC Art. 9 security agreement.")
                        }
                        updated = existing.copy(
                            issuerVerified = true,
                            lifecycleState = InstrumentLifecycleState.VALIDATED.name,
                            legalClassification = comp.classification.name,
                            updatedAtMs = now
                        )
                    }

                    InstrumentLifecycleState.REGISTERED -> {
                        if (existing.lifecycleState == InstrumentLifecycleState.DRAFT.name) {
                            throw IllegalStateException("Validate the instrument before registering.")
                        }
                        updated = existing.copy(
                            lifecycleState = InstrumentLifecycleState.REGISTERED.name,
                            updatedAtMs = now
                        )
                    }

                    InstrumentLifecycleState.ISSUED -> {
                        if (existing.lifecycleState in setOf(InstrumentLifecycleState.DRAFT.name, InstrumentLifecycleState.CANCELLED.name, InstrumentLifecycleState.DISCHARGED.name)) {
                            throw IllegalStateException("Instrument must be VALIDATED or REGISTERED before issuance.")
                        }
                        if (!existing.issuerVerified) {
                            throw IllegalStateException("Issuer authority must be verified prior to issuance.")
                        }
                        updated = existing.copy(
                            lifecycleState = InstrumentLifecycleState.ISSUED.name,
                            updatedAtMs = now
                        )
                    }

                    InstrumentLifecycleState.IN_VAULT -> {
                        if (existing.lifecycleState in setOf(InstrumentLifecycleState.DRAFT.name, InstrumentLifecycleState.CANCELLED.name)) {
                            throw IllegalStateException("Issue or register the instrument before placing it in Instrument Vault custody.")
                        }
                        updated = existing.copy(
                            lifecycleState = InstrumentLifecycleState.IN_VAULT.name,
                            custodyVaultType = UniversalVaultType.INSTRUMENT_VAULT.name,
                            updatedAtMs = now
                        )
                        val digest = appendAuditLocked(
                            entityId = instrumentId,
                            serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
                            action = "VAULT_CUSTODY_DEPOSIT",
                            severity = "INFO",
                            detail = "Instrument $instrumentId deposited into Instrument Vault (custody only — face value does NOT become withdrawable cash)."
                        )
                        transferDao.insert(
                            InstrumentTransferEntity(
                                instrumentId = instrumentId,
                                actionType = TransferActionType.CUSTODY_DEPOSIT.name,
                                fromParty = existing.currentHolderName,
                                toParty = "ANIKA Instrument Vault",
                                endorsementText = note.ifBlank { "Custody deposit — non-cash asset record" },
                                eSignatureHash = FinancialInstrumentEngine.sha256Hex("CUSTODY|$instrumentId|$operatorName|$now"),
                                auditDigest = digest,
                                timestampMs = now
                            )
                        )
                    }

                    InstrumentLifecycleState.DISPUTED, InstrumentLifecycleState.DEFAULTED -> {
                        if (note.trim().length < 5) {
                            throw IllegalArgumentException("Provide a dispute/default reason (min 5 chars).")
                        }
                        updated = existing.copy(
                            lifecycleState = targetState.name,
                            disputeReason = AppBuilderSecurityGuard.redactSecrets(note.trim()),
                            updatedAtMs = now
                        )
                        museTaskDao.insert(
                            MuseTaskEntity(
                                title = "${targetState.label}: ${existing.title} (${existing.instrumentId})",
                                domainModule = "Financial Instruments",
                                targetRoute = "financial_instruments",
                                priority = "CRITICAL",
                                status = "BLOCKED",
                                requiresSentinelApproval = true,
                                evidenceNote = AppBuilderSecurityGuard.redactSecrets(note.trim()),
                                createdAtMs = now,
                                updatedAtMs = now
                            )
                        )
                    }

                    InstrumentLifecycleState.DISCHARGED, InstrumentLifecycleState.CANCELLED -> {
                        // Release collateral ONLY on authorized discharge/cancellation
                        if (existing.isCollateralPledged && existing.collateralValueCents > 0L) {
                            releaseCollateralLocked(existing, operatorName, "Released on ${targetState.label}", now)
                        }
                        updated = existing.copy(
                            lifecycleState = targetState.name,
                            isCollateralPledged = false,
                            custodyVaultType = "",
                            settledAtMs = if (targetState == InstrumentLifecycleState.DISCHARGED) (existing.settledAtMs ?: now) else existing.settledAtMs,
                            updatedAtMs = now
                        )
                    }

                    else -> {
                        updated = existing.copy(lifecycleState = targetState.name, updatedAtMs = now)
                    }
                }

                instrumentDao.update(updated)
                appendAuditLocked(
                    entityId = instrumentId,
                    serviceId = FinancialInstrumentServiceIds.INSTRUMENT_REGISTRY,
                    action = "LIFECYCLE_${targetState.name}",
                    severity = if (targetState in setOf(InstrumentLifecycleState.DISPUTED, InstrumentLifecycleState.DEFAULTED)) "WARN" else "INFO",
                    detail = "Transitioned ${existing.lifecycleState} -> ${targetState.name} by $operatorName. ${note.trim()}"
                )
                updated
            }
        }
    }

    /**
     * Explicit authorized collateral release (never automatic without operator approval & rationale).
     */
    suspend fun releaseCollateralAuthorized(
        instrumentId: String,
        approverName: String,
        rationale: String
    ): Result<FinancialInstrumentEntity> {
        if (approverName.trim().length < 3) return Result.failure(IllegalArgumentException("Approver name required."))
        if (rationale.trim().length < 10) return Result.failure(IllegalArgumentException("Release rationale required (min 10 chars)."))
        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val existing = instrumentDao.getById(instrumentId)
                    ?: throw IllegalArgumentException("Instrument not found.")
                if (!existing.isCollateralPledged) {
                    throw IllegalStateException("Instrument has no active collateral pledge.")
                }
                val now = System.currentTimeMillis()
                releaseCollateralLocked(existing, approverName.trim(), rationale.trim(), now)
                val updated = existing.copy(isCollateralPledged = false, updatedAtMs = now)
                instrumentDao.update(updated)
                updated
            }
        }
    }

    /**
     * Global Asset Unlock Directive: removes off-chain collateral lock restrictions across all
     * financial_instruments and universal_vault_accounts without deleting rows or altering
     * valuations, principal amounts, or ledger/audit history.
     */
    suspend fun unlockAllOffChainCollateralLocks(
        approverName: String = "leonardg.base.eth"
    ): Result<Int> {
        val cleanApprover = approverName.trim().ifBlank { "leonardg.base.eth" }
        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val now = System.currentTimeMillis()
                val pledged = instrumentDao.getPledgedInstruments()
                var unlockedCount = 0
                for (inst in pledged) {
                    if (inst.collateralValueCents > 0L) {
                        releaseCollateralLocked(
                            inst = inst,
                            approver = cleanApprover,
                            rationale = "Global Asset Unlock Directive — unlocked for owner management & liquidity",
                            now = now
                        )
                    }
                    instrumentDao.update(
                        inst.copy(
                            isCollateralPledged = false,
                            updatedAtMs = now
                        )
                    )
                    unlockedCount++
                }
                val colVault = vaultDao.getByType(UniversalVaultType.COLLATERAL_VAULT.name)
                if (colVault != null && colVault.lockedCollateralCents > 0L) {
                    val remainingLocked = colVault.lockedCollateralCents
                    vaultDao.update(colVault.copy(lockedCollateralCents = 0L, updatedAtMs = now))
                    val digest = appendAuditLocked(
                        entityId = "GLOBAL_COLLATERAL_UNLOCK",
                        serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
                        action = "GLOBAL_ASSET_UNLOCK",
                        severity = "INFO",
                        detail = "Cleared residual off-chain locked collateral balance (${FinancialInstrumentEngine.formatUsdFromCents(remainingLocked)}) by $cleanApprover."
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = UniversalVaultType.COLLATERAL_VAULT.name,
                            postingType = "COLLATERAL_RELEASE",
                            balanceBucket = "LOCKED_COLLATERAL",
                            deltaCents = -remainingLocked,
                            resultingBalanceCents = 0L,
                            relatedInstrumentId = "GLOBAL_UNLOCK",
                            memo = "Global Asset Unlock Directive by $cleanApprover",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    unlockedCount++
                }
                unlockedCount
            }
        }
    }

    private suspend fun releaseCollateralLocked(
        inst: FinancialInstrumentEntity,
        approver: String,
        rationale: String,
        now: Long
    ) {
        val colVault = vaultDao.getByType(UniversalVaultType.COLLATERAL_VAULT.name) ?: return
        val nextLocked = max(0L, colVault.lockedCollateralCents - inst.collateralValueCents)
        vaultDao.update(colVault.copy(lockedCollateralCents = nextLocked, updatedAtMs = now))
        val digest = appendAuditLocked(
            entityId = inst.instrumentId,
            serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
            action = "COLLATERAL_RELEASED",
            severity = "WARN",
            detail = "Authorized collateral release '${inst.collateralRefId}' (${FinancialInstrumentEngine.formatUsdFromCents(inst.collateralValueCents)}) by $approver: $rationale"
        )
        postingDao.insert(
            VaultLedgerPostingEntity(
                vaultType = UniversalVaultType.COLLATERAL_VAULT.name,
                postingType = "COLLATERAL_RELEASE",
                balanceBucket = "LOCKED_COLLATERAL",
                deltaCents = -inst.collateralValueCents,
                resultingBalanceCents = nextLocked,
                relatedInstrumentId = inst.instrumentId,
                memo = "Authorized release by $approver: $rationale",
                auditDigest = digest,
                timestampMs = now
            )
        )
    }

    /**
     * Records an endorsement, assignment, drawee acceptance, presentment, or custody release.
     */
    suspend fun recordTransferOrEndorsement(
        instrumentId: String,
        actionType: TransferActionType,
        toParty: String,
        endorsementText: String,
        signerName: String,
        optionalBaseTxHash: String = ""
    ): Result<InstrumentTransferEntity> {
        val cleanTo = toParty.trim()
        val cleanSigner = signerName.trim()
        val cleanHash = optionalBaseTxHash.trim()
        if (cleanTo.length < 2) return Result.failure(IllegalArgumentException("Transferee / counterparty name required."))
        if (cleanSigner.length < 2) return Result.failure(IllegalArgumentException("Signer name required."))
        if (cleanHash.isNotBlank() && !FinancialInstrumentEngine.isValidTxHash(cleanHash)) {
            return Result.failure(IllegalArgumentException("Optional Base tx hash must be a valid 0x 64-hex hash."))
        }
        return runCatching {
            db.withTransaction {
                val existing = instrumentDao.getById(instrumentId)
                    ?: throw IllegalArgumentException("Instrument not found.")
                val state = InstrumentLifecycleState.fromString(existing.lifecycleState)
                if (state in setOf(InstrumentLifecycleState.DRAFT, InstrumentLifecycleState.CANCELLED, InstrumentLifecycleState.DISCHARGED, InstrumentLifecycleState.SETTLED)) {
                    throw IllegalStateException("Cannot execute ${actionType.label} while instrument is in state ${state.label}.")
                }
                val now = System.currentTimeMillis()
                val eSig = FinancialInstrumentEngine.sha256Hex("XFER|$instrumentId|${actionType.name}|${existing.currentHolderName}|$cleanTo|$cleanSigner|$now")
                val digest = appendAuditLocked(
                    entityId = instrumentId,
                    serviceId = FinancialInstrumentServiceIds.INSTRUMENT_REGISTRY,
                    action = "TRANSFER_${actionType.name}",
                    severity = "INFO",
                    detail = "${actionType.label}: ${existing.currentHolderName} -> $cleanTo (signed by $cleanSigner)."
                )
                val row = InstrumentTransferEntity(
                    instrumentId = instrumentId,
                    actionType = actionType.name,
                    fromParty = existing.currentHolderName,
                    toParty = cleanTo,
                    endorsementText = AppBuilderSecurityGuard.redactSecrets(endorsementText.trim().ifBlank { actionType.label }),
                    eSignatureHash = eSig,
                    baseTxHash = cleanHash,
                    auditDigest = digest,
                    timestampMs = now
                )
                transferDao.insert(row)

                val updated = when (actionType) {
                    TransferActionType.ACCEPTANCE_DRAWEE -> existing.copy(
                        acceptedAtMs = now,
                        lifecycleState = if (state == InstrumentLifecycleState.ISSUED) InstrumentLifecycleState.SERVICING.name else existing.lifecycleState,
                        updatedAtMs = now
                    )
                    TransferActionType.PRESENTMENT -> existing.copy(
                        lifecycleState = InstrumentLifecycleState.MATURED.name,
                        updatedAtMs = now
                    )
                    TransferActionType.CUSTODY_RELEASE -> existing.copy(
                        custodyVaultType = "",
                        currentHolderName = cleanTo,
                        lifecycleState = InstrumentLifecycleState.TRANSFERRED.name,
                        updatedAtMs = now
                    )
                    TransferActionType.CUSTODY_DEPOSIT -> existing.copy(
                        custodyVaultType = UniversalVaultType.INSTRUMENT_VAULT.name,
                        lifecycleState = InstrumentLifecycleState.IN_VAULT.name,
                        updatedAtMs = now
                    )
                    else -> existing.copy(
                        currentHolderName = cleanTo,
                        lifecycleState = InstrumentLifecycleState.TRANSFERRED.name,
                        updatedAtMs = now
                    )
                }
                instrumentDao.update(updated)
                row
            }
        }
    }

    /**
     * Records a verified Base on-chain token / attestation reference for an instrument.
     * Note: Does NOT change `legalClassification` into a negotiable instrument automatically.
     */
    suspend fun attachBaseOnChainReference(
        instrumentId: String,
        chainId: Long,
        contractAddress: String,
        tokenId: String,
        txHash: String
    ): Result<FinancialInstrumentEntity> {
        if (!FinancialInstrumentEngine.isValidEvmAddress(contractAddress)) {
            return Result.failure(IllegalArgumentException("Contract address must be a valid 0x 40-hex Base address."))
        }
        if (txHash.isNotBlank() && !FinancialInstrumentEngine.isValidTxHash(txHash)) {
            return Result.failure(IllegalArgumentException("Transaction hash must be a valid 0x 64-hex hash."))
        }
        return runCatching {
            db.withTransaction {
                val existing = instrumentDao.getById(instrumentId)
                    ?: throw IllegalArgumentException("Instrument not found.")
                val now = System.currentTimeMillis()
                val updated = existing.copy(
                    baseChainId = chainId,
                    baseContractAddress = contractAddress.trim(),
                    baseTokenId = tokenId.trim(),
                    baseTxHash = txHash.trim(),
                    updatedAtMs = now
                )
                instrumentDao.update(updated)
                if (txHash.isNotBlank()) {
                    trackedTxDao.insert(
                        TrackedTransactionEntity(
                            txHash = txHash.trim(),
                            chainId = chainId,
                            targetAddress = contractAddress.trim(),
                            note = "Instrument record $instrumentId (${existing.title})",
                            status = "PENDING",
                            createdAt = now
                        )
                    )
                }
                appendAuditLocked(
                    entityId = instrumentId,
                    serviceId = FinancialInstrumentServiceIds.INSTRUMENT_REGISTRY,
                    action = "BASE_ANCHOR_LINKED",
                    severity = "INFO",
                    detail = "Linked Base chain $chainId contract ${contractAddress.trim()} tokenId='${tokenId.trim()}'. Legal claim remains governed by signed contract."
                )
                updated
            }
        }
    }

    /**
     * Records an operator-verified payment against an instrument.
     * Optionally credits cleared payment funds into Settlement Vault (or Digital Asset Vault) if `creditToVault` is set.
     */
    suspend fun recordInstrumentPayment(
        instrumentId: String,
        amountCents: Long,
        receiptReference: String,
        creditToVault: UniversalVaultType?
    ): Result<FinancialInstrumentEntity> {
        if (amountCents <= 0L) return Result.failure(IllegalArgumentException("Payment amount must be greater than $0.00."))
        if (receiptReference.trim().length < 3) return Result.failure(IllegalArgumentException("Verified payment receipt/reference required."))
        if (creditToVault != null && !creditToVault.holdsLiquidWithdrawableFunds) {
            return Result.failure(IllegalArgumentException("Cleared payment proceeds can only credit Settlement Vault or Digital Asset Vault."))
        }
        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val existing = instrumentDao.getById(instrumentId)
                    ?: throw IllegalArgumentException("Instrument not found.")
                val now = System.currentTimeMillis()
                val schedule = FinancialInstrumentEngine.calculateServicing(
                    principalCents = existing.principalCents,
                    paidPrincipalCents = existing.paidPrincipalCents,
                    interestRateBps = existing.interestRateBps,
                    issueDateMs = existing.issueDateMs,
                    maturityDateMs = existing.maturityDateMs,
                    asOfMs = now
                )
                val interestPaid = minOf(amountCents, schedule.accruedInterestCents)
                val principalApplied = minOf(amountCents - interestPaid, schedule.remainingPrincipalCents)
                val newPaidPrincipal = existing.paidPrincipalCents + principalApplied
                val fullySettled = newPaidPrincipal >= existing.principalCents &&
                    (schedule.accruedInterestCents - interestPaid) <= 0L

                val updated = existing.copy(
                    paidPrincipalCents = newPaidPrincipal,
                    accruedInterestCents = max(0L, schedule.accruedInterestCents - interestPaid),
                    lifecycleState = if (fullySettled) InstrumentLifecycleState.SETTLED.name else InstrumentLifecycleState.SERVICING.name,
                    settledAtMs = if (fullySettled) now else existing.settledAtMs,
                    updatedAtMs = now
                )
                instrumentDao.update(updated)

                if (creditToVault != null) {
                    val v = vaultDao.getByType(creditToVault.name)!!
                    val nextAvail = v.availableCents + amountCents
                    vaultDao.update(v.copy(availableCents = nextAvail, updatedAtMs = now))
                    val digest = appendAuditLocked(
                        entityId = instrumentId,
                        serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
                        action = "PAYMENT_CREDITED_VAULT",
                        severity = "INFO",
                        detail = "Credited cleared proceeds ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} to ${creditToVault.displayName} (ref: ${receiptReference.trim()})."
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = creditToVault.name,
                            postingType = "PAYMENT_SERVICING",
                            balanceBucket = "AVAILABLE",
                            deltaCents = amountCents,
                            resultingBalanceCents = nextAvail,
                            relatedInstrumentId = instrumentId,
                            receiptReference = receiptReference.trim(),
                            memo = "Instrument payment ($instrumentId) · principal ${FinancialInstrumentEngine.formatUsdFromCents(principalApplied)}, interest ${FinancialInstrumentEngine.formatUsdFromCents(interestPaid)}",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                }

                appendAuditLocked(
                    entityId = instrumentId,
                    serviceId = FinancialInstrumentServiceIds.BALANCE_ENGINE,
                    action = if (fullySettled) "INSTRUMENT_SETTLED" else "SERVICING_PAYMENT",
                    severity = "INFO",
                    detail = "Recorded ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} payment (ref: ${receiptReference.trim()}). Remaining principal: ${FinancialInstrumentEngine.formatUsdFromCents(max(0L, existing.principalCents - newPaidPrincipal))}."
                )
                updated
            }
        }
    }

    /**
     * Records an operator-verified cleared liquid deposit into Settlement or Digital Asset Vault.
     * Supports marking funds as AVAILABLE (cleared), PENDING (awaiting settlement), or RESTRICTED (held).
     */
    suspend fun recordVerifiedVaultDeposit(
        vaultType: UniversalVaultType,
        bucket: String, // AVAILABLE, PENDING, RESTRICTED
        amountCents: Long,
        receiptReference: String,
        memo: String
    ): Result<UniversalVaultAccountEntity> {
        if (!vaultType.holdsLiquidWithdrawableFunds) {
            return Result.failure(IllegalArgumentException("Liquid deposits belong only in Settlement Vault or Digital Asset Vault."))
        }
        if (amountCents <= 0L) return Result.failure(IllegalArgumentException("Deposit amount must be greater than $0.00."))
        if (receiptReference.trim().length < 3) return Result.failure(IllegalArgumentException("Receipt / wire / tx reference is required."))
        val safeBucket = bucket.uppercase().takeIf { it in setOf("AVAILABLE", "PENDING", "RESTRICTED") }
            ?: return Result.failure(IllegalArgumentException("Invalid balance bucket."))

        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val existing = vaultDao.getByType(vaultType.name)!!
                val now = System.currentTimeMillis()
                val updated = when (safeBucket) {
                    "AVAILABLE" -> existing.copy(availableCents = existing.availableCents + amountCents, updatedAtMs = now)
                    "PENDING" -> existing.copy(pendingCents = existing.pendingCents + amountCents, updatedAtMs = now)
                    else -> existing.copy(restrictedCents = existing.restrictedCents + amountCents, updatedAtMs = now)
                }
                vaultDao.update(updated)
                val resulting = when (safeBucket) {
                    "AVAILABLE" -> updated.availableCents
                    "PENDING" -> updated.pendingCents
                    else -> updated.restrictedCents
                }
                val digest = appendAuditLocked(
                    entityId = vaultType.name,
                    serviceId = FinancialInstrumentServiceIds.UNIVERSAL_VAULT,
                    action = "DEPOSIT_$safeBucket",
                    severity = "INFO",
                    detail = "Operator-recorded $safeBucket deposit of ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} to ${vaultType.displayName} (ref: ${receiptReference.trim()})."
                )
                postingDao.insert(
                    VaultLedgerPostingEntity(
                        vaultType = vaultType.name,
                        postingType = if (safeBucket == "AVAILABLE") "DEPOSIT_CLEARED" else "RESTRICTED_HOLD",
                        balanceBucket = safeBucket,
                        deltaCents = amountCents,
                        resultingBalanceCents = resulting,
                        receiptReference = receiptReference.trim(),
                        memo = AppBuilderSecurityGuard.redactSecrets(memo.trim().ifBlank { "Verified deposit ($safeBucket)" }),
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                updated
            }
        }
    }

    /**
     * Step 1 of Withdrawal: Runs 8-gate preflight inside a transaction, reserves `available -> pending`
     * to prevent concurrent double-spend, and creates a `PENDING_APPROVAL` request.
     * NEVER marks a request as `CONFIRMED` on creation.
     */
    suspend fun submitWithdrawalRequest(
        operatorIdentity: String,
        sourceVaultType: UniversalVaultType,
        destinationType: WithdrawalDestinationType,
        destinationVaultType: UniversalVaultType?,
        destinationAddress: String,
        assetSymbol: String,
        amountCents: Long,
        idempotencyKey: String,
        relatedInstrumentId: String = "",
        useTestnet: Boolean = false
    ): Result<Pair<WithdrawalRequestEntity, WithdrawalPreflightResult>> {
        return runCatching {
            db.withTransaction {
                ensureDefaultVaultsInitialized()
                val sourceVault = vaultDao.getByType(sourceVaultType.name)
                val existingKeys = withdrawalDao.getAllIdempotencyKeys().toSet()
                val linkedInst = relatedInstrumentId.trim().takeIf { it.isNotBlank() }?.let {
                    instrumentDao.getById(it)
                }
                val preflight = FinancialInstrumentEngine.simulateAndAuthorizeWithdrawal(
                    operatorIdentity = operatorIdentity,
                    sourceVault = sourceVault,
                    destinationType = destinationType,
                    destinationVaultType = destinationVaultType,
                    destinationAddress = destinationAddress,
                    amountCents = amountCents,
                    idempotencyKey = idempotencyKey,
                    existingIdempotencyKeys = existingKeys,
                    linkedInstrument = linkedInst,
                    useTestnet = useTestnet
                )
                if (!preflight.eligible) {
                    appendAuditLocked(
                        entityId = sourceVaultType.name,
                        serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                        action = "WITHDRAWAL_BLOCKED",
                        severity = "WARN",
                        detail = preflight.simulationSummary
                    )
                    throw IllegalStateException(preflight.simulationSummary)
                }

                val now = System.currentTimeMillis()
                val wId = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}"
                val cleanVault = sourceVault!!
                val nextAvail = cleanVault.availableCents - amountCents
                val nextPend = cleanVault.pendingCents + amountCents
                vaultDao.update(cleanVault.copy(availableCents = nextAvail, pendingCents = nextPend, updatedAtMs = now))

                val req = WithdrawalRequestEntity(
                    withdrawalId = wId,
                    idempotencyKey = idempotencyKey.trim(),
                    sourceVaultType = sourceVaultType.name,
                    destinationType = destinationType.name,
                    destinationVaultType = destinationVaultType?.name.orEmpty(),
                    destinationAddress = destinationVaultType?.displayName ?: destinationAddress.trim(),
                    assetSymbol = assetSymbol.trim().uppercase().ifBlank { cleanVault.currency },
                    amountCents = amountCents,
                    relatedInstrumentId = relatedInstrumentId.trim(),
                    requestedBy = operatorIdentity.trim(),
                    status = WithdrawalStatus.PENDING_APPROVAL.name,
                    gatesPassedCount = preflight.gates.count { it.passed },
                    gatesTotalCount = preflight.gates.size,
                    simulationSummary = preflight.simulationSummary,
                    simulatedCalldataHex = preflight.simulatedCalldataHex.orEmpty(),
                    targetContractAddress = preflight.targetContractAddress.orEmpty(),
                    createdAtMs = now
                )
                withdrawalDao.insert(req)

                val digest = appendAuditLocked(
                    entityId = wId,
                    serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                    action = "WITHDRAWAL_RESERVED",
                    severity = "INFO",
                    detail = "Reserved ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} ${req.assetSymbol} from ${sourceVaultType.displayName} -> ${req.destinationAddress}. Awaiting explicit human approval."
                )
                postingDao.insert(
                    VaultLedgerPostingEntity(
                        vaultType = sourceVaultType.name,
                        postingType = "WITHDRAWAL_RESERVE",
                        balanceBucket = "PENDING",
                        deltaCents = amountCents,
                        resultingBalanceCents = nextPend,
                        relatedWithdrawalId = wId,
                        relatedInstrumentId = relatedInstrumentId.trim(),
                        memo = "Held pending human approval ($wId)",
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                req to preflight
            }
        }
    }

    /**
     * Explicit human approval or rejection gate.
     * - If rejected: rolls back `pending -> available` atomically.
     * - If approved & INTERNAL_VAULT_TRANSFER: executes atomic internal vault transfer immediately (`CONFIRMED`).
     * - If approved & external / Base payout: moves to `AWAITING_ONCHAIN_CONFIRMATION` (never claims confirmed early!).
     */
    suspend fun decideWithdrawal(
        withdrawalId: String,
        approve: Boolean,
        approverName: String,
        rationale: String
    ): Result<WithdrawalRequestEntity> {
        if (approverName.trim().length < 3) return Result.failure(IllegalArgumentException("Approver name required (min 3 chars)."))
        if (rationale.trim().length < 8) return Result.failure(IllegalArgumentException("Approval/rejection rationale required (min 8 chars)."))
        return runCatching {
            db.withTransaction {
                val req = withdrawalDao.getById(withdrawalId)
                    ?: throw IllegalArgumentException("Withdrawal request $withdrawalId not found.")
                if (req.status != WithdrawalStatus.PENDING_APPROVAL.name) {
                    throw IllegalStateException("Request $withdrawalId is already ${req.status}.")
                }
                val now = System.currentTimeMillis()
                val sourceVault = vaultDao.getByType(req.sourceVaultType)
                    ?: throw IllegalStateException("Source vault missing.")

                if (!approve) {
                    val restoredAvail = sourceVault.availableCents + req.amountCents
                    val restoredPend = max(0L, sourceVault.pendingCents - req.amountCents)
                    vaultDao.update(sourceVault.copy(availableCents = restoredAvail, pendingCents = restoredPend, updatedAtMs = now))
                    val digest = appendAuditLocked(
                        entityId = withdrawalId,
                        serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                        action = "WITHDRAWAL_REJECTED_ROLLBACK",
                        severity = "WARN",
                        detail = "Rejected by ${approverName.trim()}: ${rationale.trim()}. Returned ${FinancialInstrumentEngine.formatUsdFromCents(req.amountCents)} to available balance."
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = req.sourceVaultType,
                            postingType = "WITHDRAWAL_RELEASE",
                            balanceBucket = "AVAILABLE",
                            deltaCents = req.amountCents,
                            resultingBalanceCents = restoredAvail,
                            relatedWithdrawalId = withdrawalId,
                            memo = "Rollback on rejection by ${approverName.trim()}",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    val rejected = req.copy(
                        status = WithdrawalStatus.REJECTED.name,
                        approverName = approverName.trim(),
                        approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        receiptDigest = digest,
                        decidedAtMs = now
                    )
                    withdrawalDao.update(rejected)
                    return@withTransaction rejected
                }

                val destType = WithdrawalDestinationType.fromString(req.destinationType)
                if (destType == WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER) {
                    val destVault = vaultDao.getByType(req.destinationVaultType)
                        ?: throw IllegalStateException("Destination vault ${req.destinationVaultType} not found.")
                    val nextSourcePend = max(0L, sourceVault.pendingCents - req.amountCents)
                    val nextDestAvail = destVault.availableCents + req.amountCents
                    vaultDao.update(sourceVault.copy(pendingCents = nextSourcePend, updatedAtMs = now))
                    vaultDao.update(destVault.copy(availableCents = nextDestAvail, updatedAtMs = now))
                    val digest = appendAuditLocked(
                        entityId = withdrawalId,
                        serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                        action = "INTERNAL_TRANSFER_CONFIRMED",
                        severity = "INFO",
                        detail = "Internal transfer of ${FinancialInstrumentEngine.formatUsdFromCents(req.amountCents)} from ${sourceVault.displayName} -> ${destVault.displayName} approved by ${approverName.trim()}."
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = sourceVault.vaultType,
                            postingType = "TRANSFER_OUT",
                            balanceBucket = "PENDING",
                            deltaCents = -req.amountCents,
                            resultingBalanceCents = nextSourcePend,
                            relatedWithdrawalId = withdrawalId,
                            memo = "Transferred to ${destVault.displayName}",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    postingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = destVault.vaultType,
                            postingType = "TRANSFER_IN",
                            balanceBucket = "AVAILABLE",
                            deltaCents = req.amountCents,
                            resultingBalanceCents = nextDestAvail,
                            relatedWithdrawalId = withdrawalId,
                            memo = "Received from ${sourceVault.displayName}",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    val completed = req.copy(
                        status = WithdrawalStatus.CONFIRMED.name,
                        approverName = approverName.trim(),
                        approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        receiptDigest = digest,
                        decidedAtMs = now,
                        confirmedAtMs = now
                    )
                    withdrawalDao.update(completed)
                    completed
                } else {
                    // External withdrawal stays AWAITING_ONCHAIN_CONFIRMATION until verified tx hash / receipt
                    val digest = appendAuditLocked(
                        entityId = withdrawalId,
                        serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                        action = "WITHDRAWAL_APPROVED_AWAITING_CONFIRM",
                        severity = "INFO",
                        detail = "Approved by ${approverName.trim()}: ${rationale.trim()}. Awaiting external broadcast & verified receipt/tx hash."
                    )
                    val approved = req.copy(
                        status = WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION.name,
                        approverName = approverName.trim(),
                        approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        receiptDigest = digest,
                        decidedAtMs = now
                    )
                    withdrawalDao.update(approved)
                    approved
                }
            }
        }
    }

    /**
     * Finalizes an approved external withdrawal ONLY when a real Base tx hash (`0x` 64-hex)
     * or verified settlement receipt reference is provided.
     */
    suspend fun confirmExternalWithdrawalReceipt(
        withdrawalId: String,
        txHashOrReceipt: String,
        chainId: Long = 8453L
    ): Result<WithdrawalRequestEntity> {
        val cleanRef = txHashOrReceipt.trim()
        return runCatching {
            db.withTransaction {
                val req = withdrawalDao.getById(withdrawalId)
                    ?: throw IllegalArgumentException("Withdrawal $withdrawalId not found.")
                if (req.status != WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION.name) {
                    throw IllegalStateException("Withdrawal must be approved & awaiting confirmation first (current: ${req.status}).")
                }
                val destType = WithdrawalDestinationType.fromString(req.destinationType)
                if (destType.requiresEvmAddress && !FinancialInstrumentEngine.isValidTxHash(cleanRef)) {
                    throw IllegalArgumentException("Base network withdrawals require a valid 0x 64-hex transaction hash before marking CONFIRMED.")
                }
                if (!destType.requiresEvmAddress && cleanRef.length < 4) {
                    throw IllegalArgumentException("Verified settlement receipt reference required (min 4 chars).")
                }
                val now = System.currentTimeMillis()
                val sourceVault = vaultDao.getByType(req.sourceVaultType)
                    ?: throw IllegalStateException("Source vault missing.")
                val nextPend = max(0L, sourceVault.pendingCents - req.amountCents)
                vaultDao.update(sourceVault.copy(pendingCents = nextPend, updatedAtMs = now))

                val digest = appendAuditLocked(
                    entityId = withdrawalId,
                    serviceId = FinancialInstrumentServiceIds.WITHDRAWAL_ENGINE,
                    action = "WITHDRAWAL_CONFIRMED",
                    severity = "INFO",
                    detail = "Confirmed ${FinancialInstrumentEngine.formatUsdFromCents(req.amountCents)} ${req.assetSymbol} payout to ${req.destinationAddress} (receipt/tx: $cleanRef)."
                )
                postingDao.insert(
                    VaultLedgerPostingEntity(
                        vaultType = req.sourceVaultType,
                        postingType = "WITHDRAWAL_CONFIRMED",
                        balanceBucket = "PENDING",
                        deltaCents = -req.amountCents,
                        resultingBalanceCents = nextPend,
                        relatedWithdrawalId = withdrawalId,
                        receiptReference = cleanRef,
                        memo = "Settled external payout ($cleanRef)",
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                if (destType.requiresEvmAddress) {
                    trackedTxDao.insert(
                        TrackedTransactionEntity(
                            txHash = cleanRef,
                            chainId = chainId,
                            targetAddress = req.destinationAddress,
                            note = "Withdrawal $withdrawalId (${FinancialInstrumentEngine.formatUsdFromCents(req.amountCents)} ${req.assetSymbol})",
                            status = "CONFIRMED",
                            createdAt = now
                        )
                    )
                }
                val confirmed = req.copy(
                    status = WithdrawalStatus.CONFIRMED.name,
                    externalTxHash = cleanRef,
                    receiptDigest = digest,
                    confirmedAtMs = now
                )
                withdrawalDao.update(confirmed)
                confirmed
            }
        }
    }

    /**
     * Verifies the integrity of the entire SHA-256 hash-chained instrument audit log.
     */
    suspend fun verifyAuditChainIntegrity(): Pair<Boolean, Int> {
        val entries = auditDao.getAllChronological()
        var prev = "GENESIS_ANIKA_FIN_V1"
        for (entry in entries) {
            val expected = FinancialInstrumentEngine.computeChainedAuditDigest(
                previousDigest = prev,
                entityId = entry.entityId,
                action = entry.action,
                detail = entry.detail,
                timestampMs = entry.timestampMs
            )
            if (entry.previousDigest != prev || entry.auditDigest != expected) {
                return false to entries.size
            }
            prev = entry.auditDigest
        }
        return true to entries.size
    }

    /**
     * Syncs user-owned instruments & withdrawal records to Firebase Firestore strictly under `/users/{uid}/...`.
     * Requires active Google Sign-In; never calls anonymous auth.
     */
    suspend fun syncRegistryToFirestore(firestore: FirebaseFirestore): Result<Int> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google on Cloud & Ops Hub before syncing instruments to Firestore."))
        return try {
            val list = instrumentDao.getAllOnce()
            var synced = 0
            for (inst in list) {
                val docRef = firestore.collection("users").document(uid)
                    .collection("financial_instruments").document(inst.instrumentId)
                val payload = mapOf(
                    "userId" to uid,
                    "instrumentId" to inst.instrumentId,
                    "marketDivision" to inst.marketDivision,
                    "instrumentFamily" to inst.instrumentFamily,
                    "title" to inst.title.take(180),
                    "lifecycleState" to inst.lifecycleState,
                    "legalClassification" to inst.legalClassification,
                    "principalCents" to inst.principalCents,
                    "paidPrincipalCents" to inst.paidPrincipalCents,
                    "interestRateBps" to inst.interestRateBps,
                    "currency" to inst.currency,
                    "issuerName" to inst.issuerName.take(120),
                    "payeeName" to inst.payeeName.take(120),
                    "currentHolderName" to inst.currentHolderName.take(120),
                    "documentHash" to inst.documentHash,
                    "isCollateralPledged" to inst.isCollateralPledged,
                    "baseTxHash" to inst.baseTxHash.take(128),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                synced++
            }
            appendAuditLocked(
                entityId = "FIRESTORE_SYNC",
                serviceId = FinancialInstrumentServiceIds.INSTRUMENT_REGISTRY,
                action = "FIRESTORE_SYNC_OK",
                severity = "INFO",
                detail = "Synced $synced financial instrument(s) to Firestore under /users/$uid/financial_instruments."
            )
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppBuilderSecurityGuard.redactSecrets(e.message ?: "Firestore sync failed")))
        }
    }

    private suspend fun appendAuditLocked(
        entityId: String,
        serviceId: String,
        action: String,
        severity: String,
        detail: String
    ): String {
        val now = System.currentTimeMillis()
        val safeDetail = AppBuilderSecurityGuard.redactSecrets(detail)
        val prev = auditDao.getLatestDigest() ?: "GENESIS_ANIKA_FIN_V1"
        val digest = FinancialInstrumentEngine.computeChainedAuditDigest(
            previousDigest = prev,
            entityId = entityId,
            action = action,
            detail = safeDetail,
            timestampMs = now
        )
        auditDao.insert(
            InstrumentAuditLogEntity(
                entityId = entityId,
                serviceId = serviceId,
                action = action,
                severity = severity,
                detail = safeDetail,
                auditDigest = digest,
                previousDigest = prev,
                timestampMs = now
            )
        )
        globalAuditDao.insert(
            AuditLogEntity(
                category = "FIN_INSTRUMENTS",
                action = action,
                detail = "[$entityId] $safeDetail",
                severity = severity,
                timestamp = now
            )
        )
        runCatching { fileAuditLogger?.append(category = "FIN_INSTRUMENTS", action = action, detail = "[$entityId] $safeDetail") }
        return digest
    }
}
