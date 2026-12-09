package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.net.URI
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class DriveDocumentCategory(val label: String) {
    IP_DOCUMENT("IP Provenance & Deed"),
    CONTRACT_ABI("Smart Contract & ABI"),
    VALUATION_RECORD("Valuation & Appraisal"),
    TX_EXPORT("Transaction Ledger Export"),
    BACKUP_BUNDLE("Encrypted Backup Bundle")
}

enum class DriveFolder(val label: String) {
    IP_ASSETS("IP Assets"),
    MUSIC_LIBRARY("Music Library"),
    VIDEO_LIBRARY("Video Library"),
    SOFTWARE_REPOS("Software & Tech"),
    LEGAL_DOCUMENTS("Legal & Deeds"),
    VALUATIONS("Valuations"),
    CONTRACT_ABIS("Contracts & ABIs"),
    LEDGER_EXPORTS("Ledger Exports"),
    BACKUPS("Backups")
}

enum class DriveAccessLevel(val label: String) {
    OWNER_ONLY("Owner Wallet Only"),
    SHARED_READ("Verified Read-Only"),
    VAULT_LOCKED("Unlocked (Owner Managed)")
}

data class EncryptedDriveItem(
    val id: String,
    val fileName: String,
    val title: String,
    val category: DriveDocumentCategory,
    val plaintextBytes: Int,
    val sha256Plaintext: String,
    val encryptedWithKeystore: Boolean,
    val createdAtMillis: Long,
    val ownerWalletAddress: String = "",
    val version: Int = 1,
    val documentKey: String = "",
    val ipRecordId: String = "",
    val mimeType: String = "text/plain",
    val folder: DriveFolder = DriveFolder.IP_ASSETS,
    val tags: List<String> = emptyList(),
    val accessLevel: DriveAccessLevel = DriveAccessLevel.OWNER_ONLY
)

data class DAppOriginPermission(
    val origin: String,
    val allowPublicAddress: Boolean = false,
    val allowBaseChainInfo: Boolean = true,
    val allowSignaturePrompt: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

object Web3DAppUrlGuard {
    data class Bookmark(val label: String, val url: String, val category: String)

    val BASE_MAINNET_BOOKMARKS = listOf(
        Bookmark("BaseScan", "https://basescan.org", "Explorer"),
        Bookmark("Garcia IP Contract", "https://basescan.org/address/0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF", "Contract"),
        Bookmark("Founder Wallet", "https://basescan.org/address/0x2E85106E70B556bc88dd36131A2650b1bd81dF16", "Wallet"),
        Bookmark("Base Portal", "https://base.org", "Network"),
        Bookmark("Uniswap Base", "https://app.uniswap.org", "DeFi"),
        Bookmark("Suno @anikainc", "https://suno.com/@anikainc", "Catalog")
    )

    /**
     * Validates a DApp browser URL: strictly HTTPS, no embedded credentials, no javascript:/data:/file:,
     * and blocks loopback, private RFC1918, and link-local cloud metadata hosts.
     */
    fun validateDAppUrl(rawInput: String): Result<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an HTTPS URL to load."))
        }
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("javascript:") ||
            lower.startsWith("data:") ||
            lower.startsWith("file:") ||
            lower.startsWith("content:") ||
            lower.startsWith("intent:") ||
            lower.startsWith("blob:")
        ) {
            return Result.failure(SecurityException("Blocked unsafe URL scheme in Web3 Browser."))
        }
        val candidate = if ("://" !in trimmed) "https://$trimmed" else trimmed
        return AppBuilderSecurityGuard.validateHttpsUrl(candidate)
    }

    fun extractOrigin(validHttpsUrl: String): String {
        val uri = runCatching { URI(validHttpsUrl) }.getOrNull() ?: return "unknown"
        val scheme = uri.scheme?.lowercase(Locale.US) ?: "https"
        val host = uri.host?.lowercase(Locale.US) ?: return "unknown"
        val portPart = if (uri.port != -1 && uri.port != 443) ":${uri.port}" else ""
        return "$scheme://$host$portPart"
    }

    enum class DAppRiskLevel(val label: String) {
        VERIFIED_SAFE("VERIFIED BASE"),
        STANDARD_HTTPS("HTTPS"),
        CAUTION_WARN("CAUTION · VERIFY"),
        HIGH_RISK_PHISHING("HIGH RISK · PHISHING")
    }

    data class DAppRiskAssessment(
        val level: DAppRiskLevel,
        val host: String,
        val warnings: List<String>
    )

    private val VERIFIED_HOSTS = setOf(
        "basescan.org", "www.basescan.org", "base.org", "www.base.org",
        "bridge.base.org", "app.uniswap.org", "uniswap.org", "app.aave.com",
        "aerodrome.finance", "coinbase.com", "www.coinbase.com", "wallet.coinbase.com",
        "suno.com", "www.suno.com", "opensea.io", "zora.co", "github.com",
        "remix.ethereum.org", "revoke.cash"
    )

    private val BRAND_KEYWORDS = listOf(
        "basescan", "coinbase", "uniswap", "metamask", "aerodrome", "opensea", "walletconnect"
    )

    private val SUSPICIOUS_TLDS = setOf(".zip", ".mov", ".tk", ".ml", ".ga", ".cf", ".gq", ".top", ".xyz")
    private val PHISHING_KEYWORDS = listOf("airdrop-claim", "free-mint", "seed-verify", "wallet-restore", "sync-validate", "drainer")

    fun assessDAppRisk(validHttpsUrl: String): DAppRiskAssessment {
        val uri = runCatching { URI(validHttpsUrl.trim()) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.US).orEmpty()
        val path = uri?.path?.lowercase(Locale.US).orEmpty()
        if (host.isEmpty()) {
            return DAppRiskAssessment(DAppRiskLevel.HIGH_RISK_PHISHING, "unknown", listOf("Unparseable host name."))
        }
        if (host in VERIFIED_HOSTS) {
            return DAppRiskAssessment(DAppRiskLevel.VERIFIED_SAFE, host, emptyList())
        }
        val warnings = mutableListOf<String>()
        var highRisk = false

        if (host.contains("xn--")) {
            highRisk = true
            warnings.add("Punycode/IDN homograph domain detected ($host).")
        }
        if (PHISHING_KEYWORDS.any { host.contains(it) || path.contains(it) }) {
            highRisk = true
            warnings.add("URL matches common crypto phishing / wallet-drainer keywords.")
        }
        val spoofedBrand = BRAND_KEYWORDS.firstOrNull { brand ->
            host.contains(brand) && VERIFIED_HOSTS.none { host == it || host.endsWith(".$it") }
        }
        if (spoofedBrand != null) {
            highRisk = true
            warnings.add("Possible '$spoofedBrand' typosquatting or lookalike domain.")
        }
        if (host.count { it == '.' } >= 4) {
            warnings.add("Unusually deep subdomain chain (${host.count { it == '.' }} levels).")
        }
        if (SUSPICIOUS_TLDS.any { host.endsWith(it) }) {
            warnings.add("Higher-risk top-level domain; inspect contracts carefully before signing.")
        }
        if (host.count { it == '-' } >= 3) {
            warnings.add("Multiple hyphens in host name — verify authenticity before connecting wallet.")
        }
        val level = when {
            highRisk -> DAppRiskLevel.HIGH_RISK_PHISHING
            warnings.isNotEmpty() -> DAppRiskLevel.CAUTION_WARN
            else -> DAppRiskLevel.STANDARD_HTTPS
        }
        return DAppRiskAssessment(level, host, warnings)
    }

    /**
     * Validates a WalletConnect v2 pairing URI (`wc:<topic>@2?...`).
     */
    fun validateWalletConnectUri(rawUri: String): Result<String> {
        val trimmed = rawUri.trim()
        if (!trimmed.startsWith("wc:", ignoreCase = false)) {
            return Result.failure(IllegalArgumentException("WalletConnect URI must start with 'wc:'."))
        }
        if (!Regex("^wc:[a-fA-F0-9-]{16,128}@[12]\\?.*symKey=[a-fA-F0-9]{32,128}.*").matches(trimmed)) {
            return Result.failure(IllegalArgumentException("Malformed WalletConnect v2 URI (missing topic, version, or symKey)."))
        }
        return Result.success(trimmed)
    }

    /**
     * Builds an interactive EIP-1193 provider shim for Base Mainnet (Chain ID 8453 / 0x2105).
     * Routes `eth_sendTransaction`, `personal_sign`, and `wallet_switchEthereumChain` into the
     * native Android authorization bridge (`window.AnikaDAppBridge`) when available.
     * Private keys are NEVER exposed to WebView JavaScript.
     */
    fun buildReadOnlyEip1193Shim(
        publicWalletAddress: String?,
        allowPublicAddress: Boolean,
        enableNativeRequestBridge: Boolean = false
    ): String {
        val safeAddr = if (allowPublicAddress && publicWalletAddress != null &&
            Regex("^0x[0-9a-fA-F]{40}$").matches(publicWalletAddress.trim())
        ) {
            "\"${publicWalletAddress.trim()}\""
        } else {
            "null"
        }
        val bridgeEnabledJs = if (enableNativeRequestBridge) "true" else "false"
        return """
            (function() {
              const exposedAddr = $safeAddr;
              const accounts = exposedAddr ? [exposedAddr] : [];
              const bridgeEnabled = $bridgeEnabledJs;
              window.__anikaPending = window.__anikaPending || {};
              window.__anikaResolve = function(id, resultJson, errCode, errMsg) {
                const cb = window.__anikaPending[id];
                if (!cb) return;
                delete window.__anikaPending[id];
                if (errCode) {
                  cb.reject({ code: errCode, message: errMsg || "User rejected request." });
                } else {
                  try { cb.resolve(JSON.parse(resultJson)); } catch (e) { cb.resolve(resultJson); }
                }
              };
              const provider = Object.freeze({
                isAnikaNexus: true,
                isMetaMask: false,
                chainId: "0x2105",
                networkVersion: "8453",
                selectedAddress: exposedAddr,
                isConnected: function() { return true; },
                request: function(args) {
                  const method = args && args.method ? String(args.method) : "";
                  if (method === "eth_chainId") return Promise.resolve("0x2105");
                  if (method === "net_version") return Promise.resolve("8453");
                  if (method === "eth_accounts" || method === "eth_requestAccounts") {
                    if (accounts.length === 0) {
                      return Promise.reject({ code: 4100, message: "Origin lacks address permission in Anika Nexus DApp Controls." });
                    }
                    return Promise.resolve(accounts.slice());
                  }
                  if (method === "wallet_switchEthereumChain") {
                    const target = args && args.params && args.params[0] && args.params[0].chainId;
                    if (String(target || "").toLowerCase() === "0x2105") return Promise.resolve(null);
                    return Promise.reject({ code: 4902, message: "ANIKA Nexus Mainnet supports Base Mainnet (Chain ID 8453 / 0x2105) exclusively." });
                  }
                  if (bridgeEnabled && window.AnikaDAppBridge && (method === "eth_sendTransaction" || method === "personal_sign")) {
                    const reqId = "req_" + Date.now() + "_" + Math.floor(Math.random() * 100000);
                    return new Promise(function(resolve, reject) {
                      window.__anikaPending[reqId] = { resolve: resolve, reject: reject };
                      window.AnikaDAppBridge.postRequest(reqId, method, JSON.stringify(args.params || []));
                    });
                  }
                  return Promise.reject({ code: 4200, message: "Use Anika Nexus native 10-step Base Mainnet Transaction Engine to authorize " + method });
                },
                on: function() {},
                removeListener: function() {}
              });
              window.ethereum = provider;
            })();
        """.trimIndent()
    }
}

object DriveFilenameGuard {
    private val SAFE_NAME_REGEX = Regex("[^A-Za-z0-9._-]")

    fun sanitizeFileName(raw: String, fallbackExt: String = "enc"): String {
        val base = raw.trim()
            .replace('\\', '_')
            .replace('/', '_')
            .replace("..", "_")
        val cleaned = SAFE_NAME_REGEX.replace(base, "_").trim('_').take(80)
        val stem = if (cleaned.isBlank()) "anika_doc_${System.currentTimeMillis()}" else cleaned
        return if (stem.endsWith(".$fallbackExt", ignoreCase = true)) stem else "$stem.$fallbackExt"
    }

    fun resolveConfinedFile(baseDir: File, fileName: String): Result<File> {
        val safeName = sanitizeFileName(fileName)
        val canonicalBase = baseDir.canonicalFile
        val candidate = File(canonicalBase, safeName).canonicalFile
        val prefix = canonicalBase.path + File.separator
        if (!candidate.path.startsWith(prefix)) {
            return Result.failure(SecurityException("Path traversal blocked for '$fileName'."))
        }
        return Result.success(candidate)
    }

    /**
     * Strictly rejects raw filenames containing path traversal tokens (`..`, `/`, `\`, null bytes)
     * before resolving inside [baseDir].
     */
    fun requireSafeConfinedFile(baseDir: File, rawFileName: String): Result<File> {
        val trimmed = rawFileName.trim()
        if (trimmed.isEmpty() ||
            trimmed.contains("..") ||
            trimmed.contains('/') ||
            trimmed.contains('\\') ||
            trimmed.contains('\u0000')
        ) {
            return Result.failure(SecurityException("Path traversal blocked for '$rawFileName'."))
        }
        return resolveConfinedFile(baseDir, trimmed)
    }

    fun buildDocumentKey(category: DriveDocumentCategory, title: String): String {
        val norm = SAFE_NAME_REGEX.replace(title.trim().lowercase(Locale.US), "_").trim('_').take(48)
        return "${category.name.lowercase(Locale.US)}:$norm"
    }

    fun computeNextVersion(existing: List<EncryptedDriveItem>, documentKey: String): Int {
        val maxVer = existing
            .filter { (it.documentKey.ifBlank { buildDocumentKey(it.category, it.title) }) == documentKey }
            .maxOfOrNull { it.version } ?: 0
        return maxVer + 1
    }

    fun isWalletAuthorizedForDocument(item: EncryptedDriveItem, callerWalletAddress: String?): Boolean {
        if (item.accessLevel == DriveAccessLevel.SHARED_READ) return true
        val owner = item.ownerWalletAddress.trim()
        if (owner.isEmpty()) return true // Legacy unowned record remains accessible
        val caller = callerWalletAddress?.trim().orEmpty()
        return caller.isNotEmpty() && owner.equals(caller, ignoreCase = true)
    }

    fun canDeleteDocument(item: EncryptedDriveItem, callerWalletAddress: String?): Boolean {
        val owner = item.ownerWalletAddress.trim()
        if (owner.isEmpty()) return true
        val caller = callerWalletAddress?.trim().orEmpty()
        return caller.isNotEmpty() && owner.equals(caller, ignoreCase = true)
    }

    fun defaultFolderForCategory(category: DriveDocumentCategory): DriveFolder = when (category) {
        DriveDocumentCategory.IP_DOCUMENT -> DriveFolder.LEGAL_DOCUMENTS
        DriveDocumentCategory.CONTRACT_ABI -> DriveFolder.CONTRACT_ABIS
        DriveDocumentCategory.VALUATION_RECORD -> DriveFolder.VALUATIONS
        DriveDocumentCategory.TX_EXPORT -> DriveFolder.LEDGER_EXPORTS
        DriveDocumentCategory.BACKUP_BUNDLE -> DriveFolder.BACKUPS
    }

    fun filterDocuments(
        docs: List<EncryptedDriveItem>,
        folder: DriveFolder? = null,
        query: String = "",
        ipRecordId: String? = null
    ): List<EncryptedDriveItem> {
        val q = query.trim().lowercase(Locale.US)
        val rec = ipRecordId?.trim()?.lowercase(Locale.US).orEmpty()
        return docs.filter { d ->
            (folder == null || d.folder == folder) &&
                (rec.isEmpty() || d.ipRecordId.lowercase(Locale.US) == rec) &&
                (q.isEmpty() ||
                    d.title.lowercase(Locale.US).contains(q) ||
                    d.ipRecordId.lowercase(Locale.US).contains(q) ||
                    d.sha256Plaintext.lowercase(Locale.US).contains(q) ||
                    d.tags.any { it.lowercase(Locale.US).contains(q) })
        }
    }

    fun indexDocumentsByIpRecord(docs: List<EncryptedDriveItem>): Map<String, List<EncryptedDriveItem>> =
        docs.filter { it.ipRecordId.isNotBlank() }
            .groupBy { it.ipRecordId.trim().lowercase(Locale.US) }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted local drive for IP documents,
 * smart contract ABIs, valuation memos, transaction exports, and recovery backups.
 * Never exports or stores raw private keys or seed phrases in backups.
 */
class AnikaEncryptedDriveManager(private val context: Context) {

    private val moshi = Moshi.Builder().build()
    private val driveDir: File
        get() = File(context.filesDir, DRIVE_DIR_NAME).apply { if (!exists()) mkdirs() }
    private val indexFile: File
        get() = File(driveDir, INDEX_FILE_NAME)

    fun listDocuments(): List<EncryptedDriveItem> {
        if (!indexFile.exists()) return emptyList()
        val raw = runCatching { indexFile.readText(Charsets.UTF_8) }.getOrNull() ?: return emptyList()
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)
        val rows = runCatching { moshi.adapter<List<Map<String, Any?>>>(listType).fromJson(raw) }.getOrNull()
            ?: return emptyList()
        return rows.mapNotNull { m ->
            val id = m["id"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val fileName = m["fileName"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = m["title"]?.toString().orEmpty().ifBlank { fileName }
            val catName = m["category"]?.toString().orEmpty()
            val cat = DriveDocumentCategory.entries.firstOrNull { it.name == catName } ?: DriveDocumentCategory.IP_DOCUMENT
            val size = (m["plaintextBytes"] as? Number)?.toInt() ?: 0
            val digest = m["sha256Plaintext"]?.toString().orEmpty()
            val enc = m["encryptedWithKeystore"] as? Boolean ?: true
            val ts = (m["createdAtMillis"] as? Number)?.toLong() ?: 0L
            val ownerWallet = m["ownerWalletAddress"]?.toString().orEmpty()
            val version = (m["version"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
            val docKey = m["documentKey"]?.toString().orEmpty().ifBlank {
                DriveFilenameGuard.buildDocumentKey(cat, title)
            }
            val ipRecordId = m["ipRecordId"]?.toString().orEmpty()
            val mimeType = m["mimeType"]?.toString().orEmpty().ifBlank { "text/plain" }
            val folderName = m["folder"]?.toString().orEmpty()
            val folder = DriveFolder.entries.firstOrNull { it.name == folderName }
                ?: DriveFilenameGuard.defaultFolderForCategory(cat)
            val tagsRaw = (m["tags"] as? List<*>)?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }.orEmpty()
            val accessName = m["accessLevel"]?.toString().orEmpty()
            val access = DriveAccessLevel.entries.firstOrNull { it.name == accessName } ?: DriveAccessLevel.OWNER_ONLY
            EncryptedDriveItem(
                id = id,
                fileName = fileName,
                title = title,
                category = cat,
                plaintextBytes = size,
                sha256Plaintext = digest,
                encryptedWithKeystore = enc,
                createdAtMillis = ts,
                ownerWalletAddress = ownerWallet,
                version = version,
                documentKey = docKey,
                ipRecordId = ipRecordId,
                mimeType = mimeType,
                folder = folder,
                tags = tagsRaw,
                accessLevel = access
            )
        }.sortedByDescending { it.createdAtMillis }
    }

    fun saveEncryptedDocument(
        title: String,
        category: DriveDocumentCategory,
        plaintextContent: String,
        ownerWalletAddress: String = "",
        ipRecordId: String = "",
        mimeType: String = "text/plain",
        folder: DriveFolder = DriveFilenameGuard.defaultFolderForCategory(category),
        tags: List<String> = emptyList(),
        accessLevel: DriveAccessLevel = DriveAccessLevel.OWNER_ONLY
    ): Result<EncryptedDriveItem> {
        val cleanTitle = title.trim().ifBlank { return Result.failure(IllegalArgumentException("Document title is required.")) }
        if (plaintextContent.isBlank()) {
            return Result.failure(IllegalArgumentException("Document content cannot be empty."))
        }
        val redacted = AppBuilderSecurityGuard.redactSecrets(plaintextContent)
        val plainBytes = redacted.toByteArray(Charsets.UTF_8)
        val existingDocs = listDocuments()
        val docKey = DriveFilenameGuard.buildDocumentKey(category, cleanTitle)
        val nextVersion = DriveFilenameGuard.computeNextVersion(existingDocs, docKey)
        val now = System.currentTimeMillis()
        val id = "doc_${now}_v$nextVersion"
        val fileName = DriveFilenameGuard.sanitizeFileName("${id}_${cleanTitle.take(32)}", "enc")
        val targetFile = DriveFilenameGuard.resolveConfinedFile(driveDir, fileName).getOrElse {
            return Result.failure(it)
        }
        val digest = sha256Hex(plainBytes)

        return runCatching {
            val key = getOrCreateDriveSecretKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainBytes)
            val envelope = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ciphertext, Base64.NO_WRAP)}"
            targetFile.writeText(envelope, Charsets.UTF_8)

            val item = EncryptedDriveItem(
                id = id,
                fileName = fileName,
                title = cleanTitle,
                category = category,
                plaintextBytes = plainBytes.size,
                sha256Plaintext = digest,
                encryptedWithKeystore = true,
                createdAtMillis = now,
                ownerWalletAddress = ownerWalletAddress.trim(),
                version = nextVersion,
                documentKey = docKey,
                ipRecordId = ipRecordId.trim(),
                mimeType = mimeType.trim().ifBlank { "text/plain" },
                folder = folder,
                tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12),
                accessLevel = accessLevel
            )
            // Keep all historical versions — never silently overwrite prior document versions
            persistIndex(listOf(item) + existingDocs.filterNot { it.id == id })
            item
        }
    }

    fun readDecryptedDocument(
        item: EncryptedDriveItem,
        callerWalletAddress: String? = null
    ): Result<String> {
        if (callerWalletAddress != null && !DriveFilenameGuard.isWalletAuthorizedForDocument(item, callerWalletAddress)) {
            return Result.failure(
                SecurityException("Access denied: document owned by ${item.ownerWalletAddress.take(10)}…; connect matching wallet.")
            )
        }
        val targetFile = DriveFilenameGuard.requireSafeConfinedFile(driveDir, item.fileName).getOrElse {
            return Result.failure(it)
        }
        if (!targetFile.exists()) {
            return Result.failure(IllegalStateException("Encrypted file missing from local drive."))
        }
        return runCatching {
            val envelope = targetFile.readText(Charsets.UTF_8).trim()
            val parts = envelope.split(":", limit = 2)
            require(parts.size == 2) { "Corrupted encrypted envelope format." }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = getOrCreateDriveSecretKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            val actualDigest = sha256Hex(plainBytes)
            if (item.sha256Plaintext.isNotBlank() && !actualDigest.equals(item.sha256Plaintext, ignoreCase = true)) {
                throw SecurityException("Integrity check failed: decrypted SHA-256 mismatch.")
            }
            String(plainBytes, Charsets.UTF_8)
        }
    }

    fun deleteDocument(
        item: EncryptedDriveItem,
        callerWalletAddress: String? = null
    ): Result<Unit> {
        if (!DriveFilenameGuard.canDeleteDocument(item, callerWalletAddress)) {
            val reason = "Delete denied: only owner wallet ${item.ownerWalletAddress.take(10)}… can delete this record."
            return Result.failure(SecurityException(reason))
        }
        val targetFile = DriveFilenameGuard.requireSafeConfinedFile(driveDir, item.fileName).getOrElse {
            return Result.failure(it)
        }
        return runCatching {
            if (targetFile.exists()) targetFile.delete()
            persistIndex(listDocuments().filterNot { it.id == item.id })
        }
    }

    /**
     * Global Asset Unlock Directive: clears any legacy VAULT_LOCKED document flags to OWNER_ONLY
     * while preserving every encrypted file, SHA-256 digest, version, and IP record link.
     */
    fun unlockAllVaultLockedDocuments(): Int {
        val existing = listDocuments()
        val lockedCount = existing.count { it.accessLevel == DriveAccessLevel.VAULT_LOCKED }
        if (lockedCount == 0) return 0
        val updated = existing.map { item ->
            if (item.accessLevel == DriveAccessLevel.VAULT_LOCKED) {
                item.copy(accessLevel = DriveAccessLevel.OWNER_ONLY)
            } else {
                item
            }
        }
        persistIndex(updated)
        return lockedCount
    }

    fun listVersionHistory(documentKey: String): List<EncryptedDriveItem> =
        listDocuments().filter { it.documentKey == documentKey }.sortedByDescending { it.version }

    fun verifyDriveIntegrity(): Pair<Int, Int> {
        val docs = listDocuments()
        var valid = 0
        for (doc in docs) {
            if (readDecryptedDocument(doc).isSuccess) valid++
        }
        return valid to docs.size
    }

    private fun persistIndex(items: List<EncryptedDriveItem>) {
        val rows = items.map { d ->
            mapOf(
                "id" to d.id,
                "fileName" to d.fileName,
                "title" to d.title,
                "category" to d.category.name,
                "plaintextBytes" to d.plaintextBytes,
                "sha256Plaintext" to d.sha256Plaintext,
                "encryptedWithKeystore" to d.encryptedWithKeystore,
                "createdAtMillis" to d.createdAtMillis,
                "ownerWalletAddress" to d.ownerWalletAddress,
                "version" to d.version,
                "documentKey" to d.documentKey,
                "ipRecordId" to d.ipRecordId,
                "mimeType" to d.mimeType,
                "folder" to d.folder.name,
                "tags" to d.tags,
                "accessLevel" to d.accessLevel.name
            )
        }
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)
        indexFile.writeText(moshi.adapter<List<Map<String, Any?>>>(listType).toJson(rows), Charsets.UTF_8)
    }

    private fun getOrCreateDriveSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(DRIVE_KEY_ALIAS)) {
            return (ks.getEntry(DRIVE_KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            DRIVE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-256").digest(bytes)
        return "0x" + d.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DRIVE_KEY_ALIAS = "AnikaEncryptedDriveAes256GcmKey"
        private const val DRIVE_DIR_NAME = "anika_encrypted_drive"
        private const val INDEX_FILE_NAME = "_drive_index.json"
    }
}
