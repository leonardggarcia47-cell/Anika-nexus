package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.repository.AnikaRepository
import com.example.domain.FinanceDepartment
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.ui.screens.FinanceCfoAiService
import com.example.ui.screens.FinanceDepartmentScreen
import com.example.ui.screens.FinanceDepartmentUiState
import com.example.ui.theme.AnikaNexusTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceDepartmentRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: AnikaRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AnikaRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room v5 seeds baseline finance budgets, creates invoice, and auto-posts revenue when paid`() = runBlocking {
        val (budgetsSeeded, entriesSeeded) = repo.seedBaselineFinanceIfEmpty()
        assertEquals(5, budgetsSeeded)
        assertEquals(5, entriesSeeded)

        val invoiceResult = repo.createFinanceInvoice(
            clientName = "Apex Sync Agency",
            clientEmail = "ap@apexsync.test",
            department = FinanceDepartment.GARCIA_SOUNDS.label,
            lineItemDescription = "Trailer Sync Master License",
            subtotalUsd = 5_000.0,
            taxRatePct = 10.0,
            paymentTerms = "Net 30"
        )
        assertTrue(invoiceResult.isSuccess)
        val invoice = invoiceResult.getOrThrow()
        assertEquals(5_500.0, invoice.totalUsd, 0.01)

        repo.updateFinanceInvoiceStatus(invoice, FinanceInvoiceStatus.PAID)
        val allEntries = repo.financeLedgerEntries.first()
        assertEquals(6, allEntries.size)
        assertTrue(allEntries.any { it.referenceCode == invoice.invoiceNumber && it.entryType == FinanceEntryType.REVENUE.name && it.amountUsd == 5_500.0 })
    }

    @Test
    fun `structured CFO advice parser decodes Gemini JSON payload accurately`() {
        val rawJson = """
            {
              "executiveHeadline": "Strong net margin with healthy runway.",
              "treasuryHealthScore": 88,
              "topActionItems": ["Collect open JumpStr AR", "Transfer Q4 tax reserve"],
              "costSavingsOpportunities": ["Consolidate idle Cloud Run instances"],
              "riskFlags": ["Q4 Base R&D near 80% cap"],
              "recommendedReserveTransferUsd": 4250.50
            }
        """.trimIndent()

        val parsed = FinanceCfoAiService.parseStructuredAdviceJson(rawJson)
        assertEquals(88, parsed.treasuryHealthScore)
        assertEquals("Strong net margin with healthy runway.", parsed.executiveHeadline)
        assertEquals(2, parsed.topActionItems.size)
        assertEquals(1, parsed.riskFlags.size)
        assertEquals(4250.50, parsed.recommendedReserveTransferUsd, 0.001)
    }

    @Test
    fun `finance department screen renders all 6 tabs cleanly`() {
        val entries = FinanceDepartmentEngine.buildBaselineLedgerEntries()
        val budgets = FinanceDepartmentEngine.buildBaselineBudgets()
        val pnl = FinanceDepartmentEngine.computeIncomeStatement(entries)
        val bs = FinanceDepartmentEngine.computeBalanceSheet(entries, emptyList(), emptyList())
        val variances = FinanceDepartmentEngine.computeBudgetVariances(budgets, entries)

        composeTestRule.setContent {
            AnikaNexusTheme {
                FinanceDepartmentScreen(
                    state = FinanceDepartmentUiState(
                        entries = entries,
                        budgets = budgets,
                        incomeStatement = pnl,
                        balanceSheet = bs,
                        budgetVariances = variances
                    ),
                    onNavigateBack = {},
                    onSeedBaselineFinance = {},
                    onAddLedgerEntry = { _, _, _, _, _, _, _, _ -> },
                    onUpdateLedgerStatus = { _, _ -> },
                    onDeleteLedgerEntry = {},
                    onCreateInvoice = { _, _, _, _, _, _, _ -> },
                    onUpdateInvoiceStatus = { _, _ -> },
                    onDeleteInvoice = {},
                    onUpsertBudget = { _, _, _, _ -> },
                    onUpdateForecastParams = { _, _, _ -> },
                    onCalculateWaterfall = { _, _, _, _ -> },
                    onRecalculateTax = { _, _, _ -> },
                    onAskGeminiCfo = { _, _ -> },
                    onDismissMessage = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("finance_department_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("finance_overview_list").performScrollToNode(hasTestTag("btn_finance_export_pdf"))
        composeTestRule.onNodeWithTag("btn_finance_export_pdf").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_tab_1").performClick()
        composeTestRule.onNodeWithText("POST GENERAL LEDGER ENTRY").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_tab_2").performClick()
        composeTestRule.onNodeWithText("CREATE CLIENT INVOICE & AR").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_tab_3").performClick()
        composeTestRule.onNodeWithText("DEPARTMENT BUDGETS & VARIANCE").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_tab_4").performClick()
        composeTestRule.onNodeWithText("TAX PROVISION & RESERVE ESTIMATOR").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_tab_5").performClick()
        composeTestRule.onNodeWithText("GOOGLE GEMINI CFO CONTROLLER").assertIsDisplayed()
    }
}
