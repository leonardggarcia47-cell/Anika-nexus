package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ElectricVolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.local.AuditLogEntity
import com.example.domain.AnikaConstants
import com.example.ui.AnikaUiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.signOut
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.auth.FirebaseUser

@Composable
fun CloudAndOpsHubScreen(
    uiState: AnikaUiState,
    auditLogs: List<AuditLogEntity>,
    onFirebaseUserChanged: (FirebaseUser?) -> Unit,
    onSyncAllToFirestore: () -> Unit,
    onClearAuditLogs: () -> Unit,
    onOpenGoogleBackendTools: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenCrossProjectBridge: () -> Unit,
    onOpenAnikaTools: () -> Unit,
    onOpenInternalStorage: () -> Unit,
    onOpenPhoneSwitchboard: () -> Unit,
    onOpenFacebookStudio: () -> Unit,
    onOpenWorkbench: () -> Unit = {},
    onOpenFinanceDept: () -> Unit = {},
    onOpenNexusEcosystem: () -> Unit = {},
    onOpenMetaMuseV9: () -> Unit = {},
    onOpenAppBuilder: () -> Unit = {},
    onOpenFinancialInstruments: () -> Unit = {},
    onOpenSuperBuild: () -> Unit = {},
    onOpenRevenueEngine: () -> Unit = {},
    onOpenMainnetExecution: () -> Unit = {},
    onOpenWeb3BrowserDrive: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val user = uiState.chain.firebaseUser
    val auditFileLogger = remember(context) { AppPrivateAuditFileLogger(context) }
    var fileRefreshTick by remember { mutableIntStateOf(0) }
    val auditFileLineCount = remember(auditLogs.size, fileRefreshTick) {
        auditFileLogger.lineCount()
    }
    val auditFileTail = remember(auditLogs.size, fileRefreshTick) {
        auditFileLogger.readTailLines(limit = 6)
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "No browser found for $url", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cloud_and_ops_hub_screen"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "CLOUD, AUTH & OPERATIONS",
                subtitle = "Firebase Auth · Firestore Sync · Security Audit Log · Studio Hubs",
                trailing = {
                    StatusPill(
                        label = if (user != null) "ONLINE" else "LOCAL",
                        tone = if (user != null) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        // Firebase Auth & Firestore Sync Card
        item {
            TerminalCard(highlightBorder = user != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FIREBASE AUTH & FIRESTORE",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = user?.let { "Signed in as ${it.email ?: it.uid}" }
                                ?: "Sign in with Google to isolate & sync cloud records per UID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (user != null) Icons.Filled.CloudDone else Icons.Filled.Cloud,
                        contentDescription = "Firebase Cloud status",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (user == null) {
                    GoogleSignInButton(
                        onAuthSuccess = { signedInUser -> onFirebaseUserChanged(signedInUser) },
                        onAuthError = { _ -> },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncAllToFirestore,
                            enabled = !uiState.chain.isSyncingToFirestore,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_hub_sync_firestore")
                        ) {
                            if (uiState.chain.isSyncingToFirestore) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SYNCING...")
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = "Sync to Firestore", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SYNC FIRESTORE")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                signOut(CredentialManager.create(context), scope) {
                                    onFirebaseUserChanged(null)
                                }
                            },
                            modifier = Modifier.testTag("btn_hub_sign_out")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sign Out")
                        }
                    }
                }

                if (!uiState.chain.firestoreSyncMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.chain.firestoreSyncMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Firebase Cloud Storage Honest Status Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FIREBASE CLOUD STORAGE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(label = "MANUAL SETUP PENDING", tone = StatusTone.WARNING)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Per Section 2 & 4, Garcia Sounds audio masters remain strictly on-device unless you explicitly enable a Firebase Cloud Storage bucket in the Firebase Console (project gen-lang-client-0554885419).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Studio & Operations Launchpad (Zero Dead Ends)
        item {
            TerminalCard {
                Text(
                    text = "ANIKA OPERATIONS & STUDIO HUBS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenGoogleBackendTools,
                            modifier = Modifier.weight(1f).testTag("btn_hub_google_backend")
                        ) {
                            Icon(Icons.Filled.Cloud, contentDescription = "Google Backend Tools", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cloud & JWT")
                        }
                        OutlinedButton(
                            onClick = onOpenDiagnostics,
                            modifier = Modifier.weight(1f).testTag("btn_hub_diagnostics")
                        ) {
                            Icon(Icons.Filled.MonitorHeart, contentDescription = "Diagnostics & Dossier", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Diagnostics")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenCrossProjectBridge,
                            modifier = Modifier.weight(1f).testTag("btn_hub_bridge")
                        ) {
                            Icon(Icons.Filled.Hub, contentDescription = "Cross-Project Bridge", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("MCP Bridge")
                        }
                        OutlinedButton(
                            onClick = onOpenAnikaTools,
                            modifier = Modifier.weight(1f).testTag("btn_hub_anika_tools")
                        ) {
                            Icon(Icons.Filled.Handyman, contentDescription = "Anika Ops Tools", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ops Toolkit")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenInternalStorage,
                            modifier = Modifier.weight(1f).testTag("btn_hub_storage")
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = "Internal Storage Vault", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vault & Backup")
                        }
                        OutlinedButton(
                            onClick = onOpenPhoneSwitchboard,
                            modifier = Modifier.weight(1f).testTag("btn_hub_phone")
                        ) {
                            Icon(Icons.Filled.Phone, contentDescription = "Anika Phone Switchboard", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Switchboard")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenFacebookStudio,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_fb_studio")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Facebook Draft Studio", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Social Copy Studio (Manual Approval Only)")
                    }
                    Button(
                        onClick = onOpenWorkbench,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_workbench")
                    ) {
                        Icon(Icons.Filled.Handyman, contentDescription = "Open Studio Workbench Tools", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Studio Workbench (16 Tools: QC Gate · Transcode · Gas · Mastering · Legal)")
                    }
                    Button(
                        onClick = onOpenFinanceDept,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_finance_dept")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Open Google Anika Finance Department", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Anika Finance Dept (P&L · Ledger · Invoices · Gemini CFO)")
                    }
                    Button(
                        onClick = onOpenNexusEcosystem,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_nexus_ecosystem")
                    ) {
                        Icon(Icons.Filled.Hub, contentDescription = "Open NEXUS Brain Connection Ecosystem", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("NEXUS Brain Ecosystem (status.sh · RPC · CoinGecko)")
                    }
                    Button(
                        onClick = onOpenMetaMuseV9,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_meta_muse_v9")
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "Open Meta Muse v9.1 Command Center",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Meta Muse v9.1 Command Center (Backbone · Queue · Sentinel)",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAppBuilder,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_app_builder")
                    ) {
                        Icon(
                            Icons.Filled.AccountTree,
                            contentDescription = "Open App Builder Command Center",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("App Builder Command Center (Lovable · Replit · GitHub)")
                    }
                    OutlinedButton(
                        onClick = onOpenFinancialInstruments,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_fin_instruments")
                    ) {
                        Icon(
                            Icons.Filled.AccountBalance,
                            contentDescription = "Open Financial Instruments and Universal Vault Engine",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Financial Instruments & Universal Vault Engine")
                    }
                    OutlinedButton(
                        onClick = onOpenSuperBuild,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_super_build")
                    ) {
                        Icon(
                            Icons.Filled.AccountTree,
                            contentDescription = "Open ANIKA Meta Muse Super Build Hub",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ANIKA / Meta Muse Super Build Hub (UCC · LOIS · BI)")
                    }
                    Button(
                        onClick = onOpenRevenueEngine,
                        modifier = Modifier.fillMaxWidth().testTag("btn_hub_revenue_engine")
                    ) {
                        Icon(
                            Icons.Filled.AccountBalance,
                            contentDescription = "Open Revenue Generation Engine v1.0",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Revenue Engine v1.0 · ANIKA AI Business Automation")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenMainnetExecution,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_hub_mainnet_execution")
                        ) {
                            Icon(
                                Icons.Filled.AccountBalanceWallet,
                                contentDescription = "Open Base Mainnet Wallet and IP Hub",
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Mainnet & IP Hub",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenWeb3BrowserDrive,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("btn_hub_web3_browser_drive")
                        ) {
                            Icon(
                                Icons.Filled.Language,
                                contentDescription = "Open Web3 Browser and Nexus Drive",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Browser & Drive",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Official ANIKA / Garcia Sounds External Links Card
        item {
            TerminalCard {
                Text(
                    text = "ANIKA / GARCIA SOUNDS OFFICIAL PLATFORMS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Verified catalog and distribution links for Anika Inc & Garcia Sounds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openExternalUrl(AnikaConstants.SUNO_ARTIST_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_link_suno")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Suno Artist Profile", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Suno", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { openExternalUrl(AnikaConstants.JUMPSTR_APP_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_link_jumpstr")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open JumpStr Distribution", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("JumpStr", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { openExternalUrl(AnikaConstants.SPOTIFY_ARTIST_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_link_spotify")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Spotify Artist Profile", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Spotify", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // App-Private Append-Only audit.log Viewer & Exporter (filesDir/audit.log, max 2,000 lines)
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "APP-PRIVATE AUDIT FILE (audit.log)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$auditFileLineCount / ${AppPrivateAuditFileLogger.MAX_LINES} lines · filesDir/${AppPrivateAuditFileLogger.LOG_FILE_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = "SCRUBBED", tone = StatusTone.SUCCESS)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Append-only operational log in app-private storage. API keys, Bearer tokens, JWTs, and private keys are automatically redacted before write.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (auditFileTail.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    auditFileTail.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            fileRefreshTick++
                            val text = auditFileLogger.readAllForExport().ifBlank { "No entries in audit.log yet." }
                            clipboard.setText(AnnotatedString(text))
                            Toast.makeText(context, "Copied audit.log ($auditFileLineCount lines)", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_copy_audit_file")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy audit.log", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy audit.log")
                    }
                    OutlinedButton(
                        onClick = {
                            fileRefreshTick++
                            val text = auditFileLogger.readAllForExport().ifBlank { "No entries in audit.log yet." }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "ANIKA Mobile AI Studio — audit.log")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share audit.log"))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_share_audit_file")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share audit.log", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share audit.log")
                    }
                }
            }
        }

        // Security & Engineering Audit Logs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SECURITY & OPS AUDIT LOG (${auditLogs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (auditLogs.isNotEmpty()) {
                    OutlinedButton(onClick = onClearAuditLogs, modifier = Modifier.testTag("btn_clear_audit_logs")) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear local audit logs", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear Local")
                    }
                }
            }
        }

        if (auditLogs.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No audit events recorded yet. Audio conversions, Gemini queries, Base Sepolia deployments, and Firestore sync actions are logged here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(auditLogs.take(25), key = { it.id }) { log ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "${log.category} · ${log.action}",
                            tone = when (log.severity) {
                                "ERROR" -> StatusTone.ERROR
                                "WARN" -> StatusTone.WARNING
                                else -> StatusTone.VOLT
                            }
                        )
                        Text(
                            text = formatTimestamp(log.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = log.detail,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
