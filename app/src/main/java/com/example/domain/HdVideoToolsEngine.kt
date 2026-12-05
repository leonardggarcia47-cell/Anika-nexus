package com.example.domain

import java.util.Locale
import kotlin.math.roundToInt

enum class HdResolutionPreset(
    val label: String,
    val width: Int,
    val height: Int,
    val tierTag: String
) {
    UHD_4K_16_9("4K UHD 16:9", 3840, 2160, "2160p UHD"),
    QHD_1440P_16_9("2K QHD 16:9", 2560, 1440, "1440p QHD"),
    FHD_1080P_16_9("Full HD 16:9", 1920, 1080, "1080p FHD"),
    VERTICAL_1080P_9_16("Vertical HD 9:16", 1080, 1920, "1080p 9:16"),
    SQUARE_1080P_1_1("Square HD 1:1", 1080, 1080, "1080p 1:1"),
    HD_720P_16_9("Fast HD 720p", 1280, 720, "720p HD")
}

enum class HdCodecStandard(
    val label: String,
    val mimeType: String,
    val efficiencyFactor: Double
) {
    H264_AVC("H.264 / AVC", "video/avc", 1.0),
    H265_HEVC("H.265 / HEVC", "video/hevc", 0.62),
    AV1("AV1 Master", "video/av01", 0.50)
}

data class HdMasteringSpec(
    val preset: HdResolutionPreset,
    val codec: HdCodecStandard,
    val fps: Int,
    val durationSeconds: Int,
    val audioBitrateKbps: Int,
    val recommendedVideoMbps: Double,
    val estimatedFileSizeMb: Double,
    val pixelCountPerFrame: Long,
    val qualityTierLabel: String,
    val ffmpegCommand: String
)

data class HdStoryboardScene(
    val timestampRange: String,
    val shotType: String,
    val visualDirection: String
)

data class HdStoryboardPlan(
    val trackTitle: String,
    val visualTheme: String,
    val colorGradeLut: String,
    val cameraLensSpec: String,
    val lightingSetup: String,
    val scenes: List<HdStoryboardScene>,
    val latencyMs: Long,
    val rawJson: String
)

object HdVideoToolsEngine {

    fun classifyResolutionTier(width: Int, height: Int): String {
        val maxDim = maxOf(width, height)
        val minDim = minOf(width, height)
        return when {
            maxDim >= 7680 || minDim >= 4320 -> "8K FUHD"
            maxDim >= 3840 || minDim >= 2160 -> "4K UHD"
            maxDim >= 2560 || minDim >= 1440 -> "2K QHD"
            maxDim >= 1920 || minDim >= 1080 -> "1080p Full HD"
            maxDim >= 1280 || minDim >= 720 -> "720p HD"
            maxDim > 0 -> "SD (${width}x${height})"
            else -> "Unknown"
        }
    }

    fun calculateMasteringSpec(
        preset: HdResolutionPreset,
        codec: HdCodecStandard,
        fps: Int,
        durationSeconds: Int,
        audioBitrateKbps: Int = 320
    ): Result<HdMasteringSpec> = runCatching {
        require(fps in 12..240) { "Frame rate must be between 12 and 240 FPS." }
        require(durationSeconds in 1..14_400) { "Duration must be between 1 and 14,400 seconds." }
        require(audioBitrateKbps in 64..1536) { "Audio bitrate must be between 64 and 1536 kbps." }

        val pixels = preset.width.toLong() * preset.height.toLong()
        // Baseline: 1080p30 H.264 ~= 12 Mbps; scale sub-linearly with pixels & FPS
        val pixelScale = pixels.toDouble() / (1920.0 * 1080.0)
        val fpsScale = when {
            fps >= 120 -> 1.95
            fps >= 60 -> 1.50
            fps >= 48 -> 1.25
            else -> 1.0
        }
        val rawVideoMbps = 12.0 * pixelScale * fpsScale * codec.efficiencyFactor
        val videoMbps = ((rawVideoMbps * 10.0).roundToInt() / 10.0).coerceAtLeast(1.5)

        val totalBitsPerSec = (videoMbps * 1_000_000.0) + (audioBitrateKbps * 1_000.0)
        val totalBytes = (totalBitsPerSec / 8.0) * durationSeconds.toDouble()
        val sizeMb = ((totalBytes / (1024.0 * 1024.0)) * 100.0).roundToInt() / 100.0

        val vCodecFlag = when (codec) {
            HdCodecStandard.H264_AVC -> "libx264 -profile:v high -level 5.1"
            HdCodecStandard.H265_HEVC -> "libx265 -tag:v hvc1"
            HdCodecStandard.AV1 -> "libsvtav1 -preset 6"
        }
        val bitrateIntK = (videoMbps * 1000).roundToInt()
        val ffmpegCmd = String.format(
            Locale.US,
            "ffmpeg -i master_input.mov -vf scale=%d:%d -r %d -c:v %s -b:v %dk -pix_fmt yuv420p -c:a aac -b:a %dk -movflags +faststart anika_master_%dx%d.mp4",
            preset.width,
            preset.height,
            fps,
            vCodecFlag,
            bitrateIntK,
            audioBitrateKbps,
            preset.width,
            preset.height
        )

        HdMasteringSpec(
            preset = preset,
            codec = codec,
            fps = fps,
            durationSeconds = durationSeconds,
            audioBitrateKbps = audioBitrateKbps,
            recommendedVideoMbps = videoMbps,
            estimatedFileSizeMb = sizeMb,
            pixelCountPerFrame = pixels,
            qualityTierLabel = classifyResolutionTier(preset.width, preset.height),
            ffmpegCommand = ffmpegCmd
        )
    }

    fun parseDurationSeconds(mmss: String): Int {
        val parts = mmss.trim().split(":")
        return if (parts.size == 2) {
            val mins = parts[0].toIntOrNull() ?: 0
            val secs = parts[1].toIntOrNull() ?: 0
            (mins * 60 + secs).coerceAtLeast(1)
        } else {
            mmss.toIntOrNull()?.coerceAtLeast(1) ?: 180
        }
    }
}
