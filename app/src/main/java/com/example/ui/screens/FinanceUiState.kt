package com.example.ui.screens

import com.example.data.local.FinanceBudgetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.domain.BalanceSheetSummary
import com.example.domain.CashFlowRunwayForecast
import com.example.domain.DepartmentBudgetVariance
import com.example.domain.FinanceCfoStructuredAdvice
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.IncomeStatementSummary
import com.example.domain.QuarterlyTaxProvisionEstimate
import com.example.domain.RoyaltyWaterfallResult

data class FinanceDepartmentUiState(
    val entries: List<FinanceLedgerEntryEntity> = emptyList(),
    val invoices: List<FinanceInvoiceEntity> = emptyList(),
    val budgets: List<FinanceBudgetEntity> = emptyList(),
    val incomeStatement: IncomeStatementSummary = FinanceDepartmentEngine.computeIncomeStatement(emptyList()),
    val balanceSheet: BalanceSheetSummary = FinanceDepartmentEngine.computeBalanceSheet(emptyList(), emptyList(), emptyList()),
    val budgetVariances: List<DepartmentBudgetVariance> = emptyList(),
    val openingCashUsd: Double = 25_000.0,
    val avgMonthlyRevenueUsd: Double = 18_500.0,
    val avgMonthlyBurnUsd: Double = 8_500.0,
    val runwayForecast: CashFlowRunwayForecast = FinanceDepartmentEngine.computeCashFlowRunway(25_000.0, 18_500.0, 8_500.0),
    val taxEstimate: QuarterlyTaxProvisionEstimate = FinanceDepartmentEngine.estimateQuarterlyTaxProvision(0.0, 0.0),
    val royaltyWaterfall: RoyaltyWaterfallResult = FinanceDepartmentEngine.computeRoyaltyWaterfall(10_000.0, 12.0, 15.0),
    val isGeneratingCfoAdvice: Boolean = false,
    val cfoStreamingText: String = "",
    val cfoStructuredAdvice: FinanceCfoStructuredAdvice? = null,
    val cfoModelUsed: String? = null,
    val cfoError: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)
