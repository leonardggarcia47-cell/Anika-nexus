package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AnikaConstants
import com.example.domain.CrossProjectBridgeEngine
import com.example.ui.AnikaUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.ObsidianVoid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossProjectBridgeScreen(
    uiState: AnikaUiState,
    onSyncToFirestore: () -> Unit,
    onBaseExecuteInputChanged: (String) -> Unit,
    onLoadSampleBaseExecute: () -> Unit,
    onExecuteBaseToLedger: () -> Unit,
    onOpenGoogleBackendTools: () -> Unit = {}
) {
    val context = LocalContext.current
    val bridgePayload = remember(uiState.assets, uiState.transactions, uiState.chain.activeWalletAddress) {
        CrossProjectBridgeEngine.generateExportPayload(
            assets = uiState.assets,
            transactions = uiState.transactions,
            activeWalletAddress = uiState.chain.activeWalletAddress
        )
    }
    val markdownDoc = remember { CrossProjectBridgeEngine.generateIntegrationDocumentationMarkdown() }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GraphiteCard,
                    titleContentColor = ElectricVolt
                ),
                title = {
                    Column {
                        Text(
                            text = "CROSS-PROJECT BRIDGE & INTEROP",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ElectricVolt
                        )
                        Text(
                            text = "Garcia Holdings LLC · Base L2 & Firebase Federation",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    StatusPill(
                        label = "INTEROP READY",
                        tone = StatusTone.VOLT,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Interop Status Header Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_interop_overview"),
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Hub, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "TECHNOLOGY FEDERATION CONSOLE",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricVolt
                                )
                            }
                            StatusPill(label = "BASE 8453", tone = StatusTone.VOLT)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Connect Anika Nexus with external DApps, automated trading agents, and enterprise ledgers. Export real-time capitalization payloads and verify zero-trust cloud sync.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncToFirestore,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_sync_cloud_ledger")
                            ) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync to Firestore", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Anika Nexus Interop Payload", bridgePayload.jsonExportString)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Interop payload copied to clipboard!", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_copy_interop_json")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy JSON Payload", color = ElectricVolt, fontSize = 12.sp)
                            }
                        }

                        if (uiState.chain.firestoreSyncMessage != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = uiState.chain.firestoreSyncMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = ElectricVolt,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenGoogleBackendTools,
                            border = BorderStroke(1.dp, ElectricVolt),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_google_backend_tools_from_bridge")
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("OPEN GOOGLE BACKEND TOOLS", color = ElectricVolt, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 2. Connected Integration Vectors
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ACTIVE INTEROPERATION VECTORS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricVolt
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        IntegrationVectorRow(
                            title = "Base Mainnet L2 (Chain 8453)",
                            status = "Connected · Contract: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS.take(10)}...",
                            isHealthy = true
                        )
                        IntegrationVectorRow(
                            title = "Firebase Firestore Multi-Tenant Ledger",
                            status = "Provisioned · Project: gen-lang-client-0554885419",
                            isHealthy = true
                        )
                        IntegrationVectorRow(
                            title = "Google Sign-In & Credential Manager",
                            status = uiState.chain.firebaseUser?.email ?: "Ready for OAuth Federation",
                            isHealthy = uiState.chain.firebaseUser != null
                        )
                        IntegrationVectorRow(
                            title = "Gemini AI Logic & Antigravity Bridge",
                            status = "Server-Side AI · Active Valuation & Routing",
                            isHealthy = true
                        )
                    }
                }
            }

            // 2.5 Single-Pass base_execute_to_ledger MCP Handler (chain/ledger.js)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_mcp_ledger_handler"),
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = ElectricVolt,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.mcp_ledger_handler_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricVolt
                                )
                            }
                            StatusPill(label = "NO CAPS · NO TIMERS", tone = StatusTone.SUCCESS)
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.mcp_ledger_handler_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.chain.baseExecuteInput,
                            onValueChange = onBaseExecuteInputChanged,
                            label = { Text("base_execute_to_ledger JSON Output") },
                            minLines = 5,
                            maxLines = 10,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_base_execute_json")
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExecuteBaseToLedger,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricVolt,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_append_base_execute_ledger")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.mcp_append_ledger_button),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedButton(
                                onClick = onLoadSampleBaseExecute,
                                border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_sample_base_execute")
                            ) {
                                Text("Fill Sample", color = ElectricVolt, fontSize = 12.sp)
                            }
                        }

                        uiState.chain.lastLedgerHandlerError?.let { errorText ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        uiState.chain.lastLedgerHandlerResponseJson?.let { responseJson ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "TOOL RESPONSE (handleBaseExecuteToolResponse)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricVolt
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = ObsidianVoid,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = responseJson,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = ElectricVolt,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "chain/ledger.js (${uiState.chain.ledgerEntries.size} entries)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText(
                                        "chain/ledger.js",
                                        uiState.chain.ledgerModulePreview
                                    )
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "chain/ledger.js copied!", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_copy_chain_ledger_js")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy chain/ledger.js",
                                    tint = ElectricVolt,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy ledger.js", color = ElectricVolt, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp),
                            color = ObsidianVoid,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.2f))
                        ) {
                            LazyColumn(modifier = Modifier.padding(10.dp)) {
                                item {
                                    Text(
                                        text = uiState.chain.ledgerModulePreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = ElectricVolt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Live Export Payload Inspector
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "STANDARDIZED JSON PAYLOAD EXPORT",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricVolt
                            )
                            Text(
                                text = "${bridgePayload.assetCount} assets · $${bridgePayload.totalValuationUsd.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            color = ObsidianVoid,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.2f))
                        ) {
                            LazyColumn(modifier = Modifier.padding(12.dp)) {
                                item {
                                    Text(
                                        text = bridgePayload.jsonExportString,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = ElectricVolt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Integration Documentation Spec
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ARCHITECTURE & PARTNER FEDERATION SPECS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricVolt
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = markdownDoc,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegrationVectorRow(
    title: String,
    status: String,
    isHealthy: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.Api,
                contentDescription = null,
                tint = if (isHealthy) ElectricVolt else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(text = status, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        StatusPill(
            label = if (isHealthy) "ACTIVE" else "STANDBY",
            tone = if (isHealthy) StatusTone.VOLT else StatusTone.NEUTRAL
        )
    }
}
