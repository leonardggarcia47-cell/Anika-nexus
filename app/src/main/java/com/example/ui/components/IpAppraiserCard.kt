package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.IpAppraisalEngine
import com.example.domain.IpAppraisalInput
import com.example.domain.IpAppraisalReport
import com.example.domain.IpCategory
import com.example.domain.IpQualityGrade
import com.example.domain.SplitTier

@Composable
fun IpAppraiserCard(
    activeSplitTier: SplitTier,
    onCapitalizeToVault: (IpAppraisalReport) -> Unit,
    onAskGeminiAppraisalRationale: (IpAppraisalReport) -> Unit,
    isAskingGemini: Boolean,
    geminiRationale: String?,
    modifier: Modifier = Modifier
) {
    var titleInput by remember { mutableStateOf("Anika Master Catalog (ISRC US-ANI-26-00401)") }
    var selectedCategory by remember { mutableStateOf(IpCategory.MUSIC_CATALOG) }
    var annualGrossText by remember { mutableStateOf("37500") }
    var valuationMultiple by remember { mutableFloatStateOf(12.0f) }
    var selectedGrade by remember { mutableStateOf(IpQualityGrade.AAA) }
    var syncLicensingUpside by remember { mutableStateOf(true) }
    var desiredUnitPriceText by remember { mutableStateOf("45.0") }
    var customSymbolInput by remember { mutableStateOf("ANIKA-IP") }

    val report by remember(
        titleInput,
        selectedCategory,
        annualGrossText,
        valuationMultiple,
        selectedGrade,
        syncLicensingUpside,
        desiredUnitPriceText,
        customSymbolInput,
        activeSplitTier
    ) {
        derivedStateOf {
            val gross = annualGrossText.toDoubleOrNull() ?: 25000.0
            val unitPrice = desiredUnitPriceText.toDoubleOrNull() ?: 45.0
            val input = IpAppraisalInput(
                title = titleInput,
                category = selectedCategory,
                annualGrossRoyaltyUsd = gross,
                valuationMultiple = valuationMultiple.toDouble(),
                qualityGrade = selectedGrade,
                syncLicensingUpside = syncLicensingUpside,
                desiredUnitPriceUsd = unitPrice,
                customTokenSymbol = customSymbolInput
            )
            IpAppraisalEngine.appraise(input, activeSplitTier)
        }
    }

    TerminalCard(
        modifier = modifier.testTag("ip_appraiser_card"),
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Calculate,
                    contentDescription = stringResource(R.string.appraiser_title),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.appraiser_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            StatusPill(label = "BUILT-IN APPRAISER", tone = StatusTone.VOLT)
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Algorithmic appraisal for IP in the vault: royalty multiples, quality weighting, sync licensing upside, and optimal token supply.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            label = { Text("IP Asset Title / Catalog Description") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appraiser_title_input")
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "IP CATEGORY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IpCategory.values().take(3).forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = cat
                        valuationMultiple = cat.defaultMultiple.toFloat()
                        desiredUnitPriceText = cat.defaultUnitPrice.toString()
                        customSymbolInput = "${cat.defaultSymbolPrefix}-IP"
                    },
                    label = { Text(cat.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IpCategory.values().drop(3).forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = cat
                        valuationMultiple = cat.defaultMultiple.toFloat()
                        desiredUnitPriceText = cat.defaultUnitPrice.toString()
                        customSymbolInput = "${cat.defaultSymbolPrefix}-IP"
                    },
                    label = { Text(cat.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = annualGrossText,
                onValueChange = { annualGrossText = it },
                label = { Text("Annual Gross Royalty ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("appraiser_gross_input")
            )
            OutlinedTextField(
                value = customSymbolInput,
                onValueChange = { customSymbolInput = it.uppercase() },
                label = { Text("tokenSymbol") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("appraiser_symbol_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Valuation Multiple: ${String.format(java.util.Locale.US, "%.1fx", valuationMultiple)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Base Multiple: ${formatUsd(report.baseMultipleValuationUsd)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = valuationMultiple,
            onValueChange = { valuationMultiple = it },
            valueRange = 1.0f..25.0f,
            steps = 23,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appraiser_multiple_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sync & Commercial Licensing Upside (+25%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Film, TV, and brand commercial licensing accelerator",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = syncLicensingUpside,
                onCheckedChange = { syncLicensingUpside = it },
                modifier = Modifier.testTag("appraiser_sync_switch")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "QUALITY / RISK GRADE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IpQualityGrade.values().forEach { grade ->
                FilterChip(
                    selected = selectedGrade == grade,
                    onClick = { selectedGrade = grade },
                    label = { Text("${grade.code} (${grade.multiplier}x)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = desiredUnitPriceText,
            onValueChange = { desiredUnitPriceText = it },
            label = { Text("Desired Token Unit Price USD ($)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appraiser_unit_price_input")
        )

        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "APPRAISED INTELLECTUAL PROPERTY VALUE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatUsd(report.appraisedValuationUsd),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    StatusPill(label = "${selectedGrade.code} RATED", tone = StatusTone.SUCCESS)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "TOKEN SUPPLY",
                        value = "${String.format(java.util.Locale.US, "%,.0f", report.recommendedTokenSupply)} ${report.tokenSymbol}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "TOKEN UNIT PRICE",
                        value = formatUsd(report.tokenUnitPriceUsd),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "EST. MONTHLY YIELD",
                        value = formatUsd(report.monthlyEstimatedYieldUsd),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "TOTAL TOKEN VALUE",
                        value = formatUsd(report.totalTokenValueUsd),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Split Tier (${report.splitBreakdown.tier.shortLabel}):\n" +
                        "• Leonard G. Garcia (${report.splitBreakdown.tier.leonardPct}%): ${formatUsd(report.splitBreakdown.leonardValuationShareUsd)}\n" +
                        "• Anika Inc (${report.splitBreakdown.tier.anikaPct}%): ${formatUsd(report.splitBreakdown.anikaValuationShareUsd)}" +
                        if (report.splitBreakdown.tier.googlePlatformPct > 0.0) {
                            "\n• Google Cloud & AI Reserve (${report.splitBreakdown.tier.googlePlatformPct}%): ${formatUsd(report.splitBreakdown.googlePlatformValuationShareUsd)}"
                        } else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SHA-256 Digest: ${report.sha256ManifestDigest.take(24)}...",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onCapitalizeToVault(report) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 52.dp)
                    .testTag("capitalize_appraised_asset_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.RocketLaunch,
                    contentDescription = "Capitalize to Vault"
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Capitalize to Vault")
            }

            OutlinedButton(
                onClick = { onAskGeminiAppraisalRationale(report) },
                enabled = !isAskingGemini,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("ask_gemini_appraisal_button")
            ) {
                if (isAskingGemini) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Gemini AI Appraisal Memo",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gemini Audit")
            }
        }

        if (geminiRationale != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_appraisal_memo_box"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GEMINI 3.8 FLASH APPRAISAL AUDIT MEMO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Audited",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = geminiRationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
