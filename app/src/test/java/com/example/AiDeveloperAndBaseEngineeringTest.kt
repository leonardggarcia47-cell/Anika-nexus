package com.example

import com.example.data.local.AssetEntity
import com.example.domain.AutonomousAiDeveloperEngine
import com.example.domain.AutonomousWorkflowCycleStep
import com.example.domain.BroadcastingStage
import com.example.domain.CodeLanguage
import com.example.domain.DynamicToolDefinition
import com.example.domain.EngineeringToolCategory
import com.example.domain.NexusRole
import com.example.domain.UniversalDevToolCenterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiDeveloperAndBaseEngineeringTest {

    @Test
    fun testAll28AutonomousToolsRegistered() {
        val tools = AutonomousAiDeveloperEngine.AUTONOMOUS_TOOLS
        assertTrue("Should have at least 28 tools", tools.size >= 28)

        // Verify distinct names
        val uniqueNames = tools.map { it.name }.toSet()
        assertEquals("All tools should have unique names", tools.size, uniqueNames.size)

        // Verify integration into UniversalDevToolCenterEngine
        val registeredInUniversal = UniversalDevToolCenterEngine.TOOL_REGISTRY.map { it.name }.toSet()
        tools.forEach { tool ->
            assertTrue(
                "Tool ${tool.name} must be present in UniversalDevToolCenterEngine.TOOL_REGISTRY",
                registeredInUniversal.contains(tool.name)
            )
        }
    }

    @Test
    fun testExecuteAutonomousToolsAcrossAllCategories() {
        // 1. Code engineering
        val readReport = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_read_project_source",
            agentId = "ANIKA_ARCHITECT",
            argsJson = """{"path":"AutonomousAiDeveloperEngine.kt"}"""
        )
        assertTrue(readReport.success)
        assertTrue(readReport.latencyMs >= 0)

        // 2. Build engineering
        val buildReport = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_run_project_build",
            agentId = "GEMINI",
            argsJson = """{"taskName":":app:compileDebugKotlin"}"""
        )
        assertTrue(buildReport.success)

        // 3. Repository engineering
        val branchReport = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_create_branch",
            agentId = "ANIKA_COMMAND",
            argsJson = """{"branchName":"feat/base-broadcasting"}"""
        )
        assertTrue(branchReport.success)

        // 4. Smart contract tool
        val contractReport = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_generate_smart_contract",
            agentId = "GEMINI",
            argsJson = """{"contractName":"AnikaRoyalty721","standard":"ERC-721","royaltyBps":500}"""
        )
        assertTrue(contractReport.success)
    }

    @Test
    fun testContractTestingLab11StepSuite() {
        val report = AutonomousAiDeveloperEngine.runContractTestingLabSuite(
            contractName = "AnikaIPCatalog",
            standard = "ERC-721",
            soliditySource = """
                // SPDX-License-Identifier: MIT
                pragma solidity 0.8.23;
                contract AnikaIPCatalog {
                    address public owner;
                    constructor() { owner = msg.sender; }
                }
            """.trimIndent()
        )

        assertEquals("AnikaIPCatalog", report.contractName)
        assertEquals("ERC-721", report.standard)
        assertEquals(11, report.steps.size)
        assertTrue("Readiness score should be computed", report.readinessScore in 0..100)
        assertNotNull(report.simulatedAddress)
        assertTrue(report.simulatedAddress.startsWith("0x"))
        assertNotNull(report.gasEstimateGwei)

        // Verify all 11 named steps are present
        val stepNames = report.steps.map { it.stepName }
        assertTrue(stepNames.any { it.contains("Solidity Compilation") })
        assertTrue(stepNames.any { it.contains("ABI Validation") })
        assertTrue(stepNames.any { it.contains("Unit Tests") })
        assertTrue(stepNames.any { it.contains("Integration Tests") })
        assertTrue(stepNames.any { it.contains("Fuzz Testing") })
        assertTrue(stepNames.any { it.contains("Static Security Analysis") })
        assertTrue(stepNames.any { it.contains("Access-Control Analysis") })
        assertTrue(stepNames.any { it.contains("Reentrancy Analysis") })
        assertTrue(stepNames.any { it.contains("Gas Optimization") })
        assertTrue(stepNames.any { it.contains("Base Transaction Simulation") })
        assertTrue(stepNames.any { it.contains("Deployment Config Validation") })
    }

    @Test
    fun testBaseAssetBroadcastingPreparationAndCalldata() {
        val sampleAssets = listOf(
            AssetEntity(
                id = 101L,
                title = "Garcia Master 2026 Recording",
                category = "MUSIC_MASTER",
                valuationUsd = 250000.0,
                tokenSymbol = "ANIKA",
                tokenSupply = 1000.0,
                tokenUnitPriceUsd = 250.0,
                tokenValueUsd = 250000.0,
                sha256Digest = "0x" + "d1".repeat(32),
                assetId = "0x" + "c1".repeat(32)
            ),
            AssetEntity(
                id = 102L,
                title = "ANIKA Nexus Stellar Engine",
                category = "SOFTWARE",
                valuationUsd = 750000.0,
                tokenSymbol = "ANIK",
                tokenSupply = 3000.0,
                tokenUnitPriceUsd = 250.0,
                tokenValueUsd = 750000.0,
                sha256Digest = "0x" + "d2".repeat(32),
                assetId = "0x" + "c2".repeat(32)
            )
        )

        val plan = AutonomousAiDeveloperEngine.prepareAssetBroadcastingPlan(
            assets = sampleAssets,
            targetContractAddress = AutonomousAiDeveloperEngine.CANONICAL_IP_CATALOG_ADDRESS,
            walletAddress = AutonomousAiDeveloperEngine.OWNER_WALLET_ADDRESS
        )

        assertEquals(2, plan.size)
        plan.forEach { record ->
            assertEquals(AutonomousAiDeveloperEngine.CANONICAL_IP_CATALOG_ADDRESS, record.targetContractAddress)
            assertEquals(AutonomousAiDeveloperEngine.OWNER_WALLET_ADDRESS, record.confirmedOwner)
            assertTrue(record.metadataIpfsUri.startsWith("ipfs://"))
            assertTrue(record.calldataHex.startsWith("0x"))
            assertEquals(BroadcastingStage.SIMULATED, record.stage)
        }

        // Test batch calldata generation
        val (batchCalldata, totalValuation) = AutonomousAiDeveloperEngine.buildBatchBroadcastingCalldata(plan)
        assertTrue(batchCalldata.startsWith("0x"))
        assertTrue(totalValuation > 0.0)
    }

    @Test
    fun testAiOwnedDeveloperToolFactoryWithDeduplication() {
        val existingTools = emptyList<DynamicToolDefinition>()

        // Create tool 1
        val res1 = AutonomousAiDeveloperEngine.createDynamicTool(
            toolName = "ai_custom_event_listener",
            purpose = "Listen for Base Mainnet transfer events",
            category = EngineeringToolCategory.CODE_ENGINEERING,
            creatorAgentId = "ANIKA_ARCHITECT",
            existingTools = existingTools
        )

        assertTrue(res1.isSuccess)
        val created = res1.getOrThrow()
        assertEquals("ai_custom_event_listener", created.name)
        assertTrue(created.testPassed)
        assertTrue(created.securityAuditPassed)
        assertTrue(created.registeredInCatalog)

        // Try creating duplicate tool - should fail deduplication
        val res2 = AutonomousAiDeveloperEngine.createDynamicTool(
            toolName = "ai_custom_event_listener",
            purpose = "Duplicate name should be rejected",
            category = EngineeringToolCategory.CODE_ENGINEERING,
            creatorAgentId = "ANIKA_COMMAND",
            existingTools = listOf(created)
        )

        assertTrue("Duplicate tool registration must be rejected", res2.isFailure)
        assertTrue(res2.exceptionOrNull()?.message?.contains("already exists") == true)
    }

    @Test
    fun testCodeGenerationAcrossSevenLanguages() {
        val languages = listOf(
            CodeLanguage.KOTLIN,
            CodeLanguage.JAVA,
            CodeLanguage.TYPESCRIPT,
            CodeLanguage.JAVASCRIPT,
            CodeLanguage.SOLIDITY,
            CodeLanguage.SQL,
            CodeLanguage.PYTHON
        )

        languages.forEach { lang ->
            val code = AutonomousAiDeveloperEngine.generateCodeSnippet(
                language = lang,
                moduleName = "Sample${lang.displayName}",
                purpose = "Generate test module for ${lang.displayName}"
            )
            assertNotNull("Generated code for ${lang.displayName} should not be null", code)
            assertTrue("Code for ${lang.displayName} should not be blank", code.isNotBlank())
            assertTrue(
                "Code for ${lang.displayName} should contain language keywords",
                code.contains("class") || code.contains("contract") || code.contains("CREATE") || code.contains("def") || code.contains("function")
            )
        }
    }

    @Test
    fun testDeveloperPermissionsSeparatedFromFinancialSigning() {
        // Privileged repository tool requires Founder authorization
        val unprivilegedExecution = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_merge_approved_changes",
            agentId = "GEMINI",
            argsJson = """{"prNumber":42}""",
            callerRole = NexusRole.AI_AGENT_AUDITOR,
            founderMfaVerified = false
        )
        assertFalse(
            "Autonomous agent cannot self-approve privileged actions without Founder authorization",
            unprivilegedExecution.success
        )
        assertTrue(unprivilegedExecution.summary.contains("Blocked"))

        // Founder authorization succeeds
        val privilegedExecution = AutonomousAiDeveloperEngine.executeAutonomousTool(
            toolName = "ai_merge_approved_changes",
            agentId = "FOUNDER_HUMAN",
            argsJson = """{"prNumber":42}""",
            callerRole = NexusRole.FOUNDER_ADMIN,
            founderMfaVerified = true
        )
        assertTrue(
            "Founder with verified MFA should execute privileged tool action",
            privilegedExecution.success
        )
    }

    @Test
    fun testBaseDeploymentRegistry() {
        val registry = AutonomousAiDeveloperEngine.buildInitialDeploymentRegistry()
        assertTrue(registry.isNotEmpty())

        val ipCatalog = registry.firstOrNull { it.contractName == "AnikaIPCatalog" }
        assertNotNull(ipCatalog)
        assertEquals(AutonomousAiDeveloperEngine.CANONICAL_IP_CATALOG_ADDRESS, ipCatalog?.contractAddress)
        assertEquals(8453L, ipCatalog?.chainId)
        assertEquals("VERIFIED_ON_BASESCAN", ipCatalog?.verificationStatus)
    }

    @Test
    fun testUniversalDevToolCenterEngineDispatch() {
        val result = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = "ai_generate_documentation",
            rawArgsJson = """{"topic":"Base Broadcasting Architecture","details":"EIP-681 Registration"}""",
            callerBuilder = com.example.domain.SharedBuilderIdentity.GEMINI_AI_STUDIO,
            callerRole = NexusRole.AI_AGENT_AUDITOR,
            mfaVerified = true,
            knowledgeDocs = emptyList(),
            coordinatorTasks = emptyList()
        )
        assertEquals(com.example.domain.ToolCallStatus.EXECUTED, result.status)
        assertTrue(result.outputSummary.contains("Base Broadcasting Architecture"))
    }
}
