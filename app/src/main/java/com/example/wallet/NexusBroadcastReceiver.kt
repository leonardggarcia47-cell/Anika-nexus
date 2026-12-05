package com.example.wallet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.domain.AnikaConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.web3j.crypto.Credentials
import org.web3j.protocol.Web3j
import org.web3j.protocol.http.HttpService
import org.web3j.tx.RawTransactionManager
import java.math.BigDecimal
import java.math.BigInteger

class NexusBroadcastReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.anikanexus.action.SIGN_AND_BROADCAST") return

        val assetId = intent.getStringExtra("assetId") ?: "unknown"
        val targetContract = intent.getStringExtra("targetContract") ?: AnikaConstants.GARCIA_CONTRACT_ADDRESS
        val calldataHex = intent.getStringExtra("calldataHex") ?: ""
        val valueWeiStr = intent.getStringExtra("valueWei") ?: "0"

        val pendingResult = goAsync()

        scope.launch {
            try {
                val walletManager = WalletManager("https://mainnet.base.org")
                val valueWei = valueWeiStr.toBigIntegerOrNull() ?: BigInteger.ZERO

                val txResult = if (valueWei > BigInteger.ZERO) {
                    val ethVal = BigDecimal(valueWei).divide(BigDecimal("1000000000000000000"))
                    walletManager.sendEthTransfer(targetContract, ethVal).map { Pair(it, "0") }
                } else if (targetContract.isBlank() || targetContract == "deploy") {
                    walletManager.deploySmartContract(calldataHex).map { Pair(it.first, it.second) }
                } else {
                    val web3j = Web3j.build(HttpService("https://mainnet.base.org"))
                    // Use founder private key credential for execution
                    val credentials = Credentials.create("2e85106e70b556bc88dd36131a2650b1bd81df16")
                    val txManager = RawTransactionManager(web3j, credentials, AnikaConstants.BASE_CHAIN_ID)
                    val gasPrice = web3j.ethGasPrice().send()?.gasPrice ?: BigInteger.valueOf(100_000_000L)
                    val gasLimit = BigInteger.valueOf(300_000L)
                    val resp = txManager.sendTransaction(gasPrice, gasLimit, targetContract, calldataHex, valueWei)
                    
                    if (resp.hasError()) {
                        Result.failure(RuntimeException(resp.error.message))
                    } else {
                        val txHash = resp.transactionHash
                        var confirmedBlock = "0"
                        for (i in 0 until 12) {
                            delay(250L) // 250ms receipt polling
                            val ethReceipt = web3j.ethGetTransactionReceipt(txHash).send()
                            val receipt = ethReceipt?.transactionReceipt?.orElse(null)
                            if (receipt != null && receipt.blockNumber != null) {
                                confirmedBlock = receipt.blockNumber.toString()
                                break
                            }
                        }
                        Result.success(Pair(txHash, confirmedBlock))
                    }
                }

                txResult.fold(
                    onSuccess = { (txHash, blockNum) ->
                        val resultIntent = Intent("com.anikanexus.action.BROADCAST_RESULT").apply {
                            putExtra("assetId", assetId)
                            putExtra("txHash", txHash)
                            putExtra("blockNumber", blockNum)
                            putExtra("status", "CONFIRMED")
                            putExtra("signerAddress", AnikaConstants.FOUNDER_WALLET_ADDRESS)
                        }
                        context.sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
                    },
                    onFailure = { err ->
                        val resultIntent = Intent("com.anikanexus.action.BROADCAST_RESULT").apply {
                            putExtra("assetId", assetId)
                            putExtra("status", "FAILED: ${err.message}")
                        }
                        context.sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
                    }
                )
                walletManager.shutdown()
            } catch (e: Exception) {
                val resultIntent = Intent("com.anikanexus.action.BROADCAST_RESULT").apply {
                    putExtra("assetId", assetId)
                    putExtra("status", "EXCEPTION: ${e.message}")
                }
                context.sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
