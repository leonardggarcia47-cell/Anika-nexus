package com.example.domain

import com.example.data.local.AssetEntity
import org.web3j.abi.FunctionEncoder
import org.web3j.abi.datatypes.Function
import org.web3j.abi.datatypes.Utf8String
import org.web3j.abi.datatypes.generated.Bytes32
import org.web3j.abi.datatypes.generated.Uint256
import org.web3j.utils.Numeric
import java.math.BigDecimal
import java.math.BigInteger
import java.util.Locale

data class PreFlightValidationResult(
    val isValid: Boolean,
    val errors: List<String>,
    val missingOrInvalidFields: Set<String>
) {
    val summaryMessage: String?
        get() = if (isValid) {
            null
        } else {
            "Pre-flight check blocked smart contract call (${missingOrInvalidFields.joinToString(", ")}): ${errors.joinToString(" ")}"
        }
}

object AssetPreFlightValidator {
    private val SYMBOL_REGEX = Regex("^[A-Za-z0-9_-]{1,16}$")
    private val PLACEHOLDER_SYMBOLS = setOf("N/A", "NA", "NULL", "NONE", "UNDEFINED", "UNKNOWN")

    fun validateRaw(
        title: String,
        tokenSymbol: String?,
        tokenSupplyRaw: String?,
        tokenUnitPriceUsdRaw: String?,
        requireTitle: Boolean = true
    ): PreFlightValidationResult {
        val errors = mutableListOf<String>()
        val badFields = linkedSetOf<String>()

        if (requireTitle && title.trim().isEmpty()) {
            badFields.add("title")
            errors.add("Asset title is missing.")
        }

        validateSymbol(tokenSymbol, errors, badFields)

        val supplyTrimmed = tokenSupplyRaw?.trim().orEmpty()
        if (supplyTrimmed.isEmpty()) {
            badFields.add("tokenSupply")
            errors.add("tokenSupply is required before calling the smart contract.")
        } else {
            val parsedSupply = supplyTrimmed.toDoubleOrNull()
            if (parsedSupply == null || !parsedSupply.isFinite() || parsedSupply <= 0.0) {
                badFields.add("tokenSupply")
                errors.add("tokenSupply ('$supplyTrimmed') is invalid: must be a finite number > 0.")
            }
        }

        val priceTrimmed = tokenUnitPriceUsdRaw?.trim().orEmpty()
        if (priceTrimmed.isEmpty()) {
            badFields.add("tokenUnitPriceUSD")
            errors.add("tokenUnitPriceUSD is required before calling the smart contract.")
        } else {
            val parsedPrice = priceTrimmed.toDoubleOrNull()
            if (parsedPrice == null || !parsedPrice.isFinite() || parsedPrice <= 0.0) {
                badFields.add("tokenUnitPriceUSD")
                errors.add("tokenUnitPriceUSD ('$priceTrimmed') is invalid: must be a finite USD price > 0.")
            }
        }

        return PreFlightValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            missingOrInvalidFields = badFields
        )
    }

    fun validateParameters(
        tokenSymbol: String?,
        tokenSupply: Double?,
        tokenUnitPriceUsd: Double?,
        title: String? = null,
        requireTitle: Boolean = false
    ): PreFlightValidationResult {
        val errors = mutableListOf<String>()
        val badFields = linkedSetOf<String>()

        if (requireTitle && title.isNullOrBlank()) {
            badFields.add("title")
            errors.add("Asset title is missing.")
        }

        validateSymbol(tokenSymbol, errors, badFields)

        if (tokenSupply == null || !tokenSupply.isFinite() || tokenSupply <= 0.0) {
            badFields.add("tokenSupply")
            errors.add("tokenSupply ($tokenSupply) is missing or invalid: must be > 0.")
        }

        if (tokenUnitPriceUsd == null || !tokenUnitPriceUsd.isFinite() || tokenUnitPriceUsd <= 0.0) {
            badFields.add("tokenUnitPriceUSD")
            errors.add("tokenUnitPriceUSD ($tokenUnitPriceUsd) is missing or invalid: must be > 0.")
        }

        return PreFlightValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            missingOrInvalidFields = badFields
        )
    }

    fun validateEntity(asset: AssetEntity): PreFlightValidationResult {
        return validateParameters(
            tokenSymbol = asset.tokenSymbol,
            tokenSupply = asset.tokenSupply,
            tokenUnitPriceUsd = asset.tokenUnitPriceUsd,
            title = asset.title,
            requireTitle = true
        )
    }

    /**
     * Builds EVM ABI-encoded calldata for Garcia Asset Registry contract on Base Mainnet (8453).
     * Enforces pre-flight validation of tokenSymbol, tokenSupply, and tokenUnitPriceUSD before encoding.
     */
    fun buildRegisterAssetCalldata(asset: AssetEntity): Result<String> {
        val validation = validateEntity(asset)
        if (!validation.isValid) {
            return Result.failure(
                IllegalArgumentException(
                    validation.summaryMessage
                        ?: "Pre-flight validation failed for asset '${asset.title}'."
                )
            )
        }

        return runCatching {
            val cleanSymbol = asset.tokenSymbol.trim().uppercase(Locale.US)
            val supplyScaled = BigDecimal.valueOf(asset.tokenSupply)
                .movePointRight(6)
                .toBigInteger()
                .coerceAtLeast(BigInteger.ONE)
            val unitPriceMicroUsd = BigDecimal.valueOf(asset.tokenUnitPriceUsd)
                .movePointRight(6)
                .toBigInteger()
                .coerceAtLeast(BigInteger.ONE)

            val digestBytesRaw = Numeric.hexStringToByteArray(asset.sha256Digest.removePrefix("0x"))
            val digestBytes32 = ByteArray(32)
            val copyLen = minOf(digestBytesRaw.size, 32)
            System.arraycopy(digestBytesRaw, 0, digestBytes32, 0, copyLen)

            val fn = Function(
                "registerCapitalizedAsset",
                listOf(
                    Utf8String(cleanSymbol),
                    Uint256(supplyScaled),
                    Uint256(unitPriceMicroUsd),
                    Bytes32(digestBytes32)
                ),
                emptyList()
            )
            FunctionEncoder.encode(fn)
        }
    }

    fun buildRegisterAssetEip681Uri(
        asset: AssetEntity,
        contractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS
    ): Result<String> {
        return buildRegisterAssetCalldata(asset).map { calldata ->
            "ethereum:$contractAddress@${AnikaConstants.BASE_CHAIN_ID}?value=0&data=$calldata"
        }
    }

    private fun validateSymbol(
        tokenSymbol: String?,
        errors: MutableList<String>,
        badFields: MutableSet<String>
    ) {
        val trimmed = tokenSymbol?.trim().orEmpty()
        val upper = trimmed.uppercase(Locale.US)
        if (trimmed.isEmpty()) {
            badFields.add("tokenSymbol")
            errors.add("tokenSymbol is required before calling the smart contract.")
        } else if (upper in PLACEHOLDER_SYMBOLS || !SYMBOL_REGEX.matches(trimmed)) {
            badFields.add("tokenSymbol")
            errors.add("tokenSymbol ('$trimmed') is invalid: use 1-16 alphanumeric, '-' or '_' characters.")
        }
    }
}
