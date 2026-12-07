package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.MainnetExecutionUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.util.DriveDocumentCategory
import com.example.util.DriveFilenameGuard
import com.example.util.DriveFolder
import com.example.util.EncryptedDriveItem
import com.example.util.Web3DAppUrlGuard

@Composable
fun Web3BrowserAndDriveScreen(
    state: MainnetExecutionUiState,
    onNavigateBack: () -> Unit,
    onNavigateUrl: (String) -> Unit,
    onToggleOriginAddressPermission: (String, Boolean) -> Unit,
    onRevokeOrigin: (String) -> Unit,
    onSaveDocument: (String, DriveDocumentCategory, String) -> Unit,
    onSaveDocumentWithMetadata: (String, DriveDocumentCategory, String, String, String) -> Unit = { t, c, body, _, _ ->
        onSaveDocument(t, c, body)
    },
    onOpenDocument: (EncryptedDriveItem) -> Unit,
    onClosePreview: () -> Unit,
    onDeleteDocument: (EncryptedDriveItem) -> Unit,
    onCreateBackupBundle: () -> Unit,
    onVerifyDriveIntegrity: () -> Unit,
    onEnqueueDAppRequest: (String, String, String) -> Unit = { _, _, _ -> },
    onDismissDAppRequest: (String, Boolean) -> Unit = { _, _ -> },
    onInspectAddress: (String) -> Unit = {},
    onInspectErc20Token: (String) -> Unit = {},
    onValidateWalletConnect: (String) -> Result<String> = { Web3DAppUrlGuard.validateWalletConnectUri(it) },
    onSelectDriveFolder: (DriveFolder?) -> Unit = {},
    onDriveSearchChanged: (String) -> Unit = {},
    onSaveDocumentInFolder: (String, DriveDocumentCategory, String, String, String, DriveFolder) -> Unit = { t, c, b, ip, m, _ ->
        onSaveDocumentWithMetadata(t, c, b, ip, m)
    }
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("web3_browser_and_drive_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(48.dp).testTag("btn_web3_drive_back")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WEB3 BROWSER & ENCRYPTED DRIVE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Base 8453 HTTPS-only DApp sandbox · AES-256-GCM Keystore vault",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(label = "8453", tone = StatusTone.VOLT)
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Web3 DApp Browser") },
                modifier = Modifier.testTag("tab_web3_browser")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Encrypted Drive (${state.driveDocuments.size})") },
                modifier = Modifier.testTag("tab_encrypted_drive")
            )
        }

        if (selectedTab == 0) {
            Web3BrowserTab(
                state = state,
                onNavigateUrl = onNavigateUrl,
                onToggleOriginAddressPermission = onToggleOriginAddressPermission,
                onRevokeOrigin = onRevokeOrigin,
                onEnqueueDAppRequest = onEnqueueDAppRequest,
                onDismissDAppRequest = onDismissDAppRequest,
                onInspectAddress = onInspectAddress,
                onInspectErc20Token = onInspectErc20Token,
                onValidateWalletConnect = onValidateWalletConnect
            )
        } else {
            EncryptedDriveTab(
                state = state,
                onSaveDocument = onSaveDocumentInFolder,
                onOpenDocument = onOpenDocument,
                onClosePreview = onClosePreview,
                onDeleteDocument = onDeleteDocument,
                onCreateBackupBundle = onCreateBackupBundle,
                onVerifyDriveIntegrity = onVerifyDriveIntegrity,
                onSelectFolder = onSelectDriveFolder,
                onSearchChanged = onDriveSearchChanged
            )
        }
    }
}

private class AnikaDAppJsBridge(
    private val onRequest: (String, String, String) -> Unit
) {
    @JavascriptInterface
    fun postRequest(requestId: String?, method: String?, paramsJson: String?) {
        val safeId = requestId?.take(64)?.ifBlank { null } ?: return
        val safeMethod = method?.take(48)?.ifBlank { null } ?: return
        val safeParams = paramsJson?.take(4096) ?: "[]"
        onRequest(safeId, safeMethod, safeParams)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Web3BrowserTab(
    state: MainnetExecutionUiState,
    onNavigateUrl: (String) -> Unit,
    onToggleOriginAddressPermission: (String, Boolean) -> Unit,
    onRevokeOrigin: (String) -> Unit,
    onEnqueueDAppRequest: (String, String, String) -> Unit,
    onDismissDAppRequest: (String, Boolean) -> Unit,
    onInspectAddress: (String) -> Unit,
    onInspectErc20Token: (String) -> Unit,
    onValidateWalletConnect: (String) -> Result<String>
) {
    val browserContext = androidx.compose.ui.platform.LocalContext.current
    var urlInput by rememberSaveable(state.currentBrowserUrl) { mutableStateOf(state.currentBrowserUrl) }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    var showInspector by rememberSaveable { mutableStateOf(false) }
    var showWalletConnect by rememberSaveable { mutableStateOf(false) }
    var inspectAddrInput by rememberSaveable { mutableStateOf(com.example.domain.AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var wcUriInput by rememberSaveable { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val activeOrigin = remember(state.currentBrowserUrl) { Web3DAppUrlGuard.extractOrigin(state.currentBrowserUrl) }
    val originPerm = state.originPermissions[activeOrigin]
    val allowAddr = originPerm?.allowPublicAddress == true
    val risk = state.browserRiskAssessment
    val latestEnqueue by rememberUpdatedState(onEnqueueDAppRequest)

    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("HTTPS DApp URL") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_dapp_url")
            )
            Button(
                onClick = { onNavigateUrl(urlInput) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_dapp_go")
            ) {
                Icon(Icons.Filled.OpenInBrowser, contentDescription = "Go", modifier = Modifier.size(18.dp))
            }
        }

        if (risk.warnings.isNotEmpty()) {
            TerminalCard(highlightBorder = risk.level == Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("PHISHING / DOMAIN GUARD: ${risk.host}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = risk.level.label,
                        tone = if (risk.level == Web3DAppUrlGuard.DAppRiskLevel.HIGH_RISK_PHISHING) StatusTone.ERROR else StatusTone.WARNING
                    )
                }
                risk.warnings.forEach { w ->
                    Text("• $w", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        state.pendingDAppRequests.firstOrNull()?.let { req ->
            val wg = req.guardianAssessment
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "DAPP REQUEST: ${req.method} (${req.origin})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (wg != null) {
                        StatusPill(
                            label = wg.riskLevel.label,
                            tone = when {
                                wg.blocked -> StatusTone.ERROR
                                wg.flags.isNotEmpty() -> StatusTone.WARNING
                                else -> StatusTone.SUCCESS
                            }
                        )
                    }
                }
                if (wg != null) {
                    Text(
                        "Wallet Guardian: ${wg.decodedAction}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (wg.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    wg.flags.forEach { flag ->
                        Text(
                            "• [${flag.code}] ${flag.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(req.paramsJson.take(200), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val safeId = req.requestId.replace(Regex("[^A-Za-z0-9_-]"), "")
                            webViewRef?.post {
                                webViewRef?.evaluateJavascript(
                                    "window.__anikaResolve && window.__anikaResolve('$safeId', null, 4001, 'User rejected request');",
                                    null
                                )
                            }
                            onDismissDAppRequest(req.requestId, false)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Reject (4001)") }
                    Button(
                        onClick = {
                            val safeId = req.requestId.replace(Regex("[^A-Za-z0-9_-]"), "")
                            webViewRef?.post {
                                webViewRef?.evaluateJavascript(
                                    "window.__anikaResolve && window.__anikaResolve('$safeId', null, 4200, 'Complete signing in ANIKA 10-step Transaction Engine');",
                                    null
                                )
                            }
                            onDismissDAppRequest(req.requestId, true)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Route to 10-Step") }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = showPermissions,
                onClick = { showPermissions = !showPermissions },
                label = { Text("Permissions (${state.originPermissions.size})") },
                modifier = Modifier.testTag("chip_dapp_permissions")
            )
            FilterChip(
                selected = showInspector,
                onClick = { showInspector = !showInspector },
                label = { Text("Inspect 0x / ERC-20") },
                modifier = Modifier.testTag("chip_dapp_inspector")
            )
            FilterChip(
                selected = showWalletConnect,
                onClick = { showWalletConnect = !showWalletConnect },
                label = { Text("WalletConnect URI") },
                modifier = Modifier.testTag("chip_dapp_walletconnect")
            )
            Web3DAppUrlGuard.BASE_MAINNET_BOOKMARKS.forEach { bm ->
                FilterChip(
                    selected = state.currentBrowserUrl.startsWith(bm.url),
                    onClick = {
                        urlInput = bm.url
                        onNavigateUrl(bm.url)
                    },
                    label = { Text(bm.label) }
                )
            }
        }

        state.browserError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        if (showInspector) {
            TerminalCard {
                Text("BASE MAINNET ADDRESS & TOKEN INSPECTOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = inspectAddrInput,
                    onValueChange = { inspectAddrInput = it },
                    label = { Text("0x Address / Contract / ERC-20 (e.g. Base USDC 0x8335…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_browser_inspect_addr")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onInspectAddress(inspectAddrInput) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_browser_inspect_addr")
                    ) { Text("Inspect 0x", maxLines = 1) }
                    OutlinedButton(
                        onClick = { onInspectErc20Token(inspectAddrInput) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_browser_inspect_erc20")
                    ) { Text("ERC-20 Discovery", maxLines = 1) }
                }
                state.inspectedAddressSummary?.let { sum ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(sum, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
                state.inspectedTokenSummary?.let { tok ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(tok, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (showWalletConnect) {
            TerminalCard {
                Text("WALLETCONNECT v2 URI HANDOFF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Validates wc:<topic>@2?…symKey=… URIs before launching an installed external wallet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = wcUriInput,
                    onValueChange = { wcUriInput = it },
                    label = { Text("wc:… pairing URI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_wc_uri")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onValidateWalletConnect(wcUriInput) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Validate URI", maxLines = 1) }
                    Button(
                        onClick = {
                            onValidateWalletConnect(wcUriInput).onSuccess { validWc ->
                                runCatching {
                                    browserContext.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(validWc))
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Open Wallet", maxLines = 1) }
                }
                state.walletConnectStatus?.let { st ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (showPermissions) {
            TerminalCard {
                Text("DAPP ORIGIN PERMISSION CONTROLS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Active origin: $activeOrigin (${risk.level.label}) · Private keys are NEVER accessible to websites; signing always routes through the native 10-step Transaction Engine.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Expose public 0x address to $activeOrigin", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = allowAddr,
                        onCheckedChange = { onToggleOriginAddressPermission(activeOrigin, it) },
                        modifier = Modifier.testTag("switch_origin_addr_perm")
                    )
                }
                if (state.originPermissions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onRevokeOrigin(activeOrigin) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Revoke Permissions for $activeOrigin") }
                }
            }
        }

        val shimJs = remember(state.activeWalletAddress, allowAddr) {
            Web3DAppUrlGuard.buildReadOnlyEip1193Shim(
                publicWalletAddress = state.activeWalletAddress,
                allowPublicAddress = allowAddr,
                enableNativeRequestBridge = true
            )
        }
        val latestShimJs by rememberUpdatedState(shimJs)

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("web3_dapp_webview"),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    addJavascriptInterface(
                        AnikaDAppJsBridge { id, method, params ->
                            post { latestEnqueue(id, method, params) }
                        },
                        "AnikaDAppBridge"
                    )
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            val check = Web3DAppUrlGuard.validateDAppUrl(target)
                            return check.isFailure // Block unsafe or non-HTTPS URLs
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(latestShimJs, null)
                        }
                    }
                    if (Web3DAppUrlGuard.validateDAppUrl(state.currentBrowserUrl).isSuccess) {
                        loadUrl(state.currentBrowserUrl)
                    }
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
                if (webView.url != state.currentBrowserUrl && Web3DAppUrlGuard.validateDAppUrl(state.currentBrowserUrl).isSuccess) {
                    webView.loadUrl(state.currentBrowserUrl)
                }
            }
        )
    }
}

@Composable
private fun EncryptedDriveTab(
    state: MainnetExecutionUiState,
    onSaveDocument: (String, DriveDocumentCategory, String, String, String, DriveFolder) -> Unit,
    onOpenDocument: (EncryptedDriveItem) -> Unit,
    onClosePreview: () -> Unit,
    onDeleteDocument: (EncryptedDriveItem) -> Unit,
    onCreateBackupBundle: () -> Unit,
    onVerifyDriveIntegrity: () -> Unit,
    onSelectFolder: (DriveFolder?) -> Unit,
    onSearchChanged: (String) -> Unit
) {
    val context = LocalContext.current
    var docTitle by rememberSaveable { mutableStateOf("") }
    var docIpRecordId by rememberSaveable { mutableStateOf("") }
    var docContent by rememberSaveable { mutableStateOf("") }
    var docCategory by rememberSaveable { mutableStateOf(DriveDocumentCategory.IP_DOCUMENT) }
    var docFolder by rememberSaveable { mutableStateOf(DriveFolder.IP_ASSETS) }
    val filteredDocs = remember(state.driveDocuments, state.selectedDriveFolder, state.driveSearchQuery) {
        DriveFilenameGuard.filterDocuments(state.driveDocuments, state.selectedDriveFolder, state.driveSearchQuery)
    }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val maxBytes = 2 * 1024 * 1024 // 2 MB cap for encrypted text/JSON/metadata documents
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            throw IllegalArgumentException("File exceeds 2 MB limit for Nexus Drive text/metadata vault.")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IllegalStateException("Unable to read selected file.")
                val mime = context.contentResolver.getType(uri) ?: "text/plain"
                val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "uploaded_doc" } ?: "uploaded_doc"
                val text = String(bytes, Charsets.UTF_8)
                onSaveDocument(name, docCategory, text, docIpRecordId, mime, docFolder)
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "File upload failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val content = state.decryptedPreviewContent
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Decrypted document exported", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_encrypted_drive"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "LOCAL ENCRYPTED DRIVE (AES-256-GCM)",
                subtitle = "Android Keystore-encrypted IP deeds, contract ABIs, valuation memos, and recovery backups."
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onCreateBackupBundle,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_drive_create_backup")
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = "Create backup", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Backup IP & Txs", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onVerifyDriveIntegrity,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_drive_verify_integrity")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify integrity", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify Integrity", maxLines = 1)
                }
            }
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("STORE NEW ENCRYPTED DOCUMENT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DriveDocumentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = docCategory == cat,
                            onClick = { docCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    label = { Text("Document Title (same title creates v+1 history)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_drive_doc_title")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = docIpRecordId,
                    onValueChange = { docIpRecordId = it },
                    label = { Text("Linked IP Record ID (optional 0x…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_drive_ip_record_id")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = docContent,
                    onValueChange = { docContent = it },
                    label = { Text("Content (secrets auto-redacted; never paste private keys)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("input_drive_doc_content")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onSaveDocument(docTitle, docCategory, docContent, docIpRecordId, "text/plain", docFolder)
                            docTitle = ""
                            docContent = ""
                        },
                        enabled = docTitle.isNotBlank() && docContent.isNotBlank(),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_drive_save_doc")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Encrypt and save", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Encrypt & Save", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { uploadLauncher.launch(arrayOf("text/*", "application/json", "application/pdf", "*/*")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_drive_upload_file")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = "Upload file", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File", maxLines = 1)
                    }
                }
                state.driveStatusMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                state.driveError?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        state.decryptedPreviewContent?.let { content ->
            item {
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("DECRYPTED: ${state.decryptedPreviewTitle.orEmpty()}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onClosePreview) { Text("Close") }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(content.take(2000), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Decrypted Export", content))
                                Toast.makeText(context, "Export copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy export", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val defaultName = (state.decryptedPreviewTitle ?: "anika_export")
                                    .replace(Regex("[^A-Za-z0-9._-]"), "_") + ".txt"
                                downloadLauncher.launch(defaultName)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_drive_download_doc")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Download file", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download", maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = state.driveSearchQuery,
                    onValueChange = onSearchChanged,
                    label = { Text("Search Nexus Drive (title, SHA-256, IP recordId)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search Drive") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_drive_search")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.selectedDriveFolder == null,
                        onClick = { onSelectFolder(null) },
                        label = { Text("All (${state.driveDocuments.size})") }
                    )
                    DriveFolder.entries.forEach { folder ->
                        FilterChip(
                            selected = state.selectedDriveFolder == folder,
                            onClick = {
                                docFolder = folder
                                onSelectFolder(folder)
                            },
                            label = { Text(folder.label) }
                        )
                    }
                }
            }
        }
        items(filteredDocs, key = { it.id }) { doc ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${doc.title} · v${doc.version} [${doc.folder.label}]", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${doc.category.label} · ${doc.plaintextBytes}B · AES-256-GCM · ${doc.sha256Plaintext.take(14)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (doc.ownerWalletAddress.isNotBlank() || doc.ipRecordId.isNotBlank()) {
                            Text(
                                text = buildString {
                                    if (doc.ownerWalletAddress.isNotBlank()) append("Owner: ${doc.ownerWalletAddress.take(10)}… ")
                                    if (doc.ipRecordId.isNotBlank()) append("· IP: ${doc.ipRecordId.take(14)}…")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteDocument(doc) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete document")
                    }
                }
                OutlinedButton(
                    onClick = { onOpenDocument(doc) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Decrypt & Verify SHA-256") }
            }
        }
    }
}
