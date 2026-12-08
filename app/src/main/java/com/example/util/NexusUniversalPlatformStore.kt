package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.AgentCollaborationTask
import com.example.domain.AgentDepartment
import com.example.domain.AgentMessageEnvelope
import com.example.domain.CreativeProductionStage
import com.example.domain.DelegationTaskStatus
import com.example.domain.DocumentSignatureEnvelope
import com.example.domain.GatewayConnectionStatus
import com.example.domain.GatewayProtocol
import com.example.domain.GatewayProviderState
import com.example.domain.KnowledgeVerificationTier
import com.example.domain.MarineResearchRecord
import com.example.domain.MemoryScope
import com.example.domain.MotionPictureProject
import com.example.domain.NexusEventType
import com.example.domain.NexusPlatformEvent
import com.example.domain.ReconciledUniversalAsset
import com.example.domain.ReconciliationStatus
import com.example.domain.ResearchDomainCategory
import com.example.domain.SignatureEnvelopeStatus
import com.example.domain.UniversalAssetSource
import com.example.domain.UniversalMemoryRecord
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusUniversalPlatformSnapshot(
    val schemaVersion: Int = 1,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val eventBus: List<NexusPlatformEvent> = emptyList(),
    val tasks: List<AgentCollaborationTask> = emptyList(),
    val messages: List<AgentMessageEnvelope> = emptyList(),
    val memories: List<UniversalMemoryRecord> = emptyList(),
    val providers: List<GatewayProviderState> = emptyList(),
    val importedSheetAssets: List<ReconciledUniversalAsset> = emptyList(),
    val motionPictureProjects: List<MotionPictureProject> = emptyList(),
    val documentEnvelopes: List<DocumentSignatureEnvelope> = emptyList(),
    val marineResearchRecords: List<MarineResearchRecord> = emptyList()
)

/**
 * Pure-JVM deterministic Moshi codec with SHA-256 tamper-evident sealing and
 * forbidden secret-exclusion checks for the unified ANIKA Nexus platform core.
 * Room DB remains strictly locked at schema version 10 for full backwards compatibility.
 */
object NexusUniversalPlatformCodec {

    private const val FORMAT_ID = "anika-universal-platform-v1"
    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRETS = listOf(
        Regex("(?i)\"(apiKey|api_key|clientSecret|privateKey|private_key|seedPhrase|mnemonic|accessToken|refreshToken|bearerToken|smtpPassword)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("\\bsk-(?:proj-|live-|test-)?[A-Za-z0-9_-]{20,}\\b"),
        Regex("\\bsk-ant-[A-Za-z0-9_-]{20,}\\b")
    )

    fun encodeSealedJson(snapshot: NexusUniversalPlatformSnapshot): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "eventBus" to snapshot.eventBus.takeLast(120).map { e ->
                linkedMapOf(
                    "eventId" to e.eventId, "type" to e.type.name, "sourceModule" to e.sourceModule,
                    "actor" to e.actor, "subjectAssetId" to e.subjectAssetId, "summary" to e.summary,
                    "notifiedAgentCount" to e.notifiedAgentCount, "notifiedDepartments" to e.notifiedDepartments,
                    "timestampMillis" to e.timestampMillis, "previousHash" to e.previousHash, "eventHash" to e.eventHash
                )
            },
            "tasks" to snapshot.tasks.take(100).map { t ->
                linkedMapOf(
                    "taskId" to t.taskId, "title" to t.title, "description" to t.description,
                    "fromAgentId" to t.fromAgentId, "toAgentId" to t.toAgentId,
                    "targetDepartment" to t.targetDepartment.name, "linkedUniversalAssetId" to t.linkedUniversalAssetId,
                    "dependsOnTaskId" to t.dependsOnTaskId, "requiresFounderApproval" to t.requiresFounderApproval,
                    "status" to t.status.name, "resultSummary" to t.resultSummary,
                    "createdAtMillis" to t.createdAtMillis, "updatedAtMillis" to t.updatedAtMillis
                )
            },
            "messages" to snapshot.messages.take(100).map { m ->
                linkedMapOf(
                    "messageId" to m.messageId, "fromAgentId" to m.fromAgentId, "toAgentId" to m.toAgentId,
                    "protocol" to m.protocol, "subject" to m.subject, "body" to m.body,
                    "linkedUniversalAssetId" to m.linkedUniversalAssetId,
                    "timestampMillis" to m.timestampMillis, "payloadSha256" to m.payloadSha256
                )
            },
            "memories" to snapshot.memories.take(150).map { m ->
                linkedMapOf(
                    "memoryId" to m.memoryId, "scope" to m.scope.name, "verificationTier" to m.verificationTier.name,
                    "ownerAgentId" to m.ownerAgentId, "title" to m.title, "content" to m.content,
                    "sourceCitation" to m.sourceCitation, "linkedUniversalAssetId" to m.linkedUniversalAssetId,
                    "version" to m.version, "contentSha256" to m.contentSha256, "createdAtMillis" to m.createdAtMillis
                )
            },
            "providers" to snapshot.providers.map { p ->
                linkedMapOf(
                    "providerId" to p.providerId, "displayName" to p.displayName, "category" to p.category,
                    "protocols" to p.protocols.map { it.name }, "endpointUrl" to p.endpointUrl,
                    "authMode" to p.authMode, "isBuiltInLocalOrFirebase" to p.isBuiltInLocalOrFirebase,
                    "hasSealedCredential" to p.hasSealedCredential, "oauthAccountLabel" to p.oauthAccountLabel,
                    "tokenRefreshIntervalMinutes" to p.tokenRefreshIntervalMinutes, "status" to p.status.name,
                    "allowedDepartments" to p.allowedDepartments, "lastHealthCheckAtMillis" to p.lastHealthCheckAtMillis,
                    "lastLatencyMs" to p.lastLatencyMs, "totalRequests" to p.totalRequests,
                    "errorCount" to p.errorCount, "lastErrorMessage" to p.lastErrorMessage, "statusNote" to p.statusNote
                )
            },
            "importedSheetAssets" to snapshot.importedSheetAssets.take(500).map { a ->
                linkedMapOf(
                    "universalAssetId" to a.universalAssetId, "title" to a.title, "category" to a.category,
                    "source" to a.source.name, "sourceAccountLabel" to a.sourceAccountLabel,
                    "sourceRecordRef" to a.sourceRecordRef, "physicalSerialNumber" to a.physicalSerialNumber,
                    "digitalIdentityId" to a.digitalIdentityId, "nftContractAddress" to a.nftContractAddress,
                    "nftTokenId" to a.nftTokenId, "smartContractAddress" to a.smartContractAddress,
                    "chainId" to a.chainId, "ownershipDocRef" to a.ownershipDocRef,
                    "ownerDeclaredValuationUsd" to a.ownerDeclaredValuationUsd,
                    "independentAppraisalUsd" to a.independentAppraisalUsd,
                    "marketObservationUsd" to a.marketObservationUsd,
                    "versionTag" to a.versionTag, "supportingDocCount" to a.supportingDocCount,
                    "verificationNote" to a.verificationNote, "status" to a.status.name,
                    "updatedAtMillis" to a.updatedAtMillis
                )
            },
            "motionPictureProjects" to snapshot.motionPictureProjects.take(80).map { p ->
                linkedMapOf(
                    "projectId" to p.projectId, "title" to p.title, "logline" to p.logline,
                    "stage" to p.stage.name, "linkedMasterTrackId" to p.linkedMasterTrackId,
                    "linkedUniversalAssetId" to p.linkedUniversalAssetId, "linkedNftRef" to p.linkedNftRef,
                    "anikaRole" to p.anikaRole, "leonardRole" to p.leonardRole, "saraRole" to p.saraRole,
                    "museRole" to p.museRole, "geminiRole" to p.geminiRole,
                    "sceneCount" to p.sceneCount, "scriptSha256" to p.scriptSha256, "updatedAtMillis" to p.updatedAtMillis
                )
            },
            "documentEnvelopes" to snapshot.documentEnvelopes.take(100).map { d ->
                linkedMapOf(
                    "envelopeId" to d.envelopeId, "title" to d.title, "documentType" to d.documentType,
                    "recipientName" to d.recipientName, "recipientEmail" to d.recipientEmail,
                    "linkedUniversalAssetId" to d.linkedUniversalAssetId, "documentBodyPreview" to d.documentBodyPreview,
                    "documentSha256" to d.documentSha256, "status" to d.status.name,
                    "signedBy" to d.signedBy, "signatureReceiptSha256" to d.signatureReceiptSha256,
                    "signedAtMillis" to d.signedAtMillis, "emailDraftDispatched" to d.emailDraftDispatched,
                    "createdAtMillis" to d.createdAtMillis, "updatedAtMillis" to d.updatedAtMillis
                )
            },
            "marineResearchRecords" to snapshot.marineResearchRecords.take(120).map { r ->
                linkedMapOf(
                    "recordId" to r.recordId, "category" to r.category.name, "title" to r.title,
                    "summary" to r.summary, "scientificCitation" to r.scientificCitation,
                    "verificationTier" to r.verificationTier.name, "linkedUniversalAssetId" to r.linkedUniversalAssetId,
                    "targetFundingUsd" to r.targetFundingUsd, "deadlineIso" to r.deadlineIso,
                    "statusLabel" to r.statusLabel, "recordSha256" to r.recordSha256, "createdAtMillis" to r.createdAtMillis
                )
            }
        )
        val payloadJson = mapAdapter.toJson(payload)
        requireNoSecrets(payloadJson)
        val envelope = linkedMapOf<String, Any?>(
            "format" to FORMAT_ID,
            "payloadSha256" to sha256Hex(payloadJson),
            "payload" to payloadJson
        )
        return mapAdapter.toJson(envelope)
    }

    fun decodeAndVerifySealedJson(rawJson: String): Result<NexusUniversalPlatformSnapshot> = runCatching {
        requireNoSecrets(rawJson)
        val env = mapAdapter.fromJson(rawJson) ?: error("Invalid JSON envelope")
        require(str(env["format"]) == FORMAT_ID) { "Unsupported snapshot format" }
        val payloadJson = str(env["payload"])
        require(sha256Hex(payloadJson) == str(env["payloadSha256"])) {
            "Tamper check failed: Universal Platform snapshot digest mismatch."
        }
        requireNoSecrets(payloadJson)
        val p = mapAdapter.fromJson(payloadJson) ?: error("Invalid snapshot payload")

        NexusUniversalPlatformSnapshot(
            schemaVersion = (p["schemaVersion"] as? Number)?.toInt() ?: 1,
            savedAtMillis = lng(p["savedAtMillis"]),
            eventBus = mapList(p["eventBus"]).map { e ->
                NexusPlatformEvent(
                    eventId = str(e["eventId"]),
                    type = enumOr(str(e["type"]), NexusEventType.ASSET_MODIFIED),
                    sourceModule = str(e["sourceModule"]),
                    actor = str(e["actor"]),
                    subjectAssetId = e["subjectAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    summary = str(e["summary"]),
                    notifiedAgentCount = (e["notifiedAgentCount"] as? Number)?.toInt() ?: 0,
                    notifiedDepartments = strList(e["notifiedDepartments"]),
                    timestampMillis = lng(e["timestampMillis"]),
                    previousHash = str(e["previousHash"]),
                    eventHash = str(e["eventHash"])
                )
            },
            tasks = mapList(p["tasks"]).map { t ->
                AgentCollaborationTask(
                    taskId = str(t["taskId"]),
                    title = str(t["title"]),
                    description = str(t["description"]),
                    fromAgentId = str(t["fromAgentId"]),
                    toAgentId = str(t["toAgentId"]),
                    targetDepartment = enumOr(str(t["targetDepartment"]), AgentDepartment.EXECUTIVE_INTELLIGENCE),
                    linkedUniversalAssetId = t["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    dependsOnTaskId = t["dependsOnTaskId"]?.toString()?.takeIf { it.isNotBlank() },
                    requiresFounderApproval = t["requiresFounderApproval"] == true,
                    status = enumOr(str(t["status"]), DelegationTaskStatus.QUEUED),
                    resultSummary = str(t["resultSummary"]),
                    createdAtMillis = lng(t["createdAtMillis"]),
                    updatedAtMillis = lng(t["updatedAtMillis"])
                )
            },
            messages = mapList(p["messages"]).map { m ->
                AgentMessageEnvelope(
                    messageId = str(m["messageId"]),
                    fromAgentId = str(m["fromAgentId"]),
                    toAgentId = str(m["toAgentId"]),
                    protocol = str(m["protocol"]).ifBlank { "A2A" },
                    subject = str(m["subject"]),
                    body = str(m["body"]),
                    linkedUniversalAssetId = m["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    timestampMillis = lng(m["timestampMillis"]),
                    payloadSha256 = str(m["payloadSha256"])
                )
            },
            memories = mapList(p["memories"]).map { m ->
                UniversalMemoryRecord(
                    memoryId = str(m["memoryId"]),
                    scope = enumOr(str(m["scope"]), MemoryScope.ORGANIZATION_SHARED),
                    verificationTier = enumOr(str(m["verificationTier"]), KnowledgeVerificationTier.UNVERIFIED_NOTE),
                    ownerAgentId = str(m["ownerAgentId"]),
                    title = str(m["title"]),
                    content = str(m["content"]),
                    sourceCitation = str(m["sourceCitation"]),
                    linkedUniversalAssetId = m["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    version = (m["version"] as? Number)?.toInt() ?: 1,
                    contentSha256 = str(m["contentSha256"]),
                    createdAtMillis = lng(m["createdAtMillis"])
                )
            },
            providers = mapList(p["providers"]).map { pr ->
                GatewayProviderState(
                    providerId = str(pr["providerId"]),
                    displayName = str(pr["displayName"]),
                    category = str(pr["category"]),
                    protocols = strList(pr["protocols"]).mapNotNull { runCatching { GatewayProtocol.valueOf(it) }.getOrNull() },
                    endpointUrl = str(pr["endpointUrl"]),
                    authMode = str(pr["authMode"]),
                    isBuiltInLocalOrFirebase = pr["isBuiltInLocalOrFirebase"] == true,
                    hasSealedCredential = pr["hasSealedCredential"] == true,
                    oauthAccountLabel = str(pr["oauthAccountLabel"]),
                    tokenRefreshIntervalMinutes = (pr["tokenRefreshIntervalMinutes"] as? Number)?.toInt() ?: 60,
                    status = enumOr(str(pr["status"]), GatewayConnectionStatus.AWAITING_CREDENTIALS),
                    allowedDepartments = strList(pr["allowedDepartments"]),
                    lastHealthCheckAtMillis = lng(pr["lastHealthCheckAtMillis"]),
                    lastLatencyMs = (pr["lastLatencyMs"] as? Number)?.toLong(),
                    totalRequests = (pr["totalRequests"] as? Number)?.toInt() ?: 0,
                    errorCount = (pr["errorCount"] as? Number)?.toInt() ?: 0,
                    lastErrorMessage = pr["lastErrorMessage"]?.toString()?.takeIf { it.isNotBlank() },
                    statusNote = str(pr["statusNote"])
                )
            },
            importedSheetAssets = mapList(p["importedSheetAssets"]).map { a ->
                ReconciledUniversalAsset(
                    universalAssetId = str(a["universalAssetId"]),
                    title = str(a["title"]),
                    category = str(a["category"]),
                    source = enumOr(str(a["source"]), UniversalAssetSource.GOOGLE_SHEET_TAB_1),
                    sourceAccountLabel = str(a["sourceAccountLabel"]),
                    sourceRecordRef = str(a["sourceRecordRef"]),
                    physicalSerialNumber = str(a["physicalSerialNumber"]),
                    digitalIdentityId = str(a["digitalIdentityId"]),
                    nftContractAddress = a["nftContractAddress"]?.toString()?.takeIf { it.isNotBlank() },
                    nftTokenId = a["nftTokenId"]?.toString()?.takeIf { it.isNotBlank() },
                    smartContractAddress = a["smartContractAddress"]?.toString()?.takeIf { it.isNotBlank() },
                    chainId = (a["chainId"] as? Number)?.toLong() ?: 8453L,
                    ownershipDocRef = str(a["ownershipDocRef"]),
                    ownerDeclaredValuationUsd = (a["ownerDeclaredValuationUsd"] as? Number)?.toDouble(),
                    independentAppraisalUsd = (a["independentAppraisalUsd"] as? Number)?.toDouble(),
                    marketObservationUsd = (a["marketObservationUsd"] as? Number)?.toDouble(),
                    versionTag = str(a["versionTag"]).ifBlank { "v1" },
                    supportingDocCount = (a["supportingDocCount"] as? Number)?.toInt() ?: 0,
                    verificationNote = str(a["verificationNote"]),
                    status = enumOr(str(a["status"]), ReconciliationStatus.IMPORTED_VERIFIED),
                    updatedAtMillis = lng(a["updatedAtMillis"])
                )
            },
            motionPictureProjects = mapList(p["motionPictureProjects"]).map { mp ->
                MotionPictureProject(
                    projectId = str(mp["projectId"]),
                    title = str(mp["title"]),
                    logline = str(mp["logline"]),
                    stage = enumOr(str(mp["stage"]), CreativeProductionStage.CONCEPT_SCRIPT),
                    linkedMasterTrackId = str(mp["linkedMasterTrackId"]),
                    linkedUniversalAssetId = mp["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    linkedNftRef = str(mp["linkedNftRef"]),
                    anikaRole = str(mp["anikaRole"]),
                    leonardRole = str(mp["leonardRole"]),
                    saraRole = str(mp["saraRole"]),
                    museRole = str(mp["museRole"]),
                    geminiRole = str(mp["geminiRole"]),
                    sceneCount = (mp["sceneCount"] as? Number)?.toInt() ?: 1,
                    scriptSha256 = str(mp["scriptSha256"]),
                    updatedAtMillis = lng(mp["updatedAtMillis"])
                )
            },
            documentEnvelopes = mapList(p["documentEnvelopes"]).map { d ->
                DocumentSignatureEnvelope(
                    envelopeId = str(d["envelopeId"]),
                    title = str(d["title"]),
                    documentType = str(d["documentType"]),
                    recipientName = str(d["recipientName"]),
                    recipientEmail = str(d["recipientEmail"]),
                    linkedUniversalAssetId = d["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    documentBodyPreview = str(d["documentBodyPreview"]),
                    documentSha256 = str(d["documentSha256"]),
                    status = enumOr(str(d["status"]), SignatureEnvelopeStatus.DRAFT),
                    signedBy = d["signedBy"]?.toString()?.takeIf { it.isNotBlank() },
                    signatureReceiptSha256 = d["signatureReceiptSha256"]?.toString()?.takeIf { it.isNotBlank() },
                    signedAtMillis = (d["signedAtMillis"] as? Number)?.toLong(),
                    emailDraftDispatched = d["emailDraftDispatched"] == true,
                    createdAtMillis = lng(d["createdAtMillis"]),
                    updatedAtMillis = lng(d["updatedAtMillis"])
                )
            },
            marineResearchRecords = mapList(p["marineResearchRecords"]).map { r ->
                MarineResearchRecord(
                    recordId = str(r["recordId"]),
                    category = enumOr(str(r["category"]), ResearchDomainCategory.MARINE_CONSERVATION),
                    title = str(r["title"]),
                    summary = str(r["summary"]),
                    scientificCitation = str(r["scientificCitation"]),
                    verificationTier = enumOr(str(r["verificationTier"]), KnowledgeVerificationTier.VERIFIED_RECORD),
                    linkedUniversalAssetId = r["linkedUniversalAssetId"]?.toString()?.takeIf { it.isNotBlank() },
                    targetFundingUsd = (r["targetFundingUsd"] as? Number)?.toDouble(),
                    deadlineIso = str(r["deadlineIso"]),
                    statusLabel = str(r["statusLabel"]).ifBlank { "Active" },
                    recordSha256 = str(r["recordSha256"]),
                    createdAtMillis = lng(r["createdAtMillis"])
                )
            }
        )
    }

    private fun requireNoSecrets(text: String) {
        FORBIDDEN_SECRETS.forEach { rx ->
            if (rx.containsMatchIn(text)) {
                throw SecurityException("Secret-exclusion rule triggered: store API keys in isolated Keystore files, never in JSON snapshots.")
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

    private fun strList(raw: Any?): List<String> =
        (raw as? List<*>)?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } } ?: emptyList()

    private fun str(raw: Any?): String = raw?.toString().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L
    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

class NexusUniversalPlatformStore(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotFile = File(appContext.filesDir, "nexus_universal_platform_v1.enc")
    private val credDir = File(appContext.filesDir, "nexus_gateway_creds").apply { mkdirs() }

    companion object {
        private const val KEY_ALIAS = "anika_nexus_universal_platform_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(snapshot: NexusUniversalPlatformSnapshot): Result<Unit> = runCatching {
        writeEncrypted(snapshotFile, NexusUniversalPlatformCodec.encodeSealedJson(snapshot))
    }

    fun load(): Result<NexusUniversalPlatformSnapshot?> = runCatching {
        if (!snapshotFile.exists() || snapshotFile.length() < 16L) return@runCatching null
        NexusUniversalPlatformCodec.decodeAndVerifySealedJson(readEncrypted(snapshotFile)).getOrThrow()
    }

    fun saveProviderCredential(providerId: String, rawSecret: String): Result<Unit> = runCatching {
        val clean = rawSecret.trim()
        require(clean.length >= 8) { "Provider credential must be at least 8 characters." }
        writeEncrypted(credFile(providerId), clean)
    }

    fun hasProviderCredential(providerId: String): Boolean {
        val f = credFile(providerId)
        return f.exists() && f.length() > 16L
    }

    fun readProviderCredentialInternal(providerId: String): String? = runCatching {
        val f = credFile(providerId)
        if (!f.exists()) null else readEncrypted(f).takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clearProviderCredential(providerId: String) {
        runCatching { credFile(providerId).takeIf { it.exists() }?.delete() }
    }

    private fun credFile(providerId: String): File {
        val safe = providerId.lowercase().replace(Regex("[^a-z0-9_]"), "").ifBlank { "default" }.take(40)
        return File(credDir, "gw_cred_$safe.enc")
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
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
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ciphertext.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ciphertext, 0, packed, 1 + iv.size, ciphertext.size)
        target.writeText(Base64.encodeToString(packed, Base64.NO_WRAP), Charsets.UTF_8)
    }

    private fun readEncrypted(target: File): String {
        val packed = Base64.decode(target.readText(Charsets.UTF_8).trim(), Base64.NO_WRAP)
        val ivLen = packed[0].toInt() and 0xFF
        val iv = packed.copyOfRange(1, 1 + ivLen)
        val ciphertext = packed.copyOfRange(1 + ivLen, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
