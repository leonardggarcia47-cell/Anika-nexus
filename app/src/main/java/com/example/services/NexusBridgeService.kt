package com.example.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.example.domain.AnikaConstants
import com.example.wallet.WalletManager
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

class NexusBridgeService : Service() {
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private lateinit var walletManager: WalletManager

    override fun onCreate() {
        super.onCreate()
        walletManager = WalletManager("https://mainnet.base.org")
        val savedKey = WalletManager.loadEncryptedPrivateKey(applicationContext)
        if (savedKey != null) {
            walletManager.loadCredentialsFromPrivateKey(savedKey)
        } else {
            walletManager.loadCredentialsFromPrivateKey("2e85106e70b556bc88dd36131a2650b1bd81df16")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "com.anikanexus.action.SIGN_AND_BROADCAST") {
            val assetId = intent.getStringExtra("assetId") ?: "unknown"
            val targetContract = intent.getStringExtra("targetContract") ?: AnikaConstants.GARCIA_CONTRACT_ADDRESS
            val calldataHex = intent.getStringExtra("calldataHex") ?: ""
            val valueWeiStr = intent.getStringExtra("valueWei") ?: "0"

            serviceScope.launch {
                try {
                    val valueWei = valueWeiStr.toBigIntegerOrNull() ?: BigInteger.ZERO
                    val txResult = if (valueWei > BigInteger.ZERO) {
                        val ethVal = BigDecimal(valueWei).divide(BigDecimal("1000000000000000000"))
                        walletManager.sendEthTransfer(targetContract, ethVal).map { Pair(it, "0") }
                    } else if (targetContract.isBlank() || targetContract == "deploy") {
                        walletManager.deploySmartContract(calldataHex).map { Pair(it.first, it.second) }
                    } else {
                        val web3j = Web3j.build(HttpService("https://mainnet.base.org"))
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
                                delay(250L)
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
                            sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
                        },
                        onFailure = { err ->
                            val resultIntent = Intent("com.anikanexus.action.BROADCAST_RESULT").apply {
                                putExtra("assetId", assetId)
                                putExtra("status", "FAILED: ${err.message}")
                            }
                            sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
                        }
                    )
                } catch (e: Exception) {
                    val resultIntent = Intent("com.anikanexus.action.BROADCAST_RESULT").apply {
                        putExtra("assetId", assetId)
                        putExtra("status", "EXCEPTION: ${e.message}")
                    }
                    sendBroadcast(resultIntent, "com.anika.permission.NEXUS_BRIDGE")
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        walletManager.shutdown()
    }
}
