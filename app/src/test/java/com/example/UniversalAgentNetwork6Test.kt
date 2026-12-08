package com.example

import com.example.domain.AgentPlatformCategory
import com.example.domain.AgentWalletAccessTier
import com.example.domain.ConnectorProtocolType
import com.example.domain.DynamicAgentRegistration
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalAgentNetwork6Engine
import com.example.domain.UniversalDevToolCenterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test suite for ANIKA Nexus 6.0 — Universal AI Agent Network.
 */
class UniversalAgentNetwork6Test {

    @Test
    fun universalAgentRegistryCoversAllFiveTiers() {
        val allAgents = UniversalAgentNetwork6Engine.getAllAgents()
        assertTrue("Expected >= 15 registered agents", allAgents.size >= 15)

        val core = UniversalAgentNetwork6Engine.getAgentsByCategory(AgentPlatformCategory.CORE_ANIKA)
        assertTrue(core.any { it.agentId == "ANIKA_COMMAND" })
        assertTrue(core.any { it.agentId == "SENTINEL" })
        assertTrue(core.any { it.agentId == "GEMINI" })
        assertTrue(core.any { it.agentId == "CLAUDE" })
        assertTrue(core.any { it.agentId == "COINBASE_AGENT" })

        val external = UniversalAgentNetwork6Engine.getAgentsByCategory(AgentPlatformCategory.EXTERNAL_AI_PLATFORM)
        assertTrue(external.any { it.agentId == "DEEPSEEK_AGENT" })
        assertTrue(external.any { it.agentId == "XAI_GROK" })

        val dev = UniversalAgentNetwork6Engine.getAgentsByCategory(AgentPlatformCategory.DEVELOPMENT_AUTOMATION)
        assertTrue(dev.any { it.agentId == "CURSOR_AGENT" })
        assertTrue(dev.any { it.agentId == "ANDROID_STUDIO_AGENT" })

        val biz = UniversalAgentNetwork6Engine.getAgentsByCategory(AgentPlatformCategory.BUSINESS_SPECIALIST)
        assertTrue(biz.any { it.agentId == "GARCIA_SOUNDS_AGENT" })
        assertTrue(biz.any { it.agentId == "IP_LIQUIDATOR_AGENT" })

        val web3 = UniversalAgentNetwork6Engine.getAgentsByCategory(AgentPlatformCategory.WEB3_BLOCKCHAIN)
        assertTrue(web3.any { it.agentId == "BASE_MAINNET_AGENT" })
    }

    @Test
    fun dynamicAgentRegistrationAndDiscovery() {
        val newAgent = DynamicAgentRegistration(
            agentId = "CUSTOM_RESEARCHER",
            agentName = "Custom Research Agent",
            providerPlatform = "Open Source Local LLM",
            category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
            connectorType = ConnectorProtocolType.MCP,
            capabilities = listOf("custom_research", "doc_synthesis"),
            walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
        )
        val registered = UniversalAgentNetwork6Engine.registerDynamicAgent(newAgent)
        assertTrue(registered)

        val discovered = UniversalAgentNetwork6Engine.discoverAgentsByCapability("custom_research")
        assertTrue(discovered.any { it.agentId == "CUSTOM_RESEARCHER" })
    }

    @Test
    fun agentRevocationBlocksActivity() {
        val agentId = "MISTRAL_AGENT"
        assertTrue(UniversalAgentNetwork6Engine.isAgentActive(agentId))

        val revoked = UniversalAgentNetwork6Engine.revokeAgent(agentId, "Security policy review pending")
        assertTrue(revoked)
        assertFalse(UniversalAgentNetwork6Engine.isAgentActive(agentId))

        // Routing to revoked agent should fail
        val route = UniversalAgentNetwork6Engine.routeTask("ANIKA_COMMAND", agentId, "code_completion", emptyMap())
        assertFalse(route.dispatchedSuccessfully)
        assertTrue(route.auditSummary.contains("revoked"))
    }

    @Test
    fun universalConnectionProtocolRoutesTaskSuccessfully() {
        val route = UniversalAgentNetwork6Engine.routeTask(
            sourceAgentId = "ANIKA_COMMAND",
            targetAgentId = "CURSOR_AGENT",
            capability = "workspace_edits",
            taskPayload = mapOf("file" to "AnikaViewModel.kt")
        )
        assertTrue(route.dispatchedSuccessfully)
        assertEquals(ConnectorProtocolType.MCP, route.connectorType)
        assertTrue(route.auditSummary.contains("Cursor Coding Agent"))
    }

    @Test
    fun universalWalletGatewayEnforcesTierSecurityAndCaps() {
        // 1. Research/Coding agent (Cursor) has tier NONE -> Blocked
        val evalNone = UniversalAgentNetwork6Engine.evaluateWalletOperation(
            agentId = "CURSOR_AGENT",
            targetChainId = 8453L,
            amountWei = "10000000000000000"
        )
        assertFalse(evalNone.isApproved)
        assertTrue(evalNone.rejectionReason!!.contains("no transaction signing authority"))

        // 2. Auditor has tier READ_ONLY -> Blocked
        val evalAudit = UniversalAgentNetwork6Engine.evaluateWalletOperation(
            agentId = "AUDITOR",
            targetChainId = 8453L,
            amountWei = "10000000000000000"
        )
        assertFalse(evalAudit.isApproved)

        // 3. Coinbase Agent with DEDICATED_WALLET on Base Mainnet (8453) within 0.05 ETH limit -> Approved
        val evalCoinbase = UniversalAgentNetwork6Engine.evaluateWalletOperation(
            agentId = "COINBASE_AGENT",
            targetChainId = 8453L,
            amountWei = "10000000000000000" // 0.01 ETH
        )
        assertTrue(evalCoinbase.isApproved)

        // 4. Coinbase Agent attempting non-Base chain (e.g. Ethereum 1) -> Blocked
        val evalWrongChain = UniversalAgentNetwork6Engine.evaluateWalletOperation(
            agentId = "COINBASE_AGENT",
            targetChainId = 1L,
            amountWei = "10000000000000000"
        )
        assertFalse(evalWrongChain.isApproved)
        assertTrue(evalWrongChain.rejectionReason!!.contains("Base Mainnet (8453) required"))

        // 5. Exceeding 0.05 ETH per-tx cap (e.g. 0.08 ETH = 80000000000000000 Wei) -> Blocked
        val evalOverCap = UniversalAgentNetwork6Engine.evaluateWalletOperation(
            agentId = "COINBASE_AGENT",
            targetChainId = 8453L,
            amountWei = "80000000000000000"
        )
        assertFalse(evalOverCap.isApproved)
        assertTrue(evalOverCap.rejectionReason!!.contains("exceeds maximum per-transaction limit"))
    }

    @Test
    fun universalToolCatalogSpansAllTenCategories() {
        val catalog = UniversalAgentNetwork6Engine.getUniversalToolCatalog()
        assertTrue(catalog.size >= 10)
        val categories = catalog.map { it.category }.distinct()
        assertTrue(categories.contains("AI"))
        assertTrue(categories.contains("Development"))
        assertTrue(categories.contains("Data"))
        assertTrue(categories.contains("Finance"))
        assertTrue(categories.contains("Web3"))
        assertTrue(categories.contains("IP"))
        assertTrue(categories.contains("Media"))
        assertTrue(categories.contains("Commerce"))
        assertTrue(categories.contains("Security"))
        assertTrue(categories.contains("Infrastructure"))
    }

    @Test
    fun universalNetworkHealthSummaryIsAccurate() {
        val health = UniversalAgentNetwork6Engine.getNetworkHealthSummary()
        assertEquals("HEALTHY", health["status"])
        assertTrue((health["totalAgents"] as Int) >= 15)
        assertTrue((health["toolsCount"] as Int) >= 10)
    }

    @Test
    fun v6ToolsRegisteredAndExecutableInSharedDevToolCenter() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val v6Tools = listOf(
            "register_universal_agent_v6",
            "route_universal_task_v6",
            "evaluate_agent_wallet_gateway_v6",
            "query_universal_tool_catalog_v6",
            "inspect_agent_network_health_v6"
        )

        for (name in v6Tools) {
            val spec = UniversalDevToolCenterEngine.TOOL_REGISTRY.first { it.name == name }
            val entry = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = spec.name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.FOUNDER_HUMAN,
                callerRole = spec.minRole,
                mfaVerified = true,
                knowledgeDocs = docs,
                coordinatorTasks = emptyList()
            )
            assertEquals("Tool $name should execute successfully", ToolCallStatus.EXECUTED, entry.status)
            assertTrue(entry.outputSummary.isNotBlank())
        }
    }
}
