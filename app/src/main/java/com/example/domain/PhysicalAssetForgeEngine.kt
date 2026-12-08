package com.example.domain

import com.example.data.local.AssetEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class PortfolioAssetClass(val label: String, val code: String, val isPhysical: Boolean) {
    GIANT_CLAM_PEARL("Giant-Clam Pearl", "PRL", true),
    PHYSICAL_ASSET("Physical Asset", "PHY", true),
    INTELLECTUAL_PROPERTY("Intellectual Property", "IP", false),
    COLLECTIBLE("Collectible", "COL", true),
    RESEARCH_SPECIMEN("Research Specimen", "SPC", true)
}

enum class SpecimenVerificationStatus(val label: String) {
    UNVERIFIED("Unverified"),
    PENDING_EXAM("Pending Exam"),
    LAB_EXAMINED("Lab Examined"),
    EXPERT_VERIFIED("Expert Verified"),
    DISPUTED("Disputed")
}

enum class NftLinkStatus(val label: String) {
    REGISTERED_ID_ONLY("ID Registered"),
    MINT_STAGED("Mint Staged"),
    MINTED_VERIFIED("Minted (1:1 Verified)"),
    TRANSFERRED("Transferred")
}

enum class AssetRightScope(val label: String) {
    RETAINED_BY_CREATOR("Retained by Creator / Seller"),
    TRANSFERRED_TO_OWNER("Transferred to Legal Owner"),
    NON_EXCLUSIVE_LICENSE("Non-Exclusive License"),
    RESTRICTED_APPROVAL_REQUIRED("Restricted (Written Approval)")
}

data class AssetPhotoRef(
    val uri: String,
    val caption: String = "",
    val sha256Digest: String,
    val addedAtMillis: Long
)

data class PhysicalIdentitySpec(
    val serialNumber: String,
    val speciesOrMaterial: String = "",
    val lengthMm: Double? = null,
    val widthMm: Double? = null,
    val heightMm: Double? = null,
    val weightGrams: Double? = null,
    val weightCarats: Double? = null,
    val identifyingCharacteristics: String = "",
    val photoRefs: List<AssetPhotoRef> = emptyList()
)

data class GemologicalAuthReport(
    val reportId: String,
    val labName: String,
    val reportNumber: String,
    val examinerName: String = "",
    val examDateIso: String,
    val resultSummary: String,
    val documentHashSha256: String = "",
    val documentUri: String = ""
)

data class ProvenanceChainEntry(
    val entryId: String,
    val eventType: String,
    val timestampMillis: Long,
    val actor: String,
    val fromOwner: String = "",
    val toOwner: String = "",
    val custodyLocation: String = "",
    val legalAgreementRef: String = "",
    val notes: String = "",
    val previousHash: String,
    val entryHash: String
)

data class AssetLicensingRights(
    val reproduction: AssetRightScope = AssetRightScope.RETAINED_BY_CREATOR,
    val displayExhibition: AssetRightScope = AssetRightScope.TRANSFERRED_TO_OWNER,
    val commercialUse: AssetRightScope = AssetRightScope.RESTRICTED_APPROVAL_REQUIRED,
    val intellectualProperty: AssetRightScope = AssetRightScope.RETAINED_BY_CREATOR,
    val rightsHolderNote: String = "",
    val licenseAgreementRef: String = ""
)

data class LinkedNftRepresentation(
    val status: NftLinkStatus = NftLinkStatus.REGISTERED_ID_ONLY,
    val contractAddress: String = "",
    val tokenStandard: String = "ERC-721",
    val tokenId: String = "",
    val chainId: Long = PhysicalAssetForgeEngine.BASE_CHAIN_ID,
    val imageUri: String = "",
    val metadataJson: String = "",
    val metadataSha256: String = "",
    val stagedMintFeeWei: String = "0",
    val stagedCalldataHex: String = "",
    val txHash: String = "",
    val linkedHolderWallet: String = "",
    val legalAgreementRef: String = "",
    val legalAgreementAcknowledged: Boolean = false,
    val certificateRefs: List<String> = emptyList(),
    val researchRecordRefs: List<String> = emptyList(),
    val updatedAtMillis: Long = 0L
)

data class UniversalPortfolioAsset(
    val digitalIdentityId: String,
    val title: String,
    val description: String,
    val assetClass: PortfolioAssetClass,
    val identitySpec: PhysicalIdentitySpec,
    val identityHashSha256: String,
    // Ownership pillar
    val ownerName: String,
    val ownerWallet: String,
    val acquisitionHistory: String = "",
    // Provenance & Custody pillar
    val originRegion: String = "",
    val originComplianceNote: String = "",
    val custodyLocation: String = "",
    val custodyStatus: String = "IN_OWNER_CUSTODY",
    // Strict valuation separation (owner-declared vs independent appraisal)
    val ownerDeclaredValuationUsd: Double? = null,
    val independentAppraisalUsd: Double? = null,
    val independentAppraiserName: String = "",
    val independentAppraisalDateIso: String = "",
    // Authenticity pillar
    val verificationStatus: SpecimenVerificationStatus = SpecimenVerificationStatus.UNVERIFIED,
    val gemologicalReports: List<GemologicalAuthReport> = emptyList(),
    // SHA-256-chained custody & transfer ledger
    val provenanceChain: List<ProvenanceChainEntry> = emptyList(),
    // Independent licensing pillar
    val licensing: AssetLicensingRights = AssetLicensingRights(),
    // 1:1 linked NFT representation
    val nftLink: LinkedNftRepresentation = LinkedNftRepresentation(),
    // Source linkage
    val sourceType: String = "OCEAN_ASSET_FORGE",
    val linkedRoomAssetId: Long? = null,
    val revisionCount: Int = 1,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class UniversalPortfolioSummary(
    val totalAssets: Int,
    val giantClamPearlCount: Int,
    val physicalCount: Int,
    val ipCount: Int,
    val collectibleCount: Int,
    val researchSpecimenCount: Int,
    val idOnlyCount: Int,
    val mintStagedCount: Int,
    val mintedVerifiedCount: Int,
    val transferredCount: Int,
    val expertVerifiedCount: Int,
    val totalOwnerDeclaredUsd: Double,
    val totalIndependentAppraisalUsd: Double,
    val ownerDeclaredCount: Int,
    val independentAppraisalCount: Int
)

/**
 * ANIKA Ocean Asset Forge — Physical Asset-to-NFT Registration and Transfer Engine.
 *
 * Enforces the strict 1:1:1 model:
 *   One physical giant-clam pearl / specimen / IP record
 *     -> one permanent registered digital identity
 *     -> one ERC-721 NFT representing that asset on Base Mainnet (Chain ID 8453).
 *
 * Valuation separation: owner-declared valuations are kept strictly separate from
 * independent appraisals and gemological estimates.
 *
 * Legal distinction: minting or holding the NFT provides a transferable ownership-record
 * mechanism linked to the registered physical asset, while legal transfer of title comes
 * from the accompanying executed ownership agreement, applicable law, and enforceable
 * transfer process.
 */
object PhysicalAssetForgeEngine {

    const val BASE_CHAIN_ID: Long = 8453L
    const val GRAMS_PER_CARAT: Double = 0.2
    val MAX_PER_TX_WEI: BigInteger = BigInteger("50000000000000000") // 0.05 ETH
    const val DEFAULT_COLLECTION_CONTRACT: String = "0x8453000000000000000000000000000000008453"

    const val LEGAL_EFFECT_DISCLAIMER: String =
        "This NFT represents the linked physical asset and provides a transferable ownership-record mechanism (1 asset : 1 digital identity : 1 ERC-721 token). Legal effect and transfer of title come from the accompanying executed ownership agreement, applicable law, and enforceable custody/transfer process — not solely from minting or transferring a blockchain token."

    private val EVM_ADDRESS_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val TX_HASH_REGEX = Regex("^0x[0-9a-fA-F]{64}$")
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

    fun gramsToCarats(grams: Double): Double =
        ((grams / GRAMS_PER_CARAT) * 100.0).roundToLong() / 100.0

    fun isValidEvmAddress(address: String): Boolean = EVM_ADDRESS_REGEX.matches(address.trim())

    fun isValidTxHash(hash: String): Boolean = TX_HASH_REGEX.matches(hash.trim())

    fun registerAsset(
        existingAssets: List<UniversalPortfolioAsset>,
        title: String,
        description: String,
        assetClass: PortfolioAssetClass,
        serialNumber: String,
        speciesOrMaterial: String = if (assetClass == PortfolioAssetClass.GIANT_CLAM_PEARL) "Tridacna gigas" else "",
        lengthMm: Double? = null,
        widthMm: Double? = null,
        heightMm: Double? = null,
        weightGrams: Double? = null,
        weightCarats: Double? = null,
        identifyingCharacteristics: String = "",
        photoRefs: List<AssetPhotoRef> = emptyList(),
        ownerName: String,
        ownerWallet: String,
        acquisitionHistory: String = "",
        originRegion: String = "",
        originComplianceNote: String = "",
        custodyLocation: String = "",
        custodyStatus: String = "IN_OWNER_CUSTODY",
        ownerDeclaredValuationUsd: Double? = null,
        licensing: AssetLicensingRights = AssetLicensingRights(),
        sourceType: String = "OCEAN_ASSET_FORGE",
        linkedRoomAssetId: Long? = null,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanTitle = title.trim()
        val cleanSerial = serialNumber.trim()
        val cleanOwner = ownerName.trim()
        val cleanWallet = ownerWallet.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Asset title is required."))
        if (cleanSerial.isEmpty()) return Result.failure(IllegalArgumentException("Unique serial number is required for 1:1:1 identity registration."))
        if (cleanOwner.isEmpty()) return Result.failure(IllegalArgumentException("Documented legal owner name is required."))
        if (!isValidEvmAddress(cleanWallet)) return Result.failure(IllegalArgumentException("Valid 0x EVM owner wallet address (42 chars) is required."))
        if (existingAssets.any { it.identitySpec.serialNumber.equals(cleanSerial, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Serial number '$cleanSerial' is already registered. 1:1:1 policy prohibits duplicate serial numbers."))
        }
        if (weightGrams != null && weightGrams < 0.0) return Result.failure(IllegalArgumentException("Weight (grams) cannot be negative."))
        if (ownerDeclaredValuationUsd != null && ownerDeclaredValuationUsd < 0.0) {
            return Result.failure(IllegalArgumentException("Owner-declared valuation cannot be negative."))
        }

        val resolvedCarats = weightCarats ?: weightGrams?.let { gramsToCarats(it) }
        val spec = PhysicalIdentitySpec(
            serialNumber = cleanSerial,
            speciesOrMaterial = speciesOrMaterial.trim(),
            lengthMm = lengthMm,
            widthMm = widthMm,
            heightMm = heightMm,
            weightGrams = weightGrams,
            weightCarats = resolvedCarats,
            identifyingCharacteristics = identifyingCharacteristics.trim(),
            photoRefs = photoRefs
        )

        val year = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = nowMillis }.get(Calendar.YEAR)
        val idSeed = "$cleanSerial|${assetClass.code}|$cleanOwner|$nowMillis"
        val shortHex = sha256Hex(idSeed).take(6).uppercase(Locale.US)
        val digitalId = "ANIKA-OAF-$year-${assetClass.code}-$shortHex"
        val identityHash = computeIdentityHash(digitalId, cleanTitle, description.trim(), assetClass, spec, originRegion.trim())

        val genesis = buildChainEntry(
            entryId = "PRV-${shortHex}-001",
            eventType = "REGISTERED",
            timestampMillis = nowMillis,
            actor = actor.trim().ifBlank { cleanOwner },
            fromOwner = "",
            toOwner = cleanOwner,
            custodyLocation = custodyLocation.trim(),
            legalAgreementRef = "",
            notes = "Registered 1:1:1 digital identity $digitalId for serial $cleanSerial (${assetClass.label}).",
            previousHash = "GENESIS"
        )

        val baseAsset = UniversalPortfolioAsset(
            digitalIdentityId = digitalId,
            title = cleanTitle,
            description = description.trim(),
            assetClass = assetClass,
            identitySpec = spec,
            identityHashSha256 = identityHash,
            ownerName = cleanOwner,
            ownerWallet = cleanWallet,
            acquisitionHistory = acquisitionHistory.trim(),
            originRegion = originRegion.trim(),
            originComplianceNote = originComplianceNote.trim(),
            custodyLocation = custodyLocation.trim(),
            custodyStatus = custodyStatus.trim().ifBlank { "IN_OWNER_CUSTODY" },
            ownerDeclaredValuationUsd = ownerDeclaredValuationUsd,
            verificationStatus = SpecimenVerificationStatus.UNVERIFIED,
            provenanceChain = listOf(genesis),
            licensing = licensing,
            nftLink = LinkedNftRepresentation(
                status = NftLinkStatus.REGISTERED_ID_ONLY,
                chainId = BASE_CHAIN_ID,
                imageUri = photoRefs.firstOrNull()?.uri.orEmpty(),
                linkedHolderWallet = cleanWallet,
                updatedAtMillis = nowMillis
            ),
            sourceType = sourceType,
            linkedRoomAssetId = linkedRoomAssetId,
            revisionCount = 1,
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis
        )
        val metaJson = buildErc721MetadataJson(baseAsset)
        return Result.success(
            baseAsset.copy(
                nftLink = baseAsset.nftLink.copy(
                    metadataJson = metaJson,
                    metadataSha256 = sha256Hex(metaJson)
                )
            )
        )
    }

    fun updateAsset(
        existingAssets: List<UniversalPortfolioAsset>,
        current: UniversalPortfolioAsset,
        title: String = current.title,
        description: String = current.description,
        assetClass: PortfolioAssetClass = current.assetClass,
        serialNumber: String = current.identitySpec.serialNumber,
        speciesOrMaterial: String = current.identitySpec.speciesOrMaterial,
        lengthMm: Double? = current.identitySpec.lengthMm,
        widthMm: Double? = current.identitySpec.widthMm,
        heightMm: Double? = current.identitySpec.heightMm,
        weightGrams: Double? = current.identitySpec.weightGrams,
        weightCarats: Double? = null,
        identifyingCharacteristics: String = current.identitySpec.identifyingCharacteristics,
        originRegion: String = current.originRegion,
        originComplianceNote: String = current.originComplianceNote,
        custodyLocation: String = current.custodyLocation,
        custodyStatus: String = current.custodyStatus,
        acquisitionHistory: String = current.acquisitionHistory,
        ownerDeclaredValuationUsd: Double? = current.ownerDeclaredValuationUsd,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanTitle = title.trim()
        val cleanSerial = serialNumber.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Asset title cannot be blank."))
        if (cleanSerial.isEmpty()) return Result.failure(IllegalArgumentException("Serial number cannot be blank."))
        if (existingAssets.any {
                it.digitalIdentityId != current.digitalIdentityId &&
                    it.identitySpec.serialNumber.equals(cleanSerial, ignoreCase = true)
            }
        ) {
            return Result.failure(IllegalArgumentException("Another asset already uses serial number '$cleanSerial'."))
        }
        val resolvedCarats = when {
            weightCarats != null -> weightCarats
            weightGrams != current.identitySpec.weightGrams -> weightGrams?.let { gramsToCarats(it) }
            else -> current.identitySpec.weightCarats
        }
        val newSpec = current.identitySpec.copy(
            serialNumber = cleanSerial,
            speciesOrMaterial = speciesOrMaterial.trim(),
            lengthMm = lengthMm,
            widthMm = widthMm,
            heightMm = heightMm,
            weightGrams = weightGrams,
            weightCarats = resolvedCarats,
            identifyingCharacteristics = identifyingCharacteristics.trim()
        )
        val newHash = computeIdentityHash(current.digitalIdentityId, cleanTitle, description.trim(), assetClass, newSpec, originRegion.trim())
        val nextRev = current.revisionCount + 1
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "METADATA_UPDATED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = custodyLocation.trim(),
            notes = "Updated record to revision #$nextRev (identityHash=${newHash.take(12)}…)."
        )
        val updated = current.copy(
            title = cleanTitle,
            description = description.trim(),
            assetClass = assetClass,
            identitySpec = newSpec,
            identityHashSha256 = newHash,
            originRegion = originRegion.trim(),
            originComplianceNote = originComplianceNote.trim(),
            custodyLocation = custodyLocation.trim(),
            custodyStatus = custodyStatus.trim().ifBlank { current.custodyStatus },
            acquisitionHistory = acquisitionHistory.trim(),
            ownerDeclaredValuationUsd = ownerDeclaredValuationUsd,
            provenanceChain = current.provenanceChain + entry,
            revisionCount = nextRev,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun attachPhoto(
        current: UniversalPortfolioAsset,
        uri: String,
        caption: String = "",
        rawBytesDigestSha256: String? = null,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanUri = uri.trim()
        if (cleanUri.isEmpty()) return Result.failure(IllegalArgumentException("Photo URI is required."))
        val digest = rawBytesDigestSha256?.takeIf { it.isNotBlank() } ?: sha256Hex("$cleanUri|$caption|$nowMillis")
        val photo = AssetPhotoRef(cleanUri, caption.trim(), digest, nowMillis)
        val newSpec = current.identitySpec.copy(photoRefs = current.identitySpec.photoRefs + photo)
        val newHash = computeIdentityHash(current.digitalIdentityId, current.title, current.description, current.assetClass, newSpec, current.originRegion)
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "PHOTO_ATTACHED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            notes = "Attached photograph (${caption.trim().ifBlank { "specimen view" }}), sha256=${digest.take(12)}…."
        )
        val updated = current.copy(
            identitySpec = newSpec,
            identityHashSha256 = newHash,
            nftLink = current.nftLink.copy(imageUri = current.nftLink.imageUri.ifBlank { cleanUri }),
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun addGemologicalReport(
        current: UniversalPortfolioAsset,
        labName: String,
        reportNumber: String,
        examinerName: String = "",
        examDateIso: String,
        resultSummary: String,
        documentHashSha256: String = "",
        documentUri: String = "",
        newStatus: SpecimenVerificationStatus = SpecimenVerificationStatus.LAB_EXAMINED,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanLab = labName.trim()
        val cleanNum = reportNumber.trim()
        val cleanSummary = resultSummary.trim()
        if (cleanLab.isEmpty() || cleanNum.isEmpty()) {
            return Result.failure(IllegalArgumentException("Laboratory name and report number are required."))
        }
        if (cleanSummary.isEmpty()) {
            return Result.failure(IllegalArgumentException("Examination result summary is required."))
        }
        val reportId = "GEM-${sha256Hex("$cleanLab|$cleanNum|$nowMillis").take(8).uppercase(Locale.US)}"
        val report = GemologicalAuthReport(
            reportId = reportId,
            labName = cleanLab,
            reportNumber = cleanNum,
            examinerName = examinerName.trim(),
            examDateIso = examDateIso.trim().ifBlank { "UNSPECIFIED" },
            resultSummary = cleanSummary,
            documentHashSha256 = documentHashSha256.trim().ifBlank { sha256Hex("$cleanLab|$cleanNum|$cleanSummary") },
            documentUri = documentUri.trim()
        )
        val certRef = "$cleanLab #$cleanNum (${report.examDateIso})"
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "AUTHENTICITY_RECORDED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            notes = "Added $certRef · status -> ${newStatus.label}."
        )
        val updated = current.copy(
            verificationStatus = newStatus,
            gemologicalReports = current.gemologicalReports + report,
            nftLink = current.nftLink.copy(certificateRefs = (current.nftLink.certificateRefs + certRef).distinct()),
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun recordIndependentAppraisal(
        current: UniversalPortfolioAsset,
        appraisedUsd: Double,
        appraiserName: String,
        appraisalDateIso: String,
        notes: String = "",
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        if (appraisedUsd < 0.0) return Result.failure(IllegalArgumentException("Independent appraisal value cannot be negative."))
        val cleanAppraiser = appraiserName.trim()
        if (cleanAppraiser.isEmpty()) return Result.failure(IllegalArgumentException("Independent appraiser or gemologist name is required."))
        val cleanDate = appraisalDateIso.trim().ifBlank { "UNSPECIFIED" }
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "APPRAISAL_RECORDED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            notes = "Recorded independent appraisal $${String.format(Locale.US, "%.2f", appraisedUsd)} by $cleanAppraiser ($cleanDate). Owner-declared basis remains separate. ${notes.trim()}".trim()
        )
        val updated = current.copy(
            independentAppraisalUsd = appraisedUsd,
            independentAppraiserName = cleanAppraiser,
            independentAppraisalDateIso = cleanDate,
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun addProvenanceRecord(
        current: UniversalPortfolioAsset,
        eventType: String,
        custodyLocation: String,
        legalAgreementRef: String = "",
        notes: String,
        researchRecordRef: String = "",
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        if (notes.isBlank()) return Result.failure(IllegalArgumentException("Provenance documentation note is required."))
        val resolvedCustody = custodyLocation.trim().ifBlank { current.custodyLocation }
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = eventType.trim().uppercase(Locale.US).ifBlank { "CUSTODY_DOCUMENTED" },
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = resolvedCustody,
            legalAgreementRef = legalAgreementRef.trim(),
            notes = notes.trim()
        )
        val newResearch = if (researchRecordRef.isNotBlank()) {
            (current.nftLink.researchRecordRefs + researchRecordRef.trim()).distinct()
        } else {
            current.nftLink.researchRecordRefs
        }
        val updated = current.copy(
            custodyLocation = resolvedCustody,
            nftLink = current.nftLink.copy(researchRecordRefs = newResearch),
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun updateLicensingRights(
        current: UniversalPortfolioAsset,
        newRights: AssetLicensingRights,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): UniversalPortfolioAsset {
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "LICENSE_UPDATED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            legalAgreementRef = newRights.licenseAgreementRef.trim(),
            notes = "Updated licensing rights: repro=${newRights.reproduction.name}, display=${newRights.displayExhibition.name}, commercial=${newRights.commercialUse.name}, ip=${newRights.intellectualProperty.name}."
        )
        val updated = current.copy(
            licensing = newRights,
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return refreshMetadata(updated, nowMillis)
    }

    fun buildErc721MetadataJson(asset: UniversalPortfolioAsset): String {
        val s = asset.identitySpec
        val dims = if (s.lengthMm != null || s.widthMm != null || s.heightMm != null) {
            "${s.lengthMm ?: "—"} x ${s.widthMm ?: "—"} x ${s.heightMm ?: "—"} mm"
        } else {
            "Unspecified"
        }
        val attrs = mutableListOf<Map<String, Any?>>(
            linkedMapOf("trait_type" to "Asset Class", "value" to asset.assetClass.label),
            linkedMapOf("trait_type" to "Serial Number", "value" to s.serialNumber),
            linkedMapOf("trait_type" to "Digital Identity ID", "value" to asset.digitalIdentityId),
            linkedMapOf("trait_type" to "Verification Status", "value" to asset.verificationStatus.label),
            linkedMapOf("trait_type" to "Documented Owner", "value" to asset.ownerName),
            linkedMapOf("trait_type" to "Custody Status", "value" to asset.custodyStatus)
        )
        if (s.speciesOrMaterial.isNotBlank()) attrs += linkedMapOf("trait_type" to "Species / Material", "value" to s.speciesOrMaterial)
        if (s.lengthMm != null || s.widthMm != null || s.heightMm != null) attrs += linkedMapOf("trait_type" to "Dimensions (mm)", "value" to dims)
        s.weightGrams?.let { attrs += linkedMapOf("trait_type" to "Weight (g)", "value" to it) }
        s.weightCarats?.let { attrs += linkedMapOf("trait_type" to "Weight (ct)", "value" to it) }
        if (asset.originRegion.isNotBlank()) attrs += linkedMapOf("trait_type" to "Origin", "value" to asset.originRegion)
        if (asset.custodyLocation.isNotBlank()) attrs += linkedMapOf("trait_type" to "Custody Location", "value" to asset.custodyLocation)
        asset.gemologicalReports.lastOrNull()?.let { r ->
            attrs += linkedMapOf("trait_type" to "Latest Gemological Report", "value" to "${r.labName} #${r.reportNumber}")
        }

        val payload = linkedMapOf<String, Any?>(
            "schema" to "anika-ocean-asset-forge-erc721-v1",
            "name" to "${asset.title} [${s.serialNumber}]",
            "description" to asset.description.ifBlank { "${asset.assetClass.label} registered under 1:1:1 ANIKA digital identity ${asset.digitalIdentityId}." },
            "image" to asset.nftLink.imageUri.ifBlank { s.photoRefs.firstOrNull()?.uri.orEmpty() },
            "external_url" to "https://anika.inc/assets/${asset.digitalIdentityId}",
            "legal_notice" to LEGAL_EFFECT_DISCLAIMER,
            "anika_binding" to linkedMapOf(
                "model" to "1_ASSET_1_DIGITAL_IDENTITY_1_NFT",
                "chain_id" to BASE_CHAIN_ID,
                "token_standard" to "ERC-721",
                "digital_identity_id" to asset.digitalIdentityId,
                "serial_number" to s.serialNumber,
                "identity_hash_sha256" to asset.identityHashSha256,
                "documented_owner" to asset.ownerName,
                "owner_wallet" to asset.ownerWallet,
                "legal_agreement_ref" to asset.nftLink.legalAgreementRef,
                "provenance_head_sha256" to (asset.provenanceChain.lastOrNull()?.entryHash ?: "GENESIS"),
                "revision" to asset.revisionCount
            ),
            "valuation_separated" to linkedMapOf(
                "owner_declared_usd" to asset.ownerDeclaredValuationUsd,
                "independent_appraisal_usd" to asset.independentAppraisalUsd,
                "independent_appraiser" to asset.independentAppraiserName.ifBlank { null },
                "independent_appraisal_date" to asset.independentAppraisalDateIso.ifBlank { null },
                "separation_notice" to "Owner-declared values are self-reported and distinct from independent appraisals."
            ),
            "licensing" to linkedMapOf(
                "reproduction" to asset.licensing.reproduction.name,
                "display_exhibition" to asset.licensing.displayExhibition.name,
                "commercial_use" to asset.licensing.commercialUse.name,
                "intellectual_property" to asset.licensing.intellectualProperty.name,
                "license_agreement_ref" to asset.licensing.licenseAgreementRef,
                "rights_holder_note" to asset.licensing.rightsHolderNote
            ),
            "certificates" to asset.nftLink.certificateRefs,
            "research_records" to asset.nftLink.researchRecordRefs,
            "attributes" to attrs
        )
        return mapAdapter.toJson(payload)
    }

    fun stageOneToOneNftMint(
        current: UniversalPortfolioAsset,
        contractAddress: String = DEFAULT_COLLECTION_CONTRACT,
        mintFeeWei: String = "0",
        legalAgreementRef: String,
        legalAgreementAcknowledged: Boolean,
        ownerAuthorized: Boolean,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        if (current.nftLink.status == NftLinkStatus.MINTED_VERIFIED || current.nftLink.status == NftLinkStatus.TRANSFERRED) {
            return Result.failure(
                IllegalStateException("1:1:1 policy violation: asset ${current.digitalIdentityId} already has a verified NFT (tokenId=${current.nftLink.tokenId}).")
            )
        }
        val cleanContract = contractAddress.trim().ifBlank { DEFAULT_COLLECTION_CONTRACT }
        if (!isValidEvmAddress(cleanContract)) {
            return Result.failure(IllegalArgumentException("Invalid ERC-721 contract address."))
        }
        val cleanAgreement = legalAgreementRef.trim()
        if (cleanAgreement.isEmpty()) {
            return Result.failure(IllegalArgumentException("An executed ownership agreement reference is required before staging the 1:1 NFT mint."))
        }
        if (!legalAgreementAcknowledged || !ownerAuthorized) {
            return Result.failure(
                SecurityException("Mint staging blocked: explicit legal distinction acknowledgment and human owner authorization are required.")
            )
        }
        val fee = mintFeeWei.trim().ifBlank { "0" }.toBigIntegerOrNull()
            ?: return Result.failure(IllegalArgumentException("Mint fee (wei) must be a valid non-negative integer."))
        if (fee < BigInteger.ZERO || fee > MAX_PER_TX_WEI) {
            return Result.failure(
                SecurityException("Mint fee ($fee wei) exceeds Base Mainnet policy cap of 0.05 ETH ($MAX_PER_TX_WEI wei).")
            )
        }

        val withAgreement = current.copy(
            nftLink = current.nftLink.copy(
                contractAddress = cleanContract,
                legalAgreementRef = cleanAgreement,
                legalAgreementAcknowledged = true
            )
        )
        val metaJson = buildErc721MetadataJson(withAgreement)
        val metaHash = sha256Hex(metaJson)
        // safeMint(address,bytes32) selector preview + padded owner wallet + metadata sha256 digest
        val calldata = "0x40d097c3" +
            current.ownerWallet.removePrefix("0x").lowercase(Locale.US).padStart(64, '0') +
            metaHash

        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "NFT_MINT_STAGED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            legalAgreementRef = cleanAgreement,
            notes = "Staged 1:1 ERC-721 mint on Base (8453) contract=$cleanContract, feeWei=$fee, metadataSha256=${metaHash.take(12)}…. Awaiting wallet signature."
        )
        return Result.success(
            withAgreement.copy(
                nftLink = withAgreement.nftLink.copy(
                    status = NftLinkStatus.MINT_STAGED,
                    tokenStandard = "ERC-721",
                    chainId = BASE_CHAIN_ID,
                    metadataJson = metaJson,
                    metadataSha256 = metaHash,
                    stagedMintFeeWei = fee.toString(),
                    stagedCalldataHex = calldata,
                    linkedHolderWallet = current.ownerWallet,
                    updatedAtMillis = nowMillis
                ),
                provenanceChain = current.provenanceChain + entry,
                revisionCount = current.revisionCount + 1,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun confirmMintedNftReceipt(
        current: UniversalPortfolioAsset,
        tokenId: String,
        contractAddress: String = current.nftLink.contractAddress.ifBlank { DEFAULT_COLLECTION_CONTRACT },
        txHash: String,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanTokenId = tokenId.trim()
        val cleanContract = contractAddress.trim()
        val cleanTx = txHash.trim()
        if (cleanTokenId.isEmpty()) return Result.failure(IllegalArgumentException("Token ID is required."))
        if (!isValidEvmAddress(cleanContract)) return Result.failure(IllegalArgumentException("Valid 0x contract address is required."))
        if (!isValidTxHash(cleanTx)) return Result.failure(IllegalArgumentException("Invalid Base tx hash: expected 66 chars (0x + 64 hex)."))

        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "NFT_MINTED_VERIFIED",
            timestampMillis = nowMillis,
            actor = actor,
            toOwner = current.ownerName,
            custodyLocation = current.custodyLocation,
            legalAgreementRef = current.nftLink.legalAgreementRef,
            notes = "Confirmed 1:1 ERC-721 receipt on Base (8453): tokenId=#$cleanTokenId, contract=$cleanContract, tx=$cleanTx."
        )
        val updated = current.copy(
            nftLink = current.nftLink.copy(
                status = NftLinkStatus.MINTED_VERIFIED,
                tokenId = cleanTokenId,
                contractAddress = cleanContract,
                txHash = cleanTx,
                chainId = BASE_CHAIN_ID,
                linkedHolderWallet = current.ownerWallet,
                updatedAtMillis = nowMillis
            ),
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun executeLegalOwnershipTransfer(
        current: UniversalPortfolioAsset,
        newOwnerName: String,
        newOwnerWallet: String,
        newCustodyLocation: String,
        legalAgreementRef: String,
        transferNote: String = "",
        legalAgreementAcknowledged: Boolean,
        ownerAuthorized: Boolean,
        onChainTransferTxHash: String = "",
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val cleanNewOwner = newOwnerName.trim()
        val cleanNewWallet = newOwnerWallet.trim()
        val cleanAgreement = legalAgreementRef.trim()
        val cleanTx = onChainTransferTxHash.trim()
        if (cleanNewOwner.isEmpty()) return Result.failure(IllegalArgumentException("New legal owner name is required."))
        if (!isValidEvmAddress(cleanNewWallet)) return Result.failure(IllegalArgumentException("Valid 0x EVM wallet address for new owner is required."))
        if (cleanAgreement.isEmpty()) return Result.failure(IllegalArgumentException("Executed legal transfer agreement reference is required."))
        if (!legalAgreementAcknowledged || !ownerAuthorized) {
            return Result.failure(
                SecurityException("Transfer blocked: explicit legal ownership agreement acknowledgment and human owner authorization are required.")
            )
        }
        if (cleanTx.isNotEmpty() && !isValidTxHash(cleanTx)) {
            return Result.failure(IllegalArgumentException("On-chain transfer tx hash must be 66 chars (0x + 64 hex) or blank."))
        }

        val resolvedCustody = newCustodyLocation.trim().ifBlank { current.custodyLocation }
        val prevOwner = current.ownerName
        val historyAppend = "Transferred from $prevOwner to $cleanNewOwner under agreement '$cleanAgreement'." +
            if (transferNote.isNotBlank()) " ${transferNote.trim()}" else ""
        val combinedHistory = listOf(current.acquisitionHistory, historyAppend)
            .filter { it.isNotBlank() }
            .joinToString("\n")

        val nextNftStatus = when (current.nftLink.status) {
            NftLinkStatus.MINTED_VERIFIED, NftLinkStatus.TRANSFERRED -> NftLinkStatus.TRANSFERRED
            else -> current.nftLink.status
        }
        val entry = appendEntry(
            chain = current.provenanceChain,
            eventType = "LEGAL_TRANSFER",
            timestampMillis = nowMillis,
            actor = actor,
            fromOwner = prevOwner,
            toOwner = cleanNewOwner,
            custodyLocation = resolvedCustody,
            legalAgreementRef = cleanAgreement,
            notes = buildString {
                append("Legal ownership & custody transferred to $cleanNewOwner ($cleanNewWallet).")
                if (cleanTx.isNotEmpty()) append(" On-chain tx: $cleanTx.")
                if (transferNote.isNotBlank()) append(" ${transferNote.trim()}")
            }
        )
        val updated = current.copy(
            ownerName = cleanNewOwner,
            ownerWallet = cleanNewWallet,
            custodyLocation = resolvedCustody,
            acquisitionHistory = combinedHistory,
            nftLink = current.nftLink.copy(
                status = nextNftStatus,
                linkedHolderWallet = cleanNewWallet,
                legalAgreementRef = cleanAgreement,
                txHash = cleanTx.ifBlank { current.nftLink.txHash },
                updatedAtMillis = nowMillis
            ),
            provenanceChain = current.provenanceChain + entry,
            revisionCount = current.revisionCount + 1,
            updatedAtMillis = nowMillis
        )
        return Result.success(refreshMetadata(updated, nowMillis))
    }

    fun verifyProvenanceChain(entries: List<ProvenanceChainEntry>): Boolean {
        if (entries.isEmpty()) return true
        var expectedPrev = "GENESIS"
        for (e in entries) {
            if (e.previousHash != expectedPrev) return false
            val recomputed = computeEntryHash(
                entryId = e.entryId,
                eventType = e.eventType,
                timestampMillis = e.timestampMillis,
                actor = e.actor,
                fromOwner = e.fromOwner,
                toOwner = e.toOwner,
                custodyLocation = e.custodyLocation,
                legalAgreementRef = e.legalAgreementRef,
                notes = e.notes,
                previousHash = e.previousHash
            )
            if (e.entryHash != recomputed) return false
            expectedPrev = e.entryHash
        }
        return true
    }

    fun computePortfolioSummary(assets: List<UniversalPortfolioAsset>): UniversalPortfolioSummary {
        val ownerDeclaredVals = assets.mapNotNull { it.ownerDeclaredValuationUsd }
        val appraisedVals = assets.mapNotNull { it.independentAppraisalUsd }
        return UniversalPortfolioSummary(
            totalAssets = assets.size,
            giantClamPearlCount = assets.count { it.assetClass == PortfolioAssetClass.GIANT_CLAM_PEARL },
            physicalCount = assets.count { it.assetClass == PortfolioAssetClass.PHYSICAL_ASSET },
            ipCount = assets.count { it.assetClass == PortfolioAssetClass.INTELLECTUAL_PROPERTY },
            collectibleCount = assets.count { it.assetClass == PortfolioAssetClass.COLLECTIBLE },
            researchSpecimenCount = assets.count { it.assetClass == PortfolioAssetClass.RESEARCH_SPECIMEN },
            idOnlyCount = assets.count { it.nftLink.status == NftLinkStatus.REGISTERED_ID_ONLY },
            mintStagedCount = assets.count { it.nftLink.status == NftLinkStatus.MINT_STAGED },
            mintedVerifiedCount = assets.count { it.nftLink.status == NftLinkStatus.MINTED_VERIFIED },
            transferredCount = assets.count { it.nftLink.status == NftLinkStatus.TRANSFERRED },
            expertVerifiedCount = assets.count { it.verificationStatus == SpecimenVerificationStatus.EXPERT_VERIFIED },
            totalOwnerDeclaredUsd = ownerDeclaredVals.sum(),
            totalIndependentAppraisalUsd = appraisedVals.sum(),
            ownerDeclaredCount = ownerDeclaredVals.size,
            independentAppraisalCount = appraisedVals.size
        )
    }

    fun fromRoomAssetEntity(
        entity: AssetEntity,
        existingAssets: List<UniversalPortfolioAsset>,
        defaultOwnerName: String = "ANIKA INC / Garcia Holdings LLC",
        defaultOwnerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalPortfolioAsset> {
        val serial = entity.assetId.trim().ifBlank { "ROOM-IP-${entity.id}" }
        val wallet = entity.signerAddress?.takeIf { isValidEvmAddress(it) } ?: defaultOwnerWallet
        val registered = registerAsset(
            existingAssets = existingAssets,
            title = entity.title,
            description = "Imported from ANIKA Room IP Registry (${entity.category}, symbol ${entity.tokenSymbol}, sha256 ${entity.sha256Digest.take(16)}…).",
            assetClass = PortfolioAssetClass.INTELLECTUAL_PROPERTY,
            serialNumber = serial,
            speciesOrMaterial = entity.category,
            identifyingCharacteristics = "SHA-256: ${entity.sha256Digest} · Symbol: ${entity.tokenSymbol} · Supply: ${entity.tokenSupply}",
            ownerName = defaultOwnerName,
            ownerWallet = wallet,
            acquisitionHistory = "Original IP Registry entry #${entity.id} anchored=${entity.isAnchored}.",
            custodyLocation = "ANIKA Nexus IP Registry (Room v10)",
            custodyStatus = if (entity.isAnchored) "ANCHORED_BASE_8453" else "REGISTRY_RECORD",
            ownerDeclaredValuationUsd = entity.valuationUsd.takeIf { it > 0.0 },
            sourceType = "ROOM_IP_IMPORT",
            linkedRoomAssetId = entity.id,
            actor = "IP Registry Bridge",
            nowMillis = nowMillis
        )
        return registered.map { created ->
            val anchorTx = entity.onChainTxHash?.takeIf { isValidTxHash(it) }
                ?: entity.anchorTxHash?.takeIf { isValidTxHash(it) }
            if (anchorTx != null) {
                created.copy(
                    nftLink = created.nftLink.copy(
                        txHash = anchorTx,
                        certificateRefs = listOf("Base Anchor TX ${anchorTx.take(14)}… (block ${entity.confirmedBlockNumber ?: entity.receiptBlock ?: "—"})")
                    )
                )
            } else {
                created
            }
        }
    }

    private fun refreshMetadata(asset: UniversalPortfolioAsset, nowMillis: Long): UniversalPortfolioAsset {
        val json = buildErc721MetadataJson(asset)
        return asset.copy(
            nftLink = asset.nftLink.copy(
                metadataJson = json,
                metadataSha256 = sha256Hex(json),
                updatedAtMillis = nowMillis
            )
        )
    }

    private fun computeIdentityHash(
        digitalIdentityId: String,
        title: String,
        description: String,
        assetClass: PortfolioAssetClass,
        spec: PhysicalIdentitySpec,
        originRegion: String
    ): String {
        val photoDigests = spec.photoRefs.joinToString(",") { it.sha256Digest }
        val canonical = listOf(
            digitalIdentityId,
            title,
            description,
            assetClass.name,
            spec.serialNumber,
            spec.speciesOrMaterial,
            spec.lengthMm?.toString().orEmpty(),
            spec.widthMm?.toString().orEmpty(),
            spec.heightMm?.toString().orEmpty(),
            spec.weightGrams?.toString().orEmpty(),
            spec.weightCarats?.toString().orEmpty(),
            spec.identifyingCharacteristics,
            originRegion,
            photoDigests
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    private fun appendEntry(
        chain: List<ProvenanceChainEntry>,
        eventType: String,
        timestampMillis: Long,
        actor: String,
        fromOwner: String = "",
        toOwner: String = "",
        custodyLocation: String = "",
        legalAgreementRef: String = "",
        notes: String
    ): ProvenanceChainEntry {
        val prevHash = chain.lastOrNull()?.entryHash ?: "GENESIS"
        val seq = (chain.size + 1).toString().padStart(3, '0')
        val id = "PRV-${sha256Hex("$prevHash|$eventType|$timestampMillis").take(6).uppercase(Locale.US)}-$seq"
        return buildChainEntry(id, eventType, timestampMillis, actor, fromOwner, toOwner, custodyLocation, legalAgreementRef, notes, prevHash)
    }

    private fun buildChainEntry(
        entryId: String,
        eventType: String,
        timestampMillis: Long,
        actor: String,
        fromOwner: String,
        toOwner: String,
        custodyLocation: String,
        legalAgreementRef: String,
        notes: String,
        previousHash: String
    ): ProvenanceChainEntry = ProvenanceChainEntry(
        entryId = entryId,
        eventType = eventType,
        timestampMillis = timestampMillis,
        actor = actor,
        fromOwner = fromOwner,
        toOwner = toOwner,
        custodyLocation = custodyLocation,
        legalAgreementRef = legalAgreementRef,
        notes = notes,
        previousHash = previousHash,
        entryHash = computeEntryHash(entryId, eventType, timestampMillis, actor, fromOwner, toOwner, custodyLocation, legalAgreementRef, notes, previousHash)
    )

    private fun computeEntryHash(
        entryId: String,
        eventType: String,
        timestampMillis: Long,
        actor: String,
        fromOwner: String,
        toOwner: String,
        custodyLocation: String,
        legalAgreementRef: String,
        notes: String,
        previousHash: String
    ): String = sha256Hex(
        listOf(entryId, eventType, timestampMillis.toString(), actor, fromOwner, toOwner, custodyLocation, legalAgreementRef, notes, previousHash)
            .joinToString("|")
    )

    internal fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
