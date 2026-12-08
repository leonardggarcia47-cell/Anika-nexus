package com.example

import com.example.domain.AnikaConstants
import com.example.domain.IfsAuthConfig
import com.example.domain.IfsAuthScheme
import com.example.domain.IfsConnectorEngine
import com.example.domain.IfsSyncStatus
import com.example.domain.IfsWorkflowTemplate
import com.example.domain.NexusRole
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SpecimenVerificationStatus
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalAgentNetwork6Engine
import com.example.domain.UniversalAgentNetworkEngine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.ConnectorProtocolType
import com.example.domain.AgentWalletAccessTier
import com.example.util.NexusIfsConnectorCodec
import com.example.util.NexusIfsConnectorSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IfsConnectorIntegrationTest {

    @Test
    fun defaultAuthConfig_isAwaitingCredentialsAndBlocksLiveActivation() {
        val cfg = IfsAuthConfig()
        assertFalse(cfg.isCompleteForFutureActivation())
        assertEquals(IfsConnectorEngine.LIVE_STATUS_AWAITING, cfg.liveStatusLabel())

        val liveAttempt = IfsConnectorEngine.evaluateLiveActivationRequest(cfg, founderMfaVerified = true)
        assertTrue(liveAttempt.isFailure)
        assertTrue(liveAttempt.exceptionOrNull()!!.message!!.contains("Awaiting IFS credentials"))
    }

    @Test
    fun authConfigValidation_enforcesHttpsAndBlocksPrivateHosts() {
        assertTrue(IfsConnectorEngine.validateHttpsEndpointUrl("http://tenant.ifs.cloud", "Tenant URL").isFailure)
        assertTrue(IfsConnectorEngine.validateHttpsEndpointUrl("https://localhost/ifs", "Tenant URL").isFailure)
        assertTrue(IfsConnectorEngine.validateHttpsEndpointUrl("https://169.254.169.254/latest", "Tenant URL").isFailure)
        assertTrue(IfsConnectorEngine.validateHttpsEndpointUrl("https://192.168.1.50/ifs", "Tenant URL").isFailure)

        val validCfg = IfsConnectorEngine.validateAndBuildAuthConfig(
            providerDisplayName = "IFS Cloud Production (Future)",
            tenantBaseUrl = "https://anika.ifs.cloud/",
            tokenEndpointUrl = "https://anika.ifs.cloud/auth/realms/anika/protocol/openid-connect/token",
            clientId = "anika-nexus-erp-client",
            oauthScope = "openid profile offline_access",
            environmentTag = "PROD",
            authScheme = IfsAuthScheme.OAUTH2_CLIENT_CREDENTIALS,
            hasSealedClientSecret = true,
            nowMillis = 1000L
        ).getOrThrow()

        assertEquals("https://anika.ifs.cloud", validCfg.tenantBaseUrl)
        assertTrue(validCfg.isCompleteForFutureActivation())
        // Requires Founder MFA for live activation check
        assertTrue(IfsConnectorEngine.evaluateLiveActivationRequest(validCfg, founderMfaVerified = false).isFailure)
        assertTrue(IfsConnectorEngine.evaluateLiveActivationRequest(validCfg, founderMfaVerified = true).isSuccess)
    }

    @Test
    fun simulatedEndpointsAndMcpAdapter_returnClearlyLabeledSandboxResponses() {
        val adapter = IfsConnectorEngine.createSandboxAdapter()
        assertEquals(IfsConnectorEngine.LIVE_STATUS_AWAITING, adapter.liveStatusLabel())

        val ping = adapter.probeHealth(1000L)
        assertEquals(200, ping.httpStatus)
        assertTrue(ping.simulated)
        assertTrue(ping.banner.contains("SIMULATED DEV SANDBOX"))
        assertTrue(ping.responseJson.contains("Awaiting IFS credentials"))

        val list = adapter.listEquipmentObjects(emptyList(), 2000L)
        assertEquals(200, list.httpStatus)
        assertTrue(list.simulated)
        assertTrue(list.responseJson.contains("\"@odata.count\": 0"))

        val wo = adapter.createWorkOrder("IFS-OBJ-PRL-001", "Spectroscopic check", "HIGH", 3000L)
        assertEquals(201, wo.httpStatus)
        assertTrue(wo.simulated)
        assertTrue(wo.responseJson.contains("WO-SIM-"))

        val trf = adapter.stageCustodyTransfer(null, "Vault B", "AGR-2026-01", 4000L)
        assertEquals(202, trf.httpStatus)
        assertTrue(trf.simulated)
        assertTrue(trf.responseJson.contains("executed ownership agreement"))

        val mcpPing = adapter.dispatchMcp("ping", nowMillis = 5000L)
        assertNull(mcpPing.errorMessage)
        assertTrue(mcpPing.simulated)

        val mcpTools = adapter.dispatchMcp("tools/list", nowMillis = 6000L)
        assertNull(mcpTools.errorMessage)
        assertTrue(mcpTools.resultJson.contains("ifs.equipment.sync_portfolio_asset"))

        val mcpCallOk = adapter.dispatchMcp("tools/call", mapOf("name" to "ifs.workorder.create_inspection"), 7000L)
        assertNull(mcpCallOk.errorMessage)
        assertTrue(mcpCallOk.resultJson.contains("SIMULATED_SANDBOX_EXECUTED"))

        val mcpCallBad = adapter.dispatchMcp("tools/call", mapOf("name" to "ifs.unknown.tool"), 8000L)
        assertNotNull(mcpCallBad.errorMessage)

        val mcpRead = adapter.dispatchMcp("resources/read", mapOf("uri" to "ifs://sandbox/status"), 9000L)
        assertNull(mcpRead.errorMessage)
    }

    @Test
    fun portfolioBridgeAndWorkflows_preserveOneToOneIdentityAndValuationSeparation() {
        val pearl = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Pacific Pearl #1",
            description = "Documented specimen",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-777",
            weightGrams = 30.0,
            ownerName = "Garcia Holdings LLC",
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            custodyLocation = "Vault Alpha",
            ownerDeclaredValuationUsd = 20000.0,
            nowMillis = 1000L
        ).getOrThrow()

        val examined = PhysicalAssetForgeEngine.addGemologicalReport(
            current = pearl,
            labName = "Test Lab",
            reportNumber = "RPT-777",
            examDateIso = "2026-12-07",
            resultSummary = "Non-nacreous calcareous pearl.",
            newStatus = SpecimenVerificationStatus.EXPERT_VERIFIED,
            nowMillis = 2000L
        ).getOrThrow()

        val appraised = PhysicalAssetForgeEngine.recordIndependentAppraisal(
            current = examined,
            appraisedUsd = 16500.0,
            appraiserName = "Independent Gemologist",
            appraisalDateIso = "2026-12-07",
            nowMillis = 3000L
        ).getOrThrow()

        val adapter = IfsConnectorEngine.createSandboxAdapter()
        val mapping = adapter.syncPortfolioAsset(appraised, nowMillis = 4000L)
        assertEquals("IFS-OBJ-OAF-PRL-777", mapping.ifsObjectId)
        assertEquals(appraised.digitalIdentityId, mapping.digitalIdentityId)
        assertEquals(IfsSyncStatus.SIMULATED_TEST_SYNCED, mapping.syncStatus)
        assertEquals(20000.0, mapping.ownerDeclaredValuationUsd!!, 0.001)
        assertEquals(16500.0, mapping.independentAppraisalUsd!!, 0.001)
        assertTrue(mapping.payloadJson.contains("1_ASSET_1_DIGITAL_IDENTITY_1_NFT"))
        assertTrue(mapping.payloadJson.contains("executed ownership agreement"))

        // Run all 4 enterprise workflows in sandbox
        IfsWorkflowTemplate.entries.forEach { wf ->
            val run = IfsConnectorEngine.executeWorkflowInSandbox(wf, appraised, nowMillis = 5000L)
            assertTrue(run.simulated)
            assertEquals(wf.stepTitles.size, run.steps.size)
            assertEquals(IfsConnectorEngine.LIVE_STATUS_AWAITING, run.liveConnectivityStatus)
            assertEquals(64, run.chainDigestSha256.length)
        }
    }

    @Test
    fun ifsRegisteredInUniversalAgentNetworkAndSharedTools() {
        val a2a = UniversalAgentNetworkEngine.getAgent(IfsConnectorEngine.AGENT_ID_A2A)
        assertNotNull(a2a)
        assertEquals("AWAITING_CREDENTIALS", a2a!!.status)
        assertTrue(a2a.capabilities.contains("ifs_mcp_adapter"))

        val n6 = UniversalAgentNetwork6Engine.getAllAgents().firstOrNull { it.agentId == IfsConnectorEngine.AGENT_ID_NEXUS6 }
        assertNotNull(n6)
        assertEquals(ConnectorProtocolType.MCP, n6!!.connectorType)
        assertEquals(AgentWalletAccessTier.NONE_UNTIL_APPROVED, n6.walletTier)

        val catalogEntry = UniversalAgentNetwork6Engine.getUniversalToolCatalog().firstOrNull { it.toolId == "TL-ERP-01" }
        assertNotNull(catalogEntry)

        val ifsTools = UniversalDevToolCenterEngine.TOOL_REGISTRY.filter { it.category == "IFS Enterprise Connector" }
        assertEquals(5, ifsTools.size)

        listOf(
            "ifs_probe_connector_status",
            "ifs_test_simulated_endpoint",
            "ifs_mcp_call_sandbox",
            "ifs_map_portfolio_asset"
        ).forEach { name ->
            val spec = ifsTools.first { it.name == name }
            val log = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
                callerRole = spec.minRole,
                mfaVerified = false,
                knowledgeDocs = emptyList(),
                coordinatorTasks = emptyList(),
                nowMillis = 6000L
            )
            assertEquals("Tool $name should execute", ToolCallStatus.EXECUTED, log.status)
        }

        val liveTool = ifsTools.first { it.name == "ifs_activate_live_connection" }
        assertTrue(liveTool.privileged)
        assertTrue(liveTool.requiresFounderMfa)
        val queued = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = liveTool.name,
            rawArgsJson = liveTool.sampleArgsJson,
            callerBuilder = SharedBuilderIdentity.META_MUSE,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            knowledgeDocs = emptyList(),
            coordinatorTasks = emptyList(),
            nowMillis = 7000L
        )
        assertEquals(ToolCallStatus.PENDING_FOUNDER_APPROVAL, queued.status)
    }

    @Test
    fun encryptedCodec_roundTripsDetectsTamperAndBlocksClientSecrets() {
        val adapter = IfsConnectorEngine.createSandboxAdapter()
        val snap = NexusIfsConnectorSnapshot(
            savedAtMillis = 8000L,
            authConfig = IfsAuthConfig(clientId = "anika-dev-client", hasSealedClientSecret = true),
            workflowRuns = listOf(IfsConnectorEngine.executeWorkflowInSandbox(IfsWorkflowTemplate.ASSET_ONBOARDING_SYNC, null, nowMillis = 8000L)),
            endpointLogs = listOf(adapter.probeHealth(8000L))
        )
        val sealed = NexusIfsConnectorCodec.encodeSealedJson(snap)
        val decoded = NexusIfsConnectorCodec.decodeAndVerifySealedJson(sealed, hasSealedSecret = true).getOrThrow()
        assertEquals("anika-dev-client", decoded.authConfig.clientId)
        assertTrue(decoded.authConfig.hasSealedClientSecret)
        assertEquals(1, decoded.workflowRuns.size)
        assertEquals(1, decoded.endpointLogs.size)

        assertTrue(NexusIfsConnectorCodec.decodeAndVerifySealedJson(sealed.replace("anika-dev-client", "tampered")).isFailure)
        assertTrue(
            NexusIfsConnectorCodec.decodeAndVerifySealedJson(
                sealed.replace("anika-dev-client", "\",\"clientSecret\":\"super_secret_value\",\"x\":\"")
            ).isFailure
        )
    }
}
