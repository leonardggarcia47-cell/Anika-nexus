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
            val extraAddress = intent?.getStringExtra("address")
                ?: intent?.getStringExtra("wallet_address")
                ?: intent?.getStringExtra("account")
            if (!extraAddress.isNullOrBlank()) {
                android.util.Log.i("CoinbaseWallet", "[MainActivity] Extracted address from intent extras: '$extraAddress'")
                anikaViewModel.handleCoinbaseCallbackAddress(extraAddress)
            }
            return
        }

        val scheme = data.scheme.orEmpty().lowercase()
        val host = data.host.orEmpty().lowercase()
        android.util.Log.i("CoinbaseWallet", "[MainActivity] Callback URI: scheme='$scheme', host='$host', path='${data.path}', query='${data.query}'")

        if (scheme == "anikanexus" || scheme == "anikainc" || scheme == "coinbase" || scheme == "cbwallet") {
            val address = data.getQueryParameter("address")
                ?: data.getQueryParameter("account")
                ?: data.getQueryParameter("wallet")
                ?: data.getQueryParameter("target")
                ?: data.lastPathSegment?.takeIf { it.startsWith("0x", ignoreCase = true) }

            android.util.Log.i("CoinbaseWallet", "[MainActivity] Extracted wallet address: '$address'")
            if (!address.isNullOrBlank()) {
                anikaViewModel.handleCoinbaseCallbackAddress(address)
            } else {
                android.util.Log.w("CoinbaseWallet", "[MainActivity] Deep-link matched scheme '$scheme' but no wallet address parameter was found.")
            }
        }
    }
}
