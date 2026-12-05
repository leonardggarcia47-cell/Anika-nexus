package com.example

import com.example.domain.BaseNetworkEnvironment
import com.example.domain.CompanyOpsToolsEngine
import com.example.domain.IncidentSeverity
import com.example.domain.SplitAgreementEngine
import com.example.domain.SyncExclusivity
import com.example.domain.SyncTermDuration
import com.example.domain.SyncTerritory
import com.example.domain.SyncUsageTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyOpsToolsUnitTest {

    @Test
    fun `isrc validator and generator enforce ISO 3901 formatting`() {
        val generated = CompanyOpsToolsEngine.generateIsrc(
            countryCode = "us",
            registrantCode = "ank",
            yearTwoDigit = "26",
            designationSequence = 42
        ).getOrThrow()
        assertTrue(generated.isValid)
        assertEquals("US-ANK-26-00042", generated.formattedCode)
        assertEquals("USANK2600042", generated.compactCode)

        val compactValid = CompanyOpsToolsEngine.validateIsrc("USGRS2600123")
        assertTrue(compactValid.isValid)
        assertEquals("US-GRS-26-00123", compactValid.formattedCode)

        val invalidShort = CompanyOpsToolsEngine.validateIsrc("US-ANK-26")
        assertFalse(invalidShort.isValid)
    }

    @Test
    fun `gs1 check digit calculator and verifier validate UPC-A and EAN-13`() {
        // Real UPC-A: 03600029145 -> check digit 2
        val upc = CompanyOpsToolsEngine.computeGs1CheckDigit("03600029145").getOrThrow()
        assertEquals(2, upc.checkDigit)
        assertEquals("036000291452", upc.completeBarcode)

        val verifiedUpc = CompanyOpsToolsEngine.verifyGs1Barcode("036000291452").getOrThrow()
        assertTrue(verifiedUpc.isValid)

        val badUpc = CompanyOpsToolsEngine.verifyGs1Barcode("036000291459").getOrThrow()
        assertFalse(badUpc.isValid)

        // Real EAN-13: 978030640615 -> check digit 7
        val ean = CompanyOpsToolsEngine.computeGs1CheckDigit("978030640615").getOrThrow()
        assertEquals(7, ean.checkDigit)
        assertEquals("9780306406157", ean.completeBarcode)
    }

    @Test
    fun `release readiness computes blockers and exports DDEX manifest json`() {
        val partial = CompanyOpsToolsEngine.evaluateReleaseReadiness(
            trackTitle = "Night Signal",
            artistName = "Leonard G. Garcia",
            isrcInput = "US-ANK-26-00001",
            upcOrEanInput = "036000291452",
            audioMasterVerified = true,
            splitSheetAgreed = true,
            coverArtReady = false,
            explicitTagReviewed = true
        )
        assertEquals(5, partial.completedGates)
        assertEquals(6, partial.totalGates)
        assertFalse(partial.isDistributionReady)
        assertTrue(partial.pendingBlockers.any { it.contains("3000x3000px") })
        assertTrue(partial.manifestJson.contains("anika-garcia-ddex-release-v1"))
        assertTrue(partial.manifestJson.contains("US-ANK-26-00001"))

        val ready = CompanyOpsToolsEngine.evaluateReleaseReadiness(
            trackTitle = "Night Signal",
            artistName = "Leonard G. Garcia",
            isrcInput = "US-ANK-26-00001",
            upcOrEanInput = "036000291452",
            audioMasterVerified = true,
            splitSheetAgreed = true,
            coverArtReady = true,
            explicitTagReviewed = true
        )
        assertEquals(100, ready.readinessPct)
        assertTrue(ready.isDistributionReady)
        assertTrue(ready.pendingBlockers.isEmpty())
    }

    @Test
    fun `sync licensing quote builder computes tiered fees and internal revenue splits`() {
        val quote = CompanyOpsToolsEngine.calculateSyncLicenseQuote(
            licenseeName = "Cascadia Studios",
            productionTitle = "Launch Trailer",
            trackOrIpTitle = "Sovereign Pulse",
            usageTier = SyncUsageTier.GAME_SOUNDTRACK, // 3500
            territory = SyncTerritory.GLOBAL_DIGITAL, // 1.35x
            term = SyncTermDuration.YEAR_1, // 1.0x
            exclusivity = SyncExclusivity.CATEGORY_EXCLUSIVE, // 1.5x
            controlledSharePct = 100.0,
            splitTier = SplitAgreementEngine.TIER_GOOGLE_NEXUS // 50/40/10
        ).getOrThrow()

        // 3500 * 1.35 * 1.0 * 1.5 = 7087.50
        assertEquals(7087.50, quote.payableAllInUsd, 0.01)
        assertEquals(3543.75, quote.masterFeeUsd, 0.01)
        assertEquals(3543.75, quote.publishingFeeUsd, 0.01)
        assertEquals(3543.75, quote.leonardShareUsd, 0.01)
        assertEquals(2835.00, quote.anikaShareUsd, 0.01)
        assertEquals(708.75, quote.platformReserveUsd, 0.01)
        assertTrue(quote.dealMemoText.contains("Cascadia Studios"))
        assertTrue(quote.dealMemoText.contains("7,087.50"))
    }

    @Test
    fun `sla error budget and incident report markdown compute exact availability math`() {
        val budget = CompanyOpsToolsEngine.calculateSlaErrorBudget(
            targetAvailabilityPct = 99.9,
            windowDays = 30,
            totalRequestsObserved = 1000,
            failedRequestsObserved = 1
        ).getOrThrow()
        assertEquals(43.2, budget.allowedDowntimeMinutes, 0.01)
        assertEquals(99.9, budget.observedAvailabilityPct, 0.001)
        assertTrue(budget.withinBudget)

        val breached = CompanyOpsToolsEngine.calculateSlaErrorBudget(
            targetAvailabilityPct = 99.9,
            windowDays = 30,
            totalRequestsObserved = 100,
            failedRequestsObserved = 2
        ).getOrThrow()
        assertFalse(breached.withinBudget)

        val md = CompanyOpsToolsEngine.buildIncidentPostmortemMarkdown(
            severity = IncidentSeverity.SEV1,
            subsystem = "Base Sepolia RPC",
            summary = "RPC ping exceeded 5s timeout",
            rootCause = "Upstream endpoint congestion",
            mitigationSteps = "Switch to fallback RPC",
            activeNetwork = BaseNetworkEnvironment.BASE_SEPOLIA,
            rpcLatencyMs = 5120L,
            rpcFailures = 2,
            isFirebaseSignedIn = true,
            appCheckReady = true
        )
        assertTrue(md.contains("SEV-1"))
        assertTrue(md.contains("5120ms"))
        assertTrue(md.contains("Base Sepolia Testnet"))
    }
}
