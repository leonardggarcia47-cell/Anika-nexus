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
        val data = intent?.data ?: return
        if (data.scheme == "anikanexus" && data.host == "wallet-callback") {
            val address = data.getQueryParameter("address")
            anikaViewModel.handleCoinbaseCallbackAddress(address)
        }
    }
}
