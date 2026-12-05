package com.example.domain

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.local.AssetEntity
import com.example.data.local.RpcHealthMetricEntity
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AssetLedgerPdfExporter {

    fun exportDossierPdf(
        assets: List<AssetEntity>,
        projection: ProjectionSummary,
        rpcHealth: List<RpcHealthMetricEntity>,
        outputStream: OutputStream
    ) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size at 72 DPI
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B6E5D")
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#5B6B7A")
            textSize = 10f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#0F1E2E")
            textSize = 14f
            isFakeBoldText = true
            isAntiAlias = true
        }

        var y = 40f
        val leftMargin = 40f
        val rightMargin = 555f

        // Title
        canvas.drawText("Google Anika Nexus & Garcia Holdings", leftMargin, y, titlePaint)
        y += 20f
        canvas.drawText("Sovereign Partner Submission Dossier & Asset Ledger", leftMargin, y, headingPaint)
        y += 16f
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        canvas.drawText("Generated: $dateStr · Chain ID: ${AnikaConstants.BASE_CHAIN_ID} (Base Mainnet)", leftMargin, y, subtitlePaint)
        y += 24f

        // Draw dividing line
        canvas.drawLine(leftMargin, y, rightMargin, y, paint.apply { color = Color.parseColor("#D9E0E6"); strokeWidth = 1f })
        y += 20f

        // Section 1: Organization
        canvas.drawText("1. Organization & Principal Summary", leftMargin, y, headingPaint)
        y += 18f
        paint.color = Color.BLACK
        paint.textSize = 11f
        canvas.drawText("Entity: ${AnikaConstants.ORG_NAME} (${AnikaConstants.ORG_LOCATION})", leftMargin, y, paint)
        y += 16f
        canvas.drawText("Principal Executive: ${AnikaConstants.PRINCIPAL_EXECUTIVE} (${AnikaConstants.PAYMENT_TAG})", leftMargin, y, paint)
        y += 16f
        canvas.drawText("ISRC / UPC: ${AnikaConstants.ISRC_CODE} / ${AnikaConstants.UPC_CODE} (${AnikaConstants.DISTRIBUTOR})", leftMargin, y, paint)
        y += 16f
        canvas.drawText("Payout Wallet: ${AnikaConstants.FOUNDER_WALLET_ADDRESS}", leftMargin, y, paint)
        y += 24f

        // Section 2: Projection & Split
        canvas.drawText("2. Valuation & Split Agreement (${projection.activeTier.name})", leftMargin, y, headingPaint)
        y += 18f
        val lPct = projection.activeTier.leonardPct
        val aPct = projection.activeTier.anikaPct
        canvas.drawText("Leonard G. Garcia ($lPct%): \$${String.format(Locale.US, "%,.2f", projection.leonardAnnualSplitUsd)} / yr", leftMargin, y, paint)
        y += 16f
        canvas.drawText("Anika Incorporated ($aPct%): \$${String.format(Locale.US, "%,.2f", projection.anikaAnnualSplitUsd)} / yr", leftMargin, y, paint)
        y += 16f
        canvas.drawText("Total Capitalized Valuation: \$${String.format(Locale.US, "%,.2f", projection.totalCapitalizedUsd)}", leftMargin, y, paint)
        y += 16f
        canvas.drawText("12-Month Compounded Projection (+4%/mo): \$${String.format(Locale.US, "%,.2f", projection.twelveMonthCompoundedUsd)}", leftMargin, y, paint)
        y += 28f

        // Section 3: Vault Assets Ledger
        canvas.drawText("3. Tokenized Vault Asset Ledger (${assets.size} assets)", leftMargin, y, headingPaint)
        y += 18f

        if (assets.isEmpty()) {
            canvas.drawText("No assets currently registered in the vault.", leftMargin, y, paint)
            y += 20f
        } else {
            assets.take(8).forEach { asset ->
                if (y > 780f) return@forEach
                val status = if (asset.isAnchored) "ANCHORED" else "PENDING"
                val line = "• ${asset.title} [${asset.tokenSymbol}]: ${asset.tokenSupply} x \$${asset.tokenUnitPriceUsd} = \$${String.format(Locale.US, "%,.2f", asset.tokenValueUsd)} [$status]"
                canvas.drawText(line, leftMargin, y, paint)
                y += 16f
                canvas.drawText("  Digest: ${asset.sha256Digest.take(36)}...", leftMargin, y, subtitlePaint)
                y += 18f
            }
        }

        y += 10f
        canvas.drawLine(leftMargin, y, rightMargin, y, paint.apply { color = Color.parseColor("#D9E0E6") })
        y += 20f

        canvas.drawText("Confidential & Sovereign Partner Dossier — Anika Inc. / Garcia Sounds", leftMargin, y, subtitlePaint)

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }
}
