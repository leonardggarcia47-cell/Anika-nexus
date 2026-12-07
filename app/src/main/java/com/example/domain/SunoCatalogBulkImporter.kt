package com.example.domain

import com.example.data.local.AssetEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.Locale

data class ParsedMusicCatalogRecord(
    val externalId: String,
    val title: String,
    val artist: String,
    val duration: String,
    val model: String,
    val stylePrompt: String,
    val ipfsMetadataUri: String,
    val isrc: String,
    val royaltyRatePct: Double,
    val annualRoyaltyUsd: Double,
    val licensingRights: String,
    val valuationUsd: Double,
    val recordIdHex: String,
    val audioHashHex: String
)

data class BulkCatalogImportResult(
    val importedEntities: List<AssetEntity>,
    val skippedDuplicateCount: Int,
    val skippedInvalidCount: Int,
    val totalParsedCount: Int,
    val formatDetected: String
)

/**
 * Bulk importer for Garcia Sounds & Suno music catalogs (supports 1,000+ songs via CSV, JSON array,
 * or newline-delimited title lists). Generates deterministic keccak256 record IDs and audio hashes
 * and prevents duplicate asset/collateral registration without fabricating placeholder tracks.
 */
object SunoCatalogBulkImporter {
    const val DEFAULT_OWNER_RIGHTS = "MASTER_AND_PUBLISHING_100"
    const val DEFAULT_ROYALTY_RATE_PCT = 100.0
    const val DEFAULT_CATEGORY = "Music Master IP (Suno · Garcia Sounds)"
    const val DEFAULT_TRACK_VALUATION_USD = 250.0
    const val MAX_BATCH_SIZE = 5_000

    val CSV_TEMPLATE: String = buildString {
        appendLine("id,title,artist,duration,model,ipfs_uri,isrc,royalty_pct,annual_royalty_usd,licensing_rights,valuation_usd,audio_hash,style_prompt")
        appendLine("suno_0001,Midnight Base Anthem,@anikainc,3:42,v6,ipfs://QmExample0001,US-ANI-26-00001,100,120.00,MASTER_AND_PUBLISHING_100,500.00,,Hip hop rap 432Hz")
        appendLine("suno_0002,Garcia Vault Cut,@leonardggarcia47,4:05,v6-mini,ipfs://QmExample0002,US-ANI-26-00002,100,85.00,SYNC_NON_EXCLUSIVE,350.00,,Trap bounce 528Hz")
    }

    fun fromPublicSunoCatalog(
        tracks: List<SunoTrack> = SunoCatalog.tracks,
        defaultValuationUsd: Double = DEFAULT_TRACK_VALUATION_USD
    ): List<ParsedMusicCatalogRecord> {
        return tracks.mapIndexed { idx, t ->
            val recId = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", t.id, t.title)
            val audioHash = AnikaIpLiquidatorConnectorEngine.computeAudioHash("${t.id}|${t.artist}|${t.title}|${t.duration}|${t.model}")
            val isrcSuffix = (idx + 1).toString().padStart(5, '0')
            ParsedMusicCatalogRecord(
                externalId = t.id,
                title = t.title.trim(),
                artist = t.artist.trim(),
                duration = t.duration.trim(),
                model = t.model.trim(),
                stylePrompt = t.stylePrompt.trim(),
                ipfsMetadataUri = "https://suno.com/${t.artist.trim()}#${t.id}",
                isrc = "US-ANI-26-$isrcSuffix",
                royaltyRatePct = DEFAULT_ROYALTY_RATE_PCT,
                annualRoyaltyUsd = 0.0,
                licensingRights = DEFAULT_OWNER_RIGHTS,
                valuationUsd = defaultValuationUsd.coerceAtLeast(1.0),
                recordIdHex = recId,
                audioHashHex = audioHash
            )
        }
    }

    /**
     * Parses CSV, JSON array, or plain newline-delimited tracks into unique [AssetEntity] rows,
     * skipping any record whose `assetId`, `sha256Digest`, or normalized `(title, artist)` already exists.
     */
    fun parseAndPrepareBatch(
        rawPayload: String,
        existingAssets: List<AssetEntity>,
        defaultValuationUsd: Double = DEFAULT_TRACK_VALUATION_USD,
        ownerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS
    ): BulkCatalogImportResult {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) {
            return BulkCatalogImportResult(emptyList(), 0, 0, 0, "EMPTY")
        }

        val (format, parsed, invalidCount) = when {
            trimmed.startsWith("[") -> parseJsonArray(trimmed, defaultValuationUsd)
            trimmed.lineSequence().firstOrNull { it.isNotBlank() }?.contains(",") == true ->
                parseCsv(trimmed, defaultValuationUsd)
            else -> parseLineTitles(trimmed, defaultValuationUsd)
        }

        val capped = parsed.take(MAX_BATCH_SIZE)
        return deduplicateIntoEntities(
            records = capped,
            existingAssets = existingAssets,
            invalidCount = invalidCount,
            formatDetected = format,
            ownerWallet = ownerWallet
        )
    }

    fun preparePublicSunoBatch(
        existingAssets: List<AssetEntity>,
        defaultValuationUsd: Double = DEFAULT_TRACK_VALUATION_USD,
        ownerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS
    ): BulkCatalogImportResult {
        val records = fromPublicSunoCatalog(SunoCatalog.tracks, defaultValuationUsd)
        return deduplicateIntoEntities(
            records = records,
            existingAssets = existingAssets,
            invalidCount = 0,
            formatDetected = "SUNO_PUBLIC_CATALOG",
            ownerWallet = ownerWallet
        )
    }

    private fun deduplicateIntoEntities(
        records: List<ParsedMusicCatalogRecord>,
        existingAssets: List<AssetEntity>,
        invalidCount: Int,
        formatDetected: String,
        ownerWallet: String
    ): BulkCatalogImportResult {
        val seenRecordIds = existingAssets
            .map { it.assetId.trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .toMutableSet()
        val seenHashes = existingAssets
            .map { it.sha256Digest.trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .toMutableSet()
        val seenTitles = existingAssets
            .map { "${it.title.trim().lowercase(Locale.US)}|${it.tokenSymbol.trim().lowercase(Locale.US)}" }
            .toMutableSet()

        val entities = ArrayList<AssetEntity>(records.size)
        var duplicateCount = 0
        val now = System.currentTimeMillis()

        for ((index, rec) in records.withIndex()) {
            val idKey = rec.recordIdHex.lowercase(Locale.US)
            val hashKey = rec.audioHashHex.lowercase(Locale.US)
            val symbol = buildTrackSymbol(rec.externalId, index + 1)
            val displayTitle = "${rec.title} (${rec.artist}) [${rec.externalId}]"
            val titleKey = "${displayTitle.lowercase(Locale.US)}|${symbol.lowercase(Locale.US)}"

            if (idKey in seenRecordIds || hashKey in seenHashes || titleKey in seenTitles) {
                duplicateCount++
                continue
            }
            seenRecordIds.add(idKey)
            seenHashes.add(hashKey)
            seenTitles.add(titleKey)

            val valuationWei = AnikaIpLiquidatorConnectorEngine.usdToWei(rec.valuationUsd).toString()
            val categoryTag = "$DEFAULT_CATEGORY · ${rec.licensingRights} · ${rec.royaltyRatePct.toInt()}% Royalty"
            entities.add(
                AssetEntity(
                    title = displayTitle,
                    category = categoryTag,
                    valuationUsd = rec.valuationUsd,
                    tokenSymbol = symbol,
                    tokenSupply = 1.0,
                    tokenUnitPriceUsd = rec.valuationUsd,
                    tokenValueUsd = rec.valuationUsd,
                    sha256Digest = rec.audioHashHex,
                    isAnchored = false,
                    assetId = rec.recordIdHex,
                    ownerValuationWei = valuationWei,
                    signerAddress = ownerWallet.trim(),
                    createdAt = now + index
                )
            )
        }

        return BulkCatalogImportResult(
            importedEntities = entities,
            skippedDuplicateCount = duplicateCount,
            skippedInvalidCount = invalidCount,
            totalParsedCount = records.size,
            formatDetected = formatDetected
        )
    }

    private val moshi: Moshi = Moshi.Builder().build()

    private fun parseJsonArray(
        raw: String,
        defaultValuationUsd: Double
    ): Triple<String, List<ParsedMusicCatalogRecord>, Int> {
        val out = mutableListOf<ParsedMusicCatalogRecord>()
        var invalid = 0
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)
        val adapter = moshi.adapter<List<Map<String, Any?>>>(listType)
        val arr = runCatching { adapter.fromJson(raw) }.getOrNull() ?: return Triple("JSON_INVALID", emptyList(), 1)
        arr.forEachIndexed { i, obj ->
            fun str(vararg keys: String): String {
                for (k in keys) {
                    val v = obj[k]?.toString()?.trim().orEmpty()
                    if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
                }
                return ""
            }
            fun dbl(fallback: Double, vararg keys: String): Double {
                for (k in keys) {
                    val rawVal = obj[k] ?: continue
                    val parsed = when (rawVal) {
                        is Number -> rawVal.toDouble()
                        else -> rawVal.toString().trim().toDoubleOrNull()
                    }
                    if (parsed != null && parsed.isFinite()) return parsed
                }
                return fallback
            }

            val title = str("title", "name", "song", "track")
            if (title.isBlank()) {
                invalid++
                return@forEachIndexed
            }
            val externalId = str("id", "suno_id", "track_id")
                .ifBlank { "suno_${(i + 1).toString().padStart(4, '0')}" }
            val artist = str("artist", "handle", "creator").ifBlank { "@anikainc" }
            val duration = str("duration", "length").ifBlank { "3:30" }
            val model = str("model", "version").ifBlank { "v6" }
            val stylePrompt = str("stylePrompt", "style_prompt", "tags", "prompt")
            val ipfsUri = str("ipfs_uri", "ipfsMetadataURI", "url")
            val isrc = str("isrc").ifBlank { "US-ANI-26-${(i + 1).toString().padStart(5, '0')}" }
            val royaltyPct = dbl(DEFAULT_ROYALTY_RATE_PCT, "royalty_pct", "royalty_rate")
                .takeIf { it in 0.0..100.0 } ?: DEFAULT_ROYALTY_RATE_PCT
            val annualRoyalty = dbl(0.0, "annual_royalty_usd", "royalty_usd").coerceAtLeast(0.0)
            val rights = str("licensing_rights", "rights", "license").ifBlank { DEFAULT_OWNER_RIGHTS }
            val valUsd = dbl(defaultValuationUsd, "valuation_usd", "valuation", "value_usd")
                .takeIf { it > 0.0 } ?: defaultValuationUsd
            val explicitHash = str("audio_hash", "audioHash", "sha256")

            out.add(
                ParsedMusicCatalogRecord(
                    externalId = externalId,
                    title = title,
                    artist = artist,
                    duration = duration,
                    model = model,
                    stylePrompt = stylePrompt,
                    ipfsMetadataUri = ipfsUri,
                    isrc = isrc,
                    royaltyRatePct = royaltyPct,
                    annualRoyaltyUsd = annualRoyalty,
                    licensingRights = rights,
                    valuationUsd = valUsd,
                    recordIdHex = AnikaIpLiquidatorConnectorEngine.computeRecordId("garcia-sounds", externalId, title),
                    audioHashHex = if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(explicitHash)) {
                        explicitHash.lowercase(Locale.US)
                    } else {
                        AnikaIpLiquidatorConnectorEngine.computeAudioHash("$externalId|$artist|$title|$duration|$ipfsUri")
                    }
                )
            )
        }
        return Triple("JSON", out, invalid)
    }

    private fun parseCsv(
        raw: String,
        defaultValuationUsd: Double
    ): Triple<String, List<ParsedMusicCatalogRecord>, Int> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return Triple("CSV", emptyList(), 0)

        val firstCols = splitCsvLine(lines.first()).map { it.trim().lowercase(Locale.US) }
        val hasHeader = firstCols.any { it == "title" || it == "song" || it == "track" || it == "name" }
        val headerMap = if (hasHeader) {
            firstCols.withIndex().associate { (idx, name) -> name to idx }
        } else {
            emptyMap()
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        val out = ArrayList<ParsedMusicCatalogRecord>(dataLines.size)
        var invalid = 0

        dataLines.forEachIndexed { idx, line ->
            val cols = splitCsvLine(line)
            fun col(vararg names: String, fallbackIdx: Int = -1): String {
                for (n in names) {
                    val i = headerMap[n]
                    if (i != null && i in cols.indices) return cols[i].trim()
                }
                return if (!hasHeader && fallbackIdx in cols.indices) cols[fallbackIdx].trim() else ""
            }

            val title = col("title", "song", "track", "name", fallbackIdx = if (cols.size >= 2) 1 else 0)
            if (title.isBlank()) {
                invalid++
                return@forEachIndexed
            }
            val externalId = col("id", "suno_id", "track_id", fallbackIdx = if (cols.size >= 2) 0 else -1)
                .ifBlank { "suno_${(idx + 1).toString().padStart(4, '0')}" }
            val artist = col("artist", "handle", "creator", fallbackIdx = 2).ifBlank { "@anikainc" }
            val duration = col("duration", "length", fallbackIdx = 3).ifBlank { "3:30" }
            val model = col("model", "version", fallbackIdx = 4).ifBlank { "v6" }
            val ipfsUri = col("ipfs_uri", "ipfs", "metadata_uri", "url", fallbackIdx = 5)
            val isrc = col("isrc", fallbackIdx = 6).ifBlank { "US-ANI-26-${(idx + 1).toString().padStart(5, '0')}" }
            val royaltyPct = col("royalty_pct", "royalty_rate", fallbackIdx = 7).toDoubleOrNull()
                ?.takeIf { it.isFinite() && it in 0.0..100.0 } ?: DEFAULT_ROYALTY_RATE_PCT
            val annualRoyalty = col("annual_royalty_usd", "royalty_usd", fallbackIdx = 8).toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val rights = col("licensing_rights", "rights", "license", fallbackIdx = 9).ifBlank { DEFAULT_OWNER_RIGHTS }
            val valUsd = col("valuation_usd", "valuation", "value_usd", fallbackIdx = 10).toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 } ?: defaultValuationUsd
            val explicitHash = col("audio_hash", "audiohash", "sha256", fallbackIdx = 11)
            val stylePrompt = col("style_prompt", "prompt", "tags", "genre", fallbackIdx = 12)

            out.add(
                ParsedMusicCatalogRecord(
                    externalId = externalId,
                    title = title,
                    artist = artist,
                    duration = duration,
                    model = model,
                    stylePrompt = stylePrompt,
                    ipfsMetadataUri = ipfsUri,
                    isrc = isrc,
                    royaltyRatePct = royaltyPct,
                    annualRoyaltyUsd = annualRoyalty,
                    licensingRights = rights,
                    valuationUsd = valUsd,
                    recordIdHex = AnikaIpLiquidatorConnectorEngine.computeRecordId("garcia-sounds", externalId, title),
                    audioHashHex = if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(explicitHash)) {
                        explicitHash.lowercase(Locale.US)
                    } else {
                        AnikaIpLiquidatorConnectorEngine.computeAudioHash("$externalId|$artist|$title|$duration|$ipfsUri")
                    }
                )
            )
        }
        return Triple("CSV", out, invalid)
    }

    private fun parseLineTitles(
        raw: String,
        defaultValuationUsd: Double
    ): Triple<String, List<ParsedMusicCatalogRecord>, Int> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val out = lines.mapIndexed { idx, title ->
            val externalId = "suno_${(idx + 1).toString().padStart(4, '0')}"
            ParsedMusicCatalogRecord(
                externalId = externalId,
                title = title,
                artist = "@anikainc",
                duration = "3:30",
                model = "v6",
                stylePrompt = "",
                ipfsMetadataUri = "",
                isrc = "US-ANI-26-${(idx + 1).toString().padStart(5, '0')}",
                royaltyRatePct = DEFAULT_ROYALTY_RATE_PCT,
                annualRoyaltyUsd = 0.0,
                licensingRights = DEFAULT_OWNER_RIGHTS,
                valuationUsd = defaultValuationUsd.coerceAtLeast(1.0),
                recordIdHex = AnikaIpLiquidatorConnectorEngine.computeRecordId("garcia-sounds", externalId, title),
                audioHashHex = AnikaIpLiquidatorConnectorEngine.computeAudioHash("$externalId|@anikainc|$title")
            )
        }
        return Triple("TEXT_LINES", out, 0)
    }

    private fun splitCsvLine(line: String): List<String> {
        val cols = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    cols.add(sb.toString())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        cols.add(sb.toString())
        return cols
    }

    private fun buildTrackSymbol(externalId: String, fallbackIndex: Int): String {
        val digits = externalId.filter { it.isDigit() }.takeLast(4)
        return if (digits.isNotEmpty()) "GS$digits" else "GS${fallbackIndex.toString().padStart(4, '0')}"
    }
}
