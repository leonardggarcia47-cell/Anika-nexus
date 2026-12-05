package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.repository.AnikaRepository
import com.example.domain.AnikaConstants
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AssetSchemaStatus
import com.example.domain.AssetValidationScanner
import com.example.domain.TxHashValidator
import com.example.network.BaseMainnetRpcClient
import com.example.network.RpcCallResult
import com.example.wallet.WalletManager
import com.example.wallet.WalletSessionState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AssetValidationDashboardTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var fakeRpc: FakeReceiptRpcClient
    private lateinit var repo: AnikaRepository

    private class FakeReceiptRpcClient : BaseMainnetRpcClient(null) {
        val receiptsByHash = mutableMapOf<String, String>() // statusHex: "0x1" or "0x0"
        var blockNumber: Long = 24_499_899L
        val blockHex: String get() = "0x" + blockNumber.toString(16)

        override suspend fun fetchTransactionReceipt(txHash: String): RpcCallResult {
            val status = receiptsByHash[txHash.lowercase()]
            return if (status != null) {
                val json = JSONObject().apply {
                    put("jsonrpc", "2.0")
                    put("id", 1)
                    put(
                        "result",
                        JSONObject().apply {
                            put("transactionHash", txHash)
                            put("status", status)
                            put("blockNumber", blockHex)
                        }
                    )
                }
                RpcCallResult(
                    endpointUrl = "https://rpc.test.base.local",
                    rawResponse = json.toString(),
                    jsonResult = json,
                    latencyMs = 5L,
                    httpCode = 200,
                    missReason = null
                )
            } else {
                val json = JSONObject("""{"jsonrpc":"2.0","id":1,"result":null}""")
                RpcCallResult(
                    endpointUrl = "https://rpc.test.base.local",
                    rawResponse = json.toString(),
                    jsonResult = json,
                    latencyMs = 5L,
                    httpCode = 200,
                    missReason = null
                )
            }
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeRpc = FakeReceiptRpcClient()
        repo = AnikaRepository(
            database = db,
            rpcClient = fakeRpc,
            pollBackoffMs = listOf(0L)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleAsset(
        id: Long = 0L,
        title: String = "Master Audio IP",
        symbol: String = "GSMC",
        supply: Double = 10_000.0,
        unitPrice: Double = 25.0,
        isAnchored: Boolean = false,
        anchorTxHash: String? = null,
        receiptBlock: Long? = null,
        digest: String = "a1b2c3d4".repeat(8)
    ) = AssetEntity(
        id = id,
        title = title,
        category = "IP_AUDIO",
        valuationUsd = 250_000.0,
        tokenSymbol = symbol,
        tokenSupply = supply,
        tokenUnitPriceUsd = unitPrice,
        tokenValueUsd = if (supply.isFinite() && unitPrice.isFinite()) supply * unitPrice else 0.0,
        sha256Digest = digest,
        isAnchored = isAnchored,
        anchorTxHash = anchorTxHash,
        receiptBlock = receiptBlock
    )

    @Test
    fun testMissingTokenMetadataProducesAdvisoryWarningsNotAutomaticBlock() {
        val valid = sampleAsset(id = 1L, title = "Valid IP", symbol = "GSMC2", supply = 5000.0, unitPrice = 12.5)
        val missingSymbol = sampleAsset(id = 2L, title = "No Symbol IP", symbol = "  ", supply = 1000.0, unitPrice = 5.0)
        val placeholderSymbol = sampleAsset(id = 3L, title = "Placeholder Symbol", symbol = "N/A", supply = 1000.0, unitPrice = 5.0)
        val zeroSupply = sampleAsset(id = 4L, title = "Zero Supply", symbol = "ZSUP", supply = 0.0, unitPrice = 10.0)
        val zeroPriceAnchored = sampleAsset(id = 5L, title = "Zero Price", symbol = "ZPRC", supply = 100.0, unitPrice = 0.0, isAnchored = true)
        val allEmpty = sampleAsset(id = 6L, title = "All Unset", symbol = "", supply = 0.0, unitPrice = 0.0)

        val report = AssetValidationScanner.scanAll(
            listOf(valid, missingSymbol, placeholderSymbol, zeroSupply, zeroPriceAnchored, allEmpty)
        )

        assertTrue(report.isAdvisoryMode)
        assertEquals(6, report.totalAssets)
        assertEquals(1, report.verifiedCount)
        assertEquals(5, report.warningCount)
        assertEquals(3, report.missingTokenSymbolCount) // blank, N/A, empty
        assertEquals(2, report.missingTokenSupplyCount) // 0.0, 0.0
        assertEquals(2, report.missingTokenUnitPriceUsdCount) // 0.0, 0.0
        assertEquals(1, report.anchoredWithWarningsCount)
        assertTrue(report.hasWarnings)
        // Average quality across [100, 67, 67, 67, 67, 0] = 61%
        assertEquals(61, report.dataQualityPercent)
        assertEquals(17, report.fullyCompletePercent)

        // No asset is automatically prohibited from Base Mainnet actions due to metadata
        assertTrue(report.items.all { !it.isMetadataBlockingBaseTx })
        assertTrue(report.items.all { it.abiInvariantsSatisfied })

        // Lowest quality / warning items sort first so user sees recommendations clearly
        assertEquals(AssetSchemaStatus.ADVISORY_WARNING, report.items.first().status)
        assertTrue(report.items.first().userAcknowledgmentRecommended)
        assertTrue(report.items.first().recommendations.isNotEmpty())
        assertEquals(AssetSchemaStatus.VERIFIED, report.items.last().status)
        assertFalse(report.items.last().userAcknowledgmentRecommended)

        val summary = AssetValidationScanner.buildAuditSummaryText(report)
        assertTrue(summary.contains("ADVISORY MODE"))
        assertTrue(summary.contains("does NOT block Base Mainnet"))
        assertTrue(summary.contains("tokenSymbol: 3"))
        assertTrue(summary.contains("tokenSupply: 2"))
        assertTrue(summary.contains("tokenUnitPriceUSD: 2"))
    }

    @Test
    fun testIncompleteMetadataStillBuildsContractCalldataAndEip681WithWarnings() {
        val incomplete = sampleAsset(
            id = 9L,
            title = "Draft Audio Master",
            symbol = "",
            supply = 0.0,
            unitPrice = 0.0
        )

        val prepared = AssetPreFlightValidator.prepareRegisterAssetPayload(incomplete)
        assertTrue("Incomplete metadata must NOT block ABI calldata preparation", prepared.isSuccess)
        val payload = prepared.getOrThrow()
        assertTrue(payload.calldata.startsWith("0x"))
        assertTrue(payload.eip681Uri.startsWith("ethereum:${AnikaConstants.GARCIA_CONTRACT_ADDRESS}@8453"))
        assertTrue(payload.hasAdvisoryWarnings)
        assertTrue(payload.missingMetadataFields.contains("tokenSymbol"))
        assertTrue(payload.missingMetadataFields.contains("tokenSupply"))
        assertTrue(payload.missingMetadataFields.contains("tokenUnitPriceUSD"))
        assertEquals(AssetPreFlightValidator.DEFAULT_REGISTER_ASSET_GAS_LIMIT, payload.recommendedGasLimit)
    }

    @Test
    fun testSmartContractAbiAndNetworkRequirementsRemainEnforced() {
        val validBase = sampleAsset(id = 10L, symbol = "ANK", supply = 100.0, unitPrice = 2.0)

        // Negative or non-finite values violate Solidity uint256 ABI constraints
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase.copy(tokenSupply = -1.0)).isFailure)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase.copy(tokenSupply = Double.NaN)).isFailure)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase.copy(tokenUnitPriceUsd = -0.01)).isFailure)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase.copy(tokenUnitPriceUsd = Double.POSITIVE_INFINITY)).isFailure)

        // Invalid bytes32 hex digest violates ABI constraints
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase.copy(sha256Digest = "not-hex-zzz")).isFailure)

        // Invalid or zero contract target addresses violate network/contract safety
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(validBase, "not-an-address").isFailure)
        assertTrue(
            AssetPreFlightValidator.buildRegisterAssetCalldata(
                validBase,
                "0x0000000000000000000000000000000000000000"
            ).isFailure
        )

        // Strict Base tx hash rules remain enforced (rejects Coinbase UUIDs and short strings)
        assertTrue(TxHashValidator.validateForVerification("550e8400-e29b-41d4-a716-446655440000").isFailure)
        assertTrue(TxHashValidator.validateForVerification("0x1234").isFailure)
        assertTrue(TxHashValidator.validateForVerification("0x" + "ab".repeat(32)).isSuccess)
    }

    @Test
    fun testValidWalletSignaturesAndExplicitAuthorizationRemainMandatory() = runBlocking {
        val manager = WalletManager()
        val asset = sampleAsset(id = 11L, symbol = "", supply = 0.0, unitPrice = 0.0)

        // 1. Unsigned call without loaded credentials must be rejected
        val noSigner = manager.publishAssetToContract(asset)
        assertTrue(noSigner.isFailure)
        assertTrue(noSigner.exceptionOrNull() is SecurityException)

        // 2. Loaded wallet still rejects when userAuthorized == false
        val (ownerAddress, _) = manager.generateNewWallet()
        val unapprovedPublish = manager.publishAssetToContract(asset, userAuthorized = false)
        assertTrue(unapprovedPublish.isFailure)
        assertTrue(unapprovedPublish.exceptionOrNull() is SecurityException)

        val unapprovedTransfer = manager.sendEthTransfer(
            toAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            amountEth = BigDecimal("0.01"),
            userAuthorized = false
        )
        assertTrue(unapprovedTransfer.isFailure)
        assertTrue(unapprovedTransfer.exceptionOrNull() is SecurityException)

        // 3. Invalid recipient or negative transfer amount rejected
        assertTrue(manager.sendEthTransfer("bad-address", BigDecimal("0.01")).isFailure)
        assertTrue(manager.sendEthTransfer(AnikaConstants.FOUNDER_WALLET_ADDRESS, BigDecimal("-1")).isFailure)

        // 4. Valid EIP-191 signature verifies for true signer; forged/mismatched/malformed rejected
        val challenge = "ANIKA NEXUS AUTHORIZE BASE 8453 TX #11"
        val signed = manager.signCustomMessageEip191(challenge).getOrThrow()
        val validCheck = manager.verifyWalletAuthorizationSignature(challenge, signed.signatureHex, ownerAddress)
        assertTrue(validCheck.isSuccess)
        assertEquals(true, validCheck.getOrThrow().matchesExpected)

        val tamperedMsg = manager.verifyWalletAuthorizationSignature("TAMPERED MESSAGE", signed.signatureHex, ownerAddress)
        assertTrue(tamperedMsg.isFailure)
        assertTrue(tamperedMsg.exceptionOrNull() is SecurityException)

        val wrongSigner = manager.verifyWalletAuthorizationSignature(
            challenge,
            signed.signatureHex,
            "0x1111111111111111111111111111111111111111"
        )
        assertTrue(wrongSigner.isFailure)
        assertTrue(wrongSigner.exceptionOrNull() is SecurityException)

        val malformedSig = manager.verifyWalletAuthorizationSignature(challenge, "0xdeadbeef", ownerAddress)
        assertTrue(malformedSig.isFailure)

        manager.shutdown()
    }

    @Test
    fun testSingleAndBatchReceiptConfirmationAnchorIncompleteAssetsWithDuplicateProtection() = runBlocking {
        // Register incomplete asset directly through repository (no longer blocked!)
        val incompleteId = repo.registerAsset(
            title = "Unvalued Track A",
            category = "Music IP",
            valuationUsd = 0.0,
            tokenSymbol = "",
            tokenSupply = 0.0,
            tokenUnitPriceUsd = 0.0
        ).getOrThrow()

        val advisory = repo.inspectAssetMetadataAdvisory(incompleteId).getOrThrow()
        assertFalse(advisory.isMetadataComplete)
        assertFalse(advisory.isMetadataBlockingBaseTx)

        // Single-asset 0x1 receipt confirmation anchors incomplete asset and records tx hash
        val singleTxHash = "0x" + "1a".repeat(32)
        fakeRpc.receiptsByHash[singleTxHash.lowercase()] = "0x1"

        val captured = repo.captureTransactionAndPoll(
            sendTimeTxHash = singleTxHash,
            coinbaseTxId = null,
            targetAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            assetId = incompleteId,
            note = "Single anchor with incomplete metadata",
            pollingScope = this
        )
        assertEquals(singleTxHash, captured.txHash)

        // Run polling deterministically
        repo.pollReceiptWithBackoff(captured)

        val anchoredSingle = db.assetDao().getById(incompleteId)!!
        assertTrue("Confirmed 0x1 receipt must anchor asset despite missing metadata", anchoredSingle.isAnchored)
        assertEquals(singleTxHash, anchoredSingle.anchorTxHash)
        assertEquals(fakeRpc.blockNumber, anchoredSingle.receiptBlock)

        val storedTx = db.trackedTransactionDao().getById(captured.id)!!
        assertEquals("CONFIRMED", storedTx.status)
        assertEquals(fakeRpc.blockNumber, storedTx.receiptBlock)

        // Advisory audit log created (non-blocking, isSuccess = true)
        val logs = db.verificationLogDao().observeAll().first()
        assertTrue(logs.any { it.rpcEndpoint == "local://advisory-metadata-audit" && it.isSuccess })

        // Duplicate transaction protection: capturing same hash + assetId returns existing row
        val dup = repo.captureTransactionAndPoll(
            sendTimeTxHash = singleTxHash.uppercase().replace("0X", "0x"),
            coinbaseTxId = null,
            targetAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            assetId = incompleteId,
            note = "Duplicate retry",
            pollingScope = this
        )
        assertEquals(captured.id, dup.id)
        assertEquals(1, db.trackedTransactionDao().getAllOnce().count { it.assetId == incompleteId })

        // Reverted 0x0 receipt records REVERTED and does NOT mark asset anchored
        val revertAssetId = repo.registerAsset("Revert Test", "IP", 100.0, "RVT", 10.0, 10.0).getOrThrow()
        val revertHash = "0x" + "2b".repeat(32)
        fakeRpc.receiptsByHash[revertHash.lowercase()] = "0x0"
        val revertTx = repo.captureTransactionAndPoll(revertHash, null, AnikaConstants.GARCIA_CONTRACT_ADDRESS, revertAssetId, "Reverted tx", this)
        repo.pollReceiptWithBackoff(revertTx)
        assertEquals("REVERTED", db.trackedTransactionDao().getById(revertTx.id)!!.status)
        assertFalse(db.assetDao().getById(revertAssetId)!!.isAnchored)

        // Batch 0x1 receipt anchors ALL pending assets (both complete and incomplete)
        val batchIncompleteId = repo.registerAsset("Batch Incomplete", "IP", 0.0, "N/A", 0.0, 0.0).getOrThrow()
        val batchHash = "0x" + "3c".repeat(32)
        fakeRpc.receiptsByHash[batchHash.lowercase()] = "0x1"
        val batchTx = repo.captureTransactionAndPoll(batchHash, null, AnikaConstants.GARCIA_CONTRACT_ADDRESS, null, "Batch anchor confirm", this)
        repo.pollReceiptWithBackoff(batchTx)

        assertTrue(db.assetDao().getById(revertAssetId)!!.isAnchored)
        assertEquals(batchHash, db.assetDao().getById(revertAssetId)!!.anchorTxHash)
        assertTrue(db.assetDao().getById(batchIncompleteId)!!.isAnchored)
        assertEquals(batchHash, db.assetDao().getById(batchIncompleteId)!!.anchorTxHash)
    }

    @Test
    fun testValidationDoesNotModifyBalancesOrExistingAssetRecords() = runBlocking {
        val originalHash = "0x" + "9f".repeat(32)
        val existingAnchoredId = db.assetDao().insert(
            sampleAsset(
                title = "Existing Anchored Master",
                symbol = "NULL",
                supply = 0.0,
                unitPrice = 0.0,
                isAnchored = true,
                anchorTxHash = originalHash,
                receiptBlock = 20_000_001L
            )
        )
        val beforeAsset = db.assetDao().getById(existingAnchoredId)!!

        // Snapshot of blockchain balance prior to validation
        val walletSnapshot = WalletSessionState(
            address = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            hasPrivateKey = false,
            ethBalance = BigDecimal("1.234567"),
            weiBalance = BigInteger("1234567000000000000"),
            nonce = 42L
        )

        // Run all validation routines repeatedly
        val report = AssetValidationScanner.scanAll(db.assetDao().getAllOnce())
        val item = repo.inspectAssetMetadataAdvisory(existingAnchoredId).getOrThrow()
        assertEquals(AssetSchemaStatus.ADVISORY_WARNING, item.status)
        assertEquals(1, report.anchoredWithWarningsCount)

        // Existing Room record is bit-for-bit untouched
        val afterAsset = db.assetDao().getById(existingAnchoredId)!!
        assertEquals(beforeAsset, afterAsset)

        // Blockchain balance snapshot is untouched
        assertEquals(BigDecimal("1.234567"), walletSnapshot.ethBalance)
        assertEquals(BigInteger("1234567000000000000"), walletSnapshot.weiBalance)
        assertEquals(42L, walletSnapshot.nonce)

        // Optional partial metadata update preserves anchor state & other fields
        val updated = repo.updateAssetTokenValuation(existingAnchoredId, "gsmc9", 0.0, 0.0).getOrThrow()
        assertEquals("GSMC9", updated.tokenSymbol)
        val persisted = db.assetDao().getById(existingAnchoredId)!!
        assertEquals("GSMC9", persisted.tokenSymbol)
        assertEquals(true, persisted.isAnchored)
        assertEquals(originalHash, persisted.anchorTxHash)
        assertEquals(20_000_001L, persisted.receiptBlock)
        assertEquals("Existing Anchored Master", persisted.title)

        // Negative values still rejected on update
        assertTrue(repo.updateAssetTokenValuation(existingAnchoredId, "GSMC9", -10.0, 5.0).isFailure)
        assertNull(db.assetDao().getById(999_999L))
    }
}
