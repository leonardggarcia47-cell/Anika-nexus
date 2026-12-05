package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.InternalFileEntry
import com.example.domain.InternalSandboxCategory
import com.example.domain.InternalStorageToolsEngine
import com.example.domain.VaultDocumentMeta
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import java.io.File
import java.util.Locale

@Composable
fun InternalStorageToolsScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onScanStorage: () -> Unit,
    onSaveVaultDoc: (title: String, extension: String, content: String) -> Unit,
    onImportUriToVault: (Uri) -> Unit,
    onPreviewFile: (InternalFileEntry) -> Unit,
    onDismissPreview: () -> Unit,
    onDeleteSafeFile: (InternalFileEntry) -> Unit,
    onClearCache: () -> Unit,
    onCreateRoomBackup: () -> Unit,
    onRestoreBackupUri: (Uri) -> Unit
) {
    val context = LocalContext.current
    val storageState = uiState.chain.internalStorage
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (storageState.telemetry == null && !storageState.isScanning) {
            onScanStorage()
        }
    }

    val tabs = listOf(
        "Storage Analyzer",
        "Private Vault",
        "Sandbox Explorer",
        "Room DB & Backup"
    )

    if (storageState.selectedPreviewText != null && storageState.selectedPreviewName != null) {
        AlertDialog(
            onDismissRequest = onDismissPreview,
            title = {
                Text(
                    text = storageState.selectedPreviewName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = storageState.selectedPreviewText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissPreview) {
                    Text("Close")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        copyStorageText(
                            context,
                            storageState.selectedPreviewName,
                            storageState.selectedPreviewText
                        )
                    }
                ) {
                    Text("Copy")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("internal_storage_tools_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_internal_storage_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.internal_storage_tools_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.internal_storage_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.internal_storage_tools_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                label = storageState.telemetry?.let {
                    InternalStorageToolsEngine.formatByteSize(it.totalAppSandboxBytes)
                } ?: "SANDBOX",
                tone = StatusTone.VOLT
            )
        }

        storageState.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        storageState.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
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
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("internal_storage_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> StorageAnalyzerTab(
                uiState = uiState,
                onScanStorage = onScanStorage,
                onClearCache = onClearCache
            )
            1 -> PrivateVaultTab(
                context = context,
                vaultDocs = storageState.vaultDocuments,
                files = storageState.files,
                onSaveVaultDoc = onSaveVaultDoc,
                onImportUriToVault = onImportUriToVault,
                onPreviewFile = onPreviewFile,
                onDeleteSafeFile = onDeleteSafeFile
            )
            2 -> SandboxExplorerTab(
                files = storageState.files,
                onScanStorage = onScanStorage,
                onPreviewFile = onPreviewFile,
                onDeleteSafeFile = onDeleteSafeFile
            )
            else -> RoomDbAndBackupTab(
                context = context,
                uiState = uiState,
                onCreateRoomBackup = onCreateRoomBackup,
                onRestoreBackupUri = onRestoreBackupUri,
                onScanStorage = onScanStorage
            )
        }
    }
}

@Composable
private fun StorageAnalyzerTab(
    uiState: AnikaUiState,
    onScanStorage: () -> Unit,
    onClearCache: () -> Unit
) {
    val sState = uiState.chain.internalStorage
    val tel = sState.telemetry

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                SectionHeader(
                    title = "Device Internal Partition (StatFs)",
                    subtitle = "Live app-private sandbox usage & Android internal partition capacity with zero permissions."
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (tel == null || sState.isScanning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Scanning internal sandbox directories & SQLite...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (tel != null) {
                    LinearProgressIndicator(
                        progress = { (tel.volumeUsagePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f%% Partition Used · %s free of %s",
                            tel.volumeUsagePercent,
                            InternalStorageToolsEngine.formatByteSize(tel.availableVolumeBytes),
                            InternalStorageToolsEngine.formatByteSize(tel.totalVolumeBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "APP SANDBOX",
                            value = InternalStorageToolsEngine.formatByteSize(tel.totalAppSandboxBytes),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "PRIVATE VAULT",
                            value = InternalStorageToolsEngine.formatByteSize(tel.vaultDirBytes),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "ROOM SQLITE",
                            value = InternalStorageToolsEngine.formatByteSize(tel.databasesBytes),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "CACHE DIR",
                            value = InternalStorageToolsEngine.formatByteSize(tel.cacheDirBytes),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onScanStorage,
                        enabled = !sState.isScanning,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_scan_internal_storage")
                    ) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Rescan Storage")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESCAN")
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        enabled = !sState.isScanning,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_clear_internal_cache")
                    ) {
                        Icon(imageVector = Icons.Filled.CleaningServices, contentDescription = "Clear App Cache")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CLEAR CACHE")
                    }
                }
            }
        }

        if (tel != null) {
            item {
                TerminalCard {
                    SectionHeader(
                        title = "App-Private Sandbox Breakdown",
                        subtitle = "Last scanned: ${formatTimestamp(tel.scannedAtMs)}"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SandboxBreakdownRow("filesDir + Vault", tel.filesCount, tel.filesDirBytes)
                    SandboxBreakdownRow("anika_vault/ (Private Docs)", tel.vaultItemsCount, tel.vaultDirBytes)
                    SandboxBreakdownRow("cacheDir (HD Renders & HTTP)", tel.cacheCount, tel.cacheDirBytes)
                    SandboxBreakdownRow("databases/ (Room + WAL)", tel.databaseCount, tel.databasesBytes)
                    SandboxBreakdownRow("noBackupFilesDir", 0, tel.noBackupBytes)
                    SandboxBreakdownRow("shared_prefs/", 0, tel.sharedPrefsBytes)
                }
            }
        }
    }
}

@Composable
private fun SandboxBreakdownRow(label: String, fileCount: Int, bytes: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (fileCount > 0) {
                Text(
                    text = "$fileCount file(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        StatusPill(
            label = InternalStorageToolsEngine.formatByteSize(bytes),
            tone = StatusTone.NEUTRAL
        )
    }
}

@Composable
private fun PrivateVaultTab(
    context: Context,
    vaultDocs: List<VaultDocumentMeta>,
    files: List<InternalFileEntry>,
    onSaveVaultDoc: (title: String, extension: String, content: String) -> Unit,
    onImportUriToVault: (Uri) -> Unit,
    onPreviewFile: (InternalFileEntry) -> Unit,
    onDeleteSafeFile: (InternalFileEntry) -> Unit
) {
    var docTitle by rememberSaveable { mutableStateOf("") }
    var docExt by rememberSaveable { mutableStateOf("json") }
    var docContent by rememberSaveable { mutableStateOf("") }
    var pendingExportDoc by remember { mutableStateOf<VaultDocumentMeta?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportUriToVault(uri)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val doc = pendingExportDoc
        if (destUri != null && doc != null) {
            runCatching {
                val srcFile = File(context.filesDir, doc.relativePath)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    srcFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: error("Unable to open destination file.")
            }.onSuccess {
                Toast.makeText(context, "Exported ${doc.fileName}", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
        pendingExportDoc = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Private Vault",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "APP-PRIVATE INTERNAL VAULT",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Store manifests, Base 8453 contract metadata, or imported files privately inside filesDir/anika_vault/ with SHA-256 & Keccak-256 verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    label = { Text("Document filename / title") },
                    placeholder = { Text("e.g. anika_master_manifest") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vault_doc_title")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("json", "txt", "md", "csv").forEach { ext ->
                        FilterChip(
                            selected = docExt == ext,
                            onClick = { docExt = ext },
                            label = { Text(".${ext.uppercase()}") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = docContent,
                    onValueChange = { docContent = it },
                    label = { Text("Document contents") },
                    placeholder = { Text("{\"owner\":\"Garcia Holdings LLC\",\"chainId\":8453}") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_vault_doc_content")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveVaultDoc(docTitle.ifBlank { "anika_note" }, docExt, docContent)
                            docContent = ""
                        },
                        enabled = docContent.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_vault_doc")
                    ) {
                        Icon(imageVector = Icons.Filled.Save, contentDescription = "Save to Vault")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE TO VAULT")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_import_vault_doc")
                    ) {
                        Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = "Import File")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("IMPORT FILE")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Stored Vault Documents (${vaultDocs.size})",
                subtitle = "Sandboxed inside internal app storage"
            )
        }

        if (vaultDocs.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No private vault documents stored yet. Save a note/JSON above or import a file via Storage Access Framework.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(vaultDocs, key = { it.fileName }) { doc ->
                val matchingEntry = files.firstOrNull {
                    it.category == InternalSandboxCategory.VAULT_DOCUMENTS && it.name == doc.fileName
                }
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${InternalStorageToolsEngine.formatByteSize(doc.sizeBytes)} · ${formatTimestamp(doc.createdAtMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = doc.categoryTag, tone = StatusTone.VOLT)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SHA-256: ${doc.sha256Hex.take(22)}...",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Keccak: ${doc.keccak256Hex.take(22)}...",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { copyStorageText(context, "SHA-256", doc.sha256Hex) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = "Copy SHA-256", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hash")
                        }
                        if (matchingEntry != null && matchingEntry.isPreviewableText) {
                            OutlinedButton(
                                onClick = { onPreviewFile(matchingEntry) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.Visibility, contentDescription = "Preview", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("View")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                pendingExportDoc = doc
                                exportLauncher.launch(doc.fileName)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.Save, contentDescription = "Export", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export")
                        }
                        if (matchingEntry != null) {
                            IconButton(
                                onClick = { onDeleteSafeFile(matchingEntry) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete ${doc.fileName}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SandboxExplorerTab(
    files: List<InternalFileEntry>,
    onScanStorage: () -> Unit,
    onPreviewFile: (InternalFileEntry) -> Unit,
    onDeleteSafeFile: (InternalFileEntry) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<InternalSandboxCategory?>(null) }

    val filtered = remember(files, searchQuery, selectedCategory) {
        InternalStorageToolsEngine.filterSandboxEntries(files, searchQuery, selectedCategory)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "App Sandbox Explorer (${filtered.size})",
                        subtitle = "Inspect files across filesDir, cacheDir, databases, noBackup, and shared_prefs."
                    )
                    IconButton(onClick = onScanStorage, modifier = Modifier.size(48.dp)) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Refresh Explorer")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter by filename or path...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_sandbox_search")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("ALL (${files.size})") }
                    )
                    InternalSandboxCategory.entries.forEach { cat ->
                        val count = files.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.absolutePath }) { entry ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.relativePath,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${InternalStorageToolsEngine.formatByteSize(entry.sizeBytes)} · ${formatTimestamp(entry.lastModifiedMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.isPreviewableText) {
                        IconButton(
                            onClick = { onPreviewFile(entry) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Preview ${entry.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (entry.isDeletableSafely) {
                        IconButton(
                            onClick = { onDeleteSafeFile(entry) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete ${entry.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomDbAndBackupTab(
    context: Context,
    uiState: AnikaUiState,
    onCreateRoomBackup: () -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onScanStorage: () -> Unit
) {
    val sState = uiState.chain.internalStorage
    val tel = sState.telemetry
    val backup = sState.lastBackupSnapshot

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri ->
        if (destUri != null && backup != null) {
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(backup.jsonPayload)
                } ?: error("Unable to open backup destination.")
            }.onSuccess {
                Toast.makeText(context, "Exported Room backup JSON", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onRestoreBackupUri(uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = "SQLite Room Health",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ROOM SQLITE INTEGRITY",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        label = tel?.sqliteIntegrityStatus ?: "PENDING",
                        tone = if (tel?.sqliteIntegrityStatus == "OK") StatusTone.SUCCESS else StatusTone.VOLT
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (tel != null) {
                    Text(
                        text = "Page Size: ${tel.sqlitePageSizeBytes} B · Pages: ${tel.sqlitePageCount} · DB Footprint: ${InternalStorageToolsEngine.formatByteSize(tel.databasesBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    tel.roomTableCounts.forEach { (table, count) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = table,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "$count row(s)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    OutlinedButton(onClick = onScanStorage) {
                        Text("Run SQLite Integrity Check")
                    }
                }
            }
        }

        item {
            TerminalCard {
                SectionHeader(
                    title = "SHA-256 Sealed Room Vault Backup & Restore",
                    subtitle = "Creates a checksummed JSON snapshot of all Room tables in internal storage and verifies SHA-256 before restoring."
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCreateRoomBackup,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_create_room_backup")
                    ) {
                        Icon(imageVector = Icons.Filled.Backup, contentDescription = "Create Backup")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CREATE BACKUP")
                    }
                    OutlinedButton(
                        onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_restore_room_backup")
                    ) {
                        Icon(imageVector = Icons.Filled.Restore, contentDescription = "Verify & Restore")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESTORE JSON")
                    }
                }

                if (backup != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = sState.lastBackupFileName ?: "Verified Backup Snapshot",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Assets: ${backup.assetsCount} · Txs: ${backup.transactionsCount} · Logs: ${backup.verificationLogsCount}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "SHA-256: ${backup.checksumSha256}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        exportBackupLauncher.launch(
                                            sState.lastBackupFileName ?: "anika_room_backup.json"
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_export_room_backup")
                                ) {
                                    Icon(imageVector = Icons.Filled.Save, contentDescription = "Export Backup JSON")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("EXPORT JSON")
                                }
                                OutlinedButton(
                                    onClick = {
                                        copyStorageText(context, "Backup SHA-256", backup.checksumSha256)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = "Copy Checksum")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("SHA-256")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyStorageText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
