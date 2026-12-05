package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FinancialInstrumentEntity
import com.example.domain.ComplianceCheckResult
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.TransferActionType
import com.example.ui.FinancialInstrumentsUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstrumentFactoryTab(
    isBusy: Boolean,
    onCreateInstrument: (
        marketDivision: InstrumentMarketDivision,
        family: InstrumentFamily,
        title: String,
        principalDollars: String,
        aprPercent: String,
        currency: String,
        paymentTerms: String,
        issuerName: String,
        issuerVerified: Boolean,
        payeeName: String,
        draweeName: String,
        externalReference: String,
        invoiceRef: String,
        collateralRefId: String,
        collateralDescription: String,
        collateralValueDollars: String,
        pledgeCollateralNow: Boolean,
        hasSecurityAgreement: Boolean,
        hasUcc1FilingRef: Boolean,
        isUnconditional: Boolean,
        isPayableToOrderOrBearer: Boolean,
        hasNoExtraUndertaking: Boolean,
        signerName: String,
        kycAmlVerified: Boolean,
        termDaysText: String,
        notes: String
    ) -> Unit
) {
    var divisionName by rememberSaveable { mutableStateOf(InstrumentMarketDivision.ANIKA_PROPRIETARY.name) }
    var familyName by rememberSaveable { mutableStateOf(InstrumentFamily.PROMISSORY_NOTE.name) }
    var title by rememberSaveable { mutableStateOf("") }
    var principal by rememberSaveable { mutableStateOf("") }
    var apr by rememberSaveable { mutableStateOf("0.00") }
    var termDays by rememberSaveable { mutableStateOf("90") }
    var currency by rememberSaveable { mutableStateOf("USD") }
    var paymentTerms by rememberSaveable { mutableStateOf("Fixed principal + simple interest at maturity") }
    var issuerName by rememberSaveable { mutableStateOf("ANIKA INC") }
    var issuerVerified by rememberSaveable { mutableStateOf(true) }
    var payeeName by rememberSaveable { mutableStateOf("") }
    var draweeName by rememberSaveable { mutableStateOf("") }
    var externalRef by rememberSaveable { mutableStateOf("") }
    var invoiceRef by rememberSaveable { mutableStateOf("") }
    var collateralRef by rememberSaveable { mutableStateOf("") }
    var collateralDesc by rememberSaveable { mutableStateOf("") }
    var collateralVal by rememberSaveable { mutableStateOf("") }
    var pledgeNow by rememberSaveable { mutableStateOf(false) }
    var hasSecAgreement by rememberSaveable { mutableStateOf(false) }
    var hasUcc1 by rememberSaveable { mutableStateOf(false) }
    var isUnconditional by rememberSaveable { mutableStateOf(true) }
    var isOrderOrBearer by rememberSaveable { mutableStateOf(true) }
    var hasNoExtra by rememberSaveable { mutableStateOf(true) }
    var signerName by rememberSaveable { mutableStateOf("") }
    var kycAml by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf("") }

    val division = InstrumentMarketDivision.fromString(divisionName)
    val family = InstrumentFamily.fromString(familyName)
    val previewPrincipal = FinancialInstrumentEngine.dollarsToCents(principal) ?: 0L
    val previewCollateral = FinancialInstrumentEngine.dollarsToCents(collateralVal) ?: 0L
    val nowMs = remember { System.currentTimeMillis() }
    val previewTerm = (termDays.toLongOrNull() ?: 90L).coerceAtLeast(0L)
    val liveCompliance = remember(
        family, division, issuerName, issuerVerified, payeeName, draweeName, previewPrincipal,
        currency, isUnconditional, isOrderOrBearer, hasNoExtra, previewTerm, signerName,
        collateralRef, previewCollateral, hasSecAgreement, hasUcc1, kycAml
    ) {
        FinancialInstrumentEngine.evaluateUccCompliance(
            family = family,
            marketDivision = division,
            issuerName = issuerName.trim(),
            issuerVerified = issuerVerified,
            payeeName = payeeName.trim(),
            draweeName = draweeName.trim(),
            principalCents = previewPrincipal,
            currency = currency.trim().ifBlank { "USD" },
            isUnconditional = isUnconditional,
            isPayableToOrderOrBearer = isOrderOrBearer,
            hasNoExtraUndertaking = hasNoExtra,
            maturityDateMs = nowMs + previewTerm * 86_400_000L,
            issueDateMs = nowMs,
            hasESignature = signerName.isNotBlank(),
            collateralRefId = collateralRef.trim(),
            collateralValueCents = previewCollateral,
            hasSecurityAgreement = hasSecAgreement,
            hasUcc1FilingRef = hasUcc1,
            kycAmlVerified = kycAml,
            hasBaseTokenRepresentation = false
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_instrument_factory"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ANIKA INSTRUMENT FACTORY",
                subtitle = "Create ANIKA INC proprietary or third-party external drafts · zero preloaded fake items"
            )
        }
        item {
            TerminalCard {
                Text("1. Market Division", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InstrumentMarketDivision.entries.forEach { div ->
                        FilterChip(
                            selected = division == div,
                            onClick = {
                                divisionName = div.name
                                if (div == InstrumentMarketDivision.ANIKA_PROPRIETARY && issuerName.isBlank()) {
                                    issuerName = "ANIKA INC"
                                } else if (div == InstrumentMarketDivision.THIRD_PARTY_EXTERNAL && issuerName == "ANIKA INC") {
                                    issuerName = ""
                                }
                            },
                            label = { Text(div.label) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_div_${div.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("2. Instrument Family (4 Traditional + 6 ANIKA Proprietary)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InstrumentFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = family == fam,
                            onClick = { familyName = fam.name },
                            label = { Text(fam.displayName) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_fam_${fam.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = family.defaultNegotiabilityNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = PendingAmber
                )
            }
        }
        item {
            TerminalCard {
                Text("3. Principal, Terms & Parties", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Instrument Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_title")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = principal,
                        onValueChange = { principal = it },
                        label = { Text("Principal ($) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("input_inst_principal")
                    )
                    OutlinedTextField(
                        value = apr,
                        onValueChange = { apr = it },
                        label = { Text("APR %") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f).testTag("input_inst_apr")
                    )
                    OutlinedTextField(
                        value = termDays,
                        onValueChange = { termDays = it },
                        label = { Text("Term (d)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.75f).testTag("input_inst_term")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase().take(6) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f).testTag("input_inst_currency")
                    )
                    OutlinedTextField(
                        value = externalRef,
                        onValueChange = { externalRef = it },
                        label = { Text("External Ref / Series") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("input_inst_ext_ref")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = issuerName,
                    onValueChange = { issuerName = it },
                    label = { Text("Issuer / Maker Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_issuer")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = payeeName,
                    onValueChange = { payeeName = it },
                    label = { Text("Payee / Initial Holder *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_payee")
                )
                if (family.requiresDrawee) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draweeName,
                        onValueChange = { draweeName = it },
                        label = { Text("Drawee Name (Required for ${family.displayName}) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_inst_drawee")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = invoiceRef,
                    onValueChange = { invoiceRef = it },
                    label = { Text("Invoice / Trade Reference (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_invoice")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = paymentTerms,
                    onValueChange = { paymentTerms = it },
                    label = { Text("Payment Terms") },
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_terms")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = signerName,
                    onValueChange = { signerName = it },
                    label = { Text("Maker Electronic Signature Name (SHA-256 hashed)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_signer")
                )
            }
        }
        if (family.supportsCollateral) {
            item {
                TerminalCard {
                    Text("4. Optional UCC Art. 9 Collateral", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = collateralRef,
                        onValueChange = { collateralRef = it },
                        label = { Text("Unique Collateral Asset Ref ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_col_ref")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = collateralVal,
                        onValueChange = { collateralVal = it },
                        label = { Text("Collateral Valuation ($) — non-cash") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_col_val")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = collateralDesc,
                        onValueChange = { collateralDesc = it },
                        label = { Text("Collateral Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_col_desc")
                    )
                    LabeledCheckRow("Lock collateral immediately (blocks double-pledging)", pledgeNow, "chk_pledge_now") { pledgeNow = it }
                    LabeledCheckRow("Authenticated security agreement on file", hasSecAgreement, "chk_sec_agree") { hasSecAgreement = it }
                    LabeledCheckRow("UCC-1 financing statement filed / perfected", hasUcc1, "chk_ucc1") { hasUcc1 = it }
                }
            }
        }
        item {
            TerminalCard {
                Text("5. UCC § 3-104 & Governance Attestations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LabeledCheckRow("Unconditional promise or order to pay", isUnconditional, "chk_uncond") { isUnconditional = it }
                LabeledCheckRow("Payable to order of payee or bearer", isOrderOrBearer, "chk_order") { isOrderOrBearer = it }
                LabeledCheckRow("No extraneous undertakings beyond § 3-104(a)(3)", hasNoExtra, "chk_no_extra") { hasNoExtra = it }
                LabeledCheckRow("Issuer signing authority verified", issuerVerified, "chk_issuer_ver") { issuerVerified = it }
                LabeledCheckRow("Manual KYC / AML & sanctions screening completed", kycAml, "chk_kyc_aml") { kycAml = it }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Legal / Operational Notes") },
                    modifier = Modifier.fillMaxWidth().testTag("input_inst_notes")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Classification:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = liveCompliance.classification.label,
                        tone = if (liveCompliance.classification.isNegotiableCandidate) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Art. 3 checks passed: ${liveCompliance.art3Checks.count { it.passed }}/${liveCompliance.art3Checks.size} · Ready for issuance: ${if (liveCompliance.isReadyForIssuance) "YES" else "PENDING"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispLabel,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    enabled = !isBusy,
                    onClick = {
                        onCreateInstrument(
                            division, family, title, principal, apr, currency, paymentTerms,
                            issuerName, issuerVerified, payeeName, draweeName, externalRef, invoiceRef,
                            collateralRef, collateralDesc, collateralVal, pledgeNow, hasSecAgreement, hasUcc1,
                            isUnconditional, isOrderOrBearer, hasNoExtra, signerName, kycAml, termDays, notes
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_instrument_draft")
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = "Create instrument draft", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Instrument Draft (SHA-256 Fingerprinted)")
                }
            }
        }
    }
}

@Composable
fun ValidationAndRegistryTab(
    state: FinancialInstrumentsUiState,
    onSetDivisionFilter: (InstrumentMarketDivision?) -> Unit,
    onSelectInstrument: (String) -> Unit,
    onAdvanceLifecycle: (String, InstrumentLifecycleState, String, String) -> Unit,
    onReleaseCollateral: (String, String, String) -> Unit,
    onSyncFirestore: () -> Unit,
    onRequestGeminiReview: (FinancialInstrumentEntity) -> Unit
) {
    var operatorName by rememberSaveable { mutableStateOf("Leonard Garcia") }
    var releaseRationale by rememberSaveable { mutableStateOf("") }
    val selected = state.selectedInstrument

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_validation_registry"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "VALIDATION & REGISTRY",
                subtitle = "${state.filteredInstruments.size} instrument(s) shown · duplicate fingerprints blocked"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.divisionFilter == null,
                    onClick = { onSetDivisionFilter(null) },
                    label = { Text("ALL") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("filter_div_all")
                )
                FilterChip(
                    selected = state.divisionFilter == InstrumentMarketDivision.ANIKA_PROPRIETARY,
                    onClick = { onSetDivisionFilter(InstrumentMarketDivision.ANIKA_PROPRIETARY) },
                    label = { Text("ANIKA") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("filter_div_anika")
                )
                FilterChip(
                    selected = state.divisionFilter == InstrumentMarketDivision.THIRD_PARTY_EXTERNAL,
                    onClick = { onSetDivisionFilter(InstrumentMarketDivision.THIRD_PARTY_EXTERNAL) },
                    label = { Text("3RD PARTY") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("filter_div_ext")
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = operatorName,
                    onValueChange = { operatorName = it },
                    label = { Text("Operator Identity") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("input_registry_operator")
                )
                OutlinedButton(
                    onClick = onSyncFirestore,
                    enabled = !state.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_sync_fin_firestore")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Sync to Firestore", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cloud Sync")
                }
            }
        }
        if (state.filteredInstruments.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No instruments registered yet. Use the Factory tab to create an ANIKA INC proprietary or third-party instrument draft.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.filteredInstruments, key = { it.instrumentId }) { inst ->
                InstrumentRegistryCard(
                    instrument = inst,
                    isSelected = inst.instrumentId == selected?.instrumentId,
                    onSelect = { onSelectInstrument(inst.instrumentId) },
                    onQuickAdvance = { target ->
                        onAdvanceLifecycle(inst.instrumentId, target, operatorName, "Registry transition")
                    },
                    onRequestGeminiReview = { onRequestGeminiReview(inst) }
                )
            }
        }
        if (selected != null) {
            item {
                val assessment = remember(selected) {
                    FinancialInstrumentEngine.evaluateUccCompliance(
                        family = InstrumentFamily.fromString(selected.instrumentFamily),
                        marketDivision = InstrumentMarketDivision.fromString(selected.marketDivision),
                        issuerName = selected.issuerName,
                        issuerVerified = selected.issuerVerified,
                        payeeName = selected.payeeName,
                        draweeName = selected.draweeName,
                        principalCents = selected.principalCents,
                        currency = selected.currency,
                        isUnconditional = selected.isUnconditional,
                        isPayableToOrderOrBearer = selected.isPayableToOrderOrBearer,
                        hasNoExtraUndertaking = selected.hasNoExtraUndertaking,
                        maturityDateMs = selected.maturityDateMs,
                        issueDateMs = selected.issueDateMs,
                        hasESignature = selected.eSignatureHash.isNotBlank(),
                        collateralRefId = selected.collateralRefId,
                        collateralValueCents = selected.collateralValueCents,
                        hasSecurityAgreement = selected.hasSecurityAgreement,
                        hasUcc1FilingRef = selected.hasUcc1FilingRef,
                        kycAmlVerified = selected.kycAmlVerified,
                        hasBaseTokenRepresentation = selected.baseContractAddress.isNotBlank()
                    )
                }
                TerminalCard(highlightBorder = true) {
                    Text(
                        text = "UCC ART. 3 & 9 CHECKLIST · ${selected.instrumentId}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    assessment.art3Checks.forEach { ComplianceRow(it) }
                    if (assessment.art9Checks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = HairlineBorder)
                        Spacer(modifier = Modifier.height(6.dp))
                        assessment.art9Checks.forEach { ComplianceRow(it) }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    assessment.governanceChecks.forEach { ComplianceRow(it) }
                    assessment.warnings.forEach { warn ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("• $warn", style = MaterialTheme.typography.labelSmall, color = PendingAmber)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(assessment.tokenVsLegalClaimNotice, style = MaterialTheme.typography.labelSmall, color = CrispLabel)
                    if (selected.isCollateralPledged) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = HairlineBorder)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Authorized Collateral Release (${selected.collateralRefId})", style = MaterialTheme.typography.labelMedium, color = AlertCrimson, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = releaseRationale,
                            onValueChange = { releaseRationale = it },
                            label = { Text("Release rationale (min 10 chars)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_collateral_release_rationale")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onReleaseCollateral(selected.instrumentId, operatorName, releaseRationale) },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_release_collateral")
                        ) { Text("Authorize Collateral Release") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransferExchangeTab(
    state: FinancialInstrumentsUiState,
    onSelectInstrument: (String) -> Unit,
    onRecordTransfer: (String, TransferActionType, String, String, String, String) -> Unit
) {
    val selected = state.selectedInstrument
    var actionName by rememberSaveable { mutableStateOf(TransferActionType.ENDORSEMENT_SPECIAL.name) }
    var toParty by rememberSaveable { mutableStateOf("") }
    var endorsementText by rememberSaveable { mutableStateOf("") }
    var signerName by rememberSaveable { mutableStateOf("") }
    var baseTxHash by rememberSaveable { mutableStateOf("") }
    val action = TransferActionType.fromString(actionName)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_transfer_exchange"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "TRANSFER & ENDORSEMENT EXCHANGE",
                subtitle = "Immutable holder chain · endorsements, assignments, acceptance & custody"
            )
        }
        item {
            TerminalCard {
                Text("Select Instrument", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                if (state.instruments.isEmpty()) {
                    Text("No instruments available yet.", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.instruments.forEach { inst ->
                            FilterChip(
                                selected = inst.instrumentId == selected?.instrumentId,
                                onClick = { onSelectInstrument(inst.instrumentId) },
                                label = { Text("${inst.instrumentId} (${inst.lifecycleState})") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_xfer_inst_${inst.instrumentId}")
                            )
                        }
                    }
                }
                if (selected != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Current holder: ${selected.currentHolderName} · State: ${selected.lifecycleState}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Transfer Action", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransferActionType.entries.forEach { act ->
                            FilterChip(
                                selected = action == act,
                                onClick = { actionName = act.name },
                                label = { Text(act.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_xfer_act_${act.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = toParty,
                        onValueChange = { toParty = it },
                        label = { Text("Transferee / Counterparty *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_xfer_to_party")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = endorsementText,
                        onValueChange = { endorsementText = it },
                        label = { Text("Endorsement / Assignment Wording") },
                        modifier = Modifier.fillMaxWidth().testTag("input_xfer_text")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = signerName,
                        onValueChange = { signerName = it },
                        label = { Text("Authorized Signer Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_xfer_signer")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = baseTxHash,
                        onValueChange = { baseTxHash = it },
                        label = { Text("Optional Base Tx Hash (0x + 64 hex)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_xfer_txhash")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        enabled = !state.isBusy,
                        onClick = { onRecordTransfer(selected.instrumentId, action, toParty, endorsementText, signerName, baseTxHash) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_record_transfer")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Record transfer", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Record ${action.label}")
                    }
                }
            }
        }
        item {
            Text(
                text = "IMMUTABLE TRANSFER CHAIN (${state.transfers.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(state.transfers, key = { it.id }) { xfer ->
            TerminalCard {
                Text("${xfer.instrumentId} · ${TransferActionType.fromString(xfer.actionType).label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("${xfer.fromParty} -> ${xfer.toParty}", style = MaterialTheme.typography.bodySmall)
                Text(xfer.endorsementText, style = MaterialTheme.typography.labelSmall, color = CrispLabel)
                Text(
                    text = "${formatTimestamp(xfer.timestampMs)} · Digest: ${xfer.auditDigest.take(14)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LabeledCheckRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ComplianceRow(check: ComplianceCheckResult) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = if (check.passed) "Passed" else "Attention required",
            tint = if (check.passed) ConfirmedEmerald else PendingAmber,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("${check.code}: ${check.title}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            Text(check.detail, style = MaterialTheme.typography.labelSmall, color = CrispLabel)
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
}
