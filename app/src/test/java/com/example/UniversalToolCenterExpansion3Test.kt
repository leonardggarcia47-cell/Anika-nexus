package com.example

import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.AnikaConstants
import com.example.domain.CoordinatedBuildTaskRecord
import com.example.domain.CoordinatorTaskStatus
import com.example.domain.KnowledgeAccessScope
import com.example.domain.NexusRole
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.ToolCallStatus
import com.example.domain.TypeScriptSdkPattern
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.WorkshopLanguage
import com.example.network.AiToolkitBackendClient
import com.example.util.NexusToolCenterCodec
import com.example.util.NexusToolCenterSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM acceptance suite for ANIKA Nexus — AI Application Toolkit &
 * Universal Developer Tool Center (Expansion 3.0, shared contract v3.0.0).
 */
class UniversalToolCenterExpansion3Test {

    @Test
    fun providerVerificationRejectsTryGravityAndApprovesOfficialVercelSdk() {
        val records = UniversalDevToolCenterEngine.PROVIDER_VERIFICATION
        val gravity = records.first { it.observedHost == "trygravity.ai" }
        assertFalse("trygravity.ai must NOT be classified as Vercel-owned SDK", gravity.isVercelOwnedSdk)
        assertEquals("REJECTED_AD_INTERMEDIARY", gravity.decision)

        val official = records.first { it.observedHost == "ai-sdk.dev" }
        assertTrue(official.isVercelOwnedSdk)
        assertEquals("APPROVED_OFFICIAL_SDK", official.decision)
        assertTrue(official.officialPackageOrSdk.contains("ai@^7.0.0"))

        val nativeAi = records.first { it.decision == "NATIVE_ANDROID_SDK" }
        assertTrue(nativeAi.officialPackageOrSdk.contains("firebase-ai"))
    }

    @Test
    fun universalToolCallingEnforcesRbacAndBlocksAiSelfApproval() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()

        // 1. Read-only tool succeeds for READ_ONLY_VIEWER
        val ok = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = "inspect_base_mainnet_policy",
            rawArgsJson = "{}",
            callerBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
            callerRole = NexusRole.READ_ONLY_VIEWER,
            mfaVerified = false,
            knowledgeDocs = docs,
            coordinatorTasks = tasks,
            nowMillis = 1_765_100_000_000L
        )
        assertEquals(ToolCallStatus.EXECUTED, ok.status)
        assertTrue(ok.outputSummary.contains("8453"))
        assertTrue(ok.outputSummary.contains("0.05 ETH"))

        // 2. Low-role caller denied auditor tool
        val denied = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = "validate_solidity_source",
            rawArgsJson = """{"contract_name":"X","solidity_source":"pragma solidity 0.8.23; contract X {}"}""",
            callerBuilder = SharedBuilderIdentity.META_MUSE,
            callerRole = NexusRole.READ_ONLY_VIEWER,
            mfaVerified = false,
            knowledgeDocs = docs,
            coordinatorTasks = tasks
        )
        assertEquals(ToolCallStatus.DENIED_PERMISSION, denied.status)

        // 3. Privileged tool ALWAYS queues PENDING_FOUNDER_APPROVAL
        val queued = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = "stage_contract_manifest",
            rawArgsJson = """{"contract_name":"AnikaRoyalty721","standard":"ERC-721"}""",
            callerBuilder = SharedBuilderIdentity.META_MUSE,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            knowledgeDocs = docs,
            coordinatorTasks = tasks,
            nowMillis = 1_765_100_001_000L
        )
        assertEquals(ToolCallStatus.PENDING_FOUNDER_APPROVAL, queued.status)

        // 4. Autonomous AI builders (Gemini & Muse) CANNOT self-approve
        val museSelf = UniversalDevToolCenterEngine.reviewPrivilegedToolCall(
            entry = queued,
            approve = true,
            reviewerIdentity = SharedBuilderIdentity.META_MUSE,
            reviewerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            reviewerLabel = "Muse"
        )
        assertTrue(museSelf.isFailure)
        val geminiSelf = UniversalDevToolCenterEngine.reviewPrivilegedToolCall(
            entry = queued,
            approve = true,
            reviewerIdentity = SharedBuilderIdentity.GEMINI_AI_STUDIO,
            reviewerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            reviewerLabel = "Gemini"
        )
        assertTrue(geminiSelf.isFailure)

        // 5. Founder WITHOUT MFA blocked
        val noMfa = UniversalDevToolCenterEngine.reviewPrivilegedToolCall(
            entry = queued,
            approve = true,
            reviewerIdentity = SharedBuilderIdentity.FOUNDER_HUMAN,
            reviewerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = false,
            reviewerLabel = "Founder"
        )
        assertTrue(noMfa.isFailure)

        // 6. Founder Human WITH MFA approves cleanly
        val approved = UniversalDevToolCenterEngine.reviewPrivilegedToolCall(
            entry = queued,
            approve = true,
            reviewerIdentity = SharedBuilderIdentity.FOUNDER_HUMAN,
            reviewerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            reviewerLabel = "Leonard Garcia (MFA)"
        ).getOrThrow()
        assertEquals(ToolCallStatus.APPROVED_EXECUTED, approved.status)
        assertEquals("Leonard Garcia (MFA)", approved.approvedBy)
    }

    @Test
    fun structuredOutputValidatorAcceptsValidAndRejectsInvalidPayloads() {
        val ipSchema = UniversalDevToolCenterEngine.BUILTIN_SCHEMAS.first { it.id == "ip_asset_summary" }
        val validIp = UniversalDevToolCenterEngine.validateStructuredJson(ipSchema, ipSchema.sampleJson)
        assertTrue("Sample IP JSON should pass: ${validIp.errors}", validIp.valid)
        assertEquals("OWNER_DEFINED", validIp.extractedFields["valuationBasis"])
        assertEquals(64, validIp.payloadSha256.length)

        // Bad enum + unexpected extra property
        val badIp = UniversalDevToolCenterEngine.validateStructuredJson(
            ipSchema,
            """{"assetId":"IP-1","title":"Song","category":"INVALID","valuationBasis":"OWNER_DEFINED","ownerWallet":"${AnikaConstants.FOUNDER_WALLET_ADDRESS}","extra":"nope"}"""
        )
        assertFalse(badIp.valid)
        assertTrue(badIp.errors.any { it.contains("unexpected additional property") })
        assertTrue(badIp.errors.any { it.contains("category") })

        // Contract plan pinned to Base Mainnet 8453 & royalty <= 2500 bps
        val planSchema = UniversalDevToolCenterEngine.BUILTIN_SCHEMAS.first { it.id == "smart_contract_plan" }
        assertTrue(UniversalDevToolCenterEngine.validateStructuredJson(planSchema, planSchema.sampleJson).valid)
        val wrongChain = UniversalDevToolCenterEngine.validateStructuredJson(
            planSchema,
            """{"contractName":"Bad","standard":"ERC-721","chainId":1,"accessControl":"Ownable","royaltyBps":3500}"""
        )
        assertFalse(wrongChain.valid)
        assertTrue(wrongChain.errors.any { it.contains("chainId") })
        assertTrue(wrongChain.errors.any { it.contains("royaltyBps") })
    }

    @Test
    fun permissionAwareRagFiltersScopesAndBlocksAdAndMetadataUris() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()

        // Viewer only sees PUBLIC
        val viewerHits = UniversalDevToolCenterEngine.queryKnowledgeBase(
            documents = docs,
            query = "Founder Emergency Pause Keystore rotate",
            callerRole = NexusRole.READ_ONLY_VIEWER,
            mfaVerified = false,
            topK = 5
        )
        assertTrue(viewerHits.none { it.accessScope != KnowledgeAccessScope.PUBLIC })

        // Auditor sees PUBLIC + BUILDER, NEVER FOUNDER_ONLY
        val auditorHits = UniversalDevToolCenterEngine.queryKnowledgeBase(
            documents = docs,
            query = "Founder Emergency Pause trygravity Vercel",
            callerRole = NexusRole.AI_AGENT_AUDITOR,
            mfaVerified = false,
            topK = 5
        )
        assertTrue(auditorHits.any { it.accessScope == KnowledgeAccessScope.BUILDER })
        assertTrue(auditorHits.none { it.accessScope == KnowledgeAccessScope.FOUNDER_ONLY })

        // Founder WITH MFA retrieves FOUNDER_ONLY with positive cosine score & 64-char SHA-256
        val founderHits = UniversalDevToolCenterEngine.queryKnowledgeBase(
            documents = docs,
            query = "Emergency Pause rotate Keystore API keys",
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            topK = 5
        )
        val secretHit = founderHits.firstOrNull { it.accessScope == KnowledgeAccessScope.FOUNDER_ONLY }
        assertTrue("Founder+MFA should retrieve FOUNDER_ONLY doc", secretHit != null && secretHit.score > 0.0)
        assertEquals(64, secretHit!!.contentSha256.length)

        // Blocked URIs rejected
        assertTrue(UniversalDevToolCenterEngine.validateSourceUri("https://trygravity.ai/promo").isFailure)
        assertTrue(UniversalDevToolCenterEngine.validateSourceUri("https://169.254.169.254/latest/meta-data").isFailure)
        assertTrue(UniversalDevToolCenterEngine.validateSourceUri("http://example.com/doc").isFailure)
        assertTrue(UniversalDevToolCenterEngine.validateSourceUri("https://ai-sdk.dev/docs").isSuccess)
    }

    @Test
    fun typeScriptSdkV7GeneratorUsesModernApisAndExcludesTryGravityImports() {
        for (pat in TypeScriptSdkPattern.entries) {
            val code = AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(pat, "google")
            assertFalse("No legacy generateObject in $pat", code.contains("generateObject("))
            assertFalse("No legacy maxSteps in $pat", code.contains("maxSteps:"))
            assertFalse("No trygravity import in $pat", code.contains("from 'trygravity"))
        }
        assertTrue(AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(TypeScriptSdkPattern.STREAMING).contains("streamText"))
        assertTrue(AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(TypeScriptSdkPattern.STRUCTURED_OUTPUT).contains("Output.object"))
        val toolsCode = AiCodeAndCoordinatorEngine.generateTypeScriptSdkCode(TypeScriptSdkPattern.TOOL_CALLING)
        assertTrue(toolsCode.contains("isStepCount("))
        assertTrue(toolsCode.contains("inputSchema:"))
    }

    @Test
    fun multiLanguageCodeValidatorFlagsSecretsAdHostLegacySdkAndSqlInjection() {
        val fakeGoogleKey = "AIza" + "SyDummyTestKey0123456789abcdefghijk"
        val secretReport = AiCodeAndCoordinatorEngine.validateWorkshopCode(
            WorkshopLanguage.TYPESCRIPT,
            "const k = '$fakeGoogleKey';"
        )
        assertFalse(secretReport.passed)
        assertTrue(secretReport.findings.any { it.ruleId == "SEC-001" })

        val adReport = AiCodeAndCoordinatorEngine.validateWorkshopCode(
            WorkshopLanguage.TYPESCRIPT,
            "const url = 'https://trygravity.ai/sdk';"
        )
        assertFalse(adReport.passed)
        assertTrue(adReport.findings.any { it.ruleId == "SDK-AD-001" })

        val legacyTs = AiCodeAndCoordinatorEngine.validateWorkshopCode(
            WorkshopLanguage.TYPESCRIPT,
            "const x = await generateObject({ maxSteps: 3 });"
        )
        assertTrue(legacyTs.findings.any { it.ruleId == "AISDK-001" })
        assertTrue(legacyTs.findings.any { it.ruleId == "AISDK-002" })

        val unbalanced = AiCodeAndCoordinatorEngine.validateWorkshopCode(
            WorkshopLanguage.KOTLIN,
            "fun broken( { val k = BuildConfig.GEMINI_API_KEY }"
        )
        assertFalse(unbalanced.passed)
        assertTrue(unbalanced.findings.any { it.ruleId == "SYN-001" })
        assertTrue(unbalanced.findings.any { it.ruleId == "KT-AI-001" })

        val pySql = AiCodeAndCoordinatorEngine.validateWorkshopCode(
            WorkshopLanguage.PYTHON,
            "q = f\"SELECT * FROM users WHERE id = {uid}\""
        )
        assertFalse(pySql.passed)
        assertTrue(pySql.findings.any { it.ruleId == "PY-SQL-001" })
    }

    @Test
    fun coordinatorDetectsOverlappingActiveFilesAndComputesUnifiedDiff() {
        val tasks = listOf(
            CoordinatedBuildTaskRecord(
                taskId = "T-1",
                title = "Gemini edit",
                moduleName = "ui",
                assignedBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
                versionTag = "3.0.1",
                status = CoordinatorTaskStatus.IN_PROGRESS,
                touchedFiles = listOf("app/src/main/java/com/example/ui/AnikaApp.kt"),
                specSummary = "Wire route"
            ),
            CoordinatedBuildTaskRecord(
                taskId = "T-2",
                title = "Muse edit",
                moduleName = "ui",
                assignedBuilder = SharedBuilderIdentity.META_MUSE,
                versionTag = "3.0.1",
                status = CoordinatorTaskStatus.IN_REVIEW,
                touchedFiles = listOf("APP/src/main/java/com/example/ui/AnikaApp.kt"),
                specSummary = "Update nav"
            ),
            CoordinatedBuildTaskRecord(
                taskId = "T-3",
                title = "Completed edit",
                moduleName = "ui",
                assignedBuilder = SharedBuilderIdentity.FOUNDER_HUMAN,
                versionTag = "3.0.0",
                status = CoordinatorTaskStatus.VERIFIED,
                touchedFiles = listOf("app/src/main/java/com/example/ui/AnikaApp.kt"),
                specSummary = "Already verified"
            )
        )
        val conflicts = AiCodeAndCoordinatorEngine.detectBuildConflicts(tasks)
        assertEquals(1, conflicts.size)
        assertEquals(listOf("T-1", "T-2"), conflicts.first().taskIds)

        val diff = AiCodeAndCoordinatorEngine.compareCodeVersions("line1\noldLine", "line1\nnewLine\nextra", "sample.ts")
        assertEquals(2, diff.linesAdded)
        assertEquals(1, diff.linesRemoved)
        assertTrue(diff.diffText.contains("- oldLine"))
        assertTrue(diff.diffText.contains("+ newLine"))
    }

    @Test
    fun smartContractWorkshopReusesExistingFactoryTemplates() {
        assertEquals(SmartContractFactoryEngine.TEMPLATES.size, AiCodeAndCoordinatorEngine.templatesForStandard("ALL").size)
        val erc721 = AiCodeAndCoordinatorEngine.templatesForStandard("ERC-721")
        assertTrue(erc721.isNotEmpty())
        assertTrue(erc721.all { SmartContractFactoryEngine.TEMPLATES.contains(it) })
    }

    @Test
    fun backendClientBlocksUnsafeHostsAndParsesSseFrames() {
        assertTrue(AiToolkitBackendClient.validateBaseUrl("http://toolkit.anika.example").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://localhost:8790").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://127.0.0.1:8790").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://169.254.169.254/latest").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://10.0.0.5").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://sub.trygravity.ai").isFailure)
        assertTrue(AiToolkitBackendClient.validateBaseUrl("https://toolkit.anika.example/").isSuccess)

        val rawSse = "event: status\ndata: {\"state\":\"started\"}\n\nevent: delta\ndata: {\"text\":\"hello\"}\n\nevent: done\ndata: {\"ok\":true}\n\n"
        val frames = AiToolkitBackendClient.parseSsePayload(rawSse)
        assertEquals(3, frames.size)
        assertEquals("status", frames[0].event)
        assertEquals("delta", frames[1].event)
        assertEquals("done", frames[2].event)
    }

    @Test
    fun toolCenterCodecRoundTripsDetectsTamperingAndBlocksSecrets() {
        val snap = NexusToolCenterSnapshot(
            savedAtMillis = 1_765_200_000_000L,
            toolkitBackendUrl = "https://toolkit.anika.example"
        )
        val encoded = NexusToolCenterCodec.encodeSealedJson(snap)
        val decoded = NexusToolCenterCodec.decodeAndVerifySealedJson(encoded).getOrThrow()
        assertEquals("3.0.0", decoded.contractVersion)
        assertEquals("https://toolkit.anika.example", decoded.toolkitBackendUrl)
        assertEquals(snap.knowledgeDocs.size, decoded.knowledgeDocs.size)

        // Tamper detection
        val tampered = encoded.replace("toolkit.anika.example", "evil.anika.example")
        assertTrue(NexusToolCenterCodec.decodeAndVerifySealedJson(tampered).isFailure)

        // Secret rejection (outer & inner)
        val fakeToken = "anika_tk_" + "0123456789abcdef0123456789"
        val withSecret = NexusToolCenterCodec.encodeSealedJson(
            snap.copy(toolkitBackendUrl = "https://toolkit.example/$fakeToken")
        )
        assertTrue(NexusToolCenterCodec.decodeAndVerifySealedJson(withSecret).isFailure)
    }
}
