package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceInvoiceEntity
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceDepartment
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.domain.SplitAgreementEngine
import com.example.domain.SplitTier
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd

@Composable
fun FinanceInvoicesTab(
    state: FinanceDepartmentUiState,
    onCreateInvoice: (
        clientName: String,
        clientEmail: String,
        department: String,
        lineItemDescription: String,
        subtotalRaw: String,
        taxRateRaw: String,
        paymentTerms: String
    ) -> Unit,
    onUpdateInvoiceStatus: (FinanceInvoiceEntity, FinanceInvoiceStatus) -> Unit,
    onDeleteInvoice: (Long) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var clientName by rememberSaveable { mutableStateOf("") }
    var clientEmail by rememberSaveable { mutableStateOf("") }
    var selectedDept by rememberSaveable { mutableStateOf(FinanceDepartment.GARCIA_SOUNDS.label) }
    var description by rememberSaveable { mutableStateOf("") }
    var subtotal by rememberSaveable { mutableStateOf("") }
    var taxRate by rememberSaveable { mutableStateOf("0.0") }
    var paymentTerms by rememberSaveable { mutableStateOf("Net 30") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Text("CREATE CLIENT INVOICE & AR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Net 15", "Net 30", "Net 60").forEach { terms ->
                        FilterChip(
                            selected = paymentTerms == terms,
                            onClick = { paymentTerms = terms },
                            label = { Text(terms) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        FinanceDepartment.GARCIA_SOUNDS,
                        FinanceDepartment.GOOGLE_CLOUD_AI,
                        FinanceDepartment.LEGAL_IP_OPS
                    ).forEach { dept ->
                        FilterChip(
                            selected = selectedDept == dept.label,
                            onClick = { selectedDept = dept.label },
                            label = { Text(dept.costCenterCode) }
                        )
                    }
                }
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Client / Counterparty Name") },
                    modifier = Modifier.fillMaxWidth().testTag("finance_invoice_client_input"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = clientEmail,
                    onValueChange = { clientEmail = it },
                    label = { Text("Billing Email (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Line Item / Licensing Scope") },
                    modifier = Modifier.fillMaxWidth().testTag("finance_invoice_desc_input"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subtotal,
                        onValueChange = { subtotal = it },
                        label = { Text("Subtotal (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("finance_invoice_subtotal_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = taxRate,
                        onValueChange = { taxRate = it },
                        label = { Text("Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.6f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onCreateInvoice(clientName, clientEmail, selectedDept, description, subtotal, taxRate, paymentTerms)
                        clientName = ""
                        description = ""
                        subtotal = ""
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_create_invoice")
                ) {
                    Icon(Icons.Filled.Description, contentDescription = "Create invoice", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ISSUE CORPORATE INVOICE")
                }
            }
        }

        if (state.invoices.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        "No invoices created yet. Draft an invoice above to track receivables and auto-post paid settlements to the ledger.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.invoices, key = { it.id }) { inv ->
                val tone = when (inv.status) {
                    FinanceInvoiceStatus.PAID.name -> StatusTone.SUCCESS
                    FinanceInvoiceStatus.SENT.name -> StatusTone.VOLT
                    FinanceInvoiceStatus.VOID.name -> StatusTone.ERROR
                    else -> StatusTone.WARNING
                }
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(inv.invoiceNumber, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("${inv.clientName} · ${inv.department}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(label = inv.status, tone = tone)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(inv.lineItemDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Total Due: ${formatUsd(inv.totalUsd)} (${inv.paymentTerms})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (inv.status == FinanceInvoiceStatus.DRAFT.name) {
                            OutlinedButton(
                                onClick = { onUpdateInvoiceStatus(inv, FinanceInvoiceStatus.SENT) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Mark Sent") }
                        }
                        if (inv.status != FinanceInvoiceStatus.PAID.name && inv.status != FinanceInvoiceStatus.VOID.name) {
                            Button(
                                onClick = { onUpdateInvoiceStatus(inv, FinanceInvoiceStatus.PAID) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Mark Paid") }
                        }
                        OutlinedButton(
                            onClick = {
                                val doc = FinanceDepartmentEngine.formatInvoiceDocument(inv)
                                clipboard.setText(AnnotatedString(doc))
                                Toast.makeText(context, "Copied ${inv.invoiceNumber}", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invoice", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val doc = FinanceDepartmentEngine.formatInvoiceDocument(inv)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Anika Inc Invoice ${inv.invoiceNumber}")
                                    putExtra(Intent.EXTRA_TEXT, doc)
                                }
                                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share ${inv.invoiceNumber}")) }
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share invoice", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(onClick = { onDeleteInvoice(inv.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete invoice", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceBudgetsAndSplitsTab(
    state: FinanceDepartmentUiState,
    onUpsertBudget: (department: String, fiscalQuarter: String, allocatedRaw: String, notes: String) -> Unit,
    onCalculateWaterfall: (grossPoolRaw: String, distFeePctRaw: String, reservePctRaw: String, tier: SplitTier) -> Unit
) {
    var selectedDept by rememberSaveable { mutableStateOf(FinanceDepartment.GARCIA_SOUNDS.label) }
    var quarter by rememberSaveable { mutableStateOf(FinanceDepartmentEngine.DEFAULT_FISCAL_QUARTER) }
    var allocated by rememberSaveable { mutableStateOf("15000") }
    var budgetNotes by rememberSaveable { mutableStateOf("") }

    var grossPool by rememberSaveable { mutableStateOf("10000") }
    var distFeePct by rememberSaveable { mutableStateOf("12.0") }
    var reservePct by rememberSaveable { mutableStateOf("15.0") }
    var selectedTierId by rememberSaveable { mutableStateOf(SplitAgreementEngine.TIER_GOOGLE_NEXUS.id) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Text("DEPARTMENT BUDGETS & VARIANCE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceDepartment.entries.take(3).forEach { dept ->
                        FilterChip(
                            selected = selectedDept == dept.label,
                            onClick = { selectedDept = dept.label },
                            label = { Text(dept.costCenterCode) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceDepartment.entries.drop(3).forEach { dept ->
                        FilterChip(
                            selected = selectedDept == dept.label,
                            onClick = { selectedDept = dept.label },
                            label = { Text(dept.costCenterCode) }
                        )
                    }
                }
                Text("Selected: $selectedDept", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quarter,
                        onValueChange = { quarter = it },
                        label = { Text("Quarter") },
                        modifier = Modifier.weight(0.8f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = allocated,
                        onValueChange = { allocated = it },
                        label = { Text("Allocated (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("finance_budget_amount_input"),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = budgetNotes,
                    onValueChange = { budgetNotes = it },
                    label = { Text("Budget Scope Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onUpsertBudget(selectedDept, quarter, allocated, budgetNotes) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_save_budget")
                ) {
                    Text("SAVE DEPARTMENT BUDGET")
                }
            }
        }

        items(state.budgetVariances, key = { it.department }) { v ->
            val tone = when (v.health) {
                BudgetHealthStatus.ON_TRACK -> StatusTone.SUCCESS
                BudgetHealthStatus.NEAR_CAP -> StatusTone.WARNING
                BudgetHealthStatus.OVER_BUDGET -> StatusTone.ERROR
            }
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.department, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${v.fiscalQuarter} · Spent ${formatUsd(v.actualSpentUsd)} / ${formatUsd(v.allocatedUsd)}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill(label = v.health.label, tone = tone)
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (v.utilizationPct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Utilization: ${String.format(java.util.Locale.US, "%.1f", v.utilizationPct)}% · Remaining: ${formatUsd(v.remainingUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val activeTier = SplitAgreementEngine.ALL_TIERS.firstOrNull { it.id == selectedTierId } ?: SplitAgreementEngine.TIER_GOOGLE_NEXUS
            TerminalCard(highlightBorder = true) {
                Text("ROYALTY & PARTNER PAYOUT WATERFALL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SplitAgreementEngine.ALL_TIERS.forEach { tier ->
                        FilterChip(
                            selected = selectedTierId == tier.id,
                            onClick = { selectedTierId = tier.id },
                            label = { Text(tier.shortLabel) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grossPool,
                        onValueChange = { grossPool = it },
                        label = { Text("Gross Pool ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = distFeePct,
                        onValueChange = { distFeePct = it },
                        label = { Text("Dist Fee %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.7f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reservePct,
                        onValueChange = { reservePct = it },
                        label = { Text("Tax Rsv %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.7f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onCalculateWaterfall(grossPool, distFeePct, reservePct, activeTier) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_calc_waterfall")
                ) {
                    Icon(Icons.Filled.Calculate, contentDescription = "Calculate waterfall", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CALCULATE STAKEHOLDER DISBURSEMENTS")
                }
                Spacer(modifier = Modifier.height(10.dp))
                val wf = state.royaltyWaterfall
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "NET POOL", value = formatUsd(wf.netDistributableUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "LEONARD", value = formatUsd(wf.leonardPayoutUsd), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "ANIKA INC", value = formatUsd(wf.anikaPayoutUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "GOOGLE AI RSV", value = formatUsd(wf.googleReservePayoutUsd), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun FinanceTaxReserveTab(
    state: FinanceDepartmentUiState,
    onRecalculateTax: (fedPct: String, waBoPct: String, sePct: String) -> Unit,
    onPostTaxReserveEntry: (
        entryType: FinanceEntryType,
        accountCode: String,
        accountName: String,
        department: String,
        counterparty: String,
        amountRaw: String,
        memo: String,
        referenceCode: String
    ) -> Unit
) {
    var fedPct by rememberSaveable { mutableStateOf("21.0") }
    var waBoPct by rememberSaveable { mutableStateOf("1.5") }
    var sePct by rememberSaveable { mutableStateOf("7.65") }
    val tax = state.taxEstimate

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TAX PROVISION & RESERVE ESTIMATOR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(label = "ADVISORY ONLY", tone = StatusTone.WARNING)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Internal corporate accounting planning estimate for Anika Incorporated (Elk Plain, WA). Not official IRS/WA tax filing software or government affiliation; review all figures with your CPA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fedPct,
                        onValueChange = { fedPct = it },
                        label = { Text("Federal %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = waBoPct,
                        onValueChange = { waBoPct = it },
                        label = { Text("WA B&O %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sePct,
                        onValueChange = { sePct = it },
                        label = { Text("Payroll/SE %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onRecalculateTax(fedPct, waBoPct, sePct) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_recalc_tax")
                ) {
                    Text("RECALCULATE ADVISORY PROVISION")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "TAXABLE PROFIT", value = formatUsd(tax.netTaxableProfitUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "TOTAL ESTIMATE", value = formatUsd(tax.totalEstimatedProvisionUsd), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "QUARTERLY TARGET", value = formatUsd(tax.recommendedQuarterlyTransferUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "RESERVE GAP", value = formatUsd(tax.remainingReserveGapUsd), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val amt = if (tax.recommendedQuarterlyTransferUsd > 0.0) tax.recommendedQuarterlyTransferUsd else 1_000.0
                        onPostTaxReserveEntry(
                            FinanceEntryType.RESERVE,
                            "2100",
                            "Tax & Compliance Reserve",
                            FinanceDepartment.EXECUTIVE_G_AND_A.label,
                            "Anika Quarterly Tax Reserve",
                            String.format(java.util.Locale.US, "%.2f", amt),
                            "Advisory quarterly Federal + WA B&O reserve transfer",
                            "TAX-EST-QTR"
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_post_tax_reserve")
                ) {
                    Text("POST QUARTERLY RESERVE TO LEDGER")
                }
            }
        }
    }
}

@Composable
fun FinanceGeminiCfoTab(
    state: FinanceDepartmentUiState,
    onAskGeminiCfo: (question: String, structured: Boolean) -> Unit
) {
    var question by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("GOOGLE GEMINI CFO CONTROLLER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = state.cfoModelUsed ?: GeminiFailoverHelper.PRIMARY_MODEL,
                        tone = StatusTone.VOLT
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Analyzes live Room P&L, Balance Sheet, Budgets, Open AR, Runway, and Tax Provision via Firebase AI Logic (no embedded API key).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onAskGeminiCfo("Deliver an Executive P&L, Cash Runway, and Liquidity Risk Brief.", false) },
                        enabled = !state.isGeneratingCfoAdvice,
                        modifier = Modifier.weight(1f)
                    ) { Text("P&L Brief") }
                    OutlinedButton(
                        onClick = { onAskGeminiCfo("Audit all Anika departmental OpEx budgets and identify immediate cost savings.", false) },
                        enabled = !state.isGeneratingCfoAdvice,
                        modifier = Modifier.weight(1f)
                    ) { Text("Cost Audit") }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Ask Gemini CFO about budgets, pricing, runway, or deals") },
                    modifier = Modifier.fillMaxWidth().testTag("finance_cfo_question_input"),
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAskGeminiCfo(question, false) },
                        enabled = !state.isGeneratingCfoAdvice,
                        modifier = Modifier.weight(1f).testTag("btn_finance_ask_cfo")
                    ) {
                        if (state.isGeneratingCfoAdvice) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyzing...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "Ask Gemini CFO", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ask CFO")
                        }
                    }
                    OutlinedButton(
                        onClick = { onAskGeminiCfo(question, true) },
                        enabled = !state.isGeneratingCfoAdvice,
                        modifier = Modifier.weight(1f).testTag("btn_finance_cfo_structured")
                    ) {
                        Text("Scorecard JSON")
                    }
                }
            }
        }

        if (!state.cfoError.isNullOrBlank()) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = "CFO error", tint = MaterialTheme.colorScheme.error)
                        Text(state.cfoError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        state.cfoStructuredAdvice?.let { brief ->
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CFO SCORECARD: ${brief.treasuryHealthScore}/100", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Scorecard ready", tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(brief.executiveHeadline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Recommended Reserve Transfer: ${formatUsd(brief.recommendedReserveTransferUsd)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (brief.topActionItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Top Actions:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        brief.topActionItems.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (brief.costSavingsOpportunities.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Cost Optimization:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        brief.costSavingsOpportunities.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (brief.riskFlags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Risk Flags:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        brief.riskFlags.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }

        if (state.cfoStreamingText.isNotBlank()) {
            item {
                TerminalCard {
                    Text("GEMINI CFO ADVISORY BRIEF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.cfoStreamingText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
