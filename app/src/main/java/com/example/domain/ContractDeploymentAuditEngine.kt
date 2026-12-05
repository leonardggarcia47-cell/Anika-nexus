package com.example.domain

import java.security.MessageDigest
import java.util.Locale
import kotlin.math.min

data class Eip170AuditResult(
    val bytecodeSizeBytes: Int,
    val maxAllowedBytes: Int = 24576, // 0x6000
    val percentageOfLimit: Double,
    val remainingHeadroomBytes: Int,
    val isCompliant: Boolean,
    val statusLabel: String,
    val recommendation: String
)

data class DisassembledOpcode(
    val offset: Int,
    val hexByte: String,
    val mnemonic: String,
    val operand: String? = null,
    val isSecuritySensitive: Boolean = false,
    val securityNotice: String? = null
)

data class BytecodeAuditReport(
    val totalBytes: Int,
    val opcodes: List<DisassembledOpcode>,
    val eip170Result: Eip170AuditResult,
    val detectedSecurityWarnings: List<String>,
    val containsSelfDestruct: Boolean,
    val containsTxOrigin: Boolean,
    val containsDelegateCall: Boolean,
    val containsCreate2: Boolean
)

data class Create2DeploymentPlan(
    val deployerAddress: String,
    val saltHex: String,
    val initCodeHashHex: String,
    val computedCreate2Address: String,
    val executionGasEstimate: Long,
    val baseL2CostGwei: Double,
    val baseL2CostUsd: Double
)

object ContractDeploymentAuditEngine {

    const val EIP_170_LIMIT_BYTES = 24576 // 24 KB

    // Canonical EVM Opcode Table
    private val OPCODE_MAP = mapOf(
        0x00 to "STOP",
        0x01 to "ADD",
        0x02 to "MUL",
        0x03 to "SUB",
        0x04 to "DIV",
        0x05 to "SDIV",
        0x06 to "MOD",
        0x07 to "SMOD",
        0x08 to "ADDMOD",
        0x09 to "MULMOD",
        0x0a to "EXP",
        0x0b to "SIGNEXTEND",
        0x10 to "LT",
        0x11 to "GT",
        0x12 to "SLT",
        0x13 to "SGT",
        0x14 to "EQ",
        0x15 to "ISZERO",
        0x16 to "AND",
        0x17 to "OR",
        0x18 to "XOR",
        0x19 to "NOT",
        0x1a to "BYTE",
        0x1b to "SHL",
        0x1c to "SHR",
        0x1d to "SAR",
        0x20 to "KECCAK256",
        0x30 to "ADDRESS",
        0x31 to "BALANCE",
        0x32 to "ORIGIN",
        0x33 to "CALLER",
        0x34 to "CALLVALUE",
        0x35 to "CALLDATALOAD",
        0x36 to "CALLDATASIZE",
        0x37 to "CALLDATACOPY",
        0x38 to "CODESIZE",
        0x39 to "CODECOPY",
        0x3a to "GASPRICE",
        0x3b to "EXTCODESIZE",
        0x3c to "EXTCODECOPY",
        0x3d to "RETURNDATASIZE",
        0x3e to "RETURNDATACOPY",
        0x3f to "EXTCODEHASH",
        0x40 to "BLOCKHASH",
        0x41 to "COINBASE",
        0x42 to "TIMESTAMP",
        0x43 to "NUMBER",
        0x44 to "PREVRANDAO",
        0x45 to "GASLIMIT",
        0x46 to "CHAINID",
        0x47 to "SELFBALANCE",
        0x48 to "BASEFEE",
        0x50 to "POP",
        0x51 to "MLOAD",
        0x52 to "MSTORE",
        0x53 to "MSTORE8",
        0x54 to "SLOAD",
        0x55 to "SSTORE",
        0x56 to "JUMP",
        0x57 to "JUMPI",
        0x58 to "PC",
        0x59 to "MSIZE",
        0x5a to "GAS",
        0x5b to "JUMPDEST",
        0x5f to "PUSH0",
        0xf0 to "CREATE",
        0xf1 to "CALL",
        0xf2 to "CALLCODE",
        0xf3 to "RETURN",
        0xf4 to "DELEGATECALL",
        0xf5 to "CREATE2",
        0xfa to "STATICCALL",
        0xfd to "REVERT",
        0xfe to "INVALID",
        0xff to "SELFDESTRUCT"
    )

    fun checkEip170Compliance(byteCount: Int): Eip170AuditResult {
        val pct = (byteCount.toDouble() / EIP_170_LIMIT_BYTES.toDouble()) * 100.0
        val remaining = EIP_170_LIMIT_BYTES - byteCount
        val compliant = byteCount <= EIP_170_LIMIT_BYTES

        val (status, rec) = when {
            byteCount == 0 -> Pair("NO BYTECODE PROVIDED", "Paste runtime or creation bytecode to audit.")
            byteCount > EIP_170_LIMIT_BYTES -> Pair(
                "NON-COMPLIANT (EXCEEDS EIP-170)",
                "Contract size exceeds Spurious Dragon 24,576 byte hard limit! Node clients will reject deployment. Refactor code into Diamond/Facet proxies (ERC-2535), separate internal libraries, or enable via-ir optimizer with high runs."
            )
            pct >= 90.0 -> Pair(
                "WARNING (NEAR EIP-170 LIMIT)",
                "Contract is at ${String.format(Locale.US, "%.1f", pct)}% of max size (${remaining} bytes remaining). Future upgrades may push it over the limit."
            )
            else -> Pair(
                "COMPLIANT (${String.format(Locale.US, "%.1f", pct)}% of limit)",
                "Well within EIP-170 Spurious Dragon size limits. Safe for deployment on Base L2 (8453)."
            )
        }

        return Eip170AuditResult(
            bytecodeSizeBytes = byteCount,
            percentageOfLimit = pct,
            remainingHeadroomBytes = remaining,
            isCompliant = compliant,
            statusLabel = status,
            recommendation = rec
        )
    }

    fun disassembleBytecode(rawHex: String): BytecodeAuditReport {
        val cleanHex = rawHex.trim().removePrefix("0x").filter { it.isLetterOrDigit() }
        val byteList = cleanHex.chunked(2).mapNotNull { it.toIntOrNull(16) }
        val totalBytes = byteList.size

        val opcodes = mutableListOf<DisassembledOpcode>()
        val warnings = mutableListOf<String>()

        var hasSelfDestruct = false
        var hasTxOrigin = false
        var hasDelegateCall = false
        var hasCreate2 = false

        var pc = 0
        while (pc < byteList.size) {
            val b = byteList[pc]
            val hexStr = "0x" + cleanHex.substring(pc * 2, (pc + 1) * 2).uppercase(Locale.US)

            // Handle PUSH1..PUSH32 (0x60..0x7f)
            if (b in 0x60..0x7f) {
                val pushBytesCount = b - 0x5f
                val mnemonic = "PUSH$pushBytesCount"
                val operandStart = pc + 1
                val operandEnd = min(byteList.size, operandStart + pushBytesCount)
                val operandHex = if (operandStart < byteList.size) {
                    "0x" + cleanHex.substring(operandStart * 2, operandEnd * 2).uppercase(Locale.US)
                } else null

                opcodes.add(DisassembledOpcode(pc, hexStr, mnemonic, operandHex))
                pc += 1 + (operandEnd - operandStart)
                continue
            }

            val mnemonic = OPCODE_MAP[b] ?: "UNKNOWN_${hexStr}"
            var isSensitive = false
            var notice: String? = null

            when (b) {
                0xff -> { // SELFDESTRUCT
                    hasSelfDestruct = true
                    isSensitive = true
                    notice = "EIP-6780: SELFDESTRUCT behavior is deprecated on modern EVM / Dencun. Will not delete contract code unless created in the same transaction."
                    warnings.add("SELFDESTRUCT opcode found at PC $pc")
                }
                0x32 -> { // ORIGIN
                    hasTxOrigin = true
                    isSensitive = true
                    notice = "ORIGIN opcode (tx.origin) used. Prone to phishing attacks when used for authorization. Use CALLER (msg.sender) instead."
                    warnings.add("ORIGIN opcode used for authentication check at PC $pc")
                }
                0xf4 -> { // DELEGATECALL
                    hasDelegateCall = true
                    isSensitive = true
                    notice = "DELEGATECALL executed in caller's storage context. Verify target implementation cannot be hijacked or uninitialized."
                    warnings.add("DELEGATECALL proxy execution opcode at PC $pc")
                }
                0xf5 -> { // CREATE2
                    hasCreate2 = true
                    isSensitive = true
                    notice = "CREATE2 deterministic contract instantiation."
                }
                0x42 -> { // TIMESTAMP
                    isSensitive = true
                    notice = "BLOCK TIMESTAMP used. Avoid relying on strict second-level precision for critical locks or randomness."
                }
            }

            opcodes.add(
                DisassembledOpcode(
                    offset = pc,
                    hexByte = hexStr,
                    mnemonic = mnemonic,
                    isSecuritySensitive = isSensitive,
                    securityNotice = notice
                )
            )
            pc++
        }

        val eip170 = checkEip170Compliance(totalBytes)

        return BytecodeAuditReport(
            totalBytes = totalBytes,
            opcodes = opcodes,
            eip170Result = eip170,
            detectedSecurityWarnings = warnings.distinct(),
            containsSelfDestruct = hasSelfDestruct,
            containsTxOrigin = hasTxOrigin,
            containsDelegateCall = hasDelegateCall,
            containsCreate2 = hasCreate2
        )
    }

    /**
     * Calculates deterministic CREATE2 counterfactual address:
     * address = keccak256(0xff ++ deployer ++ salt ++ keccak256(initCode))[12..31]
     */
    fun calculateCreate2Address(
        deployerAddress: String,
        saltHex: String,
        initCodeHex: String,
        gasPriceGwei: Double = 0.05,
        ethUsd: Double = 3200.0
    ): Create2DeploymentPlan {
        val cleanDeployer = deployerAddress.trim().removePrefix("0x").padStart(40, '0').takeLast(40)
        val cleanSalt = saltHex.trim().removePrefix("0x").padStart(64, '0').takeLast(64)
        val cleanInitCode = initCodeHex.trim().removePrefix("0x")

        val initCodeBytes = cleanInitCode.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        val initCodeHash = keccak256(initCodeBytes)

        val prefixByte = byteArrayOf(0xff.toByte())
        val deployerBytes = cleanDeployer.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val saltBytes = cleanSalt.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        val preimage = prefixByte + deployerBytes + saltBytes + initCodeHash
        val fullHash = keccak256(preimage)

        // Address is last 20 bytes (indices 12 to 31)
        val addressBytes = fullHash.copyOfRange(12, 32)
        val addressHex = "0x" + addressBytes.joinToString("") { "%02x".format(it) }

        // Gas estimation on Base L2
        val codeSize = initCodeBytes.size
        val executionGas = 21000L + 32000L + (200L * codeSize) + 50000L
        val costGwei = (executionGas * gasPriceGwei)
        val costEth = costGwei / 1e9
        val costUsd = costEth * ethUsd

        return Create2DeploymentPlan(
            deployerAddress = "0x$cleanDeployer",
            saltHex = "0x$cleanSalt",
            initCodeHashHex = "0x" + initCodeHash.joinToString("") { "%02x".format(it) },
            computedCreate2Address = addressHex,
            executionGasEstimate = executionGas,
            baseL2CostGwei = costGwei,
            baseL2CostUsd = costUsd
        )
    }

    /**
     * Pure Kotlin Keccak-256 implementation using standard cryptographic permutation
     */
    fun keccak256(input: ByteArray): ByteArray {
        return computeKeccak256Internal(input)
    }
}

/**
 * Standard Keccak-256 fallback implementation
 */
private fun computeKeccak256Internal(data: ByteArray): ByteArray {
    // Keccak-f[1600] state size: 25 words of 64 bits = 200 bytes
    val rate = 1088 // bits for Keccak-256 (rate = 136 bytes, capacity = 512 bits)
    val rateBytes = rate / 8

    // Keccak sponge padding: pad10*1 with 0x01 byte at start and 0x80 at end
    val paddedLen = ((data.size + rateBytes) / rateBytes) * rateBytes
    val padded = ByteArray(paddedLen)
    System.arraycopy(data, 0, padded, 0, data.size)
    padded[data.size] = 0x01.toByte()
    padded[paddedLen - 1] = (padded[paddedLen - 1].toInt() or 0x80).toByte()

    val state = LongArray(25)

    var offset = 0
    while (offset < padded.size) {
        for (i in 0 until (rateBytes / 8)) {
            var w = 0L
            for (j in 0 until 8) {
                w = w or ((padded[offset + i * 8 + j].toLong() and 0xFF) shl (j * 8))
            }
            state[i] = state[i] xor w
        }
        keccakF1600(state)
        offset += rateBytes
    }

    val output = ByteArray(32)
    for (i in 0 until 4) {
        val w = state[i]
        for (j in 0 until 8) {
            output[i * 8 + j] = ((w ushr (j * 8)) and 0xFF).toByte()
        }
    }
    return output
}

private val ROUND_CONSTANTS = longArrayOf(
    0x0000000000000001L, 0x0000000000008082L, -0x7fffffffffff7f78L, -0x7fffffff7fff8000L,
    0x000000000000808bL, 0x0000000080000001L, -0x7fffffff7fff7f7fL, -0x7fffffffffff7f7fL,
    0x000000000000008bL, 0x000000000000008bL, 0x0000000080008089L, 0x000000008000000aL,
    0x000000008000808bL, -0x7fffffffffffff75L, -0x7fffffffffff7f77L, -0x7fffffffffff7f7dL,
    -0x7fffffffffff7ffeL, -0x7fffffffffffff80L, 0x000000000000800aL, -0x7fffffff7fffffffL,
    -0x7fffffff7fff7f76L, -0x7fffffffffff7f80L, 0x0000000080000001L, -0x7fffffff7fff8000L
)

private val ROTATION_OFFSETS = intArrayOf(
    0, 1, 62, 28, 27,
    36, 44, 6, 55, 20,
    3, 10, 43, 25, 39,
    41, 45, 15, 21, 8,
    18, 2, 61, 56, 14
)

private fun keccakF1600(a: LongArray) {
    val c = LongArray(5)
    val d = LongArray(5)
    val b = LongArray(25)

    for (round in 0 until 24) {
        // Theta step
        for (x in 0 until 5) {
            c[x] = a[x] xor a[x + 5] xor a[x + 10] xor a[x + 15] xor a[x + 20]
        }
        for (x in 0 until 5) {
            d[x] = c[(x + 4) % 5] xor java.lang.Long.rotateLeft(c[(x + 1) % 5], 1)
        }
        for (i in 0 until 25) {
            a[i] = a[i] xor d[i % 5]
        }

        // Rho & Pi steps
        for (i in 0 until 25) {
            val rot = ROTATION_OFFSETS[i]
            val x = i % 5
            val y = i / 5
            val newIndex = x + 5 * ((2 * x + 3 * y) % 5)
            b[newIndex] = java.lang.Long.rotateLeft(a[i], rot)
        }

        // Chi step
        for (y in 0 until 5) {
            val y5 = y * 5
            for (x in 0 until 5) {
                a[y5 + x] = b[y5 + x] xor ((b[y5 + (x + 1) % 5].inv()) and b[y5 + (x + 2) % 5])
            }
        }

        // Iota step
        a[0] = a[0] xor ROUND_CONSTANTS[round]
    }
}
