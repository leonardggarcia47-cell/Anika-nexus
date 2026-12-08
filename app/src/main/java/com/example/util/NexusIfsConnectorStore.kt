package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.IfsAssetSyncMapping
import com.example.domain.IfsAuthConfig
import com.example.domain.IfsAuthScheme
import com.example.domain.IfsConnectorEngine
import com.example.domain.IfsEndpointResponse
import com.example.domain.IfsSyncStatus
import com.example.domain.IfsWorkflowRun
import com.example.domain.IfsWorkflowStepResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusIfsConnectorSnapshot(
    val schemaVersion: Int = 1,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val authConfig: IfsAuthConfig = IfsAuthConfig(),
    val assetMappings: List<IfsAssetSyncMapping> = emptyList(),
    val workflowRuns: List<IfsWorkflowRun> = emptyList(),
    val endpointLogs: List<IfsEndpointResponse> = emptyList()
)

/**
 * Pure-JVM deterministic Moshi JSON codec with SHA-256 tamper-evident sealing and
 * forbidden secret-exclusion checks for the provider-independent IFS Connector.
 * Client secrets are NEVER written into this snapshot (kept in a separate Keystore file).
 */
object NexusIfsConnectorCodec {

    private const val FORMAT_ID = "anika-ifs-connector-v1"
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRETS = listOf(
        Regex("(?i)\"(clientSecret|client_secret|privateKey|private_key|seedPhrase|mnemonic|bearerToken|apiKey|password)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("AIza[0-9A-Za-z\\-_]{35}")
    )

    fun encodeSealedJson(snapshot: NexusIfsConnectorSnapshot): String {
        val c = snapshot.authConfig
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "containsSecrets" to false,
            "authConfig" to linkedMapOf(
                "providerId" to c.providerId,
                "providerDisplayName" to c.providerDisplayName,
                "tenantBaseUrl" to c.tenantBaseUrl,
                "tokenEndpointUrl" to c.tokenEndpointUrl,
                "clientId" to c.clientId,
                "oauthScope" to c.oauthScope,
                "environmentTag" to c.environmentTag,
                "authScheme" to c.authScheme.name,
                "mcpEndpointPath" to c.mcpEndpointPath,
                "updatedAtMillis" to c.updatedAtMillis
            ),
            "assetMappings" to snapshot.assetMappings.map { m ->
                linkedMapOf(
                    "mappingId" to m.mappingId,
                    "providerId" to m.providerId,
                    "digitalIdentityId" to m.digitalIdentityId,
                    "serialNumber" to m.serialNumber,
                    "assetTitle" to m.assetTitle,
                    "assetClassLabel" to m.assetClassLabel,
                    "ifsObjectId" to m.ifsObjectId,
                    "identityHashSha256" to m.identityHashSha256,
                    "ownerName" to m.ownerName,
                    "custodyLocation" to m.custodyLocation,
                    "verificationStatusLabel" to m.verificationStatusLabel,
                    "nftStatusLabel" to m.nftStatusLabel,
                    "nftTokenId" to m.nftTokenId,
                    "chainId" to m.chainId,
                    "ownerDeclaredValuationUsd" to m.ownerDeclaredValuationUsd,
                    "independentAppraisalUsd" to m.independentAppraisalUsd,
                    "syncStatus" to m.syncStatus.name,
                    "simulated" to m.simulated,
                    "payloadJson" to m.payloadJson,
                    "payloadSha256" to m.payloadSha256,
                    "syncedAtMillis" to m.syncedAtMillis
                )
            },
            "workflowRuns" to snapshot.workflowRuns.take(25).map { w ->
                linkedMapOf(
                    "runId" to w.runId,
                    "templateCode" to w.templateCode,
                    "templateTitle" to w.templateTitle,
                    "targetDigitalIdentityId" to w.targetDigitalIdentityId,
                    "targetAssetTitle" to w.targetAssetTitle,
                    "simulated" to w.simulated,
                    "liveConnectivityStatus" to w.liveConnectivityStatus,
                    "actor" to w.actor,
                    "chainDigestSha256" to w.chainDigestSha256,
                    "startedAtMillis" to w.startedAtMillis,
                    "steps" to w.steps.map { s ->
                        linkedMapOf(
                            "stepIndex" to s.stepIndex,
                            "title" to s.title,
                            "status" to s.status,
                            "detail" to s.detail,
                            "stepHashSha256" to s.stepHashSha256
                        )
                    }
                )
            },
            "endpointLogs" to snapshot.endpointLogs.take(30).map { r ->
                linkedMapOf(
                    "callId" to r.callId,
                    "endpointId" to r.endpointId,
                    "method" to r.method,
                    "path" to r.path,
                    "protocol" to r.protocol,
                    "httpStatus" to r.httpStatus,
                    "simulated" to r.simulated,
                    "banner" to r.banner,
                    "liveConnectivityStatus" to r.liveConnectivityStatus,
                    "latencyMs" to r.latencyMs,
                    "responseJson" to r.responseJson,
                    "responseSha256" to r.responseSha256,
                    "timestampMillis" to r.timestampMillis
                )
            }
        )
        val innerJson = mapAdapter.toJson(payload)
        requireNoSecrets(innerJson)
        val envelope = linkedMapOf<String, Any?>(
            "format" to FORMAT_ID,
            "payloadSha256" to sha256Hex(innerJson),
            "payloadJson" to innerJson
        )
        return mapAdapter.toJson(envelope)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeAndVerifySealedJson(rawJson: String, hasSealedSecret: Boolean = false): Result<NexusIfsConnectorSnapshot> = runCatching {
        requireNoSecrets(rawJson)
        val env = mapAdapter.fromJson(rawJson.trim())
            ?: throw IllegalArgumentException("Malformed IFS connector snapshot envelope.")
        require(str(env["format"]) == FORMAT_ID) { "Unsupported IFS connector snapshot format." }
        val expected = str(env["payloadSha256"])
        val inner = str(env["payloadJson"])
        require(expected.isNotBlank() && inner.isNotBlank()) { "Incomplete sealed IFS snapshot." }
        requireNoSecrets(inner)
        require(sha256Hex(inner).equals(expected, ignoreCase = true)) {
            "Tamper check failed: IFS connector snapshot SHA-256 mismatch."
        }
        val root = mapAdapter.fromJson(inner)
            ?: throw IllegalArgumentException("Malformed inner IFS snapshot JSON.")
        val cfg = root["authConfig"] as? Map<String, Any?> ?: emptyMap()
        NexusIfsConnectorSnapshot(
            schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1,
            savedAtMillis = lng(root["savedAtMillis"]),
            authConfig = IfsAuthConfig(
                providerId = str(cfg["providerId"]).ifBlank { IfsConnectorEngine.DEFAULT_PROVIDER_ID },
                providerDisplayName = str(cfg["providerDisplayName"]).ifBlank { "IFS Cloud (Provider-Independent Adapter)" },
                tenantBaseUrl = str(cfg["tenantBaseUrl"]),
                tokenEndpointUrl = str(cfg["tokenEndpointUrl"]),
                clientId = str(cfg["clientId"]),
                oauthScope = str(cfg["oauthScope"]).ifBlank { "openid profile offline_access" },
                environmentTag = str(cfg["environmentTag"]).ifBlank { "DEV_SANDBOX" },
                authScheme = enumOr(str(cfg["authScheme"]), IfsAuthScheme.OAUTH2_CLIENT_CREDENTIALS),
                hasSealedClientSecret = hasSealedSecret,
                mcpEndpointPath = str(cfg["mcpEndpointPath"]).ifBlank { "/mcp/v1/jsonrpc" },
                updatedAtMillis = lng(cfg["updatedAtMillis"])
            ),
            assetMappings = mapList(root["assetMappings"]).map { m ->
                IfsAssetSyncMapping(
                    mappingId = str(m["mappingId"]),
                    providerId = str(m["providerId"]).ifBlank { IfsConnectorEngine.DEFAULT_PROVIDER_ID },
                    digitalIdentityId = str(m["digitalIdentityId"]),
                    serialNumber = str(m["serialNumber"]),
                    assetTitle = str(m["assetTitle"]),
                    assetClassLabel = str(m["assetClassLabel"]),
                    ifsObjectId = str(m["ifsObjectId"]),
                    identityHashSha256 = str(m["identityHashSha256"]),
                    ownerName = str(m["ownerName"]),
                    custodyLocation = str(m["custodyLocation"]),
                    verificationStatusLabel = str(m["verificationStatusLabel"]),
                    nftStatusLabel = str(m["nftStatusLabel"]),
                    nftTokenId = str(m["nftTokenId"]),
                    chainId = (m["chainId"] as? Number)?.toLong() ?: 8453L,
                    ownerDeclaredValuationUsd = (m["ownerDeclaredValuationUsd"] as? Number)?.toDouble(),
                    independentAppraisalUsd = (m["independentAppraisalUsd"] as? Number)?.toDouble(),
                    syncStatus = enumOr(str(m["syncStatus"]), IfsSyncStatus.SIMULATED_TEST_SYNCED),
                    simulated = (m["simulated"] as? Boolean) ?: true,
                    payloadJson = str(m["payloadJson"]),
                    payloadSha256 = str(m["payloadSha256"]),
                    syncedAtMillis = lng(m["syncedAtMillis"])
                )
            },
            workflowRuns = mapList(root["workflowRuns"]).map { w ->
                IfsWorkflowRun(
                    runId = str(w["runId"]),
                    templateCode = str(w["templateCode"]),
                    templateTitle = str(w["templateTitle"]),
                    targetDigitalIdentityId = str(w["targetDigitalIdentityId"]),
                    targetAssetTitle = str(w["targetAssetTitle"]),
                    simulated = (w["simulated"] as? Boolean) ?: true,
                    liveConnectivityStatus = str(w["liveConnectivityStatus"]).ifBlank { IfsConnectorEngine.LIVE_STATUS_AWAITING },
                    actor = str(w["actor"]),
                    steps = mapList(w["steps"]).map { s ->
                        IfsWorkflowStepResult(
                            stepIndex = (s["stepIndex"] as? Number)?.toInt() ?: 1,
                            title = str(s["title"]),
                            status = str(s["status"]),
                            detail = str(s["detail"]),
                            stepHashSha256 = str(s["stepHashSha256"])
                        )
                    },
                    chainDigestSha256 = str(w["chainDigestSha256"]),
                    startedAtMillis = lng(w["startedAtMillis"])
                )
            },
            endpointLogs = mapList(root["endpointLogs"]).map { r ->
                IfsEndpointResponse(
                    callId = str(r["callId"]),
                    endpointId = str(r["endpointId"]),
                    method = str(r["method"]),
                    path = str(r["path"]),
                    protocol = str(r["protocol"]),
                    httpStatus = (r["httpStatus"] as? Number)?.toInt() ?: 200,
                    simulated = (r["simulated"] as? Boolean) ?: true,
                    banner = str(r["banner"]),
                    liveConnectivityStatus = str(r["liveConnectivityStatus"]).ifBlank { IfsConnectorEngine.LIVE_STATUS_AWAITING },
                    latencyMs = lng(r["latencyMs"]),
                    responseJson = str(r["responseJson"]),
                    responseSha256 = str(r["responseSha256"]),
                    timestampMillis = lng(r["timestampMillis"])
                )
            }
        )
    }

    private fun requireNoSecrets(text: String) {
        if (FORBIDDEN_SECRETS.any { it.containsMatchIn(text) }) {
            throw SecurityException("Refused to serialize/deserialize IFS snapshot containing forbidden secret material.")
        }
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
 * Android Keystore AES-256-GCM store for the IFS Enterprise Connector.
 * Keeps `ifs_client_secret.enc` strictly separate from the exportable JSON snapshot.
 */
class NexusIfsConnectorStore(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotFile = File(appContext.filesDir, "nexus_ifs_connector_v1.enc")
    private val clientSecretFile = File(appContext.filesDir, "ifs_client_secret.enc")

    companion object {
        private const val KEY_ALIAS = "anika_nexus_ifs_connector_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(snapshot: NexusIfsConnectorSnapshot): Result<Unit> = runCatching {
        val sealed = NexusIfsConnectorCodec.encodeSealedJson(snapshot)
        writeEncrypted(snapshotFile, sealed)
    }

    fun load(): Result<NexusIfsConnectorSnapshot?> = runCatching {
        val hasSecret = hasClientSecret()
        if (!snapshotFile.exists()) return@runCatching null
        val plain = readEncrypted(snapshotFile)
        NexusIfsConnectorCodec.decodeAndVerifySealedJson(plain, hasSealedSecret = hasSecret).getOrThrow()
    }

    fun saveClientSecret(rawSecret: String): Result<Unit> = runCatching {
        val clean = rawSecret.trim()
        require(clean.length >= 12) { "Client secret / token must be at least 12 characters." }
        writeEncrypted(clientSecretFile, clean)
    }

    fun hasClientSecret(): Boolean = clientSecretFile.exists() && clientSecretFile.length() > 16L

    fun clearClientSecret() {
        runCatching { if (clientSecretFile.exists()) clientSecretFile.delete() }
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
