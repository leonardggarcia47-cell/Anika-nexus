package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.web3j.crypto.Hash
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.ceil

// ==================== DATA MODELS ====================

enum class PowerToolKind(val id: String, val label: String) {
    TOKEN_BUDGET("token_budget", "Token Estimator"),
    MERKLE_PROOF("merkle_proof", "Merkle Proof"),
    JSON_INSPECTOR("json_inspector", "JSON & Diff"),
    JWT_INSPECTOR("jwt_inspector", "JWT Safety"),
    REGEX_TESTER("regex_tester", "Regex & ReDoS"),
    CALLDATA_DECODER("calldata_decoder", "Calldata Decoder")
}

data class ContextWindowFit(
    val label: String,
    val windowTokens: Int,
    val usagePercent: Double,
    val fitsWithOutputReserve: Boolean
)

data class PromptTokenEstimate(
    val characterCount: Int,
    val utf8ByteCount: Int,
    val wordCount: Int,
    val lineCount: Int,
    val estimatedTokens: Int,
    val codeDensityPercent: Int,
    val suggestedRagChunks: Int,
    val hasPotentialSecret: Boolean,
    val warnings: List<String>,
    val windowFits: List<ContextWindowFit>
)

enum class MerkleHashAlgorithm(val label: String) {
    KECCAK_256("Keccak-256 (Solidity OZ)"),
    SHA_256("SHA-256 (IP Drive)")
}

data class MerkleProofBundle(
    val algorithm: MerkleHashAlgorithm,
    val leafCount: Int,
    val targetIndex: Int,
    val targetRawLeaf: String,
    val targetLeafHash: String,
    val merkleRoot: String,
    val proofSiblings: List<String>,
    val selfVerified: Boolean
)

data class JsonDiffEntry(
    val path: String,
    val kind: String, // ADDED | REMOVED | CHANGED
    val beforeValue: String?,
    val afterValue: String?
)

data class JsonToolResult(
    val prettyJson: String,
    val minifiedJson: String,
    val canonicalSha256: String,
    val topLevelType: String,
    val keyOrElementCount: Int,
    val queryPath: String,
    val queryMatch: String?,
    val diffEntries: List<JsonDiffEntry>
)

data class JwtSafetyReport(
    val algorithm: String,
    val tokenType: String,
    val headerPretty: String,
    val payloadPretty: String,
    val subject: String?,
    val issuer: String?,
    val audience: String?,
    val issuedAtEpochSec: Long?,
    val expiresAtEpochSec: Long?,
    val notBeforeEpochSec: Long?,
    val isExpired: Boolean,
    val isNotYetValid: Boolean,
    val secondsRemaining: Long?,
    val signaturePreviewMasked: String,
    val riskSeverity: SocSeverity,
    val findings: List<String>
)

data class RegexMatchSpan(
    val index: Int,
    val start: Int,
    val endExclusive: Int,
    val matchedText: String,
    val groups: List<String>
)

data class RegexTestReport(
    val pattern: String,
    val matchCount: Int,
    val matches: List<RegexMatchSpan>,
    val redosSeverity: SocSeverity,
    val redosWarnings: List<String>
)

data class DecodedAbiWord(
    val wordIndex: Int,
    val rawHex: String,
    val asAddressCandidate: String?,
    val asUint256: String,
    val isMaxUint256: Boolean
)

data class CalldataDecodeReport(
    val selector: String,
    val matchedSignature: String?,
    val functionName: String,
    val category: String,
    val totalByteLength: Int,
    val words: List<DecodedAbiWord>,
    val riskSeverity: SocSeverity,
    val riskSummary: String,
    val warnings: List<String>
)

/**
 * Pure-JVM deterministic developer, IP, security, AI, and Base Mainnet utility suite.
 * Zero network side effects, zero mocked data, shared across the Tool Center UI
 * and the Gemini + Meta Muse v3.0.0 tool-calling registry.
 */
object NexusPowerToolsEngine {

    private val moshi: Moshi = Moshi.Builder().build()
    private val anyAdapter = moshi.adapter(Any::class.java)
    private val prettyAnyAdapter = moshi.adapter(Any::class.java).indent("  ")
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val MAX_UINT256 = BigInteger.ONE.shiftLeft(256).subtract(BigInteger.ONE)
    private val HIGH_APPROVAL_THRESHOLD = BigInteger.ONE.shiftLeft(200)

    private val SECRET_SNIFFERS = listOf(
        Regex("AIza[0-9A-Za-z\\-_]{35}"),
        Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("anika_tk_[A-Za-z0-9_\\-]{16,}"),
        Regex("(?i)(?:sk-[A-Za-z0-9]{20,}|ghp_[A-Za-z0-9]{20,})"),
        Regex("(?i)(?:private[_-]?key|seed[_-]?phrase|mnemonic)\\s*[:=]\\s*['\"][^'\"]{12,}['\"]")
    )

    private data class KnownSelectorSpec(
        val signature: String,
        val category: String,
        val baseRisk: SocSeverity,
        val note: String
    )

    private val KNOWN_SIGNATURES = listOf(
        KnownSelectorSpec("transfer(address,uint256)", "ERC-20", SocSeverity.MEDIUM, "Moves ERC-20 tokens to recipient."),
        KnownSelectorSpec("transferFrom(address,address,uint256)", "ERC-20 / ERC-721", SocSeverity.MEDIUM, "Transfers token using existing allowance."),
        KnownSelectorSpec("approve(address,uint256)", "ERC-20 / ERC-721", SocSeverity.MEDIUM, "Grants token spending allowance; verify amount is not MAX_UINT256."),
        KnownSelectorSpec("increaseAllowance(address,uint256)", "ERC-20", SocSeverity.MEDIUM, "Increases ERC-20 allowance."),
        KnownSelectorSpec("decreaseAllowance(address,uint256)", "ERC-20", SocSeverity.LOW, "Reduces ERC-20 allowance."),
        KnownSelectorSpec("permit(address,address,uint256,uint256,uint8,bytes32,bytes32)", "ERC-2612", SocSeverity.HIGH, "Gasless EIP-2612 token spending approval."),
        KnownSelectorSpec("balanceOf(address)", "ERC-20 / ERC-721", SocSeverity.INFO, "Read-only balance query."),
        KnownSelectorSpec("allowance(address,address)", "ERC-20", SocSeverity.INFO, "Read-only allowance query."),
        KnownSelectorSpec("totalSupply()", "ERC-20", SocSeverity.INFO, "Read-only total supply query."),
        KnownSelectorSpec("decimals()", "ERC-20", SocSeverity.INFO, "Read-only token decimals query."),
        KnownSelectorSpec("symbol()", "ERC-20 / ERC-721", SocSeverity.INFO, "Read-only token symbol query."),
        KnownSelectorSpec("name()", "ERC-20 / ERC-721", SocSeverity.INFO, "Read-only contract name query."),
        KnownSelectorSpec("ownerOf(uint256)", "ERC-721", SocSeverity.INFO, "Read-only NFT owner lookup."),
        KnownSelectorSpec("tokenURI(uint256)", "ERC-721", SocSeverity.INFO, "Read-only NFT metadata URI query."),
        KnownSelectorSpec("safeTransferFrom(address,address,uint256)", "ERC-721", SocSeverity.MEDIUM, "Transfers an NFT to recipient."),
        KnownSelectorSpec("safeTransferFrom(address,address,uint256,bytes)", "ERC-721", SocSeverity.MEDIUM, "Transfers an NFT with hook data."),
        KnownSelectorSpec("safeTransferFrom(address,address,uint256,uint256,bytes)", "ERC-1155", SocSeverity.MEDIUM, "Transfers ERC-1155 semi-fungible token balance."),
        KnownSelectorSpec("safeBatchTransferFrom(address,address,uint256[],uint256[],bytes)", "ERC-1155", SocSeverity.HIGH, "Batch-transfers multiple ERC-1155 token IDs."),
        KnownSelectorSpec("setApprovalForAll(address,bool)", "ERC-721 / ERC-1155", SocSeverity.HIGH, "Operator approval over ALL NFTs in the collection."),
        KnownSelectorSpec("royaltyInfo(uint256,uint256)", "ERC-2981", SocSeverity.INFO, "Read-only NFT royalty calculation."),
        KnownSelectorSpec("mint(address,uint256)", "Minting", SocSeverity.MEDIUM, "Mints tokens or NFT to destination address."),
        KnownSelectorSpec("burn(uint256)", "Supply", SocSeverity.HIGH, "Permanently destroys token balance or NFT."),
        KnownSelectorSpec("owner()", "Ownable", SocSeverity.INFO, "Read-only contract owner lookup."),
        KnownSelectorSpec("transferOwnership(address)", "Ownable", SocSeverity.CRITICAL, "Transfers full admin ownership of contract."),
        KnownSelectorSpec("renounceOwnership()", "Ownable", SocSeverity.CRITICAL, "Permanently removes contract owner."),
        KnownSelectorSpec("grantRole(bytes32,address)", "AccessControl", SocSeverity.CRITICAL, "Grants privileged AccessControl role."),
        KnownSelectorSpec("revokeRole(bytes32,address)", "AccessControl", SocSeverity.HIGH, "Revokes privileged AccessControl role."),
        KnownSelectorSpec("pause()", "Pausable", SocSeverity.HIGH, "Pauses contract state transitions."),
        KnownSelectorSpec("unpause()", "Pausable", SocSeverity.HIGH, "Resumes contract state transitions."),
        KnownSelectorSpec("upgradeTo(address)", "UUPS Proxy", SocSeverity.CRITICAL, "Replaces proxy implementation bytecode."),
        KnownSelectorSpec("upgradeToAndCall(address,bytes)", "UUPS Proxy", SocSeverity.CRITICAL, "Upgrades proxy implementation and executes initializer."),
        KnownSelectorSpec("multicall(bytes[])", "Multicall", SocSeverity.HIGH, "Batches multiple sub-calls in one transaction; inspect inner payloads."),
        KnownSelectorSpec("deposit()", "WETH", SocSeverity.LOW, "Wraps native ETH into WETH."),
        KnownSelectorSpec("withdraw(uint256)", "WETH / Vault", SocSeverity.MEDIUM, "Withdraws ETH or vault assets.")
    )

    private val SELECTOR_MAP: Map<String, KnownSelectorSpec> by lazy {
        KNOWN_SIGNATURES.associateBy { spec ->
            Hash.sha3String(spec.signature).lowercase(Locale.US).take(10)
        }
    }

    // ==================== 1. PROMPT TOKEN & CONTEXT BUDGET ESTIMATOR ====================

    fun estimatePromptTokens(rawText: String, outputReserveTokens: Int = 2048): PromptTokenEstimate {
        val cleanReserve = outputReserveTokens.coerceIn(0, 65_536)
        val chars = rawText.length
        val utf8Bytes = rawText.toByteArray(Charsets.UTF_8).size
        val trimmed = rawText.trim()
        val words = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
        val lines = if (rawText.isEmpty()) 0 else rawText.replace("\r\n", "\n").split("\n").size

        val symbolChars = rawText.count { ch ->
            !ch.isLetterOrDigit() && !ch.isWhitespace()
        }
        val nonAsciiExtra = (utf8Bytes - chars).coerceAtLeast(0)
        val codeDensity = if (chars == 0) 0 else ((symbolChars * 100.0) / chars).toInt().coerceIn(0, 100)

        // Blend char-based (~4 chars/token prose, denser for symbols/JSON) and word-based (~1.33x)
        val estimated = if (trimmed.isEmpty()) {
            0
        } else {
            val charModel = ceil((chars + symbolChars * 1.15 + nonAsciiExtra * 0.75) / 4.0).toInt()
            val wordModel = ceil(words * 1.32 + symbolChars * 0.35).toInt()
            maxOf(1, ((charModel * 0.6) + (wordModel * 0.4)).toInt())
        }

        val chunkSize = 340
        val chunkStep = 290
        val suggestedChunks = when {
            trimmed.isEmpty() -> 0
            trimmed.length <= chunkSize -> 1
            else -> 1 + ceil((trimmed.length - chunkSize).toDouble() / chunkStep).toInt()
        }

        val hasSecret = SECRET_SNIFFERS.any { it.containsMatchIn(rawText) }
        val warnings = mutableListOf<String>()
        if (hasSecret) {
            warnings.add("Possible secret/API key or private key pattern detected. Redact before sending to any cloud model.")
        }
        if (codeDensity >= 18) {
            warnings.add("High code/JSON density ($codeDensity% symbols) increases tokenization overhead vs plain prose.")
        }
        if (estimated > 100_000) {
            warnings.add("Large prompt (~$estimated tokens). Consider RAG chunk retrieval instead of pasting full corpus.")
        }

        val windows = listOf(
            "Gemini 4 / 3.5 (1M)" to 1_048_576,
            "Standard 128K" to 128_000,
            "Compact 32K" to 32_768,
            "Small 8K" to 8_192
        ).map { (label, cap) ->
            val pct = kotlin.math.round((estimated * 100.0 / cap) * 100.0) / 100.0
            ContextWindowFit(
                label = label,
                windowTokens = cap,
                usagePercent = pct,
                fitsWithOutputReserve = (estimated + cleanReserve) <= cap
            )
        }

        return PromptTokenEstimate(
            characterCount = chars,
            utf8ByteCount = utf8Bytes,
            wordCount = words,
            lineCount = lines,
            estimatedTokens = estimated,
            codeDensityPercent = codeDensity,
            suggestedRagChunks = suggestedChunks,
            hasPotentialSecret = hasSecret,
            warnings = warnings,
            windowFits = windows
        )
    }

    // ==================== 2. MERKLE TREE IP CATALOG PROOF BUILDER ====================

    fun buildMerkleProof(
        rawLeaves: List<String>,
        targetIndex: Int,
        algorithm: MerkleHashAlgorithm = MerkleHashAlgorithm.KECCAK_256
    ): Result<MerkleProofBundle> {
        val leaves = rawLeaves.map { it.trim() }.filter { it.isNotEmpty() }
        if (leaves.isEmpty()) {
            return Result.failure(IllegalArgumentException("Provide at least 1 non-empty leaf (one per line)."))
        }
        if (leaves.size > 1024) {
            return Result.failure(IllegalArgumentException("Maximum 1,024 leaves supported per proof build."))
        }
        val idx = targetIndex.coerceIn(0, leaves.lastIndex)

        var level = leaves.map { leaf -> hashBytes(leaf.toByteArray(Charsets.UTF_8), algorithm) }
        val targetLeafHash = toHex0x(level[idx])
        val proof = mutableListOf<String>()
        var cursor = idx

        while (level.size > 1) {
            val next = mutableListOf<ByteArray>()
            var i = 0
            while (i < level.size) {
                val left = level[i]
                val right = if (i + 1 < level.size) level[i + 1] else level[i]
                if (i == cursor || i + 1 == cursor) {
                    val sibling = if (cursor % 2 == 0) right else left
                    proof.add(toHex0x(sibling))
                }
                next.add(hashSortedPair(left, right, algorithm))
                i += 2
            }
            cursor /= 2
            level = next
        }

        val rootHex = toHex0x(level.first())
        val verified = verifyMerkleProof(
            leafHashHex = targetLeafHash,
            proofSiblingsHex = proof,
            expectedRootHex = rootHex,
            algorithm = algorithm
        )

        return Result.success(
            MerkleProofBundle(
                algorithm = algorithm,
                leafCount = leaves.size,
                targetIndex = idx,
                targetRawLeaf = leaves[idx],
                targetLeafHash = targetLeafHash,
                merkleRoot = rootHex,
                proofSiblings = proof,
                selfVerified = verified
            )
        )
    }

    /**
     * Independent OpenZeppelin-compatible sorted-pair Merkle proof verification.
     */
    fun verifyMerkleProof(
        leafHashHex: String,
        proofSiblingsHex: List<String>,
        expectedRootHex: String,
        algorithm: MerkleHashAlgorithm = MerkleHashAlgorithm.KECCAK_256
    ): Boolean {
        val leafBytes = decodeHexBytes(leafHashHex) ?: return false
        val rootBytes = decodeHexBytes(expectedRootHex) ?: return false
        if (leafBytes.size != 32 || rootBytes.size != 32) return false
        var computed = leafBytes
        for (sibHex in proofSiblingsHex) {
            val sib = decodeHexBytes(sibHex) ?: return false
            if (sib.size != 32) return false
            computed = hashSortedPair(computed, sib, algorithm)
        }
        return computed.contentEquals(rootBytes)
    }

    private fun hashSortedPair(a: ByteArray, b: ByteArray, algorithm: MerkleHashAlgorithm): ByteArray {
        val (first, second) = if (compareUnsignedBytes(a, b) <= 0) a to b else b to a
        val combined = ByteArray(first.size + second.size)
        System.arraycopy(first, 0, combined, 0, first.size)
        System.arraycopy(second, 0, combined, first.size, second.size)
        return hashBytes(combined, algorithm)
    }

    private fun compareUnsignedBytes(a: ByteArray, b: ByteArray): Int {
        val len = minOf(a.size, b.size)
        for (i in 0 until len) {
            val ua = a[i].toInt() and 0xFF
            val ub = b[i].toInt() and 0xFF
            if (ua != ub) return ua - ub
        }
        return a.size - b.size
    }

    private fun hashBytes(input: ByteArray, algorithm: MerkleHashAlgorithm): ByteArray = when (algorithm) {
        MerkleHashAlgorithm.KECCAK_256 -> Hash.sha3(input)
        MerkleHashAlgorithm.SHA_256 -> MessageDigest.getInstance("SHA-256").digest(input)
    }

    // ==================== 3. JSON FORMATTER, PATH QUERY & STRUCTURAL DIFF ====================

    fun inspectAndDiffJson(
        rawJson: String,
        queryPath: String = "$",
        compareJson: String? = null
    ): Result<JsonToolResult> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("JSON input is empty."))
        val parsed = runCatching { anyAdapter.fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed JSON syntax."))

        val canonical = canonicalizeJsonValue(parsed)
        val canonicalMinified = anyAdapter.toJson(canonical)
        val pretty = prettyAnyAdapter.toJson(canonical)
        val sha = sha256Hex(canonicalMinified)

        val (topType, count) = when (canonical) {
            is Map<*, *> -> "object" to canonical.size
            is List<*> -> "array" to canonical.size
            is String -> "string" to canonical.length
            is Number -> "number" to 1
            is Boolean -> "boolean" to 1
            else -> "null" to 0
        }

        val cleanPath = queryPath.trim().ifBlank { "$" }
        val queryResult = resolveJsonPath(canonical, cleanPath)?.let { matched ->
            when (matched) {
                is String -> matched
                is Number -> formatJsonNumber(matched)
                is Boolean -> matched.toString()
                else -> anyAdapter.toJson(matched)
            }
        }

        val diffs = mutableListOf<JsonDiffEntry>()
        val rightTrim = compareJson?.trim().orEmpty()
        if (rightTrim.isNotEmpty()) {
            val parsedRight = runCatching { anyAdapter.fromJson(rightTrim) }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("Comparison JSON is malformed."))
            computeJsonDiff("$", canonical, canonicalizeJsonValue(parsedRight), diffs)
        }

        return Result.success(
            JsonToolResult(
                prettyJson = pretty,
                minifiedJson = canonicalMinified,
                canonicalSha256 = sha,
                topLevelType = topType,
                keyOrElementCount = count,
                queryPath = cleanPath,
                queryMatch = queryResult,
                diffEntries = diffs
            )
        )
    }

    private fun canonicalizeJsonValue(value: Any?): Any? = when (value) {
        is Map<*, *> -> {
            val sorted = linkedMapOf<String, Any?>()
            value.entries
                .map { it.key.toString() to canonicalizeJsonValue(it.value) }
                .sortedBy { it.first }
                .forEach { (k, v) -> sorted[k] = v }
            sorted
        }
        is List<*> -> value.map { canonicalizeJsonValue(it) }
        else -> value
    }

    private fun resolveJsonPath(root: Any?, path: String): Any? {
        val clean = path.trim().removePrefix("$").removePrefix(".")
        if (clean.isEmpty()) return root
        val tokenRegex = Regex("([^.\\[\\]]+)|\\[(\\d+)]")
        var current: Any? = root
        for (match in tokenRegex.findAll(clean)) {
            val key = match.groups[1]?.value
            val idxStr = match.groups[2]?.value
            current = when {
                key != null && current is Map<*, *> -> current[key]
                idxStr != null && current is List<*> -> current.getOrNull(idxStr.toInt())
                else -> return null
            }
        }
        return current
    }

    private fun computeJsonDiff(path: String, left: Any?, right: Any?, out: MutableList<JsonDiffEntry>) {
        if (out.size >= 100) return
        when {
            left is Map<*, *> && right is Map<*, *> -> {
                val keys = (left.keys.map { it.toString() } + right.keys.map { it.toString() }).toSortedSet()
                for (k in keys) {
                    val hasL = left.containsKey(k)
                    val hasR = right.containsKey(k)
                    val childPath = "$path.$k"
                    when {
                        !hasL && hasR -> out.add(JsonDiffEntry(childPath, "ADDED", null, renderShortJson(right[k])))
                        hasL && !hasR -> out.add(JsonDiffEntry(childPath, "REMOVED", renderShortJson(left[k]), null))
                        else -> computeJsonDiff(childPath, left[k], right[k], out)
                    }
                }
            }
            left is List<*> && right is List<*> -> {
                val max = maxOf(left.size, right.size)
                for (i in 0 until max) {
                    val childPath = "$path[$i]"
                    when {
                        i >= left.size -> out.add(JsonDiffEntry(childPath, "ADDED", null, renderShortJson(right[i])))
                        i >= right.size -> out.add(JsonDiffEntry(childPath, "REMOVED", renderShortJson(left[i]), null))
                        else -> computeJsonDiff(childPath, left[i], right[i], out)
                    }
                }
            }
            left != right -> {
                out.add(JsonDiffEntry(path, "CHANGED", renderShortJson(left), renderShortJson(right)))
            }
        }
    }

    private fun renderShortJson(v: Any?): String = when (v) {
        null -> "null"
        is Number -> formatJsonNumber(v)
        is String -> "\"$v\""
        is Boolean -> v.toString()
        else -> anyAdapter.toJson(v).take(80)
    }

    private fun formatJsonNumber(n: Number): String {
        val d = n.toDouble()
        return if (d % 1.0 == 0.0 && d in -9.0e15..9.0e15) d.toLong().toString() else d.toString()
    }

    // ==================== 4. JWT & API TOKEN SAFETY INSPECTOR ====================

    fun inspectJwtToken(rawToken: String, nowEpochSec: Long = System.currentTimeMillis() / 1000L): Result<JwtSafetyReport> {
        val trimmed = rawToken.trim().removePrefix("Bearer ").trim()
        val parts = trimmed.split('.')
        if (parts.size != 3) {
            return Result.failure(IllegalArgumentException("Expected a 3-segment JWT (header.payload.signature)."))
        }
        val headerJson = decodeBase64UrlUtf8(parts[0])
            ?: return Result.failure(IllegalArgumentException("Invalid Base64URL encoding in JWT header."))
        val payloadJson = decodeBase64UrlUtf8(parts[1])
            ?: return Result.failure(IllegalArgumentException("Invalid Base64URL encoding in JWT payload."))

        val headerMap = runCatching { mapAdapter.fromJson(headerJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("JWT header is not a valid JSON object."))
        val payloadMap = runCatching { mapAdapter.fromJson(payloadJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("JWT payload is not a valid JSON object."))

        val alg = headerMap["alg"]?.toString()?.trim().orEmpty().ifBlank { "missing" }
        val typ = headerMap["typ"]?.toString()?.trim().orEmpty().ifBlank { "JWT" }
        val sub = payloadMap["sub"]?.toString()
        val iss = payloadMap["iss"]?.toString()
        val aud = payloadMap["aud"]?.toString()
        val iat = (payloadMap["iat"] as? Number)?.toLong()
        val exp = (payloadMap["exp"] as? Number)?.toLong()
        val nbf = (payloadMap["nbf"] as? Number)?.toLong()

        val findings = mutableListOf<String>()
        var severity = SocSeverity.INFO

        fun bump(target: SocSeverity) {
            if (severityRank(target) > severityRank(severity)) severity = target
        }

        if (alg.equals("none", ignoreCase = true) || alg == "missing") {
            bump(SocSeverity.CRITICAL)
            findings.add("CRITICAL: Unsigned token (alg=$alg). Never accept alg:none tokens in backend authentication.")
        } else if (parts[2].isBlank()) {
            bump(SocSeverity.CRITICAL)
            findings.add("CRITICAL: Empty JWT signature segment.")
        } else if (alg.startsWith("HS", ignoreCase = true)) {
            bump(SocSeverity.LOW)
            findings.add("Symmetric HMAC algorithm ($alg): ensure strong shared secret (>=256-bit) and enforce algorithm pinning server-side.")
        }

        if (headerMap.containsKey("jwk") || headerMap.containsKey("jku") || headerMap.containsKey("x5u")) {
            bump(SocSeverity.HIGH)
            findings.add("HIGH: Embedded key/URL header (jwk/jku/x5u) present — verify server ignores attacker-controlled keys.")
        }

        val isExpired = exp != null && nowEpochSec >= exp
        val isNotYetValid = nbf != null && nowEpochSec < nbf
        val remaining = exp?.let { it - nowEpochSec }

        if (exp == null) {
            bump(SocSeverity.HIGH)
            findings.add("HIGH: Missing 'exp' (expiration) claim — token never expires automatically.")
        } else if (isExpired) {
            bump(SocSeverity.MEDIUM)
            findings.add("Token expired ${nowEpochSec - exp}s ago.")
        } else if (remaining != null && remaining > 86_400L * 30L) {
            bump(SocSeverity.MEDIUM)
            findings.add("Long-lived access token (>30 days remaining). Prefer short TTL + rotation.")
        }

        if (isNotYetValid && nbf != null) {
            bump(SocSeverity.LOW)
            findings.add("Token not valid for another ${nbf - nowEpochSec}s (nbf claim).")
        }

        val sensitiveKeys = setOf("password", "secret", "privatekey", "private_key", "seed", "mnemonic", "apikey", "api_key", "ssn", "creditcard")
        payloadMap.keys.filter { it.lowercase(Locale.US) in sensitiveKeys }.forEach { leaked ->
            bump(SocSeverity.CRITICAL)
            findings.add("CRITICAL: Sensitive claim '$leaked' exposed in Base64URL payload (JWT payloads are readable by anyone, not encrypted).")
        }

        findings.add("Note: Local offline structural inspection only — cryptographic signature verification was NOT performed.")

        val sigMasked = if (parts[2].length <= 8) "[masked]" else "${parts[2].take(4)}…[masked:${parts[2].length}ch]"

        return Result.success(
            JwtSafetyReport(
                algorithm = alg,
                tokenType = typ,
                headerPretty = prettyAnyAdapter.toJson(canonicalizeJsonValue(headerMap)),
                payloadPretty = prettyAnyAdapter.toJson(canonicalizeJsonValue(payloadMap)),
                subject = sub,
                issuer = iss,
                audience = aud,
                issuedAtEpochSec = iat,
                expiresAtEpochSec = exp,
                notBeforeEpochSec = nbf,
                isExpired = isExpired,
                isNotYetValid = isNotYetValid,
                secondsRemaining = remaining,
                signaturePreviewMasked = sigMasked,
                riskSeverity = severity,
                findings = findings
            )
        )
    }

    private fun severityRank(sev: SocSeverity): Int = when (sev) {
        SocSeverity.CRITICAL -> 4
        SocSeverity.HIGH -> 3
        SocSeverity.MEDIUM -> 2
        SocSeverity.LOW -> 1
        SocSeverity.INFO -> 0
    }

    private fun decodeBase64UrlUtf8(segment: String): String? {
        if (segment.isEmpty()) return null
        val clean = segment.trimEnd('=')
        val out = java.io.ByteArrayOutputStream((clean.length * 3) / 4 + 1)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val v = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or v
            bitsLeft += 6
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.write((buffer ushr bitsLeft) and 0xFF)
            }
        }
        return runCatching { out.toString(Charsets.UTF_8.name()) }.getOrNull()
    }

    // ==================== 5. REGEX LIVE TESTER & ReDoS GUARD ====================

    fun testRegexPattern(
        pattern: String,
        sampleText: String,
        ignoreCase: Boolean = false,
        multiline: Boolean = false,
        dotMatchesAll: Boolean = false
    ): Result<RegexTestReport> {
        if (pattern.isEmpty()) return Result.failure(IllegalArgumentException("Regex pattern must not be empty."))
        if (pattern.length > 500) return Result.failure(IllegalArgumentException("Regex pattern exceeds 500-character safety cap."))
        if (sampleText.length > 25_000) return Result.failure(IllegalArgumentException("Sample text exceeds 25,000-character safety cap."))

        val redosWarnings = mutableListOf<String>()
        var redosSeverity = SocSeverity.INFO

        // Nested quantifiers e.g. (a+)+, (a*)*, ([a-z]+)+, (.*x){2,}
        if (Regex("\\([^()]*[+*][^()]*\\)[+*]|\\([^()]*[+*][^()]*\\)\\{\\d+,").containsMatchIn(pattern)) {
            redosSeverity = SocSeverity.HIGH
            redosWarnings.add("HIGH ReDoS risk: nested quantifier inside repeated group can cause exponential backtracking.")
        }
        // Adjacent greedy wildcards e.g. .*.*
        if (Regex("\\.\\*[^?]*\\.\\*|\\.\\+[^?]*\\.\\+").containsMatchIn(pattern)) {
            if (severityRank(SocSeverity.MEDIUM) > severityRank(redosSeverity)) redosSeverity = SocSeverity.MEDIUM
            redosWarnings.add("MEDIUM ReDoS risk: multiple unbounded wildcards (.* / .+) in same pattern.")
        }
        // Duplicate alternation inside quantified group e.g. (a|a)+
        if (Regex("\\(([^|()]+)\\|\\1\\)[+*]").containsMatchIn(pattern)) {
            redosSeverity = SocSeverity.HIGH
            redosWarnings.add("HIGH ReDoS risk: identical overlapping alternation branches inside quantified group.")
        }
        // Backreference inside quantifier
        if (Regex("\\\\[1-9][+*]").containsMatchIn(pattern)) {
            if (severityRank(SocSeverity.MEDIUM) > severityRank(redosSeverity)) redosSeverity = SocSeverity.MEDIUM
            redosWarnings.add("MEDIUM ReDoS risk: quantified backreference (\\1+ / \\1*).")
        }

        val options = mutableSetOf<RegexOption>()
        if (ignoreCase) options.add(RegexOption.IGNORE_CASE)
        if (multiline) options.add(RegexOption.MULTILINE)
        if (dotMatchesAll) options.add(RegexOption.DOT_MATCHES_ALL)

        val compiled = runCatching { Regex(pattern, options) }.getOrElse { err ->
            return Result.failure(IllegalArgumentException("Invalid regex syntax: ${err.message}"))
        }

        // Guard execution if catastrophic ReDoS pattern is tested against long repetitive input
        if (redosSeverity == SocSeverity.HIGH && sampleText.length > 40) {
            return Result.success(
                RegexTestReport(
                    pattern = pattern,
                    matchCount = 0,
                    matches = emptyList(),
                    redosSeverity = redosSeverity,
                    redosWarnings = redosWarnings + "Execution skipped on >40 char input to protect UI thread from backtracking freeze. Rewrite pattern first."
                )
            )
        }

        val matches = compiled.findAll(sampleText).take(50).mapIndexed { idx, m ->
            RegexMatchSpan(
                index = idx,
                start = m.range.first,
                endExclusive = m.range.last + 1,
                matchedText = m.value,
                groups = m.groupValues.drop(1)
            )
        }.toList()

        return Result.success(
            RegexTestReport(
                pattern = pattern,
                matchCount = matches.size,
                matches = matches,
                redosSeverity = redosSeverity,
                redosWarnings = redosWarnings
            )
        )
    }

    // ==================== 6. BASE MAINNET CALLDATA DECODER ====================

    fun decodeCalldataHex(rawCalldata: String): Result<CalldataDecodeReport> {
        val clean = rawCalldata.trim().lowercase(Locale.US)
        val hexBody = if (clean.startsWith("0x")) clean.substring(2) else clean
        if (hexBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Calldata is empty (use 0x for plain ETH transfer)."))
        }
        if (hexBody.length % 2 != 0 || !Regex("^[0-9a-f]+$").matches(hexBody)) {
            return Result.failure(IllegalArgumentException("Calldata must be valid even-length hexadecimal."))
        }
        if (hexBody.length < 8) {
            return Result.failure(IllegalArgumentException("Calldata must contain at least a 4-byte (8 hex char) function selector."))
        }

        val selector = "0x${hexBody.take(8)}"
        val spec = SELECTOR_MAP[selector]
        val argsHex = hexBody.substring(8)
        val words = mutableListOf<DecodedAbiWord>()
        var offset = 0
        var wordIdx = 0
        while (offset < argsHex.length && wordIdx < 32) {
            val slice = argsHex.substring(offset, minOf(offset + 64, argsHex.length)).padEnd(64, '0')
            val uint = BigInteger(slice, 16)
            val addrCandidate = if (slice.startsWith("000000000000000000000000") && slice.substring(24) != "0".repeat(40)) {
                "0x${slice.substring(24)}"
            } else {
                null
            }
            words.add(
                DecodedAbiWord(
                    wordIndex = wordIdx,
                    rawHex = "0x$slice",
                    asAddressCandidate = addrCandidate,
                    asUint256 = uint.toString(),
                    isMaxUint256 = uint == MAX_UINT256
                )
            )
            offset += 64
            wordIdx++
        }

        val warnings = mutableListOf<String>()
        var risk = spec?.baseRisk ?: SocSeverity.MEDIUM

        if (argsHex.length % 64 != 0) {
            warnings.add("Non-standard ABI padding: argument length (${argsHex.length / 2} bytes) is not a multiple of 32 bytes.")
        }
        if (spec == null) {
            warnings.add("Unknown 4-byte selector $selector — verify target contract ABI on BaseScan (Chain ID 8453) before signing.")
        }
        if (spec?.signature == "approve(address,uint256)" && words.size >= 2) {
            val amount = BigInteger(words[1].rawHex.removePrefix("0x"), 16)
            if (amount == MAX_UINT256 || amount >= HIGH_APPROVAL_THRESHOLD) {
                risk = SocSeverity.CRITICAL
                warnings.add("CRITICAL: Unlimited / near-infinite ERC-20 approval detected. Cap approval to exact spend amount.")
            } else if (amount == BigInteger.ZERO) {
                risk = SocSeverity.LOW
                warnings.add("Approval revocation (amount = 0).")
            }
        }
        if (spec?.signature == "setApprovalForAll(address,bool)" && words.size >= 2) {
            val approved = BigInteger(words[1].rawHex.removePrefix("0x"), 16) != BigInteger.ZERO
            if (approved) {
                risk = SocSeverity.CRITICAL
                warnings.add("CRITICAL: Grants operator transfer rights over ALL NFTs in this collection (approved=true).")
            } else {
                risk = SocSeverity.LOW
                warnings.add("Revokes operator approval over collection (approved=false).")
            }
        }

        val fnName = spec?.signature?.substringBefore('(') ?: "unknown_$selector"
        val summary = spec?.note ?: "Unrecognized selector $selector (${hexBody.length / 2} total bytes, ${words.size} ABI word(s))."

        return Result.success(
            CalldataDecodeReport(
                selector = selector,
                matchedSignature = spec?.signature,
                functionName = fnName,
                category = spec?.category ?: "Unverified ABI",
                totalByteLength = hexBody.length / 2,
                words = words,
                riskSeverity = risk,
                riskSummary = summary,
                warnings = warnings
            )
        )
    }

    // ==================== HEX & HASH HELPERS ====================

    private fun toHex0x(bytes: ByteArray): String =
        "0x" + bytes.joinToString("") { "%02x".format(it) }

    private fun decodeHexBytes(raw: String): ByteArray? {
        val clean = raw.trim().lowercase(Locale.US).removePrefix("0x")
        if (clean.isEmpty() || clean.length % 2 != 0 || !Regex("^[0-9a-f]+$").matches(clean)) return null
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
