package com.example.domain

import java.util.Locale

// ==============================================================================
// ANIKA NEXUS — Creative Motion Picture, Enterprise Documents/E-Signatures,
// Education, Marine Biology (Giant Clam & Pearl) & Nonprofit Research Engine
// Every item links directly to a Universal Asset ID where applicable.
// ==============================================================================

// --- Section 11: Music & Motion Picture Production Lineage ---

enum class CreativeProductionStage(val label: String) {
    CONCEPT_SCRIPT("Script & Concept"),
    AUDIO_MASTER_STEMS("Audio Master & Stems"),
    SCENE_MOCAP_PLAN("Scene & Mocap Plan"),
    ANIMATION_VIDEO("Animation & Video"),
    SOUNDTRACK_SYNC("Soundtrack Sync"),
    NFT_DISTRIBUTION("NFT & Publishing Ready")
}

data class MotionPictureProject(
    val projectId: String,
    val title: String,
    val logline: String,
    val stage: CreativeProductionStage = CreativeProductionStage.CONCEPT_SCRIPT,
    val linkedMasterTrackId: String = "",
    val linkedUniversalAssetId: String? = null,
    val linkedNftRef: String = "",
    val anikaRole: String = "Intro/Outro Rap & Music Direction",
    val leonardRole: String = "Lead Male Performance & Executive Producer",
    val saraRole: String = "Hooks, Harmonies & Vocal Stems",
    val museRole: String = "Beat Production, 432/528 Hz Tuning & Stems",
    val geminiRole: String = "Sound Effects, Script Notes & Cue Design",
    val sceneCount: Int = 1,
    val scriptSha256: String = "",
    val updatedAtMillis: Long
)

// --- Section 12: Enterprise Documents, Email Handoff & E-Signature Envelopes ---

enum class SignatureEnvelopeStatus(val label: String) {
    DRAFT("Draft"),
    ROUTED_FOR_APPROVAL("Routed for Approval"),
    SIGNED_INTERNAL_ACK("Signed (Internal SHA-256 Ack)"),
    AWAITING_EXTERNAL_ESIGN("Awaiting External E-Sign Creds"),
    ARCHIVED("Archived")
}

data class DocumentSignatureEnvelope(
    val envelopeId: String,
    val title: String,
    val documentType: String, // e.g., Ownership Transfer, NDA, Licensing Agreement, Grant Proposal
    val recipientName: String,
    val recipientEmail: String,
    val linkedUniversalAssetId: String? = null,
    val documentBodyPreview: String,
    val documentSha256: String,
    val status: SignatureEnvelopeStatus = SignatureEnvelopeStatus.DRAFT,
    val signedBy: String? = null,
    val signatureReceiptSha256: String? = null,
    val signedAtMillis: Long? = null,
    val emailDraftDispatched: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

// --- Section 13: Education, Marine Biology, Giant Clam Research & Nonprofit ---

enum class ResearchDomainCategory(val label: String) {
    GIANT_CLAM_BIOLOGY("Giant Clam Biology"),
    PEARL_FORMATION("Pearl Formation Education"),
    MARINE_CONSERVATION("Marine Conservation"),
    EDUCATIONAL_CURRICULUM("Educational Content"),
    NONPROFIT_GOVERNANCE("Nonprofit Administration"),
    GRANT_OPPORTUNITY("Grant Research"),
    SPONSORSHIP_PACKAGE("Sponsorship & Fundraising")
}

data class MarineResearchRecord(
    val recordId: String,
    val category: ResearchDomainCategory,
    val title: String,
    val summary: String,
    val scientificCitation: String,
    val verificationTier: KnowledgeVerificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
    val linkedUniversalAssetId: String? = null,
    val targetFundingUsd: Double? = null,
    val deadlineIso: String = "",
    val statusLabel: String = "Active",
    val recordSha256: String,
    val createdAtMillis: Long
)

object UniversalDomainWorkspacesEngine {

    const val ESIGN_HONESTY_NOTICE =
        "Internal e-signatures record a SHA-256 document hash, signer identity, and timestamp inside your encrypted audit store. External binding e-signature delivery (DocuSign / Adobe Sign) requires authorized provider credentials."

    fun createMotionPictureProject(
        title: String,
        logline: String,
        linkedMasterTrackId: String = "",
        linkedUniversalAssetId: String? = null,
        sceneCount: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<MotionPictureProject> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Project title is required."))
        val cleanLogline = logline.trim().ifBlank { "Anika Inc & Garcia Sounds original production." }
        val digest = UniversalPlatformFoundationEngine.sha256Hex("$cleanTitle|$cleanLogline|$linkedMasterTrackId|$nowMillis")
        return Result.success(
            MotionPictureProject(
                projectId = "MP-${digest.take(8).uppercase(Locale.US)}",
                title = cleanTitle,
                logline = cleanLogline,
                linkedMasterTrackId = linkedMasterTrackId.trim(),
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                sceneCount = sceneCount.coerceIn(1, 300),
                scriptSha256 = digest,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun advanceProductionStage(project: MotionPictureProject, nowMillis: Long = System.currentTimeMillis()): MotionPictureProject {
        val stages = CreativeProductionStage.entries
        val next = stages[(project.stage.ordinal + 1).coerceAtMost(stages.lastIndex)]
        return project.copy(stage = next, updatedAtMillis = nowMillis)
    }

    fun createDocumentEnvelope(
        title: String,
        documentType: String,
        recipientName: String,
        recipientEmail: String,
        bodyText: String,
        linkedUniversalAssetId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<DocumentSignatureEnvelope> {
        val cleanTitle = title.trim()
        val cleanBody = bodyText.trim()
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Document title and body content are required."))
        }
        val cleanEmail = recipientEmail.trim()
        if (cleanEmail.isNotEmpty() && !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid recipient email address (or leave blank)."))
        }
        val docHash = UniversalPlatformFoundationEngine.sha256Hex("$cleanTitle|$documentType|$cleanBody")
        val envId = "DOC-${UniversalPlatformFoundationEngine.sha256Hex("$docHash|$nowMillis").take(8).uppercase(Locale.US)}"
        return Result.success(
            DocumentSignatureEnvelope(
                envelopeId = envId,
                title = cleanTitle,
                documentType = documentType.trim().ifBlank { "General Agreement" },
                recipientName = recipientName.trim().ifBlank { "Authorized Counterparty" },
                recipientEmail = cleanEmail,
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                documentBodyPreview = cleanBody.take(400),
                documentSha256 = docHash,
                status = SignatureEnvelopeStatus.ROUTED_FOR_APPROVAL,
                createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun signEnvelopeInternalAck(
        envelope: DocumentSignatureEnvelope,
        signerIdentity: String,
        founderMfaVerified: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<DocumentSignatureEnvelope> {
        if (!founderMfaVerified) {
            return Result.failure(SecurityException("Internal e-signature acknowledgment requires verified Founder MFA."))
        }
        val cleanSigner = signerIdentity.trim().ifBlank { AnikaConstants.PRIMARY_IDENTITY_ENS }
        val receipt = UniversalPlatformFoundationEngine.sha256Hex(
            "${envelope.envelopeId}|${envelope.documentSha256}|$cleanSigner|$nowMillis"
        )
        return Result.success(
            envelope.copy(
                status = SignatureEnvelopeStatus.SIGNED_INTERNAL_ACK,
                signedBy = cleanSigner,
                signatureReceiptSha256 = receipt,
                signedAtMillis = nowMillis,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun createResearchRecord(
        category: ResearchDomainCategory,
        title: String,
        summary: String,
        scientificCitation: String,
        verificationTier: KnowledgeVerificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
        linkedUniversalAssetId: String? = null,
        targetFundingUsd: Double? = null,
        deadlineIso: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<MarineResearchRecord> {
        val cleanTitle = title.trim()
        val cleanSummary = summary.trim()
        if (cleanTitle.isEmpty() || cleanSummary.isEmpty()) {
            return Result.failure(IllegalArgumentException("Research title and summary are required."))
        }
        if (verificationTier == KnowledgeVerificationTier.VERIFIED_RECORD && scientificCitation.isBlank()) {
            return Result.failure(IllegalArgumentException("Verified research records require a source citation."))
        }
        val hash = UniversalPlatformFoundationEngine.sha256Hex("${category.name}|$cleanTitle|$cleanSummary|$scientificCitation")
        return Result.success(
            MarineResearchRecord(
                recordId = "RES-${hash.take(8).uppercase(Locale.US)}",
                category = category,
                title = cleanTitle,
                summary = cleanSummary,
                scientificCitation = scientificCitation.trim().ifBlank { "Internal note" },
                verificationTier = verificationTier,
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                targetFundingUsd = targetFundingUsd?.takeIf { it >= 0.0 },
                deadlineIso = deadlineIso.trim(),
                recordSha256 = hash,
                createdAtMillis = nowMillis
            )
        )
    }

    fun defaultMotionPictureProjects(nowMillis: Long = 1765152000000L): List<MotionPictureProject> = listOf(
        createMotionPictureProject(
            title = "Blowing Money — Official Visual Cut",
            logline = "Multi-voice Garcia Sounds studio film pairing Leonard verses, Sara hooks, Gemini sound design & Anika intro/outro.",
            linkedMasterTrackId = "suno_03",
            sceneCount = 12,
            nowMillis = nowMillis
        ).getOrThrow(),
        createMotionPictureProject(
            title = "Ocean Pearl Odyssey (Documentary)",
            logline = "Educational short exploring Tridacna gigas ecology, calcareous pearl formation, and documented provenance.",
            linkedMasterTrackId = "suno_24",
            sceneCount = 8,
            nowMillis = nowMillis + 1L
        ).getOrThrow()
    )

    fun defaultMarineResearchLibrary(nowMillis: Long = 1765152000000L): List<MarineResearchRecord> = listOf(
        createResearchRecord(
            category = ResearchDomainCategory.GIANT_CLAM_BIOLOGY,
            title = "Tridacna gigas Symbiosis & Reef Ecology",
            summary = "Reference brief on giant clam photosynthetic zooxanthellae symbiosis, Indo-Pacific coral habitat distribution, and CITES Appendix II international trade protections.",
            scientificCitation = "CITES Appendix II · IUCN Red List (Tridacninae)",
            nowMillis = nowMillis
        ).getOrThrow(),
        createResearchRecord(
            category = ResearchDomainCategory.PEARL_FORMATION,
            title = "Non-Nacreous Calcareous Pearl Microstructure",
            summary = "Explains flame-structure crossed-lamellar aragonite crystals found in natural Tridacna specimens and standard non-destructive gemological testing (Raman, X-ray microradiography).",
            scientificCitation = "GIA Gems & Gemology · Non-Nacreous Pearl Reference",
            nowMillis = nowMillis + 1L
        ).getOrThrow(),
        createResearchRecord(
            category = ResearchDomainCategory.MARINE_CONSERVATION,
            title = "Coral Reef Hatchery & Stewardship Curriculum",
            summary = "Public educational outline supporting sustainable marine aquaculture, ethical heritage provenance documentation, and reef restoration awareness.",
            scientificCitation = "ANIKA Ocean Education Framework · v1.0",
            nowMillis = nowMillis + 2L
        ).getOrThrow()
    )
}
