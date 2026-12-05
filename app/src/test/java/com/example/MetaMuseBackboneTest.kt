package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.MuseGovernanceGateEntity
import com.example.data.local.MuseMemoryEntity
import com.example.data.local.MuseTaskEntity
import com.example.domain.MetaMuseBackbone
import com.example.domain.MuseCapabilityStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MetaMuseBackboneTest {

    private lateinit var db: AnikaDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testStatusTransitionEvidenceRequirement() {
        // PLANNED and OPERATIONAL allow empty evidence
        assertTrue(MetaMuseBackbone.validateStatusTransition(MuseCapabilityStatus.PLANNED, null).isSuccess)
        assertTrue(MetaMuseBackbone.validateStatusTransition(MuseCapabilityStatus.OPERATIONAL, "").isSuccess)

        // TESTED rejects blank or short evidence
        val shortTested = MetaMuseBackbone.validateStatusTransition(MuseCapabilityStatus.TESTED, "short")
        assertTrue(shortTested.isFailure)
        assertTrue(shortTested.exceptionOrNull()?.message?.contains("Mandatory real execution") == true)

        // TESTED accepts substantiated evidence >= 8 chars
        val validTested = MetaMuseBackbone.validateStatusTransition(
            MuseCapabilityStatus.TESTED,
            "17 unit tests passed in NewToolsEnginesTest"
        )
        assertTrue(validTested.isSuccess)

        // VERIFIED rejects blank evidence
        val blankVerified = MetaMuseBackbone.validateStatusTransition(MuseCapabilityStatus.VERIFIED, "   ")
        assertTrue(blankVerified.isFailure)

        // VERIFIED accepts verified execution hash
        val validVerified = MetaMuseBackbone.validateStatusTransition(
            MuseCapabilityStatus.VERIFIED,
            "Executed in testDebugUnitTest exit 0 on 2026-12-05"
        )
        assertTrue(validVerified.isSuccess)
    }

    @Test
    fun testSentinelAdGovernancePolicy() {
        // Rejects blank approver
        val noApprover = MetaMuseBackbone.validateAdGovernanceUnpause("", "Valid business rationale exceeding 15 chars")
        assertTrue(noApprover.isFailure)

        // Rejects short rationale (< 15 chars)
        val shortRationale = MetaMuseBackbone.validateAdGovernanceUnpause("Leonard Garcia", "Too brief")
        assertTrue(shortRationale.isFailure)

        // Accepts valid human authorization
        val validAuth = MetaMuseBackbone.validateAdGovernanceUnpause(
            "Leonard Garcia",
            "Approved for specialized B2B partnership release"
        )
        assertTrue(validAuth.isSuccess)
    }

    @Test
    fun testFinancialSegregationLogic() {
        val summary = MetaMuseBackbone.computeFinancialSegregation(
            realizedRevenue = 150000.0,
            realizedExpense = 45000.0,
            appraisedAssets = 2500000.0,
            tokenValuation = 1200000.0
        )

        assertEquals(150000.0, summary.realizedRevenueUsd, 0.001)
        assertEquals(45000.0, summary.realizedExpenseUsd, 0.001)
        assertEquals(105000.0, summary.netRealizedOperatingIncomeUsd, 0.001)
        assertEquals(2500000.0, summary.assetAppraisedValuationUsd, 0.001)
        assertEquals(1200000.0, summary.tokenizedSupplyValuationUsd, 0.001)
        assertTrue(summary.separationRuleSummary.contains("strictly isolated"))
    }

    @Test
    fun testCanonicalServiceRegistryIntegrity() {
        val registry = MetaMuseBackbone.canonicalServiceRegistry
        assertEquals(45, registry.size)

        val names = registry.map { it.name }.toSet()
        assertTrue(names.contains("lovable.platform.adapter"))
        assertTrue(names.contains("replit.platform.adapter"))
        assertTrue(names.contains("anika.external.app.registry"))
        assertTrue(names.contains("anika.app.builder.bridge"))
        assertTrue(names.contains("anika.application.intelligence"))
        assertTrue(names.contains("anika.instrument.factory"))
        assertTrue(names.contains("anika.instrument.registry"))
        assertTrue(names.contains("anika.universal.vault"))
        assertTrue(names.contains("anika.balance.engine"))
        assertTrue(names.contains("anika.withdrawal.engine"))
        assertTrue(names.contains("anika.ucc.compliance"))
        assertTrue(names.contains("anika.superbuild.orchestrator"))
        assertTrue(names.contains("anika.ucc.knowledge.engine"))
        assertTrue(names.contains("anika.lois.legal.research"))
        assertTrue(names.contains("anika.business.analytics"))
        assertTrue(names.contains("anika.collateral.management"))
        assertTrue(names.contains("anika.autonomous.education"))
        assertTrue(names.contains("anika.compliance.sentinel"))
        assertTrue(names.contains("anika.revenue.engine"))
        assertTrue(names.contains("anika.product.factory"))
        assertTrue(names.contains("anika.customer.acquisition"))
        assertTrue(names.contains("anika.sales.commerce"))
        assertTrue(names.contains("anika.payment.webhooks"))
        assertTrue(names.contains("anika.revenue.ledger"))
        assertTrue(names.contains("anika.ai.business.automation"))

        registry.forEach { entry ->
            assertTrue("ID must start with REG_", entry.id.startsWith("REG_"))
            assertTrue("Name must not be blank", entry.name.isNotBlank())
            assertTrue("Owner must not be blank", entry.canonicalV9Owner.isNotBlank())
            assertTrue("Evidence must not be blank", entry.evidenceNote.isNotBlank())
        }
    }

    @Test
    fun testDuplicateConflictClusters() {
        val clusters = MetaMuseBackbone.duplicateClusters
        assertEquals(5, clusters.size)

        clusters.forEach { cluster ->
            assertTrue("Cluster must have >= 2 conflicting files", cluster.conflictingModules.size >= 2)
            assertTrue("Resolution must be detailed", cluster.canonicalResolution.length > 20)
        }
    }

    @Test
    fun testSprintWindowSchedule() {
        val windows = MetaMuseBackbone.sprintWindows
        assertEquals(7, windows.size)

        val dec05to07 = windows.find { it.windowId == "WINDOW_DEC_05_07" }
        assertNotNull(dec05to07)
        assertTrue(dec05to07?.isCurrent == true)
        assertEquals("Unified backlog + verified baseline map", dec05to07?.exitGate)

        val dec25 = windows.find { it.windowId == "WINDOW_DEC_25" }
        assertNotNull(dec25)
        assertFalse(dec25?.isCurrent == true)
    }

    @Test
    fun testExecutiveReportFormatting() {
        val report = MetaMuseBackbone.generateExecutiveAuditReport(
            taskCount = 6,
            memoryKeyCount = 5,
            realizedRevenue = 100000.0,
            realizedExpense = 30000.0,
            appraisedAssets = 500000.0,
            tokenValuation = 200000.0,
            adGovernanceStatus = "PAUSED (Default)"
        )

        assertTrue(report.contains("META MUSE v9.0 EXECUTIVE AUDIT REPORT"))
        assertTrue(report.contains("Application ID: com.aistudio.anikanexus.osckyd"))
        assertTrue(report.contains("Room Migrated 5 -> 10"))
        assertTrue(report.contains("Net Realized Operating Income: $70000.00"))
        assertTrue(report.contains("PAUSED (Default)"))
    }

    @Test
    fun testRoomDatabaseMuseEntitiesCRUD() = runBlocking {
        val taskDao = db.museTaskDao()
        val memoryDao = db.museMemoryDao()
        val gateDao = db.museGovernanceGateDao()

        // 1. Task CRUD
        val taskId = taskDao.insert(
            MuseTaskEntity(
                title = "Verify Base L2 RPC Probes",
                domainModule = "Base L2 Web3",
                targetRoute = "nexus_ecosystem",
                priority = "HIGH",
                status = "PLANNED",
                evidenceNote = ""
            )
        )
        assertTrue(taskId > 0)

        val tasksBefore = taskDao.getAllOnce()
        assertEquals(1, tasksBefore.size)
        assertEquals("PLANNED", tasksBefore[0].status)

        taskDao.updateStatus(taskId, "VERIFIED", "Probe tested with exit 0 in NexusEcosystemTest", System.currentTimeMillis())
        taskDao.updateApproval(taskId, true, "Leonard Garcia", System.currentTimeMillis())

        val updatedTask = taskDao.getById(taskId)
        assertNotNull(updatedTask)
        assertEquals("VERIFIED", updatedTask?.status)
        assertTrue(updatedTask?.approvedByHuman == true)
        assertEquals("Leonard Garcia", updatedTask?.approverIdentity)

        // 2. Memory CRUD
        memoryDao.insertOrUpdate(
            MuseMemoryEntity(
                key = "TEST_POLICY",
                namespace = "SENTINEL",
                value = "PAUSED",
                sourceModule = "MetaMuseBackboneTest"
            )
        )
        val memory = memoryDao.getByKey("TEST_POLICY")
        assertNotNull(memory)
        assertEquals("PAUSED", memory?.value)

        val memoryList = memoryDao.observeAll().first()
        assertEquals(1, memoryList.size)

        // 3. Governance Gate CRUD
        gateDao.insertOrUpdate(
            MuseGovernanceGateEntity(
                gateKey = "PAID_ADS_GOVERNANCE",
                gateName = "Paid Ads Gate",
                isPaused = true,
                reasonPaused = "Default policy"
            )
        )
        val gate = gateDao.getByGateKey("PAID_ADS_GOVERNANCE")
        assertNotNull(gate)
        assertTrue(gate?.isPaused == true)

        gateDao.updatePauseState("PAID_ADS_GOVERNANCE", false, "Leonard Garcia", "Authorized launch")
        val unpausedGate = gateDao.getByGateKey("PAID_ADS_GOVERNANCE")
        assertFalse(unpausedGate?.isPaused == true)
        assertEquals("Leonard Garcia", unpausedGate?.approvedBy)
    }
}
