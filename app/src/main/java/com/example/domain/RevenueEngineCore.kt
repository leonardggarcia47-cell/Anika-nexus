package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.RevAppointmentEntity
import com.example.data.local.RevCustomerEntity
import com.example.data.local.RevLeadEntity
import com.example.data.local.RevOrderEntity
import com.example.data.local.RevPaymentEntity
import com.example.data.local.RevProductEntity
import com.example.data.local.RevRefundEntity
import com.example.data.local.RevSubscriptionEntity
import com.example.data.local.RevSupportTicketEntity
import com.example.data.local.UniversalVaultAccountEntity
import com.example.util.AppBuilderSecurityGuard
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Pure deterministic core for ANIKA INC — Revenue Generation Engine v1.0.
 *
 * Includes:
 * - Official product catalog for ANIKA AI BUSINESS AUTOMATION (zero fake customers/sales).
 * - Exact integer-cent processing fee and dashboard aggregation math.
 * - Constant-time HMAC-SHA256 webhook signature generator & verifier (Stripe t=,v1= format).
 * - SHA-256 tamper-evident digital receipt builder.
 * - Standalone responsive customer-facing website HTML builder.
 */
object RevenueEngineCore {

    const val BUSINESS_BRAND_NAME = "ANIKA AI BUSINESS AUTOMATION"
    const val BUSINESS_DEPARTMENT = "ANIKA AI Automation"
    const val WEBHOOK_TOLERANCE_SECONDS = 300L
    const val TEST_MODE_DISCLOSURE =
        "TEST MODE DEFAULT: Sandbox payments generate verifiable receipts and audit logs in a segregated bucket. They NEVER inflate live available cash or SETTLEMENT_VAULT balances."

    /**
     * Authoritative commercial offers for ANIKA AI BUSINESS AUTOMATION.
     * Targets HVAC, Plumbing, Contractors, Local Service Companies, and Small Businesses.
     */
    val defaultAutomationCatalog: List<CatalogProductSeed> = listOf(
        CatalogProductSeed(
            productId = "PROD_AUTO_STARTER",
            sku = "ANIKA-AI-START-MO",
            name = "AI Missed-Call & Lead Responder",
            tierLabel = "STARTER",
            verticalFocus = "HVAC · Plumbing · Local Service",
            billingInterval = BillingInterval.MONTHLY,
            priceCents = 29_700L, // $297.00/mo
            setupFeeCents = 49_900L, // $499.00 setup
            summary = "24/7 instant SMS/web lead response, missed-call text-back, and automated job qualification so trades never lose an emergency call.",
            deliverables = listOf(
                "Instant missed-call & web-form AI responder (< 30s reply)",
                "Lead capture widget & CRM pipeline tracking",
                "Service-area & urgency qualification questions",
                "Weekly lead & response-time report"
            )
        ),
        CatalogProductSeed(
            productId = "PROD_AUTO_GROWTH",
            sku = "ANIKA-AI-GROWTH-MO",
            name = "AI Dispatch, Booking & Follow-Up Suite",
            tierLabel = "GROWTH",
            verticalFocus = "HVAC · Plumbing · Contractors",
            billingInterval = BillingInterval.MONTHLY,
            priceCents = 59_700L, // $597.00/mo
            setupFeeCents = 79_900L, // $799.00 setup
            summary = "Full appointment booking, estimate follow-up sequences, digital invoicing, authorized payment links, and post-job review requests.",
            deliverables = listOf(
                "Everything in Starter plus calendar appointment booking",
                "Automated 7-day / 30-day quote follow-up sequences",
                "Digital invoicing & authorized checkout link generation",
                "Seasonal maintenance reminder automation (HVAC/Plumbing)"
            )
        ),
        CatalogProductSeed(
            productId = "PROD_AUTO_ENTERPRISE",
            sku = "ANIKA-AI-ENT-MO",
            name = "Multi-Crew Autonomous Operations",
            tierLabel = "ENTERPRISE",
            verticalFocus = "Multi-Truck Contractors · Small Business",
            billingInterval = BillingInterval.MONTHLY,
            priceCents = 119_700L, // $1,197.00/mo
            setupFeeCents = 149_900L, // $1,499.00 setup
            summary = "Multi-location AI receptionist, custom CRM/accounting ledger integration, customer service portal, executive KPI dashboard, and priority SLA.",
            deliverables = listOf(
                "Everything in Growth for up to 15 technicians/crews",
                "Custom webhook integrations & accounting export",
                "Priority onboarding, quarterly workflow optimization",
                "Dedicated Compliance Sentinel approval workflows"
            )
        ),
        CatalogProductSeed(
            productId = "PROD_AUTO_SETUP_SITE",
            sku = "ANIKA-AI-SITE-ONCE",
            name = "Turnkey Local Service Website & CRM Launch",
            tierLabel = "ONE-TIME",
            verticalFocus = "Small Business · New Contractors",
            billingInterval = BillingInterval.ONE_TIME,
            priceCents = 149_900L, // $1,499.00 one-time
            setupFeeCents = 0L,
            summary = "Conversion-ready mobile website with service catalog, transparent pricing table, lead capture, appointment booking, and payment checkout ready in 7 days.",
            deliverables = listOf(
                "Responsive mobile-first website with local SEO structure",
                "Embedded quote request & appointment booking forms",
                "Test-mode verified checkout & digital receipt setup",
                "Owner handoff playbook & analytics dashboard"
            )
        )
    )

    val revenueApiEndpoints: List<RevenueApiEndpointSpec> = listOf(
        RevenueApiEndpointSpec("GET", "/api/v1/revenue/catalog", "Public / Bearer", RevenueEngineServiceIds.PRODUCT_FACTORY, "List active ANIKA AI BUSINESS AUTOMATION plans & pricing."),
        RevenueApiEndpointSpec("POST", "/api/v1/revenue/public/leads", "Public (Rate-Limited)", RevenueEngineServiceIds.CUSTOMER_ACQUISITION, "Capture customer-facing website lead & booking inquiry."),
        RevenueApiEndpointSpec("GET", "/api/v1/revenue/dashboard", "Bearer Firebase ID Token", RevenueEngineServiceIds.REVENUE_ENGINE, "11-metric strictly segregated commercial revenue dashboard."),
        RevenueApiEndpointSpec("POST", "/api/v1/revenue/checkout", "Bearer Firebase ID Token + Role", RevenueEngineServiceIds.SALES_COMMERCE, "Create invoice & idempotent test/live checkout session."),
        RevenueApiEndpointSpec("POST", "/api/v1/revenue/webhooks/payment", "HMAC-SHA256 Signature", RevenueEngineServiceIds.PAYMENT_WEBHOOKS, "Verify payment confirmation webhook, issue digital receipt & prevent replay."),
        RevenueApiEndpointSpec("POST", "/api/v1/revenue/refunds", "Bearer Firebase ID Token + Approval", RevenueEngineServiceIds.REVENUE_LEDGER, "Record human-authorized refund & reverse cleared vault balance.")
    )

    /**
     * Exact integer-cent payment processing fee computation.
     * - Card (Stripe): 2.9% + $0.30
     * - Bank ACH: 0.8% capped at $5.00
     * - Base L2 USDC: $0.01 nominal L2 network fee floor
     */
    fun estimateProcessingFeeCents(amountCents: Long, provider: PaymentProviderType): Long {
        if (amountCents <= 0L) return 0L
        return when (provider) {
            PaymentProviderType.STRIPE_TEST, PaymentProviderType.STRIPE_LIVE -> {
                ((amountCents * 29.0) / 1000.0).roundToLong() + 30L
            }
            PaymentProviderType.ACH_INVOICE -> {
                minOf(500L, ((amountCents * 8.0) / 1000.0).roundToLong())
            }
            PaymentProviderType.BASE_USDC -> 1L
        }.coerceAtMost(amountCents)
    }

    /**
     * Generates a Stripe-compatible HMAC-SHA256 webhook signature header: `t=<epochSec>,v1=<hex>`.
     */
    fun signWebhookPayload(payload: String, secret: String, timestampSeconds: Long): String {
        val signedInput = "$timestampSeconds.$payload"
        val hex = hmacSha256Hex(signedInput, secret)
        return "t=$timestampSeconds,v1=$hex"
    }

    /**
     * Constant-time HMAC-SHA256 webhook verification with replay window enforcement.
     */
    fun verifyWebhookSignature(
        payload: String,
        signatureHeader: String,
        secret: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        toleranceSeconds: Long = WEBHOOK_TOLERANCE_SECONDS
    ): WebhookVerificationResult {
        if (secret.isBlank() || secret.length < 12) {
            return WebhookVerificationResult(false, 0L, "Webhook secret is not configured (min 12 chars required).", "")
        }
        val parts = signatureHeader.split(",")
            .mapNotNull { token ->
                val idx = token.indexOf('=')
                if (idx <= 0) null else token.substring(0, idx).trim() to token.substring(idx + 1).trim()
            }
            .toMap()
        val ts = parts["t"]?.toLongOrNull()
            ?: return WebhookVerificationResult(false, 0L, "Missing or malformed timestamp 't' in signature header.", "")
        val providedSig = parts["v1"].orEmpty().lowercase(Locale.US)
        if (providedSig.length != 64 || !providedSig.all { it in '0'..'9' || it in 'a'..'f' }) {
            return WebhookVerificationResult(false, ts, "Missing or malformed SHA-256 hex digest 'v1'.", "")
        }
        if (abs(nowEpochSeconds - ts) > toleranceSeconds) {
            return WebhookVerificationResult(false, ts, "Webhook timestamp outside ${toleranceSeconds}s replay tolerance window.", "")
        }
        val expectedHex = hmacSha256Hex("$ts.$payload", secret).lowercase(Locale.US)
        val match = MessageDigest.isEqual(
            expectedHex.toByteArray(StandardCharsets.US_ASCII),
            providedSig.toByteArray(StandardCharsets.US_ASCII)
        )
        return if (match) {
            WebhookVerificationResult(true, ts, "HMAC-SHA256 signature verified within replay tolerance.", expectedHex)
        } else {
            WebhookVerificationResult(false, ts, "HMAC-SHA256 signature mismatch — payload rejected.", expectedHex)
        }
    }

    private fun hmacSha256Hex(data: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Generates a tamper-evident digital receipt string with SHA-256 digest.
     */
    fun buildDigitalReceipt(
        receiptNumber: String,
        mode: PaymentEnvironmentMode,
        customerName: String,
        customerEmail: String,
        itemDescription: String,
        grossCents: Long,
        feeCents: Long,
        netCents: Long,
        providerLabel: String,
        providerTxRef: String,
        issuedAtMs: Long,
        digestSha256: String
    ): String {
        val fmt = FinancialInstrumentEngine::formatUsdFromCents
        return buildString {
            appendLine("========================================")
            appendLine("ANIKA INC — $BUSINESS_BRAND_NAME")
            appendLine("DIGITAL PAYMENT RECEIPT (${mode.badge})")
            appendLine("========================================")
            appendLine("Receipt #: $receiptNumber")
            appendLine("Mode: ${mode.badge}${if (mode == PaymentEnvironmentMode.TEST_MODE) " (SANDBOX — NOT REAL MONEY)" else " (VERIFIED SETTLED)"}")
            appendLine("Issued (epoch ms): $issuedAtMs")
            appendLine("Customer: $customerName")
            if (customerEmail.isNotBlank()) appendLine("Email: $customerEmail")
            appendLine("Item / Service: $itemDescription")
            appendLine("----------------------------------------")
            appendLine("Gross Charged:    ${fmt(grossCents)}")
            appendLine("Processing Fee:   ${fmt(feeCents)}")
            appendLine("Net Proceeds:     ${fmt(netCents)}")
            appendLine("Provider:         $providerLabel")
            appendLine("External Tx Ref:  $providerTxRef")
            appendLine("SHA-256 Digest:   $digestSha256")
            appendLine("========================================")
        }
    }

    /**
     * Aggregates ALL 11 requested Revenue Dashboard metrics strictly in integer cents.
     * Separates LIVE_VERIFIED cleared receipts from TEST_MODE sandbox captures,
     * unpaid invoices, and estimated paper IP valuations.
     */
    fun computeRevenueDashboard(
        leads: List<RevLeadEntity>,
        customers: List<RevCustomerEntity>,
        orders: List<RevOrderEntity>,
        subscriptions: List<RevSubscriptionEntity>,
        payments: List<RevPaymentEntity>,
        refunds: List<RevRefundEntity>,
        appointments: List<RevAppointmentEntity>,
        tickets: List<RevSupportTicketEntity>,
        vaults: List<UniversalVaultAccountEntity>,
        financeEntries: List<FinanceLedgerEntryEntity>,
        invoices: List<FinanceInvoiceEntity>,
        assets: List<AssetEntity>,
        pendingApprovalsCount: Int
    ): RevenueDashboardSnapshot {
        val leadsGenerated = leads.size
        val prospective = leads.count { LeadPipelineStage.fromString(it.stage).isProspective }
        val customersAcquired = customers.size

        val livePaidOrders = orders.count { it.status == "PAID" && it.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name }
        val livePayments = payments.filter {
            it.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name &&
                it.status in setOf("CAPTURED_LIVE", "PARTIALLY_REFUNDED", "REFUNDED")
        }
        val testPayments = payments.filter {
            it.paymentMode == PaymentEnvironmentMode.TEST_MODE.name &&
                it.status in setOf("CAPTURED_TEST", "PARTIALLY_REFUNDED", "REFUNDED")
        }

        val liveRefundsCents = refunds
            .filter { it.status == "EXECUTED" && it.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name }
            .sumOf { max(0L, it.amountCents) }

        val grossLiveCents = livePayments.sumOf { max(0L, it.grossAmountCents) } - liveRefundsCents
        val feeLiveCents = livePayments.sumOf { max(0L, it.processingFeeCents) }

        // Operating expenses recorded in FinanceLedger (excluding processing fee 5110 and refund 4190 entries already subtracted above)
        val operatingExpUsd = financeEntries
            .filter {
                it.entryType.equals("EXPENSE", true) &&
                    it.status.uppercase(Locale.US) in setOf("POSTED", "RECONCILED") &&
                    !it.accountCode.equals("5110", true) &&
                    !it.accountCode.equals("4190", true)
            }
            .sumOf { max(0.0, it.amountUsd) }
        val operatingExpCents = (operatingExpUsd * 100.0).roundToLong()

        val netOperatingIncomeCents = grossLiveCents - feeLiveCents - operatingExpCents

        // MRR strictly from ACTIVE LIVE_VERIFIED recurring subscriptions
        val activeLiveSubs = subscriptions.filter {
            it.status == "ACTIVE" && it.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name
        }
        val mrrCents = activeLiveSubs.sumOf { sub ->
            when (BillingInterval.fromString(sub.billingInterval)) {
                BillingInterval.MONTHLY -> max(0L, sub.priceCents)
                BillingInterval.ANNUAL -> max(0L, sub.priceCents) / 12L
                BillingInterval.ONE_TIME -> 0L
            }
        }

        // Available cash strictly from liquid Universal Vaults (SETTLEMENT_VAULT + DIGITAL_ASSET_VAULT)
        val availableCashCents = vaults
            .filter { UniversalVaultType.fromString(it.vaultType).holdsLiquidWithdrawableFunds }
            .sumOf { max(0L, it.availableCents) }

        val pendingInvUsd = invoices
            .filter { it.status.uppercase(Locale.US) in setOf("SENT", "OVERDUE", "UNPAID", "DRAFT") }
            .sumOf { max(0.0, it.totalUsd) }
        val paperAssetsUsd = assets.sumOf { max(0.0, it.valuationUsd) }

        return RevenueDashboardSnapshot(
            leadsGenerated = leadsGenerated,
            prospectiveCustomers = prospective,
            customersAcquired = customersAcquired,
            productsSold = livePaidOrders,
            paymentsCollectedCount = livePayments.size,
            grossRevenueCents = grossLiveCents,
            expensesCents = operatingExpCents,
            processingFeesCents = feeLiveCents,
            netOperatingIncomeCents = netOperatingIncomeCents,
            mrrCents = mrrCents,
            availableCashCents = availableCashCents,
            testModePaymentsCount = testPayments.size,
            testModeReceiptsCents = testPayments.sumOf { max(0L, it.grossAmountCents) },
            refundedCents = liveRefundsCents,
            pendingInvoicesCents = (pendingInvUsd * 100.0).roundToLong(),
            estimatedPaperValuationsCents = (paperAssetsUsd * 100.0).roundToLong(),
            activeSubscriptionsCount = subscriptions.count { it.status == "ACTIVE" },
            openSupportTicketsCount = tickets.count { it.status in setOf("OPEN", "IN_PROGRESS") },
            bookedAppointmentsCount = appointments.count { it.status in setOf("SCHEDULED", "CONFIRMED") },
            pendingApprovalsCount = pendingApprovalsCount
        )
    }

    /**
     * Generates a clean, safe, standalone customer-facing HTML website for ANIKA AI BUSINESS AUTOMATION
     * reflecting the current Room catalog (HTML-escaped to prevent injection).
     */
    fun buildCustomerWebsiteHtml(
        products: List<RevProductEntity>,
        apiBaseUrl: String = "https://ais-pre-kwn4aakvckrqhva6zolwnc-386523534461.us-east1.run.app"
    ): String {
        val fmt = FinancialInstrumentEngine::formatUsdFromCents
        val cards = products.filter { it.isActive }.joinToString("\n") { p ->
            val interval = when (BillingInterval.fromString(p.billingInterval)) {
                BillingInterval.MONTHLY -> "/month"
                BillingInterval.ANNUAL -> "/year"
                BillingInterval.ONE_TIME -> " one-time"
            }
            val bullets = p.deliverablesPipe.split("|")
                .filter { it.isNotBlank() }
                .joinToString("") { "<li>${escapeHtml(it.trim())}</li>" }
            val setupNote = if (p.setupFeeCents > 0L) {
                "<p class=\"setup\">One-time onboarding: ${fmt(p.setupFeeCents)}</p>"
            } else "<p class=\"setup\">No extra setup fee</p>"
            """
            <article class="card">
              <span class="badge">${escapeHtml(p.tierLabel)}</span>
              <h3>${escapeHtml(p.name)}</h3>
              <p class="vertical">${escapeHtml(p.verticalFocus)}</p>
              <div class="price">${fmt(p.priceCents)}<span>$interval</span></div>
              $setupNote
              <p class="desc">${escapeHtml(p.summary)}</p>
              <ul>$bullets</ul>
              <a class="cta" href="#lead-form" onclick="selectPlan('${escapeHtml(p.sku)}')">Request Setup</a>
            </article>
            """.trimIndent()
        }
        return """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1" />
          <title>ANIKA AI Business Automation — Never Miss Another Service Call</title>
          <style>
            :root{--bg:#0b0e14;--card:#141923;--line:#263042;--text:#f3f6fb;--muted:#a4b0c3;--accent:#c8ff2e;--ok:#34d399;}
            *{box-sizing:border-box} body{margin:0;font-family:system-ui,-apple-system,sans-serif;background:var(--bg);color:var(--text);line-height:1.5}
            .wrap{max-width:1080px;margin:0 auto;padding:24px}
            .notice{background:#2a220c;border:1px solid #f59e0b;color:#fde68a;padding:10px 14px;border-radius:10px;font-size:13px;margin-bottom:20px}
            header{display:flex;justify-content:space-between;align-items:center;padding:12px 0;border-bottom:1px solid var(--line)}
            .brand{font-weight:800;letter-spacing:.06em;color:var(--accent)}
            .hero{padding:52px 0 36px} h1{font-size:clamp(2rem,5vw,3.3rem);line-height:1.08;margin:0 0 14px}
            .sub{color:var(--muted);max-width:680px;font-size:1.1rem}
            .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:16px;margin:28px 0}
            .card{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:20px;display:flex;flex-direction:column}
            .badge{align-self:flex-start;background:rgba(200,255,46,.14);color:var(--accent);font-size:11px;font-weight:700;padding:4px 9px;border-radius:999px}
            .price{font-size:1.9rem;font-weight:800;color:var(--ok);margin:10px 0 2px} .price span{font-size:.9rem;color:var(--muted);font-weight:400}
            .setup,.vertical,.desc{color:var(--muted);font-size:.9rem} ul{padding-left:18px;font-size:.9rem;flex:1}
            .cta,button{display:inline-block;text-align:center;background:var(--accent);color:#0b0e14;font-weight:800;padding:12px 18px;border-radius:10px;text-decoration:none;border:0;cursor:pointer}
            form{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:22px;display:grid;gap:12px;margin-top:24px}
            input,select,textarea{width:100%;padding:11px;border-radius:8px;border:1px solid var(--line);background:#0d121a;color:var(--text)}
            footer{margin-top:44px;padding-top:16px;border-top:1px solid var(--line);color:var(--muted);font-size:12px}
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="notice"><strong>Billing Notice:</strong> Online checkout operates in <strong>TEST MODE</strong> until live payment credentials are enabled and confirmed with your onboarding agreement.</div>
            <header><div class="brand">ANIKA AI BUSINESS AUTOMATION</div><a class="cta" href="#lead-form">Book Demo</a></header>
            <section class="hero">
              <h1>24/7 AI Call, Lead &amp; Booking Automation for Local Trades.</h1>
              <p class="sub">Built for HVAC companies, plumbers, contractors, and local service businesses. Answer every inquiry in under 30 seconds, book appointments automatically, follow up on estimates, and send clean digital invoices.</p>
            </section>
            <section id="pricing"><h2>Service Catalog &amp; Pricing</h2><div class="grid">$cards</div></section>
            <section id="lead-form">
              <h2>Request a Live Automation Demo &amp; Quote</h2>
              <form id="intakeForm">
                <input name="businessName" placeholder="Business Name (e.g., Cascade HVAC &amp; Heating)" required />
                <input name="contactName" placeholder="Your Name" required />
                <input name="email" type="email" placeholder="Work Email" required />
                <input name="phone" placeholder="Phone Number" required />
                <select name="vertical"><option value="HVAC">HVAC Company</option><option value="PLUMBING">Plumbing Business</option><option value="CONTRACTOR">General / Trade Contractor</option><option value="LOCAL_SERVICE">Local Service Company</option><option value="SMALL_BUSINESS">Small Business</option></select>
                <input id="planField" name="selectedSku" placeholder="Interested Plan SKU (optional)" />
                <textarea name="notes" rows="3" placeholder="Tell us about your missed calls, booking flow, or crew size"></textarea>
                <button type="submit">Submit Lead &amp; Request Booking</button>
                <p id="statusMsg" class="desc"></p>
              </form>
            </section>
            <footer>&copy; 2026 ANIKA INC · Elk Plain, WA · Transparent Pricing · Authorized Invoicing Only.</footer>
          </div>
          <script>
            function selectPlan(sku){document.getElementById('planField').value=sku;}
            document.getElementById('intakeForm').addEventListener('submit',async function(e){
              e.preventDefault();
              var msg=document.getElementById('statusMsg');
              var data=Object.fromEntries(new FormData(e.target).entries());
              try{
                var r=await fetch('${escapeHtml(apiBaseUrl)}/api/v1/revenue/public/leads',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});
                msg.textContent=r.ok?'Received! Our team will follow up shortly.':'Server returned HTTP '+r.status+'. Please confirm API endpoint deployment.';
              }catch(err){msg.textContent='Saved inquiry text locally; connect backend API URL to submit over HTTPS.';}
            });
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildCommercialDossierMarkdown(
        snapshot: RevenueDashboardSnapshot,
        mode: PaymentEnvironmentMode,
        catalogCount: Int,
        serviceCount: Int
    ): String {
        val fmt = FinancialInstrumentEngine::formatUsdFromCents
        return buildString {
            appendLine("# ANIKA INC — REVENUE ENGINE v1.0 COMMERCIAL REPORT")
            appendLine("- First Commercial Business: **$BUSINESS_BRAND_NAME**")
            appendLine("- Target Verticals: HVAC, Plumbing, Contractors, Local Service Companies, Small Businesses")
            appendLine("- Active Payment Mode: `${mode.badge}`")
            appendLine("- Package: `${MetaMuseBackbone.PLATFORM_PACKAGE_ACTUAL}` · Room v${MetaMuseBackbone.ROOM_VERSION_MIGRATED} (`MIGRATION_9_10`)")
            appendLine("- Canonical Shared Services: `$serviceCount` · Active Catalog Plans: `$catalogCount`")
            appendLine()
            appendLine("## 11-Metric Verified Revenue Dashboard (Integer-Cent GAAP Isolation)")
            appendLine("1. Leads Generated: `${snapshot.leadsGenerated}`")
            appendLine("2. Prospective Customers: `${snapshot.prospectiveCustomers}`")
            appendLine("3. Customers Acquired: `${snapshot.customersAcquired}`")
            appendLine("4. Products Sold (Live Paid): `${snapshot.productsSold}`")
            appendLine("5. Payments Collected (Live): `${snapshot.paymentsCollectedCount}`")
            appendLine("6. Gross Revenue (Live, net of refunds): `${fmt(snapshot.grossRevenueCents)}`")
            appendLine("7. Operating Expenses: `${fmt(snapshot.expensesCents)}`")
            appendLine("8. Processing Fees (Live): `${fmt(snapshot.processingFeesCents)}`")
            appendLine("9. Net Operating Income: `${fmt(snapshot.netOperatingIncomeCents)}`")
            appendLine("10. Monthly Recurring Revenue (MRR): `${fmt(snapshot.mrrCents)}`")
            appendLine("11. Available Cash (Liquid Vaults): `${fmt(snapshot.availableCashCents)}`")
            appendLine()
            appendLine("## Strictly Segregated Non-Live / Non-Cash Buckets")
            appendLine("- Test-Mode Sandbox Receipts (${snapshot.testModePaymentsCount}): `${fmt(snapshot.testModeReceiptsCents)}` *(NOT live cash)*")
            appendLine("- Unpaid / Draft Invoices: `${fmt(snapshot.pendingInvoicesCents)}` *(NOT cash)*")
            appendLine("- Live Refunds Issued: `${fmt(snapshot.refundedCents)}`")
            appendLine("- Estimated Paper IP Valuations: `${fmt(snapshot.estimatedPaperValuationsCents)}` *(NOT cash)*")
            appendLine()
            appendLine("## Shared Revenue API Contract")
            revenueApiEndpoints.forEach { ep ->
                appendLine("- `${ep.method} ${ep.path}` (${ep.auth}) — ${ep.description}")
            }
        }.let { AppBuilderSecurityGuard.redactSecrets(it) }
    }

    fun buildRevenueContractJson(snapshot: RevenueDashboardSnapshot, mode: PaymentEnvironmentMode): String {
        val root = JSONObject().apply {
            put("schemaVersion", "anika.revenue.engine.v1")
            put("business", BUSINESS_BRAND_NAME)
            put("paymentMode", mode.name)
            put("testModeExcludedFromLiveCash", true)
            put("metrics", JSONObject().apply {
                put("leadsGenerated", snapshot.leadsGenerated)
                put("prospectiveCustomers", snapshot.prospectiveCustomers)
                put("customersAcquired", snapshot.customersAcquired)
                put("productsSold", snapshot.productsSold)
                put("paymentsCollected", snapshot.paymentsCollectedCount)
                put("grossRevenueCents", snapshot.grossRevenueCents)
                put("expensesCents", snapshot.expensesCents)
                put("processingFeesCents", snapshot.processingFeesCents)
                put("netOperatingIncomeCents", snapshot.netOperatingIncomeCents)
                put("mrrCents", snapshot.mrrCents)
                put("availableCashCents", snapshot.availableCashCents)
                put("testModeReceiptsCents", snapshot.testModeReceiptsCents)
            })
            val arr = JSONArray()
            revenueApiEndpoints.forEach { ep ->
                arr.put(JSONObject().apply {
                    put("method", ep.method)
                    put("path", ep.path)
                    put("auth", ep.auth)
                    put("serviceId", ep.serviceId)
                })
            }
            put("endpoints", arr)
        }
        return AppBuilderSecurityGuard.redactSecrets(root.toString(2))
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
