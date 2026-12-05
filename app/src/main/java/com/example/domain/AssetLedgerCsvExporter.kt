package com.example.domain

import com.example.data.local.AssetEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AssetLedgerCsvExporter {
    fun buildCsv(assets: List<AssetEntity>): String {
        val sb = StringBuilder()
        sb.append("ID,Title,Category,ValuationUSD,TokenSymbol,TokenSupply,TokenUnitPriceUSD,TokenTotalValueUSD,IsAnchored,AnchorTxHash,Sha256Digest,CreatedAt\n")
        
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        for (a in assets) {
            val titleEsc = "\"${a.title.replace("\"", "\"\"")}\""
            val categoryEsc = "\"${a.category.replace("\"", "\"\"")}\""
            val symbolEsc = "\"${a.tokenSymbol.replace("\"", "\"\"")}\""
            val txHashEsc = "\"${(a.anchorTxHash ?: "").replace("\"", "\"\"")}\""
            val digestEsc = "\"${a.sha256Digest.replace("\"", "\"\"")}\""
            val dateStr = dateFormat.format(Date(a.createdAt))
            
            sb.append("${a.id},")
                .append("$titleEsc,")
                .append("$categoryEsc,")
                .append("${a.valuationUsd},")
                .append("$symbolEsc,")
                .append("${a.tokenSupply},")
                .append("${a.tokenUnitPriceUsd},")
                .append("${a.tokenValueUsd},")
                .append("${a.isAnchored},")
                .append("$txHashEsc,")
                .append("$digestEsc,")
                .append("$dateStr\n")
        }
        return sb.toString()
    }
}
