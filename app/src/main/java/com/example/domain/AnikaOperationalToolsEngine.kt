package com.example.domain

import org.web3j.crypto.Hash
import org.web3j.crypto.Keys
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

data class SettlementSplitOutput(
    val grossRevenueUsd: Double,
    val distributorFeePercent: Double,
    val distributorFeeUsd: Double,
    val netDistributableUsd: Double,
    val tier: SplitTier,
    val leonardPayoutUsd: Double,
    val anikaPayoutUsd: Double,
    val googlePlatformPayoutUsd: Double,
    val cashAppPayUrl: String,
    val paypalPayUrl: String,
    val venmoPayUrl: String,
    val statementSummary: String
)

data class IpProofCertificate(
    val sourceLabel: String,
    val byteSize: Long,
    val sha256Hex: String,
    val sha512Hex: String,
    val keccak256Hex: String,
    val bytes32DigestHex: String,
    val timestampMs: Long,
    val certificateJson: String
)

data class BytecodeAnalysisReport(
    val address: String,
    val byteLength: Int,
    val isContract: Boolean,
    val bytecodeHash: String,
    val hasDelegateCall: Boolean,
    val hasCreate2: Boolean,
    val hasSelfDestructOpcode: Boolean,
    val hasEip1967ProxySlotMarker: Boolean,
    val summaryFlags: List<String>
)

data class ParsedEip681Uri(
    val rawUri: String,
    val scheme: String,
    val targetAddress: String,
    val chainId: Long,
    val valueWei: BigInteger?,
    val valueEth: String?,
    val functionSelector: String?,
    val calldataHex: String?,
    val isValid: Boolean,
    val validationNote: String
)

data class BatchAddressAuditItem(
    val input: String,
    val kind: String,
    val normalizedId: String,
    val isValidFormat: Boolean,
    val statusDetail: String
)

object AnikaOperationalToolsEngine {
    fun calculateRoyaltySettlement(
        grossRevenueUsd: Double,
        distributorFeePercent: Double,
        tier: SplitTier
    ): Result<SettlementSplitOutput> = runCatching {
        require(grossRevenueUsd.isFinite() && grossRevenueUsd >= 0.0) {
            "Gross revenue USD must be >= 0."
        }
        require(distributorFeePercent.isFinite() && distributorFeePercent in 0.0..50.0) {
            "Distributor fee % must be between 0 and 50."
        }
        val feeUsd = grossRevenueUsd * (distributorFeePercent / 100.0)
        val netUsd = (grossRevenueUsd - feeUsd).coerceAtLeast(0.0)
        val leonardUsd = netUsd * (tier.leonardPct / 100.0)
        val anikaUsd = netUsd * (tier.anikaPct / 100.0)
        val googleUsd = netUsd * (tier.googlePlatformPct / 100.0)

        val formattedLeonard = String.format(Locale.US, "%.2f", leonardUsd)
        val cashAppUrl = "https://cash.app/${AnikaConstants.PAYMENT_TAG}/$formattedLeonard"
        val paypalUrl = "https://paypal.me/leonardgg100/$formattedLeonard"
        val venmoUrl = "https://venmo.com/leonardgg100?txn=pay&amount=$formattedLeonard"

        val statement = buildString {
            appendLine("=== ANIKA NEXUS ROYALTY SETTLEMENT STATEMENT ===")
            appendLine("Entity: ${AnikaConstants.ORG_NAME} (${AnikaConstants.ORG_LOCATION})")
            appendLine("Agreement: ${tier.name}")
            appendLine("Gross Revenue: $${String.format(Locale.US, "%,.2f", grossRevenueUsd)}")
            appendLine("Distributor Fee (${String.format(Locale.US, "%.1f", distributorFeePercent)}%): -$${String.format(Locale.US, "%,.2f", feeUsd)}")
            appendLine("Net Distributable: $${String.format(Locale.US, "%,.2f", netUsd)}")
            appendLine("-> Leonard Garcia (${tier.leonardPct.toInt()}%): $${String.format(Locale.US, "%,.2f", leonardUsd)} (${AnikaConstants.PAYMENT_TAG})")
            appendLine("-> Anika Inc. (${tier.anikaPct.toInt()}%): $${String.format(Locale.US, "%,.2f", anikaUsd)}")
            appendLine("-> Google Platform (${tier.googlePlatformPct.toInt()}%): $${String.format(Locale.US, "%,.2f", googleUsd)}")
            append("Base Contract: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS} (Chain ${AnikaConstants.BASE_CHAIN_ID})")
        }

        SettlementSplitOutput(
            grossRevenueUsd = grossRevenueUsd,
            distributorFeePercent = distributorFeePercent,
            distributorFeeUsd = feeUsd,
            netDistributableUsd = netUsd,
            tier = tier,
            leonardPayoutUsd = leonardUsd,
            anikaPayoutUsd = anikaUsd,
            googlePlatformPayoutUsd = googleUsd,
            cashAppPayUrl = cashAppUrl,
            paypalPayUrl = paypalUrl,
            venmoPayUrl = venmoUrl,
            statementSummary = statement
        )
    }

    fun generateIpProofCertificate(
        sourceLabel: String,
        bytes: ByteArray,
        timestampMs: Long = System.currentTimeMillis()
    ): IpProofCertificate {
        val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
        val sha512 = MessageDigest.getInstance("SHA-512").digest(bytes).toHex()
        val keccak256 = Hash.sha3(bytes).toHex()
        val bytes32Hex = "0x$sha256"
        val escapedLabel = sourceLabel.replace("\"", "\\\"").trim().ifEmpty { "Anika IP Artifact" }

        val certJson = """
            {
              "protocol": "Google Anika Nexus IP Proof v1",
              "organization": "${AnikaConstants.ORG_NAME}",
              "chainId": ${AnikaConstants.BASE_CHAIN_ID},
              "registryContract": "${AnikaConstants.GARCIA_CONTRACT_ADDRESS}",
              "isrc": "${AnikaConstants.ISRC_CODE}",
              "upc": "${AnikaConstants.UPC_CODE}",
              "sourceLabel": "$escapedLabel",
              "byteSize": ${bytes.size},
              "sha256": "0x$sha256",
              "sha512": "0x$sha512",
              "keccak256": "0x$keccak256",
              "timestampMs": $timestampMs
            }
        """.trimIndent()

        return IpProofCertificate(
            sourceLabel = escapedLabel,
            byteSize = bytes.size.toLong(),
            sha256Hex = "0x$sha256",
            sha512Hex = "0x$sha512",
            keccak256Hex = "0x$keccak256",
            bytes32DigestHex = bytes32Hex,
            timestampMs = timestampMs,
            certificateJson = certJson
        )
    }

    fun analyzeEvmBytecode(address: String, bytecodeHex: String): BytecodeAnalysisReport {
        val cleanHex = bytecodeHex.trim().removePrefix("0x").lowercase(Locale.US)
        val byteLen = cleanHex.length / 2
        if (cleanHex.isEmpty() || cleanHex == "0") {
            return BytecodeAnalysisReport(
                address = address,
                byteLength = 0,
                isContract = false,
                bytecodeHash = "0x",
                hasDelegateCall = false,
                hasCreate2 = false,
                hasSelfDestructOpcode = false,
                hasEip1967ProxySlotMarker = false,
                summaryFlags = listOf("EOA / No Contract Bytecode Deployed")
            )
        }

        // EIP-1967 implementation storage slot prefix bytes: 360894a13ba1a3210667c828492db98dca3e2076cc3735a920a3ca505d382bbc
        val hasEip1967 = cleanHex.contains("360894a13ba1a3210667c828492db98d")
        val opcodes = scanOpcodeBytes(cleanHex)
        val hasDelegateCall = 0xF4 in opcodes
        val hasCreate2 = 0xF5 in opcodes
        val hasSelfDestruct = 0xFF in opcodes
        val codeBytes = ByteArray(byteLen) { i ->
            cleanHex.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
        }
        val codeHash = "0x" + Hash.sha3(codeBytes).toHex()

        val flags = buildList {
            add("Deployed EVM Contract ($byteLen bytes)")
            if (hasEip1967) add("EIP-1967 Upgradeable Proxy Slot Detected")
            if (hasDelegateCall) add("Contains DELEGATECALL (0xF4)")
            if (hasCreate2) add("Contains CREATE2 (0xF5)")
            if (hasSelfDestruct) add("Contains 0xFF Opcode Byte (Verify PUSH vs SELFDESTRUCT)")
            if (!hasDelegateCall && !hasEip1967) add("Immutable / Non-Proxy Bytecode Pattern")
        }

        return BytecodeAnalysisReport(
            address = address,
            byteLength = byteLen,
            isContract = true,
            bytecodeHash = codeHash,
            hasDelegateCall = hasDelegateCall,
            hasCreate2 = hasCreate2,
            hasSelfDestructOpcode = hasSelfDestruct,
            hasEip1967ProxySlotMarker = hasEip1967,
            summaryFlags = flags
        )
    }

    fun parseEip681OrDeepLinkUri(rawUri: String): ParsedEip681Uri {
        val clean = rawUri.trim()
        if (!clean.startsWith("ethereum:", ignoreCase = true)) {
            return ParsedEip681Uri(
                rawUri = clean,
                scheme = clean.substringBefore(":", "unknown"),
                targetAddress = "",
                chainId = AnikaConstants.BASE_CHAIN_ID,
                valueWei = null,
                valueEth = null,
                functionSelector = null,
                calldataHex = null,
                isValid = false,
                validationNote = "Expected EIP-681 URI starting with 'ethereum:0x...'."
            )
        }
        val body = clean.substringAfter(":")
        val pathPart = body.substringBefore("?")
        val queryPart = body.substringAfter("?", "")

        val addressRaw = pathPart.substringBefore("@").substringBefore("/").trim()
        val chainId = pathPart.substringAfter("@", "8453")
            .substringBefore("/")
            .toLongOrNull() ?: AnikaConstants.BASE_CHAIN_ID

        val params = queryPart.split("&")
            .filter { it.contains("=") }
            .associate {
                val k = it.substringBefore("=").lowercase(Locale.US)
                val v = it.substringAfter("=")
                k to v
            }

        val valueWei = params["value"]?.toBigIntegerOrNull()
        val valueEth = valueWei?.let {
            BigDecimal(it).divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }
        val calldata = params["data"]?.takeIf { it.startsWith("0x") }
        val selector = calldata?.takeIf { it.length >= 10 }?.take(10)

        val validAddr = addressRaw.startsWith("0x") &&
            addressRaw.length == 42 &&
            addressRaw.drop(2).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        val checksumTarget = if (validAddr) Keys.toChecksumAddress(addressRaw) else addressRaw

        return ParsedEip681Uri(
            rawUri = clean,
            scheme = "ethereum",
            targetAddress = checksumTarget,
            chainId = chainId,
            valueWei = valueWei,
            valueEth = valueEth,
            functionSelector = selector,
            calldataHex = calldata,
            isValid = validAddr,
            validationNote = if (validAddr) {
                "Valid EIP-681 payload targeting Chain $chainId"
            } else {
                "Invalid target address '$addressRaw' in EIP-681 URI."
            }
        )
    }

    fun parseBatchInputs(rawText: String): List<String> {
        return rawText
            .split('\n', ',', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(25)
    }

    private fun scanOpcodeBytes(cleanHex: String): Set<Int> {
        val opcodes = mutableSetOf<Int>()
        var i = 0
        while (i + 1 < cleanHex.length) {
            val byteVal = cleanHex.substring(i, i + 2).toIntOrNull(16) ?: break
            opcodes.add(byteVal)
            if (byteVal in 0x60..0x7F) {
                // Skip PUSH1..PUSH32 immediate data bytes so immediate data isn't mistaken for opcodes
                val pushBytes = (byteVal - 0x60) + 1
                i += 2 + pushBytes * 2
            } else {
                i += 2
            }
        }
        return opcodes
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
