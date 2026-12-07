package com.example

import com.example.domain.FinancialSuperPlatformEngine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.ToolCallStatus
import com.example.domain.SharedBuilderIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM test suite for ANIKA Nexus Financial Super Platform 2.0.
 */
class FinancialSuperPlatformTest {

    @Test
    fun universalFinancialAccountsAreLoaded() {
        val accounts = FinancialSuperPlatformEngine.getPlatformAccounts()
        assertTrue(accounts.isNotEmpty())
        assertTrue(accounts.any { it.providerType == "STRIPE" })
        assertTrue(accounts.any { it.providerType == "COINBASE" })
        assertTrue(accounts.any { it.providerType == "ANIKA_TREASURY" })
    }

    @Test
    fun stripeCommerceCheckoutProcessing() {
        val tx = FinancialSuperPlatformEngine.processStripeCheckout("pi_test_999", 150000L, "ANIKA-PRO", "founder@anika.example")
        assertEquals("pi_test_999", tx.paymentIntentId)
        assertEquals(150000L, tx.amountCents)
        assertEquals("SUCCEEDED", tx.status)
        assertTrue(tx.webhookVerified)
    }

    @Test
    fun anikaCapitalFinancingApplication() {
        val loan = FinancialSuperPlatformEngine.submitAnikaCapitalFinancing("APP-2026-01", "Anika Inc", 50000000L, "IP_ASSET")
        assertEquals("APP-2026-01", loan.applicationId)
        assertEquals("APPROVED", loan.status)
        assertTrue(loan.requestedAmountCents > 0)
    }

    @Test
    fun ipLiquidatorValuationSeparation() {
        val valRecord = FinancialSuperPlatformEngine.evaluateIpLiquidatorAsset("IP-99", "Garcia Symphony", 200000.0)
        assertEquals(200000.0, valRecord.ownerDeclaredValuationUsd, 0.01)
        assertEquals(150000.0, valRecord.independentAppraisalUsd, 0.01)
        assertFalse(valRecord.collateralPledged)
        assertTrue(valRecord.financingEligible)
    }

    @Test
    fun baseMainnetTransactionPolicyEnforcement() {
        val validTx = FinancialSuperPlatformEngine.verifyBaseMainnetTransaction("0x123", "0xabc", "0xdef", "10000000000000000") // 0.01 ETH
        assertTrue(validTx.withinPolicyCaps)
        assertTrue(validTx.verifiedReceipt)

        val invalidTx = FinancialSuperPlatformEngine.verifyBaseMainnetTransaction("0x456", "0xabc", "0xdef", "100000000000000000") // 0.10 ETH
        assertFalse(invalidTx.withinPolicyCaps)
        assertFalse(invalidTx.verifiedReceipt)
    }

    @Test
    fun doubleEntryAccountingLedgerPosting() {
        val entry = FinancialSuperPlatformEngine.postDoubleEntryJournal("JE-2026-001", "Cash", "Revenue", 5000.0, "Subscription Revenue")
        assertEquals("JE-2026-001", entry.entryId)
        assertEquals("Cash", entry.debitAccount)
        assertEquals("Revenue", entry.creditAccount)
        assertTrue(entry.balanced)
    }

    @Test
    fun creatorGarciaSoundsRoyaltyCalculation() {
        val royalty = FinancialSuperPlatformEngine.calculateCreatorRoyalties("CAT-05", "Garcia Anthem", 1000000L)
        assertEquals(4000.0, royalty.grossRoyaltyUsd, 0.01)
        assertEquals(3200.0, royalty.rightsHolderSplitUsd, 0.01)
        assertTrue(royalty.payoutScheduled)
    }

    @Test
    fun aiFinancialAgentsStrictHumanApprovalGuardrail() {
        val gemini = FinancialSuperPlatformEngine.runAiFinancialAnalysis("Gemini Financial Analyst", "Q4 Report")
        assertEquals("Gemini Financial Analyst", gemini.agentName)
        assertTrue(gemini.requiresHumanApproval)

        val muse = FinancialSuperPlatformEngine.runAiFinancialAnalysis("Muse Treasury Assistant", "Reconciliation")
        assertEquals("Muse Treasury Assistant", muse.agentName)
        assertTrue(muse.requiresHumanApproval)
    }

    @Test
    fun financialToolsRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()
        assertTrue("Registry size should be >= 37", UniversalDevToolCenterEngine.TOOL_REGISTRY.size >= 37)

        val finTools = listOf(
            "process_stripe_checkout",
            "submit_anika_capital_loan",
            "evaluate_ip_liquidator_asset",
            "verify_base_mainnet_tx",
            "post_double_entry_ledger",
            "calculate_creator_royalties",
            "run_ai_financial_analysis"
        )

        for (name in finTools) {
            val spec = UniversalDevToolCenterEngine.TOOL_REGISTRY.first { it.name == name }
            val entry = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = spec.name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.FOUNDER_HUMAN,
                callerRole = spec.minRole,
                mfaVerified = true,
                knowledgeDocs = docs,
                coordinatorTasks = tasks
            )
            assertEquals("Tool $name should execute successfully", ToolCallStatus.EXECUTED, entry.status)
            assertTrue(entry.outputSummary.isNotBlank())
        }
    }
}
