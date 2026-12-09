package com.example.network

import com.example.domain.ParsedExternalSunoTrack
import com.example.domain.SunoSongIpAndTechEngine
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SunoLiveFetchOutcome(
    val sourceUrl: String,
    val succeeded: Boolean,
    val httpCode: Int?,
    val isBlockedByAntiBotOrAuth: Boolean,
    val parsedTracks: List<ParsedExternalSunoTrack>,
    val statusDetail: String,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Read-only HTTP/HTML metadata extractor for public Suno profile & song pages
 * (`https://suno.com/@anikainc`, `https://suno.com/s/CiycroUUjx6J93qm`).
 *
 * Strictly extracts only genuine fields present in HTML OpenGraph / JSON-LD / `__NEXT_DATA__`.
 * Never fabricates lyrics, dates, view counts, or song data when a site returns 403/429/JS-challenge.
 */
object SunoProfileHttpFetcher {

    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun fetchPublicPage(
        url: String,
        client: OkHttpClient = defaultClient
    ): SunoLiveFetchOutcome {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://suno.com/", ignoreCase = true)) {
            return SunoLiveFetchOutcome(
                sourceUrl = cleanUrl,
                succeeded = false,
                httpCode = null,
                isBlockedByAntiBotOrAuth = false,
                parsedTracks = emptyList(),
                statusDetail = "Invalid source URL: only https://suno.com/ public URLs are permitted."
            )
        }
        return runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "AnikaNexusInventory/1.0 (+https://suno.com/@anikainc)")
                .header("Accept", "text/html,application/xhtml+xml,application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val looksBlocked = resp.code in listOf(401, 403, 429, 503) ||
                    body.contains("cf-browser-verification", ignoreCase = true) ||
                    body.contains("Just a moment...", ignoreCase = true) ||
                    body.contains("Enable JavaScript and cookies to continue", ignoreCase = true)
                if (!resp.isSuccessful || looksBlocked) {
                    val reason = when {
                        looksBlocked -> "External source blocked automated HTTP retrieval (HTTP ${resp.code} / challenge). Preserving verified repo & user-supplied records without inventing fields."
                        else -> "HTTP ${resp.code} from Suno. Preserving verified repo truth & keeping unretrieved fields Pending."
                    }
                    return@use SunoLiveFetchOutcome(
                        sourceUrl = cleanUrl,
                        succeeded = false,
                        httpCode = resp.code,
                        isBlockedByAntiBotOrAuth = looksBlocked,
                        parsedTracks = emptyList(),
                        statusDetail = reason
                    )
                }

                val tracks = parseSunoHtmlDocument(body, cleanUrl)
                if (tracks.isEmpty()) {
                    SunoLiveFetchOutcome(
                        sourceUrl = cleanUrl,
                        succeeded = false,
                        httpCode = resp.code,
                        isBlockedByAntiBotOrAuth = false,
                        parsedTracks = emptyList(),
                        statusDetail = "HTTP ${resp.code} returned page shell with no embedded SSR track metadata (JS-rendered client bundle). Keeping unretrieved fields Pending."
                    )
                } else {
                    SunoLiveFetchOutcome(
                        sourceUrl = cleanUrl,
                        succeeded = true,
                        httpCode = resp.code,
                        isBlockedByAntiBotOrAuth = false,
                        parsedTracks = tracks,
                        statusDetail = "Retrieved ${tracks.size} track metadata record(s) from $cleanUrl (HTTP ${resp.code})."
                    )
                }
            }
        }.getOrElse { err ->
            SunoLiveFetchOutcome(
                sourceUrl = cleanUrl,
                succeeded = false,
                httpCode = null,
                isBlockedByAntiBotOrAuth = false,
                parsedTracks = emptyList(),
                statusDetail = "Live retrieval unreachable (${err.message ?: "network error"}). Preserving existing records & Pending markers."
            )
        }
    }

    /**
     * Pure-Kotlin HTML parser extracting genuine Suno clip JSON (`__NEXT_DATA__`), JSON-LD,
     * and OpenGraph tags (`og:title`, `og:description`, `og:image`, `og:audio`).
     */
    fun parseSunoHtmlDocument(html: String, sourceUrl: String): List<ParsedExternalSunoTrack> {
        if (html.isBlank()) return emptyList()
        val found = mutableListOf<ParsedExternalSunoTrack>()
        val seenKeys = mutableSetOf<String>()

        // 1. Try Next.js __NEXT_DATA__ JSON payload (common SSR pattern)
        val nextDataMatch = Regex(
            "<script[^>]+id=[\"']__NEXT_DATA__[\"'][^>]*>([\\s\\S]*?)</script>",
            RegexOption.IGNORE_CASE
        ).find(html)
        if (nextDataMatch != null) {
            runCatching {
                val root = mapAdapter.fromJson(nextDataMatch.groupValues[1].trim())
                if (root != null) {
                    collectClipsFromJsonTree(root, sourceUrl, found, seenKeys)
                }
            }
        }

        // 2. Try JSON-LD MusicRecording blocks
        Regex(
            "<script[^>]+type=[\"']application/ld\\+json[\"'][^>]*>([\\s\\S]*?)</script>",
            RegexOption.IGNORE_CASE
        ).findAll(html).forEach { match ->
            runCatching {
                val root = mapAdapter.fromJson(match.groupValues[1].trim())
                val type = root?.get("@type")?.toString().orEmpty()
                if (root != null && type.contains("Music", ignoreCase = true)) {
                    val title = root["name"]?.toString()?.trim().orEmpty()
                    val url = root["url"]?.toString()?.trim().orEmpty().ifBlank { sourceUrl }
                    val id = extractTrackIdFromUrl(url)
                    if (title.isNotBlank() && seenKeys.add(id.ifBlank { title.lowercase(Locale.US) })) {
                        found.add(
                            ParsedExternalSunoTrack(
                                sunoTrackId = id,
                                sourceUrl = url,
                                profileUrl = SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL,
                                title = title,
                                artist = (root["byArtist"] as? Map<*, *>)?.get("name")?.toString()?.trim().orEmpty().ifBlank { "@anikainc" },
                                artworkUrl = root["image"]?.toString()?.trim().orEmpty(),
                                publishedDateIso = root["datePublished"]?.toString()?.trim().orEmpty(),
                                genre = root["genre"]?.toString()?.trim().orEmpty(),
                                runtime = root["duration"]?.toString()?.trim().orEmpty()
                            )
                        )
                    }
                }
            }
        }

        // 3. Fallback: OpenGraph tags for single-track URLs (`/s/...` or `/song/...`)
        if (found.isEmpty() && (sourceUrl.contains("/s/") || sourceUrl.contains("/song/"))) {
            val ogTitle = extractMetaTag(html, "og:title")
                .replace(Regex("\\s*\\|\\s*Suno.*$", RegexOption.IGNORE_CASE), "")
                .trim()
            if (ogTitle.isNotBlank()) {
                val ogDesc = extractMetaTag(html, "og:description")
                val ogImage = extractMetaTag(html, "og:image")
                val ogAudio = extractMetaTag(html, "og:audio")
                val trackId = extractTrackIdFromUrl(sourceUrl)
                found.add(
                    ParsedExternalSunoTrack(
                        sunoTrackId = trackId,
                        sourceUrl = sourceUrl,
                        profileUrl = SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL,
                        title = ogTitle,
                        artist = "@anikainc",
                        audioUrl = ogAudio,
                        artworkUrl = ogImage,
                        productionDetails = ogDesc
                    )
                )
            }
        }
        return found
    }

    private fun collectClipsFromJsonTree(
        node: Any?,
        sourceUrl: String,
        out: MutableList<ParsedExternalSunoTrack>,
        seenKeys: MutableSet<String>
    ) {
        when (node) {
            is Map<*, *> -> {
                val rawTitle = node["title"]?.toString()?.trim().orEmpty()
                val rawId = node["id"]?.toString()?.trim().orEmpty()
                val hasClipMarkers = node.containsKey("audio_url") ||
                    node.containsKey("metadata") ||
                    node.containsKey("major_model_version") ||
                    node.containsKey("play_count")
                if (rawTitle.isNotBlank() && rawId.isNotBlank() && hasClipMarkers) {
                    val meta = node["metadata"] as? Map<*, *>
                    val lyrics = meta?.get("prompt")?.toString()?.trim().orEmpty()
                    val tags = meta?.get("tags")?.toString()?.trim().orEmpty()
                    val durSec = (meta?.get("duration") as? Number)?.toDouble()
                    val runtime = durSec?.let { formatDurationSec(it) }.orEmpty()
                    val handle = node["handle"]?.toString()?.trim()?.let {
                        if (it.startsWith("@")) it else "@$it"
                    } ?: node["display_name"]?.toString()?.trim().orEmpty().ifBlank { "@anikainc" }
                    val clipUrl = if (sourceUrl.contains(rawId, ignoreCase = true)) {
                        sourceUrl
                    } else {
                        "https://suno.com/song/$rawId"
                    }
                    if (seenKeys.add(rawId.lowercase(Locale.US))) {
                        out.add(
                            ParsedExternalSunoTrack(
                                sunoTrackId = rawId,
                                sourceUrl = clipUrl,
                                profileUrl = if (handle.startsWith("@")) "https://suno.com/$handle" else SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL,
                                title = rawTitle,
                                artist = handle,
                                lyrics = lyrics,
                                audioUrl = node["audio_url"]?.toString()?.trim().orEmpty(),
                                artworkUrl = (node["image_large_url"] ?: node["image_url"])?.toString()?.trim().orEmpty(),
                                createdDateIso = node["created_at"]?.toString()?.trim().orEmpty(),
                                publishedDateIso = node["created_at"]?.toString()?.trim().orEmpty(),
                                genre = extractGenre(tags),
                                runtime = runtime,
                                modelVersion = node["major_model_version"]?.toString()?.trim().orEmpty(),
                                productionDetails = tags,
                                playsCount = (node["play_count"] as? Number)?.toInt(),
                                likesCount = (node["upvote_count"] as? Number)?.toInt()
                            )
                        )
                    }
                }
                node.values.forEach { v -> collectClipsFromJsonTree(v, sourceUrl, out, seenKeys) }
            }
            is List<*> -> node.forEach { item -> collectClipsFromJsonTree(item, sourceUrl, out, seenKeys) }
        }
    }

    private fun extractMetaTag(html: String, propertyName: String): String {
        val rx1 = Regex(
            "<meta[^>]+(?:property|name)=[\"']${Regex.escape(propertyName)}[\"'][^>]+content=[\"']([^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        val rx2 = Regex(
            "<meta[^>]+content=[\"']([^\"']*)[\"'][^>]+(?:property|name)=[\"']${Regex.escape(propertyName)}[\"']",
            RegexOption.IGNORE_CASE
        )
        return (rx1.find(html) ?: rx2.find(html))?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun extractTrackIdFromUrl(url: String): String =
        url.substringBefore('?').trimEnd('/').substringAfterLast('/').trim()

    private fun formatDurationSec(seconds: Double): String {
        val total = seconds.toInt().coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    private fun extractGenre(tags: String): String {
        val lower = tags.lowercase(Locale.US)
        return when {
            "drill" in lower -> "Drill"
            "trap" in lower -> "Trap"
            "hip hop" in lower -> "Hip Hop"
            "rap" in lower -> "Rap"
            else -> tags.substringBefore(',').trim().takeIf { it.length in 2..28 }.orEmpty()
        }
    }
}
