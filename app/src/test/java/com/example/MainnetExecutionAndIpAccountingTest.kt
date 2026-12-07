package com.example

import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.AppraisalAnnotation
import com.example.domain.BaseMainnetTransactionEngine
import com.example.domain.EthSpendLogEntry
import com.example.domain.IpAccountingAndReconciliationEngine
import com.example.domain.IpAssetCategory
import com.example.domain.IpCollateralPosition
import com.example.domain.LoanCurrency
import com.example.domain.MuseAuditTrailEntry
import com.example.domain.ReceiptVerificationInput
import com.example.domain.TxPipelineStage
import com.example.domain.TxStageOutcome
import com.example.domain.ValuationSource
import com.example.domain.VaultCollateralState
import com.example.util.DriveDocumentCategory
import com.example.util.DriveFilenameGuard
import com.example.util.EncryptedDriveItem
import com.example.util.Web3DAppUrlGuard
import com.example.wallet.BaseMainnetWalletActivator
import com.example.wallet.WalletActivationSession
import com.example.wallet.WalletActivationStatus
import com.example.wallet.WalletConnectionMode
import com.example.wallet.WalletManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.math.BigInteger
import java.nio.file.Files

/**
 * Comprehensive Phase 1-6 automated verification suite covering:
 * - Phase 1: Embedded Base Mainnet (Chain ID 8453) wallet activation, EIP-191 ownership/signing
 *   verification, exclusive chain ID enforcement, disconnect handling, zero private key exposure.
 * - Phase 2: Universal IP Registry accounting, category totals, owner-defined vs independent
 *   appraisals, non-destructive duplicate detection, music catalog accounting.
 * - Phase 3: Nexus Drive version history, path-traversal guards, wallet-linked authorization,
 *   HTTPS-only Web3 DApp URL guard & read-only EIP-1193 shim.
 * - Phase 4: IP Liquidator vault reconciliation, ownership vs collateral separation, orphan detection.
 * - Phase 5: 10-step Base Mainnet transaction execution pipeline, 0.05/0.10 ETH policy caps,
 *   explicit user authorization gate, strict receipt invariant.
 * - Phase 6: SHA-256 hash-chained audit trail integrity & tamper detection.
 */
class MainnetExecutionAndIpAccountingTest {

    // Test-only ephemeral key generated at runtime (never hardcoded production key)
    private fun createEphemeralWallet(): Pair<WalletManager, Pair<String, String>> {
        val manager = WalletManager("https://mainnet.base.org")
        val pair = manager.generateNewWallet()
        return manager to pair
    }

    // ==================== PHASE 1: WALLET ACTIVATION ====================

    @Test
    fun phase1_exclusiveMainnetChainIdEnforcement_onlyAllows8453() {
        assertTrue(BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(8453L).isSuccess)
        assertTrue(BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(1L).isFailure)
        assertTrue(BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(84532L).isFailure) // Base Sepolia
        assertTrue(BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(137L).isFailure)
        assertTrue(BaseMainnetWalletActivator.verifyExclusiveMainnetChainId(null).isFailure)
    }

    @Test
    fun phase1_addressValidation_checksumsAndRejectsInvalidOrZero() {
        val founder = BaseMainnetWalletActivator.normalizeAndChecksumAddress(
            AnikaConstants.FOUNDER_WALLET_ADDRESS.lowercase()
        )
        assertTrue(founder.isSuccess)
        assertEquals(42, founder.getOrThrow().length)
        assertTrue(BaseMainnetWalletActivator.normalizeAndChecksumAddress("0x0000000000000000000000000000000000000000").isFailure)
        assertTrue(BaseMainnetWalletActivator.normalizeAndChecksumAddress("not-an-address").isFailure)
        assertTrue(BaseMainnetWalletActivator.normalizeAndChecksumAddress("0x1234").isFailure)
    }

    @Test
    fun phase1_embeddedWalletOwnershipAndSigning_verifiesAndNeverExposesPrivateKey() {
        val (manager, generated) = createEphemeralWallet()
        val (address, secretHex) = generated

        val proofResult = BaseMainnetWalletActivator.verifyEmbeddedWalletOwnershipAndSigning(manager)
        assertTrue("Expected EIP-191 ownership proof to succeed", proofResult.isSuccess)
        val proof = proofResult.getOrThrow()
        assertTrue(proof.verified)
        assertEquals(8453L, proof.chainId)
        assertTrue(proof.recoveredAddress.equals(address, ignoreCase = true))
        // Private key must NEVER appear in proof object or challenge text
        assertFalse(proof.toString().contains(secretHex, ignoreCase = true))
        assertFalse(proof.challengeMessage.contains(secretHex, ignoreCase = true))
    }

    @Test
    fun phase1_externalWalletOwnershipProof_acceptsValidAndRejectsWrongSignerOrReplay() {
        val (ownerWallet, ownerPair) = createEphemeralWallet()
        val (attackerWallet, _) = createEphemeralWallet()
        val (challenge, nonce) = BaseMainnetWalletActivator.buildOwnershipChallenge(ownerPair.first)

        val validSig = ownerWallet.signCustomMessageEip191(challenge).getOrThrow().signatureHex
        val ok = BaseMainnetWalletActivator.verifyExternalWalletOwnershipProof(
            expectedAddress = ownerPair.first,
            challengeMessage = challenge,
            signatureHex = validSig,
            nonceHex = nonce
        )
        assertTrue(ok.isSuccess)

        // Wrong signer must be rejected
        val forgedSig = attackerWallet.signCustomMessageEip191(challenge).getOrThrow().signatureHex
        val rejectedSigner = BaseMainnetWalletActivator.verifyExternalWalletOwnershipProof(
            expectedAddress = ownerPair.first,
            challengeMessage = challenge,
            signatureHex = forgedSig,
            nonceHex = nonce
        )
        assertTrue(rejectedSigner.isFailure)

        // Nonce mismatch must be rejected
        val rejectedNonce = BaseMainnetWalletActivator.verifyExternalWalletOwnershipProof(
            expectedAddress = ownerPair.first,
            challengeMessage = challenge,
            signatureHex = validSig,
            nonceHex = "0xdeadbeefdeadbeefdeadbeefdeadbeef"
        )
        assertTrue(rejectedNonce.isFailure)
    }

    @Test
    fun phase1_disconnectWallet_clearsInMemorySignerAndBlocksSubsequentSigning() {
        val (manager, _) = createEphemeralWallet()
        assertTrue(manager.hasActiveSigner())
        assertNotNull(manager.getActiveAddress())

        manager.disconnectWallet()
        assertFalse(manager.hasActiveSigner())
        assertNull(manager.getActiveAddress())

        val ownershipAttempt = BaseMainnetWalletActivator.verifyEmbeddedWalletOwnershipAndSigning(manager)
        assertTrue(ownershipAttempt.isFailure)

        val signAttempt = manager.signEip155TransactionHex(
            toAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            valueWei = BigInteger.ZERO,
            dataHex = "0x",
            nonce = BigInteger.ZERO,
            gasPriceWei = BigInteger.valueOf(15_000_000L),
            gasLimit = BigInteger.valueOf(21_000L),
            chainId = 8453L,
            userAuthorized = true
        )
        assertTrue(signAttempt.isFailure)

        val disconnected = BaseMainnetWalletActivator.buildDisconnectedSession(hasStoredKeystoreKey = true)
        assertEquals(WalletActivationStatus.DISCONNECTED, disconnected.status)
        assertFalse(disconnected.isReadyForMainnetSigning)
        assertFalse(disconnected.hasUnlockedSigner)
    }

    @Test
    fun phase1_eip155Signing_requiresExplicitAuthAndChain8453() {
        val (manager, _) = createEphemeralWallet()
        val unauth = manager.signEip155TransactionHex(
            toAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            valueWei = BigInteger.ZERO,
            dataHex = "0x",
            nonce = BigInteger.ONE,
            gasPriceWei = BigInteger.valueOf(10_000_000L),
            gasLimit = BigInteger.valueOf(21_000L),
            chainId = 8453L,
            userAuthorized = false
        )
        assertTrue(unauth.isFailure)

        val wrongChain = manager.signEip155TransactionHex(
            toAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            valueWei = BigInteger.ZERO,
            dataHex = "0x",
            nonce = BigInteger.ONE,
            gasPriceWei = BigInteger.valueOf(10_000_000L),
            gasLimit = BigInteger.valueOf(21_000L),
            chainId = 84532L,
            userAuthorized = true
        )
        assertTrue(wrongChain.isFailure)

        val valid = manager.signEip155TransactionHex(
            toAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            valueWei = BigInteger.ZERO,
            dataHex = "0x",
            nonce = BigInteger.ONE,
            gasPriceWei = BigInteger.valueOf(10_000_000L),
            gasLimit = BigInteger.valueOf(21_000L),
            chainId = 8453L,
            userAuthorized = true
        )
        assertTrue(valid.isSuccess)
        assertTrue(valid.getOrThrow().startsWith("0x"))
    }

    @Test
    fun phase1_sessionEvaluation_flagsChainMismatchAndReadyState() {
        val base = WalletActivationSession(
            mode = WalletConnectionMode.EMBEDDED_KEYSTORE,
            address = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            checksumAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            hasStoredKeystoreKey = true,
            hasUnlockedSigner = true,
            signingCapabilityVerified = true,
            ownershipVerified = true,
            verifiedChainId = 8453L,
            chainIdVerified = true
        )
        val ready = BaseMainnetWalletActivator.evaluateSessionStatus(base)
        assertEquals(WalletActivationStatus.CONNECTED_VERIFIED, ready.status)
        assertTrue(ready.isReadyForMainnetSigning)

        val mismatch = BaseMainnetWalletActivator.evaluateSessionStatus(base.copy(verifiedChainId = 1L))
        assertEquals(WalletActivationStatus.CHAIN_MISMATCH, mismatch.status)
        assertFalse(mismatch.isReadyForMainnetSigning)
    }

    // ==================== PHASE 2 & 4: IP ACCOUNTING & VAULT RECONCILIATION ====================

    @Test
    fun phase2And4_ipAccounting_separatesValuations_detectsDuplicates_andReconcilesVault() {
        val song1RecordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "track-1", "Neon Base Highway")
        val audioHash1 = AnikaIpLiquidatorConnectorEngine.computeAudioHash("neon-base-1")
        val assets = listOf(
            AssetEntity(
                id = 1L,
                title = "Neon Base Highway",
                category = "Suno Music Master",
                valuationUsd = 50_000.0,
                tokenSymbol = "NBH",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 50.0,
                tokenValueUsd = 50_000.0,
                sha256Digest = "0x1111111111111111111111111111111111111111111111111111111111111111",
                isAnchored = true,
                anchorTxHash = "0x" + "a".repeat(64),
                receiptBlock = 22_000_100L,
                assetId = song1RecordId,
                confirmedBlockNumber = 22_000_100L,
                signerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS
            ),
            // Duplicate digest / title must NOT be silently dropped or merged
            AssetEntity(
                id = 2L,
                title = "Neon Base Highway",
                category = "Suno Music Master",
                valuationUsd = 50_000.0,
                tokenSymbol = "NBH",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 50.0,
                tokenValueUsd = 50_000.0,
                sha256Digest = "0x1111111111111111111111111111111111111111111111111111111111111111",
                isAnchored = false,
                assetId = song1RecordId
            ),
            AssetEntity(
                id = 3L,
                title = "Meta Muse Core AI Engine",
                category = "Technology & Software IP",
                valuationUsd = 250_000.0,
                tokenSymbol = "MUSE",
                tokenSupply = 10_000.0,
                tokenUnitPriceUsd = 25.0,
                tokenValueUsd = 250_000.0,
                sha256Digest = "0x2222222222222222222222222222222222222222222222222222222222222222",
                isAnchored = false,
                assetId = "0x" + "3".repeat(64)
            )
        )

        val appraisals = mapOf(
            1L to AppraisalAnnotation(
                assetId = 1L,
                source = ValuationSource.INDEPENDENT_APPRAISAL,
                independentAppraisalUsd = 18_500.0,
                appraiserName = "Independent Music Valuation LLC",
                appraisalDateIso = "2026-12-06"
            )
        )

        val orphanRecordId = "0x" + "9".repeat(64)
        val vaultPositions = listOf(
            IpCollateralPosition(
                recordId = song1RecordId,
                assetTitle = "Neon Base Highway",
                assetRowId = 1L,
                audioHash = audioHash1,
                ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                valuationWei = BigInteger.TEN.pow(18),
                valuationUsd = 18_500.0,
                loanDrawnUsd = 5_000.0,
                currency = LoanCurrency.USDC,
                isLocked = true
            ),
            IpCollateralPosition(
                recordId = orphanRecordId,
                assetTitle = "Unregistered Orphan Asset",
                assetRowId = 999L,
                audioHash = "0x" + "8".repeat(64),
                ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                valuationWei = BigInteger.TEN.pow(18),
                valuationUsd = 10_000.0,
                loanDrawnUsd = 2_000.0,
                currency = LoanCurrency.USDC,
                isLocked = true
            )
        )

        val report = IpAccountingAndReconciliationEngine.buildMasterReport(
            assets = assets,
            vaultPositions = vaultPositions,
            trackedTransactions = listOf(
                TrackedTransactionEntity(
                    id = 1L,
                    txHash = "0x" + "a".repeat(64),
                    targetAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                    status = "CONFIRMED",
                    receiptBlock = 22_000_100L
                )
            ),
            appraisals = appraisals,
            expectedOwnerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS
        )

        // Zero silent omission or merging
        assertEquals(3, report.totalAssets)
        assertEquals(3, report.records.size)

        // Owner-defined valuation strictly separated from independent appraisal
        assertEquals(350_000.0, report.totalOwnerDefinedUsd, 0.01)
        assertEquals(18_500.0, report.totalIndependentAppraisedUsd, 0.01)
        assertEquals(1, report.independentAppraisedAssetCount)

        val rec1 = report.records.first { it.rowId == 1L }
        assertEquals(ValuationSource.INDEPENDENT_APPRAISAL, rec1.valuationSource)
        assertEquals(50_000.0, rec1.ownerDefinedValuationUsd, 0.01)
        assertEquals(18_500.0, rec1.independentAppraisalUsd ?: 0.0, 0.01)
        // Collateral state separated from ownership
        assertEquals(AnikaConstants.FOUNDER_WALLET_ADDRESS, rec1.ownerWalletAddress)
        assertEquals(VaultCollateralState.ENCUMBERED_WITH_DEBT, rec1.collateralState)
        assertEquals(5_000.0, rec1.collateralDebtUsd, 0.01)

        val rec3 = report.records.first { it.rowId == 3L }
        assertEquals(IpAssetCategory.TECHNOLOGY_SOFTWARE, rec3.classifiedCategory)
        assertEquals(ValuationSource.OWNER_DEFINED, rec3.valuationSource)
        assertNull(rec3.independentAppraisalUsd)
        assertEquals(VaultCollateralState.UNENCUMBERED, rec3.collateralState)

        // Non-destructive duplicate detection
        assertTrue(report.duplicates.isNotEmpty())
        assertEquals(2, report.musicReport.registeredMusicAssetCount)
        assertTrue(report.musicReport.bundledPublicSunoCount >= 44)

        // Vault orphan detection & discrepancy flagging
        assertEquals(1, report.vaultReport.orphanVaultPositions.size)
        assertEquals(orphanRecordId, report.vaultReport.orphanVaultPositions.first().recordId)
        assertTrue(report.vaultReport.discrepancies.isNotEmpty())
        assertEquals(7_000.0, report.vaultReport.totalOutstandingDebtUsd, 0.01)
    }

    // ==================== PHASE 3: NEXUS DRIVE & WEB3 BROWSER GUARDS ====================

    @Test
    fun phase3_web3UrlGuard_blocksUnsafeSchemesAndPrivateHosts_allowsHttpsBase() {
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("https://basescan.org").isSuccess)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("https://base.org").isSuccess)

        assertTrue(Web3DAppUrlGuard.validateDAppUrl("javascript:alert(1)").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("data:text/html,<script>").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("file:///etc/passwd").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("http://basescan.org").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("https://127.0.0.1:8545").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("https://169.254.169.254/latest/meta-data").isFailure)
        assertTrue(Web3DAppUrlGuard.validateDAppUrl("https://192.168.1.1/admin").isFailure)

        // Read-only EIP-1193 shim binds Base 8453 (0x2105) and hides address when denied
        val deniedShim = Web3DAppUrlGuard.buildReadOnlyEip1193Shim(AnikaConstants.FOUNDER_WALLET_ADDRESS, false)
        assertTrue(deniedShim.contains("0x2105"))
        assertFalse(deniedShim.contains(AnikaConstants.FOUNDER_WALLET_ADDRESS))
    }

    @Test
    fun phase3_driveGuards_blockPathTraversal_trackVersions_andEnforceWalletOwner() {
        val tempDir: File = Files.createTempDirectory("anika_drive_test").toFile()
        try {
            assertTrue(DriveFilenameGuard.requireSafeConfinedFile(tempDir, "../../etc/passwd").isFailure)
            assertTrue(DriveFilenameGuard.requireSafeConfinedFile(tempDir, "../secret.enc").isFailure)
            assertTrue(DriveFilenameGuard.requireSafeConfinedFile(tempDir, "sub/file.enc").isFailure)
            assertTrue(DriveFilenameGuard.requireSafeConfinedFile(tempDir, "safe_deed_v1.enc").isSuccess)

            val docKey = DriveFilenameGuard.buildDocumentKey(DriveDocumentCategory.IP_DOCUMENT, "Catalog Deed")
            val v1 = EncryptedDriveItem(
                id = "doc_1",
                fileName = "doc_1.enc",
                title = "Catalog Deed",
                category = DriveDocumentCategory.IP_DOCUMENT,
                plaintextBytes = 128,
                sha256Plaintext = "0x" + "1".repeat(64),
                encryptedWithKeystore = true,
                createdAtMillis = 1000L,
                ownerWalletAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                version = 1,
                documentKey = docKey
            )
            assertEquals(2, DriveFilenameGuard.computeNextVersion(listOf(v1), docKey))
            assertEquals(3, DriveFilenameGuard.computeNextVersion(listOf(v1, v1.copy(id = "doc_2", version = 2)), docKey))

            assertTrue(DriveFilenameGuard.isWalletAuthorizedForDocument(v1, AnikaConstants.FOUNDER_WALLET_ADDRESS.lowercase()))
            assertFalse(DriveFilenameGuard.isWalletAuthorizedForDocument(v1, "0x1111111111111111111111111111111111111111"))
            assertFalse(DriveFilenameGuard.isWalletAuthorizedForDocument(v1, ""))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    // ==================== PHASE 5: 10-STEP MAINNET TX ENGINE ====================

    @Test
    fun phase5_policyBoundaries_enforce005PerTxAnd010Rolling24hDailyCap() {
        val now = 1_700_000_000_000L
        assertTrue(BaseMainnetTransactionEngine.evaluatePolicy(BigDecimal("0.05"), emptyList(), 8453L, now).allowed)
        assertFalse(BaseMainnetTransactionEngine.evaluatePolicy(BigDecimal("0.050001"), emptyList(), 8453L, now).allowed)
        assertFalse(BaseMainnetTransactionEngine.evaluatePolicy(BigDecimal("0.01"), emptyList(), 1L, now).allowed)

        val history = listOf(
            EthSpendLogEntry("0x" + "1".repeat(64), BigDecimal("0.04"), now - 3_600_000L, "CONFIRMED"),
            EthSpendLogEntry("0x" + "2".repeat(64), BigDecimal("0.04"), now - 7_200_000L, "PENDING"),
            // Reverted tx must NOT consume daily quota
            EthSpendLogEntry("0x" + "3".repeat(64), BigDecimal("0.05"), now - 1_000_000L, "REVERTED"),
            // Expired (>24h) tx must NOT consume daily quota
            EthSpendLogEntry("0x" + "4".repeat(64), BigDecimal("0.05"), now - 90_000_000L, "CONFIRMED")
        )
        assertEquals(0, BigDecimal("0.08").compareTo(BaseMainnetTransactionEngine.computeRolling24hSpendEth(history, now)))
        assertTrue(BaseMainnetTransactionEngine.evaluatePolicy(BigDecimal("0.02"), history, 8453L, now).allowed)
        assertFalse(BaseMainnetTransactionEngine.evaluatePolicy(BigDecimal("0.021"), history, 8453L, now).allowed)
    }

    @Test
    fun phase5_tenStepPipeline_andStrictReceiptInvariant() {
        val draft = BaseMainnetTransactionEngine.buildAndValidateDraft(
            fromAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            toAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            valueEthRaw = "0.01",
            calldataHexRaw = "0x",
            note = "Unit test pipeline",
            spendHistory = emptyList(),
            chainId = 8453L
        )
        // Cannot authorize before simulation succeeds
        assertTrue(BaseMainnetTransactionEngine.grantExplicitUserAuthorization(draft).isFailure)
        // Cannot sign before user authorization
        assertTrue(BaseMainnetTransactionEngine.recordSignedTransaction(draft, BigInteger.ONE, "0xdead").isFailure)

        val simulated = BaseMainnetTransactionEngine.applySimulationResult(
            state = draft,
            succeeded = true,
            endpointUsed = "https://mainnet.base.org",
            returnDataHex = "0x",
            estimatedGasUnits = 21_000L,
            gasPriceWei = BigInteger.valueOf(10_000_000L),
            estimatedFeeEth = BigDecimal("0.00000021"),
            failureReason = null
        )
        assertEquals(TxStageOutcome.AWAITING_AUTH, simulated.finalStatus)

        val authorized = BaseMainnetTransactionEngine.grantExplicitUserAuthorization(simulated).getOrThrow()
        assertTrue(authorized.userAuthorized)

        val signed = BaseMainnetTransactionEngine.recordSignedTransaction(authorized, BigInteger.valueOf(7), "0xabcdef").getOrThrow()
        val txHash = "0x" + "b".repeat(64)
        val broadcast = BaseMainnetTransactionEngine.recordBroadcastSubmitted(signed, txHash, "https://mainnet.base.org").getOrThrow()
        assertEquals(TxStageOutcome.PENDING_RECEIPT, broadcast.finalStatus)

        // Null receipt -> NEVER confirmed
        assertEquals(TxStageOutcome.PENDING_RECEIPT, BaseMainnetTransactionEngine.applyReceipt(broadcast, null).finalStatus)

        // Block 0 receipt -> NEVER confirmed
        val zeroBlock = BaseMainnetTransactionEngine.applyReceipt(
            broadcast,
            ReceiptVerificationInput(txHash, "0x1", blockNumber = 0L, gasUsed = 21_000L)
        )
        assertEquals(TxStageOutcome.PENDING_RECEIPT, zeroBlock.finalStatus)

        // Status 0x0 -> REVERTED
        val reverted = BaseMainnetTransactionEngine.applyReceipt(
            broadcast,
            ReceiptVerificationInput(txHash, "0x0", blockNumber = 22_000_123L, gasUsed = 21_000L)
        )
        assertEquals(TxStageOutcome.REVERTED, reverted.finalStatus)

        // Status 0x1 + valid block > 0 + valid hash -> CONFIRMED
        val confirmed = BaseMainnetTransactionEngine.applyReceipt(
            broadcast,
            ReceiptVerificationInput(txHash, "0x1", blockNumber = 22_000_124L, gasUsed = 21_000L, endpointUsed = "https://mainnet.base.org")
        )
        assertEquals(TxStageOutcome.CONFIRMED, confirmed.finalStatus)
        assertEquals(22_000_124L, confirmed.receiptBlockNumber)

        val recorded = BaseMainnetTransactionEngine.markLedgerRecorded(confirmed, "Row #42 persisted")
        assertTrue(recorded.ledgerRecorded)
        assertEquals(TxStageOutcome.PASSED, recorded.stages.first { it.stage == TxPipelineStage.RECORD_LEDGER }.outcome)
    }

    // ==================== PHASE 6: HASH-CHAINED AUDIT TRAIL ====================

    @Test
    fun phase6_sha256AuditChain_verifiesValidAndDetectsTampering() {
        val trail = mutableListOf<MuseAuditTrailEntry>()
        val e1 = BaseMainnetTransactionEngine.appendChainedAuditEntry(trail, "WALLET_CONNECT", "IMPLEMENTED", "Connected Base 8453", 1000L)
        trail.add(0, e1)
        val e2 = BaseMainnetTransactionEngine.appendChainedAuditEntry(trail, "IP_AUDIT", "IMPLEMENTED", "Audited 44 tracks", 2000L)
        trail.add(0, e2)
        val e3 = BaseMainnetTransactionEngine.appendChainedAuditEntry(trail, "TX_SIM", "SIMULATED", "Gas 21000", 3000L)
        trail.add(0, e3)

        assertTrue(BaseMainnetTransactionEngine.verifyAuditChain(trail))
        assertNotEquals(e1.entryHash, e2.entryHash)
        assertEquals(e1.entryHash, e2.previousHash)

        // Tamper middle entry summary -> chain MUST fail verification
        val tampered = trail.map { if (it.sequence == 2) it.copy(summary = "Altered record") else it }
        assertFalse(BaseMainnetTransactionEngine.verifyAuditChain(tampered))
    }
}
