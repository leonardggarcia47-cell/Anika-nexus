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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.PaymentEnvironmentMode
import com.example.domain.RevenueDashboardSnapshot
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.PendingAmber
import kotlin.math.max

@Composable
fun PaymentModeSafetyBanner(mode: PaymentEnvironmentMode, modifier: Modifier = Modifier) {
    val isLive = mode == PaymentEnvironmentMode.LIVE_VERIFIED
    val accent = if (isLive) ConfirmedEmerald else PendingAmber
    Surface(
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isLive) Icons.Default.VerifiedUser else Icons.Default.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLive) {
                        "LIVE VERIFIED MODE · Human approval & real tx ref required to post to SETTLEMENT_VAULT"
                    } else {
                        "TEST MODE ACTIVE (DEFAULT) · Sandbox receipts NEVER inflate live vault cash"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = CrispLabel
                )
            }
            StatusPill(label = mode.badge, tone = if (isLive) StatusTone.SUCCESS else StatusTone.WARNING)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueAcquisitionFunnelCanvas(snapshot: RevenueDashboardSnapshot) {
    val stages = listOf(
        Triple("Leads", snapshot.leadsGenerated, ElectricVolt),
        Triple("Prospects", snapshot.prospectiveCustomers, Color(0xFF60A5FA)),
        Triple("Booked Demos", snapshot.bookedAppointmentsCount, Color(0xFFA78BFA)),
        Triple("Customers", snapshot.customersAcquired, ConfirmedEmerald),
        Triple("Live Paid", snapshot.paymentsCollectedCount, Color(0xFF2DD4BF))
    )
    val maxCount = max(1, stages.maxOf { it.second })

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Customer acquisition funnel chart from leads to paid orders" }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.FilterAlt, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
            Text("CUSTOMER ACQUISITION FUNNEL", style = MaterialTheme.typography.labelLarge, color = CrispLabel, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(105.dp)) {
            val rowH = size.height / stages.size
            val barH = rowH * 0.56f
            stages.forEachIndexed { idx, (_, count, color) ->
                val y = idx * rowH + (rowH - barH) / 2f
                val wFrac = if (count == 0) 0.02f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)
                val barW = size.width * wFrac
                val x = (size.width - barW) / 2f
                drawRoundRect(
                    color = Color(0xFF1F242D),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            stages.forEach { (label, count, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = color, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.size(9.dp)) {}
                    Text("$label: $count", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevenueCashIsolationCanvas(snapshot: RevenueDashboardSnapshot) {
    val bars = listOf(
        Triple("Gross Live Rev", max(0L, snapshot.grossRevenueCents), ConfirmedEmerald),
        Triple("Proc. Fees", max(0L, snapshot.processingFeesCents), PendingAmber),
        Triple("Expenses", max(0L, snapshot.expensesCents), AlertCrimson),
        Triple("Available Cash", max(0L, snapshot.availableCashCents), ElectricVolt),
        Triple("Test Receipts*", max(0L, snapshot.testModeReceiptsCents), Color(0xFF94A3B8))
    )
    val maxVal = max(1L, bars.maxOf { it.second })
    val fmt = FinancialInstrumentEngine::formatUsdFromCents

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Bar chart isolating live gross revenue, fees, expenses, available vault cash, and sandbox test receipts" }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Analytics, contentDescription = null, tint = ConfirmedEmerald, modifier = Modifier.size(18.dp))
            Text("VERIFIED CASH VS. FEES & SANDBOX", style = MaterialTheme.typography.labelLarge, color = CrispLabel, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "*Test-mode receipts & paper valuations are excluded from Available Cash and Gross Revenue.",
            style = MaterialTheme.typography.labelSmall,
            color = BrightSilver
        )
        Spacer(Modifier.height(10.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(98.dp)) {
            val rowH = size.height / bars.size
            val barH = rowH * 0.56f
            bars.forEachIndexed { idx, (_, cents, color) ->
                val y = idx * rowH + (rowH - barH) / 2f
                drawRoundRect(
                    color = Color(0xFF1F242D),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                val frac = if (cents == 0L) 0.015f else (cents.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, y),
                    size = Size(size.width * frac, barH),
                    cornerRadius = CornerRadius(5f, 5f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            bars.forEach { (label, cents, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = color, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.size(9.dp)) {}
                    Text("$label: ${fmt(cents)}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
                }
            }
        }
    }
}
