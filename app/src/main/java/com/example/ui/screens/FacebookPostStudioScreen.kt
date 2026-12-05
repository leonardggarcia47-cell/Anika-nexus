package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.domain.FacebookPostDraft
import com.example.domain.FacebookPostEngine
import com.example.domain.FacebookPostTone
import com.example.ui.AnikaUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacebookPostStudioScreen(
    uiState: AnikaUiState
) {
    val context = LocalContext.current
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var selectedAssetTitle by remember { mutableStateOf("Sovereign Music Master #01") }
    var selectedCategory by remember { mutableStateOf("Music") }
    var selectedValuation by remember { mutableStateOf(250000.0) }
    var selectedTokenSymbol by remember { mutableStateOf("GUA01") }
    var selectedTone by remember { mutableStateOf(FacebookPostTone.VIRAL) }

    var isGenerating by remember { mutableStateOf(false) }
    var draft by remember {
        mutableStateOf(
            FacebookPostDraft(
                title = "Sovereign Music Master #01 (GUA01)",
                content = "🚀 Big Announcement from Anika Inc. & Garcia Sounds! We are thrilled to showcase our tokenized Music asset: *Sovereign Music Master #01* (GUA01) valued at \$250,000.00! Anchored on Base Mainnet (Chain 8453) with Google Cloud sovereign security. Check out the partner dossier today! 🔥📈\n\n#AnikaInc #GarciaSounds #BaseMainnet #Web3 #AIStudio #GoogleCloud #CryptoIP",
                hashtags = listOf("#AnikaInc", "#GarciaSounds", "#BaseMainnet", "#Web3", "#AIStudio"),
                tone = FacebookPostTone.VIRAL
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                                text = "AI STUDIO FACEBOOK POST STUDIO",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Generate viral social media announcements & investor pitches for Anika Inc. vault assets using Gemini AI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = "GEMINI 3.8", tone = StatusTone.VOLT)
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Select Asset & Tone",
                    subtitle = "Choose from your capitalized vault or enter custom metrics"
                )
            }

            item {
                TerminalCard {
                    Text(
                        text = "Asset Target",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.assets.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.assets.take(3).forEach { asset ->
                                OutlinedButton(
                                    onClick = {
                                        selectedAssetTitle = asset.title
                                        selectedCategory = asset.category
                                        selectedValuation = asset.valuationUsd
                                        selectedTokenSymbol = asset.tokenSymbol
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                ) {
                                    Text(asset.tokenSymbol, maxLines = 1)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = selectedAssetTitle,
                        onValueChange = { selectedAssetTitle = it },
                        label = { Text("Asset Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("fb_asset_title_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedTokenSymbol,
                            onValueChange = { selectedTokenSymbol = it },
                            label = { Text("Symbol") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("fb_token_symbol_input")
                        )
                        OutlinedTextField(
                            value = selectedValuation.toString(),
                            onValueChange = { selectedValuation = it.toDoubleOrNull() ?: 0.0 },
                            label = { Text("Valuation USD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("fb_valuation_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Post Tone & Style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FacebookPostTone.values().forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.label) },
                                modifier = Modifier.fillMaxWidth().testTag("fb_tone_chip_${tone.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            isGenerating = true
                            coroutineScope.launch {
                                val generated = FacebookPostEngine.generateFacebookPost(
                                    assetTitle = selectedAssetTitle,
                                    category = selectedCategory,
                                    valuationUsd = selectedValuation,
                                    tokenSymbol = selectedTokenSymbol,
                                    tone = selectedTone
                                )
                                draft = generated
                                isGenerating = false
                                Toast.makeText(context, "Facebook post generated successfully via Gemini!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isGenerating,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("generate_fb_post_button")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating with Gemini AI...")
                        } else {
                            Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate AI Facebook Post")
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Facebook Feed Preview",
                    subtitle = "Formatted preview ready for social publishing"
                )
            }

            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Anika Inc. & Garcia Sounds",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Just now · 🌍 Public · Base Mainnet 8453",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = draft.tone.label, tone = StatusTone.SUCCESS)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = draft.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(draft.content))
                                Toast.makeText(context, "Copied post to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("copy_fb_post_button")
                        ) {
                            Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, draft.content)
                                    type = "text/plain"
                                }
                                val shareIntent = Intent.createChooser(sendIntent, "Share Facebook Post")
                                context.startActivity(shareIntent)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_fb_post_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Publish / Share")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }
}
