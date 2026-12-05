package com.example.domain

import java.util.Locale
import kotlin.math.min

enum class AudioCodecType(
    val formatName: String,
    val containerExt: String,
    val isLossless: Boolean,
    val defaultBitrateKbps: Int,
    val recommendedUsage: String
) {
    WAV_PCM("Linear PCM WAV", ".wav", true, 2304, "Master studio recording & stem archiving (uncompressed)."),
    FLAC("FLAC (Free Lossless Audio)", ".flac", true, 920, "Tidal HiFi, Bandcamp, and lossless audiophile distribution (55-65% savings)."),
    ALAC("Apple Lossless (ALAC / M4A)", ".m4a", true, 950, "Apple Music / iOS native lossless playback without transcoding."),
    AAC_LC("AAC-LC (Advanced Audio Coding)", ".m4a", false, 256, "Apple Digital Masters, YouTube, and high-efficiency mobile streaming."),
    OGG_VORBIS("Ogg Vorbis (q9)", ".ogg", false, 320, "Spotify premium high-bitrate streaming format."),
    MP3_LAME("MP3 (LAME V0 320k)", ".mp3", false, 320, "Universal compatibility across legacy car stereos, DJ gear, and web demos.")
}

data class CodecStorageEstimate(
    val codec: AudioCodecType,
    val durationSeconds: Double,
    val bitDepth: Int,
    val sampleRateHz: Int,
    val calculatedBitrateKbps: Int,
    val fileSizeBytes: Long,
    val fileSizeMb: Double,
    val compressionRatioPct: Double, // compared to uncompressed 24-bit 48kHz WAV
    val bytesPerSecond: Long
)

data class ResamplingFilterSpec(
    val sourceSampleRateHz: Int,
    val targetSampleRateHz: Int,
    val nyquistCutoffHz: Int,
    val passbandEdgeHz: Int,
    val stopbandEdgeHz: Int,
    val transitionBandwidthHz: Int,
    val stopbandAttenuationDb: Int,
    val estimatedFirTaps: Int,
    val recommendedPhaseType: String,
    val sonicCharacteristics: String
)

object AudioTranscoderToolsEngine {

    fun calculateStorageAcrossCodecs(
        durationSeconds: Double,
        sampleRateHz: Int = 48000,
        bitDepth: Int = 24,
        channels: Int = 2
    ): List<CodecStorageEstimate> {
        val safeDuration = if (durationSeconds > 0) durationSeconds else 210.0

        // Reference 24-bit 48kHz stereo uncompressed PCM bitrate
        val referenceBps = 48000L * 24L * 2L
        val referenceTotalBytes = ((referenceBps / 8.0) * safeDuration).toLong()

        return AudioCodecType.entries.map { codec ->
            val bitrateKbps: Int = when (codec) {
                AudioCodecType.WAV_PCM -> ((sampleRateHz.toLong() * bitDepth.toLong() * channels.toLong()) / 1000L).toInt()
                AudioCodecType.FLAC -> {
                    // FLAC typically achieves ~40% compression on 16-bit and ~55-60% on 24-bit
                    val rawKbps = ((sampleRateHz.toLong() * bitDepth.toLong() * channels.toLong()) / 1000L).toDouble()
                    (rawKbps * if (bitDepth >= 24) 0.58 else 0.45).toInt()
                }
                AudioCodecType.ALAC -> {
                    val rawKbps = ((sampleRateHz.toLong() * bitDepth.toLong() * channels.toLong()) / 1000L).toDouble()
                    (rawKbps * if (bitDepth >= 24) 0.62 else 0.48).toInt()
                }
                AudioCodecType.AAC_LC -> 256
                AudioCodecType.OGG_VORBIS -> 320
                AudioCodecType.MP3_LAME -> 320
            }

            val bytesPerSecond = (bitrateKbps * 1000L) / 8L
            val totalBytes = (bytesPerSecond * safeDuration).toLong()
            val totalMb = totalBytes.toDouble() / (1024.0 * 1024.0)

            val ratio = if (referenceTotalBytes > 0) {
                (totalBytes.toDouble() / referenceTotalBytes.toDouble()) * 100.0
            } else 100.0

            CodecStorageEstimate(
                codec = codec,
                durationSeconds = safeDuration,
                bitDepth = bitDepth,
                sampleRateHz = sampleRateHz,
                calculatedBitrateKbps = bitrateKbps,
                fileSizeBytes = totalBytes,
                fileSizeMb = totalMb,
                compressionRatioPct = ratio,
                bytesPerSecond = bytesPerSecond
            )
        }
    }

    fun designResamplingFilter(
        sourceSampleRateHz: Int,
        targetSampleRateHz: Int
    ): ResamplingFilterSpec {
        val nyquist = min(sourceSampleRateHz, targetSampleRateHz) / 2
        val passbandEdge = (nyquist * 0.92).toInt() // e.g. 20,286 Hz for 44.1 kHz
        val stopbandEdge = nyquist
        val transitionWidth = stopbandEdge - passbandEdge
        val stopbandAtten = 120 // Studio mastering target: -120 dB rejection

        // Bellanger FIR tap formula: N ~ (2/3) * log10(1 / (10 * d1 * d2)) * (Fs / transition)
        val firTaps = ((3.3 * targetSampleRateHz) / transitionWidth).toInt().coerceIn(64, 512)

        val (phaseType, sonics) = if (sourceSampleRateHz > targetSampleRateHz) {
            Pair(
                "Minimum Phase (Zero Pre-Ringing)",
                "Pushes all filter dispersion into post-ringing. Prevents unnatural pre-echo before sharp drum hits and transients. Recommended for punchy electronic, pop, and rock."
            )
        } else {
            Pair(
                "Linear Phase (Symmetric Transient Response)",
                "Preserves exact phase relationships across all frequencies with constant group delay. Recommended for acoustic, orchestral, and multi-mic live recordings."
            )
        }

        return ResamplingFilterSpec(
            sourceSampleRateHz = sourceSampleRateHz,
            targetSampleRateHz = targetSampleRateHz,
            nyquistCutoffHz = nyquist,
            passbandEdgeHz = passbandEdge,
            stopbandEdgeHz = stopbandEdge,
            transitionBandwidthHz = transitionWidth,
            stopbandAttenuationDb = stopbandAtten,
            estimatedFirTaps = firTaps,
            recommendedPhaseType = phaseType,
            sonicCharacteristics = sonics
        )
    }

    fun generateMediaCodecSetupSnippet(
        codec: AudioCodecType,
        sampleRateHz: Int,
        bitDepth: Int,
        channels: Int = 2
    ): String {
        return when (codec) {
            AudioCodecType.WAV_PCM -> """
// Android MediaCodec AudioFormat configuration for uncompressed Linear PCM WAV
val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_RAW, $sampleRateHz, $channels).apply {
    setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_${if (bitDepth >= 24) "FLOAT" else "16BIT"})
}
            """.trimIndent()
            AudioCodecType.AAC_LC -> """
// Android MediaCodec AudioFormat configuration for AAC-LC
val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, $sampleRateHz, $channels).apply {
    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
    setInteger(MediaFormat.KEY_BIT_RATE, 256000) // 256 kbps studio target
}
            """.trimIndent()
            AudioCodecType.FLAC -> """
// Android MediaCodec AudioFormat configuration for Lossless FLAC
val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_FLAC, $sampleRateHz, $channels).apply {
    setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5) // Optimal balance: high compression, fast decode
}
            """.trimIndent()
            AudioCodecType.OGG_VORBIS -> """
// Android MediaCodec AudioFormat configuration for Ogg Vorbis
val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_VORBIS, $sampleRateHz, $channels).apply {
    setInteger(MediaFormat.KEY_BIT_RATE, 320000)
}
            """.trimIndent()
            else -> """
// Android MediaCodec generic fallback
val format = MediaFormat.createAudioFormat("audio/mpeg", $sampleRateHz, $channels).apply {
    setInteger(MediaFormat.KEY_BIT_RATE, 320000)
}
            """.trimIndent()
        }
    }
}
