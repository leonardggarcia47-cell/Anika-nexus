package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.BuildHistoryRecord
import com.example.domain.CoordinatedBuildTaskRecord
import com.example.domain.CoordinatorTaskStatus
import com.example.domain.KnowledgeAccessScope
import com.example.domain.NexusRole
import com.example.domain.RagKnowledgeDocument
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import com.example.domain.ToolExecutionLogEntry
import com.example.domain.UniversalDevToolCenterEngine
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusToolCenterSnapshot(
    val schemaVersion: Int = 1,
    val contractVersion: String = UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val knowledgeDocs: List<RagKnowledgeDocument> = UniversalDevToolCenterEngine.defaultKnowledgeDocuments(),
    val toolLogs: List<ToolExecutionLogEntry> = emptyList(),
    val coordinatorTasks: List<CoordinatedBuildTaskRecord> = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks(),
    val buildHistory: List<BuildHistoryRecord> = emptyList(),
    val toolkitBackendUrl: String = ""
)

/**
 * Pure-JVM deterministic Moshi JSON codec with SHA-256 tamper-evident sealing and
 * outer + inner payload secret-exclusion checks for the Universal Developer Tool Center.
 * Preserves Room DB version = 10 completely untouched.
 */
object NexusToolCenterCodec {

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRETS = listOf(
        Regex("(?i)\"(privateKey|private_key|seedPhrase|mnemonic|toolkitApiKey|apiKey|apiToken|adminKey)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("AIza[0-9A-Za-z\\-_]{35}"),
        Regex("anika_tk_[A-Za-z0-9_\\-]{16,}")
    )

    fun encodeSealedJson(snapshot: NexusToolCenterSnapshot): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "contractVersion" to snapshot.contractVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "containsSecrets" to false,
            "toolkitBackendUrl" to snapshot.toolkitBackendUrl,
            "knowledgeDocs" to snapshot.knowledgeDocs.map { d ->
                linkedMapOf(
                    "docId" to d.docId,
                    "title" to d.title,
                    "sourceUri" to d.sourceUri,
                    "accessScope" to d.accessScope.name,
                    "content" to d.content,
                    "tags" to d.tags,
                    "contentSha256" to d.contentSha256,
                    "addedBy" to d.addedBy.name,
                    "addedAtMillis" to d.addedAtMillis
                )
            },
            "toolLogs" to snapshot.toolLogs.map { l ->
                linkedMapOf(
                    "logId" to l.logId,
                    "toolName" to l.toolName,
                    "callerBuilder" to l.callerBuilder.name,
                    "callerRole" to l.callerRole.name,
                    "argsJson" to l.argsJson,
                    "status" to l.status.name,
                    "outputSummary" to l.outputSummary,
                    "approvedBy" to l.approvedBy,
                    "timestampMillis" to l.timestampMillis
                )
            },
            "coordinatorTasks" to snapshot.coordinatorTasks.map { t ->
                linkedMapOf(
                    "taskId" to t.taskId,
                    "title" to t.title,
                    "moduleName" to t.moduleName,
                    "assignedBuilder" to t.assignedBuilder.name,
                    "versionTag" to t.versionTag,
                    "status" to t.status.name,
                    "touchedFiles" to t.touchedFiles,
                    "specSummary" to t.specSummary,
                    "contractVersion" to t.contractVersion,
                    "updatedAtMillis" to t.updatedAtMillis
                )
            },
            "buildHistory" to snapshot.buildHistory.map { b ->
                linkedMapOf(
                    "entryId" to b.entryId,
                    "taskId" to b.taskId,
                    "builder" to b.builder.name,
                    "versionTag" to b.versionTag,
                    "changeSummary" to b.changeSummary,
                    "contentSha256" to b.contentSha256,
                    "timestampMillis" to b.timestampMillis
                )
            }
        )
        val innerJson = mapAdapter.toJson(payload)
        val env = linkedMapOf<String, Any?>(
            "format" to "anika-tool-center-v1",
            "payloadSha256" to sha256Hex(innerJson),
            "payloadJson" to innerJson
        )
        return mapAdapter.toJson(env)
    }

    fun decodeAndVerifySealedJson(rawJson: String): Result<NexusToolCenterSnapshot> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Empty tool center snapshot."))
        if (FORBIDDEN_SECRETS.any { it.containsMatchIn(trimmed) }) {
            return Result.failure(SecurityException("Rejected tool center snapshot: forbidden secret/key material detected."))
        }
        val env = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed snapshot envelope JSON."))
        val expectedSha = env["payloadSha256"]?.toString().orEmpty()
        val innerJson = env["payloadJson"]?.toString().orEmpty()
        if (expectedSha.isBlank() || innerJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Snapshot missing payload or SHA-256 seal."))
        }
        if (FORBIDDEN_SECRETS.any { it.containsMatchIn(innerJson) }) {
            return Result.failure(SecurityException("Rejected tool center snapshot: forbidden secret/key material detected inside payload."))
        }
        if (!sha256Hex(innerJson).equals(expectedSha, ignoreCase = true)) {
            return Result.failure(SecurityException("Tool center integrity error: SHA-256 tamper seal mismatch."))
        }
        val root = runCatching { mapAdapter.fromJson(innerJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Corrupted inner snapshot JSON."))

        val docs = mapList(root["knowledgeDocs"]).mapNotNull { m ->
            val id = str(m["docId"]).ifBlank { return@mapNotNull null }
            RagKnowledgeDocument(
                docId = id,
                title = str(m["title"]),
                sourceUri = str(m["sourceUri"]),
                accessScope = enumOr(str(m["accessScope"]), KnowledgeAccessScope.BUILDER),
                content = str(m["content"]),
                tags = (m["tags"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
                contentSha256 = str(m["contentSha256"]),
                addedBy = enumOr(str(m["addedBy"]), SharedBuilderIdentity.FOUNDER_HUMAN),
                addedAtMillis = lng(m["addedAtMillis"])
            )
        }.ifEmpty { UniversalDevToolCenterEngine.defaultKnowledgeDocuments() }

        val logs = mapList(root["toolLogs"]).mapNotNull { m ->
            val id = str(m["logId"]).ifBlank { return@mapNotNull null }
            ToolExecutionLogEntry(
                logId = id,
                toolName = str(m["toolName"]),
                callerBuilder = enumOr(str(m["callerBuilder"]), SharedBuilderIdentity.META_MUSE),
                callerRole = enumOr(str(m["callerRole"]), NexusRole.AI_AGENT_AUDITOR),
                argsJson = str(m["argsJson"]),
                status = enumOr(str(m["status"]), ToolCallStatus.EXECUTED),
                outputSummary = str(m["outputSummary"]),
                approvedBy = m["approvedBy"]?.toString()?.takeIf { it.isNotBlank() },
                timestampMillis = lng(m["timestampMillis"])
            )
        }

        val tasks = mapList(root["coordinatorTasks"]).mapNotNull { m ->
            val id = str(m["taskId"]).ifBlank { return@mapNotNull null }
            CoordinatedBuildTaskRecord(
                taskId = id,
                title = str(m["title"]),
                moduleName = str(m["moduleName"]),
                assignedBuilder = enumOr(str(m["assignedBuilder"]), SharedBuilderIdentity.META_MUSE),
                versionTag = str(m["versionTag"]).ifBlank { "3.0.0" },
                status = enumOr(str(m["status"]), CoordinatorTaskStatus.SPEC_DRAFT),
                touchedFiles = (m["touchedFiles"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
                specSummary = str(m["specSummary"]),
                contractVersion = str(m["contractVersion"]).ifBlank { UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION },
                updatedAtMillis = lng(m["updatedAtMillis"])
            )
        }.ifEmpty { AiCodeAndCoordinatorEngine.defaultCoordinatorTasks() }

        val history = mapList(root["buildHistory"]).mapNotNull { m ->
            val id = str(m["entryId"]).ifBlank { return@mapNotNull null }
            BuildHistoryRecord(
                entryId = id,
                taskId = str(m["taskId"]),
                builder = enumOr(str(m["builder"]), SharedBuilderIdentity.META_MUSE),
                versionTag = str(m["versionTag"]),
                changeSummary = str(m["changeSummary"]),
                contentSha256 = str(m["contentSha256"]),
                timestampMillis = lng(m["timestampMillis"])
            )
        }

        return Result.success(
            NexusToolCenterSnapshot(
                schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1,
                contractVersion = str(root["contractVersion"]).ifBlank { UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION },
                savedAtMillis = lng(root["savedAtMillis"]),
                knowledgeDocs = docs,
                toolLogs = logs,
                coordinatorTasks = tasks,
                buildHistory = history,
                toolkitBackendUrl = str(root["toolkitBackendUrl"])
            )
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM store for the Universal Developer Tool Center.
 * Keeps `toolkit_api_key.enc` strictly separate from the exportable JSON snapshot.
 */
class NexusToolCenterStore(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotFile = File(appContext.filesDir, "nexus_tool_center_v1.enc")
    private val apiKeyFile = File(appContext.filesDir, "toolkit_api_key.enc")

    companion object {
        private const val KEY_ALIAS = "anika_nexus_tool_center_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(snapshot: NexusToolCenterSnapshot): Result<Unit> = runCatching {
        val sealed = NexusToolCenterCodec.encodeSealedJson(snapshot)
        writeEncrypted(snapshotFile, sealed)
    }

    fun load(): Result<NexusToolCenterSnapshot?> = runCatching {
        if (!snapshotFile.exists()) return@runCatching null
        val plain = readEncrypted(snapshotFile)
        NexusToolCenterCodec.decodeAndVerifySealedJson(plain).getOrThrow()
    }

    fun saveApiKey(rawKey: String): Result<Unit> = runCatching {
        val clean = rawKey.trim()
        require(clean.length >= 16) { "API key must be at least 16 characters." }
        writeEncrypted(apiKeyFile, clean)
    }

    fun readApiKeyInternal(): String? = runCatching {
        if (!apiKeyFile.exists()) null else readEncrypted(apiKeyFile).trim().takeIf { it.length >= 16 }
    }.getOrNull()

    fun hasApiKey(): Boolean = apiKeyFile.exists() && apiKeyFile.length() > 16L

    fun clearApiKey() {
        runCatching { if (apiKeyFile.exists()) apiKeyFile.delete() }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun writeEncrypted(target: File, plaintext: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val enc = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + enc.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(enc, 0, combined, 1 + iv.size, enc.size)
        target.writeText(Base64.encodeToString(combined, Base64.NO_WRAP), Charsets.UTF_8)
    }

    private fun readEncrypted(target: File): String {
        val raw = Base64.decode(target.readText(Charsets.UTF_8).trim(), Base64.NO_WRAP)
        val ivLen = raw[0].toInt() and 0xFF
        val iv = raw.copyOfRange(1, 1 + ivLen)
        val enc = raw.copyOfRange(1 + ivLen, raw.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(enc), Charsets.UTF_8)
    }
}
