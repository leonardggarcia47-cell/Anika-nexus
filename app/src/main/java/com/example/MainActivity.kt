package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.AnikaApp
import com.example.ui.AnikaViewModel
import com.example.ui.theme.AnikaNexusTheme
import com.example.util.configureAppCheck

import com.example.wallet.CoinbaseCallbackUriParser
import com.example.wallet.WalletConnectionStateStore

class MainActivity : ComponentActivity() {
    private val anikaViewModel: AnikaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        processWalletCallbackIntent(intent)
        enableEdgeToEdge()
        setContent {
            AnikaNexusTheme {
                AnikaApp(viewModel = anikaViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processWalletCallbackIntent(intent)
    }

    private fun processWalletCallbackIntent(intent: Intent?) {
        val data = intent?.data
        android.util.Log.i("CoinbaseWallet", "[MainActivity] processWalletCallbackIntent: uri='$data', action='${intent?.action}'")
        if (data == null) {
            val rawExtra = intent?.getStringExtra("address")
                ?: intent?.getStringExtra("wallet_address")
                ?: intent?.getStringExtra("account")
                ?: intent?.getStringExtra("selectedAddress")
                ?: intent?.getStringExtra("cb_address")
            val checksum = CoinbaseCallbackUriParser.extractFirstChecksumAddress(rawExtra)
            if (checksum != null) {
                android.util.Log.i("CoinbaseWallet", "[MainActivity] Extracted checksum address from intent extras: '$checksum'")
                WalletConnectionStateStore.onCoinbaseCallbackConnected(checksum, applicationContext)
                anikaViewModel.handleCoinbaseCallbackAddress(checksum)
            }
            return
        }

        val scheme = data.scheme.orEmpty().lowercase()
        val host = data.host.orEmpty().lowercase()
        android.util.Log.i("CoinbaseWallet", "[MainActivity] Callback URI: scheme='$scheme', host='$host', path='${data.path}'")

        if (CoinbaseCallbackUriParser.isSupportedCallbackScheme(scheme)) {
            val address = CoinbaseCallbackUriParser.extractAddressFromUriString(data.toString())
            android.util.Log.i("CoinbaseWallet", "[MainActivity] Extracted checksum wallet address: '$address'")
            if (!address.isNullOrBlank()) {
                // Commit synchronously to the shared store BEFORE touching the lazy ViewModel so
                // initial startup RPC/diagnostic coroutines observe the incoming address immediately.
                WalletConnectionStateStore.onCoinbaseCallbackConnected(address, applicationContext)
                anikaViewModel.handleCoinbaseCallbackAddress(address)
            } else {
                android.util.Log.w("CoinbaseWallet", "[MainActivity] Deep-link matched scheme '$scheme' but no valid 0x wallet address was found.")
            }
        }
    }
}
