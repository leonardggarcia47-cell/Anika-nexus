package com.example

import com.example.domain.AgentWalletAccessTier
import com.example.domain.AnikaConstants
import com.example.domain.CdpContractKind
import com.example.domain.CdpDeploymentStatus
import com.example.domain.CdpPaymasterConfig
import com.example.domain.CdpTargetNetwork
import com.example.domain.CoinbaseContractFactoryEngine
import com.example.domain.ConnectorProtocolType
import com.example.domain.GasExecutionMode
import com.example.domain.NexusRole
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalAgentNetwork6Engine
import com.example.domain.UniversalAgentNetworkEngine
import com.example.domain.UniversalDevToolCenterEngine
import com.example.network.CoinbaseCdpClient
import com.example.util.NexusCoinbaseFactoryCodec
import com.example.util.NexusCoinbaseFactorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinbaseContractFactoryTest {

    private val owner = AnikaConstants.FOUNDER_WALLET_ADDRESS
    private val validTxHash = "0x" + "a1".repeat(32)
    private val validDeployedAddress = "0x" + "b2".repeat(20)

    @Test
    fun allNineContractGenerators_produceCleanOpenZeppelinSolidityPassingSecurityLab() {
        assertEquals(9, CdpContractKind.entries.size)
        CdpContractKind.entries.forEach { kind ->
            val src = CoinbaseContractFactoryEngine.generateSoliditySource(
                kind = kind,
                contractName = "Anika${kind.name}Contract",
                symbol = "ANK",
                ownerWallet = owner,
                maxSupply = "500000",
                royaltyBps = 500
            )
            assertTrue("${kind.name} missing SPDX", src.contains("SPDX-License-Identifier: MIT"))
            assertTrue("${kind.name} missing pragma 0.8.23", src.contains("pragma solidity 0.8.23;"))
            assertTrue("${kind.name} missing OpenZeppelin import", src.contains("@openzeppelin/contracts/"))

            val lab = CoinbaseContractFactoryEngine.runSecurityLabSuite(
                contractName = "Anika${kind.name}Contract",
                kind = kind,
                sourceCode = src,
                royaltyBps = 500
            )
            assertTrue("${kind.name} failed compilation check", lab.compiledOk)
            assertTrue("${kind.name} failed security lab gates", lab.passedAllGates)
            assertTrue(CoinbaseContractFactoryEngine.isValidEvmAddress(lab.predictedCreate2Address))
        }
    }

    @Test
    fun securityLab_blocksTxOriginSelfdestructUnbalancedBracesAndExcessRoyalty() {
        val txOriginSrc = """
            // SPDX-License-Identifier: MIT
            pragma solidity 0.8.23;
            contract BadAuth {
                address public owner;
                function sweep() external { require(tx.origin == owner); }
            }
        """.trimIndent()
        assertFalse(
            CoinbaseContractFactoryEngine.runSecurityLabSuite("BadAuth", CdpContractKind.CUSTOM_SOLIDITY, txOriginSrc).passedAllGates
        )

        val selfDestructSrc = """
            // SPDX-License-Identifier: MIT
            pragma solidity 0.8.23;
            import "@openzeppelin/contracts/access/Ownable.sol";
            contract BadKill is Ownable {
                constructor(address o) Ownable(o) {}
                function kill(address payable to) external onlyOwner { selfdestruct(to); }
            }
        """.trimIndent()
        assertFalse(
            CoinbaseContractFactoryEngine.runSecurityLabSuite("BadKill", CdpContractKind.CUSTOM_SOLIDITY, selfDestructSrc).passedAllGates
        )

        val unbalancedSrc = """
            // SPDX-License-Identifier: MIT
            pragma solidity 0.8.23;
            contract Broken { function x() external {
        """.trimIndent()
        val unbalanced = CoinbaseContractFactoryEngine.runSecurityLabSuite("Broken", CdpContractKind.CUSTOM_SOLIDITY, unbalancedSrc)
        assertFalse(unbalanced.compiledOk)
        assertFalse(unbalanced.passedAllGates)

        val cleanNft = CoinbaseContractFactoryEngine.generateSoliditySource(CdpContractKind.ERC721_NFT, "GoodNft", "GNFT", owner)
        val overRoyalty = CoinbaseContractFactoryEngine.runSecurityLabSuite("GoodNft", CdpContractKind.ERC721_NFT, cleanNft, royaltyBps = 2600)
        assertFalse(overRoyalty.passedAllGates)

        // Deterministic CREATE2 prediction
        val salt = "0x" + "11".repeat(32)
        val initHash = "22".repeat(32)
        val addr1 = CoinbaseContractFactoryEngine.computeDeterministicCreate2Address(
            CoinbaseContractFactoryEngine.CANONICAL_CREATE2_FACTORY, salt, initHash
        )
        val addr2 = CoinbaseContractFactoryEngine.computeDeterministicCreate2Address(
            CoinbaseContractFactoryEngine.CANONICAL_CREATE2_FACTORY, salt, initHash
        )
        assertEquals(addr1, addr2)
        assertTrue(CoinbaseContractFactoryEngine.isValidEvmAddress(addr1))
    }

    @Test
    fun httpsUrlValidation_rejectsHttpAndPrivateHosts() {
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("", "Bundler").isSuccess)
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("https://api.developer.coinbase.com/rpc/v1/base/abc", "Bundler").isSuccess)
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("http://api.developer.coinbase.com/rpc", "Bundler").isFailure)
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("https://localhost:8545", "Bundler").isFailure)
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("https://169.254.169.254/latest", "Bundler").isFailure)
        assertTrue(CoinbaseContractFactoryEngine.validateHttpsUrl("https://192.168.1.10/rpc", "Bundler").isFailure)
    }

    @Test
    fun gasSponsorship_enforcesHonestAccountingCapsPauseAllowlistAndFallback() {
        val baseCfg = CdpPaymasterConfig(sponsorshipBudgetUsd = 100.0, spentBySponsorUsd = 0.0, perTxMaxSponsorGasUsd = 25.0)
        val ok = CoinbaseContractFactoryEngine.evaluateGasSponsorship(
            config = baseCfg,
            kind = CdpContractKind.ERC721_NFT,
            securityPassed = true,
            gasPriceGwei = 0.05,
            ethUsdPrice = 3200.0
        )
        assertTrue(ok.eligible)
        assertEquals(GasExecutionMode.SPONSORED_PAYMASTER, ok.mode)
        assertEquals(0.0, ok.userGasExpenseUsd, 0.0001)
        assertTrue(ok.sponsorGasExpenseUsd > 0.0)
        assertEquals(ok.estimatedNetworkFeeUsd, ok.sponsorGasExpenseUsd, 0.0001)
        assertTrue(ok.remainingCreditsAfterUsd < 100.0)

        // Insufficient sponsor credits (reject vs user-pays fallback; fee ~$2.96 < $25 cap)
        val lowCredits = baseCfg.copy(sponsorshipBudgetUsd = 0.05, autoFallbackToUserPays = false)
        val rejLow = CoinbaseContractFactoryEngine.evaluateGasSponsorship(lowCredits, CdpContractKind.ERC721_NFT, true, gasPriceGwei = 0.5)
        assertEquals(GasExecutionMode.REJECTED_INSUFFICIENT_CREDITS, rejLow.mode)
        assertFalse(rejLow.eligible)

        val fbLow = lowCredits.copy(autoFallbackToUserPays = true)
        val fbEval = CoinbaseContractFactoryEngine.evaluateGasSponsorship(fbLow, CdpContractKind.ERC721_NFT, true, gasPriceGwei = 0.5)
        assertEquals(GasExecutionMode.USER_PAYS_FALLBACK, fbEval.mode)
        assertEquals(0.0, fbEval.sponsorGasExpenseUsd, 0.0001)
        assertTrue(fbEval.userGasExpenseUsd > 0.0)

        // Per-tx cap exceeded
        val capLow = baseCfg.copy(perTxMaxSponsorGasUsd = 0.10, autoFallbackToUserPays = false)
        val rejCap = CoinbaseContractFactoryEngine.evaluateGasSponsorship(capLow, CdpContractKind.ERC721_NFT, true, gasPriceGwei = 5.0)
        assertEquals(GasExecutionMode.REJECTED_CAP_EXCEEDED, rejCap.mode)

        // Emergency pause blocks even with fallback enabled
        val paused = baseCfg.copy(emergencyPauseActive = true, autoFallbackToUserPays = true)
        val rejPause = CoinbaseContractFactoryEngine.evaluateGasSponsorship(paused, CdpContractKind.ERC721_NFT, true)
        assertEquals(GasExecutionMode.REJECTED_EMERGENCY_PAUSE, rejPause.mode)

        // Non-allowlisted contract kind
        val restricted = baseCfg.copy(allowlistedKinds = setOf(CdpContractKind.ERC20_TOKEN), autoFallbackToUserPays = false)
        val rejKind = CoinbaseContractFactoryEngine.evaluateGasSponsorship(restricted, CdpContractKind.ERC721_NFT, true)
        assertEquals(GasExecutionMode.REJECTED_NOT_ALLOWLISTED, rejKind.mode)
    }

    @Test
    fun unauthorizedDeployments_areBlockedForAutonomousAiMissingApprovalMfaOrSig() {
        val cfg = CdpPaymasterConfig()
        val src = CoinbaseContractFactoryEngine.generateSoliditySource(CdpContractKind.ERC20_TOKEN, "AnikaToken", "ANK", owner)

        assertTrue(
            CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
                config = cfg, contractName = "AnikaToken", symbol = "ANK", kind = CdpContractKind.ERC20_TOKEN,
                network = CdpTargetNetwork.BASE_SEPOLIA, sourceCode = src, ownerWallet = owner,
                founderApproved = true, mfaVerified = true, walletSignatureRef = "sig-ok", callerIsAutonomousAi = true
            ).isFailure
        )
        assertTrue(
            CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
                config = cfg, contractName = "AnikaToken", symbol = "ANK", kind = CdpContractKind.ERC20_TOKEN,
                network = CdpTargetNetwork.BASE_SEPOLIA, sourceCode = src, ownerWallet = owner,
                founderApproved = false, mfaVerified = true, walletSignatureRef = "sig-ok"
            ).isFailure
        )
        assertTrue(
            CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
                config = cfg, contractName = "AnikaToken", symbol = "ANK", kind = CdpContractKind.ERC20_TOKEN,
                network = CdpTargetNetwork.BASE_SEPOLIA, sourceCode = src, ownerWallet = owner,
                founderApproved = true, mfaVerified = false, walletSignatureRef = "sig-ok"
            ).isFailure
        )
        assertTrue(
            CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
                config = cfg, contractName = "AnikaToken", symbol = "ANK", kind = CdpContractKind.ERC20_TOKEN,
                network = CdpTargetNetwork.BASE_SEPOLIA, sourceCode = src, ownerWallet = owner,
                founderApproved = true, mfaVerified = true, walletSignatureRef = "   "
            ).isFailure
        )
    }

    @Test
    fun twelveStepPipeline_receiptVerificationTimelockRollbackAndPortfolioLink() {
        val cfg = CdpPaymasterConfig()
        assertEquals(CoinbaseContractFactoryEngine.LIVE_STATUS_AWAITING, cfg.liveStatusLabel())

        val pearl = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Mindanao Giant Clam Pearl",
            description = "1:1:1 linked specimen",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-8453",
            weightGrams = 42.5,
            ownerName = "Garcia Holdings LLC",
            ownerWallet = owner,
            custodyLocation = "Elk Plain Vault",
            ownerDeclaredValuationUsd = 50000.0,
            nowMillis = 1000L
        ).getOrThrow()

        val src = CoinbaseContractFactoryEngine.generateSoliditySource(
            kind = CdpContractKind.ASSET_PROVENANCE_REGISTRY,
            contractName = "OceanPearlDeed",
            symbol = "OAF",
            ownerWallet = owner,
            linkedDigitalIdentityId = pearl.digitalIdentityId,
            linkedSerialNumber = pearl.identitySpec.serialNumber
        )

        // 1) Sepolia sandbox staging
        val (sepoliaRec, sepoliaGas) = CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
            config = cfg,
            contractName = "OceanPearlDeed",
            symbol = "OAF",
            kind = CdpContractKind.ASSET_PROVENANCE_REGISTRY,
            network = CdpTargetNetwork.BASE_SEPOLIA,
            sourceCode = src,
            ownerWallet = owner,
            royaltyBps = 500,
            founderApproved = true,
            mfaVerified = true,
            walletSignatureRef = "eip191-founder-001",
            linkedAsset = pearl,
            runInSandbox = true,
            nowMillis = 2000L
        ).getOrThrow()

        assertEquals(12, sepoliaRec.pipelineSteps.size)
        assertEquals(CdpDeploymentStatus.SIMULATED_USEROP, sepoliaRec.status)
        assertTrue(sepoliaRec.simulated)
        assertNull(sepoliaRec.txHash)
        assertNull(sepoliaRec.deployedAddress)
        assertEquals(0.0, sepoliaGas.userGasExpenseUsd, 0.0001)
        assertTrue(sepoliaGas.sponsorGasExpenseUsd > 0.0)
        assertEquals(pearl.digitalIdentityId, sepoliaRec.linkedDigitalIdentityId)
        assertEquals("OAF-PRL-8453", sepoliaRec.linkedSerialNumber)
        assertTrue(sepoliaRec.pipelineSteps.last().statusNote.contains("legal title not auto-transferred"))

        // 2) Mainnet non-sandbox staging without CDP creds -> AWAITING_LIVE_CREDENTIALS
        val (mainnetRec, _) = CoinbaseContractFactoryEngine.stageTwelveStepDeployment(
            config = cfg,
            contractName = "OceanPearlDeed",
            symbol = "OAF",
            kind = CdpContractKind.ASSET_PROVENANCE_REGISTRY,
            network = CdpTargetNetwork.BASE_MAINNET,
            sourceCode = src,
            ownerWallet = owner,
            founderApproved = true,
            mfaVerified = true,
            walletSignatureRef = "eip191-founder-002",
            runInSandbox = false,
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals(CdpDeploymentStatus.AWAITING_LIVE_CREDENTIALS, mainnetRec.status)

        // 3) Reject BaseScan verify before receipt confirmation
        assertTrue(CoinbaseContractFactoryEngine.recordBaseScanVerification(mainnetRec, "guid-123").isFailure)

        // 4) Reject invalid receipt hashes/addresses
        assertTrue(CoinbaseContractFactoryEngine.confirmOnChainDeploymentReceipt(mainnetRec, "0x123", validDeployedAddress).isFailure)
        assertTrue(CoinbaseContractFactoryEngine.confirmOnChainDeploymentReceipt(mainnetRec, validTxHash, "0xdead").isFailure)

        // 5) Confirm valid on-chain receipt
        val confirmed = CoinbaseContractFactoryEngine.confirmOnChainDeploymentReceipt(
            mainnetRec, validTxHash, validDeployedAddress, nowMillis = 4000L
        ).getOrThrow()
        assertEquals(CdpDeploymentStatus.DEPLOYED_CONFIRMED, confirmed.status)
        assertFalse(confirmed.simulated)
        assertEquals(validTxHash, confirmed.txHash)
        assertEquals(validDeployedAddress, confirmed.deployedAddress)
        assertTrue(confirmed.pipelineSteps.first { it.stepNumber == 10 }.completed)

        // 6) Verify source on BaseScan
        val verified = CoinbaseContractFactoryEngine.recordBaseScanVerification(confirmed, "bs-guid-8453", 5000L).getOrThrow()
        assertEquals(CdpDeploymentStatus.VERIFIED_BASESCAN, verified.status)
        assertTrue(verified.baseScanVerified)
        assertEquals("bs-guid-8453", verified.baseScanGuid)
        assertTrue(verified.pipelineSteps.first { it.stepNumber == 11 }.completed)

        // 7) 48h upgrade timelock requires MFA and enforces >= 48h
        assertTrue(CoinbaseContractFactoryEngine.queueUpgradeTimelock(verified, 12L, founderMfaVerified = false, nowMillis = 6000L).isFailure)
        val locked = CoinbaseContractFactoryEngine.queueUpgradeTimelock(verified, 12L, founderMfaVerified = true, nowMillis = 6000L).getOrThrow()
        assertEquals(6000L + CoinbaseContractFactoryEngine.MIN_UPGRADE_TIMELOCK_MILLIS, locked.upgradeTimelockUnlockAtMillis)

        // 8) Rollback
        val rolled = CoinbaseContractFactoryEngine.rollbackDeployment(locked, "Superseded by v1.1.0", 7000L)
        assertEquals(CdpDeploymentStatus.ROLLED_BACK, rolled.status)

        // 9) Simulated CDP RPC endpoints
        val rpc = CoinbaseContractFactoryEngine.simulateCdpRpc("pm_getPaymasterStubData", CdpTargetNetwork.BASE_SEPOLIA, cfg, nowMillis = 8000L)
        assertTrue(rpc.simulated)
        assertTrue(rpc.responseJson.contains("paymasterData"))
        assertTrue(rpc.banner.contains("Awaiting Coinbase CDP credentials"))
    }

    @Test
    fun auditChainAndEncryptedCodec_detectTamperingAndBlockSecrets() {
        val e1 = CoinbaseContractFactoryEngine.appendAudit(emptyList(), "INIT", "Founder", "Initialized", true, 1000L)
        val e2 = CoinbaseContractFactoryEngine.appendAudit(listOf(e1), "SCAN", "Founder", "Passed lab", true, 2000L)
        val chain = listOf(e1, e2)
        assertTrue(CoinbaseContractFactoryEngine.verifyAuditChain(chain))
        assertFalse(CoinbaseContractFactoryEngine.verifyAuditChain(listOf(e1, e2.copy(detail = "Tampered"))))

        val cfg = CdpPaymasterConfig(cdpProjectId = "proj-anika-dev", sponsorshipBudgetUsd = 300.0, hasSealedCdpApiKey = true)
        val rpc = CoinbaseContractFactoryEngine.simulateCdpRpc("cdp_createSmartWallet", CdpTargetNetwork.BASE_MAINNET, cfg, nowMillis = 3000L)
        val snap = NexusCoinbaseFactorySnapshot(
            savedAtMillis = 4000L,
            config = cfg,
            auditChain = chain,
            rpcLogs = listOf(rpc)
        )
        val sealed = NexusCoinbaseFactoryCodec.encodeSealedJson(snap)
        val decoded = NexusCoinbaseFactoryCodec.decodeAndVerifySealedJson(
            sealed, hasSealedCdpKey = true, hasSealedBaseScanKey = false
        ).getOrThrow()
        assertEquals("proj-anika-dev", decoded.config.cdpProjectId)
        assertTrue(decoded.config.hasSealedCdpApiKey)
        assertEquals(2, decoded.auditChain.size)
        assertEquals(1, decoded.rpcLogs.size)

        // Tamper detection
        assertTrue(NexusCoinbaseFactoryCodec.decodeAndVerifySealedJson(sealed.replace("proj-anika-dev", "tampered-proj")).isFailure)
        // Forbidden secret rejection
        assertTrue(
            NexusCoinbaseFactoryCodec.decodeAndVerifySealedJson(
                sealed.replace("proj-anika-dev", "\",\"cdpApiKey\":\"secret_cdp_token_12345\",\"x\":\"")
            ).isFailure
        )
    }

    @Test
    fun liveCdpClientProbe_rejectsMissingCredentialsOrMissingMfa() {
        val emptyCfg = CdpPaymasterConfig()
        val noCreds = CoinbaseCdpClient.probeSupportedEntryPoints(emptyCfg, sealedApiKey = null, founderMfaVerified = true)
        assertTrue(noCreds.isFailure)
        assertTrue(noCreds.exceptionOrNull()?.message?.contains("Awaiting Coinbase CDP credentials") == true)

        val stagedCfg = CdpPaymasterConfig(
            cdpProjectId = "proj-1",
            bundlerRpcUrl = "https://api.developer.coinbase.com/rpc/v1/base/example",
            paymasterRpcUrl = "https://api.developer.coinbase.com/rpc/v1/base/example",
            hasSealedCdpApiKey = true
        )
        val noMfa = CoinbaseCdpClient.probeSupportedEntryPoints(stagedCfg, sealedApiKey = "test-key-1234567890", founderMfaVerified = false)
        assertTrue(noMfa.isFailure)
        assertTrue(noMfa.exceptionOrNull() is SecurityException)
    }

    @Test
    fun universalAgentNetworkAndSixSharedTools_registeredWithProperApprovalGates() {
        val a2a = UniversalAgentNetworkEngine.getRegisteredAgents()
            .firstOrNull { it.agentId == CoinbaseContractFactoryEngine.AGENT_ID_A2A }
        assertNotNull(a2a)
        assertEquals("AWAITING_CREDENTIALS", a2a!!.status)
        assertTrue(a2a.capabilities.contains("erc4337_paymaster_sponsorship"))

        val n6 = UniversalAgentNetwork6Engine.getAllAgents()
            .firstOrNull { it.agentId == CoinbaseContractFactoryEngine.AGENT_ID_NEXUS6 }
        assertNotNull(n6)
        assertEquals(ConnectorProtocolType.REST_API, n6!!.connectorType)
        assertEquals(AgentWalletAccessTier.NONE_UNTIL_APPROVED, n6.walletTier)

        val catalogEntry = UniversalAgentNetwork6Engine.getUniversalToolCatalog()
            .firstOrNull { it.toolId == "TL-WEB3-03" }
        assertNotNull(catalogEntry)

        val cdpTools = UniversalDevToolCenterEngine.TOOL_REGISTRY
            .filter { it.category == "Coinbase Contract Factory" }
        assertEquals(6, cdpTools.size)

        listOf(
            "cdp_generate_solidity_contract",
            "cdp_run_contract_security_lab",
            "cdp_check_gas_sponsorship",
            "cdp_simulate_bundler_rpc"
        ).forEach { name ->
            val spec = cdpTools.first { it.name == name }
            val log = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
                callerRole = spec.minRole,
                mfaVerified = false,
                knowledgeDocs = emptyList(),
                coordinatorTasks = emptyList(),
                nowMillis = 9000L
            )
            assertEquals("Tool $name should execute", ToolCallStatus.EXECUTED, log.status)
        }

        listOf("cdp_stage_sponsored_deployment", "cdp_activate_live_paymaster").forEach { name ->
            val spec = cdpTools.first { it.name == name }
            assertTrue("$name must be privileged", spec.privileged)
            assertTrue("$name must require Founder MFA", spec.requiresFounderMfa)
            val queued = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.META_MUSE,
                callerRole = NexusRole.FOUNDER_ADMIN,
                mfaVerified = true,
                knowledgeDocs = emptyList(),
                coordinatorTasks = emptyList(),
                nowMillis = 10000L
            )
            assertEquals("$name must queue for Founder approval", ToolCallStatus.PENDING_FOUNDER_APPROVAL, queued.status)
        }
    }
}
