package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.VerificationLogEntity
import com.example.domain.AnikaConstants
import com.example.domain.TxHashValidator
import com.example.ui.AnikaUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp

@Composable
fun VerifierAndQrScreen(
    uiState: AnikaUiState,
    onVerifierInputChanged: (String) -> Unit,
    onVerifyTransaction: (String) -> Unit,
    onClearLogs: () -> Unit,
    onRefreshQr: () -> Unit
) {
    val context = LocalContext.current
    val chain = uiState.chain
    var filterErrorsOnly by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val filteredLogs = remember(uiState.verificationLogs, filterErrorsOnly) {
        if (filterErrorsOnly) {
            uiState.verificationLogs.filter { !it.isSuccess }
        } else {
            uiState.verificationLogs
        }
    }

    fun launchUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = "Payment Terminal",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " NEXUS PAY · ${AnikaConstants.PAYMENT_TAG} (\$500)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${AnikaConstants.ORG_NAME} · ${AnikaConstants.ORG_LOCATION}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { launchUrl(AnikaConstants.CASH_APP_PAY_URL) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .testTag("pay_cash_app_button")
                    ) {
                        Text("CASH APP\n\$500")
                    }
                    Button(
                        onClick = { launchUrl(AnikaConstants.PAYPAL_PAY_URL) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .testTag("pay_paypal_button")
                    ) {
                        Text("PAYPAL\n\$500")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { launchUrl(AnikaConstants.VENMO_PAY_URL) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .testTag("pay_venmo_button")
                    ) {
                        Text("VENMO\n\$500")
                    }
                    OutlinedButton(
                        onClick = { launchUrl(AnikaConstants.GOOGLE_PAY_URL) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .testTag("pay_google_pay_button")
                    ) {
                        Text("GOOGLE PAY\n\$500")
                    }
                }
            }
        }

        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = "Local Wi-Fi QR Pay",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = " LOCAL WIFI QR PAY",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshQr,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Rescan local IPv4",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Rescan IP")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Local IPv4: ${chain.localIpv4} · garcia-holdings.local",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = chain.localPayUrl,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    chain.qrBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR code for ${chain.localPayUrl}",
                            modifier = Modifier
                                .size(210.dp)
                                .background(MaterialTheme.colorScheme.secondary)
                                .padding(8.dp)
                                .testTag("local_wifi_qr_image")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Nexus Pay URI", chain.localPayUrl)
                        )
                        copiedNotice = "Copied ${chain.localPayUrl}"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("copy_pay_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy Nexus Pay URL",
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("COPY LOCAL PAY URI")
                }
                copiedNotice?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            TerminalCard {
                Text(
                    text = "BASESCAN TX VERIFIER (verify_base_transaction)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rejects any input not 66 chars starting with 0x. Logs every Base Mainnet RPC response below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = chain.verifierInput,
                    onValueChange = onVerifierInputChanged,
                    label = { Text("Transaction Hash (0x + 64 hex)") },
                    isError = chain.verifierError != null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verifier_hash_input")
                )
                if (chain.verifierError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = chain.verifierError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("verifier_error_text")
                    )
                }
                if (chain.verifierMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = chain.verifierMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onVerifyTransaction(chain.verifierInput) },
                        enabled = !chain.isVerifyingTx,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("verify_tx_button")
                    ) {
                        if (chain.isVerifyingTx) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Verify transaction on Base",
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("VERIFY")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (TxHashValidator.isValidBaseTxHash(chain.verifierInput)) {
                                launchUrl("https://basescan.org/tx/${chain.verifierInput.trim()}")
                            } else {
                                onVerifyTransaction(chain.verifierInput)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("open_verifier_basescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open hash in BaseScan",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("BASESCAN")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "VerificationLogger",
                subtitle = "Real-time eth_getTransactionReceipt call audit stream",
                trailing = {
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear verification logs",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Clear")
                    }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !filterErrorsOnly,
                    onClick = { filterErrorsOnly = false },
                    label = { Text("All (${uiState.verificationLogs.size})") },
                    modifier = Modifier.testTag("filter_all_logs_chip")
                )
                FilterChip(
                    selected = filterErrorsOnly,
                    onClick = { filterErrorsOnly = true },
                    label = {
                        Text("Misses (${uiState.verificationLogs.count { !it.isSuccess }})")
                    },
                    modifier = Modifier.testTag("filter_error_logs_chip")
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No verification calls logged yet. Tap VERIFY above to inspect live Base Mainnet receipts.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                VerificationLogCard(log = log)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun VerificationLogCard(log: VerificationLogEntity) {
    var expanded by remember { mutableStateOf(false) }

    TerminalCard(
        modifier = Modifier
            .clickable { expanded = !expanded }
            .testTag("verification_log_card_${log.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = if (log.isSuccess) "CONFIRMED" else "MISS / ERROR",
                tone = if (log.isSuccess) StatusTone.SUCCESS else StatusTone.ERROR
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTimestamp(log.timestamp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse raw JSON" else "Expand raw JSON",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Input: ${log.inputHash}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Endpoint: ${log.rpcEndpoint}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        log.missReason?.let { reason ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Reason: $reason",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Raw JSON Response:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = log.rawResponse.take(1500),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(10.dp)
                )
            }
        }
    }
}
