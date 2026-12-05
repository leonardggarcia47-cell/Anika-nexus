package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.ui.AnikaUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd
import com.example.util.LocalNetworkQrUtils

@Composable
fun AssetQrGeneratorScreen(
    uiState: AnikaUiState,
    onSelectAssetForUpdate: (AssetEntity) -> Unit
) {
    var selectedAssetIdInput by remember { mutableStateOf("ANIKA-ASSET-001") }
    var qrContent by remember { mutableStateOf("anika://asset/update?id=ANIKA-ASSET-001&chain=8453") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(LocalNetworkQrUtils.generateQrBitmap(qrContent, 512)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ASSET QR GENERATOR & TARGETING",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Generate QR codes containing asset IDs for peer devices to scan and quickly target assets for capitalization updates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                StatusPill(label = "BASE MAINNET 8453 · PEER TARGETING", tone = StatusTone.VOLT)

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = selectedAssetIdInput,
                    onValueChange = { newVal ->
                        selectedAssetIdInput = newVal
                        qrContent = "anika://asset/update?id=$newVal&chain=8453"
                        qrBitmap = LocalNetworkQrUtils.generateQrBitmap(qrContent, 512)
                    },
                    label = { Text("Asset ID / Symbol / Identifier") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("asset_qr_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (qrBitmap != null) {
                        OutlinedCard(
                            modifier = Modifier.size(240.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap!!.asImageBitmap(),
                                    contentDescription = "Asset QR Code",
                                    modifier = Modifier.size(220.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = qrContent,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Registered Assets Quick QR",
                subtitle = "Tap any asset to generate its broadcast QR code for peer targeting"
            )
        }

        if (uiState.assets.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No registered assets found. Register assets or load presets in the Registry tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.assets) { asset ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(label = asset.tokenSymbol, tone = StatusTone.SUCCESS)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = asset.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Valuation: ${formatUsd(asset.valuationUsd)} · ID: ${asset.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                selectedAssetIdInput = "ASSET-${asset.id}-${asset.tokenSymbol}"
                                qrContent = "anika://asset/update?id=$selectedAssetIdInput&valuation=${asset.valuationUsd}&chain=8453"
                                qrBitmap = LocalNetworkQrUtils.generateQrBitmap(qrContent, 512)
                            },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.QrCode2, contentDescription = "Generate QR")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Generate QR")
                        }
                    }
                }
            }
        }
    }
}
