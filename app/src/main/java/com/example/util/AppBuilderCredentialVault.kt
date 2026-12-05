package com.example.util

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Security guardrails for the ANIKA App Builder Connectivity Engine (Meta Muse v9.1 Section G).
 *
 * Enforces:
 * - Strict HTTPS-only outbound endpoint validation with loopback/private/metadata host blocking.
 * - Aggressive secret redaction prior to logging, persistence, UI export, or Gemini prompts.
 * - SHA-256 tamper-evident chained audit digests.
 * - Branch protection against direct overwrites of production branches.
 */
object AppBuilderSecurityGuard {

    private val PROTECTED_BRANCHES = setOf(
        "main", "master", "production", "prod", "live", "stable", "trunk"
    )

    private val REDACTION_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("""github_pat_[A-Za-z0-9_]{16,}""") to "[REDACTED_GITHUB_PAT]",
        Regex("""gh[pousr]_[A-Za-z0-9]{16,}""") to "[REDACTED_GITHUB_TOKEN]",
        Regex("""glpat-[A-Za-z0-9_\-]{12,}""") to "[REDACTED_GITLAB_TOKEN]",
        Regex("""AIza[0-9A-Za-z_\-]{20,}""") to "[REDACTED_GOOGLE_KEY]",
        Regex("""sk-(?:proj-|ant-|live-|test-)?[A-Za-z0-9_\-]{16,}""") to "[REDACTED_API_SECRET]",
        Regex("""(?:lv|lovable|replit)_(?:pat_|key_|tok_)?[A-Za-z0-9_\-]{12,}""", RegexOption.IGNORE_CASE) to "[REDACTED_PLATFORM_TOKEN]",
        Regex("""eyJ[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}""") to "[REDACTED_JWT]",
        Regex("""(?i)(Authorization\s*:\s*)?(Bearer|Token|Basic)\s+[A-Za-z0-9\-._~+/]+=*""") to "$2 [REDACTED_CREDENTIAL]",
        Regex("""(?i)-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----""") to "[REDACTED_PRIVATE_KEY]",
        Regex("""(?i)\b(api_?key|access_?token|refresh_?token|client_?secret|private_?key|password|passwd|secret_?key|supabase_service_role_key)\b(\s*[=:]\s*)([^\s,;'"`&]+)""") to "$1$2[REDACTED]"
    )

    private val IPV4_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    /**
     * Validates an external connector, repository, or deployment URL.
     * Requires HTTPS, forbids embedded userInfo credentials, and blocks local/private/link-local targets.
     */
    fun validateHttpsUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("URL cannot be empty."))
        }
        val uri = runCatching { URI(trimmed) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed URL syntax."))
        }
        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme != "https") {
            return Result.failure(
                IllegalArgumentException("Only HTTPS endpoints are permitted (received '${scheme.ifBlank { "none" }}').")
            )
        }
        if (!uri.userInfo.isNullOrBlank()) {
            return Result.failure(
                IllegalArgumentException("Embedded credentials in URLs are not allowed. Use the encrypted vault instead.")
            )
        }
        val host = uri.host?.lowercase(Locale.US)?.trimEnd('.').orEmpty()
        if (host.isBlank() || !host.contains('.') && host != "localhost") {
            return Result.failure(IllegalArgumentException("URL must specify a valid public hostname."))
        }
        if (isBlockedHost(host)) {
            return Result.failure(
                IllegalArgumentException("Private, loopback, or link-local hosts are blocked for security ($host).")
            )
        }
        return Result.success(trimmed)
    }

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host == "metadata.google.internal" ||
            host == "::1" ||
            host == "[::1]" ||
            host.startsWith("fe80:") ||
            host.startsWith("[fe80:") ||
            host.startsWith("fc") && host.contains(':') ||
            host.startsWith("fd") && host.contains(':') ||
            host.startsWith("[fc") ||
            host.startsWith("[fd")
        ) {
            return true
        }
        val match = IPV4_REGEX.matchEntire(host) ?: return false
        val octets = match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return true
        val (a, b, _, _) = octets
        return when {
            a == 0 -> true // 0.0.0.0/8
            a == 10 -> true // 10.0.0.0/8 private
            a == 127 -> true // 127.0.0.0/8 loopback
            a == 169 && b == 254 -> true // 169.254.0.0/16 link-local & cloud metadata
            a == 172 && b in 16..31 -> true // 172.16.0.0/12 private
            a == 192 && b == 168 -> true // 192.168.0.0/16 private
            a == 100 && b in 64..127 -> true // 100.64.0.0/10 CGNAT
            a >= 224 -> true // multicast / reserved
            else -> false
        }
    }

    /**
     * Strips tokens, API keys, JWTs, bearer headers, and private keys before logging or AI calls.
     */
    fun redactSecrets(input: String): String {
        if (input.isEmpty()) return input
        var sanitized = input
        for ((regex, replacement) in REDACTION_PATTERNS) {
            sanitized = regex.replace(sanitized, replacement)
        }
        return sanitized
    }

    /**
     * Masks a stored credential for safe UI verification (never exposes prefix or secret body).
     */
    fun maskTokenPreview(token: String?): String {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty()) return "Not connected"
        return if (clean.length >= 12) {
            "••••••••${clean.takeLast(4)} (${clean.length} chars)"
        } else {
            "•••••••• (${clean.length} chars)"
        }
    }

    /**
     * Returns true if the branch is protected from automated direct writes.
     */
    fun isProtectedBranch(branchName: String): Boolean {
        val normalized = branchName.trim().lowercase(Locale.US)
        if (normalized in PROTECTED_BRANCHES) return true
        return normalized.startsWith("release/") || normalized.startsWith("hotfix/prod")
    }

    /**
     * Generates a safe isolated branch name for cross-platform Meta Muse changes.
     */
    fun buildIsolatedBranchName(rawSlug: String, timestampMs: Long = System.currentTimeMillis()): String {
        val slug = rawSlug.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(28)
            .ifBlank { "update" }
        val shortStamp = (timestampMs / 1000L).toString(36)
        return "muse/v91-$slug-$shortStamp"
    }

    /**
     * Computes a SHA-256 hash-chained digest for tamper-evident sync and approval audit records.
     */
    fun computeSignedAuditDigest(
        previousDigest: String,
        timestampMs: Long,
        serviceId: String,
        action: String,
        sanitizedDetail: String
    ): String {
        val payload = "${previousDigest.ifBlank { GENESIS_DIGEST }}|$timestampMs|$serviceId|$action|${redactSecrets(sanitizedDetail)}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    const val GENESIS_DIGEST = "0000000000000000000000000000000000000000000000000000000000000000"
}

enum class CredentialProviderKey(val storageKey: String, val label: String) {
    LOVABLE_TOKEN("lovable_token", "Lovable API / MCP Token"),
    LOVABLE_ENDPOINT("lovable_endpoint", "Lovable API / MCP Endpoint"),
    REPLIT_MCP_TOKEN("replit_mcp_token", "Replit Official MCP Token"),
    REPLIT_MCP_ENDPOINT("replit_mcp_endpoint", "Replit Official MCP Endpoint"),
    GITHUB_TOKEN("github_token", "GitHub OAuth / PAT"),
    GITLAB_TOKEN("gitlab_token", "GitLab OAuth / PAT"),
    GITLAB_BASE_URL("gitlab_base_url", "GitLab API Base URL")
}

/**
 * Hardware/AndroidKeyStore-backed AES-256-GCM credential vault for external app builder tokens.
 *
 * Non-secret endpoints may be read as plain strings after HTTPS validation; secret tokens are
 * encrypted with a unique random 12-byte GCM IV per write. On JVM environments lacking
 * AndroidKeyStore (e.g., Robolectric unit tests), secrets stay strictly volatile in-memory
 * and are never written to plaintext disk storage.
 */
class AppBuilderCredentialVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val volatileTestStore = mutableMapOf<String, String>()
    private val keystoreAvailable: Boolean = runCatching { getOrCreateAesKey() != null }.getOrDefault(false)

    fun isKeystoreEncrypted(): Boolean = keystoreAvailable

    fun storeSecret(provider: CredentialProviderKey, rawValue: String): Result<Unit> {
        val cleaned = rawValue.trim()
        if (cleaned.isEmpty()) {
            clear(provider)
            return Result.success(Unit)
        }
        val key = runCatching { getOrCreateAesKey() }.getOrNull()
        return if (key != null) {
            runCatching {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(cleaned.toByteArray(StandardCharsets.UTF_8))
                val combined = ByteArray(1 + iv.size + encrypted.size)
                combined[0] = iv.size.toByte()
                System.arraycopy(iv, 0, combined, 1, iv.size)
                System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
                val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
                prefs.edit().putString("enc_${provider.storageKey}", encoded).apply()
            }
        } else {
            // Never persist plaintext secrets to SharedPreferences when Keystore is unavailable.
            synchronized(volatileTestStore) {
                volatileTestStore[provider.storageKey] = cleaned
            }
            Result.success(Unit)
        }
    }

    fun getSecret(provider: CredentialProviderKey): String? {
        val encoded = prefs.getString("enc_${provider.storageKey}", null)
        if (!encoded.isNullOrBlank()) {
            val key = runCatching { getOrCreateAesKey() }.getOrNull() ?: return null
            return runCatching {
                val combined = Base64.decode(encoded, Base64.NO_WRAP)
                if (combined.size < 2) return null
                val ivLen = combined[0].toInt() and 0xFF
                if (combined.size <= 1 + ivLen) return null
                val iv = combined.copyOfRange(1, 1 + ivLen)
                val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(cipherText), StandardCharsets.UTF_8)
            }.getOrNull()
        }
        return synchronized(volatileTestStore) { volatileTestStore[provider.storageKey] }
    }

    fun hasSecret(provider: CredentialProviderKey): Boolean = !getSecret(provider).isNullOrBlank()

    fun getMaskedPreview(provider: CredentialProviderKey): String =
        AppBuilderSecurityGuard.maskTokenPreview(getSecret(provider))

    fun storeEndpointUrl(provider: CredentialProviderKey, rawUrl: String): Result<String> {
        val cleaned = rawUrl.trim()
        if (cleaned.isEmpty()) {
            clear(provider)
            return Result.success("")
        }
        val validated = AppBuilderSecurityGuard.validateHttpsUrl(cleaned)
        if (validated.isFailure) return validated
        prefs.edit().putString("url_${provider.storageKey}", validated.getOrThrow()).apply()
        return validated
    }

    fun getEndpointUrl(provider: CredentialProviderKey, defaultUrl: String = ""): String {
        return prefs.getString("url_${provider.storageKey}", null)?.takeIf { it.isNotBlank() } ?: defaultUrl
    }

    fun clear(provider: CredentialProviderKey) {
        prefs.edit()
            .remove("enc_${provider.storageKey}")
            .remove("url_${provider.storageKey}")
            .apply()
        synchronized(volatileTestStore) {
            volatileTestStore.remove(provider.storageKey)
        }
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        synchronized(volatileTestStore) {
            volatileTestStore.clear()
        }
    }

    private fun getOrCreateAesKey(): SecretKey? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "anika_app_builder_encrypted_vault_v91"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "anika_muse_v91_builder_aes_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
