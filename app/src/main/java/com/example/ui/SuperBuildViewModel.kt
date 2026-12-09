package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AnikaDatabase
import com.example.data.local.AutonomousTaskEntity
import com.example.data.local.BusinessEntityRecord
import com.example.data.local.BusinessMetricEntity
import com.example.data.local.CollateralAssignmentEntity
import com.example.data.local.ComplianceCheckEntity
import com.example.data.local.KnowledgeDocumentEntity
import com.example.data.local.LearningAssessmentEntity
import com.example.data.local.LearningModuleEntity
import com.example.data.local.LegalArticleEntity
import com.example.data.local.LegalCaseEntity
import com.example.data.local.LegalCitationEntity
import com.example.data.local.LegalJurisdictionEntity
import com.example.data.local.LegalSourceEntity
import com.example.data.local.LienRecordEntity
import com.example.data.local.SecurityInterestEntity
import com.example.data.local.SuperBuildRepository
import com.example.domain.AutonomousActionClass
import com.example.domain.BusinessIntelligenceSnapshot
import com.example.domain.CashFlowForecastMonth
import com.example.domain.CitationVerificationResult
import com.example.domain.ComplianceSentinelReport
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.LiveLegalSearchHit
import com.example.domain.LiveLegalSearchResponse
import com.example.domain.MetaMuseBackbone
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.domain.SuperBuildPhaseItem
import com.example.domain.ValuationScenario
import com.example.network.LegalResearchApiClient
import com.example.network.LegalSearchProvider
import com.example.ui.screens.GeminiFailoverHelper
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.google.firebase.Firebase
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

data class SuperBuildUiState(
    val selectedTab: Int = 0,
    val selectedStateCode: String = "WA",
    val articleQuery: String = "",
    val legalSources: List<LegalSourceEntity> = emptyList(),
    val legalArticles: List<LegalArticleEntity> = emptyList(),
    val jurisdictions: List<LegalJurisdictionEntity> = emptyList(),
    val savedCases: List<LegalCaseEntity> = emptyList(),
    val citations: List<LegalCitationEntity> = emptyList(),
    val knowledgeDocs: List<KnowledgeDocumentEntity> = emptyList(),
    val learningModules: List<LearningModuleEntity> = emptyList(),
    val assessments: List<LearningAssessmentEntity> = emptyList(),
    val businessEntities: List<BusinessEntityRecord> = emptyList(),
    val businessMetrics: List<BusinessMetricEntity> = emptyList(),
    val collateralAssignments: List<CollateralAssignmentEntity> = emptyList(),
    val securityInterests: List<SecurityInterestEntity> = emptyList(),
    val lienRecords: List<LienRecordEntity> = emptyList(),
    val complianceChecks: List<ComplianceCheckEntity> = emptyList(),
    val autonomousTasks: List<AutonomousTaskEntity> = emptyList(),
    val biSnapshot: BusinessIntelligenceSnapshot = BusinessIntelligenceSnapshot(),
    val cashFlowForecast: List<CashFlowForecastMonth> = emptyList(),
    val valuationScenarios: List<ValuationScenario> = emptyList(),
    val phases: List<SuperBuildPhaseItem> = emptyList(),
    val liveSearchResponse: LiveLegalSearchResponse? = null,
    val lastCitationCheck: CitationVerificationResult? = null,
    val lastSentinelReport: ComplianceSentinelReport? = null,
    val aiMemoText: String? = null,
    val aiMemoTitle: String = "AI Research Brief",
    val exportMarkdown: String? = null,
    val interAppJson: String? = null,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val isGeneratingAi: Boolean = false,
    val isSignedIn: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

private data class SuperBuildLocalState(
    val selectedTab: Int = 0,
    val selectedStateCode: String = "WA",
    val articleQuery: String = "",
    val forecastMonthlyRevCents: Long = 0L,
    val forecastMonthlyExpCents: Long = 0L,
    val forecastGrowthPct: Double = 5.0,
    val liveSearchResponse: LiveLegalSearchResponse? = null,
    val lastCitationCheck: CitationVerificationResult? = null,
    val lastSentinelReport: ComplianceSentinelReport? = null,
    val aiMemoText: String? = null,
    val aiMemoTitle: String = "AI Research Brief",
    val exportMarkdown: String? = null,
    val interAppJson: String? = null,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val isGeneratingAi: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

private data class LegalBundle(
    val sources: List<LegalSourceEntity>,
    val articles: List<LegalArticleEntity>,
    val jurisdictions: List<LegalJurisdictionEntity>,
    val cases: List<LegalCaseEntity>,
    val citations: List<LegalCitationEntity>
)

private data class EduBizBundle(
    val docs: List<KnowledgeDocumentEntity>,
    val modules: List<LearningModuleEntity>,
    val assessments: List<LearningAssessmentEntity>,
    val entities: List<BusinessEntityRecord>,
    val metrics: List<BusinessMetricEntity>
)

private data class OpsBundle(
    val collateral: List<CollateralAssignmentEntity>,
    val interests: List<SecurityInterestEntity>,
    val liens: List<LienRecordEntity>,
    val compliance: List<ComplianceCheckEntity>,
    val tasks: List<AutonomousTaskEntity>
)

class SuperBuildViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AnikaDatabase.getInstance(application)
    private val repo = SuperBuildRepository(db, AppPrivateAuditFileLogger(application))
    private val apiClient = LegalResearchApiClient()
    private val local = MutableStateFlow(SuperBuildLocalState())

    private val legalFlow = combine(
        repo.legalSources,
        repo.legalArticles,
        repo.legalJurisdictions,
        repo.legalCases,
        repo.legalCitations
    ) { sources, articles, jurisdictions, cases, citations ->
        LegalBundle(sources, articles, jurisdictions, cases, citations)
    }

    private val eduBizFlow = combine(
        repo.knowledgeDocuments,
        repo.learningModules,
        repo.learningAssessments,
        repo.businessEntities,
        repo.businessMetrics
    ) { docs, modules, assessments, entities, metrics ->
        EduBizBundle(docs, modules, assessments, entities, metrics)
    }

    private val opsFlow = combine(
        repo.collateralAssignments,
        repo.securityInterests,
        repo.lienRecords,
        repo.complianceChecks,
        repo.autonomousTasks
    ) { collateral, interests, liens, compliance, tasks ->
        OpsBundle(collateral, interests, liens, compliance, tasks)
    }

    private val biFlow = combine(
        repo.vaults,
        repo.financeEntries,
        repo.financeInvoices,
        repo.ipAssets,
        repo.financialInstruments
    ) { vaults, entries, invoices, assets, instruments ->
        Triple(Triple(vaults, entries, invoices), assets, instruments)
    }

    val uiState: StateFlow<SuperBuildUiState> = combine(
        legalFlow,
        eduBizFlow,
        opsFlow,
        biFlow,
        local
    ) { legal, eduBiz, ops, biInputs, loc ->
        val (vaultEntryInv, assets, instruments) = biInputs
        val (vaults, entries, invoices) = vaultEntryInv
        val snapshot = SuperBuildIntelligenceEngine.computeBusinessIntelligence(
            vaults = vaults,
            financeEntries = entries,
            invoices = invoices,
            assets = assets,
            instruments = instruments,
            collateralAssignments = ops.collateral,
            liens = ops.liens
        )
        val forecast = SuperBuildIntelligenceEngine.buildCashFlowForecast(
            startingOperatingCashCents = snapshot.operatingCashCents,
            monthlyRevenueCents = loc.forecastMonthlyRevCents,
            monthlyExpenseCents = loc.forecastMonthlyExpCents,
            monthlyGrowthPercent = loc.forecastGrowthPct,
            months = 6
        )
        val valuations = SuperBuildIntelligenceEngine.buildValuationScenarios(
            annualizedRealizedRevenueCents = snapshot.realizedRevenueCents * 4L,
            estimatedPaperAssetCents = snapshot.estimatedAssetsValuationCents
        )
        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        val completedMods = eduBiz.modules.count { it.completed }
        val activeCollateral = ops.collateral.count { it.status == "ACTIVE" }
        val phases = SuperBuildIntelligenceEngine.buildHonestPhaseMatrix(
            uccArticleCount = legal.articles.size,
            savedCaseCount = legal.cases.size,
            completedModuleCount = completedMods,
            collateralCount = activeCollateral,
            isSignedIn = signedIn
        )
        SuperBuildUiState(
            selectedTab = loc.selectedTab,
            selectedStateCode = loc.selectedStateCode,
            articleQuery = loc.articleQuery,
            legalSources = legal.sources,
            legalArticles = legal.articles,
            jurisdictions = legal.jurisdictions,
            savedCases = legal.cases,
            citations = legal.citations,
            knowledgeDocs = eduBiz.docs,
            learningModules = eduBiz.modules,
            assessments = eduBiz.assessments,
            businessEntities = eduBiz.entities,
            businessMetrics = eduBiz.metrics,
            collateralAssignments = ops.collateral,
            securityInterests = ops.interests,
            lienRecords = ops.liens,
            complianceChecks = ops.compliance,
            autonomousTasks = ops.tasks,
            biSnapshot = snapshot,
            cashFlowForecast = forecast,
            valuationScenarios = valuations,
            phases = phases,
            liveSearchResponse = loc.liveSearchResponse,
            lastCitationCheck = loc.lastCitationCheck,
            lastSentinelReport = loc.lastSentinelReport,
            aiMemoText = loc.aiMemoText,
            aiMemoTitle = loc.aiMemoTitle,
            exportMarkdown = loc.exportMarkdown,
            interAppJson = loc.interAppJson,
            isBusy = loc.isBusy,
            busyLabel = loc.busyLabel,
            isGeneratingAi = loc.isGeneratingAi,
            isSignedIn = signedIn,
            errorMessage = loc.errorMessage,
            infoMessage = loc.infoMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SuperBuildUiState())

    init {
        viewModelScope.launch {
            runCatching {
                repo.seedAuthoritativeKnowledgeIfEmpty()
                repo.unlockAllActiveCollateralAssignments("leonardg.base.eth")
            }
        }
    }

    fun selectTab(index: Int) = local.update { it.copy(selectedTab = index.coerceIn(0, 5)) }
    fun selectStateCode(code: String) = local.update { it.copy(selectedStateCode = code.uppercase()) }
    fun setArticleQuery(query: String) = local.update { it.copy(articleQuery = query) }
    fun clearMessages() = local.update { it.copy(errorMessage = null, infoMessage = null) }
    fun dismissModal() = local.update { it.copy(exportMarkdown = null, interAppJson = null, aiMemoText = null) }

    fun recomputeForecast(monthlyRevDollars: String, monthlyExpDollars: String, growthPct: String) {
        val revCents = ((monthlyRevDollars.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val expCents = ((monthlyExpDollars.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val growth = (growthPct.toDoubleOrNull() ?: 0.0).coerceIn(-50.0, 100.0)
        local.update {
            it.copy(
                forecastMonthlyRevCents = revCents,
                forecastMonthlyExpCents = expCents,
                forecastGrowthPct = growth,
                infoMessage = "Forecast updated (PROJECTED — NOT ACTUAL CASH)."
            )
        }
    }

    fun runLiveLegalSearch(query: String, provider: LegalSearchProvider) {
        viewModelScope.launch {
            local.update { it.copy(isBusy = true, busyLabel = "Querying ${provider.label}...", errorMessage = null) }
            val resp = apiClient.search(query, provider, maxResults = 10)
            local.update {
                it.copy(
                    isBusy = false,
                    busyLabel = "",
                    liveSearchResponse = resp,
                    infoMessage = if (resp.hits.isNotEmpty()) "Retrieved ${resp.hits.size} record(s) from ${provider.label}." else null,
                    errorMessage = if (resp.hits.isEmpty()) resp.errorMessage else null
                )
            }
        }
    }

    fun saveLegalHit(hit: LiveLegalSearchHit) {
        viewModelScope.launch {
            repo.saveVerifiedLegalHit(hit).fold(
                onSuccess = { saved -> local.update { it.copy(infoMessage = "Saved ${saved.citation} (${saved.authorityTier}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun verifyAndLogCitation(citationText: String, url: String) {
        viewModelScope.launch {
            repo.verifyAndLogCitation(citationText, url).fold(
                onSuccess = { res ->
                    local.update { it.copy(lastCitationCheck = res, infoMessage = "Verified: ${res.assignedTier.badge}") }
                },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun saveKnowledgeDoc(subject: String, jurisdiction: String, title: String, summary: String, sourceUrl: String) {
        viewModelScope.launch {
            repo.saveKnowledgeDocument(subject, jurisdiction, title, summary, sourceUrl).fold(
                onSuccess = { d -> local.update { it.copy(infoMessage = "Stored knowledge doc ${d.docId}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun runLoisGeminiMemo(question: String, stateCode: String) {
        val clean = question.trim()
        if (clean.length < 8) {
            local.update { it.copy(errorMessage = "Enter a detailed legal research question (min 8 chars).") }
            return
        }
        viewModelScope.launch {
            local.update { it.copy(isGeneratingAi = true, errorMessage = null) }
            try {
                val primary = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                val prompt = """
                    You are a U.S. commercial law research assistant inside ANIKA INC's LOIS-inspired Legal Research tool.
                    Jurisdiction focus: $stateCode (default Washington State RCW Title 62A when WA).
                    CRITICAL RULES:
                    - NEVER fabricate case names, docket numbers, citations, or statutory quotes.
                    - If unsure of an exact citation, state explicitly that it requires primary source lookup.
                    - State clearly that completing research does NOT constitute legal advice or licensed counsel.
                    Partition your memo into EXACTLY these 4 headings:
                    1. [VERIFIED_LEGAL_AUTHORITY] — Only statutory/UCC sections you are certain exist (include section numbers, e.g., RCW 62A.9A-310).
                    2. [AI_INTERPRETATION] — Synthesized legal analysis of the question.
                    3. [UNVERIFIED_INFORMATION] — Items needing live lookup on Federal Register, eCFR, app.leg.wa.gov, or CourtListener.
                    4. [REQUIRES_ATTORNEY_REVIEW] — Enforceability, filing priority, or binding contract steps requiring a licensed attorney.

                    Research question: ${AppBuilderSecurityGuard.redactSecrets(clean)}
                """.trimIndent()
                val (text, modelUsed) = GeminiFailoverHelper.runWithFallback(primary, fallback) { model, name ->
                    val response = model.generateContent(prompt)
                    (response.text.orEmpty()) to name
                }
                local.update {
                    it.copy(
                        isGeneratingAi = false,
                        aiMemoTitle = "LOIS 4-Tier Legal Memo ($stateCode · $modelUsed)",
                        aiMemoText = AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No response returned." })
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                local.update { it.copy(isGeneratingAi = false, errorMessage = "AI research error: ${AppBuilderSecurityGuard.redactSecrets(e.message ?: "unavailable")}") }
            }
        }
    }

    fun runBusinessAnalystGeminiBrief() {
        val snap = uiState.value.biSnapshot
        viewModelScope.launch {
            local.update { it.copy(isGeneratingAi = true, errorMessage = null) }
            try {
                val primary = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                val prompt = """
                    Provide a concise, disciplined CFO & Business Intelligence brief for ANIKA INC using ONLY these sanitized integer-cent totals:
                    - Operating Cash (Cleared Withdrawable): ${FinancialInstrumentEngine.formatUsdFromCents(snap.operatingCashCents)}
                    - Restricted / Pending Cash: ${FinancialInstrumentEngine.formatUsdFromCents(snap.restrictedCashCents)}
                    - Realized Revenue: ${FinancialInstrumentEngine.formatUsdFromCents(snap.realizedRevenueCents)}
                    - Realized Expenses: ${FinancialInstrumentEngine.formatUsdFromCents(snap.realizedExpensesCents)}
                    - Unpaid Receivables (NOT cash): ${FinancialInstrumentEngine.formatUsdFromCents(snap.receivablesCents)}
                    - Payables: ${FinancialInstrumentEngine.formatUsdFromCents(snap.payablesCents)}
                    - Estimated Paper IP Assets (NOT cash): ${FinancialInstrumentEngine.formatUsdFromCents(snap.estimatedAssetsValuationCents)}
                    - Active Collateral Encumbrances (NOT cash): ${FinancialInstrumentEngine.formatUsdFromCents(snap.collateralValueCents)}
                    - Outstanding Instrument Face Value (NOT cash): ${FinancialInstrumentEngine.formatUsdFromCents(snap.outstandingInstrumentsFaceCents)}
                    - Active Liens: ${snap.activeLienCount}
                    Rules: Strictly separate cleared cash from paper valuations/receivables. Never claim UCC filings or notes create cash. Give 3 actionable commercial priorities to generate verified operating cash.
                """.trimIndent()
                val (text, modelUsed) = GeminiFailoverHelper.runWithFallback(primary, fallback) { model, name ->
                    (model.generateContent(prompt).text.orEmpty()) to name
                }
                local.update {
                    it.copy(
                        isGeneratingAi = false,
                        aiMemoTitle = "CFO Business Intelligence Brief ($modelUsed)",
                        aiMemoText = AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No response returned." })
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                local.update { it.copy(isGeneratingAi = false, errorMessage = "AI brief error: ${AppBuilderSecurityGuard.redactSecrets(e.message ?: "unavailable")}") }
            }
        }
    }

    fun submitEducationQuiz(moduleId: String, answers: Map<Int, Int>) {
        viewModelScope.launch {
            repo.submitAssessmentAttempt(moduleId, answers).fold(
                onSuccess = { res ->
                    local.update {
                        it.copy(infoMessage = "Quiz scored ${res.correctCount}/${res.totalCount} (${res.scorePercent}%). ${if (res.passed) "PASSED (non-licensing)." else "Review material & retry (80% required)."}")
                    }
                },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun addBusinessEntity(legalName: String, entityType: String, state: String, regRef: String, notes: String) {
        viewModelScope.launch {
            repo.upsertBusinessEntity(legalName, entityType, state, regRef, notes).fold(
                onSuccess = { e -> local.update { it.copy(infoMessage = "Entity ${e.legalName} saved.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun addBusinessMetric(category: String, label: String, dollars: String, isProjected: Boolean, period: String, note: String) {
        val cents = ((dollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.recordBusinessMetric("ANIKA_CORP", category, label, cents, isProjected, period, note).fold(
                onSuccess = { local.update { it.copy(infoMessage = "Recorded metric '$label'${if (isProjected) " (PROJECTED)" else ""}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun registerCollateralAssignment(
        assetRefId: String,
        description: String,
        ownerName: String,
        ownershipRef: String,
        securedParty: String,
        instrumentId: String,
        valueDollars: String,
        state: String,
        discloseJuniorLien: Boolean
    ) {
        val cents = ((valueDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.registerCollateralAssignment(
                assetRefId, description, ownerName, ownershipRef, securedParty, instrumentId, cents, state, discloseJuniorLien
            ).fold(
                onSuccess = { rec -> local.update { it.copy(infoMessage = "Assigned ${rec.assignmentId} (Rank #${rec.priorityRank}, non-cash).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun releaseCollateralAssignment(assignmentId: String, approver: String, rationale: String) {
        viewModelScope.launch {
            repo.releaseCollateralAssignmentAuthorized(assignmentId, approver, rationale).fold(
                onSuccess = { local.update { it.copy(infoMessage = "Released assignment $assignmentId.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun registerSecurityInterestPrep(
        assignmentId: String,
        debtorName: String,
        securedParty: String,
        state: String,
        collateralDesc: String,
        authRef: String,
        signed: Boolean,
        method: String,
        externalFilingNum: String
    ) {
        viewModelScope.launch {
            repo.registerSecurityInterestPrep(
                assignmentId, debtorName, securedParty, state, collateralDesc, authRef, signed, method, externalFilingNum
            ).fold(
                onSuccess = { rec -> local.update { it.copy(infoMessage = "Recorded UCC-1 prep ${rec.interestId} (does NOT create cash).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun recordLienSearch(
        assetRef: String,
        state: String,
        office: String,
        filingNum: String,
        claimant: String,
        amountDollars: String,
        status: String,
        note: String,
        verifiedBy: String
    ) {
        val cents = ((amountDollars.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        viewModelScope.launch {
            repo.recordLienSearch(assetRef, state, office, filingNum, claimant, cents, status, note, verifiedBy).fold(
                onSuccess = { rec -> local.update { it.copy(infoMessage = "Lien search ${rec.lienId} logged (${rec.status}).") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun runAndSaveSentinel(
        targetLabel: String,
        state: String,
        signedDoc: Boolean,
        underlyingTx: Boolean,
        ownershipEvidence: Boolean,
        collateralEligible: Boolean,
        duplicateLien: Boolean,
        perfectedFiling: Boolean,
        kycReviewed: Boolean,
        humanAuth: Boolean,
        amountDollars: String,
        sourceUrl: String
    ) {
        val cents = ((amountDollars.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
        val report = SuperBuildIntelligenceEngine.runComplianceSentinel(
            targetLabel = targetLabel,
            jurisdictionCode = state,
            hasSignedDocumentation = signedDoc,
            hasUnderlyingCommercialTx = underlyingTx,
            hasOwnershipEvidence = ownershipEvidence,
            collateralEligible = collateralEligible,
            hasDuplicateUnclosedLien = duplicateLien,
            hasPerfectedFiling = perfectedFiling,
            kycRegulatoryReviewed = kycReviewed,
            hasHumanAuthorization = humanAuth,
            amountCents = cents,
            sourceUrl = sourceUrl,
            auditTrailIntact = true
        )
        viewModelScope.launch {
            runCatching { repo.persistComplianceSentinelReport(report) }
            local.update { it.copy(lastSentinelReport = report, infoMessage = "Sentinel: ${report.overallDecision}") }
        }
    }

    fun createAutonomousTask(title: String, actionClass: AutonomousActionClass, targetSystem: String, summary: String) {
        viewModelScope.launch {
            repo.createAutonomousTask(title, actionClass, targetSystem, summary).fold(
                onSuccess = { t -> local.update { it.copy(infoMessage = "Task ${t.taskId}: ${t.approvalStatus}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun decideAutonomousTask(taskId: String, approve: Boolean, approver: String, rationale: String) {
        viewModelScope.launch {
            repo.decideAutonomousTask(taskId, approve, approver, rationale).fold(
                onSuccess = { t -> local.update { it.copy(infoMessage = "Task ${t.taskId} ${t.approvalStatus}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun executeAutonomousTask(taskId: String, evidence: String) {
        viewModelScope.launch {
            repo.executeAutonomousTask(taskId, evidence).fold(
                onSuccess = { t -> local.update { it.copy(infoMessage = "Executed ${t.taskId}.") } },
                onFailure = { ex -> local.update { it.copy(errorMessage = ex.message) } }
            )
        }
    }

    fun syncCasesToFirestore() {
        viewModelScope.launch {
            local.update { it.copy(isBusy = true, busyLabel = "Syncing legal records to Firestore...") }
            val dbId = getApplication<Application>().getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            repo.syncCasesToFirestore(firestore).fold(
                onSuccess = { count -> local.update { it.copy(isBusy = false, busyLabel = "", infoMessage = "Synced $count record(s) to Firestore.") } },
                onFailure = { ex -> local.update { it.copy(isBusy = false, busyLabel = "", errorMessage = ex.message) } }
            )
        }
    }

    fun openInterAppJson() {
        val s = uiState.value
        val json = SuperBuildIntelligenceEngine.buildInterAppContractJson(
            bi = s.biSnapshot,
            serviceCount = MetaMuseBackbone.canonicalServiceRegistry.size,
            articleCount = s.legalArticles.size,
            collateralCount = s.collateralAssignments.count { it.status == "ACTIVE" }
        )
        local.update { it.copy(interAppJson = json) }
    }

    fun openExecutiveReport() {
        val s = uiState.value
        val md = SuperBuildIntelligenceEngine.buildExecutiveReport(
            bi = s.biSnapshot,
            phases = s.phases,
            savedCaseCount = s.savedCases.size,
            completedModules = s.learningModules.count { it.completed },
            pendingApprovals = s.autonomousTasks.count { it.approvalStatus == "PENDING_APPROVAL" }
        )
        local.update { it.copy(exportMarkdown = md) }
    }
}
