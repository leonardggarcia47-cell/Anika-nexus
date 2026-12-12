package com.example

import com.example.data.local.AssetEntity
import com.example.domain.ComprehensiveAssetValuationExporter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComprehensiveAssetValuationReportTest {

    @Test
    fun testComprehensiveValuationReportGeneration() {
        val sampleAssets = listOf(
            AssetEntity(
                id = 1L,
                title = "Garcia Master 2026 Recording",
                category = "MUSIC_MASTER",
                valuationUsd = 250000.0,
                tokenSymbol = "GARCIA",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 250.0,
                tokenValueUsd = 250000.0,
                sha256Digest = "0x" + "aa".repeat(32),
                assetId = "0x" + "11".repeat(32)
            ),
            AssetEntity(
                id = 2L,
                title = "ANIKA Nexus Platform Core",
                category = "SOFTWARE",
                valuationUsd = 750000.0,
                tokenSymbol = "ANIKA",
                tokenSupply = 5000.0,
                tokenUnitPriceUsd = 150.0,
                tokenValueUsd = 750000.0,
                sha256Digest = "0x" + "bb".repeat(32),
                assetId = "0x" + "22".repeat(32)
            )
        )

        val rows = ComprehensiveAssetValuationExporter.buildValuationRows(sampleAssets, emptyList())
        assertEquals(2, rows.size)

        val summary = ComprehensiveAssetValuationExporter.computeSummary(rows)
        assertEquals(2, summary.totalAssetCount)
        assertEquals(1000000.0, summary.totalPortfolioValueUsd, 0.01)
        assertEquals(6000.0, summary.totalTokenSupply, 0.01)

        val csv = ComprehensiveAssetValuationExporter.buildCsv(rows)
        assertTrue(csv.contains("AssetID,Title,Category,TokenSymbol,TokenSupply,UnitPriceUSD"))
        assertTrue(csv.contains("Garcia Master 2026 Recording"))
        assertTrue(csv.contains("250000.0"))
        assertTrue(csv.contains("ANIKA Nexus Platform Core"))

        val json = ComprehensiveAssetValuationExporter.buildJson(summary, rows)
        val jsonObj = JSONObject(json)
        assertNotNull(jsonObj.optString("reportId"))
        assertEquals(8453, jsonObj.optInt("chainId"))
        
        val sumObj = jsonObj.getJSONObject("summary")
        assertEquals(1000000.0, sumObj.getDouble("totalPortfolioValueUsd"), 0.01)
        assertEquals(6000.0, sumObj.getDouble("totalTokenSupply"), 0.01)
        assertEquals(2, sumObj.getInt("totalAssetCount"))

        val assetsArr = jsonObj.getJSONArray("assets")
        assertEquals(2, assetsArr.length())
        assertEquals("Garcia Master 2026 Recording", assetsArr.getJSONObject(0).getString("title"))
        assertEquals(250.0, assetsArr.getJSONObject(0).getDouble("unitPriceUsd"), 0.01)
    }
}
