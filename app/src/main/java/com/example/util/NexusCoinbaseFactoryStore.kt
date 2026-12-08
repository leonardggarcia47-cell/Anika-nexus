package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.CdpAuditEntry
import com.example.domain.CdpContractKind
import com.example.domain.CdpDeploymentRecord
import com.example.domain.CdpDeploymentStatus
import com.example.domain.CdpPaymasterConfig
import com.example.domain.CdpRpcSimulationResponse
import com.example.domain.CdpTargetNetwork
import com.example.domain.CoinbaseContractFactoryEngine
import com.example.domain.DeploymentPipelineStep
import com.example.domain.GasExecutionMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusCoinbaseFactorySnapshot(
    val schemaVersion: Int = 1,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val config: CdpPaymasterConfig = CdpPaymasterConfig(),
    val deployments: List<CdpDeploymentRecord> = emptyList(),
    val auditChain: List<CdpAuditEntry> = emptyList(),
    val rpcLogs: List<CdpRpcSimulationResponse> = emptyList()
)

/**
 * Pure-JVM deterministic Moshi JSON codec with SHA-256 tamper-evident envelope sealing
 * and forbidden secret-exclusion checks for the Coinbase Smart Contract Factory.
 * Preserves Room DB schema version 10 untouched.
 */
object NexusCoinbaseFactoryCodec {

    private const val FORMAT_ID = "anika-cdp-factory-v1"
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRETS = listOf(
        Regex("(?i)\"(cdpApiKey|cdp_api_key|baseScanApiKey|privateKey|private_key|seedPhrase|mnemonic|clientSecret|apiSecret)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("AIza[0-9A-Za-z\\-_]{35}")
    )

    fun encodeSealedJson(snapshot: NexusCoinbaseFactorySnapshot): String {
        val c = snapshot.config
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "containsSecrets" to false,
            "config" to linkedMapOf(
                "cdpProjectId" to c.cdpProjectId,
                "bundlerRpcUrl" to c.bundlerRpcUrl,
                "paymasterRpcUrl" to c.paymasterRpcUrl,
                "smartWalletAddress" to c.smartWalletAddress,
                "entryPointAddress" to c.entryPointAddress,
                "create2FactoryAddress" to c.create2FactoryAddress,
                "sponsorshipBudgetUsd" to c.sponsorshipBudgetUsd,
                "spentBySponsorUsd" to c.spentBySponsorUsd,
                "perTxMaxSponsorGasUsd" to c.perTxMaxSponsorGasUsd,
                "autoFallbackToUserPays" to c.autoFallbackToUserPays,
                "emergencyPauseActive" to c.emergencyPauseActive,
                "allowlistedKinds" to c.allowlistedKinds.map { it.name },
                "updatedAtMillis" to c.updatedAtMillis
            ),
            "deployments" to snapshot.deployments.map { d ->
                linkedMapOf(
                    "deploymentId" to d.deploymentId,
                    "contractName" to d.contractName,
                    "contractSymbol" to d.contractSymbol,
                    "contractKind" to d.contractKind.name,
                    "version" to d.version,
                    "network" to d.network.name,
                    "sourceCode" to d.sourceCode,
                    "sourceSha256" to d.sourceSha256,
                    "abiPreviewJson" to d.abiPreviewJson,
                    "initCodeSha256" to d.initCodeSha256,
                    "create2SaltHex" to d.create2SaltHex,
                    "predictedAddress" to d.predictedAddress,
                    "deployedAddress" to d.deployedAddress,
                    "txHash" to d.txHash,
                    "userOpHash" to d.userOpHash,
                    "ownerWallet" to d.ownerWallet,
                    "smartWalletAddress" to d.smartWalletAddress,
                    "royaltyBps" to d.royaltyBps,
                    "gasMode" to d.gasMode.name,
                    "userGasExpenseUsd" to d.userGasExpenseUsd,
                    "sponsorGasExpenseUsd" to d.sponsorGasExpenseUsd,
                    "founderApproved" to d.founderApproved,
                    "mfaVerified" to d.mfaVerified,
                    "walletSignatureRef" to d.walletSignatureRef,
                    "baseScanVerified" to d.baseScanVerified,
                    "baseScanGuid" to d.baseScanGuid,
                    "linkedDigitalIdentityId" to d.linkedDigitalIdentityId,
                    "linkedSerialNumber" to d.linkedSerialNumber,
                    "linkedNftTokenId" to d.linkedNftTokenId,
                    "upgradeTimelockUnlockAtMillis" to d.upgradeTimelockUnlockAtMillis,
                    "status" to d.status.name,
                    "simulated" to d.simulated,
                    "createdAtMillis" to d.createdAtMillis,
                    "updatedAtMillis" to d.updatedAtMillis,
                    "pipelineSteps" to d.pipelineSteps.map { s ->
                        linkedMapOf(
                            "stepNumber" to s.stepNumber,
                            "title" to s.title,
                            "completed" to s.completed,
                            "statusNote" to s.statusNote
                        )
                    }
                )
            },
            "auditChain" to snapshot.auditChain.takeLast(120).map { a ->
                linkedMapOf(
                    "entryId" to a.entryId,
                    "action" to a.action,
                    "actor" to a.actor,
                    "detail" to a.detail,
                    "simulated" to a.simulated,
                    "timestampMillis" to a.timestampMillis,
                    "previousHash" to a.previousHash,
                    "entryHash" to a.entryHash
                )
            },
            "rpcLogs" to snapshot.rpcLogs.take(25).map { r ->
                linkedMapOf(
                    "callId" to r.callId,
                    "rpcMethod" to r.rpcMethod,
                    "network" to r.network.name,
                    "simulated" to r.simulated,
                    "banner" to r.banner,
                    "responseJson" to r.responseJson,
                    "responseSha256" to r.responseSha256,
                    "timestampMillis" to r.timestampMillis
                )
            }
        )
        val inner = mapAdapter.toJson(payload)
        requireNoSecrets(inner)
        return mapAdapter.toJson(
            linkedMapOf(
                "format" to FORMAT_ID,
                "payloadSha256" to sha256Hex(inner),
                "payloadJson" to inner
            )
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeAndVerifySealedJson(
        rawJson: String,
        hasSealedCdpKey: Boolean = false,
        hasSealedBaseScanKey: Boolean = false
    ): Result<NexusCoinbaseFactorySnapshot> = runCatching {
        requireNoSecrets(rawJson)
        val env = mapAdapter.fromJson(rawJson.trim())
            ?: throw IllegalArgumentException("Malformed CDP factory snapshot envelope.")
        require(str(env["format"]) == FORMAT_ID) { "Unsupported CDP factory snapshot format." }
        val expected = str(env["payloadSha256"])
        val inner = str(env["payloadJson"])
        require(expected.isNotBlank() && inner.isNotBlank()) { "Incomplete sealed CDP factory envelope." }
        requireNoSecrets(inner)
        require(sha256Hex(inner).equals(expected, ignoreCase = true)) {
            "Tamper check failed: CDP factory snapshot SHA-256 mismatch."
        }
        val root = mapAdapter.fromJson(inner)
            ?: throw IllegalArgumentException("Malformed inner CDP factory payload JSON.")
        val cfg = root["config"] as? Map<String, Any?> ?: emptyMap()
        val allowList = (cfg["allowlistedKinds"] as? List<*>)
            ?.mapNotNull { raw -> runCatching { CdpContractKind.valueOf(raw.toString()) }.getOrNull() }
            ?.toSet()
            ?.ifEmpty { CdpContractKind.entries.toSet() }
            ?: CdpContractKind.entries.toSet()

        NexusCoinbaseFactorySnapshot(
            schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1,
            savedAtMillis = lng(root["savedAtMillis"]),
            config = CdpPaymasterConfig(
                cdpProjectId = str(cfg["cdpProjectId"]),
                bundlerRpcUrl = str(cfg["bundlerRpcUrl"]),
                paymasterRpcUrl = str(cfg["paymasterRpcUrl"]),
                smartWalletAddress = str(cfg["smartWalletAddress"]).ifBlank { com.example.domain.AnikaConstants.FOUNDER_WALLET_ADDRESS },
                entryPointAddress = str(cfg["entryPointAddress"]).ifBlank { CoinbaseContractFactoryEngine.ERC4337_ENTRYPOINT_V07 },
                create2FactoryAddress = str(cfg["create2FactoryAddress"]).ifBlank { CoinbaseContractFactoryEngine.CANONICAL_CREATE2_FACTORY },
                hasSealedCdpApiKey = hasSealedCdpKey,
                hasSealedBaseScanKey = hasSealedBaseScanKey,
                sponsorshipBudgetUsd = (cfg["sponsorshipBudgetUsd"] as? Number)?.toDouble() ?: 250.0,
                spentBySponsorUsd = (cfg["spentBySponsorUsd"] as? Number)?.toDouble() ?: 0.0,
                perTxMaxSponsorGasUsd = (cfg["perTxMaxSponsorGasUsd"] as? Number)?.toDouble() ?: 25.0,
                autoFallbackToUserPays = (cfg["autoFallbackToUserPays"] as? Boolean) ?: false,
                emergencyPauseActive = (cfg["emergencyPauseActive"] as? Boolean) ?: false,
                allowlistedKinds = allowList,
                updatedAtMillis = lng(cfg["updatedAtMillis"])
            ),
            deployments = mapList(root["deployments"]).map { d ->
                CdpDeploymentRecord(
                    deploymentId = str(d["deploymentId"]),
                    contractName = str(d["contractName"]),
                    contractSymbol = str(d["contractSymbol"]),
                    contractKind = enumOr(str(d["contractKind"]), CdpContractKind.CUSTOM_SOLIDITY),
                    version = str(d["version"]).ifBlank { "1.0.0" },
                    network = enumOr(str(d["network"]), CdpTargetNetwork.BASE_SEPOLIA),
                    sourceCode = str(d["sourceCode"]),
                    sourceSha256 = str(d["sourceSha256"]),
                    abiPreviewJson = str(d["abiPreviewJson"]),
                    initCodeSha256 = str(d["initCodeSha256"]),
                    create2SaltHex = str(d["create2SaltHex"]),
                    predictedAddress = str(d["predictedAddress"]),
                    deployedAddress = d["deployedAddress"]?.toString()?.takeIf { it.isNotBlank() },
                    txHash = d["txHash"]?.toString()?.takeIf { it.isNotBlank() },
                    userOpHash = d["userOpHash"]?.toString()?.takeIf { it.isNotBlank() },
                    ownerWallet = str(d["ownerWallet"]),
                    smartWalletAddress = str(d["smartWalletAddress"]),
                    royaltyBps = (d["royaltyBps"] as? Number)?.toInt() ?: 500,
                    gasMode = enumOr(str(d["gasMode"]), GasExecutionMode.SPONSORED_PAYMASTER),
                    userGasExpenseUsd = (d["userGasExpenseUsd"] as? Number)?.toDouble() ?: 0.0,
                    sponsorGasExpenseUsd = (d["sponsorGasExpenseUsd"] as? Number)?.toDouble() ?: 0.0,
                    founderApproved = (d["founderApproved"] as? Boolean) ?: false,
                    mfaVerified = (d["mfaVerified"] as? Boolean) ?: false,
                    walletSignatureRef = str(d["walletSignatureRef"]),
                    baseScanVerified = (d["baseScanVerified"] as? Boolean) ?: false,
                    baseScanGuid = d["baseScanGuid"]?.toString()?.takeIf { it.isNotBlank() },
                    linkedDigitalIdentityId = d["linkedDigitalIdentityId"]?.toString()?.takeIf { it.isNotBlank() },
                    linkedSerialNumber = d["linkedSerialNumber"]?.toString()?.takeIf { it.isNotBlank() },
                    linkedNftTokenId = d["linkedNftTokenId"]?.toString()?.takeIf { it.isNotBlank() },
                    upgradeTimelockUnlockAtMillis = (d["upgradeTimelockUnlockAtMillis"] as? Number)?.toLong(),
                    status = enumOr(str(d["status"]), CdpDeploymentStatus.DRAFT_STAGED),
                    simulated = (d["simulated"] as? Boolean) ?: true,
                    pipelineSteps = mapList(d["pipelineSteps"]).map { s ->
                        DeploymentPipelineStep(
                            stepNumber = (s["stepNumber"] as? Number)?.toInt() ?: 1,
                            title = str(s["title"]),
                            completed = (s["completed"] as? Boolean) ?: false,
                            statusNote = str(s["statusNote"])
                        )
                    },
                    createdAtMillis = lng(d["createdAtMillis"]),
                    updatedAtMillis = lng(d["updatedAtMillis"])
                )
            },
            auditChain = mapList(root["auditChain"]).map { a ->
                CdpAuditEntry(
                    entryId = str(a["entryId"]),
                    action = str(a["action"]),
                    actor = str(a["actor"]),
                    detail = str(a["detail"]),
                    simulated = (a["simulated"] as? Boolean) ?: true,
                    timestampMillis = lng(a["timestampMillis"]),
                    previousHash = str(a["previousHash"]),
                    entryHash = str(a["entryHash"])
                )
            },
            rpcLogs = mapList(root["rpcLogs"]).map { r ->
                CdpRpcSimulationResponse(
                    callId = str(r["callId"]),
                    rpcMethod = str(r["rpcMethod"]),
                    network = enumOr(str(r["network"]), CdpTargetNetwork.BASE_SEPOLIA),
                    simulated = (r["simulated"] as? Boolean) ?: true,
                    banner = str(r["banner"]),
                    responseJson = str(r["responseJson"]),
                    responseSha256 = str(r["responseSha256"]),
                    timestampMillis = lng(r["timestampMillis"])
                )
            }
        )
    }

    private fun requireNoSecrets(text: String) {
        if (FORBIDDEN_SECRETS.any { it.containsMatchIn(text) }) {
            throw SecurityException("Refused to encode/decode CDP factory snapshot containing forbidden secret material.")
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
 * Hardware-backed Android Keystore AES-256-GCM store for Coinbase Smart Contract Factory.
 * Isolates `cdp_api_key.enc` and `basescan_api_key.enc` outside JSON snapshots.
 */
class NexusCoinbaseFactoryStore(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotFile = File(appContext.filesDir, "nexus_cdp_factory_v1.enc")
    private val cdpApiKeyFile = File(appContext.filesDir, "cdp_api_key.enc")
    private val baseScanKeyFile = File(appContext.filesDir, "basescan_api_key.enc")

    companion object {
        private const val KEY_ALIAS = "anika_nexus_cdp_factory_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(snapshot: NexusCoinbaseFactorySnapshot): Result<Unit> = runCatching {
        writeEncrypted(snapshotFile, NexusCoinbaseFactoryCodec.encodeSealedJson(snapshot))
    }

    fun load(): Result<NexusCoinbaseFactorySnapshot?> = runCatching {
        val hasCdp = hasCdpApiKey()
        val hasScan = hasBaseScanApiKey()
        if (!snapshotFile.exists()) return@runCatching null
        NexusCoinbaseFactoryCodec.decodeAndVerifySealedJson(
            readEncrypted(snapshotFile),
            hasSealedCdpKey = hasCdp,
            hasSealedBaseScanKey = hasScan
        ).getOrThrow()
    }

    fun saveCdpApiKey(rawKey: String): Result<Unit> = runCatching {
        val clean = rawKey.trim()
        require(clean.length >= 16) { "CDP API key must be at least 16 characters." }
        writeEncrypted(cdpApiKeyFile, clean)
    }

    fun readCdpApiKeyInternal(): String? = runCatching {
        if (!cdpApiKeyFile.exists()) null else readEncrypted(cdpApiKeyFile).trim().takeIf { it.length >= 16 }
    }.getOrNull()

    fun hasCdpApiKey(): Boolean = cdpApiKeyFile.exists() && cdpApiKeyFile.length() > 16L
    fun clearCdpApiKey() { runCatching { if (cdpApiKeyFile.exists()) cdpApiKeyFile.delete() } }

    fun saveBaseScanApiKey(rawKey: String): Result<Unit> = runCatching {
        val clean = rawKey.trim()
        require(clean.length >= 12) { "BaseScan API key must be at least 12 characters." }
        writeEncrypted(baseScanKeyFile, clean)
    }

    fun hasBaseScanApiKey(): Boolean = baseScanKeyFile.exists() && baseScanKeyFile.length() > 12L
    fun clearBaseScanApiKey() { runCatching { if (baseScanKeyFile.exists()) baseScanKeyFile.delete() } }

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
