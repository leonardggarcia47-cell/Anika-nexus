package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AuthorityTier
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.MetaMuseBackbone
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.domain.UccKnowledgeCatalog
import com.example.network.LegalSearchProvider
import com.example.ui.SuperBuildUiState
import com.example.ui.SuperBuildViewModel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperBuildOverviewTab(
    state: SuperBuildUiState,
    vm: SuperBuildViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                label = "Services",
                value = "${MetaMuseBackbone.canonicalServiceRegistry.size}",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "UCC Art.",
                value = "${state.legalArticles.size}/14",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Operating Cash",
                value = FinancialInstrumentEngine.formatUsdFromCents(state.biSnapshot.operatingCashCents),
                valueColor = ConfirmedEmerald,
                modifier = Modifier.weight(1.3f)
            )
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "COMMERCIAL OPERATIONS & INTER-APP BRIDGE", subtitle = "Separate deployable apps preserved via shared contracts")
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onNavigateToRoute("revenue_engine") },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_super_open_revenue_engine")
            ) {
                Text("OPEN REVENUE ENGINE v1.0 · ANIKA AI AUTOMATION", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::openInterAppJson, modifier = Modifier.testTag("btn_export_interapp_json")) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Contract JSON")
                }
                OutlinedButton(onClick = vm::openExecutiveReport, modifier = Modifier.testTag("btn_export_super_report")) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Executive Dossier")
                }
                OutlinedButton(onClick = vm::syncCasesToFirestore, modifier = Modifier.testTag("btn_super_sync_firestore")) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isSignedIn) "Sync Cloud" else "Cloud (Sign In)")
                }
            }
        }

        SectionHeader(title = "UNIFIED 12-SYSTEM ARCHITECTURE", subtitle = "Tap linked modules to jump directly to sibling screens")
        SuperBuildEcosystemGrid(
            nodes = SuperBuildIntelligenceEngine.unifiedArchitectureNodes,
            onNavigateToRoute = onNavigateToRoute
        )

        PhaseRolloutCard(phases = state.phases)
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UccKnowledgeTab(state: SuperBuildUiState, vm: SuperBuildViewModel) {
    var expandedCode by remember { mutableStateOf<String?>("12") }
    var c1 by remember { mutableStateOf(true) }
    var c2 by remember { mutableStateOf(true) }
    var c3 by remember { mutableStateOf(true) }
    var c4 by remember { mutableStateOf(true) }
    var c5 by remember { mutableStateOf(true) }
    var c6 by remember { mutableStateOf(false) }

    val query = state.articleQuery.trim().lowercase()
    val catalogArticles = remember(query) {
        if (query.isBlank()) UccKnowledgeCatalog.articles
        else UccKnowledgeCatalog.articles.filter {
            it.articleCode.lowercase().contains(query) ||
                it.title.lowercase().contains(query) ||
                it.waRcwChapter.lowercase().contains(query) ||
                it.scopeSummary.lowercase().contains(query)
        }
    }
    val selectedJurisdiction = UccKnowledgeCatalog.stateProfiles.firstOrNull {
        it.stateCode.equals(state.selectedStateCode, true)
    } ?: UccKnowledgeCatalog.stateProfiles.first()

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "MULTI-STATE UCC COMPARISON", subtitle = "Washington RCW Title 62A primary + 6 key states")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UccKnowledgeCatalog.stateProfiles.forEach { sp ->
                    FilterChip(
                        selected = sp.stateCode == selectedJurisdiction.stateCode,
                        onClick = { vm.selectStateCode(sp.stateCode) },
                        label = { Text(sp.stateCode) },
                        modifier = Modifier.testTag("chip_state_${sp.stateCode}")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("${selectedJurisdiction.stateName} — ${selectedJurisdiction.statutoryCodification}", style = MaterialTheme.typography.titleSmall, color = ElectricVolt, fontWeight = FontWeight.Bold)
            Text("UCC-1 Office: ${selectedJurisdiction.ucc1FilingOffice}", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
            Text("Article 6 (Bulk Sales): ${selectedJurisdiction.article6Status}", style = MaterialTheme.typography.bodySmall, color = PendingAmber)
            Text("Article 12 (CERs): ${selectedJurisdiction.article12Status} (${selectedJurisdiction.article12EffectiveDate})", style = MaterialTheme.typography.bodySmall, color = ConfirmedEmerald)
            Text("UETA Adopted: ${if (selectedJurisdiction.uetaAdopted) "Yes" else "No (state e-sign statute)"}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            Text(selectedJurisdiction.keyVariations, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            Text(selectedJurisdiction.primaryLegislatureUrl, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ElectricVolt)
        }

        OutlinedTextField(
            value = state.articleQuery,
            onValueChange = vm::setArticleQuery,
            label = { Text("Search 14 UCC Articles (e.g., 3, 6, 9, 12, CER, RCW)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_ucc_search")
        )

        catalogArticles.forEach { art ->
            val isExpanded = expandedCode == art.articleCode
            val statusTone = when (art.officialStatus) {
                "REPEALED_MAJORITY" -> StatusTone.WARNING
                "AMENDED_2022" -> StatusTone.VOLT
                else -> StatusTone.SUCCESS
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (isExpanded) ElectricVolt.copy(alpha = 0.6f) else HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedCode = if (isExpanded) null else art.articleCode }
                    .testTag("ucc_article_${art.articleCode}")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("UCC Art. ${art.articleCode} · ${art.title}", style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.Bold)
                            Text("${art.waRcwChapter} · ${art.effectiveDateNote}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                        }
                        StatusPill(label = art.officialStatus, tone = statusTone)
                        Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Toggle Article ${art.articleCode}", tint = BrightSilver)
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HorizontalDivider(color = HairlineBorder)
                            Text(art.scopeSummary, style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                            Text("Key Sections: ${art.keySections.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = ElectricVolt)
                            Text("Official Comments: ${art.officialCommentHighlights}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                            Text("Federal Regs: ${art.relatedFederalRegulations.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                            Text("WA Variations: ${art.waSpecificDifferences}", style = MaterialTheme.typography.bodySmall, color = PendingAmber)
                            Text("Primary: ${art.officialSourceUrl}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                            Text("WA RCW: ${art.waSourceUrl}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                        }
                    }
                }
            }
        }

        val readiness = SuperBuildIntelligenceEngine.evaluateArticle12CerReadiness(c1, c2, c3, c4, c5, c6)
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "ARTICLE 12 CER & POST-QUANTUM READINESS", subtitle = "RCW 62A.12-105 control & NIST FIPS 203/204 review")
            Spacer(Modifier.height(6.dp))
            val toggles = listOf(
                Triple("Electronic medium (§ 12-102)", c1) { v: Boolean -> c1 = v },
                Triple("Avail substantially all benefit (§ 12-105)", c2) { v: Boolean -> c2 = v },
                Triple("Exclude others from benefit (§ 12-105)", c3) { v: Boolean -> c3 = v },
                Triple("Exclusive transfer power (§ 12-105)", c4) { v: Boolean -> c4 = v },
                Triple("Readily identifiable controller", c5) { v: Boolean -> c5 = v },
                Triple("No unilateral admin burn/override key", c6) { v: Boolean -> c6 = v }
            )
            toggles.forEach { (label, checked, onChange) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
                    Checkbox(checked = checked, onCheckedChange = onChange)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                }
            }
            StatusPill(
                label = if (readiness.isEligibleStructure) "CER STRUCTURE ELIGIBLE (ATTORNEY REVIEW REQ.)" else "INCOMPLETE CONTROL ELEMENTS",
                tone = if (readiness.isEligibleStructure) StatusTone.SUCCESS else StatusTone.WARNING
            )
            Spacer(Modifier.height(6.dp))
            Text(readiness.postQuantumReadinessNote, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            Text(readiness.tetheringDisclaimer, style = MaterialTheme.typography.labelSmall, color = PendingAmber)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoisLegalResearchTab(state: SuperBuildUiState, vm: SuperBuildViewModel) {
    var provider by remember { mutableStateOf(LegalSearchProvider.FEDERAL_REGISTER) }
    var searchQuery by remember { mutableStateOf("UCC Article 9 secured transaction") }
    var citLabel by remember { mutableStateOf("RCW 62A.12-105") }
    var citUrl by remember { mutableStateOf("https://app.leg.wa.gov/rcw/default.aspx?cite=62A.12") }
    var aiQuestion by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "LOIS LIVE LEGAL RESEARCH", subtitle = "Keyless HTTPS official APIs · zero fabricated citations")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LegalSearchProvider.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = { provider = p },
                        label = { Text(p.label) },
                        modifier = Modifier.testTag("chip_provider_${p.name}")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Statutory / regulatory / case query") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_lois_query")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.runLiveLegalSearch(searchQuery, provider) },
                enabled = !state.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_run_lois_search")
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("RUN LIVE HTTPS SEARCH", fontWeight = FontWeight.Bold)
            }

            state.liveSearchResponse?.let { resp ->
                Spacer(Modifier.height(10.dp))
                if (resp.errorMessage != null && resp.hits.isEmpty()) {
                    Text(resp.errorMessage, style = MaterialTheme.typography.bodySmall, color = PendingAmber)
                }
                resp.hits.forEach { hit ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                AuthorityTierBadge(tier = hit.authorityTier)
                                Text(hit.datePublished, style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                            }
                            Text(hit.title, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.SemiBold)
                            Text("${hit.citation} · ${hit.jurisdiction}", style = MaterialTheme.typography.labelSmall, color = ElectricVolt)
                            if (hit.excerpt.isNotBlank()) {
                                Text(hit.excerpt, style = MaterialTheme.typography.bodySmall, color = BrightSilver, maxLines = 4)
                            }
                            Text(hit.canonicalUrl, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                            OutlinedButton(onClick = { vm.saveLegalHit(hit) }) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save to Local Case Library")
                            }
                        }
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "CITATION URL PROVENANCE VERIFIER", subtitle = "Checks HTTPS & official statutory/judicial host allowlist")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = citLabel, onValueChange = { citLabel = it }, label = { Text("Citation label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = citUrl, onValueChange = { citUrl = it }, label = { Text("Canonical HTTPS source URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.verifyAndLogCitation(citLabel, citUrl) },
                modifier = Modifier.fillMaxWidth().testTag("btn_verify_citation")
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Verify & Log Citation")
            }
            state.lastCitationCheck?.let { check ->
                Spacer(Modifier.height(8.dp))
                AuthorityTierBadge(tier = check.assignedTier)
                Spacer(Modifier.height(4.dp))
                Text(check.reason, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "GEMINI 4-TIER LEGAL RESEARCH MEMO", subtitle = "AI interpretation strictly partitioned from primary law")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = aiQuestion,
                onValueChange = { aiQuestion = it },
                label = { Text("Commercial law question (${state.selectedStateCode})") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("input_lois_ai_question")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.runLoisGeminiMemo(aiQuestion, state.selectedStateCode) },
                enabled = !state.isGeneratingAi,
                colors = ButtonDefaults.buttonColors(containerColor = ConfirmedEmerald, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_run_lois_ai_memo")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.isGeneratingAi) "GENERATING 4-TIER MEMO..." else "GENERATE 4-TIER MEMO", fontWeight = FontWeight.Bold)
            }
        }

        SectionHeader(title = "SAVED LEGAL AUTHORITIES (${state.savedCases.size})", subtitle = "Stored locally with canonical URL uniqueness")
        if (state.savedCases.isEmpty()) {
            Text("No authorities saved yet. Run a live search above — zero mock cases are preloaded.", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
        } else {
            state.savedCases.forEach { c ->
                TerminalCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        AuthorityTierBadge(tier = AuthorityTier.fromString(c.authorityTier))
                        Text(c.sourceName, style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(c.title, style = MaterialTheme.typography.titleSmall, color = CrispLabel, fontWeight = FontWeight.SemiBold)
                    Text("${c.citation} · ${c.jurisdiction} · ${c.datePublished}", style = MaterialTheme.typography.labelSmall, color = ElectricVolt)
                    Text(c.canonicalUrl, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
