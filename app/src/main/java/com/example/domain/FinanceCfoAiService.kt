package com.example.ui.screens

import com.example.data.local.FinanceInvoiceEntity
import com.example.domain.AnikaConstants
import com.example.domain.BalanceSheetSummary
import com.example.domain.CashFlowRunwayForecast
import com.example.domain.DepartmentBudgetVariance
import com.example.domain.FinanceCfoStructuredAdvice
import com.example.domain.IncomeStatementSummary
import com.example.domain.QuarterlyTaxProvisionEstimate
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import org.json.JSONObject
import java.util.Locale

/**
 * Google Gemini Financial Controller & CFO Advisory helper backed by Firebase AI Logic.
 * Uses Gemini 4 Hydrogen (ThinkingLevel.LOW) with automatic split-timeout failover
 * to Gemini 3.5 Flash-Lite (ThinkingLevel.MINIMAL).
 */
object FinanceCfoAiService {

    private val cfoAdviceSchema = Schema.obj(
        properties = mapOf(
            "executiveHeadline" to Schema.string(description = "Concise 1-sentence executive finance summary"),
            "treasuryHealthScore" to Schema.integer(description = "Overall financial health score from 0 to 100"),
            "topActionItems" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 prioritized corporate finance action items"
            ),
            "costSavingsOpportunities" to Schema.array(
                items = Schema.string(),
                description = "Concrete cost optimization or budget reallocation suggestions"
            ),
            "riskFlags" to Schema.array(
                items = Schema.string(),
                description = "Cashflow, AR, tax reserve, or budget overrun risk warnings"
            ),
            "recommendedReserveTransferUsd" to Schema.double(description = "Recommended dollar reserve transfer based on current data")
        )
    )

    val primaryTextModel: GenerativeModel by lazy {
        GeminiFailoverHelper.createTextModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW
        )
    }

    val fallbackTextModel: GenerativeModel by lazy {
        GeminiFailoverHelper.createTextModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL
        )
    }

    val primaryJsonModel: GenerativeModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = cfoAdviceSchema,
            maxTokens = 4096
        )
    }

    val fallbackJsonModel: GenerativeModel by lazy {
        GeminiFailoverHelper.createJsonModel(
            modelName = GeminiFailoverHelper.FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = cfoAdviceSchema,
            maxTokens = 4096
        )
    }

    fun buildLiveFinanceContextPrompt(
        userQuestion: String,
        pnl: IncomeStatementSummary,
        balanceSheet: BalanceSheetSummary,
        runway: CashFlowRunwayForecast,
        variances: List<DepartmentBudgetVariance>,
        invoices: List<FinanceInvoiceEntity>,
        taxEstimate: QuarterlyTaxProvisionEstimate
    ): String {
        val openArCount = invoices.count { !it.status.equals("PAID", true) && !it.status.equals("VOID", true) }
        val budgetSummary = variances.joinToString("\n") { v ->
            "- ${v.department} (${v.fiscalQuarter}): Allocated $${fmt(v.allocatedUsd)}, Spent $${fmt(v.actualSpentUsd)}, Status=${v.health.label}"
        }.ifBlank { "- No departmental budgets configured yet." }

        return """
            You are the Corporate Financial Controller & CFO Advisory Copilot for ${AnikaConstants.ORG_NAME} (${AnikaConstants.ORG_LOCATION}, Principal: ${AnikaConstants.PRINCIPAL_EXECUTIVE}).
            Analyze the following live corporate accounting snapshot and give clear, quantitative, actionable corporate finance guidance.
            Include an explicit reminder that estimates are corporate accounting advisory only (not official tax filing or regulated investment/lending advice).

            LIVE ANIKA INC FINANCIAL SNAPSHOT:
            - Gross Revenue: $${fmt(pnl.grossRevenueUsd)}
            - Operating Expenses: $${fmt(pnl.operatingExpensesUsd)}
            - Net Operating Income: $${fmt(pnl.netOperatingIncomeUsd)} (Margin: ${String.format(Locale.US, "%.1f", pnl.netProfitMarginPct)}%)
            - Operating Cash & Treasury: $${fmt(balanceSheet.cashAndTreasuryUsd)}
            - Accounts Receivable (Open Invoices: $openArCount): $${fmt(balanceSheet.accountsReceivableUsd)}
            - IP Catalog Capital: $${fmt(balanceSheet.ipCatalogAssetsUsd)}
            - Total Liabilities / Reserves: $${fmt(balanceSheet.totalLiabilitiesUsd)}
            - Owner's Equity: $${fmt(balanceSheet.ownersEquityUsd)}
            - Current Ratio: ${String.format(Locale.US, "%.2f", balanceSheet.currentRatio)}x
            - Monthly Runway Forecast: ${runway.runwayMonthsLabel} (Projected 12m Treasury: $${fmt(runway.projected12MonthTreasuryUsd)})
            - Estimated Annual Tax Provision: $${fmt(taxEstimate.totalEstimatedProvisionUsd)} | Remaining Reserve Gap: $${fmt(taxEstimate.remainingReserveGapUsd)}

            DEPARTMENT BUDGETS:
            $budgetSummary

            REQUEST / QUESTION:
            $userQuestion
        """.trimIndent()
    }

    fun parseStructuredAdviceJson(rawJson: String): FinanceCfoStructuredAdvice {
        val obj = JSONObject(rawJson)
        val actionsArr = obj.optJSONArray("topActionItems")
        val savingsArr = obj.optJSONArray("costSavingsOpportunities")
        val risksArr = obj.optJSONArray("riskFlags")

        return FinanceCfoStructuredAdvice(
            executiveHeadline = obj.optString("executiveHeadline", "Anika Inc Financial Control Brief"),
            treasuryHealthScore = obj.optInt("treasuryHealthScore", 75).coerceIn(0, 100),
            topActionItems = List(actionsArr?.length() ?: 0) { i -> actionsArr!!.optString(i) }.filter { it.isNotBlank() },
            costSavingsOpportunities = List(savingsArr?.length() ?: 0) { i -> savingsArr!!.optString(i) }.filter { it.isNotBlank() },
            riskFlags = List(risksArr?.length() ?: 0) { i -> risksArr!!.optString(i) }.filter { it.isNotBlank() },
            recommendedReserveTransferUsd = obj.optDouble("recommendedReserveTransferUsd", 0.0)
        )
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%,.2f", v)
}
