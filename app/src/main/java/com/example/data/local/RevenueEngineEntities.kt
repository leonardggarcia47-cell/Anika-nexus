package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room v10 normalized entities for the ANIKA INC — Revenue Generation Engine v1.0
 * and first commercial business: ANIKA AI BUSINESS AUTOMATION.
 *
 * Monetary fields are stored strictly as exact integer cents (`Long`).
 * Preserves all prior v1–v9 tables without destructive resets (`MIGRATION_9_10`).
 */

@Entity(
    tableName = "rev_products",
    indices = [Index(value = ["sku"], unique = true)]
)
data class RevProductEntity(
    @PrimaryKey val productId: String,
    val sku: String,
    val businessUnit: String = "ANIKA AI BUSINESS AUTOMATION",
    val name: String,
    val tierLabel: String,
    val verticalFocus: String,
    val billingInterval: String, // ONE_TIME, MONTHLY, ANNUAL
    val priceCents: Long,
    val setupFeeCents: Long = 0L,
    val summary: String,
    val deliverablesPipe: String, // Pipe-delimited deliverables list
    val isActive: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_customers",
    indices = [Index(value = ["email"], unique = true)]
)
data class RevCustomerEntity(
    @PrimaryKey val customerId: String,
    val businessName: String,
    val contactName: String,
    val email: String,
    val phone: String = "",
    val vertical: String, // TargetServiceVertical enum name
    val cityState: String = "WA",
    val status: String = "ACTIVE", // ACTIVE, PAUSED, CHURNED
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_leads",
    indices = [Index(value = ["stage"])]
)
data class RevLeadEntity(
    @PrimaryKey val leadId: String,
    val businessName: String,
    val contactName: String,
    val email: String = "",
    val phone: String = "",
    val vertical: String, // TargetServiceVertical enum name
    val sourceChannel: String = "WEBSITE", // WEBSITE, CALL, REFERRAL, OUTBOUND_RESEARCH
    val interestedSku: String = "",
    val estimatedValueCents: Long = 0L,
    val stage: String = "NEW", // LeadPipelineStage enum name
    val lastAiResponseDraft: String = "",
    val followUpCount: Int = 0,
    val nextFollowUpAtMs: Long? = null,
    val convertedCustomerId: String? = null,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_appointments",
    indices = [Index(value = ["leadOrCustomerId"])]
)
data class RevAppointmentEntity(
    @PrimaryKey val appointmentId: String,
    val leadOrCustomerId: String,
    val businessName: String,
    val contactName: String,
    val topic: String,
    val scheduledLabel: String,
    val scheduledAtMs: Long,
    val status: String = "SCHEDULED", // SCHEDULED, CONFIRMED, COMPLETED, CANCELLED
    val reminderSent: Boolean = false,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_orders",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["customerId"])
    ]
)
data class RevOrderEntity(
    @PrimaryKey val orderId: String,
    val idempotencyKey: String,
    val invoiceNumber: String,
    val linkedFinanceInvoiceId: Long = 0L,
    val customerId: String,
    val customerName: String,
    val customerEmail: String,
    val productId: String,
    val productName: String,
    val quantity: Int = 1,
    val subtotalCents: Long,
    val setupFeeCents: Long = 0L,
    val totalCents: Long,
    val currency: String = "USD",
    val paymentMode: String = "TEST_MODE", // TEST_MODE, LIVE_VERIFIED
    val status: String = "PENDING_PAYMENT", // PENDING_PAYMENT, PAID, REFUNDED, CANCELLED
    val checkoutUrl: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val paidAtMs: Long? = null
)

@Entity(
    tableName = "rev_subscriptions",
    indices = [Index(value = ["customerId"])]
)
data class RevSubscriptionEntity(
    @PrimaryKey val subscriptionId: String,
    val customerId: String,
    val customerName: String,
    val productId: String,
    val productName: String,
    val billingInterval: String, // MONTHLY, ANNUAL
    val priceCents: Long,
    val paymentMode: String = "TEST_MODE", // TEST_MODE, LIVE_VERIFIED
    val status: String = "ACTIVE", // ACTIVE, PAUSED, PAST_DUE, CANCELLED
    val externalSubRef: String = "",
    val nextBillingAtMs: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_payments",
    indices = [
        Index(value = ["webhookEventId"], unique = true),
        Index(value = ["orderId"])
    ]
)
data class RevPaymentEntity(
    @PrimaryKey val paymentId: String,
    val receiptNumber: String,
    val orderId: String,
    val customerId: String,
    val customerName: String,
    val providerType: String, // PaymentProviderType enum name
    val providerTxRef: String,
    val webhookEventId: String,
    val paymentMode: String, // TEST_MODE, LIVE_VERIFIED
    val grossAmountCents: Long,
    val processingFeeCents: Long,
    val netAmountCents: Long,
    val currency: String = "USD",
    val status: String, // CAPTURED_TEST, CAPTURED_LIVE, PARTIALLY_REFUNDED, REFUNDED, FAILED
    val postedToVault: Boolean = false,
    val approverName: String = "",
    val receiptDigestSha256: String,
    val receiptBody: String,
    val capturedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rev_refunds",
    indices = [Index(value = ["paymentId"])]
)
data class RevRefundEntity(
    @PrimaryKey val refundId: String,
    val paymentId: String,
    val orderId: String,
    val amountCents: Long,
    val paymentMode: String, // TEST_MODE, LIVE_VERIFIED
    val reason: String,
    val status: String = "PENDING_APPROVAL", // PENDING_APPROVAL, EXECUTED, REJECTED
    val approverName: String? = null,
    val approvalRationale: String? = null,
    val auditDigest: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val decidedAtMs: Long? = null
)

@Entity(
    tableName = "rev_support_tickets",
    indices = [Index(value = ["customerId"])]
)
data class RevSupportTicketEntity(
    @PrimaryKey val ticketId: String,
    val customerId: String,
    val customerName: String,
    val subject: String,
    val description: String,
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH, URGENT
    val status: String = "OPEN", // OPEN, IN_PROGRESS, RESOLVED
    val resolutionNote: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "rev_webhook_events")
data class RevWebhookEventEntity(
    @PrimaryKey val eventId: String,
    val provider: String,
    val eventType: String,
    val signatureVerified: Boolean,
    val payloadSha256: String,
    val processingResult: String,
    val receivedAtMs: Long = System.currentTimeMillis()
)
