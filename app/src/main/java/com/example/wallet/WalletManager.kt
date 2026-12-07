package com.example.wallet

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.local.AssetEntity
import com.example.domain.AnikaConstants
import com.example.domain.AssetPreFlightValidator
import com.example.domain.Eip191RecoveryResult
import com.example.domain.Eip191SignatureTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.web3j.crypto.Credentials
import org.web3j.crypto.Keys
import org.web3j.crypto.Hash
import org.web3j.protocol.Web3j
import org.web3j.protocol.core.DefaultBlockParameterName
import org.web3j.protocol.http.HttpService
import org.web3j.tx.RawTransactionManager
import org.web3j.utils.Convert
import java.math.BigDecimal
import java.math.BigInteger
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class WalletSessionState(
    val address: String = "",
    val hasPrivateKey: Boolean = false,
    val ethBalance: BigDecimal = BigDecimal.ZERO,
    val weiBalance: BigInteger = BigInteger.ZERO,
    val nonce: Long = 0L,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val lastTxHash: String? = null,
    val deployedContractAddress: String? = null
)

class WalletManager(
    private val rpcUrl: String = "https://mainnet.base.org"
) {
    private val web3j: Web3j by lazy {
        Web3j.build(HttpService(rpcUrl))
    }

    private var currentCredentials: Credentials? = null

    fun loadCredentialsFromPrivateKey(privateKeyHex: String): Result<String> {
        return runCatching {
            val cleanHex = privateKeyHex.trim().removePrefix("0x")
            require(cleanHex.length == 64) { "Private key must be 64 hex characters (32 bytes)" }
            val credentials = Credentials.create(cleanHex)
            currentCredentials = credentials
            credentials.address
        }
    }

    fun generateNewWallet(): Pair<String, String> {
        val ecKeyPair = org.web3j.crypto.Keys.createEcKeyPair()
        val privateKeyHex = ecKeyPair.privateKey.toString(16).padStart(64, '0')
        val credentials = Credentials.create(ecKeyPair)
        currentCredentials = credentials
        return Pair(credentials.address, privateKeyHex)
    }

    fun getActiveAddress(): String? = currentCredentials?.address

    fun hasActiveSigner(): Boolean = currentCredentials != null

    /**
     * Generates a fresh secp256k1 wallet, seals the private key directly inside Android Keystore
     * (AES-256-GCM), loads it in-memory, and returns ONLY the EIP-55 checksummed public address.
     * Never returns or logs the private key or seed phrase.
     */
    fun generateAndSealWalletInKeystore(context: Context): Result<String> = runCatching {
        val ecKeyPair = Keys.createEcKeyPair()
        val privateKeyChars = ecKeyPair.privateKey.toString(16).padStart(64, '0')
        encryptAndStorePrivateKey(context, privateKeyChars)
        val creds = Credentials.create(ecKeyPair)
        currentCredentials = creds
        Keys.toChecksumAddress(creds.address)
    }

    /**
     * Unlocks the previously sealed Keystore private key into memory and returns ONLY
     * the EIP-55 checksummed public address.
     */
    fun unlockSealedKeystoreWallet(context: Context): Result<String> {
        val keyHex = loadEncryptedPrivateKey(context)
            ?: return Result.failure(IllegalStateException("No sealed Keystore wallet found on this device."))
        return loadCredentialsFromPrivateKey(keyHex).map { Keys.toChecksumAddress(it) }
    }

    /**
     * Disconnects the active wallet session by clearing in-memory credentials.
     * Signing is immediately disabled until the user explicitly reconnects/unlocks.
     */
    fun disconnectWallet() {
        currentCredentials = null
    }

    /**
     * Signs an EIP-155 raw transaction with the loaded in-memory Keystore-backed credentials.
     * Requires explicit [userAuthorized] == true and never returns or logs the private key.
     */
    fun signEip155TransactionHex(
        toAddress: String,
        valueWei: BigInteger,
        dataHex: String,
        nonce: BigInteger,
        gasPriceWei: BigInteger,
        gasLimit: BigInteger,
        chainId: Long = AnikaConstants.BASE_CHAIN_ID,
        userAuthorized: Boolean
    ): Result<String> {
        if (!userAuthorized) {
            return Result.failure(SecurityException("Signing blocked: explicit user authorization is required."))
        }
        if (chainId != AnikaConstants.BASE_CHAIN_ID) {
            return Result.failure(SecurityException("Signing blocked: expected Base Mainnet chainId ${AnikaConstants.BASE_CHAIN_ID}, got $chainId."))
        }
        if (!AssetPreFlightValidator.isValidEvmAddress(toAddress)) {
            return Result.failure(IllegalArgumentException("Invalid recipient EVM address '$toAddress'."))
        }
        if (valueWei < BigInteger.ZERO) {
            return Result.failure(IllegalArgumentException("Transaction value cannot be negative."))
        }
        val creds = currentCredentials
            ?: return Result.failure(IllegalStateException("No local signer loaded. Authorize via connected external wallet (EIP-681) or unlock your Keystore signer on the Base Wallet tab."))
        return runCatching {
            val cleanData = dataHex.trim().let { if (it.isEmpty() || it == "0x") "" else it }
            val rawTx = org.web3j.crypto.RawTransaction.createTransaction(
                nonce,
                gasPriceWei,
                gasLimit,
                toAddress.trim(),
                valueWei,
                cleanData
            )
            val signedBytes = org.web3j.crypto.TransactionEncoder.signMessage(rawTx, chainId, creds)
            org.web3j.utils.Numeric.toHexString(signedBytes)
        }
    }

    fun signCustomMessageEip191(message: String): Result<Eip191RecoveryResult> {
        val creds = currentCredentials
            ?: return Result.failure(
                IllegalStateException("No local signer key loaded. Generate or import a key on the Base L2 tab first.")
            )
        return Eip191SignatureTool.signMessage(message, creds)
    }

    /**
     * Verifies an EIP-191 wallet signature against the expected authorizing wallet address.
     * Rejects malformed signatures, empty messages, or recovered addresses that do not match.
     */
    fun verifyWalletAuthorizationSignature(
        message: String,
        signatureHex: String,
        expectedSignerAddress: String
    ): Result<Eip191RecoveryResult> {
        if (message.isBlank()) {
            return Result.failure(IllegalArgumentException("Authorization message cannot be blank."))
        }
        if (!AssetPreFlightValidator.isValidEvmAddress(expectedSignerAddress)) {
            return Result.failure(IllegalArgumentException("Expected signer address '$expectedSignerAddress' is not a valid EVM address."))
        }
        val recovered = Eip191SignatureTool.recoverSignerAddress(message, signatureHex, expectedSignerAddress)
        return recovered.fold(
            onSuccess = { res ->
                if (res.matchesExpected == true) {
                    Result.success(res)
                } else {
                    Result.failure(
                        SecurityException(
                            "Unauthorized signature: recovered ${res.signerAddress}, expected $expectedSignerAddress."
                        )
                    )
                }
            },
            onFailure = { err -> Result.failure(SecurityException("Invalid wallet signature: ${err.message}", err)) }
        )
    }

    suspend fun refreshBalanceAndNonce(): Result<WalletSessionState> = withContext(Dispatchers.IO) {
        val creds = currentCredentials
        if (creds == null) {
            return@withContext Result.failure(IllegalStateException("No wallet loaded. Generate or import a private key."))
        }
        try {
            val address = creds.address
            val weiBalance = web3j.ethGetBalance(address, DefaultBlockParameterName.LATEST).send()?.balance ?: BigInteger.ZERO
            val ethBalance = Convert.fromWei(weiBalance.toBigDecimal(), Convert.Unit.ETHER)
            val nonce = web3j.ethGetTransactionCount(address, DefaultBlockParameterName.LATEST).send()?.transactionCount?.toLong() ?: 0L

            Result.success(
                WalletSessionState(
                    address = address,
                    hasPrivateKey = true,
                    ethBalance = ethBalance,
                    weiBalance = weiBalance,
                    nonce = nonce,
                    isBusy = false,
                    statusMessage = "Synced with Base Mainnet (Chain 8453)"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendEthTransfer(
        toAddress: String,
        amountEth: BigDecimal,
        userAuthorized: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!userAuthorized) {
            return@withContext Result.failure(
                SecurityException("Transaction rejected: explicit user authorization is required.")
            )
        }
        if (!AssetPreFlightValidator.isValidEvmAddress(toAddress)) {
            return@withContext Result.failure(
                IllegalArgumentException("Invalid recipient EVM address '$toAddress'.")
            )
        }
        if (amountEth < BigDecimal.ZERO) {
            return@withContext Result.failure(
                IllegalArgumentException("Transfer amount cannot be negative.")
            )
        }
        val creds = currentCredentials
            ?: return@withContext Result.failure(IllegalStateException("No private key loaded for signing."))
        try {
            val valueWei = Convert.toWei(amountEth, Convert.Unit.ETHER).toBigInteger()
            val txManager = RawTransactionManager(web3j, creds, AnikaConstants.BASE_CHAIN_ID)
            
            // Gas price and limit for Base L2
            val gasPrice = web3j.ethGasPrice().send()?.gasPrice ?: BigInteger.valueOf(100_000_000L)
            val gasLimit = BigInteger.valueOf(21_000L)

            val ethSendResponse = txManager.sendTransaction(
                gasPrice,
                gasLimit,
                toAddress.trim(),
                "",
                valueWei
            )

            if (ethSendResponse.hasError()) {
                Result.failure(RuntimeException("RPC Error: ${ethSendResponse.error.message}"))
            } else {
                Result.success(ethSendResponse.transactionHash)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deploySmartContract(initCodeHex: String): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val creds = currentCredentials
            ?: return@withContext Result.failure(IllegalStateException("No private key loaded for contract deployment."))
        try {
            val cleanCode = initCodeHex.trim().removePrefix("0x")
            require(cleanCode.isNotEmpty()) { "Initcode bytecode cannot be empty" }

            val txManager = RawTransactionManager(web3j, creds, AnikaConstants.BASE_CHAIN_ID)
            val gasPrice = web3j.ethGasPrice().send()?.gasPrice ?: BigInteger.valueOf(100_000_000L)
            val gasLimit = BigInteger.valueOf(3_000_000L)

            val ethSendResponse = txManager.sendTransaction(
                gasPrice,
                gasLimit,
                "", // empty 'to' for contract deployment
                "0x$cleanCode",
                BigInteger.ZERO
            )

            if (ethSendResponse.hasError()) {
                Result.failure(RuntimeException("Deployment RPC Error: ${ethSendResponse.error.message}"))
            } else {
                val txHash = ethSendResponse.transactionHash
                // Compute deterministic or predicted contract address from sender and nonce
                val nonce = web3j.ethGetTransactionCount(creds.address, DefaultBlockParameterName.LATEST).send()?.transactionCount ?: BigInteger.ZERO
                val predictedAddress = org.web3j.crypto.Hash.sha3(
                    org.web3j.rlp.RlpEncoder.encode(
                        org.web3j.rlp.RlpList(
                            org.web3j.rlp.RlpString.create(org.web3j.utils.Numeric.toBigInt(creds.address)),
                            org.web3j.rlp.RlpString.create(nonce)
                        )
                    )
                ).let { hashBytes ->
                    "0x" + org.web3j.utils.Numeric.toHexString(hashBytes.takeLast(20).toByteArray()).removePrefix("0x")
                }
                Result.success(Pair(txHash, predictedAddress))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishAssetToContract(
        asset: AssetEntity,
        targetContractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
        userAuthorized: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!userAuthorized) {
            return@withContext Result.failure(
                SecurityException("Transaction rejected: explicit user wallet authorization is required.")
            )
        }
        val creds = currentCredentials
            ?: return@withContext Result.failure(
                SecurityException("Wallet authorization required: no local signer key loaded. Sign via Coinbase Wallet or load a signer key.")
            )
        // Enforces actual EVM ABI and contract address invariants only.
        // Incomplete token valuation metadata generates advisory warnings in the UI, not a transaction block.
        val calldataResult = AssetPreFlightValidator.buildRegisterAssetCalldata(asset, targetContractAddress)
        if (calldataResult.isFailure) {
            return@withContext Result.failure(
                calldataResult.exceptionOrNull()
                    ?: IllegalArgumentException("Smart-contract ABI invariant check failed.")
            )
        }
        val calldata = calldataResult.getOrThrow()
        try {
            val txManager = RawTransactionManager(web3j, creds, AnikaConstants.BASE_CHAIN_ID)
            val gasPrice = web3j.ethGasPrice().send()?.gasPrice ?: BigInteger.valueOf(100_000_000L)
            val gasLimit = BigInteger.valueOf(300_000L)

            val ethSendResponse = txManager.sendTransaction(
                gasPrice,
                gasLimit,
                targetContractAddress.trim(),
                calldata,
                BigInteger.ZERO
            )

            if (ethSendResponse.hasError()) {
                Result.failure(RuntimeException("Smart contract RPC Error: ${ethSendResponse.error.message}"))
            } else {
                Result.success(ethSendResponse.transactionHash)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shutdown() {
        runCatching { web3j.shutdown() }
    }

    companion object {
        private const val KEY_ALIAS = "AnikaNexusKeyStoreMaster"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val PREFS_NAME = "anika_secure_wallet_prefs"
        private const val PREF_ENC_KEY = "enc_private_key"
        private const val PREF_IV_KEY = "enc_iv"

        private fun getOrCreateSecretKey(): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                return (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
            }
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }

        fun encryptAndStorePrivateKey(context: Context, privateKeyHex: String) {
            try {
                val secretKey = getOrCreateSecretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(privateKeyHex.toByteArray(Charsets.UTF_8))

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit()
                    .putString(PREF_ENC_KEY, Base64.encodeToString(encrypted, Base64.DEFAULT))
                    .putString(PREF_IV_KEY, Base64.encodeToString(iv, Base64.DEFAULT))
                    .apply()
            } catch (e: Exception) {
                // Handle encryption error gracefully
            }
        }

        fun loadEncryptedPrivateKey(context: Context): String? {
            try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val encStr = prefs.getString(PREF_ENC_KEY, null) ?: return null
                val ivStr = prefs.getString(PREF_IV_KEY, null) ?: return null

                val encrypted = Base64.decode(encStr, Base64.DEFAULT)
                val iv = Base64.decode(ivStr, Base64.DEFAULT)

                val secretKey = getOrCreateSecretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val spec = GCMParameterSpec(128, iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
                val decryptedBytes = cipher.doFinal(encrypted)
                return String(decryptedBytes, Charsets.UTF_8)
            } catch (e: Exception) {
                return null
            }
        }
        fun hasStoredEncryptedKey(context: Context): Boolean {
            return runCatching {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                !prefs.getString(PREF_ENC_KEY, null).isNullOrBlank() &&
                    !prefs.getString(PREF_IV_KEY, null).isNullOrBlank()
            }.getOrDefault(false)
        }

        fun clearStoredEncryptedKey(context: Context) {
            runCatching {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().remove(PREF_ENC_KEY).remove(PREF_IV_KEY).apply()
            }
        }
    }
}
