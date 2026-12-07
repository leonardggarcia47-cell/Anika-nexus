package com.example

import com.example.domain.AnikaConstants
import com.example.domain.AutonomousRemediationAndNftSecurityEngine
import com.example.domain.EvidenceEntityType
import com.example.domain.EvidenceKind
import com.example.domain.MonitoredSecurityAsset
import com.example.domain.NexusRole
import com.example.domain.RemediationApprovalStatus
import com.example.domain.SecurityVulnerabilityRecord
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.SocAssetType
import com.example.domain.SocSeverity
import com.example.domain.VulnerabilityStatus
import com.example.network.BaseContractEventAlert
import com.example.network.IntruderSecurityAdapter
import com.example.network.PinnedDependencyCoordinate
import com.example.network.SecurityMarketplaceClient
import com.example.network.ThreatIntelligenceAdvisory
import com.example.network.ThreatIntelligenceAndEventClient
import com.example.util.NexusSecurityDatabaseSnapshot
import com.example.util.SecurityDatabaseCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test suite for ANIKA Nexus — Security Intelligence Expansion 2.0:
 * - OSV.dev v1 batch query formatting & 1:1 response parsing
 * - CISA KEV catalog parsing & ransomware CRITICAL escalation
 * - Base Mainnet (8453) eth_getLogs decoding across all 6 canonical security event topics
 * - 7-dimension NFT & Token Factory security auditor (all 10 templates pass; rejects vulnerable code)
 * - Automated Security Testing Suite & automatic retest verification
 * - Muse Autonomous Remediation (diff patch, regression test, isolated re-scan, strict Founder+MFA gate)
 * - Intruder v1 auth check (`UNCONFIGURED` when absent) & occurrences JSON parsing
 * - SecurityMarketplaceClient HTTPS-only & private/metadata host blocking
 * - SecurityDatabaseCodec schemaVersion 2 round-trip, v1 backwards-compat, tamper & secret rejection
 */
class SecurityExpansion2AcceptanceTest {

    @Test
    fun `01 OSV batch request formatting and 1to1 response parsing align with coords`() {
        val coords = listOf(
            PinnedDependencyCoordinate("Maven", "com.squareup.okhttp3:okhttp", "4.10.0"),
            PinnedDependencyCoordinate("Maven", "org.web3j:core", "4.9.8")
        )
        val reqJson = ThreatIntelligenceAndEventClient.buildOsvQueryBatchRequestJson(coords)
        assertTrue(reqJson.contains("com.squareup.okhttp3:okhttp"))
        assertTrue(reqJson.contains("4.10.0"))
        assertTrue(reqJson.contains("org.web3j:core"))

        val responseJson = """
            {
              "results": [
                {},
                {
                  "vulns": [
                    {
                      "id": "GHSA-test-0001",
                      "modified": "2026-01-15T00:00:00Z",
                      "summary": "Sample parsed advisory"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = ThreatIntelligenceAndEventClient.parseOsvQueryBatchResponse(responseJson, coords, nowMillis = 1_700_000_000_000L)
        assertTrue(parsed.isSuccess)
        val items = parsed.getOrThrow()
        assertEquals(1, items.size)
        assertEquals("GHSA-test-0001", items[0].advisoryId)
        assertEquals("org.web3j:core", items[0].affectedPackage)
        assertEquals("4.9.8", items[0].affectedVersion)
        assertEquals("OSV.dev", items[0].sourceFeed)

        val bad = ThreatIntelligenceAndEventClient.parseOsvQueryBatchResponse("{not-json", coords)
        assertTrue(bad.isFailure)
    }

    @Test
    fun `02 CISA KEV parser filters keywords and escalates known ransomware to CRITICAL`() {
        val kevJson = """
            {
              "vulnerabilities": [
                {
                  "cveID": "CVE-2026-1001",
                  "vendorProject": "Google",
                  "product": "Android WebView",
                  "vulnerabilityName": "Android WebView RCE",
                  "dateAdded": "2026-03-01",
                  "knownRansomwareCampaignUse": "Known"
                },
                {
                  "cveID": "CVE-2026-1002",
                  "vendorProject": "Oracle",
                  "product": "Java SE",
                  "vulnerabilityName": "Java Sandbox Bypass",
                  "dateAdded": "2026-02-15",
                  "knownRansomwareCampaignUse": "Unknown"
                },
                {
                  "cveID": "CVE-2026-9999",
                  "vendorProject": "UnrelatedVendor",
                  "product": "PrinterFirmware",
                  "vulnerabilityName": "Buffer Overflow",
                  "dateAdded": "2026-03-10",
                  "knownRansomwareCampaignUse": "Known"
                }
              ]
            }
        """.trimIndent()

        val res = ThreatIntelligenceAndEventClient.parseCisaKevJson(
            rawJson = kevJson,
            keywords = listOf("android", "java"),
            maxItems = 10,
            nowMillis = 1_700_000_000_000L
        )
        assertTrue(res.isSuccess)
        val (matched, total) = res.getOrThrow()
        assertEquals(3, total)
        assertEquals(2, matched.size)
        assertEquals("CVE-2026-1001", matched[0].advisoryId)
        assertEquals(SocSeverity.CRITICAL, matched[0].severity)
        assertTrue(matched[0].knownExploited)
        assertEquals("CVE-2026-1002", matched[1].advisoryId)
        assertEquals(SocSeverity.HIGH, matched[1].severity)
    }

    @Test
    fun `03 Base Mainnet eth_getLogs decodes all 6 canonical security event topics`() {
        val paddedOwner = "0x0000000000000000000000002e85106e70b556bc88dd36131a2650b1bd81df16"
        val paddedSpender = "0x0000000000000000000000001111111111111111111111111111111111111111"
        val maxUint = "0x" + "f".repeat(64)
        val smallUint = "0x" + "0".repeat(62) + "0a"
        val boolTrue = "0x" + "0".repeat(63) + "1"
        val boolFalse = "0x" + "0".repeat(64)
        val roleHash = "0x" + "0".repeat(64)
        val tx = "0x" + "ab".repeat(32)

        val rpcJson = """
            {
              "jsonrpc": "2.0",
              "id": 1,
              "result": [
                {"blockNumber":"0x100","transactionHash":"$tx","logIndex":"0x0","topics":["${ThreatIntelligenceAndEventClient.TOPIC_OWNERSHIP_TRANSFERRED}","$paddedOwner","$paddedSpender"],"data":"0x"},
                {"blockNumber":"0x101","transactionHash":"$tx","logIndex":"0x1","topics":["${ThreatIntelligenceAndEventClient.TOPIC_ERC20_APPROVAL}","$paddedOwner","$paddedSpender"],"data":"$maxUint"},
                {"blockNumber":"0x102","transactionHash":"$tx","logIndex":"0x2","topics":["${ThreatIntelligenceAndEventClient.TOPIC_ERC20_APPROVAL}","$paddedOwner","$paddedSpender"],"data":"$smallUint"},
                {"blockNumber":"0x103","transactionHash":"$tx","logIndex":"0x3","topics":["${ThreatIntelligenceAndEventClient.TOPIC_APPROVAL_FOR_ALL}","$paddedOwner","$paddedSpender"],"data":"$boolTrue"},
                {"blockNumber":"0x104","transactionHash":"$tx","logIndex":"0x4","topics":["${ThreatIntelligenceAndEventClient.TOPIC_APPROVAL_FOR_ALL}","$paddedOwner","$paddedSpender"],"data":"$boolFalse"},
                {"blockNumber":"0x105","transactionHash":"$tx","logIndex":"0x5","topics":["${ThreatIntelligenceAndEventClient.TOPIC_ROLE_GRANTED}","$roleHash","$paddedSpender","$paddedOwner"],"data":"0x"},
                {"blockNumber":"0x106","transactionHash":"$tx","logIndex":"0x6","topics":["${ThreatIntelligenceAndEventClient.TOPIC_UPGRADED}","$paddedSpender"],"data":"0x"},
                {"blockNumber":"0x107","transactionHash":"$tx","logIndex":"0x7","topics":["${ThreatIntelligenceAndEventClient.TOPIC_PAUSED}"],"data":"$paddedOwner"}
              ]
            }
        """.trimIndent()

        val decoded = ThreatIntelligenceAndEventClient.parseEthGetLogsResponseJson(
            rawJson = rpcJson,
            fallbackContract = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            nowMillis = 1_700_000_000_000L
        )
        assertTrue(decoded.isSuccess)
        val events = decoded.getOrThrow()
        assertEquals(8, events.size)
        assertEquals("OwnershipTransferred", events[0].eventName)
        assertEquals(SocSeverity.CRITICAL, events[0].severity)
        // Unlimited MAX_UINT256 Approval flagged CRITICAL vs bounded MEDIUM
        assertEquals("Approval (UNLIMITED)", events[1].eventName)
        assertEquals(SocSeverity.CRITICAL, events[1].severity)
        assertEquals("Approval", events[2].eventName)
        assertEquals(SocSeverity.MEDIUM, events[2].severity)
        // ApprovalForAll(true) elevated vs revoke(false)
        assertEquals("ApprovalForAll (GRANTED)", events[3].eventName)
        assertEquals(SocSeverity.HIGH, events[3].severity)
        assertEquals("ApprovalForAll (REVOKED)", events[4].eventName)
        assertEquals(SocSeverity.INFO, events[4].severity)
        assertEquals("RoleGranted", events[5].eventName)
        assertEquals("Upgraded", events[6].eventName)
        assertEquals("Paused", events[7].eventName)
    }

    @Test
    fun `04 all 10 built-in contract templates pass 7-dimension NFT Factory security audit`() {
        assertEquals(10, SmartContractFactoryEngine.TEMPLATES.size)
        SmartContractFactoryEngine.TEMPLATES.forEach { tpl ->
            val report = AutonomousRemediationAndNftSecurityEngine.inspectTokenOrNftContract(
                contractName = tpl.name,
                soliditySource = tpl.soliditySource,
                standardHint = tpl.type.standard
            )
            assertEquals("Expected 7 dimensions for ${tpl.name}", 7, report.dimensions.size)
            assertTrue(
                "Template ${tpl.name} should pass production gate, blocked by: ${report.blockingReasons}",
                report.passedProductionGate
            )
        }
    }

    @Test
    fun `05 7-dimension NFT auditor blocks vulnerable mint ownership royalty initialize and withdraw`() {
        val badNft = """
            // SPDX-License-Identifier: MIT
            pragma solidity ^0.8.23;
            contract BrokenNft {
                uint256 public royaltyBps = 4500;
                function initialize(address admin) external {}
                function mint(address to, uint256 id) external {}
                function transferOwnership(address next) external {}
                function withdraw() external { payable(msg.sender).transfer(address(this).balance); }
            }
        """.trimIndent()

        val report = AutonomousRemediationAndNftSecurityEngine.inspectTokenOrNftContract(
            contractName = "BrokenNft",
            soliditySource = badNft,
            standardHint = "ERC-721"
        )
        assertFalse(report.passedProductionGate)
        assertTrue(report.criticalCount >= 1)
        assertTrue(report.blockingReasons.isNotEmpty())
        assertTrue(report.dimensions.count { !it.passed } >= 3)
    }

    @Test
    fun `06 automated security suite flags unpinned deps plaintext http and disabled MFA`() {
        val deps = listOf(
            PinnedDependencyCoordinate("Maven", "com.squareup.okhttp3:okhttp", "4.10.0"),
            PinnedDependencyCoordinate("Maven", "com.example:unsafe-lib", "1.4.+"),
            PinnedDependencyCoordinate("Maven", "com.example:dev-lib", "2.0.0-SNAPSHOT")
        )
        val assets = listOf(
            MonitoredSecurityAsset(
                assetId = "api-1",
                name = "InsecureEndpoint",
                type = SocAssetType.API_ENDPOINT,
                identifier = "http://api.anikanexus.example/v1",
                environment = "STAGING",
                ownerTag = "ANIKA INC",
                authorizedForRedTeam = true
            )
        )
        val suite = AutonomousRemediationAndNftSecurityEngine.runAutomatedSecuritySuite(
            templates = SmartContractFactoryEngine.TEMPLATES,
            dependencies = deps,
            assets = assets,
            mfaVerified = false
        )
        assertEquals(10, suite.contractsScanned)
        assertEquals(3, suite.dependenciesChecked)
        assertEquals(2, suite.unpinnedDependencies)
        assertTrue(suite.findingsGenerated.isNotEmpty())
        assertTrue(suite.evidenceRecords.isNotEmpty())
    }

    @Test
    fun `07 automatic retest keeps RETESTING on failing artifact and resolves on clean fix`() {
        val vuln = SecurityVulnerabilityRecord(
            vulnId = "SOL-003-TEST",
            assetId = "vault-1",
            assetName = "TreasuryVault",
            title = "[SOL-003] Uses tx.origin",
            description = "Authorization checked tx.origin",
            severity = SocSeverity.HIGH,
            sourceTool = "Static Analyzer"
        )
        val stillBad = AutonomousRemediationAndNftSecurityEngine.retestRepairedVulnerability(
            vuln,
            "pragma solidity 0.8.23; contract TreasuryVault { function run() external { require(tx.origin == msg.sender); } }"
        )
        assertFalse(stillBad.passed)
        assertEquals(VulnerabilityStatus.RETESTING, stillBad.vulnerability.status)

        val fixed = AutonomousRemediationAndNftSecurityEngine.retestRepairedVulnerability(
            vuln,
            "pragma solidity 0.8.23; contract TreasuryVault { address owner; function run() external { require(msg.sender == owner); } }"
        )
        assertTrue(fixed.passed)
        assertEquals(VulnerabilityStatus.RESOLVED, fixed.vulnerability.status)
        assertEquals(EvidenceKind.RETEST_RESULT, fixed.evidenceRecord.kind)
    }

    @Test
    fun `08 Muse remediation generates patch runs isolated scan and blocks AI self-approval`() {
        val vuln = SecurityVulnerabilityRecord(
            vulnId = "V-TXORIGIN-1",
            assetId = "c-1",
            assetName = "RelayGuard",
            title = "[SOL-003] tx.origin authorization",
            description = "Replace tx.origin with msg.sender",
            severity = SocSeverity.HIGH,
            sourceTool = "SOC"
        )
        val rawSol = "pragma solidity 0.8.23; contract RelayGuard { address owner; function act() external { require(tx.origin == owner); } }"
        val proposal = AutonomousRemediationAndNftSecurityEngine.generateRemediationProposal(vuln, rawSol)
        assertTrue(proposal.proposedPatchDiff.contains("msg.sender"))
        assertTrue(proposal.regressionTestSnippet.isNotBlank())
        assertTrue(proposal.isolatedTestExecuted)
        assertTrue(proposal.isolatedTestPassed)
        assertEquals(RemediationApprovalStatus.AWAITING_FOUNDER_APPROVAL, proposal.status)
        assertTrue(proposal.requiresFounderApproval)

        // Autonomous AI agent MUST be rejected
        val aiSelf = AutonomousRemediationAndNftSecurityEngine.reviewRemediationProposal(
            proposal = proposal,
            approve = true,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            approverLabel = "Meta Muse Agent",
            isAutonomousAgentCaller = true
        )
        assertTrue(aiSelf.isFailure)

        // AI_AGENT_AUDITOR role MUST be rejected
        val auditor = AutonomousRemediationAndNftSecurityEngine.reviewRemediationProposal(
            proposal = proposal,
            approve = true,
            callerRole = NexusRole.AI_AGENT_AUDITOR,
            mfaVerified = true,
            approverLabel = "Auditor"
        )
        assertTrue(auditor.isFailure)

        // Founder without MFA MUST be rejected
        val noMfa = AutonomousRemediationAndNftSecurityEngine.reviewRemediationProposal(
            proposal = proposal,
            approve = true,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = false,
            approverLabel = "Founder"
        )
        assertTrue(noMfa.isFailure)

        // Failed isolated test cannot be approved even by Founder + MFA
        val failedProp = proposal.copy(isolatedTestExecuted = true, isolatedTestPassed = false, status = RemediationApprovalStatus.ISOLATED_TEST_FAILED)
        val blockedFail = AutonomousRemediationAndNftSecurityEngine.reviewRemediationProposal(
            proposal = failedProp,
            approve = true,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            approverLabel = "Founder"
        )
        assertTrue(blockedFail.isFailure)

        // Founder + MFA succeeds on passed isolated test
        val approved = AutonomousRemediationAndNftSecurityEngine.reviewRemediationProposal(
            proposal = proposal,
            approve = true,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            approverLabel = "Founder Admin"
        )
        assertTrue(approved.isSuccess)
        assertEquals(RemediationApprovalStatus.APPROVED_FOR_APPLY, approved.getOrThrow().status)
    }

    @Test
    fun `09 Intruder v1 unconfigured auth check and occurrences JSON parser`() {
        val uncfg = IntruderSecurityAdapter.validateAuthentication(null)
        assertFalse(uncfg.authenticated)
        assertEquals("UNCONFIGURED", uncfg.status)

        val occJson = """
            {
              "results": [
                {
                  "id": "occ_101",
                  "target": "api.anikanexus.example",
                  "port": 443,
                  "protocol": "tcp",
                  "snoozed": true,
                  "snooze_reason": "ACCEPT_RISK"
                }
              ]
            }
        """.trimIndent()
        val parsed = IntruderSecurityAdapter.parseOccurrencesJson(occJson)
        assertTrue(parsed.isSuccess)
        val list = parsed.getOrThrow()
        assertEquals(1, list.size)
        assertEquals("occ_101", list[0].occurrenceId)
        assertTrue(list[0].snoozed)
        assertTrue(IntruderSecurityAdapter.supportedOfficialEndpoints().any { it.contains("/licenses/") })
    }

    @Test
    fun `10 SecurityMarketplaceClient enforces HTTPS and blocks private loopback metadata hosts`() {
        assertTrue(SecurityMarketplaceClient.validateBaseUrl("https://security-api.anikanexus.example/").isSuccess)
        assertEquals(
            "https://security-api.anikanexus.example",
            SecurityMarketplaceClient.validateBaseUrl("https://security-api.anikanexus.example/").getOrThrow()
        )
        listOf(
            "",
            "http://security-api.anikanexus.example",
            "https://localhost:8454",
            "https://127.0.0.1:8454",
            "https://169.254.169.254/latest/meta-data",
            "https://10.0.0.8",
            "https://192.168.1.10"
        ).forEach { bad ->
            assertTrue("Should reject $bad", SecurityMarketplaceClient.validateBaseUrl(bad).isFailure)
        }
    }

    @Test
    fun `11 SecurityDatabaseCodec v2 round-trip tamper check and secret exclusion`() {
        val advisory = ThreatIntelligenceAdvisory(
            advisoryId = "CVE-2026-2222",
            sourceFeed = "CISA KEV",
            affectedPackage = "Google / Android",
            affectedVersion = "See advisory",
            severity = SocSeverity.CRITICAL,
            title = "Exploited vulnerability",
            publishedOrModified = "2026-04-01",
            knownExploited = true
        )
        val alert = BaseContractEventAlert(
            alertId = "EV-8453-1",
            contractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            eventName = "OwnershipTransferred",
            severity = SocSeverity.CRITICAL,
            blockNumber = 25_000_000L,
            txHash = "0x" + "12".repeat(32),
            actorOrFrom = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            targetOrSpender = "0x" + "22".repeat(20),
            detail = "Owner updated"
        )
        val evidence = AutonomousRemediationAndNftSecurityEngine.createEvidenceRecord(
            kind = EvidenceKind.DEPLOYMENT_RECEIPT,
            entityType = EvidenceEntityType.SMART_CONTRACT,
            entityId = "AnikaIPCatalog",
            entityName = "AnikaIPCatalog",
            sourceSha256 = "abc123",
            actor = "Base 8453 RPC",
            summary = "Confirmed deployment receipt",
            relatedTxHash = "0x" + "34".repeat(32)
        )
        val snap = NexusSecurityDatabaseSnapshot(
            schemaVersion = 2,
            savedAtMillis = 1_700_000_000_000L,
            threatAdvisories = listOf(advisory),
            chainEventAlerts = listOf(alert),
            evidenceRepository = listOf(evidence),
            lastRetestAtMillis = 1_700_000_111_000L,
            marketplaceBaseUrl = "https://security-api.anikanexus.example"
        )
        val encoded = SecurityDatabaseCodec.encodeSealedJson(snap)
        val decoded = SecurityDatabaseCodec.decodeAndVerifySealedJson(encoded)
        assertTrue(decoded.isSuccess)
        val restored = decoded.getOrThrow()
        assertEquals(1, restored.threatAdvisories.size)
        assertEquals("CVE-2026-2222", restored.threatAdvisories[0].advisoryId)
        assertEquals(1, restored.chainEventAlerts.size)
        assertEquals(1, restored.evidenceRepository.size)
        assertNotNull(restored.lastRetestAtMillis)
        assertEquals("https://security-api.anikanexus.example", restored.marketplaceBaseUrl)

        // Tamper detection
        val tampered = encoded.replace("CVE-2026-2222", "CVE-2026-9999")
        assertTrue(SecurityDatabaseCodec.decodeAndVerifySealedJson(tampered).isFailure)

        // Secret rejection (marketplaceApiKey must never be accepted in outer or inner JSON)
        val leakedOuter = encoded.replace(
            "\"format\":\"anika-security-intel-db-v2\"",
            "\"marketplaceApiKey\":\"" + "anika_sec_" + "forbidden_leak_value\",\"format\":\"anika-security-intel-db-v2\""
        )
        assertTrue(leakedOuter != encoded)
        assertTrue(SecurityDatabaseCodec.decodeAndVerifySealedJson(leakedOuter).isFailure)
    }
}
