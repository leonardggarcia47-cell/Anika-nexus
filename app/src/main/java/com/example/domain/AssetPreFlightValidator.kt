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
import kotlin.math.roundToInt

/**
 * Advisory metadata inspection outcome for an asset's token valuation fields
 * (`tokenSymbol`, `tokenSupply`, `tokenUnitPriceUSD`).
 *
 * Asset validation is informational and does NOT prohibit Base Mainnet (chain 8453)
 * transactions. Actual EVM ABI encoding invariants, contract address syntax, and
 * wallet signature authorization are enforced separately by [AssetPreFlightValidator.validateContractAbiInvariants].
 */
data class PreFlightValidationResult(
    val isValid: Boolean,
    val errors: List<String>,
    val missingOrInvalidFields: Set<String>,
    val recommendations: List<String> = emptyList(),
    val isAdvisoryOnly: Boolean = true
) {
    /** Semantic alias making clear these diagnostics are advisory warnings, not network prohibitions. */
    val warnings: List<String> get() = errors

    /** 0..100 metadata completeness score across `tokenSymbol`, `tokenSupply`, and `tokenUnitPriceUSD`. */
    val dataQualityScorePercent: Int
        get() {
            val tracked = listOf("tokenSymbol", "tokenSupply", "tokenUnitPriceUSD")
            val presentCount = tracked.count { it !in missingOrInvalidFields }
            return ((presentCount.toDouble() / tracked.size.toDouble()) * 100.0).roundToInt()
        }

    val summaryMessage: String?
        get() = if (isValid) {
            null
        } else {
            "Advisory metadata warning (${missingOrInvalidFields.joinToString(", ")}): " +
                "${errors.joinToString(" ")} Incomplete metadata does not block Base Mainnet transactions."
        }
}

/**
 * Result of preparing ABI-encoded contract calldata for `registerCapitalizedAsset`.
 * Separates mandatory EVM/contract invariants (which must pass to encode a valid tx)
 * from advisory asset metadata warnings (which inform the user without blocking).
 */
data class PreparedContractCall(
    val targetContractAddress: String,
    val chainId: Long,
    val calldata: String,
    val eip681Uri: String,
    val recommendedGasLimit: Long,
    val advisoryWarnings: List<String>,
    val missingMetadataFields: Set<String>
) {
    val hasAdvisoryWarnings: Boolean get() = advisoryWarnings.isNotEmpty()
}

object AssetPreFlightValidator {
    private val SYMBOL_REGEX = Regex("^[A-Za-z0-9_-]{1,16}$")
    private val PLACEHOLDER_SYMBOLS = setOf("N/A", "NA", "NULL", "NONE", "UNDEFINED", "UNKNOWN")
    private val EVM_ADDRESS_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val HEX_ONLY_REGEX = Regex("^[0-9a-fA-F]*$")

    const val DEFAULT_REGISTER_ASSET_GAS_LIMIT = 300_000L

    fun isValidEvmAddress(address: String?): Boolean {
        return address != null && EVM_ADDRESS_REGEX.matches(address.trim())
    }

    /**
     * Checks raw string form inputs and returns **advisory** metadata completeness warnings.
     */
    fun validateRaw(
        title: String,
        tokenSymbol: String?,
        tokenSupplyRaw: String?,
        tokenUnitPriceUsdRaw: String?,
        requireTitle: Boolean = true
    ): PreFlightValidationResult {
        val warnings = mutableListOf<String>()
        val recommendations = mutableListOf<String>()
        val badFields = linkedSetOf<String>()

        if (requireTitle && title.trim().isEmpty()) {
            badFields.add("title")
            warnings.add("Asset title is missing.")
            recommendations.add("Enter a descriptive asset title.")
        }

        validateSymbol(tokenSymbol, warnings, recommendations, badFields)

        val supplyTrimmed = tokenSupplyRaw?.trim().orEmpty()
        if (supplyTrimmed.isEmpty()) {
            badFields.add("tokenSupply")
            warnings.add("tokenSupply is not set.")
            recommendations.add("Add a positive tokenSupply (e.g., 10000) for accurate capitalization reporting.")
        } else {
            val parsedSupply = supplyTrimmed.toDoubleOrNull()
            if (parsedSupply == null || !parsedSupply.isFinite() || parsedSupply <= 0.0) {
                badFields.add("tokenSupply")
                warnings.add("tokenSupply ('$supplyTrimmed') is incomplete or non-positive.")
                recommendations.add("Provide a finite tokenSupply > 0.")
            }
        }

        val priceTrimmed = tokenUnitPriceUsdRaw?.trim().orEmpty()
        if (priceTrimmed.isEmpty()) {
            badFields.add("tokenUnitPriceUSD")
            warnings.add("tokenUnitPriceUSD is not set.")
            recommendations.add("Add a positive USD unit price to compute tokenized value.")
        } else {
            val parsedPrice = priceTrimmed.toDoubleOrNull()
            if (parsedPrice == null || !parsedPrice.isFinite() || parsedPrice <= 0.0) {
                badFields.add("tokenUnitPriceUSD")
                warnings.add("tokenUnitPriceUSD ('$priceTrimmed') is incomplete or non-positive.")
                recommendations.add("Provide a finite tokenUnitPriceUSD > 0.")
            }
        }

        return PreFlightValidationResult(
            isValid = warnings.isEmpty(),
            errors = warnings,
            missingOrInvalidFields = badFields,
            recommendations = recommendations,
            isAdvisoryOnly = true
        )
    }

    /**
     * Checks typed numeric parameters and returns **advisory** metadata completeness warnings.
     */
    fun validateParameters(
        tokenSymbol: String?,
        tokenSupply: Double?,
        tokenUnitPriceUsd: Double?,
        title: String? = null,
        requireTitle: Boolean = false
    ): PreFlightValidationResult {
        val warnings = mutableListOf<String>()
        val recommendations = mutableListOf<String>()
        val badFields = linkedSetOf<String>()

        if (requireTitle && title.isNullOrBlank()) {
            badFields.add("title")
            warnings.add("Asset title is missing.")
            recommendations.add("Provide an asset title for registry indexing.")
        }

        validateSymbol(tokenSymbol, warnings, recommendations, badFields)

        if (tokenSupply == null || !tokenSupply.isFinite() || tokenSupply <= 0.0) {
            badFields.add("tokenSupply")
            warnings.add("tokenSupply ($tokenSupply) is missing or zero.")
            recommendations.add("Set a positive finite tokenSupply (> 0) for full valuation metadata.")
        }

        if (tokenUnitPriceUsd == null || !tokenUnitPriceUsd.isFinite() || tokenUnitPriceUsd <= 0.0) {
            badFields.add("tokenUnitPriceUSD")
            warnings.add("tokenUnitPriceUSD ($tokenUnitPriceUsd) is missing or zero.")
            recommendations.add("Set a positive finite tokenUnitPriceUSD (> 0) for full valuation metadata.")
        }

        return PreFlightValidationResult(
            isValid = warnings.isEmpty(),
            errors = warnings,
            missingOrInvalidFields = badFields,
            recommendations = recommendations,
            isAdvisoryOnly = true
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
     * Enforces **actual** EVM smart-contract / ABI / network invariants required to encode
     * `registerCapitalizedAsset(string,uint256,uint256,bytes32)` on Base Mainnet (8453):
     * - Valid 42-char `0x` target contract address.
     * - Unsigned `uint256` fields cannot be negative, `NaN`, or infinite.
     * - `bytes32` SHA-256 manifest digest must be valid hex (when present).
     *
     * Missing or zero token valuation metadata (`tokenSymbol = ""`, `tokenSupply = 0.0`,
     * `tokenUnitPriceUsd = 0.0`) is **explicitly allowed** by the EVM ABI and returns warnings only.
     */
    fun validateContractAbiInvariants(
        asset: AssetEntity,
        contractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS
    ): Result<Unit> {
        val cleanContract = contractAddress.trim()
        if (!isValidEvmAddress(cleanContract)) {
            return Result.failure(
                IllegalArgumentException(
                    "Invalid Base Mainnet contract address '$cleanContract': expected 42-char 0x hex EVM address."
                )
            )
        }
        if (cleanContract.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException(
                    "Target contract address cannot be the zero address (0x000...000)."
                )
            )
        }
        if (!asset.tokenSupply.isFinite() || asset.tokenSupply < 0.0) {
            return Result.failure(
                IllegalArgumentException(
                    "EVM ABI uint256 invariant failed: tokenSupply (${asset.tokenSupply}) must be finite and >= 0."
                )
            )
        }
        if (!asset.tokenUnitPriceUsd.isFinite() || asset.tokenUnitPriceUsd < 0.0) {
            return Result.failure(
                IllegalArgumentException(
                    "EVM ABI uint256 invariant failed: tokenUnitPriceUSD (${asset.tokenUnitPriceUsd}) must be finite and >= 0."
                )
            )
        }
        val cleanDigest = asset.sha256Digest.trim().removePrefix("0x")
        if (cleanDigest.isNotEmpty() && !HEX_ONLY_REGEX.matches(cleanDigest)) {
            return Result.failure(
                IllegalArgumentException(
                    "EVM ABI bytes32 invariant failed: sha256Digest contains non-hex characters."
                )
            )
        }
        return Result.success(Unit)
    }

    /**
     * Builds EVM ABI-encoded calldata for Garcia Asset Registry contract on Base Mainnet (8453).
     * Enforces actual EVM ABI invariants (valid uint256 >= 0, finite numbers, valid hex digest)
     * while allowing incomplete token metadata (`""` symbol, `0` supply, `0` price) so users
     * remain in control of their own wallet transactions.
     */
    fun buildRegisterAssetCalldata(
        asset: AssetEntity,
        contractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS
    ): Result<String> {
        val invariantCheck = validateContractAbiInvariants(asset, contractAddress)
        if (invariantCheck.isFailure) {
            return Result.failure(invariantCheck.exceptionOrNull()!!)
        }

        return runCatching {
            val cleanSymbol = asset.tokenSymbol.trim().uppercase(Locale.US)
            val supplyScaled = if (asset.tokenSupply == 0.0) {
                BigInteger.ZERO
            } else {
                BigDecimal.valueOf(asset.tokenSupply)
                    .movePointRight(6)
                    .toBigInteger()
                    .coerceAtLeast(BigInteger.ZERO)
            }
            val unitPriceMicroUsd = if (asset.tokenUnitPriceUsd == 0.0) {
                BigInteger.ZERO
            } else {
                BigDecimal.valueOf(asset.tokenUnitPriceUsd)
                    .movePointRight(6)
                    .toBigInteger()
                    .coerceAtLeast(BigInteger.ZERO)
            }

            val cleanDigest = asset.sha256Digest.trim().removePrefix("0x")
            val digestBytes32 = ByteArray(32)
            if (cleanDigest.isNotEmpty()) {
                val evenHex = if (cleanDigest.length % 2 == 1) "0$cleanDigest" else cleanDigest
                val digestBytesRaw = Numeric.hexStringToByteArray(evenHex)
                val copyLen = minOf(digestBytesRaw.size, 32)
                System.arraycopy(digestBytesRaw, 0, digestBytes32, 0, copyLen)
            }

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
        val cleanContract = contractAddress.trim()
        return buildRegisterAssetCalldata(asset, cleanContract).map { calldata ->
            "ethereum:$cleanContract@${AnikaConstants.BASE_CHAIN_ID}?value=0&data=$calldata"
        }
    }

    /**
     * Prepares calldata, EIP-681 URI, gas limit reference, and non-blocking advisory warnings
     * for user inspection prior to wallet signing.
     */
    fun prepareRegisterAssetPayload(
        asset: AssetEntity,
        contractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS
    ): Result<PreparedContractCall> {
        val cleanContract = contractAddress.trim()
        val advisory = validateEntity(asset)
        return buildRegisterAssetCalldata(asset, cleanContract).map { calldata ->
            PreparedContractCall(
                targetContractAddress = cleanContract,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                calldata = calldata,
                eip681Uri = "ethereum:$cleanContract@${AnikaConstants.BASE_CHAIN_ID}?value=0&data=$calldata",
                recommendedGasLimit = DEFAULT_REGISTER_ASSET_GAS_LIMIT,
                advisoryWarnings = advisory.warnings,
                missingMetadataFields = advisory.missingOrInvalidFields
            )
        }
    }

    private fun validateSymbol(
        tokenSymbol: String?,
        warnings: MutableList<String>,
        recommendations: MutableList<String>,
        badFields: MutableSet<String>
    ) {
        val trimmed = tokenSymbol?.trim().orEmpty()
        val upper = trimmed.uppercase(Locale.US)
        if (trimmed.isEmpty()) {
            badFields.add("tokenSymbol")
            warnings.add("tokenSymbol is not set.")
            recommendations.add("Assign a 1–16 character symbol (e.g., GSMC) for portfolio clarity.")
        } else if (upper in PLACEHOLDER_SYMBOLS || !SYMBOL_REGEX.matches(trimmed)) {
            badFields.add("tokenSymbol")
            warnings.add("tokenSymbol ('$trimmed') looks like a placeholder or uses unsupported characters.")
            recommendations.add("Replace with 1–16 alphanumeric, '-' or '_' characters (avoid N/A, NULL, NONE).")
        }
    }
}
