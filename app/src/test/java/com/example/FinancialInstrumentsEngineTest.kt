package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.FinancialInstrumentRepository
import com.example.domain.BaseSettlementContracts
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.LegalClassification
import com.example.domain.TransferActionType
import com.example.domain.UniversalVaultType
import com.example.domain.WithdrawalDestinationType
import com.example.domain.WithdrawalStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinancialInstrumentsEngineTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: FinancialInstrumentRepository

    private val validRecipient = "0x1111111111111111111111111111111111111111"
    private val validTxHash = "0x" + "a1b2c3d4".repeat(8)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FinancialInstrumentRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testUccComplianceClassificationsAndTokenDisclaimer() {
        val now = 1_750_000_000_000L
        val maturity = now + 90L * 86_400_000L

        // 1. Valid traditional Promissory Note -> UCC Art. 3 Candidate
        val validNote = FinancialInstrumentEngine.evaluateUccCompliance(
            family = InstrumentFamily.PROMISSORY_NOTE,
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Partner LLC",
            draweeName = "",
            principalCents = 1_000_000L,
            currency = "USD",
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            maturityDateMs = maturity,
            issueDateMs = now,
            hasESignature = true,
            collateralRefId = "",
            collateralValueCents = 0L,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            kycAmlVerified = true,
            hasBaseTokenRepresentation = true
        )
        assertEquals(LegalClassification.UCC_ART3_NEGOTIABLE_CANDIDATE, validNote.classification)
        assertTrue(validNote.isReadyForIssuance)
        assertTrue(validNote.tokenVsLegalClaimNotice.contains("does NOT automatically create a legally negotiable instrument"))
        assertTrue(validNote.warnings.any { it.contains("Base token link") })

        // 2. Conditional Promissory Note -> Non-Negotiable Claim
        val conditionalNote = FinancialInstrumentEngine.evaluateUccCompliance(
            family = InstrumentFamily.PROMISSORY_NOTE,
            marketDivision = InstrumentMarketDivision.THIRD_PARTY_EXTERNAL,
            issuerName = "Vendor Corp",
            issuerVerified = true,
            payeeName = "ANIKA INC",
            draweeName = "",
            principalCents = 500_000L,
            currency = "USD",
            isUnconditional = false,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            maturityDateMs = maturity,
            issueDateMs = now,
            hasESignature = true,
            collateralRefId = "",
            collateralValueCents = 0L,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            kycAmlVerified = false,
            hasBaseTokenRepresentation = false
        )
        assertEquals(LegalClassification.NON_NEGOTIABLE_CONTRACT_CLAIM, conditionalNote.classification)

        // 3. Royalty & Revenue Participation Certificates -> SECURITY_COUNSEL_REVIEW_REQUIRED
        val royalty = FinancialInstrumentEngine.evaluateUccCompliance(
            family = InstrumentFamily.ANIKA_ROYALTY_CERTIFICATE,
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Holder A",
            draweeName = "",
            principalCents = 2_500_000L,
            currency = "USD",
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            maturityDateMs = maturity,
            issueDateMs = now,
            hasESignature = true,
            collateralRefId = "",
            collateralValueCents = 0L,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            kycAmlVerified = true,
            hasBaseTokenRepresentation = false
        )
        assertEquals(LegalClassification.SECURITY_COUNSEL_REVIEW_REQUIRED, royalty.classification)

        // 4. ANIKA proprietary CD triggers UCC § 3-104(j) bank warning and is not auto-classified negotiable
        val proprietaryCd = FinancialInstrumentEngine.evaluateUccCompliance(
            family = InstrumentFamily.CERTIFICATE_OF_DEPOSIT,
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Holder B",
            draweeName = "",
            principalCents = 1_000_000L,
            currency = "USD",
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            maturityDateMs = maturity,
            issueDateMs = now,
            hasESignature = true,
            collateralRefId = "",
            collateralValueCents = 0L,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            kycAmlVerified = true,
            hasBaseTokenRepresentation = false
        )
        assertEquals(LegalClassification.NON_NEGOTIABLE_CONTRACT_CLAIM, proprietaryCd.classification)
        assertTrue(proprietaryCd.warnings.any { it.contains("3-104(j)") })
    }

    @Test
    fun testDuplicateFingerprintAndDoublePledgePrevention() = runBlocking {
        val maturity = System.currentTimeMillis() + 60L * 86_400_000L
        val first = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            family = InstrumentFamily.ANIKA_ASSET_BACKED_NOTE,
            title = "Series A Secured Note",
            principalCents = 10_000_000L, // $100,000
            interestRateBps = 500,
            currency = "USD",
            paymentTerms = "At maturity",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Counterparty One",
            draweeName = "",
            externalReference = "SER-A-001",
            invoiceRef = "",
            collateralRefId = "COL-MASTER-01",
            collateralDescription = "Master catalog lien",
            collateralValueCents = 5_000_000L, // $50,000
            pledgeCollateralNow = true,
            hasSecurityAgreement = true,
            hasUcc1FilingRef = false,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Leonard Garcia",
            kycAmlVerified = true,
            maturityDateMs = maturity,
            notes = ""
        )
        assertTrue(first.isSuccess)
        val firstEntity = first.getOrThrow()

        // Duplicate fingerprint must fail
        val dup = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            family = InstrumentFamily.ANIKA_ASSET_BACKED_NOTE,
            title = "Duplicate Attempt",
            principalCents = 10_000_000L,
            interestRateBps = 500,
            currency = "USD",
            paymentTerms = "At maturity",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Counterparty One",
            draweeName = "",
            externalReference = "SER-A-001",
            invoiceRef = "",
            collateralRefId = "",
            collateralDescription = "",
            collateralValueCents = 0L,
            pledgeCollateralNow = false,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Leonard Garcia",
            kycAmlVerified = true,
            maturityDateMs = maturity,
            notes = ""
        )
        assertTrue(dup.isFailure)
        assertTrue(dup.exceptionOrNull()?.message?.contains("Duplicate instrument blocked") == true)

        // Different instrument trying to double-pledge COL-MASTER-01 must fail
        val doublePledge = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            family = InstrumentFamily.PROMISSORY_NOTE,
            title = "Second Note Same Collateral",
            principalCents = 2_000_000L,
            interestRateBps = 400,
            currency = "USD",
            paymentTerms = "At maturity",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Counterparty Two",
            draweeName = "",
            externalReference = "SER-B-002",
            invoiceRef = "",
            collateralRefId = "COL-MASTER-01",
            collateralDescription = "Same lien",
            collateralValueCents = 5_000_000L,
            pledgeCollateralNow = true,
            hasSecurityAgreement = true,
            hasUcc1FilingRef = false,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Leonard Garcia",
            kycAmlVerified = true,
            maturityDateMs = maturity,
            notes = ""
        )
        assertTrue(doublePledge.isFailure)
        assertTrue(doublePledge.exceptionOrNull()?.message?.contains("Double-pledging blocked") == true)

        // Explicit authorized collateral release allows re-pledge
        val released = repo.releaseCollateralAuthorized(
            instrumentId = firstEntity.instrumentId,
            approverName = "Leonard Garcia",
            rationale = "Approved substitution of secured collateral package"
        )
        assertTrue(released.isSuccess)
        assertFalse(released.getOrThrow().isCollateralPledged)

        val repledge = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            family = InstrumentFamily.PROMISSORY_NOTE,
            title = "Second Note After Release",
            principalCents = 2_000_000L,
            interestRateBps = 400,
            currency = "USD",
            paymentTerms = "At maturity",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Counterparty Two",
            draweeName = "",
            externalReference = "SER-B-002",
            invoiceRef = "",
            collateralRefId = "COL-MASTER-01",
            collateralDescription = "Re-pledged cleanly",
            collateralValueCents = 5_000_000L,
            pledgeCollateralNow = true,
            hasSecurityAgreement = true,
            hasUcc1FilingRef = false,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Leonard Garcia",
            kycAmlVerified = true,
            maturityDateMs = maturity,
            notes = ""
        )
        assertTrue(repledge.isSuccess)
    }

    @Test
    fun testServicingActual365IntegerCentMath() {
        val issue = 1_700_000_000_000L
        val maturity = issue + 365L * 86_400_000L
        // $10,000.00 (1_000_000 cents) at 10.00% APR (1000 bps) for 365 days = $1,000.00 (100_000 cents)
        val sched = FinancialInstrumentEngine.calculateServicing(
            principalCents = 1_000_000L,
            paidPrincipalCents = 0L,
            interestRateBps = 1000,
            issueDateMs = issue,
            maturityDateMs = maturity,
            asOfMs = maturity
        )
        assertEquals(1_000_000L, sched.remainingPrincipalCents)
        assertEquals(100_000L, sched.accruedInterestCents)
        assertEquals(1_100_000L, sched.totalPayoffCents)
        assertFalse(sched.isPastDue)
    }

    @Test
    fun testFullLifecycleEndorsementPaymentAndNineBucketIsolation() = runBlocking {
        repo.ensureDefaultVaultsInitialized()

        // Seed $500,000 paper IP asset and $12,000 realized finance entry
        db.assetDao().insert(
            AssetEntity(
                title = "Master Recording IP",
                category = "Audio",
                valuationUsd = 500_000.0,
                tokenSymbol = "GSMC",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 500.0,
                tokenValueUsd = 500_000.0,
                sha256Digest = "abc123"
            )
        )
        db.financeLedgerDao().insert(
            FinanceLedgerEntryEntity(
                entryType = "REVENUE",
                accountCode = "4000",
                accountName = "Operating Revenue",
                department = "Studio",
                counterparty = "Distributor",
                amountUsd = 12_000.0,
                status = "POSTED"
            )
        )

        val maturity = System.currentTimeMillis() + 90L * 86_400_000L
        val created = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.THIRD_PARTY_EXTERNAL,
            family = InstrumentFamily.BILL_OF_EXCHANGE,
            title = "Export Bill #42",
            principalCents = 10_000_000L, // $100,000 face value
            interestRateBps = 0,
            currency = "USD",
            paymentTerms = "Payable 90 days",
            issuerName = "Global Exporter Ltd",
            issuerVerified = true,
            payeeName = "ANIKA INC",
            draweeName = "Pacific Bank NA",
            externalReference = "BOE-42",
            invoiceRef = "INV-2026-42",
            collateralRefId = "COL-42",
            collateralDescription = "Warehouse receipt",
            collateralValueCents = 5_000_000L, // $50,000 locked collateral
            pledgeCollateralNow = true,
            hasSecurityAgreement = true,
            hasUcc1FilingRef = true,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Exporter Director",
            kycAmlVerified = true,
            maturityDateMs = maturity,
            notes = ""
        ).getOrThrow()

        assertTrue(repo.advanceLifecycle(created.instrumentId, InstrumentLifecycleState.VALIDATED, "Leonard Garcia").isSuccess)
        assertTrue(repo.advanceLifecycle(created.instrumentId, InstrumentLifecycleState.REGISTERED, "Leonard Garcia").isSuccess)
        assertTrue(repo.advanceLifecycle(created.instrumentId, InstrumentLifecycleState.ISSUED, "Leonard Garcia").isSuccess)

        // Check 9-bucket isolation BEFORE any cleared cash deposit:
        // $100k face value + $500k paper IP + $50k locked collateral MUST yield $0.00 withdrawable cash!
        val beforeCash = FinancialInstrumentEngine.computeNineBucketBalances(
            vaults = repo.vaults.first(),
            instruments = repo.instruments.first(),
            financeEntries = repo.financeLedgerEntries.first(),
            ipAssets = repo.ipAssets.first()
        )
        assertEquals(0L, beforeCash.withdrawableBalanceCents)
        assertEquals(0L, beforeCash.actualLiquidFundsCents)
        assertEquals(10_000_000L, beforeCash.instrumentFaceValueCents)
        assertEquals(5_000_000L, beforeCash.pledgedCollateralCents)
        assertEquals(50_000_000L, beforeCash.paperAssetValuationCents)
        assertEquals(1_200_000L, beforeCash.realizedOperatingCashCents)

        // Record drawee acceptance + special endorsement
        assertTrue(
            repo.recordTransferOrEndorsement(
                instrumentId = created.instrumentId,
                actionType = TransferActionType.ACCEPTANCE_DRAWEE,
                toParty = "Pacific Bank NA",
                endorsementText = "Accepted unconditionally",
                signerName = "Bank Officer"
            ).isSuccess
        )
        assertTrue(
            repo.recordTransferOrEndorsement(
                instrumentId = created.instrumentId,
                actionType = TransferActionType.ENDORSEMENT_SPECIAL,
                toParty = "ANIKA Treasury",
                endorsementText = "Pay to the order of ANIKA Treasury",
                signerName = "Leonard Garcia"
            ).isSuccess
        )

        // Record cleared $25,000 payment credited to Settlement Vault
        val paid = repo.recordInstrumentPayment(
            instrumentId = created.instrumentId,
            amountCents = 2_500_000L,
            receiptReference = "WIRE-9981",
            creditToVault = UniversalVaultType.SETTLEMENT_VAULT
        ).getOrThrow()
        assertEquals(2_500_000L, paid.paidPrincipalCents)
        assertEquals(InstrumentLifecycleState.SERVICING.name, paid.lifecycleState)

        val afterPay = FinancialInstrumentEngine.computeNineBucketBalances(
            vaults = repo.vaults.first(),
            instruments = repo.instruments.first(),
            financeEntries = repo.financeLedgerEntries.first(),
            ipAssets = repo.ipAssets.first()
        )
        assertEquals(2_500_000L, afterPay.withdrawableBalanceCents)
        assertEquals(7_500_000L, afterPay.outstandingObligationsCents)

        // Verify SHA-256 hash-chained audit trail integrity
        val (chainValid, count) = repo.verifyAuditChainIntegrity()
        assertTrue("Hash-chained audit log must validate", chainValid)
        assertTrue(count >= 6)
    }

    @Test
    fun testEightGateWithdrawalReservationRollbackInternalAndBaseUsdcReceipt() = runBlocking {
        repo.ensureDefaultVaultsInitialized()

        // 1. Reject withdrawal from non-liquid vault
        val nonLiquid = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.COLLATERAL_VAULT,
            destinationType = WithdrawalDestinationType.BASE_USDC_EXTERNAL,
            destinationVaultType = null,
            destinationAddress = validRecipient,
            assetSymbol = "USDC",
            amountCents = 10_000L,
            idempotencyKey = "NONCE-COLLAT-01"
        )
        assertTrue(nonLiquid.isFailure)

        // Deposit $500.00 (50_000 cents) cleared into Settlement Vault
        assertTrue(
            repo.recordVerifiedVaultDeposit(
                vaultType = UniversalVaultType.SETTLEMENT_VAULT,
                bucket = "AVAILABLE",
                amountCents = 50_000L,
                receiptReference = "ACH-CLEAR-100",
                memo = "Initial cleared funding"
            ).isSuccess
        )

        // 2. Reject invalid EVM address
        val badAddr = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.BASE_USDC_EXTERNAL,
            destinationVaultType = null,
            destinationAddress = "not-an-address",
            assetSymbol = "USDC",
            amountCents = 10_000L,
            idempotencyKey = "NONCE-BADADDR-01"
        )
        assertTrue(badAddr.isFailure)

        // 3. Reserve $400.00 -> prevents concurrent double-spend of another $200.00
        val (reserved, _) = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER,
            destinationVaultType = UniversalVaultType.DIGITAL_ASSET_VAULT,
            destinationAddress = "",
            assetSymbol = "USD",
            amountCents = 40_000L,
            idempotencyKey = "NONCE-XFER-0001"
        ).getOrThrow()
        assertEquals(WithdrawalStatus.PENDING_APPROVAL.name, reserved.status)

        val doubleSpend = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER,
            destinationVaultType = UniversalVaultType.DIGITAL_ASSET_VAULT,
            destinationAddress = "",
            assetSymbol = "USD",
            amountCents = 20_000L,
            idempotencyKey = "NONCE-XFER-0002"
        )
        assertTrue(doubleSpend.isFailure)

        // Duplicate replay nonce rejected
        val replay = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER,
            destinationVaultType = UniversalVaultType.DIGITAL_ASSET_VAULT,
            destinationAddress = "",
            assetSymbol = "USD",
            amountCents = 1_000L,
            idempotencyKey = "NONCE-XFER-0001"
        )
        assertTrue(replay.isFailure)

        // 4. Reject rolls back pending -> available atomically
        val rejected = repo.decideWithdrawal(
            withdrawalId = reserved.withdrawalId,
            approve = false,
            approverName = "Leonard Garcia",
            rationale = "Holding funds for treasury review"
        ).getOrThrow()
        assertEquals(WithdrawalStatus.REJECTED.name, rejected.status)
        val afterReject = repo.vaults.first().first { it.vaultType == UniversalVaultType.SETTLEMENT_VAULT.name }
        assertEquals(50_000L, afterReject.availableCents)
        assertEquals(0L, afterReject.pendingCents)

        // 5. Approved internal transfer moves $300.00 atomically to Digital Asset Vault
        val (internalReq, _) = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER,
            destinationVaultType = UniversalVaultType.DIGITAL_ASSET_VAULT,
            destinationAddress = "",
            assetSymbol = "USD",
            amountCents = 30_000L,
            idempotencyKey = "NONCE-XFER-0003"
        ).getOrThrow()
        val internalDone = repo.decideWithdrawal(
            withdrawalId = internalReq.withdrawalId,
            approve = true,
            approverName = "Leonard Garcia",
            rationale = "Funding Digital Asset Vault for Base USDC payout"
        ).getOrThrow()
        assertEquals(WithdrawalStatus.CONFIRMED.name, internalDone.status)

        // 6. External Base USDC withdrawal ($125.50 = 12_550 cents = 125_500_000 micro-units)
        val (usdcReq, preflight) = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.DIGITAL_ASSET_VAULT,
            destinationType = WithdrawalDestinationType.BASE_USDC_EXTERNAL,
            destinationVaultType = null,
            destinationAddress = validRecipient,
            assetSymbol = "USDC",
            amountCents = 12_550L,
            idempotencyKey = "NONCE-USDC-0001",
            useTestnet = true
        ).getOrThrow()
        assertEquals(BaseSettlementContracts.BASE_SEPOLIA_USDC, preflight.targetContractAddress)
        assertTrue(usdcReq.simulatedCalldataHex.startsWith("0xa9059cbb"))
        // 125_500_000 in hex = 0x77afa60
        assertEquals(138, usdcReq.simulatedCalldataHex.length)
        assertTrue(usdcReq.simulatedCalldataHex.endsWith(125_500_000L.toString(16).padStart(64, '0')))

        val awaiting = repo.decideWithdrawal(
            withdrawalId = usdcReq.withdrawalId,
            approve = true,
            approverName = "Leonard Garcia",
            rationale = "Approved Base Sepolia USDC settlement test"
        ).getOrThrow()
        // MUST stay AWAITING_ONCHAIN_CONFIRMATION, NEVER auto-CONFIRMED
        assertEquals(WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION.name, awaiting.status)

        // Invalid tx hash rejected
        assertTrue(repo.confirmExternalWithdrawalReceipt(usdcReq.withdrawalId, "0x1234", 84532L).isFailure)

        // Valid 0x 64-hex tx hash confirms withdrawal and clears pending bucket
        val confirmed = repo.confirmExternalWithdrawalReceipt(usdcReq.withdrawalId, validTxHash, 84532L).getOrThrow()
        assertEquals(WithdrawalStatus.CONFIRMED.name, confirmed.status)
        val dav = repo.vaults.first().first { it.vaultType == UniversalVaultType.DIGITAL_ASSET_VAULT.name }
        assertEquals(17_450L, dav.availableCents)
        assertEquals(0L, dav.pendingCents)
    }

    @Test
    fun testDisputedLinkedInstrumentBlocksWithdrawalAndEscalatesMuseTask() = runBlocking {
        repo.ensureDefaultVaultsInitialized()
        repo.recordVerifiedVaultDeposit(UniversalVaultType.SETTLEMENT_VAULT, "AVAILABLE", 100_000L, "REF-1", "seed")
        val inst = repo.createInstrument(
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY,
            family = InstrumentFamily.PROMISSORY_NOTE,
            title = "Disputed Note Test",
            principalCents = 50_000L,
            interestRateBps = 0,
            currency = "USD",
            paymentTerms = "Demand",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "Payee X",
            draweeName = "",
            externalReference = "DISP-1",
            invoiceRef = "",
            collateralRefId = "",
            collateralDescription = "",
            collateralValueCents = 0L,
            pledgeCollateralNow = false,
            hasSecurityAgreement = false,
            hasUcc1FilingRef = false,
            isUnconditional = true,
            isPayableToOrderOrBearer = true,
            hasNoExtraUndertaking = true,
            signerName = "Leonard Garcia",
            kycAmlVerified = true,
            maturityDateMs = System.currentTimeMillis() + 30L * 86_400_000L,
            notes = ""
        ).getOrThrow()

        assertTrue(
            repo.advanceLifecycle(
                instrumentId = inst.instrumentId,
                targetState = InstrumentLifecycleState.DISPUTED,
                operatorName = "Leonard Garcia",
                note = "Counterparty disputed delivery terms"
            ).isSuccess
        )

        // Must escalate to muse_tasks
        val tasks = db.museTaskDao().getAllOnce()
        assertTrue(tasks.any { it.title.contains("DISPUTED") && it.priority == "CRITICAL" && it.requiresSentinelApproval })

        // Withdrawal linked to disputed instrument must be blocked at Gate 4
        val blocked = repo.submitWithdrawalRequest(
            operatorIdentity = "Leonard Garcia",
            sourceVaultType = UniversalVaultType.SETTLEMENT_VAULT,
            destinationType = WithdrawalDestinationType.SETTLEMENT_REDEMPTION,
            destinationVaultType = null,
            destinationAddress = "Beneficiary Ref",
            assetSymbol = "USD",
            amountCents = 10_000L,
            idempotencyKey = "NONCE-DISP-0001",
            relatedInstrumentId = inst.instrumentId
        )
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull()?.message?.contains("Gate 4") == true)
    }

    @Test
    fun testNonDestructiveMigration7To8PreservesLegacyRows() {
        val dbName = "test_migration_7_8.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS muse_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, domainModule TEXT NOT NULL, targetRoute TEXT NOT NULL, priority TEXT NOT NULL, status TEXT NOT NULL, requiresSentinelApproval INTEGER NOT NULL, approvedByHuman INTEGER NOT NULL, approverIdentity TEXT, evidenceNote TEXT NOT NULL, createdAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS external_app_registry (appId TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO muse_tasks (title, domainModule, targetRoute, priority, status, requiresSentinelApproval, approvedByHuman, approverIdentity, evidenceNote, createdAtMs, updatedAtMs) VALUES ('Legacy v7 Task', 'Core', 'ai_studio', 'HIGH', 'OPERATIONAL', 0, 1, 'Leonard', 'ok', 1000, 1000)"
                    )
                    db.execSQL(
                        "INSERT INTO external_app_registry (appId, name) VALUES ('EXT-LEGACY-1', 'Lovable Demo')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val sqliteDb = helper.writableDatabase
        AnikaDatabase.MIGRATION_7_8.migrate(sqliteDb)

        // Verify legacy v7 rows preserved
        sqliteDb.query("SELECT title FROM muse_tasks").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy v7 Task", c.getString(0))
        }
        sqliteDb.query("SELECT name FROM external_app_registry WHERE appId = 'EXT-LEGACY-1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Lovable Demo", c.getString(0))
        }

        // Verify all 6 new v8 tables exist
        val expectedTables = listOf(
            "financial_instruments",
            "instrument_transfers",
            "universal_vault_accounts",
            "vault_ledger_postings",
            "withdrawal_requests",
            "instrument_audit_logs"
        )
        expectedTables.forEach { tbl ->
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Expected table $tbl after MIGRATION_7_8", c.moveToFirst())
            }
        }
        sqliteDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
