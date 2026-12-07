package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest

enum class LedgerAccountType(val label: String, val isDebitNormal: Boolean) {
    ASSET("Asset", true),
    LIABILITY("Liability", false),
    EQUITY("Equity", false),
    REVENUE("Revenue", false),
    EXPENSE("Expense", true)
}

enum class JournalSettlementStatus(val label: String) {
    PENDING_UNSETTLED("PENDING · UNSETTLED"),
    SETTLED_CONFIRMED("SETTLED · CONFIRMED"),
    REVERSED_REVERTED("REVERSED · REVERTED")
}

data class LedgerAccount(
    val code: String,
    val name: String,
    val type: LedgerAccountType,
    val currency: String = "USD"
)

data class JournalLine(
    val accountCode: String,
    val debit: BigDecimal = BigDecimal.ZERO,
    val credit: BigDecimal = BigDecimal.ZERO,
    val memo: String = ""
)

data class UniversalJournalEntry(
    val entryId: String,
    val referenceCode: String,
    val description: String,
    val postedAtMillis: Long,
    val settlementStatus: JournalSettlementStatus,
    val onChainTxHash: String? = null,
    val confirmedBlockNumber: Long? = null,
    val lines: List<JournalLine>,
    val totalDebits: BigDecimal,
    val totalCredits: BigDecimal,
    val previousEntryHash: String,
    val entryHash: String
)

data class TrialBalanceRow(
    val account: LedgerAccount,
    val debitTotal: BigDecimal,
    val creditTotal: BigDecimal,
    val netBalance: BigDecimal // Positive follows account normal balance
)

data class UniversalFinancialStatements(
    val settledEntryCount: Int,
    val pendingUnsettledCount: Int,
    val reversedCount: Int,
    val trialBalance: List<TrialBalanceRow>,
    val totalSettledDebits: BigDecimal,
    val totalSettledCredits: BigDecimal,
    val isTrialBalanceBalanced: Boolean,
    val totalAssets: BigDecimal,
    val totalLiabilities: BigDecimal,
    val totalEquityWithNetIncome: BigDecimal,
    val isBalanceSheetBalanced: Boolean,
    val totalRevenue: BigDecimal,
    val totalExpenses: BigDecimal,
    val netIncome: BigDecimal,
    val pendingUnsettledVolume: BigDecimal
)

data class ScheduledTreasuryPayout(
    val scheduleId: String,
    val recipientName: String,
    val recipientAddress: String,
    val amountEth: BigDecimal,
    val amountUsdReference: BigDecimal,
    val memo: String,
    val scheduledForMillis: Long,
    val autoExecuteAllowed: Boolean = false, // Always false — no automatic external withdrawals
    val explicitlyApproved: Boolean = false,
    val status: String = "AWAITING_EXPLICIT_APPROVAL"
)

/**
 * Phase 6 — Universal Double-Entry Financial Ledger & Phase 10 — Treasury Operations Engine.
 *
 * Hard accounting invariants:
 * 1. Every journal entry MUST balance (`sum(debits) == sum(credits)` to 6 decimal places).
 * 2. Unconfirmed / pending blockchain transactions are recorded as [JournalSettlementStatus.PENDING_UNSETTLED]
 *    and NEVER recognized in settled Trial Balance, Assets, Revenue, or Net Equity until backed by
 *    a verified Base Mainnet receipt (`status == 0x1`, 66-char hash, `blockNumber > 0`).
 * 3. No automatic external withdrawals: every scheduled treasury payout requires explicit approval
 *    and passes Base Mainnet spending policies (`0.05 ETH`/tx, `0.10 ETH`/24h).
 */
object UniversalDoubleEntryLedgerEngine {

    val CHART_OF_ACCOUNTS: List<LedgerAccount> = listOf(
        // Assets (1xxx)
        LedgerAccount("1010", "Base Mainnet Wallet · ETH", LedgerAccountType.ASSET),
        LedgerAccount("1020", "Treasury Reserve · USDC (Base)", LedgerAccountType.ASSET),
        LedgerAccount("1030", "ERC-20 / Token Balances", LedgerAccountType.ASSET),
        LedgerAccount("1040", "Royalty Receivables", LedgerAccountType.ASSET),
        LedgerAccount("1050", "Unencumbered IP Catalog Assets", LedgerAccountType.ASSET),
        LedgerAccount("1060", "Encumbered Collateral Vault Assets", LedgerAccountType.ASSET),
        // Liabilities (2xxx)
        LedgerAccount("2010", "IP-Backed Loans Payable (USDC)", LedgerAccountType.LIABILITY),
        LedgerAccount("2020", "IP-Backed Loans Payable (ETH)", LedgerAccountType.LIABILITY),
        LedgerAccount("2030", "Stakeholder Royalty Payables", LedgerAccountType.LIABILITY),
        // Equity (3xxx)
        LedgerAccount("3010", "Founder Paid-In IP Equity", LedgerAccountType.EQUITY),
        LedgerAccount("3020", "Retained Earnings", LedgerAccountType.EQUITY),
        // Revenue (4xxx)
        LedgerAccount("4010", "Music Streaming & Sync Royalties", LedgerAccountType.REVENUE),
        LedgerAccount("4020", "Software & AI Licensing Revenue", LedgerAccountType.REVENUE),
        // Expenses (5xxx)
        LedgerAccount("5010", "Base Mainnet Gas & Execution Fees", LedgerAccountType.EXPENSE),
        LedgerAccount("5020", "Loan Interest Expense", LedgerAccountType.EXPENSE),
        LedgerAccount("5030", "Legal, Audit & Appraisal Fees", LedgerAccountType.EXPENSE)
    )

    private val ACCOUNTS_BY_CODE: Map<String, LedgerAccount> = CHART_OF_ACCOUNTS.associateBy { it.code }
    private val EPSILON = BigDecimal("0.000001")

    fun postJournalEntry(
        existingEntries: List<UniversalJournalEntry>,
        referenceCode: String,
        description: String,
        lines: List<JournalLine>,
        onChainTxHash: String? = null,
        confirmedBlockNumber: Long? = null,
        receiptStatusHex: String? = null,
        isOffChainConfirmedAccounting: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalJournalEntry> {
        if (referenceCode.isBlank()) {
            return Result.failure(IllegalArgumentException("Reference code is required for double-entry posting."))
        }
        if (lines.size < 2) {
            return Result.failure(IllegalArgumentException("Double-entry journal requires at least 2 lines."))
        }
        var totalDr = BigDecimal.ZERO
        var totalCr = BigDecimal.ZERO
        for (line in lines) {
            if (line.accountCode !in ACCOUNTS_BY_CODE) {
                return Result.failure(IllegalArgumentException("Unknown chart-of-accounts code '${line.accountCode}'."))
            }
            if (line.debit < BigDecimal.ZERO || line.credit < BigDecimal.ZERO) {
                return Result.failure(IllegalArgumentException("Debit and credit amounts must be non-negative."))
            }
            if (line.debit > BigDecimal.ZERO && line.credit > BigDecimal.ZERO) {
                return Result.failure(IllegalArgumentException("Each journal line must be either a debit or a credit, not both."))
            }
            totalDr = totalDr.add(line.debit)
            totalCr = totalCr.add(line.credit)
        }
        if (totalDr <= BigDecimal.ZERO) {
            return Result.failure(IllegalArgumentException("Journal entry total must be positive."))
        }
        if (totalDr.subtract(totalCr).abs() >= EPSILON) {
            return Result.failure(
                IllegalArgumentException(
                    "Unbalanced journal entry rejected: debits=${totalDr.toPlainString()}, credits=${totalCr.toPlainString()}."
                )
            )
        }

        val status = resolveSettlementStatus(
            onChainTxHash = onChainTxHash,
            confirmedBlockNumber = confirmedBlockNumber,
            receiptStatusHex = receiptStatusHex,
            isOffChainConfirmedAccounting = isOffChainConfirmedAccounting
        )

        val seq = existingEntries.size + 1
        val prevHash = existingEntries.lastOrNull()?.entryHash ?: ("0x" + "0".repeat(64))
        val entryId = "JE-${seq.toString().padStart(5, '0')}"
        val canonicalLines = lines.joinToString(";") {
            "${it.accountCode}:${it.debit.setScale(6, RoundingMode.HALF_UP)}:${it.credit.setScale(6, RoundingMode.HALF_UP)}"
        }
        val hashPayload = "$entryId|$referenceCode|$nowMillis|${status.name}|${onChainTxHash.orEmpty()}|${confirmedBlockNumber ?: 0}|$canonicalLines|$prevHash"

        return Result.success(
            UniversalJournalEntry(
                entryId = entryId,
                referenceCode = referenceCode.trim(),
                description = description.trim(),
                postedAtMillis = nowMillis,
                settlementStatus = status,
                onChainTxHash = onChainTxHash?.trim()?.takeIf { it.isNotEmpty() },
                confirmedBlockNumber = confirmedBlockNumber?.takeIf { it > 0L },
                lines = lines,
                totalDebits = totalDr.setScale(2, RoundingMode.HALF_UP),
                totalCredits = totalCr.setScale(2, RoundingMode.HALF_UP),
                previousEntryHash = prevHash,
                entryHash = sha256Hex(hashPayload)
            )
        )
    }

    /**
     * Never recognizes an unconfirmed blockchain transaction as settled.
     */
    fun resolveSettlementStatus(
        onChainTxHash: String?,
        confirmedBlockNumber: Long?,
        receiptStatusHex: String?,
        isOffChainConfirmedAccounting: Boolean
    ): JournalSettlementStatus {
        val cleanHash = onChainTxHash?.trim().orEmpty()
        if (cleanHash.isEmpty()) {
            return if (isOffChainConfirmedAccounting) {
                JournalSettlementStatus.SETTLED_CONFIRMED
            } else {
                JournalSettlementStatus.PENDING_UNSETTLED
            }
        }
        val validHash = TxHashValidator.isValidBaseTxHash(cleanHash)
        val statusLower = receiptStatusHex?.trim()?.lowercase()
        val hasBlock = confirmedBlockNumber != null && confirmedBlockNumber > 0L
        return when {
            validHash && hasBlock && statusLower == "0x1" -> JournalSettlementStatus.SETTLED_CONFIRMED
            validHash && hasBlock && statusLower == "0x0" -> JournalSettlementStatus.REVERSED_REVERTED
            else -> JournalSettlementStatus.PENDING_UNSETTLED
        }
    }

    /**
     * Promotes a PENDING_UNSETTLED on-chain journal entry once an actual Base Mainnet receipt arrives.
     */
    fun applyMainnetReceiptToEntry(
        entry: UniversalJournalEntry,
        receipt: ReceiptVerificationInput
    ): UniversalJournalEntry {
        val newStatus = resolveSettlementStatus(
            onChainTxHash = receipt.txHash,
            confirmedBlockNumber = receipt.blockNumber,
            receiptStatusHex = receipt.statusHex,
            isOffChainConfirmedAccounting = false
        )
        return entry.copy(
            settlementStatus = newStatus,
            onChainTxHash = receipt.txHash.trim(),
            confirmedBlockNumber = receipt.blockNumber?.takeIf { it > 0L }
        )
    }

    fun buildFinancialStatements(entries: List<UniversalJournalEntry>): UniversalFinancialStatements {
        val settled = entries.filter { it.settlementStatus == JournalSettlementStatus.SETTLED_CONFIRMED }
        val pending = entries.filter { it.settlementStatus == JournalSettlementStatus.PENDING_UNSETTLED }
        val reversed = entries.filter { it.settlementStatus == JournalSettlementStatus.REVERSED_REVERTED }

        val debitsByAcct = mutableMapOf<String, BigDecimal>()
        val creditsByAcct = mutableMapOf<String, BigDecimal>()
        for (entry in settled) {
            for (line in entry.lines) {
                debitsByAcct[line.accountCode] = (debitsByAcct[line.accountCode] ?: BigDecimal.ZERO).add(line.debit)
                creditsByAcct[line.accountCode] = (creditsByAcct[line.accountCode] ?: BigDecimal.ZERO).add(line.credit)
            }
        }

        val rows = CHART_OF_ACCOUNTS.map { acct ->
            val dr = (debitsByAcct[acct.code] ?: BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            val cr = (creditsByAcct[acct.code] ?: BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            val net = if (acct.type.isDebitNormal) dr.subtract(cr) else cr.subtract(dr)
            TrialBalanceRow(acct, dr, cr, net.setScale(2, RoundingMode.HALF_UP))
        }.filter { it.debitTotal.compareTo(BigDecimal.ZERO) != 0 || it.creditTotal.compareTo(BigDecimal.ZERO) != 0 }

        val totalDr = rows.fold(BigDecimal.ZERO) { a, r -> a.add(r.debitTotal) }.setScale(2, RoundingMode.HALF_UP)
        val totalCr = rows.fold(BigDecimal.ZERO) { a, r -> a.add(r.creditTotal) }.setScale(2, RoundingMode.HALF_UP)

        val assets = rows.filter { it.account.type == LedgerAccountType.ASSET }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.netBalance) }.setScale(2, RoundingMode.HALF_UP)
        val liabilities = rows.filter { it.account.type == LedgerAccountType.LIABILITY }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.netBalance) }.setScale(2, RoundingMode.HALF_UP)
        val baseEquity = rows.filter { it.account.type == LedgerAccountType.EQUITY }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.netBalance) }.setScale(2, RoundingMode.HALF_UP)
        val revenue = rows.filter { it.account.type == LedgerAccountType.REVENUE }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.netBalance) }.setScale(2, RoundingMode.HALF_UP)
        val expenses = rows.filter { it.account.type == LedgerAccountType.EXPENSE }
            .fold(BigDecimal.ZERO) { a, r -> a.add(r.netBalance) }.setScale(2, RoundingMode.HALF_UP)
        val netIncome = revenue.subtract(expenses).setScale(2, RoundingMode.HALF_UP)
        val equityWithIncome = baseEquity.add(netIncome).setScale(2, RoundingMode.HALF_UP)
        val pendingVol = pending.fold(BigDecimal.ZERO) { a, e -> a.add(e.totalDebits) }.setScale(2, RoundingMode.HALF_UP)

        return UniversalFinancialStatements(
            settledEntryCount = settled.size,
            pendingUnsettledCount = pending.size,
            reversedCount = reversed.size,
            trialBalance = rows,
            totalSettledDebits = totalDr,
            totalSettledCredits = totalCr,
            isTrialBalanceBalanced = totalDr.subtract(totalCr).abs() <= BigDecimal("0.01"),
            totalAssets = assets,
            totalLiabilities = liabilities,
            totalEquityWithNetIncome = equityWithIncome,
            isBalanceSheetBalanced = assets.subtract(liabilities.add(equityWithIncome)).abs() <= BigDecimal("0.01"),
            totalRevenue = revenue,
            totalExpenses = expenses,
            netIncome = netIncome,
            pendingUnsettledVolume = pendingVol
        )
    }

    /**
     * Phase 10 Treasury safeguard: creates a scheduled payout strictly blocked from automatic
     * external withdrawal. Must pass 0.05/0.10 ETH policy and explicit approval before execution.
     */
    fun scheduleTreasuryPayout(
        recipientName: String,
        recipientAddress: String,
        amountEth: BigDecimal,
        amountUsdReference: BigDecimal,
        memo: String,
        scheduledForMillis: Long,
        spendHistory: List<EthSpendLogEntry>,
        requestAutoExecute: Boolean = false
    ): Result<ScheduledTreasuryPayout> {
        if (requestAutoExecute) {
            return Result.failure(SecurityException("Automatic external withdrawals are prohibited by ANIKA Treasury policy."))
        }
        if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(recipientAddress)) {
            return Result.failure(IllegalArgumentException("Invalid recipient EVM address."))
        }
        val verdict = BaseMainnetTransactionEngine.evaluatePolicy(amountEth, spendHistory)
        if (!verdict.allowed) {
            return Result.failure(SecurityException(verdict.reason))
        }
        return Result.success(
            ScheduledTreasuryPayout(
                scheduleId = "SCH-${scheduledForMillis % 1_000_000}",
                recipientName = recipientName.trim().ifBlank { "Treasury Counterparty" },
                recipientAddress = recipientAddress.trim(),
                amountEth = amountEth,
                amountUsdReference = amountUsdReference.setScale(2, RoundingMode.HALF_UP),
                memo = memo.trim(),
                scheduledForMillis = scheduledForMillis,
                autoExecuteAllowed = false,
                explicitlyApproved = false,
                status = "AWAITING_EXPLICIT_APPROVAL"
            )
        )
    }

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
