package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CoinMarketQuote
import com.example.domain.EcosystemConnectionSpec
import com.example.domain.EcosystemScope
import com.example.domain.HandoffAction
import com.example.domain.MarketFeedSnapshot
import com.example.domain.NexusEcosystemCatalog
import com.example.domain.OwnerActionItem
import com.example.domain.ProbeOutcome
import com.example.domain.ProbeStatus
import com.example.domain.PublishingTargetResult
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.PendingAmber
import java.util.Locale

fun probeStatusTone(status: ProbeStatus): StatusTone = when (status) {
    ProbeStatus.LIVE -> StatusTone.SUCCESS
    ProbeStatus.PROBING -> StatusTone.VOLT
    ProbeStatus.DEGRADED, ProbeStatus.NEEDS_OWNER -> StatusTone.WARNING
    ProbeStatus.UNREACHABLE -> StatusTone.ERROR
    ProbeStatus.HANDOFF_READY -> StatusTone.VOLT
    ProbeStatus.WORKSPACE_ONLY, ProbeStatus.IDLE -> StatusTone.NEUTRAL
}

fun connectionIcon(id: String): ImageVector = when (id) {
    "chain_rpc" -> Icons.Filled.Hub
    "market_data" -> Icons.Filled.CurrencyBitcoin
    "publishing" -> Icons.Filled.Public
    "playstore" -> Icons.Filled.Shop
    "ipfs" -> Icons.Filled.CloudQueue
    "android_device" -> Icons.Filled.PhoneAndroid
    "gmail" -> Icons.Filled.Mail
    "calendars_contacts" -> Icons.Filled.CalendarMonth
    "evm_wallets" -> Icons.Filled.AccountBalanceWallet
    "social_messaging" -> Icons.Filled.Forum
    "deploy_pipeline" -> Icons.Filled.RocketLaunch
    "solidity_toolchain" -> Icons.Filled.Code
    else -> Icons.Filled.Hub
}

@Composable
fun EcosystemHealthHeroCard(
    liveVerifiedCount: Int,
    totalLiveProbes: Int,
    handoffCount: Int,
    workspaceCount: Int,
    ownerPendingCount: Int,
    isRunningSweep: Boolean,
    lastSweepAtMs: Long?,
    lastSweepDurationMs: Long?,
    onRunSweep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ratioTarget = if (totalLiveProbes > 0) liveVerifiedCount.toFloat() / totalLiveProbes.toFloat() else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = ratioTarget,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ecosystem_health_ratio"
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val gradientStart = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val gradientEnd = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nexus_health_hero_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(gradientStart, gradientEnd)))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(74.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(74.dp)) {
                        val strokeW = 7.dp.toPx()
                        val pad = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val sweep = (animatedRatio * 360f).coerceIn(0f, 360f)
                        if (sweep > 0f) {
                            drawArc(
                                color = if (liveVerifiedCount == totalLiveProbes && totalLiveProbes > 0) ConfirmedEmerald else primaryColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$liveVerifiedCount/$totalLiveProbes",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STATUS.SH LIVE TELEMETRY",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = NexusEcosystemCatalog.STATUS_SCRIPT_PATH,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val sweepLine = when {
                        isRunningSweep -> "Probing RPC, CoinGecko, IPFS, publishing & Play..."
                        lastSweepAtMs != null -> "Last sweep: ${formatTimestamp(lastSweepAtMs)} (${lastSweepDurationMs ?: 0}ms)"
                        else -> "Brief verified ${NexusEcosystemCatalog.BRIEF_VERIFIED_DATE} · Tap probe for live read"
                    }
                    Text(
                        text = sweepLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onRunSweep,
                    enabled = !isRunningSweep,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_nexus_hero_refresh")
                ) {
                    if (isRunningSweep) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Run full ecosystem status probe",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented horizontal distribution bar showing exact scope makeup of the 12 connections + owner items
            val totalUnits = (totalLiveProbes + handoffCount + workspaceCount + ownerPendingCount).coerceAtLeast(1)
            val liveFrac = totalLiveProbes.toFloat() / totalUnits
            val handoffFrac = handoffCount.toFloat() / totalUnits
            val workFrac = workspaceCount.toFloat() / totalUnits
            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                val gap = 3.dp.toPx()
                val w1 = (size.width * liveFrac - gap).coerceAtLeast(0f)
                val w2 = (size.width * handoffFrac - gap).coerceAtLeast(0f)
                val w3 = (size.width * workFrac - gap).coerceAtLeast(0f)
                val x2 = w1 + gap
                val x3 = x2 + w2 + gap
                val x4 = x3 + w3 + gap
                val w4 = (size.width - x4).coerceAtLeast(0f)

                drawRoundRect(ConfirmedEmerald, Offset.Zero, Size(w1, size.height), r)
                drawRoundRect(primaryColor, Offset(x2, 0f), Size(w2, size.height), r)
                drawRoundRect(neutralColor, Offset(x3, 0f), Size(w3, size.height), r)
                drawRoundRect(PendingAmber, Offset(x4, 0f), Size(w4, size.height), r)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LegendChip("Probes: $totalLiveProbes", ConfirmedEmerald)
                LegendChip("Handoffs: $handoffCount", primaryColor)
                LegendChip("Workspace: $workspaceCount", MaterialTheme.colorScheme.onSurfaceVariant)
                LegendChip("Owner: $ownerPendingCount", PendingAmber)
            }
        }
    }
}

@Composable
private fun LegendChip(text: String, dotColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(7.dp)) { drawCircle(dotColor) }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun EcosystemConnectionCard(
    spec: EcosystemConnectionSpec,
    outcome: ProbeOutcome?,
    onHandoffClick: (HandoffAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable(spec.id) { mutableStateOf(false) }
    val status = outcome?.status ?: when (spec.scope) {
        EcosystemScope.LIVE_DEVICE_PROBE -> ProbeStatus.IDLE
        EcosystemScope.DEVICE_INTENT_HANDOFF -> ProbeStatus.HANDOFF_READY
        EcosystemScope.WORKSPACE_AGENT -> ProbeStatus.WORKSPACE_ONLY
        EcosystemScope.NEEDS_OWNER -> ProbeStatus.NEEDS_OWNER
    }

    TerminalCard(
        modifier = modifier
            .clickable { expanded = !expanded }
            .testTag("nexus_conn_card_${spec.id}"),
        highlightBorder = status == ProbeStatus.LIVE
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = connectionIcon(spec.id),
                contentDescription = spec.title,
                tint = if (status == ProbeStatus.LIVE) ConfirmedEmerald else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${spec.category} · ${spec.scope.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(label = status.label, tone = probeStatusTone(status))
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = outcome?.detail ?: spec.capabilitySummary,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (outcome?.latencyMs != null || outcome?.httpCode != null) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val metrics = buildString {
                append(spec.workspaceRef)
                outcome?.httpCode?.let { append(" · HTTP $it") }
                outcome?.latencyMs?.let { append(" · ${it}ms") }
            }
            Text(
                text = metrics,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse details" else "Expand details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                Text(
                    text = spec.capabilitySummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Android status: ${spec.implementationNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Auth model: ${spec.authRequirement}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                if (spec.handoffAction != HandoffAction.NONE && spec.handoffLabel != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onHandoffClick(spec.handoffAction) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_nexus_handoff_${spec.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = spec.handoffLabel,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(spec.handoffLabel)
                    }
                }
            }
        }
    }
}

@Composable
fun MarketTelemetryCard(
    snapshot: MarketFeedSnapshot?,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    TerminalCard(modifier = modifier.testTag("nexus_market_card"), highlightBorder = snapshot != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MARKET DATA · COINGECKO (NO KEY)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Read-only parity with tools/blockchain/price.mjs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_nexus_refresh_market")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh live CoinGecko prices",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuoteColumn(
                symbol = "BTC",
                liveQuote = snapshot?.btc,
                refPrice = NexusEcosystemCatalog.BRIEF_BTC_PRICE_USD,
                refChange = NexusEcosystemCatalog.BRIEF_BTC_CHANGE_24H,
                modifier = Modifier.weight(1f)
            )
            QuoteColumn(
                symbol = "ETH",
                liveQuote = snapshot?.eth,
                refPrice = NexusEcosystemCatalog.BRIEF_ETH_PRICE_USD,
                refChange = NexusEcosystemCatalog.BRIEF_ETH_CHANGE_24H,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        when {
            error != null -> Text(
                text = "Live feed note: $error",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
            snapshot != null -> Text(
                text = "Live fetched ${formatTimestamp(snapshot.fetchedAtMs)} · HTTP ${snapshot.httpCode} · ${snapshot.latencyMs}ms",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = ConfirmedEmerald
            )
            else -> Text(
                text = "Showing ${NexusEcosystemCatalog.BRIEF_VERIFIED_DATE} brief snapshot until live CoinGecko fetch completes.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuoteColumn(
    symbol: String,
    liveQuote: CoinMarketQuote?,
    refPrice: Double,
    refChange: Double,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = symbol,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (liveQuote != null) {
                    val positive = liveQuote.change24hPct >= 0.0
                    Text(
                        text = String.format(Locale.US, "%+.2f%%", liveQuote.change24hPct),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (positive) ConfirmedEmerald else MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = liveQuote?.let { String.format(Locale.US, "$%,.2f", it.usdPrice) } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = String.format(Locale.US, "Ref 09/18: $%,.0f (%+.1f%%)", refPrice, refChange),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PublishingTargetsCard(
    targets: List<PublishingTargetResult>,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    TerminalCard(modifier = modifier) {
        Text(
            text = "ANONYMOUS HTTPS PUBLISHING",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Keyless static endpoints checked by status.sh",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { target ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUrl(target.url) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                append(target.url)
                                target.httpCode?.let { append(" · HTTP $it") }
                                target.latencyMs?.let { append(" · ${it}ms") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = target.status.label, tone = probeStatusTone(target.status))
                }
            }
        }
    }
}

@Composable
fun OwnerActionCard(
    item: OwnerActionItem,
    acknowledged: Boolean,
    onToggleAcknowledged: () -> Unit,
    modifier: Modifier = Modifier
) {
    TerminalCard(modifier = modifier.testTag("nexus_owner_card_${item.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(
                checked = acknowledged,
                onCheckedChange = { onToggleAcknowledged() },
                modifier = Modifier.testTag("chk_nexus_${item.id}")
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (acknowledged) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = if (acknowledged) "Marked handled" else "Requires owner action",
                        tint = if (acknowledged) ConfirmedEmerald else PendingAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.androidPolicyNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
