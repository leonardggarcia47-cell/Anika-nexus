package com.example.domain

import com.example.util.AppBuilderSecurityGuard
import java.util.Locale
import kotlin.math.max

/**
 * Unified operating-picture engine for ANIKA NEXUS — MASTER CONTROL.
 *
 * Enforces the strict 3-state engineering reporting requirement:
 * - IMPLEMENTED: Actual code and persistent functionality exist.
 * - TESTED: Evidence of successful automated tests is available.
 * - PENDING: Dependencies, credentials, approvals, or external deployment remain outstanding.
 *
 * Zero simulated balances, zero invented revenue, and zero claims of completed external deployments.
 */
enum class OperationalReadinessState(val label: String, val definition: String) {
    TESTED("TESTED", "Evidence of successful automated tests is available."),
    IMPLEMENTED("IMPLEMENTED", "Actual code and persistent functionality exist."),
    PENDING("PENDING", "Dependencies, credentials, approvals, or external deployment remain outstanding.");
}

data class MasterControlPriorityItem(
    val rank: Int,
    val systemName: String,
    val requiredOutcome: String,
    val state: OperationalReadinessState,
    val targetRoute: String,
    val targetRevenueTab: Int? = null,
    val evidenceNote: String,
    val pendingBlocker: String? = null
)

data class MasterControlPillar(
    val id: String,
    val name: String,
    val roleLabel: String,
    val state: OperationalReadinessState,
    val targetRoute: String,
    val targetRevenueTab: Int? = null,
    val summary: String
)

data class RevenueOpportunityLine(
    val opportunityId: String,
    val productId: String,
    val sku: String,
    val category: String,
    val title: String,
    val targetCustomer: String,
    val billingInterval: BillingInterval,
    val priceCents: Long,
    val setupFeeCents: Long,
    val estimatedDirectCostCents: Long,
    val state: OperationalReadinessState,
    val summary: String,
    val deliverables: List<String>,
    val isComplianceGated: Boolean = false,
    val gateChecklist: List<String> = emptyList(),
    val targetRoute: String = "revenue_engine"
)

data class UnitEconomicsSnapshot(
    val priceCents: Long,
    val directCostCents: Long,
    val processingFeeCents: Long,
    val grossMarginCents: Long,
    val contributionMarginCents: Long,
    val grossMarginPercent: Double,
    val netMarginPercent: Double
)

object MasterControlOperatingEngine {

    /**
     * All 6 ranked execution priorities converting existing ANIKA INC technology
     * into measurable, revenue-generating operations.
     */
    fun buildExecutionPriorities(
        activeCatalogCount: Int,
        livePaymentsCount: Int,
        pendingApprovalsCount: Int,
        isSignedIn: Boolean
    ): List<MasterControlPriorityItem> = listOf(
        MasterControlPriorityItem(
            rank = 1,
            systemName = "Revenue Engine",
            requiredOutcome = "Real revenue streams, pricing, margins and payment collection",
            state = OperationalReadinessState.TESTED,
            targetRoute = "revenue_engine",
            targetRevenueTab = 1,
            evidenceNote = "$activeCatalogCount catalog offer(s), CRM, HMAC-SHA256 webhook verification, 11 isolated KPIs, $livePaymentsCount live verified payment(s).",
            pendingBlocker = "Live Stripe publishable key in AI Studio Secrets & Cloud Run backend webhook secret required to move off TEST_MODE."
        ),
        MasterControlPriorityItem(
            rank = 2,
            systemName = "Super Build",
            requiredOutcome = "Integrate UCC, financial instruments, banking services and vaults",
            state = OperationalReadinessState.TESTED,
            targetRoute = "super_build_hub",
            evidenceNote = "14 UCC articles (incl. WA RCW 62A), 11 commercial categories, double-pledge guard & 4 zero-balance vaults tested.",
            pendingBlocker = "Live external bank ACH settlement rails & licensed attorney review remain PENDING."
        ),
        MasterControlPriorityItem(
            rank = 3,
            systemName = "Meta Muse v9.1",
            requiredOutcome = "Coordinate services, agents, tasks and execution",
            state = OperationalReadinessState.TESTED,
            targetRoute = "meta_muse_v9",
            evidenceNote = "${MetaMuseBackbone.canonicalServiceRegistry.size} canonical services registered, persistent Room v${MetaMuseBackbone.ROOM_VERSION_MIGRATED} queue, $pendingApprovalsCount approval gate(s) awaiting review.",
            pendingBlocker = "External outreach and paid ad spend remain PAUSED pending explicit human approval."
        ),
        MasterControlPriorityItem(
            rank = 4,
            systemName = "Launchly",
            requiredOutcome = "Resolve deployment dependencies and launch",
            state = OperationalReadinessState.PENDING,
            targetRoute = "app_builder_command",
            evidenceNote = "App builder connector & project registry tests pass (13/13); Launchly external hosting/release dependencies tracked.",
            pendingBlocker = "External Cloud Run API deployment, Firebase Hosting upload, and manual Play Console release remain PENDING."
        ),
        MasterControlPriorityItem(
            rank = 5,
            systemName = "Creator Intelligence",
            requiredOutcome = "Convert music, videos and audience into monetization",
            state = OperationalReadinessState.IMPLEMENTED,
            targetRoute = "garcia_sounds",
            evidenceNote = "Suno catalog, audio studio, video tools, and paid licensing offers implemented in-app.",
            pendingBlocker = if (isSignedIn) "External distributor payout connectors & audience analytics feeds PENDING." else "Google Sign-In + external distributor payout connectors PENDING."
        ),
        MasterControlPriorityItem(
            rank = 6,
            systemName = "Blockchain Engine",
            requiredOutcome = "Secure settlement, transaction records and Base integration",
            state = OperationalReadinessState.IMPLEMENTED,
            targetRoute = "base_dev",
            evidenceNote = "Base L2 RPC client, Solidity workspace, wallet flows, and tx-hash verification implemented.",
            pendingBlocker = "On-chain settlements stay unconfirmed until an externally signed 0x transaction receipt is verified on Base."
        )
    )

    /**
     * Exact 8 coordinated subsystems under ANIKA NEXUS — MASTER CONTROL
     * feeding into VERIFIED BUSINESS OPERATIONS (Customers · Transactions · Revenue · Reconciliation).
     */
    val architecturePillars: List<MasterControlPillar> = listOf(
        MasterControlPillar(
            id = "PILLAR_META_MUSE",
            name = "Meta Muse",
            roleLabel = "AI workforce",
            state = OperationalReadinessState.TESTED,
            targetRoute = "meta_muse_v9",
            summary = "Orchestrates 45 shared services, autonomous research drafts & approval gates."
        ),
        MasterControlPillar(
            id = "PILLAR_REVENUE",
            name = "Revenue Engine",
            roleLabel = "Income operations",
            state = OperationalReadinessState.TESTED,
            targetRoute = "revenue_engine",
            targetRevenueTab = 1,
            summary = "Catalog pricing, margins, CRM pipeline, checkout, webhooks & digital receipts."
        ),
        MasterControlPillar(
            id = "PILLAR_UCC",
            name = "UCC Engine",
            roleLabel = "Commercial instruments",
            state = OperationalReadinessState.TESTED,
            targetRoute = "super_build_hub",
            summary = "UCC Art. 1–12 reference (WA RCW 62A) & draft instrument lifecycle validation."
        ),
        MasterControlPillar(
            id = "PILLAR_VAULT",
            name = "Universal Vault",
            roleLabel = "Asset accounting",
            state = OperationalReadinessState.TESTED,
            targetRoute = "financial_instruments",
            summary = "Strict cash segregation, zero-balance vaults & integer-cent ledger postings."
        ),
        MasterControlPillar(
            id = "PILLAR_BLOCKCHAIN",
            name = "Blockchain",
            roleLabel = "Base settlement",
            state = OperationalReadinessState.IMPLEMENTED,
            targetRoute = "base_dev",
            summary = "Base L2 RPC health, wallet links & verified transaction hash tracking."
        ),
        MasterControlPillar(
            id = "PILLAR_CREATOR",
            name = "Creator Intelligence",
            roleLabel = "Audience monetization",
            state = OperationalReadinessState.IMPLEMENTED,
            targetRoute = "garcia_sounds",
            summary = "Suno music catalog, mastering tools & video distribution monetization."
        ),
        MasterControlPillar(
            id = "PILLAR_LEGAL",
            name = "Legal Engine",
            roleLabel = "Compliance & research",
            state = OperationalReadinessState.TESTED,
            targetRoute = "super_build_hub",
            summary = "Live keyless Federal Register / eCFR / CourtListener search & 11-pt Sentinel."
        ),
        MasterControlPillar(
            id = "PILLAR_LAUNCH",
            name = "Launch Engine",
            roleLabel = "Deployment & distribution",
            state = OperationalReadinessState.PENDING,
            targetRoute = "app_builder_command",
            summary = "Launchly / Lovable / Replit / GitHub release orchestration (hosting pending)."
        )
    )

    /**
     * The 5 immediate revenue opportunities specified in the execution brief.
     * Offers 1–4 can be published directly into `rev_products` (still billed in TEST_MODE by default).
     * Offer 5 (Audience Rewards / Lamborghini campaign) is strictly compliance-gated PENDING and
     * CANNOT be published to checkout until legal terms, escrow funding & fulfillment are complete.
     */
    val immediateRevenueOpportunities: List<RevenueOpportunityLine> = listOf(
        RevenueOpportunityLine(
            opportunityId = "OPP_MUSIC_MONETIZATION",
            productId = "PROD_MUSIC_SYNC_LIC",
            sku = "ANIKA-MUS-SYNC-1X",
            category = "Music",
            title = "Suno Catalog Commercial Sync & Video License",
            targetCustomer = "YouTubers, indie brands, local businesses & video editors",
            billingInterval = BillingInterval.ONE_TIME,
            priceCents = 14_900L, // $149.00
            setupFeeCents = 0L,
            estimatedDirectCostCents = 1_800L, // $18.00 delivery/rights check
            state = OperationalReadinessState.IMPLEMENTED,
            summary = "Non-exclusive commercial track license from the Garcia Sounds / Suno catalog bundled with cleared video distribution assets.",
            deliverables = listOf(
                "WAV + MP3 master stems for commercial video use",
                "Written non-exclusive sync license certificate",
                "YouTube / social content-ID clearance record",
                "Rights provenance SHA-256 verification digest"
            ),
            targetRoute = "garcia_sounds"
        ),
        RevenueOpportunityLine(
            opportunityId = "OPP_CREATOR_SERVICES",
            productId = "PROD_CREATOR_SUITE_MO",
            sku = "ANIKA-CRT-SVC-MO",
            category = "Creator Services",
            title = "Creator Monetization & Distribution Retainer",
            targetCustomer = "Independent musicians, podcasters & video creators",
            billingInterval = BillingInterval.MONTHLY,
            priceCents = 34_900L, // $349.00/mo
            setupFeeCents = 19_900L, // $199.00 setup
            estimatedDirectCostCents = 8_500L, // $85.00 est. compute/ops
            state = OperationalReadinessState.IMPLEMENTED,
            summary = "Monthly workflow package covering content formatting, release scheduling, link-in-bio sales page, and basic revenue analytics.",
            deliverables = listOf(
                "4 monthly release packages (audio + short-form video cuts)",
                "Metadata tagging & catalog rights inventory",
                "Lead/fan capture page with digital checkout",
                "Monthly revenue & cost reconciliation summary"
            ),
            targetRoute = "garcia_sounds"
        ),
        RevenueOpportunityLine(
            opportunityId = "OPP_DIGITAL_PRODUCTS",
            productId = "PROD_AUDIO_MASTER_1X",
            sku = "ANIKA-DIG-MAST-1X",
            category = "Digital Products",
            title = "Audio Processing, Mastering & Transcoding Pack",
            targetCustomer = "Artists, studios, agencies & video producers",
            billingInterval = BillingInterval.ONE_TIME,
            priceCents = 7_900L, // $79.00
            setupFeeCents = 0L,
            estimatedDirectCostCents = 1_200L, // $12.00 est. processing/storage
            state = OperationalReadinessState.IMPLEMENTED,
            summary = "Batch loudness normalization, stereo mastering, and multi-format transcoding (WAV, FLAC, AAC, MP3) for streaming platforms.",
            deliverables = listOf(
                "Up to 3 tracks mastered to streaming LUFS targets",
                "Multi-format delivery (24-bit WAV, FLAC, 320k MP3)",
                "Broadcast-safe HD video audio mux check",
                "48-hour turnaround & digital receipt"
            ),
            targetRoute = "garcia_sounds"
        ),
        RevenueOpportunityLine(
            opportunityId = "OPP_FINTECH_SAAS",
            productId = "PROD_FINTECH_VAULT_MO",
            sku = "ANIKA-FIN-SOFT-MO",
            category = "Financial Technology",
            title = "Compliant Instrument & Vault Management License",
            targetCustomer = "Small businesses, finance teams & commercial operators",
            billingInterval = BillingInterval.MONTHLY,
            priceCents = 49_900L, // $499.00/mo
            setupFeeCents = 99_900L, // $999.00 setup
            estimatedDirectCostCents = 9_000L, // $90.00 est. cloud/support
            state = OperationalReadinessState.TESTED,
            summary = "Software workspace for tracking commercial agreements, invoice ledgers, segregated vault records, and audit trails (software only — not a bank).",
            deliverables = listOf(
                "Segregated double-entry ledger & cash vs. receivable tracking",
                "Collateral registry with double-pledge protection",
                "11-point Compliance Sentinel checklist & approval logs",
                "JSON/Markdown audit export & HMAC webhook verification"
            ),
            targetRoute = "financial_instruments"
        ),
        RevenueOpportunityLine(
            opportunityId = "OPP_AUDIENCE_REWARDS",
            productId = "LOCKED_LAMBO_CAMPAIGN",
            sku = "GATED-REWARD-PENDING",
            category = "Audience Rewards",
            title = "Lamborghini Promotional Campaign (Locked)",
            targetCustomer = "Verified audience campaign (NOT active for purchases)",
            billingInterval = BillingInterval.ONE_TIME,
            priceCents = 0L,
            setupFeeCents = 0L,
            estimatedDirectCostCents = 0L,
            state = OperationalReadinessState.PENDING,
            summary = "Strictly paused pre-launch planning record. Cannot accept entries, payments, or publish to checkout until full legal terms, escrow funding, bonding, and fulfillment are established.",
            deliverables = emptyList(),
            isComplianceGated = true,
            gateChecklist = listOf(
                "Official sweepstakes / promotion rules drafted & approved by licensed counsel",
                "Verified prize escrow funding & dealership acquisition contract",
                "State bonding / registration filings completed where legally required",
                "Fulfillment logistics, IRS 1099-MISC tax process & free alternate entry (AMOE) verified"
            ),
            targetRoute = "super_build_hub"
        )
    )

    /**
     * Exact integer-cent unit-economics calculator for pricing & margin validation.
     */
    fun computeUnitEconomics(
        priceCents: Long,
        directCostCents: Long,
        provider: PaymentProviderType
    ): UnitEconomicsSnapshot {
        val safePrice = max(0L, priceCents)
        val safeCost = max(0L, directCostCents)
        val fee = RevenueEngineCore.estimateProcessingFeeCents(safePrice, provider)
        val grossMargin = safePrice - safeCost
        val contribution = safePrice - safeCost - fee
        val grossPct = if (safePrice > 0L) (grossMargin.toDouble() / safePrice.toDouble()) * 100.0 else 0.0
        val netPct = if (safePrice > 0L) (contribution.toDouble() / safePrice.toDouble()) * 100.0 else 0.0
        return UnitEconomicsSnapshot(
            priceCents = safePrice,
            directCostCents = safeCost,
            processingFeeCents = fee,
            grossMarginCents = grossMargin,
            contributionMarginCents = contribution,
            grossMarginPercent = grossPct,
            netMarginPercent = netPct
        )
    }

    /**
     * Counts components across priorities, pillars, and opportunities strictly using the 3-state taxonomy.
     */
    fun summarizeStates(
        priorities: List<MasterControlPriorityItem>,
        pillars: List<MasterControlPillar> = architecturePillars,
        opportunities: List<RevenueOpportunityLine> = immediateRevenueOpportunities
    ): Map<OperationalReadinessState, Int> {
        val all = priorities.map { it.state } + pillars.map { it.state } + opportunities.map { it.state }
        return OperationalReadinessState.entries.associateWith { st -> all.count { it == st } }
    }

    /**
     * Generates a truthful Markdown operating brief using ONLY IMPLEMENTED / TESTED / PENDING states
     * and live Room database snapshot numbers.
     */
    fun buildMasterControlBriefMarkdown(
        dashboard: RevenueDashboardSnapshot,
        mode: PaymentEnvironmentMode,
        activeCatalogCount: Int,
        isSignedIn: Boolean
    ): String {
        val fmt = FinancialInstrumentEngine::formatUsdFromCents
        val priorities = buildExecutionPriorities(
            activeCatalogCount = activeCatalogCount,
            livePaymentsCount = dashboard.paymentsCollectedCount,
            pendingApprovalsCount = dashboard.pendingApprovalsCount,
            isSignedIn = isSignedIn
        )
        val counts = summarizeStates(priorities)
        return buildString {
            appendLine("# ANIKA NEXUS — MASTER CONTROL OPERATING BRIEF")
            appendLine("- Package: `${MetaMuseBackbone.PLATFORM_PACKAGE_ACTUAL}` · Room v${MetaMuseBackbone.ROOM_VERSION_MIGRATED}")
            appendLine("- Payment Mode: `${mode.badge}` (no simulated balances counted as real cash)")
            appendLine("- 3-State Summary: `TESTED=${counts[OperationalReadinessState.TESTED]}` · `IMPLEMENTED=${counts[OperationalReadinessState.IMPLEMENTED]}` · `PENDING=${counts[OperationalReadinessState.PENDING]}`")
            appendLine()
            appendLine("## Verified Business Operations (Live Room Snapshot)")
            appendLine("- Customers Acquired: `${dashboard.customersAcquired}`")
            appendLine("- Live Verified Transactions: `${dashboard.paymentsCollectedCount}` (Test-Mode sandbox: `${dashboard.testModePaymentsCount}` / `${fmt(dashboard.testModeReceiptsCents)}`)")
            appendLine("- Live Gross Revenue: `${fmt(dashboard.grossRevenueCents)}` · MRR: `${fmt(dashboard.mrrCents)}`")
            appendLine("- Reconciled Available Cash: `${fmt(dashboard.availableCashCents)}` · Net Operating Income: `${fmt(dashboard.netOperatingIncomeCents)}`")
            appendLine()
            appendLine("## Execution Priorities (1–6)")
            priorities.forEach { p ->
                appendLine("${p.rank}. **${p.systemName}** `[${p.state.label}]` — ${p.requiredOutcome}")
                appendLine("   - Evidence: ${p.evidenceNote}")
                if (p.pendingBlocker != null) appendLine("   - Pending: ${p.pendingBlocker}")
            }
            appendLine()
            appendLine("## Unified Architecture Pillars (8)")
            architecturePillars.forEach { pil ->
                appendLine("- **${pil.name}** (${pil.roleLabel}) `[${pil.state.label}]` — ${pil.summary}")
            }
            appendLine()
            appendLine("## Immediate Revenue Opportunities (5)")
            immediateRevenueOpportunities.forEach { opp ->
                if (opp.isComplianceGated) {
                    appendLine("- **${opp.category}: ${opp.title}** `[${opp.state.label} — LOCKED]` — Requires counsel-approved terms, escrow funding & fulfillment before activation.")
                } else {
                    val econ = computeUnitEconomics(opp.priceCents, opp.estimatedDirectCostCents, PaymentProviderType.STRIPE_LIVE)
                    appendLine(
                        "- **${opp.category}: ${opp.title}** `[${opp.state.label}]` — ${fmt(opp.priceCents)} (${opp.billingInterval.label}), est. net margin ${String.format(Locale.US, "%.1f%%", econ.netMarginPercent)} (${fmt(econ.contributionMarginCents)}/unit)"
                    )
                }
            }
        }.let { AppBuilderSecurityGuard.redactSecrets(it) }
    }
}
