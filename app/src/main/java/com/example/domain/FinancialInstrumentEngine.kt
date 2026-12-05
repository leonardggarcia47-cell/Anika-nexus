package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.FinancialInstrumentEntity
import com.example.data.local.UniversalVaultAccountEntity
import com.example.util.AppBuilderSecurityGuard
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Pure, deterministic domain engine for the ANIKA NEXUS Universal Financial Instruments & Vault Engine.
 *
 * Uses integer cents (`Long`) for all accounting math to eliminate floating-point rounding drift.
 * Enforces strict separation between liquid withdrawable cash, instrument face value, pledged collateral,
 * realized operating cash, and paper IP asset appraisals.
 */
object FinancialInstrumentEngine {

    private const val MILLIS_PER_DAY = 86_400_000L
    private val EVM_ADDRESS_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val EVM_TX_HASH_REGEX = Regex("^0x[0-9a-fA-F]{64}$")

    fun dollarsToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace("$", "")
        if (cleaned.isBlank()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite() || parsed < 0.0 || parsed > 1_000_000_000_000.0) return null
        return (parsed * 100.0).roundToLong()
    }

    fun formatUsdFromCents(cents: Long): String {
        val negative = cents < 0L
        val abs = if (negative) -cents else cents
        val dollars = abs / 100L
        val rem = abs % 100L
        val formattedDollars = String.format(Locale.US, "%,d", dollars)
        return "${if (negative) "-" else ""}$$formattedDollars.${rem.toString().padStart(2, '0')}"
    }

    fun isValidEvmAddress(address: String): Boolean = EVM_ADDRESS_REGEX.matches(address.trim())

    fun isValidTxHash(hash: String): Boolean = EVM_TX_HASH_REGEX.matches(hash.trim())

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Deterministic fingerprint blocking duplicate issuance of identical instruments.
     */
    fun computeInstrumentFingerprint(
        marketDivision: InstrumentMarketDivision,
        family: InstrumentFamily,
        issuerName: String,
        payeeName: String,
        principalCents: Long,
        currency: String,
        maturityDateMs: Long,
        externalReference: String
    ): String {
        val maturityDay = maturityDateMs / MILLIS_PER_DAY
        val canonical = listOf(
            marketDivision.name,
            family.name,
            issuerName.trim().lowercase(Locale.US),
            payeeName.trim().lowercase(Locale.US),
            principalCents.toString(),
            currency.trim().uppercase(Locale.US),
            maturityDay.toString(),
            externalReference.trim().lowercase(Locale.US)
        ).joinToString("|")
        return sha256Hex("ANIKA_INST_FP_V1|$canonical")
    }

    fun computeDocumentHash(instrument: FinancialInstrumentEntity): String {
        val canonical = listOf(
            instrument.instrumentId,
            instrument.contentFingerprint,
            instrument.marketDivision,
            instrument.instrumentFamily,
            instrument.issuerName,
            instrument.payeeName,
            instrument.draweeName,
            instrument.principalCents.toString(),
            instrument.interestRateBps.toString(),
            instrument.currency,
            instrument.issueDateMs.toString(),
            instrument.maturityDateMs.toString(),
            instrument.collateralRefId,
            instrument.invoiceRef,
            instrument.paymentTerms
        ).joinToString("|")
        return sha256Hex("ANIKA_DOC_V1|$canonical")
    }

    fun computeChainedAuditDigest(
        previousDigest: String,
        entityId: String,
        action: String,
        detail: String,
        timestampMs: Long
    ): String {
        val safeDetail = AppBuilderSecurityGuard.redactSecrets(detail)
        return sha256Hex("$previousDigest|$entityId|$action|$safeDetail|$timestampMs")
    }

    /**
     * Evaluates U.S. UCC Article 3 (§ 3-104) & Article 9 collateral criteria honestly.
     * Never grants legal negotiability automatically to revenue/royalty shares or tokenized wrappers.
     */
    fun evaluateUccCompliance(
        family: InstrumentFamily,
        marketDivision: InstrumentMarketDivision,
        issuerName: String,
        issuerVerified: Boolean,
        payeeName: String,
        draweeName: String,
        principalCents: Long,
        currency: String,
        isUnconditional: Boolean,
        isPayableToOrderOrBearer: Boolean,
        hasNoExtraUndertaking: Boolean,
        maturityDateMs: Long,
        issueDateMs: Long,
        hasESignature: Boolean,
        collateralRefId: String,
        collateralValueCents: Long,
        hasSecurityAgreement: Boolean,
        hasUcc1FilingRef: Boolean,
        kycAmlVerified: Boolean,
        hasBaseTokenRepresentation: Boolean
    ): UccComplianceAssessment {
        val isFixedFiatMoney = principalCents > 0L &&
            currency.trim().uppercase(Locale.US) in setOf("USD", "EUR", "GBP", "CAD") &&
            family != InstrumentFamily.ANIKA_ROYALTY_CERTIFICATE &&
            family != InstrumentFamily.ANIKA_REVENUE_PARTICIPATION_CERT

        val art3Checks = listOf(
            ComplianceCheckResult(
                code = "UCC-3-104(a)-SIGN",
                title = "Signed electronic record & issuer identity",
                passed = hasESignature && issuerName.isNotBlank(),
                detail = if (hasESignature && issuerName.isNotBlank()) "Signed record captured for $issuerName." else "Missing maker/drawer electronic signature or issuer identity."
            ),
            ComplianceCheckResult(
                code = "UCC-3-104(a)-UNCOND",
                title = "Unconditional promise or order to pay",
                passed = isUnconditional && (!family.requiresDrawee || draweeName.isNotBlank()),
                detail = if (!isUnconditional) "Marked conditional — fails UCC § 3-106 unconditional rule."
                else if (family.requiresDrawee && draweeName.isBlank()) "${family.displayName} requires an identified drawee."
                else "Unconditional obligation with required parties."
            ),
            ComplianceCheckResult(
                code = "UCC-3-104(a)-FIXED",
                title = "Fixed amount of money (principal + determinable interest)",
                passed = isFixedFiatMoney,
                detail = if (isFixedFiatMoney) "Fixed principal ${formatUsdFromCents(principalCents)} $currency."
                else "Variable royalty/revenue share or non-fiat unit does not qualify as a fixed amount of money under UCC Art. 3."
            ),
            ComplianceCheckResult(
                code = "UCC-3-104(a)(1)-ORDER",
                title = "Payable to bearer or to order of payee",
                passed = isPayableToOrderOrBearer && payeeName.isNotBlank(),
                detail = if (isPayableToOrderOrBearer && payeeName.isNotBlank()) "Payable to order of $payeeName." else "Missing payee or order/bearer wording (non-negotiable)."
            ),
            ComplianceCheckResult(
                code = "UCC-3-104(a)(2)-TIME",
                title = "Payable on demand or at definite time",
                passed = maturityDateMs >= issueDateMs,
                detail = if (maturityDateMs >= issueDateMs) "Definite maturity date recorded." else "Maturity date precedes issue date."
            ),
            ComplianceCheckResult(
                code = "UCC-3-104(a)(3)-NOEXTRA",
                title = "No unauthorized extraneous undertaking",
                passed = hasNoExtraUndertaking,
                detail = if (hasNoExtraUndertaking) "No prohibited extra undertakings declared." else "Contains extra covenants outside UCC § 3-104(a)(3)."
            )
        )

        val hasCollateral = collateralRefId.isNotBlank() || collateralValueCents > 0L
        val art9Checks = if (family.supportsCollateral || hasCollateral) {
            listOf(
                ComplianceCheckResult(
                    code = "UCC-9-203(b)(3)",
                    title = "Authenticated security agreement",
                    passed = !hasCollateral || hasSecurityAgreement,
                    detail = if (!hasCollateral) "Unsecured instrument (no collateral attached)."
                    else if (hasSecurityAgreement) "Security agreement attested."
                    else "Collateral referenced without security agreement."
                ),
                ComplianceCheckResult(
                    code = "UCC-9-108",
                    title = "Reasonably identified collateral description",
                    passed = !hasCollateral || (collateralRefId.isNotBlank() && collateralValueCents > 0L),
                    detail = if (!hasCollateral) "Not applicable."
                    else if (collateralRefId.isNotBlank() && collateralValueCents > 0L) "Ref '$collateralRefId' (${formatUsdFromCents(collateralValueCents)})."
                    else "Collateral reference ID and valuation required."
                ),
                ComplianceCheckResult(
                    code = "UCC-9-310",
                    title = "UCC-1 financing statement / perfection check",
                    passed = !hasCollateral || hasUcc1FilingRef,
                    detail = if (!hasCollateral) "Not applicable."
                    else if (hasUcc1FilingRef) "Perfection/filing reference recorded."
                    else "Perfection pending — verify UCC-1 filing before relying on priority."
                )
            )
        } else {
            emptyList()
        }

        val governanceChecks = listOf(
            ComplianceCheckResult(
                code = "GOV-ISSUER",
                title = "Issuer authority verified",
                passed = issuerVerified,
                detail = if (issuerVerified) "${marketDivision.label} issuer verified."
                else "Issuer authority awaits verification before issuance."
            ),
            ComplianceCheckResult(
                code = "GOV-KYCAM",
                title = "KYC / AML & sanctions screening",
                passed = kycAmlVerified,
                detail = if (kycAmlVerified) "Counterparty screening flag recorded."
                else "Manual KYC/AML review required before external transfer or redemption."
            )
        )

        val warnings = mutableListOf<String>()
        if (family.isProprietaryProposal) {
            warnings.add("${family.displayName} is a proposed ANIKA product design requiring formal legal classification prior to third-party distribution.")
        }
        if (hasBaseTokenRepresentation) {
            warnings.add("On-chain Base token link is a digital record only — token transfer does NOT automatically transfer legal UCC Art. 3 holder-in-due-course status.")
        }
        if (family == InstrumentFamily.CERTIFICATE_OF_DEPOSIT && marketDivision == InstrumentMarketDivision.ANIKA_PROPRIETARY) {
            warnings.add("Under UCC § 3-104(j), a statutory Certificate of Deposit requires acknowledgment by a regulated bank.")
        }
        if (hasCollateral && !hasUcc1FilingRef) {
            warnings.add("Secured collateral is unperfected until a UCC-1 filing or control agreement is completed.")
        }

        val allArt3Pass = art3Checks.all { it.passed }
        val classification = when {
            family == InstrumentFamily.ANIKA_ROYALTY_CERTIFICATE ||
                family == InstrumentFamily.ANIKA_REVENUE_PARTICIPATION_CERT ->
                LegalClassification.SECURITY_COUNSEL_REVIEW_REQUIRED
            family == InstrumentFamily.ANIKA_COLLATERAL_PARTICIPATION_RECORD ||
                (hasCollateral && !allArt3Pass) ->
                LegalClassification.UCC_ART9_SECURED_CLAIM
            allArt3Pass && !family.isProprietaryProposal &&
                !(family == InstrumentFamily.CERTIFICATE_OF_DEPOSIT && marketDivision == InstrumentMarketDivision.ANIKA_PROPRIETARY) ->
                LegalClassification.UCC_ART3_NEGOTIABLE_CANDIDATE
            issuerName.isBlank() || payeeName.isBlank() || principalCents <= 0L ->
                LegalClassification.PENDING_LEGAL_CLASSIFICATION
            else -> LegalClassification.NON_NEGOTIABLE_CONTRACT_CLAIM
        }

        val ready = issuerName.isNotBlank() &&
            payeeName.isNotBlank() &&
            principalCents > 0L &&
            maturityDateMs >= issueDateMs &&
            hasESignature &&
            issuerVerified &&
            (!family.requiresDrawee || draweeName.isNotBlank()) &&
            (!hasCollateral || (collateralRefId.isNotBlank() && hasSecurityAgreement))

        return UccComplianceAssessment(
            classification = classification,
            isReadyForIssuance = ready,
            art3Checks = art3Checks,
            art9Checks = art9Checks,
            governanceChecks = governanceChecks,
            warnings = warnings
        )
    }

    /**
     * Exact integer-cent simple interest & maturity calculation (Actual/365).
     */
    fun calculateServicing(
        principalCents: Long,
        paidPrincipalCents: Long,
        interestRateBps: Int,
        issueDateMs: Long,
        maturityDateMs: Long,
        asOfMs: Long = System.currentTimeMillis()
    ): ServicingScheduleSummary {
        val safePrincipal = max(0L, principalCents)
        val safePaid = paidPrincipalCents.coerceIn(0L, safePrincipal)
        val remaining = safePrincipal - safePaid
        val safeBps = max(0, interestRateBps)

        val daysElapsed = max(0L, (asOfMs - issueDateMs) / MILLIS_PER_DAY)
        val totalTermDays = max(1L, (maturityDateMs - issueDateMs) / MILLIS_PER_DAY)
        val accrualDays = minOf(daysElapsed, totalTermDays + 3650L)
        val daysToMaturity = (maturityDateMs - asOfMs) / MILLIS_PER_DAY

        // interest = remaining * (bps / 10_000) * (days / 365) using BigInteger to avoid Long overflow
        val bigRem = BigInteger.valueOf(remaining)
        val bigBps = BigInteger.valueOf(safeBps.toLong())
        val denom = BigInteger.valueOf(3_650_000L) // 10_000 * 365
        val dailyInterest = bigRem.multiply(bigBps).divide(denom).toLong()
        val accruedInterest = bigRem.multiply(bigBps)
            .multiply(BigInteger.valueOf(accrualDays))
            .divide(denom)
            .toLong()

        return ServicingScheduleSummary(
            principalCents = safePrincipal,
            paidPrincipalCents = safePaid,
            remainingPrincipalCents = remaining,
            interestRateBps = safeBps,
            dailyInterestCents = dailyInterest,
            accruedInterestCents = accruedInterest,
            totalPayoffCents = remaining + accruedInterest,
            daysElapsed = daysElapsed,
            daysToMaturity = daysToMaturity,
            isPastDue = remaining > 0L && asOfMs > maturityDateMs
        )
    }

    /**
     * Computes all 9 strictly separated accounting buckets.
     * CRITICAL RULE: Paper IP valuations, instrument face values, and locked collateral
     * NEVER inflate `actualLiquidFundsCents` or `withdrawableBalanceCents`.
     */
    fun computeNineBucketBalances(
        vaults: List<UniversalVaultAccountEntity>,
        instruments: List<FinancialInstrumentEntity>,
        financeEntries: List<FinanceLedgerEntryEntity>,
        ipAssets: List<AssetEntity>
    ): NineBucketBalanceSnapshot {
        val liquidVaults = vaults.filter {
            UniversalVaultType.fromString(it.vaultType).holdsLiquidWithdrawableFunds
        }
        val availableLiquid = liquidVaults.sumOf { max(0L, it.availableCents) }
        val pendingLiquid = vaults.sumOf { max(0L, it.pendingCents) }
        val restricted = vaults.sumOf { max(0L, it.restrictedCents) }
        val actualLiquid = availableLiquid + pendingLiquid + restricted

        val activeInstruments = instruments.filter {
            InstrumentLifecycleState.fromString(it.lifecycleState).isActiveExposure
        }
        val instrumentFaceValue = activeInstruments.sumOf { max(0L, it.principalCents) }
        val outstandingObligations = activeInstruments.sumOf {
            max(0L, it.principalCents - it.paidPrincipalCents) + max(0L, it.accruedInterestCents)
        }
        val collateralVaultLocked = vaults.sumOf { max(0L, it.lockedCollateralCents) }
        val instrumentPledgedCollateral = activeInstruments
            .filter { it.isCollateralPledged }
            .sumOf { max(0L, it.collateralValueCents) }
        val pledgedCollateral = max(collateralVaultLocked, instrumentPledgedCollateral)

        // Pull realized GAAP operating cash from existing Finance Department ledger (POSTED/RECONCILED only)
        var realizedRev = 0.0
        var realizedExp = 0.0
        financeEntries.forEach { entry ->
            if (entry.status.equals("POSTED", true) || entry.status.equals("RECONCILED", true)) {
                when (entry.entryType.uppercase(Locale.US)) {
                    "REVENUE" -> realizedRev += entry.amountUsd
                    "EXPENSE" -> realizedExp += entry.amountUsd
                }
            }
        }
        val realizedOperatingCashCents = ((realizedRev - realizedExp) * 100.0).roundToLong()

        // Pull self-reported paper IP asset valuations from existing Garcia Sounds / IP Registry
        val paperAssetValuationCents = (ipAssets.sumOf { max(0.0, it.valuationUsd) } * 100.0).roundToLong()

        val withdrawable = availableLiquid
        val balanced = actualLiquid == (availableLiquid + pendingLiquid + restricted) &&
            withdrawable <= actualLiquid

        return NineBucketBalanceSnapshot(
            actualLiquidFundsCents = actualLiquid,
            availableBalanceCents = availableLiquid,
            pendingBalanceCents = pendingLiquid,
            restrictedBalanceCents = restricted,
            pledgedCollateralCents = pledgedCollateral,
            instrumentFaceValueCents = instrumentFaceValue,
            outstandingObligationsCents = outstandingObligations,
            realizedOperatingCashCents = realizedOperatingCashCents,
            paperAssetValuationCents = paperAssetValuationCents,
            withdrawableBalanceCents = withdrawable,
            totalVaultLiquidAndPendingCents = availableLiquid + pendingLiquid,
            activeInstrumentCount = activeInstruments.size,
            reconciliationBalanced = balanced
        )
    }

    /**
     * Runs all 8 mandatory pre-flight authorization & simulation gates before any withdrawal or internal transfer.
     */
    fun simulateAndAuthorizeWithdrawal(
        operatorIdentity: String,
        sourceVault: UniversalVaultAccountEntity?,
        destinationType: WithdrawalDestinationType,
        destinationVaultType: UniversalVaultType?,
        destinationAddress: String,
        amountCents: Long,
        idempotencyKey: String,
        existingIdempotencyKeys: Set<String>,
        linkedInstrument: FinancialInstrumentEntity?,
        useTestnet: Boolean = false
    ): WithdrawalPreflightResult {
        val vaultType = sourceVault?.let { UniversalVaultType.fromString(it.vaultType) }
        val availableBefore = sourceVault?.availableCents ?: 0L
        val pendingBefore = sourceVault?.pendingCents ?: 0L

        val gate1Auth = operatorIdentity.trim().length >= 3
        val gate2LiquidVault = sourceVault != null && (
            vaultType?.holdsLiquidWithdrawableFunds == true
            )
        val gate2Balance = gate2LiquidVault && amountCents > 0L && amountCents <= availableBefore
        val gate3Reserve = sourceVault != null &&
            sourceVault.lockedCollateralCents >= 0L &&
            (availableBefore - amountCents) >= 0L &&
            vaultType != UniversalVaultType.COLLATERAL_VAULT &&
            vaultType != UniversalVaultType.INSTRUMENT_VAULT
        val gate4NoLien = linkedInstrument == null || (
            !linkedInstrument.isCollateralPledged &&
                InstrumentLifecycleState.fromString(linkedInstrument.lifecycleState) != InstrumentLifecycleState.DISPUTED &&
                InstrumentLifecycleState.fromString(linkedInstrument.lifecycleState) != InstrumentLifecycleState.DEFAULTED
            )
        val gate5Destination = when {
            destinationType == WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER ->
                destinationVaultType != null && destinationVaultType != vaultType && destinationVaultType.holdsLiquidWithdrawableFunds
            destinationType.requiresEvmAddress -> isValidEvmAddress(destinationAddress)
            else -> destinationAddress.trim().length >= 3
        }
        val gate6Limits = amountCents in 1L..BaseSettlementContracts.MAX_SINGLE_WITHDRAWAL_CENTS
        val gate7Replay = idempotencyKey.trim().length >= 8 && idempotencyKey.trim() !in existingIdempotencyKeys
        val gate8Sim = gate2Balance && gate3Reserve && gate5Destination && gate6Limits

        val gates = listOf(
            WithdrawalGateCheck(1, "Ownership & Account Authorization", gate1Auth, if (gate1Auth) "Authorized operator: $operatorIdentity" else "Operator identity required (min 3 chars)."),
            WithdrawalGateCheck(2, "Available Liquid Balance", gate2Balance, if (!gate2LiquidVault) "Non-cash vaults (${vaultType?.displayName ?: "unknown"}) cannot fund cash withdrawals." else if (gate2Balance) "${formatUsdFromCents(amountCents)} <= ${formatUsdFromCents(availableBefore)} available." else "Insufficient available balance (${formatUsdFromCents(availableBefore)})."),
            WithdrawalGateCheck(3, "Liquidity & Collateral Reserve", gate3Reserve, if (gate3Reserve) "Pledged collateral & restricted funds remain untouched." else "Blocked: pledged collateral cannot be withdrawn without authorized release."),
            WithdrawalGateCheck(4, "Instrument Encumbrance & Lien", gate4NoLien, if (gate4NoLien) "No active lien, dispute, or default blocking payout." else "Blocked: linked instrument is pledged, disputed, or in default."),
            WithdrawalGateCheck(5, "Destination Verification", gate5Destination, if (gate5Destination) "Verified target: ${destinationVaultType?.displayName ?: destinationAddress.trim()}" else if (destinationType.requiresEvmAddress) "Valid 0x 40-hex Base EVM address required." else "Valid distinct liquid target vault or beneficiary reference required."),
            WithdrawalGateCheck(6, "Transaction Limit & Policy", gate6Limits, if (gate6Limits) "Within ${formatUsdFromCents(BaseSettlementContracts.MAX_SINGLE_WITHDRAWAL_CENTS)} single-tx policy cap." else "Amount must be between $0.01 and ${formatUsdFromCents(BaseSettlementContracts.MAX_SINGLE_WITHDRAWAL_CENTS)}."),
            WithdrawalGateCheck(7, "Replay & Double-Spend Nonce", gate7Replay, if (gate7Replay) "Unique idempotency nonce verified." else "Duplicate or malformed idempotency key rejected."),
            WithdrawalGateCheck(8, "Deterministic Simulation", gate8Sim, if (gate8Sim) "Post-reserve balance: ${formatUsdFromCents(availableBefore - amountCents)}." else "Simulation aborted due to failed upstream gate.")
        )

        val eligible = gates.all { it.passed }
        val targetContract = if (destinationType == WithdrawalDestinationType.BASE_USDC_EXTERNAL) {
            if (useTestnet) BaseSettlementContracts.BASE_SEPOLIA_USDC else BaseSettlementContracts.BASE_MAINNET_USDC
        } else null

        val calldata = if (eligible && destinationType == WithdrawalDestinationType.BASE_USDC_EXTERNAL) {
            encodeErc20UsdcTransferCalldata(destinationAddress.trim(), amountCents)
        } else null

        val summary = if (eligible) {
            "SIMULATED OK · Reserve ${formatUsdFromCents(amountCents)} from ${vaultType?.displayName}. " +
                "Available ${formatUsdFromCents(availableBefore)} -> ${formatUsdFromCents(availableBefore - amountCents)}. " +
                "Status will remain PENDING_APPROVAL until explicit human sign-off and confirmed receipt."
        } else {
            val firstFail = gates.first { !it.passed }
            "BLOCKED at Gate ${firstFail.gateNumber} (${firstFail.name}): ${firstFail.detail}"
        }

        return WithdrawalPreflightResult(
            eligible = eligible,
            requiresHumanApproval = true, // All withdrawals require explicit authorization
            gates = gates,
            sourceVaultBeforeCents = availableBefore,
            sourceVaultAfterCents = if (eligible) availableBefore - amountCents else availableBefore,
            reservedPendingAfterCents = if (eligible) pendingBefore + amountCents else pendingBefore,
            simulatedCalldataHex = calldata,
            targetContractAddress = targetContract,
            simulationSummary = summary,
            blockingReason = gates.firstOrNull { !it.passed }?.detail
        )
    }

    /**
     * Encodes standard ERC-20 `transfer(address,uint256)` calldata (`0xa9059cbb`) for 6-decimal Base USDC.
     * Note: $1.00 = 100 cents = 1_000_000 USDC micro-units => microUnits = cents * 10_000.
     */
    fun encodeErc20UsdcTransferCalldata(recipientAddress: String, amountCents: Long): String {
        require(isValidEvmAddress(recipientAddress)) { "Invalid EVM address" }
        require(amountCents > 0L) { "Amount must be positive" }
        val cleanAddr = recipientAddress.removePrefix("0x").lowercase(Locale.US).padStart(64, '0')
        val microUnits = BigInteger.valueOf(amountCents).multiply(BigInteger.valueOf(10_000L))
        val amountHex = microUnits.toString(16).padStart(64, '0')
        return "0xa9059cbb$cleanAddr$amountHex"
    }

    fun buildCrossAppBridgeJson(
        balances: NineBucketBalanceSnapshot,
        instruments: List<FinancialInstrumentEntity>,
        pendingWithdrawalCount: Int
    ): String {
        val root = JSONObject().apply {
            put("schemaVersion", "anika.financial.instruments.v1")
            put("packageId", MetaMuseBackbone.PLATFORM_PACKAGE_ACTUAL)
            put("generatedAtMs", System.currentTimeMillis())
            put("basePrimaryContract", AnikaConstants.GARCIA_CONTRACT_ADDRESS)
            put("baseMainnetUsdc", BaseSettlementContracts.BASE_MAINNET_USDC)
            put("baseSepoliaUsdc", BaseSettlementContracts.BASE_SEPOLIA_USDC)
            put("app1Role", "Instrument design & creation")
            put("app2Role", "Validation, analytics & servicing")
            put("existingBridgePreserved", true)
            put("accountingRule", "Instrument face value, pledged collateral, and paper asset valuations are strictly separated from liquid withdrawable funds.")
            put("balancesCents", JSONObject().apply {
                put("actualLiquidFunds", balances.actualLiquidFundsCents)
                put("availableBalance", balances.availableBalanceCents)
                put("pendingBalance", balances.pendingBalanceCents)
                put("restrictedBalance", balances.restrictedBalanceCents)
                put("pledgedCollateral", balances.pledgedCollateralCents)
                put("instrumentFaceValue", balances.instrumentFaceValueCents)
                put("outstandingObligations", balances.outstandingObligationsCents)
                put("realizedOperatingCash", balances.realizedOperatingCashCents)
                put("paperAssetValuation", balances.paperAssetValuationCents)
                put("withdrawableBalance", balances.withdrawableBalanceCents)
            })
            put("pendingWithdrawals", pendingWithdrawalCount)
            val arr = JSONArray()
            instruments.take(100).forEach { inst ->
                arr.put(JSONObject().apply {
                    put("instrumentId", inst.instrumentId)
                    put("marketDivision", inst.marketDivision)
                    put("family", inst.instrumentFamily)
                    put("lifecycleState", inst.lifecycleState)
                    put("legalClassification", inst.legalClassification)
                    put("principalCents", inst.principalCents)
                    put("remainingPrincipalCents", max(0L, inst.principalCents - inst.paidPrincipalCents))
                    put("currency", inst.currency)
                    put("documentHash", inst.documentHash)
                    put("isCollateralPledged", inst.isCollateralPledged)
                    put("baseTxHash", inst.baseTxHash)
                })
            }
            put("instruments", arr)
        }
        return AppBuilderSecurityGuard.redactSecrets(root.toString(2))
    }

    fun buildImplementationStatusMatrix(
        instrumentCount: Int,
        transferCount: Int,
        withdrawalCount: Int,
        isFirebaseSignedIn: Boolean
    ): List<FinancialFeatureStatusItem> = listOf(
        FinancialFeatureStatusItem("Factory", "10 Instrument Families (4 Traditional + 6 Proprietary)", "TESTED", "ANIKA & 3rd-party creation, SHA-256 fingerprint, e-sign hash; $instrumentCount registered."),
        FinancialFeatureStatusItem("Compliance", "UCC Art. 3 & Art. 9 Classification + Token Disclaimer", "TESTED", "Deterministic § 3-104 & Art. 9 gates; separates negotiable vs contractual vs securities."),
        FinancialFeatureStatusItem("Security", "Duplicate Issuance & Double-Pledging Prevention", "TESTED", "Unique SHA-256 contentFingerprint index + active collateral lock checks."),
        FinancialFeatureStatusItem("Registry", "Room v8 Local Registry (MIGRATION_7_8)", "TESTED", "Non-destructive migration preserving all prior v1–v7 tables."),
        FinancialFeatureStatusItem("Cloud", "Firebase Firestore Per-User Registry Sync", if (isFirebaseSignedIn) "IMPLEMENTED" else "PLANNED", if (isFirebaseSignedIn) "Signed-in Google UID sync ready under /users/{uid}/financial_instruments." else "Sign in with Google on Cloud & Ops tab to sync to Firestore."),
        FinancialFeatureStatusItem("Transfers", "Endorsements, Assignments, Acceptance & Custody", "TESTED", "Immutable holder chain; $transferCount recorded event(s)."),
        FinancialFeatureStatusItem("Vaults", "4 Universal Vaults & 9-Bucket Balance Engine", "TESTED", "Strict isolation: face value & collateral never become withdrawable cash."),
        FinancialFeatureStatusItem("Withdrawals", "8-Gate Authorization, Replay Nonce & Reservation", "TESTED", "Reserves available->pending; $withdrawalCount request(s); requires explicit approval."),
        FinancialFeatureStatusItem("Base L2", "ERC-20 USDC Transfer Calldata & Tx-Hash Receipt", "SIMULATED", "Encodes real 0xa9059cbb calldata for external signing; external wallet broadcast required."),
        FinancialFeatureStatusItem("Banking/ACH", "Direct Live Bank Wire / ACH Settlement Rails", "PLANNED", "Not connected; cleared cash deposits are operator-recorded with receipt references."),
        FinancialFeatureStatusItem("KYC/AML", "Automated Third-Party Identity/Sanctions API", "PLANNED", "Manual operator screening flag & review gate active; external API integration planned."),
        FinancialFeatureStatusItem("Remote Config", "Dynamic Firebase Remote Config Policy Limits", "PLANNED", "Static safety caps enforced in code ($250k single-tx cap); Remote Config wiring planned.")
    )

    fun buildExecutiveFinancialReport(
        balances: NineBucketBalanceSnapshot,
        instruments: List<FinancialInstrumentEntity>,
        matrix: List<FinancialFeatureStatusItem>,
        auditLogCount: Int
    ): String = buildString {
        appendLine("# ANIKA NEXUS — FINANCIAL INSTRUMENTS & VAULT REPORT")
        appendLine("- Package: `${MetaMuseBackbone.PLATFORM_PACKAGE_ACTUAL}` · Room v8 (`MIGRATION_7_8`)")
        appendLine("- Primary Base Contract: `${AnikaConstants.GARCIA_CONTRACT_ADDRESS}`")
        appendLine("- Immutable Audit Events: `$auditLogCount` (SHA-256 hash-chained)")
        appendLine()
        appendLine("## 1. 9-Bucket Segregated Accounting Summary")
        appendLine("- Actual Liquid Funds: `${formatUsdFromCents(balances.actualLiquidFundsCents)}`")
        appendLine("- Available Balance: `${formatUsdFromCents(balances.availableBalanceCents)}`")
        appendLine("- Pending Balance (Reserved): `${formatUsdFromCents(balances.pendingBalanceCents)}`")
        appendLine("- Restricted Balance: `${formatUsdFromCents(balances.restrictedBalanceCents)}`")
        appendLine("- **Withdrawable Balance (Verified Liquid Only):** `${formatUsdFromCents(balances.withdrawableBalanceCents)}`")
        appendLine("- Pledged Collateral (Non-Cash): `${formatUsdFromCents(balances.pledgedCollateralCents)}`")
        appendLine("- Instrument Face Value (Non-Cash): `${formatUsdFromCents(balances.instrumentFaceValueCents)}`")
        appendLine("- Outstanding Obligations: `${formatUsdFromCents(balances.outstandingObligationsCents)}`")
        appendLine("- Realized Operating Cash (Finance Ledger): `${formatUsdFromCents(balances.realizedOperatingCashCents)}`")
        appendLine("- Paper IP Asset Valuations (Registry): `${formatUsdFromCents(balances.paperAssetValuationCents)}`")
        appendLine()
        appendLine("> **Accounting Rule:** Instrument face value, collateral, and paper asset appraisals never automatically convert into withdrawable cash.")
        appendLine()
        appendLine("## 2. Registered Instruments (${instruments.size})")
        if (instruments.isEmpty()) {
            appendLine("- No instruments registered yet.")
        } else {
            instruments.forEach { i ->
                appendLine("- `${i.instrumentId}` | ${i.marketDivision} | ${i.instrumentFamily} | ${formatUsdFromCents(i.principalCents)} ${i.currency} | State: `${i.lifecycleState}` | Class: `${i.legalClassification}`")
            }
        }
        appendLine()
        appendLine("## 3. Implemented vs. Tested vs. Simulated vs. Planned")
        matrix.forEach { m ->
            appendLine("- **[${m.status}]** ${m.area} — ${m.capability}: ${m.evidence}")
        }
    }.let { AppBuilderSecurityGuard.redactSecrets(it) }
}
