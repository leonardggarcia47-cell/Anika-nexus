package com.example

import com.example.domain.AiCodeAndCoordinatorEngine
import com.example.domain.AnikaConstants
import com.example.domain.MerkleHashAlgorithm
import com.example.domain.NexusPowerToolsEngine
import com.example.domain.NexusRole
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SocSeverity
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalDevToolCenterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification suite for the 6 new Nexus Power Tools and their
 * shared v3.0.0 Gemini + Meta Muse tool registry handlers.
 */
class NexusPowerToolsTest {

    @Test
    fun tokenEstimatorComputesCountsRagChunksAndFlagsSecrets() {
        val clean = NexusPowerToolsEngine.estimatePromptTokens(
            "Summarize the Base Mainnet execution policy for ANIKA Nexus.",
            outputReserveTokens = 2048
        )
        assertTrue(clean.estimatedTokens in 8..30)
        assertEquals(9, clean.wordCount)
        assertEquals(1, clean.suggestedRagChunks)
        assertFalse(clean.hasPotentialSecret)
        assertTrue(clean.windowFits.all { it.fitsWithOutputReserve })

        val fakeKey = "AIza" + "SyDummyUnitTestKey0123456789abcdefg"
        val leaky = NexusPowerToolsEngine.estimatePromptTokens("Use key $fakeKey to connect")
        assertTrue(leaky.hasPotentialSecret)
        assertTrue(leaky.warnings.any { it.contains("secret", ignoreCase = true) })
    }

    @Test
    fun merkleProofBuildsAndVerifiesForKeccakAndSha256AndRejectsTampering() {
        val leaves = listOf("IP-GARCIA-001", "IP-GARCIA-002", "IP-GARCIA-003", "IP-GARCIA-004", "IP-GARCIA-005")
        for (alg in MerkleHashAlgorithm.entries) {
            for (idx in leaves.indices) {
                val bundle = NexusPowerToolsEngine.buildMerkleProof(leaves, idx, alg).getOrThrow()
                assertTrue("Proof should self-verify for $alg idx=$idx", bundle.selfVerified)
                assertEquals(66, bundle.merkleRoot.length)
                assertTrue(
                    NexusPowerToolsEngine.verifyMerkleProof(
                        bundle.targetLeafHash,
                        bundle.proofSiblings,
                        bundle.merkleRoot,
                        alg
                    )
                )
                val tamperedRoot = bundle.merkleRoot.dropLast(1) + if (bundle.merkleRoot.endsWith("0")) "1" else "0"
                assertFalse(
                    NexusPowerToolsEngine.verifyMerkleProof(
                        bundle.targetLeafHash,
                        bundle.proofSiblings,
                        tamperedRoot,
                        alg
                    )
                )
            }
        }
    }

    @Test
    fun jsonToolProducesStableCanonicalHashPathExtractionAndStructuralDiff() {
        val a = """{"b":2,"a":{"z":[10,20,30],"y":"ok"}}"""
        val b = """{"a":{"y":"ok","z":[10,20,30]},"b":2}"""
        val resA = NexusPowerToolsEngine.inspectAndDiffJson(a, "$.a.z[1]").getOrThrow()
        val resB = NexusPowerToolsEngine.inspectAndDiffJson(b, "$.a.z[1]").getOrThrow()
        assertEquals("Reordered keys must yield identical canonical SHA-256", resA.canonicalSha256, resB.canonicalSha256)
        assertEquals("20", resA.queryMatch)

        val diffRes = NexusPowerToolsEngine.inspectAndDiffJson(
            """{"chainId":8453,"keep":true,"old":1}""",
            "$.chainId",
            """{"chainId":8453,"keep":false,"added":"yes"}"""
        ).getOrThrow()
        assertEquals(3, diffRes.diffEntries.size)
        assertTrue(diffRes.diffEntries.any { it.kind == "CHANGED" && it.path == "$.keep" })
        assertTrue(diffRes.diffEntries.any { it.kind == "REMOVED" && it.path == "$.old" })
        assertTrue(diffRes.diffEntries.any { it.kind == "ADDED" && it.path == "$.added" })
    }

    @Test
    fun jwtSafetyInspectorFlagsAlgNoneExpiryAndLeakedSecretClaims() {
        // {"alg":"none","typ":"JWT"} . {"sub":"u1","exp":1000,"password":"x"} . ""
        val unsignedJwt = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJ1MSIsImV4cCI6MTAwMCwicGFzc3dvcmQiOiJ4In0."
        val bad = NexusPowerToolsEngine.inspectJwtToken(unsignedJwt, nowEpochSec = 2000L).getOrThrow()
        assertEquals("none", bad.algorithm)
        assertTrue(bad.isExpired)
        assertEquals(SocSeverity.CRITICAL, bad.riskSeverity)
        assertTrue(bad.findings.any { it.contains("alg=none") })
        assertTrue(bad.findings.any { it.contains("password") })

        // {"alg":"RS256","typ":"JWT"} . {"sub":"founder","exp":5000} . sig1234567890
        val okJwt = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJmb3VuZGVyIiwiZXhwIjo1MDAwfQ.sig1234567890"
        val good = NexusPowerToolsEngine.inspectJwtToken(okJwt, nowEpochSec = 2000L).getOrThrow()
        assertEquals("RS256", good.algorithm)
        assertFalse(good.isExpired)
        assertEquals(3000L, good.secondsRemaining)
        assertTrue(good.signaturePreviewMasked.contains("masked"))
    }

    @Test
    fun regexTesterMatchesAddressesAndGuardsCatastrophicRedos() {
        val text = "A=${AnikaConstants.FOUNDER_WALLET_ADDRESS} B=${AnikaConstants.GARCIA_CONTRACT_ADDRESS}"
        val clean = NexusPowerToolsEngine.testRegexPattern("0x[0-9a-fA-F]{40}", text).getOrThrow()
        assertEquals(2, clean.matchCount)
        assertEquals(SocSeverity.INFO, clean.redosSeverity)

        val evil = NexusPowerToolsEngine.testRegexPattern("(a+)+$", "a".repeat(60) + "!").getOrThrow()
        assertEquals(SocSeverity.HIGH, evil.redosSeverity)
        assertEquals(0, evil.matchCount) // Guard skipped execution on long input
        assertTrue(evil.redosWarnings.any { it.contains("Execution skipped") })
    }

    @Test
    fun calldataDecoderDetectsUnlimitedApprovalAndOwnershipTransfer() {
        val unlimitedApprove =
            "0x095ea7b30000000000000000000000002e85106e70b556bc88dd36131a2650b1bd81df16ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"
        val rep = NexusPowerToolsEngine.decodeCalldataHex(unlimitedApprove).getOrThrow()
        assertEquals("0x095ea7b3", rep.selector)
        assertEquals("approve(address,uint256)", rep.matchedSignature)
        assertEquals(SocSeverity.CRITICAL, rep.riskSeverity)
        assertTrue(rep.words[1].isMaxUint256)
        assertEquals(AnikaConstants.FOUNDER_WALLET_ADDRESS.lowercase(), rep.words[0].asAddressCandidate)

        val revokeAll =
            "0xa22cb46500000000000000000000000094f1a95d6f2c29a4a1ac98e5fe25ffd70e8a64bf0000000000000000000000000000000000000000000000000000000000000000"
        val revRep = NexusPowerToolsEngine.decodeCalldataHex(revokeAll).getOrThrow()
        assertEquals("setApprovalForAll(address,bool)", revRep.matchedSignature)
        assertEquals(SocSeverity.LOW, revRep.riskSeverity)

        val unknown = NexusPowerToolsEngine.decodeCalldataHex("0xdeadbeef").getOrThrow()
        assertEquals(null, unknown.matchedSignature)
        assertTrue(unknown.warnings.any { it.contains("Unknown 4-byte selector") })
    }

    @Test
    fun allSixNewToolsAreRegisteredAndExecutableInSharedRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val tasks = AiCodeAndCoordinatorEngine.defaultCoordinatorTasks()
        assertTrue(UniversalDevToolCenterEngine.TOOL_REGISTRY.size >= 20)

        val newNames = listOf(
            "estimate_prompt_tokens",
            "build_merkle_proof",
            "query_json_tool",
            "inspect_jwt_token",
            "test_regex_pattern",
            "decode_calldata_hex"
        )
        for (name in newNames) {
            val spec = UniversalDevToolCenterEngine.TOOL_REGISTRY.first { it.name == name }
            val entry = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = spec.name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.META_MUSE,
                callerRole = NexusRole.READ_ONLY_VIEWER,
                mfaVerified = false,
                knowledgeDocs = docs,
                coordinatorTasks = tasks
            )
            assertEquals("Tool $name should execute cleanly: ${entry.outputSummary}", ToolCallStatus.EXECUTED, entry.status)
        }
    }
}
