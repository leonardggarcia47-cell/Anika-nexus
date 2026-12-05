package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.PhoneDispatchLogEntity
import com.example.data.local.RpcHealthMetricEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.data.local.VerificationLogEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest
import java.util.Locale

enum class InternalSandboxCategory(val label: String) {
    FILES_DIR("Files"),
    VAULT_DOCUMENTS("Private Vault"),
    CACHE_DIR("Cache"),
    DATABASES_DIR("Databases"),
    NO_BACKUP_DIR("No-Backup"),
    SHARED_PREFS_DIR("Prefs")
}

data class InternalFileEntry(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val category: InternalSandboxCategory,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val isPreviewableText: Boolean,
    val isDeletableSafely: Boolean
)

data class VaultDocumentMeta(
    val fileName: String,
    val title: String,
    val categoryTag: String,
    val relativePath: String,
    val sizeBytes: Long,
    val sha256Hex: String,
    val keccak256Hex: String,
    val createdAtMs: Long
)

data class InternalStorageTelemetry(
    val totalVolumeBytes: Long,
    val availableVolumeBytes: Long,
    val usedVolumeBytes: Long,
    val volumeUsagePercent: Float,
    val filesDirBytes: Long,
    val vaultDirBytes: Long,
    val cacheDirBytes: Long,
    val databasesBytes: Long,
    val noBackupBytes: Long,
    val sharedPrefsBytes: Long,
    val totalAppSandboxBytes: Long,
    val filesCount: Int,
    val cacheCount: Int,
    val databaseCount: Int,
    val vaultItemsCount: Int,
    val sqliteIntegrityStatus: String,
    val sqlitePageSizeBytes: Long,
    val sqlitePageCount: Long,
    val roomTableCounts: Map<String, Int>,
    val scannedAtMs: Long
)

data class RoomBackupAssetRecord(
    val title: String,
    val category: String,
    val valuationUsd: Double,
    val tokenSymbol: String,
    val tokenSupply: Double,
    val tokenUnitPriceUsd: Double,
    val sha256Digest: String,
    val isAnchored: Boolean,
    val anchorTxHash: String?
)

data class RoomBackupSnapshot(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val assetsCount: Int,
    val transactionsCount: Int,
    val verificationLogsCount: Int,
    val rpcMetricsCount: Int,
    val phoneLogsCount: Int,
    val checksumSha256: String,
    val jsonPayload: String,
    val parsedAssets: List<RoomBackupAssetRecord> = emptyList()
)

internal data class BackupAssetDto(
    val id: Long = 0L,
    val title: String = "",
    val category: String = "Intellectual Property",
    val valuationUsd: Double = 0.0,
    val tokenSymbol: String = "",
    val tokenSupply: Double = 0.0,
    val tokenUnitPriceUsd: Double = 0.0,
    val tokenValueUsd: Double = 0.0,
    val sha256Digest: String = "",
    val isAnchored: Boolean = false,
    val anchorTxHash: String? = null,
    val createdAt: Long = 0L
)

internal data class BackupTxDto(
    val id: Long = 0L,
    val txHash: String = "",
    val chainId: Long = 8453L,
    val targetAddress: String = "",
    val status: String = "",
    val note: String = "",
    val createdAt: Long = 0L
)

internal data class BackupLogDto(
    val id: Long = 0L,
    val inputHash: String = "",
    val rpcEndpoint: String = "",
    val isSuccess: Boolean = false,
    val timestamp: Long = 0L
)

internal data class BackupCountsDto(
    val assets: Int = 0,
    val transactions: Int = 0,
    val verificationLogs: Int = 0,
    val rpcMetrics: Int = 0,
    val phoneLogs: Int = 0
)

internal data class BackupPayloadDto(
    val assets: List<BackupAssetDto> = emptyList(),
    val trackedTransactions: List<BackupTxDto> = emptyList(),
    val verificationLogsPreview: List<BackupLogDto> = emptyList(),
    val rpcHealthMetricsCount: Int = 0,
    val phoneDispatchLogsCount: Int = 0
)

internal data class BackupEnvelopeDto(
    val app: String = "Anika Nexus",
    val organization: String = "Garcia Holdings LLC",
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = 0L,
    val checksumSha256: String = "",
    val counts: BackupCountsDto = BackupCountsDto(),
    val payload: BackupPayloadDto = BackupPayloadDto()
)

object InternalStorageToolsEngine {

    const val BACKUP_SCHEMA_VERSION = 1

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val payloadAdapter = moshi.adapter(BackupPayloadDto::class.java)
    private val envelopeAdapter = moshi.adapter(BackupEnvelopeDto::class.java).indent("  ")
    private val envelopeParseAdapter = moshi.adapter(BackupEnvelopeDto::class.java)

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun calculateStoragePercent(usedBytes: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L) return 0f
        return ((usedBytes.coerceAtLeast(0L).toDouble() / totalBytes.toDouble()) * 100.0)
            .toFloat()
            .coerceIn(0f, 100f)
    }

    fun sanitizeVaultFileName(rawName: String, extension: String = "txt"): String {
        val cleanExt = extension.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").ifEmpty { "txt" }
        val base = rawName
            .replace("..", "_")
            .replace("/", "_")
            .replace("\\", "_")
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9._-]+"), "_")
            .trim('_', '.')
            .ifEmpty { "anika_vault_doc" }

        val withoutDupExt = if (base.endsWith(".$cleanExt")) base.dropLast(cleanExt.length + 1) else base
        val bounded = withoutDupExt.take(64).ifEmpty { "anika_vault_doc" }
        return "$bounded.$cleanExt"
    }

    fun filterSandboxEntries(
        entries: List<InternalFileEntry>,
        query: String,
        category: InternalSandboxCategory?
    ): List<InternalFileEntry> {
        val trimmed = query.trim()
        return entries.filter { entry ->
            val catMatch = category == null || entry.category == category
            val queryMatch = trimmed.isEmpty() ||
                entry.name.contains(trimmed, ignoreCase = true) ||
                entry.relativePath.contains(trimmed, ignoreCase = true) ||
                entry.extension.contains(trimmed, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return "0x" + digest.joinToString("") { "%02x".format(it) }
    }

    fun buildRoomBackupSnapshot(
        assets: List<AssetEntity>,
        transactions: List<TrackedTransactionEntity>,
        verificationLogs: List<VerificationLogEntity>,
        rpcMetrics: List<RpcHealthMetricEntity>,
        phoneLogs: List<PhoneDispatchLogEntity>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): RoomBackupSnapshot {
        val assetDtos = assets.map { a ->
            BackupAssetDto(
                id = a.id,
                title = a.title,
                category = a.category,
                valuationUsd = a.valuationUsd,
                tokenSymbol = a.tokenSymbol,
                tokenSupply = a.tokenSupply,
                tokenUnitPriceUsd = a.tokenUnitPriceUsd,
                tokenValueUsd = a.tokenValueUsd,
                sha256Digest = a.sha256Digest,
                isAnchored = a.isAnchored,
                anchorTxHash = a.anchorTxHash,
                createdAt = a.createdAt
            )
        }
        val parsedList = assets.map { a ->
            RoomBackupAssetRecord(
                title = a.title,
                category = a.category,
                valuationUsd = a.valuationUsd,
                tokenSymbol = a.tokenSymbol,
                tokenSupply = a.tokenSupply,
                tokenUnitPriceUsd = a.tokenUnitPriceUsd,
                sha256Digest = a.sha256Digest,
                isAnchored = a.isAnchored,
                anchorTxHash = a.anchorTxHash
            )
        }
        val txDtos = transactions.map { t ->
            BackupTxDto(
                id = t.id,
                txHash = t.txHash,
                chainId = t.chainId,
                targetAddress = t.targetAddress,
                status = t.status,
                note = t.note,
                createdAt = t.createdAt
            )
        }
        val logDtos = verificationLogs.map { l ->
            BackupLogDto(
                id = l.id,
                inputHash = l.inputHash,
                rpcEndpoint = l.rpcEndpoint,
                isSuccess = l.isSuccess,
                timestamp = l.timestamp
            )
        }

        val payloadDto = BackupPayloadDto(
            assets = assetDtos,
            trackedTransactions = txDtos,
            verificationLogsPreview = logDtos,
            rpcHealthMetricsCount = rpcMetrics.size,
            phoneDispatchLogsCount = phoneLogs.size
        )
        val canonicalPayloadJson = payloadAdapter.toJson(payloadDto)
        val checksum = computeSha256Hex(canonicalPayloadJson.toByteArray(Charsets.UTF_8))

        val envelope = BackupEnvelopeDto(
            app = "Anika Nexus",
            organization = "Garcia Holdings LLC",
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtMs = exportedAtMs,
            checksumSha256 = checksum,
            counts = BackupCountsDto(
                assets = assets.size,
                transactions = transactions.size,
                verificationLogs = verificationLogs.size,
                rpcMetrics = rpcMetrics.size,
                phoneLogs = phoneLogs.size
            ),
            payload = payloadDto
        )

        return RoomBackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtMs = exportedAtMs,
            assetsCount = assets.size,
            transactionsCount = transactions.size,
            verificationLogsCount = verificationLogs.size,
            rpcMetricsCount = rpcMetrics.size,
            phoneLogsCount = phoneLogs.size,
            checksumSha256 = checksum,
            jsonPayload = envelopeAdapter.toJson(envelope),
            parsedAssets = parsedList
        )
    }

    fun verifyAndParseBackupJson(rawJson: String): Result<RoomBackupSnapshot> = runCatching {
        require(rawJson.isNotBlank()) { "Backup JSON is empty." }
        val envelope = envelopeParseAdapter.fromJson(rawJson)
            ?: throw IllegalArgumentException("Malformed backup JSON.")
        require(envelope.schemaVersion == BACKUP_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${envelope.schemaVersion}"
        }
        val expectedChecksum = envelope.checksumSha256
        require(expectedChecksum.startsWith("0x") && expectedChecksum.length == 66) {
            "Missing or malformed SHA-256 backup checksum."
        }
        val canonicalPayloadJson = payloadAdapter.toJson(envelope.payload)
        val recomputed = computeSha256Hex(canonicalPayloadJson.toByteArray(Charsets.UTF_8))
        require(recomputed.equals(expectedChecksum, ignoreCase = true)) {
            "Backup integrity check failed: SHA-256 mismatch (expected $expectedChecksum, got $recomputed)."
        }

        val parsedAssets = envelope.payload.assets.map { a ->
            RoomBackupAssetRecord(
                title = a.title,
                category = a.category,
                valuationUsd = a.valuationUsd,
                tokenSymbol = a.tokenSymbol,
                tokenSupply = a.tokenSupply,
                tokenUnitPriceUsd = a.tokenUnitPriceUsd,
                sha256Digest = a.sha256Digest,
                isAnchored = a.isAnchored,
                anchorTxHash = a.anchorTxHash
            )
        }
        RoomBackupSnapshot(
            schemaVersion = envelope.schemaVersion,
            exportedAtMs = envelope.exportedAtMs,
            assetsCount = envelope.counts.assets,
            transactionsCount = envelope.counts.transactions,
            verificationLogsCount = envelope.counts.verificationLogs,
            rpcMetricsCount = envelope.counts.rpcMetrics,
            phoneLogsCount = envelope.counts.phoneLogs,
            checksumSha256 = recomputed,
            jsonPayload = rawJson,
            parsedAssets = parsedAssets
        )
    }
}
