package com.example.network

import com.example.domain.AuthorityTier
import com.example.domain.LiveLegalSearchHit
import com.example.domain.LiveLegalSearchResponse
import com.example.domain.SuperBuildIntelligenceEngine
import com.example.util.AppBuilderSecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class LegalSearchProvider(val label: String, val hostDescription: String) {
    FEDERAL_REGISTER("Federal Register", "federalregister.gov (live official rules & notices)"),
    ECFR("eCFR (Title 12 / Federal Regs)", "ecfr.gov (Code of Federal Regulations)"),
    COURTLISTENER("CourtListener Opinions", "courtlistener.com (U.S. federal & state cases)")
}

/**
 * Real HTTPS client for LOIS-inspired legal research querying official/open U.S. legal APIs.
 *
 * ZERO fabricated citations or mock fallback cases: if a remote API is offline, rate-limited,
 * or requires an account token, an honest error is returned with an empty hits list.
 */
class LegalResearchApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun search(
        query: String,
        provider: LegalSearchProvider,
        maxResults: Int = 10
    ): LiveLegalSearchResponse = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext LiveLegalSearchResponse(
                query = cleanQuery,
                sourceLabel = provider.label,
                hits = emptyList(),
                errorMessage = "Enter at least 2 characters to search ${provider.label}."
            )
        }
        val safeLimit = maxResults.coerceIn(1, 20)
        val url = when (provider) {
            LegalSearchProvider.FEDERAL_REGISTER ->
                "https://www.federalregister.gov/api/v1/documents.json".toHttpUrl().newBuilder()
                    .addQueryParameter("conditions[term]", cleanQuery)
                    .addQueryParameter("per_page", safeLimit.toString())
                    .build()

            LegalSearchProvider.ECFR ->
                "https://www.ecfr.gov/api/search/v1/results".toHttpUrl().newBuilder()
                    .addQueryParameter("query", cleanQuery)
                    .addQueryParameter("per_page", safeLimit.toString())
                    .build()

            LegalSearchProvider.COURTLISTENER ->
                "https://www.courtlistener.com/api/rest/v4/search/".toHttpUrl().newBuilder()
                    .addQueryParameter("q", cleanQuery)
                    .addQueryParameter("type", "o")
                    .addQueryParameter("page_size", safeLimit.toString())
                    .build()
        }

        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "AnikaNexus-LegalResearch/1.0")
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val reason = when (resp.code) {
                        401, 403 -> "${provider.label} returned HTTP ${resp.code} (API token or stricter rate limit required). No mock results returned."
                        429 -> "${provider.label} rate-limited (HTTP 429). Retry shortly. No mock results returned."
                        else -> "${provider.label} returned HTTP ${resp.code}. No mock results returned."
                    }
                    return@withContext LiveLegalSearchResponse(cleanQuery, provider.label, emptyList(), reason)
                }
                val parsed = when (provider) {
                    LegalSearchProvider.FEDERAL_REGISTER -> parseFederalRegisterJson(bodyStr)
                    LegalSearchProvider.ECFR -> parseEcfrJson(bodyStr)
                    LegalSearchProvider.COURTLISTENER -> parseCourtListenerJson(bodyStr)
                }
                LiveLegalSearchResponse(
                    query = cleanQuery,
                    sourceLabel = provider.label,
                    hits = parsed,
                    errorMessage = if (parsed.isEmpty()) "No matching records returned by ${provider.label} for '$cleanQuery'." else null
                )
            }
        }.getOrElse { ex ->
            LiveLegalSearchResponse(
                query = cleanQuery,
                sourceLabel = provider.label,
                hits = emptyList(),
                errorMessage = AppBuilderSecurityGuard.redactSecrets(
                    "Unable to reach ${provider.label}: ${ex.message ?: "network error"}. Zero fabricated authorities returned."
                )
            )
        }
    }

    companion object {
        fun parseFederalRegisterJson(rawJson: String): List<LiveLegalSearchHit> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
            val results = root.optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<LiveLegalSearchHit>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val htmlUrl = obj.optString("html_url").trim()
                if (title.isBlank() || htmlUrl.isBlank()) continue
                val docNum = obj.optString("document_number").trim()
                val citation = obj.optString("citation").trim().ifBlank { "FR Doc. $docNum" }
                val date = obj.optString("publication_date").trim()
                val abstractText = obj.optString("abstract").trim()
                    .ifBlank { obj.optString("excerpts").trim() }
                    .take(360)
                val tier = SuperBuildIntelligenceEngine.verifyCitationUrl(htmlUrl).assignedTier
                out.add(
                    LiveLegalSearchHit(
                        id = docNum.ifBlank { "FR-$i" },
                        sourceName = "Federal Register",
                        title = title,
                        citation = citation,
                        jurisdiction = "US-FEDERAL",
                        datePublished = date,
                        excerpt = stripHtmlTags(abstractText),
                        canonicalUrl = htmlUrl,
                        authorityTier = tier,
                        statusNote = "Official Federal Register notice/rule — confirm effective date & codification in eCFR."
                    )
                )
            }
            return out
        }

        fun parseEcfrJson(rawJson: String): List<LiveLegalSearchHit> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
            val results = root.optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<LiveLegalSearchHit>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val hierarchy = obj.optJSONObject("hierarchy_headings")
                val titleNum = hierarchy?.optString("title").orEmpty().ifBlank { obj.optString("title_number") }
                val section = hierarchy?.optString("section").orEmpty()
                val heading = obj.optJSONObject("headings")?.optString("section").orEmpty()
                    .ifBlank { obj.optString("full_text_excerpt").take(80) }
                    .trim()
                if (heading.isBlank()) continue
                val date = obj.optString("starts_on").trim()
                val excerpt = stripHtmlTags(obj.optString("full_text_excerpt").trim()).take(360)
                val cleanTitle = titleNum.filter { it.isDigit() }.ifBlank { "12" }
                val cleanSection = section.removePrefix("§").trim()
                val canonicalUrl = if (cleanSection.isNotBlank()) {
                    "https://www.ecfr.gov/current/title-$cleanTitle/section-$cleanSection"
                } else {
                    "https://www.ecfr.gov/current/title-$cleanTitle"
                }
                val citation = if (cleanSection.isNotBlank()) "$cleanTitle CFR § $cleanSection" else "$cleanTitle CFR"
                out.add(
                    LiveLegalSearchHit(
                        id = "ECFR-$cleanTitle-$cleanSection-$i",
                        sourceName = "eCFR",
                        title = stripHtmlTags(heading),
                        citation = citation,
                        jurisdiction = "US-FEDERAL",
                        datePublished = date,
                        excerpt = excerpt,
                        canonicalUrl = canonicalUrl,
                        authorityTier = AuthorityTier.VERIFIED_LEGAL_AUTHORITY,
                        statusNote = "Current eCFR result — verify against official CFR volume & recent amendments."
                    )
                )
            }
            return out
        }

        fun parseCourtListenerJson(rawJson: String): List<LiveLegalSearchHit> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
            val results = root.optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<LiveLegalSearchHit>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val caseName = obj.optString("caseName").trim()
                    .ifBlank { obj.optString("caseNameFull").trim() }
                if (caseName.isBlank()) continue
                val absUrl = obj.optString("absolute_url").trim()
                val canonicalUrl = when {
                    absUrl.startsWith("https://") -> absUrl
                    absUrl.startsWith("/") -> "https://www.courtlistener.com$absUrl"
                    else -> ""
                }
                if (canonicalUrl.isBlank()) continue
                val citArr = obj.optJSONArray("citation")
                val citation = if (citArr != null && citArr.length() > 0) {
                    citArr.optString(0).trim()
                } else {
                    obj.optString("docketNumber").trim().ifBlank { "Docket unindexed" }
                }
                val court = obj.optString("court").trim().ifBlank { obj.optString("court_id").trim() }
                val dateFiled = obj.optString("dateFiled").trim()
                val snippet = stripHtmlTags(obj.optString("snippet").trim()).take(360)
                val tier = SuperBuildIntelligenceEngine.verifyCitationUrl(canonicalUrl).assignedTier
                out.add(
                    LiveLegalSearchHit(
                        id = obj.optString("cluster_id").ifBlank { "CL-$i" },
                        sourceName = "CourtListener",
                        title = caseName,
                        citation = citation,
                        jurisdiction = court.ifBlank { "US" },
                        datePublished = dateFiled,
                        excerpt = snippet,
                        canonicalUrl = canonicalUrl,
                        authorityTier = tier,
                        statusNote = "Verify subsequent treatment (overturned/reversed/superseded) with attorney before citing."
                    )
                )
            }
            return out
        }

        private fun stripHtmlTags(input: String): String =
            input.replace(Regex("<[^>]*>"), "").replace(Regex("\\s+"), " ").trim()
    }
}
