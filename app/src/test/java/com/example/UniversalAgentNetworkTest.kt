package com.example

import com.example.domain.AnikaA2AMessage
import com.example.domain.AgentConsensusVote
import com.example.domain.UniversalAgentNetworkEngine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import com.example.wallet.SdkAccountMatcher
import com.example.wallet.AccountMatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test suite for ANIKA INC — Universal Agent Blockchain Communication Network
 * and Coinbase Wallet integration propagation.
 */
class UniversalAgentNetworkTest {

    private val targetWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"

    @Test
    fun targetWalletAddressIsValidEvmFormat() {
        assertTrue(SdkAccountMatcher.isValidEvmAddress(targetWallet))
        val match = SdkAccountMatcher.evaluateAccountMatch(targetWallet, targetWallet)
        assertEquals(AccountMatchStatus.MATCH, match)
    }

    @Test
    fun agentIdentityRegistryLoadsDefaultAgents() {
        val agents = UniversalAgentNetworkEngine.getRegisteredAgents()
        assertTrue(agents.size >= 9)
        assertTrue(agents.any { it.agentId == "ANIKA_COMMAND" })
        assertTrue(agents.any { it.agentId == "ANIKA_SENTINEL" })
        assertTrue(agents.any { it.agentId == "GEMINI" })
        assertTrue(agents.any { it.agentId == "META_MUSE" })
        assertTrue(agents.any { it.agentId == "CHATGPT" })
        val coinbaseAgent = agents.firstOrNull { it.agentId == "COINBASE" }
        assertNotNull(coinbaseAgent)
        assertEquals(targetWallet, coinbaseAgent?.walletAddress)
    }

    @Test
    fun agentDiscoveryEngineFindsAgentsByCapability() {
        val auditAgents = UniversalAgentNetworkEngine.discoverAgentsByCapability("smart_contract_audit")
        assertTrue(auditAgents.any { it.agentId == "ANIKA_AUDITOR" })

        val codeGenAgents = UniversalAgentNetworkEngine.discoverAgentsByCapability("code_generation")
        assertTrue(codeGenAgents.any { it.agentId == "GEMINI" })
    }

    @Test
    fun agentMessageBusDispatchesSignedA2AMessage() {
        val msg = AnikaA2AMessage(
            sender = "ANIKA_SENTINEL",
            recipient = "GEMINI",
            message_type = "TASK_REQUEST",
            capability = "smart_contract_audit",
            payload = mapOf("contract" to "GarciaVault.sol")
        )
        val success = UniversalAgentNetworkEngine.dispatchMessage(msg)
        assertTrue(success)

        val geminiInbox = UniversalAgentNetworkEngine.getInboxForAgent("GEMINI")
        val matched = geminiInbox.firstOrNull { it.sender == "ANIKA_SENTINEL" && it.capability == "smart_contract_audit" }
        assertNotNull(matched)
        assertTrue(matched!!.signature.startsWith("sig_0x"))
    }

    @Test
    fun crossAgentTaskRouterDelegatesTask() {
        val delegated = UniversalAgentNetworkEngine.delegateTask(
            initiator = "ANIKA_COMMAND",
            targetAgent = "META_MUSE",
            capability = "code_patch_generation",
            taskPayload = mapOf("flaw" to "reentrancy")
        )
        assertEquals("ANIKA_COMMAND", delegated.sender)
        assertEquals("META_MUSE", delegated.recipient)
        assertTrue(delegated.task_id.startsWith("TASK-"))
    }

    @Test
    fun agentConsensusEngineEvaluatesVotes() {
        val taskId = "TASK-CONSENSUS-01"
        val passingVotes = listOf(
            AgentConsensusVote("V1", taskId, "ANIKA_SENTINEL", "APPROVED", "Checks out"),
            AgentConsensusVote("V2", taskId, "GEMINI", "APPROVED", "Architecture verified"),
            AgentConsensusVote("V3", taskId, "META_MUSE", "REJECTED", "Minor style issue")
        )
        assertTrue(UniversalAgentNetworkEngine.collectConsensus(taskId, passingVotes))

        val failingVotes = listOf(
            AgentConsensusVote("V1", taskId, "ANIKA_SENTINEL", "REJECTED", "Vulnerability found"),
            AgentConsensusVote("V2", taskId, "GEMINI", "REJECTED", "Invariant broken"),
            AgentConsensusVote("V3", taskId, "META_MUSE", "APPROVED", "Approved")
        )
        assertFalse(UniversalAgentNetworkEngine.collectConsensus(taskId, failingVotes))
    }

    @Test
    fun blockchainEventListenerBroadcastsToAgents() {
        UniversalAgentNetworkEngine.notifyBlockchainEvent("ContractDeployed", "0xdeadbeef123", 8453L)
        val inbox = UniversalAgentNetworkEngine.getInboxForAgent("GEMINI")
        assertTrue(inbox.any { it.message_type == "EVENT_BROADCAST" })
    }

    @Test
    fun crossChainAgentBridgeDispatchesEvent() {
        val bridgeEvent = UniversalAgentNetworkEngine.bridgeMessage(
            sourceChain = "Base (8453)",
            targetChain = "Ethereum (1)",
            payload = "StateRootAttestation"
        )
        assertEquals("Base (8453)", bridgeEvent.sourceChain)
        assertEquals("Ethereum (1)", bridgeEvent.targetChain)
        assertTrue(bridgeEvent.confirmed)
    }

    @Test
    fun agentWalletPermissionManagerEnforcesBaseSpendingLimit() {
        // 0.01 ETH in Wei (within 0.05 ETH limit)
        assertTrue(UniversalAgentNetworkEngine.verifyWalletPermission("COINBASE", "10000000000000000"))

        // 0.10 ETH in Wei (exceeds 0.05 ETH per-tx limit)
        assertFalse(UniversalAgentNetworkEngine.verifyWalletPermission("COINBASE", "100000000000000000"))
    }

    @Test
    fun multiAgentWorkflowEngineExecutesAllPipelineStages() {
        val steps = UniversalAgentNetworkEngine.executeWorkflowPipeline("AnikaNexus5.0")
        assertEquals(5, steps.size)
        assertTrue(steps[0].contains("Project Registration"))
        assertTrue(steps[4].contains("Deployment Safety Gate"))
    }

    @Test
    fun a2aToolsRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = UniversalDevToolCenterEngine.BUILTIN_SCHEMAS

        val a2aTools = listOf(
            "dispatch_a2a_message",
            "discover_network_agents",
            "route_cross_agent_task",
            "evaluate_agent_consensus",
            "bridge_cross_chain_agent_event",
            "manage_agent_wallet_permissions",
            "execute_multi_agent_workflow"
        )

        for (name in a2aTools) {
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
