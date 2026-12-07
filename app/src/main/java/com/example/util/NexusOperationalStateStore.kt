package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.AgentHandoffMessage
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine.IpTokenIssuanceRecord
import com.example.domain.AnikaIpLiquidatorConnectorEngine.IpTokenRedemptionRecord
import com.example.domain.ContractDeploymentManifest
import com.example.domain.ContractTemplateType
import com.example.domain.ContractUpgradeTimelock
import com.example.domain.JournalLine
import com.example.domain.JournalSettlementStatus
import com.example.domain.MuseDevTask
import com.example.domain.MuseDevTaskStatus
import com.example.domain.NexusAiAgentIdentity
import com.example.domain.NexusRole
import com.example.domain.NexusSecurityAndAgentEngine
import com.example.domain.PrivilegedAction
import com.example.domain.ScheduledTreasuryPayout
import com.example.domain.UniversalJournalEntry
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.math.BigDecimal
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusOperationalSnapshot(
    val schemaVersion: Int = 1,
    val chainId: Long = AnikaConstants.BASE_CHAIN_ID,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val journalEntries: List<UniversalJournalEntry> = emptyList(),
    val scheduledPayouts: List<ScheduledTreasuryPayout> = emptyList(),
    val deploymentManifests: List<ContractDeploymentManifest> = emptyList(),
    val upgradeTimelocks: List<ContractUpgradeTimelock> = emptyList(),
    val tokenIssuances: List<IpTokenIssuanceRecord> = emptyList(),
    val tokenRedemptions: List<IpTokenRedemptionRecord> = emptyList(),
    val originPermissions: Map<String, DAppOriginPermission> = emptyMap(),
    val aiAgents: List<NexusAiAgentIdentity> = NexusSecurityAndAgentEngine.defaultAgents(),
    val agentHandoffs: List<AgentHandoffMessage> = emptyList(),
    val devTasks: List<MuseDevTask> = emptyList()
)

/**
 * Pure-JVM deterministic Moshi JSON codec with SHA-256 tamper-evident sealing and secret guards.
 * Enables exact round-trip persistence and verified disaster-recovery backup/restore without
 * modifying the Room database schema (preserving version = 10 untouched).
 */
object NexusSnapshotCodec {

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRET_PATTERNS = listOf(
        Regex("(?i)\"(privateKey|private_key|seedPhrase|seed_phrase|mnemonic)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (EC |RSA )?PRIVATE KEY-----")
    )

    fun encodeSealedJson(snapshot: NexusOperationalSnapshot): String {
        val payloadMap = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "chainId" to snapshot.chainId,
            "containsPrivateKeys" to false,
            "savedAtMillis" to snapshot.savedAtMillis,
            "journalEntries" to snapshot.journalEntries.map { je ->
                linkedMapOf(
                    "entryId" to je.entryId,
                    "referenceCode" to je.referenceCode,
                    "description" to je.description,
                    "postedAtMillis" to je.postedAtMillis,
                    "settlementStatus" to je.settlementStatus.name,
                    "onChainTxHash" to je.onChainTxHash,
                    "confirmedBlockNumber" to je.confirmedBlockNumber,
                    "totalDebits" to je.totalDebits.toPlainString(),
                    "totalCredits" to je.totalCredits.toPlainString(),
                    "previousEntryHash" to je.previousEntryHash,
                    "entryHash" to je.entryHash,
                    "lines" to je.lines.map { l ->
                        linkedMapOf(
                            "accountCode" to l.accountCode,
                            "debit" to l.debit.toPlainString(),
                            "credit" to l.credit.toPlainString(),
                            "memo" to l.memo
                        )
                    }
                )
            },
            "scheduledPayouts" to snapshot.scheduledPayouts.map { p ->
                linkedMapOf(
                    "scheduleId" to p.scheduleId,
                    "recipientName" to p.recipientName,
                    "recipientAddress" to p.recipientAddress,
                    "amountEth" to p.amountEth.toPlainString(),
                    "amountUsdReference" to p.amountUsdReference.toPlainString(),
                    "memo" to p.memo,
                    "scheduledForMillis" to p.scheduledForMillis,
                    "autoExecuteAllowed" to false,
                    "explicitlyApproved" to p.explicitlyApproved,
                    "status" to p.status
                )
            },
            "deploymentManifests" to snapshot.deploymentManifests.map { m ->
                linkedMapOf(
                    "manifestId" to m.manifestId,
                    "contractName" to m.contractName,
                    "templateType" to m.templateType.name,
                    "version" to m.version,
                    "chainId" to m.chainId,
                    "sourceSha256" to m.sourceSha256,
                    "deployerWallet" to m.deployerWallet,
                    "securityPassed" to m.securityPassed,
                    "highFindings" to m.highFindings,
                    "userAuthorized" to m.userAuthorized,
                    "status" to m.status,
                    "deployedAddress" to m.deployedAddress,
                    "deploymentTxHash" to m.deploymentTxHash,
                    "createdAtMillis" to m.createdAtMillis
                )
            },
            "upgradeTimelocks" to snapshot.upgradeTimelocks.map { t ->
                linkedMapOf(
                    "operationId" to t.operationId,
                    "contractName" to t.contractName,
                    "targetAddress" to t.targetAddress,
                    "description" to t.description,
                    "queuedAtMillis" to t.queuedAtMillis,
                    "executableAtMillis" to t.executableAtMillis,
                    "executed" to t.executed
                )
            },
            "tokenIssuances" to snapshot.tokenIssuances.map { i ->
                linkedMapOf(
                    "issuanceId" to i.issuanceId,
                    "ipRecordId" to i.ipRecordId,
                    "tokenSymbol" to i.tokenSymbol,
                    "tokenStandard" to i.tokenStandard,
                    "totalSupply" to i.totalSupply.toPlainString(),
                    "backingValuationUsd" to i.backingValuationUsd.toPlainString(),
                    "valuationIsIndependent" to i.valuationIsIndependent,
                    "issuerWallet" to i.issuerWallet,
                    "status" to i.status,
                    "txHash" to i.txHash,
                    "createdAtMillis" to i.createdAtMillis
                )
            },
            "tokenRedemptions" to snapshot.tokenRedemptions.map { r ->
                linkedMapOf(
                    "redemptionId" to r.redemptionId,
                    "issuanceId" to r.issuanceId,
                    "ipRecordId" to r.ipRecordId,
                    "tokensRedeemed" to r.tokensRedeemed.toPlainString(),
                    "redemptionValueUsd" to r.redemptionValueUsd.toPlainString(),
                    "remainingSupply" to r.remainingSupply.toPlainString(),
                    "status" to r.status,
                    "txHash" to r.txHash,
                    "createdAtMillis" to r.createdAtMillis
                )
            },
            "originPermissions" to snapshot.originPermissions.values.map { op ->
                linkedMapOf(
                    "origin" to op.origin,
                    "allowPublicAddress" to op.allowPublicAddress,
                    "allowBaseChainInfo" to op.allowBaseChainInfo,
                    "allowSignaturePrompt" to op.allowSignaturePrompt,
                    "updatedAtMillis" to op.updatedAtMillis
                )
            },
            "aiAgents" to snapshot.aiAgents.map { a ->
                linkedMapOf(
                    "agentId" to a.agentId,
                    "displayName" to a.displayName,
                    "role" to a.role.name,
                    "modelBinding" to a.modelBinding,
                    "permittedTools" to a.permittedTools,
                    "runsCompleted" to a.runsCompleted,
                    "isEnabled" to a.isEnabled
                )
            },
            "agentHandoffs" to snapshot.agentHandoffs.map { h ->
                linkedMapOf(
                    "handoffId" to h.handoffId,
                    "fromAgentId" to h.fromAgentId,
                    "toAgentId" to h.toAgentId,
                    "taskTitle" to h.taskTitle,
                    "payloadSummary" to h.payloadSummary,
                    "requestedAction" to h.requestedAction.name,
                    "requiresFounderApproval" to h.requiresFounderApproval,
                    "status" to h.status,
                    "timestampMillis" to h.timestampMillis,
                    "envelopeHash" to h.envelopeHash
                )
            },
            "devTasks" to snapshot.devTasks.map { d ->
                linkedMapOf(
                    "taskId" to d.taskId,
                    "title" to d.title,
                    "category" to d.category,
                    "requiresFounderApproval" to d.requiresFounderApproval,
                    "status" to d.status.name,
                    "createdAtMillis" to d.createdAtMillis
                )
            }
        )
        val payloadJson = mapAdapter.toJson(payloadMap)
        val sha = sha256Hex(payloadJson)
        val envelope = linkedMapOf<String, Any?>(
            "format" to "anika-nexus-ops-snapshot-v1",
            "payloadSha256" to sha,
            "payloadJson" to payloadJson
        )
        return mapAdapter.toJson(envelope)
    }

    fun decodeAndVerifySealedJson(rawJson: String): Result<NexusOperationalSnapshot> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Recovery snapshot is empty."))
        }
        if (FORBIDDEN_SECRET_PATTERNS.any { it.containsMatchIn(trimmed) }) {
            return Result.failure(SecurityException("Rejected recovery snapshot: forbidden private key or seed phrase material detected."))
        }
        val env = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Corrupted recovery snapshot JSON."))
        val expectedSha = env["payloadSha256"]?.toString()?.trim().orEmpty()
        val payloadJson = env["payloadJson"]?.toString().orEmpty()
        if (expectedSha.isBlank() || payloadJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Recovery snapshot missing payload or integrity seal."))
        }
        val actualSha = sha256Hex(payloadJson)
        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
            return Result.failure(SecurityException("Integrity check failed: snapshot SHA-256 mismatch (possible tampering or corruption)."))
        }
        val root = runCatching { mapAdapter.fromJson(payloadJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed inner snapshot payload."))

        val schema = (root["schemaVersion"] as? Number)?.toInt() ?: 1
        val chainId = (root["chainId"] as? Number)?.toLong() ?: AnikaConstants.BASE_CHAIN_ID
        val savedAt = (root["savedAtMillis"] as? Number)?.toLong() ?: 0L

        val entries = asMapList(root["journalEntries"]).mapNotNull { m ->
            val id = str(m["entryId"]).ifBlank { return@mapNotNull null }
            val status = enumOrDefault(str(m["settlementStatus"]), JournalSettlementStatus.PENDING_UNSETTLED)
            val lines = asMapList(m["lines"]).map { lm ->
                JournalLine(
                    accountCode = str(lm["accountCode"]),
                    debit = dec(lm["debit"]),
                    credit = dec(lm["credit"]),
                    memo = str(lm["memo"])
                )
            }
            UniversalJournalEntry(
                entryId = id,
                referenceCode = str(m["referenceCode"]),
                description = str(m["description"]),
                postedAtMillis = lng(m["postedAtMillis"]),
                settlementStatus = status,
                onChainTxHash = m["onChainTxHash"]?.toString()?.takeIf { it.isNotBlank() },
                confirmedBlockNumber = (m["confirmedBlockNumber"] as? Number)?.toLong(),
                lines = lines,
                totalDebits = dec(m["totalDebits"]),
                totalCredits = dec(m["totalCredits"]),
                previousEntryHash = str(m["previousEntryHash"]),
                entryHash = str(m["entryHash"])
            )
        }

        val payouts = asMapList(root["scheduledPayouts"]).mapNotNull { m ->
            val id = str(m["scheduleId"]).ifBlank { return@mapNotNull null }
            ScheduledTreasuryPayout(
                scheduleId = id,
                recipientName = str(m["recipientName"]),
                recipientAddress = str(m["recipientAddress"]),
                amountEth = dec(m["amountEth"]),
                amountUsdReference = dec(m["amountUsdReference"]),
                memo = str(m["memo"]),
                scheduledForMillis = lng(m["scheduledForMillis"]),
                autoExecuteAllowed = false, // Always re-enforced false on restore
                explicitlyApproved = m["explicitlyApproved"] as? Boolean ?: false,
                status = str(m["status"]).ifBlank { "AWAITING_EXPLICIT_APPROVAL" }
            )
        }

        val manifests = asMapList(root["deploymentManifests"]).mapNotNull { m ->
            val id = str(m["manifestId"]).ifBlank { return@mapNotNull null }
            ContractDeploymentManifest(
                manifestId = id,
                contractName = str(m["contractName"]),
                templateType = enumOrDefault(str(m["templateType"]), ContractTemplateType.ERC20),
                version = str(m["version"]).ifBlank { "1.0.0" },
                chainId = (m["chainId"] as? Number)?.toLong() ?: AnikaConstants.BASE_CHAIN_ID,
                sourceSha256 = str(m["sourceSha256"]),
                deployerWallet = str(m["deployerWallet"]),
                securityPassed = m["securityPassed"] as? Boolean ?: false,
                highFindings = (m["highFindings"] as? Number)?.toInt() ?: 0,
                userAuthorized = m["userAuthorized"] as? Boolean ?: false,
                status = str(m["status"]).ifBlank { "PENDING_DEPLOYMENT" },
                deployedAddress = m["deployedAddress"]?.toString()?.takeIf { it.isNotBlank() },
                deploymentTxHash = m["deploymentTxHash"]?.toString()?.takeIf { it.isNotBlank() },
                createdAtMillis = lng(m["createdAtMillis"])
            )
        }

        val timelocks = asMapList(root["upgradeTimelocks"]).mapNotNull { m ->
            val id = str(m["operationId"]).ifBlank { return@mapNotNull null }
            ContractUpgradeTimelock(
                operationId = id,
                contractName = str(m["contractName"]),
                targetAddress = str(m["targetAddress"]),
                description = str(m["description"]),
                queuedAtMillis = lng(m["queuedAtMillis"]),
                executableAtMillis = lng(m["executableAtMillis"]),
                executed = m["executed"] as? Boolean ?: false
            )
        }

        val issuances = asMapList(root["tokenIssuances"]).mapNotNull { m ->
            val id = str(m["issuanceId"]).ifBlank { return@mapNotNull null }
            IpTokenIssuanceRecord(
                issuanceId = id,
                ipRecordId = str(m["ipRecordId"]),
                tokenSymbol = str(m["tokenSymbol"]),
                tokenStandard = str(m["tokenStandard"]).ifBlank { "ERC-20" },
                totalSupply = dec(m["totalSupply"]),
                backingValuationUsd = dec(m["backingValuationUsd"]),
                valuationIsIndependent = m["valuationIsIndependent"] as? Boolean ?: false,
                issuerWallet = str(m["issuerWallet"]),
                status = str(m["status"]).ifBlank { "PENDING_ONCHAIN_MINT" },
                txHash = m["txHash"]?.toString()?.takeIf { it.isNotBlank() },
                createdAtMillis = lng(m["createdAtMillis"])
            )
        }

        val redemptions = asMapList(root["tokenRedemptions"]).mapNotNull { m ->
            val id = str(m["redemptionId"]).ifBlank { return@mapNotNull null }
            IpTokenRedemptionRecord(
                redemptionId = id,
                issuanceId = str(m["issuanceId"]),
                ipRecordId = str(m["ipRecordId"]),
                tokensRedeemed = dec(m["tokensRedeemed"]),
                redemptionValueUsd = dec(m["redemptionValueUsd"]),
                remainingSupply = dec(m["remainingSupply"]),
                status = str(m["status"]).ifBlank { "PENDING_BURN_RECEIPT" },
                txHash = m["txHash"]?.toString()?.takeIf { it.isNotBlank() },
                createdAtMillis = lng(m["createdAtMillis"])
            )
        }

        val perms = asMapList(root["originPermissions"]).mapNotNull { m ->
            val origin = str(m["origin"]).ifBlank { return@mapNotNull null }
            origin to DAppOriginPermission(
                origin = origin,
                allowPublicAddress = m["allowPublicAddress"] as? Boolean ?: false,
                allowBaseChainInfo = m["allowBaseChainInfo"] as? Boolean ?: true,
                allowSignaturePrompt = m["allowSignaturePrompt"] as? Boolean ?: false,
                updatedAtMillis = lng(m["updatedAtMillis"])
            )
        }.toMap()

        val agents = asMapList(root["aiAgents"]).mapNotNull { m ->
            val id = str(m["agentId"]).ifBlank { return@mapNotNull null }
            val tools = (m["permittedTools"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
            val role = enumOrDefault(str(m["role"]), NexusRole.AI_AGENT_AUDITOR)
            // Always re-run through createAgent so role cap (never FOUNDER_ADMIN) is re-enforced on restore
            NexusSecurityAndAgentEngine.createAgent(
                agentId = id,
                displayName = str(m["displayName"]).ifBlank { id },
                modelBinding = str(m["modelBinding"]).ifBlank { "Gemini" },
                tools = tools,
                role = role
            ).copy(
                runsCompleted = (m["runsCompleted"] as? Number)?.toInt() ?: 0,
                isEnabled = m["isEnabled"] as? Boolean ?: true
            )
        }.ifEmpty { NexusSecurityAndAgentEngine.defaultAgents() }

        val handoffs = asMapList(root["agentHandoffs"]).mapNotNull { m ->
            val id = str(m["handoffId"]).ifBlank { return@mapNotNull null }
            AgentHandoffMessage(
                handoffId = id,
                fromAgentId = str(m["fromAgentId"]),
                toAgentId = str(m["toAgentId"]),
                taskTitle = str(m["taskTitle"]),
                payloadSummary = str(m["payloadSummary"]),
                requestedAction = enumOrDefault(str(m["requestedAction"]), PrivilegedAction.AUDIT_IP_REGISTRY),
                requiresFounderApproval = m["requiresFounderApproval"] as? Boolean ?: false,
                status = str(m["status"]).ifBlank { "AWAITING_FOUNDER_APPROVAL" },
                timestampMillis = lng(m["timestampMillis"]),
                envelopeHash = str(m["envelopeHash"])
            )
        }

        val tasks = asMapList(root["devTasks"]).mapNotNull { m ->
            val id = str(m["taskId"]).ifBlank { return@mapNotNull null }
            MuseDevTask(
                taskId = id,
                title = str(m["title"]),
                category = str(m["category"]).ifBlank { "Ops" },
                requiresFounderApproval = m["requiresFounderApproval"] as? Boolean ?: false,
                status = enumOrDefault(str(m["status"]), MuseDevTaskStatus.OPEN),
                createdAtMillis = lng(m["createdAtMillis"])
            )
        }

        return Result.success(
            NexusOperationalSnapshot(
                schemaVersion = schema,
                chainId = chainId,
                savedAtMillis = savedAt,
                journalEntries = entries,
                scheduledPayouts = payouts,
                deploymentManifests = manifests,
                upgradeTimelocks = timelocks,
                tokenIssuances = issuances,
                tokenRedemptions = redemptions,
                originPermissions = perms,
                aiAgents = agents,
                agentHandoffs = handoffs,
                devTasks = tasks
            )
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString()?.trim().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L
    private fun dec(raw: Any?): BigDecimal =
        raw?.toString()?.trim()?.toBigDecimalOrNull() ?: BigDecimal.ZERO

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM persistent store with atomic temp-file swap
 * for ANIKA Nexus operational records (ledger entries, treasury payouts, contract manifests,
 * token issuances/redemptions, AI agents, origin permissions, and dev tasks).
 */
class NexusOperationalStateStore(private val context: Context) {

    private val stateDir: File
        get() = File(context.filesDir, "anika_ops_state").apply { if (!exists()) mkdirs() }
    private val stateFile: File
        get() = File(stateDir, "ops_snapshot.enc")

    fun save(snapshot: NexusOperationalSnapshot): Result<Unit> = runCatching {
        val sealedJson = NexusSnapshotCodec.encodeSealedJson(snapshot)
        val plainBytes = sealedJson.toByteArray(Charsets.UTF_8)
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plainBytes), Base64.NO_WRAP)
        val tmp = File(stateDir, "ops_snapshot.enc.tmp")
        tmp.writeText("$iv:$ct", Charsets.UTF_8)
        if (!tmp.renameTo(stateFile)) {
            stateFile.writeText("$iv:$ct", Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun load(): Result<NexusOperationalSnapshot?> {
        if (!stateFile.exists()) return Result.success(null)
        return runCatching {
            val raw = stateFile.readText(Charsets.UTF_8).trim()
            val parts = raw.split(":", limit = 2)
            require(parts.size == 2) { "Corrupted encrypted operational state envelope." }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val json = String(cipher.doFinal(ct), Charsets.UTF_8)
            NexusSnapshotCodec.decodeAndVerifySealedJson(json).getOrThrow()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(KEY_ALIAS)) {
            return (ks.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
        }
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "anika_nexus_ops_state_aes_gcm_v1"
    }
}
