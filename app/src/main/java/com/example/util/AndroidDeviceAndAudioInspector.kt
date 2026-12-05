package com.example.util

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.domain.CodecCapabilityInfo
import com.example.domain.DeviceHardwareSnapshot
import com.example.domain.GarciaSoundsAudioEngine
import com.example.domain.StudioWorkbenchEngine
import com.example.domain.WavDspInspectionReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Runtime Android hardware/codec inspector and RIFF/WAVE PCM16 DSP analyzer.
 * Uses only zero-permission public Android APIs (Build, StatFs, ActivityManager, MediaCodecList, ContentResolver).
 */
object AndroidDeviceAndAudioInspector {

    suspend fun collectDeviceSnapshot(context: Context): DeviceHardwareSnapshot = withContext(Dispatchers.IO) {
        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        val freeBytes = statFs?.availableBytes ?: 0L
        val totalBytes = statFs?.totalBytes ?: 0L
        val gbDiv = 1024.0 * 1024.0 * 1024.0

        val memInfo = ActivityManager.MemoryInfo()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.getMemoryInfo(memInfo)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        val audioCodecs = scanAudioCodecs()
        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH
        } else {
            "N/A"
        }

        DeviceHardwareSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" },
            model = Build.MODEL.orEmpty().ifBlank { "Unknown" },
            deviceCode = Build.DEVICE.orEmpty().ifBlank { "Unknown" },
            androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "16" },
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = patch,
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            internalFreeGb = freeBytes / gbDiv,
            internalTotalGb = totalBytes / gbDiv,
            ramAvailMb = availRamMb,
            ramTotalMb = totalRamMb,
            audioCodecs = audioCodecs
        )
    }

    fun scanAudioCodecs(): List<CodecCapabilityInfo> {
        val out = mutableListOf<CodecCapabilityInfo>()
        val list = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }.getOrNull()
            ?: return emptyList()
        for (info in list) {
            val audioTypes = info.supportedTypes.filter { it.startsWith("audio/") }
            if (audioTypes.isEmpty()) continue
            val hw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                false
            }
            for (mime in audioTypes) {
                out.add(
                    CodecCapabilityInfo(
                        codecName = info.name,
                        mimeType = mime,
                        isEncoder = info.isEncoder,
                        isHardwareAccelerated = hw
                    )
                )
            }
        }
        return out.sortedWith(compareBy({ it.isEncoder }, { it.mimeType }, { it.codecName }))
    }

    suspend fun inspectLocalWavFile(path: String): Result<WavDspInspectionReport> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            require(file.exists() && file.isFile) { "WAV file not found at $path" }
            FileInputStream(file).use { stream ->
                parseWavStreamAndAnalyze(
                    input = stream,
                    fileName = file.name,
                    fileSizeBytes = file.length()
                )
            }
        }
    }

    suspend fun inspectSafWavUri(context: Context, uri: Uri): Result<WavDspInspectionReport> = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "picked_audio.wav"
            var fileSize = 0L
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                }
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                parseWavStreamAndAnalyze(
                    input = stream,
                    fileName = displayName,
                    fileSizeBytes = fileSize
                )
            } ?: error("Unable to open WAV stream from URI.")
        }
    }

    private fun parseWavStreamAndAnalyze(
        input: InputStream,
        fileName: String,
        fileSizeBytes: Long
    ): WavDspInspectionReport {
        val raw = input.readBytes()
        require(raw.size >= 44) { "File is too small (${raw.size} bytes) to be a valid RIFF/WAVE file." }
        require(String(raw, 0, 4, Charsets.US_ASCII) == "RIFF" && String(raw, 8, 4, Charsets.US_ASCII) == "WAVE") {
            "File is not a RIFF/WAVE container."
        }

        var sampleRate = 44_100
        var channels = 2
        var bitsPerSample = 16
        var dataOffset = 44
        var dataSize = (raw.size - 44).coerceAtLeast(0)

        var offset = 12
        while (offset + 8 <= raw.size) {
            val chunkId = String(raw, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(raw, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                .coerceAtLeast(0)
            val bodyStart = offset + 8
            if (chunkId == "fmt " && bodyStart + 16 <= raw.size) {
                val fmtBuf = ByteBuffer.wrap(raw, bodyStart, 16).slice().order(ByteOrder.LITTLE_ENDIAN)
                val audioFormat = fmtBuf.getShort(0).toInt()
                require(audioFormat == 1) { "Only uncompressed PCM WAV (format 1) is supported for DSP inspection (found format $audioFormat)." }
                channels = fmtBuf.getShort(2).toInt().coerceIn(1, 8)
                sampleRate = fmtBuf.getInt(4).coerceAtLeast(1)
                bitsPerSample = fmtBuf.getShort(14).toInt().coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataOffset = bodyStart
                dataSize = chunkSize.coerceAtMost((raw.size - bodyStart).coerceAtLeast(0))
                break
            }
            val paddedSize = if (chunkSize % 2 == 1) chunkSize + 1 else chunkSize
            val nextOffset = bodyStart + paddedSize
            if (nextOffset <= offset) break
            offset = nextOffset
        }

        val samples = if (bitsPerSample == 16 && dataOffset < raw.size && dataSize >= 2) {
            val buf = ByteBuffer.wrap(raw, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
            GarciaSoundsAudioEngine.littleEndianBytesToShortArray(buf, dataSize)
        } else {
            ShortArray(0)
        }

        val sha = "0x" + MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { "%02x".format(it) }
        val effectiveSize = if (fileSizeBytes > 0L) fileSizeBytes else raw.size.toLong()

        return StudioWorkbenchEngine.analyzePcmSamples(
            samples = samples,
            sampleRateHz = sampleRate,
            channels = channels,
            fileName = fileName,
            fileSizeBytes = effectiveSize,
            bitsPerSample = bitsPerSample,
            sha256Hex = sha
        )
    }
}
