package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddModerator
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AnikaConstants
import com.example.ui.MainnetExecutionUiState
import com.example.wallet.BaseMainnetWalletActivator
import com.example.wallet.WalletActivationStatus
import com.example.wallet.WalletConnectionMode

/**
 * Phase 1 — Embedded Base Mainnet (Chain ID 8453) Wallet Activation UI.
 * Displays public checksum address, exclusive Chain ID 8453 verification, EIP-191 ownership
 * & signing capability proof, and connect/disconnect controls. Never exposes private keys or seeds.
 */
@Composable
fun WalletActivationTab(
    state: MainnetExecutionUiState,
    onConnectEmbeddedKeystore: () -> Unit,
    onGenerateSealedKeystore: () -> Unit,
    onConnectExternalAddress: (String) -> Unit,
    onVerifyEmbeddedOwnership: () -> Unit,
    onVerifyExternalSignature: (String) -> Unit,
    onVerifyChainAndBalance: () -> Unit,
    onDisconnectWallet: () -> Unit
) {
    val context = LocalContext.current
    val session = state.walletActivation
    val canonicalAddress = session.checksumAddress
        .ifBlank { state.activeWalletAddress }
        .ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
    var externalAddrInput by rememberSaveable {
        mutableStateOf(canonicalAddress)
    }
    LaunchedEffect(canonicalAddress) {
        if (!externalAddrInput.equals(canonicalAddress, ignoreCase = false)) {
            externalAddrInput = canonicalAddress
        }
    }
    var externalSigInput by rememberSaveable { mutableStateOf("") }

    val pillTone = when (session.status) {
        WalletActivationStatus.CONNECTED_VERIFIED -> StatusTone.SUCCESS
        WalletActivationStatus.CONNECTED_UNVERIFIED,
        WalletActivationStatus.CONNECTED_WATCH_ONLY,
        WalletActivationStatus.CONNECTING -> StatusTone.WARNING
        WalletActivationStatus.CHAIN_MISMATCH,
        WalletActivationStatus.ERROR -> StatusTone.ERROR
        WalletActivationStatus.DISCONNECTED -> StatusTone.NEUTRAL
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_content_wallet_activation"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "PHASE 1 · BASE MAINNET WALLET ACTIVATION",
                subtitle = "Exclusive Chain ID ${BaseMainnetWalletActivator.REQUIRED_MAINNET_CHAIN_ID} · EIP-191 Ownership Proof · Zero Private Key Exposure",
                trailing = {
                    StatusPill(label = session.status.label, tone = pillTone)
                }
            )
        }

        if (state.isRefreshingChain) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        // Session Overview Card
        item {
            TerminalCard(highlightBorder = session.status == WalletActivationStatus.CONNECTED_VERIFIED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE WALLET SESSION",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = session.mode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = session.statusDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "CHAIN ID (BASE 8453)",
                        value = session.verifiedChainId?.let { if (session.chainIdVerified) "$it · OK" else "$it · BLOCKED" } ?: "UNVERIFIED",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "OWNERSHIP (EIP-191)",
                        value = if (session.ownershipVerified) {
                            if (session.signingCapabilityVerified) "PROVEN · READY" else "PROVEN"
                        } else "PENDING",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                val balEth = state.walletSnapshot?.ethBalance?.stripTrailingZeros()?.toPlainString() ?: "—"
                val nonceVal = state.walletSnapshot?.transactionCount?.toString() ?: "—"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "MAINNET BALANCE (RPC)",
                        value = if (balEth == "—") "—" else "$balEth ETH",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "ACCOUNT NONCE (L2)",
                        value = nonceVal,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (session.checksumAddress.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Checksum Address: ${session.checksumAddress}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onVerifyChainAndBalance,
                        enabled = !state.isRefreshingChain,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_verify_chain")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Verify Chain ID 8453", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Chain 8453", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDisconnectWallet,
                        enabled = session.status != WalletActivationStatus.DISCONNECTED,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_disconnect")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Disconnect wallet", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Disconnect", maxLines = 1)
                    }
                }

                state.chainError?.let { err ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Embedded Android Keystore Signer Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EMBEDDED KEYSTORE SIGNER",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        label = if (session.hasStoredKeystoreKey) "SEALED KEY PRESENT" else "NO SEALED KEY",
                        tone = if (session.hasStoredKeystoreKey) StatusTone.SUCCESS else StatusTone.NEUTRAL
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Keys are encrypted inside Android Keystore (AES-256-GCM). Private keys and seed phrases are never shown, logged, exported, or accessible to WebView scripts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConnectEmbeddedKeystore,
                        enabled = session.hasStoredKeystoreKey && !state.isRefreshingChain,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_unlock_keystore")
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Unlock Keystore wallet", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock & Verify", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onGenerateSealedKeystore,
                        enabled = !state.isRefreshingChain,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_generate_keystore")
                    ) {
                        Icon(Icons.Filled.AddModerator, contentDescription = "Generate sealed wallet", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Sealed", maxLines = 1)
                    }
                }
                if (session.mode == WalletConnectionMode.EMBEDDED_KEYSTORE && session.hasUnlockedSigner) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onVerifyEmbeddedOwnership,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_prove_embedded_ownership")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Run EIP-191 ownership proof", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run EIP-191 Ownership & Signing Check")
                    }
                }
            }
        }

        // External / Watch-Only Wallet Activation + EIP-191 Proof Card
        item {
            TerminalCard {
                Text(
                    text = "EXTERNAL WALLET (WATCH-ONLY / EIP-191 PROOF)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Connect an external Base Mainnet address (Coinbase Wallet, MetaMask, hardware signer) and optionally verify ownership with an EIP-191 personal_sign signature.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = externalAddrInput,
                    onValueChange = { externalAddrInput = it },
                    label = { Text("Base Mainnet 0x Address") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_external_wallet_address")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onConnectExternalAddress(externalAddrInput) },
                    enabled = externalAddrInput.trim().startsWith("0x") && externalAddrInput.trim().length == 42,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_wallet_connect_external")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = "Connect external address", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Connect Address & Issue EIP-191 Challenge")
                }

                session.activeChallenge?.let { challenge ->
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "OWNERSHIP CHALLENGE (NONCE ${session.activeChallengeNonce.orEmpty()})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = challenge,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("EIP-191 Challenge", challenge))
                            Toast.makeText(context, "Challenge copied for external signing", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy challenge", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Challenge Message")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = externalSigInput,
                        onValueChange = { externalSigInput = it },
                        label = { Text("Paste 0x EIP-191 Signature (130 hex chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_external_wallet_signature")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { onVerifyExternalSignature(externalSigInput) },
                        enabled = externalSigInput.trim().startsWith("0x") && externalSigInput.trim().length >= 132,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_wallet_verify_external_sig")
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = "Verify signature", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify ECDSA Ownership Proof")
                    }
                }
            }
        }

        // Last Verified Cryptographic Proof Card
        session.lastOwnershipProof?.let { proof ->
            item {
                TerminalCard(highlightBorder = proof.verified) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Ownership verified",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "VERIFIED EIP-191 OWNERSHIP RECEIPT",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            appendLine("Address:   ${proof.address}")
                            appendLine("Recovered: ${proof.recoveredAddress}")
                            appendLine("Chain ID:  ${proof.chainId} (Base Mainnet)")
                            appendLine("Nonce:     ${proof.nonceHex}")
                            append("Signature: ${proof.signaturePrefix}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
