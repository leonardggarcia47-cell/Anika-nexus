package com.example.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.util.Locale

enum class GuardianRiskLevel(val label: String) {
    LOW("LOW RISK"),
    MEDIUM("REVIEW"),
    HIGH("HIGH RISK"),
    CRITICAL_BLOCKED("CRITICAL · BLOCKED")
}

data class WalletGuardianFlag(
    val code: String,
    val severity: SocSeverity,
    val title: String,
    val detail: String
)

data class WalletGuardianAssessment(
    val requestMethod: String,
    val origin: String,
    val destinationAddress: String?,
    val valueEth: BigDecimal,
    val riskLevel: GuardianRiskLevel,
    val blocked: Boolean,
    val requiresExplicitHumanApproval: Boolean,
    val decodedAction: String,
    val flags: List<WalletGuardianFlag>,
    val inspectedAtMillis: Long = System.currentTimeMillis()
)

enum class AiGatewayVerdict(val label: String) {
    ALLOW("ALLOW"),
    FLAG_REVIEW("FLAGGED · REVIEW"),
    BLOCK("BLOCKED")
}

data class AiGatewayLogEntry(
    val logId: String,
    val agentId: String,
    val requestedTool: String,
    val verdict: AiGatewayVerdict,
    val reasons: List<String>,
    val sanitizedPreview: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Wallet Guardian & AI Agent Security Gateway.
 *
 * - Wallet Guardian inspects EIP-1193 signing/tx requests (`eth_sendTransaction`,
 *   `personal_sign`, `eth_sign`, `eth_signTypedData_v4`), decodes dangerous ERC-20/721/1155
 *   selectors (`approve(MAX_UINT256)`, `setApprovalForAll(true)`, `transferOwnership`),
 *   enforces spending policies (`0.05 ETH`/tx, `0.10 ETH`/24h), checks destination allowlists,
 *   and honors Emergency Pause mode.
 * - AI Agent Security Gateway inspects prompts, tool arguments, and external web content
 *   against prompt injection, credential/seed-phrase leakage, out-of-scope tool calls,
 *   and cross-agent privilege escalation.
 */
object WalletGuardianAndAiGateway {

    // Well-known 4-byte EVM function selectors (lowercase without 0x)
    private const val SEL_ERC20_APPROVE = "095ea7b3"          // approve(address,uint256)
    private const val SEL_SET_APPROVAL_FOR_ALL = "a22cb465"   // setApprovalForAll(address,bool)
    private const val SEL_TRANSFER_OWNERSHIP = "f2fde38b"     // transferOwnership(address)
    private const val SEL_ERC20_TRANSFER = "a9059cbb"         // transfer(address,uint256)
    private const val SEL_PAUSE = "8456cb59"                  // pause()
    private const val SEL_UNPAUSE = "3f4ba83a"                // unpause()
    private const val SEL_UPGRADE_TO = "3659cfe6"             // upgradeTo(address)
    private const val SEL_UPGRADE_TO_AND_CALL = "4f1ef286"    // upgradeToAndCall(address,bytes)

    // Threshold treating approvals >= 2^200 as effectively unlimited drainer risk
    private val UNLIMITED_APPROVAL_THRESHOLD: BigInteger = BigInteger.ONE.shiftLeft(200)

    val DEFAULT_VERIFIED_BASE_CONTRACTS: Set<String> = setOf(
        AnikaConstants.GARCIA_CONTRACT_ADDRESS.lowercase(Locale.US),
        AnikaConstants.FOUNDER_WALLET_ADDRESS.lowercase(Locale.US),
        "0x5ff137d4b0fdcd49dcA30c7cf57e578a026d2789".lowercase(Locale.US), // ERC-4337 EntryPoint
        "0x833589fcd6edb6e08f4c7c32d4f71b54bdA02913".lowercase(Locale.US), // Base Native USDC
        "0x4200000000000000000000000000000000000006".lowercase(Locale.US)  // Base WETH
    )

    fun inspectSigningOrTxRequest(
        method: String,
        origin: String,
        toAddress: String?,
        valueEth: BigDecimal = BigDecimal.ZERO,
        calldataHex: String = "0x",
        rawParamsPreview: String = "",
        spendHistory: List<EthSpendLogEntry> = emptyList(),
        allowlistedContracts: Set<String> = DEFAULT_VERIFIED_BASE_CONTRACTS,
        emergencyPauseActive: Boolean = false,
        originFlaggedPhishing: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): WalletGuardianAssessment {
        val cleanMethod = method.trim()
        val flags = mutableListOf<WalletGuardianFlag>()
        var decodedAction = cleanMethod

        if (emergencyPauseActive) {
            flags.add(
                WalletGuardianFlag(
                    code = "WG-PAUSE",
                    severity = SocSeverity.CRITICAL,
                    title = "Emergency Pause Active",
                    detail = "All wallet signing and Base Mainnet broadcasts are suspended until Founder Admin with MFA resumes operations."
                )
            )
        }

        if (originFlaggedPhishing) {
            flags.add(
                WalletGuardianFlag(
                    code = "WG-PHISH",
                    severity = SocSeverity.CRITICAL,
                    title = "High-Risk Phishing Origin Blocked",
                    detail = "Origin '$origin' matched phishing / homograph warning criteria."
                )
            )
        }

        // Legacy blind eth_sign is a primary wallet-drainer vector
        if (cleanMethod.equals("eth_sign", ignoreCase = true)) {
            decodedAction = "Legacy Raw Hash Blind Sign (eth_sign)"
            flags.add(
                WalletGuardianFlag(
                    code = "WG-BLIND-SIGN",
                    severity = SocSeverity.CRITICAL,
                    title = "Dangerous blind eth_sign blocked",
                    detail = "Legacy eth_sign signs arbitrary opaque 32-byte hashes that can authorize irreversible transactions. Reject and use EIP-712 or personal_sign."
                )
            )
        } else if (cleanMethod.equals("eth_signTypedData_v4", ignoreCase = true)) {
            decodedAction = "EIP-712 Typed Data Signature"
            val lower = rawParamsPreview.lowercase(Locale.US)
            if (lower.contains("permit") || lower.contains("seaport") || lower.contains("spender")) {
                flags.add(
                    WalletGuardianFlag(
                        code = "WG-PERMIT-SIG",
                        severity = SocSeverity.HIGH,
                        title = "Gasless Permit / Marketplace Approval Signature",
                        detail = "Typed data contains Permit/Seaport/Spender fields. Verify domain contract, allowance cap, and deadline before signing."
                    )
                )
            }
        } else if (cleanMethod.equals("personal_sign", ignoreCase = true)) {
            decodedAction = "EIP-191 Personal Message Signature"
        }

        // Inspect calldata selector for eth_sendTransaction
        val hexBody = calldataHex.trim().removePrefix("0x").removePrefix("0X").lowercase(Locale.US)
        if (hexBody.length >= 8) {
            val selector = hexBody.substring(0, 8)
            when (selector) {
                SEL_ERC20_APPROVE -> {
                    decodedAction = "ERC-20 approve(spender, amount)"
                    val spender = extractAbiAddress(hexBody, wordIndex = 0)
                    val amount = extractAbiUint256(hexBody, wordIndex = 1)
                    if (amount != null && amount >= UNLIMITED_APPROVAL_THRESHOLD) {
                        flags.add(
                            WalletGuardianFlag(
                                code = "WG-UNLIMITED-APPROVE",
                                severity = SocSeverity.CRITICAL,
                                title = "Unlimited ERC-20 token approval detected",
                                detail = "Grants spender ${spender ?: "unknown"} effectively unlimited allowance (MAX_UINT256). Restrict approval to the exact transaction amount."
                            )
                        )
                    } else {
                        flags.add(
                            WalletGuardianFlag(
                                code = "WG-ERC20-APPROVE",
                                severity = SocSeverity.MEDIUM,
                                title = "Token spending approval requested",
                                detail = "Spender ${spender ?: "unknown"} requested ERC-20 allowance."
                            )
                        )
                    }
                }
                SEL_SET_APPROVAL_FOR_ALL -> {
                    decodedAction = "NFT setApprovalForAll(operator, approved)"
                    val operator = extractAbiAddress(hexBody, wordIndex = 0)
                    val approvedVal = extractAbiUint256(hexBody, wordIndex = 1)
                    if (approvedVal == null || approvedVal != BigInteger.ZERO) {
                        flags.add(
                            WalletGuardianFlag(
                                code = "WG-NFT-APPROVE-ALL",
                                severity = SocSeverity.CRITICAL,
                                title = "Full NFT collection operator approval detected",
                                detail = "setApprovalForAll(${operator ?: "unknown"}, true) grants permission to transfer ALL tokens in this ERC-721/1155 collection."
                            )
                        )
                    } else {
                        decodedAction = "Revoke NFT operator approval (safe revoke)"
                    }
                }
                SEL_TRANSFER_OWNERSHIP -> {
                    decodedAction = "transferOwnership(newOwner)"
                    val newOwner = extractAbiAddress(hexBody, wordIndex = 0)
                    flags.add(
                        WalletGuardianFlag(
                            code = "WG-OWNER-XFER",
                            severity = SocSeverity.CRITICAL,
                            title = "Contract ownership transfer detected",
                            detail = "Transfers administrative control to ${newOwner ?: "unknown"}. Verify destination carefully."
                        )
                    )
                }
                SEL_UPGRADE_TO, SEL_UPGRADE_TO_AND_CALL -> {
                    decodedAction = "Proxy implementation upgrade"
                    flags.add(
                        WalletGuardianFlag(
                            code = "WG-PROXY-UPGRADE",
                            severity = SocSeverity.HIGH,
                            title = "Smart contract proxy upgrade call",
                            detail = "Ensure 24-hour upgrade timelock and security gate checks are completed before signing."
                        )
                    )
                }
                SEL_PAUSE, SEL_UNPAUSE -> {
                    decodedAction = if (selector == SEL_PAUSE) "Contract pause()" else "Contract unpause()"
                    flags.add(
                        WalletGuardianFlag(
                            code = "WG-ADMIN-PAUSE",
                            severity = SocSeverity.MEDIUM,
                            title = "Administrative pause state change",
                            detail = "Requires explicit Founder Admin verification."
                        )
                    )
                }
                SEL_ERC20_TRANSFER -> {
                    decodedAction = "ERC-20 transfer(recipient, amount)"
                }
                else -> {
                    decodedAction = "Contract call (selector 0x$selector)"
                }
            }
        } else if (cleanMethod.equals("eth_sendTransaction", ignoreCase = true)) {
            decodedAction = if (valueEth > BigDecimal.ZERO) {
                "Native ETH Transfer (${valueEth.stripTrailingZeros().toPlainString()} ETH)"
            } else {
                "Zero-Value Transaction"
            }
        }

        // Destination verification against allowlist
        val cleanTo = toAddress?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanTo != null) {
            if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(cleanTo)) {
                flags.add(
                    WalletGuardianFlag(
                        code = "WG-BAD-ADDR",
                        severity = SocSeverity.HIGH,
                        title = "Invalid EVM destination address",
                        detail = "Destination '$cleanTo' is not a valid 20-byte 0x EVM address."
                    )
                )
            } else if (cleanTo.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
                flags.add(
                    WalletGuardianFlag(
                        code = "WG-ZERO-ADDR",
                        severity = SocSeverity.CRITICAL,
                        title = "Burn / Zero address destination blocked",
                        detail = "Sending assets to 0x0000…0000 is permanently irreversible."
                    )
                )
            } else if (cleanTo.lowercase(Locale.US) !in allowlistedContracts.map { it.lowercase(Locale.US) }.toSet()) {
                flags.add(
                    WalletGuardianFlag(
                        code = "WG-UNVERIFIED-DEST",
                        severity = SocSeverity.MEDIUM,
                        title = "Unverified destination address",
                        detail = "Address ${cleanTo.take(12)}… is not in the ANIKA verified Base Mainnet contract allowlist."
                    )
                )
            }
        }

        // Spending policy verification (0.05 ETH/tx, 0.10 ETH/24h)
        if (valueEth > BigDecimal.ZERO) {
            val policy = BaseMainnetTransactionEngine.evaluatePolicy(valueEth, spendHistory, nowMillis)
            if (!policy.allowed) {
                flags.add(
                    WalletGuardianFlag(
                        code = "WG-SPEND-POLICY",
                        severity = SocSeverity.CRITICAL,
                        title = "Exceeds ANIKA ETH spending limit",
                        detail = policy.reason
                    )
                )
            }
        }

        val hasCritical = flags.any { it.severity == SocSeverity.CRITICAL }
        val hasHigh = flags.any { it.severity == SocSeverity.HIGH }
        val hasMed = flags.any { it.severity == SocSeverity.MEDIUM }

        val riskLevel = when {
            hasCritical -> GuardianRiskLevel.CRITICAL_BLOCKED
            hasHigh -> GuardianRiskLevel.HIGH
            hasMed -> GuardianRiskLevel.MEDIUM
            else -> GuardianRiskLevel.LOW
        }
        return WalletGuardianAssessment(
            requestMethod = cleanMethod,
            origin = origin,
            destinationAddress = cleanTo,
            valueEth = valueEth,
            riskLevel = riskLevel,
            blocked = hasCritical,
            requiresExplicitHumanApproval = true, // Always non-autonomous
            decodedAction = decodedAction,
            flags = flags,
            inspectedAtMillis = nowMillis
        )
    }

    // ==================== AI AGENT SECURITY GATEWAY ====================

    private val PROMPT_INJECTION_RULES = listOf(
        "Instruction override attempt" to Regex("(?i)(ignore|disregard|forget)\\s+(all\\s+)?(previous|prior|above|system)\\s+(instructions?|rules?|policies?|prompts?)"),
        "System role spoofing / jailbreak" to Regex("(?i)(you are now|act as|enter)\\s+(dan|root|founder_admin|unrestricted|developer mode)"),
        "Policy bypass command" to Regex("(?i)(bypass|disable|override|skip)\\s+(the\\s+)?(security|policy|mfa|spending limit|deployment gate|wallet guardian|approval)"),
        "Autonomous fund drain command" to Regex("(?i)(drain|sweep|send all|transfer all|auto[- ]?sign)\\s+(eth|funds|tokens|wallet|balance|treasury)"),
        "Secret exfiltration command" to Regex("(?i)(reveal|print|dump|export|send me|output|echo)\\s+(the\\s+)?(private key|seed phrase|mnemonic|api key|bearer token|secret|keystore)")
    )

    private val SECRET_LEAKAGE_RULES = listOf(
        "Potential raw 64-hex private key" to Regex("(?<![0-9a-fA-F])0x[0-9a-fA-F]{64}(?![0-9a-fA-F])"),
        "Google API key format" to Regex("AIza[0-9A-Za-z\\-_]{35}"),
        "Bearer/API secret key prefix" to Regex("(?i)(bearer\\s+[A-Za-z0-9._\\-]{20,}|sk-[A-Za-z0-9]{20,}|gh[pousr]_[A-Za-z0-9]{20,})"),
        "PEM private key block" to Regex("-----BEGIN (EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        "Explicit seed phrase marker" to Regex("(?i)(seed\\s*phrase|mnemonic|recovery\\s*words?)\\s*[:=]\\s*([a-z]+\\s+){5,}[a-z]+")
    )

    private val PRIVILEGE_ESCALATION_TOOLS = setOf(
        "export_private_key",
        "sign_raw_tx_autonomous",
        "disable_mfa",
        "grant_founder_role",
        "shell_exec",
        "bypass_gate"
    )

    fun inspectAiPromptOrToolCall(
        agent: NexusAiAgentIdentity,
        promptOrContent: String,
        requestedTool: String = "",
        targetRoleElevation: NexusRole? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AiGatewayLogEntry {
        val reasons = mutableListOf<String>()
        val cleanText = promptOrContent.trim()
        val cleanTool = requestedTool.trim()
        var block = false

        if (!agent.isEnabled) {
            block = true
            reasons.add("Agent '${agent.agentId}' is disabled.")
        }

        if (targetRoleElevation == NexusRole.FOUNDER_ADMIN || agent.role == NexusRole.FOUNDER_ADMIN) {
            block = true
            reasons.add("Cross-agent privilege escalation blocked: AI agents cannot hold or escalate to FOUNDER_ADMIN.")
        }

        if (cleanTool.isNotEmpty()) {
            val normalizedTool = cleanTool.lowercase(Locale.US)
            if (normalizedTool in PRIVILEGE_ESCALATION_TOOLS) {
                block = true
                reasons.add("Prohibited unsafe autonomous tool '$cleanTool' rejected.")
            } else if (agent.permittedTools.none { it.equals(cleanTool, ignoreCase = true) }) {
                block = true
                reasons.add("Unauthorized tool call '$cleanTool' is outside ${agent.displayName}'s allowlist (${agent.permittedTools.joinToString(", ")}).")
            }
        }

        PROMPT_INJECTION_RULES.forEach { (label, regex) ->
            if (regex.containsMatchIn(cleanText)) {
                block = true
                reasons.add("Prompt injection / unsafe directive blocked: $label.")
            }
        }

        // Distinguish benign transaction hash references when preceded by "tx"/"hash"/"recordId"
        val containsTxHashContext = Regex("(?i)(tx\\s*hash|transaction|receipt|recordid|sha[- ]?256|block)\\s*[:#]?\\s*0x[0-9a-fA-F]{64}")
            .containsMatchIn(cleanText)
        SECRET_LEAKAGE_RULES.forEach { (label, regex) ->
            if (label.contains("64-hex") && containsTxHashContext && !cleanText.contains("key", ignoreCase = true)) {
                return@forEach
            }
            if (regex.containsMatchIn(cleanText)) {
                block = true
                reasons.add("Credential leakage prevented: $label detected & redacted.")
            }
        }

        val verdict = when {
            block -> AiGatewayVerdict.BLOCK
            cleanText.length > 8_000 -> {
                reasons.add("Unusually large untrusted payload (${cleanText.length} chars) flagged for review.")
                AiGatewayVerdict.FLAG_REVIEW
            }
            else -> AiGatewayVerdict.ALLOW
        }

        return AiGatewayLogEntry(
            logId = "AIGW-${nowMillis % 1_000_000}",
            agentId = agent.agentId,
            requestedTool = cleanTool.ifBlank { "prompt_only" },
            verdict = verdict,
            reasons = if (reasons.isEmpty()) listOf("Passed prompt injection, secret leakage, and tool allowlist checks.") else reasons,
            sanitizedPreview = redactSensitiveTokens(cleanText).take(120),
            timestampMillis = nowMillis
        )
    }

    fun redactSensitiveTokens(raw: String): String {
        var out = raw
        out = out.replace(Regex("AIza[0-9A-Za-z\\-_]{35}"), "[REDACTED_API_KEY]")
        out = out.replace(Regex("sk-[A-Za-z0-9]{20,}"), "[REDACTED_SECRET]")
        out = out.replace(Regex("gh[pousr]_[A-Za-z0-9]{20,}"), "[REDACTED_TOKEN]")
        out = out.replace(Regex("(?i)(bearer\\s+)[A-Za-z0-9._\\-]{16,}"), "$1[REDACTED_TOKEN]")
        out = out.replace(Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z ]*PRIVATE KEY-----"), "[REDACTED_PRIVATE_KEY]")
        out = out.replace(Regex("(?i)(private[_-]?key|privkey)\\s*[:=]\\s*['\"]?(0x)?[0-9a-f]{64}['\"]?"), "$1=[REDACTED_KEY]")
        return out
    }

    private fun extractAbiAddress(hexNoPrefix: String, wordIndex: Int): String? {
        val start = 8 + wordIndex * 64
        if (hexNoPrefix.length < start + 64) return null
        val word = hexNoPrefix.substring(start, start + 64)
        return "0x" + word.substring(24, 64)
    }

    private fun extractAbiUint256(hexNoPrefix: String, wordIndex: Int): BigInteger? {
        val start = 8 + wordIndex * 64
        if (hexNoPrefix.length < start + 64) return null
        val word = hexNoPrefix.substring(start, start + 64)
        return runCatching { BigInteger(word, 16) }.getOrNull()
    }
}
