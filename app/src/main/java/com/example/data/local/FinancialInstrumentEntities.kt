package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room v8 entities for the ANIKA NEXUS Universal Financial Instruments & Vault Engine.
 * All monetary amounts are stored as integer cents (`Long`) to prevent floating-point drift.
 */

@Entity(
    tableName = "financial_instruments",
    indices = [
        Index(value = ["contentFingerprint"], unique = true),
        Index(value = ["collateralRefId"])
    ]
)
data class FinancialInstrumentEntity(
    @PrimaryKey val instrumentId: String,
    val contentFingerprint: String,
    val marketDivision: String, // ANIKA_PROPRIETARY, THIRD_PARTY_EXTERNAL
    val instrumentFamily: String, // InstrumentFamily enum name
    val title: String,
    val lifecycleState: String, // InstrumentLifecycleState enum name
    val legalClassification: String, // LegalClassification enum name
    val principalCents: Long,
    val paidPrincipalCents: Long = 0L,
    val accruedInterestCents: Long = 0L,
    val interestRateBps: Int = 0, // 500 = 5.00% APR
    val currency: String = "USD",
    val paymentTerms: String = "Fixed principal + simple interest at maturity",
    val issuerName: String,
    val issuerVerified: Boolean = false,
    val payeeName: String,
    val draweeName: String = "",
    val currentHolderName: String,
    val externalReference: String = "",
    val invoiceRef: String = "",
    val collateralRefId: String = "",
    val collateralDescription: String = "",
    val collateralValueCents: Long = 0L,
    val isCollateralPledged: Boolean = false,
    val hasSecurityAgreement: Boolean = false,
    val hasUcc1FilingRef: Boolean = false,
    val isUnconditional: Boolean = true,
    val isPayableToOrderOrBearer: Boolean = true,
    val hasNoExtraUndertaking: Boolean = true,
    val eSignatureHash: String = "",
    val kycAmlVerified: Boolean = false,
    val custodyVaultType: String = "", // "" or INSTRUMENT_VAULT / COLLATERAL_VAULT
    val baseChainId: Long = 0L,
    val baseContractAddress: String = "",
    val baseTokenId: String = "",
    val baseTxHash: String = "",
    val documentHash: String = "",
    val disputeReason: String = "",
    val notes: String = "",
    val issueDateMs: Long,
    val maturityDateMs: Long,
    val acceptedAtMs: Long? = null,
    val settledAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "instrument_transfers",
    indices = [Index(value = ["instrumentId"])]
)
data class InstrumentTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val instrumentId: String,
    val actionType: String, // TransferActionType enum name
    val fromParty: String,
    val toParty: String,
    val endorsementText: String,
    val eSignatureHash: String,
    val baseTxHash: String = "",
    val auditDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "universal_vault_accounts")
data class UniversalVaultAccountEntity(
    @PrimaryKey val vaultType: String, // INSTRUMENT_VAULT, COLLATERAL_VAULT, SETTLEMENT_VAULT, DIGITAL_ASSET_VAULT
    val displayName: String,
    val currency: String = "USD",
    val availableCents: Long = 0L,
    val pendingCents: Long = 0L,
    val restrictedCents: Long = 0L,
    val lockedCollateralCents: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vault_ledger_postings",
    indices = [Index(value = ["vaultType"])]
)
data class VaultLedgerPostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vaultType: String,
    val postingType: String, // DEPOSIT_CLEARED, TRANSFER_OUT, TRANSFER_IN, WITHDRAWAL_RESERVE, WITHDRAWAL_CONFIRMED, WITHDRAWAL_RELEASE, PAYMENT_SERVICING, COLLATERAL_LOCK, COLLATERAL_RELEASE, RESTRICTED_HOLD
    val balanceBucket: String, // AVAILABLE, PENDING, RESTRICTED, LOCKED_COLLATERAL
    val deltaCents: Long,
    val resultingBalanceCents: Long,
    val relatedInstrumentId: String = "",
    val relatedWithdrawalId: String = "",
    val receiptReference: String = "",
    val memo: String,
    val auditDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "withdrawal_requests",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class WithdrawalRequestEntity(
    @PrimaryKey val withdrawalId: String,
    val idempotencyKey: String,
    val sourceVaultType: String,
    val destinationType: String, // WithdrawalDestinationType enum name
    val destinationVaultType: String = "",
    val destinationAddress: String,
    val assetSymbol: String = "USD",
    val amountCents: Long,
    val relatedInstrumentId: String = "",
    val requestedBy: String,
    val status: String, // WithdrawalStatus enum name
    val gatesPassedCount: Int,
    val gatesTotalCount: Int = 8,
    val simulationSummary: String,
    val simulatedCalldataHex: String = "",
    val targetContractAddress: String = "",
    val approverName: String? = null,
    val approvalRationale: String? = null,
    val externalTxHash: String = "",
    val receiptDigest: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val decidedAtMs: Long? = null,
    val confirmedAtMs: Long? = null
)

@Entity(tableName = "instrument_audit_logs")
data class InstrumentAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityId: String,
    val serviceId: String,
    val action: String,
    val severity: String = "INFO", // INFO, WARN, ERROR
    val detail: String,
    val auditDigest: String,
    val previousDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)
