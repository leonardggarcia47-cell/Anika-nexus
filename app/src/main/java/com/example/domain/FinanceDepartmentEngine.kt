package com.example.domain

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.local.AssetEntity
import com.example.data.local.FinanceBudgetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class FinanceDepartment(val label: String, val costCenterCode: String) {
    GARCIA_SOUNDS("Garcia Sounds Audio", "CC-101"),
    GOOGLE_CLOUD_AI("Google Cloud & Gemini AI", "CC-201"),
    BASE_L2_RD("Base L2 R&D & Tooling", "CC-301"),
    LEGAL_IP_OPS("Legal, IP & Distribution", "CC-401"),
    EXECUTIVE_G_AND_A("Executive & G&A Treasury", "CC-501");

    companion object {
        fun fromLabel(raw: String): FinanceDepartment =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: EXECUTIVE_G_AND_A
    }
}

enum class FinanceEntryType(val label: String) {
    REVENUE("Revenue"),
    EXPENSE("Operating Expense"),
    TRANSFER("Internal Transfer"),
    RESERVE("Tax / Compliance Reserve");

    companion object {
        fun fromName(raw: String): FinanceEntryType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: EXPENSE
    }
}

enum class FinanceEntryStatus(val label: String) {
    POSTED("POSTED"),
    PENDING("PENDING"),
    RECONCILED("RECONCILED")
}

enum class FinanceInvoiceStatus(val label: String) {
    DRAFT("DRAFT"),
    SENT("SENT"),
    PAID("PAID"),
    VOID("VOID")
}

enum class BudgetHealthStatus(val label: String) {
    ON_TRACK("ON TRACK"),
    NEAR_CAP("NEAR CAP"),
    OVER_BUDGET("OVER BUDGET")
}

data class ChartAccount(
    val code: String,
    val name: String,
    val category: String
)

data class IncomeStatementSummary(
    val grossRevenueUsd: Double,
    val operatingExpensesUsd: Double,
    val taxAndReservesUsd: Double,
    val internalTransfersUsd: Double,
    val netOperatingIncomeUsd: Double,
    val netProfitMarginPct: Double,
    val operatingExpenseRatioPct: Double,
    val revenueByDepartment: Map<String, Double>,
    val expenseByDepartment: Map<String, Double>
)

data class BalanceSheetSummary(
    val cashAndTreasuryUsd: Double,
    val accountsReceivableUsd: Double,
    val ipCatalogAssetsUsd: Double,
    val totalAssetsUsd: Double,
    val pendingPayablesUsd: Double,
    val taxReserveLiabilityUsd: Double,
    val totalLiabilitiesUsd: Double,
    val ownersEquityUsd: Double,
    val workingCapitalUsd: Double,
    val currentRatio: Double
)

data class CashFlowRunwayForecast(
    val startingTreasuryUsd: Double,
    val avgMonthlyRevenueUsd: Double,
    val avgMonthlyBurnUsd: Double,
    val netMonthlyCashFlowUsd: Double,
    val runwayMonthsLabel: String,
    val breakEvenRevenueUsd: Double,
    val projected12MonthTreasuryUsd: Double
)

data class DepartmentBudgetVariance(
    val budgetId: Long,
    val department: String,
    val fiscalQuarter: String,
    val allocatedUsd: Double,
    val actualSpentUsd: Double,
    val remainingUsd: Double,
    val utilizationPct: Double,
    val health: BudgetHealthStatus
)

data class RoyaltyWaterfallResult(
    val grossPoolUsd: Double,
    val distributorFeeUsd: Double,
    val reserveWithholdingUsd: Double,
    val netDistributableUsd: Double,
    val tierName: String,
    val leonardPayoutUsd: Double,
    val anikaPayoutUsd: Double,
    val googleReservePayoutUsd: Double
)

data class QuarterlyTaxProvisionEstimate(
    val grossTaxableIncomeUsd: Double,
    val deductibleExpensesUsd: Double,
    val netTaxableProfitUsd: Double,
    val federalProvisionUsd: Double,
    val waStateBoProvisionUsd: Double,
    val selfEmploymentReserveUsd: Double,
    val totalEstimatedProvisionUsd: Double,
    val effectiveRatePct: Double,
    val recommendedQuarterlyTransferUsd: Double,
    val alreadyReservedUsd: Double,
    val remainingReserveGapUsd: Double
)

data class FinanceCfoStructuredAdvice(
    val executiveHeadline: String,
    val treasuryHealthScore: Int,
    val topActionItems: List<String>,
    val costSavingsOpportunities: List<String>,
    val riskFlags: List<String>,
    val recommendedReserveTransferUsd: Double
)

object FinanceDepartmentEngine {

    val CHART_OF_ACCOUNTS = listOf(
        ChartAccount("1000", "Operating Treasury Cash", "Asset"),
        ChartAccount("1100", "Accounts Receivable (AR)", "Asset"),
        ChartAccount("1200", "Garcia Sounds IP Capital", "Asset"),
        ChartAccount("2000", "Accounts Payable (AP)", "Liability"),
        ChartAccount("2100", "Tax & Compliance Reserve", "Liability"),
        ChartAccount("3000", "Owner Equity (Leonard G. Garcia)", "Equity"),
        ChartAccount("4000", "Sync & Streaming Royalties", "Revenue"),
        ChartAccount("4100", "Google AI Studio & Software Licensing", "Revenue"),
        ChartAccount("5000", "Google Cloud & Gemini Compute", "Expense"),
        ChartAccount("5100", "Audio Mastering & Distribution Ops", "Expense"),
        ChartAccount("5200", "Legal, Audit & Corporate G&A", "Expense")
    )

    val DEFAULT_FISCAL_QUARTER = "Q4-2026"

    fun computeIncomeStatement(entries: List<FinanceLedgerEntryEntity>): IncomeStatementSummary {
        var revenue = 0.0
        var expenses = 0.0
        var reserves = 0.0
        var transfers = 0.0
        val revByDept = linkedMapOf<String, Double>()
        val expByDept = linkedMapOf<String, Double>()

        for (entry in entries) {
            val amount = max(0.0, entry.amountUsd)
            when (FinanceEntryType.fromName(entry.entryType)) {
                FinanceEntryType.REVENUE -> {
                    revenue += amount
                    revByDept[entry.department] = (revByDept[entry.department] ?: 0.0) + amount
                }
                FinanceEntryType.EXPENSE -> {
                    expenses += amount
                    expByDept[entry.department] = (expByDept[entry.department] ?: 0.0) + amount
                }
                FinanceEntryType.RESERVE -> reserves += amount
                FinanceEntryType.TRANSFER -> transfers += amount
            }
        }

        val netIncome = revenue - expenses
        val marginPct = if (revenue > 0.0) (netIncome / revenue) * 100.0 else 0.0
        val opExRatio = if (revenue > 0.0) (expenses / revenue) * 100.0 else 0.0

        return IncomeStatementSummary(
            grossRevenueUsd = revenue,
            operatingExpensesUsd = expenses,
            taxAndReservesUsd = reserves,
            internalTransfersUsd = transfers,
            netOperatingIncomeUsd = netIncome,
            netProfitMarginPct = marginPct,
            operatingExpenseRatioPct = opExRatio,
            revenueByDepartment = revByDept,
            expenseByDepartment = expByDept
        )
    }

    fun computeBalanceSheet(
        entries: List<FinanceLedgerEntryEntity>,
        invoices: List<FinanceInvoiceEntity>,
        vaultAssets: List<AssetEntity>,
        openingCashUsd: Double = 25_000.0
    ): BalanceSheetSummary {
        val pnl = computeIncomeStatement(entries)
        val cash = max(0.0, openingCashUsd + pnl.grossRevenueUsd - pnl.operatingExpensesUsd - pnl.taxAndReservesUsd)
        val ar = invoices
            .filter { it.status.equals(FinanceInvoiceStatus.SENT.name, ignoreCase = true) }
            .sumOf { max(0.0, it.totalUsd) }
        val ipCapital = vaultAssets.sumOf { max(0.0, it.valuationUsd) }
        val totalAssets = cash + ar + ipCapital

        val pendingPayables = entries
            .filter {
                FinanceEntryType.fromName(it.entryType) == FinanceEntryType.EXPENSE &&
                    it.status.equals(FinanceEntryStatus.PENDING.name, ignoreCase = true)
            }
            .sumOf { max(0.0, it.amountUsd) }
        val taxReserveLiability = pnl.taxAndReservesUsd
        val totalLiabilities = pendingPayables + taxReserveLiability
        val ownersEquity = totalAssets - totalLiabilities
        val currentAssets = cash + ar
        val workingCapital = currentAssets - totalLiabilities
        val currentRatio = if (totalLiabilities > 0.0) currentAssets / totalLiabilities else 99.9

        return BalanceSheetSummary(
            cashAndTreasuryUsd = cash,
            accountsReceivableUsd = ar,
            ipCatalogAssetsUsd = ipCapital,
            totalAssetsUsd = totalAssets,
            pendingPayablesUsd = pendingPayables,
            taxReserveLiabilityUsd = taxReserveLiability,
            totalLiabilitiesUsd = totalLiabilities,
            ownersEquityUsd = ownersEquity,
            workingCapitalUsd = workingCapital,
            currentRatio = currentRatio
        )
    }

    fun computeCashFlowRunway(
        startingTreasuryUsd: Double,
        avgMonthlyRevenueUsd: Double,
        avgMonthlyBurnUsd: Double
    ): CashFlowRunwayForecast {
        val safeTreasury = max(0.0, startingTreasuryUsd)
        val safeRev = max(0.0, avgMonthlyRevenueUsd)
        val safeBurn = max(0.0, avgMonthlyBurnUsd)
        val netMonthly = safeRev - safeBurn

        val runwayLabel = when {
            netMonthly >= 0.0 -> "Cash-Flow Positive (Self-Sustaining)"
            safeTreasury <= 0.0 -> "0.0 months"
            else -> String.format(Locale.US, "%.1f months", safeTreasury / (-netMonthly))
        }
        val projected12Mo = max(0.0, safeTreasury + (netMonthly * 12.0))

        return CashFlowRunwayForecast(
            startingTreasuryUsd = safeTreasury,
            avgMonthlyRevenueUsd = safeRev,
            avgMonthlyBurnUsd = safeBurn,
            netMonthlyCashFlowUsd = netMonthly,
            runwayMonthsLabel = runwayLabel,
            breakEvenRevenueUsd = safeBurn,
            projected12MonthTreasuryUsd = projected12Mo
        )
    }

    fun computeBudgetVariances(
        budgets: List<FinanceBudgetEntity>,
        entries: List<FinanceLedgerEntryEntity>
    ): List<DepartmentBudgetVariance> {
        val spentByDept = entries
            .filter { FinanceEntryType.fromName(it.entryType) == FinanceEntryType.EXPENSE }
            .groupBy { it.department }
            .mapValues { (_, list) -> list.sumOf { max(0.0, it.amountUsd) } }

        return budgets.map { budget ->
            val spent = spentByDept[budget.department] ?: 0.0
            val allocated = max(0.01, budget.allocatedUsd)
            val remaining = budget.allocatedUsd - spent
            val utilPct = (spent / allocated) * 100.0
            val health = when {
                utilPct > 100.0 -> BudgetHealthStatus.OVER_BUDGET
                utilPct >= 80.0 -> BudgetHealthStatus.NEAR_CAP
                else -> BudgetHealthStatus.ON_TRACK
            }
            DepartmentBudgetVariance(
                budgetId = budget.id,
                department = budget.department,
                fiscalQuarter = budget.fiscalQuarter,
                allocatedUsd = budget.allocatedUsd,
                actualSpentUsd = spent,
                remainingUsd = remaining,
                utilizationPct = utilPct,
                health = health
            )
        }
    }

    fun computeRoyaltyWaterfall(
        grossPoolUsd: Double,
        distributorFeePct: Double,
        reserveWithholdingPct: Double,
        tier: SplitTier = SplitAgreementEngine.TIER_GOOGLE_NEXUS
    ): RoyaltyWaterfallResult {
        val safeGross = max(0.0, grossPoolUsd)
        val safeDistPct = distributorFeePct.coerceIn(0.0, 50.0)
        val safeReservePct = reserveWithholdingPct.coerceIn(0.0, 50.0)

        val distFee = safeGross * (safeDistPct / 100.0)
        val afterDist = max(0.0, safeGross - distFee)
        val reserve = afterDist * (safeReservePct / 100.0)
        val distributable = max(0.0, afterDist - reserve)

        return RoyaltyWaterfallResult(
            grossPoolUsd = safeGross,
            distributorFeeUsd = distFee,
            reserveWithholdingUsd = reserve,
            netDistributableUsd = distributable,
            tierName = tier.shortLabel,
            leonardPayoutUsd = distributable * (tier.leonardPct / 100.0),
            anikaPayoutUsd = distributable * (tier.anikaPct / 100.0),
            googleReservePayoutUsd = distributable * (tier.googlePlatformPct / 100.0)
        )
    }

    /**
     * Advisory corporate accounting & tax reserve estimator (US Federal + WA State B&O advisory).
     * Never represents official tax filing or government agency affiliation.
     */
    fun estimateQuarterlyTaxProvision(
        grossRevenueUsd: Double,
        deductibleExpensesUsd: Double,
        federalRatePct: Double = 21.0,
        waStateBoRatePct: Double = 1.5,
        selfEmploymentPct: Double = 7.65,
        alreadyReservedUsd: Double = 0.0
    ): QuarterlyTaxProvisionEstimate {
        val safeRev = max(0.0, grossRevenueUsd)
        val safeExp = max(0.0, deductibleExpensesUsd)
        val taxableProfit = max(0.0, safeRev - safeExp)

        val federal = taxableProfit * (federalRatePct.coerceIn(0.0, 45.0) / 100.0)
        val waBo = safeRev * (waStateBoRatePct.coerceIn(0.0, 5.0) / 100.0)
        val payrollReserve = taxableProfit * (selfEmploymentPct.coerceIn(0.0, 20.0) / 100.0)
        val total = federal + waBo + payrollReserve
        val effectiveRate = if (safeRev > 0.0) (total / safeRev) * 100.0 else 0.0
        val quarterly = total / 4.0
        val gap = max(0.0, total - max(0.0, alreadyReservedUsd))

        return QuarterlyTaxProvisionEstimate(
            grossTaxableIncomeUsd = safeRev,
            deductibleExpensesUsd = safeExp,
            netTaxableProfitUsd = taxableProfit,
            federalProvisionUsd = federal,
            waStateBoProvisionUsd = waBo,
            selfEmploymentReserveUsd = payrollReserve,
            totalEstimatedProvisionUsd = total,
            effectiveRatePct = effectiveRate,
            recommendedQuarterlyTransferUsd = quarterly,
            alreadyReservedUsd = max(0.0, alreadyReservedUsd),
            remainingReserveGapUsd = gap
        )
    }

    fun generateInvoiceNumber(existingCount: Int, year: Int = 2026): String {
        val seq = (existingCount + 1).toString().padStart(4, '0')
        return "INV-ANIKA-$year-$seq"
    }

    fun formatInvoiceDocument(invoice: FinanceInvoiceEntity): String {
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val issuedStr = df.format(Date(invoice.issuedAt))
        val dueStr = df.format(Date(invoice.dueAt))
        val taxUsd = invoice.totalUsd - invoice.subtotalUsd
        return buildString {
            appendLine("====================================================")
            appendLine("ANIKA INCORPORATED · GARCIA HOLDINGS LLC")
            appendLine("Corporate Finance & Licensing Billing Statement")
            appendLine("Elk Plain, WA · Principal: ${AnikaConstants.PRINCIPAL_EXECUTIVE}")
            appendLine("====================================================")
            appendLine("Invoice Number : ${invoice.invoiceNumber}")
            appendLine("Status         : ${invoice.status}")
            appendLine("Issued / Due   : $issuedStr -> $dueStr (${invoice.paymentTerms})")
            appendLine("Department     : ${invoice.department}")
            appendLine("Bill To        : ${invoice.clientName} (${invoice.clientEmail.ifBlank { "No email" }})")
            appendLine("----------------------------------------------------")
            appendLine("Description    : ${invoice.lineItemDescription}")
            appendLine("Subtotal       : $${String.format(Locale.US, "%,.2f", invoice.subtotalUsd)}")
            appendLine("Tax (${String.format(Locale.US, "%.2f", invoice.taxRatePct)}%)  : $${String.format(Locale.US, "%,.2f", taxUsd)}")
            appendLine("TOTAL DUE      : $${String.format(Locale.US, "%,.2f", invoice.totalUsd)} USD")
            appendLine("====================================================")
            appendLine("Advisory accounting invoice document — Anika Finance Dept.")
        }
    }

    fun buildBaselineBudgets(nowMillis: Long = System.currentTimeMillis()): List<FinanceBudgetEntity> = listOf(
        FinanceBudgetEntity(
            department = FinanceDepartment.GARCIA_SOUNDS.label,
            fiscalQuarter = DEFAULT_FISCAL_QUARTER,
            allocatedUsd = 18_500.0,
            notes = "44-track Suno WAV mastering, ISRC/DDEX release ops, studio hardware",
            updatedAt = nowMillis
        ),
        FinanceBudgetEntity(
            department = FinanceDepartment.GOOGLE_CLOUD_AI.label,
            fiscalQuarter = DEFAULT_FISCAL_QUARTER,
            allocatedUsd = 12_000.0,
            notes = "Firebase Firestore, Cloud Storage, Gemini AI Logic & Cloud Run gateway",
            updatedAt = nowMillis
        ),
        FinanceBudgetEntity(
            department = FinanceDepartment.BASE_L2_RD.label,
            fiscalQuarter = DEFAULT_FISCAL_QUARTER,
            allocatedUsd = 9_500.0,
            notes = "Base Sepolia/Mainnet read tooling, GSMC2 Solidity audits & RPC ops",
            updatedAt = nowMillis
        ),
        FinanceBudgetEntity(
            department = FinanceDepartment.LEGAL_IP_OPS.label,
            fiscalQuarter = DEFAULT_FISCAL_QUARTER,
            allocatedUsd = 8_000.0,
            notes = "Copyright filings, sync licensing contracts, JumpStr distribution audit",
            updatedAt = nowMillis
        ),
        FinanceBudgetEntity(
            department = FinanceDepartment.EXECUTIVE_G_AND_A.label,
            fiscalQuarter = DEFAULT_FISCAL_QUARTER,
            allocatedUsd = 10_000.0,
            notes = "Corporate CPA advisory, compliance reserves & general admin",
            updatedAt = nowMillis
        )
    )

    fun buildBaselineLedgerEntries(nowMillis: Long = System.currentTimeMillis()): List<FinanceLedgerEntryEntity> = listOf(
        FinanceLedgerEntryEntity(
            entryType = FinanceEntryType.REVENUE.name,
            accountCode = "4000",
            accountName = "Sync & Streaming Royalties",
            department = FinanceDepartment.GARCIA_SOUNDS.label,
            counterparty = "JumpStr Digital Distribution",
            amountUsd = 14_800.0,
            memo = "Q4 catalog streaming & sync royalty settlement (${AnikaConstants.ISRC_CODE})",
            referenceCode = "SETTLE-JS-2026-01",
            status = FinanceEntryStatus.RECONCILED.name,
            entryDateMillis = nowMillis,
            createdAt = nowMillis
        ),
        FinanceLedgerEntryEntity(
            entryType = FinanceEntryType.REVENUE.name,
            accountCode = "4100",
            accountName = "Google AI Studio & Software Licensing",
            department = FinanceDepartment.GOOGLE_CLOUD_AI.label,
            counterparty = "Enterprise Partner Retainer",
            amountUsd = 22_500.0,
            memo = "ANIKA Mobile AI Studio enterprise engineering milestone",
            referenceCode = "REV-ANIKA-2026-02",
            status = FinanceEntryStatus.POSTED.name,
            entryDateMillis = nowMillis,
            createdAt = nowMillis
        ),
        FinanceLedgerEntryEntity(
            entryType = FinanceEntryType.EXPENSE.name,
            accountCode = "5000",
            accountName = "Google Cloud & Gemini Compute",
            department = FinanceDepartment.GOOGLE_CLOUD_AI.label,
            counterparty = "Google Cloud Platform",
            amountUsd = 3_420.0,
            memo = "Firebase, Cloud Run & Gemini AI inference metered usage",
            referenceCode = "GCP-INV-4491",
            status = FinanceEntryStatus.RECONCILED.name,
            entryDateMillis = nowMillis,
            createdAt = nowMillis
        ),
        FinanceLedgerEntryEntity(
            entryType = FinanceEntryType.EXPENSE.name,
            accountCode = "5100",
            accountName = "Audio Mastering & Distribution Ops",
            department = FinanceDepartment.GARCIA_SOUNDS.label,
            counterparty = "Garcia Sounds Mastering Lab",
            amountUsd = 4_950.0,
            memo = "48kHz PCM WAV remastering & DDEX metadata package",
            referenceCode = "GS-PO-2026-09",
            status = FinanceEntryStatus.POSTED.name,
            entryDateMillis = nowMillis,
            createdAt = nowMillis
        ),
        FinanceLedgerEntryEntity(
            entryType = FinanceEntryType.RESERVE.name,
            accountCode = "2100",
            accountName = "Tax & Compliance Reserve",
            department = FinanceDepartment.EXECUTIVE_G_AND_A.label,
            counterparty = "Anika Internal Tax Reserve Ledger",
            amountUsd = 5_200.0,
            memo = "Quarterly Federal + WA State B&O accounting reserve allocation",
            referenceCode = "TAX-RSV-Q4",
            status = FinanceEntryStatus.RECONCILED.name,
            entryDateMillis = nowMillis,
            createdAt = nowMillis
        )
    )

    fun exportFinanceCsv(
        entries: List<FinanceLedgerEntryEntity>,
        invoices: List<FinanceInvoiceEntity>,
        variances: List<DepartmentBudgetVariance>
    ): String {
        val df = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("# ANIKA INCORPORATED CORPORATE FINANCE EXPORT")
        sb.appendLine("RECORD_KIND,ID_OR_NUM,TYPE_OR_STATUS,DEPARTMENT,COUNTERPARTY_OR_CLIENT,ACCOUNT,AMOUNT_USD,MEMO_OR_QUARTER,TIMESTAMP_UTC")

        for (e in entries) {
            sb.appendLine(
                listOf(
                    "LEDGER",
                    e.referenceCode.ifBlank { e.id.toString() },
                    "${e.entryType}/${e.status}",
                    csvCell(e.department),
                    csvCell(e.counterparty),
                    csvCell("${e.accountCode} ${e.accountName}"),
                    String.format(Locale.US, "%.2f", e.amountUsd),
                    csvCell(e.memo),
                    df.format(Date(e.entryDateMillis))
                ).joinToString(",")
            )
        }

        for (inv in invoices) {
            sb.appendLine(
                listOf(
                    "INVOICE",
                    csvCell(inv.invoiceNumber),
                    inv.status,
                    csvCell(inv.department),
                    csvCell(inv.clientName),
                    csvCell(inv.paymentTerms),
                    String.format(Locale.US, "%.2f", inv.totalUsd),
                    csvCell(inv.lineItemDescription),
                    df.format(Date(inv.issuedAt))
                ).joinToString(",")
            )
        }

        for (v in variances) {
            sb.appendLine(
                listOf(
                    "BUDGET",
                    csvCell(v.fiscalQuarter),
                    v.health.label,
                    csvCell(v.department),
                    "Allocated vs Actual",
                    String.format(Locale.US, "%.1f%% used", v.utilizationPct),
                    String.format(Locale.US, "%.2f", v.allocatedUsd),
                    csvCell("Spent=${String.format(Locale.US, "%.2f", v.actualSpentUsd)} Remaining=${String.format(Locale.US, "%.2f", v.remainingUsd)}"),
                    df.format(Date())
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportFinancialPackagePdf(
        pnl: IncomeStatementSummary,
        balanceSheet: BalanceSheetSummary,
        taxEstimate: QuarterlyTaxProvisionEstimate,
        variances: List<DepartmentBudgetVariance>,
        entries: List<FinanceLedgerEntryEntity>,
        outputStream: OutputStream
    ) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B6E5D")
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#0F1E2E")
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#5B6B7A")
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D9E0E6")
            strokeWidth = 1f
        }

        var y = 40f
        val left = 40f
        val right = 555f
        val fmtDate = SimpleDateFormat("yyyy-MM-dd HH:mm z", Locale.US).format(Date())

        canvas.drawText("GOOGLE ANIKA INC · CORPORATE FINANCE PACKAGE", left, y, titlePaint)
        y += 18f
        canvas.drawText("${AnikaConstants.ORG_NAME} · ${AnikaConstants.ORG_LOCATION} · Generated $fmtDate", left, y, mutedPaint)
        y += 14f
        canvas.drawLine(left, y, right, y, linePaint)
        y += 20f

        canvas.drawText("1. Income Statement (P&L Summary)", left, y, headingPaint)
        y += 16f
        canvas.drawText("Gross Revenue: ${usd(pnl.grossRevenueUsd)} · Operating Expenses: ${usd(pnl.operatingExpensesUsd)}", left, y, bodyPaint)
        y += 14f
        canvas.drawText("Net Operating Income: ${usd(pnl.netOperatingIncomeUsd)} (${pct(pnl.netProfitMarginPct)} margin) · Reserves: ${usd(pnl.taxAndReservesUsd)}", left, y, bodyPaint)
        y += 22f

        canvas.drawText("2. Balance Sheet & Treasury Snapshot", left, y, headingPaint)
        y += 16f
        canvas.drawText("Operating Cash: ${usd(balanceSheet.cashAndTreasuryUsd)} · Accounts Receivable: ${usd(balanceSheet.accountsReceivableUsd)}", left, y, bodyPaint)
        y += 14f
        canvas.drawText("IP Catalog Capital: ${usd(balanceSheet.ipCatalogAssetsUsd)} · Total Assets: ${usd(balanceSheet.totalAssetsUsd)}", left, y, bodyPaint)
        y += 14f
        canvas.drawText("Total Liabilities: ${usd(balanceSheet.totalLiabilitiesUsd)} · Owner's Equity: ${usd(balanceSheet.ownersEquityUsd)} · Current Ratio: ${String.format(Locale.US, "%.2fx", balanceSheet.currentRatio)}", left, y, bodyPaint)
        y += 22f

        canvas.drawText("3. Quarterly Tax & Compliance Reserve Estimate (Advisory Only)", left, y, headingPaint)
        y += 16f
        canvas.drawText("Taxable Profit: ${usd(taxEstimate.netTaxableProfitUsd)} · Est. Total Provision: ${usd(taxEstimate.totalEstimatedProvisionUsd)} (${pct(taxEstimate.effectiveRatePct)})", left, y, bodyPaint)
        y += 14f
        canvas.drawText("Quarterly Transfer Target: ${usd(taxEstimate.recommendedQuarterlyTransferUsd)} · Already Reserved: ${usd(taxEstimate.alreadyReservedUsd)} · Gap: ${usd(taxEstimate.remainingReserveGapUsd)}", left, y, bodyPaint)
        y += 22f

        canvas.drawText("4. Department Budgets (${variances.size} cost centers)", left, y, headingPaint)
        y += 16f
        variances.take(6).forEach { v ->
            if (y < 760f) {
                canvas.drawText("• ${v.department} [${v.fiscalQuarter}]: Spent ${usd(v.actualSpentUsd)} / ${usd(v.allocatedUsd)} (${pct(v.utilizationPct)}) — ${v.health.label}", left, y, bodyPaint)
                y += 14f
            }
        }
        y += 10f

        canvas.drawText("5. Recent General Ledger Entries (${entries.size} total)", left, y, headingPaint)
        y += 16f
        entries.take(8).forEach { e ->
            if (y < 795f) {
                canvas.drawText("• [${e.entryType}] ${e.accountCode} · ${e.counterparty.take(28)} · ${usd(e.amountUsd)} (${e.status})", left, y, bodyPaint)
                y += 14f
            }
        }

        y = 816f
        canvas.drawLine(left, y - 12f, right, y - 12f, linePaint)
        canvas.drawText("Internal Corporate Accounting Package — Advisory reporting only; consult licensed CPA for filings.", left, y, mutedPaint)

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    private fun csvCell(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
    private fun usd(v: Double): String = "$${String.format(Locale.US, "%,.2f", v)}"
    private fun pct(v: Double): String = "${String.format(Locale.US, "%.1f", v)}%"
}
