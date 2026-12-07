package com.example

import com.example.domain.PowerTools4Engine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.ToolCallStatus
import com.example.domain.SharedBuilderIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM test suite for ANIKA Nexus Power Tools 4.0 Autonomous Security Engineering.
 */
class PowerTools4Test {

    @Test
    fun powerTools4WorkspacesLoaded() {
        val workspaces = PowerTools4Engine.getWorkspaces()
        assertEquals(13, workspaces.size)
        assertTrue(workspaces.any { it.title == "Security Overview" })
        assertTrue(workspaces.any { it.title == "API Intelligence" })
        assertTrue(workspaces.any { it.title == "Smart Contract Auditor" })
    }

    @Test
    fun aiSecurityAgentsDispatched() {
        val agents = PowerTools4Engine.getAiSecurityAgents()
        assertEquals(7, agents.size)
        assertTrue(agents.any { it.agentName == "ANIKA Sentinel" })
        assertTrue(agents.any { it.agentName == "ANIKA RedTeam" })
        assertTrue(agents.any { it.agentName == "ANIKA BlueTeam" })
    }

    @Test
    fun smartContractSecurityAuditV4() {
        val safeSource = "pragma solidity ^0.8.23; contract GarciaVault { modifier onlyOwner() { _; } }"
        val audit = PowerTools4Engine.auditSmartContract("GarciaVault", safeSource)
        assertEquals("GarciaVault", audit.contractName)
        assertEquals("Base Mainnet (8453)", audit.network)
        assertTrue(audit.deploymentGatePassed)
    }

    @Test
    fun incidentResponseWorkflowLifecycle() {
        val wf = PowerTools4Engine.executeIncidentWorkflow("INC-2026-001", "CONTAIN", "API Gateway")
        assertEquals("INC-2026-001", wf.incidentId)
        assertEquals("CONTAIN", wf.stage)
        assertEquals("API Gateway", wf.affectedComponent)
        assertTrue(wf.resolutionSummary.contains("CONTAIN"))
    }

    @Test
    fun powerTools4ToolsRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()
        assertTrue("Registry size should be >= 41", UniversalDevToolCenterEngine.TOOL_REGISTRY.size >= 41)

        val secTools = listOf(
            "run_powertools_soc_audit",
            "dispatch_ai_security_agent",
            "audit_smart_contract_v4",
            "execute_incident_response_stage"
        )

        for (name in secTools) {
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
