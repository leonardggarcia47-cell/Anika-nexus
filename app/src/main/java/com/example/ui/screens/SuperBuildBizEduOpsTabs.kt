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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AutonomousActionClass
import com.example.domain.ExtendedCommercialInstrumentCategory
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.ui.SuperBuildUiState
import com.example.ui.SuperBuildViewModel
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@Composable
fun BusinessIntelligenceTab(state: SuperBuildUiState, vm: SuperBuildViewModel) {
    val s = state.biSnapshot
    var mRev by remember { mutableStateOf("2970") }
    var mExp by remember { mutableStateOf("900") }
    var mGrowth by remember { mutableStateOf("10") }
    var entityName by remember { mutableStateOf("") }
    var entityType by remember { mutableStateOf("CORP") }
    var entityReg by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BiCashVsValuationCanvas(snapshot = s)

        val fmt = FinancialInstrumentEngine::formatUsdFromCents
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Operating Cash", fmt(s.operatingCashCents), valueColor = ConfirmedEmerald, modifier = Modifier.weight(1f))
            MetricTile("Restricted Cash", fmt(s.restrictedCashCents), valueColor = PendingAmber, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Realized Revenue", fmt(s.realizedRevenueCents), modifier = Modifier.weight(1f))
            MetricTile("Realized Expense", fmt(s.realizedExpensesCents), modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Net Operating Inc.", fmt(s.netOperatingIncomeCents), valueColor = if (s.netOperatingIncomeCents >= 0) ConfirmedEmerald else AlertCrimson, modifier = Modifier.weight(1f))
            MetricTile("Receivables (Unpaid)", fmt(s.receivablesCents), valueColor = ElectricVolt, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Payables", fmt(s.payablesCents), modifier = Modifier.weight(1f))
            MetricTile("Paper IP Assets", fmt(s.estimatedAssetsValuationCents), valueColor = PendingAmber, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Pledged Collateral", fmt(s.collateralValueCents), modifier = Modifier.weight(1f))
            MetricTile("Instrument Face", fmt(s.outstandingInstrumentsFaceCents), modifier = Modifier.weight(1f))
        }

        Button(
            onClick = vm::runBusinessAnalystGeminiBrief,
            enabled = !state.isGeneratingAi,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
            modifier = Modifier.fillMaxWidth().testTag("btn_bi_ai_brief")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (state.isGeneratingAi) "ANALYZING..." else "GENERATE GEMINI CFO BRIEF", fontWeight = FontWeight.Bold)
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "6-MONTH CASH-FLOW FORECAST", subtitle = "PROJECTED — NOT ACTUAL CASH")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = mRev, onValueChange = { mRev = it }, label = { Text("Mo. Rev $") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = mExp, onValueChange = { mExp = it }, label = { Text("Mo. Exp $") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = mGrowth, onValueChange = { mGrowth = it }, label = { Text("Growth %") }, singleLine = true, modifier = Modifier.weight(0.9f))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.recomputeForecast(mRev, mExp, mGrowth) },
                modifier = Modifier.fillMaxWidth().testTag("btn_update_forecast")
            ) { Text("Recalculate 6-Month Projection") }
            Spacer(Modifier.height(8.dp))
            state.cashFlowForecast.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(m.label, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = ElectricVolt)
                    Text("In ${fmt(m.projectedInflowCents)} / Out ${fmt(m.projectedOutflowCents)}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    Text(fmt(m.projectedEndingCashCents), style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = CrispLabel)
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "VALUATION SCENARIOS", subtitle = "ESTIMATE — NOT CASH OR BANKABLE COLLATERAL")
            Spacer(Modifier.height(6.dp))
            state.valuationScenarios.forEach { v ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(v.scenarioName, style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text(v.basisNote, style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    Text(fmt(v.estimatedEnterpriseValueCents), style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = PendingAmber)
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "BUSINESS ENTITY REGISTRY (${state.businessEntities.size})", subtitle = "Record legal entities & state registration refs")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = entityName, onValueChange = { entityName = it }, label = { Text("Legal entity name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = entityType, onValueChange = { entityType = it }, label = { Text("Type (CORP/LLC)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = entityReg, onValueChange = { entityReg = it }, label = { Text("State UBI / Reg #") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    vm.addBusinessEntity(entityName, entityType, state.selectedStateCode, entityReg, "")
                    entityName = ""; entityReg = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Business Entity") }
            state.businessEntities.forEach { e ->
                Text("• ${e.legalName} (${e.entityType} · ${e.jurisdictionState}) ${e.registrationRef}", style = MaterialTheme.typography.bodySmall, color = CrispLabel, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollateralAndWorkbenchTab(
    state: SuperBuildUiState,
    vm: SuperBuildViewModel,
    onOpenFinancialInstruments: () -> Unit
) {
    var assetRef by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("ANIKA INC") }
    var ownerEvidence by remember { mutableStateOf("") }
    var securedParty by remember { mutableStateOf("") }
    var valueDollars by remember { mutableStateOf("") }
    var juniorLien by remember { mutableStateOf(false) }

    var uccDebtor by remember { mutableStateOf("") }
    var uccAuthRef by remember { mutableStateOf("") }
    var uccDesc by remember { mutableStateOf("") }
    var uccFilingNum by remember { mutableStateOf("") }
    var uccSigned by remember { mutableStateOf(false) }

    var lienAsset by remember { mutableStateOf("") }
    var lienClaimant by remember { mutableStateOf("") }
    var lienVerifier by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "11 COMMERCIAL INSTRUMENT CATEGORIES", subtitle = "Bridged to live Financial Instruments & Universal Vault Engine")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExtendedCommercialInstrumentCategory.entries.forEach { cat ->
                    StatusPill(label = "${cat.displayName} (${cat.primaryUccArticles})", tone = StatusTone.NEUTRAL)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpenFinancialInstruments,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.fillMaxWidth().testTag("btn_open_instrument_workbench")
            ) { Text("LAUNCH FINANCIAL INSTRUMENTS & VAULTS", fontWeight = FontWeight.Bold) }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "COLLATERAL ASSIGNMENT (DOUBLE-PLEDGE GUARD)", subtitle = "Undisclosed duplicate pledges are strictly blocked")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = assetRef, onValueChange = { assetRef = it }, label = { Text("Unique Asset Ref ID (e.g., IP-001)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = owner, onValueChange = { owner = it }, label = { Text("Owner") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = ownerEvidence, onValueChange = { ownerEvidence = it }, label = { Text("Ownership Doc Ref") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = securedParty, onValueChange = { securedParty = it }, label = { Text("Secured Party") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = valueDollars, onValueChange = { valueDollars = it }, label = { Text("Encumbered USD") }, singleLine = true, modifier = Modifier.weight(0.8f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { juniorLien = !juniorLien }) {
                Checkbox(checked = juniorLien, onCheckedChange = { juniorLien = it })
                Text("Disclose authorized junior lien (required if asset already pledged)", style = MaterialTheme.typography.bodySmall, color = PendingAmber)
            }
            Button(
                onClick = {
                    vm.registerCollateralAssignment(assetRef, assetRef, owner, ownerEvidence, securedParty, "", valueDollars, state.selectedStateCode, juniorLien)
                },
                modifier = Modifier.fillMaxWidth().testTag("btn_register_collateral")
            ) { Text("Register Collateral Assignment (Non-Cash)") }

            state.collateralAssignments.forEach { c ->
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.assignmentId} · ${c.assetRefId} (Rank #${c.priorityRank})", style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${c.securedPartyName} · ${FinancialInstrumentEngine.formatUsdFromCents(c.encumberedValueCents)}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                    }
                    StatusPill(label = c.status, tone = if (c.status == "ACTIVE") StatusTone.WARNING else StatusTone.SUCCESS)
                }
                if (c.status == "ACTIVE") {
                    OutlinedButton(
                        onClick = { vm.releaseCollateralAssignment(c.assignmentId, "Leonard Garcia", "Authorized collateral release after obligation check") },
                        modifier = Modifier.padding(top = 4.dp)
                    ) { Text("Authorize Release") }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "UCC-1 SECURITY INTEREST PREP", subtitle = "Filing ≠ cash · internal entry ≠ legally perfected lien")
            Spacer(Modifier.height(4.dp))
            Text(SuperBuildIntelligenceEngine.UCC_FILING_NO_CASH_NOTICE, style = MaterialTheme.typography.labelSmall, color = PendingAmber)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = uccDebtor, onValueChange = { uccDebtor = it }, label = { Text("Exact Debtor Legal Name (§ 9-503)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = uccAuthRef, onValueChange = { uccAuthRef = it }, label = { Text("Debtor Authorization Ref (§ 9-509)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = uccDesc, onValueChange = { uccDesc = it }, label = { Text("Collateral Description (§ 9-108)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = uccFilingNum, onValueChange = { uccFilingNum = it }, label = { Text("External Filing # (blank if prep only)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { uccSigned = !uccSigned }) {
                Checkbox(checked = uccSigned, onCheckedChange = { uccSigned = it })
                Text("Authenticated Security Agreement signed (§ 9-203)", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
            }
            OutlinedButton(
                onClick = {
                    vm.registerSecurityInterestPrep(
                        state.collateralAssignments.firstOrNull()?.assignmentId.orEmpty(),
                        uccDebtor, securedParty.ifBlank { "ANIKA INC" }, state.selectedStateCode,
                        uccDesc, uccAuthRef, uccSigned,
                        if (uccFilingNum.isBlank()) "UCC1_PREP_ONLY" else "UCC1_FILED_EXTERNAL",
                        uccFilingNum
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("btn_save_ucc1_prep")
            ) { Text("Record UCC-1 Prep Sheet (${state.securityInterests.size})") }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "LIEN SEARCH RECORDS (${state.lienRecords.size})", subtitle = "Official secretary-of-state / DOL search evidence")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = lienAsset, onValueChange = { lienAsset = it }, label = { Text("Asset Ref ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = lienClaimant, onValueChange = { lienClaimant = it }, label = { Text("Claimant (or Clear)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = lienVerifier, onValueChange = { lienVerifier = it }, label = { Text("Verified By") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    vm.recordLienSearch(lienAsset, state.selectedStateCode, "WA Dept. of Licensing", "", lienClaimant, "0", if (lienClaimant.isBlank()) "CLEAR_SEARCH" else "ACTIVE", "", lienVerifier)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Log Lien Search Result") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EducationAndAutonomousOpsTab(state: SuperBuildUiState, vm: SuperBuildViewModel) {
    val curriculum = remember { SuperBuildIntelligenceEngine.buildEducationCurriculum() }
    var expandedMod by remember { mutableStateOf<String?>("EDU_01_COMM_LAW") }
    val selectedAnswers = remember { mutableStateMapOf<String, Map<Int, Int>>() }

    var taskTitle by remember { mutableStateOf("") }
    var taskClass by remember { mutableStateOf(AutonomousActionClass.RESEARCH_ANALYSIS) }
    var sentinelTarget by remember { mutableStateOf("Commercial Automation Agreement") }
    var sSigned by remember { mutableStateOf(true) }
    var sUnderlying by remember { mutableStateOf(true) }
    var sOwner by remember { mutableStateOf(true) }
    var sHuman by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = PendingAmber.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = PendingAmber, modifier = Modifier.size(18.dp))
                Text(SuperBuildIntelligenceEngine.EDUCATION_NON_LICENSE_NOTICE, style = MaterialTheme.typography.bodySmall, color = CrispLabel)
            }
        }

        SectionHeader(
            title = "AUTONOMOUS EDUCATION (${state.learningModules.count { it.completed }}/12)",
            subtitle = "Versioned curriculum with graded 80% pass quizzes"
        )
        curriculum.forEach { seed ->
            val entity = state.learningModules.firstOrNull { it.moduleId == seed.moduleId }
            val expanded = expandedMod == seed.moduleId
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (entity?.completed == true) ConfirmedEmerald.copy(alpha = 0.55f) else HairlineBorder),
                modifier = Modifier.fillMaxWidth().clickable { expandedMod = if (expanded) null else seed.moduleId }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.School, contentDescription = null, tint = ElectricVolt, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("${seed.subject}: ${seed.title}", style = MaterialTheme.typography.labelLarge, color = CrispLabel, fontWeight = FontWeight.SemiBold)
                                Text("v${entity?.versionNumber ?: 1} · Best: ${entity?.bestScorePercent ?: 0}% · Attempts: ${entity?.attemptsCount ?: 0}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                            }
                        }
                        StatusPill(label = if (entity?.completed == true) "PASSED" else "OPEN", tone = if (entity?.completed == true) StatusTone.SUCCESS else StatusTone.NEUTRAL)
                        Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = BrightSilver)
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = HairlineBorder)
                            Text("Case Study: ${seed.caseStudySummary}", style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                            Text("Exercise: ${seed.practicalExercise}", style = MaterialTheme.typography.bodySmall, color = BrightSilver)
                            Text("Source: ${seed.sourceCitation} (${seed.sourceUrl})", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ConfirmedEmerald)
                            val modMap = selectedAnswers[seed.moduleId].orEmpty()
                            seed.questions.forEachIndexed { qIdx, q ->
                                Text("Q${qIdx + 1}: ${q.prompt}", style = MaterialTheme.typography.labelMedium, color = ElectricVolt, modifier = Modifier.padding(top = 4.dp))
                                q.options.forEachIndexed { oIdx, opt ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedAnswers[seed.moduleId] = modMap + (qIdx to oIdx)
                                        }
                                    ) {
                                        RadioButton(selected = modMap[qIdx] == oIdx, onClick = { selectedAnswers[seed.moduleId] = modMap + (qIdx to oIdx) })
                                        Text(opt, style = MaterialTheme.typography.bodySmall, color = CrispLabel)
                                    }
                                }
                            }
                            Button(
                                onClick = { vm.submitEducationQuiz(seed.moduleId, selectedAnswers[seed.moduleId].orEmpty()) },
                                modifier = Modifier.fillMaxWidth().testTag("btn_submit_quiz_${seed.moduleId}")
                            ) { Text("Grade Assessment") }
                        }
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(title = "AUTONOMOUS OPERATIONS QUEUE (${state.autonomousTasks.size})", subtitle = "Research auto-allowed · binding/legal/financial strictly gated")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = taskTitle, onValueChange = { taskTitle = it }, label = { Text("Task title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AutonomousActionClass.entries.forEach { cls ->
                    FilterChip(
                        selected = taskClass == cls,
                        onClick = { taskClass = cls },
                        label = { Text(if (cls.requiresHumanApproval) "🔒 ${cls.name.take(10)}" else "✓ ${cls.name.take(10)}") }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { vm.createAutonomousTask(taskTitle, taskClass, "Meta Muse", "Queued from Super Build Hub"); taskTitle = "" },
                modifier = Modifier.fillMaxWidth().testTag("btn_queue_auto_task")
            ) { Text("Queue Task (${if (taskClass.requiresHumanApproval) "Approval Required" else "Auto-Allowed"})") }

            state.autonomousTasks.take(10).forEach { t ->
                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.labelLarge, color = CrispLabel)
                        Text("${t.actionClass} · ${t.approvalStatus} / ${t.executionStatus}", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                    }
                    StatusPill(
                        label = t.executionStatus,
                        tone = when (t.executionStatus) {
                            "COMPLETED" -> StatusTone.SUCCESS
                            "BLOCKED_NEEDS_APPROVAL" -> StatusTone.WARNING
                            "REJECTED" -> StatusTone.ERROR
                            else -> StatusTone.VOLT
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    if (t.requiresHumanApproval && t.approvalStatus == "PENDING_APPROVAL") {
                        OutlinedButton(onClick = { vm.decideAutonomousTask(t.taskId, true, "Leonard Garcia", "Explicit operator approval after review") }) { Text("Approve") }
                        OutlinedButton(onClick = { vm.decideAutonomousTask(t.taskId, false, "Leonard Garcia", "Rejected by operator sentinel policy") }) { Text("Reject") }
                    }
                    if (t.executionStatus == "QUEUED") {
                        Button(onClick = { vm.executeAutonomousTask(t.taskId, "Executed with verified audit record.") }) { Text("Execute") }
                    }
                }
            }
        }

        TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = ConfirmedEmerald, modifier = Modifier.size(18.dp))
                SectionHeader(title = "11-POINT COMPLIANCE SENTINEL", subtitle = "SHA-256 audited governance evaluation")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = sentinelTarget, onValueChange = { sentinelTarget = it }, label = { Text("Target operation / contract") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(sSigned, { sSigned = it }); Text("Signed docs", style = MaterialTheme.typography.bodySmall, color = CrispLabel); Checkbox(sUnderlying, { sUnderlying = it }); Text("Underlying tx", style = MaterialTheme.typography.bodySmall, color = CrispLabel) }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(sOwner, { sOwner = it }); Text("Ownership proof", style = MaterialTheme.typography.bodySmall, color = CrispLabel); Checkbox(sHuman, { sHuman = it }); Text("Human auth", style = MaterialTheme.typography.bodySmall, color = CrispLabel) }
            Button(
                onClick = { vm.runAndSaveSentinel(sentinelTarget, state.selectedStateCode, sSigned, sUnderlying, sOwner, true, false, false, true, sHuman, "1500", "https://app.leg.wa.gov/rcw/") },
                modifier = Modifier.fillMaxWidth().testTag("btn_run_sentinel")
            ) { Text("Run 11-Point Compliance Sentinel") }
            state.lastSentinelReport?.let { r ->
                Spacer(Modifier.height(6.dp))
                StatusPill(label = r.overallDecision, tone = if (r.overallDecision == "BLOCKED") StatusTone.ERROR else StatusTone.SUCCESS)
                Text("SHA-256: ${r.digestSha256.take(24)}...", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = BrightSilver)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
