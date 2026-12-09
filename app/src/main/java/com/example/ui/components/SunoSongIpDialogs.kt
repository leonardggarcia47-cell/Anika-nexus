package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.SongIpAssetRecord
import com.example.domain.TechScope
import com.example.domain.TechnologyAssetRecord

@Composable
fun SongIpDetailDialog(
    song: SongIpAssetRecord,
    allTechnologies: List<TechnologyAssetRecord>,
    onDismiss: () -> Unit,
    onOpenTech: (String) -> Unit,
    onOpenEditMetadata: () -> Unit,
    onOpenLinkTech: () -> Unit
) {
    val techById = remember(allTechnologies) { allTechnologies.associateBy { it.techId } }
    val missingFields = remember(song) { song.missingFieldsList() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(song.officialTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${song.ipAssetId} · Suno ${song.sunoTrackId}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Universal Asset ID", song.universalAssetId)
                song.linkedRoomAssetId?.let { DetailRow("Room DB Asset ID", "#$it") }
                song.existingSunoCatalogId?.let { DetailRow("Existing Catalog Ref", it) }
                if (song.priorDraftAliases.isNotEmpty()) {
                    DetailRow("Prior Draft Alias (History)", song.priorDraftAliases.joinToString(", "))
                }
                DetailRow("Artist / Creator", song.artistCreator)
                DetailRow("Ownership Attribution", song.ownershipAttribution)
                DetailRow("Original Source URL", song.sourceUrl)
                DetailRow("Genre", song.genre.ifBlank { "Pending" })
                DetailRow("Tempo (BPM)", song.bpm?.toString() ?: "Pending")
                DetailRow("Runtime", song.runtime.ifBlank { "Pending" })
                DetailRow("Model Version", song.modelVersion.ifBlank { "Pending" })
                DetailRow("Production Details", song.productionDetails.ifBlank { "Pending" })
                DetailRow("Credits / Contributors", song.creditsContributors.ifBlank { "Pending" })
                DetailRow("Creation Date", song.creationDateIso.ifBlank { "Pending" })
                DetailRow("Publication Date", song.publicationDateIso.ifBlank { "Pending" })
                DetailRow("Original Audio Ref", song.audioSourceRef.ifBlank { "Pending" })
                DetailRow("Cover Artwork Ref", song.coverArtRef.ifBlank { "Pending" })
                DetailRow(
                    "Engagement",
                    "Views: ${song.viewsCount ?: "Pending"} · Plays: ${song.playsCount ?: "Pending"} · Likes: ${song.likesCount ?: "Pending"}"
                )
                DetailRow("Releases & Distribution", song.relatedReleasesAndDistribution.ifBlank { "Pending" })

                HorizontalDivider()
                Text("ORIGINAL LYRICS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = song.lyrics.ifBlank { "Pending — Not yet retrieved from https://suno.com or supplied by an existing source." },
                    style = MaterialTheme.typography.bodySmall
                )

                HorizontalDivider()
                Text("LINKED TECHNOLOGY RECORDS (${song.linkedTechIds.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                song.linkedTechIds.forEach { tid ->
                    val tech = techById[tid]
                    OutlinedButton(
                        onClick = { onOpenTech(tid) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (tech != null) "$tid — ${tech.name}" else tid,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (tech != null) {
                                Text(
                                    text = "${tech.scope.label} · ${tech.classification} · ${tech.linkedSongIds.size} linked song(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (missingFields.isNotEmpty()) {
                    HorizontalDivider()
                    Text("PENDING / UNRETRIEVED METADATA (${missingFields.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(missingFields.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()
                Text("VERSION & CHANGE HISTORY (v${song.versionNumber})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                song.versionHistory.asReversed().forEach { h ->
                    Text(
                        text = "v${h.version} [${h.action}] ${formatTimestamp(h.timestampMillis)} · ${h.actor}: ${h.changeSummary}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenLinkTech, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("+ Link Tech")
                }
                Button(onClick = onOpenEditMetadata, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Edit / Enrich")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        }
    )
}

@Composable
fun TechnologyDetailDialog(
    tech: TechnologyAssetRecord,
    allSongs: List<SongIpAssetRecord>,
    onDismiss: () -> Unit,
    onOpenConnectedSong: (String) -> Unit
) {
    val connectedSongs = remember(tech, allSongs) {
        val idSet = tech.linkedSongIds.toSet()
        allSongs.filter { it.ipAssetId in idSet }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${tech.techId} — ${tech.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${tech.scope.label} · ${tech.classification}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Scope Designation", if (tech.reusable) "Shared Reusable ANIKA Technology" else "Song-Specific Technology")
                DetailRow("Description", tech.description)
                DetailRow("Attribution", tech.creatorAttribution)
                DetailRow("Source / Evidence Ref", tech.evidenceSourceRef)
                DetailRow("Creation Date", tech.creationDateIso.ifBlank { "Pending" })
                DetailRow("Version", "v${tech.versionNumber}")

                HorizontalDivider()
                Text(
                    text = "CONNECTED SONG IP RECORDS (${connectedSongs.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                connectedSongs.forEach { song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenConnectedSong(song.ipAssetId) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.officialTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${song.ipAssetId} · ${song.artistCreator} · Suno ${song.sunoTrackId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Open →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
        }
    )
}

@Composable
fun EditSongIpMetadataDialog(
    song: SongIpAssetRecord,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String) -> Unit
) {
    var lyrics by rememberSaveable { mutableStateOf(song.lyrics) }
    var bpm by rememberSaveable { mutableStateOf(song.bpm?.toString().orEmpty()) }
    var genre by rememberSaveable { mutableStateOf(song.genre) }
    var runtime by rememberSaveable { mutableStateOf(song.runtime) }
    var production by rememberSaveable { mutableStateOf(song.productionDetails) }
    var createdDate by rememberSaveable { mutableStateOf(song.creationDateIso) }
    var pubDate by rememberSaveable { mutableStateOf(song.publicationDateIso) }
    var releases by rememberSaveable { mutableStateOf(song.relatedReleasesAndDistribution) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update IP Metadata · ${song.officialTitle}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Preserves permanent ID ${song.ipAssetId}, official title '${song.officialTitle}', and creates a chained version history entry.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = lyrics, onValueChange = { lyrics = it }, label = { Text("Original Lyrics (leave blank if Pending)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bpm, onValueChange = { bpm = it }, label = { Text("BPM (numeric)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = runtime, onValueChange = { runtime = it }, label = { Text("Runtime") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = production, onValueChange = { production = it }, label = { Text("Production Details") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = createdDate, onValueChange = { createdDate = it }, label = { Text("Creation Date (ISO)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pubDate, onValueChange = { pubDate = it }, label = { Text("Publication Date (ISO)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = releases, onValueChange = { releases = it }, label = { Text("Related Releases & Distribution") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(lyrics, bpm, genre, runtime, production, createdDate, pubDate, releases) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Save Version") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        }
    )
}

@Composable
fun LinkTechnologyToSongDialog(
    song: SongIpAssetRecord,
    existingSharedTechs: List<TechnologyAssetRecord>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, TechScope, String) -> Unit
) {
    var scope by rememberSaveable { mutableStateOf(TechScope.SONG_SPECIFIC) }
    var techId by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var classification by rememberSaveable { mutableStateOf("Production workflow") }
    var description by rememberSaveable { mutableStateOf("") }
    var evidence by rememberSaveable { mutableStateOf(song.sourceUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link Technology · ${song.officialTitle}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == TechScope.SONG_SPECIFIC,
                        onClick = { scope = TechScope.SONG_SPECIFIC },
                        label = { Text("Song-Specific") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = scope == TechScope.SHARED_ANIKA,
                        onClick = { scope = TechScope.SHARED_ANIKA },
                        label = { Text("Shared ANIKA") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                if (scope == TechScope.SHARED_ANIKA && existingSharedTechs.isNotEmpty()) {
                    Text("Or tap an existing Shared ANIKA master tech:", style = MaterialTheme.typography.labelSmall)
                    existingSharedTechs.take(4).forEach { shared ->
                        OutlinedButton(
                            onClick = {
                                onSubmit(shared.techId, shared.name, shared.description, shared.classification, TechScope.SHARED_ANIKA, shared.evidenceSourceRef)
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("${shared.techId} · ${shared.name}", maxLines = 1)
                        }
                    }
                }
                OutlinedTextField(value = techId, onValueChange = { techId = it }, label = { Text("Tech ID (optional, auto if blank)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Technology / Workflow Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = classification, onValueChange = { classification = it }, label = { Text("Classification (e.g. Production workflow)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Evidence / Source Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(techId, name, description, classification, scope, evidence) },
                enabled = name.isNotBlank() && classification.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Link Technology") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        }
    )
}

@Composable
fun PasteSunoMetadataImportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var payload by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Merge Suno Metadata (JSON / CSV)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste a JSON array of Suno clip metadata (title, id, url, artist, lyrics, bpm, genre, runtime, publishedDate) or CSV rows. Existing verified titles/IDs are preserved and only Pending fields or new songs are merged.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text("Suno JSON array or CSV") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("input_paste_suno_payload")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(payload) },
                enabled = payload.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_paste_suno_payload")
            ) { Text("Merge Safely") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
