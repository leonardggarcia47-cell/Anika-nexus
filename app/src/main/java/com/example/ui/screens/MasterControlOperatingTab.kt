package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.MasterControlOperatingEngine
import com.example.domain.OperationalReadinessState
import com.example.domain.PaymentProviderType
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
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber
import java.util.Locale
import kotlin.math.roundToLong

private fun OperationalReadinessState.toStatusTone(): StatusTone = when (this) {
    OperationalReadinessState.TESTED -> StatusTone.SUCCESS
    OperationalReadinessState.IMPLEMENTED -> StatusTone.VOLT
    OperationalReadinessState.PENDING -> StatusTone.WARNING
}

private fun OperationalReadinessState.nodeColor(): Color = when (this) {
    OperationalReadinessState.TESTED -> ConfirmedEmerald
    OperationalReadinessState.IMPLEMENTED -> ElectricVolt
    OperationalReadinessState.PENDING -> PendingAmber
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterControlOperatingTab(
    state: RevenueEngineUiState,
    vm: RevenueEngineViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val fmt = FinancialInstrumentEngine::formatUsdFromCents
    val d = state.dashboard
    var selectedFilter by remember { mutableStateOf<OperationalReadinessState?>(null) }

    // Interactive pricing & margin calculator state
    var calcPrice by remember { mutableStateOf("297") }
    var calcCost by remember { mutableStateOf("45") }
    var calcProvider by remember { mutableStateOf(PaymentProviderType.STRIPE_LIVE) }

    val priorities = remember(state.products.size, d.paymentsCollectedCount, d.pendingApprovalsCount, state.isSignedIn) {
        MasterControlOperatingEngine.buildExecutionPriorities(
            activeCatalogCount = state.products.count { it.isActive },
            livePaymentsCount = d.paymentsCollectedCount,
            pendingApprovalsCount = d.pendingApprovalsCount,
            isSignedIn = state.isSignedIn
        )
    }
    val pillars = MasterControlOperatingEngine.architecturePillars
    val opportunities = MasterControlOperatingEngine.immediateRevenueOpportunities
    val stateCounts = remember(priorities) { MasterControlOperatingEngine.summarizeStates(priorities) }
    val existingProductIds = remember(state.products) { state.products.map { it.productId }.toSet() }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Master Control Header + Live Verified Business Operations Bar
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(
                title = "ANIKA NEXUS — MASTER CONTROL",
                subtitle = "Central orchestration · 45 shared services · Strict 3-state reporting"
            )
            Spacer(Modifier.height(8.dp))
            MasterControlTopologyCanvas(
                pillarStates = pillars.map { it.state },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "VERIFIED BUSINESS OPERATIONS (NO SIMULATED BALANCES)",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricVolt,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Customers", "${d.customersAcquired}", modifier = Modifier.weight(1f))
                MetricTile("Live Tx", "${d.paymentsCollectedCount}", modifier = Modifier.weight(1f))
                MetricTile("Revenue", fmt(d.grossRevenueCents), valueColor = ConfirmedEmerald, modifier = Modifier.weight(1.2f))
                MetricTile("Cash", fmt(d.availableCashCents), valueColor = ConfirmedEmerald, modifier = Modifier.weight(1.2f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = vm::openMasterControlReport,
                    modifier = Modifier.weight(1f).testTag("btn_master_export_report")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export 3-State Brief")
                }
                Button(
                    onClick = { vm.selectTab(1) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                    modifier = Modifier.weight(1f).testTag("btn_master_open_kpis")
                ) {
                    Text("11 KPIs", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }

        // 2. Strict 3-State Taxonomy Filter
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("ALL (${stateCounts.values.sum()})") },
                modifier = Modifier.testTag("chip_state_all")
            )
            OperationalReadinessState.entries.forEach { st ->
                FilterChip(
                    selected = selectedFilter == st,
                    onClick = { selectedFilter = if (selectedFilter == st) null else st },
                    label = { Text("${st.label} (${stateCounts[st] ?: 0})") },
                    modifier = Modifier.testTag("chip_state_${st.name.lowercase(Locale.US)}")
                )
            }
        }

        // 3. Ranked Execution Priorities (#1 – #6)
        SectionHeader(
            title = "EXECUTION PRIORITIES (1–6)",
            subtitle = "Convert existing systems into verified revenue operations"
        )
        priorities.filter { selectedFilter == null || it.state == selectedFilter }.forEach { item ->
            TerminalCard(modifier = Modifier.fillMaxWidth().testTag("priority_card_${item.rank}")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${item.rank} · ${item.systemName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispLabel,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(label = item.state.label, tone = item.state.toStatusTone())
                }
                Spacer(Modifier.height(4.dp))
                Text(item.requiredOutcome, style = MaterialTheme.typography.bodySmall, color = ElectricVolt)
                Spacer(Modifier.height(4.dp))
                Text(item.evidenceNote, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                if (item.pendingBlocker != null) {
                    Spacer(Modifier.height(3.dp))
                    Text("Pending: ${item.pendingBlocker}", style = MaterialTheme.typography.labelSmall, color = PendingAmber)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (item.targetRoute == "revenue_engine" && item.targetRevenueTab != null) {
                            vm.selectTab(item.targetRevenueTab)
                        } else {
                            onNavigateToRoute(item.targetRoute)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_open_priority_${item.rank}")
                ) {
                    Text("Open ${item.systemName}")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }

        // 4. Unified 8-Pillar Architecture Grid
        SectionHeader(
            title = "UNIFIED ARCHITECTURE PILLARS (8)",
            subtitle = "One coordinated platform feeding verified reconciliation"
        )
        val filteredPillars = pillars.filter { selectedFilter == null || it.state == selectedFilter }
        filteredPillars.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { pillar ->
                    Surface(
                        onClick = {
                            if (pillar.targetRoute == "revenue_engine" && pillar.targetRevenueTab != null) {
                                vm.selectTab(pillar.targetRevenueTab)
                            } else {
                                onNavigateToRoute(pillar.targetRoute)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = ConsoleSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f).testTag("pillar_card_${pillar.id}")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(label = pillar.state.label, tone = pillar.state.toStatusTone())
                            Text(pillar.name, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.Bold)
                            Text(pillar.roleLabel, style = MaterialTheme.typography.labelSmall, color = ElectricVolt)
                            Text(pillar.summary, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // 5. Immediate Revenue Opportunities (5)
        SectionHeader(
            title = "IMMEDIATE REVENUE OPPORTUNITIES",
            subtitle = "Defined customer, price, direct cost & net margin path"
        )
        opportunities.filter { selectedFilter == null || it.state == selectedFilter }.forEach { opp ->
            val alreadyInCatalog = opp.productId in existingProductIds
            TerminalCard(modifier = Modifier.fillMaxWidth().testTag("opp_card_${opp.opportunityId}")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = opp.category.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (opp.isComplianceGated) PendingAmber else ElectricVolt,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(label = opp.state.label, tone = opp.state.toStatusTone())
                }
                Spacer(Modifier.height(4.dp))
                Text(opp.title, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.Bold)
                Text("Customer: ${opp.targetCustomer}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                Spacer(Modifier.height(4.dp))
                Text(opp.summary, style = MaterialTheme.typography.bodySmall, color = BrightSilver)

                if (opp.isComplianceGated) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = ObsidianVoid,
                        border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = PendingAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "REQUIRED BEFORE ACTIVATION (CHECKOUT DISABLED)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PendingAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            opp.gateChecklist.forEach { req ->
                                Text("• $req", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                            }
                        }
                    }
                } else {
                    val econ = MasterControlOperatingEngine.computeUnitEconomics(
                        priceCents = opp.priceCents,
                        directCostCents = opp.estimatedDirectCostCents,
                        provider = PaymentProviderType.STRIPE_LIVE
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Price", "${fmt(opp.priceCents)}", valueColor = ConfirmedEmerald, modifier = Modifier.weight(1f))
                        MetricTile("Est. Cost", fmt(opp.estimatedDirectCostCents), modifier = Modifier.weight(1f))
                        MetricTile("Card Fee", fmt(econ.processingFeeCents), valueColor = PendingAmber, modifier = Modifier.weight(1f))
                        MetricTile(
                            "Net Margin",
                            String.format(Locale.US, "%.0f%%", econ.netMarginPercent),
                            valueColor = ElectricVolt,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.publishRevenueOpportunity(opp.opportunityId) },
                            enabled = !alreadyInCatalog && !state.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f).testTag("btn_publish_${opp.opportunityId}")
                        ) {
                            Icon(
                                if (alreadyInCatalog) Icons.Default.CheckCircle else Icons.Default.AddBusiness,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (alreadyInCatalog) "In Live Catalog" else "Add to Catalog", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onNavigateToRoute(opp.targetRoute) },
                            modifier = Modifier.testTag("btn_workspace_${opp.opportunityId}")
                        ) {
                            Text("Workspace")
                        }
                    }
                }
            }
        }

        // 6. Interactive Pricing & Margin Calculator
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Calculate, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SectionHeader(
                    title = "UNIT PRICING & MARGIN CALCULATOR",
                    subtitle = "Validate contribution margin before launching a new offer"
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = calcPrice,
                    onValueChange = { calcPrice = it },
                    label = { Text("Price (USD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("input_margin_price")
                )
                OutlinedTextField(
                    value = calcCost,
                    onValueChange = { calcCost = it },
                    label = { Text("Direct Cost (USD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("input_margin_cost")
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    PaymentProviderType.STRIPE_LIVE to "Card (2.9%+$0.30)",
                    PaymentProviderType.ACH_INVOICE to "ACH (0.8% cap $5)",
                    PaymentProviderType.BASE_USDC to "Base USDC ($0.01)"
                ).forEach { (prov, label) ->
                    FilterChip(
                        selected = calcProvider == prov,
                        onClick = { calcProvider = prov },
                        label = { Text(label) }
                    )
                }
            }
            val pCents = ((calcPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
            val cCents = ((calcCost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
            val econ = MasterControlOperatingEngine.computeUnitEconomics(pCents, cCents, calcProvider)
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = HairlineBorder)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Fee", fmt(econ.processingFeeCents), valueColor = PendingAmber, modifier = Modifier.weight(1f))
                MetricTile(
                    "Net / Unit",
                    fmt(econ.contributionMarginCents),
                    valueColor = if (econ.contributionMarginCents >= 0L) ConfirmedEmerald else AlertCrimson,
                    modifier = Modifier.weight(1.2f)
                )
                MetricTile(
                    "Net Margin",
                    String.format(Locale.US, "%.1f%%", econ.netMarginPercent),
                    valueColor = if (econ.netMarginPercent >= 0.0) ElectricVolt else AlertCrimson,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Legend for the 3-State Reporting Requirement
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "3-STATE REPORTING LEGEND", subtitle = "No simulated balances or unverified claims")
            Spacer(Modifier.height(6.dp))
            OperationalReadinessState.entries.forEach { st ->
                Text("• ${st.label}: ${st.definition}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MasterControlTopologyCanvas(
    pillarStates: List<OperationalReadinessState>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Top master control bar
        val hubW = w * 0.56f
        val hubH = h * 0.24f
        val hubLeft = (w - hubW) / 2f
        val hubTop = h * 0.04f
        val hubBottomCenter = Offset(w / 2f, hubTop + hubH)

        // Bottom verified business operations bus
        val busW = w * 0.78f
        val busH = h * 0.20f
        val busLeft = (w - busW) / 2f
        val busTop = h * 0.76f

        val count = pillarStates.size.coerceAtLeast(1)
        val midY = h * 0.50f
        val nodeRadius = (minOf(w / (count * 2.8f), h * 0.11f)).coerceAtLeast(6f)
        val padX = w * 0.08f
        val span = (w - padX * 2f).coerceAtLeast(1f)

        pillarStates.forEachIndexed { idx, st ->
            val nx = if (count == 1) w / 2f else padX + (span * idx / (count - 1).toFloat())
            val nodeCenter = Offset(nx, midY)
            val c = st.nodeColor()
            drawLine(
                color = c.copy(alpha = 0.55f),
                start = hubBottomCenter,
                end = Offset(nx, midY - nodeRadius),
                strokeWidth = 2.2f
            )
            drawLine(
                color = c.copy(alpha = 0.45f),
                start = Offset(nx, midY + nodeRadius),
                end = Offset(nx.coerceIn(busLeft + 8f, busLeft + busW - 8f), busTop),
                strokeWidth = 2.0f
            )
            drawCircle(color = c.copy(alpha = 0.22f), radius = nodeRadius * 1.45f, center = nodeCenter)
            drawCircle(color = c, radius = nodeRadius, center = nodeCenter)
        }

        // Hub box
        drawRoundRect(
            color = ElectricVolt.copy(alpha = 0.16f),
            topLeft = Offset(hubLeft, hubTop),
            size = Size(hubW, hubH),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = ElectricVolt,
            topLeft = Offset(hubLeft, hubTop),
            size = Size(hubW, hubH),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2.5f)
        )

        // Bottom verified bus
        drawRoundRect(
            color = ConfirmedEmerald.copy(alpha = 0.16f),
            topLeft = Offset(busLeft, busTop),
            size = Size(busW, busH),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = ConfirmedEmerald,
            topLeft = Offset(busLeft, busTop),
            size = Size(busW, busH),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 2.2f)
        )
    }
}
