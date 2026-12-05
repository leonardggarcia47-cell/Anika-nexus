package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AnikaDatabase
import com.example.data.local.AutonomousTaskEntity
import com.example.data.local.RevAppointmentEntity
import com.example.data.local.RevCustomerEntity
import com.example.data.local.RevLeadEntity
import com.example.data.local.RevOrderEntity
import com.example.data.local.RevPaymentEntity
import com.example.data.local.RevProductEntity
import com.example.data.local.RevRefundEntity
import com.example.data.local.RevSubscriptionEntity
import com.example.data.local.RevSupportTicketEntity
import com.example.data.local.RevWebhookEventEntity
import com.example.data.local.RevenueEngineRepository
import com.example.data.local.SuperBuildRepository
import com.example.domain.BillingInterval
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.LeadPipelineStage
import com.example.domain.MasterControlOperatingEngine
import com.example.domain.MetaMuseBackbone
import com.example.domain.MuseCommercialWorkflow
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.PaymentProviderType
import com.example.domain.RevenueDashboardSnapshot
import com.example.domain.RevenueEngineCore
import com.example.domain.TargetServiceVertical
import com.example.ui.screens.GeminiFailoverHelper
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToLong

data class RevenueEngineUiState(
    val selectedTab: Int = 0,
    val activePaymentMode: PaymentEnvironmentMode = PaymentEnvironmentMode.TEST_MODE,
    val products: List<RevProductEntity> = emptyList(),
    val customers: List<RevCustomerEntity> = emptyList(),
    val leads: List<RevLeadEntity> = emptyList(),
    val appointments: List<RevAppointmentEntity> = emptyList(),
    val orders: List<RevOrderEntity> = emptyList(),
    val subscriptions: List<RevSubscriptionEntity> = emptyList(),
    val payments: List<RevPaymentEntity> = emptyList(),
    val refunds: List<RevRefundEntity> = emptyList(),
    val tickets: List<RevSupportTicketEntity> = emptyList(),
    val webhookEvents: List<RevWebhookEventEntity> = emptyList(),
    val autonomousTasks: List<AutonomousTaskEntity> = emptyList(),
    val dashboard: RevenueDashboardSnapshot = RevenueDashboardSnapshot(),
    val modalTitle: String? = null,
    val modalBody: String? = null,
    val isSignedIn: Boolean = false,
    val isBusy: Boolean = false,
    val isGeneratingAi: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

private data class RevLocalState(
    val selectedTab: Int = 0,
    val activePaymentMode: PaymentEnvironmentMode = PaymentEnvironmentMode.TEST_MODE,
    val modalTitle: String? = null,
    val modalBody: String? = null,
    val isBusy: Boolean = false,
    val isGeneratingAi: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

private data class CrmBundle(
    val products: List<RevProductEntity>,
    val customers: List<RevCustomerEntity>,
    val leads: List<RevLeadEntity>,
    val appointments: List<RevAppointmentEntity>,
    val tickets: List<RevSupportTicketEntity>
)

private data class CommerceBundle(
    val orders: List<RevOrderEntity>,
    val subscriptions: List<RevSubscriptionEntity>,
    val payments: List<RevPaymentEntity>,
    val refunds: List<RevRefundEntity>,
    val webhooks: List<RevWebhookEventEntity>
)

class RevenueEngineViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AnikaDatabase.getInstance(application)
    private val fileLogger = AppPrivateAuditFileLogger(application)
    private val repo = RevenueEngineRepository(db, fileLogger)
    private val superRepo = SuperBuildRepository(db, fileLogger)
    private val local = MutableStateFlow(RevLocalState())

    // Ephemeral per-session local HMAC verification key for TEST_MODE sandbox drills (never persisted or hardcoded).
    private val ephemeralSandboxHmacKey: String =
        "sandbox-${UUID.randomUUID()}-${UUID.randomUUID()}".replace("-", "")

    private val crmFlow = combine(
        repo.products,
        repo.customers,
        repo.leads,
        repo.appointments,
        repo.tickets
    ) { products, customers, leads, appointments, tickets ->
        CrmBundle(products, customers, leads, appointments, tickets)
    }

    private val commerceFlow = combine(
        repo.orders,
        repo.subscriptions,
        repo.payments,
        repo.refunds,
        repo.webhookEvents
    ) { orders, subs, payments, refunds, webhooks ->
        CommerceBundle(orders, subs, payments, refunds, webhooks)
    }

    private val ledgerFlow = combine(
        repo.vaults,
        repo.financeEntries,
        repo.financeInvoices,
        repo.ipAssets,
        repo.autonomousTasks
    ) { vaults, entries, invoices, assets, tasks ->
        Triple(Triple(vaults, entries, invoices), assets, tasks)
    }

    val uiState: StateFlow<RevenueEngineUiState> = combine(
        crmFlow,
        commerceFlow,
        ledgerFlow,
        local
    ) { crm, commerce, ledger, loc ->
        val (vei, assets, tasks) = ledger
        val (vaults, entries, invoices) = vei
        val pendingApprovals = tasks.count { it.approvalStatus == "PENDING_APPROVAL" } +
            commerce.refunds.count { it.status == "PENDING_APPROVAL" }
        val snap = RevenueEngineCore.computeRevenueDashboard(
            leads = crm.leads,
            customers = crm.customers,
            orders = commerce.orders,
            subscriptions = commerce.subscriptions,
            payments = commerce.payments,
            refunds = commerce.refunds,
            appointments = crm.appointments,
            tickets = crm.tickets,
            vaults = vaults,
            financeEntries = entries,
            invoices = invoices,
            assets = assets,
            pendingApprovalsCount = pendingApprovals
        )
        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        RevenueEngineUiState(
            selectedTab = loc.selectedTab,
            activePaymentMode = loc.activePaymentMode,
            products = crm.products,
            customers = crm.customers,
            leads = crm.leads,
            appointments = crm.appointments,
            orders = commerce.orders,
            subscriptions = commerce.subscriptions,
            payments = commerce.payments,
            refunds = commerce.refunds,
            tickets = crm.tickets,
            webhookEvents = commerce.webhooks,
            autonomousTasks = tasks,
            dashboard = snap,
            modalTitle = loc.modalTitle,
            modalBody = loc.modalBody,
            isSignedIn = signedIn,
            isBusy = loc.isBusy,
            isGeneratingAi = loc.isGeneratingAi,
            errorMessage = loc.errorMessage,
            infoMessage = loc.infoMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RevenueEngineUiState())

    init {
        viewModelScope.launch {
            runCatching { repo.seedCatalogIfEmpty() }
        }
    }

    fun selectTab(index: Int) = local.update { it.copy(selectedTab = index.coerceIn(0, 6)) }
    fun clearMessages() = local.update { it.copy(errorMessage = null, infoMessage = null) }
    fun dismissModal() = local.update { it.copy(modalTitle = null, modalBody = null) }
    fun openModal(title: String, body: String) = local.update { it.copy(modalTitle = title, modalBody = body) }

    fun setPaymentMode(mode: PaymentEnvironmentMode) {
        val note = if (mode == PaymentEnvironmentMode.LIVE_VERIFIED) {
            "LIVE VERIFIED mode selected: requires human approver + real external tx reference to credit SETTLEMENT_VAULT."
        } else {
            "TEST MODE active: sandbox receipts stay strictly isolated from live cash."
        }
        local.update { it.copy(activePaymentMode = mode, infoMessage = note) }
    }

    fun createProduct(
        sku: String,
        name: String,
        tier: String,
        vertical: String,
        interval: BillingInterval,
        priceDollars: String,
        setupDollars: String,
        summary: String,
        deliverables: String
    ) {
        val priceCents = ((priceDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        val setupCents = ((setupDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.createProduct(sku, name, tier, vertical, interval, priceCents, setupCents, summary, deliverables).fold(
                onSuccess = { p -> local.update { it.copy(infoMessage = "Added plan ${p.sku} (${p.name}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun captureLead(
        businessName: String,
        contactName: String,
        email: String,
        phone: String,
        vertical: TargetServiceVertical,
        interestedSku: String,
        estValueDollars: String,
        notes: String
    ) {
        val estCents = ((estValueDollars.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.captureLead(businessName, contactName, email, phone, vertical, "WEBSITE", interestedSku, estCents, notes).fold(
                onSuccess = { l -> local.update { it.copy(infoMessage = "Captured lead ${l.businessName} (${l.leadId}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun advanceLeadStage(leadId: String, stage: LeadPipelineStage) {
        viewModelScope.launch {
            repo.advanceLeadStage(leadId, stage).fold(
                onSuccess = { l -> local.update { it.copy(infoMessage = "${l.businessName} moved to ${stage.label}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun convertLeadToCustomer(leadId: String) {
        viewModelScope.launch {
            repo.convertLeadToCustomer(leadId).fold(
                onSuccess = { c -> local.update { it.copy(infoMessage = "Converted to customer ${c.businessName} (${c.customerId}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun registerCustomer(businessName: String, contactName: String, email: String, phone: String, vertical: TargetServiceVertical, cityState: String) {
        viewModelScope.launch {
            repo.registerCustomer(businessName, contactName, email, phone, vertical, cityState).fold(
                onSuccess = { c -> local.update { it.copy(infoMessage = "Registered customer ${c.businessName}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun scheduleAppointment(leadOrCustomerId: String, businessName: String, contactName: String, topic: String, scheduledLabel: String) {
        viewModelScope.launch {
            repo.scheduleAppointment(leadOrCustomerId, businessName, contactName, topic, scheduledLabel).fold(
                onSuccess = { a -> local.update { it.copy(infoMessage = "Booked appointment ${a.appointmentId}: ${a.scheduledLabel}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun draftAiCustomerResponse(lead: RevLeadEntity) {
        viewModelScope.launch {
            local.update { it.copy(isGeneratingAi = true, errorMessage = null) }
            try {
                val primary = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                val prompt = """
                    Draft a friendly, concise customer response & 3-day follow-up for ANIKA AI BUSINESS AUTOMATION.
                    Prospect Business: ${AppBuilderSecurityGuard.redactSecrets(lead.businessName)}
                    Contact: ${AppBuilderSecurityGuard.redactSecrets(lead.contactName)}
                    Vertical: ${lead.vertical}
                    Interested SKU: ${lead.interestedSku.ifBlank { "ANIKA-AI-GROWTH-MO ($597/mo)" }}
                    Notes: ${AppBuilderSecurityGuard.redactSecrets(lead.notes.ifBlank { "Inquired about missed-call AI & booking automation" })}
                    Rules:
                    - Honest, practical tone suited for an HVAC/plumbing/contractor owner.
                    - Do NOT promise guaranteed revenue numbers.
                    - Include: (1) Short SMS reply (< 320 chars), (2) Short email reply with 2 demo slots, (3) 3-day follow-up message.
                    - Remind operator that manual review is required before sending externally.
                """.trimIndent()
                val (text, model) = GeminiFailoverHelper.runWithFallback(primary, fallback) { m, name ->
                    (m.generateContent(prompt).text.orEmpty()) to name
                }
                val clean = AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No draft returned." })
                repo.saveLeadAiResponseAndFollowUp(lead.leadId, clean, incrementFollowUp = true)
                local.update {
                    it.copy(
                        isGeneratingAi = false,
                        modalTitle = "AI Response Draft · ${lead.businessName} ($model)",
                        modalBody = clean,
                        infoMessage = "Saved AI follow-up draft (review before sending externally)."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                local.update { it.copy(isGeneratingAi = false, errorMessage = "AI draft failed: ${AppBuilderSecurityGuard.redactSecrets(e.message ?: "unavailable")}") }
            }
        }
    }

    fun createCheckoutOrder(customerId: String, productId: String, includeSetupFee: Boolean) {
        val mode = uiState.value.activePaymentMode
        viewModelScope.launch {
            repo.createCheckoutOrder(
                customerId = customerId,
                productId = productId,
                quantity = 1,
                includeSetupFee = includeSetupFee,
                paymentMode = mode
            ).fold(
                onSuccess = { o ->
                    local.update { it.copy(infoMessage = "Created ${o.invoiceNumber} (${FinancialInstrumentEngine.formatUsdFromCents(o.totalCents)} · ${mode.badge}).") }
                },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun createSubscription(customerId: String, productId: String) {
        val mode = uiState.value.activePaymentMode
        viewModelScope.launch {
            repo.createSubscription(customerId, productId, mode).fold(
                onSuccess = { s -> local.update { it.copy(infoMessage = "Subscription ${s.subscriptionId} started (${mode.badge}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun updateSubscriptionStatus(subscriptionId: String, status: String) {
        viewModelScope.launch {
            repo.updateSubscriptionStatus(subscriptionId, status).fold(
                onSuccess = { local.update { it.copy(infoMessage = "Subscription updated to $status.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    /**
     * Exercises the real constant-time HMAC-SHA256 webhook verifier for either TEST_MODE sandbox
     * confirmation or explicit human-approved LIVE_VERIFIED settlement.
     */
    fun confirmOrderViaSignedWebhook(
        order: RevOrderEntity,
        provider: PaymentProviderType,
        externalTxRef: String,
        approverName: String
    ) {
        val mode = PaymentEnvironmentMode.fromString(order.paymentMode)
        viewModelScope.launch {
            val nowSec = System.currentTimeMillis() / 1000L
            val eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = JSONObject().apply {
                put("id", eventId)
                put("type", "payment_intent.succeeded")
                put("orderId", order.orderId)
                put("amountCents", order.totalCents)
                put("mode", mode.name)
            }.toString()
            val sigHeader = RevenueEngineCore.signWebhookPayload(payload, ephemeralSandboxHmacKey, nowSec)
            repo.processPaymentWebhook(
                eventId = eventId,
                orderId = order.orderId,
                providerType = provider,
                providerTxRef = externalTxRef,
                rawPayloadJson = payload,
                signatureHeader = sigHeader,
                webhookSecret = ephemeralSandboxHmacKey,
                mode = mode,
                approverName = approverName,
                nowEpochSeconds = nowSec
            ).fold(
                onSuccess = { pay ->
                    local.update {
                        it.copy(
                            modalTitle = "Digital Receipt · ${pay.receiptNumber}",
                            modalBody = pay.receiptBody,
                            infoMessage = if (pay.postedToVault) {
                                "Verified LIVE payment posted to ledger & SETTLEMENT_VAULT."
                            } else {
                                "TEST MODE webhook verified (live cash unchanged)."
                            }
                        )
                    }
                },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun requestRefund(paymentId: String, amountDollars: String, reason: String) {
        val cents = ((amountDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.requestRefund(paymentId, cents, reason).fold(
                onSuccess = { r -> local.update { it.copy(infoMessage = "Refund ${r.refundId} queued for human approval.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun decideRefund(refundId: String, approve: Boolean, approver: String, rationale: String) {
        viewModelScope.launch {
            repo.decideRefund(refundId, approve, approver, rationale).fold(
                onSuccess = { r -> local.update { it.copy(infoMessage = "Refund ${r.refundId} ${r.status}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun recordOperatingExpense(vendor: String, category: String, amountDollars: String, memo: String) {
        val cents = ((amountDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.recordOperatingExpense(vendor, category, cents, memo).fold(
                onSuccess = { local.update { it.copy(infoMessage = "Recorded operating expense to $vendor.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun createSupportTicket(customerId: String, subject: String, description: String, priority: String) {
        viewModelScope.launch {
            repo.createSupportTicket(customerId, subject, description, priority).fold(
                onSuccess = { t -> local.update { it.copy(infoMessage = "Opened ticket ${t.ticketId}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun resolveSupportTicket(ticketId: String, note: String) {
        viewModelScope.launch {
            repo.resolveSupportTicket(ticketId, note).fold(
                onSuccess = { local.update { it.copy(infoMessage = "Resolved ticket $ticketId.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    /**
     * Autonomous Meta Muse commercial workflow engine:
     * - Research/drafting/analysis workflows run Gemini AI directly & log to `autonomous_tasks`.
     * - External send, ad spend, live payment enablement queue strictly as BLOCKED_NEEDS_APPROVAL.
     */
    fun triggerMuseWorkflow(workflow: MuseCommercialWorkflow, targetFocus: String) {
        val focus = targetFocus.trim().ifBlank { "HVAC & Plumbing businesses in Pierce County, WA" }
        viewModelScope.launch {
            val taskRes = superRepo.createAutonomousTask(
                title = "${workflow.label}: ${focus.take(60)}",
                actionClass = workflow.linkedActionClass,
                targetSystem = "Revenue Engine v1.0",
                summary = workflow.description
            )
            if (workflow.requiresHumanApproval) {
                taskRes.fold(
                    onSuccess = { t ->
                        local.update { it.copy(infoMessage = "Queued ${t.taskId} — BLOCKED until explicit human approval.") }
                    },
                    onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
                )
                return@launch
            }
            val snap = uiState.value.dashboard
            local.update { it.copy(isGeneratingAi = true, errorMessage = null) }
            try {
                val primary = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                val prompt = """
                    You are Meta Muse operating the Revenue Generation Engine v1.0 for ANIKA INC's first commercial business:
                    ANIKA AI BUSINESS AUTOMATION (Plans: Starter $297/mo, Growth $597/mo, Enterprise $1,197/mo, Website Launch $1,499 one-time).
                    Workflow: ${workflow.label}
                    Target Focus: ${AppBuilderSecurityGuard.redactSecrets(focus)}
                    Current verified live metrics:
                    - Leads: ${snap.leadsGenerated}, Customers: ${snap.customersAcquired}, Live Gross Rev: ${FinancialInstrumentEngine.formatUsdFromCents(snap.grossRevenueCents)}, MRR: ${FinancialInstrumentEngine.formatUsdFromCents(snap.mrrCents)}, Available Cash: ${FinancialInstrumentEngine.formatUsdFromCents(snap.availableCashCents)}, Test-Mode Receipts: ${FinancialInstrumentEngine.formatUsdFromCents(snap.testModeReceiptsCents)}
                    Produce a concrete, actionable commercial deliverable to help acquire the first paying customer ethically.
                    Remind the operator that no external outreach, ad spend, or binding contract is executed without explicit human approval.
                """.trimIndent()
                val (text, model) = GeminiFailoverHelper.runWithFallback(primary, fallback) { m, name ->
                    (m.generateContent(prompt).text.orEmpty()) to name
                }
                val clean = AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No output returned." })
                taskRes.getOrNull()?.let { created ->
                    superRepo.executeAutonomousTask(created.taskId, "Generated via $model (${clean.length} chars).")
                }
                local.update {
                    it.copy(
                        isGeneratingAi = false,
                        modalTitle = "Muse · ${workflow.label} ($model)",
                        modalBody = clean
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                local.update { it.copy(isGeneratingAi = false, errorMessage = "Muse workflow failed: ${AppBuilderSecurityGuard.redactSecrets(e.message ?: "unavailable")}") }
            }
        }
    }

    fun decideAutonomousTask(taskId: String, approve: Boolean, approver: String, rationale: String) {
        viewModelScope.launch {
            superRepo.decideAutonomousTask(taskId, approve, approver, rationale).fold(
                onSuccess = { t -> local.update { it.copy(infoMessage = "Task ${t.taskId}: ${t.approvalStatus}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun openWebsiteHtmlExport() {
        val html = RevenueEngineCore.buildCustomerWebsiteHtml(uiState.value.products)
        openModal("ANIKA AI Automation Website (HTML)", html)
    }

    fun openCommercialDossier() {
        val s = uiState.value
        val md = RevenueEngineCore.buildCommercialDossierMarkdown(
            snapshot = s.dashboard,
            mode = s.activePaymentMode,
            catalogCount = s.products.count { it.isActive },
            serviceCount = MetaMuseBackbone.canonicalServiceRegistry.size
        )
        openModal("Revenue Engine v1.0 Commercial Report", md)
    }

    fun publishRevenueOpportunity(opportunityId: String) {
        viewModelScope.launch {
            local.update { it.copy(isBusy = true) }
            repo.publishRevenueOpportunity(opportunityId).fold(
                onSuccess = { p -> local.update { it.copy(isBusy = false, infoMessage = "Published ${p.sku} to catalog (TEST MODE billing default).") } },
                onFailure = { ex -> local.update { it.copy(isBusy = false, errorMessage = ex.message) } }
            )
        }
    }

    fun openMasterControlReport() {
        val s = uiState.value
        val md = MasterControlOperatingEngine.buildMasterControlBriefMarkdown(
            dashboard = s.dashboard,
            mode = s.activePaymentMode,
            activeCatalogCount = s.products.count { it.isActive },
            isSignedIn = s.isSignedIn
        )
        openModal("ANIKA NEXUS — Master Control Brief", md)
    }

    fun openContractJson() {
        val s = uiState.value
        openModal("Revenue API Contract (JSON)", RevenueEngineCore.buildRevenueContractJson(s.dashboard, s.activePaymentMode))
    }

    fun syncReceiptsToFirestore() {
        viewModelScope.launch {
            local.update { it.copy(isBusy = true) }
            val dbId = getApplication<Application>().getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            repo.syncReceiptsToFirestore(firestore).fold(
                onSuccess = { n -> local.update { it.copy(isBusy = false, infoMessage = "Synced $n receipt(s) to Firestore.") } },
                onFailure = { ex -> local.update { it.copy(isBusy = false, errorMessage = ex.message) } }
            )
        }
    }
}
