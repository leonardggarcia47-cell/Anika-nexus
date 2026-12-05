package com.example

import com.example.data.local.AssetEntity
import com.example.domain.AgentWalletGuardrails
import com.example.domain.AnikaConstants
import com.example.domain.AssetDigestUtils
import com.example.domain.AssetPreFlightValidator
import com.example.domain.FounderSovereignPresets
import com.example.domain.PartnerDossierBuilder
import com.example.domain.RoyaltyProjectionEngine
import com.example.domain.TxHashValidator
import com.example.util.LocalNetworkQrUtils
import com.example.wallet.AccountMatchStatus
import com.example.wallet.SdkAccountMatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `verify_base_transaction rejects invalid hashes and UUIDs naming the bad input`() {
        val badUuid = "550e8400-e29b-41d4-a716-446655440000"
        val uuidResult = TxHashValidator.validateForVerification(badUuid)
        assertTrue(uuidResult.isFailure)
        assertTrue(uuidResult.exceptionOrNull()?.message.orEmpty().contains(badUuid))

        val shortHash = "0x1234abcd"
        val shortResult = TxHashValidator.validateForVerification(shortHash)
        assertTrue(shortResult.isFailure)
        assertTrue(shortResult.exceptionOrNull()?.message.orEmpty().contains(shortHash))

        assertTrue(TxHashValidator.isValidBaseTxHash(AnikaConstants.PROTOCOL_REF_TX_HASH))
    }

    @Test
    fun `agent wallet guardrails enforce trade cap daily limit slippage router and human hold`() {
        val valid = AgentWalletGuardrails.evaluateOrder(
            orderUsd = 200.0,
            spentTodayUsd = 100.0,
            slippageBps = 50,
            routerAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            humanApproved = true
        )
        assertTrue(valid.allowed)

        val invalid = AgentWalletGuardrails.evaluateOrder(
            orderUsd = 300.0,
            spentTodayUsd = 300.0,
            slippageBps = 150,
            routerAddress = "0x000000000000000000000000000000000000dead",
            humanApproved = false
        )
        assertFalse(invalid.allowed)
        assertEquals(5, invalid.reasons.size)
    }

    @Test
    fun `projection math and partner dossier contain 50 50 split and 6 browser stack`() {
        val assets = FounderSovereignPresets.buildPresetAssets()
        assertEquals(5, assets.size)
        assertTrue(assets.all { it.tokenValueUsd > 0.0 && it.tokenSymbol.isNotBlank() && !it.isAnchored })

        val summary = RoyaltyProjectionEngine.compute(assets)
        assertEquals(1_920_000.0, summary.totalCapitalizedUsd, 0.01)
        assertEquals(summary.monthlyGrossBaselineUsd * 12.0, summary.annualizedRunRateUsd, 0.01)
        assertEquals(
            summary.twelveMonthCompoundedUsd * 0.50,
            summary.leonardAnnualSplitUsd,
            0.01
        )
        assertEquals(summary.leonardAnnualSplitUsd, summary.anikaAnnualSplitUsd, 0.01)

        val json = PartnerDossierBuilder.buildJson(assets, summary, emptyList())
        assertTrue(json.contains(AnikaConstants.ISRC_CODE))
        assertTrue(json.contains(AnikaConstants.UPC_CODE))
        assertTrue(json.contains("Brave Browser"))
        assertTrue(json.contains("Coinbase Wallet"))
        assertTrue(json.contains("leonardAnnualSplitUsd"))

        val md = PartnerDossierBuilder.buildMarkdown(assets, summary)
        assertTrue(md.contains("6-Browser Web3.5 Stack"))
        assertTrue(md.contains("50%"))
    }

    @Test
    fun `local QR bitmap and pay url format cleanly`() {
        val url = LocalNetworkQrUtils.buildLocalPayUrl("192.168.1.44")
        assertEquals("http://192.168.1.44:8080/pay?to=\$leonardgg100&amount=500", url)
    }

    @Test
    fun `option B coinbase wallet links and factory bytecode are valid`() {
        assertEquals("OPTION_B_NON_CUSTODIAL", AgentWalletGuardrails.defaultConfig.coinbaseWalletMode)
        val initBytes = AnikaConstants.FACTORY_INITCODE_BYTECODE.removePrefix("0x").length / 2
        assertTrue(initBytes > 0)
        val eip681 = com.example.domain.CoinbaseWalletLinks.buildProtocolBroadcastEip681().toString()
        assertTrue(eip681.contains(AnikaConstants.GARCIA_CONTRACT_ADDRESS))
        assertTrue(eip681.contains("@8453"))
    }

    @Test
    fun `wallet manager generates and loads private key credentials correctly`() {
        val manager = com.example.wallet.WalletManager()
        val (address, privKey) = manager.generateNewWallet()
        assertTrue(address.startsWith("0x"))
        assertEquals(42, address.length)
        assertEquals(64, privKey.length)

        val loaded = manager.loadCredentialsFromPrivateKey(privKey)
        assertTrue(loaded.isSuccess)
        assertEquals(address.lowercase(), loaded.getOrNull()?.lowercase())
        manager.shutdown()
    }

    @Test
    fun `phone directory contains valid executive studio treasury and ai extensions`() {
        val exts = com.example.domain.PhoneDirectory.extensions
        assertEquals(5, exts.size)
        assertTrue(exts.any { it.extNumber == "100" && it.leadContact.contains("Leonard") })
        assertTrue(exts.any { it.extNumber == "201" && it.department.contains("AI") })
        assertTrue(exts.all { it.dialNumber.startsWith("+1") && it.department.isNotBlank() })
    }

    @Test
    fun `asset preflight validator reports advisory warnings while enforcing ABI invariants and authorization`() {
        val missingAll = AssetPreFlightValidator.validateRaw(
            title = "Anika Asset",
            tokenSymbol = "",
            tokenSupplyRaw = "",
            tokenUnitPriceUsdRaw = "-5"
        )
        assertFalse(missingAll.isValid)
        assertTrue(missingAll.isAdvisoryOnly)
        assertTrue(missingAll.missingOrInvalidFields.contains("tokenSymbol"))
        assertTrue(missingAll.missingOrInvalidFields.contains("tokenSupply"))
        assertTrue(missingAll.missingOrInvalidFields.contains("tokenUnitPriceUSD"))
        assertNotNull(missingAll.summaryMessage)
        assertTrue(missingAll.summaryMessage!!.contains("tokenSymbol"))
        assertTrue(missingAll.summaryMessage!!.contains("tokenSupply"))
        assertTrue(missingAll.summaryMessage!!.contains("tokenUnitPriceUSD"))
        assertTrue(missingAll.summaryMessage!!.contains("does not block Base Mainnet"))

        // Missing/zero token metadata is advisory only and must still encode valid ABI calldata
        val incompleteEntity = AssetEntity(
            id = 1L,
            title = "Incomplete Asset",
            category = "Music IP",
            valuationUsd = 100.0,
            tokenSymbol = " ",
            tokenSupply = 0.0,
            tokenUnitPriceUsd = 0.0,
            tokenValueUsd = 0.0,
            sha256Digest = "0x" + "a".repeat(64)
        )
        val incompleteCalldata = AssetPreFlightValidator.buildRegisterAssetCalldata(incompleteEntity)
        assertTrue(incompleteCalldata.isSuccess)
        assertTrue(incompleteCalldata.getOrThrow().startsWith("0x"))

        // Actual Solidity uint256 invariant: negative values cannot be encoded as unsigned uint256
        val negativeEntity = incompleteEntity.copy(tokenUnitPriceUsd = -5.0)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(negativeEntity).isFailure)

        // Wallet authorization remains strictly enforced
        val manager = com.example.wallet.WalletManager()
        val unsignedPublish = runBlocking { manager.publishAssetToContract(incompleteEntity) }
        assertTrue(unsignedPublish.isFailure)
        manager.generateNewWallet()
        val unapprovedPublish = runBlocking {
            manager.publishAssetToContract(incompleteEntity, userAuthorized = false)
        }
        assertTrue(unapprovedPublish.isFailure)
        manager.shutdown()

        val validAsset = FounderSovereignPresets.buildPresetAssets().first()
        val calldataOk = AssetPreFlightValidator.buildRegisterAssetCalldata(validAsset)
        assertTrue(calldataOk.isSuccess)
        assertTrue(calldataOk.getOrThrow().startsWith("0x"))
    }

    @Test
    fun `sdk account matcher confirms match mismatch and disconnected states`() {
        val founder = AnikaConstants.FOUNDER_WALLET_ADDRESS
        assertEquals(
            AccountMatchStatus.MATCH,
            SdkAccountMatcher.evaluateAccountMatch(founder.lowercase(), founder.uppercase())
        )
        assertEquals(
            AccountMatchStatus.MISMATCH,
            SdkAccountMatcher.evaluateAccountMatch(
                founder,
                "0x1111111111111111111111111111111111111111"
            )
        )
        assertEquals(
            AccountMatchStatus.SDK_NOT_CONNECTED,
            SdkAccountMatcher.evaluateAccountMatch(founder, null)
        )
        assertEquals(
            AccountMatchStatus.INVALID_UI_ADDRESS,
            SdkAccountMatcher.evaluateAccountMatch("not-an-address", founder)
        )
    }

    @Test
    fun `ip appraisal engine calculates multiples sync upside grade factor and token supply correctly`() {
        val input = com.example.domain.IpAppraisalInput(
            title = "Anika Master Catalog (ISRC US-ANI-26-00401)",
            category = com.example.domain.IpCategory.MUSIC_CATALOG,
            annualGrossRoyaltyUsd = 20_000.0,
            valuationMultiple = 10.0,
            qualityGrade = com.example.domain.IpQualityGrade.AAA, // 1.20x
            syncLicensingUpside = true, // 1.25x
            desiredUnitPriceUsd = 50.0,
            customTokenSymbol = "ANIKA-MC"
        )
        val report = com.example.domain.IpAppraisalEngine.appraise(
            input,
            com.example.domain.SplitAgreementEngine.TIER_GOOGLE_NEXUS
        )
        // Base multiple: 20,000 * 10 = 200,000
        // Appraised: 200,000 * 1.25 * 1.20 = 300,000
        assertEquals(200_000.0, report.baseMultipleValuationUsd, 0.01)
        assertEquals(300_000.0, report.appraisedValuationUsd, 0.01)
        // Supply: 300,000 / 50 = 6,000
        assertEquals(6_000.0, report.recommendedTokenSupply, 0.01)
        assertEquals(300_000.0, report.totalTokenValueUsd, 0.01)
        assertEquals("ANIKA-MC", report.tokenSymbol)

        // Split distribution for 50/40/10 tier on $300k
        assertEquals(150_000.0, report.splitBreakdown.leonardValuationShareUsd, 0.01)
        assertEquals(120_000.0, report.splitBreakdown.anikaValuationShareUsd, 0.01)
        assertEquals(30_000.0, report.splitBreakdown.googlePlatformValuationShareUsd, 0.01)

        val assetEntity = report.toAssetEntity()
        assertEquals(report.title, assetEntity.title)
        assertEquals(report.appraisedValuationUsd, assetEntity.valuationUsd, 0.01)
        val preflightCheck = com.example.domain.AssetPreFlightValidator.validateEntity(assetEntity)
        assertTrue(preflightCheck.isValid)
    }

    @Test
    fun `split agreement engine accurately distributes waterfall shares for Google Nexus and sovereign tiers`() {
        val valuation = 1_000_000.0
        val googleTierBreakdown = com.example.domain.SplitAgreementEngine.calculateBreakdown(
            totalValuationUsd = valuation,
            tier = com.example.domain.SplitAgreementEngine.TIER_GOOGLE_NEXUS
        )
        assertEquals(500_000.0, googleTierBreakdown.leonardValuationShareUsd, 0.01)
        assertEquals(400_000.0, googleTierBreakdown.anikaValuationShareUsd, 0.01)
        assertEquals(100_000.0, googleTierBreakdown.googlePlatformValuationShareUsd, 0.01)
        assertTrue(googleTierBreakdown.legalCovenantSummary.contains(AnikaConstants.FOUNDER_WALLET_ADDRESS))

        val sovereignDualBreakdown = com.example.domain.SplitAgreementEngine.calculateBreakdown(
            totalValuationUsd = valuation,
            tier = com.example.domain.SplitAgreementEngine.TIER_SOVEREIGN_DUAL
        )
        assertEquals(500_000.0, sovereignDualBreakdown.leonardValuationShareUsd, 0.01)
        assertEquals(500_000.0, sovereignDualBreakdown.anikaValuationShareUsd, 0.01)
        assertEquals(0.0, sovereignDualBreakdown.googlePlatformValuationShareUsd, 0.01)
    }

    @Test
    fun `google ecosystem features specification defines all 5 active platform capabilities`() {
        val features = com.example.domain.GoogleEcosystemFeatures.FEATURES
        assertEquals(5, features.size)
        assertTrue(features.any { it.id == "firebase_ai_logic" && it.status.contains("ACTIVE") })
        assertTrue(features.any { it.id == "google_wallet_titan_m2" && it.status.contains("ATTESTED") })
        assertTrue(features.any { it.id == "cloud_run_rpc_relay" })
        assertTrue(features.any { it.id == "play_creator_zero_permission" && it.status.contains("COMPLIANT") })
        assertTrue(features.any { it.id == "google_drive_sha256_vault" })
    }

    @Test
    fun `base execute to ledger handler normalizes single-pass entry and renders chain ledger module`() {
        val sampleJson = """
            {
              "requestId": "req-base-8453-01",
              "walletAddress": "${AnikaConstants.FOUNDER_WALLET_ADDRESS}",
              "actionType": "PROTOCOL_BROADCAST",
              "toAddress": "${AnikaConstants.GARCIA_CONTRACT_ADDRESS}",
              "txHash": "${AnikaConstants.PROTOCOL_REF_TX_HASH}"
            }
        """.trimIndent()

        val result = com.example.domain.BaseExecuteToLedgerHandler.handleBaseExecuteToolResponse(sampleJson)
        assertTrue(result.isSuccess)
        val handled = result.getOrThrow()
        assertTrue(handled.ok)
        assertEquals(8453L, handled.ledgerEntry.chainId)
        assertEquals("0", handled.ledgerEntry.valueWei)
        assertEquals("submitted", handled.ledgerEntry.status)
        assertTrue(handled.ledgerModuleJs.contains("export const ledgerEntries = ["))
        assertTrue(handled.ledgerModuleJs.contains("req-base-8453-01"))

        val missingFieldsResult = com.example.domain.BaseExecuteToLedgerHandler.handleBaseExecuteToolResponse(
            """{"requestId":"req-only"}"""
        )
        assertTrue(missingFieldsResult.isFailure)
        assertTrue(missingFieldsResult.exceptionOrNull()?.message.orEmpty().contains("Missing required fields"))
    }

    @Test
    fun `web3 abi calldata tool encodes selectors parameters and decodes returns`() {
        val selectorRes = com.example.domain.AbiCalldataTool.computeSelectorHex("balanceOf(address)")
        assertTrue(selectorRes.isSuccess)
        assertEquals("0x70a08231", selectorRes.getOrThrow())

        val transferSel = com.example.domain.AbiCalldataTool.computeSelectorHex("transfer(address, uint256)")
        assertTrue(transferSel.isSuccess)
        assertEquals("0xa9059cbb", transferSel.getOrThrow())

        val encoded = com.example.domain.AbiCalldataTool.encodeFunctionCall(
            rawSignature = "balanceOf(address)",
            argsCsv = AnikaConstants.FOUNDER_WALLET_ADDRESS
        )
        assertTrue(encoded.isSuccess)
        val payload = encoded.getOrThrow()
        assertEquals("0x70a08231", payload.selectorHex)
        assertTrue(payload.calldataHex.startsWith("0x70a08231"))
        assertEquals(74, payload.calldataHex.length)

        val formatted = com.example.domain.AbiCalldataTool.formatTokenAmount(
            java.math.BigInteger("1250000"),
            6
        )
        assertEquals("1.25", formatted)
    }

    @Test
    fun `web3 unit converter keccak256 and eip55 checksum work accurately`() {
        val convRes = com.example.domain.UnitAndChecksumTool.convertUnits("1.5", com.example.domain.Web3Unit.ETH)
        assertTrue(convRes.isSuccess)
        val conv = convRes.getOrThrow()
        assertEquals("1500000000000000000", conv.wei)
        assertEquals("1500000000", conv.gwei)
        assertEquals("1.5", conv.eth)

        val keccak = com.example.domain.UnitAndChecksumTool.keccak256Text("transfer(address,uint256)")
        assertTrue(keccak.startsWith("0xa9059cbb"))

        val lowerAddr = AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS.lowercase()
        assertFalse(com.example.domain.UnitAndChecksumTool.isValidEip55Checksum(lowerAddr))
        val checksummed = com.example.domain.UnitAndChecksumTool.toEip55Checksum(lowerAddr).getOrThrow()
        assertEquals(AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS, checksummed)
        assertTrue(com.example.domain.UnitAndChecksumTool.isValidEip55Checksum(checksummed))
    }

    @Test
    fun `web3 eip191 tool signs message and recovers matching signer address`() {
        val keyPair = org.web3j.crypto.Keys.createEcKeyPair()
        val creds = org.web3j.crypto.Credentials.create(keyPair)
        val msg = "Anika Nexus Web3 Test Payload"

        val signed = com.example.domain.Eip191SignatureTool.signMessage(msg, creds).getOrThrow()
        val recovered = com.example.domain.Eip191SignatureTool.recoverSignerAddress(
            message = msg,
            signatureHex = signed.signatureHex,
            expectedAddress = creds.address
        ).getOrThrow()

        assertEquals(signed.signerAddress, recovered.signerAddress)
        assertEquals(true, recovered.matchesExpected)

        val wrongMsg = com.example.domain.Eip191SignatureTool.recoverSignerAddress(
            message = "Tampered Message",
            signatureHex = signed.signatureHex,
            expectedAddress = creds.address
        ).getOrThrow()
        assertEquals(false, wrongMsg.matchesExpected)
    }

    @Test
    fun `operational royalty settlement computes distributor fee waterfall and payment links`() {
        val result = com.example.domain.AnikaOperationalToolsEngine.calculateRoyaltySettlement(
            grossRevenueUsd = 1000.0,
            distributorFeePercent = 10.0,
            tier = com.example.domain.SplitAgreementEngine.TIER_GOOGLE_NEXUS
        )
        assertTrue(result.isSuccess)
        val split = result.getOrThrow()
        assertEquals(100.0, split.distributorFeeUsd, 0.01)
        assertEquals(900.0, split.netDistributableUsd, 0.01)
        assertEquals(450.0, split.leonardPayoutUsd, 0.01)
        assertEquals(360.0, split.anikaPayoutUsd, 0.01)
        assertEquals(90.0, split.googlePlatformPayoutUsd, 0.01)
        assertEquals("https://cash.app/\$leonardgg100/450.00", split.cashAppPayUrl)
        assertEquals("https://paypal.me/leonardgg100/450.00", split.paypalPayUrl)
        assertEquals("https://venmo.com/leonardgg100?txn=pay&amount=450.00", split.venmoPayUrl)
        assertTrue(split.statementSummary.contains("Leonard Garcia"))
    }

    @Test
    fun `operational ip proof certificate generates deterministic sha256 sha512 and keccak256`() {
        val payload = "Anika Master Recording Stem".toByteArray(Charsets.UTF_8)
        val cert = com.example.domain.AnikaOperationalToolsEngine.generateIpProofCertificate(
            sourceLabel = "master_stem.wav",
            bytes = payload,
            timestampMs = 1_700_000_000_000L
        )
        assertEquals("master_stem.wav", cert.sourceLabel)
        assertEquals(payload.size.toLong(), cert.byteSize)
        assertTrue(cert.sha256Hex.startsWith("0x") && cert.sha256Hex.length == 66)
        assertTrue(cert.sha512Hex.startsWith("0x") && cert.sha512Hex.length == 130)
        assertTrue(cert.keccak256Hex.startsWith("0x") && cert.keccak256Hex.length == 66)
        assertTrue(cert.certificateJson.contains(AnikaConstants.ISRC_CODE))
        assertTrue(cert.certificateJson.contains("\"byteSize\": ${payload.size}"))
    }

    @Test
    fun `operational bytecode analyzer skips PUSH immediates and detects delegatecall create2 and eip1967`() {
        val eoa = com.example.domain.AnikaOperationalToolsEngine.analyzeEvmBytecode(
            address = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            bytecodeHex = "0x"
        )
        assertFalse(eoa.isContract)
        assertEquals(0, eoa.byteLength)

        // PUSH1 0xF4 (60 F4 -> immediate byte 0xF4 must NOT trigger DELEGATECALL), then PUSH1 0x00, then CREATE2 (0xF5) + RETURN (0xF3)
        val pushSkipped = com.example.domain.AnikaOperationalToolsEngine.analyzeEvmBytecode(
            address = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            bytecodeHex = "0x60f46000f5f3"
        )
        assertTrue(pushSkipped.isContract)
        assertFalse(pushSkipped.hasDelegateCall)
        assertTrue(pushSkipped.hasCreate2)

        // Real DELEGATECALL (0xF4) + EIP-1967 implementation storage slot prefix
        val proxyCode = "0x6080f4360894a13ba1a3210667c828492db98d00"
        val proxyReport = com.example.domain.AnikaOperationalToolsEngine.analyzeEvmBytecode(
            address = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            bytecodeHex = proxyCode
        )
        assertTrue(proxyReport.hasDelegateCall)
        assertTrue(proxyReport.hasEip1967ProxySlotMarker)
    }

    @Test
    fun `operational eip681 parser and batch input parser handle valid and malformed inputs`() {
        val validUri = "ethereum:${AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS}@8453?value=1500000000000000000&data=0x70a08231000000000000000000000000"
        val parsed = com.example.domain.AnikaOperationalToolsEngine.parseEip681OrDeepLinkUri(validUri)
        assertTrue(parsed.isValid)
        assertEquals("ethereum", parsed.scheme)
        assertEquals(8453L, parsed.chainId)
        assertEquals(AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS, parsed.targetAddress)
        assertEquals("1.5", parsed.valueEth)
        assertEquals("0x70a08231", parsed.functionSelector)

        val invalidUri = com.example.domain.AnikaOperationalToolsEngine.parseEip681OrDeepLinkUri("https://example.com")
        assertFalse(invalidUri.isValid)

        val batch = com.example.domain.AnikaOperationalToolsEngine.parseBatchInputs(
            "${AnikaConstants.FOUNDER_WALLET_ADDRESS}, ${AnikaConstants.PROTOCOL_REF_TX_HASH}\n${AnikaConstants.FOUNDER_WALLET_ADDRESS}"
        )
        assertEquals(2, batch.size)
    }

    @Test
    fun `asset ledger csv exporter formats assets correctly`() {
        val asset = AssetEntity(
            id = 1L,
            title = "Test Asset",
            category = "Music IP",
            valuationUsd = 1000.0,
            tokenSymbol = "TEST",
            tokenSupply = 100.0,
            tokenUnitPriceUsd = 10.0,
            tokenValueUsd = 1000.0,
            sha256Digest = "0x" + "b".repeat(64),
            isAnchored = true,
            anchorTxHash = AnikaConstants.PROTOCOL_REF_TX_HASH,
            createdAt = System.currentTimeMillis()
        )
        val csv = com.example.domain.AssetLedgerCsvExporter.buildCsv(listOf(asset))
        assertTrue(csv.contains("ID,Title,Category"))
        assertTrue(csv.contains("Test Asset"))
        assertTrue(csv.contains("TEST"))
        assertTrue(csv.contains(AnikaConstants.PROTOCOL_REF_TX_HASH))
    }

    @Test
    fun `google backend tools decodes firebase jwt claims validates gateway urls and generates curl`() {
        val header = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
        val payloadJson = """{"sub":"uid-anika-8453","email":"leonardggarcia42@gmail.com","iss":"https://securetoken.google.com/gen-lang-client-0554885419","aud":"gen-lang-client-0554885419","iat":1700000000,"exp":1700003600,"firebase":{"sign_in_provider":"google.com"}}"""
        val payload = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        val fakeJwt = "$header.$payload.sig_placeholder_1234567890"

        val decoded = com.example.domain.GoogleBackendToolsEngine.decodeJwtPayloadClaims(fakeJwt)
        assertTrue(decoded.isSuccess)
        val claims = decoded.getOrThrow()
        assertEquals("uid-anika-8453", claims.subjectUid)
        assertEquals("leonardggarcia42@gmail.com", claims.email)
        assertEquals("google.com", claims.signInProvider)
        assertEquals(1700003600L, claims.expiresAtEpochSec)

        assertTrue(com.example.domain.GoogleBackendToolsEngine.validateCloudRunGatewayUrl("https://anika-google-bridge-uc.a.run.app/health").isSuccess)
        assertTrue(com.example.domain.GoogleBackendToolsEngine.validateCloudRunGatewayUrl("http://localhost:8080/health").isSuccess)
        assertTrue(com.example.domain.GoogleBackendToolsEngine.validateCloudRunGatewayUrl("http://evil.example.com").isFailure)

        val curl = com.example.domain.GoogleBackendToolsEngine.buildCloudRunCurlCommand(
            gatewayUrl = "https://anika-google-bridge-uc.a.run.app/api/gemini",
            method = "POST",
            idToken = fakeJwt,
            appCheckToken = "appcheck-test-token-1234567890",
            bodyJson = """{"prompt":"ping"}"""
        )
        assertTrue(curl.contains("Authorization: Bearer"))
        assertTrue(curl.contains("X-Firebase-AppCheck:"))
        assertTrue(curl.contains("POST"))

        val schemas = com.example.domain.GoogleBackendToolsEngine.getFirestoreSchemaChecklist()
        assertEquals(4, schemas.size)
        assertTrue(schemas.any { it.schemaTitle == "SplitAgreement" })
    }

    @Test
    fun `cloud bridge probe client attaches bearer auth and app check headers via okhttp interceptor`() = runBlocking {
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        var capturedRequestHeaders = ""
        val serverThread = Thread {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                val lines = mutableListOf<String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    lines.add(line)
                }
                capturedRequestHeaders = lines.joinToString("\n")
                val body = """{"ok":true,"service":"anika-google-bridge"}"""
                val httpResp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                socket.getOutputStream().write(httpResp.toByteArray(Charsets.UTF_8))
                socket.getOutputStream().flush()
            }
            server.close()
        }
        serverThread.start()

        val client = com.example.network.GoogleCloudBridgeProbeClient()
        val result = client.probeGateway(
            rawUrl = "http://127.0.0.1:$port/health",
            method = "GET",
            jsonBody = "",
            idToken = "test-firebase-id-token",
            appCheckToken = "test-app-check-token"
        )
        serverThread.join(3000)

        assertTrue(result.isSuccess)
        val probe = result.getOrThrow()
        assertEquals(200, probe.statusCode)
        assertTrue(probe.attachedBearerAuth)
        assertTrue(probe.attachedAppCheckHeader)
        assertTrue(probe.responseBodyPreview.contains("anika-google-bridge"))
        assertTrue(capturedRequestHeaders.contains("Authorization: Bearer test-firebase-id-token", ignoreCase = true))
        assertTrue(capturedRequestHeaders.contains("X-Firebase-AppCheck: test-app-check-token", ignoreCase = true))
    }

    @Test
    fun `hd video tools classifies 8k 4k qhd 1080p 720p and sd resolution tiers accurately`() {
        assertEquals("8K FUHD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(7680, 4320))
        assertEquals("4K UHD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(3840, 2160))
        assertEquals("2K QHD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(2560, 1440))
        assertEquals("1080p Full HD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(1920, 1080))
        assertEquals("1080p Full HD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(1080, 1920))
        assertEquals("720p HD", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(1280, 720))
        assertEquals("SD (640x480)", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(640, 480))
        assertEquals("Unknown", com.example.domain.HdVideoToolsEngine.classifyResolutionTier(0, 0))
    }

    @Test
    fun `hd video tools calculates 4k mastering bitrate size ffmpeg command and parses durations`() {
        val uhdHevc = com.example.domain.HdVideoToolsEngine.calculateMasteringSpec(
            preset = com.example.domain.HdResolutionPreset.UHD_4K_16_9,
            codec = com.example.domain.HdCodecStandard.H265_HEVC,
            fps = 60,
            durationSeconds = 180
        )
        assertTrue(uhdHevc.isSuccess)
        val spec = uhdHevc.getOrThrow()
        assertEquals("4K UHD", spec.qualityTierLabel)
        assertEquals(8_294_400L, spec.pixelCountPerFrame)
        assertEquals(44.6, spec.recommendedVideoMbps, 0.15)
        assertTrue(spec.estimatedFileSizeMb > 900.0)
        assertTrue(spec.ffmpegCommand.contains("scale=3840:2160"))
        assertTrue(spec.ffmpegCommand.contains("libx265"))

        val fhdAv1 = com.example.domain.HdVideoToolsEngine.calculateMasteringSpec(
            preset = com.example.domain.HdResolutionPreset.FHD_1080P_16_9,
            codec = com.example.domain.HdCodecStandard.AV1,
            fps = 30,
            durationSeconds = 120
        ).getOrThrow()
        assertEquals(6.0, fhdAv1.recommendedVideoMbps, 0.05)
        assertTrue(fhdAv1.ffmpegCommand.contains("libsvtav1"))

        val invalidFps = com.example.domain.HdVideoToolsEngine.calculateMasteringSpec(
            preset = com.example.domain.HdResolutionPreset.FHD_1080P_16_9,
            codec = com.example.domain.HdCodecStandard.H264_AVC,
            fps = 5,
            durationSeconds = 60
        )
        assertTrue(invalidFps.isFailure)

        assertEquals(185, com.example.domain.HdVideoToolsEngine.parseDurationSeconds("3:05"))
        assertEquals(240, com.example.domain.HdVideoToolsEngine.parseDurationSeconds("240"))
    }

    @Test
    fun `internal storage tools formats bytes sanitizes filenames and filters sandbox entries`() {
        assertEquals("512 B", com.example.domain.InternalStorageToolsEngine.formatByteSize(512L))
        assertEquals("2.0 KB", com.example.domain.InternalStorageToolsEngine.formatByteSize(2048L))
        assertEquals("1.50 MB", com.example.domain.InternalStorageToolsEngine.formatByteSize((1.5 * 1024 * 1024).toLong()))

        val sanitized = com.example.domain.InternalStorageToolsEngine.sanitizeVaultFileName("../../etc/passwd?manifest", "JSON")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertTrue(sanitized.endsWith(".json"))

        assertEquals(25.0f, com.example.domain.InternalStorageToolsEngine.calculateStoragePercent(250L, 1000L), 0.01f)

        val entries = listOf(
            com.example.domain.InternalFileEntry(
                name = "anika_manifest.json",
                relativePath = "Private Vault/anika_manifest.json",
                absolutePath = "/data/user/0/app/files/anika_vault/anika_manifest.json",
                category = com.example.domain.InternalSandboxCategory.VAULT_DOCUMENTS,
                sizeBytes = 1024L,
                lastModifiedMs = 100L,
                extension = "json",
                isPreviewableText = true,
                isDeletableSafely = true
            ),
            com.example.domain.InternalFileEntry(
                name = "anika_nexus.db",
                relativePath = "Databases/anika_nexus.db",
                absolutePath = "/data/user/0/app/databases/anika_nexus.db",
                category = com.example.domain.InternalSandboxCategory.DATABASES_DIR,
                sizeBytes = 40960L,
                lastModifiedMs = 200L,
                extension = "db",
                isPreviewableText = false,
                isDeletableSafely = false
            )
        )
        val filtered = com.example.domain.InternalStorageToolsEngine.filterSandboxEntries(
            entries = entries,
            query = "manifest",
            category = com.example.domain.InternalSandboxCategory.VAULT_DOCUMENTS
        )
        assertEquals(1, filtered.size)
        assertEquals("anika_manifest.json", filtered.first().name)
    }

    @Test
    fun `internal storage room backup creates sha256 verified envelope and rejects tampered json`() {
        val asset = AssetEntity(
            id = 7L,
            title = "Garcia Master Vault",
            category = "Music IP",
            valuationUsd = 50_000.0,
            tokenSymbol = "GARCIA",
            tokenSupply = 1000.0,
            tokenUnitPriceUsd = 50.0,
            tokenValueUsd = 50_000.0,
            sha256Digest = "0x" + "a".repeat(64),
            isAnchored = true,
            anchorTxHash = AnikaConstants.PROTOCOL_REF_TX_HASH,
            createdAt = 1_700_000_000_000L
        )
        val snapshot = com.example.domain.InternalStorageToolsEngine.buildRoomBackupSnapshot(
            assets = listOf(asset),
            transactions = emptyList(),
            verificationLogs = emptyList(),
            rpcMetrics = emptyList(),
            phoneLogs = emptyList(),
            exportedAtMs = 1_700_000_000_000L
        )
        assertEquals(1, snapshot.assetsCount)
        assertTrue(snapshot.checksumSha256.startsWith("0x") && snapshot.checksumSha256.length == 66)

        val verified = com.example.domain.InternalStorageToolsEngine.verifyAndParseBackupJson(snapshot.jsonPayload)
        assertTrue(verified.isSuccess)
        assertEquals("Garcia Master Vault", verified.getOrThrow().parsedAssets.first().title)

        val tamperedJson = snapshot.jsonPayload.replace("Garcia Master Vault", "Tampered Asset Title")
        val tamperedResult = com.example.domain.InternalStorageToolsEngine.verifyAndParseBackupJson(tamperedJson)
        assertTrue(tamperedResult.isFailure)
        assertTrue(tamperedResult.exceptionOrNull()?.message.orEmpty().contains("integrity check failed", ignoreCase = true))
    }

    @Test
    fun `chain state sync engine compares assets and categorizes synchronization statuses`() {
        val asset1 = AssetEntity(
            id = 1L,
            title = "Sync Test Asset",
            category = "Music IP",
            valuationUsd = 10000.0,
            tokenSymbol = "SYNC",
            tokenSupply = 100.0,
            tokenUnitPriceUsd = 100.0,
            tokenValueUsd = 10000.0,
            sha256Digest = "0x" + "1".repeat(64),
            isAnchored = true,
            anchorTxHash = AnikaConstants.PROTOCOL_REF_TX_HASH
        )
        val asset2 = AssetEntity(
            id = 2L,
            title = "Pending Asset",
            category = "Software",
            valuationUsd = 5000.0,
            tokenSymbol = "PEND",
            tokenSupply = 50.0,
            tokenUnitPriceUsd = 100.0,
            tokenValueUsd = 5000.0,
            sha256Digest = "0x" + "2".repeat(64),
            isAnchored = false,
            anchorTxHash = null
        )

        val contractInspection = com.example.network.ContractInspectionResult(
            label = "Garcia IP Factory",
            address = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            bytecodeBytes = 120,
            isDeployed = true,
            ethBalance = java.math.BigDecimal.ZERO,
            nonce = 1L,
            endpointUsed = "https://mainnet.base.org"
        )

        val report = com.example.domain.ChainStateSyncEngine.compareAssetState(
            assets = listOf(asset1, asset2),
            garciaContract = contractInspection,
            chainId = 8453L
        )

        assertEquals(2, report.totalAssets)
        assertEquals(1, report.synchronizedCount)
        assertEquals(1, report.pendingAnchorCount)
        assertEquals(0, report.outOfSyncCount)
        assertTrue(report.contractDeployed)

        val syncItem = report.comparisons.first { it.tokenSymbol == "SYNC" }
        assertEquals(com.example.domain.AssetSyncStatus.SYNCHRONIZED, syncItem.onChainMatchStatus)

        val pendItem = report.comparisons.first { it.tokenSymbol == "PEND" }
        assertEquals(com.example.domain.AssetSyncStatus.PENDING_ANCHOR, pendItem.onChainMatchStatus)
    }
}
