package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnikaConstants
import com.example.domain.KnowledgeVerificationTier
import com.example.domain.ResearchDomainCategory
import com.example.domain.SignatureEnvelopeStatus
import com.example.domain.UniversalDomainWorkspacesEngine
import com.example.ui.MainnetExecutionUiState
import com.example.ui.UniversalPlatformUiActions

@Composable
fun MotionPictureAndDocsTab(
    state: MainnetExecutionUiState,
    initialMode: Int = 0, // 0 = Motion Picture, 1 = Documents & E-Signatures
    actions: UniversalPlatformUiActions
) {
    var mode by rememberSaveable(initialMode) { mutableIntStateOf(initialMode) }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_motion_picture_docs"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = if (mode == 0) stringResource(R.string.motion_picture_title) else stringResource(R.string.docs_esign_title),
                subtitle = if (mode == 0) {
                    "Anika · Leonard · Sara · Muse · Gemini Master-to-Film Lineage"
                } else {
                    "SHA-256 Sealed Docs · Email Drafts · Internal E-Signature Ack"
                }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text("11. Motion Picture (${state.universalMotionPictures.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text("13. Docs & E-Sign (${state.universalDocEnvelopes.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        state.universalStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }
        }
        state.universalErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }
        }

        if (mode == 0) {
            item {
                var title by rememberSaveable { mutableStateOf("") }
                var logline by rememberSaveable { mutableStateOf("") }
                var masterId by rememberSaveable { mutableStateOf("suno_01") }
                var assetId by rememberSaveable { mutableStateOf("") }
                var scenes by rememberSaveable { mutableStateOf("8") }

                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("NEW MOTION PICTURE / VIDEO PROJECT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Production title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = logline, onValueChange = { logline = it }, label = { Text("Script logline & scene vision") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = masterId, onValueChange = { masterId = it }, label = { Text("Master Track ID") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = scenes, onValueChange = { scenes = it }, label = { Text("Scenes") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = assetId, onValueChange = { assetId = it }, label = { Text("Linked Universal Asset ID (opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            actions.onCreateMotionPictureProject(title, logline, masterId, assetId.ifBlank { null }, scenes.toIntOrNull() ?: 6)
                            title = ""; logline = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_motion_picture")
                    ) { Text("Register Production & Link Roles") }
                }
            }

            items(state.universalMotionPictures, key = { it.projectId }) { proj ->
                TerminalCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(proj.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${proj.projectId} · Master: ${proj.linkedMasterTrackId.ifBlank { "Unlinked" }} · ${proj.sceneCount} scenes", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }
                        StatusPill(proj.stage.label, StatusTone.VOLT)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(proj.logline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Anika: ${proj.anikaRole}\nLeonard: ${proj.leonardRole}\nSara: ${proj.saraRole}\nMuse: ${proj.museRole}\nGemini: ${proj.geminiRole}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { actions.onAdvanceMotionPictureStage(proj.projectId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Advance Production Stage") }
                }
            }
        } else {
            item {
                TerminalCard {
                    Text(UniversalDomainWorkspacesEngine.ESIGN_HONESTY_NOTICE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                var docTitle by rememberSaveable { mutableStateOf("") }
                var docType by rememberSaveable { mutableStateOf("Ownership Transfer Agreement") }
                var recipient by rememberSaveable { mutableStateOf("") }
                var email by rememberSaveable { mutableStateOf("") }
                var assetId by rememberSaveable { mutableStateOf("") }
                var body by rememberSaveable { mutableStateOf("") }

                TerminalCard {
                    Text("CREATE & SEAL DOCUMENT ENVELOPE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, label = { Text("Document title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = docType, onValueChange = { docType = it }, label = { Text("Document type (NDA, License, Transfer)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = recipient, onValueChange = { recipient = it }, label = { Text("Recipient name") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = assetId, onValueChange = { assetId = it }, label = { Text("Linked Universal Asset ID (opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Agreement / record body (SHA-256 hashed)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            actions.onCreateDocumentEnvelope(docTitle, docType, recipient, email, body, assetId.ifBlank { null })
                            docTitle = ""; body = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_doc_envelope")
                    ) { Text("Seal SHA-256 & Route for Approval") }
                }
            }

            items(state.universalDocEnvelopes, key = { it.envelopeId }) { env ->
                val tone = when (env.status) {
                    SignatureEnvelopeStatus.SIGNED_INTERNAL_ACK -> StatusTone.SUCCESS
                    SignatureEnvelopeStatus.ROUTED_FOR_APPROVAL -> StatusTone.WARNING
                    else -> StatusTone.NEUTRAL
                }
                TerminalCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(env.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${env.envelopeId} · ${env.documentType}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }
                        StatusPill(env.status.label, tone)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Recipient: ${env.recipientName} ${env.recipientEmail.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                    Text("Doc SHA-256: ${env.documentSha256.take(20)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                    env.signatureReceiptSha256?.let { sig ->
                        Text("Signed by ${env.signedBy} · Receipt ${sig.take(18)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (env.status != SignatureEnvelopeStatus.SIGNED_INTERNAL_ACK) {
                            Button(
                                onClick = { actions.onSignEnvelopeInternal(env.envelopeId, AnikaConstants.PRIMARY_IDENTITY_ENS) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sign (MFA)")
                            }
                        }
                        if (env.recipientEmail.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${Uri.encode(env.recipientEmail)}")
                                        putExtra(Intent.EXTRA_SUBJECT, "[ANIKA Nexus] ${env.title} (${env.envelopeId})")
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "${env.documentBodyPreview}\n\nDocument SHA-256: ${env.documentSha256}\nEnvelope ID: ${env.envelopeId}"
                                        )
                                    }
                                    runCatching { context.startActivity(mailIntent) }
                                    actions.onMarkEmailDispatched(env.envelopeId)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (env.emailDraftDispatched) "Re-open Mail" else "Email Draft")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EducationAndMarineResearchTab(
    state: MainnetExecutionUiState,
    initialFilter: String = "ALL", // ALL, MARINE, EDUCATION
    actions: UniversalPlatformUiActions
) {
    var filter by rememberSaveable(initialFilter) { mutableStateOf(initialFilter) }
    val marineCats = setOf(
        ResearchDomainCategory.GIANT_CLAM_BIOLOGY,
        ResearchDomainCategory.PEARL_FORMATION,
        ResearchDomainCategory.MARINE_CONSERVATION
    )
    val visible = state.universalMarineResearch.filter { r ->
        when (filter) {
            "MARINE" -> r.category in marineCats
            "EDUCATION" -> r.category !in marineCats
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_education_marine"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.education_marine_title),
                subtitle = "Giant Clam Biology · Pearl Formation · Conservation · Grants & Nonprofit"
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All (${state.universalMarineResearch.size})", "MARINE" to "15. Marine & Pearls", "EDUCATION" to "14. Education & Grants").forEach { (k, lbl) ->
                    FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        item {
            var categoryName by rememberSaveable { mutableStateOf(ResearchDomainCategory.GIANT_CLAM_BIOLOGY.name) }
            var title by rememberSaveable { mutableStateOf("") }
            var summary by rememberSaveable { mutableStateOf("") }
            var citation by rememberSaveable { mutableStateOf("") }
            var funding by rememberSaveable { mutableStateOf("") }
            var deadline by rememberSaveable { mutableStateOf("") }
            var assetId by rememberSaveable { mutableStateOf("") }

            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("ADD RESEARCH, CONSERVATION OR GRANT RECORD", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResearchDomainCategory.entries.forEach { c ->
                        FilterChip(selected = categoryName == c.name, onClick = { categoryName = c.name }, label = { Text(c.label) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Summary / findings / scope") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = citation, onValueChange = { citation = it }, label = { Text("Scientific citation / source reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = funding, onValueChange = { funding = it }, label = { Text("Funding USD (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline ISO") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = assetId, onValueChange = { assetId = it }, label = { Text("Linked Universal Asset ID (opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        actions.onCreateResearchRecord(
                            ResearchDomainCategory.valueOf(categoryName),
                            title, summary, citation,
                            if (citation.isNotBlank()) KnowledgeVerificationTier.VERIFIED_RECORD else KnowledgeVerificationTier.UNVERIFIED_NOTE,
                            assetId.ifBlank { null },
                            funding.toDoubleOrNull(),
                            deadline
                        )
                        title = ""; summary = ""; citation = ""; funding = ""; deadline = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_add_research_record")
                ) { Text("Save Sealed Research Record") }
            }
        }

        items(visible, key = { it.recordId }) { rec ->
            TerminalCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${rec.recordId} · ${rec.category.label}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                    }
                    StatusPill(
                        rec.verificationTier.label,
                        if (rec.verificationTier == KnowledgeVerificationTier.VERIFIED_RECORD) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(rec.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("Source: ${rec.scientificCitation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (rec.targetFundingUsd != null || rec.deadlineIso.isNotBlank()) {
                    Text(
                        listOfNotNull(
                            rec.targetFundingUsd?.let { "Target: ${formatUsd(it)}" },
                            rec.deadlineIso.takeIf { it.isNotBlank() }?.let { "Deadline: $it" }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
