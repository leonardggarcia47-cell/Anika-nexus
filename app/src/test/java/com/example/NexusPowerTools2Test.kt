package com.example

import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.NexusPowerTools2Engine
import com.example.domain.NexusRole
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalDevToolCenterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification suite for Power Tools 2.0 (API Engineering, Advanced Security,
 * Web3 Compliance, Build Automation, Trust & Provenance) and their shared tool handlers.
 */
class NexusPowerTools2Test {

    @Test
    fun openApiSpecGeneratorProducesValidYamlAndWebhookInsertsHmac() {
        val spec = NexusPowerTools2Engine.generateOpenApiSpec(
            title = "ANIKA Nexus Test",
            version = "3.0.0",
            baseUrl = "https://nexus.anika.example/v1",
            endpointsCsv = "/v1/contract, /v1/ai/stream"
        )
        assertTrue(spec.validationPassed)
        assertEquals(2, spec.endpointsCount)
        assertTrue(spec.openApiYamlOrJson.contains("openapi: 3.1.0"))
        assertTrue(spec.openApiYamlOrJson.contains("/v1/contract"))

        val webhook = NexusPowerTools2Engine.inspectWebhookPayload(
            rawPayload = "{\"event\":\"deploy\"}",
            signatureHeader = null,
            secretKey = "test-secret"
        )
        assertFalse(webhook.signatureValid)
        assertEquals(64, webhook.payloadSha256.length)
        assertTrue(webhook.computedHmacHex.isNotEmpty())
    }

    private fun assertFalse(condition: Boolean) {
        org.junit.Assert.assertFalse(condition)
    }

    @Test
    fun advancedSecuritySuiteScansSbomAndGeneratesThreatModel() {
        val sbom = NexusPowerTools2Engine.scanDependencySbom("com.google.firebase:firebase-ai:16.0.0,log4j:log4j:1.2.17")
        assertEquals(2, sbom.scannedDependenciesCount)
        assertEquals(1, sbom.vulnerableCount)
        assertTrue(sbom.findings.any { it.contains("CRITICAL") })

        val threat = NexusPowerTools2Engine.generateThreatModel("ANIKA Nexus Core")
        assertEquals("ANIKA Nexus Core", threat.systemName)
        assertTrue(threat.assets.isNotEmpty())
        assertTrue(threat.identifiedThreats.isNotEmpty())
        assertTrue(threat.recommendedMitigations.isNotEmpty())
    }

    @Test
    fun web3ComplianceCheckerValidatesSelectors() {
        val good = NexusPowerTools2Engine.checkWeb3Compliance(
            "ERC-721",
            "pragma solidity 0.8.23; contract C is ERC721 { function balanceOf(address) external view returns(uint256){} function ownerOf(uint256) external view returns(address){} function safeTransferFrom(address,address,uint256) external{} function transferFrom(address,address,uint256) external{} function approve(address,uint256) external{} function setApprovalForAll(address,bool) external{} function isApprovedForAll(address,address) external view returns(bool){} }"
        )
        assertTrue(good.passedCompliance)
        assertTrue(good.missingMandatorySelectors.isEmpty())

        val bad = NexusPowerTools2Engine.checkWeb3Compliance("ERC-721", "pragma solidity 0.8.23; contract C {}")
        assertFalse(bad.passedCompliance)
        assertTrue(bad.missingMandatorySelectors.isNotEmpty())
    }

    @Test
    fun buildAutomationPlansMigrationsAndDiagnosesErrors() {
        val migration = NexusPowerTools2Engine.planDatabaseMigration(9, 10)
        assertEquals(9, migration.fromVersion)
        assertEquals(10, migration.toVersion)
        assertTrue(migration.migrationSqlSteps.isNotEmpty())

        val diag = NexusPowerTools2Engine.diagnoseBuildFailure("e: Task :app:kspDebugKotlin FAILED\nsymbol not found")
        assertEquals("ERR_KSP_SYMBOL", diag.errorCode)
        assertTrue(diag.recommendedFixSteps.isNotEmpty())
    }

    @Test
    fun trustProvenanceGeneratesCryptographicBuildAttestation() {
        val att = NexusPowerTools2Engine.generateBuildAttestation(
            releaseTag = "v3.0.0",
            artifactName = "anika-nexus.apk",
            artifactContent = "test-binary-content-bytes"
        )
        assertEquals("v3.0.0", att.releaseTag)
        assertEquals(64, att.sha256Checksum.length)
        assertTrue(att.keccak256Checksum.startsWith("0x"))
        assertTrue(att.provenanceToken.startsWith("provenance-sig-"))
    }

    @Test
    fun allPowerTools2ToolsAreRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()
        assertTrue(UniversalDevToolCenterEngine.TOOL_REGISTRY.size >= 20)

        val newTools = listOf(
            "generate_openapi_spec",
            "inspect_webhook_payload",
            "scan_dependency_sbom",
            "generate_threat_model",
            "check_web3_compliance",
            "generate_build_attestation"
        )

        for (name in newTools) {
            val spec = UniversalDevToolCenterEngine.TOOL_REGISTRY.first { it.name == name }
            val entry = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = spec.name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.FOUNDER_HUMAN,
                callerRole = spec.minRole,
                mfaVerified = true,
                knowledgeDocs = docs,
                coordinatorTasks = tasks
            )
            val expectedStatus = if (spec.privileged) ToolCallStatus.PENDING_FOUNDER_APPROVAL else ToolCallStatus.EXECUTED
            assertEquals("Tool $name status mismatch: ${entry.outputSummary}", expectedStatus, entry.status)
        }
    }
}
