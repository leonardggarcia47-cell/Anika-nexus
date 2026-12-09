package com.example

import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.AnikaIpLiquidatorConnectorEngine.RoyaltyStakeholder
import com.example.domain.BaseMainnetTransactionEngine
import com.example.domain.BaseMainnetTransactionEngine.PendingNonceEntry
import com.example.domain.ContractTemplateType
import com.example.domain.DAppTransactionAndContractTools
import com.example.domain.EthSpendLogEntry
import com.example.domain.ImplementationBucket
import com.example.domain.IpAccountingAndReconciliationEngine
import com.example.domain.IpAccountingRecord
import com.example.domain.IpAssetCategory
import com.example.domain.JournalLine
import com.example.domain.JournalSettlementStatus
import com.example.domain.MuseDevTask
import com.example.domain.MuseDevTaskStatus
import com.example.domain.NexusRole
import com.example.domain.NexusSecurityAndAgentEngine
import com.example.domain.PrivilegedAction
import com.example.domain.ReceiptVerificationInput
import com.example.domain.SecurityFindingSeverity
import com.example.domain.SlidingWindowRateLimiter
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.UniversalDoubleEntryLedgerEngine
import com.example.domain.ValuationSource
import com.example.domain.VaultCollateralState
import com.example.util.DAppOriginPermission
import com.example.util.DriveAccessLevel
import com.example.util.DriveDocumentCategory
import com.example.util.DriveFilenameGuard
import com.example.util.DriveFolder
import com.example.util.EncryptedDriveItem
import com.example.util.NexusOperationalSnapshot
import com.example.util.NexusSnapshotCodec
import com.example.util.Web3DAppUrlGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

/**
 * Phase 13 — End-to-End Acceptance Suite for the ANIKA Nexus Super-Build
 * covering Phases 1–12 across Web3, Nexus Drive, Universal IP Registry,
 * IP Liquidator, Double-Entry Ledger, Treasury, Smart Contract Factory,
 * RBAC, Rate Limiting, and AI Agent Lab controls.
 */
class NexusSuperBuildAcceptanceTest {

    private val founderWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS
    private val otherWallet = "0x1111111111111111111111111111111111111111"
    private val thirdWallet = "0x2222222222222222222222222222222222222222"
    private val catalogContract = AnikaConstants.GARCIA_CONTRACT_ADDRESS
    private val validTxHashA = "0x" + "a".repeat(64)
    private val validTxHashB = "0x" + "b".repeat(64)
    private val validRecordId = AnikaIpLiquidatorConnectorEngine.computeRecordId(
        "suno",
        "track-superbuild-001",
        "Base Mainnet Anthem"
    )

    // ==================== PHASE 1: NONCE MANAGEMENT & FAILURE RECOVERY ====================

    @Test
    fun phase1_nonceResolutionAndStuckTxReplacementDrafts() {
        val stuck = PendingNonceEntry(
            nonce = BigInteger.valueOf(12L),
            txHash = validTxHashA,
            gasPriceWei = BigInteger.valueOf(1_000_000_000L), // 1 gwei
            toAddress = catalogContract,
            valueEth = BigDecimal("0.02"),
            calldataHex = "0x"
        )
        // max(onChain=10, maxPending+1=13) == 13
        assertEquals(
            BigInteger.valueOf(13L),
            BaseMainnetTransactionEngine.resolveNextNonce(BigInteger.TEN, listOf(stuck))
        )
        // max(onChain=15, maxPending+1=13) == 15
        assertEquals(
            BigInteger.valueOf(15L),
            BaseMainnetTransactionEngine.resolveNextNonce(BigInteger.valueOf(15L), listOf(stuck))
        )
        // Negative on-chain nonce clamped safely to 0 when no pending entries
        assertEquals(
            BigInteger.ZERO,
            BaseMainnetTransactionEngine.resolveNextNonce(BigInteger.valueOf(-5L), emptyList())
        )

        // Replacement gas price enforces >= +12.5% bump even if caller passes lower minBumpBps
        val minBumped = BaseMainnetTransactionEngine.computeReplacementGasPriceWei(
            originalGasPriceWei = BigInteger.valueOf(1_000_000_000L),
            networkGasPriceWei = BigInteger.ZERO,
            minBumpBps = 500
        )
        assertEquals(BigInteger.valueOf(1_125_000_000L), minBumped)

        // Speed-up draft reuses exact nonce, bumps >= +15% default, keeps userAuthorized = false
        val speedUp = BaseMainnetTransactionEngine.buildSpeedUpReplacementDraft(
            fromAddress = founderWallet,
            stuck = stuck,
            networkGasPriceWei = BigInteger.valueOf(500_000_000L),
            estimatedGasUnits = 21_000L
        )
        assertEquals(BigInteger.valueOf(12L), speedUp.nonce)
        assertTrue(speedUp.gasPriceWei >= BigInteger.valueOf(1_150_000_000L))
        assertFalse("Replacement tx must require explicit authorization", speedUp.userAuthorized)
        assertEquals(AnikaConstants.BASE_CHAIN_ID, speedUp.chainId)

        // Cancel draft builds 0 ETH self-transfer reusing exact stuck nonce, userAuthorized = false
        val cancel = BaseMainnetTransactionEngine.buildCancelReplacementDraft(
            fromAddress = founderWallet,
            stuck = stuck,
            networkGasPriceWei = BigInteger.valueOf(2_000_000_000L)
        )
        assertEquals(BigInteger.valueOf(12L), cancel.nonce)
        assertEquals(founderWallet, cancel.toAddress)
        assertEquals(0, cancel.valueEth.compareTo(BigDecimal.ZERO))
        assertEquals(BigInteger.valueOf(2_000_000_000L), cancel.gasPriceWei)
        assertFalse("Cancel tx must require explicit authorization", cancel.userAuthorized)
    }

    // ==================== PHASE 2: WEB3 BROWSER PHISHING GUARD, WC v2 & EIP-1193 ====================

    @Test
    fun phase2_phishingGuardDetectsHomographKeywordsAndBrandSpoofs() {
        val safe = Web3DAppUrlGuard.assessDAppRisk("https://basescan.org/address/$catalogContract")
        assertEquals(Web3DAppUrlGuard.DAppRiskLevel.VERIFIED_SAFE, safe.level)
        assertTrue(safe.warnings.isEmpty())

        val punycode = Web3DAppUrlGuard.assessDAppRisk("https://xn--basescn-8wa.com")
        assertEquals(Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING, punycode.level)
        assertTrue(punycode.warnings.any { it.contains("Punycode", ignoreCase = true) })

        val keywordPhish = Web3DAppUrlGuard.assessDAppRisk("https://uniswap-airdrop-claim.xyz")
        assertEquals(Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING, keywordPhish.level)
        assertTrue(keywordPhish.warnings.isNotEmpty())

        val brandSpoof = Web3DAppUrlGuard.assessDAppRisk("https://coinbase-verify.com/login")
        assertEquals(Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING, brandSpoof.level)
        assertTrue(brandSpoof.warnings.any { it.contains("coinbase", ignoreCase = true) })

        val cautionTld = Web3DAppUrlGuard.assessDAppRisk("https://example-protocol.xyz")
        assertEquals(Web3DAppUrlGuard.DAppRiskLevel.CAUTION_WARN, cautionTld.level)
    }

    @Test
    fun phase2_walletConnectUriValidationAndInteractiveEip1193Shim() {
        val validWc = "wc:0123456789abcdef0123456789abcdef@2?relay-protocol=irn&symKey=${"ab".repeat(32)}"
        assertTrue(Web3DAppUrlGuard.validateWalletConnectUri(validWc).isSuccess)

        assertTrue(Web3DAppUrlGuard.validateWalletConnectUri("https://walletconnect.com").isFailure)
        assertTrue(Web3DAppUrlGuard.validateWalletConnectUri("wc:short@2?relay-protocol=irn").isFailure)
        assertTrue(Web3DAppUrlGuard.validateWalletConnectUri("wc:0123456789abcdef0123456789abcdef@3?symKey=${"ab".repeat(32)}").isFailure)

        // Interactive shim with address permission granted & bridge enabled
        val authorizedShim = Web3DAppUrlGuard.buildReadOnlyEip1193Shim(
            publicWalletAddress = founderWallet,
            allowPublicAddress = true,
            enableNativeRequestBridge = true
        )
        assertTrue(authorizedShim.contains("0x2105"))
        assertTrue(authorizedShim.contains("8453"))
        assertTrue(authorizedShim.contains(founderWallet))
        assertTrue(authorizedShim.contains("const bridgeEnabled = true"))
        assertTrue(authorizedShim.contains("AnikaDAppBridge.postRequest"))
        assertTrue(authorizedShim.contains("code: 4902"))

        // Denied address permission must NEVER leak wallet address
        val deniedShim = Web3DAppUrlGuard.buildReadOnlyEip1193Shim(
            publicWalletAddress = founderWallet,
            allowPublicAddress = false,
            enableNativeRequestBridge = false
        )
        assertFalse(deniedShim.contains(founderWallet))
        assertTrue(deniedShim.contains("const exposedAddr = null"))
        assertTrue(deniedShim.contains("const bridgeEnabled = false"))
    }

    // ==================== PHASE 3: NEXUS DRIVE FOLDERS, INDEXING & ACCESS LOCKS ====================

    @Test
    fun phase3_nexusDriveFoldersFilteringIndexingAndOwnerLocks() {
        assertEquals(9, DriveFolder.entries.size)

        val ownerDoc = EncryptedDriveItem(
            id = "d1",
            fileName = "d1_master_deed.enc",
            title = "Garcia Master Ownership Deed",
            category = DriveDocumentCategory.IP_DOCUMENT,
            plaintextBytes = 1024,
            sha256Plaintext = "0x" + "1".repeat(64),
            encryptedWithKeystore = true,
            createdAtMillis = 1_000L,
            ownerWalletAddress = founderWallet,
            version = 1,
            documentKey = "ip_document:garcia_master_ownership_deed",
            ipRecordId = validRecordId,
            folder = DriveFolder.LEGAL_DOCUMENTS,
            tags = listOf("deed", "copyright"),
            accessLevel = DriveAccessLevel.OWNER_ONLY
        )
        val lockedDoc = ownerDoc.copy(
            id = "d2",
            title = "Active Collateral Audio Master",
            folder = DriveFolder.MUSIC_LIBRARY,
            tags = listOf("suno", "wav"),
            accessLevel = DriveAccessLevel.VAULT_LOCKED
        )
        val sharedDoc = ownerDoc.copy(
            id = "d3",
            title = "Public Valuation Memo",
            ipRecordId = "",
            folder = DriveFolder.VALUATIONS,
            tags = listOf("appraisal"),
            accessLevel = DriveAccessLevel.SHARED_READ
        )
        val docs = listOf(ownerDoc, lockedDoc, sharedDoc)

        // Filtering by folder, query, tag, and ipRecordId
        assertEquals(listOf(lockedDoc), DriveFilenameGuard.filterDocuments(docs, folder = DriveFolder.MUSIC_LIBRARY))
        assertEquals(listOf(ownerDoc), DriveFilenameGuard.filterDocuments(docs, query = "copyright"))
        assertEquals(2, DriveFilenameGuard.filterDocuments(docs, ipRecordId = validRecordId).size)

        // Indexing by IP record ID ignores blank ipRecordId
        val indexed = DriveFilenameGuard.indexDocumentsByIpRecord(docs)
        assertEquals(1, indexed.size)
        assertEquals(2, indexed[validRecordId.lowercase()]?.size)

        // Read permissions: SHARED_READ open to any wallet; OWNER_ONLY restricted
        assertTrue(DriveFilenameGuard.isWalletAuthorizedForDocument(sharedDoc, otherWallet))
        assertTrue(DriveFilenameGuard.isWalletAuthorizedForDocument(ownerDoc, founderWallet))
        assertFalse(DriveFilenameGuard.isWalletAuthorizedForDocument(ownerDoc, otherWallet))

        // Global Asset Unlock: owner can manage/delete legacy VAULT_LOCKED documents; non-owners remain blocked
        assertTrue(DriveFilenameGuard.canDeleteDocument(lockedDoc, founderWallet))
        assertFalse(DriveFilenameGuard.canDeleteDocument(lockedDoc, otherWallet))
        assertFalse(DriveFilenameGuard.canDeleteDocument(ownerDoc, otherWallet))
        assertTrue(DriveFilenameGuard.canDeleteDocument(ownerDoc, founderWallet))
    }

    // ==================== PHASE 4: UNIVERSAL IP REGISTRY TOKENIZATION GATE ====================

    @Test
    fun phase4_tokenizationEligibilityBlocksMissingDocsAndDuplicates() {
        val baseRecord = IpAccountingRecord(
            rowId = 101L,
            recordIdHex = validRecordId,
            title = "Base Mainnet Anthem",
            rawCategory = "Suno Music",
            classifiedCategory = IpAssetCategory.MUSIC_CATALOG,
            tokenSymbol = "BMA",
            tokenSupply = 1000.0,
            tokenUnitPriceUsd = 25.0,
            ownerDefinedValuationUsd = 25_000.0,
            independentAppraisalUsd = null,
            valuationSource = ValuationSource.OWNER_DEFINED,
            ownerWalletAddress = founderWallet,
            provenanceDigest = "0x" + "9".repeat(64),
            contractAddress = catalogContract,
            isAnchoredOnChain = false,
            anchorTxHash = null,
            confirmedBlockNumber = null,
            collateralState = VaultCollateralState.UNENCUMBERED,
            collateralDebtUsd = 0.0,
            vaultRecordId = null,
            flags = emptyList()
        )

        // Blocked when no Drive ownership doc linked
        val noDocVerdict = IpAccountingAndReconciliationEngine.evaluateTokenizationEligibility(
            record = baseRecord,
            duplicateRowIds = emptySet(),
            linkedDriveDocCount = 0
        )
        assertFalse(noDocVerdict.eligible)
        assertTrue(noDocVerdict.blockers.any { it.contains("Nexus Drive", ignoreCase = true) })

        // Blocked when flagged as duplicate
        val dupVerdict = IpAccountingAndReconciliationEngine.evaluateTokenizationEligibility(
            record = baseRecord,
            duplicateRowIds = setOf(101L),
            linkedDriveDocCount = 1
        )
        assertFalse(dupVerdict.eligible)
        assertTrue(dupVerdict.blockers.any { it.contains("duplicate", ignoreCase = true) })

        // Passes once all criteria are satisfied
        val readyVerdict = IpAccountingAndReconciliationEngine.evaluateTokenizationEligibility(
            record = baseRecord.copy(independentAppraisalUsd = 22_000.0),
            duplicateRowIds = emptySet(),
            linkedDriveDocCount = 2
        )
        assertTrue(readyVerdict.eligible)
        assertTrue(readyVerdict.hasIndependentAppraisal)
        assertEquals(2, readyVerdict.linkedDocumentCount)
        assertTrue(readyVerdict.blockers.isEmpty())

        // findAssetsMissingOwnershipDocs surfaces only assets without linked Drive docs
        val recordB = baseRecord.copy(
            rowId = 102L,
            recordIdHex = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "track-2", "Track Two")
        )
        val report = IpAccountingAndReconciliationEngine.buildMasterReport(
            assets = emptyList(),
            vaultPositions = emptyList(),
            trackedTransactions = emptyList()
        ).copy(totalAssets = 2, records = listOf(baseRecord, recordB))
        val missing = IpAccountingAndReconciliationEngine.findAssetsMissingOwnershipDocs(
            report = report,
            linkedDocsByRecordId = mapOf(validRecordId.lowercase() to 1)
        )
        assertEquals(1, missing.size)
        assertEquals(102L, missing.first().rowId)
    }

    // ==================== PHASE 5: IP LIQUIDATOR ROYALTY WATERFALL & TOKEN LIFECYCLE ====================

    @Test
    fun phase5_exactRoyaltyWaterfallZeroRoundingDriftAndTokenLifecycle() {
        // 70 / 20 / 10 exact split
        val exactPlan = AnikaIpLiquidatorConnectorEngine.distributeRoyaltiesExact(
            referenceId = "ROY-001",
            ipRecordId = validRecordId,
            grossRevenueUsd = BigDecimal("1000.00"),
            stakeholders = listOf(
                RoyaltyStakeholder("Garcia Sounds", founderWallet, 7000),
                RoyaltyStakeholder("Producer", otherWallet, 2000),
                RoyaltyStakeholder("Treasury Reserve", thirdWallet, 1000)
            )
        ).getOrThrow()
        assertEquals(BigDecimal("1000.00"), exactPlan.totalDistributedUsd)
        assertEquals(BigDecimal("700.00"), exactPlan.lines[0].payoutUsd)
        assertEquals(BigDecimal("200.00"), exactPlan.lines[1].payoutUsd)
        assertEquals(BigDecimal("100.00"), exactPlan.lines[2].payoutUsd)
        assertFalse(exactPlan.settledOnChain)

        // Uneven $100.00 split across 3333 / 3333 / 3334 bps -> fractional cent assigned to primary, zero drift
        val unevenPlan = AnikaIpLiquidatorConnectorEngine.distributeRoyaltiesExact(
            referenceId = "ROY-002",
            ipRecordId = validRecordId,
            grossRevenueUsd = BigDecimal("100.00"),
            stakeholders = listOf(
                RoyaltyStakeholder("Partner A", founderWallet, 3333),
                RoyaltyStakeholder("Partner B", otherWallet, 3333),
                RoyaltyStakeholder("Primary C", thirdWallet, 3334)
            )
        ).getOrThrow()
        assertEquals(BigDecimal("100.00"), unevenPlan.totalDistributedUsd)
        val sumLines = unevenPlan.lines.fold(BigDecimal.ZERO) { a, l -> a.add(l.payoutUsd) }
        assertEquals(BigDecimal("100.00"), sumLines)

        // Reject bps != 10,000
        val badBps = AnikaIpLiquidatorConnectorEngine.distributeRoyaltiesExact(
            referenceId = "ROY-BAD",
            ipRecordId = validRecordId,
            grossRevenueUsd = BigDecimal("100.00"),
            stakeholders = listOf(RoyaltyStakeholder("Only", founderWallet, 9500))
        )
        assertTrue(badBps.isFailure)

        // Token issuance gated on registry reconciliation & explicit authorization
        assertTrue(
            AnikaIpLiquidatorConnectorEngine.stageTokenIssuance(
                ipRecordId = validRecordId,
                tokenSymbol = "GSND",
                tokenStandard = "ERC-20",
                totalSupply = BigDecimal("1000"),
                backingValuationUsd = BigDecimal("50000"),
                valuationIsIndependent = false,
                issuerWallet = founderWallet,
                registryReconciled = false,
                userAuthorized = true
            ).isFailure
        )
        assertTrue(
            AnikaIpLiquidatorConnectorEngine.stageTokenIssuance(
                ipRecordId = validRecordId,
                tokenSymbol = "GSND",
                tokenStandard = "ERC-20",
                totalSupply = BigDecimal("1000"),
                backingValuationUsd = BigDecimal("50000"),
                valuationIsIndependent = false,
                issuerWallet = founderWallet,
                registryReconciled = true,
                userAuthorized = false
            ).isFailure
        )
        val issuance = AnikaIpLiquidatorConnectorEngine.stageTokenIssuance(
            ipRecordId = validRecordId,
            tokenSymbol = "gsnd",
            tokenStandard = "ERC-20",
            totalSupply = BigDecimal("1000"),
            backingValuationUsd = BigDecimal("50000"),
            valuationIsIndependent = true,
            issuerWallet = founderWallet,
            registryReconciled = true,
            userAuthorized = true
        ).getOrThrow()
        assertEquals("GSND", issuance.tokenSymbol)
        assertEquals("PENDING_ONCHAIN_MINT", issuance.status)

        // Token redemption tracks remaining supply and rejects over-redemption
        val red1 = AnikaIpLiquidatorConnectorEngine.stageTokenRedemption(
            issuance = issuance,
            tokensToRedeem = BigDecimal("250"),
            alreadyRedeemed = BigDecimal.ZERO,
            userAuthorized = true
        ).getOrThrow()
        assertEquals(BigDecimal("750"), red1.remainingSupply)
        assertEquals(BigDecimal("12500.00"), red1.redemptionValueUsd)
        assertEquals("PENDING_BURN_RECEIPT", red1.status)

        assertTrue(
            AnikaIpLiquidatorConnectorEngine.stageTokenRedemption(
                issuance = issuance,
                tokensToRedeem = BigDecimal("800"),
                alreadyRedeemed = BigDecimal("250"),
                userAuthorized = true
            ).isFailure
        )
    }

    // ==================== PHASES 6 & 10: UNIVERSAL DOUBLE-ENTRY LEDGER & TREASURY ====================

    @Test
    fun phases6And10_doubleEntryInvariantsReceiptSettlementAndTreasuryPolicy() {
        assertEquals(16, UniversalDoubleEntryLedgerEngine.CHART_OF_ACCOUNTS.size)

        // Reject unbalanced entry
        assertTrue(
            UniversalDoubleEntryLedgerEngine.postJournalEntry(
                existingEntries = emptyList(),
                referenceCode = "UNBAL-1",
                description = "Bad entry",
                lines = listOf(
                    JournalLine("1050", debit = BigDecimal("1000.00")),
                    JournalLine("3010", credit = BigDecimal("999.00"))
                ),
                isOffChainConfirmedAccounting = true
            ).isFailure
        )
        // Reject unknown account code
        assertTrue(
            UniversalDoubleEntryLedgerEngine.postJournalEntry(
                existingEntries = emptyList(),
                referenceCode = "BAD-ACCT",
                description = "Unknown code",
                lines = listOf(
                    JournalLine("9999", debit = BigDecimal("100.00")),
                    JournalLine("3010", credit = BigDecimal("100.00"))
                ),
                isOffChainConfirmedAccounting = true
            ).isFailure
        )
        // Reject dual-sided line
        assertTrue(
            UniversalDoubleEntryLedgerEngine.postJournalEntry(
                existingEntries = emptyList(),
                referenceCode = "DUAL-LINE",
                description = "Dual debit credit",
                lines = listOf(
                    JournalLine("1050", debit = BigDecimal("100.00"), credit = BigDecimal("50.00")),
                    JournalLine("3010", credit = BigDecimal("50.00"))
                ),
                isOffChainConfirmedAccounting = true
            ).isFailure
        )

        // 1. Settled off-chain IP equity entry ($10,000)
        val je1 = UniversalDoubleEntryLedgerEngine.postJournalEntry(
            existingEntries = emptyList(),
            referenceCode = "IP-CAP-001",
            description = "Founder IP catalog equity contribution",
            lines = listOf(
                JournalLine("1050", debit = BigDecimal("10000.00")),
                JournalLine("3010", credit = BigDecimal("10000.00"))
            ),
            isOffChainConfirmedAccounting = true,
            nowMillis = 1000L
        ).getOrThrow()
        assertEquals(JournalSettlementStatus.SETTLED_CONFIRMED, je1.settlementStatus)

        // 2. Unconfirmed on-chain royalty receipt ($500) -> MUST stay PENDING_UNSETTLED & excluded from Assets
        val je2Pending = UniversalDoubleEntryLedgerEngine.postJournalEntry(
            existingEntries = listOf(je1),
            referenceCode = "ROY-TX-002",
            description = "Pending Base Mainnet royalty deposit",
            lines = listOf(
                JournalLine("1020", debit = BigDecimal("500.00")),
                JournalLine("4010", credit = BigDecimal("500.00"))
            ),
            onChainTxHash = validTxHashA,
            confirmedBlockNumber = null,
            receiptStatusHex = null,
            isOffChainConfirmedAccounting = true, // Ignored when onChainTxHash present!
            nowMillis = 2000L
        ).getOrThrow()
        assertEquals(JournalSettlementStatus.PENDING_UNSETTLED, je2Pending.settlementStatus)
        assertEquals(je1.entryHash, je2Pending.previousEntryHash)

        val beforeReceipt = UniversalDoubleEntryLedgerEngine.buildFinancialStatements(listOf(je1, je2Pending))
        assertEquals(1, beforeReceipt.settledEntryCount)
        assertEquals(1, beforeReceipt.pendingUnsettledCount)
        assertEquals(BigDecimal("10000.00"), beforeReceipt.totalAssets)
        assertEquals(BigDecimal("0.00"), beforeReceipt.totalRevenue)
        assertEquals(BigDecimal("500.00"), beforeReceipt.pendingUnsettledVolume)
        assertTrue(beforeReceipt.isTrialBalanceBalanced)
        assertTrue(beforeReceipt.isBalanceSheetBalanced)

        // Promote je2 with real Base Mainnet receipt (status 0x1, block > 0)
        val je2Confirmed = UniversalDoubleEntryLedgerEngine.applyMainnetReceiptToEntry(
            je2Pending,
            ReceiptVerificationInput(validTxHashA, "0x1", 25_000_001L, 42_000L, "https://mainnet.base.org")
        )
        assertEquals(JournalSettlementStatus.SETTLED_CONFIRMED, je2Confirmed.settlementStatus)

        // Add reverted tx receipt (status 0x0) -> REVERSED_REVERTED and excluded from Assets
        val je3Pending = UniversalDoubleEntryLedgerEngine.postJournalEntry(
            existingEntries = listOf(je1, je2Confirmed),
            referenceCode = "LOAN-TX-003",
            description = "Reverted loan draw",
            lines = listOf(
                JournalLine("1020", debit = BigDecimal("2500.00")),
                JournalLine("2010", credit = BigDecimal("2500.00"))
            ),
            onChainTxHash = validTxHashB,
            nowMillis = 3000L
        ).getOrThrow()
        val je3Reverted = UniversalDoubleEntryLedgerEngine.applyMainnetReceiptToEntry(
            je3Pending,
            ReceiptVerificationInput(validTxHashB, "0x0", 25_000_002L, 21_000L, "https://mainnet.base.org")
        )
        assertEquals(JournalSettlementStatus.REVERSED_REVERTED, je3Reverted.settlementStatus)

        val afterReceipts = UniversalDoubleEntryLedgerEngine.buildFinancialStatements(
            listOf(je1, je2Confirmed, je3Reverted)
        )
        assertEquals(2, afterReceipts.settledEntryCount)
        assertEquals(0, afterReceipts.pendingUnsettledCount)
        assertEquals(1, afterReceipts.reversedCount)
        assertEquals(BigDecimal("10500.00"), afterReceipts.totalAssets)
        assertEquals(BigDecimal("500.00"), afterReceipts.totalRevenue)
        assertEquals(BigDecimal("10500.00"), afterReceipts.totalEquityWithNetIncome)
        assertTrue(afterReceipts.isTrialBalanceBalanced)
        assertTrue(afterReceipts.isBalanceSheetBalanced)

        // Phase 10 Treasury scheduled payout safeguards
        assertTrue(
            "Automatic withdrawals must be rejected",
            UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
                recipientName = "Vendor",
                recipientAddress = otherWallet,
                amountEth = BigDecimal("0.01"),
                amountUsdReference = BigDecimal("30.00"),
                memo = "Auto attempt",
                scheduledForMillis = 5000L,
                spendHistory = emptyList(),
                requestAutoExecute = true
            ).isFailure
        )
        assertTrue(
            "Per-tx limit (> 0.05 ETH) must be enforced",
            UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
                recipientName = "Vendor",
                recipientAddress = otherWallet,
                amountEth = BigDecimal("0.06"),
                amountUsdReference = BigDecimal("180.00"),
                memo = "Over limit",
                scheduledForMillis = 5000L,
                spendHistory = emptyList(),
                requestAutoExecute = false
            ).isFailure
        )
        assertTrue(
            "Rolling 24h limit (> 0.10 ETH) must be enforced",
            UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
                recipientName = "Vendor",
                recipientAddress = otherWallet,
                amountEth = BigDecimal("0.04"),
                amountUsdReference = BigDecimal("120.00"),
                memo = "Over daily limit",
                scheduledForMillis = 5000L,
                spendHistory = listOf(
                    EthSpendLogEntry(validTxHashA, BigDecimal("0.04"), System.currentTimeMillis(), "CONFIRMED"),
                    EthSpendLogEntry(validTxHashB, BigDecimal("0.03"), System.currentTimeMillis(), "CONFIRMED")
                ),
                requestAutoExecute = false
            ).isFailure
        )
        val queued = UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
            recipientName = "Studio Engineer",
            recipientAddress = otherWallet,
            amountEth = BigDecimal("0.025"),
            amountUsdReference = BigDecimal("75.00"),
            memo = "Mastering invoice #4",
            scheduledForMillis = 9_999_000L,
            spendHistory = listOf(EthSpendLogEntry(validTxHashA, BigDecimal("0.02"), System.currentTimeMillis(), "CONFIRMED")),
            requestAutoExecute = false
        ).getOrThrow()
        assertFalse(queued.autoExecuteAllowed)
        assertFalse(queued.explicitlyApproved)
        assertEquals("AWAITING_EXPLICIT_APPROVAL", queued.status)
    }

    // ==================== PHASE 7: SMART CONTRACT FACTORY & SECURITY SCANNER ====================

    @Test
    fun phase7_allTenBuiltInTemplatesPassSecurityAndMaliciousSourceBlocked() {
        assertEquals(10, SmartContractFactoryEngine.TEMPLATES.size)
        assertEquals(
            ContractTemplateType.entries.toSet(),
            SmartContractFactoryEngine.TEMPLATES.map { it.type }.toSet()
        )

        for (tpl in SmartContractFactoryEngine.TEMPLATES) {
            val report = SmartContractFactoryEngine.analyzeSoliditySecurity(tpl.name, tpl.soliditySource)
            assertTrue(
                "Built-in template ${tpl.name} should pass deployment gate (high=${report.highCount}, findings=${report.findings})",
                report.passedDeploymentGate
            )
            assertEquals(0, report.highCount)
            assertTrue(report.sourceSha256.startsWith("0x") && report.sourceSha256.length == 66)
        }

        val maliciousSource = """
            pragma solidity ^0.8.20;
            contract BadVault {
                function drain(address target) external {
                    require(tx.origin == msg.sender);
                    target.delegatecall("");
                    payable(target).call{value: 1 ether}("");
                    selfdestruct(payable(target));
                }
            }
        """.trimIndent()
        val badReport = SmartContractFactoryEngine.analyzeSoliditySecurity("BadVault", maliciousSource)
        assertFalse(badReport.passedDeploymentGate)
        assertTrue(badReport.highCount >= 5)
        val ruleIds = badReport.findings.map { it.ruleId }.toSet()
        assertTrue(setOf("SOL-002", "SOL-003", "SOL-004", "SOL-005", "SOL-006", "SOL-007").all { it in ruleIds })
        assertTrue(badReport.findings.any { it.severity == SecurityFindingSeverity.HIGH })

        val erc20Tpl = SmartContractFactoryEngine.TEMPLATES.first { it.type == ContractTemplateType.ERC20 }
        // Blocked by malicious source
        assertTrue(
            SmartContractFactoryEngine.stageDeploymentManifest(
                template = erc20Tpl,
                deployerWallet = founderWallet,
                userAuthorized = true,
                customSource = maliciousSource
            ).isFailure
        )
        // Blocked when not authorized
        assertTrue(
            SmartContractFactoryEngine.stageDeploymentManifest(
                template = erc20Tpl,
                deployerWallet = founderWallet,
                userAuthorized = false
            ).isFailure
        )
        // Clean authorized manifest staged as PENDING_DEPLOYMENT on Base 8453
        val manifest = SmartContractFactoryEngine.stageDeploymentManifest(
            template = erc20Tpl,
            deployerWallet = founderWallet,
            userAuthorized = true
        ).getOrThrow()
        assertEquals("PENDING_DEPLOYMENT", manifest.status)
        assertEquals(AnikaConstants.BASE_CHAIN_ID, manifest.chainId)
        assertTrue(manifest.securityPassed)
        assertTrue(manifest.userAuthorized)
        assertNotNull(manifest.sourceSha256)
    }

    // ==================== PHASES 8, 9, 11 & 12: RBAC, RATE LIMITER, AGENTS & REPORT ====================

    @Test
    fun phases8To12_rbacAgentNonCustodialCapRateLimiterAndLiveReport() {
        // AI agent allowed read/audit/simulate/stage
        assertTrue(
            NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.AI_AGENT_AUDITOR,
                PrivilegedAction.SIMULATE_TRANSACTION
            ).allowed
        )
        assertTrue(
            NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.AI_AGENT_AUDITOR,
                PrivilegedAction.STAGE_CONTRACT_MANIFEST
            ).allowed
        )

        // AI agent blocked from autonomous signing, deployment, and treasury disbursement -> queued for Founder
        for (restricted in listOf(
            PrivilegedAction.BROADCAST_MAINNET_TX,
            PrivilegedAction.DEPLOY_OR_UPGRADE_CONTRACT,
            PrivilegedAction.DISBURSE_TREASURY
        )) {
            val verdict = NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.AI_AGENT_AUDITOR,
                restricted,
                founderApprovalGranted = true // Still blocked for AI role!
            )
            assertFalse(verdict.allowed)
            assertTrue(verdict.requiresApprovalQueue)
        }

        // Founder Admin gated by explicit approval AND MFA verification
        assertFalse(
            NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.FOUNDER_ADMIN,
                PrivilegedAction.BROADCAST_MAINNET_TX,
                founderApprovalGranted = false,
                mfaVerified = true
            ).allowed
        )
        assertFalse(
            NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.FOUNDER_ADMIN,
                PrivilegedAction.BROADCAST_MAINNET_TX,
                founderApprovalGranted = true,
                mfaVerified = false
            ).allowed
        )
        assertTrue(
            NexusSecurityAndAgentEngine.checkPermission(
                NexusRole.FOUNDER_ADMIN,
                PrivilegedAction.BROADCAST_MAINNET_TX,
                founderApprovalGranted = true,
                mfaVerified = true
            ).allowed
        )

        // createAgent strictly cannot escalate to FOUNDER_ADMIN
        val escalatedAttempt = NexusSecurityAndAgentEngine.createAgent(
            agentId = "agent-rogue",
            displayName = "Escalation Attempt",
            modelBinding = "Gemini",
            tools = listOf("audit"),
            role = NexusRole.FOUNDER_ADMIN
        )
        assertEquals(NexusRole.AI_AGENT_AUDITOR, escalatedAttempt.role)
        assertTrue(escalatedAttempt.identityFingerprintSha256.startsWith("0x"))

        // Agent handoffs: safe audit completes, privileged broadcast queues for Founder approval
        val agents = NexusSecurityAndAgentEngine.defaultAgents()
        assertEquals(4, agents.size)
        val auditHandoff = NexusSecurityAndAgentEngine.dispatchAgentHandoff(
            fromAgent = agents[0],
            toAgent = agents[2],
            taskTitle = "Reconcile Trial Balance",
            payloadSummary = "Verify settled assets vs equity",
            requestedAction = PrivilegedAction.AUDIT_IP_REGISTRY
        )
        assertEquals("COMPLETED", auditHandoff.status)

        val broadcastHandoff = NexusSecurityAndAgentEngine.dispatchAgentHandoff(
            fromAgent = agents[0],
            toAgent = agents[1],
            taskTitle = "Deploy Connector Contract",
            payloadSummary = "Requesting Base Mainnet deploy",
            requestedAction = PrivilegedAction.DEPLOY_OR_UPGRADE_CONTRACT
        )
        assertEquals("AWAITING_FOUNDER_APPROVAL", broadcastHandoff.status)
        assertTrue(broadcastHandoff.requiresFounderApproval)

        // SlidingWindowRateLimiter enforces cap and resets after window expires
        val limiter = SlidingWindowRateLimiter(maxRequests = 2, windowMillis = 1_000L)
        assertTrue(limiter.tryAcquire("dapp:basescan", nowMillis = 100L))
        assertTrue(limiter.tryAcquire("dapp:basescan", nowMillis = 200L))
        assertFalse(limiter.tryAcquire("dapp:basescan", nowMillis = 300L))
        assertEquals(0, limiter.remaining("dapp:basescan", nowMillis = 300L))
        assertTrue(limiter.tryAcquire("dapp:basescan", nowMillis = 1_250L))

        // Live A-E implementation report covers all 5 buckets when offline/unconfirmed
        val liveReport = NexusSecurityAndAgentEngine.buildLiveImplementationReport(
            walletVerified = false,
            rpcBlockNumber = null,
            assetCount = 44,
            driveDocCount = 3,
            ledgerSettledCount = 2,
            confirmedTxCount = 0
        )
        val bucketsPresent = liveReport.map { it.bucket }.toSet()
        assertEquals(ImplementationBucket.entries.toSet(), bucketsPresent)
    }

    // ==================== PHASE 2: REAL DAPP ETH_SENDTRANSACTION PARSER ====================

    @Test
    fun phase2_ethSendTransactionParserValidatesAndFeedsPolicyGate() {
        // 0.01 ETH = 10^16 wei = 0x2386f26fc10000
        val validJson = """[{"to":"$catalogContract","value":"0x2386f26fc10000","data":"0xa9059cbb"}]"""
        val parsed = DAppTransactionAndContractTools.parseEthSendTransactionParams(validJson).getOrThrow()
        assertEquals(catalogContract, parsed.toAddress)
        assertEquals(0, parsed.valueEth.compareTo(BigDecimal("0.01")))
        assertEquals("0xa9059cbb", parsed.calldataHex)
        assertTrue(BaseMainnetTransactionEngine.evaluatePolicy(parsed.valueEth, emptyList()).allowed)

        // 0.10 ETH from a dApp (0x16345785d8a0000) parses cleanly and gets BLOCKED by 0.05 ETH per-tx limit
        val overLimitJson = """[{"to":"$otherWallet","value":"0x16345785d8a0000","data":"0x"}]"""
        val overParsed = DAppTransactionAndContractTools.parseEthSendTransactionParams(overLimitJson).getOrThrow()
        assertFalse(BaseMainnetTransactionEngine.evaluatePolicy(overParsed.valueEth, emptyList()).allowed)

        // Reject invalid 'to' address, malformed calldata, odd-length hex, and oversized calldata
        assertTrue(DAppTransactionAndContractTools.parseEthSendTransactionParams("""[{"to":"not-an-address"}]""").isFailure)
        assertTrue(DAppTransactionAndContractTools.parseEthSendTransactionParams("""[{"to":"$catalogContract","data":"0xabc"}]""").isFailure)
        val hugeData = "0x" + "aa".repeat(5000)
        assertTrue(DAppTransactionAndContractTools.parseEthSendTransactionParams("""[{"to":"$catalogContract","data":"$hugeData"}]""").isFailure)
    }

    // ==================== PHASE 7: FOUNDRY CLI & 24-HOUR UPGRADE TIMELOCK ====================

    @Test
    fun phase7_foundryCommandsOmitRawKeysAndTimelockEnforces24hDelay() {
        val treasuryTpl = SmartContractFactoryEngine.TEMPLATES.first { it.type == ContractTemplateType.TREASURY_CONTRACT }
        val manifest = SmartContractFactoryEngine.stageDeploymentManifest(
            template = treasuryTpl,
            deployerWallet = founderWallet,
            userAuthorized = true
        ).getOrThrow()

        val cli = DAppTransactionAndContractTools.buildFoundryCommands(manifest)
        assertTrue(cli.contains("forge test"))
        assertTrue(cli.contains("--chain 8453"))
        assertTrue(cli.contains("forge verify-contract"))
        assertTrue(cli.contains("AnikaSmartContractTemplates.sol:AnikaTreasuryPolicyVault"))
        assertFalse("CLI must never output raw --private-key flag", cli.contains("--private-key"))

        val t0 = 1_700_000_000_000L
        val tl = DAppTransactionAndContractTools.queueContractUpgrade(
            contractName = "AnikaRoleAccessController",
            targetAddress = catalogContract,
            description = "Rotate auditor role",
            nowMillis = t0
        ).getOrThrow()
        // Blocked before 24h elapsed even with Founder approval
        assertFalse(DAppTransactionAndContractTools.canExecuteUpgrade(tl, founderApproved = true, nowMillis = t0 + 23L * 3600_000L))
        // Blocked after 24h without Founder approval
        assertFalse(DAppTransactionAndContractTools.canExecuteUpgrade(tl, founderApproved = false, nowMillis = t0 + DAppTransactionAndContractTools.TIMELOCK_DELAY_MILLIS))
        // Allowed once 24h elapsed AND Founder approves
        assertTrue(DAppTransactionAndContractTools.canExecuteUpgrade(tl, founderApproved = true, nowMillis = t0 + DAppTransactionAndContractTools.TIMELOCK_DELAY_MILLIS))
    }

    // ==================== PHASE 11: PERSISTENT SNAPSHOT & DISASTER RECOVERY ====================

    @Test
    fun phase11_disasterRecoverySnapshotRoundTripTamperAndSecretGuards() {
        val je = UniversalDoubleEntryLedgerEngine.postJournalEntry(
            existingEntries = emptyList(),
            referenceCode = "DR-001",
            description = "Royalty reserve contribution",
            lines = listOf(
                JournalLine("1020", debit = BigDecimal("1250.00")),
                JournalLine("3010", credit = BigDecimal("1250.00"))
            ),
            isOffChainConfirmedAccounting = true,
            nowMillis = 10_000L
        ).getOrThrow()
        val payout = UniversalDoubleEntryLedgerEngine.scheduleTreasuryPayout(
            recipientName = "Mastering House",
            recipientAddress = otherWallet,
            amountEth = BigDecimal("0.02"),
            amountUsdReference = BigDecimal("60.00"),
            memo = "Album master",
            scheduledForMillis = 20_000L,
            spendHistory = emptyList(),
            requestAutoExecute = false
        ).getOrThrow()
        val erc20Tpl = SmartContractFactoryEngine.TEMPLATES.first { it.type == ContractTemplateType.ERC20 }
        val manifest = SmartContractFactoryEngine.stageDeploymentManifest(erc20Tpl, founderWallet, true, nowMillis = 30_000L).getOrThrow()
        val timelock = DAppTransactionAndContractTools.queueContractUpgrade("AnikaIpTokenERC20", catalogContract, "Metadata update", nowMillis = 40_000L).getOrThrow()
        val issuance = AnikaIpLiquidatorConnectorEngine.stageTokenIssuance(
            ipRecordId = validRecordId,
            tokenSymbol = "ANIKA",
            tokenStandard = "ERC-20",
            totalSupply = BigDecimal("500"),
            backingValuationUsd = BigDecimal("15000"),
            valuationIsIndependent = false,
            issuerWallet = founderWallet,
            registryReconciled = true,
            userAuthorized = true,
            nowMillis = 50_000L
        ).getOrThrow()
        val redemption = AnikaIpLiquidatorConnectorEngine.stageTokenRedemption(
            issuance = issuance,
            tokensToRedeem = BigDecimal("50"),
            alreadyRedeemed = BigDecimal.ZERO,
            userAuthorized = true,
            nowMillis = 60_000L
        ).getOrThrow()

        val snapshot = NexusOperationalSnapshot(
            savedAtMillis = 70_000L,
            journalEntries = listOf(je),
            scheduledPayouts = listOf(payout),
            deploymentManifests = listOf(manifest),
            upgradeTimelocks = listOf(timelock),
            tokenIssuances = listOf(issuance),
            tokenRedemptions = listOf(redemption),
            originPermissions = mapOf("https://basescan.org" to DAppOriginPermission("https://basescan.org", allowPublicAddress = true)),
            aiAgents = NexusSecurityAndAgentEngine.defaultAgents(),
            agentHandoffs = emptyList(),
            devTasks = listOf(MuseDevTask("TASK-99", "Verify catalog checksum", "IP", true, MuseDevTaskStatus.AWAITING_APPROVAL, 70_000L))
        )

        val sealed = NexusSnapshotCodec.encodeSealedJson(snapshot)
        assertTrue(sealed.contains("anika-nexus-ops-snapshot-v1"))

        val restored = NexusSnapshotCodec.decodeAndVerifySealedJson(sealed).getOrThrow()
        assertEquals(1, restored.journalEntries.size)
        assertEquals(BigDecimal("1250.00"), restored.journalEntries.first().totalDebits)
        assertEquals(1, restored.scheduledPayouts.size)
        assertFalse(restored.scheduledPayouts.first().autoExecuteAllowed)
        assertEquals(1, restored.deploymentManifests.size)
        assertEquals(1, restored.upgradeTimelocks.size)
        assertEquals(1, restored.tokenIssuances.size)
        assertEquals(BigDecimal("450"), restored.tokenRedemptions.first().remainingSupply)
        assertEquals(true, restored.originPermissions["https://basescan.org"]?.allowPublicAddress)
        assertEquals(4, restored.aiAgents.size)
        assertEquals("TASK-99", restored.devTasks.first().taskId)

        // Single-character tampering inside payload MUST fail SHA-256 integrity seal
        val tampered = sealed.replace("Mastering House", "Tampered  House")
        assertTrue(NexusSnapshotCodec.decodeAndVerifySealedJson(tampered).isFailure)

        // Snapshots containing private keys or seed phrases MUST be rejected
        val leakyJson = """{"format":"anika-nexus-ops-snapshot-v1","privateKey":"0xdeadbeef","payloadSha256":"0x0","payloadJson":"{}"}"""
        assertTrue(NexusSnapshotCodec.decodeAndVerifySealedJson(leakyJson).isFailure)
    }
}

