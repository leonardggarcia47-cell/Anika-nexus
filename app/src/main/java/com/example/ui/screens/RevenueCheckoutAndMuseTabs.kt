package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BillingInterval
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.MuseCommercialWorkflow
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.PaymentProviderType
import com.example.ui.RevenueEngineUiState
import com.example.ui.RevenueEngineViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueCheckoutAndBillingTab(state: RevenueEngineUiState, vm: RevenueEngineViewModel) {
    val fmt = FinancialInstrumentEngine::formatUsdFromCents
    var selectedCustomerId by remember(state.customers) { mutableStateOf(state.customers.firstOrNull()?.customerId.orEmpty()) }
    var selectedProductId by remember(state.products) { mutableStateOf(state.products.firstOrNull()?.productId.orEmpty()) }
    var includeSetup by remember { mutableStateOf(true) }
    var provider by remember { mutableStateOf(PaymentProviderType.STRIPE_TEST) }
    var txRef by remember { mutableStateOf("") }
    var approver by remember { mutableStateOf("Leonard Garcia") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "PRODUCT CHECKOUT & INVOICING", subtitle = "Creates linked Finance Dept invoice + idempotent order")
            Spacer(Modifier.height(6.dp))
            if (state.customers.isEmpty()) {
                Text("Convert or register a customer in the Leads & CRM tab first.", style = MaterialTheme.typography.bodySmall, color = PendingAmber)
            } else {
                Text("Customer:", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.customers.forEach { c ->
                        FilterChip(selected = selectedCustomerId == c.customerId, onClick = { selectedCustomerId = c.customerId }, label = { Text(c.businessName.take(22)) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Service Plan:", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.products.forEach { p ->
                        FilterChip(selected = selectedProductId == p.productId, onClick = { selectedProductId = p.productId }, label = { Text("${p.tierLabel} (${fmt(p.priceCents)})") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeSetup, onCheckedChange = { includeSetup = it })
                    Text("Include one-time onboarding setup fee", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.createCheckoutOrder(selectedCustomerId, selectedProductId, includeSetup) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).testTag("btn_create_checkout")
                    ) {
                        Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create Checkout", fontWeight = FontWeight.Bold)
                    }
                    val selProd = state.products.firstOrNull { it.productId == selectedProductId }
                    if (selProd != null && BillingInterval.fromString(selProd.billingInterval) != BillingInterval.ONE_TIME) {
                        OutlinedButton(
                            onClick = { vm.createSubscription(selectedCustomerId, selectedProductId) },
                            modifier = Modifier.weight(1f).testTag("btn_create_sub")
                        ) { Text("Start Sub") }
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "WEBHOOK PAYMENT VERIFICATION", subtitle = "Constant-time HMAC-SHA256 signature & replay protection")
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PaymentProviderType.entries.forEach { p ->
                    FilterChip(selected = provider == p, onClick = { provider = p }, label = { Text(p.name) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = txRef, onValueChange = { txRef = it }, label = { Text("External Tx Ref (req. live)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = approver, onValueChange = { approver = it }, label = { Text("Approver (req. live)") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            state.orders.forEach { o ->
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${o.invoiceNumber} · ${o.customerName}", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${o.productName} · ${fmt(o.totalCents)} [${o.paymentMode}]", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    StatusPill(
                        label = o.status,
                        tone = if (o.status == "PAID") StatusTone.SUCCESS else if (o.status == "REFUNDED") StatusTone.ERROR else StatusTone.WARNING
                    )
                }
                if (o.status == "PENDING_PAYMENT") {
                    val isLive = o.paymentMode == PaymentEnvironmentMode.LIVE_VERIFIED.name
                    Button(
                        onClick = { vm.confirmOrderViaSignedWebhook(o, provider, txRef, approver) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) ConfirmedEmerald else PendingAmber,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("btn_confirm_webhook_${o.orderId}")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isLive) "VERIFY SIGNED LIVE WEBHOOK & CREDIT VAULT" else "VERIFY SIGNED TEST-MODE WEBHOOK", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        SectionHeader(title = "SUBSCRIPTIONS (${state.subscriptions.size})", subtitle = "Manage recurring billing status")
        state.subscriptions.forEach { s ->
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("${s.customerName} · ${s.productName}", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${fmt(s.priceCents)} / ${s.billingInterval} · ${s.paymentMode}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    StatusPill(label = s.status, tone = if (s.status == "ACTIVE") StatusTone.SUCCESS else StatusTone.WARNING)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    if (s.status != "ACTIVE") OutlinedButton(onClick = { vm.updateSubscriptionStatus(s.subscriptionId, "ACTIVE") }) { Text("Resume") }
                    if (s.status == "ACTIVE") OutlinedButton(onClick = { vm.updateSubscriptionStatus(s.subscriptionId, "PAUSED") }) { Text("Pause") }
                    if (s.status != "CANCELLED") OutlinedButton(onClick = { vm.updateSubscriptionStatus(s.subscriptionId, "CANCELLED") }) { Text("Cancel") }
                }
            }
        }

        SectionHeader(title = "DIGITAL RECEIPTS (${state.payments.size})", subtitle = "SHA-256 tamper-evident payment receipts")
        state.payments.forEach { p ->
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${p.receiptNumber} · ${p.customerName}", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("Gross ${fmt(p.grossAmountCents)} · Fee ${fmt(p.processingFeeCents)} · Net ${fmt(p.netAmountCents)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                        Text("Vault Posted: ${if (p.postedToVault) "YES (SETTLEMENT_VAULT)" else "NO (TEST MODE)"}", style = MaterialTheme.typography.labelSmall, color = if (p.postedToVault) ConfirmedEmerald else PendingAmber)
                    }
                    OutlinedButton(onClick = { vm.openModal("Digital Receipt · ${p.receiptNumber}", p.receiptBody) }) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = "View Receipt", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueServiceAndRefundsTab(state: RevenueEngineUiState, vm: RevenueEngineViewModel) {
    val fmt = FinancialInstrumentEngine::formatUsdFromCents
    var selectedPayId by remember(state.payments) { mutableStateOf(state.payments.firstOrNull()?.paymentId.orEmpty()) }
    var refundAmt by remember { mutableStateOf("") }
    var refundReason by remember { mutableStateOf("") }
    var tktSubject by remember { mutableStateOf("") }
    var tktDesc by remember { mutableStateOf("") }
    var expVendor by remember { mutableStateOf("") }
    var expAmt by remember { mutableStateOf("") }
    var expMemo by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "REFUND MANAGEMENT (HUMAN-APPROVED)", subtitle = "Reverses SETTLEMENT_VAULT only for LIVE_VERIFIED payments")
            Spacer(Modifier.height(6.dp))
            if (state.payments.isEmpty()) {
                Text("No captured payments yet.", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.payments.forEach { p ->
                        FilterChip(selected = selectedPayId == p.paymentId, onClick = { selectedPayId = p.paymentId }, label = { Text("${p.receiptNumber} (${fmt(p.grossAmountCents)})") })
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = refundAmt, onValueChange = { refundAmt = it }, label = { Text("Refund Amount USD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = refundReason, onValueChange = { refundReason = it }, label = { Text("Refund Reason (min 5 chars)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { vm.requestRefund(selectedPayId, refundAmt, refundReason); refundAmt = ""; refundReason = "" },
                    modifier = Modifier.fillMaxWidth().testTag("btn_request_refund")
                ) { Text("Queue Refund for Approval") }
            }
            state.refunds.forEach { r ->
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.refundId} · ${fmt(r.amountCents)} [${r.paymentMode}]", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text(r.reason, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    StatusPill(label = r.status, tone = if (r.status == "EXECUTED") StatusTone.SUCCESS else if (r.status == "REJECTED") StatusTone.ERROR else StatusTone.WARNING)
                }
                if (r.status == "PENDING_APPROVAL") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Button(onClick = { vm.decideRefund(r.refundId, true, "Leonard Garcia", "Verified customer refund request approved") }) { Text("Approve & Execute") }
                        OutlinedButton(onClick = { vm.decideRefund(r.refundId, false, "Leonard Garcia", "Refund declined per service agreement") }) { Text("Reject") }
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "RECORD OPERATING EXPENSE", subtitle = "Posts directly to Finance Department ledger (POSTED)")
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = expVendor, onValueChange = { expVendor = it }, label = { Text("Vendor") }, singleLine = true, modifier = Modifier.weight(1.2f))
                OutlinedTextField(value = expAmt, onValueChange = { expAmt = it }, label = { Text("USD") }, singleLine = true, modifier = Modifier.weight(0.8f))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = expMemo, onValueChange = { expMemo = it }, label = { Text("Description / Invoice Ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { vm.recordOperatingExpense(expVendor, "Cloud & Automation Operations", expAmt, expMemo); expVendor = ""; expAmt = ""; expMemo = "" },
                modifier = Modifier.fillMaxWidth().testTag("btn_record_expense")
            ) { Text("Record Expense") }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
                SectionHeader(title = "CUSTOMER SERVICE TICKETS (${state.tickets.size})", subtitle = "Track onboarding & SLA requests")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = tktSubject, onValueChange = { tktSubject = it }, label = { Text("Ticket Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = tktDesc, onValueChange = { tktDesc = it }, label = { Text("Details") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    vm.createSupportTicket(state.customers.firstOrNull()?.customerId.orEmpty(), tktSubject, tktDesc, "NORMAL")
                    tktSubject = ""; tktDesc = ""
                },
                modifier = Modifier.fillMaxWidth().testTag("btn_open_ticket")
            ) { Text("Open Support Ticket") }
            state.tickets.forEach { t ->
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${t.ticketId} · ${t.subject}", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${t.customerName} · ${t.description}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    if (t.status != "RESOLVED") {
                        OutlinedButton(onClick = { vm.resolveSupportTicket(t.ticketId, "Resolved with customer confirmation.") }) { Text("Resolve") }
                    } else {
                        StatusPill(label = "RESOLVED", tone = StatusTone.SUCCESS)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun AutonomousMuseCommercialTab(state: RevenueEngineUiState, vm: RevenueEngineViewModel) {
    var targetFocus by remember { mutableStateOf("HVAC & Plumbing businesses in Tacoma / Pierce County, WA") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(
                title = "AUTONOMOUS META MUSE COMMERCIAL ENGINE",
                subtitle = "Research & drafts run autonomously · external sends, spend & binding actions require human approval"
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = targetFocus,
                onValueChange = { targetFocus = it },
                label = { Text("Target Market / Prospect Context") },
                modifier = Modifier.fillMaxWidth().testTag("input_muse_focus")
            )
        }

        MuseCommercialWorkflow.entries.forEach { wf ->
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(wf.label, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        label = if (wf.requiresHumanApproval) "APPROVAL REQ." else "AUTONOMOUS",
                        tone = if (wf.requiresHumanApproval) StatusTone.WARNING else StatusTone.SUCCESS
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(wf.description, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.triggerMuseWorkflow(wf, targetFocus) },
                    enabled = !state.isGeneratingAi,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (wf.requiresHumanApproval) PendingAmber else ElectricVolt,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("btn_muse_wf_${wf.name}")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (wf.requiresHumanApproval) "Queue for Human Approval" else "Run Muse Workflow", fontWeight = FontWeight.Bold)
                }
            }
        }

        val revTasks = state.autonomousTasks.filter { it.targetSystem == "Revenue Engine v1.0" }
        SectionHeader(title = "REVENUE APPROVAL & EXECUTION LOG (${revTasks.size})", subtitle = "Shared with Compliance Sentinel authorization ledger")
        revTasks.take(10).forEach { t ->
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${t.approvalStatus} · ${t.executionStatus}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                    }
                    StatusPill(label = t.executionStatus, tone = if (t.executionStatus == "COMPLETED") StatusTone.SUCCESS else StatusTone.WARNING)
                }
                if (t.requiresHumanApproval && t.approvalStatus == "PENDING_APPROVAL") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedButton(onClick = { vm.decideAutonomousTask(t.taskId, true, "Leonard Garcia", "Explicit commercial approval granted") }) { Text("Approve") }
                        OutlinedButton(onClick = { vm.decideAutonomousTask(t.taskId, false, "Leonard Garcia", "Blocked by operator spend policy") }) { Text("Reject") }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
