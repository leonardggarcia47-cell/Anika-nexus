package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.domain.LeadPipelineStage
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.TargetServiceVertical
import com.example.ui.RevenueEngineUiState
import com.example.ui.RevenueEngineViewModel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueDashboardTab(
    state: RevenueEngineUiState,
    vm: RevenueEngineViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val d = state.dashboard
    val fmt = FinancialInstrumentEngine::formatUsdFromCents

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "11-METRIC REVENUE DASHBOARD",
            subtitle = "ANIKA AI BUSINESS AUTOMATION · Verified receipts isolated from paper value"
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Leads Generated", "${d.leadsGenerated}", modifier = Modifier.weight(1f))
            MetricTile("Prospects", "${d.prospectiveCustomers}", modifier = Modifier.weight(1f))
            MetricTile("Customers", "${d.customersAcquired}", valueColor = ConfirmedEmerald, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Products Sold", "${d.productsSold}", modifier = Modifier.weight(1f))
            MetricTile("Payments Coll.", "${d.paymentsCollectedCount}", modifier = Modifier.weight(1f))
            MetricTile("Active Subs", "${d.activeSubscriptionsCount}", modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Gross Revenue", fmt(d.grossRevenueCents), valueColor = ConfirmedEmerald, modifier = Modifier.weight(1f))
            MetricTile("MRR (Live)", fmt(d.mrrCents), valueColor = ElectricVolt, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Expenses", fmt(d.expensesCents), modifier = Modifier.weight(1f))
            MetricTile("Processing Fees", fmt(d.processingFeesCents), valueColor = PendingAmber, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                "Net Operating Inc.",
                fmt(d.netOperatingIncomeCents),
                valueColor = if (d.netOperatingIncomeCents >= 0L) ConfirmedEmerald else AlertCrimson,
                modifier = Modifier.weight(1f)
            )
            MetricTile("Available Cash", fmt(d.availableCashCents), valueColor = ConfirmedEmerald, modifier = Modifier.weight(1f))
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "SEGREGATED NON-LIVE / NON-CASH BUCKETS", subtitle = "Never added to Available Cash or Gross Revenue")
            Spacer(Modifier.height(6.dp))
            Text("• Test-Mode Receipts (${d.testModePaymentsCount}): ${fmt(d.testModeReceiptsCents)} (sandbox only)", style = MaterialTheme.typography.bodySmall, color = PendingAmber)
            Text("• Unpaid / Draft Invoices: ${fmt(d.pendingInvoicesCents)} (receivables — not cash)", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            Text("• Live Refunds Issued: ${fmt(d.refundedCents)}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            Text("• Paper IP Appraisals: ${fmt(d.estimatedPaperValuationsCents)} (non-cash estimate)", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
        }

        RevenueAcquisitionFunnelCanvas(snapshot = d)
        RevenueCashIsolationCanvas(snapshot = d)

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "ENVIRONMENT MODE & EXPORTS", subtitle = "Keep TEST MODE until live provider credentials are verified")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentEnvironmentMode.entries.forEach { m ->
                    FilterChip(
                        selected = state.activePaymentMode == m,
                        onClick = { vm.setPaymentMode(m) },
                        label = { Text(m.badge) },
                        modifier = Modifier.testTag("chip_pay_mode_${m.name}")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::openWebsiteHtmlExport, modifier = Modifier.testTag("btn_export_website_html")) {
                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Website HTML")
                }
                OutlinedButton(onClick = vm::openCommercialDossier, modifier = Modifier.testTag("btn_export_rev_dossier")) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Report")
                }
                OutlinedButton(onClick = vm::openContractJson, modifier = Modifier.testTag("btn_export_rev_json")) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("API JSON")
                }
                OutlinedButton(onClick = vm::syncReceiptsToFirestore, modifier = Modifier.testTag("btn_sync_rev_firestore")) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (state.isSignedIn) "Sync Cloud" else "Cloud (Sign In)")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigateToRoute("financial_instruments") }, modifier = Modifier.weight(1f)) {
                    Text("Open Vaults")
                }
                OutlinedButton(onClick = { onNavigateToRoute("finance_department") }, modifier = Modifier.weight(1f)) {
                    Text("Finance Ledger")
                }
                OutlinedButton(onClick = { onNavigateToRoute("super_build_hub") }, modifier = Modifier.weight(1f)) {
                    Text("Super Build")
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueCatalogTab(state: RevenueEngineUiState, vm: RevenueEngineViewModel) {
    val fmt = FinancialInstrumentEngine::formatUsdFromCents
    var sku by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf("ADD-ON") }
    var vertical by remember { mutableStateOf("HVAC · Plumbing · Contractors") }
    var interval by remember { mutableStateOf(BillingInterval.MONTHLY) }
    var price by remember { mutableStateOf("197") }
    var setup by remember { mutableStateOf("0") }
    var summary by remember { mutableStateOf("") }
    var deliverables by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(
                title = "CUSTOMER-FACING WEBSITE",
                subtitle = "ANIKA AI BUSINESS AUTOMATION · /public/anika-ai-automation/index.html"
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Responsive site with HVAC/Plumbing/Contractor value prop, missed-call ROI estimator, dynamic pricing cards, lead capture, appointment request & TEST MODE notice.",
                style = MaterialTheme.typography.bodySmall,
                color = BrightSilver
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = vm::openWebsiteHtmlExport,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_catalog_export_site")
            ) {
                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("VIEW / EXPORT WEBSITE HTML", fontWeight = FontWeight.Bold)
            }
        }

        SectionHeader(title = "SERVICE CATALOG (${state.products.size})", subtitle = "Subscription & one-time automation packages")
        state.products.forEach { p ->
            val intLabel = when (BillingInterval.fromString(p.billingInterval)) {
                BillingInterval.MONTHLY -> "/mo"
                BillingInterval.ANNUAL -> "/yr"
                BillingInterval.ONE_TIME -> " one-time"
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (p.tierLabel == "GROWTH") ElectricVolt.copy(alpha = 0.6f) else HairlineBorder),
                modifier = Modifier.fillMaxWidth().testTag("product_card_${p.sku}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(label = p.tierLabel, tone = if (p.tierLabel == "GROWTH") StatusTone.VOLT else StatusTone.SUCCESS)
                        Text(p.sku, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = BrightSilver)
                    }
                    Text(p.name, style = MaterialTheme.typography.titleMedium, color = CrispLabel, fontWeight = FontWeight.Bold)
                    Text(p.verticalFocus, style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                    Text(
                        "${fmt(p.priceCents)}$intLabel" + if (p.setupFeeCents > 0L) "  ·  Setup ${fmt(p.setupFeeCents)}" else "  ·  No setup fee",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ConfirmedEmerald,
                        fontWeight = FontWeight.Bold
                    )
                    Text(p.summary, style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                    p.deliverablesPipe.split("|").filter { it.isNotBlank() }.forEach { bullet ->
                        Text("  ✓ ${bullet.trim()}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "PRODUCT FACTORY · ADD OFFER", subtitle = "Create custom add-on or vertical automation package")
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = tier, onValueChange = { tier = it }, label = { Text("Tier") }, singleLine = true, modifier = Modifier.weight(0.8f))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BillingInterval.entries.forEach { bi ->
                    FilterChip(selected = interval == bi, onClick = { interval = bi }, label = { Text(bi.label) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price USD") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = setup, onValueChange = { setup = it }, label = { Text("Setup USD") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Offer Summary") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = deliverables, onValueChange = { deliverables = it }, label = { Text("Deliverables (one per line)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    vm.createProduct(sku, name, tier, vertical, interval, price, setup, summary, deliverables)
                    sku = ""; name = ""; summary = ""; deliverables = ""
                },
                modifier = Modifier.fillMaxWidth().testTag("btn_add_product")
            ) { Text("Publish to Catalog") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueLeadsAndCrmTab(state: RevenueEngineUiState, vm: RevenueEngineViewModel) {
    var bizName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var vertical by remember { mutableStateOf(TargetServiceVertical.HVAC) }
    var sku by remember { mutableStateOf("ANIKA-AI-GROWTH-MO") }
    var notes by remember { mutableStateOf("") }
    var apptSlot by remember { mutableStateOf("Tue 2:00 PM PT") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "CAPTURE NEW LEAD", subtitle = "HVAC, Plumbing, Contractors, Local Service & Small Business")
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TargetServiceVertical.entries.forEach { v ->
                    FilterChip(selected = vertical == v, onClick = { vertical = v }, label = { Text(v.name) })
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("Business Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_lead_biz"))
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Name *") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Work Email") }, singleLine = true, modifier = Modifier.weight(1.2f))
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("Plan SKU") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Pain point / missed-call notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    vm.captureLead(bizName, contact, email, phone, vertical, sku, "597", notes)
                    bizName = ""; contact = ""; email = ""; phone = ""; notes = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_capture_lead")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("ADD LEAD TO PIPELINE", fontWeight = FontWeight.Bold)
            }
        }

        SectionHeader(title = "LEAD PIPELINE (${state.leads.size})", subtitle = "AI response, follow-up counter, booking & customer conversion")
        if (state.leads.isEmpty()) {
            Text("No leads captured yet. Zero fake leads are preloaded — add your first HVAC, plumbing, or contractor prospect above.", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
        } else {
            OutlinedTextField(
                value = apptSlot,
                onValueChange = { apptSlot = it },
                label = { Text("Quick-Book Appointment Slot") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            state.leads.forEach { lead ->
                TerminalCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lead.businessName, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.Bold)
                            Text("${lead.contactName} · ${lead.vertical} · ${lead.email.ifBlank { lead.phone }}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                            Text("Follow-ups: ${lead.followUpCount} · SKU: ${lead.interestedSku.ifBlank { "TBD" }}", style = MaterialTheme.typography.labelSmall, color = ElectricVolt)
                        }
                        StatusPill(
                            label = lead.stage,
                            tone = when (lead.stage) {
                                "CONVERTED" -> StatusTone.SUCCESS
                                "BOOKED", "PROPOSAL_SENT" -> StatusTone.VOLT
                                "LOST" -> StatusTone.ERROR
                                else -> StatusTone.WARNING
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { vm.draftAiCustomerResponse(lead) }, enabled = !state.isGeneratingAi) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI Reply")
                        }
                        OutlinedButton(onClick = {
                            vm.scheduleAppointment(lead.leadId, lead.businessName, lead.contactName, "Automation Demo (${lead.vertical})", apptSlot)
                        }) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Book Demo")
                        }
                        if (lead.stage != "CONVERTED") {
                            OutlinedButton(onClick = { vm.advanceLeadStage(lead.leadId, LeadPipelineStage.QUALIFIED) }) { Text("Qualify") }
                            Button(onClick = { vm.convertLeadToCustomer(lead.leadId) }) { Text("Convert") }
                        }
                    }
                }
            }
        }

        SectionHeader(title = "BOOKED APPOINTMENTS (${state.appointments.size})", subtitle = "Discovery calls & onboarding sessions")
        state.appointments.forEach { a ->
            Text("• ${a.scheduledLabel} — ${a.businessName} (${a.contactName}) · ${a.status}", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
        }

        HorizontalDivider(color = HairlineBorder)
        SectionHeader(title = "REGISTERED CUSTOMERS (${state.customers.size})", subtitle = "Active accounts ready for checkout & subscriptions")
        state.customers.forEach { c ->
            Text("• ${c.businessName} · ${c.contactName} <${c.email}> [${c.vertical}]", style = MaterialTheme.typography.bodySmall, color = ConfirmedEmerald)
        }
        Spacer(Modifier.height(24.dp))
    }
}
