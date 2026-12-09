package com.example.domain

import com.example.data.local.AssetEntity
import java.util.Locale

enum class TechScope(val label: String) {
    SONG_SPECIFIC("Song-Specific Tech"),
    SHARED_ANIKA("Shared ANIKA Tech")
}

enum class SunoRetrievalStatus(val label: String) {
    EXISTING_CATALOG_RECORD("Existing Repo Record"),
    LIVE_RETRIEVED_FULL("Live Suno Retrieved"),
    LIVE_RETRIEVED_PARTIAL("Live Partial (Pending Fields)"),
    BLOCKED_EXTERNAL_SOURCE("Live Blocked · Using Repo Truth"),
    MANUALLY_UPDATED("Updated / Reconciled")
}

data class InventoryVersionEntry(
    val version: Int,
    val timestampMillis: Long,
    val actor: String,
    val action: String,
    val changeSummary: String,
    val recordSha256: String
)

data class SongIpAssetRecord(
    val ipAssetId: String,
    val universalAssetId: String,
    val linkedRoomAssetId: Long? = null,
    val existingSunoCatalogId: String? = null,
    val sunoTrackId: String,
    val sourceUrl: String,
    val profileSourceUrl: String,
    val officialTitle: String,
    val priorDraftAliases: List<String> = emptyList(),
    val artistCreator: String,
    val ownershipAttribution: String,
    val lyrics: String = "",
    val audioSourceRef: String = "",
    val coverArtRef: String = "",
    val creationDateIso: String = "",
    val publicationDateIso: String = "",
    val bpm: Int? = null,
    val genre: String = "",
    val runtime: String = "",
    val modelVersion: String = "",
    val productionDetails: String = "",
    val creditsContributors: String = "",
    val viewsCount: Int? = null,
    val playsCount: Int? = null,
    val likesCount: Int? = null,
    val linkedTechIds: List<String> = emptyList(),
    val relatedReleasesAndDistribution: String = "",
    val retrievalStatus: SunoRetrievalStatus = SunoRetrievalStatus.EXISTING_CATALOG_RECORD,
    val versionNumber: Int = 1,
    val versionHistory: List<InventoryVersionEntry> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun missingFieldsList(): List<String> = buildList {
        if (lyrics.isBlank()) add("Lyrics")
        if (audioSourceRef.isBlank()) add("Audio Source Ref")
        if (coverArtRef.isBlank()) add("Cover Art Ref")
        if (creationDateIso.isBlank()) add("Creation Date")
        if (publicationDateIso.isBlank()) add("Publication Date")
        if (bpm == null) add("BPM")
        if (genre.isBlank()) add("Genre")
        if (runtime.isBlank()) add("Runtime")
        if (creditsContributors.isBlank()) add("Credits / Contributors")
        if (viewsCount == null) add("Views Count")
        if (playsCount == null) add("Plays Count")
        if (likesCount == null) add("Likes Count")
        if (relatedReleasesAndDistribution.isBlank()) add("Releases & Distribution")
    }
}

data class TechnologyAssetRecord(
    val techId: String,
    val name: String,
    val description: String,
    val classification: String,
    val scope: TechScope,
    val reusable: Boolean,
    val creatorAttribution: String,
    val evidenceSourceRef: String,
    val creationDateIso: String = "",
    val linkedSongIds: List<String> = emptyList(),
    val versionNumber: Int = 1,
    val versionHistory: List<InventoryVersionEntry> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SunoCatalogImportRun(
    val runId: String,
    val sourceUrl: String,
    val timestampMillis: Long,
    val statusLabel: String,
    val tracksDiscovered: Int,
    val tracksImported: Int,
    val tracksEnriched: Int,
    val duplicatesSkipped: Int,
    val blockedOrPendingDetail: String
)

data class DuplicateFinding(
    val kind: String,
    val key: String,
    val matchingIds: List<String>,
    val detail: String
)

data class InventoryIntegrityReport(
    val totalSongs: Int,
    val songsWithPendingFields: Int,
    val totalPendingFieldSlots: Int,
    val totalTechnologies: Int,
    val songSpecificTechCount: Int,
    val sharedAnikaTechCount: Int,
    val orphanTechLinks: List<String>,
    val unlinkedSongs: List<String>,
    val potentialDuplicates: List<DuplicateFinding>
)

data class ParsedExternalSunoTrack(
    val sunoTrackId: String,
    val sourceUrl: String,
    val profileUrl: String = SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL,
    val title: String,
    val artist: String = "@anikainc",
    val lyrics: String = "",
    val audioUrl: String = "",
    val artworkUrl: String = "",
    val createdDateIso: String = "",
    val publishedDateIso: String = "",
    val bpm: Int? = null,
    val genre: String = "",
    val runtime: String = "",
    val modelVersion: String = "",
    val productionDetails: String = "",
    val credits: String = "",
    val viewsCount: Int? = null,
    val playsCount: Int? = null,
    val likesCount: Int? = null
)

object SunoSongIpAndTechEngine {

    const val PRIMARY_SUNO_PROFILE_URL = "https://suno.com/@anikainc"
    const val FROST_BITE_SUNO_URL = "https://suno.com/s/CiycroUUjx6J93qm"
    const val FROST_BITE_TRACK_ID = "CiycroUUjx6J93qm"
    const val FROST_BITE_IP_ID = "IP-SONG-ANIKA-FROST-BITE"
    const val FROST_BITE_TECH_ID = "FB-TECH-001"
    const val EXISTING_FROST_BITE_CATALOG_ID = "suno_10"

    const val TECH_IMPORTER_ID = "ANIKA-TECH-001"
    const val TECH_AUDIO_WAV_ID = "ANIKA-TECH-002"
    const val TECH_LIVE_PLAYBACK_ID = "ANIKA-TECH-003"
    const val TECH_DUAL_TUNING_ID = "ANIKA-TECH-004"
    const val TECH_MASTERING_ID = "ANIKA-TECH-005"
    const val TECH_HD_VIDEO_ID = "ANIKA-TECH-006"
    const val TECH_IP_LIQUIDATOR_BRIDGE_ID = "ANIKA-TECH-007"
    const val TECH_SUNO_AI_WORKFLOW_ID = "ANIKA-TECH-008"

    private const val SEED_EPOCH_MS = 1765238400000L

    fun buildDefaultSharedAnikaTechnologies(nowMillis: Long = SEED_EPOCH_MS): List<TechnologyAssetRecord> = listOf(
        techRecord(
            techId = TECH_IMPORTER_ID,
            name = "Suno Catalog & Metadata Extractor Engine",
            description = "Shared ANIKA music catalog importer and parser (SunoCatalogBulkImporter + SunoProfileHttpFetcher) normalizing CSV, JSON, and public Suno pages while preventing duplicates.",
            classification = "Music catalog importer & metadata extractor",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC · Data & Studio Systems",
            evidenceSourceRef = "SunoCatalogBulkImporter.kt · UniversalAssetReconciliationEngine.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_AUDIO_WAV_ID,
            name = "Garcia Sounds RIFF/WAVE PCM Audio Engine",
            description = "Shared ANIKA audio conversion and export pipeline (44.1 kHz / 48 kHz 16-bit PCM RIFF/WAVE encoder and resampler).",
            classification = "Audio conversion and export tool",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC / Garcia Sounds",
            evidenceSourceRef = "GarciaSoundsAudioEngine.kt · AndroidAudioConverter.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_LIVE_PLAYBACK_ID,
            name = "Live Song Playback & DSP Waveform Engine",
            description = "Shared ANIKA live audio playback, waveform metering, and play-count tracking engine integrated with attached masters.",
            classification = "Audio playback & metering engine",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC / Garcia Sounds",
            evidenceSourceRef = "LiveSongPlaybackEngine.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_DUAL_TUNING_ID,
            name = "Dual Studio Harmonic Tuning Workflow (432 Hz / 528 Hz)",
            description = "Reusable production tuning standard explicitly documented on selected ANIKA / Garcia Sounds masters referencing 432 Hz and 528 Hz alignment.",
            classification = "Production tuning workflow",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "Leonard / Garcia Sounds",
            evidenceSourceRef = "SunoCatalog.kt (suno_06, suno_10)",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_MASTERING_ID,
            name = "Garcia Sounds Loudness & Delivery Mastering Tool",
            description = "Shared ANIKA ITU-R BS.1770 loudness, true-peak headroom, phase correlation, and master delivery specification tool.",
            classification = "Mastering and QC workflow",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC / Garcia Sounds",
            evidenceSourceRef = "AudioMasteringToolsEngine.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_HD_VIDEO_ID,
            name = "ANIKA HD Video Render & Base Anchoring Pipeline",
            description = "Shared ANIKA storyboard, bitrate/preset calculator, and on-chain video proof anchoring tool integrated with Suno tracks.",
            classification = "Distribution & video integration",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC / Visual Studio",
            evidenceSourceRef = "HdVideoToolsEngine.kt · SunoCatalogAndVideoScreen.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_IP_LIQUIDATOR_BRIDGE_ID,
            name = "Universal Asset Portfolio & IP-Liquidator Sync Bridge",
            description = "Shared ANIKA deterministic keccak256/SHA-256 IP identifier, Room-to-Vault synchronization, and Base Mainnet ledger reconciler.",
            classification = "IP ownership & vault synchronization system",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC · Universal Asset Architecture",
            evidenceSourceRef = "UniversalAssetReconciliationEngine.kt · AnikaIpLiquidatorConnectorEngine.kt",
            nowMillis = nowMillis
        ),
        techRecord(
            techId = TECH_SUNO_AI_WORKFLOW_ID,
            name = "Suno AI Song Generation Workflow (v4.5-all / v6-mini / v6)",
            description = "Shared AI-assisted music creation process across Suno public profile tracks using prompt-guided arrangement and vocal styling.",
            classification = "AI music workflow",
            scope = TechScope.SHARED_ANIKA,
            reusable = true,
            creatorAttribution = "ANIKA INC · Garcia Sounds",
            evidenceSourceRef = "https://suno.com/@anikainc · SunoCatalog.kt",
            nowMillis = nowMillis
        )
    )

    private fun techRecord(
        techId: String,
        name: String,
        description: String,
        classification: String,
        scope: TechScope,
        reusable: Boolean,
        creatorAttribution: String,
        evidenceSourceRef: String,
        creationDateIso: String = "",
        linkedSongIds: List<String> = emptyList(),
        nowMillis: Long = SEED_EPOCH_MS
    ): TechnologyAssetRecord {
        val digest = UniversalPlatformFoundationEngine.sha256Hex("$techId|$name|$classification|${scope.name}")
        return TechnologyAssetRecord(
            techId = techId,
            name = name,
            description = description,
            classification = classification,
            scope = scope,
            reusable = reusable,
            creatorAttribution = creatorAttribution,
            evidenceSourceRef = evidenceSourceRef,
            creationDateIso = creationDateIso,
            linkedSongIds = linkedSongIds.distinct(),
            versionNumber = 1,
            versionHistory = listOf(
                InventoryVersionEntry(
                    version = 1,
                    timestampMillis = nowMillis,
                    actor = "ANIKA Inventory Engine",
                    action = "TECH_REGISTERED",
                    changeSummary = "Registered ${scope.label}: $name ($classification)",
                    recordSha256 = digest
                )
            ),
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis
        )
    }

    /**
     * Builds or non-destructively reconciles the full Song-by-Song IP & Technology Inventory.
     * - Preserves any existing customized/edited songs, versions, and change history.
     * - Links Room AssetEntity IDs & Universal Asset IDs without creating duplicate song records.
     * - Ensures FROST BITE (`https://suno.com/s/CiycroUUjx6J93qm`) and `FB-TECH-001` are cleanly seeded
     *   and reconciled with existing catalog track `suno_10` (preserving `"feazer burn"` only as prior draft history).
     */
    fun initializeOrReconcileInventory(
        existingSongs: List<SongIpAssetRecord>,
        existingTechs: List<TechnologyAssetRecord>,
        sunoTracks: List<SunoTrack> = SunoCatalog.tracks,
        roomAssets: List<AssetEntity> = emptyList(),
        attachedAudioUris: Map<String, String> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<List<SongIpAssetRecord>, List<TechnologyAssetRecord>> {
        val roomByKey = roomAssets.associateBy { it.assetId.lowercase(Locale.US) }
        val existingByCatalogId = existingSongs
            .filter { !it.existingSunoCatalogId.isNullOrBlank() }
            .associateBy { it.existingSunoCatalogId!! }
        val existingByIpId = existingSongs.associateBy { it.ipAssetId }.toMutableMap()

        // Ensure FROST BITE song-specific tech FB-TECH-001 + all shared ANIKA master techs exist cleanly without duplicates
        val techMap = linkedMapOf<String, TechnologyAssetRecord>()
        buildDefaultSharedAnikaTechnologies(SEED_EPOCH_MS).forEach { techMap[it.techId] = it }
        techMap[FROST_BITE_TECH_ID] = techRecord(
            techId = FROST_BITE_TECH_ID,
            name = "AI-assisted music creation workflow",
            description = "Song-specific AI-assisted music creation workflow used on FROST BITE (152 BPM Drill; icy piano, sliding 808s, gunshot-style hi-hats, violin sting).",
            classification = "Production workflow",
            scope = TechScope.SONG_SPECIFIC,
            reusable = false,
            creatorAttribution = "Leonard / ANIKA INC (Garcia Sounds)",
            evidenceSourceRef = "$FROST_BITE_SUNO_URL · Existing catalog $EXISTING_FROST_BITE_CATALOG_ID",
            linkedSongIds = listOf(FROST_BITE_IP_ID),
            nowMillis = SEED_EPOCH_MS
        )
        existingTechs.forEach { saved ->
            val current = techMap[saved.techId]
            if (current == null || saved.versionNumber >= current.versionNumber) {
                techMap[saved.techId] = saved
            }
        }

        val songOut = mutableListOf<SongIpAssetRecord>()
        val seenIpIds = mutableSetOf<String>()

        sunoTracks.forEach { track ->
            val canonicalUaiKey = "${track.id}|${track.artist}|${track.duration}|${track.model}"
            val universalAssetId = UniversalAssetReconciliationEngine.buildUniversalAssetId(
                UniversalAssetSource.SUNO_MUSIC,
                canonicalUaiKey
            )
            val computedRecordHex = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", track.id, track.title)
                .lowercase(Locale.US)
            val matchedRoom = roomByKey[computedRecordHex]
                ?: roomAssets.firstOrNull { it.title.contains("[${track.id}]", ignoreCase = true) }

            val isFrostBite = track.id == EXISTING_FROST_BITE_CATALOG_ID
            val ipId = if (isFrostBite) FROST_BITE_IP_ID else "IP-SONG-GSOUNDS-${track.id.uppercase(Locale.US)}"
            val existing = existingByIpId[ipId] ?: existingByCatalogId[track.id]

            val defaultTechs = buildList {
                if (isFrostBite) add(FROST_BITE_TECH_ID)
                add(TECH_IMPORTER_ID)
                add(TECH_SUNO_AI_WORKFLOW_ID)
                add(TECH_LIVE_PLAYBACK_ID)
                add(TECH_AUDIO_WAV_ID)
                add(TECH_MASTERING_ID)
                add(TECH_HD_VIDEO_ID)
                add(TECH_IP_LIQUIDATOR_BRIDGE_ID)
                if (track.stylePrompt.contains("432", ignoreCase = true) ||
                    track.stylePrompt.contains("528", ignoreCase = true)
                ) {
                    add(TECH_DUAL_TUNING_ID)
                }
            }.distinct()

            val record = if (existing != null) {
                existing.copy(
                    universalAssetId = existing.universalAssetId.ifBlank { universalAssetId },
                    linkedRoomAssetId = existing.linkedRoomAssetId ?: matchedRoom?.id,
                    audioSourceRef = existing.audioSourceRef.ifBlank { attachedAudioUris[track.id].orEmpty() },
                    linkedTechIds = (existing.linkedTechIds + defaultTechs).distinct(),
                    officialTitle = if (isFrostBite) "FROST BITE" else existing.officialTitle
                )
            } else if (isFrostBite) {
                val digest = UniversalPlatformFoundationEngine.sha256Hex(
                    "$FROST_BITE_IP_ID|FROST BITE|Leonard|$FROST_BITE_SUNO_URL|152|Drill"
                )
                val anchoredRel = matchedRoom?.let {
                    if (it.isAnchored) "Base Room Asset #${it.id} · Anchored (${it.onChainTxHash ?: it.anchorTxHash ?: "confirmed"})"
                    else "Cataloged Room Asset #${it.id} (${it.assetId.take(12)}…)"
                }.orEmpty()
                SongIpAssetRecord(
                    ipAssetId = FROST_BITE_IP_ID,
                    universalAssetId = universalAssetId,
                    linkedRoomAssetId = matchedRoom?.id,
                    existingSunoCatalogId = track.id,
                    sunoTrackId = FROST_BITE_TRACK_ID,
                    sourceUrl = FROST_BITE_SUNO_URL,
                    profileSourceUrl = PRIMARY_SUNO_PROFILE_URL,
                    officialTitle = "FROST BITE",
                    priorDraftAliases = listOf("feazer burn"),
                    artistCreator = "Leonard",
                    ownershipAttribution = "ANIKA INC / Garcia Sounds — Leonard (${track.artist})",
                    lyrics = "", // Pending until retrieved from external source or verified supply
                    audioSourceRef = attachedAudioUris[track.id].orEmpty(),
                    coverArtRef = "",
                    creationDateIso = "",
                    publicationDateIso = "",
                    bpm = 152,
                    genre = "Drill",
                    runtime = "Approximately 4:05",
                    modelVersion = track.model,
                    productionDetails = "Icy piano, sliding 808s, gunshot-style hi-hats, violin sting (Dual Studio Standard 432 Hz / 528 Hz)",
                    creditsContributors = "Leonard (Creator / Vocals)",
                    viewsCount = null,
                    playsCount = track.plays,
                    likesCount = track.likes,
                    linkedTechIds = defaultTechs,
                    relatedReleasesAndDistribution = anchoredRel,
                    retrievalStatus = SunoRetrievalStatus.EXISTING_CATALOG_RECORD,
                    versionNumber = 1,
                    versionHistory = listOf(
                        InventoryVersionEntry(
                            version = 1,
                            timestampMillis = SEED_EPOCH_MS,
                            actor = "ANIKA Inventory Reconciler",
                            action = "INITIAL_RECONCILE",
                            changeSummary = "Created permanent IP record FROST BITE from directive ($FROST_BITE_SUNO_URL), linked to existing catalog $EXISTING_FROST_BITE_CATALOG_ID (prior draft alias 'feazer burn' retained strictly in history) & attached $FROST_BITE_TECH_ID.",
                            recordSha256 = digest
                        )
                    ),
                    createdAtMillis = SEED_EPOCH_MS,
                    updatedAtMillis = SEED_EPOCH_MS
                )
            } else {
                val extractedBpm = extractBpmFromStyle(track.stylePrompt)
                val extractedGenre = extractGenreFromStyle(track.stylePrompt)
                val extractedCredits = extractCreditsFromStyle(track.stylePrompt, track.artist)
                val releaseRef = matchedRoom?.let {
                    if (it.isAnchored) "Base Room Asset #${it.id} · Anchored (${it.onChainTxHash ?: it.anchorTxHash ?: "confirmed"})"
                    else "Cataloged Room Asset #${it.id}"
                }.orEmpty()
                val profileUrl = if (track.artist.startsWith("@")) "https://suno.com/${track.artist}" else PRIMARY_SUNO_PROFILE_URL
                val digest = UniversalPlatformFoundationEngine.sha256Hex(
                    "$ipId|${track.title}|${track.artist}|${track.duration}|${track.model}"
                )
                SongIpAssetRecord(
                    ipAssetId = ipId,
                    universalAssetId = universalAssetId,
                    linkedRoomAssetId = matchedRoom?.id,
                    existingSunoCatalogId = track.id,
                    sunoTrackId = track.id,
                    sourceUrl = "$profileUrl#${track.id}",
                    profileSourceUrl = profileUrl,
                    officialTitle = track.title,
                    priorDraftAliases = emptyList(),
                    artistCreator = track.artist,
                    ownershipAttribution = "ANIKA INC / Garcia Sounds (${track.artist})",
                    lyrics = "",
                    audioSourceRef = attachedAudioUris[track.id].orEmpty(),
                    coverArtRef = "",
                    creationDateIso = "",
                    publicationDateIso = "",
                    bpm = extractedBpm,
                    genre = extractedGenre,
                    runtime = track.duration,
                    modelVersion = track.model,
                    productionDetails = track.stylePrompt,
                    creditsContributors = extractedCredits,
                    viewsCount = null,
                    playsCount = track.plays,
                    likesCount = track.likes,
                    linkedTechIds = defaultTechs,
                    relatedReleasesAndDistribution = releaseRef,
                    retrievalStatus = SunoRetrievalStatus.EXISTING_CATALOG_RECORD,
                    versionNumber = 1,
                    versionHistory = listOf(
                        InventoryVersionEntry(
                            version = 1,
                            timestampMillis = SEED_EPOCH_MS,
                            actor = "ANIKA Inventory Reconciler",
                            action = "IMPORTED_EXISTING",
                            changeSummary = "Imported existing catalog track ${track.id} ('${track.title}', ${track.artist}) into individual IP record.",
                            recordSha256 = digest
                        )
                    ),
                    createdAtMillis = SEED_EPOCH_MS,
                    updatedAtMillis = SEED_EPOCH_MS
                )
            }
            if (seenIpIds.add(record.ipAssetId)) {
                songOut.add(record)
            }
        }

        // Preserve any additional user-imported or live-fetched songs beyond the 44 baseline
        existingSongs.forEach { extra ->
            if (seenIpIds.add(extra.ipAssetId)) {
                songOut.add(extra)
            }
        }

        // Ensure bidirectional consistency: every TechnologyAssetRecord.linkedSongIds accurately reflects all referencing songs
        val syncedTechs = synchronizeBidirectionalLinks(songOut, techMap.values.toList())
        return songOut to syncedTechs
    }

    fun synchronizeBidirectionalLinks(
        songs: List<SongIpAssetRecord>,
        techs: List<TechnologyAssetRecord>
    ): List<TechnologyAssetRecord> {
        val songIdsByTech = mutableMapOf<String, MutableList<String>>()
        songs.forEach { song ->
            song.linkedTechIds.distinct().forEach { tid ->
                songIdsByTech.getOrPut(tid) { mutableListOf() }.add(song.ipAssetId)
            }
        }
        return techs.map { tech ->
            val linked = (songIdsByTech[tech.techId].orEmpty()).distinct()
            tech.copy(linkedSongIds = linked)
        }
    }

    /**
     * Merges newly parsed songs (e.g., from live Suno fetch or JSON/CSV) into the existing inventory
     * WITHOUT overwriting existing non-blank verified titles/metadata or creating duplicates.
     */
    fun mergeExternalTracks(
        existingSongs: List<SongIpAssetRecord>,
        existingTechs: List<TechnologyAssetRecord>,
        incoming: List<ParsedExternalSunoTrack>,
        nowMillis: Long = System.currentTimeMillis()
    ): Triple<List<SongIpAssetRecord>, List<TechnologyAssetRecord>, SunoCatalogImportRun> {
        val updatedSongs = existingSongs.toMutableList()
        var importedCount = 0
        var enrichedCount = 0
        var skippedDuplicate = 0

        incoming.forEach { ext ->
            val cleanTitle = ext.title.trim()
            if (cleanTitle.isBlank()) return@forEach
            val normTitle = normalizeKey(cleanTitle)
            val normArtist = normalizeKey(ext.artist)
            val cleanUrl = ext.sourceUrl.trim()
            val cleanId = ext.sunoTrackId.trim()

            val matchIdx = updatedSongs.indexOfFirst { s ->
                (cleanId.isNotBlank() && (s.sunoTrackId.equals(cleanId, true) || s.existingSunoCatalogId.equals(cleanId, true))) ||
                    (cleanUrl.isNotBlank() && s.sourceUrl.equals(cleanUrl, true)) ||
                    (normalizeKey(s.officialTitle) == normTitle && (normArtist.isBlank() || normalizeKey(s.artistCreator) == normArtist)) ||
                    (s.priorDraftAliases.any { normalizeKey(it) == normTitle })
            }

            if (matchIdx >= 0) {
                val cur = updatedSongs[matchIdx]
                var changedFields = mutableListOf<String>()
                // Fill ONLY missing/pending fields without overwriting existing source-of-truth values
                val nextLyrics = if (cur.lyrics.isBlank() && ext.lyrics.isNotBlank()) { changedFields.add("lyrics"); ext.lyrics.trim() } else cur.lyrics
                val nextAudio = if (cur.audioSourceRef.isBlank() && ext.audioUrl.isNotBlank()) { changedFields.add("audioSourceRef"); ext.audioUrl.trim() } else cur.audioSourceRef
                val nextCover = if (cur.coverArtRef.isBlank() && ext.artworkUrl.isNotBlank()) { changedFields.add("coverArtRef"); ext.artworkUrl.trim() } else cur.coverArtRef
                val nextCreated = if (cur.creationDateIso.isBlank() && ext.createdDateIso.isNotBlank()) { changedFields.add("creationDate"); ext.createdDateIso.trim() } else cur.creationDateIso
                val nextPub = if (cur.publicationDateIso.isBlank() && ext.publishedDateIso.isNotBlank()) { changedFields.add("publicationDate"); ext.publishedDateIso.trim() } else cur.publicationDateIso
                val nextBpm = cur.bpm ?: ext.bpm?.also { changedFields.add("bpm") }
                val nextGenre = if (cur.genre.isBlank() && ext.genre.isNotBlank()) { changedFields.add("genre"); ext.genre.trim() } else cur.genre
                val nextRuntime = if (cur.runtime.isBlank() && ext.runtime.isNotBlank()) { changedFields.add("runtime"); ext.runtime.trim() } else cur.runtime
                val nextModel = if (cur.modelVersion.isBlank() && ext.modelVersion.isNotBlank()) { changedFields.add("modelVersion"); ext.modelVersion.trim() } else cur.modelVersion
                val nextProd = if (cur.productionDetails.isBlank() && ext.productionDetails.isNotBlank()) { changedFields.add("productionDetails"); ext.productionDetails.trim() } else cur.productionDetails
                val nextCredits = if (cur.creditsContributors.isBlank() && ext.credits.isNotBlank()) { changedFields.add("credits"); ext.credits.trim() } else cur.creditsContributors
                val nextViews = cur.viewsCount ?: ext.viewsCount?.also { changedFields.add("views") }
                val nextPlays = cur.playsCount ?: ext.playsCount?.also { changedFields.add("plays") }
                val nextLikes = cur.likesCount ?: ext.likesCount?.also { changedFields.add("likes") }

                if (changedFields.isNotEmpty()) {
                    val nextVer = cur.versionNumber + 1
                    val summary = "Enriched pending field(s): ${changedFields.joinToString(", ")} from ${ext.sourceUrl.ifBlank { ext.profileUrl }}"
                    val hash = UniversalPlatformFoundationEngine.sha256Hex("${cur.ipAssetId}|$nextVer|$summary|$nowMillis")
                    updatedSongs[matchIdx] = cur.copy(
                        lyrics = nextLyrics,
                        audioSourceRef = nextAudio,
                        coverArtRef = nextCover,
                        creationDateIso = nextCreated,
                        publicationDateIso = nextPub,
                        bpm = nextBpm,
                        genre = nextGenre,
                        runtime = nextRuntime,
                        modelVersion = nextModel,
                        productionDetails = nextProd,
                        creditsContributors = nextCredits,
                        viewsCount = nextViews,
                        playsCount = nextPlays,
                        likesCount = nextLikes,
                        retrievalStatus = if (nextLyrics.isNotBlank() && nextPub.isNotBlank()) SunoRetrievalStatus.LIVE_RETRIEVED_FULL else SunoRetrievalStatus.LIVE_RETRIEVED_PARTIAL,
                        versionNumber = nextVer,
                        versionHistory = cur.versionHistory + InventoryVersionEntry(
                            version = nextVer,
                            timestampMillis = nowMillis,
                            actor = "Suno Live / Metadata Importer",
                            action = "ENRICHED_MISSING_FIELDS",
                            changeSummary = summary,
                            recordSha256 = hash
                        ),
                        updatedAtMillis = nowMillis
                    )
                    enrichedCount++
                } else {
                    skippedDuplicate++
                }
            } else {
                val trackId = cleanId.ifBlank {
                    UniversalPlatformFoundationEngine.sha256Hex("$cleanTitle|$cleanUrl").take(10)
                }
                val ipId = "IP-SONG-SUNO-${UniversalPlatformFoundationEngine.sha256Hex("$trackId|$cleanTitle|${ext.artist}").take(8).uppercase(Locale.US)}"
                val uai = UniversalAssetReconciliationEngine.buildUniversalAssetId(
                    UniversalAssetSource.SUNO_MUSIC,
                    "$trackId|${ext.artist}|${ext.runtime}|${ext.modelVersion}"
                )
                val summary = "Imported new song record '$cleanTitle' (${ext.artist}) from ${ext.sourceUrl.ifBlank { ext.profileUrl }}"
                val hash = UniversalPlatformFoundationEngine.sha256Hex("$ipId|$summary|$nowMillis")
                updatedSongs.add(
                    SongIpAssetRecord(
                        ipAssetId = ipId,
                        universalAssetId = uai,
                        sunoTrackId = trackId,
                        sourceUrl = cleanUrl.ifBlank { "${ext.profileUrl}/s/$trackId" },
                        profileSourceUrl = ext.profileUrl,
                        officialTitle = cleanTitle,
                        artistCreator = ext.artist.ifBlank { "@anikainc" },
                        ownershipAttribution = "ANIKA INC / Garcia Sounds (${ext.artist.ifBlank { "@anikainc" }})",
                        lyrics = ext.lyrics.trim(),
                        audioSourceRef = ext.audioUrl.trim(),
                        coverArtRef = ext.artworkUrl.trim(),
                        creationDateIso = ext.createdDateIso.trim(),
                        publicationDateIso = ext.publishedDateIso.trim(),
                        bpm = ext.bpm,
                        genre = ext.genre.trim(),
                        runtime = ext.runtime.trim(),
                        modelVersion = ext.modelVersion.trim(),
                        productionDetails = ext.productionDetails.trim(),
                        creditsContributors = ext.credits.trim(),
                        viewsCount = ext.viewsCount,
                        playsCount = ext.playsCount,
                        likesCount = ext.likesCount,
                        linkedTechIds = listOf(TECH_IMPORTER_ID, TECH_SUNO_AI_WORKFLOW_ID, TECH_IP_LIQUIDATOR_BRIDGE_ID),
                        retrievalStatus = if (ext.lyrics.isNotBlank()) SunoRetrievalStatus.LIVE_RETRIEVED_FULL else SunoRetrievalStatus.LIVE_RETRIEVED_PARTIAL,
                        versionNumber = 1,
                        versionHistory = listOf(
                            InventoryVersionEntry(
                                version = 1,
                                timestampMillis = nowMillis,
                                actor = "Suno Live / Metadata Importer",
                                action = "IMPORTED_NEW_SONG",
                                changeSummary = summary,
                                recordSha256 = hash
                            )
                        ),
                        createdAtMillis = nowMillis,
                        updatedAtMillis = nowMillis
                    )
                )
                importedCount++
            }
        }

        val syncedTechs = synchronizeBidirectionalLinks(updatedSongs, existingTechs)
        val run = SunoCatalogImportRun(
            runId = "RUN-${UniversalPlatformFoundationEngine.sha256Hex("$nowMillis|${incoming.size}").take(8).uppercase(Locale.US)}",
            sourceUrl = incoming.firstOrNull()?.profileUrl ?: PRIMARY_SUNO_PROFILE_URL,
            timestampMillis = nowMillis,
            statusLabel = "Completed (${importedCount} added · ${enrichedCount} enriched · ${skippedDuplicate} dup skipped)",
            tracksDiscovered = incoming.size,
            tracksImported = importedCount,
            tracksEnriched = enrichedCount,
            duplicatesSkipped = skippedDuplicate,
            blockedOrPendingDetail = if (incoming.isEmpty()) "No records discovered in source payload" else "Merged cleanly without overwriting verified fields"
        )
        return Triple(updatedSongs, syncedTechs, run)
    }

    fun updateSongMetadata(
        songs: List<SongIpAssetRecord>,
        ipAssetId: String,
        lyrics: String? = null,
        bpm: Int? = null,
        genre: String? = null,
        runtime: String? = null,
        productionDetails: String? = null,
        creationDateIso: String? = null,
        publicationDateIso: String? = null,
        coverArtRef: String? = null,
        audioSourceRef: String? = null,
        creditsContributors: String? = null,
        relatedReleases: String? = null,
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): List<SongIpAssetRecord> {
        return songs.map { cur ->
            if (cur.ipAssetId != ipAssetId) return@map cur
            val nextVer = cur.versionNumber + 1
            val summary = "Updated metadata fields on '${cur.officialTitle}' (v$nextVer)"
            val hash = UniversalPlatformFoundationEngine.sha256Hex("${cur.ipAssetId}|$nextVer|$summary|$nowMillis")
            cur.copy(
                lyrics = lyrics?.trim() ?: cur.lyrics,
                bpm = bpm ?: cur.bpm,
                genre = genre?.trim() ?: cur.genre,
                runtime = runtime?.trim() ?: cur.runtime,
                productionDetails = productionDetails?.trim() ?: cur.productionDetails,
                creationDateIso = creationDateIso?.trim() ?: cur.creationDateIso,
                publicationDateIso = publicationDateIso?.trim() ?: cur.publicationDateIso,
                coverArtRef = coverArtRef?.trim() ?: cur.coverArtRef,
                audioSourceRef = audioSourceRef?.trim() ?: cur.audioSourceRef,
                creditsContributors = creditsContributors?.trim() ?: cur.creditsContributors,
                relatedReleasesAndDistribution = relatedReleases?.trim() ?: cur.relatedReleasesAndDistribution,
                retrievalStatus = SunoRetrievalStatus.MANUALLY_UPDATED,
                versionNumber = nextVer,
                versionHistory = cur.versionHistory + InventoryVersionEntry(
                    version = nextVer,
                    timestampMillis = nowMillis,
                    actor = actor,
                    action = "METADATA_UPDATED",
                    changeSummary = summary,
                    recordSha256 = hash
                ),
                updatedAtMillis = nowMillis
            )
        }
    }

    fun addOrLinkTechnologyToSong(
        songs: List<SongIpAssetRecord>,
        techs: List<TechnologyAssetRecord>,
        targetSongIpId: String,
        techIdInput: String,
        nameInput: String,
        descriptionInput: String,
        classificationInput: String,
        scope: TechScope,
        creatorAttribution: String,
        evidenceRef: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<List<SongIpAssetRecord>, List<TechnologyAssetRecord>>> {
        val songExists = songs.any { it.ipAssetId == targetSongIpId }
        if (!songExists) return Result.failure(IllegalArgumentException("Song IP record $targetSongIpId not found."))
        val cleanName = nameInput.trim()
        val cleanClass = classificationInput.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Technology name is required."))
        if (cleanClass.isEmpty()) return Result.failure(IllegalArgumentException("Technology classification is required."))

        val existingByName = techs.firstOrNull {
            it.scope == TechScope.SHARED_ANIKA && scope == TechScope.SHARED_ANIKA &&
                normalizeKey(it.name) == normalizeKey(cleanName)
        }
        val effectiveId = existingByName?.techId
            ?: techIdInput.trim().ifBlank {
                "TECH-${UniversalPlatformFoundationEngine.sha256Hex("$cleanName|$cleanClass|${scope.name}|$nowMillis").take(6).uppercase(Locale.US)}"
            }

        val updatedTechs = if (existingByName != null || techs.any { it.techId.equals(effectiveId, true) }) {
            techs.map { t ->
                if (!t.techId.equals(effectiveId, true)) t
                else t.copy(
                    linkedSongIds = (t.linkedSongIds + targetSongIpId).distinct(),
                    updatedAtMillis = nowMillis
                )
            }
        } else {
            techs + techRecord(
                techId = effectiveId,
                name = cleanName,
                description = descriptionInput.trim().ifBlank { cleanName },
                classification = cleanClass,
                scope = scope,
                reusable = scope == TechScope.SHARED_ANIKA,
                creatorAttribution = creatorAttribution.trim().ifBlank { "Leonard / ANIKA INC" },
                evidenceSourceRef = evidenceRef.trim().ifBlank { targetSongIpId },
                linkedSongIds = listOf(targetSongIpId),
                nowMillis = nowMillis
            )
        }

        val updatedSongs = songs.map { s ->
            if (s.ipAssetId != targetSongIpId) s
            else if (effectiveId in s.linkedTechIds) s
            else {
                val nextVer = s.versionNumber + 1
                val msg = "Linked technology $effectiveId ($cleanName · ${scope.label})"
                val hash = UniversalPlatformFoundationEngine.sha256Hex("${s.ipAssetId}|$nextVer|$msg|$nowMillis")
                s.copy(
                    linkedTechIds = (s.linkedTechIds + effectiveId).distinct(),
                    versionNumber = nextVer,
                    versionHistory = s.versionHistory + InventoryVersionEntry(
                        version = nextVer,
                        timestampMillis = nowMillis,
                        actor = "Founder Admin",
                        action = "TECH_LINKED",
                        changeSummary = msg,
                        recordSha256 = hash
                    ),
                    updatedAtMillis = nowMillis
                )
            }
        }
        return Result.success(updatedSongs to synchronizeBidirectionalLinks(updatedSongs, updatedTechs))
    }

    fun filterSongs(
        songs: List<SongIpAssetRecord>,
        query: String,
        artistFilter: String = "ALL",
        onlyWithPendingMetadata: Boolean = false
    ): List<SongIpAssetRecord> {
        val q = query.trim().lowercase(Locale.US)
        return songs.filter { s ->
            val artistOk = when (artistFilter) {
                "ALL" -> true
                "@anikainc" -> s.profileSourceUrl.contains("@anikainc", true) || s.artistCreator.equals("@anikainc", true) || s.artistCreator.equals("Leonard", true)
                else -> s.artistCreator.equals(artistFilter, true) || s.profileSourceUrl.contains(artistFilter, true)
            }
            val pendingOk = !onlyWithPendingMetadata || s.missingFieldsList().isNotEmpty()
            val queryOk = q.isEmpty() ||
                s.officialTitle.lowercase(Locale.US).contains(q) ||
                s.priorDraftAliases.any { it.lowercase(Locale.US).contains(q) } ||
                s.artistCreator.lowercase(Locale.US).contains(q) ||
                s.genre.lowercase(Locale.US).contains(q) ||
                (s.bpm?.toString()?.contains(q) == true) ||
                s.sunoTrackId.lowercase(Locale.US).contains(q) ||
                (s.existingSunoCatalogId?.lowercase(Locale.US)?.contains(q) == true) ||
                s.ipAssetId.lowercase(Locale.US).contains(q) ||
                s.sourceUrl.lowercase(Locale.US).contains(q) ||
                s.productionDetails.lowercase(Locale.US).contains(q)
            artistOk && pendingOk && queryOk
        }
    }

    fun filterTechnologies(
        techs: List<TechnologyAssetRecord>,
        scopeFilter: TechScope? = null,
        query: String = ""
    ): List<TechnologyAssetRecord> {
        val q = query.trim().lowercase(Locale.US)
        return techs.filter { t ->
            val scopeOk = scopeFilter == null || t.scope == scopeFilter
            val queryOk = q.isEmpty() ||
                t.techId.lowercase(Locale.US).contains(q) ||
                t.name.lowercase(Locale.US).contains(q) ||
                t.classification.lowercase(Locale.US).contains(q) ||
                t.description.lowercase(Locale.US).contains(q)
            scopeOk && queryOk
        }
    }

    fun analyzeIntegrity(
        songs: List<SongIpAssetRecord>,
        techs: List<TechnologyAssetRecord>
    ): InventoryIntegrityReport {
        val techIds = techs.map { it.techId }.toSet()
        val orphanLinks = mutableListOf<String>()
        songs.forEach { s ->
            s.linkedTechIds.forEach { tid ->
                if (tid !in techIds) orphanLinks.add("${s.ipAssetId} -> $tid")
            }
        }
        val unlinkedSongs = songs.filter { it.linkedTechIds.isEmpty() }.map { it.ipAssetId }

        val duplicates = mutableListOf<DuplicateFinding>()
        songs.groupBy { normalizeKey(it.officialTitle) to normalizeKey(it.artistCreator) }
            .filter { (k, list) -> k.first.isNotBlank() && list.size > 1 }
            .forEach { (k, list) ->
                val sameUrl = list.map { it.sourceUrl }.distinct().size < list.size
                if (sameUrl) {
                    duplicates.add(
                        DuplicateFinding(
                            kind = "DUPLICATE_SONG_SOURCE",
                            key = "${k.first} (${k.second})",
                            matchingIds = list.map { it.ipAssetId },
                            detail = "${list.size} records share the same normalized title & URL; distinct durations/cuts with unique URLs are allowed."
                        )
                    )
                }
            }
        techs.filter { it.scope == TechScope.SHARED_ANIKA }
            .groupBy { normalizeKey(it.name) }
            .filter { it.value.size > 1 }
            .forEach { (name, list) ->
                duplicates.add(
                    DuplicateFinding(
                        kind = "DUPLICATE_SHARED_TECH",
                        key = name,
                        matchingIds = list.map { it.techId },
                        detail = "Shared ANIKA technology should have one master record linked across songs."
                    )
                )
            }

        val songsWithMissing = songs.count { it.missingFieldsList().isNotEmpty() }
        val totalPendingSlots = songs.sumOf { it.missingFieldsList().size }
        return InventoryIntegrityReport(
            totalSongs = songs.size,
            songsWithPendingFields = songsWithMissing,
            totalPendingFieldSlots = totalPendingSlots,
            totalTechnologies = techs.size,
            songSpecificTechCount = techs.count { it.scope == TechScope.SONG_SPECIFIC },
            sharedAnikaTechCount = techs.count { it.scope == TechScope.SHARED_ANIKA },
            orphanTechLinks = orphanLinks,
            unlinkedSongs = unlinkedSongs,
            potentialDuplicates = duplicates
        )
    }

    private fun extractBpmFromStyle(style: String): Int? {
        val m = Regex("(\\d{2,3})\\s*bpm", RegexOption.IGNORE_CASE).find(style) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    private fun extractGenreFromStyle(style: String): String {
        val lower = style.lowercase(Locale.US)
        return when {
            "drill" in lower -> "Drill"
            "west coast" in lower -> "West Coast Rap"
            "orchestral trap" in lower -> "Orchestral Trap"
            "trap" in lower -> "Trap Rap"
            "soul-rap" in lower -> "Soul-Rap"
            "hip hop" in lower -> "Hip Hop / Rap"
            "rap" in lower -> "Rap"
            else -> ""
        }
    }

    private fun extractCreditsFromStyle(style: String, artist: String): String {
        val contributors = mutableListOf<String>()
        if (style.contains("Leonard", ignoreCase = true)) contributors.add("Leonard (Vocals/Lyrics)")
        if (style.contains("Sara", ignoreCase = true)) contributors.add("Sara (Vocals/Hooks)")
        if (style.contains("Anika", ignoreCase = true)) contributors.add("Anika (Vocals/Beats)")
        if (style.contains("Gemini", ignoreCase = true)) contributors.add("Gemini (Vocals/SFX)")
        if (style.contains("Muse", ignoreCase = true)) contributors.add("Muse (Bass/Arrangement)")
        if (contributors.isEmpty() && artist.isNotBlank()) return "$artist (Creator)"
        return contributors.joinToString(" · ")
    }

    internal fun normalizeKey(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()
}
