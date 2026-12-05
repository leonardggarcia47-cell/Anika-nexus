package com.example.wallet

import com.example.domain.AnikaConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.web3j.protocol.Web3j
import org.web3j.protocol.http.HttpService
import org.web3j.utils.Convert
import java.math.BigDecimal
import java.math.BigInteger

data class WalletAssetBalanceResult(
    val address: String,
    val ethBalance: BigDecimal,
    val weiBalance: BigInteger,
    val nonce: Long,
    val blockNumber: Long,
    val chainId: Long,
    val rpcUrl: String,
    val isConnected: Boolean,
    val errorMessage: String? = null
)

class WalletConnection(
    private val rpcUrl: String = "https://mainnet.base.org"
) {
    private val web3j: Web3j by lazy {
        Web3j.build(HttpService(rpcUrl))
    }

    suspend fun getWalletBalanceAndAssets(walletAddress: String): WalletAssetBalanceResult = withContext(Dispatchers.IO) {
        val cleanAddress = walletAddress.trim()
        if (cleanAddress.isEmpty()) {
            return@withContext WalletAssetBalanceResult(
                address = walletAddress,
                ethBalance = BigDecimal.ZERO,
                weiBalance = BigInteger.ZERO,
                nonce = 0L,
                blockNumber = 0L,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                rpcUrl = rpcUrl,
                isConnected = false,
                errorMessage = "Wallet address cannot be empty"
            )
        }

        try {
            val ethBalanceWei = web3j.ethGetBalance(
                cleanAddress,
                org.web3j.protocol.core.DefaultBlockParameterName.LATEST
            ).send()?.balance ?: BigInteger.ZERO

            val ethBalance = Convert.fromWei(ethBalanceWei.toBigDecimal(), Convert.Unit.ETHER)

            val nonce = web3j.ethGetTransactionCount(
                cleanAddress,
                org.web3j.protocol.core.DefaultBlockParameterName.LATEST
            ).send()?.transactionCount?.toLong() ?: 0L

            val blockNumber = web3j.ethBlockNumber().send()?.blockNumber?.toLong() ?: 0L

            val netVersion = web3j.netVersion().send()?.netVersion?.toLongOrNull() ?: AnikaConstants.BASE_CHAIN_ID

            WalletAssetBalanceResult(
                address = cleanAddress,
                ethBalance = ethBalance,
                weiBalance = ethBalanceWei,
                nonce = nonce,
                blockNumber = blockNumber,
                chainId = netVersion,
                rpcUrl = rpcUrl,
                isConnected = true,
                errorMessage = null
            )
        } catch (e: Exception) {
            WalletAssetBalanceResult(
                address = cleanAddress,
                ethBalance = BigDecimal.ZERO,
                weiBalance = BigInteger.ZERO,
                nonce = 0L,
                blockNumber = 0L,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                rpcUrl = rpcUrl,
                isConnected = false,
                errorMessage = e.message ?: "Failed to connect to Base Mainnet RPC"
            )
        }
    }

    suspend fun verifySmartContractDeployment(contractAddress: String): Boolean = withContext(Dispatchers.IO) {
        val clean = contractAddress.trim()
        if (clean.isEmpty()) return@withContext false
        try {
            val code = web3j.ethGetCode(
                clean,
                org.web3j.protocol.core.DefaultBlockParameterName.LATEST
            ).send()?.code.orEmpty()
            val bytecode = code.removePrefix("0x")
            bytecode.isNotEmpty() && bytecode != "0"
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getBaseTelemetry(): Result<BaseTelemetryResult> = withContext(Dispatchers.IO) {
        try {
            val blockNumber = web3j.ethBlockNumber().send()?.blockNumber?.toLong() ?: 0L
            val gasPriceWei = web3j.ethGasPrice().send()?.gasPrice ?: BigInteger.ZERO
            val gasPriceGwei = BigDecimal(gasPriceWei).divide(BigDecimal("1000000000"), 2, java.math.RoundingMode.HALF_UP)
            
            val pendingCount = web3j.ethGetBlockTransactionCountByNumber(
                org.web3j.protocol.core.DefaultBlockParameterName.PENDING
            ).send()?.transactionCount?.toLong() ?: 0L

            Result.success(
                BaseTelemetryResult(
                    blockHeight = blockNumber,
                    gasPriceGwei = gasPriceGwei,
                    pendingTxCount = pendingCount,
                    chainId = AnikaConstants.BASE_CHAIN_ID,
                    rpcUrl = rpcUrl
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shutdown() {
        runCatching { web3j.shutdown() }
    }
}

data class BaseTelemetryResult(
    val blockHeight: Long,
    val gasPriceGwei: BigDecimal,
    val pendingTxCount: Long,
    val chainId: Long,
    val rpcUrl: String
)
