package com.example

import com.example.domain.ApiSecurityIntelligenceEngine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.NexusRole
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM test suite for API Security Intelligence & Automated Penetration Testing (Power Tools 3.0).
 */
class ApiSecurityIntelligenceTest {

    @Test
    fun apiEndpointDiscoveryAndInspection() {
        val endpoints = ApiSecurityIntelligenceEngine.inspectApiEndpoints("nexus.anika.example")
        assertTrue(endpoints.isNotEmpty())
        assertTrue(endpoints.any { it.interfaceType == "REST" })
        assertTrue(endpoints.any { it.interfaceType == "GraphQL" })
        assertTrue(endpoints.all { it.path.startsWith("https://nexus.anika.example") })
    }

    @Test
    fun owaspApiAssessmentDetectsVulnerabilitiesAndRiskScore() {
        val endpoints = ApiSecurityIntelligenceEngine.inspectApiEndpoints("nexus.anika.example")
        val report = ApiSecurityIntelligenceEngine.runOwaspApiAssessment("nexus.anika.example", endpoints)
        assertEquals("nexus.anika.example", report.targetHost)
        assertTrue(report.vulnerabilitiesFound.isNotEmpty())
        assertTrue(report.riskScore > 0)
        assertTrue(report.vulnerabilitiesFound.any { it.owaspCategory.contains("Broken Authentication") })
    }

    @Test
    fun apiSecProviderAdapterInvestigatesExternalAndFallbackEngine() {
        val st = ApiSecurityIntelligenceEngine.investigateApiSecProviderAdapter()
        assertEquals("APIsec.ai External Penetration Testing Provider", st.providerName)
        assertFalse(st.apiAvailable)
        assertTrue(st.independentEngineFallbackActive)
        assertTrue(st.supportedEndpoints.isNotEmpty())
    }

    @Test
    fun museAutonomousApiRemediationGeneratesPatchAndTest() {
        val endpoints = ApiSecurityIntelligenceEngine.inspectApiEndpoints("nexus.anika.example")
        val report = ApiSecurityIntelligenceEngine.runOwaspApiAssessment("nexus.anika.example", endpoints)
        val vuln = report.vulnerabilitiesFound.first()
        val patch = ApiSecurityIntelligenceEngine.generateMuseApiRemediation(vuln)

        assertEquals(vuln.vulnId, patch.vulnId)
        assertTrue(patch.patchDiff.contains("--- a"))
        assertTrue(patch.regressionTestCode.contains("@Test"))
        assertTrue(patch.isolatedValidationPassed)
        assertTrue(patch.submittedForFounderApproval)
    }

    @Test
    fun apiSecurityToolsRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()
        assertTrue("Registry size should be >= 30", UniversalDevToolCenterEngine.TOOL_REGISTRY.size >= 30)

        val apiTools = listOf(
            "scan_api_endpoints",
            "run_owasp_api_assessment",
            "investigate_apisec_provider",
            "generate_muse_api_patch"
        )

        for (name in apiTools) {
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
            assertEquals("Tool $name should execute successfully", ToolCallStatus.EXECUTED, entry.status)
            assertTrue(entry.outputSummary.isNotBlank())
        }
    }
}
