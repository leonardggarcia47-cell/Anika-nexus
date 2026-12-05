package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.BillingInterval
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.LeadPipelineStage
import com.example.domain.MasterControlOperatingEngine
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.PaymentProviderType
import com.example.domain.RevenueEngineCore
import com.example.domain.TargetServiceVertical
import com.example.domain.UniversalVaultType
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Authoritative transactional repository for ANIKA INC — Revenue Generation Engine v1.0.
 *
 * Bridges:
 * - ANIKA AI BUSINESS AUTOMATION catalog, leads, CRM, appointments, orders, subscriptions
 * - HMAC-SHA256 verified payment webhooks & replay protection
 * - Existing `finance_invoices` & `finance_ledger_entries` accounting tables
 * - Existing `universal_vault_accounts` (`SETTLEMENT_VAULT`) & `vault_ledger_postings`
 * - Shared `audit_logs` & `authorization_records`
 *
 * Seeds ONLY commercial catalog offer definitions — NEVER fake customers, fake leads, or fake revenue.
 */
class RevenueEngineRepository(
    private val db: AnikaDatabase,
    private val fileAuditLogger: AppPrivateAuditFileLogger? = null
) {
    private val productDao = db.revProductDao()
    private val customerDao = db.revCustomerDao()
    private val leadDao = db.revLeadDao()
    private val appointmentDao = db.revAppointmentDao()
    private val orderDao = db.revOrderDao()
    private val subscriptionDao = db.revSubscriptionDao()
    private val paymentDao = db.revPaymentDao()
    private val refundDao = db.revRefundDao()
    private val ticketDao = db.revSupportTicketDao()
    private val webhookDao = db.revWebhookEventDao()
    private val invoiceDao = db.financeInvoiceDao()
    private val ledgerDao = db.financeLedgerDao()
    private val vaultDao = db.universalVaultDao()
    private val vaultPostingDao = db.vaultLedgerPostingDao()
    private val authRecordDao = db.authorizationRecordDao()
    private val globalAuditDao = db.auditLogDao()

    val products: Flow<List<RevProductEntity>> = productDao.observeAll()
    val customers: Flow<List<RevCustomerEntity>> = customerDao.observeAll()
    val leads: Flow<List<RevLeadEntity>> = leadDao.observeAll()
    val appointments: Flow<List<RevAppointmentEntity>> = appointmentDao.observeAll()
    val orders: Flow<List<RevOrderEntity>> = orderDao.observeAll()
    val subscriptions: Flow<List<RevSubscriptionEntity>> = subscriptionDao.observeAll()
    val payments: Flow<List<RevPaymentEntity>> = paymentDao.observeAll()
    val refunds: Flow<List<RevRefundEntity>> = refundDao.observeAll()
    val tickets: Flow<List<RevSupportTicketEntity>> = ticketDao.observeAll()
    val webhookEvents: Flow<List<RevWebhookEventEntity>> = webhookDao.observeRecent()

    // Live cross-module reads
    val vaults: Flow<List<UniversalVaultAccountEntity>> = vaultDao.observeAll()
    val financeEntries: Flow<List<FinanceLedgerEntryEntity>> = ledgerDao.observeAll()
    val financeInvoices: Flow<List<FinanceInvoiceEntity>> = invoiceDao.observeAll()
    val ipAssets: Flow<List<AssetEntity>> = db.assetDao().observeAll()
    val autonomousTasks: Flow<List<AutonomousTaskEntity>> = db.autonomousTaskDao().observeAll()

    suspend fun seedCatalogIfEmpty() {
        val now = System.currentTimeMillis()
        productDao.insertAllIgnore(
            RevenueEngineCore.defaultAutomationCatalog.map { seed ->
                RevProductEntity(
                    productId = seed.productId,
                    sku = seed.sku,
                    name = seed.name,
                    tierLabel = seed.tierLabel,
                    verticalFocus = seed.verticalFocus,
                    billingInterval = seed.billingInterval.name,
                    priceCents = seed.priceCents,
                    setupFeeCents = seed.setupFeeCents,
                    summary = seed.summary,
                    deliverablesPipe = seed.deliverables.joinToString("|"),
                    createdAtMs = now,
                    updatedAtMs = now
                )
            }
        )
        // Ensure zero-balance SETTLEMENT_VAULT exists without ever inflating balances
        vaultDao.insertIfAbsent(
            UniversalVaultAccountEntity(
                vaultType = UniversalVaultType.SETTLEMENT_VAULT.name,
                displayName = UniversalVaultType.SETTLEMENT_VAULT.displayName,
                availableCents = 0L,
                pendingCents = 0L,
                restrictedCents = 0L,
                lockedCollateralCents = 0L,
                updatedAtMs = now
            )
        )
    }

    suspend fun createProduct(
        sku: String,
        name: String,
        tierLabel: String,
        verticalFocus: String,
        interval: BillingInterval,
        priceCents: Long,
        setupFeeCents: Long,
        summary: String,
        deliverables: String
    ): Result<RevProductEntity> {
        val cleanSku = sku.trim().uppercase(Locale.US)
        if (cleanSku.length < 3 || name.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Product SKU and name (min 3 chars) required."))
        }
        if (priceCents <= 0L) {
            return Result.failure(IllegalArgumentException("Price must be greater than $0.00."))
        }
        val entity = RevProductEntity(
            productId = "PROD-${UUID.randomUUID().toString().take(8).uppercase()}",
            sku = cleanSku.take(40),
            name = name.trim().take(120),
            tierLabel = tierLabel.trim().uppercase(Locale.US).ifBlank { "CUSTOM" }.take(24),
            verticalFocus = verticalFocus.trim().ifBlank { "Local Service" }.take(100),
            billingInterval = interval.name,
            priceCents = priceCents,
            setupFeeCents = max(0L, setupFeeCents),
            summary = AppBuilderSecurityGuard.redactSecrets(summary.trim().take(400)),
            deliverablesPipe = deliverables.lines().map { it.trim() }.filter { it.isNotBlank() }.joinToString("|")
        )
        return runCatching {
            productDao.upsert(entity)
            logAudit("PRODUCT_CREATED", entity.productId, "INFO", "Added ${entity.sku}: ${entity.name} (${FinancialInstrumentEngine.formatUsdFromCents(priceCents)}).")
            entity
        }
    }

    /**
     * Publishes an approved immediate revenue opportunity into `rev_products` idempotently.
     * Strictly blocks compliance-gated campaigns (e.g., audience rewards) until external legal terms,
     * escrow funding, and fulfillment are satisfied.
     */
    suspend fun publishRevenueOpportunity(opportunityId: String): Result<RevProductEntity> {
        val opp = MasterControlOperatingEngine.immediateRevenueOpportunities
            .firstOrNull { it.opportunityId == opportunityId }
            ?: return Result.failure(IllegalArgumentException("Unknown revenue opportunity '$opportunityId'."))
        if (opp.isComplianceGated) {
            logAudit(
                "OPPORTUNITY_GATE_BLOCKED",
                opportunityId,
                "WARN",
                "Blocked publishing '${opp.title}': legal terms, funding & fulfillment are PENDING."
            )
            return Result.failure(
                IllegalStateException("'${opp.title}' is PENDING compliance gating (legal terms, funding & fulfillment required before activation).")
            )
        }
        return runCatching {
            db.withTransaction {
                productDao.getById(opp.productId)?.let { return@withTransaction it }
                val now = System.currentTimeMillis()
                val entity = RevProductEntity(
                    productId = opp.productId,
                    sku = opp.sku,
                    name = opp.title,
                    tierLabel = opp.category.uppercase(Locale.US).take(24),
                    verticalFocus = opp.targetCustomer.take(100),
                    billingInterval = opp.billingInterval.name,
                    priceCents = opp.priceCents,
                    setupFeeCents = opp.setupFeeCents,
                    summary = opp.summary,
                    deliverablesPipe = opp.deliverables.joinToString("|"),
                    createdAtMs = now,
                    updatedAtMs = now
                )
                productDao.insertAllIgnore(listOf(entity))
                logAudit(
                    "OPPORTUNITY_PUBLISHED",
                    entity.productId,
                    "INFO",
                    "Published ${opp.category} offer ${entity.sku} (${FinancialInstrumentEngine.formatUsdFromCents(entity.priceCents)})."
                )
                entity
            }
        }
    }

    suspend fun captureLead(
        businessName: String,
        contactName: String,
        email: String,
        phone: String,
        vertical: TargetServiceVertical,
        sourceChannel: String,
        interestedSku: String,
        estimatedValueCents: Long,
        notes: String
    ): Result<RevLeadEntity> {
        if (businessName.trim().length < 2 || contactName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Business name and contact name are required."))
        }
        val lead = RevLeadEntity(
            leadId = "LEAD-${UUID.randomUUID().toString().take(8).uppercase()}",
            businessName = businessName.trim().take(120),
            contactName = contactName.trim().take(100),
            email = email.trim().take(160),
            phone = phone.trim().take(40),
            vertical = vertical.name,
            sourceChannel = sourceChannel.trim().uppercase(Locale.US).ifBlank { "WEBSITE" },
            interestedSku = interestedSku.trim().uppercase(Locale.US),
            estimatedValueCents = max(0L, estimatedValueCents),
            stage = LeadPipelineStage.NEW.name,
            notes = AppBuilderSecurityGuard.redactSecrets(notes.trim().take(600))
        )
        return runCatching {
            leadDao.insert(lead)
            logAudit("LEAD_CAPTURED", lead.leadId, "INFO", "Captured ${vertical.displayName} lead '${lead.businessName}' via ${lead.sourceChannel}.")
            lead
        }
    }

    suspend fun advanceLeadStage(leadId: String, nextStage: LeadPipelineStage): Result<RevLeadEntity> {
        return runCatching {
            val existing = leadDao.getById(leadId) ?: throw IllegalArgumentException("Lead $leadId not found.")
            val updated = existing.copy(stage = nextStage.name, updatedAtMs = System.currentTimeMillis())
            leadDao.update(updated)
            logAudit("LEAD_STAGE_UPDATED", leadId, "INFO", "${existing.businessName}: ${existing.stage} -> ${nextStage.name}.")
            updated
        }
    }

    suspend fun saveLeadAiResponseAndFollowUp(leadId: String, draftText: String, incrementFollowUp: Boolean): Result<RevLeadEntity> {
        return runCatching {
            val existing = leadDao.getById(leadId) ?: throw IllegalArgumentException("Lead $leadId not found.")
            val now = System.currentTimeMillis()
            val updated = existing.copy(
                lastAiResponseDraft = AppBuilderSecurityGuard.redactSecrets(draftText.trim().take(2000)),
                followUpCount = if (incrementFollowUp) existing.followUpCount + 1 else existing.followUpCount,
                nextFollowUpAtMs = if (incrementFollowUp) now + (3L * 86_400_000L) else existing.nextFollowUpAtMs,
                stage = if (existing.stage == LeadPipelineStage.NEW.name && incrementFollowUp) LeadPipelineStage.CONTACTED.name else existing.stage,
                updatedAtMs = now
            )
            leadDao.update(updated)
            logAudit("LEAD_FOLLOWUP_DRAFTED", leadId, "INFO", "Saved AI response draft for ${existing.businessName} (external send requires operator action).")
            updated
        }
    }

    suspend fun registerCustomer(
        businessName: String,
        contactName: String,
        email: String,
        phone: String,
        vertical: TargetServiceVertical,
        cityState: String,
        notes: String = ""
    ): Result<RevCustomerEntity> {
        val cleanEmail = email.trim().lowercase(Locale.US)
        if (businessName.trim().length < 2 || contactName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Business name and contact name required."))
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Valid customer email address required."))
        }
        return runCatching {
            db.withTransaction {
                val dup = customerDao.findByEmail(cleanEmail)
                if (dup != null) throw IllegalStateException("Customer with email '$cleanEmail' already exists (${dup.customerId}).")
                val cust = RevCustomerEntity(
                    customerId = "CUST-${UUID.randomUUID().toString().take(8).uppercase()}",
                    businessName = businessName.trim().take(120),
                    contactName = contactName.trim().take(100),
                    email = cleanEmail,
                    phone = phone.trim().take(40),
                    vertical = vertical.name,
                    cityState = cityState.trim().ifBlank { "WA" }.take(60),
                    notes = AppBuilderSecurityGuard.redactSecrets(notes.trim().take(600))
                )
                customerDao.insert(cust)
                logAudit("CUSTOMER_REGISTERED", cust.customerId, "INFO", "Registered ${cust.businessName} (${cust.email}).")
                cust
            }
        }
    }

    suspend fun convertLeadToCustomer(leadId: String, fallbackEmail: String = ""): Result<RevCustomerEntity> {
        return runCatching {
            db.withTransaction {
                val lead = leadDao.getById(leadId) ?: throw IllegalArgumentException("Lead $leadId not found.")
                val email = lead.email.ifBlank { fallbackEmail }.trim().lowercase(Locale.US)
                if (!email.contains("@") || !email.contains(".")) {
                    throw IllegalArgumentException("Provide a valid email on the lead before converting to a customer.")
                }
                val existing = customerDao.findByEmail(email)
                val customer = existing ?: RevCustomerEntity(
                    customerId = "CUST-${UUID.randomUUID().toString().take(8).uppercase()}",
                    businessName = lead.businessName,
                    contactName = lead.contactName,
                    email = email,
                    phone = lead.phone,
                    vertical = lead.vertical,
                    notes = lead.notes
                ).also { customerDao.insert(it) }
                leadDao.update(
                    lead.copy(
                        stage = LeadPipelineStage.CONVERTED.name,
                        convertedCustomerId = customer.customerId,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
                logAudit("LEAD_CONVERTED", leadId, "INFO", "Converted '${lead.businessName}' -> ${customer.customerId}.")
                customer
            }
        }
    }

    suspend fun scheduleAppointment(
        leadOrCustomerId: String,
        businessName: String,
        contactName: String,
        topic: String,
        scheduledLabel: String,
        daysFromNow: Int = 2,
        notes: String = ""
    ): Result<RevAppointmentEntity> {
        if (businessName.trim().length < 2 || scheduledLabel.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Business name and date/time label required."))
        }
        return runCatching {
            db.withTransaction {
                val now = System.currentTimeMillis()
                val appt = RevAppointmentEntity(
                    appointmentId = "APPT-${UUID.randomUUID().toString().take(8).uppercase()}",
                    leadOrCustomerId = leadOrCustomerId.ifBlank { "DIRECT" },
                    businessName = businessName.trim().take(120),
                    contactName = contactName.trim().ifBlank { businessName.trim() }.take(100),
                    topic = topic.trim().ifBlank { "ANIKA AI Automation Discovery Call" }.take(160),
                    scheduledLabel = scheduledLabel.trim().take(80),
                    scheduledAtMs = now + (daysFromNow.coerceIn(0, 180) * 86_400_000L),
                    notes = AppBuilderSecurityGuard.redactSecrets(notes.trim().take(400)),
                    createdAtMs = now
                )
                appointmentDao.insert(appt)
                if (leadOrCustomerId.startsWith("LEAD-")) {
                    leadDao.getById(leadOrCustomerId)?.let { lead ->
                        if (lead.stage != LeadPipelineStage.CONVERTED.name) {
                            leadDao.update(lead.copy(stage = LeadPipelineStage.BOOKED.name, updatedAtMs = now))
                        }
                    }
                }
                logAudit("APPOINTMENT_BOOKED", appt.appointmentId, "INFO", "Booked '${appt.businessName}' for ${appt.scheduledLabel}.")
                appt
            }
        }
    }

    /**
     * Creates an idempotent commercial checkout order AND a linked `FinanceInvoiceEntity`
     * (`status = SENT`) inside the existing Finance Department invoice table.
     */
    suspend fun createCheckoutOrder(
        customerId: String,
        productId: String,
        quantity: Int = 1,
        includeSetupFee: Boolean = true,
        paymentMode: PaymentEnvironmentMode = PaymentEnvironmentMode.TEST_MODE,
        idempotencyKey: String = "ORD-KEY-${UUID.randomUUID()}"
    ): Result<RevOrderEntity> {
        val qty = quantity.coerceIn(1, 100)
        return runCatching {
            db.withTransaction {
                orderDao.findByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
                val cust = customerDao.getById(customerId) ?: throw IllegalArgumentException("Customer not found.")
                val prod = productDao.getById(productId) ?: throw IllegalArgumentException("Product not found.")
                val subtotal = prod.priceCents * qty
                val setup = if (includeSetupFee) prod.setupFeeCents else 0L
                val total = subtotal + setup
                val now = System.currentTimeMillis()
                val orderId = "ORD-${UUID.randomUUID().toString().take(8).uppercase()}"
                val invNumber = "INV-AI-${now.toString().takeLast(6)}"
                val finInvId = invoiceDao.insert(
                    FinanceInvoiceEntity(
                        invoiceNumber = invNumber,
                        clientName = cust.businessName,
                        clientEmail = cust.email,
                        department = RevenueEngineCore.BUSINESS_DEPARTMENT,
                        lineItemDescription = "${prod.name} (x$qty)${if (setup > 0L) " + Onboarding Setup" else ""} [${paymentMode.badge}]",
                        subtotalUsd = total / 100.0,
                        taxRatePct = 0.0,
                        totalUsd = total / 100.0,
                        paymentTerms = "Due upon receipt",
                        status = if (paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED) "SENT" else "DRAFT",
                        issuedAt = now,
                        dueAt = now + (14L * 86_400_000L)
                    )
                )
                val order = RevOrderEntity(
                    orderId = orderId,
                    idempotencyKey = idempotencyKey,
                    invoiceNumber = invNumber,
                    linkedFinanceInvoiceId = finInvId,
                    customerId = cust.customerId,
                    customerName = cust.businessName,
                    customerEmail = cust.email,
                    productId = prod.productId,
                    productName = prod.name,
                    quantity = qty,
                    subtotalCents = subtotal,
                    setupFeeCents = setup,
                    totalCents = total,
                    paymentMode = paymentMode.name,
                    status = "PENDING_PAYMENT",
                    checkoutUrl = "https://ais-pre-kwn4aakvckrqhva6zolwnc-386523534461.us-east1.run.app/checkout/$orderId?mode=${paymentMode.name.lowercase(Locale.US)}",
                    createdAtMs = now
                )
                orderDao.insert(order)
                logAudit("ORDER_CREATED", orderId, "INFO", "Invoice $invNumber for ${cust.businessName}: ${FinancialInstrumentEngine.formatUsdFromCents(total)} (${paymentMode.badge}).")
                order
            }
        }
    }

    suspend fun createSubscription(
        customerId: String,
        productId: String,
        paymentMode: PaymentEnvironmentMode = PaymentEnvironmentMode.TEST_MODE,
        externalSubRef: String = ""
    ): Result<RevSubscriptionEntity> {
        return runCatching {
            val cust = customerDao.getById(customerId) ?: throw IllegalArgumentException("Customer not found.")
            val prod = productDao.getById(productId) ?: throw IllegalArgumentException("Product not found.")
            val interval = BillingInterval.fromString(prod.billingInterval)
            if (interval == BillingInterval.ONE_TIME) {
                throw IllegalArgumentException("'${prod.name}' is a one-time product; use Checkout Order instead of Subscription.")
            }
            val now = System.currentTimeMillis()
            val cycleDays = if (interval == BillingInterval.ANNUAL) 365L else 30L
            val sub = RevSubscriptionEntity(
                subscriptionId = "SUB-${UUID.randomUUID().toString().take(8).uppercase()}",
                customerId = cust.customerId,
                customerName = cust.businessName,
                productId = prod.productId,
                productName = prod.name,
                billingInterval = interval.name,
                priceCents = prod.priceCents,
                paymentMode = paymentMode.name,
                status = "ACTIVE",
                externalSubRef = externalSubRef.trim().ifBlank { "sub_test_${UUID.randomUUID().toString().take(8)}" },
                nextBillingAtMs = now + (cycleDays * 86_400_000L),
                createdAtMs = now,
                updatedAtMs = now
            )
            subscriptionDao.insert(sub)
            logAudit("SUBSCRIPTION_CREATED", sub.subscriptionId, "INFO", "${cust.businessName} -> ${prod.name} (${paymentMode.badge}).")
            sub
        }
    }

    suspend fun updateSubscriptionStatus(subscriptionId: String, newStatus: String): Result<RevSubscriptionEntity> {
        val allowed = setOf("ACTIVE", "PAUSED", "CANCELLED")
        val normalized = newStatus.uppercase(Locale.US)
        if (normalized !in allowed) return Result.failure(IllegalArgumentException("Invalid status $newStatus."))
        return runCatching {
            val existing = subscriptionDao.getById(subscriptionId) ?: throw IllegalArgumentException("Subscription not found.")
            val updated = existing.copy(status = normalized, updatedAtMs = System.currentTimeMillis())
            subscriptionDao.update(updated)
            logAudit("SUBSCRIPTION_STATUS", subscriptionId, "INFO", "${existing.customerName}: ${existing.status} -> $normalized.")
            updated
        }
    }

    /**
     * Payment confirmation webhook handler with:
     * 1. Mandatory constant-time HMAC-SHA256 verification + replay tolerance check.
     * 2. Strict `eventId` replay/idempotency blocking (`rev_webhook_events`).
     * 3. Tamper-evident SHA-256 digital receipt generation.
     * 4. Strict TEST_MODE vs LIVE_VERIFIED accounting isolation:
     *    - TEST_MODE captures do NOT touch `SETTLEMENT_VAULT` or post live `finance_ledger_entries`.
     *    - LIVE_VERIFIED requires human `approverName` (>= 3 chars) + external `providerTxRef` (>= 8 chars),
     *      and atomically posts Gross Revenue + Processing Fee to `finance_ledger_entries` AND
     *      credits Net Proceeds (`gross - fee`) to `SETTLEMENT_VAULT.availableCents` + immutable `VaultLedgerPostingEntity`.
     */
    suspend fun processPaymentWebhook(
        eventId: String,
        orderId: String,
        providerType: PaymentProviderType,
        providerTxRef: String,
        rawPayloadJson: String,
        signatureHeader: String,
        webhookSecret: String,
        mode: PaymentEnvironmentMode,
        approverName: String = "",
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Result<RevPaymentEntity> {
        val cleanEvent = eventId.trim()
        if (cleanEvent.length < 6) {
            return Result.failure(IllegalArgumentException("Webhook eventId required (min 6 chars)."))
        }
        val payloadHash = FinancialInstrumentEngine.sha256Hex(rawPayloadJson)
        val sigCheck = RevenueEngineCore.verifyWebhookSignature(
            payload = rawPayloadJson,
            signatureHeader = signatureHeader,
            secret = webhookSecret,
            nowEpochSeconds = nowEpochSeconds
        )
        if (!sigCheck.isValid) {
            runCatching {
                webhookDao.insert(
                    RevWebhookEventEntity(
                        eventId = "REJ-${UUID.randomUUID().toString().take(8)}-$cleanEvent".take(80),
                        provider = providerType.name,
                        eventType = "payment.succeeded",
                        signatureVerified = false,
                        payloadSha256 = payloadHash,
                        processingResult = "REJECTED: ${sigCheck.reason}"
                    )
                )
            }
            logAudit("WEBHOOK_REJECTED", cleanEvent, "WARN", sigCheck.reason)
            return Result.failure(SecurityException("Webhook signature rejected: ${sigCheck.reason}"))
        }
        if (mode == PaymentEnvironmentMode.LIVE_VERIFIED) {
            if (approverName.trim().length < 3) {
                return Result.failure(IllegalArgumentException("LIVE_VERIFIED receipt posting requires explicit human approver identity (min 3 chars)."))
            }
            if (providerTxRef.trim().length < 8) {
                return Result.failure(IllegalArgumentException("LIVE_VERIFIED receipt requires verified external transaction reference (min 8 chars)."))
            }
        }

        return runCatching {
            db.withTransaction {
                if (webhookDao.getById(cleanEvent) != null || paymentDao.findByWebhookEventId(cleanEvent) != null) {
                    throw IllegalStateException("Duplicate webhook replay blocked for eventId '$cleanEvent'.")
                }
                val order = orderDao.getById(orderId) ?: throw IllegalArgumentException("Order $orderId not found.")
                if (order.status == "PAID") {
                    throw IllegalStateException("Order $orderId is already PAID.")
                }
                val now = System.currentTimeMillis()
                val gross = order.totalCents
                val fee = RevenueEngineCore.estimateProcessingFeeCents(gross, providerType)
                val net = max(0L, gross - fee)
                val paymentId = "PAY-${UUID.randomUUID().toString().take(8).uppercase()}"
                val receiptNum = "RCP-${if (mode == PaymentEnvironmentMode.TEST_MODE) "TEST" else "LIVE"}-${now.toString().takeLast(6)}"
                val cleanRef = providerTxRef.trim().ifBlank { "pi_test_${UUID.randomUUID().toString().take(10)}" }
                val receiptDigest = FinancialInstrumentEngine.sha256Hex(
                    "RECEIPT|$paymentId|$receiptNum|$orderId|$cleanEvent|$cleanRef|$gross|$fee|$net|${mode.name}|$now"
                )
                val receiptBody = RevenueEngineCore.buildDigitalReceipt(
                    receiptNumber = receiptNum,
                    mode = mode,
                    customerName = order.customerName,
                    customerEmail = order.customerEmail,
                    itemDescription = "${order.productName} (x${order.quantity})",
                    grossCents = gross,
                    feeCents = fee,
                    netCents = net,
                    providerLabel = providerType.label,
                    providerTxRef = cleanRef,
                    issuedAtMs = now,
                    digestSha256 = receiptDigest
                )
                val postedLive = mode.creditsLiveVault
                if (postedLive) {
                    // 1. Ensure SETTLEMENT_VAULT exists & credit NET cleared proceeds
                    vaultDao.insertIfAbsent(
                        UniversalVaultAccountEntity(
                            vaultType = UniversalVaultType.SETTLEMENT_VAULT.name,
                            displayName = UniversalVaultType.SETTLEMENT_VAULT.displayName,
                            updatedAtMs = now
                        )
                    )
                    val vault = vaultDao.getByType(UniversalVaultType.SETTLEMENT_VAULT.name)
                        ?: throw IllegalStateException("SETTLEMENT_VAULT unavailable.")
                    val newAvail = vault.availableCents + net
                    vaultDao.update(vault.copy(availableCents = newAvail, updatedAtMs = now))
                    vaultPostingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = UniversalVaultType.SETTLEMENT_VAULT.name,
                            postingType = "DEPOSIT_CLEARED",
                            balanceBucket = "AVAILABLE",
                            deltaCents = net,
                            resultingBalanceCents = newAvail,
                            receiptReference = receiptNum,
                            memo = "Verified customer payment ${order.invoiceNumber} (${order.customerName}) net of ${FinancialInstrumentEngine.formatUsdFromCents(fee)} fee",
                            auditDigest = receiptDigest,
                            timestampMs = now
                        )
                    )
                    // 2. Post Gross Revenue & Processing Fee to existing Finance Department ledger
                    ledgerDao.insert(
                        FinanceLedgerEntryEntity(
                            entryType = "REVENUE",
                            accountCode = "4100",
                            accountName = "AI Automation Service Revenue",
                            department = RevenueEngineCore.BUSINESS_DEPARTMENT,
                            counterparty = order.customerName,
                            amountUsd = gross / 100.0,
                            memo = "Verified receipt $receiptNum (${order.productName}) ref=$cleanRef",
                            referenceCode = receiptNum,
                            status = "RECONCILED",
                            entryDateMillis = now,
                            createdAt = now
                        )
                    )
                    if (fee > 0L) {
                        ledgerDao.insert(
                            FinanceLedgerEntryEntity(
                                entryType = "EXPENSE",
                                accountCode = "5110",
                                accountName = "Payment Processing Fees",
                                department = RevenueEngineCore.BUSINESS_DEPARTMENT,
                                counterparty = providerType.label,
                                amountUsd = fee / 100.0,
                                memo = "Processing fee for receipt $receiptNum",
                                referenceCode = receiptNum,
                                status = "RECONCILED",
                                entryDateMillis = now,
                                createdAt = now
                            )
                        )
                    }
                    // 3. Log explicit human verification authorization
                    authRecordDao.insert(
                        AuthorizationRecordEntity(
                            authId = "AUTH-${UUID.randomUUID().toString().take(8).uppercase()}",
                            targetType = "LIVE_PAYMENT_SETTLEMENT",
                            targetId = paymentId,
                            decision = "APPROVED",
                            approverName = approverName.trim(),
                            rationale = "Verified live payment ref $cleanRef for ${order.invoiceNumber}",
                            auditDigest = receiptDigest,
                            timestampMs = now
                        )
                    )
                }

                // Update linked finance invoice & order
                if (order.linkedFinanceInvoiceId > 0L && postedLive) {
                    invoiceDao.updateStatus(order.linkedFinanceInvoiceId, "PAID")
                }
                orderDao.update(order.copy(status = "PAID", paymentMode = mode.name, paidAtMs = now))

                val payment = RevPaymentEntity(
                    paymentId = paymentId,
                    receiptNumber = receiptNum,
                    orderId = orderId,
                    customerId = order.customerId,
                    customerName = order.customerName,
                    providerType = providerType.name,
                    providerTxRef = cleanRef,
                    webhookEventId = cleanEvent,
                    paymentMode = mode.name,
                    grossAmountCents = gross,
                    processingFeeCents = fee,
                    netAmountCents = net,
                    status = if (postedLive) "CAPTURED_LIVE" else "CAPTURED_TEST",
                    postedToVault = postedLive,
                    approverName = approverName.trim(),
                    receiptDigestSha256 = receiptDigest,
                    receiptBody = receiptBody,
                    capturedAtMs = now
                )
                paymentDao.insert(payment)
                webhookDao.insert(
                    RevWebhookEventEntity(
                        eventId = cleanEvent,
                        provider = providerType.name,
                        eventType = "payment.succeeded",
                        signatureVerified = true,
                        payloadSha256 = payloadHash,
                        processingResult = if (postedLive) "POSTED_TO_LEDGER_AND_VAULT" else "RECORDED_TEST_MODE_ONLY",
                        receivedAtMs = now
                    )
                )
                logAudit(
                    action = if (postedLive) "LIVE_PAYMENT_CAPTURED" else "TEST_PAYMENT_CAPTURED",
                    entityId = paymentId,
                    severity = "INFO",
                    detail = "$receiptNum ${FinancialInstrumentEngine.formatUsdFromCents(gross)} (fee ${FinancialInstrumentEngine.formatUsdFromCents(fee)}, postedToVault=$postedLive)."
                )
                payment
            }
        }
    }

    suspend fun requestRefund(paymentId: String, amountCents: Long, reason: String): Result<RevRefundEntity> {
        if (amountCents <= 0L) return Result.failure(IllegalArgumentException("Refund amount must be greater than $0.00."))
        if (reason.trim().length < 5) return Result.failure(IllegalArgumentException("Refund reason required (min 5 chars)."))
        return runCatching {
            val pay = paymentDao.getById(paymentId) ?: throw IllegalArgumentException("Payment not found.")
            val prior = refundDao.sumExecutedRefundsForPayment(paymentId)
            if (prior + amountCents > pay.grossAmountCents) {
                throw IllegalArgumentException("Refund exceeds remaining refundable amount (${FinancialInstrumentEngine.formatUsdFromCents(pay.grossAmountCents - prior)}).")
            }
            val now = System.currentTimeMillis()
            val id = "REF-${UUID.randomUUID().toString().take(8).uppercase()}"
            val refund = RevRefundEntity(
                refundId = id,
                paymentId = paymentId,
                orderId = pay.orderId,
                amountCents = amountCents,
                paymentMode = pay.paymentMode,
                reason = AppBuilderSecurityGuard.redactSecrets(reason.trim().take(300)),
                status = "PENDING_APPROVAL",
                auditDigest = FinancialInstrumentEngine.sha256Hex("REF_REQ|$id|$paymentId|$amountCents|$now"),
                createdAtMs = now
            )
            refundDao.insert(refund)
            logAudit("REFUND_REQUESTED", id, "WARN", "Requested ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} refund for ${pay.receiptNumber} (awaiting human approval).")
            refund
        }
    }

    suspend fun decideRefund(
        refundId: String,
        approve: Boolean,
        approverName: String,
        rationale: String
    ): Result<RevRefundEntity> {
        if (approverName.trim().length < 3) return Result.failure(IllegalArgumentException("Approver name required (min 3 chars)."))
        if (rationale.trim().length < 8) return Result.failure(IllegalArgumentException("Approval rationale required (min 8 chars)."))
        return runCatching {
            db.withTransaction {
                val ref = refundDao.getById(refundId) ?: throw IllegalArgumentException("Refund not found.")
                if (ref.status != "PENDING_APPROVAL") throw IllegalStateException("Refund is already ${ref.status}.")
                val now = System.currentTimeMillis()
                val digest = FinancialInstrumentEngine.sha256Hex("REF_DEC|$refundId|$approve|$approverName|$now")
                if (!approve) {
                    val rejected = ref.copy(
                        status = "REJECTED",
                        approverName = approverName.trim(),
                        approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        decidedAtMs = now
                    )
                    refundDao.update(rejected)
                    logAudit("REFUND_REJECTED", refundId, "INFO", "Rejected by ${approverName.trim()}.")
                    return@withTransaction rejected
                }
                val pay = paymentDao.getById(ref.paymentId) ?: throw IllegalArgumentException("Original payment missing.")
                val prior = refundDao.sumExecutedRefundsForPayment(pay.paymentId)
                if (prior + ref.amountCents > pay.grossAmountCents) {
                    throw IllegalStateException("Refund exceeds gross payment amount.")
                }
                if (ref.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name) {
                    val vault = vaultDao.getByType(UniversalVaultType.SETTLEMENT_VAULT.name)
                        ?: throw IllegalStateException("SETTLEMENT_VAULT unavailable.")
                    val vaultDebit = minOf(ref.amountCents, pay.netAmountCents)
                    if (vault.availableCents < vaultDebit) {
                        throw IllegalStateException("Insufficient SETTLEMENT_VAULT available balance for live refund (${FinancialInstrumentEngine.formatUsdFromCents(vault.availableCents)} available).")
                    }
                    val newAvail = vault.availableCents - vaultDebit
                    vaultDao.update(vault.copy(availableCents = newAvail, updatedAtMs = now))
                    vaultPostingDao.insert(
                        VaultLedgerPostingEntity(
                            vaultType = UniversalVaultType.SETTLEMENT_VAULT.name,
                            postingType = "REFUND_OUT",
                            balanceBucket = "AVAILABLE",
                            deltaCents = -vaultDebit,
                            resultingBalanceCents = newAvail,
                            receiptReference = refundId,
                            memo = "Authorized refund for ${pay.receiptNumber}: ${ref.reason}",
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    ledgerDao.insert(
                        FinanceLedgerEntryEntity(
                            entryType = "EXPENSE",
                            accountCode = "4190",
                            accountName = "Customer Refunds & Returns",
                            department = RevenueEngineCore.BUSINESS_DEPARTMENT,
                            counterparty = pay.customerName,
                            amountUsd = ref.amountCents / 100.0,
                            memo = "Approved refund $refundId for ${pay.receiptNumber}",
                            referenceCode = refundId,
                            status = "RECONCILED",
                            entryDateMillis = now,
                            createdAt = now
                        )
                    )
                }
                val fullRefund = (prior + ref.amountCents) >= pay.grossAmountCents
                paymentDao.update(pay.copy(status = if (fullRefund) "REFUNDED" else "PARTIALLY_REFUNDED"))
                if (fullRefund) {
                    orderDao.getById(pay.orderId)?.let { orderDao.update(it.copy(status = "REFUNDED")) }
                }
                val executed = ref.copy(
                    status = "EXECUTED",
                    approverName = approverName.trim(),
                    approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                    decidedAtMs = now
                )
                refundDao.update(executed)
                authRecordDao.insert(
                    AuthorizationRecordEntity(
                        authId = "AUTH-${UUID.randomUUID().toString().take(8).uppercase()}",
                        targetType = "CUSTOMER_REFUND",
                        targetId = refundId,
                        decision = "APPROVED",
                        approverName = approverName.trim(),
                        rationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                logAudit("REFUND_EXECUTED", refundId, "WARN", "Executed ${FinancialInstrumentEngine.formatUsdFromCents(ref.amountCents)} refund (${ref.paymentMode}).")
                executed
            }
        }
    }

    suspend fun recordOperatingExpense(vendor: String, category: String, amountCents: Long, memo: String): Result<Long> {
        if (vendor.trim().length < 2 || amountCents <= 0L) {
            return Result.failure(IllegalArgumentException("Vendor name and positive expense amount required."))
        }
        return runCatching {
            val now = System.currentTimeMillis()
            val id = ledgerDao.insert(
                FinanceLedgerEntryEntity(
                    entryType = "EXPENSE",
                    accountCode = "5200",
                    accountName = category.trim().ifBlank { "Cloud & Automation Operations" },
                    department = RevenueEngineCore.BUSINESS_DEPARTMENT,
                    counterparty = vendor.trim().take(120),
                    amountUsd = amountCents / 100.0,
                    memo = AppBuilderSecurityGuard.redactSecrets(memo.trim().take(300)),
                    referenceCode = "EXP-${now.toString().takeLast(6)}",
                    status = "POSTED",
                    entryDateMillis = now,
                    createdAt = now
                )
            )
            logAudit("OPERATING_EXPENSE", "EXP-$id", "INFO", "Recorded ${FinancialInstrumentEngine.formatUsdFromCents(amountCents)} expense to ${vendor.trim()}.")
            id
        }
    }

    suspend fun createSupportTicket(customerId: String, subject: String, description: String, priority: String): Result<RevSupportTicketEntity> {
        if (subject.trim().length < 3) return Result.failure(IllegalArgumentException("Ticket subject required (min 3 chars)."))
        return runCatching {
            val cust = customerDao.getById(customerId)
            val ticket = RevSupportTicketEntity(
                ticketId = "TKT-${UUID.randomUUID().toString().take(8).uppercase()}",
                customerId = cust?.customerId ?: "GENERAL",
                customerName = cust?.businessName ?: "General Inquiry",
                subject = subject.trim().take(140),
                description = AppBuilderSecurityGuard.redactSecrets(description.trim().take(800)),
                priority = priority.uppercase(Locale.US).ifBlank { "NORMAL" }
            )
            ticketDao.insert(ticket)
            logAudit("SUPPORT_TICKET_OPENED", ticket.ticketId, "INFO", "${ticket.customerName}: ${ticket.subject}")
            ticket
        }
    }

    suspend fun resolveSupportTicket(ticketId: String, resolutionNote: String): Result<RevSupportTicketEntity> {
        return runCatching {
            val existing = ticketDao.getById(ticketId) ?: throw IllegalArgumentException("Ticket not found.")
            val updated = existing.copy(
                status = "RESOLVED",
                resolutionNote = AppBuilderSecurityGuard.redactSecrets(resolutionNote.trim().ifBlank { "Resolved by operator." }),
                updatedAtMs = System.currentTimeMillis()
            )
            ticketDao.update(updated)
            logAudit("SUPPORT_TICKET_RESOLVED", ticketId, "INFO", updated.resolutionNote)
            updated
        }
    }

    /**
     * Syncs verified payment receipt metadata to Firestore `/users/{uid}/revenue_records/{paymentId}`.
     * Strictly requires Google Sign-In; never uses anonymous authentication.
     */
    suspend fun syncReceiptsToFirestore(firestore: FirebaseFirestore): Result<Int> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google on Cloud & Ops Hub before syncing to Firestore."))
        return try {
            val items = paymentDao.getAllOnce()
            var count = 0
            for (p in items) {
                val payload = mapOf(
                    "userId" to uid,
                    "recordId" to p.paymentId,
                    "receiptNumber" to p.receiptNumber,
                    "paymentMode" to p.paymentMode,
                    "grossAmountCents" to p.grossAmountCents,
                    "processingFeeCents" to p.processingFeeCents,
                    "netAmountCents" to p.netAmountCents,
                    "status" to p.status,
                    "receiptDigestSha256" to p.receiptDigestSha256,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("users").document(uid)
                    .collection("revenue_records").document(p.paymentId)
                    .set(payload).await()
                count++
            }
            logAudit("REVENUE_FIRESTORE_SYNC", "CLOUD", "INFO", "Synced $count payment receipt(s) for uid=$uid.")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppBuilderSecurityGuard.redactSecrets(e.message ?: "Firestore sync failed")))
        }
    }

    private suspend fun logAudit(action: String, entityId: String, severity: String, detail: String) {
        val safe = AppBuilderSecurityGuard.redactSecrets(detail)
        val now = System.currentTimeMillis()
        globalAuditDao.insert(
            AuditLogEntity(
                category = "REVENUE_ENGINE",
                action = action,
                detail = "[$entityId] $safe",
                severity = severity,
                timestamp = now
            )
        )
        runCatching { fileAuditLogger?.append("REVENUE_ENGINE", action, "[$entityId] $safe") }
    }
}
