package com.example.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Append-only security & operational audit log persisted in app-private storage (`filesDir/audit.log`),
 * capped at 2,000 lines and automatically scrubbing tokens, API keys, and JWT secrets.
 */
class AppPrivateAuditFileLogger(context: Context) {

    private val auditFile = File(context.filesDir, LOG_FILE_NAME)

    fun append(
        category: String,
        action: String,
        detail: String,
        severity: String = "INFO"
    ) {
        val cleanCat = sanitizeSegment(category).take(32)
        val cleanAct = sanitizeSegment(action).take(64)
        val cleanSev = sanitizeSegment(severity).take(12)
        val cleanDetail = sanitizeSecrets(detail).replace('\n', ' ').replace('\r', ' ').take(280)
        val timestamp = formatIsoUtc(System.currentTimeMillis())
        val line = "$timestamp | $cleanSev | $cleanCat | $cleanAct | $cleanDetail"

        synchronized(fileLock) {
            runCatching {
                auditFile.parentFile?.mkdirs()
                val existing = if (auditFile.exists()) auditFile.readLines() else emptyList()
                val combined = (existing + line)
                val trimmed = if (combined.size > MAX_LINES) {
                    combined.takeLast(MAX_LINES)
                } else {
                    combined
                }
                auditFile.writeText(trimmed.joinToString("\n", postfix = "\n"))
            }
        }
    }

    fun readTailLines(limit: Int = 50): List<String> = synchronized(fileLock) {
        if (!auditFile.exists()) return emptyList()
        runCatching {
            auditFile.readLines().filter { it.isNotBlank() }.takeLast(limit.coerceAtLeast(1))
        }.getOrDefault(emptyList())
    }

    fun lineCount(): Int = synchronized(fileLock) {
        if (!auditFile.exists()) return 0
        runCatching { auditFile.readLines().count { it.isNotBlank() } }.getOrDefault(0)
    }

    fun readAllForExport(): String = synchronized(fileLock) {
        if (!auditFile.exists()) return ""
        runCatching { auditFile.readText() }.getOrDefault("")
    }

    fun getLogFile(): File = auditFile

    companion object {
        const val LOG_FILE_NAME = "audit.log"
        const val MAX_LINES = 2000
        private val fileLock = Any()

        private val GOOGLE_KEY_REGEX = Regex("""AIza[0-9A-Za-z_\-]{20,}""")
        private val JWT_REGEX = Regex("""eyJ[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+""")
        private val BEARER_REGEX = Regex("""(?i)Bearer\s+[A-Za-z0-9\-._~+/]+=*""")
        private val SECRET_PARAM_REGEX = Regex("""(?i)(api_?key|token|secret|password|private_?key)\s*[=:]\s*\S+""")

        fun sanitizeSecrets(raw: String): String {
            var cleaned = raw
            cleaned = GOOGLE_KEY_REGEX.replace(cleaned, "[REDACTED_API_KEY]")
            cleaned = JWT_REGEX.replace(cleaned, "[REDACTED_JWT]")
            cleaned = BEARER_REGEX.replace(cleaned, "Bearer [REDACTED_TOKEN]")
            cleaned = SECRET_PARAM_REGEX.replace(cleaned) { mr -> "${mr.groupValues[1]}=[REDACTED]" }
            return cleaned
        }

        private fun sanitizeSegment(raw: String): String =
            raw.trim().replace("|", "/").replace('\n', ' ').ifBlank { "UNKNOWN" }

        private fun formatIsoUtc(millis: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(millis))
        }
    }
}
