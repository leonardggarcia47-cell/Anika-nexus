package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MuseGovernanceGateEntity
import com.example.data.local.MuseMemoryEntity
import com.example.domain.DuplicateClusterInfo
import com.example.domain.MetaMuseBackbone
import com.example.domain.MuseCapabilityStatus
import com.example.domain.ServiceRegistryEntry
import com.example.domain.SprintWindowInfo
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.PendingAmber

@Composable
fun ServiceRegistryItemCard(
    entry: ServiceRegistryEntry,
    onNavigateToRoute: ((String) -> Unit)?
) {
    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registry_item_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = entry.currentStatus.name,
                    tone = when (entry.currentStatus) {
                        MuseCapabilityStatus.VERIFIED -> StatusTone.SUCCESS
                        MuseCapabilityStatus.TESTED -> StatusTone.WARNING
                        MuseCapabilityStatus.OPERATIONAL -> StatusTone.VOLT
                        MuseCapabilityStatus.IMPLEMENTED -> StatusTone.NEUTRAL
                        MuseCapabilityStatus.PLANNED -> StatusTone.NEUTRAL
                        MuseCapabilityStatus.BLOCKED -> StatusTone.ERROR
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Owner: ${entry.canonicalV9Owner} · Category: ${entry.category.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricVolt,
                fontFamily = FontFamily.Monospace
            )

            if (entry.targetRoute != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Route: /${entry.targetRoute}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9CA3AF),
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Evidence: ${entry.evidenceNote}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD1D5DB)
            )

            if (entry.targetRoute != null && onNavigateToRoute != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onNavigateToRoute(entry.targetRoute) },
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("btn_jump_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "Jump",
                        modifier = Modifier.size(16.dp),
                        tint = ElectricVolt
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open /${entry.targetRoute}",
                        fontSize = 12.sp,
                        color = ElectricVolt
                    )
                }
            }
        }
    }
}

@Composable
fun DuplicateClusterCard(cluster: DuplicateClusterInfo) {
    var expanded by remember { mutableStateOf(false) }

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("duplicate_cluster_${cluster.clusterId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cluster.clusterName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Risk: ${cluster.riskLevel} · ${cluster.conflictingModules.size} overlapping modules",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cluster.riskLevel == "HIGH") PendingAmber else Color(0xFF9CA3AF),
                        fontFamily = FontFamily.Monospace
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle",
                        tint = Color.White
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Text(
                        text = cluster.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1D5DB)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Conflicting Modules:",
                        style = MaterialTheme.typography.labelMedium,
                        color = PendingAmber,
                        fontWeight = FontWeight.Bold
                    )
                    cluster.conflictingModules.forEach { mod ->
                        Text(
                            text = " • $mod",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Canonical v9.0 Resolution:",
                        style = MaterialTheme.typography.labelMedium,
                        color = ConfirmedEmerald,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cluster.canonicalResolution,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF86EFAC)
                    )
                }
            }
        }
    }
}

@Composable
fun SentinelAdGovernanceCard(
    gate: MuseGovernanceGateEntity?,
    onTogglePause: (String, Boolean, String, String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var approverName by remember { mutableStateOf("") }
    var businessRationale by remember { mutableStateOf("") }

    val isPaused = gate?.isPaused ?: true

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_sentinel_ad_governance")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.Lock else Icons.Default.PlayArrow,
                        contentDescription = "Status",
                        tint = if (isPaused) PendingAmber else ConfirmedEmerald
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sentinel Ad Governance Gate",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                StatusPill(
                    label = if (isPaused) "PAUSED (DEFAULT)" else "ACTIVE",
                    tone = if (isPaused) StatusTone.WARNING else StatusTone.ERROR
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Play Creator Track Rule: Zero third-party ad monetization SDKs are bundled. All paid advertising remains strictly PAUSED by default and requires explicit human authorization and business rationale.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD1D5DB)
            )

            if (!isPaused && gate?.approvedBy != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Authorized by: ${gate.approvedBy} · Rationale: ${gate.approvalRationale}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ConfirmedEmerald,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isPaused) {
                Button(
                    onClick = { showDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PendingAmber),
                    modifier = Modifier.testTag("btn_request_ad_unpause")
                ) {
                    Text(
                        text = "Authorize Unpause (Human Gate)",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = { onTogglePause(gate?.gateKey ?: "PAID_ADS_GOVERNANCE", true, "", "") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier.testTag("btn_pause_ads_now")
                ) {
                    Text(
                        text = "Pause Paid Ads Now",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (showDialog) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1E242C), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Explicit Human Authorization Required",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricVolt,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = approverName,
                            onValueChange = { approverName = it },
                            label = { Text("Human Approver Name") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_approver_name"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricVolt,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = businessRationale,
                            onValueChange = { businessRationale = it },
                            label = { Text("Business Rationale (min 15 chars)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_approver_rationale"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricVolt,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onTogglePause(
                                        gate?.gateKey ?: "PAID_ADS_GOVERNANCE",
                                        false,
                                        approverName,
                                        businessRationale
                                    )
                                    showDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald),
                                modifier = Modifier.testTag("btn_confirm_ad_unpause")
                            ) {
                                Text("Submit Authorization", color = Color.Black)
                            }
                            OutlinedButton(onClick = { showDialog = false }) {
                                Text("Cancel", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinancialSegregationCard(
    realizedRevenue: Double,
    realizedExpense: Double,
    appraisedAssets: Double,
    tokenValuation: Double
) {
    val netOperating = realizedRevenue - realizedExpense

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_financial_segregation")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Dual Ledger Segregation (Strict Boundary)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Rule: Realized GAAP operating cash is strictly segregated from unliquidated asset appraisals and token valuations.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9CA3AF)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF0F1E19), RoundedCornerShape(8.dp))
                        .border(1.dp, ConfirmedEmerald.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "REALIZED CASH (GAAP)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ConfirmedEmerald,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Rev: $${String.format("%.2f", realizedRevenue)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Exp: $${String.format("%.2f", realizedExpense)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFEF4444),
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Net: $${String.format("%.2f", netOperating)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (netOperating >= 0) ConfirmedEmerald else Color(0xFFEF4444),
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF1E1A10), RoundedCornerShape(8.dp))
                        .border(1.dp, PendingAmber.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "UNLIQUIDATED ASSETS",
                        style = MaterialTheme.typography.labelSmall,
                        color = PendingAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "IP: $${String.format("%.2f", appraisedAssets)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Tokens: $${String.format("%.2f", tokenValuation)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF93C5FD),
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Self-Reported",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
        }
    }
}

@Composable
fun PersistentMemoryFabricCard(
    memoryItems: List<MuseMemoryEntity>,
    onAddKey: (String, String, String, String) -> Unit,
    onDeleteKey: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var keyInput by remember { mutableStateOf("") }
    var nsInput by remember { mutableStateOf("CORE") }
    var valInput by remember { mutableStateOf("") }

    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_persistent_memory_fabric")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shared Memory Fabric (${memoryItems.size} Keys)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                IconButton(
                    onClick = { showAddDialog = !showAddDialog },
                    modifier = Modifier.testTag("btn_toggle_add_memory")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Key",
                        tint = ElectricVolt
                    )
                }
            }

            AnimatedVisibility(visible = showAddDialog) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = { Text("Key") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_memory_key"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                        OutlinedTextField(
                            value = nsInput,
                            onValueChange = { nsInput = it },
                            label = { Text("Namespace") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_memory_namespace"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = valInput,
                        onValueChange = { valInput = it },
                        label = { Text("Value") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_memory_value"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (keyInput.isNotBlank() && valInput.isNotBlank()) {
                                onAddKey(keyInput, nsInput, valInput, "UserOperator")
                                keyInput = ""
                                valInput = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier.testTag("btn_save_memory_key")
                    ) {
                        Text("Save Memory Key", color = Color.Black)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            memoryItems.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "[${item.namespace}] ${item.key}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricVolt,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = item.value,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = { onDeleteKey(item.key) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SprintWindowCard(window: SprintWindowInfo) {
    TerminalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sprint_window_${window.windowId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${window.dateRange}: ${window.focusTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = if (window.isCurrent) "ACTIVE WINDOW" else "PLANNED",
                    tone = if (window.isCurrent) StatusTone.SUCCESS else StatusTone.NEUTRAL
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Exit Gate: ${window.exitGate}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricVolt,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            window.deliverables.forEach { item ->
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(
                        text = "• ",
                        color = if (window.isCurrent) ConfirmedEmerald else Color(0xFF9CA3AF)
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1D5DB)
                    )
                }
            }
        }
    }
}
