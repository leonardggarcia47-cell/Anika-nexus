package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room v9 entities completing Section 13 of the ANIKA INC — META MUSE Super Build.
 * Existing v1–v8 tables (`assets`, `financial_instruments`, `instrument_transfers`,
 * `universal_vault_accounts`, `vault_ledger_postings`, `withdrawal_requests`, `audit_logs`,
 * `finance_ledger_entries`, `finance_invoices`, `muse_tasks`, etc.) are preserved untouched.
 */

@Entity(tableName = "legal_sources")
data class LegalSourceEntity(
    @PrimaryKey val sourceId: String,
    val name: String,
    val jurisdiction: String,
    val sourceType: String,
    val baseUrl: String,
    val apiSupported: Boolean,
    val reliabilityNote: String,
    val versionTag: String = "v1.0",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "legal_articles")
data class LegalArticleEntity(
    @PrimaryKey val articleCode: String, // "1", "2", "2A", ..., "12"
    val title: String,
    val waRcwChapter: String,
    val officialStatus: String,
    val effectiveDateNote: String,
    val scopeSummary: String,
    val officialCommentHighlights: String,
    val waSpecificDifferences: String,
    val officialSourceUrl: String,
    val waSourceUrl: String,
    val versionNumber: Int = 1,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "legal_jurisdictions")
data class LegalJurisdictionEntity(
    @PrimaryKey val stateCode: String, // "WA", "DE", "CA", "NY", "TX", "WY", "FL"
    val stateName: String,
    val statutoryCodification: String,
    val ucc1FilingOffice: String,
    val article6Status: String,
    val article12Status: String,
    val article12EffectiveDate: String,
    val uetaAdopted: Boolean,
    val keyVariations: String,
    val primaryLegislatureUrl: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "legal_cases",
    indices = [Index(value = ["canonicalUrl"], unique = true)]
)
data class LegalCaseEntity(
    @PrimaryKey val caseId: String,
    val sourceName: String,
    val title: String,
    val citation: String,
    val jurisdiction: String,
    val datePublished: String,
    val excerpt: String,
    val canonicalUrl: String,
    val authorityTier: String, // AuthorityTier enum name
    val treatmentStatus: String = "UNVERIFIED_SUBSEQUENT_HISTORY", // GOOD_LAW_VERIFIED, DISTINGUISHED, OVERTURNED, SUPERSEDED, UNVERIFIED_SUBSEQUENT_HISTORY
    val attorneyReviewNote: String = "",
    val savedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "legal_citations")
data class LegalCitationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val citationText: String,
    val sourceUrl: String,
    val authorityTier: String,
    val isHttps: Boolean,
    val isAuthoritativeHost: Boolean,
    val linkedCaseOrArticleId: String = "",
    val verificationNote: String,
    val verifiedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "knowledge_documents")
data class KnowledgeDocumentEntity(
    @PrimaryKey val docId: String,
    val subject: String,
    val jurisdiction: String,
    val title: String,
    val contentSummary: String,
    val sourceUrl: String,
    val authorityTier: String,
    val sha256Hash: String,
    val versionNumber: Int = 1,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "learning_modules")
data class LearningModuleEntity(
    @PrimaryKey val moduleId: String,
    val subject: String,
    val title: String,
    val jurisdiction: String,
    val caseStudySummary: String,
    val practicalExercise: String,
    val sourceCitation: String,
    val sourceUrl: String,
    val versionNumber: Int = 1,
    val bestScorePercent: Int = 0,
    val attemptsCount: Int = 0,
    val completed: Boolean = false,
    val lastAttemptAtMs: Long? = null
)

@Entity(
    tableName = "learning_assessments",
    indices = [Index(value = ["moduleId"])]
)
data class LearningAssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val moduleId: String,
    val scorePercent: Int,
    val correctCount: Int,
    val totalCount: Int,
    val passed: Boolean,
    val disclaimerAcknowledged: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "business_entities")
data class BusinessEntityRecord(
    @PrimaryKey val entityId: String,
    val legalName: String,
    val entityType: String, // CORP, LLC, SOLE_PROP, PARTNER
    val jurisdictionState: String,
    val registrationRef: String = "",
    val status: String = "ACTIVE",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "business_metrics")
data class BusinessMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityId: String,
    val metricCategory: String, // REVENUE, EXPENSE, CASH, RECEIVABLE, PAYABLE, RISK, KPI
    val metricLabel: String,
    val valueCents: Long,
    val isProjected: Boolean = false,
    val periodLabel: String,
    val evidenceNote: String = "",
    val recordedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collateral_assignments",
    indices = [Index(value = ["assetRefId"])]
)
data class CollateralAssignmentEntity(
    @PrimaryKey val assignmentId: String,
    val assetRefId: String,
    val assetDescription: String,
    val ownerName: String,
    val ownershipEvidenceRef: String,
    val securedPartyName: String,
    val linkedInstrumentId: String = "",
    val encumberedValueCents: Long,
    val priorityRank: Int = 1, // 1 = senior, 2+ = junior (requires explicit disclosure)
    val juniorLienDisclosed: Boolean = false,
    val jurisdictionState: String = "WA",
    val status: String = "ACTIVE", // ACTIVE, RELEASED, SATISFIED
    val releaseApprover: String? = null,
    val releaseRationale: String? = null,
    val auditDigest: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "security_interests",
    indices = [Index(value = ["assignmentId"])]
)
data class SecurityInterestEntity(
    @PrimaryKey val interestId: String,
    val assignmentId: String,
    val debtorLegalName: String,
    val securedPartyName: String,
    val debtorLocationState: String,
    val collateralDescription: String,
    val debtorAuthorizationRef: String,
    val securityAgreementSigned: Boolean,
    val perfectionMethod: String, // UCC1_PREP_ONLY, UCC1_FILED_EXTERNAL, CONTROL_ART12, COPYRIGHT_RECORDATION
    val externalFilingNumber: String = "",
    val isLegallyPerfectedExternal: Boolean = false,
    val filedAtMs: Long? = null,
    val lapseDateMs: Long? = null,
    val noticeText: String = "Internal registry record only — NOT a perfected lien or cash balance.",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "lien_records",
    indices = [Index(value = ["assetRefId"])]
)
data class LienRecordEntity(
    @PrimaryKey val lienId: String,
    val assetRefId: String,
    val jurisdictionState: String,
    val searchOffice: String,
    val filingNumber: String,
    val claimantName: String,
    val claimAmountCents: Long,
    val priorityNote: String,
    val status: String = "ACTIVE", // ACTIVE, TERMINATED, DISPUTED, CLEAR_SEARCH
    val verifiedBy: String,
    val searchedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "compliance_checks")
data class ComplianceCheckEntity(
    @PrimaryKey val checkId: String,
    val targetLabel: String,
    val jurisdictionState: String,
    val overallDecision: String, // APPROVED_FOR_REVIEW, ATTENTION_REQUIRED, BLOCKED
    val passCount: Int,
    val warnCount: Int,
    val blockCount: Int,
    val summaryDetail: String,
    val auditDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "authorization_records")
data class AuthorizationRecordEntity(
    @PrimaryKey val authId: String,
    val targetType: String, // AUTONOMOUS_TASK, COLLATERAL_RELEASE, COMPLIANCE_OVERRIDE, FILING_PREP
    val targetId: String,
    val decision: String, // APPROVED, REJECTED
    val approverName: String,
    val rationale: String,
    val auditDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "autonomous_tasks")
data class AutonomousTaskEntity(
    @PrimaryKey val taskId: String,
    val title: String,
    val actionClass: String, // AutonomousActionClass enum name
    val targetSystem: String,
    val summary: String,
    val requiresHumanApproval: Boolean,
    val approvalStatus: String, // AUTO_ALLOWED, PENDING_APPROVAL, APPROVED, REJECTED
    val executionStatus: String, // QUEUED, COMPLETED, BLOCKED_NEEDS_APPROVAL, REJECTED
    val approverName: String? = null,
    val approvalRationale: String? = null,
    val outputEvidence: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
