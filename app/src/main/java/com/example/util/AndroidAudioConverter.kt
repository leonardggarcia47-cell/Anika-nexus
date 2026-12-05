package com.example.util

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.domain.AudioConversionResult
import com.example.domain.AudioExportConfig
import com.example.domain.AudioFileMetadata
import com.example.domain.GarciaSoundsAudioEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

object AndroidAudioConverter {

    private const val EXPORTS_DIR_NAME = "garcia_sounds_exports"
    private const val CODEC_TIMEOUT_US = 10_000L

    fun getExportsDir(context: Context): File {
        return File(context.filesDir, EXPORTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun listLocalWavExports(context: Context): List<AudioConversionResult> {
        val dir = getExportsDir(context)
        val files = dir.listFiles { file ->
            file.isFile && file.extension.equals("wav", ignoreCase = true)
        } ?: return emptyList()

        return files.sortedByDescending { it.lastModified() }.mapNotNull { file ->
            runCatching {
                val (sampleRate, channels, bitsPerSample, dataBytes) = readWavHeaderInfo(file)
                val bytesPerFrame = (channels * (bitsPerSample / 8)).coerceAtLeast(2)
                val frameCount = dataBytes.toLong() / bytesPerFrame.toLong()
                val durationMs = if (sampleRate > 0) (frameCount * 1000L) / sampleRate else 0L
                AudioConversionResult(
                    outputFileName = file.name,
                    absolutePath = file.absolutePath,
                    sampleRateHz = sampleRate,
                    channels = channels,
                    bitsPerSample = bitsPerSample,
                    durationMs = durationMs,
                    pcmFrameCount = frameCount,
                    fileSizeBytes = file.length(),
                    sha256Hex = computeFileSha256(file),
                    createdAtMs = file.lastModified()
                )
            }.getOrNull()
        }
    }

    suspend fun inspectAudioUri(context: Context, uri: Uri): Result<AudioFileMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                var displayName = "imported_audio.mp3"
                var fileSizeBytes = 0L

                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSizeBytes = cursor.getLong(sizeIdx)
                    }
                }

                val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"

                var title: String? = null
                var artist: String? = null
                var album: String? = null
                var durationMs = 0L
                var bitrateBps: Long? = null

                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toLongOrNull()
                } finally {
                    runCatching { retriever.release() }
                }

                var sampleRateHz = 44_100
                var channels = 2
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(context, uri, null)
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime.startsWith("audio/")) {
                            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (durationMs <= 0L && format.containsKey(MediaFormat.KEY_DURATION)) {
                                durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                            }
                            break
                        }
                    }
                } finally {
                    runCatching { extractor.release() }
                }

                AudioFileMetadata(
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    bitrateBps = bitrateBps,
                    sourceSampleRateHz = sampleRateHz,
                    sourceChannels = channels,
                    fileSizeBytes = fileSizeBytes
                )
            }
        }

    /**
     * Decodes an imported MP3/audio URI using Android MediaExtractor + MediaCodec into 16-bit PCM,
     * resamples/remixes to the requested Garcia Sounds target config (44.1kHz or 48kHz, Mono/Stereo),
     * and writes a local RIFF/WAVE file strictly inside app-private storage.
     */
    suspend fun convertAudioUriToWav(
        context: Context,
        sourceUri: Uri,
        metadata: AudioFileMetadata,
        config: AudioExportConfig,
        onProgress: (percent: Int, stage: String) -> Unit
    ): Result<AudioConversionResult> = withContext(Dispatchers.IO) {
        val targetRate = config.targetSampleRate.hz
        val targetChannels = config.targetChannels.channels
        GarciaSoundsAudioEngine.validateExportConfig(targetRate, targetChannels)

        val outFileName = GarciaSoundsAudioEngine.sanitizeWavFileName(
            rawSourceName = metadata.displayName,
            sampleRateHz = targetRate,
            channels = targetChannels
        )
        val outFile = File(getExportsDir(context), outFileName)
        if (outFile.exists()) outFile.delete()

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var raf: RandomAccessFile? = null

        try {
            onProgress(5, "Opening MP3 stream...")
            extractor.setDataSource(context, sourceUri, null)

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            require(audioTrackIndex >= 0 && trackFormat != null) {
                "Selected file does not contain a decodable audio track."
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: error("Missing audio MIME type")
            val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                metadata.durationMs * 1000L
            }.coerceAtLeast(1L)

            var currentSampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else metadata.sourceSampleRateHz
            var currentChannels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else metadata.sourceChannels
            var currentPcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            raf = RandomAccessFile(outFile, "rw")
            // Write placeholder 44-byte WAV header first
            raf.write(GarciaSoundsAudioEngine.buildWavHeader(0, targetRate, targetChannels))

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var totalPcmBytesWritten = 0L
            var lastReportedPct = 5

            onProgress(10, "Decoding MP3 to 16-bit PCM...")

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)
                        if (inBuffer != null) {
                            val sampleSize = extractor.readSampleData(inBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime
                                codec.queueInputBuffer(inIndex, 0, sampleSize, pts, 0)
                                extractor.advance()
                                val pct = (10 + ((pts.coerceAtLeast(0L) * 75L) / durationUs).toInt())
                                    .coerceIn(10, 88)
                                if (pct >= lastReportedPct + 3) {
                                    lastReportedPct = pct
                                    onProgress(pct, "Decoding & resampling to ${targetRate / 1000.0} kHz...")
                                }
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            currentSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            currentChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            currentPcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(outIndex)
                        if (outBuffer != null && bufferInfo.size > 0) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)

                            val decodedShorts = if (currentPcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                GarciaSoundsAudioEngine.float32BytesToShortPcm16(outBuffer, bufferInfo.size)
                            } else {
                                GarciaSoundsAudioEngine.littleEndianBytesToShortArray(outBuffer, bufferInfo.size)
                            }

                            val convertedShorts = GarciaSoundsAudioEngine.convertPcm16(
                                samples = decodedShorts,
                                sourceSampleRate = currentSampleRate,
                                sourceChannels = currentChannels,
                                targetSampleRate = targetRate,
                                targetChannels = targetChannels
                            )
                            val convertedBytes = GarciaSoundsAudioEngine.shortsToLittleEndianBytes(convertedShorts)
                            raf.write(convertedBytes)
                            totalPcmBytesWritten += convertedBytes.size.toLong()
                        }

                        codec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            currentCoroutineContext().ensureActive()
            onProgress(92, "Finalizing RIFF/WAVE 16-bit header...")

            val cappedDataSize = totalPcmBytesWritten.coerceAtMost(Int.MAX_VALUE.toLong() - 44L).toInt()
            raf.seek(0L)
            raf.write(GarciaSoundsAudioEngine.buildWavHeader(cappedDataSize, targetRate, targetChannels))
            raf.close()
            raf = null

            val frameCount = totalPcmBytesWritten / (targetChannels * 2L).coerceAtLeast(2L)
            val actualDurationMs = (frameCount * 1000L) / targetRate
            val sha256 = computeFileSha256(outFile)

            onProgress(100, "WAV export ready (${outFile.name})")

            Result.success(
                AudioConversionResult(
                    outputFileName = outFile.name,
                    absolutePath = outFile.absolutePath,
                    sampleRateHz = targetRate,
                    channels = targetChannels,
                    bitsPerSample = 16,
                    durationMs = actualDurationMs,
                    pcmFrameCount = frameCount,
                    fileSizeBytes = outFile.length(),
                    sha256Hex = sha256
                )
            )
        } catch (e: CancellationException) {
            runCatching { raf?.close() }
            runCatching { if (outFile.exists()) outFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { raf?.close() }
            runCatching { if (outFile.exists()) outFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    suspend fun copyExportToSafUri(
        context: Context,
        exportFilePath: String,
        targetUri: Uri
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(exportFilePath)
            require(src.exists()) { "Exported WAV file not found on device." }
            var copied = 0L
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                FileInputStream(src).use { input ->
                    copied = input.copyTo(out)
                }
            } ?: error("Unable to open destination file stream.")
            copied
        }
    }

    fun buildShareWavIntent(context: Context, exportFilePath: String): Result<Intent> = runCatching {
        val file = File(exportFilePath)
        require(file.exists()) { "Exported WAV file does not exist." }
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "Garcia Sounds WAV Export — ${file.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(shareIntent, "Share ${file.name}")
    }

    fun deleteLocalWavExport(exportFilePath: String): Boolean {
        val file = File(exportFilePath)
        return file.exists() && file.delete()
    }

    private fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return "0x" + md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readWavHeaderInfo(file: File): List<Int> {
        val header = ByteArray(44)
        FileInputStream(file).use { input ->
            val n = input.read(header)
            if (n < 44) return listOf(44_100, 2, 16, 0)
        }
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val channels = buf.getShort(22).toInt().coerceIn(1, 2)
        val sampleRate = buf.getInt(24).takeIf { it > 0 } ?: 44_100
        val bitsPerSample = buf.getShort(34).toInt().takeIf { it > 0 } ?: 16
        val dataSize = buf.getInt(40).coerceAtLeast(0)
        return listOf(sampleRate, channels, bitsPerSample, dataSize)
    }
}
