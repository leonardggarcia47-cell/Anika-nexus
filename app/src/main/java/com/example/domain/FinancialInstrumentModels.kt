package com.example.domain

/**
 * ANIKA NEXUS — Universal Financial Instruments & Vault Engine Domain Models.
 *
 * Explicitly separates:
 * 1. Negotiable instruments under U.S. UCC Article 3 (when statutory elements are satisfied)
 *    from non-negotiable contractual claims, secured transactions (Article 9), and securities.
 * 2. Contractual ownership / legal entitlement from optional Base blockchain token representations.
 * 3. Actual liquid withdrawable cash from instrument face values, pledged collateral, and paper IP valuations.
 */

object FinancialInstrumentServiceIds {
    const val INSTRUMENT_FACTORY = "anika.instrument.factory"
    const val INSTRUMENT_REGISTRY = "anika.instrument.registry"
    const val UNIVERSAL_VAULT = "anika.universal.vault"
    const val BALANCE_ENGINE = "anika.balance.engine"
    const val WITHDRAWAL_ENGINE = "anika.withdrawal.engine"
    const val UCC_COMPLIANCE = "anika.ucc.compliance"
}

enum class InstrumentMarketDivision(val label: String, val shortBadge: String) {
    ANIKA_PROPRIETARY("ANIKA INC Issued", "ANIKA"),
    THIRD_PARTY_EXTERNAL("Third-Party External", "3RD PARTY");

    companion object {
        fun fromString(raw: String): InstrumentMarketDivision =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ANIKA_PROPRIETARY
    }
}

enum class InstrumentFamily(
    val displayName: String,
    val isProprietaryProposal: Boolean,
    val requiresDrawee: Boolean,
    val supportsCollateral: Boolean,
    val defaultNegotiabilityNote: String
) {
    // Traditional negotiable instrument families
    PROMISSORY_NOTE(
        displayName = "Digital Promissory Note",
        isProprietaryProposal = false,
        requiresDrawee = false,
        supportsCollateral = true,
        defaultNegotiabilityNote = "Candidate for UCC Art. 3 negotiability only if all § 3-104 statutory elements and authoritative electronic-record control are verified by counsel."
    ),
    BILL_OF_EXCHANGE(
        displayName = "Bill of Exchange",
        isProprietaryProposal = false,
        requiresDrawee = true,
        supportsCollateral = false,
        defaultNegotiabilityNote = "Unconditional written payment order addressed to a drawee; acceptance and presentment tracked explicitly."
    ),
    CERTIFICATE_OF_DEPOSIT(
        displayName = "Certificate of Deposit",
        isProprietaryProposal = false,
        requiresDrawee = false,
        supportsCollateral = false,
        defaultNegotiabilityNote = "Tracks principal, interest accrual, maturity, redemption, and transfer restrictions; legal status depends on authorized depository issuer."
    ),
    COMMERCIAL_DRAFT(
        displayName = "Commercial Draft",
        isProprietaryProposal = false,
        requiresDrawee = true,
        supportsCollateral = false,
        defaultNegotiabilityNote = "Business payment order linked to commercial invoice/trade obligation; requires drawee acceptance tracking."
    ),

    // ANIKA INC proprietary proposed instruments (require legal classification prior to issuance)
    ANIKA_ASSET_BACKED_NOTE(
        displayName = "ANIKA Asset-Backed Note",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = true,
        defaultNegotiabilityNote = "Proposed design: defined repayment obligation supported by identified collateral (UCC Art. 9 secured review & counsel sign-off required)."
    ),
    ANIKA_ROYALTY_CERTIFICATE(
        displayName = "ANIKA Royalty Certificate",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = true,
        defaultNegotiabilityNote = "Proposed design: contractual rights to specified music royalty revenue. Typically non-negotiable / subject to securities-law review."
    ),
    ANIKA_REVENUE_PARTICIPATION_CERT(
        displayName = "ANIKA Revenue Participation Certificate",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = false,
        defaultNegotiabilityNote = "Proposed design: contractual share of defined business revenue. Not an unconditional fixed sum under UCC Art. 3; securities review required."
    ),
    ANIKA_DIGITAL_SETTLEMENT_CERT(
        displayName = "ANIKA Digital Settlement Certificate",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = false,
        defaultNegotiabilityNote = "Proposed design: tracks an acknowledged payment obligation and settlement discharge record."
    ),
    ANIKA_COLLATERAL_PARTICIPATION_RECORD(
        displayName = "ANIKA Collateral Participation Record",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = true,
        defaultNegotiabilityNote = "Proposed design: records participation in eligible UCC Art. 9 collateral arrangements."
    ),
    ANIKA_TREASURY_NOTE(
        displayName = "ANIKA Treasury Note",
        isProprietaryProposal = true,
        requiresDrawee = false,
        supportsCollateral = true,
        defaultNegotiabilityNote = "Proposed design: defined corporate debt obligation with maturity and payment schedule; subject to legal documentation before issuance."
    );

    companion object {
        fun fromString(raw: String): InstrumentFamily =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PROMISSORY_NOTE
    }
}

enum class InstrumentLifecycleState(val label: String, val isActiveExposure: Boolean) {
    DRAFT("DRAFT", false),
    VALIDATED("VALIDATED", false),
    REGISTERED("REGISTERED", true),
    ISSUED("ISSUED", true),
    IN_VAULT("IN VAULT", true),
    TRANSFERRED("TRANSFERRED", true),
    SERVICING("SERVICING", true),
    MATURED("MATURED", true),
    DISPUTED("DISPUTED", true),
    DEFAULTED("DEFAULTED", true),
    SETTLED("SETTLED", false),
    DISCHARGED("DISCHARGED", false),
    CANCELLED("CANCELLED", false);

    companion object {
        fun fromString(raw: String): InstrumentLifecycleState =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

enum class LegalClassification(val label: String, val isNegotiableCandidate: Boolean) {
    UCC_ART3_NEGOTIABLE_CANDIDATE("UCC Art. 3 Candidate", true),
    UCC_ART9_SECURED_CLAIM("UCC Art. 9 Secured", false),
    NON_NEGOTIABLE_CONTRACT_CLAIM("Non-Negotiable Claim", false),
    SECURITY_COUNSEL_REVIEW_REQUIRED("Security Review Req.", false),
    PENDING_LEGAL_CLASSIFICATION("Pending Counsel", false);

    companion object {
        fun fromString(raw: String): LegalClassification =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_LEGAL_CLASSIFICATION
    }
}

enum class UniversalVaultType(
    val displayName: String,
    val subtitle: String,
    val holdsLiquidWithdrawableFunds: Boolean
) {
    INSTRUMENT_VAULT(
        displayName = "Instrument Vault",
        subtitle = "Custody for notes, drafts, bills & certificates (non-cash)",
        holdsLiquidWithdrawableFunds = false
    ),
    COLLATERAL_VAULT(
        displayName = "Collateral Vault",
        subtitle = "Eligible secured assets & UCC Art. 9 liens (locked)",
        holdsLiquidWithdrawableFunds = false
    ),
    SETTLEMENT_VAULT(
        displayName = "Settlement Vault",
        subtitle = "Cleared USD payment & redemption funds",
        holdsLiquidWithdrawableFunds = true
    ),
    DIGITAL_ASSET_VAULT(
        displayName = "Digital Asset Vault",
        subtitle = "Authorized Base USDC / ETH liquid balances",
        holdsLiquidWithdrawableFunds = true
    );

    companion object {
        fun fromString(raw: String): UniversalVaultType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INSTRUMENT_VAULT
    }
}

enum class TransferActionType(val label: String) {
    ENDORSEMENT_SPECIAL("Special Endorsement"),
    ENDORSEMENT_BLANK("Blank Endorsement"),
    ENDORSEMENT_RESTRICTIVE("Restrictive Endorsement"),
    ASSIGNMENT("Contractual Assignment"),
    ACCEPTANCE_DRAWEE("Drawee Acceptance"),
    PRESENTMENT("Presentment for Payment"),
    CUSTODY_DEPOSIT("Vault Custody Deposit"),
    CUSTODY_RELEASE("Vault Custody Release");

    companion object {
        fun fromString(raw: String): TransferActionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ASSIGNMENT
    }
}

enum class WithdrawalDestinationType(val label: String, val requiresEvmAddress: Boolean) {
    INTERNAL_VAULT_TRANSFER("Internal Vault Transfer", false),
    BASE_USDC_EXTERNAL("Base USDC Withdrawal", true),
    BASE_ETH_EXTERNAL("Base ETH Withdrawal", true),
    SETTLEMENT_REDEMPTION("Redemption Settlement", false),
    MATURITY_PAYOUT("Maturity Payout", false);

    companion object {
        fun fromString(raw: String): WithdrawalDestinationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INTERNAL_VAULT_TRANSFER
    }
}

enum class WithdrawalStatus(val label: String) {
    SIMULATED("SIMULATED"),
    PENDING_APPROVAL("PENDING APPROVAL"),
    APPROVED_READY("APPROVED · READY"),
    AWAITING_ONCHAIN_CONFIRMATION("AWAITING CONFIRM"),
    CONFIRMED("CONFIRMED"),
    REJECTED("REJECTED"),
    FAILED_ROLLED_BACK("ROLLED BACK");

    companion object {
        fun fromString(raw: String): WithdrawalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_APPROVAL
    }
}

data class ComplianceCheckResult(
    val code: String,
    val title: String,
    val passed: Boolean,
    val detail: String
)

data class UccComplianceAssessment(
    val classification: LegalClassification,
    val isReadyForIssuance: Boolean,
    val art3Checks: List<ComplianceCheckResult>,
    val art9Checks: List<ComplianceCheckResult>,
    val governanceChecks: List<ComplianceCheckResult>,
    val warnings: List<String>,
    val tokenVsLegalClaimNotice: String =
        "A blockchain token representing a financial claim does NOT automatically create a legally negotiable instrument or confer holder-in-due-course status. Legal entitlement requires valid signed documentation and counsel review."
)

data class ServicingScheduleSummary(
    val principalCents: Long,
    val paidPrincipalCents: Long,
    val remainingPrincipalCents: Long,
    val interestRateBps: Int,
    val dailyInterestCents: Long,
    val accruedInterestCents: Long,
    val totalPayoffCents: Long,
    val daysElapsed: Long,
    val daysToMaturity: Long,
    val isPastDue: Boolean
)

/**
 * Strictly segregated 9-bucket financial ledger snapshot.
 * Rule: Instrument face value, locked collateral, pending funds, restricted funds,
 * and paper IP asset valuations NEVER contribute to withdrawableBalanceCents.
 */
data class NineBucketBalanceSnapshot(
    val actualLiquidFundsCents: Long = 0L,
    val availableBalanceCents: Long = 0L,
    val pendingBalanceCents: Long = 0L,
    val restrictedBalanceCents: Long = 0L,
    val pledgedCollateralCents: Long = 0L,
    val instrumentFaceValueCents: Long = 0L,
    val outstandingObligationsCents: Long = 0L,
    val realizedOperatingCashCents: Long = 0L,
    val paperAssetValuationCents: Long = 0L,
    val withdrawableBalanceCents: Long = 0L,
    val totalVaultLiquidAndPendingCents: Long = 0L,
    val activeInstrumentCount: Int = 0,
    val reconciliationBalanced: Boolean = true
)

data class WithdrawalGateCheck(
    val gateNumber: Int,
    val name: String,
    val passed: Boolean,
    val detail: String
)

data class WithdrawalPreflightResult(
    val eligible: Boolean,
    val requiresHumanApproval: Boolean,
    val gates: List<WithdrawalGateCheck>,
    val sourceVaultBeforeCents: Long,
    val sourceVaultAfterCents: Long,
    val reservedPendingAfterCents: Long,
    val simulatedCalldataHex: String?,
    val targetContractAddress: String?,
    val simulationSummary: String,
    val blockingReason: String?
)

data class FinancialFeatureStatusItem(
    val area: String,
    val capability: String,
    val status: String, // IMPLEMENTED, TESTED, SIMULATED, PLANNED
    val evidence: String
)

object BaseSettlementContracts {
    const val BASE_MAINNET_CHAIN_ID = 8453L
    const val BASE_SEPOLIA_CHAIN_ID = 84532L
    const val BASE_MAINNET_USDC = "0x833589fCD6eDb6E08f4c7C32D4f71b54bdA02913"
    const val BASE_SEPOLIA_USDC = "0x036CbD53842c5426634e7929541eC2318f3dCF7e"
    const val MAX_SINGLE_WITHDRAWAL_CENTS = 25_000_000L // $250,000.00 default cap
    const val HIGH_VALUE_APPROVAL_THRESHOLD_CENTS = 100_000L // $1,000.00 explicit executive note threshold
}
