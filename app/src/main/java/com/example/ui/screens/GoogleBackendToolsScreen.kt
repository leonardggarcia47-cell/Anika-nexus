package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.domain.GoogleBackendToolsEngine
import com.example.ui.AnikaUiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.signOut
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.google.firebase.auth.FirebaseUser

@Composable
fun GoogleBackendToolsScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onFirebaseUserChanged: (FirebaseUser?) -> Unit,
    onRefreshTokens: () -> Unit,
    onGatewayUrlChanged: (String) -> Unit,
    onGatewayMethodChanged: (String) -> Unit,
    onGatewayBodyChanged: (String) -> Unit,
    onProbeGateway: () -> Unit,
    onSyncAllToFirestore: () -> Unit,
    onFetchCloudSnapshot: () -> Unit,
    onSaveSplitAgreementToFirestore: () -> Unit,
    onRunBackendAiAudit: (focusNotes: String) -> Unit
) {
    val context = LocalContext.current
    val gState = uiState.chain.googleBackendTools
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = listOf(
        "Auth & App Check",
        "Cloud Run Bridge",
        "Firestore Ledger",
        "Gemini Audit"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("google_backend_tools_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_google_backend_tools_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.google_backend_tools_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.google_backend_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.google_backend_tools_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (uiState.chain.firebaseUser != null) "AUTH ACTIVE" else "GCP READY",
                tone = if (uiState.chain.firebaseUser != null) StatusTone.SUCCESS else StatusTone.VOLT
            )
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("google_backend_tab_$index")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                when (selectedTab) {
                    0 -> AuthAndAppCheckTabCard(
                        context = context,
                        uiState = uiState,
                        onFirebaseUserChanged = onFirebaseUserChanged,
                        onRefreshTokens = onRefreshTokens
                    )
                    1 -> CloudRunBridgeProbeCard(
                        context = context,
                        gState = gState,
                        onGatewayUrlChanged = onGatewayUrlChanged,
                        onGatewayMethodChanged = onGatewayMethodChanged,
                        onGatewayBodyChanged = onGatewayBodyChanged,
                        onProbeGateway = onProbeGateway
                    )
                    2 -> FirestoreLedgerManagerCard(
                        uiState = uiState,
                        gState = gState,
                        onSyncAllToFirestore = onSyncAllToFirestore,
                        onFetchCloudSnapshot = onFetchCloudSnapshot,
                        onSaveSplitAgreementToFirestore = onSaveSplitAgreementToFirestore
                    )
                    else -> GeminiBackendAuditCard(
                        context = context,
                        gState = gState,
                        onRunBackendAiAudit = onRunBackendAiAudit
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthAndAppCheckTabCard(
    context: Context,
    uiState: AnikaUiState,
    onFirebaseUserChanged: (FirebaseUser?) -> Unit,
    onRefreshTokens: () -> Unit
) {
    val gState = uiState.chain.googleBackendTools
    val user = uiState.chain.firebaseUser
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalCard(highlightBorder = true) {
            SectionHeader(
                title = "FIREBASE PROJECT & AUTH SESSION",
                subtitle = "Inspect Google Credential Manager identity, Firebase ID Token JWT claims, and App Check attestation",
                trailing = {
                    Icon(
                        imageVector = if (user != null) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "GCP PROJECT ID",
                    value = gState.firebaseProjectId,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "PROJECT NUMBER",
                    value = GoogleBackendToolsEngine.DEFAULT_PROJECT_NUMBER,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Firestore DB: ${gState.firestoreDatabaseId.ifBlank { "(default)" }}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (user == null) {
                GoogleSignInButton(
                    onAuthSuccess = { signedInUser ->
                        onFirebaseUserChanged(signedInUser)
                        onRefreshTokens()
                    },
                    onAuthError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                )
            } else {
                TerminalCard {
                    StatusPill(label = "SIGNED IN WITH GOOGLE", tone = StatusTone.SUCCESS)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${user.displayName ?: "Operator"} · ${user.email ?: "no-email"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "UID: ${user.uid}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            signOut(credentialManager, scope) {
                                onFirebaseUserChanged(null)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_google_backend_sign_out")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onRefreshTokens,
                enabled = !gState.isRefreshingTokens,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_refresh_firebase_tokens")
            ) {
                if (gState.isRefreshingTokens) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REFRESHING TOKENS...")
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("INSPECT FIREBASE ID & APP CHECK TOKENS", fontWeight = FontWeight.Bold)
                }
            }

            gState.tokenError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        TerminalCard {
            SectionHeader(
                title = "TOKEN & JWT CLAIMS INSPECTOR",
                subtitle = "Decoded Bearer JWT claims and App Check attestation status",
                trailing = {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                label = if (!gState.appCheckTokenPreview.isNullOrBlank()) "APP CHECK TOKEN ACTIVE" else "APP CHECK STANDBY",
                tone = if (!gState.appCheckTokenPreview.isNullOrBlank()) StatusTone.SUCCESS else StatusTone.WARNING
            )
            gState.appCheckTokenPreview?.let { preview ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "X-Firebase-AppCheck: $preview",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            gState.jwtClaims?.let { claims ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = buildString {
                        appendLine("Subject UID: ${claims.subjectUid}")
                        claims.email?.let { appendLine("Email: $it") }
                        claims.signInProvider?.let { appendLine("Provider: $it") }
                        claims.issuer?.let { appendLine("Issuer: $it") }
                        claims.expiresAtEpochSec?.let { appendLine("Exp Epoch: $it") }
                        append("Bearer Preview: ${claims.maskedTokenPreview}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = claims.rawPayloadPrettyJson,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!gState.rawIdTokenForCopy.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        copyBackendText(context, "Firebase Bearer Token", "Bearer ${gState.rawIdTokenForCopy}")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_copy_bearer_token")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY AUTHORIZATION BEARER HEADER")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Play Integrity Registration Fingerprint (SHA-256):",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "37:D4:BC:31:5A:8E:DD:82:66:BB:1E:4D:2E:F9:DD:A6:2C:44:C8:50:D5:67:A8:B1:58:81:67:48:CC:EA:05:45",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    copyBackendText(
                        context,
                        "App Check SHA-256",
                        "37:D4:BC:31:5A:8E:DD:82:66:BB:1E:4D:2E:F9:DD:A6:2C:44:C8:50:D5:67:A8:B1:58:81:67:48:CC:EA:05:45"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_copy_sha256_appcheck")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("COPY SHA-256 FOR PLAY INTEGRITY")
            }
        }
    }
}

@Composable
private fun CloudRunBridgeProbeCard(
    context: Context,
    gState: com.example.ui.GoogleBackendToolsUiState,
    onGatewayUrlChanged: (String) -> Unit,
    onGatewayMethodChanged: (String) -> Unit,
    onGatewayBodyChanged: (String) -> Unit,
    onProbeGateway: () -> Unit
) {
    val curlCommand = remember(
        gState.gatewayUrlInput,
        gState.gatewayMethod,
        gState.rawIdTokenForCopy,
        gState.rawAppCheckTokenForCopy,
        gState.gatewayBodyInput
    ) {
        GoogleBackendToolsEngine.buildCloudRunCurlCommand(
            gatewayUrl = gState.gatewayUrlInput,
            method = gState.gatewayMethod,
            idToken = gState.rawIdTokenForCopy,
            appCheckToken = gState.rawAppCheckTokenForCopy,
            bodyJson = gState.gatewayBodyInput
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalCard(highlightBorder = true) {
            SectionHeader(
                title = "CLOUD RUN GATEWAY BRIDGE PROBE",
                subtitle = "Test authenticated requests via OkHttp Interceptor with Bearer JWT & App Check headers",
                trailing = {
                    Icon(Icons.Filled.Http, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = gState.gatewayMethod == "GET",
                    onClick = { onGatewayMethodChanged("GET") },
                    label = { Text("GET") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = gState.gatewayMethod == "POST",
                    onClick = { onGatewayMethodChanged("POST") },
                    label = { Text("POST JSON") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = gState.gatewayUrlInput.endsWith("/health"),
                    onClick = { onGatewayUrlChanged("https://anika-google-bridge-uc.a.run.app/health") },
                    label = { Text("Preset /health") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = gState.gatewayUrlInput.endsWith("/api/gemini"),
                    onClick = {
                        onGatewayUrlChanged("https://anika-google-bridge-uc.a.run.app/api/gemini")
                        onGatewayMethodChanged("POST")
                    },
                    label = { Text("Preset /api/gemini") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = gState.gatewayUrlInput,
                onValueChange = onGatewayUrlChanged,
                label = { Text("Cloud Run / Gateway Endpoint URL") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_cloud_run_url")
            )
            if (gState.gatewayMethod == "POST") {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = gState.gatewayBodyInput,
                    onValueChange = onGatewayBodyChanged,
                    label = { Text("JSON Request Payload") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cloud_run_body")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onProbeGateway,
                enabled = !gState.isProbingGateway,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_probe_cloud_run")
            ) {
                if (gState.isProbingGateway) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PROBING CLOUD RUN GATEWAY...")
                } else {
                    Text("SEND AUTHENTICATED GATEWAY PROBE", fontWeight = FontWeight.Bold)
                }
            }

            gState.gatewayError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            gState.gatewayProbeResult?.let { probe ->
                Spacer(modifier = Modifier.height(12.dp))
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "HTTP ${probe.statusCode}",
                            tone = if (probe.isSuccessful) StatusTone.SUCCESS else StatusTone.WARNING
                        )
                        StatusPill(
                            label = "${probe.latencyMs} ms",
                            tone = StatusTone.VOLT
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bearer Attached: ${probe.attachedBearerAuth} · App Check Attached: ${probe.attachedAppCheckHeader}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = probe.responseBodyPreview,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        TerminalCard {
            SectionHeader(
                title = "EXPORTABLE CURL & OKHTTP INTERCEPTOR",
                subtitle = "Ready-to-run bridge test command and Android OkHttp Firebase ID Token interceptor"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = curlCommand,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { copyBackendText(context, "Cloud Run curl command", curlCommand) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY CURL")
                }
                OutlinedButton(
                    onClick = {
                        copyBackendText(
                            context,
                            "OkHttp Interceptor",
                            GoogleBackendToolsEngine.buildOkHttpInterceptorSnippet(gState.gatewayUrlInput)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY INTERCEPTOR")
                }
            }
        }
    }
}

@Composable
private fun FirestoreLedgerManagerCard(
    uiState: AnikaUiState,
    gState: com.example.ui.GoogleBackendToolsUiState,
    onSyncAllToFirestore: () -> Unit,
    onFetchCloudSnapshot: () -> Unit,
    onSaveSplitAgreementToFirestore: () -> Unit
) {
    val schemaChecklist = remember { GoogleBackendToolsEngine.getFirestoreSchemaChecklist() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalCard(highlightBorder = true) {
            SectionHeader(
                title = "FIRESTORE CLOUD LEDGER MANAGER",
                subtitle = "Push Room assets/transactions, sync royalty SplitAgreements, and pull live Firestore collections",
                trailing = {
                    Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSyncAllToFirestore,
                    enabled = !uiState.chain.isSyncingToFirestore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_backend_sync_firestore")
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PUSH TO CLOUD", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onFetchCloudSnapshot,
                    enabled = !gState.isLoadingCloudSnapshot,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_pull_firestore_snapshot")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PULL SNAPSHOT")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSaveSplitAgreementToFirestore,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_sync_split_agreement")
            ) {
                Text("SAVE ACTIVE SPLIT TIER (${uiState.chain.selectedSplitTier.shortLabel}) TO FIRESTORE")
            }

            uiState.chain.firestoreSyncMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            gState.cloudSnapshotError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            gState.cloudSnapshot?.let { snap ->
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "CLOUD ASSETS",
                        value = "${snap.vaultAssets.size}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "CLOUD TXS",
                        value = "${snap.transactions.size}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "SPLIT DOCS",
                        value = "${snap.splitAgreements.size}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "PROFILE DOC",
                        value = if (snap.profilePresent) "PRESENT" else "MISSING",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        TerminalCard {
            SectionHeader(
                title = "ZERO-TRUST FIRESTORE RULES SCHEMA",
                subtitle = "Verified collection paths & validation rules enforced in firestore.rules",
                trailing = {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            schemaChecklist.forEach { info ->
                TerminalCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "${info.schemaTitle} · ${info.pathPattern}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Allowed: ${info.allowedOps}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = info.securityNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiBackendAuditCard(
    context: Context,
    gState: com.example.ui.GoogleBackendToolsUiState,
    onRunBackendAiAudit: (focusNotes: String) -> Unit
) {
    var focusInput by rememberSaveable {
        mutableStateOf("Verify zero-key Firebase AI Logic, App Check, Firestore split rules, and Base 8453 gateway security.")
    }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "FIREBASE AI LOGIC BACKEND AUDIT",
            subtitle = "Run a structured Gemini 3.8 Flash JSON readiness audit across Auth, App Check, Firestore & Base 8453",
            trailing = {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = focusInput,
            onValueChange = { focusInput = it },
            label = { Text("Audit Focus / Architecture Question") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_backend_ai_focus")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { onRunBackendAiAudit(focusInput) },
            enabled = !gState.isRunningBackendAiAudit,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_run_backend_ai_audit")
        ) {
            if (gState.isRunningBackendAiAudit) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("AUDITING VIA GEMINI 3.8 FLASH...")
            } else {
                Text("RUN GEMINI BACKEND AUDIT", fontWeight = FontWeight.Bold)
            }
        }

        gState.backendAiAuditError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        gState.backendAiAuditResult?.let { audit ->
            Spacer(modifier = Modifier.height(12.dp))
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = audit.healthStatus,
                        tone = if (audit.healthStatus == "READY") StatusTone.SUCCESS else StatusTone.WARNING
                    )
                    StatusPill(label = "${audit.latencyMs} ms", tone = StatusTone.VOLT)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = audit.summary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Next Gate: ${audit.recommendedNextGate}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Auth: ${audit.authGateStatus}\nFirestore: ${audit.firestoreReadiness}\nAI Logic: ${audit.aiLogicStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (audit.securityChecklist.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    audit.securityChecklist.forEach { check ->
                        Text(
                            text = "• $check",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { copyBackendText(context, "Gemini Backend Audit JSON", audit.rawJson) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY AUDIT JSON")
                }
            }
        }
    }
}

private fun copyBackendText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
}
