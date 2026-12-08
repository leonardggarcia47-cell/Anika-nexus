package com.example

import com.example.data.local.AssetEntity
import com.example.domain.AgentDepartment
import com.example.domain.AgentRuntimeStatus
import com.example.domain.AgentWalletAccessTier
import com.example.domain.AnikaConstants
import com.example.domain.CdpContractKind
import com.example.domain.CdpDeploymentRecord
import com.example.domain.CdpDeploymentStatus
import com.example.domain.CdpTargetNetwork
import com.example.domain.CreativeProductionStage
import com.example.domain.DelegationTaskStatus
import com.example.domain.GasExecutionMode
import com.example.domain.GatewayConnectionStatus
import com.example.domain.GatewayProtocol
import com.example.domain.KnowledgeVerificationTier
import com.example.domain.MemoryScope
import com.example.domain.NexusEventType
import com.example.domain.NexusRole
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.ReconciliationStatus
import com.example.domain.ResearchDomainCategory
import com.example.domain.SignatureEnvelopeStatus
import com.example.domain.SunoCatalog
import com.example.domain.UniversalAssetReconciliationEngine
import com.example.domain.UniversalAssetSource
import com.example.domain.UniversalDepartmentRegistry
import com.example.domain.UniversalDomainWorkspacesEngine
import com.example.domain.UniversalIntegrationGatewayEngine
import com.example.domain.UniversalPlatformFoundationEngine
import com.example.network.UniversalGatewayHttpClient
import com.example.util.NexusUniversalPlatformCodec
import com.example.util.NexusUniversalPlatformSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalPlatformRebuildTest {

    @Test
    fun primaryIdentityAndNetworkConstants_matchDirective() {
        assertEquals("leonardg.base.eth", AnikaConstants.PRIMARY_IDENTITY_ENS)
        assertEquals(8453L, AnikaConstants.BASE_CHAIN_ID)
        assertEquals(84532L, AnikaConstants.BASE_SEPOLIA_CHAIN_ID)
    }

    @Test
    fun departmentRegistry_containsExact70NamedNonAutonomousAgentsAcross8Departments() {
        val agents = UniversalDepartmentRegistry.ALL_AGENTS
        assertEquals(8, AgentDepartment.entries.size)
        assertEquals(70, agents.size)
        assertEquals(70, agents.map { it.agentId }.toSet().size)

        val expectedCounts = mapOf(
            AgentDepartment.EXECUTIVE_INTELLIGENCE to 6,
            AgentDepartment.FINANCIAL_INTELLIGENCE to 9,
            AgentDepartment.WEB3_BLOCKCHAIN to 10,
            AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT to 8,
            AgentDepartment.AI_RESEARCH_DEV to 10,
            AgentDepartment.MUSIC_ENTERTAINMENT to 11,
            AgentDepartment.ENTERPRISE_OPERATIONS to 8,
            AgentDepartment.EDUCATION_RESEARCH to 8
        )
        expectedCounts.forEach { (dept, count) ->
            assertEquals("Department ${dept.code} agent count", count, agents.count { it.department == dept })
        }

        assertTrue(agents.none { it.autonomousExecutionAllowed })
        assertTrue(agents.all { it.walletTier == AgentWalletAccessTier.NONE_UNTIL_APPROVED })

        // Verify emergency pause puts every agent into PAUSED state
        assertTrue(agents.all { it.runtimeStatus(emptySet(), emergencyPause = true) == AgentRuntimeStatus.PAUSED })
    }

    @Test
    fun universalEventBus_supportsAll12EventTypesAndDetectsTampering() {
        assertEquals(12, NexusEventType.entries.size)
        val chain = mutableListOf<com.example.domain.NexusPlatformEvent>()
        NexusEventType.entries.forEachIndexed { idx, type ->
            val evt = UniversalPlatformFoundationEngine.publishEvent(
                existingChain = chain,
                type = type,
                sourceModule = "TEST_HARNESS",
                actor = AnikaConstants.PRIMARY_IDENTITY_ENS,
                summary = "Event for ${type.topic}",
                subjectAssetId = "UAI-ANIKA-RM-0000000$idx",
                nowMillis = 1765152000000L + idx * 1000L
            )
            assertTrue("Event $type should notify at least one subscriber", evt.notifiedAgentCount > 0)
            chain.add(evt)
        }
        assertEquals(12, chain.size)
        assertEquals("GENESIS", chain.first().previousHash)
        assertTrue(UniversalPlatformFoundationEngine.verifyEventChain(chain))

        // Tamper with a middle summary and confirm chain verification fails
        val tampered = chain.toMutableList()
        tampered[5] = tampered[5].copy(summary = "Tampered summary")
        assertFalse(UniversalPlatformFoundationEngine.verifyEventChain(tampered))
    }

    @Test
    fun assetReconciliation_unifiesAllSourcesPreservesSunoVersionsAndSeparatesValuations() {
        val pearlBase = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Pacific Heritage Giant Clam Pearl #1",
            description = "Natural non-nacreous calcareous Tridacna gigas specimen.",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "ANIKA-PEARL-001",
            weightGrams = 142.5,
            ownerName = "Leonard Garcia",
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            ownerDeclaredValuationUsd = 150000.0,
            nowMillis = 1765152000000L
        ).getOrThrow()
        val pearlWithAppraisal = pearlBase.copy(independentAppraisalUsd = 120000.0)

        val roomAsset = AssetEntity(
            id = 1L,
            title = "Anika Master IP Deed",
            category = "Intellectual Property",
            valuationUsd = 50000.0,
            tokenSymbol = "ANIKA",
            tokenSupply = 1000.0,
            tokenUnitPriceUsd = 50.0,
            tokenValueUsd = 50000.0,
            sha256Digest = "a".repeat(64),
            isAnchored = true,
            anchorTxHash = "0x" + "b".repeat(64),
            receiptBlock = 25000000L,
            assetId = "IP-MASTER-001",
            createdAt = 1765152000000L
        )

        val cdpDeployment = CdpDeploymentRecord(
            deploymentId = "CDP-DEP-001",
            contractName = "AnikaOceanPearlNFT",
            contractSymbol = "AOPEARL",
            contractKind = CdpContractKind.ASSET_PROVENANCE_REGISTRY,
            version = "1.0.0",
            network = CdpTargetNetwork.BASE_MAINNET,
            sourceCode = "// SPDX-License-Identifier: MIT",
            sourceSha256 = "c".repeat(64),
            abiPreviewJson = "[]",
            initCodeSha256 = "d".repeat(64),
            create2SaltHex = "0x" + "1".repeat(64),
            predictedAddress = "0x1111111111111111111111111111111111111111",
            deployedAddress = "0x2222222222222222222222222222222222222222",
            txHash = "0x" + "e".repeat(64),
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            smartWalletAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            royaltyBps = 750,
            gasMode = GasExecutionMode.SPONSORED_PAYMASTER,
            userGasExpenseUsd = 0.0,
            sponsorGasExpenseUsd = 1.45,
            founderApproved = true,
            mfaVerified = true,
            walletSignatureRef = "sig-ref-1",
            linkedDigitalIdentityId = pearlWithAppraisal.digitalIdentityId,
            linkedSerialNumber = "ANIKA-PEARL-001",
            status = CdpDeploymentStatus.DEPLOYED_CONFIRMED,
            simulated = false,
            pipelineSteps = emptyList(),
            createdAtMillis = 1765152000000L,
            updatedAtMillis = 1765152000000L
        )

        val sheet1 = UniversalAssetReconciliationEngine.importGoogleSheetsTabCsv(
            tab = UniversalAssetSource.GOOGLE_SHEET_TAB_1,
            rawText = "title,category,serial,account,owner_valuation,independent_appraisal,market_price,version\n" +
                "Midnight Bounce,Audio,ISRC-001,audio@anika.test,1200,900,850,radio_edit",
            nowMillis = 1765152000000L
        ).getOrThrow()
        val sheet2 = UniversalAssetReconciliationEngine.importGoogleSheetsTabCsv(
            tab = UniversalAssetSource.GOOGLE_SHEET_TAB_2,
            rawText = "title\tcategory\tdoc\tmarket_price\nOcean Documentary Cut\tVideo\tdrive://vid_01\t4000",
            nowMillis = 1765152000000L
        ).getOrThrow()
        val sheet3 = UniversalAssetReconciliationEngine.importGoogleSheetsTabCsv(
            tab = UniversalAssetSource.GOOGLE_SHEET_TAB_3,
            rawText = "asset_name,type,doc,owner_val\nNexus Runtime Spec,Software,drive://spec_01,10000",
            nowMillis = 1765152000000L
        ).getOrThrow()
        val sheet4 = UniversalAssetReconciliationEngine.importGoogleSheetsTabCsv(
            tab = UniversalAssetSource.GOOGLE_SHEET_TAB_4,
            rawText = "name,class,serial,declared,appraisal,market,nft_contract,token_id\n" +
                "Harbor Specimen #2,Physical,SN-HARBOR-02,25000,22000,21000,0x3333333333333333333333333333333333333333,42",
            nowMillis = 1765152000000L
        ).getOrThrow()

        // Include one intentional exact duplicate of sheet1[0] to verify deduplication count
        val allSheets = sheet1 + sheet1.first() + sheet2 + sheet3 + sheet4

        val (reconciled, summary) = UniversalAssetReconciliationEngine.reconcileAllSources(
            roomAssets = listOf(roomAsset),
            portfolioAssets = listOf(pearlWithAppraisal),
            cdpDeployments = listOf(cdpDeployment),
            sunoTracks = SunoCatalog.tracks,
            importedSheetRecords = allSheets,
            nowMillis = 1765152000000L
        )

        assertEquals(44, SunoCatalog.tracks.size)
        // 1 physical + 1 room + 44 suno + 1 contract + 4 unique sheet rows = 51
        assertEquals(51, summary.totalRecords)
        assertEquals(51, reconciled.size)
        assertEquals(1, summary.exactDuplicatesSkipped)
        assertTrue(reconciled.all { it.universalAssetId.startsWith("UAI-ANIKA-") })
        assertEquals(51, reconciled.map { it.universalAssetId }.toSet().size)

        // Suno catalog contains multi-cut songs ("one more time", "one time", "midnight", etc.)
        assertTrue("Distinct Suno versions must be preserved", summary.versionVariantsPreserved > 0)

        // Strictly separated valuation totals (never commingled!)
        // ownerDeclared: 150000 (pearl) + 50000 (room) + 1200 (gs1) + 10000 (gs3) + 25000 (gs4) = 236200
        assertEquals(236200.0, summary.totalOwnerDeclaredUsd, 0.01)
        // independentAppraisal: 120000 (pearl) + 900 (gs1) + 22000 (gs4) = 142900
        assertEquals(142900.0, summary.totalIndependentAppraisalUsd, 0.01)
        // marketObservation: 850 (gs1) + 4000 (gs2) + 21000 (gs4) = 25850
        assertEquals(25850.0, summary.totalMarketObservationUsd, 0.01)

        // Verify matched 1:1 NFT from Sheet 4
        val harbor = reconciled.first { it.title == "Harbor Specimen #2" }
        assertEquals(ReconciliationStatus.MATCHED_NFT, harbor.status)
        assertEquals("42", harbor.nftTokenId)
    }

    @Test
    fun taskDelegation_enforcesDependenciesAndFounderMfaForPrivilegedTasks_andSignsMessages() {
        val t1 = UniversalPlatformFoundationEngine.delegateTask(
            existingTasks = emptyList(),
            title = "Verify Pearl Appraisal Hash",
            description = "Confirm SHA-256 of GIA PDF",
            fromAgentId = "AGT-EXEC-01",
            toAgentId = "AGT-UAM-01",
            privilegedAction = false,
            nowMillis = 1000L
        ).getOrThrow()
        assertEquals(DelegationTaskStatus.QUEUED, t1.status)

        val t2 = UniversalPlatformFoundationEngine.delegateTask(
            existingTasks = listOf(t1),
            title = "Approve Mainnet Contract Deploy",
            description = "Privileged sign-off after hash check",
            fromAgentId = "AGT-UAM-01",
            toAgentId = "AGT-WEB3-01",
            dependsOnTaskId = t1.taskId,
            privilegedAction = true,
            nowMillis = 2000L
        ).getOrThrow()
        assertEquals(DelegationTaskStatus.AWAITING_FOUNDER_APPROVAL, t2.status)

        // Non-founder or unverified MFA is rejected with SecurityException
        val noMfa = UniversalPlatformFoundationEngine.advanceTaskStatus(
            task = t2,
            allTasks = listOf(t1, t2),
            nextStatus = DelegationTaskStatus.IN_PROGRESS,
            founderRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = false
        )
        assertTrue(noMfa.isFailure)
        assertTrue(noMfa.exceptionOrNull() is SecurityException)

        // Even with Founder + MFA, unfinished prerequisite blocks progress
        val blockedByDep = UniversalPlatformFoundationEngine.advanceTaskStatus(
            task = t2,
            allTasks = listOf(t1, t2),
            nextStatus = DelegationTaskStatus.IN_PROGRESS,
            founderRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true
        )
        assertTrue(blockedByDep.isFailure)
        assertTrue(blockedByDep.exceptionOrNull() is IllegalStateException)

        // Complete t1 first, then t2 succeeds under Founder Admin + MFA
        val t1Done = UniversalPlatformFoundationEngine.advanceTaskStatus(
            task = t1,
            allTasks = listOf(t1, t2),
            nextStatus = DelegationTaskStatus.COMPLETED,
            resultSummary = "Digest matched",
            founderRole = NexusRole.AI_AGENT_AUDITOR,
            mfaVerified = false
        ).getOrThrow()
        val t2Done = UniversalPlatformFoundationEngine.advanceTaskStatus(
            task = t2,
            allTasks = listOf(t1Done, t2),
            nextStatus = DelegationTaskStatus.COMPLETED,
            resultSummary = "Approved by founder",
            founderRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true
        ).getOrThrow()
        assertEquals(DelegationTaskStatus.COMPLETED, t2Done.status)

        // Signed A2A/MCP message envelope
        val msg = UniversalPlatformFoundationEngine.sendAgentMessage(
            fromAgentId = "AGT-EXEC-01",
            toAgentId = "AGT-WEB3-01",
            protocol = "mcp",
            subject = "Deploy packet ready",
            body = "Prerequisite ${t1Done.taskId} verified.",
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals("MCP", msg.protocol)
        assertEquals(64, msg.payloadSha256.length)
    }

    @Test
    fun memoryStore_enforcesVerificationCitationsAndAutoVersions() {
        val rejected = UniversalPlatformFoundationEngine.recordMemory(
            existing = emptyList(),
            scope = MemoryScope.DECISION_RECORD,
            verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
            ownerAgentId = "AGT-EXEC-01",
            title = "Treasury Rule",
            content = "Cap daily outbound transfers.",
            sourceCitation = "   "
        )
        assertTrue(rejected.isFailure)

        val v1 = UniversalPlatformFoundationEngine.recordMemory(
            existing = emptyList(),
            scope = MemoryScope.DECISION_RECORD,
            verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
            ownerAgentId = "AGT-EXEC-01",
            title = "Treasury Rule",
            content = "Cap daily outbound transfers at 0.10 ETH.",
            sourceCitation = "AnikaConstants.kt",
            nowMillis = 100L
        ).getOrThrow()
        assertEquals(1, v1.version)

        val v2 = UniversalPlatformFoundationEngine.recordMemory(
            existing = listOf(v1),
            scope = MemoryScope.DECISION_RECORD,
            verificationTier = KnowledgeVerificationTier.GENERATED_ANALYSIS,
            ownerAgentId = "AGT-FIN-01",
            title = "treasury rule",
            content = "Analysis note comparing gas buffer.",
            sourceCitation = "",
            nowMillis = 200L
        ).getOrThrow()
        assertEquals(2, v2.version)
        assertEquals(KnowledgeVerificationTier.GENERATED_ANALYSIS, v2.verificationTier)
    }

    @Test
    fun integrationGateway_coversAll13ProtocolsEnforcesHonestStatusAndBlocksUnsafeUrls() {
        val providers = UniversalIntegrationGatewayEngine.defaultProviders()
        assertEquals(13, GatewayProtocol.entries.size)
        assertTrue(UniversalIntegrationGatewayEngine.allSupportedProtocolsCovered(providers))

        // Only built-in local Room, Keystore Drive, and Firebase AI Logic start CONNECTED_LIVE
        val liveIds = providers.filter { it.status == GatewayConnectionStatus.CONNECTED_LIVE }.map { it.providerId }.toSet()
        assertEquals(setOf("room_universal_db", "keystore_nexus_drive", "firebase_ai_gemini"), liveIds)

        val externalOpenAi = providers.first { it.providerId == "openai_api" }
        assertEquals(GatewayConnectionStatus.AWAITING_CREDENTIALS, externalOpenAi.status)

        // Reject plaintext http://, private/loopback IP, and internal scheme spoofing on external providers
        assertTrue(
            UniversalIntegrationGatewayEngine.configureProvider(
                current = externalOpenAi,
                endpointUrl = "http://api.openai.com/v1",
                accountLabel = "",
                refreshMinutes = 60,
                hasSealedSecret = true
            ).isFailure
        )
        assertTrue(
            UniversalIntegrationGatewayEngine.configureProvider(
                current = externalOpenAi,
                endpointUrl = "https://127.0.0.1/internal",
                accountLabel = "",
                refreshMinutes = 60,
                hasSealedSecret = true
            ).isFailure
        )
        assertTrue(
            UniversalIntegrationGatewayEngine.configureProvider(
                current = externalOpenAi,
                endpointUrl = "firebase://spoofed-bypass",
                accountLabel = "",
                refreshMinutes = 60,
                hasSealedSecret = true
            ).isFailure
        )
        assertTrue(
            UniversalIntegrationGatewayEngine.configureProvider(
                current = externalOpenAi,
                endpointUrl = "keystore://spoofed-bypass",
                accountLabel = "",
                refreshMinutes = 60,
                hasSealedSecret = true
            ).isFailure
        )

        // Probe client rejects spoofed internal scheme, missing credential, and unverified MFA
        val spoofProbe = UniversalGatewayHttpClient.probeProvider(
            provider = externalOpenAi.copy(endpointUrl = "firebase://spoof"),
            sealedCredential = "secret_token_12345",
            founderMfaVerified = true
        )
        assertFalse(spoofProbe.succeeded)

        val missingCredProbe = UniversalGatewayHttpClient.probeProvider(
            provider = externalOpenAi,
            sealedCredential = null,
            founderMfaVerified = true
        )
        assertFalse(missingCredProbe.succeeded)

        val noMfaProbe = UniversalGatewayHttpClient.probeProvider(
            provider = externalOpenAi,
            sealedCredential = "secret_token_12345",
            founderMfaVerified = false
        )
        assertFalse(noMfaProbe.succeeded)

        // Built-in local provider probe succeeds cleanly without network
        val roomProbe = UniversalGatewayHttpClient.probeProvider(
            provider = providers.first { it.providerId == "room_universal_db" },
            sealedCredential = null,
            founderMfaVerified = false
        )
        assertTrue(roomProbe.succeeded)
    }

    @Test
    fun creativeDocsAndMarineWorkspaces_enforceValidationMfaAndSha256Sealing() {
        val project = UniversalDomainWorkspacesEngine.createMotionPictureProject(
            title = "Neon Tide",
            logline = "Visual album integrating Anika, Leonard, Sara, Muse, and Gemini.",
            linkedMasterTrackId = "suno_01",
            sceneCount = 9,
            nowMillis = 1000L
        ).getOrThrow()
        assertEquals(CreativeProductionStage.CONCEPT_SCRIPT, project.stage)
        assertTrue(project.anikaRole.isNotBlank() && project.leonardRole.isNotBlank() &&
            project.saraRole.isNotBlank() && project.museRole.isNotBlank() && project.geminiRole.isNotBlank())
        val advanced = UniversalDomainWorkspacesEngine.advanceProductionStage(project, nowMillis = 2000L)
        assertEquals(CreativeProductionStage.AUDIO_MASTER_STEMS, advanced.stage)

        // Invalid email rejected
        assertTrue(
            UniversalDomainWorkspacesEngine.createDocumentEnvelope(
                title = "NDA",
                documentType = "NDA",
                recipientName = "Partner",
                recipientEmail = "not-an-email",
                bodyText = "Confidential terms."
            ).isFailure
        )

        val env = UniversalDomainWorkspacesEngine.createDocumentEnvelope(
            title = "Pearl Provenance Transfer",
            documentType = "Ownership Transfer",
            recipientName = "Archive Curator",
            recipientEmail = "curator@example.org",
            bodyText = "Transfer deed terms for specimen ANIKA-PEARL-001.",
            linkedUniversalAssetId = "UAI-ANIKA-PHY-12345678",
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals(64, env.documentSha256.length)
        assertEquals(SignatureEnvelopeStatus.ROUTED_FOR_APPROVAL, env.status)

        // Internal e-sign ack requires verified Founder MFA
        assertTrue(
            UniversalDomainWorkspacesEngine.signEnvelopeInternalAck(
                envelope = env,
                signerIdentity = AnikaConstants.PRIMARY_IDENTITY_ENS,
                founderMfaVerified = false
            ).isFailure
        )
        val signed = UniversalDomainWorkspacesEngine.signEnvelopeInternalAck(
            envelope = env,
            signerIdentity = AnikaConstants.PRIMARY_IDENTITY_ENS,
            founderMfaVerified = true,
            nowMillis = 4000L
        ).getOrThrow()
        assertEquals(SignatureEnvelopeStatus.SIGNED_INTERNAL_ACK, signed.status)
        assertNotNull(signed.signatureReceiptSha256)

        // Marine research record requires citation for VERIFIED_RECORD
        assertTrue(
            UniversalDomainWorkspacesEngine.createResearchRecord(
                category = ResearchDomainCategory.GIANT_CLAM_BIOLOGY,
                title = "Uncited Claim",
                summary = "Missing citation.",
                scientificCitation = "",
                verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD
            ).isFailure
        )
        val grant = UniversalDomainWorkspacesEngine.createResearchRecord(
            category = ResearchDomainCategory.GRANT_OPPORTUNITY,
            title = "Pacific Reef Conservation Grant",
            summary = "Community hatchery education proposal.",
            scientificCitation = "NOAA Coral Reef Conservation Program",
            targetFundingUsd = 75000.0,
            deadlineIso = "2026-09-30",
            nowMillis = 5000L
        ).getOrThrow()
        assertEquals(75000.0, grant.targetFundingUsd ?: 0.0, 0.01)
    }

    @Test
    fun monitoringSnapshot_computesRealLiveCounts() {
        val providers = UniversalIntegrationGatewayEngine.defaultProviders()
        val (reconciled, _) = UniversalAssetReconciliationEngine.reconcileAllSources(
            roomAssets = emptyList(),
            portfolioAssets = emptyList(),
            cdpDeployments = emptyList(),
            sunoTracks = SunoCatalog.tracks
        )
        val event = UniversalPlatformFoundationEngine.publishEvent(
            existingChain = emptyList(),
            type = NexusEventType.ASSET_CREATED,
            sourceModule = "RECONCILER",
            actor = AnikaConstants.PRIMARY_IDENTITY_ENS,
            summary = "Reconciled 44 tracks"
        )
        val snap = UniversalPlatformFoundationEngine.buildMonitoringSnapshot(
            reconciledAssets = reconciled,
            providers = providers,
            tasks = emptyList(),
            eventBus = listOf(event),
            pendingApprovals = 2,
            keystoreStoresLoaded = 4,
            baseBlockNumber = 25123456L,
            baseGasGwei = "0.02",
            openSecurityAlerts = 0,
            auditEntriesChained = 15,
            auditChainValid = true,
            emergencyPause = false
        )
        assertEquals(44, snap.totalRegisteredAssets)
        assertEquals(70, snap.departmentAgentsRegistered)
        assertEquals(3, snap.liveProvidersConnected)
        assertEquals(providers.size, snap.totalProvidersTracked)
        assertEquals(70, snap.agentsOperational + snap.agentsAwaitingCredentials)
        assertEquals(1, snap.eventBusCount)
        assertTrue(snap.eventBusChainValid)
        assertEquals(10, snap.roomDatabaseVersion)
        assertEquals(2, snap.pendingApprovals)
        assertEquals(25123456L, snap.baseBlockNumber)
    }

    @Test
    fun platformCodec_roundTripsVerifiesTamperAndRejectsEmbeddedSecrets() {
        val evt = UniversalPlatformFoundationEngine.publishEvent(
            existingChain = emptyList(),
            type = NexusEventType.EXTERNAL_PROVIDER_SYNC,
            sourceModule = "GATEWAY",
            actor = AnikaConstants.PRIMARY_IDENTITY_ENS,
            summary = "Initial snapshot",
            nowMillis = 1765152000000L
        )
        val snapshot = NexusUniversalPlatformSnapshot(
            savedAtMillis = 1765152000000L,
            eventBus = listOf(evt),
            memories = UniversalPlatformFoundationEngine.defaultVerifiedFoundationMemories(),
            providers = UniversalIntegrationGatewayEngine.defaultProviders(),
            motionPictureProjects = UniversalDomainWorkspacesEngine.defaultMotionPictureProjects(),
            marineResearchRecords = UniversalDomainWorkspacesEngine.defaultMarineResearchLibrary()
        )
        val sealed = NexusUniversalPlatformCodec.encodeSealedJson(snapshot)
        val decoded = NexusUniversalPlatformCodec.decodeAndVerifySealedJson(sealed).getOrThrow()
        assertEquals(1, decoded.eventBus.size)
        assertEquals(3, decoded.memories.size)
        assertEquals(snapshot.providers.size, decoded.providers.size)
        assertEquals(2, decoded.motionPictureProjects.size)
        assertEquals(3, decoded.marineResearchRecords.size)

        // Tamper check fails on modified payload
        val tampered = sealed.replace("Initial snapshot", "Altered snapshot")
        assertTrue(NexusUniversalPlatformCodec.decodeAndVerifySealedJson(tampered).isFailure)

        // Secret exclusion check rejects raw JSON apiKey fields and inline API keys / private keys
        val rawJsonWithApiKey = """{"format":"anika-universal-platform-v1","apiKey":"secret_value_12345"}"""
        val decodeSecretResult = NexusUniversalPlatformCodec.decodeAndVerifySealedJson(rawJsonWithApiKey)
        assertTrue(decodeSecretResult.isFailure)
        assertTrue(decodeSecretResult.exceptionOrNull() is SecurityException)

        val skLeaky = evt.copy(summary = "leaked key sk-proj-abcdefghijklmnopqrstuvwxyz1234")
        val encodeSecretResult = runCatching {
            NexusUniversalPlatformCodec.encodeSealedJson(snapshot.copy(eventBus = listOf(skLeaky)))
        }
        assertTrue(encodeSecretResult.isFailure)
        assertTrue(encodeSecretResult.exceptionOrNull() is SecurityException)
    }
}
