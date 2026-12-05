package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.RevProductEntity
import com.example.data.local.RevenueEngineRepository
import com.example.domain.BillingInterval
import com.example.domain.LeadPipelineStage
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.PaymentProviderType
import com.example.domain.RevenueEngineCore
import com.example.domain.TargetServiceVertical
import com.example.domain.UniversalVaultType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RevenueEngineTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: RevenueEngineRepository

    private val testHmacKey = "unit_test_hmac_signing_key_32bytes"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RevenueEngineRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testSeedCatalogOnlyCreatesFourOffersAndZeroFakeRevenue() = runBlocking {
        repo.seedCatalogIfEmpty()

        val products = repo.products.first()
        assertEquals(4, products.size)
        assertTrue(products.any { it.sku == "ANIKA-AI-START-MO" && it.priceCents == 29_700L })
        assertTrue(products.any { it.sku == "ANIKA-AI-GROWTH-MO" && it.priceCents == 59_700L })
        assertTrue(products.any { it.sku == "ANIKA-AI-ENT-MO" && it.priceCents == 119_700L })
        assertTrue(products.any { it.sku == "ANIKA-AI-SITE-ONCE" && it.priceCents == 149_900L })

        val vault = db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!
        assertEquals(0L, vault.availableCents)
        assertEquals(0L, vault.pendingCents)

        // Zero fake customers, leads, orders, payments, or ledger entries
        assertTrue(repo.leads.first().isEmpty())
        assertTrue(repo.customers.first().isEmpty())
        assertTrue(repo.orders.first().isEmpty())
        assertTrue(repo.payments.first().isEmpty())
        assertTrue(repo.financeEntries.first().isEmpty())

        // Idempotent re-seed does not duplicate catalog
        repo.seedCatalogIfEmpty()
        assertEquals(4, repo.products.first().size)
    }

    @Test
    fun testLeadPipelineAppointmentFollowUpAndCustomerConversion() = runBlocking {
        repo.seedCatalogIfEmpty()

        val lead = repo.captureLead(
            businessName = "Cascade HVAC & Heating",
            contactName = "Jordan Lee",
            email = "jordan@cascadehvac.example",
            phone = "253-555-0142",
            vertical = TargetServiceVertical.HVAC,
            sourceChannel = "WEBSITE",
            interestedSku = "ANIKA-AI-GROWTH-MO",
            estimatedValueCents = 59_700L,
            notes = "Missing 10 after-hours emergency calls weekly"
        ).getOrThrow()
        assertEquals(LeadPipelineStage.NEW.name, lead.stage)

        // Save AI follow-up moves NEW -> CONTACTED
        val followedUp = repo.saveLeadAiResponseAndFollowUp(lead.leadId, "Hi Jordan, ready to automate your missed calls.", true).getOrThrow()
        assertEquals(1, followedUp.followUpCount)
        assertEquals(LeadPipelineStage.CONTACTED.name, followedUp.stage)

        // Schedule demo appointment automatically advances lead to BOOKED
        val appt = repo.scheduleAppointment(
            leadOrCustomerId = lead.leadId,
            businessName = lead.businessName,
            contactName = lead.contactName,
            topic = "HVAC Call Automation Demo",
            scheduledLabel = "Thu 2:00 PM PT",
            daysFromNow = 2
        ).getOrThrow()
        assertEquals("SCHEDULED", appt.status)
        assertEquals(LeadPipelineStage.BOOKED.name, db.revLeadDao().getById(lead.leadId)!!.stage)

        // Advance stage and convert to customer
        repo.advanceLeadStage(lead.leadId, LeadPipelineStage.PROPOSAL_SENT).getOrThrow()
        val cust = repo.convertLeadToCustomer(lead.leadId).getOrThrow()
        assertEquals("jordan@cascadehvac.example", cust.email)
        assertEquals(LeadPipelineStage.CONVERTED.name, db.revLeadDao().getById(lead.leadId)!!.stage)

        // Direct duplicate email registration blocked
        val dup = repo.registerCustomer(
            businessName = "Duplicate HVAC",
            contactName = "Other",
            email = "JORDAN@cascadehvac.example",
            phone = "253-555-0199",
            vertical = TargetServiceVertical.PLUMBING,
            cityState = "Tacoma, WA"
        )
        assertTrue(dup.isFailure)
    }

    @Test
    fun testIdempotentCheckoutAndSubscriptionRules() = runBlocking {
        repo.seedCatalogIfEmpty()
        val cust = repo.registerCustomer(
            businessName = "Rainier Plumbing LLC",
            contactName = "Sam Patel",
            email = "sam@rainierplumb.example",
            phone = "253-555-0188",
            vertical = TargetServiceVertical.PLUMBING,
            cityState = "Puyallup, WA"
        ).getOrThrow()

        val ord1 = repo.createCheckoutOrder(
            customerId = cust.customerId,
            productId = "PROD_AUTO_STARTER",
            quantity = 1,
            includeSetupFee = true,
            paymentMode = PaymentEnvironmentMode.TEST_MODE,
            idempotencyKey = "IDEM-ORD-001"
        ).getOrThrow()
        val ord2 = repo.createCheckoutOrder(
            customerId = cust.customerId,
            productId = "PROD_AUTO_STARTER",
            quantity = 1,
            includeSetupFee = true,
            paymentMode = PaymentEnvironmentMode.TEST_MODE,
            idempotencyKey = "IDEM-ORD-001"
        ).getOrThrow()
        assertEquals(ord1.orderId, ord2.orderId)
        assertEquals(29_700L + 49_900L, ord1.totalCents)
        assertTrue(ord1.linkedFinanceInvoiceId > 0L)
        assertEquals(1, repo.financeInvoices.first().size)

        // ONE_TIME product cannot create recurring subscription
        val badSub = repo.createSubscription(cust.customerId, "PROD_AUTO_SETUP_SITE", PaymentEnvironmentMode.TEST_MODE)
        assertTrue(badSub.isFailure)

        // Monthly subscription pause & cancel
        val sub = repo.createSubscription(cust.customerId, "PROD_AUTO_STARTER", PaymentEnvironmentMode.TEST_MODE).getOrThrow()
        assertEquals("ACTIVE", sub.status)
        assertEquals("PAUSED", repo.updateSubscriptionStatus(sub.subscriptionId, "PAUSED").getOrThrow().status)
        assertEquals("CANCELLED", repo.updateSubscriptionStatus(sub.subscriptionId, "CANCELLED").getOrThrow().status)
    }

    @Test
    fun testHmacSha256WebhookVerificationAndReplayWindow() {
        val nowSec = 1_765_000_000L
        val payload = """{"event":"payment.succeeded","orderId":"ORD-1","amount":29700}"""
        val sig = RevenueEngineCore.signWebhookPayload(payload, testHmacKey, nowSec)

        assertTrue(RevenueEngineCore.verifyWebhookSignature(payload, sig, testHmacKey, nowSec + 10).isValid)
        // Tampered payload rejected
        assertFalse(RevenueEngineCore.verifyWebhookSignature(payload + " ", sig, testHmacKey, nowSec).isValid)
        // Wrong signature rejected
        val badSig = sig.dropLast(2) + if (sig.endsWith("00")) "ff" else "00"
        assertFalse(RevenueEngineCore.verifyWebhookSignature(payload, badSig, testHmacKey, nowSec).isValid)
        // Expired timestamp (>300s) rejected
        assertFalse(RevenueEngineCore.verifyWebhookSignature(payload, sig, testHmacKey, nowSec + 301).isValid)
        // Short secret rejected
        assertFalse(RevenueEngineCore.verifyWebhookSignature(payload, sig, "short", nowSec).isValid)
    }

    @Test
    fun testTestModePaymentStrictlyIsolatedFromLiveVaultAndLedger() = runBlocking {
        repo.seedCatalogIfEmpty()
        val cust = repo.registerCustomer(
            businessName = "Sound Contractors",
            contactName = "Alex Kim",
            email = "alex@soundcontractors.example",
            phone = "206-555-0100",
            vertical = TargetServiceVertical.CONTRACTOR,
            cityState = "Tacoma, WA"
        ).getOrThrow()
        val order = repo.createCheckoutOrder(
            customerId = cust.customerId,
            productId = "PROD_AUTO_GROWTH",
            includeSetupFee = false,
            paymentMode = PaymentEnvironmentMode.TEST_MODE
        ).getOrThrow()

        val nowSec = 1_765_000_500L
        val payload = """{"eventId":"evt_test_0001","orderId":"${order.orderId}"}"""
        val sig = RevenueEngineCore.signWebhookPayload(payload, testHmacKey, nowSec)

        val pay = repo.processPaymentWebhook(
            eventId = "evt_test_0001",
            orderId = order.orderId,
            providerType = PaymentProviderType.STRIPE_TEST,
            providerTxRef = "pi_test_12345678",
            rawPayloadJson = payload,
            signatureHeader = sig,
            webhookSecret = testHmacKey,
            mode = PaymentEnvironmentMode.TEST_MODE,
            nowEpochSeconds = nowSec
        ).getOrThrow()

        assertEquals("CAPTURED_TEST", pay.status)
        assertFalse(pay.postedToVault)
        assertEquals(64, pay.receiptDigestSha256.length)
        assertTrue(pay.receiptBody.contains("SANDBOX — NOT REAL MONEY"))

        // Duplicate eventId replay blocked
        val replay = repo.processPaymentWebhook(
            eventId = "evt_test_0001",
            orderId = order.orderId,
            providerType = PaymentProviderType.STRIPE_TEST,
            providerTxRef = "pi_test_12345678",
            rawPayloadJson = payload,
            signatureHeader = sig,
            webhookSecret = testHmacKey,
            mode = PaymentEnvironmentMode.TEST_MODE,
            nowEpochSeconds = nowSec
        )
        assertTrue(replay.isFailure)

        // CRITICAL: SETTLEMENT_VAULT and live finance ledger remain ZERO / empty
        val vault = db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!
        assertEquals(0L, vault.availableCents)
        assertTrue(repo.financeEntries.first().isEmpty())

        val dash = RevenueEngineCore.computeRevenueDashboard(
            leads = repo.leads.first(),
            customers = repo.customers.first(),
            orders = repo.orders.first(),
            subscriptions = repo.subscriptions.first(),
            payments = repo.payments.first(),
            refunds = repo.refunds.first(),
            appointments = repo.appointments.first(),
            tickets = repo.tickets.first(),
            vaults = repo.vaults.first(),
            financeEntries = repo.financeEntries.first(),
            invoices = repo.financeInvoices.first(),
            assets = repo.ipAssets.first(),
            pendingApprovalsCount = 0
        )
        assertEquals(0, dash.productsSold)
        assertEquals(0, dash.paymentsCollectedCount)
        assertEquals(0L, dash.grossRevenueCents)
        assertEquals(0L, dash.availableCashCents)
        assertEquals(1, dash.testModePaymentsCount)
        assertEquals(59_700L, dash.testModeReceiptsCents)
    }

    @Test
    fun testLiveVerifiedPaymentAtomicLedgerVaultRefundAndAllElevenKpis() = runBlocking {
        repo.seedCatalogIfEmpty()
        val cust = repo.registerCustomer(
            businessName = "Pierce Mechanical HVAC",
            contactName = "Dana Brooks",
            email = "dana@piercemechanical.example",
            phone = "253-555-0177",
            vertical = TargetServiceVertical.HVAC,
            cityState = "Elk Plain, WA"
        ).getOrThrow()
        val order = repo.createCheckoutOrder(
            customerId = cust.customerId,
            productId = "PROD_AUTO_GROWTH", // $597.00 = 59_700 cents
            includeSetupFee = false,
            paymentMode = PaymentEnvironmentMode.LIVE_VERIFIED
        ).getOrThrow()
        // Active live monthly subscription -> MRR = 59_700
        repo.createSubscription(cust.customerId, "PROD_AUTO_GROWTH", PaymentEnvironmentMode.LIVE_VERIFIED, "sub_live_abc123").getOrThrow()

        val nowSec = 1_765_001_000L
        val payload = """{"eventId":"evt_live_0001","orderId":"${order.orderId}"}"""
        val sig = RevenueEngineCore.signWebhookPayload(payload, testHmacKey, nowSec)

        // Missing human approver rejected
        assertTrue(
            repo.processPaymentWebhook(
                eventId = "evt_live_0001",
                orderId = order.orderId,
                providerType = PaymentProviderType.STRIPE_LIVE,
                providerTxRef = "pi_live_987654321",
                rawPayloadJson = payload,
                signatureHeader = sig,
                webhookSecret = testHmacKey,
                mode = PaymentEnvironmentMode.LIVE_VERIFIED,
                approverName = "",
                nowEpochSeconds = nowSec
            ).isFailure
        )

        // Short external ref rejected
        assertTrue(
            repo.processPaymentWebhook(
                eventId = "evt_live_0001",
                orderId = order.orderId,
                providerType = PaymentProviderType.STRIPE_LIVE,
                providerTxRef = "short",
                rawPayloadJson = payload,
                signatureHeader = sig,
                webhookSecret = testHmacKey,
                mode = PaymentEnvironmentMode.LIVE_VERIFIED,
                approverName = "Leonard Garcia",
                nowEpochSeconds = nowSec
            ).isFailure
        )

        // Valid authorized LIVE_VERIFIED webhook posts atomically
        val livePay = repo.processPaymentWebhook(
            eventId = "evt_live_0001",
            orderId = order.orderId,
            providerType = PaymentProviderType.STRIPE_LIVE,
            providerTxRef = "pi_live_987654321",
            rawPayloadJson = payload,
            signatureHeader = sig,
            webhookSecret = testHmacKey,
            mode = PaymentEnvironmentMode.LIVE_VERIFIED,
            approverName = "Leonard Garcia",
            nowEpochSeconds = nowSec
        ).getOrThrow()

        val expectedFee = RevenueEngineCore.estimateProcessingFeeCents(59_700L, PaymentProviderType.STRIPE_LIVE)
        val expectedNet = 59_700L - expectedFee
        assertEquals("CAPTURED_LIVE", livePay.status)
        assertTrue(livePay.postedToVault)
        assertEquals(expectedNet, db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!.availableCents)
        assertEquals("PAID", repo.financeInvoices.first().first().status)

        // Record $100 operating expense (5200)
        repo.recordOperatingExpense("Cloud Provider", "Infrastructure", 10_000L, "Monthly hosting").getOrThrow()

        // Request partial refund of $50, reject first, then request & approve $50
        val rejRef = repo.requestRefund(livePay.paymentId, 5_000L, "Duplicate inquiry check").getOrThrow()
        assertEquals("PENDING_APPROVAL", rejRef.status)
        repo.decideRefund(rejRef.refundId, approve = false, approverName = "Leonard Garcia", rationale = "Customer confirmed service active").getOrThrow()
        assertEquals(expectedNet, db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!.availableCents)

        val okRef = repo.requestRefund(livePay.paymentId, 5_000L, "Courtesy onboarding adjustment").getOrThrow()
        repo.decideRefund(okRef.refundId, approve = true, approverName = "Leonard Garcia", rationale = "Approved courtesy $50 credit").getOrThrow()

        // Vault atomically debited by $50
        assertEquals(expectedNet - 5_000L, db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!.availableCents)
        assertEquals("PARTIALLY_REFUNDED", db.revPaymentDao().getById(livePay.paymentId)!!.status)

        // Support ticket open & resolve
        val tkt = repo.createSupportTicket(cust.customerId, "SMS delay check", "Verify Twilio webhook", "HIGH").getOrThrow()
        assertEquals("OPEN", tkt.status)
        repo.resolveSupportTicket(tkt.ticketId, "Confirmed < 10s latency").getOrThrow()
        assertEquals("RESOLVED", db.revSupportTicketDao().getById(tkt.ticketId)!!.status)

        // Verify ALL 11 KPIs AND verify $50 refund (4190) is NOT double-subtracted from netOperatingIncomeCents!
        val snap = RevenueEngineCore.computeRevenueDashboard(
            leads = repo.leads.first(),
            customers = repo.customers.first(),
            orders = repo.orders.first(),
            subscriptions = repo.subscriptions.first(),
            payments = repo.payments.first(),
            refunds = repo.refunds.first(),
            appointments = repo.appointments.first(),
            tickets = repo.tickets.first(),
            vaults = repo.vaults.first(),
            financeEntries = repo.financeEntries.first(),
            invoices = repo.financeInvoices.first(),
            assets = repo.ipAssets.first(),
            pendingApprovalsCount = 0
        )
        assertEquals(1, snap.customersAcquired)
        assertEquals(1, snap.productsSold)
        assertEquals(1, snap.paymentsCollectedCount)
        assertEquals(54_700L, snap.grossRevenueCents) // 59_700 - 5_000 refund
        assertEquals(10_000L, snap.expensesCents) // Only 5200 op expense (excludes 5110 fee & 4190 refund)
        assertEquals(expectedFee, snap.processingFeesCents)
        assertEquals(54_700L - expectedFee - 10_000L, snap.netOperatingIncomeCents)
        assertEquals(59_700L, snap.mrrCents)
        assertEquals(expectedNet - 5_000L, snap.availableCashCents)
        assertEquals(5_000L, snap.refundedCents)
        assertEquals(0, snap.openSupportTicketsCount)
    }

    @Test
    fun testCustomerWebsiteHtmlEscapesInjectedMarkup() {
        val malicious = RevProductEntity(
            productId = "P-XSS",
            sku = "BAD'SKU",
            name = "<script>alert(1)</script>Plan",
            tierLabel = "TEST",
            verticalFocus = "HVAC & Plumbing",
            billingInterval = BillingInterval.MONTHLY.name,
            priceCents = 10_000L,
            setupFeeCents = 0L,
            summary = "Safe \"quote\" summary",
            deliverablesPipe = "<b>Item</b>"
        )
        val html = RevenueEngineCore.buildCustomerWebsiteHtml(listOf(malicious))
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;Plan"))
        assertTrue(html.contains("HVAC &amp; Plumbing"))
        assertTrue(html.contains("TEST MODE"))
    }

    @Test
    fun testNonDestructiveMigration9To10PreservesV9Rows() {
        val dbName = "test_migration_9_10.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS legal_cases (caseId TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS autonomous_tasks (taskId TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS universal_vault_accounts (vaultType TEXT PRIMARY KEY NOT NULL, availableCents INTEGER NOT NULL)"
                    )
                    db.execSQL("INSERT INTO legal_cases VALUES ('CASE-V9-1', 'Existing WA Ruling')")
                    db.execSQL("INSERT INTO autonomous_tasks VALUES ('AUTO-V9-1', 'Pending Review')")
                    db.execSQL("INSERT INTO universal_vault_accounts VALUES ('SETTLEMENT_VAULT', 125000)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val sqliteDb = helper.writableDatabase
        AnikaDatabase.MIGRATION_9_10.migrate(sqliteDb)

        sqliteDb.query("SELECT title FROM legal_cases WHERE caseId = 'CASE-V9-1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Existing WA Ruling", c.getString(0))
        }
        sqliteDb.query("SELECT title FROM autonomous_tasks WHERE taskId = 'AUTO-V9-1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Pending Review", c.getString(0))
        }
        sqliteDb.query("SELECT availableCents FROM universal_vault_accounts WHERE vaultType = 'SETTLEMENT_VAULT'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(125_000L, c.getLong(0))
        }

        val expectedRevTables = listOf(
            "rev_products",
            "rev_customers",
            "rev_leads",
            "rev_appointments",
            "rev_orders",
            "rev_subscriptions",
            "rev_payments",
            "rev_refunds",
            "rev_support_tickets",
            "rev_webhook_events"
        )
        expectedRevTables.forEach { tbl ->
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Expected table $tbl after MIGRATION_9_10", c.moveToFirst())
            }
        }
        sqliteDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
