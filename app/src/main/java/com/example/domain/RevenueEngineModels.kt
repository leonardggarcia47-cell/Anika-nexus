package com.example.domain

/**
 * Canonical domain models for the ANIKA INC — Revenue Generation Engine v1.0
 * and its first commercial business: ANIKA AI BUSINESS AUTOMATION.
 *
 * All monetary amounts use exact integer cents (`Long`) to prevent floating-point drift.
 * Default payment environment is strictly TEST_MODE until live payment integrations and
 * security controls are verified and explicitly authorized by a human operator.
 */

object RevenueEngineServiceIds {
    const val REVENUE_ENGINE = "anika.revenue.engine"
    const val PRODUCT_FACTORY = "anika.product.factory"
    const val CUSTOMER_ACQUISITION = "anika.customer.acquisition"
    const val SALES_COMMERCE = "anika.sales.commerce"
    const val PAYMENT_WEBHOOKS = "anika.payment.webhooks"
    const val REVENUE_LEDGER = "anika.revenue.ledger"
    const val AI_BUSINESS_AUTOMATION = "anika.ai.business.automation"
}

enum class PaymentEnvironmentMode(val badge: String, val creditsLiveVault: Boolean) {
    TEST_MODE("TEST MODE", false),
    LIVE_VERIFIED("LIVE VERIFIED", true);

    companion object {
        fun fromString(raw: String): PaymentEnvironmentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEST_MODE
    }
}

enum class TargetServiceVertical(val displayName: String) {
    HVAC("HVAC Company"),
    PLUMBING("Plumbing Business"),
    CONTRACTOR("General / Trade Contractor"),
    LOCAL_SERVICE("Local Service Company"),
    SMALL_BUSINESS("Small Business");

    companion object {
        fun fromString(raw: String): TargetServiceVertical =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SMALL_BUSINESS
    }
}

enum class LeadPipelineStage(val label: String, val isProspective: Boolean) {
    NEW("New Lead", true),
    CONTACTED("Contacted", true),
    QUALIFIED("Qualified Prospect", true),
    PROPOSAL_SENT("Proposal Sent", true),
    BOOKED("Demo Booked", true),
    CONVERTED("Customer Acquired", false),
    LOST("Closed / Lost", false);

    companion object {
        fun fromString(raw: String): LeadPipelineStage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NEW
    }
}

enum class BillingInterval(val label: String, val mrrDivisor: Int) {
    ONE_TIME("One-Time", 0),
    MONTHLY("Monthly", 1),
    ANNUAL("Annual", 12);

    companion object {
        fun fromString(raw: String): BillingInterval =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

enum class PaymentProviderType(val label: String) {
    STRIPE_TEST("Stripe (Test Mode)"),
    STRIPE_LIVE("Stripe (Live Verified)"),
    BASE_USDC("Base L2 USDC (Verified Tx)"),
    ACH_INVOICE("Verified Bank ACH / Invoice");

    companion object {
        fun fromString(raw: String): PaymentProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STRIPE_TEST
    }
}

enum class MuseCommercialWorkflow(
    val label: String,
    val requiresHumanApproval: Boolean,
    val linkedActionClass: AutonomousActionClass,
    val description: String
) {
    RESEARCH_CUSTOMERS("Research Potential Customers", false, AutonomousActionClass.RESEARCH_ANALYSIS, "Autonomous ICP & local vertical discovery (HVAC, plumbing, contractors)."),
    FIND_OPPORTUNITIES("Find Commercial Opportunities", false, AutonomousActionClass.RESEARCH_ANALYSIS, "Autonomous missed-call, booking, & service automation gap analysis."),
    DEVELOP_PRODUCT("Develop New Service Offer", false, AutonomousActionClass.RESEARCH_ANALYSIS, "Draft scope, deliverables, SLA, and onboarding checklist."),
    PREPARE_MARKETING("Prepare Marketing Material", false, AutonomousActionClass.PERFORMANCE_MONITORING, "Draft landing copy, email follow-ups & SMS templates (no external send)."),
    GENERATE_PROPOSAL("Generate Sales Proposal", false, AutonomousActionClass.RESEARCH_ANALYSIS, "Draft tailored ROI proposal for a specific prospect."),
    ANALYZE_REVENUE_PRICING("Analyze Revenue & Pricing", false, AutonomousActionClass.PERFORMANCE_MONITORING, "Evaluate margins, fee ratios, MRR & pricing tier optimizations."),
    RECOMMEND_EXPANSION("Recommend Vertical Expansion", false, AutonomousActionClass.PERFORMANCE_MONITORING, "Analyze next local service vertical or upsell package."),
    SEND_EXTERNAL_CAMPAIGN("Send External Outreach / Ad Spend", true, AutonomousActionClass.EXTERNAL_COMMITMENT, "BLOCKED until explicit human authorization (paid ads paused by default)."),
    EXECUTE_LIVE_PAYMENT_MODE("Enable Live Billing / Refund Payout", true, AutonomousActionClass.FINANCIAL_TRANSACTION, "BLOCKED until explicit human authorization & security check.")
}

data class CatalogProductSeed(
    val productId: String,
    val sku: String,
    val name: String,
    val tierLabel: String,
    val verticalFocus: String,
    val billingInterval: BillingInterval,
    val priceCents: Long,
    val setupFeeCents: Long,
    val summary: String,
    val deliverables: List<String>
)

data class WebhookVerificationResult(
    val isValid: Boolean,
    val timestampSeconds: Long,
    val reason: String,
    val computedDigestHex: String
)

/**
 * Exact 11 required Revenue Dashboard KPIs plus strictly isolated non-cash / test-mode totals.
 *
 * CRITICAL ACCOUNTING BOUNDARY:
 * - `grossRevenueCents`, `processingFeesCents`, `netOperatingIncomeCents`, `mrrCents`, and
 *   `availableCashCents` reflect ONLY verified LIVE settled receipts & POSTED ledger entries.
 * - `testModeReceiptsCents` tracks TEST_MODE sandbox captures separately so test payments NEVER
 *   masquerade as real money or inflate vault cash.
 * - `estimatedPaperValuationsCents` & `pendingInvoicesCents` NEVER mix into `availableCashCents`.
 */
data class RevenueDashboardSnapshot(
    val leadsGenerated: Int = 0,
    val prospectiveCustomers: Int = 0,
    val customersAcquired: Int = 0,
    val productsSold: Int = 0,
    val paymentsCollectedCount: Int = 0,
    val grossRevenueCents: Long = 0L,
    val expensesCents: Long = 0L,
    val processingFeesCents: Long = 0L,
    val netOperatingIncomeCents: Long = 0L,
    val mrrCents: Long = 0L,
    val availableCashCents: Long = 0L,
    // Segregated non-live / non-cash transparency counters
    val testModePaymentsCount: Int = 0,
    val testModeReceiptsCents: Long = 0L,
    val refundedCents: Long = 0L,
    val pendingInvoicesCents: Long = 0L,
    val estimatedPaperValuationsCents: Long = 0L,
    val activeSubscriptionsCount: Int = 0,
    val openSupportTicketsCount: Int = 0,
    val bookedAppointmentsCount: Int = 0,
    val pendingApprovalsCount: Int = 0
)

data class RevenueApiEndpointSpec(
    val method: String,
    val path: String,
    val auth: String,
    val serviceId: String,
    val description: String
)
