package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.SuperBuildRepository
import com.example.data.local.UniversalVaultAccountEntity
import com.example.domain.AuthorityTier
import com.example.domain.AutonomousActionClass
import com.example.domain.ExtendedCommercialInstrumentCategory
import com.example.domain.MetaMuseBackbone
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.domain.UccKnowledgeCatalog
import com.example.domain.UniversalVaultType
import com.example.network.LegalResearchApiClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SuperBuildAcceptanceTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: SuperBuildRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SuperBuildRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testUccCatalogArticlesAndSevenStateComparison() = runBlocking {
        repo.seedAuthoritativeKnowledgeIfEmpty()

        val articles = repo.legalArticles.first()
        val states = repo.legalJurisdictions.first()
        val sources = repo.legalSources.first()
        val modules = repo.learningModules.first()

        assertEquals(14, articles.size)
        assertEquals(7, states.size)
        assertTrue(sources.size >= 6)
        assertEquals(12, modules.size)

        // Verify Article 6 repeal status & Article 12 CER effective date in WA RCW Title 62A
        val art6 = articles.first { it.articleCode.contains("6") }
        assertTrue(
            art6.officialStatus.contains("REPEAL", ignoreCase = true) ||
                art6.scopeSummary.contains("repeal", ignoreCase = true) ||
                art6.waSpecificDifferences.contains("repeal", ignoreCase = true)
        )
        val art12 = articles.first { it.articleCode.contains("12") }
        assertTrue(art12.waRcwChapter.contains("62A.12"))
        assertTrue(
            art12.effectiveDateNote.contains("2024") ||
                UccKnowledgeCatalog.stateProfiles.first { it.stateCode == "WA" }.article12EffectiveDate.contains("2024-01-01")
        )

        // Compare WA, CA (Art. 6), NY (non-UETA ESRA)
        val wa = states.first { it.stateCode == "WA" }
        val ca = states.first { it.stateCode == "CA" }
        val ny = states.first { it.stateCode == "NY" }
        assertTrue(wa.statutoryCodification.contains("62A"))
        assertTrue(wa.article12EffectiveDate.contains("2024-01-01"))
        assertTrue(ca.article6Status.contains("Active", ignoreCase = true) || ca.article6Status.contains("Retained", ignoreCase = true) || ca.article6Status.contains("Div", ignoreCase = true))
        assertFalse(ny.uetaAdopted)

        // Verify zero fake cases or financial records were seeded
        assertTrue(repo.legalCases.first().isEmpty())
        assertTrue(repo.collateralAssignments.first().isEmpty())
        assertTrue(repo.autonomousTasks.first().isEmpty())
    }

    @Test
    fun testCitationUrlProvenanceAndFourTierLabels() = runBlocking {
        val waOk = SuperBuildIntelligenceEngine.verifyCitationUrl("https://app.leg.wa.gov/rcw/default.aspx?Cite=62A")
        assertTrue(waOk.isHttps)
        assertTrue(waOk.isAuthoritativeHost)
        assertEquals(AuthorityTier.VERIFIED_LEGAL_AUTHORITY, waOk.assignedTier)

        val insecureHttp = SuperBuildIntelligenceEngine.verifyCitationUrl("http://app.leg.wa.gov/rcw/default.aspx?Cite=62A")
        assertFalse(insecureHttp.isHttps)
        assertEquals(AuthorityTier.UNVERIFIED_INFORMATION, insecureHttp.assignedTier)

        val untrusted = SuperBuildIntelligenceEngine.verifyCitationUrl("https://random-blog.example.com/ucc-tips")
        assertTrue(untrusted.isHttps)
        assertFalse(untrusted.isAuthoritativeHost)
        assertEquals(AuthorityTier.UNVERIFIED_INFORMATION, untrusted.assignedTier)

        val blank = SuperBuildIntelligenceEngine.verifyCitationUrl("")
        assertEquals(AuthorityTier.UNVERIFIED_INFORMATION, blank.assignedTier)

        // Persisted verification log
        val logged = repo.verifyAndLogCitation("RCW 62A.12-105", "https://app.leg.wa.gov/rcw/default.aspx?cite=62A.12")
        assertTrue(logged.isSuccess)
        assertEquals(1, repo.legalCitations.first().size)
    }

    @Test
    fun testLiveLegalApiParsersAndZeroFabricatedFallback() {
        val frJson = """
            {
              "results": [
                {
                  "document_number": "2026-01234",
                  "title": "Electronic Funds Transfer Regulation Notice",
                  "citation": "91 FR 1001",
                  "publication_date": "2026-02-10",
                  "abstract": "<p>Guidance on commercial payment rules.</p>",
                  "html_url": "https://www.federalregister.gov/documents/2026/02/10/2026-01234/notice"
                }
              ]
            }
        """.trimIndent()
        val frHits = LegalResearchApiClient.parseFederalRegisterJson(frJson)
        assertEquals(1, frHits.size)
        assertEquals("91 FR 1001", frHits.first().citation)
        assertEquals(AuthorityTier.VERIFIED_LEGAL_AUTHORITY, frHits.first().authorityTier)
        assertFalse(frHits.first().excerpt.contains("<p>"))

        val ecfrJson = """
            {
              "results": [
                {
                  "hierarchy_headings": {"title": "Title 12", "section": "§ 229.10"},
                  "headings": {"section": "Next-day availability"},
                  "starts_on": "2025-07-01",
                  "full_text_excerpt": "<b>Funds</b> deposited in an account."
                }
              ]
            }
        """.trimIndent()
        val ecfrHits = LegalResearchApiClient.parseEcfrJson(ecfrJson)
        assertEquals(1, ecfrHits.size)
        assertEquals("12 CFR § 229.10", ecfrHits.first().citation)
        assertEquals("https://www.ecfr.gov/current/title-12/section-229.10", ecfrHits.first().canonicalUrl)

        val clJson = """
            {
              "results": [
                {
                  "cluster_id": "998877",
                  "caseName": "Acme Commercial Bank v. Cascade Builders",
                  "absolute_url": "/opinion/998877/acme-v-cascade/",
                  "citation": ["123 F.4th 456"],
                  "court": "Court of Appeals for the Ninth Circuit",
                  "dateFiled": "2025-09-12",
                  "snippet": "Holding on <em>UCC Article 9</em> priority."
                }
              ]
            }
        """.trimIndent()
        val clHits = LegalResearchApiClient.parseCourtListenerJson(clJson)
        assertEquals(1, clHits.size)
        assertEquals("123 F.4th 456", clHits.first().citation)
        assertTrue(clHits.first().canonicalUrl.startsWith("https://www.courtlistener.com/"))

        // Malformed JSON must return empty lists — zero fabricated cases
        assertTrue(LegalResearchApiClient.parseFederalRegisterJson("{broken").isEmpty())
        assertTrue(LegalResearchApiClient.parseEcfrJson("not json").isEmpty())
        assertTrue(LegalResearchApiClient.parseCourtListenerJson("").isEmpty())
    }

    @Test
    fun testAllElevenExtendedCommercialInstrumentCategoriesMapped() {
        val all = ExtendedCommercialInstrumentCategory.entries
        assertEquals(11, all.size)
        assertTrue(all.all { it.displayName.isNotBlank() && it.primaryUccArticles.isNotBlank() && it.enforceabilityNote.isNotBlank() })
    }

    @Test
    fun testCollateralDoublePledgePreventionAndAuthorizedRelease() = runBlocking {
        // Missing ownership reference blocked
        val unverified = repo.registerCollateralAssignment(
            assetRefId = "ASSET-EQ-1",
            assetDescription = "Mastering Console",
            ownerName = "ANIKA INC",
            ownershipEvidenceRef = "x",
            securedPartyName = "Pacific Bank",
            linkedInstrumentId = "INST-1",
            encumberedValueCents = 2_500_000L,
            jurisdictionState = "WA",
            discloseJuniorLien = false
        )
        assertTrue(unverified.isFailure)

        // First active pledge succeeds with rank #1
        val first = repo.registerCollateralAssignment(
            assetRefId = "ASSET-EQ-1",
            assetDescription = "Mastering Console",
            ownerName = "ANIKA INC",
            ownershipEvidenceRef = "BOS-2026-0042",
            securedPartyName = "Pacific Bank",
            linkedInstrumentId = "INST-1",
            encumberedValueCents = 2_500_000L,
            jurisdictionState = "WA",
            discloseJuniorLien = false
        ).getOrThrow()
        assertEquals(1, first.priorityRank)
        assertFalse(first.juniorLienDisclosed)

        // Undisclosed duplicate pledge BLOCKED
        val dupBlocked = repo.registerCollateralAssignment(
            assetRefId = "ASSET-EQ-1",
            assetDescription = "Mastering Console",
            ownerName = "ANIKA INC",
            ownershipEvidenceRef = "BOS-2026-0042",
            securedPartyName = "Second Lender LLC",
            linkedInstrumentId = "INST-2",
            encumberedValueCents = 1_000_000L,
            jurisdictionState = "WA",
            discloseJuniorLien = false
        )
        assertTrue(dupBlocked.isFailure)
        assertTrue(dupBlocked.exceptionOrNull()?.message?.contains("Double-pledging blocked") == true)

        // Disclosed junior lien allowed as rank #2
        val junior = repo.registerCollateralAssignment(
            assetRefId = "ASSET-EQ-1",
            assetDescription = "Mastering Console",
            ownerName = "ANIKA INC",
            ownershipEvidenceRef = "BOS-2026-0042",
            securedPartyName = "Second Lender LLC",
            linkedInstrumentId = "INST-2",
            encumberedValueCents = 1_000_000L,
            jurisdictionState = "WA",
            discloseJuniorLien = true
        ).getOrThrow()
        assertEquals(2, junior.priorityRank)
        assertTrue(junior.juniorLienDisclosed)

        // Authorized release clears active status & writes AuthorizationRecord
        val relFirst = repo.releaseCollateralAssignmentAuthorized(
            assignmentId = first.assignmentId,
            approverName = "Leonard Garcia",
            rationale = "Obligation paid in full per bank payoff letter"
        ).getOrThrow()
        assertEquals("RELEASED", relFirst.status)
        assertTrue(repo.authorizationRecords.first().any { it.targetId == first.assignmentId && it.decision == "APPROVED" })

        repo.releaseCollateralAssignmentAuthorized(
            assignmentId = junior.assignmentId,
            approverName = "Leonard Garcia",
            rationale = "Junior lien released after satisfaction"
        ).getOrThrow()

        // New pledge on released asset starts cleanly at rank #1 again
        val repledged = repo.registerCollateralAssignment(
            assetRefId = "ASSET-EQ-1",
            assetDescription = "Mastering Console",
            ownerName = "ANIKA INC",
            ownershipEvidenceRef = "BOS-2026-0042",
            securedPartyName = "Cascade Credit",
            linkedInstrumentId = "INST-3",
            encumberedValueCents = 1_500_000L,
            jurisdictionState = "WA",
            discloseJuniorLien = false
        ).getOrThrow()
        assertEquals(1, repledged.priorityRank)
    }

    @Test
    fun testBusinessIntelligenceStrictCashIsolationAndUcc1PrepDoesNotCreateCash() = runBlocking {
        val now = System.currentTimeMillis()
        db.universalVaultDao().insertIfAbsent(
            UniversalVaultAccountEntity(
                vaultType = UniversalVaultType.SETTLEMENT_VAULT.name,
                displayName = "Settlement Vault",
                availableCents = 500_000L, // $5,000 real liquid cash
                pendingCents = 100_000L, // $1,000 pending
                restrictedCents = 0L,
                lockedCollateralCents = 0L,
                updatedAtMs = now
            )
        )
        db.financeLedgerDao().insert(
            FinanceLedgerEntryEntity(
                entryType = "REVENUE",
                accountCode = "4100",
                accountName = "Services",
                department = "Core",
                counterparty = "Client A",
                amountUsd = 1000.0,
                memo = "Cleared",
                referenceCode = "REV-1",
                status = "RECONCILED",
                entryDateMillis = now,
                createdAt = now
            )
        )
        db.financeLedgerDao().insert(
            FinanceLedgerEntryEntity(
                entryType = "EXPENSE",
                accountCode = "5200",
                accountName = "Hosting",
                department = "Core",
                counterparty = "Cloud Co",
                amountUsd = 250.0,
                memo = "Posted",
                referenceCode = "EXP-1",
                status = "POSTED",
                entryDateMillis = now,
                createdAt = now
            )
        )
        db.financeInvoiceDao().insert(
            FinanceInvoiceEntity(
                invoiceNumber = "INV-UNPAID-1",
                clientName = "Client B",
                clientEmail = "b@example.com",
                department = "Core",
                lineItemDescription = "Unpaid invoice",
                subtotalUsd = 3000.0,
                taxRatePct = 0.0,
                totalUsd = 3000.0,
                paymentTerms = "Net 30",
                status = "SENT",
                issuedAt = now,
                dueAt = now + 86_400_000L
            )
        )
        db.assetDao().insert(
            AssetEntity(
                title = "Master Catalog Paper Appraisal",
                category = "IP_AUDIO",
                valuationUsd = 250_000.0,
                tokenSymbol = "GSMC",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 250.0,
                tokenValueUsd = 250_000.0,
                sha256Digest = "abc123"
            )
        )

        // Register UCC-1 prep — MUST NOT inflate SETTLEMENT_VAULT availableCents
        val prep = repo.registerSecurityInterestPrep(
            assignmentId = "COL-DEMO",
            debtorLegalName = "ANIKA INC",
            securedPartyName = "Cascade Bank",
            debtorLocationState = "WA",
            collateralDescription = "Studio audio processing equipment",
            debtorAuthorizationRef = "AUTH-RES-2026-1",
            securityAgreementSigned = true,
            perfectionMethod = "UCC1_FILING",
            externalFilingNumber = ""
        ).getOrThrow()
        assertFalse(prep.isLegallyPerfectedExternal)
        assertTrue(prep.noticeText.contains("does NOT create a bank balance"))

        val vaultAfter = db.universalVaultDao().getByType(UniversalVaultType.SETTLEMENT_VAULT.name)!!
        assertEquals(500_000L, vaultAfter.availableCents)

        val bi = SuperBuildIntelligenceEngine.computeBusinessIntelligence(
            vaults = repo.vaults.first(),
            financeEntries = repo.financeEntries.first(),
            invoices = repo.financeInvoices.first(),
            assets = repo.ipAssets.first(),
            instruments = repo.financialInstruments.first(),
            collateralAssignments = repo.collateralAssignments.first(),
            liens = repo.lienRecords.first()
        )
        assertEquals(500_000L, bi.operatingCashCents)
        assertEquals(100_000L, bi.restrictedCashCents)
        assertEquals(100_000L, bi.realizedRevenueCents)
        assertEquals(25_000L, bi.realizedExpensesCents)
        assertEquals(75_000L, bi.netOperatingIncomeCents)
        assertEquals(300_000L, bi.receivablesCents)
        assertEquals(25_000_000L, bi.estimatedAssetsValuationCents)

        // 6-month forecast & valuation scenarios
        val forecast = SuperBuildIntelligenceEngine.buildCashFlowForecast(500_000L, 100_000L, 50_000L, 10.0, 6)
        assertEquals(6, forecast.size)
        assertTrue(forecast.last().projectedEndingCashCents > 500_000L)

        val scenarios = SuperBuildIntelligenceEngine.buildValuationScenarios(1_200_000L, 25_000_000L)
        assertEquals(3, scenarios.size)
        assertEquals(1_800_000L, scenarios[0].estimatedEnterpriseValueCents)
    }

    @Test
    fun testAutonomousTaskPermissionGateSentinelEducationAndContractJson() = runBlocking {
        // Research runs autonomously without prior human approval
        val research = repo.createAutonomousTask(
            title = "Summarize RCW 62A.12-105 updates",
            actionClass = AutonomousActionClass.RESEARCH_ANALYSIS,
            targetSystem = "Meta Muse",
            summary = "Compare statutory control definition"
        ).getOrThrow()
        assertFalse(research.requiresHumanApproval)
        assertEquals("AUTO_ALLOWED", research.approvalStatus)
        val ranResearch = repo.executeAutonomousTask(research.taskId, "Summary complete").getOrThrow()
        assertEquals("COMPLETED", ranResearch.executionStatus)

        // Legal filing / withdrawal / binding agreement BLOCKED until human approval
        val filing = repo.createAutonomousTask(
            title = "Submit UCC-1 financing statement",
            actionClass = AutonomousActionClass.LEGAL_FILING,
            targetSystem = "WA DOL",
            summary = "External statutory filing"
        ).getOrThrow()
        assertTrue(filing.requiresHumanApproval)
        assertEquals("BLOCKED_NEEDS_APPROVAL", filing.executionStatus)
        assertTrue(repo.executeAutonomousTask(filing.taskId, "attempt bypass").isFailure)

        // Approve explicitly, then execute succeeds
        repo.decideAutonomousTask(
            taskId = filing.taskId,
            approve = true,
            approverName = "Leonard Garcia",
            rationale = "Reviewed signed debtor authorization under RCW 62A.9A-509"
        ).getOrThrow()
        val doneFiling = repo.executeAutonomousTask(filing.taskId, "Filed externally with ref #2026-9981").getOrThrow()
        assertEquals("COMPLETED", doneFiling.executionStatus)

        // 11-point Compliance Sentinel
        val report = SuperBuildIntelligenceEngine.runComplianceSentinel(
            targetLabel = "Facility A",
            jurisdictionCode = "WA",
            hasSignedDocumentation = true,
            hasUnderlyingCommercialTx = true,
            hasOwnershipEvidence = true,
            collateralEligible = true,
            hasDuplicateUnclosedLien = false,
            hasPerfectedFiling = true,
            kycRegulatoryReviewed = true,
            hasHumanAuthorization = true,
            amountCents = 100_000L,
            sourceUrl = "https://app.leg.wa.gov/rcw/default.aspx?Cite=62A",
            auditTrailIntact = true
        )
        assertEquals(11, report.checks.size)
        assertEquals("APPROVED_FOR_REVIEW", report.overallDecision)
        assertEquals(64, report.digestSha256.length)
        repo.persistComplianceSentinelReport(report)
        assertTrue(db.auditLogDao().observeAll().first().any { it.action == "COMPLIANCE_SENTINEL" })

        // Graded education quiz (>= 80% marks passed, non-licensing notice intact)
        assertTrue(SuperBuildIntelligenceEngine.EDUCATION_NON_LICENSE_NOTICE.contains("does NOT make Meta Muse a licensed attorney"))
        val attempt = repo.submitAssessmentAttempt("EDU_01_COMM_LAW", mapOf(0 to 1, 1 to 1)).getOrThrow()
        assertEquals(100, attempt.scorePercent)
        assertTrue(attempt.passed)
        assertTrue(repo.learningModules.first().first { it.moduleId == "EDU_01_COMM_LAW" }.completed)

        // Inter-app contract JSON
        val bi = SuperBuildIntelligenceEngine.computeBusinessIntelligence(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        val json = JSONObject(
            SuperBuildIntelligenceEngine.buildInterAppContractJson(
                bi = bi,
                serviceCount = MetaMuseBackbone.canonicalServiceRegistry.size,
                articleCount = 14,
                collateralCount = 0
            )
        )
        assertEquals("anika.metamuse.superbuild.v1", json.getString("schemaVersion"))
        assertTrue(json.getBoolean("separateAppDeploymentsPreserved"))
        assertEquals(45, json.getInt("canonicalServiceCount"))
    }

    @Test
    fun testNonDestructiveMigration8To9PreservesV8Rows() {
        val dbName = "test_migration_8_9.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS universal_vault_accounts (vaultType TEXT PRIMARY KEY NOT NULL, displayName TEXT NOT NULL, availableCents INTEGER NOT NULL, pendingCents INTEGER NOT NULL, restrictedCents INTEGER NOT NULL, lockedCollateralCents INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO universal_vault_accounts VALUES ('SETTLEMENT_VAULT', 'Settlement Vault', 42000, 0, 0, 0, 1000)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val sqliteDb = helper.writableDatabase
        AnikaDatabase.MIGRATION_8_9.migrate(sqliteDb)

        sqliteDb.query("SELECT availableCents FROM universal_vault_accounts WHERE vaultType = 'SETTLEMENT_VAULT'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(42_000L, c.getLong(0))
        }

        val expectedTables = listOf(
            "legal_sources",
            "legal_articles",
            "legal_jurisdictions",
            "legal_cases",
            "legal_citations",
            "knowledge_documents",
            "learning_modules",
            "learning_assessments",
            "business_entities",
            "business_metrics",
            "collateral_assignments",
            "security_interests",
            "lien_records",
            "compliance_checks",
            "authorization_records",
            "autonomous_tasks"
        )
        expectedTables.forEach { tbl ->
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Expected table $tbl after MIGRATION_8_9", c.moveToFirst())
            }
        }
        sqliteDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
