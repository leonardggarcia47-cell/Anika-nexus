package com.example.wallet

import com.example.domain.AnikaConstants
import com.example.domain.AssetPreFlightValidator
import com.example.domain.Eip191SignatureTool
import org.web3j.crypto.Keys
import java.security.SecureRandom
import java.util.Locale

enum class WalletActivationStatus(val label: String) {
    DISCONNECTED("DISCONNECTED"),
    CONNECTING("CONNECTING"),
    CONNECTED_WATCH_ONLY("WATCH-ONLY"),
    CONNECTED_UNVERIFIED("CONNECTED · UNVERIFIED"),
    CONNECTED_VERIFIED("ACTIVE · VERIFIED"),
    CHAIN_MISMATCH("CHAIN MISMATCH (BLOCKED)"),
    ERROR("ERROR")
}

enum class WalletConnectionMode(val label: String) {
    NONE("None"),
    EMBEDDED_KEYSTORE("Embedded Keystore (AES-256-GCM)"),
    EXTERNAL_WALLET("External Wallet (EIP-681 / EIP-191)")
}

data class OwnershipVerificationProof(
    val address: String,
    val chainId: Long,
    val challengeMessage: String,
    val nonceHex: String,
    val signaturePrefix: String, // Truncated preview for UI/audit only
    val recoveredAddress: String,
    val verified: Boolean,
    val verifiedAtMillis: Long
)

data class WalletActivationSession(
    val status: WalletActivationStatus = WalletActivationStatus.DISCONNECTED,
    val mode: WalletConnectionMode = WalletConnectionMode.NONE,
    val address: String = "",
    val checksumAddress: String = "",
    val hasStoredKeystoreKey: Boolean = false,
    val hasUnlockedSigner: Boolean = false,
    val signingCapabilityVerified: Boolean = false,
    val ownershipVerified: Boolean = false,
    val verifiedChainId: Long? = null,
    val chainIdVerified: Boolean = false,
    val activeChallenge: String? = null,
    val activeChallengeNonce: String? = null,
    val lastOwnershipProof: OwnershipVerificationProof? = null,
    val connectedAtMillis: Long? = null,
    val disconnectedAtMillis: Long? = null,
    val statusDetail: String = "Wallet disconnected. Connect embedded Keystore signer or external wallet on Base Mainnet (Chain ID 8453)."
) {
    /**
     * Strictly true only when connected on Base Mainnet (8453), address valid, unlocked local signer present,
     * and both ownership & signing capability verified via EIP-191 recovery.
     */
    val isReadyForMainnetSigning: Boolean
        get() = status == WalletActivationStatus.CONNECTED_VERIFIED &&
            mode == WalletConnectionMode.EMBEDDED_KEYSTORE &&
            hasUnlockedSigner &&
            signingCapabilityVerified &&
            ownershipVerified &&
            chainIdVerified &&
            verifiedChainId == BaseMainnetWalletActivator.REQUIRED_MAINNET_CHAIN_ID
}

/**
 * Phase 1 Base Mainnet (Chain ID 8453) Wallet Activation & Verification Engine.
 *
 * Security invariants:
 * - Exclusively enforces Chain ID 8453 for all Mainnet operations.
 * - Verifies wallet address format & EIP-55 checksum.
 * - Proves account ownership & ECDSA signing capability via cryptographic EIP-191 challenge-response
 *   (random 128-bit nonce + public key recovery).
 * - Never exposes, logs, persists in plaintext, or returns private keys or seed phrases.
 */
object BaseMainnetWalletActivator {
    const val REQUIRED_MAINNET_CHAIN_ID = AnikaConstants.BASE_CHAIN_ID // 8453L
    private val secureRandom = SecureRandom()

    fun normalizeAndChecksumAddress(rawAddress: String): Result<String> {
        val trimmed = rawAddress.trim()
        if (!AssetPreFlightValidator.isValidEvmAddress(trimmed)) {
            return Result.failure(
                IllegalArgumentException("Invalid EVM address format. Expected 0x followed by 40 hex characters.")
            )
        }
        if (trimmed.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Zero address cannot be connected as an active wallet."))
        }
        return runCatching { Keys.toChecksumAddress(trimmed.lowercase(Locale.US)) }
    }

    /**
     * Exclusively accepts Base Mainnet Chain ID 8453. Rejects testnets, L1, sidechains, and null responses.
     */
    fun verifyExclusiveMainnetChainId(reportedChainId: Long?): Result<Long> {
        if (reportedChainId == null) {
            return Result.failure(
                IllegalStateException("Base Mainnet RPC did not return a chain ID (expected $REQUIRED_MAINNET_CHAIN_ID).")
            )
        }
        if (reportedChainId != REQUIRED_MAINNET_CHAIN_ID) {
            return Result.failure(
                SecurityException(
                    "Mainnet network mismatch: expected Base Mainnet (Chain ID $REQUIRED_MAINNET_CHAIN_ID), " +
                        "but RPC reported Chain ID $reportedChainId. Operations blocked."
                )
            )
        }
        return Result.success(REQUIRED_MAINNET_CHAIN_ID)
    }

    fun generateChallengeNonceHex(byteLength: Int = 16): String {
        val bytes = ByteArray(byteLength.coerceIn(12, 32))
        secureRandom.nextBytes(bytes)
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }

    fun buildOwnershipChallenge(
        walletAddress: String,
        nonceHex: String = generateChallengeNonceHex(),
        issuedAtMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val checksum = normalizeAndChecksumAddress(walletAddress).getOrElse { walletAddress.trim() }
        val message = buildString {
            appendLine("ANIKA NEXUS — BASE MAINNET WALLET OWNERSHIP PROOF")
            appendLine("Domain: anika.nexus")
            appendLine("Network: Base Mainnet")
            appendLine("Chain ID: $REQUIRED_MAINNET_CHAIN_ID")
            appendLine("Address: $checksum")
            appendLine("Nonce: $nonceHex")
            appendLine("Issued-At-Epoch-Ms: $issuedAtMillis")
            append("Purpose: Verify account ownership and signing capability. No funds or approvals requested.")
        }
        return message to nonceHex
    }

    /**
     * Proves embedded wallet ownership and signing capability using a fresh EIP-191 challenge.
     * Signs in-memory with [walletManager] and recovers the signer via ECDSA public key recovery.
     * Never returns or logs private key material.
     */
    fun verifyEmbeddedWalletOwnershipAndSigning(
        walletManager: WalletManager,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<OwnershipVerificationProof> {
        val activeAddress = walletManager.getActiveAddress()
            ?: return Result.failure(IllegalStateException("Embedded wallet is disconnected or locked."))
        val checksum = normalizeAndChecksumAddress(activeAddress).getOrElse { return Result.failure(it) }
        val (challenge, nonce) = buildOwnershipChallenge(checksum, issuedAtMillis = nowMillis)

        val signed = walletManager.signCustomMessageEip191(challenge).getOrElse { err ->
            return Result.failure(SecurityException("Embedded signing capability test failed: ${err.message}", err))
        }
        val sigHex = signed.signatureHex
        val recovered = Eip191SignatureTool.recoverSignerAddress(challenge, sigHex, checksum).getOrElse { err ->
            return Result.failure(SecurityException("EIP-191 ECDSA recovery failed: ${err.message}", err))
        }
        if (recovered.matchesExpected != true) {
            return Result.failure(
                SecurityException("Ownership proof mismatch: recovered ${recovered.signerAddress}, expected $checksum.")
            )
        }
        val recoveredChecksum = normalizeAndChecksumAddress(recovered.signerAddress).getOrDefault(recovered.signerAddress)
        return Result.success(
            OwnershipVerificationProof(
                address = checksum,
                chainId = REQUIRED_MAINNET_CHAIN_ID,
                challengeMessage = challenge,
                nonceHex = nonce,
                signaturePrefix = sigHex.take(18) + "…" + sigHex.takeLast(6),
                recoveredAddress = recoveredChecksum,
                verified = true,
                verifiedAtMillis = nowMillis
            )
        )
    }

    /**
     * Verifies an EIP-191 personal_sign signature produced by an external wallet (Coinbase Wallet, MetaMask, hardware signer).
     */
    fun verifyExternalWalletOwnershipProof(
        expectedAddress: String,
        challengeMessage: String,
        signatureHex: String,
        nonceHex: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<OwnershipVerificationProof> {
        val checksum = normalizeAndChecksumAddress(expectedAddress).getOrElse { return Result.failure(it) }
        if (challengeMessage.isBlank() || !challengeMessage.contains("Chain ID: $REQUIRED_MAINNET_CHAIN_ID")) {
            return Result.failure(
                SecurityException("Challenge message must bind to Base Mainnet (Chain ID $REQUIRED_MAINNET_CHAIN_ID).")
            )
        }
        if (nonceHex.isNotBlank() && !challengeMessage.contains(nonceHex)) {
            return Result.failure(SecurityException("Challenge nonce mismatch (possible replay)."))
        }
        val cleanSig = signatureHex.trim()
        val recovered = Eip191SignatureTool.recoverSignerAddress(challengeMessage, cleanSig, checksum).getOrElse { err ->
            return Result.failure(SecurityException("Invalid external wallet signature: ${err.message}", err))
        }
        if (recovered.matchesExpected != true) {
            return Result.failure(
                SecurityException("Ownership verification failed: signature belongs to ${recovered.signerAddress}, not $checksum.")
            )
        }
        val recoveredChecksum = normalizeAndChecksumAddress(recovered.signerAddress).getOrDefault(recovered.signerAddress)
        return Result.success(
            OwnershipVerificationProof(
                address = checksum,
                chainId = REQUIRED_MAINNET_CHAIN_ID,
                challengeMessage = challengeMessage,
                nonceHex = nonceHex,
                signaturePrefix = cleanSig.take(18) + "…" + cleanSig.takeLast(6),
                recoveredAddress = recoveredChecksum,
                verified = true,
                verifiedAtMillis = nowMillis
            )
        )
    }

    fun buildDisconnectedSession(
        hasStoredKeystoreKey: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        reason: String = "Wallet disconnected. In-memory signer cleared; signing disabled until reconnected."
    ): WalletActivationSession = WalletActivationSession(
        status = WalletActivationStatus.DISCONNECTED,
        mode = WalletConnectionMode.NONE,
        address = "",
        checksumAddress = "",
        hasStoredKeystoreKey = hasStoredKeystoreKey,
        hasUnlockedSigner = false,
        signingCapabilityVerified = false,
        ownershipVerified = false,
        verifiedChainId = null,
        chainIdVerified = false,
        activeChallenge = null,
        activeChallengeNonce = null,
        lastOwnershipProof = null,
        connectedAtMillis = null,
        disconnectedAtMillis = nowMillis,
        statusDetail = reason
    )

    fun evaluateSessionStatus(session: WalletActivationSession): WalletActivationSession {
        if (session.mode == WalletConnectionMode.NONE || session.address.isBlank()) {
            return session.copy(status = WalletActivationStatus.DISCONNECTED)
        }
        if (session.verifiedChainId != null && session.verifiedChainId != REQUIRED_MAINNET_CHAIN_ID) {
            return session.copy(
                status = WalletActivationStatus.CHAIN_MISMATCH,
                chainIdVerified = false,
                statusDetail = "Blocked: connected RPC reported Chain ID ${session.verifiedChainId}; Base Mainnet (8453) is required."
            )
        }
        return when (session.mode) {
            WalletConnectionMode.EMBEDDED_KEYSTORE -> {
                if (session.hasUnlockedSigner && session.ownershipVerified && session.signingCapabilityVerified && session.chainIdVerified) {
                    session.copy(
                        status = WalletActivationStatus.CONNECTED_VERIFIED,
                        statusDetail = "Embedded Base Mainnet (8453) wallet active: address, chain ID, EIP-191 ownership & signing verified."
                    )
                } else {
                    val missing = buildList {
                        if (!session.hasUnlockedSigner) add("unlocked signer")
                        if (!session.ownershipVerified || !session.signingCapabilityVerified) add("EIP-191 ownership proof")
                        if (!session.chainIdVerified) add("live Chain ID 8453 RPC verification")
                    }.joinToString(", ")
                    session.copy(
                        status = WalletActivationStatus.CONNECTED_UNVERIFIED,
                        statusDetail = "Embedded wallet loaded (${session.checksumAddress.take(10)}…). Pending: $missing."
                    )
                }
            }
            WalletConnectionMode.EXTERNAL_WALLET -> {
                if (session.ownershipVerified && session.chainIdVerified) {
                    session.copy(
                        status = WalletActivationStatus.CONNECTED_VERIFIED,
                        statusDetail = "External wallet verified via EIP-191 proof on Base Mainnet (8453). Sign txs via EIP-681."
                    )
                } else {
                    session.copy(
                        status = WalletActivationStatus.CONNECTED_WATCH_ONLY,
                        statusDetail = "Watch-only external address connected (${session.checksumAddress.take(10)}…). Verify EIP-191 ownership & Chain 8453 RPC."
                    )
                }
            }
            WalletConnectionMode.NONE -> session.copy(status = WalletActivationStatus.DISCONNECTED)
        }
    }
}
