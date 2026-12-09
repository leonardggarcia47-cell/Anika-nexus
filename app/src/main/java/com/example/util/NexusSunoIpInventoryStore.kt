package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.InventoryVersionEntry
import com.example.domain.SongIpAssetRecord
import com.example.domain.SunoCatalogImportRun
import com.example.domain.SunoRetrievalStatus
import com.example.domain.TechScope
import com.example.domain.TechnologyAssetRecord
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SunoIpInventorySnapshot(
    val schemaVersion: Int = 1,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val songs: List<SongIpAssetRecord> = emptyList(),
    val technologies: List<TechnologyAssetRecord> = emptyList(),
    val importRuns: List<SunoCatalogImportRun> = emptyList()
)

object NexusSunoIpInventoryCodec {

    private const val FORMAT_ID = "anika-suno-ip-tech-inventory-v1"
    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    fun encodeSealedJson(snapshot: SunoIpInventorySnapshot): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "songs" to snapshot.songs.map { s ->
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
                    "lyrics" to s.lyrics,
                    "audioSourceRef" to s.audioSourceRef,
                    "coverArtRef" to s.coverArtRef,
                    "creationDateIso" to s.creationDateIso,
                    "publicationDateIso" to s.publicationDateIso,
                    "bpm" to s.bpm,
                    "genre" to s.genre,
                    "runtime" to s.runtime,
                    "modelVersion" to s.modelVersion,
                    "productionDetails" to s.productionDetails,
                    "creditsContributors" to s.creditsContributors,
                    "viewsCount" to s.viewsCount,
                    "playsCount" to s.playsCount,
                    "likesCount" to s.likesCount,
                    "linkedTechIds" to s.linkedTechIds,
                    "relatedReleasesAndDistribution" to s.relatedReleasesAndDistribution,
                    "retrievalStatus" to s.retrievalStatus.name,
                    "versionNumber" to s.versionNumber,
                    "versionHistory" to s.versionHistory.map { encodeHistory(it) },
                    "createdAtMillis" to s.createdAtMillis,
                    "updatedAtMillis" to s.updatedAtMillis
                )
            },
            "technologies" to snapshot.technologies.map { t ->
                linkedMapOf(
                    "techId" to t.techId,
                    "name" to t.name,
                    "description" to t.description,
                    "classification" to t.classification,
                    "scope" to t.scope.name,
                    "reusable" to t.reusable,
                    "creatorAttribution" to t.creatorAttribution,
                    "evidenceSourceRef" to t.evidenceSourceRef,
                    "creationDateIso" to t.creationDateIso,
                    "linkedSongIds" to t.linkedSongIds,
                    "versionNumber" to t.versionNumber,
                    "versionHistory" to t.versionHistory.map { encodeHistory(it) },
                    "createdAtMillis" to t.createdAtMillis,
                    "updatedAtMillis" to t.updatedAtMillis
                )
            },
            "importRuns" to snapshot.importRuns.take(40).map { r ->
                linkedMapOf(
                    "runId" to r.runId,
                    "sourceUrl" to r.sourceUrl,
                    "timestampMillis" to r.timestampMillis,
                    "statusLabel" to r.statusLabel,
                    "tracksDiscovered" to r.tracksDiscovered,
                    "tracksImported" to r.tracksImported,
                    "tracksEnriched" to r.tracksEnriched,
                    "duplicatesSkipped" to r.duplicatesSkipped,
                    "blockedOrPendingDetail" to r.blockedOrPendingDetail
                )
            }
        )
        val payloadJson = mapAdapter.toJson(payload)
        val envelope = linkedMapOf<String, Any?>(
            "format" to FORMAT_ID,
            "payloadSha256" to sha256Hex(payloadJson),
            "payload" to payloadJson
        )
        return mapAdapter.toJson(envelope)
    }

    fun decodeAndVerifySealedJson(rawJson: String): Result<SunoIpInventorySnapshot> = runCatching {
        val env = mapAdapter.fromJson(rawJson) ?: error("Invalid envelope")
        require(str(env["format"]) == FORMAT_ID) { "Unsupported inventory snapshot format" }
        val payloadJson = str(env["payload"])
        require(sha256Hex(payloadJson) == str(env["payloadSha256"])) {
            "Tamper check failed on Suno IP Inventory snapshot"
        }
        val p = mapAdapter.fromJson(payloadJson) ?: error("Invalid snapshot payload")

        val songs = mapList(p["songs"]).map { s ->
            SongIpAssetRecord(
                ipAssetId = str(s["ipAssetId"]),
                universalAssetId = str(s["universalAssetId"]),
                linkedRoomAssetId = (s["linkedRoomAssetId"] as? Number)?.toLong(),
                existingSunoCatalogId = s["existingSunoCatalogId"]?.toString()?.takeIf { it.isNotBlank() },
                sunoTrackId = str(s["sunoTrackId"]),
                sourceUrl = str(s["sourceUrl"]),
                profileSourceUrl = str(s["profileSourceUrl"]),
                officialTitle = str(s["officialTitle"]),
                priorDraftAliases = strList(s["priorDraftAliases"]),
                artistCreator = str(s["artistCreator"]),
                ownershipAttribution = str(s["ownershipAttribution"]),
                lyrics = str(s["lyrics"]),
                audioSourceRef = str(s["audioSourceRef"]),
                coverArtRef = str(s["coverArtRef"]),
                creationDateIso = str(s["creationDateIso"]),
                publicationDateIso = str(s["publicationDateIso"]),
                bpm = (s["bpm"] as? Number)?.toInt(),
                genre = str(s["genre"]),
                runtime = str(s["runtime"]),
                modelVersion = str(s["modelVersion"]),
                productionDetails = str(s["productionDetails"]),
                creditsContributors = str(s["creditsContributors"]),
                viewsCount = (s["viewsCount"] as? Number)?.toInt(),
                playsCount = (s["playsCount"] as? Number)?.toInt(),
                likesCount = (s["likesCount"] as? Number)?.toInt(),
                linkedTechIds = strList(s["linkedTechIds"]),
                relatedReleasesAndDistribution = str(s["relatedReleasesAndDistribution"]),
                retrievalStatus = enumOr(str(s["retrievalStatus"]), SunoRetrievalStatus.EXISTING_CATALOG_RECORD),
                versionNumber = (s["versionNumber"] as? Number)?.toInt() ?: 1,
                versionHistory = decodeHistoryList(s["versionHistory"]),
                createdAtMillis = lng(s["createdAtMillis"]),
                updatedAtMillis = lng(s["updatedAtMillis"])
            )
        }
        val techs = mapList(p["technologies"]).map { t ->
            TechnologyAssetRecord(
                techId = str(t["techId"]),
                name = str(t["name"]),
                description = str(t["description"]),
                classification = str(t["classification"]),
                scope = enumOr(str(t["scope"]), TechScope.SHARED_ANIKA),
                reusable = t["reusable"] == true,
                creatorAttribution = str(t["creatorAttribution"]),
                evidenceSourceRef = str(t["evidenceSourceRef"]),
                creationDateIso = str(t["creationDateIso"]),
                linkedSongIds = strList(t["linkedSongIds"]),
                versionNumber = (t["versionNumber"] as? Number)?.toInt() ?: 1,
                versionHistory = decodeHistoryList(t["versionHistory"]),
                createdAtMillis = lng(t["createdAtMillis"]),
                updatedAtMillis = lng(t["updatedAtMillis"])
            )
        }
        val runs = mapList(p["importRuns"]).map { r ->
            SunoCatalogImportRun(
                runId = str(r["runId"]),
                sourceUrl = str(r["sourceUrl"]),
                timestampMillis = lng(r["timestampMillis"]),
                statusLabel = str(r["statusLabel"]),
                tracksDiscovered = (r["tracksDiscovered"] as? Number)?.toInt() ?: 0,
                tracksImported = (r["tracksImported"] as? Number)?.toInt() ?: 0,
                tracksEnriched = (r["tracksEnriched"] as? Number)?.toInt() ?: 0,
                duplicatesSkipped = (r["duplicatesSkipped"] as? Number)?.toInt() ?: 0,
                blockedOrPendingDetail = str(r["blockedOrPendingDetail"])
            )
        }
        SunoIpInventorySnapshot(
            schemaVersion = (p["schemaVersion"] as? Number)?.toInt() ?: 1,
            savedAtMillis = lng(p["savedAtMillis"]),
            songs = songs,
            technologies = techs,
            importRuns = runs
        )
    }

    private fun encodeHistory(v: InventoryVersionEntry): Map<String, Any?> = linkedMapOf(
        "version" to v.version,
        "timestampMillis" to v.timestampMillis,
        "actor" to v.actor,
        "action" to v.action,
        "changeSummary" to v.changeSummary,
        "recordSha256" to v.recordSha256
    )

    private fun decodeHistoryList(raw: Any?): List<InventoryVersionEntry> =
        mapList(raw).map { h ->
            InventoryVersionEntry(
                version = (h["version"] as? Number)?.toInt() ?: 1,
                timestampMillis = lng(h["timestampMillis"]),
                actor = str(h["actor"]),
                action = str(h["action"]),
                changeSummary = str(h["changeSummary"]),
                recordSha256 = str(h["recordSha256"])
            )
        }

    @Suppress("UNCHECKED_CAST")
    private fun mapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

    private fun strList(raw: Any?): List<String> =
        (raw as? List<*>)?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } } ?: emptyList()

    private fun str(raw: Any?): String = raw?.toString().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L
    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

class NexusSunoIpInventoryStore(context: Context) {

    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "nexus_suno_ip_tech_v1.enc")

    companion object {
        private const val KEY_ALIAS = "anika_nexus_suno_ip_tech_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private val _sharedSnapshot = MutableStateFlow(SunoIpInventorySnapshot())
        val sharedSnapshot: StateFlow<SunoIpInventorySnapshot> = _sharedSnapshot.asStateFlow()

        fun publishInMemory(snapshot: SunoIpInventorySnapshot) {
            _sharedSnapshot.value = snapshot
        }
    }

    fun save(snapshot: SunoIpInventorySnapshot): Result<Unit> = runCatching {
        publishInMemory(snapshot)
        writeEncrypted(file, NexusSunoIpInventoryCodec.encodeSealedJson(snapshot))
    }

    fun load(): Result<SunoIpInventorySnapshot?> = runCatching {
        if (!file.exists() || file.length() < 16L) return@runCatching null
        val loaded = NexusSunoIpInventoryCodec.decodeAndVerifySealedJson(readEncrypted(file)).getOrThrow()
        publishInMemory(loaded)
        loaded
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun writeEncrypted(target: File, plaintext: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ciphertext.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ciphertext, 0, packed, 1 + iv.size, ciphertext.size)
        target.writeText(Base64.encodeToString(packed, Base64.NO_WRAP), Charsets.UTF_8)
    }

    private fun readEncrypted(target: File): String {
        val packed = Base64.decode(target.readText(Charsets.UTF_8).trim(), Base64.NO_WRAP)
        val ivLen = packed[0].toInt() and 0xFF
        val iv = packed.copyOfRange(1, 1 + ivLen)
        val ciphertext = packed.copyOfRange(1 + ivLen, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
