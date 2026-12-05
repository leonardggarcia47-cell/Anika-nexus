package com.example

import com.example.data.local.AssetEntity
import com.example.data.local.FinanceBudgetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceDepartment
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryStatus
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.domain.SplitAgreementEngine
import com.example.ui.screens.FinanceCfoAiService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceDepartmentEngineTest {

    @Test
    fun `income statement and balance sheet compute exact Anika Inc totals`() {
        val entries = listOf(
            FinanceLedgerEntryEntity(
                entryType = FinanceEntryType.REVENUE.name,
                accountCode = "4000",
                accountName = "Sync Revenue",
                department = FinanceDepartment.GARCIA_SOUNDS.label,
                counterparty = "JumpStr",
                amountUsd = 20_000.0,
                status = FinanceEntryStatus.RECONCILED.name
            ),
            FinanceLedgerEntryEntity(
                entryType = FinanceEntryType.EXPENSE.name,
                accountCode = "5000",
                accountName = "Cloud Compute",
                department = FinanceDepartment.GOOGLE_CLOUD_AI.label,
                counterparty = "Google Cloud",
                amountUsd = 5_000.0,
                status = FinanceEntryStatus.PENDING.name
            ),
            FinanceLedgerEntryEntity(
                entryType = FinanceEntryType.RESERVE.name,
                accountCode = "2100",
                accountName = "Tax Reserve",
                department = FinanceDepartment.EXECUTIVE_G_AND_A.label,
                counterparty = "Reserve",
                amountUsd = 2_000.0,
                status = FinanceEntryStatus.RECONCILED.name
            )
        )
        val invoices = listOf(
            FinanceInvoiceEntity(
                invoiceNumber = "INV-ANIKA-2026-0001",
                clientName = "Studio Partner",
                department = FinanceDepartment.GARCIA_SOUNDS.label,
                lineItemDescription = "Sync License",
                subtotalUsd = 3_000.0,
                taxRatePct = 0.0,
                totalUsd = 3_000.0,
                status = FinanceInvoiceStatus.SENT.name
            )
        )
        val assets = listOf(
            AssetEntity(
                title = "Catalog Vol 1",
                category = "Music",
                valuationUsd = 50_000.0,
                tokenSymbol = "GARCIA",
                tokenSupply = 10000.0,
                tokenUnitPriceUsd = 5.0,
                tokenValueUsd = 50_000.0,
                sha256Digest = "abc"
            )
        )

        val pnl = FinanceDepartmentEngine.computeIncomeStatement(entries)
        assertEquals(20_000.0, pnl.grossRevenueUsd, 0.001)
        assertEquals(5_000.0, pnl.operatingExpensesUsd, 0.001)
        assertEquals(15_000.0, pnl.netOperatingIncomeUsd, 0.001)
        assertEquals(75.0, pnl.netProfitMarginPct, 0.01)

        val bs = FinanceDepartmentEngine.computeBalanceSheet(entries, invoices, assets, openingCashUsd = 10_000.0)
        // cash = 10k + 20k - 5k - 2k = 23k
        assertEquals(23_000.0, bs.cashAndTreasuryUsd, 0.001)
        assertEquals(3_000.0, bs.accountsReceivableUsd, 0.001)
        assertEquals(50_000.0, bs.ipCatalogAssetsUsd, 0.001)
        assertEquals(76_000.0, bs.totalAssetsUsd, 0.001)
        // liabilities = 5k pending AP + 2k tax reserve = 7k
        assertEquals(7_000.0, bs.totalLiabilitiesUsd, 0.001)
        assertEquals(69_000.0, bs.ownersEquityUsd, 0.001)
    }

    @Test
    fun `budget variance flags ON_TRACK, NEAR_CAP, and OVER_BUDGET accurately`() {
        val budgets = listOf(
            FinanceBudgetEntity(id = 1, department = FinanceDepartment.GARCIA_SOUNDS.label, fiscalQuarter = "Q4-2026", allocatedUsd = 10_000.0),
            FinanceBudgetEntity(id = 2, department = FinanceDepartment.GOOGLE_CLOUD_AI.label, fiscalQuarter = "Q4-2026", allocatedUsd = 5_000.0),
            FinanceBudgetEntity(id = 3, department = FinanceDepartment.BASE_L2_RD.label, fiscalQuarter = "Q4-2026", allocatedUsd = 2_000.0)
        )
        val entries = listOf(
            FinanceLedgerEntryEntity(entryType = "EXPENSE", accountCode = "5100", accountName = "Ops", department = FinanceDepartment.GARCIA_SOUNDS.label, counterparty = "A", amountUsd = 4_000.0),
            FinanceLedgerEntryEntity(entryType = "EXPENSE", accountCode = "5000", accountName = "GCP", department = FinanceDepartment.GOOGLE_CLOUD_AI.label, counterparty = "B", amountUsd = 4_200.0),
            FinanceLedgerEntryEntity(entryType = "EXPENSE", accountCode = "5200", accountName = "R&D", department = FinanceDepartment.BASE_L2_RD.label, counterparty = "C", amountUsd = 2_400.0)
        )

        val variances = FinanceDepartmentEngine.computeBudgetVariances(budgets, entries)
        assertEquals(BudgetHealthStatus.ON_TRACK, variances[0].health)
        assertEquals(BudgetHealthStatus.NEAR_CAP, variances[1].health)
        assertEquals(BudgetHealthStatus.OVER_BUDGET, variances[2].health)
    }

    @Test
    fun `royalty waterfall and tax provision compute deterministic distributions`() {
        val wf = FinanceDepartmentEngine.computeRoyaltyWaterfall(
            grossPoolUsd = 10_000.0,
            distributorFeePct = 10.0,
            reserveWithholdingPct = 20.0,
            tier = SplitAgreementEngine.TIER_GOOGLE_NEXUS
        )
        // 10k - 1k dist = 9k; 20% of 9k = 1.8k reserve; net = 7.2k -> 50/40/10 = 3600 / 2880 / 720
        assertEquals(1_000.0, wf.distributorFeeUsd, 0.01)
        assertEquals(1_800.0, wf.reserveWithholdingUsd, 0.01)
        assertEquals(7_200.0, wf.netDistributableUsd, 0.01)
        assertEquals(3_600.0, wf.leonardPayoutUsd, 0.01)
        assertEquals(2_880.0, wf.anikaPayoutUsd, 0.01)
        assertEquals(720.0, wf.googleReservePayoutUsd, 0.01)

        val tax = FinanceDepartmentEngine.estimateQuarterlyTaxProvision(
            grossRevenueUsd = 100_000.0,
            deductibleExpensesUsd = 40_000.0,
            federalRatePct = 21.0,
            waStateBoRatePct = 1.5,
            selfEmploymentPct = 7.65,
            alreadyReservedUsd = 5_000.0
        )
        assertEquals(60_000.0, tax.netTaxableProfitUsd, 0.01)
        assertEquals(12_600.0, tax.federalProvisionUsd, 0.01)
        assertEquals(1_500.0, tax.waStateBoProvisionUsd, 0.01)
        assertEquals(4_590.0, tax.selfEmploymentReserveUsd, 0.01)
        assertEquals(18_690.0, tax.totalEstimatedProvisionUsd, 0.01)
        assertEquals(13_690.0, tax.remainingReserveGapUsd, 0.01)
    }

    @Test
    fun `finance CSV export and formatted invoice document contain accurate accounting rows`() {
        val invoice = FinanceInvoiceEntity(
            invoiceNumber = "INV-ANIKA-2026-0007",
            clientName = "Warner Sync Group",
            clientEmail = "licensing@warner.test",
            department = FinanceDepartment.GARCIA_SOUNDS.label,
            lineItemDescription = "Suno Master #01 Sync Clearance",
            subtotalUsd = 10_000.0,
            taxRatePct = 5.0,
            totalUsd = 10_500.0,
            paymentTerms = "Net 30",
            status = FinanceInvoiceStatus.SENT.name
        )
        val formatted = FinanceDepartmentEngine.formatInvoiceDocument(invoice)
        assertTrue(formatted.contains("INV-ANIKA-2026-0007"))
        assertTrue(formatted.contains("Warner Sync Group"))
        assertTrue(formatted.contains("$10,500.00"))

        val entries = FinanceDepartmentEngine.buildBaselineLedgerEntries()
        val budgets = FinanceDepartmentEngine.buildBaselineBudgets()
        val variances = FinanceDepartmentEngine.computeBudgetVariances(budgets, entries)
        val csv = FinanceDepartmentEngine.exportFinanceCsv(entries, listOf(invoice), variances)
        assertTrue(csv.contains("JumpStr Digital Distribution"))
        assertTrue(csv.contains("LEDGER"))
        assertTrue(csv.contains("INVOICE"))
        assertTrue(csv.contains("BUDGET"))
    }
}
