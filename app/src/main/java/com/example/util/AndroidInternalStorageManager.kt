package com.example.util

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.local.AnikaDatabase
import com.example.domain.InternalFileEntry
import com.example.domain.InternalSandboxCategory
import com.example.domain.InternalStorageTelemetry
import com.example.domain.InternalStorageToolsEngine
import com.example.domain.VaultDocumentMeta
import org.web3j.crypto.Hash
import java.io.File
import java.security.MessageDigest

data class InternalStorageScanBundle(
    val telemetry: InternalStorageTelemetry,
    val entries: List<InternalFileEntry>,
    val vaultDocuments: List<VaultDocumentMeta>
)

data class CacheCleanSummary(
    val filesRemoved: Int,
    val bytesReclaimed: Long
)

object AndroidInternalStorageManager {

    private const val VAULT_SUBDIR = "anika_vault"
    private const val BACKUP_SUBDIR = "anika_backups"
    private val TEXT_EXTENSIONS = setOf("txt", "json", "csv", "md", "log", "xml", "sol", "js", "properties")

    fun scanInternalStorage(
        context: Context,
        database: AnikaDatabase
    ): InternalStorageScanBundle {
        val filesDir = context.filesDir
        val vaultDir = File(filesDir, VAULT_SUBDIR).apply { mkdirs() }
        val cacheDir = context.cacheDir
        val noBackupDir = context.noBackupFilesDir
        val dbDir = context.getDatabasePath("anika_nexus.db").parentFile
        val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")

        val statFs = StatFs(filesDir.absolutePath)
        val totalVol = statFs.totalBytes
        val availVol = statFs.availableBytes
        val usedVol = (totalVol - availVol).coerceAtLeast(0L)
        val usagePct = InternalStorageToolsEngine.calculateStoragePercent(usedVol, totalVol)

        val entries = mutableListOf<InternalFileEntry>()

        val filesBytes = collectDirectoryEntries(filesDir, InternalSandboxCategory.FILES_DIR, filesDir, entries, skipSubdirName = VAULT_SUBDIR)
        val vaultBytes = collectDirectoryEntries(vaultDir, InternalSandboxCategory.VAULT_DOCUMENTS, filesDir, entries)
        val cacheBytes = collectDirectoryEntries(cacheDir, InternalSandboxCategory.CACHE_DIR, cacheDir, entries)
        val noBackupBytes = collectDirectoryEntries(noBackupDir, InternalSandboxCategory.NO_BACKUP_DIR, noBackupDir, entries)
        val dbBytes = if (dbDir != null && dbDir.exists()) {
            collectDirectoryEntries(dbDir, InternalSandboxCategory.DATABASES_DIR, dbDir, entries)
        } else 0L
        val prefsBytes = if (sharedPrefsDir.exists()) {
            collectDirectoryEntries(sharedPrefsDir, InternalSandboxCategory.SHARED_PREFS_DIR, sharedPrefsDir, entries)
        } else 0L

        val vaultDocs = listVaultDocuments(vaultDir, filesDir)

        // Real SQLite inspection via SupportSQLiteDatabase
        var integrityStatus = "UNKNOWN"
        var pageSize = 0L
        var pageCount = 0L
        val tableCounts = linkedMapOf<String, Int>()
        runCatching {
            val sqlite = database.openHelper.readableDatabase
            sqlite.query("PRAGMA integrity_check").use { c ->
                if (c.moveToFirst()) integrityStatus = c.getString(0)?.uppercase() ?: "UNKNOWN"
            }
            sqlite.query("PRAGMA page_size").use { c ->
                if (c.moveToFirst()) pageSize = c.getLong(0)
            }
            sqlite.query("PRAGMA page_count").use { c ->
                if (c.moveToFirst()) pageCount = c.getLong(0)
            }
            val tables = listOf(
                "assets",
                "tracked_transactions",
                "verification_logs",
                "rpc_health_metrics",
                "phone_dispatch_logs"
            )
            for (table in tables) {
                sqlite.query("SELECT COUNT(*) FROM $table").use { c ->
                    if (c.moveToFirst()) tableCounts[table] = c.getInt(0)
                }
            }
        }

        val sortedEntries = entries.sortedByDescending { it.lastModifiedMs }
        val totalFilesCount = entries.count { it.category == InternalSandboxCategory.FILES_DIR || it.category == InternalSandboxCategory.VAULT_DOCUMENTS }
        val cacheCount = entries.count { it.category == InternalSandboxCategory.CACHE_DIR }
        val dbCount = entries.count { it.category == InternalSandboxCategory.DATABASES_DIR }
        val totalSandbox = filesBytes + vaultBytes + cacheBytes + dbBytes + noBackupBytes + prefsBytes

        val telemetry = InternalStorageTelemetry(
            totalVolumeBytes = totalVol,
            availableVolumeBytes = availVol,
            usedVolumeBytes = usedVol,
            volumeUsagePercent = usagePct,
            filesDirBytes = filesBytes + vaultBytes,
            vaultDirBytes = vaultBytes,
            cacheDirBytes = cacheBytes,
            databasesBytes = dbBytes,
            noBackupBytes = noBackupBytes,
            sharedPrefsBytes = prefsBytes,
            totalAppSandboxBytes = totalSandbox,
            filesCount = totalFilesCount,
            cacheCount = cacheCount,
            databaseCount = dbCount,
            vaultItemsCount = vaultDocs.size,
            sqliteIntegrityStatus = integrityStatus,
            sqlitePageSizeBytes = pageSize,
            sqlitePageCount = pageCount,
            roomTableCounts = tableCounts,
            scannedAtMs = System.currentTimeMillis()
        )

        return InternalStorageScanBundle(
            telemetry = telemetry,
            entries = sortedEntries,
            vaultDocuments = vaultDocs
        )
    }

    private fun collectDirectoryEntries(
        dir: File,
        category: InternalSandboxCategory,
        rootDir: File,
        outEntries: MutableList<InternalFileEntry>,
        skipSubdirName: String? = null
    ): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            if (skipSubdirName != null && child.isDirectory && child.name == skipSubdirName) {
                continue
            }
            if (child.isDirectory) {
                total += collectDirectoryEntries(child, category, rootDir, outEntries, skipSubdirName = null)
            } else {
                val len = child.length().coerceAtLeast(0L)
                total += len
                val rel = child.relativeToOrSelf(rootDir).path
                val ext = child.extension.lowercase()
                val deletable = category == InternalSandboxCategory.CACHE_DIR ||
                    category == InternalSandboxCategory.VAULT_DOCUMENTS ||
                    (category == InternalSandboxCategory.FILES_DIR && rel.startsWith(BACKUP_SUBDIR))
                outEntries.add(
                    InternalFileEntry(
                        name = child.name,
                        relativePath = "${category.label}/$rel",
                        absolutePath = child.absolutePath,
                        category = category,
                        sizeBytes = len,
                        lastModifiedMs = child.lastModified(),
                        extension = ext,
                        isPreviewableText = ext in TEXT_EXTENSIONS && len <= 512L * 1024L,
                        isDeletableSafely = deletable
                    )
                )
            }
        }
        return total
    }

    private fun listVaultDocuments(vaultDir: File, filesDir: File): List<VaultDocumentMeta> {
        if (!vaultDir.exists()) return emptyList()
        val files = vaultDir.listFiles()?.filter { it.isFile } ?: return emptyList()
        return files.sortedByDescending { it.lastModified() }.mapNotNull { f ->
            runCatching {
                val bytes = if (f.length() <= 25L * 1024L * 1024L) f.readBytes() else ByteArray(0)
                val sha = if (bytes.isNotEmpty() || f.length() == 0L) {
                    "0x" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                } else "0x<too_large>"
                val keccak = if (bytes.size <= 10 * 1024 * 1024) {
                    "0x" + Hash.sha3(bytes).joinToString("") { "%02x".format(it) }
                } else "0x<too_large>"
                VaultDocumentMeta(
                    fileName = f.name,
                    title = f.nameWithoutExtension.replace('_', ' '),
                    categoryTag = f.extension.uppercase().ifEmpty { "BIN" },
                    relativePath = f.relativeToOrSelf(filesDir).path,
                    sizeBytes = f.length(),
                    sha256Hex = sha,
                    keccak256Hex = keccak,
                    createdAtMs = f.lastModified()
                )
            }.getOrNull()
        }
    }

    fun writeVaultTextFile(
        context: Context,
        title: String,
        extension: String,
        content: String
    ): Result<VaultDocumentMeta> = runCatching {
        require(content.isNotBlank()) { "Document content cannot be empty." }
        val vaultDir = File(context.filesDir, VAULT_SUBDIR).apply { mkdirs() }
        val safeName = InternalStorageToolsEngine.sanitizeVaultFileName(title, extension)
        val outFile = File(vaultDir, safeName)
        require(outFile.canonicalPath.startsWith(vaultDir.canonicalPath)) {
            "Unsafe path outside app vault."
        }
        val bytes = content.toByteArray(Charsets.UTF_8)
        outFile.writeBytes(bytes)

        val sha = "0x" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val keccak = "0x" + Hash.sha3(bytes).joinToString("") { "%02x".format(it) }
        VaultDocumentMeta(
            fileName = outFile.name,
            title = title.trim().ifEmpty { outFile.nameWithoutExtension },
            categoryTag = outFile.extension.uppercase().ifEmpty { "TXT" },
            relativePath = outFile.relativeToOrSelf(context.filesDir).path,
            sizeBytes = outFile.length(),
            sha256Hex = sha,
            keccak256Hex = keccak,
            createdAtMs = outFile.lastModified()
        )
    }

    fun importDocumentIntoAppVault(context: Context, sourceUri: Uri): Result<VaultDocumentMeta> = runCatching {
        val resolver = context.contentResolver
        val displayName = resolver.query(sourceUri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        } ?: "imported_asset.bin"

        val ext = displayName.substringAfterLast('.', "bin")
        val base = displayName.substringBeforeLast('.', displayName)
        val safeName = InternalStorageToolsEngine.sanitizeVaultFileName(base, ext)

        val vaultDir = File(context.filesDir, VAULT_SUBDIR).apply { mkdirs() }
        val destFile = File(vaultDir, safeName)
        require(destFile.canonicalPath.startsWith(vaultDir.canonicalPath)) {
            "Unsafe destination path."
        }

        val sha = MessageDigest.getInstance("SHA-256")
        val keccakAccumulator = java.io.ByteArrayOutputStream()
        var totalBytes = 0L
        resolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    require(totalBytes + read <= 50L * 1024L * 1024L) {
                        "Imported file exceeds 50 MB app-private vault limit."
                    }
                    out.write(buf, 0, read)
                    sha.update(buf, 0, read)
                    if (totalBytes + read <= 10L * 1024L * 1024L) {
                        keccakAccumulator.write(buf, 0, read)
                    }
                    totalBytes += read
                }
            }
        } ?: error("Unable to open selected document stream.")

        val shaHex = "0x" + sha.digest().joinToString("") { "%02x".format(it) }
        val keccakHex = if (totalBytes <= 10L * 1024L * 1024L) {
            "0x" + Hash.sha3(keccakAccumulator.toByteArray()).joinToString("") { "%02x".format(it) }
        } else "0x<gt_10mb>"

        VaultDocumentMeta(
            fileName = destFile.name,
            title = displayName,
            categoryTag = destFile.extension.uppercase().ifEmpty { "BIN" },
            relativePath = destFile.relativeToOrSelf(context.filesDir).path,
            sizeBytes = destFile.length(),
            sha256Hex = shaHex,
            keccak256Hex = keccakHex,
            createdAtMs = destFile.lastModified()
        )
    }

    fun readSandboxTextPreview(context: Context, entry: InternalFileEntry): Result<String> = runCatching {
        val target = File(entry.absolutePath)
        val dataRoot = File(context.applicationInfo.dataDir).canonicalPath
        require(target.canonicalPath.startsWith(dataRoot)) {
            "Access denied outside app internal sandbox."
        }
        require(target.exists() && target.isFile) { "File no longer exists." }
        require(target.length() <= 512L * 1024L) { "Preview limited to 512 KB text/JSON files." }
        target.readText(Charsets.UTF_8)
    }

    fun deleteSafeSandboxFile(context: Context, entry: InternalFileEntry): Result<Boolean> = runCatching {
        require(entry.isDeletableSafely) {
            "Protected system/database file cannot be deleted directly."
        }
        val target = File(entry.absolutePath)
        val cacheCanon = context.cacheDir.canonicalPath
        val vaultCanon = File(context.filesDir, VAULT_SUBDIR).canonicalPath
        val backupCanon = File(context.filesDir, BACKUP_SUBDIR).canonicalPath
        val targetCanon = target.canonicalPath
        require(
            targetCanon.startsWith(cacheCanon) ||
                targetCanon.startsWith(vaultCanon) ||
                targetCanon.startsWith(backupCanon)
        ) {
            "Deletion restricted strictly to cache, vault, or backup folders."
        }
        target.delete()
    }

    fun clearAppCacheSafe(context: Context): CacheCleanSummary {
        var filesRemoved = 0
        var bytesReclaimed = 0L

        fun purge(file: File, deleteRoot: Boolean) {
            if (!file.exists()) return
            if (file.isDirectory) {
                file.listFiles()?.forEach { child -> purge(child, deleteRoot = true) }
                if (deleteRoot) file.delete()
            } else {
                val len = file.length().coerceAtLeast(0L)
                if (file.delete()) {
                    filesRemoved++
                    bytesReclaimed += len
                }
            }
        }

        purge(context.cacheDir, deleteRoot = false)
        return CacheCleanSummary(filesRemoved = filesRemoved, bytesReclaimed = bytesReclaimed)
    }

    fun saveBackupFileLocally(context: Context, jsonPayload: String): Result<File> = runCatching {
        val backupDir = File(context.filesDir, BACKUP_SUBDIR).apply { mkdirs() }
        val fileName = "anika_room_backup_${System.currentTimeMillis()}.json"
        val out = File(backupDir, fileName)
        out.writeText(jsonPayload, Charsets.UTF_8)
        out
    }
}
