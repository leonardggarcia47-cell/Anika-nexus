package com.example.domain

import android.content.Context
import com.example.data.local.AssetEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ValuationReportSummary(
    val reportId: String,
    val generatedAtIso: String,
    val totalAssetCount: Int,
    val totalPortfolioValueUsd: Double,
    val totalTokenSupply: Double,
    val averageUnitPriceUsd: Double,
    val categories: Map<String, Int>
)

data class ValuationItemRow(
    val assetId: String,
    val title: String,
    val category: String,
    val tokenSymbol: String,
    val tokenSupply: Double,
    val unitPriceUsd: Double,
    val tokenValueUsd: Double,
    val declaredValuationUsd: Double,
    val ownerName: String,
    val ownerWallet: String,
    val status: String,
    val createdAtIso: String
)

object ComprehensiveAssetValuationExporter {

    private const val REPORTS_SUBDIR = "anika_valuation_reports"

    fun buildValuationRows(
        roomAssets: List<AssetEntity>,
        portfolioAssets: List<UniversalPortfolioAsset> = emptyList()
    ): List<ValuationItemRow> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        val rows = mutableListOf<ValuationItemRow>()

        // 1. Room AssetEntities
        for (a in roomAssets) {
            val valuation = if (a.valuationUsd > 0.0) a.valuationUsd else a.tokenValueUsd
            rows.add(
                ValuationItemRow(
                    assetId = a.assetId.ifBlank { "ROOM-AST-${a.id}" },
                    title = a.title,
                    category = a.category.ifBlank { "GENERAL_ASSET" },
                    tokenSymbol = a.tokenSymbol.ifBlank { "ANIKA" },
                    tokenSupply = a.tokenSupply,
                    unitPriceUsd = a.tokenUnitPriceUsd,
                    tokenValueUsd = a.tokenValueUsd,
                    declaredValuationUsd = valuation,
                    ownerName = "Garcia Holdings LLC",
                    ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                    status = if (a.isAnchored) "ANCHORED_ONCHAIN" else "AVAILABLE",
                    createdAtIso = dateFormat.format(Date(a.createdAt))
                )
            )
        }

        // 2. Universal Portfolio Assets (Physical / Forge)
        for (p in portfolioAssets) {
            val declared = p.independentAppraisalUsd
                ?: p.ownerDeclaredValuationUsd
                ?: 25000.0
            rows.add(
                ValuationItemRow(
                    assetId = p.digitalIdentityId,
                    title = p.title,
                    category = p.assetClass.label,
                    tokenSymbol = "OAF",
                    tokenSupply = 1.0,
                    unitPriceUsd = declared,
                    tokenValueUsd = declared,
                    declaredValuationUsd = declared,
                    ownerName = p.ownerName,
                    ownerWallet = p.ownerWallet,
                    status = p.verificationStatus.label,
                    createdAtIso = dateFormat.format(Date(p.createdAtMillis))
                )
            )
        }

        return rows
    }

    fun computeSummary(rows: List<ValuationItemRow>): ValuationReportSummary {
        val nowMillis = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        val totalValuation = rows.sumOf { it.tokenValueUsd.coerceAtLeast(it.declaredValuationUsd) }
        val totalSupply = rows.sumOf { it.tokenSupply }
        val avgPrice = if (rows.isNotEmpty()) rows.sumOf { it.unitPriceUsd } / rows.size else 0.0
        val catMap = rows.groupingBy { it.category }.eachCount()

        return ValuationReportSummary(
            reportId = "VAL-REP-${nowMillis % 1_000_000}-${rows.size}",
            generatedAtIso = dateFormat.format(Date(nowMillis)),
            totalAssetCount = rows.size,
            totalPortfolioValueUsd = totalValuation,
            totalTokenSupply = totalSupply,
            averageUnitPriceUsd = avgPrice,
            categories = catMap
        )
    }

    fun buildCsv(rows: List<ValuationItemRow>): String {
        val sb = StringBuilder()
        sb.append("AssetID,Title,Category,TokenSymbol,TokenSupply,UnitPriceUSD,TokenValueUSD,DeclaredValuationUSD,OwnerName,OwnerWallet,Status,CreatedAt\n")
        for (r in rows) {
            val titleEsc = "\"${r.title.replace("\"", "\"\"")}\""
            val catEsc = "\"${r.category.replace("\"", "\"\"")}\""
            val symEsc = "\"${r.tokenSymbol.replace("\"", "\"\"")}\""
            val ownerEsc = "\"${r.ownerName.replace("\"", "\"\"")}\""
            val walletEsc = "\"${r.ownerWallet.replace("\"", "\"\"")}\""
            val statusEsc = "\"${r.status.replace("\"", "\"\"")}\""

            sb.append("${r.assetId},")
                .append("$titleEsc,")
                .append("$catEsc,")
                .append("$symEsc,")
                .append("${r.tokenSupply},")
                .append("${r.unitPriceUsd},")
                .append("${r.tokenValueUsd},")
                .append("${r.declaredValuationUsd},")
                .append("$ownerEsc,")
                .append("$walletEsc,")
                .append("$statusEsc,")
                .append("${r.createdAtIso}\n")
        }
        return sb.toString()
    }

    fun buildJson(summary: ValuationReportSummary, rows: List<ValuationItemRow>): String {
        val root = JSONObject()
        root.put("reportId", summary.reportId)
        root.put("generatedAtIso", summary.generatedAtIso)
        root.put("systemName", "ANIKA Nexus Universal Asset Valuation Engine")
        root.put("chainId", 8453)
        root.put("network", "Base Mainnet")

        val sumObj = JSONObject()
        sumObj.put("totalAssetCount", summary.totalAssetCount)
        sumObj.put("totalPortfolioValueUsd", summary.totalPortfolioValueUsd)
        sumObj.put("totalTokenSupply", summary.totalTokenSupply)
        sumObj.put("averageUnitPriceUsd", summary.averageUnitPriceUsd)
        val catObj = JSONObject()
        summary.categories.forEach { (k, v) -> catObj.put(k, v) }
        sumObj.put("categories", catObj)
        root.put("summary", sumObj)

        val arr = JSONArray()
        for (r in rows) {
            val obj = JSONObject()
            obj.put("assetId", r.assetId)
            obj.put("title", r.title)
            obj.put("category", r.category)
            obj.put("tokenSymbol", r.tokenSymbol)
            obj.put("tokenSupply", r.tokenSupply)
            obj.put("unitPriceUsd", r.unitPriceUsd)
            obj.put("tokenValueUsd", r.tokenValueUsd)
            obj.put("declaredValuationUsd", r.declaredValuationUsd)
            obj.put("ownerName", r.ownerName)
            obj.put("ownerWallet", r.ownerWallet)
            obj.put("status", r.status)
            obj.put("createdAtIso", r.createdAtIso)
            arr.put(obj)
        }
        root.put("assets", arr)
        return root.toString(2)
    }

    fun saveReportFilesLocally(
        context: Context,
        roomAssets: List<AssetEntity>,
        portfolioAssets: List<UniversalPortfolioAsset> = emptyList()
    ): Result<Pair<File, File>> = runCatching {
        val dir = File(context.filesDir, REPORTS_SUBDIR).apply { mkdirs() }
        val rows = buildValuationRows(roomAssets, portfolioAssets)
        val summary = computeSummary(rows)

        val csvContent = buildCsv(rows)
        val jsonContent = buildJson(summary, rows)

        val timestamp = System.currentTimeMillis()
        val csvFile = File(dir, "anika_valuation_report_$timestamp.csv")
        val jsonFile = File(dir, "anika_valuation_report_$timestamp.json")

        csvFile.writeText(csvContent, Charsets.UTF_8)
        jsonFile.writeText(jsonContent, Charsets.UTF_8)

        Pair(csvFile, jsonFile)
    }
}
