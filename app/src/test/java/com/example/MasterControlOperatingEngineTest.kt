package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.RevenueEngineRepository
import com.example.domain.MasterControlOperatingEngine
import com.example.domain.OperationalReadinessState
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.PaymentProviderType
import com.example.domain.RevenueDashboardSnapshot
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
class MasterControlOperatingEngineTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: RevenueEngineRepository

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
    fun testSixPrioritiesEightPillarsAndStrictThreeStateTaxonomy() {
        assertEquals(
            setOf("TESTED", "IMPLEMENTED", "PENDING"),
            OperationalReadinessState.entries.map { it.label }.toSet()
        )

        val priorities = MasterControlOperatingEngine.buildExecutionPriorities(
            activeCatalogCount = 4,
            livePaymentsCount = 0,
            pendingApprovalsCount = 1,
            isSignedIn = false
        )
        assertEquals(6, priorities.size)
        assertEquals("Revenue Engine", priorities[0].systemName)
        assertEquals(1, priorities[0].rank)
        assertEquals("Launchly", priorities[3].systemName)
        assertEquals(OperationalReadinessState.PENDING, priorities[3].state)

        val pillars = MasterControlOperatingEngine.architecturePillars
        assertEquals(8, pillars.size)
        assertTrue(pillars.any { it.name == "Meta Muse" })
        assertTrue(pillars.any { it.name == "Revenue Engine" })
        assertTrue(pillars.any { it.name == "UCC Engine" })
        assertTrue(pillars.any { it.name == "Universal Vault" })
        assertTrue(pillars.any { it.name == "Blockchain" })
        assertTrue(pillars.any { it.name == "Creator Intelligence" })
        assertTrue(pillars.any { it.name == "Legal Engine" })
        assertTrue(pillars.any { it.name == "Launch Engine" })

        val summary = MasterControlOperatingEngine.summarizeStates(priorities)
        assertEquals(6 + 8 + 5, summary.values.sum())
    }

    @Test
    fun testUnitEconomicsMarginCalculationIsExactInCents() {
        val card = MasterControlOperatingEngine.computeUnitEconomics(
            priceCents = 29_700L, // $297.00
            directCostCents = 4_500L, // $45.00
            provider = PaymentProviderType.STRIPE_LIVE
        )
        assertEquals(25_200L, card.grossMarginCents)
        assertEquals(891L, card.processingFeeCents) // round(29700 * 0.029) + 30 = 861 + 30
        assertEquals(24_309L, card.contributionMarginCents)
        assertTrue(card.netMarginPercent in 81.8..81.9)

        val usdc = MasterControlOperatingEngine.computeUnitEconomics(
            priceCents = 14_900L,
            directCostCents = 1_800L,
            provider = PaymentProviderType.BASE_USDC
        )
        assertEquals(1L, usdc.processingFeeCents)
        assertEquals(13_099L, usdc.contributionMarginCents)

        val zero = MasterControlOperatingEngine.computeUnitEconomics(0L, 0L, PaymentProviderType.ACH_INVOICE)
        assertEquals(0L, zero.contributionMarginCents)
        assertEquals(0.0, zero.netMarginPercent, 0.001)
    }

    @Test
    fun testPublishOpportunityIdempotencyAndComplianceGateLock() = runBlocking {
        repo.seedCatalogIfEmpty()
        assertEquals(4, repo.products.first().size)

        // Lamborghini promotional campaign MUST be blocked from catalog publishing
        val blocked = repo.publishRevenueOpportunity("OPP_AUDIENCE_REWARDS")
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull()?.message?.contains("PENDING compliance gating") == true)
        assertEquals(4, repo.products.first().size)

        // Approved Music sync license publishes cleanly and idempotently
        val first = repo.publishRevenueOpportunity("OPP_MUSIC_MONETIZATION").getOrThrow()
        val second = repo.publishRevenueOpportunity("OPP_MUSIC_MONETIZATION").getOrThrow()
        assertEquals(first.productId, second.productId)
        assertEquals("ANIKA-MUS-SYNC-1X", first.sku)
        assertEquals(14_900L, first.priceCents)
        assertEquals(5, repo.products.first().size)

        // Unknown ID fails cleanly
        assertTrue(repo.publishRevenueOpportunity("NON_EXISTENT").isFailure)
    }

    @Test
    fun testMasterControlBriefReportsZeroFakeRevenueHonestly() {
        val md = MasterControlOperatingEngine.buildMasterControlBriefMarkdown(
            dashboard = RevenueDashboardSnapshot(),
            mode = PaymentEnvironmentMode.TEST_MODE,
            activeCatalogCount = 4,
            isSignedIn = false
        )
        assertTrue(md.contains("ANIKA NEXUS — MASTER CONTROL OPERATING BRIEF"))
        assertTrue(md.contains("TESTED="))
        assertTrue(md.contains("IMPLEMENTED="))
        assertTrue(md.contains("PENDING="))
        assertTrue(md.contains("Customers Acquired: `0`"))
        assertTrue(md.contains("Live Gross Revenue: `$0.00`"))
        assertTrue(md.contains("[PENDING — LOCKED]"))
        assertFalse(md.contains("PLANNED"))
    }
}
