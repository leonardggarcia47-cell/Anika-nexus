package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.AssetLicensingRights
import com.example.domain.AssetPhotoRef
import com.example.domain.AssetRightScope
import com.example.domain.GemologicalAuthReport
import com.example.domain.LinkedNftRepresentation
import com.example.domain.NftLinkStatus
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PhysicalIdentitySpec
import com.example.domain.PortfolioAssetClass
import com.example.domain.ProvenanceChainEntry
import com.example.domain.SpecimenVerificationStatus
import com.example.domain.UniversalPortfolioAsset
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusAssetPortfolioSnapshot(
    val schemaVersion: Int = 1,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val assets: List<UniversalPortfolioAsset> = emptyList()
)

/**
 * Pure-JVM Moshi JSON codec with SHA-256 tamper-evident envelope sealing and
 * secret-exclusion checks for the Universal Asset Portfolio & Ocean Asset Forge.
 * Preserves Room DB version = 10 completely untouched.
 */
object NexusAssetPortfolioCodec {

    private const val FORMAT_ID = "anika-asset-portfolio-v1"
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRETS = listOf(
        Regex("(?i)\"(privateKey|private_key|seedPhrase|mnemonic|toolkitApiKey|apiKey|apiToken|adminKey)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("AIza[0-9A-Za-z\\-_]{35}"),
        Regex("anika_tk_[A-Za-z0-9_\\-]{16,}")
    )

    fun encodeSealedJson(snapshot: NexusAssetPortfolioSnapshot): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "containsSecrets" to false,
            "assets" to snapshot.assets.map { encodeAsset(it) }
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

    fun decodeAndVerifySealedJson(rawJson: String): Result<NexusAssetPortfolioSnapshot> = runCatching {
        requireNoSecrets(rawJson)
        val env = mapAdapter.fromJson(rawJson.trim())
            ?: throw IllegalArgumentException("Malformed portfolio snapshot JSON envelope.")
        val format = str(env["format"])
        require(format == FORMAT_ID) { "Unsupported portfolio snapshot format '$format'." }
        val expectedHash = str(env["payloadSha256"])
        val innerJson = str(env["payloadJson"])
        require(expectedHash.isNotBlank() && innerJson.isNotBlank()) { "Incomplete sealed portfolio envelope." }
        requireNoSecrets(innerJson)
        val actualHash = sha256Hex(innerJson)
        require(actualHash.equals(expectedHash, ignoreCase = true)) {
            "Tamper check failed: portfolio snapshot SHA-256 mismatch."
        }
        val root = mapAdapter.fromJson(innerJson)
            ?: throw IllegalArgumentException("Malformed inner portfolio payload JSON.")
        NexusAssetPortfolioSnapshot(
            schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1,
            savedAtMillis = lng(root["savedAtMillis"]),
            assets = mapList(root["assets"]).map { decodeAsset(it) }
        )
    }

    private fun encodeAsset(a: UniversalPortfolioAsset): Map<String, Any?> = linkedMapOf(
        "digitalIdentityId" to a.digitalIdentityId,
        "title" to a.title,
        "description" to a.description,
        "assetClass" to a.assetClass.name,
        "identitySpec" to linkedMapOf(
            "serialNumber" to a.identitySpec.serialNumber,
            "speciesOrMaterial" to a.identitySpec.speciesOrMaterial,
            "lengthMm" to a.identitySpec.lengthMm,
            "widthMm" to a.identitySpec.widthMm,
            "heightMm" to a.identitySpec.heightMm,
            "weightGrams" to a.identitySpec.weightGrams,
            "weightCarats" to a.identitySpec.weightCarats,
            "identifyingCharacteristics" to a.identitySpec.identifyingCharacteristics,
            "photoRefs" to a.identitySpec.photoRefs.map { p ->
                linkedMapOf(
                    "uri" to p.uri,
                    "caption" to p.caption,
                    "sha256Digest" to p.sha256Digest,
                    "addedAtMillis" to p.addedAtMillis
                )
            }
        ),
        "identityHashSha256" to a.identityHashSha256,
        "ownerName" to a.ownerName,
        "ownerWallet" to a.ownerWallet,
        "acquisitionHistory" to a.acquisitionHistory,
        "originRegion" to a.originRegion,
        "originComplianceNote" to a.originComplianceNote,
        "custodyLocation" to a.custodyLocation,
        "custodyStatus" to a.custodyStatus,
        "ownerDeclaredValuationUsd" to a.ownerDeclaredValuationUsd,
        "independentAppraisalUsd" to a.independentAppraisalUsd,
        "independentAppraiserName" to a.independentAppraiserName,
        "independentAppraisalDateIso" to a.independentAppraisalDateIso,
        "verificationStatus" to a.verificationStatus.name,
        "gemologicalReports" to a.gemologicalReports.map { r ->
            linkedMapOf(
                "reportId" to r.reportId,
                "labName" to r.labName,
                "reportNumber" to r.reportNumber,
                "examinerName" to r.examinerName,
                "examDateIso" to r.examDateIso,
                "resultSummary" to r.resultSummary,
                "documentHashSha256" to r.documentHashSha256,
                "documentUri" to r.documentUri
            )
        },
        "provenanceChain" to a.provenanceChain.map { e ->
            linkedMapOf(
                "entryId" to e.entryId,
                "eventType" to e.eventType,
                "timestampMillis" to e.timestampMillis,
                "actor" to e.actor,
                "fromOwner" to e.fromOwner,
                "toOwner" to e.toOwner,
                "custodyLocation" to e.custodyLocation,
                "legalAgreementRef" to e.legalAgreementRef,
                "notes" to e.notes,
                "previousHash" to e.previousHash,
                "entryHash" to e.entryHash
            )
        },
        "licensing" to linkedMapOf(
            "reproduction" to a.licensing.reproduction.name,
            "displayExhibition" to a.licensing.displayExhibition.name,
            "commercialUse" to a.licensing.commercialUse.name,
            "intellectualProperty" to a.licensing.intellectualProperty.name,
            "rightsHolderNote" to a.licensing.rightsHolderNote,
            "licenseAgreementRef" to a.licensing.licenseAgreementRef
        ),
        "nftLink" to linkedMapOf(
            "status" to a.nftLink.status.name,
            "contractAddress" to a.nftLink.contractAddress,
            "tokenStandard" to a.nftLink.tokenStandard,
            "tokenId" to a.nftLink.tokenId,
            "chainId" to a.nftLink.chainId,
            "imageUri" to a.nftLink.imageUri,
            "metadataJson" to a.nftLink.metadataJson,
            "metadataSha256" to a.nftLink.metadataSha256,
            "stagedMintFeeWei" to a.nftLink.stagedMintFeeWei,
            "stagedCalldataHex" to a.nftLink.stagedCalldataHex,
            "txHash" to a.nftLink.txHash,
            "linkedHolderWallet" to a.nftLink.linkedHolderWallet,
            "legalAgreementRef" to a.nftLink.legalAgreementRef,
            "legalAgreementAcknowledged" to a.nftLink.legalAgreementAcknowledged,
            "certificateRefs" to a.nftLink.certificateRefs,
            "researchRecordRefs" to a.nftLink.researchRecordRefs,
            "updatedAtMillis" to a.nftLink.updatedAtMillis
        ),
        "sourceType" to a.sourceType,
        "linkedRoomAssetId" to a.linkedRoomAssetId,
        "revisionCount" to a.revisionCount,
        "createdAtMillis" to a.createdAtMillis,
        "updatedAtMillis" to a.updatedAtMillis
    )

    @Suppress("UNCHECKED_CAST")
    private fun decodeAsset(m: Map<String, Any?>): UniversalPortfolioAsset {
        val specMap = m["identitySpec"] as? Map<String, Any?> ?: emptyMap()
        val licMap = m["licensing"] as? Map<String, Any?> ?: emptyMap()
        val nftMap = m["nftLink"] as? Map<String, Any?> ?: emptyMap()
        return UniversalPortfolioAsset(
            digitalIdentityId = str(m["digitalIdentityId"]),
            title = str(m["title"]),
            description = str(m["description"]),
            assetClass = enumOr(str(m["assetClass"]), PortfolioAssetClass.PHYSICAL_ASSET),
            identitySpec = PhysicalIdentitySpec(
                serialNumber = str(specMap["serialNumber"]),
                speciesOrMaterial = str(specMap["speciesOrMaterial"]),
                lengthMm = dblOrNull(specMap["lengthMm"]),
                widthMm = dblOrNull(specMap["widthMm"]),
                heightMm = dblOrNull(specMap["heightMm"]),
                weightGrams = dblOrNull(specMap["weightGrams"]),
                weightCarats = dblOrNull(specMap["weightCarats"]),
                identifyingCharacteristics = str(specMap["identifyingCharacteristics"]),
                photoRefs = mapList(specMap["photoRefs"]).map { p ->
                    AssetPhotoRef(
                        uri = str(p["uri"]),
                        caption = str(p["caption"]),
                        sha256Digest = str(p["sha256Digest"]),
                        addedAtMillis = lng(p["addedAtMillis"])
                    )
                }
            ),
            identityHashSha256 = str(m["identityHashSha256"]),
            ownerName = str(m["ownerName"]),
            ownerWallet = str(m["ownerWallet"]),
            acquisitionHistory = str(m["acquisitionHistory"]),
            originRegion = str(m["originRegion"]),
            originComplianceNote = str(m["originComplianceNote"]),
            custodyLocation = str(m["custodyLocation"]),
            custodyStatus = str(m["custodyStatus"]).ifBlank { "IN_OWNER_CUSTODY" },
            ownerDeclaredValuationUsd = dblOrNull(m["ownerDeclaredValuationUsd"]),
            independentAppraisalUsd = dblOrNull(m["independentAppraisalUsd"]),
            independentAppraiserName = str(m["independentAppraiserName"]),
            independentAppraisalDateIso = str(m["independentAppraisalDateIso"]),
            verificationStatus = enumOr(str(m["verificationStatus"]), SpecimenVerificationStatus.UNVERIFIED),
            gemologicalReports = mapList(m["gemologicalReports"]).map { r ->
                GemologicalAuthReport(
                    reportId = str(r["reportId"]),
                    labName = str(r["labName"]),
                    reportNumber = str(r["reportNumber"]),
                    examinerName = str(r["examinerName"]),
                    examDateIso = str(r["examDateIso"]),
                    resultSummary = str(r["resultSummary"]),
                    documentHashSha256 = str(r["documentHashSha256"]),
                    documentUri = str(r["documentUri"])
                )
            },
            provenanceChain = mapList(m["provenanceChain"]).map { e ->
                ProvenanceChainEntry(
                    entryId = str(e["entryId"]),
                    eventType = str(e["eventType"]),
                    timestampMillis = lng(e["timestampMillis"]),
                    actor = str(e["actor"]),
                    fromOwner = str(e["fromOwner"]),
                    toOwner = str(e["toOwner"]),
                    custodyLocation = str(e["custodyLocation"]),
                    legalAgreementRef = str(e["legalAgreementRef"]),
                    notes = str(e["notes"]),
                    previousHash = str(e["previousHash"]),
                    entryHash = str(e["entryHash"])
                )
            },
            licensing = AssetLicensingRights(
                reproduction = enumOr(str(licMap["reproduction"]), AssetRightScope.RETAINED_BY_CREATOR),
                displayExhibition = enumOr(str(licMap["displayExhibition"]), AssetRightScope.TRANSFERRED_TO_OWNER),
                commercialUse = enumOr(str(licMap["commercialUse"]), AssetRightScope.RESTRICTED_APPROVAL_REQUIRED),
                intellectualProperty = enumOr(str(licMap["intellectualProperty"]), AssetRightScope.RETAINED_BY_CREATOR),
                rightsHolderNote = str(licMap["rightsHolderNote"]),
                licenseAgreementRef = str(licMap["licenseAgreementRef"])
            ),
            nftLink = LinkedNftRepresentation(
                status = enumOr(str(nftMap["status"]), NftLinkStatus.REGISTERED_ID_ONLY),
                contractAddress = str(nftMap["contractAddress"]),
                tokenStandard = str(nftMap["tokenStandard"]).ifBlank { "ERC-721" },
                tokenId = str(nftMap["tokenId"]),
                chainId = (nftMap["chainId"] as? Number)?.toLong() ?: PhysicalAssetForgeEngine.BASE_CHAIN_ID,
                imageUri = str(nftMap["imageUri"]),
                metadataJson = str(nftMap["metadataJson"]),
                metadataSha256 = str(nftMap["metadataSha256"]),
                stagedMintFeeWei = str(nftMap["stagedMintFeeWei"]).ifBlank { "0" },
                stagedCalldataHex = str(nftMap["stagedCalldataHex"]),
                txHash = str(nftMap["txHash"]),
                linkedHolderWallet = str(nftMap["linkedHolderWallet"]),
                legalAgreementRef = str(nftMap["legalAgreementRef"]),
                legalAgreementAcknowledged = (nftMap["legalAgreementAcknowledged"] as? Boolean) ?: false,
                certificateRefs = strList(nftMap["certificateRefs"]),
                researchRecordRefs = strList(nftMap["researchRecordRefs"]),
                updatedAtMillis = lng(nftMap["updatedAtMillis"])
            ),
            sourceType = str(m["sourceType"]).ifBlank { "OCEAN_ASSET_FORGE" },
            linkedRoomAssetId = (m["linkedRoomAssetId"] as? Number)?.toLong(),
            revisionCount = (m["revisionCount"] as? Number)?.toInt() ?: 1,
            createdAtMillis = lng(m["createdAtMillis"]),
            updatedAtMillis = lng(m["updatedAtMillis"])
        )
    }

    private fun requireNoSecrets(text: String) {
        if (FORBIDDEN_SECRETS.any { it.containsMatchIn(text) }) {
            throw SecurityException("Refused to encode/decode portfolio snapshot containing forbidden secret material.")
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun strList(raw: Any?): List<String> =
        (raw as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L
    private fun dblOrNull(raw: Any?): Double? = (raw as? Number)?.toDouble()

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted persistence store
 * for the Universal Asset Portfolio & ANIKA Ocean Asset Forge.
 */
class NexusAssetPortfolioStore(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotFile = File(appContext.filesDir, "nexus_asset_portfolio_v1.enc")

    companion object {
        private const val KEY_ALIAS = "anika_nexus_asset_portfolio_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(snapshot: NexusAssetPortfolioSnapshot): Result<Unit> = runCatching {
        val sealed = NexusAssetPortfolioCodec.encodeSealedJson(snapshot)
        writeEncrypted(snapshotFile, sealed)
    }

    fun load(): Result<NexusAssetPortfolioSnapshot?> = runCatching {
        if (!snapshotFile.exists()) return@runCatching null
        val plain = readEncrypted(snapshotFile)
        NexusAssetPortfolioCodec.decodeAndVerifySealedJson(plain).getOrThrow()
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
