package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.Surface
import com.example.domain.AnikaConstants
import com.example.domain.HdVideoToolsEngine
import org.web3j.crypto.Hash
import java.io.File
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.sin

data class InspectedVideoMetadata(
    val displayName: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val resolutionTier: String,
    val durationMs: Long,
    val bitrateBps: Long,
    val frameRateFps: Float?,
    val mimeType: String,
    val rotationDegrees: Int,
    val hasAudioTrack: Boolean,
    val sha256Hex: String?,
    val keccak256Hex: String?,
    val keyframes: List<Bitmap>
)

data class DeviceVideoCodecCapability(
    val name: String,
    val mimeType: String,
    val isEncoder: Boolean,
    val isHardwareAccelerated: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val supports4kUhd: Boolean
)

data class RenderedHdMp4Artifact(
    val outputFilePath: String,
    val fileName: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val durationSeconds: Int,
    val fileSizeBytes: Long,
    val sha256Hex: String,
    val keccak256Hex: String,
    val previewFrame: Bitmap
)

object AndroidHdVideoProcessor {

    fun queryDeviceVideoCodecs(): List<DeviceVideoCodecCapability> {
        val targetMimes = setOf("video/avc", "video/hevc", "video/av01", "video/x-vnd.on2.vp9")
        val list = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        val results = mutableListOf<DeviceVideoCodecCapability>()

        for (info in list) {
            for (mime in info.supportedTypes) {
                if (mime.lowercase() in targetMimes) {
                    val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull()
                    val vCaps = caps?.videoCapabilities ?: continue
                    val maxW = vCaps.supportedWidths.upper
                    val maxH = vCaps.supportedHeights.upper
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated
                    } else {
                        !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                            !info.name.startsWith("c2.android.", ignoreCase = true)
                    }
                    results.add(
                        DeviceVideoCodecCapability(
                            name = info.name,
                            mimeType = mime,
                            isEncoder = info.isEncoder,
                            isHardwareAccelerated = isHw,
                            maxWidth = maxW,
                            maxHeight = maxH,
                            supports4kUhd = maxW >= 3840 && maxH >= 2160
                        )
                    )
                }
            }
        }
        return results.sortedWith(
            compareByDescending<DeviceVideoCodecCapability> { it.isHardwareAccelerated }
                .thenByDescending { it.supports4kUhd }
                .thenByDescending { it.isEncoder }
                .thenBy { it.mimeType }
        )
    }

    fun inspectVideoUri(context: Context, uri: Uri): Result<InspectedVideoMetadata> = runCatching {
        val resolver = context.contentResolver
        val displayName = resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
        } ?: (uri.lastPathSegment ?: "Selected Video")

        val fileSize = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L

        val retriever = MediaMetadataRetriever()
        val width: Int
        val height: Int
        val durationMs: Long
        val bitrate: Long
        val fps: Float?
        val mime: String
        val rotation: Int
        val hasAudio: Boolean
        val keyframes = mutableListOf<Bitmap>()

        try {
            retriever.setDataSource(context, uri)
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "video/unknown"
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"

            val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull()
            fps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && frameCount != null && durationMs > 0L) {
                (frameCount * 1000f) / durationMs.toFloat()
            } else null

            val sampleFractions = listOf(0.05, 0.30, 0.60, 0.85)
            for (frac in sampleFractions) {
                val timeUs = (durationMs * 1000L * frac).toLong().coerceAtLeast(0L)
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        480,
                        480
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (frame != null) {
                    keyframes.add(frame)
                }
            }
        } finally {
            runCatching { retriever.release() }
        }

        // Compute hashes incrementally if size <= 100 MB
        var sha256Hex: String? = null
        var keccakHex: String? = null
        if (fileSize <= 100L * 1024L * 1024L) {
            resolver.openInputStream(uri)?.use { input ->
                val sha = MessageDigest.getInstance("SHA-256")
                val buf = ByteArray(32 * 1024)
                val allBytesForKeccak = java.io.ByteArrayOutputStream()
                var totalRead = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    sha.update(buf, 0, read)
                    if (totalRead + read <= 25L * 1024L * 1024L) {
                        allBytesForKeccak.write(buf, 0, read)
                    }
                    totalRead += read
                }
                sha256Hex = "0x" + sha.digest().joinToString("") { "%02x".format(it) }
                if (totalRead <= 25L * 1024L * 1024L) {
                    keccakHex = "0x" + Hash.sha3(allBytesForKeccak.toByteArray()).joinToString("") { "%02x".format(it) }
                }
            }
        }

        val effectiveW = if (rotation == 90 || rotation == 270) height else width
        val effectiveH = if (rotation == 90 || rotation == 270) width else height

        InspectedVideoMetadata(
            displayName = displayName,
            fileSizeBytes = fileSize.coerceAtLeast(0L),
            width = width,
            height = height,
            resolutionTier = HdVideoToolsEngine.classifyResolutionTier(effectiveW, effectiveH),
            durationMs = durationMs,
            bitrateBps = bitrate,
            frameRateFps = fps,
            mimeType = mime,
            rotationDegrees = rotation,
            hasAudioTrack = hasAudio,
            sha256Hex = sha256Hex,
            keccak256Hex = keccakHex,
            keyframes = keyframes
        )
    }

    /**
     * Renders a real, playable H.264/MP4 high-definition visualizer card video file using Android MediaCodec + MediaMuxer.
     */
    fun renderRealHdMp4Visualizer(
        context: Context,
        trackTitle: String,
        artistHandle: String,
        styleLabel: String,
        width: Int = 1920,
        height: Int = 1080,
        fps: Int = 30,
        durationSeconds: Int = 4
    ): Result<RenderedHdMp4Artifact> = runCatching {
        val outDir = File(context.cacheDir, "anika_hd_renders").apply { mkdirs() }
        val safeTitle = trackTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "track" }
        val fileName = "anika_hd_${safeTitle}_${width}x${height}.mp4"
        val outFile = File(outDir, fileName)
        if (outFile.exists()) outFile.delete()

        val bitrateBps = when {
            width * height >= 1920 * 1080 -> 10_000_000
            else -> 5_000_000
        }

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            val activeMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1
            val totalFrames = fps * durationSeconds

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    codec.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = activeMuxer.addTrack(codec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val encoded = codec.getOutputBuffer(outIdx)
                        if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            activeMuxer.writeSampleData(trackIndex, encoded, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                drainEncoder(false)
                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }
                try {
                    drawHdFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        frameIdx = frameIdx,
                        totalFrames = totalFrames,
                        trackTitle = trackTitle,
                        artistHandle = artistHandle,
                        styleLabel = styleLabel
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
            }
            drainEncoder(true)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }

        val bytes = outFile.readBytes()
        val sha256 = "0x" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val keccak = "0x" + Hash.sha3(bytes).joinToString("") { "%02x".format(it) }

        val previewBmp = Bitmap.createBitmap(640, (640f * height / width).toInt().coerceAtLeast(360), Bitmap.Config.ARGB_8888)
        drawHdFrame(
            canvas = Canvas(previewBmp),
            width = previewBmp.width,
            height = previewBmp.height,
            frameIdx = (fps * durationSeconds) / 3,
            totalFrames = fps * durationSeconds,
            trackTitle = trackTitle,
            artistHandle = artistHandle,
            styleLabel = styleLabel
        )

        RenderedHdMp4Artifact(
            outputFilePath = outFile.absolutePath,
            fileName = fileName,
            width = width,
            height = height,
            fps = fps,
            durationSeconds = durationSeconds,
            fileSizeBytes = outFile.length(),
            sha256Hex = sha256,
            keccak256Hex = keccak,
            previewFrame = previewBmp
        )
    }

    private fun drawHdFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        frameIdx: Int,
        totalFrames: Int,
        trackTitle: String,
        artistHandle: String,
        styleLabel: String
    ) {
        val progress = frameIdx.toFloat() / totalFrames.coerceAtLeast(1).toFloat()
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.rgb(9, 12, 18), Color.rgb(16, 26, 36), Color.rgb(8, 10, 14)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Neon electric volt accent ring
        val accentColor = Color.rgb(208, 255, 42)
        val tealColor = Color.rgb(46, 196, 166)
        val cx = width / 2f
        val cy = height * 0.45f
        val baseRadius = minOf(width, height) * 0.19f
        val pulse = (1f + 0.08f * sin(progress * Math.PI * 6.0).toFloat())

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = minOf(width, height) * 0.008f
            color = accentColor
            alpha = 210
        }
        canvas.drawCircle(cx, cy, baseRadius * pulse, ringPaint)

        ringPaint.color = tealColor
        ringPaint.alpha = 150
        canvas.drawCircle(cx, cy, baseRadius * 1.24f, ringPaint)

        // Spectrum visualizer bars
        val barCount = 28
        val barWidth = (width * 0.68f) / (barCount * 1.5f)
        val barStartX = width * 0.16f
        val barBaseY = height * 0.78f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        for (i in 0 until barCount) {
            val phase = (progress * 10.0) + (i * 0.45)
            val normAmp = 0.22f + 0.78f * kotlin.math.abs(sin(phase) * cos(phase * 0.5)).toFloat()
            val barH = height * 0.14f * normAmp
            val left = barStartX + i * barWidth * 1.5f
            barPaint.color = if (i % 2 == 0) accentColor else tealColor
            barPaint.alpha = 225
            canvas.drawRoundRect(
                RectF(left, barBaseY - barH, left + barWidth, barBaseY),
                barWidth * 0.4f,
                barWidth * 0.4f,
                barPaint
            )
        }

        // Typography overlay
        val scale = minOf(width, height) / 1080f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(trackTitle.uppercase().take(30), cx, height * 0.18f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 28f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "$artistHandle  ·  $styleLabel  ·  ${width}x$height HD",
            cx,
            height * 0.24f,
            subPaint
        )

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 210, 224, 232)
            textSize = 22f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "ANIKA NEXUS · GARCIA HOLDINGS LLC · BASE 8453 · ${AnikaConstants.ISRC_CODE}",
            cx,
            height * 0.90f,
            footerPaint
        )
    }
}
