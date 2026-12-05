package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceInvoiceEntity
import com.example.domain.FinanceDepartment
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryStatus
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.domain.SplitTier
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.UniversalLedgerDashboard
import com.example.ui.components.formatUsd

@Composable
fun FinanceDepartmentScreen(
    state: FinanceDepartmentUiState,
    onNavigateBack: () -> Unit,
    onSeedBaselineFinance: () -> Unit,
    onAddLedgerEntry: (
        entryType: FinanceEntryType,
        accountCode: String,
        accountName: String,
        department: String,
        counterparty: String,
        amountRaw: String,
        memo: String,
        referenceCode: String
    ) -> Unit,
    onUpdateLedgerStatus: (Long, FinanceEntryStatus) -> Unit,
    onDeleteLedgerEntry: (Long) -> Unit,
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
    onDeleteInvoice: (Long) -> Unit,
    onUpsertBudget: (department: String, fiscalQuarter: String, allocatedRaw: String, notes: String) -> Unit,
    onUpdateForecastParams: (openingCashRaw: String, monthlyRevRaw: String, monthlyBurnRaw: String) -> Unit,
    onCalculateWaterfall: (grossPoolRaw: String, distFeePctRaw: String, reservePctRaw: String, tier: SplitTier) -> Unit,
    onRecalculateTax: (fedPct: String, waBoPct: String, sePct: String) -> Unit,
    onAskGeminiCfo: (question: String, structured: Boolean) -> Unit,
    onDismissMessage: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "Overview & P&L",
        "General Ledger",
        "Invoices & AR",
        "Budgets & Splits",
        "Tax Reserve",
        "Gemini CFO"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("finance_department_screen")
    ) {
        // Executive Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back from Finance Department")
                }
                Column {
                    Text(
                        text = "ANIKA INC FINANCE DEPT",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Treasury · P&L · Ledger · Invoices · Budgets · Gemini CFO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = onSeedBaselineFinance,
                modifier = Modifier.testTag("btn_finance_seed_baseline")
            ) {
                Text("Seed Baseline")
            }
        }

        // Top Financial KPI Ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = "TREASURY CASH",
                value = formatUsd(state.balanceSheet.cashAndTreasuryUsd),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "REVENUE",
                value = formatUsd(state.incomeStatement.grossRevenueUsd),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "NET INCOME",
                value = formatUsd(state.incomeStatement.netOperatingIncomeUsd),
                modifier = Modifier.weight(1f)
            )
        }

        if (!state.statusMessage.isNullOrBlank() || !state.errorMessage.isNullOrBlank()) {
            val isError = !state.errorMessage.isNullOrBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.errorMessage ?: state.statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = onDismissMessage) { Text("OK") }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("finance_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> FinanceOverviewTab(
                state = state,
                onUpdateForecastParams = onUpdateForecastParams
            )
            1 -> FinanceLedgerTab(
                state = state,
                onAddLedgerEntry = onAddLedgerEntry,
                onUpdateLedgerStatus = onUpdateLedgerStatus,
                onDeleteLedgerEntry = onDeleteLedgerEntry
            )
            2 -> FinanceInvoicesTab(
                state = state,
                onCreateInvoice = onCreateInvoice,
                onUpdateInvoiceStatus = onUpdateInvoiceStatus,
                onDeleteInvoice = onDeleteInvoice
            )
            3 -> FinanceBudgetsAndSplitsTab(
                state = state,
                onUpsertBudget = onUpsertBudget,
                onCalculateWaterfall = onCalculateWaterfall
            )
            4 -> FinanceTaxReserveTab(
                state = state,
                onRecalculateTax = onRecalculateTax,
                onPostTaxReserveEntry = onAddLedgerEntry
            )
            5 -> FinanceGeminiCfoTab(
                state = state,
                onAskGeminiCfo = onAskGeminiCfo
            )
        }
    }
}

@Composable
private fun FinanceOverviewTab(
    state: FinanceDepartmentUiState,
    onUpdateForecastParams: (openingCashRaw: String, monthlyRevRaw: String, monthlyBurnRaw: String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var openingCash by rememberSaveable { mutableStateOf(state.openingCashUsd.toInt().toString()) }
    var monthlyRev by rememberSaveable { mutableStateOf(state.avgMonthlyRevenueUsd.toInt().toString()) }
    var monthlyBurn by rememberSaveable { mutableStateOf(state.avgMonthlyBurnUsd.toInt().toString()) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = FinanceDepartmentEngine.exportFinanceCsv(state.entries, state.invoices, state.budgetVariances)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray())
                }
            }.onSuccess {
                Toast.makeText(context, "Saved Finance CSV export", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "CSV export failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FinanceDepartmentEngine.exportFinancialPackagePdf(
                        pnl = state.incomeStatement,
                        balanceSheet = state.balanceSheet,
                        taxEstimate = state.taxEstimate,
                        variances = state.budgetVariances,
                        entries = state.entries,
                        outputStream = out
                    )
                }
            }.onSuccess {
                Toast.makeText(context, "Saved A4 Executive Financial Package PDF", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "PDF export failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val barRevColor = MaterialTheme.colorScheme.primary
    val barExpColor = MaterialTheme.colorScheme.error
    val trackBgColor = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("finance_overview_list"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val pnl = state.incomeStatement
            val bs = state.balanceSheet
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("INCOME STATEMENT & BALANCE SHEET", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = "${String.format(java.util.Locale.US, "%.1f", pnl.netProfitMarginPct)}% MARGIN",
                        tone = if (pnl.netOperatingIncomeUsd >= 0.0) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "OPEX", value = formatUsd(pnl.operatingExpensesUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "TAX RESERVES", value = formatUsd(pnl.taxAndReservesUsd), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(label = "TOTAL ASSETS", value = formatUsd(bs.totalAssetsUsd), modifier = Modifier.weight(1f))
                    MetricTile(label = "OWNER EQUITY", value = formatUsd(bs.ownersEquityUsd), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Open AR: ${formatUsd(bs.accountsReceivableUsd)} · IP Capital: ${formatUsd(bs.ipCatalogAssetsUsd)} · Current Ratio: ${String.format(java.util.Locale.US, "%.2fx", bs.currentRatio)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Visual Revenue vs Expense Chart
        item {
            val rev = state.incomeStatement.grossRevenueUsd.toFloat().coerceAtLeast(0f)
            val exp = state.incomeStatement.operatingExpensesUsd.toFloat().coerceAtLeast(0f)
            val maxVal = maxOf(rev, exp, 1f)
            TerminalCard {
                Text("REVENUE VS. OPERATING EXPENSES", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    val barHeight = 18.dp.toPx()
                    drawRoundRect(color = trackBgColor, topLeft = Offset(0f, 4f), size = Size(size.width, barHeight), cornerRadius = CornerRadius(8f, 8f))
                    drawRoundRect(color = barRevColor, topLeft = Offset(0f, 4f), size = Size(size.width * (rev / maxVal), barHeight), cornerRadius = CornerRadius(8f, 8f))
                    val secondY = barHeight + 22f
                    drawRoundRect(color = trackBgColor, topLeft = Offset(0f, secondY), size = Size(size.width, barHeight), cornerRadius = CornerRadius(8f, 8f))
                    drawRoundRect(color = barExpColor, topLeft = Offset(0f, secondY), size = Size(size.width * (exp / maxVal), barHeight), cornerRadius = CornerRadius(8f, 8f))
                }
                Text(
                    "Green = Revenue (${formatUsd(rev.toDouble())}) · Red = OpEx (${formatUsd(exp.toDouble())})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Treasury Cash Flow & Runway Calculator
        item {
            TerminalCard {
                Text("TREASURY RUNWAY & FORECAST", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingCash,
                        onValueChange = { openingCash = it },
                        label = { Text("Opening Cash") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = monthlyRev,
                        onValueChange = { monthlyRev = it },
                        label = { Text("Mo Rev ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = monthlyBurn,
                        onValueChange = { monthlyBurn = it },
                        label = { Text("Mo Burn ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onUpdateForecastParams(openingCash, monthlyRev, monthlyBurn) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("UPDATE RUNWAY MODEL") }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Runway: ${state.runwayForecast.runwayMonthsLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "12-Month Projected Treasury: ${formatUsd(state.runwayForecast.projected12MonthTreasuryUsd)} · Break-even Rev: ${formatUsd(state.runwayForecast.breakEvenRevenueUsd)}/mo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // CSV & PDF Executive Reporting Exports
        item {
            TerminalCard {
                Text("FINANCIAL STATEMENTS & EXPORTS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val csv = FinanceDepartmentEngine.exportFinanceCsv(state.entries, state.invoices, state.budgetVariances)
                            clipboard.setText(AnnotatedString(csv))
                            Toast.makeText(context, "Copied Finance CSV", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).testTag("btn_finance_export_csv")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy CSV")
                    }
                    OutlinedButton(
                        onClick = { saveCsvLauncher.launch("anika-finance-ledger-2026.csv") },
                        modifier = Modifier.weight(1f).testTag("btn_finance_save_csv")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "Save CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save CSV")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { savePdfLauncher.launch("anika-executive-finance-package.pdf") },
                        modifier = Modifier.weight(1f).testTag("btn_finance_export_pdf")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Save PDF Package", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save A4 PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = FinanceDepartmentEngine.exportFinanceCsv(state.entries, state.invoices, state.budgetVariances)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Anika Inc Corporate Finance CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Finance Ledger")) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Finance CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share CSV")
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceLedgerTab(
    state: FinanceDepartmentUiState,
    onAddLedgerEntry: (
        entryType: FinanceEntryType,
        accountCode: String,
        accountName: String,
        department: String,
        counterparty: String,
        amountRaw: String,
        memo: String,
        referenceCode: String
    ) -> Unit,
    onUpdateLedgerStatus: (Long, FinanceEntryStatus) -> Unit,
    onDeleteLedgerEntry: (Long) -> Unit
) {
    var filterType by rememberSaveable { mutableStateOf("ALL") }
    var selectedType by rememberSaveable { mutableStateOf(FinanceEntryType.REVENUE) }
    var selectedDept by rememberSaveable { mutableStateOf(FinanceDepartment.GARCIA_SOUNDS.label) }
    var selectedAccountCode by rememberSaveable { mutableStateOf("4000") }
    var counterparty by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var refCode by rememberSaveable { mutableStateOf("") }
    var memo by rememberSaveable { mutableStateOf("") }

    val filtered = if (filterType == "ALL") state.entries else state.entries.filter { it.entryType == filterType }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Text("POST GENERAL LEDGER ENTRY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceEntryType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = {
                                selectedType = t
                                selectedAccountCode = when (t) {
                                    FinanceEntryType.REVENUE -> "4000"
                                    FinanceEntryType.EXPENSE -> "5000"
                                    FinanceEntryType.RESERVE -> "2100"
                                    FinanceEntryType.TRANSFER -> "1000"
                                }
                            },
                            label = { Text(t.name) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceDepartment.entries.take(3).forEach { dept ->
                        FilterChip(
                            selected = selectedDept == dept.label,
                            onClick = { selectedDept = dept.label },
                            label = { Text(dept.costCenterCode) }
                        )
                    }
                }
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = { Text("Counterparty / Payee / Vendor") },
                    modifier = Modifier.fillMaxWidth().testTag("finance_ledger_counterparty_input"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("finance_ledger_amount_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = refCode,
                        onValueChange = { refCode = it },
                        label = { Text("PO / Ref Code") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("Accounting Memo") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                val accountName = FinanceDepartmentEngine.CHART_OF_ACCOUNTS.firstOrNull { it.code == selectedAccountCode }?.name ?: "General Operating"
                Button(
                    onClick = {
                        onAddLedgerEntry(selectedType, selectedAccountCode, accountName, selectedDept, counterparty, amount, memo, refCode)
                        counterparty = ""
                        amount = ""
                        refCode = ""
                        memo = ""
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_finance_post_entry")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Post ledger entry", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("POST TO GENERAL LEDGER")
                }
            }
        }

        item {
            UniversalLedgerDashboard(ledgerEntries = state.entries)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "REVENUE", "EXPENSE", "RESERVE").forEach { kind ->
                    FilterChip(
                        selected = filterType == kind,
                        onClick = { filterType = kind },
                        label = { Text(kind) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { entry ->
            val tone = when (entry.entryType) {
                FinanceEntryType.REVENUE.name -> StatusTone.SUCCESS
                FinanceEntryType.EXPENSE.name -> StatusTone.ERROR
                else -> StatusTone.VOLT
            }
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.counterparty, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${entry.accountCode} ${entry.accountName} · ${entry.department}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(label = entry.entryType, tone = tone)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "${formatUsd(entry.amountUsd)} · [${entry.status}] ${entry.referenceCode}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace
                )
                if (entry.memo.isNotBlank()) {
                    Text(entry.memo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entry.status != FinanceEntryStatus.RECONCILED.name) {
                        OutlinedButton(
                            onClick = { onUpdateLedgerStatus(entry.id, FinanceEntryStatus.RECONCILED) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Reconcile entry", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reconcile")
                        }
                    }
                    OutlinedButton(onClick = { onDeleteLedgerEntry(entry.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete entry", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
