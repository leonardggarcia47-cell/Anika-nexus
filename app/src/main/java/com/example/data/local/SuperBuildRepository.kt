package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.AuthorityTier
import com.example.domain.AutonomousActionClass
import com.example.domain.CitationVerificationResult
import com.example.domain.ComplianceSentinelReport
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.LiveLegalSearchHit
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.domain.UccKnowledgeCatalog
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Authoritative transactional Room v9 repository for the ANIKA INC — META MUSE Super Build.
 *
 * Seeds ONLY authoritative static legal reference texts (14 UCC Articles, 7 state profiles,
 * 6 public legal sources, 12 education tracks). NEVER seeds fake money, fake legal cases,
 * fake financial instruments, or fake revenue.
 */
class SuperBuildRepository(
    private val db: AnikaDatabase,
    private val fileAuditLogger: AppPrivateAuditFileLogger? = null
) {
    private val sourceDao = db.legalSourceDao()
    private val articleDao = db.legalArticleDao()
    private val jurisdictionDao = db.legalJurisdictionDao()
    private val caseDao = db.legalCaseDao()
    private val citationDao = db.legalCitationDao()
    private val docDao = db.knowledgeDocumentDao()
    private val moduleDao = db.learningModuleDao()
    private val assessmentDao = db.learningAssessmentDao()
    private val entityDao = db.businessEntityDao()
    private val metricDao = db.businessMetricDao()
    private val collateralDao = db.collateralAssignmentDao()
    private val interestDao = db.securityInterestDao()
    private val lienDao = db.lienRecordDao()
    private val complianceDao = db.complianceCheckDao()
    private val authRecordDao = db.authorizationRecordDao()
    private val taskDao = db.autonomousTaskDao()
    private val globalAuditDao = db.auditLogDao()

    val legalSources: Flow<List<LegalSourceEntity>> = sourceDao.observeAll()
    val legalArticles: Flow<List<LegalArticleEntity>> = articleDao.observeAll()
    val legalJurisdictions: Flow<List<LegalJurisdictionEntity>> = jurisdictionDao.observeAll()
    val legalCases: Flow<List<LegalCaseEntity>> = caseDao.observeAll()
    val legalCitations: Flow<List<LegalCitationEntity>> = citationDao.observeRecent()
    val knowledgeDocuments: Flow<List<KnowledgeDocumentEntity>> = docDao.observeAll()
    val learningModules: Flow<List<LearningModuleEntity>> = moduleDao.observeAll()
    val learningAssessments: Flow<List<LearningAssessmentEntity>> = assessmentDao.observeRecent()
    val businessEntities: Flow<List<BusinessEntityRecord>> = entityDao.observeAll()
    val businessMetrics: Flow<List<BusinessMetricEntity>> = metricDao.observeRecent()
    val collateralAssignments: Flow<List<CollateralAssignmentEntity>> = collateralDao.observeAll()
    val securityInterests: Flow<List<SecurityInterestEntity>> = interestDao.observeAll()
    val lienRecords: Flow<List<LienRecordEntity>> = lienDao.observeAll()
    val complianceChecks: Flow<List<ComplianceCheckEntity>> = complianceDao.observeRecent()
    val authorizationRecords: Flow<List<AuthorizationRecordEntity>> = authRecordDao.observeRecent()
    val autonomousTasks: Flow<List<AutonomousTaskEntity>> = taskDao.observeAll()

    // Live cross-module reads from existing v1–v8 tables
    val vaults: Flow<List<UniversalVaultAccountEntity>> = db.universalVaultDao().observeAll()
    val financeEntries: Flow<List<FinanceLedgerEntryEntity>> = db.financeLedgerDao().observeAll()
    val financeInvoices: Flow<List<FinanceInvoiceEntity>> = db.financeInvoiceDao().observeAll()
    val ipAssets: Flow<List<AssetEntity>> = db.assetDao().observeAll()
    val financialInstruments: Flow<List<FinancialInstrumentEntity>> = db.financialInstrumentDao().observeAll()

    suspend fun seedAuthoritativeKnowledgeIfEmpty() {
        val now = System.currentTimeMillis()
        sourceDao.insertAllIgnore(
            UccKnowledgeCatalog.legalSources.map {
                LegalSourceEntity(
                    sourceId = it.sourceId,
                    name = it.name,
                    jurisdiction = it.jurisdiction,
                    sourceType = it.sourceType,
                    baseUrl = it.baseUrl,
                    apiSupported = it.apiSupported,
                    reliabilityNote = it.reliabilityNote,
                    updatedAtMs = now
                )
            }
        )
        articleDao.insertAllIgnore(
            UccKnowledgeCatalog.articles.map {
                LegalArticleEntity(
                    articleCode = it.articleCode,
                    title = it.title,
                    waRcwChapter = it.waRcwChapter,
                    officialStatus = it.officialStatus,
                    effectiveDateNote = it.effectiveDateNote,
                    scopeSummary = it.scopeSummary,
                    officialCommentHighlights = it.officialCommentHighlights,
                    waSpecificDifferences = it.waSpecificDifferences,
                    officialSourceUrl = it.officialSourceUrl,
                    waSourceUrl = it.waSourceUrl,
                    updatedAtMs = now
                )
            }
        )
        jurisdictionDao.insertAllIgnore(
            UccKnowledgeCatalog.stateProfiles.map {
                LegalJurisdictionEntity(
                    stateCode = it.stateCode,
                    stateName = it.stateName,
                    statutoryCodification = it.statutoryCodification,
                    ucc1FilingOffice = it.ucc1FilingOffice,
                    article6Status = it.article6Status,
                    article12Status = it.article12Status,
                    article12EffectiveDate = it.article12EffectiveDate,
                    uetaAdopted = it.uetaAdopted,
                    keyVariations = it.keyVariations,
                    primaryLegislatureUrl = it.primaryLegislatureUrl,
                    updatedAtMs = now
                )
            }
        )
        moduleDao.insertAllIgnore(
            SuperBuildIntelligenceEngine.buildEducationCurriculum().map {
                LearningModuleEntity(
                    moduleId = it.moduleId,
                    subject = it.subject,
                    title = it.title,
                    jurisdiction = it.jurisdiction,
                    caseStudySummary = it.caseStudySummary,
                    practicalExercise = it.practicalExercise,
                    sourceCitation = it.sourceCitation,
                    sourceUrl = it.sourceUrl
                )
            }
        )
    }

    suspend fun saveVerifiedLegalHit(hit: LiveLegalSearchHit): Result<LegalCaseEntity> {
        val check = SuperBuildIntelligenceEngine.verifyCitationUrl(hit.canonicalUrl)
        if (!check.isHttps) {
            return Result.failure(IllegalArgumentException("Cannot save authority without a valid HTTPS source URL."))
        }
        return runCatching {
            db.withTransaction {
                val id = "CASE-${UUID.randomUUID().toString().take(8).uppercase()}"
                val entity = LegalCaseEntity(
                    caseId = id,
                    sourceName = hit.sourceName,
                    title = hit.title.take(240),
                    citation = hit.citation.take(120),
                    jurisdiction = hit.jurisdiction.take(80),
                    datePublished = hit.datePublished.take(40),
                    excerpt = AppBuilderSecurityGuard.redactSecrets(hit.excerpt.take(600)),
                    canonicalUrl = hit.canonicalUrl.trim(),
                    authorityTier = check.assignedTier.name,
                    savedAtMs = System.currentTimeMillis()
                )
                caseDao.upsert(entity)
                citationDao.insert(
                    LegalCitationEntity(
                        citationText = entity.citation,
                        sourceUrl = entity.canonicalUrl,
                        authorityTier = check.assignedTier.name,
                        isHttps = check.isHttps,
                        isAuthoritativeHost = check.isAuthoritativeHost,
                        linkedCaseOrArticleId = id,
                        verificationNote = check.reason
                    )
                )
                logGlobalAudit("LEGAL_CASE_SAVED", id, "INFO", "Saved ${entity.sourceName} '${entity.citation}' (${check.assignedTier.badge}).")
                entity
            }
        }
    }

    suspend fun verifyAndLogCitation(citationText: String, rawUrl: String, linkedRef: String = ""): Result<CitationVerificationResult> {
        if (citationText.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Enter a citation label (min 2 chars)."))
        }
        val res = SuperBuildIntelligenceEngine.verifyCitationUrl(rawUrl)
        return runCatching {
            citationDao.insert(
                LegalCitationEntity(
                    citationText = citationText.trim().take(160),
                    sourceUrl = rawUrl.trim().take(400),
                    authorityTier = res.assignedTier.name,
                    isHttps = res.isHttps,
                    isAuthoritativeHost = res.isAuthoritativeHost,
                    linkedCaseOrArticleId = linkedRef.trim(),
                    verificationNote = res.reason
                )
            )
            logGlobalAudit("CITATION_VERIFIED", linkedRef.ifBlank { "LOIS" }, "INFO", "Checked '${citationText.trim()}' -> ${res.assignedTier.badge}.")
            res
        }
    }

    suspend fun saveKnowledgeDocument(
        subject: String,
        jurisdiction: String,
        title: String,
        summary: String,
        sourceUrl: String
    ): Result<KnowledgeDocumentEntity> {
        if (title.trim().length < 3 || summary.trim().length < 10) {
            return Result.failure(IllegalArgumentException("Title (min 3 chars) and summary (min 10 chars) required."))
        }
        val check = SuperBuildIntelligenceEngine.verifyCitationUrl(sourceUrl)
        val tier = if (sourceUrl.isBlank()) AuthorityTier.UNVERIFIED_INFORMATION else check.assignedTier
        val cleanSummary = AppBuilderSecurityGuard.redactSecrets(summary.trim())
        val hash = FinancialInstrumentEngine.sha256Hex("KDOC|${title.trim()}|$cleanSummary|${sourceUrl.trim()}")
        val doc = KnowledgeDocumentEntity(
            docId = "KDOC-${UUID.randomUUID().toString().take(8).uppercase()}",
            subject = subject.trim().ifBlank { "Commercial Law" },
            jurisdiction = jurisdiction.trim().ifBlank { "US-WA" },
            title = title.trim().take(180),
            contentSummary = cleanSummary,
            sourceUrl = sourceUrl.trim(),
            authorityTier = tier.name,
            sha256Hash = hash
        )
        return runCatching {
            docDao.upsert(doc)
            logGlobalAudit("KNOWLEDGE_DOC_STORED", doc.docId, "INFO", "Stored '${doc.title}' (${tier.badge}).")
            doc
        }
    }

    suspend fun submitAssessmentAttempt(
        moduleId: String,
        selectedAnswers: Map<Int, Int>
    ): Result<LearningAssessmentEntity> {
        val seed = SuperBuildIntelligenceEngine.buildEducationCurriculum().firstOrNull { it.moduleId == moduleId }
            ?: return Result.failure(IllegalArgumentException("Unknown education module $moduleId."))
        val total = seed.questions.size
        var correct = 0
        seed.questions.forEachIndexed { idx, q ->
            if (selectedAnswers[idx] == q.correctIndex) correct++
        }
        val pct = if (total > 0) ((correct.toDouble() / total.toDouble()) * 100.0).roundToInt() else 0
        val passed = pct >= 80
        return runCatching {
            db.withTransaction {
                seedAuthoritativeKnowledgeIfEmpty()
                val now = System.currentTimeMillis()
                val attempt = LearningAssessmentEntity(
                    moduleId = moduleId,
                    scorePercent = pct,
                    correctCount = correct,
                    totalCount = total,
                    passed = passed,
                    timestampMs = now
                )
                assessmentDao.insert(attempt)
                val existing = moduleDao.getById(moduleId)
                if (existing != null) {
                    moduleDao.update(
                        existing.copy(
                            bestScorePercent = max(existing.bestScorePercent, pct),
                            attemptsCount = existing.attemptsCount + 1,
                            completed = existing.completed || passed,
                            versionNumber = if (passed && !existing.completed) existing.versionNumber + 1 else existing.versionNumber,
                            lastAttemptAtMs = now
                        )
                    )
                }
                logGlobalAudit("EDU_ASSESSMENT", moduleId, "INFO", "Scored $correct/$total ($pct%, passed=$passed). Does NOT confer professional license.")
                attempt
            }
        }
    }

    suspend fun upsertBusinessEntity(
        legalName: String,
        entityType: String,
        jurisdictionState: String,
        registrationRef: String,
        notes: String
    ): Result<BusinessEntityRecord> {
        if (legalName.trim().length < 2) return Result.failure(IllegalArgumentException("Entity legal name required."))
        val rec = BusinessEntityRecord(
            entityId = "ENT-${UUID.randomUUID().toString().take(8).uppercase()}",
            legalName = legalName.trim().take(140),
            entityType = entityType.trim().uppercase().ifBlank { "CORP" },
            jurisdictionState = jurisdictionState.trim().uppercase().ifBlank { "WA" },
            registrationRef = registrationRef.trim().take(80),
            notes = AppBuilderSecurityGuard.redactSecrets(notes.trim())
        )
        return runCatching {
            entityDao.upsert(rec)
            logGlobalAudit("BUSINESS_ENTITY_SAVED", rec.entityId, "INFO", "Recorded ${rec.legalName} (${rec.entityType} - ${rec.jurisdictionState}).")
            rec
        }
    }

    suspend fun recordBusinessMetric(
        entityId: String,
        category: String,
        label: String,
        valueCents: Long,
        isProjected: Boolean,
        periodLabel: String,
        evidenceNote: String
    ): Result<BusinessMetricEntity> {
        if (label.trim().length < 2) return Result.failure(IllegalArgumentException("Metric label required."))
        val rec = BusinessMetricEntity(
            entityId = entityId.ifBlank { "ANIKA_CORP" },
            metricCategory = category.uppercase(),
            metricLabel = label.trim().take(120),
            valueCents = valueCents,
            isProjected = isProjected,
            periodLabel = periodLabel.trim().ifBlank { "2026-Q4" },
            evidenceNote = AppBuilderSecurityGuard.redactSecrets(evidenceNote.trim())
        )
        return runCatching {
            metricDao.insert(rec)
            rec
        }
    }

    /**
     * Registers a collateral assignment while preventing undisclosed duplicate pledging.
     * Junior liens require explicit disclosure flag (`discloseJuniorLien = true`).
     * Never increases withdrawable cash!
     */
    suspend fun registerCollateralAssignment(
        assetRefId: String,
        assetDescription: String,
        ownerName: String,
        ownershipEvidenceRef: String,
        securedPartyName: String,
        linkedInstrumentId: String,
        encumberedValueCents: Long,
        jurisdictionState: String,
        discloseJuniorLien: Boolean
    ): Result<CollateralAssignmentEntity> {
        val cleanRef = assetRefId.trim()
        if (cleanRef.length < 2) return Result.failure(IllegalArgumentException("Unique asset reference ID is required."))
        if (ownerName.trim().length < 2) return Result.failure(IllegalArgumentException("Owner name is required."))
        if (ownershipEvidenceRef.trim().length < 3) return Result.failure(IllegalArgumentException("Ownership documentation reference required (unverified claims blocked)."))
        if (securedPartyName.trim().length < 2) return Result.failure(IllegalArgumentException("Secured party name is required."))
        if (encumberedValueCents <= 0L) return Result.failure(IllegalArgumentException("Encumbered value must be greater than $0.00."))

        return runCatching {
            db.withTransaction {
                val activeList = collateralDao.findActiveByAssetRef(cleanRef)
                if (activeList.isNotEmpty() && !discloseJuniorLien) {
                    throw IllegalStateException(
                        "Double-pledging blocked: asset '$cleanRef' already has ${activeList.size} active collateral assignment(s) (${activeList.first().assignmentId}). Check 'Disclose Junior Lien' only for authorized subordinate encumbrances."
                    )
                }
                val rank = activeList.size + 1
                val now = System.currentTimeMillis()
                val id = "COL-${UUID.randomUUID().toString().take(8).uppercase()}"
                val digest = FinancialInstrumentEngine.sha256Hex("COL_ASSIGN|$id|$cleanRef|$securedPartyName|$encumberedValueCents|$rank|$now")
                val rec = CollateralAssignmentEntity(
                    assignmentId = id,
                    assetRefId = cleanRef,
                    assetDescription = assetDescription.trim().ifBlank { cleanRef },
                    ownerName = ownerName.trim(),
                    ownershipEvidenceRef = ownershipEvidenceRef.trim(),
                    securedPartyName = securedPartyName.trim(),
                    linkedInstrumentId = linkedInstrumentId.trim(),
                    encumberedValueCents = encumberedValueCents,
                    priorityRank = rank,
                    juniorLienDisclosed = rank > 1 && discloseJuniorLien,
                    jurisdictionState = jurisdictionState.trim().uppercase().ifBlank { "WA" },
                    auditDigest = digest,
                    createdAtMs = now,
                    updatedAtMs = now
                )
                collateralDao.insert(rec)
                logGlobalAudit(
                    "COLLATERAL_ASSIGNED",
                    id,
                    if (rank > 1) "WARN" else "INFO",
                    "Assigned '$cleanRef' rank #$rank to ${rec.securedPartyName} (${FinancialInstrumentEngine.formatUsdFromCents(encumberedValueCents)} — non-cash, internal prep only)."
                )
                rec
            }
        }
    }

    suspend fun releaseCollateralAssignmentAuthorized(
        assignmentId: String,
        approverName: String,
        rationale: String
    ): Result<CollateralAssignmentEntity> {
        if (approverName.trim().length < 3) return Result.failure(IllegalArgumentException("Approver name required (min 3 chars)."))
        if (rationale.trim().length < 8) return Result.failure(IllegalArgumentException("Release rationale required (min 8 chars)."))
        return runCatching {
            db.withTransaction {
                val existing = collateralDao.getById(assignmentId)
                    ?: throw IllegalArgumentException("Assignment $assignmentId not found.")
                if (existing.status != "ACTIVE") throw IllegalStateException("Assignment is already ${existing.status}.")
                val now = System.currentTimeMillis()
                val digest = FinancialInstrumentEngine.sha256Hex("COL_REL|$assignmentId|$approverName|$rationale|$now")
                val updated = existing.copy(
                    status = "RELEASED",
                    releaseApprover = approverName.trim(),
                    releaseRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                    updatedAtMs = now
                )
                collateralDao.update(updated)
                authRecordDao.insert(
                    AuthorizationRecordEntity(
                        authId = "AUTH-${UUID.randomUUID().toString().take(8).uppercase()}",
                        targetType = "COLLATERAL_RELEASE",
                        targetId = assignmentId,
                        decision = "APPROVED",
                        approverName = approverName.trim(),
                        rationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                logGlobalAudit("COLLATERAL_RELEASED", assignmentId, "WARN", "Released by ${approverName.trim()}: ${rationale.trim()}")
                updated
            }
        }
    }

    /**
     * Global Asset Unlock Directive: releases all ACTIVE off-chain collateral assignments
     * without deleting records or altering valuations, UCC-1 prep filings, or lien history.
     */
    suspend fun unlockAllActiveCollateralAssignments(
        approverName: String = "leonardg.base.eth"
    ): Result<Int> {
        val cleanApprover = approverName.trim().ifBlank { "leonardg.base.eth" }
        val rationale = "Global Asset Unlock Directive — non-blockchain vault locks removed"
        return runCatching {
            db.withTransaction {
                val activeList = collateralDao.getAllActiveOnce()
                if (activeList.isEmpty()) return@withTransaction 0
                val now = System.currentTimeMillis()
                var count = 0
                for (existing in activeList) {
                    val digest = FinancialInstrumentEngine.sha256Hex("GLOBAL_UNLOCK|${existing.assignmentId}|$cleanApprover|$now")
                    collateralDao.update(
                        existing.copy(
                            status = "RELEASED",
                            releaseApprover = cleanApprover,
                            releaseRationale = rationale,
                            updatedAtMs = now
                        )
                    )
                    authRecordDao.insert(
                        AuthorizationRecordEntity(
                            authId = "AUTH-${UUID.randomUUID().toString().take(8).uppercase()}",
                            targetType = "GLOBAL_COLLATERAL_UNLOCK",
                            targetId = existing.assignmentId,
                            decision = "APPROVED",
                            approverName = cleanApprover,
                            rationale = rationale,
                            auditDigest = digest,
                            timestampMs = now
                        )
                    )
                    count++
                }
                logGlobalAudit("GLOBAL_COLLATERAL_UNLOCK", "ALL_ACTIVE", "INFO", "Unlocked $count active off-chain collateral assignment(s) under Global Asset Unlock Directive.")
                count
            }
        }
    }

    suspend fun registerSecurityInterestPrep(
        assignmentId: String,
        debtorLegalName: String,
        securedPartyName: String,
        debtorLocationState: String,
        collateralDescription: String,
        debtorAuthorizationRef: String,
        securityAgreementSigned: Boolean,
        perfectionMethod: String,
        externalFilingNumber: String
    ): Result<SecurityInterestEntity> {
        if (debtorLegalName.trim().length < 2) return Result.failure(IllegalArgumentException("Debtor exact legal name required (§ 9-503)."))
        if (debtorAuthorizationRef.trim().length < 3) return Result.failure(IllegalArgumentException("Debtor filing authorization reference required (§ 9-509)."))
        if (collateralDescription.trim().length < 5) return Result.failure(IllegalArgumentException("Collateral description required (§ 9-108)."))
        val hasExternalFiling = externalFilingNumber.trim().length >= 4
        val now = System.currentTimeMillis()
        val rec = SecurityInterestEntity(
            interestId = "SI-${UUID.randomUUID().toString().take(8).uppercase()}",
            assignmentId = assignmentId.trim(),
            debtorLegalName = debtorLegalName.trim(),
            securedPartyName = securedPartyName.trim(),
            debtorLocationState = debtorLocationState.trim().uppercase().ifBlank { "WA" },
            collateralDescription = collateralDescription.trim(),
            debtorAuthorizationRef = debtorAuthorizationRef.trim(),
            securityAgreementSigned = securityAgreementSigned,
            perfectionMethod = perfectionMethod,
            externalFilingNumber = externalFilingNumber.trim(),
            isLegallyPerfectedExternal = hasExternalFiling && securityAgreementSigned,
            filedAtMs = if (hasExternalFiling) now else null,
            lapseDateMs = if (hasExternalFiling) now + (5L * 365L * 86_400_000L) else null,
            noticeText = SuperBuildIntelligenceEngine.UCC_FILING_NO_CASH_NOTICE,
            createdAtMs = now
        )
        return runCatching {
            interestDao.insert(rec)
            logGlobalAudit(
                "SECURITY_INTEREST_PREP",
                rec.interestId,
                "INFO",
                "Recorded UCC-1 prep for '${rec.debtorLegalName}' (${rec.debtorLocationState}). Filing #='${rec.externalFilingNumber}'. Does NOT create cash balance."
            )
            rec
        }
    }

    suspend fun recordLienSearch(
        assetRefId: String,
        jurisdictionState: String,
        searchOffice: String,
        filingNumber: String,
        claimantName: String,
        claimAmountCents: Long,
        status: String,
        priorityNote: String,
        verifiedBy: String
    ): Result<LienRecordEntity> {
        if (assetRefId.trim().length < 2 || verifiedBy.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Asset ref and verifier name required."))
        }
        val rec = LienRecordEntity(
            lienId = "LIEN-${UUID.randomUUID().toString().take(8).uppercase()}",
            assetRefId = assetRefId.trim(),
            jurisdictionState = jurisdictionState.trim().uppercase().ifBlank { "WA" },
            searchOffice = searchOffice.trim().ifBlank { "WA Dept. of Licensing" },
            filingNumber = filingNumber.trim(),
            claimantName = claimantName.trim().ifBlank { "Clear Search — None Found" },
            claimAmountCents = max(0L, claimAmountCents),
            priorityNote = priorityNote.trim(),
            status = status.uppercase(),
            verifiedBy = verifiedBy.trim()
        )
        return runCatching {
            lienDao.insert(rec)
            logGlobalAudit("LIEN_SEARCH_RECORDED", rec.lienId, "INFO", "Lien record (${rec.status}) for '${rec.assetRefId}' at ${rec.searchOffice}.")
            rec
        }
    }

    suspend fun persistComplianceSentinelReport(report: ComplianceSentinelReport): ComplianceCheckEntity {
        val entity = ComplianceCheckEntity(
            checkId = "SEN-${UUID.randomUUID().toString().take(8).uppercase()}",
            targetLabel = report.targetLabel,
            jurisdictionState = report.jurisdiction,
            overallDecision = report.overallDecision,
            passCount = report.checks.count { it.status == "PASS" },
            warnCount = report.checks.count { it.status == "WARN" },
            blockCount = report.checks.count { it.status == "BLOCK" },
            summaryDetail = report.checks.filter { it.status != "PASS" }
                .joinToString("; ") { "${it.category}: ${it.status}" }
                .ifBlank { "All 11 checks passed." },
            auditDigest = report.digestSha256,
            timestampMs = report.generatedAtMs
        )
        complianceDao.insert(entity)
        logGlobalAudit(
            "COMPLIANCE_SENTINEL",
            entity.checkId,
            if (entity.blockCount > 0) "WARN" else "INFO",
            "${entity.targetLabel} -> ${entity.overallDecision} (${entity.passCount}P/${entity.warnCount}W/${entity.blockCount}B)."
        )
        return entity
    }

    /**
     * Section 9 Autonomous Operations permission boundary:
     * - Research / Monitoring run autonomously (`AUTO_ALLOWED`).
     * - Binding agreements, legal filings, financial tx, withdrawals, external commitments are strictly
     *   blocked (`PENDING_APPROVAL` / `BLOCKED_NEEDS_APPROVAL`) until explicit human approval.
     */
    suspend fun createAutonomousTask(
        title: String,
        actionClass: AutonomousActionClass,
        targetSystem: String,
        summary: String
    ): Result<AutonomousTaskEntity> {
        if (title.trim().length < 3) return Result.failure(IllegalArgumentException("Task title required (min 3 chars)."))
        val gated = actionClass.requiresHumanApproval
        val task = AutonomousTaskEntity(
            taskId = "AUTO-${UUID.randomUUID().toString().take(8).uppercase()}",
            title = title.trim().take(160),
            actionClass = actionClass.name,
            targetSystem = targetSystem.trim().ifBlank { "Meta Muse" },
            summary = AppBuilderSecurityGuard.redactSecrets(summary.trim()),
            requiresHumanApproval = gated,
            approvalStatus = if (gated) "PENDING_APPROVAL" else "AUTO_ALLOWED",
            executionStatus = if (gated) "BLOCKED_NEEDS_APPROVAL" else "QUEUED"
        )
        return runCatching {
            taskDao.insert(task)
            logGlobalAudit(
                "AUTONOMOUS_TASK_CREATED",
                task.taskId,
                if (gated) "WARN" else "INFO",
                "${actionClass.label}: '${task.title}' (gated=$gated)."
            )
            task
        }
    }

    suspend fun decideAutonomousTask(
        taskId: String,
        approve: Boolean,
        approverName: String,
        rationale: String
    ): Result<AutonomousTaskEntity> {
        if (approverName.trim().length < 3) return Result.failure(IllegalArgumentException("Approver name required (min 3 chars)."))
        if (rationale.trim().length < 8) return Result.failure(IllegalArgumentException("Rationale required (min 8 chars)."))
        return runCatching {
            db.withTransaction {
                val existing = taskDao.getById(taskId) ?: throw IllegalArgumentException("Task $taskId not found.")
                val now = System.currentTimeMillis()
                val decision = if (approve) "APPROVED" else "REJECTED"
                val updated = existing.copy(
                    approvalStatus = decision,
                    executionStatus = if (approve) "QUEUED" else "REJECTED",
                    approverName = approverName.trim(),
                    approvalRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                    updatedAtMs = now
                )
                taskDao.update(updated)
                val digest = FinancialInstrumentEngine.sha256Hex("TASK_DEC|$taskId|$decision|$approverName|$now")
                authRecordDao.insert(
                    AuthorizationRecordEntity(
                        authId = "AUTH-${UUID.randomUUID().toString().take(8).uppercase()}",
                        targetType = "AUTONOMOUS_TASK",
                        targetId = taskId,
                        decision = decision,
                        approverName = approverName.trim(),
                        rationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim()),
                        auditDigest = digest,
                        timestampMs = now
                    )
                )
                logGlobalAudit("AUTONOMOUS_TASK_$decision", taskId, "INFO", "Decided by ${approverName.trim()}: ${rationale.trim()}")
                updated
            }
        }
    }

    suspend fun executeAutonomousTask(taskId: String, outputEvidence: String): Result<AutonomousTaskEntity> {
        return runCatching {
            db.withTransaction {
                val existing = taskDao.getById(taskId) ?: throw IllegalArgumentException("Task $taskId not found.")
                if (existing.requiresHumanApproval && existing.approvalStatus != "APPROVED") {
                    throw IllegalStateException(
                        "Permission denied: '${existing.title}' (${existing.actionClass}) requires explicit human approval before execution."
                    )
                }
                val updated = existing.copy(
                    executionStatus = "COMPLETED",
                    outputEvidence = AppBuilderSecurityGuard.redactSecrets(outputEvidence.trim().ifBlank { "Executed locally with audit log." }),
                    updatedAtMs = System.currentTimeMillis()
                )
                taskDao.update(updated)
                logGlobalAudit("AUTONOMOUS_TASK_EXECUTED", taskId, "INFO", "Completed '${existing.title}'.")
                updated
            }
        }
    }

    /**
     * Syncs saved legal research cases to Firebase Firestore under `/users/{uid}/super_build_records/{id}`.
     * Strictly gated by Google Sign-In; anonymous authentication is never used.
     */
    suspend fun syncCasesToFirestore(firestore: FirebaseFirestore): Result<Int> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google on Cloud & Ops Hub before syncing to Firestore."))
        return try {
            val cases = caseDao.getAllOnce()
            var count = 0
            for (c in cases) {
                val payload = mapOf(
                    "userId" to uid,
                    "recordId" to c.caseId,
                    "recordType" to "LEGAL_CASE",
                    "title" to c.title.take(180),
                    "authorityTier" to c.authorityTier,
                    "citation" to c.citation.take(120),
                    "sourceUrl" to c.canonicalUrl.take(400),
                    "digest" to FinancialInstrumentEngine.sha256Hex("${c.caseId}|${c.canonicalUrl}|${c.citation}"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("users").document(uid)
                    .collection("super_build_records").document(c.caseId)
                    .set(payload).await()
                count++
            }
            logGlobalAudit("SUPERBUILD_FIRESTORE_SYNC", "CLOUD", "INFO", "Synced $count legal record(s) for uid=$uid.")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppBuilderSecurityGuard.redactSecrets(e.message ?: "Firestore sync failed")))
        }
    }

    private suspend fun logGlobalAudit(action: String, entityId: String, severity: String, detail: String) {
        val safe = AppBuilderSecurityGuard.redactSecrets(detail)
        val now = System.currentTimeMillis()
        globalAuditDao.insert(
            AuditLogEntity(
                category = "SUPER_BUILD",
                action = action,
                detail = "[$entityId] $safe",
                severity = severity,
                timestamp = now
            )
        )
        runCatching { fileAuditLogger?.append(category = "SUPER_BUILD", action = action, detail = "[$entityId] $safe") }
    }
}
