package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/**
 * Deterministic JSON, CSV, and Markdown exporters for both the ANIKA Suno Song-by-Song IP Inventory
 * and the two-tier Technology Inventory (Song-Specific + Shared ANIKA).
 */
object SunoIpInventoryExporters {

    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val adapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

    fun exportSongInventoryJson(songs: List<SongIpAssetRecord>): String {
        val payload = linkedMapOf<String, Any?>(
            "inventoryType" to "ANIKA_SUNO_SONG_IP_INVENTORY",
            "profileSource" to SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL,
            "totalSongs" to songs.size,
            "songs" to songs.map { s ->
                linkedMapOf(
                    "ipAssetId" to s.ipAssetId,
                    "universalAssetId" to s.universalAssetId,
                    "linkedRoomAssetId" to s.linkedRoomAssetId,
                    "existingSunoCatalogId" to s.existingSunoCatalogId,
                    "sunoTrackId" to s.sunoTrackId,
                    "sourceUrl" to s.sourceUrl,
                    "profileSourceUrl" to s.profileSourceUrl,
                    "officialTitle" to s.officialTitle,
                    "priorDraftAliases" to s.priorDraftAliases,
                    "artistCreator" to s.artistCreator,
                    "ownershipAttribution" to s.ownershipAttribution,
                    "lyrics" to s.lyrics.ifBlank { "Pending" },
                    "audioSourceRef" to s.audioSourceRef.ifBlank { "Pending" },
                    "coverArtRef" to s.coverArtRef.ifBlank { "Pending" },
                    "creationDateIso" to s.creationDateIso.ifBlank { "Pending" },
                    "publicationDateIso" to s.publicationDateIso.ifBlank { "Pending" },
                    "bpm" to (s.bpm ?: "Pending"),
                    "genre" to s.genre.ifBlank { "Pending" },
                    "runtime" to s.runtime.ifBlank { "Pending" },
                    "modelVersion" to s.modelVersion.ifBlank { "Pending" },
                    "productionDetails" to s.productionDetails.ifBlank { "Pending" },
                    "creditsContributors" to s.creditsContributors.ifBlank { "Pending" },
                    "viewsCount" to (s.viewsCount ?: "Pending"),
                    "playsCount" to (s.playsCount ?: "Pending"),
                    "likesCount" to (s.likesCount ?: "Pending"),
                    "linkedTechIds" to s.linkedTechIds,
                    "relatedReleasesAndDistribution" to s.relatedReleasesAndDistribution.ifBlank { "Pending" },
                    "retrievalStatus" to s.retrievalStatus.label,
                    "missingFields" to s.missingFieldsList(),
                    "versionNumber" to s.versionNumber,
                    "versionHistory" to s.versionHistory.map { v ->
                        linkedMapOf(
                            "version" to v.version,
                            "timestampMillis" to v.timestampMillis,
                            "actor" to v.actor,
                            "action" to v.action,
                            "changeSummary" to v.changeSummary,
                            "recordSha256" to v.recordSha256
                        )
                    }
                )
            }
        )
        return adapter.toJson(payload)
    }

    fun exportTechnologyInventoryJson(techs: List<TechnologyAssetRecord>): String {
        val payload = linkedMapOf<String, Any?>(
            "inventoryType" to "ANIKA_MUSIC_TECHNOLOGY_INVENTORY",
            "totalTechnologies" to techs.size,
            "songSpecificCount" to techs.count { it.scope == TechScope.SONG_SPECIFIC },
            "sharedAnikaCount" to techs.count { it.scope == TechScope.SHARED_ANIKA },
            "technologies" to techs.map { t ->
                linkedMapOf(
                    "techId" to t.techId,
                    "name" to t.name,
                    "description" to t.description,
                    "classification" to t.classification,
                    "scope" to t.scope.label,
                    "reusable" to t.reusable,
                    "creatorAttribution" to t.creatorAttribution,
                    "evidenceSourceRef" to t.evidenceSourceRef,
                    "creationDateIso" to t.creationDateIso.ifBlank { "Pending" },
                    "linkedSongIds" to t.linkedSongIds,
                    "linkedSongCount" to t.linkedSongIds.size,
                    "versionNumber" to t.versionNumber
                )
            }
        )
        return adapter.toJson(payload)
    }

    fun exportSongInventoryCsv(songs: List<SongIpAssetRecord>): String = buildString {
        appendLine("ip_asset_id,universal_asset_id,suno_track_id,official_title,artist_creator,genre,bpm,runtime,model_version,source_url,lyrics_status,linked_tech_ids,missing_fields,version")
        songs.forEach { s ->
            appendLine(
                listOf(
                    s.ipAssetId,
                    s.universalAssetId,
                    s.sunoTrackId,
                    s.officialTitle,
                    s.artistCreator,
                    s.genre.ifBlank { "Pending" },
                    s.bpm?.toString() ?: "Pending",
                    s.runtime.ifBlank { "Pending" },
                    s.modelVersion.ifBlank { "Pending" },
                    s.sourceUrl,
                    if (s.lyrics.isBlank()) "Pending" else "Supplied",
                    s.linkedTechIds.joinToString(";"),
                    s.missingFieldsList().joinToString(";"),
                    s.versionNumber.toString()
                ).joinToString(",") { csvCell(it) }
            )
        }
    }

    fun exportTechnologyInventoryCsv(techs: List<TechnologyAssetRecord>): String = buildString {
        appendLine("tech_id,name,classification,scope,reusable,creator_attribution,evidence_ref,linked_song_count,linked_song_ids,version")
        techs.forEach { t ->
            appendLine(
                listOf(
                    t.techId,
                    t.name,
                    t.classification,
                    t.scope.label,
                    t.reusable.toString(),
                    t.creatorAttribution,
                    t.evidenceSourceRef,
                    t.linkedSongIds.size.toString(),
                    t.linkedSongIds.joinToString(";"),
                    t.versionNumber.toString()
                ).joinToString(",") { csvCell(it) }
            )
        }
    }

    fun exportCombinedMarkdownReport(
        songs: List<SongIpAssetRecord>,
        techs: List<TechnologyAssetRecord>,
        integrity: InventoryIntegrityReport
    ): String = buildString {
        appendLine("# ANIKA INC / Garcia Sounds — Suno Song-by-Song IP & Technology Inventory")
        appendLine("Source Profile: ${SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL}")
        appendLine()
        appendLine("## Integrity Summary")
        appendLine("- Total Song IP Records: ${integrity.totalSongs}")
        appendLine("- Total Technology Records: ${integrity.totalTechnologies} (Song-Specific: ${integrity.songSpecificTechCount} · Shared ANIKA: ${integrity.sharedAnikaTechCount})")
        appendLine("- Songs with Pending Metadata Fields: ${integrity.songsWithPendingFields} (${integrity.totalPendingFieldSlots} pending fields preserved cleanly)")
        appendLine("- Orphan Links: ${integrity.orphanTechLinks.size} · Duplicate Findings: ${integrity.potentialDuplicates.size}")
        appendLine()
        appendLine("## Song IP Inventory (${songs.size} Individual Records)")
        songs.forEach { s ->
            appendLine("- **${s.officialTitle}** (`${s.ipAssetId}` · Suno `${s.sunoTrackId}`) — ${s.artistCreator} · ${s.genre.ifBlank { "Genre Pending" }} · ${s.bpm?.let { "$it BPM" } ?: "BPM Pending"} · ${s.runtime.ifBlank { "Runtime Pending" }} · Techs: `${s.linkedTechIds.joinToString(", ")}`")
        }
        appendLine()
        appendLine("## Technology Inventory (${techs.size} Records)")
        techs.forEach { t ->
            appendLine("- **${t.techId} — ${t.name}** [${t.scope.label} · ${t.classification}] — Linked Songs: ${t.linkedSongIds.size}")
        }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
