package com.example.network

import android.util.Base64
import com.example.domain.AppBuilderServiceIds
import com.example.domain.BranchCommitComparison
import com.example.domain.BuilderPlatformOrigin
import com.example.domain.DeploymentProbeResult
import com.example.domain.DiscoveredExternalRepo
import com.example.domain.DiscoveredSourceFile
import com.example.domain.RepoInspectionPayload
import com.example.util.AppBuilderSecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Shared hardened HTTP client builder for all external app builder adapters.
 * Never logs Authorization or PRIVATE-TOKEN headers.
 */
object AppBuilderHttpFactory {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Live HTTPS deployment reachability probe (HEAD with GET fallback for servers rejecting HEAD).
     */
    suspend fun probeDeploymentUrl(rawUrl: String): DeploymentProbeResult = withContext(Dispatchers.IO) {
        val valid = AppBuilderSecurityGuard.validateHttpsUrl(rawUrl)
        if (valid.isFailure) {
            return@withContext DeploymentProbeResult(
                url = rawUrl,
                isReachable = false,
                httpStatusCode = null,
                latencyMs = 0L,
                detail = valid.exceptionOrNull()?.message ?: "Invalid HTTPS URL"
            )
        }
        val url = valid.getOrThrow()
        val startNs = System.nanoTime()
        runCatching {
            val headReq = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "AnikaMetaMuse/9.1")
                .build()
            client.newCall(headReq).execute().use { resp ->
                val latency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                if (resp.code == 405 || resp.code == 501) {
                    val getReq = Request.Builder()
                        .url(url)
                        .get()
                        .header("User-Agent", "AnikaMetaMuse/9.1")
                        .build()
                    client.newCall(getReq).execute().use { getResp ->
                        val getLatency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                        DeploymentProbeResult(
                            url = url,
                            isReachable = getResp.code in 200..399,
                            httpStatusCode = getResp.code,
                            latencyMs = getLatency,
                            detail = "HTTP ${getResp.code} ${getResp.message} (${getLatency} ms)"
                        )
                    }
                } else {
                    DeploymentProbeResult(
                        url = url,
                        isReachable = resp.code in 200..399,
                        httpStatusCode = resp.code,
                        latencyMs = latency,
                        detail = "HTTP ${resp.code} ${resp.message} (${latency} ms)"
                    )
                }
            }
        }.getOrElse { ex ->
            val latency = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            DeploymentProbeResult(
                url = url,
                isReachable = false,
                httpStatusCode = null,
                latencyMs = latency,
                detail = "Probe failed: ${AppBuilderSecurityGuard.redactSecrets(ex.message ?: ex.javaClass.simpleName)}"
            )
        }
    }
}

data class GitHubAuthVerification(
    val login: String,
    val displayName: String,
    val scopes: String,
    val publicRepos: Int,
    val privateRepos: Int
)

/**
 * Real GitHub REST API v3 synchronization adapter (https://api.github.com).
 * Supports both authenticated (OAuth/PAT with least-privilege scope inspection) and public read-only inspection.
 */
class GitHubSyncAdapter(
    private val client: OkHttpClient = AppBuilderHttpFactory.client
) {
    companion object {
        const val API_BASE = "https://api.github.com"

        private val KEY_CONFIG_FILES = listOf(
            "package.json",
            ".replit",
            "replit.nix",
            "components.json",
            "pyproject.toml",
            "requirements.txt",
            "supabase/config.toml",
            "prisma/schema.prisma",
            "app/build.gradle.kts",
            "vercel.json",
            "netlify.toml",
            "firebase.json",
            "Dockerfile",
            ".env.example"
        )

        /**
         * Parses `https://github.com/owner/repo(.git)` or `owner/repo` into Pair(owner, repo).
         */
        fun parseOwnerAndRepo(rawInput: String): Pair<String, String>? {
            val trimmed = rawInput.trim().removeSuffix("/")
            if (trimmed.isEmpty()) return null
            val cleaned = if (trimmed.startsWith("https://github.com/", ignoreCase = true)) {
                trimmed.substringAfter("github.com/", "")
            } else if (trimmed.startsWith("http://github.com/", ignoreCase = true)) {
                trimmed.substringAfter("github.com/", "")
            } else if (trimmed.startsWith("git@github.com:", ignoreCase = true)) {
                trimmed.substringAfter("git@github.com:", "")
            } else {
                trimmed
            }
            val segments = cleaned.split('/').filter { it.isNotBlank() }
            if (segments.size < 2) return null
            val owner = segments[0].trim()
            val repo = segments[1].trim().removeSuffix(".git")
            val validSegment = Regex("^[A-Za-z0-9._-]+$")
            if (!validSegment.matches(owner) || !validSegment.matches(repo)) return null
            return owner to repo
        }
    }

    private fun buildRequest(url: String, token: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "AnikaMetaMuse/9.1")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer ${token.trim()}")
        }
        return builder
    }

    suspend fun verifyAuth(token: String): Result<GitHubAuthVerification> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext Result.failure(IllegalArgumentException("GitHub token is empty."))
        runCatching {
            val req = buildRequest("$API_BASE/user", token).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub auth failed (HTTP ${resp.code}): ${extractGitHubMessage(body)}")
                }
                val json = JSONObject(body)
                val scopes = resp.header("X-OAuth-Scopes")?.takeIf { it.isNotBlank() }
                    ?: "fine-grained (check token permissions)"
                GitHubAuthVerification(
                    login = json.optString("login", "unknown"),
                    displayName = json.optString("name").ifBlank { json.optString("login", "unknown") },
                    scopes = scopes,
                    publicRepos = json.optInt("public_repos", 0),
                    privateRepos = json.optInt("total_private_repos", 0)
                )
            }
        }
    }

    suspend fun discoverRepositories(
        token: String?,
        publicOwner: String? = null
    ): Result<List<DiscoveredExternalRepo>> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = when {
                !token.isNullOrBlank() && publicOwner.isNullOrBlank() ->
                    "$API_BASE/user/repos?sort=updated&per_page=30&affiliation=owner,collaborator,organization_member"
                !publicOwner.isNullOrBlank() -> {
                    val encodedOwner = URLEncoder.encode(publicOwner.trim(), StandardCharsets.UTF_8.name())
                    "$API_BASE/users/$encodedOwner/repos?sort=updated&per_page=30"
                }
                else -> error("Provide a GitHub token or a public GitHub username to discover repositories.")
            }
            val req = buildRequest(endpoint, token).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub discovery failed (HTTP ${resp.code}): ${extractGitHubMessage(body)}")
                }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val ownerObj = obj.optJSONObject("owner")
                        val ownerLogin = ownerObj?.optString("login").orEmpty()
                        val homepage = obj.optString("homepage").orEmpty()
                        val description = obj.optString("description").orEmpty()
                        val topicsArr = obj.optJSONArray("topics")
                        val topics = buildList {
                            if (topicsArr != null) {
                                for (t in 0 until topicsArr.length()) add(topicsArr.optString(t))
                            }
                        }
                        val permObj = obj.optJSONObject("permissions")
                        val perms = if (permObj != null) {
                            listOfNotNull(
                                if (permObj.optBoolean("admin")) "admin" else null,
                                if (permObj.optBoolean("push")) "push" else null,
                                if (permObj.optBoolean("pull")) "pull" else null
                            ).joinToString(",").ifBlank { "read" }
                        } else {
                            "public-read"
                        }
                        add(
                            DiscoveredExternalRepo(
                                externalId = obj.optString("id"),
                                name = obj.optString("name"),
                                fullName = obj.optString("full_name"),
                                owner = ownerLogin,
                                repositoryUrl = obj.optString("html_url"),
                                defaultBranch = obj.optString("default_branch", "main"),
                                primaryLanguage = obj.optString("language").ifBlank { "Unknown" },
                                homepageUrl = homepage,
                                isPrivate = obj.optBoolean("private", false),
                                description = description,
                                permissionsSummary = perms,
                                updatedAtIso = obj.optString("updated_at"),
                                platformHint = inferPlatformHint(homepage, description, topics)
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun inspectRepository(
        owner: String,
        repo: String,
        token: String?
    ): Result<RepoInspectionPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val encOwner = URLEncoder.encode(owner, StandardCharsets.UTF_8.name())
            val encRepo = URLEncoder.encode(repo, StandardCharsets.UTF_8.name())
            val metaJson = getJsonObject("$API_BASE/repos/$encOwner/$encRepo", token)
                ?: error("Unable to fetch GitHub repository metadata for $owner/$repo.")

            val defaultBranch = metaJson.optString("default_branch", "main")
            val homepage = metaJson.optString("homepage").orEmpty()
            val primaryLanguage = metaJson.optString("language").ifBlank { "Unknown" }
            val isPrivate = metaJson.optBoolean("private", false)
            val permObj = metaJson.optJSONObject("permissions")
            val perms = if (permObj != null) {
                listOfNotNull(
                    if (permObj.optBoolean("admin")) "admin" else null,
                    if (permObj.optBoolean("maintain")) "maintain" else null,
                    if (permObj.optBoolean("push")) "push" else null,
                    if (permObj.optBoolean("pull")) "pull" else null
                ).joinToString(",").ifBlank { "read" }
            } else {
                "public-read"
            }

            // Latest commit
            val commitJson = runCatching {
                getJsonObject("$API_BASE/repos/$encOwner/$encRepo/commits/${URLEncoder.encode(defaultBranch, "UTF-8")}", token)
            }.getOrNull()
            val commitSha = commitJson?.optString("sha")?.take(12).orEmpty().ifBlank { "unknown" }
            val commitMsg = commitJson?.optJSONObject("commit")?.optString("message")
                ?.lineSequence()?.firstOrNull()?.take(120).orEmpty()

            // File tree (recursive, capped to prevent huge memory allocations)
            val treeJson = runCatching {
                getJsonObject("$API_BASE/repos/$encOwner/$encRepo/git/trees/${URLEncoder.encode(defaultBranch, "UTF-8")}?recursive=1", token)
            }.getOrNull()
            val treeArr = treeJson?.optJSONArray("tree")
            val paths = mutableListOf<String>()
            val sampleFiles = mutableListOf<DiscoveredSourceFile>()
            if (treeArr != null) {
                val limit = minOf(treeArr.length(), 600)
                for (i in 0 until limit) {
                    val item = treeArr.optJSONObject(i) ?: continue
                    val type = item.optString("type")
                    val path = item.optString("path")
                    if (type == "blob" && path.isNotBlank()) {
                        paths.add(path)
                        if (sampleFiles.size < 40) {
                            sampleFiles.add(
                                DiscoveredSourceFile(
                                    path = path,
                                    sizeBytes = item.optLong("size", 0L),
                                    sha = item.optString("sha").take(10)
                                )
                            )
                        }
                    }
                }
            }

            // Fetch key configuration files (up to 6 existing ones to stay fast & rate-limit friendly)
            val keyFiles = mutableMapOf<String, String>()
            val pathSet = paths.toSet()
            KEY_CONFIG_FILES.filter { it in pathSet }.take(6).forEach { cfgPath ->
                val content = fetchFileContent(owner, repo, cfgPath, token).getOrNull()
                if (!content.isNullOrBlank()) {
                    keyFiles[cfgPath] = content
                }
            }

            // GitHub Actions latest build run
            val buildStatus = runCatching {
                val runsJson = getJsonObject("$API_BASE/repos/$encOwner/$encRepo/actions/runs?per_page=1", token)
                val firstRun = runsJson?.optJSONArray("workflow_runs")?.optJSONObject(0)
                if (firstRun != null) {
                    val st = firstRun.optString("status")
                    val conc = firstRun.optString("conclusion")
                    if (conc.isNotBlank() && conc != "null") "${st.uppercase(Locale.US)} (${conc.uppercase(Locale.US)})"
                    else st.uppercase(Locale.US)
                } else {
                    "NO_CI_RUNS"
                }
            }.getOrDefault("UNAVAILABLE")

            // Latest deployment
            var deployStatus = "NOT_REPORTED"
            var deployUrl = homepage
            runCatching {
                val req = buildRequest("$API_BASE/repos/$encOwner/$encRepo/deployments?per_page=1", token).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string().orEmpty())
                        if (arr.length() > 0) {
                            val dep = arr.getJSONObject(0)
                            val env = dep.optString("environment", "default")
                            val statusesUrl = dep.optString("statuses_url")
                            deployStatus = "ENV:$env"
                            if (statusesUrl.startsWith("https://api.github.com/")) {
                                val stReq = buildRequest("$statusesUrl?per_page=1", token).get().build()
                                client.newCall(stReq).execute().use { stResp ->
                                    if (stResp.isSuccessful) {
                                        val stArr = JSONArray(stResp.body?.string().orEmpty())
                                        if (stArr.length() > 0) {
                                            val stObj = stArr.getJSONObject(0)
                                            deployStatus = "${env.uppercase(Locale.US)}:${stObj.optString("state").uppercase(Locale.US)}"
                                            val envUrl = stObj.optString("environment_url")
                                            if (envUrl.startsWith("https://") && deployUrl.isBlank()) {
                                                deployUrl = envUrl
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            RepoInspectionPayload(
                fullName = metaJson.optString("full_name", "$owner/$repo"),
                owner = owner,
                repoName = repo,
                repositoryUrl = metaJson.optString("html_url", "https://github.com/$owner/$repo"),
                defaultBranch = defaultBranch,
                latestCommitSha = commitSha,
                latestCommitMessage = AppBuilderSecurityGuard.redactSecrets(commitMsg),
                primaryLanguage = primaryLanguage,
                homepageUrl = homepage,
                isPrivate = isPrivate,
                permissionsSummary = perms,
                buildStatus = buildStatus,
                deploymentStatus = deployStatus,
                deploymentUrl = deployUrl,
                filePaths = paths,
                keyFilesContent = keyFiles,
                sampleSourceFiles = sampleFiles
            )
        }
    }

    suspend fun fetchFileContent(
        owner: String,
        repo: String,
        path: String,
        token: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safePath = path.trim().trimStart('/')
            if (safePath.contains("..")) error("Invalid path traversal sequence.")
            val encodedPath = safePath.split('/').joinToString("/") {
                URLEncoder.encode(it, StandardCharsets.UTF_8.name()).replace("+", "%20")
            }
            val json = getJsonObject("$API_BASE/repos/$owner/$repo/contents/$encodedPath", token)
                ?: error("File not accessible: $safePath")
            val encoding = json.optString("encoding")
            val rawContent = json.optString("content")
            val decoded = if (encoding.equals("base64", ignoreCase = true) && rawContent.isNotBlank()) {
                val bytes = Base64.decode(rawContent.replace("\n", ""), Base64.DEFAULT)
                String(bytes, StandardCharsets.UTF_8)
            } else {
                rawContent
            }
            AppBuilderSecurityGuard.redactSecrets(decoded.take(65_536))
        }
    }

    suspend fun compareCommits(
        owner: String,
        repo: String,
        base: String,
        head: String,
        token: String?
    ): Result<BranchCommitComparison> = withContext(Dispatchers.IO) {
        runCatching {
            val encBase = URLEncoder.encode(base.trim(), StandardCharsets.UTF_8.name())
            val encHead = URLEncoder.encode(head.trim(), StandardCharsets.UTF_8.name())
            val json = getJsonObject("$API_BASE/repos/$owner/$repo/compare/$encBase...$encHead", token)
                ?: error("Could not compare $base...$head.")
            val status = json.optString("status", "unknown")
            val aheadBy = json.optInt("ahead_by", 0)
            val behindBy = json.optInt("behind_by", 0)
            val filesArr = json.optJSONArray("files")
            val files = buildList {
                if (filesArr != null) {
                    val limit = minOf(filesArr.length(), 20)
                    for (i in 0 until limit) {
                        add(filesArr.getJSONObject(i).optString("filename"))
                    }
                }
            }
            val diverged = status.equals("diverged", ignoreCase = true)
            BranchCommitComparison(
                repoFullName = "$owner/$repo",
                baseBranch = base,
                headBranch = head,
                status = status.uppercase(Locale.US),
                aheadBy = aheadBy,
                behindBy = behindBy,
                changedFilesCount = filesArr?.length() ?: 0,
                sampleChangedFiles = files,
                hasPotentialConflict = diverged,
                summary = if (diverged) {
                    "Diverged: $aheadBy ahead, $behindBy behind — manual conflict review required before merge."
                } else {
                    "Status $status: $aheadBy ahead, $behindBy behind (${filesArr?.length() ?: 0} files touched)."
                }
            )
        }
    }

    /**
     * Creates an isolated development branch from baseBranch.
     * Strictly refuses writes to protected branches.
     */
    suspend fun createIsolatedBranch(
        owner: String,
        repo: String,
        baseBranch: String,
        newBranchName: String,
        token: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Authenticated GitHub token required to create a branch."))
        }
        val cleanBranch = newBranchName.trim().removePrefix("refs/heads/")
        if (AppBuilderSecurityGuard.isProtectedBranch(cleanBranch)) {
            return@withContext Result.failure(
                IllegalArgumentException("Branch protection blocked write to '$cleanBranch'. Use an isolated 'muse/v91-*' branch.")
            )
        }
        if (!Regex("^[A-Za-z0-9._/-]{3,80}$").matches(cleanBranch) || cleanBranch.contains("..")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid git branch name: '$cleanBranch'."))
        }
        runCatching {
            val refJson = getJsonObject("$API_BASE/repos/$owner/$repo/git/ref/heads/${URLEncoder.encode(baseBranch, "UTF-8")}", token)
                ?: error("Could not resolve base branch '$baseBranch'.")
            val sha = refJson.optJSONObject("object")?.optString("sha").orEmpty()
            if (sha.isBlank()) error("Missing commit SHA on base branch '$baseBranch'.")

            val payload = JSONObject().apply {
                put("ref", "refs/heads/$cleanBranch")
                put("sha", sha)
            }.toString()

            val postReq = buildRequest("$API_BASE/repos/$owner/$repo/git/refs", token)
                .post(payload.toRequestBody(AppBuilderHttpFactory.jsonMediaType))
                .build()
            client.newCall(postReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Branch creation failed (HTTP ${resp.code}): ${extractGitHubMessage(body)}")
                }
                "Created isolated branch '$cleanBranch' at ${sha.take(10)}"
            }
        }
    }

    private fun getJsonObject(url: String, token: String?): JSONObject? {
        val req = buildRequest(url, token).get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("GitHub HTTP ${resp.code}: ${extractGitHubMessage(body)}")
            }
            return JSONObject(body)
        }
    }

    private fun extractGitHubMessage(body: String): String {
        val msg = runCatching { JSONObject(body).optString("message") }.getOrDefault("")
        return AppBuilderSecurityGuard.redactSecrets(msg.ifBlank { body.take(140) })
    }

    private fun inferPlatformHint(
        homepage: String,
        description: String,
        topics: List<String>
    ): BuilderPlatformOrigin {
        val combined = "$homepage $description ${topics.joinToString(" ")}".lowercase(Locale.US)
        val hasLovable = combined.contains("lovable.app") ||
            combined.contains("lovableproject.com") ||
            combined.contains("gptengineer") ||
            topics.any { it.equals("lovable", ignoreCase = true) }
        val hasReplit = combined.contains("replit.app") ||
            combined.contains("repl.co") ||
            combined.contains("replit.com") ||
            topics.any { it.equals("replit", ignoreCase = true) }
        return when {
            hasLovable && hasReplit -> BuilderPlatformOrigin.HYBRID_SYNCED
            hasLovable -> BuilderPlatformOrigin.LOVABLE
            hasReplit -> BuilderPlatformOrigin.REPLIT
            else -> BuilderPlatformOrigin.GITHUB
        }
    }
}

/**
 * Real GitLab REST API v4 synchronization adapter (https://gitlab.com/api/v4 or validated HTTPS host).
 */
class GitLabSyncAdapter(
    private val client: OkHttpClient = AppBuilderHttpFactory.client
) {
    companion object {
        const val DEFAULT_API_BASE = "https://gitlab.com/api/v4"
    }

    suspend fun verifyAuth(apiBaseUrl: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        val validUrl = AppBuilderSecurityGuard.validateHttpsUrl(apiBaseUrl.ifBlank { DEFAULT_API_BASE })
        if (validUrl.isFailure) return@withContext Result.failure(validUrl.exceptionOrNull()!!)
        if (token.isBlank()) return@withContext Result.failure(IllegalArgumentException("GitLab token is empty."))
        val base = validUrl.getOrThrow().trimEnd('/')
        runCatching {
            val req = Request.Builder()
                .url("$base/user")
                .header("PRIVATE-TOKEN", token.trim())
                .header("Accept", "application/json")
                .header("User-Agent", "AnikaMetaMuse/9.1")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("GitLab auth failed (HTTP ${resp.code})")
                val json = JSONObject(body)
                json.optString("username").ifBlank { json.optString("name", "authenticated") }
            }
        }
    }

    suspend fun discoverProjects(apiBaseUrl: String, token: String): Result<List<DiscoveredExternalRepo>> =
        withContext(Dispatchers.IO) {
            val validUrl = AppBuilderSecurityGuard.validateHttpsUrl(apiBaseUrl.ifBlank { DEFAULT_API_BASE })
            if (validUrl.isFailure) return@withContext Result.failure(validUrl.exceptionOrNull()!!)
            if (token.isBlank()) return@withContext Result.failure(IllegalArgumentException("GitLab token required."))
            val base = validUrl.getOrThrow().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$base/projects?membership=true&order_by=updated_at&per_page=25")
                    .header("PRIVATE-TOKEN", token.trim())
                    .header("Accept", "application/json")
                    .header("User-Agent", "AnikaMetaMuse/9.1")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("GitLab discovery failed (HTTP ${resp.code})")
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val ns = obj.optJSONObject("namespace")?.optString("path").orEmpty()
                            add(
                                DiscoveredExternalRepo(
                                    externalId = obj.optString("id"),
                                    name = obj.optString("name"),
                                    fullName = obj.optString("path_with_namespace"),
                                    owner = ns,
                                    repositoryUrl = obj.optString("web_url"),
                                    defaultBranch = obj.optString("default_branch", "main"),
                                    primaryLanguage = "Multi",
                                    homepageUrl = "",
                                    isPrivate = obj.optString("visibility") != "public",
                                    description = obj.optString("description").orEmpty(),
                                    permissionsSummary = "member",
                                    updatedAtIso = obj.optString("last_activity_at"),
                                    platformHint = BuilderPlatformOrigin.GITLAB,
                                    workspaceId = ns
                                )
                            )
                        }
                    }
                }
            }
        }
}

data class McpHandshakeResult(
    val serverName: String,
    val protocolVersion: String,
    val toolNames: List<String>,
    val latencyMs: Long
)

/**
 * Standard Model Context Protocol (MCP) JSON-RPC 2.0 HTTPS client used by Lovable (`lovable.platform.adapter`)
 * and optional user-configured official Replit MCP endpoints (`replit.platform.adapter`).
 * Never guesses or calls undocumented private endpoints.
 */
class StandardMcpJsonRpcAdapter(
    private val serviceId: String,
    private val client: OkHttpClient = AppBuilderHttpFactory.client
) {
    suspend fun handshakeAndListTools(
        endpointUrl: String,
        bearerToken: String
    ): Result<McpHandshakeResult> = withContext(Dispatchers.IO) {
        val validUrl = AppBuilderSecurityGuard.validateHttpsUrl(endpointUrl)
        if (validUrl.isFailure) return@withContext Result.failure(validUrl.exceptionOrNull()!!)
        if (bearerToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Bearer token is required for $serviceId."))
        }
        val url = validUrl.getOrThrow()
        val startNs = System.nanoTime()
        runCatching {
            val initBody = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "initialize")
                put("params", JSONObject().apply {
                    put("protocolVersion", "2024-11-05")
                    put("capabilities", JSONObject())
                    put("clientInfo", JSONObject().apply {
                        put("name", "AnikaMetaMuse")
                        put("version", "9.1.0")
                    })
                })
            }.toString()

            val initJson = postJsonRpc(url, bearerToken, initBody)
            val resultObj = initJson.optJSONObject("result") ?: JSONObject()
            val serverName = resultObj.optJSONObject("serverInfo")?.optString("name")
                ?.ifBlank { serviceId } ?: serviceId
            val protocol = resultObj.optString("protocolVersion", "2024-11-05")

            val listBody = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 2)
                put("method", "tools/list")
                put("params", JSONObject())
            }.toString()

            val tools = runCatching {
                val listJson = postJsonRpc(url, bearerToken, listBody)
                val toolsArr = listJson.optJSONObject("result")?.optJSONArray("tools")
                buildList {
                    if (toolsArr != null) {
                        for (i in 0 until minOf(toolsArr.length(), 40)) {
                            val name = toolsArr.optJSONObject(i)?.optString("name").orEmpty()
                            if (name.isNotBlank()) add(name)
                        }
                    }
                }
            }.getOrDefault(emptyList())

            McpHandshakeResult(
                serverName = serverName,
                protocolVersion = protocol,
                toolNames = tools,
                latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            )
        }
    }

    /**
     * Invokes a discovered MCP tool via JSON-RPC 2.0 `tools/call` and returns a secret-redacted payload.
     */
    suspend fun callTool(
        endpointUrl: String,
        bearerToken: String,
        toolName: String,
        argumentsJson: String = "{}"
    ): Result<String> = withContext(Dispatchers.IO) {
        val validUrl = AppBuilderSecurityGuard.validateHttpsUrl(endpointUrl)
        if (validUrl.isFailure) return@withContext Result.failure(validUrl.exceptionOrNull()!!)
        if (bearerToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Bearer token is required for $serviceId."))
        }
        val cleanTool = toolName.trim()
        if (cleanTool.isBlank() || !Regex("^[A-Za-z0-9._:/-]+$").matches(cleanTool)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid MCP tool name."))
        }
        val url = validUrl.getOrThrow()
        runCatching {
            val argsObj = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }
                .getOrElse { JSONObject() }
            val callBody = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 3)
                put("method", "tools/call")
                put("params", JSONObject().apply {
                    put("name", cleanTool)
                    put("arguments", argsObj)
                })
            }.toString()
            val respJson = postJsonRpc(url, bearerToken, callBody)
            val resultObj = respJson.optJSONObject("result")
            val formatted = resultObj?.toString(2) ?: respJson.toString(2)
            AppBuilderSecurityGuard.redactSecrets(formatted).take(16_000)
        }
    }

    private fun postJsonRpc(url: String, bearerToken: String, payload: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${bearerToken.trim()}")
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .header("User-Agent", "AnikaMetaMuse/9.1")
            .post(payload.toRequestBody(AppBuilderHttpFactory.jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("MCP endpoint returned HTTP ${resp.code}: ${AppBuilderSecurityGuard.redactSecrets(raw.take(140))}")
            }
            val jsonText = if (raw.trimStart().startsWith("data:")) {
                raw.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:")?.trim().orEmpty()
            } else {
                raw
            }
            val parsed = JSONObject(jsonText)
            val errObj = parsed.optJSONObject("error")
            if (errObj != null) {
                error("MCP error ${errObj.optInt("code")}: ${AppBuilderSecurityGuard.redactSecrets(errObj.optString("message"))}")
            }
            return parsed
        }
    }
}

/**
 * `lovable.platform.adapter` — combines supported Lovable MCP/API endpoint calls with GitHub sync discovery.
 */
class LovablePlatformAdapter(
    private val github: GitHubSyncAdapter = GitHubSyncAdapter(),
    private val mcp: StandardMcpJsonRpcAdapter = StandardMcpJsonRpcAdapter(AppBuilderServiceIds.LOVABLE_ADAPTER)
) {
    suspend fun verifyMcpConnection(endpointUrl: String, token: String): Result<McpHandshakeResult> =
        mcp.handshakeAndListTools(endpointUrl, token)

    suspend fun invokeMcpTool(
        endpointUrl: String,
        token: String,
        toolName: String,
        argumentsJson: String = "{}"
    ): Result<String> = mcp.callTool(endpointUrl, token, toolName, argumentsJson)

    suspend fun discoverViaGitHubSync(githubToken: String?, publicOwner: String?): Result<List<DiscoveredExternalRepo>> =
        github.discoverRepositories(githubToken, publicOwner).map { repos ->
            repos.filter {
                it.platformHint == BuilderPlatformOrigin.LOVABLE ||
                    it.platformHint == BuilderPlatformOrigin.HYBRID_SYNCED
            }
        }
}

/**
 * `replit.platform.adapter` — strictly uses supported repository/export workflows (GitHub/GitLab)
 * and optional user-configured official MCP endpoints. Never invents undocumented Replit endpoints.
 */
class ReplitPlatformAdapter(
    private val github: GitHubSyncAdapter = GitHubSyncAdapter(),
    private val mcp: StandardMcpJsonRpcAdapter = StandardMcpJsonRpcAdapter(AppBuilderServiceIds.REPLIT_ADAPTER)
) {
    suspend fun verifyOfficialMcpIfConfigured(endpointUrl: String, token: String): Result<McpHandshakeResult> =
        mcp.handshakeAndListTools(endpointUrl, token)

    suspend fun invokeOfficialMcpTool(
        endpointUrl: String,
        token: String,
        toolName: String,
        argumentsJson: String = "{}"
    ): Result<String> = mcp.callTool(endpointUrl, token, toolName, argumentsJson)

    suspend fun discoverViaGitHubWorkflow(githubToken: String?, publicOwner: String?): Result<List<DiscoveredExternalRepo>> =
        github.discoverRepositories(githubToken, publicOwner).map { repos ->
            repos.filter {
                it.platformHint == BuilderPlatformOrigin.REPLIT ||
                    it.platformHint == BuilderPlatformOrigin.HYBRID_SYNCED
            }
        }
}
