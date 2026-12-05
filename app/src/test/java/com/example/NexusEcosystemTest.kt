package com.example

import com.example.domain.EcosystemScope
import com.example.domain.NexusEcosystemCatalog
import com.example.domain.ProbeOutcome
import com.example.domain.ProbeStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexusEcosystemTest {

    @Test
    fun `catalog contains all 12 verified connections, 5 toolchain items, and 2 owner actions`() {
        assertEquals(12, NexusEcosystemCatalog.connections.size)
        assertEquals(6, NexusEcosystemCatalog.connections.count { it.scope == EcosystemScope.LIVE_DEVICE_PROBE })
        assertEquals(3, NexusEcosystemCatalog.connections.count { it.scope == EcosystemScope.DEVICE_INTENT_HANDOFF })
        assertEquals(3, NexusEcosystemCatalog.connections.count { it.scope == EcosystemScope.WORKSPACE_AGENT })
        assertEquals(5, NexusEcosystemCatalog.toolchain.size)
        assertEquals(2, NexusEcosystemCatalog.ownerActions.size)
        assertTrue(NexusEcosystemCatalog.ownerActions.any { it.title.contains("WhatsApp") })
        assertTrue(NexusEcosystemCatalog.ownerActions.any { it.title.contains("Plaid") })
        assertEquals(3, NexusEcosystemCatalog.governanceRules.size)
        assertEquals("2026-09-18", NexusEcosystemCatalog.BRIEF_VERIFIED_DATE)
    }

    @Test
    fun `address and url validators enforce strict formats`() {
        assertTrue(NexusEcosystemCatalog.isValidEvmAddress("0x2E85106E70B556bc88dd36131A2650b1bd81dF16"))
        assertFalse(NexusEcosystemCatalog.isValidEvmAddress("0x1234"))
        assertFalse(NexusEcosystemCatalog.isValidEvmAddress("2E85106E70B556bc88dd36131A2650b1bd81dF16"))
        assertFalse(NexusEcosystemCatalog.isValidEvmAddress("0xGGGG106E70B556bc88dd36131A2650b1bd81dF16"))

        assertTrue(NexusEcosystemCatalog.isValidHttpUrl("https://ipfs.io"))
        assertTrue(NexusEcosystemCatalog.isValidHttpUrl("http://127.0.0.1:5001/api/v0/version"))
        assertFalse(NexusEcosystemCatalog.isValidHttpUrl("ftp://example.com"))
        assertFalse(NexusEcosystemCatalog.isValidHttpUrl("https://bad url.com"))
        assertFalse(NexusEcosystemCatalog.isValidHttpUrl(""))
    }

    @Test
    fun `hex parsers decode block numbers, wei balances, and gwei accurately`() {
        assertEquals(21_000_000L, NexusEcosystemCatalog.parseHexToLong("0x1406f40"))
        assertNull(NexusEcosystemCatalog.parseHexToLong("not_hex"))

        // 1.5 ETH = 1500000000000000000 wei = 0x14d1120d7b160000
        val eth = NexusEcosystemCatalog.parseWeiHexToEth("0x14d1120d7b160000")
        assertNotNull(eth)
        assertEquals(1.5, eth!!.toDouble(), 0.000001)

        // 0.025 Gwei = 25000000 wei = 0x17d7840
        val gwei = NexusEcosystemCatalog.parseWeiHexToGwei("0x17d7840")
        assertNotNull(gwei)
        assertEquals(0.025, gwei!!.toDouble(), 0.0001)
    }

    @Test
    fun `coingecko json parser extracts live quotes alongside brief reference snapshot`() {
        val sampleJson = """
            {
              "bitcoin": { "usd": 84250.5, "usd_24h_change": 2.34 },
              "ethereum": { "usd": 2710.25, "usd_24h_change": -1.12 }
            }
        """.trimIndent()
        val parsed = NexusEcosystemCatalog.parseCoinGeckoSimplePriceJson(sampleJson, latencyMs = 142, httpCode = 200)
        assertNotNull(parsed)
        assertEquals(84250.5, parsed!!.btc.usdPrice, 0.01)
        assertEquals(2.34, parsed.btc.change24hPct, 0.01)
        assertEquals(79_926.0, parsed.btc.briefRefPriceUsd, 0.01)
        assertEquals(2710.25, parsed.eth.usdPrice, 0.01)
        assertEquals(-1.12, parsed.eth.change24hPct, 0.01)
        assertEquals(2_549.0, parsed.eth.briefRefPriceUsd, 0.01)

        assertNull(NexusEcosystemCatalog.parseCoinGeckoSimplePriceJson("{bad json", 10, 200))
    }

    @Test
    fun `status sh report formatter preserves honest scope labels and live probe results`() {
        val outcomes = mapOf(
            "chain_rpc" to ProbeOutcome("chain_rpc", ProbeStatus.LIVE, "Base Mainnet block #22,000,000", 200, 95),
            "social_messaging" to ProbeOutcome("social_messaging", ProbeStatus.WORKSPACE_ONLY, "Desktop agent only")
        )
        val report = NexusEcosystemCatalog.formatStatusShReport(
            outcomes = outcomes,
            publishingResults = NexusEcosystemCatalog.publishingTargets,
            marketFeed = null,
            deviceSummary = "Motorola XT2513V · Android 16 (API 36)"
        )
        assertTrue(report.contains("~/workspace/tools/connections/status.sh"))
        assertTrue(report.contains("[LIVE] Chain Data (Read-Only)"))
        assertTrue(report.contains("HTTP 200 (95ms)"))
        assertTrue(report.contains("[WORKSPACE] Messenger / Instagram / Threads"))
        assertTrue(report.contains("WhatsApp channel linking"))
        assertTrue(report.contains("Plaid provider login"))
        assertTrue(report.contains("Brief Snapshot (2026-09-18)"))
    }
}
