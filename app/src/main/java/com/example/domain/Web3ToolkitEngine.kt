package com.example.domain

import org.web3j.abi.FunctionEncoder
import org.web3j.abi.FunctionReturnDecoder
import org.web3j.abi.TypeReference
import org.web3j.abi.Utils
import org.web3j.abi.datatypes.Address
import org.web3j.abi.datatypes.Bool
import org.web3j.abi.datatypes.Function
import org.web3j.abi.datatypes.Type
import org.web3j.abi.datatypes.Utf8String
import org.web3j.abi.datatypes.generated.Bytes32
import org.web3j.abi.datatypes.generated.Int256
import org.web3j.abi.datatypes.generated.Uint256
import org.web3j.abi.datatypes.generated.Uint8
import org.web3j.crypto.Credentials
import org.web3j.crypto.Hash
import org.web3j.crypto.Keys
import org.web3j.crypto.Sign
import org.web3j.utils.Numeric
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale

data class BaseTokenPreset(
    val symbol: String,
    val name: String,
    val contractAddress: String
)

enum class Web3Unit(val label: String, val decimalsFromWei: Int) {
    WEI("Wei", 0),
    GWEI("Gwei", 9),
    ETH("ETH", 18)
}

data class UnitConversionResult(
    val wei: String,
    val gwei: String,
    val eth: String
)

data class AbiEncodedPayload(
    val signature: String,
    val selectorHex: String,
    val calldataHex: String
)

data class Eip191RecoveryResult(
    val signerAddress: String,
    val message: String,
    val signatureHex: String,
    val matchesExpected: Boolean?
)

data class Erc20InspectionSnapshot(
    val contractAddress: String,
    val holderAddress: String,
    val name: String,
    val symbol: String,
    val decimals: Int,
    val rawTotalSupply: BigInteger,
    val formattedTotalSupply: String,
    val rawHolderBalance: BigInteger,
    val formattedHolderBalance: String,
    val endpointUsed: String
)

data class BaseBlockSummary(
    val blockNumber: Long,
    val blockHash: String,
    val timestampSeconds: Long,
    val transactionCount: Int,
    val gasUsed: Long,
    val gasLimit: Long,
    val baseFeeGwei: BigDecimal?,
    val liveGasPriceGwei: BigDecimal,
    val endpointUsed: String
)

object BaseTokenCatalog {
    val PRESETS = listOf(
        BaseTokenPreset(
            symbol = "USDC",
            name = "USD Coin (Base Native)",
            contractAddress = "0x833589fCD6eDb6E08f4c7C32D4f71b54bdA02913"
        ),
        BaseTokenPreset(
            symbol = "WETH",
            name = "Wrapped Ether (Base)",
            contractAddress = "0x4200000000000000000000000000000000000006"
        ),
        BaseTokenPreset(
            symbol = "cbBTC",
            name = "Coinbase Wrapped BTC",
            contractAddress = "0xcbB7C0000aB88B473b1f5aFd9ef808440eed33Bf"
        ),
        BaseTokenPreset(
            symbol = "GARCIA",
            name = "Garcia Tech · Anika Contract",
            contractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS
        )
    )
}

object AbiCalldataTool {
    private val SIG_REGEX = Regex("^([A-Za-z_][A-Za-z0-9_]*)\\(([^)]*)\\)$")

    fun normalizeSignature(rawSignature: String): Result<Pair<String, List<String>>> = runCatching {
        val compact = rawSignature.trim().replace(" ", "")
        val match = SIG_REGEX.matchEntire(compact)
            ?: throw IllegalArgumentException(
                "Invalid function signature '$rawSignature'. Example: balanceOf(address)"
            )
        val fnName = match.groupValues[1]
        val paramsBlock = match.groupValues[2]
        val paramTypes = if (paramsBlock.isEmpty()) {
            emptyList()
        } else {
            paramsBlock.split(",").map { it.trim() }
        }
        fnName to paramTypes
    }

    fun computeSelectorHex(rawSignature: String): Result<String> =
        normalizeSignature(rawSignature).map { (fnName, paramTypes) ->
            val canonical = "$fnName(${paramTypes.joinToString(",")})"
            val hash = Hash.sha3String(canonical)
            "0x" + hash.removePrefix("0x").take(8)
        }

    fun encodeFunctionCall(
        rawSignature: String,
        argsCsv: String = ""
    ): Result<AbiEncodedPayload> = runCatching {
        val (fnName, paramTypes) = normalizeSignature(rawSignature).getOrThrow()
        val canonicalSig = "$fnName(${paramTypes.joinToString(",")})"
        val rawArgs = if (argsCsv.trim().isEmpty()) {
            emptyList()
        } else {
            argsCsv.split(",").map { it.trim() }
        }
        require(rawArgs.size == paramTypes.size) {
            "Expected ${paramTypes.size} argument(s) for $canonicalSig, got ${rawArgs.size}."
        }

        val typedParams: List<Type<*>> = paramTypes.zip(rawArgs).map { (typeName, rawVal) ->
            parseTypedParam(typeName, rawVal)
        }

        val fn = Function(fnName, typedParams, emptyList())
        val calldata = FunctionEncoder.encode(fn)
        val selector = "0x" + Hash.sha3String(canonicalSig).removePrefix("0x").take(8)
        AbiEncodedPayload(
            signature = canonicalSig,
            selectorHex = selector,
            calldataHex = calldata
        )
    }

    fun decodeReturnHex(returnHex: String, returnTypeHint: String = "auto"): String {
        val cleanHex = returnHex.trim()
        if (cleanHex.isEmpty() || cleanHex == "0x") {
            return "0x (empty return data)"
        }
        return when (returnTypeHint.lowercase(Locale.US)) {
            "uint256", "uint8", "uint" -> {
                val decoded = FunctionReturnDecoder.decode(
                    cleanHex,
                    Utils.convert(listOf(object : TypeReference<Uint256>() {}))
                )
                (decoded.firstOrNull()?.value as? BigInteger)?.toString() ?: cleanHex
            }
            "string" -> {
                val decoded = FunctionReturnDecoder.decode(
                    cleanHex,
                    Utils.convert(listOf(object : TypeReference<Utf8String>() {}))
                )
                decoded.firstOrNull()?.value?.toString() ?: cleanHex
            }
            "address" -> {
                val decoded = FunctionReturnDecoder.decode(
                    cleanHex,
                    Utils.convert(listOf(object : TypeReference<Address>() {}))
                )
                decoded.firstOrNull()?.value?.toString()?.let { Keys.toChecksumAddress(it) } ?: cleanHex
            }
            "bool" -> {
                val decoded = FunctionReturnDecoder.decode(
                    cleanHex,
                    Utils.convert(listOf(object : TypeReference<Bool>() {}))
                )
                decoded.firstOrNull()?.value?.toString() ?: cleanHex
            }
            else -> {
                val noPrefix = cleanHex.removePrefix("0x")
                if (noPrefix.length == 64) {
                    val asUint = runCatching {
                        BigInteger(noPrefix, 16).toString()
                    }.getOrNull()
                    if (asUint != null) return "uint256: $asUint"
                }
                val strAttempt = runCatching {
                    val decoded = FunctionReturnDecoder.decode(
                        cleanHex,
                        Utils.convert(listOf(object : TypeReference<Utf8String>() {}))
                    )
                    decoded.firstOrNull()?.value?.toString()?.takeIf { it.isNotBlank() }
                }.getOrNull()
                strAttempt?.let { "string: $it" } ?: cleanHex
            }
        }
    }

    fun encodeNoArgCall(fnName: String): String {
        val fn = Function(fnName, emptyList(), emptyList())
        return FunctionEncoder.encode(fn)
    }

    fun encodeBalanceOfCall(holderAddress: String): String {
        val fn = Function("balanceOf", listOf(Address(holderAddress.trim())), emptyList())
        return FunctionEncoder.encode(fn)
    }

    fun decodeUint256Result(rawHex: String): BigInteger {
        if (rawHex.isBlank() || rawHex == "0x") return BigInteger.ZERO
        val decoded = FunctionReturnDecoder.decode(
            rawHex,
            Utils.convert(listOf(object : TypeReference<Uint256>() {}))
        )
        return (decoded.firstOrNull()?.value as? BigInteger)
            ?: rawHex.removePrefix("0x").ifEmpty { "0" }.toBigIntegerOrNull(16)
            ?: BigInteger.ZERO
    }

    fun decodeUint8Result(rawHex: String): Int {
        if (rawHex.isBlank() || rawHex == "0x") return 18
        val decoded = FunctionReturnDecoder.decode(
            rawHex,
            Utils.convert(listOf(object : TypeReference<Uint8>() {}))
        )
        val rawInt = (decoded.firstOrNull()?.value as? BigInteger)?.toInt()
        return rawInt ?: rawHex.removePrefix("0x").toIntOrNull(16) ?: 18
    }

    fun decodeStringResult(rawHex: String): String {
        if (rawHex.isBlank() || rawHex == "0x") return ""
        val decoded = FunctionReturnDecoder.decode(
            rawHex,
            Utils.convert(listOf(object : TypeReference<Utf8String>() {}))
        )
        return decoded.firstOrNull()?.value?.toString().orEmpty()
    }

    fun formatTokenAmount(rawUnits: BigInteger, decimals: Int): String {
        val divisor = BigDecimal.TEN.pow(decimals.coerceIn(0, 36))
        val value = BigDecimal(rawUnits).divide(divisor, minOf(decimals, 6).coerceAtLeast(2), RoundingMode.DOWN)
        return value.stripTrailingZeros().toPlainString()
    }

    private fun parseTypedParam(typeName: String, rawVal: String): Type<*> {
        return when {
            typeName == "address" -> {
                require(rawVal.startsWith("0x") && rawVal.length == 42) {
                    "Invalid EVM address '$rawVal'"
                }
                Address(rawVal)
            }
            typeName.startsWith("uint") -> {
                val bi = if (rawVal.startsWith("0x")) {
                    BigInteger(rawVal.removePrefix("0x"), 16)
                } else {
                    BigInteger(rawVal)
                }
                require(bi >= BigInteger.ZERO) { "$typeName must be >= 0" }
                Uint256(bi)
            }
            typeName.startsWith("int") -> {
                Int256(BigInteger(rawVal))
            }
            typeName == "bool" -> {
                val parsed = when (rawVal.lowercase(Locale.US)) {
                    "true", "1" -> true
                    "false", "0" -> false
                    else -> throw IllegalArgumentException("Invalid bool '$rawVal'")
                }
                Bool(parsed)
            }
            typeName == "string" -> Utf8String(rawVal)
            typeName == "bytes32" -> {
                val clean = rawVal.removePrefix("0x")
                val rawBytes = Numeric.hexStringToByteArray(clean)
                val out = ByteArray(32)
                System.arraycopy(rawBytes, 0, out, 0, minOf(rawBytes.size, 32))
                Bytes32(out)
            }
            else -> throw IllegalArgumentException(
                "Unsupported ABI param type '$typeName'. Supported: address, uint256, int256, bool, string, bytes32."
            )
        }
    }
}

object UnitAndChecksumTool {
    fun convertUnits(amountInput: String, sourceUnit: Web3Unit): Result<UnitConversionResult> = runCatching {
        val clean = amountInput.trim()
        val amount = clean.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid numeric amount.")
        require(amount >= BigDecimal.ZERO) { "Amount cannot be negative." }

        val weiDecimal = amount.multiply(BigDecimal.TEN.pow(sourceUnit.decimalsFromWei))
        val weiInt = weiDecimal.setScale(0, RoundingMode.DOWN).toBigIntegerExact()
        val gweiVal = BigDecimal(weiInt).divide(BigDecimal.TEN.pow(9), 9, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()
        val ethVal = BigDecimal(weiInt).divide(BigDecimal.TEN.pow(18), 18, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()

        UnitConversionResult(
            wei = weiInt.toString(),
            gwei = gweiVal,
            eth = ethVal
        )
    }

    fun keccak256Text(input: String): String = Hash.sha3String(input)

    fun keccak256Hex(hexInput: String): Result<String> = runCatching {
        val clean = hexInput.trim().removePrefix("0x")
        require(clean.isNotEmpty() && clean.length % 2 == 0 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "Provide an even-length hex byte string."
        }
        val bytes = Numeric.hexStringToByteArray(clean)
        Numeric.toHexString(Hash.sha3(bytes))
    }

    fun toEip55Checksum(rawAddress: String): Result<String> = runCatching {
        val clean = rawAddress.trim()
        val hex = clean.removePrefix("0x")
        require(hex.length == 40 && hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "Address must be 42 characters (0x + 40 hex digits)."
        }
        Keys.toChecksumAddress(clean)
    }

    fun isValidEip55Checksum(address: String): Boolean {
        val checksummed = toEip55Checksum(address).getOrNull() ?: return false
        return address.trim() == checksummed
    }
}

object Eip191SignatureTool {
    fun signMessage(message: String, credentials: Credentials): Result<Eip191RecoveryResult> = runCatching {
        val msgBytes = message.toByteArray(Charsets.UTF_8)
        val sigData = Sign.signPrefixedMessage(msgBytes, credentials.ecKeyPair)
        val sigHex = buildString {
            append("0x")
            append(Numeric.toHexStringNoPrefix(sigData.r).padStart(64, '0'))
            append(Numeric.toHexStringNoPrefix(sigData.s).padStart(64, '0'))
            append(Numeric.toHexStringNoPrefix(sigData.v).padStart(2, '0'))
        }
        val checksumAddr = Keys.toChecksumAddress(credentials.address)
        Eip191RecoveryResult(
            signerAddress = checksumAddr,
            message = message,
            signatureHex = sigHex,
            matchesExpected = true
        )
    }

    fun recoverSignerAddress(
        message: String,
        signatureHex: String,
        expectedAddress: String? = null
    ): Result<Eip191RecoveryResult> = runCatching {
        val cleanSig = signatureHex.trim().removePrefix("0x")
        require(cleanSig.length == 130 && cleanSig.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "EIP-191 signature must be 65 bytes (130 hex chars + optional 0x prefix)."
        }
        val sigBytes = Numeric.hexStringToByteArray(cleanSig)
        val r = sigBytes.copyOfRange(0, 32)
        val s = sigBytes.copyOfRange(32, 64)
        var v = sigBytes[64].toInt() and 0xFF
        if (v < 27) v += 27
        require(v == 27 || v == 28) { "Invalid signature recovery byte v=$v (expected 27 or 28)." }

        val sigData = Sign.SignatureData(v.toByte(), r, s)
        val recoveredKey = Sign.signedPrefixedMessageToKey(message.toByteArray(Charsets.UTF_8), sigData)
        val recoveredAddress = Keys.toChecksumAddress("0x" + Keys.getAddress(recoveredKey))
        val matches = expectedAddress?.trim()?.takeIf { it.isNotEmpty() }?.let {
            it.equals(recoveredAddress, ignoreCase = true)
        }
        Eip191RecoveryResult(
            signerAddress = recoveredAddress,
            message = message,
            signatureHex = "0x$cleanSig",
            matchesExpected = matches
        )
    }
}
