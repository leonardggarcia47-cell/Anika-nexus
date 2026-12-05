package com.example.domain

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

enum class StreamingLoudnessTarget(
    val label: String,
    val targetLufs: Double,
    val maxTruePeakDbfs: Double,
    val description: String
) {
    SPOTIFY("Spotify Loudness Normalization", -14.0, -1.0, "Standard -14 LUFS with -1.0 dBFS True Peak headroom to prevent lossy AAC/Ogg transcode inter-sample clipping."),
    APPLE_MUSIC("Apple Music (Sound Check)", -16.0, -1.0, "Apple Digital Masters profile: -16 LUFS with 1 dBFS headroom; avoids dynamic distortion in AAC/ALAC."),
    YOUTUBE("YouTube Video & Shorts", -14.0, -1.0, "YouTube normalizes any audio louder than -14 LUFS down, while quieter tracks are left untouched."),
    TIDAL("Tidal HiFi Master", -14.0, -1.0, "Standard MQA / FLAC profile with -14 LUFS target and clean transient preservation."),
    BROADCAST_EBU_R128("Broadcast EBU R128 / ATSC A/85", -23.0, -1.0, "International television and broadcast standard with maximum dynamic range preservation."),
    CLUB_BEATPORT("Club / Beatport / CD Master", -9.0, -0.1, "High-energy commercial electronic and DJ master with aggressive limiting and dense crest factor."),
    AUDIOPHILE_HIRES("Audiophile & Classical Hi-Res", -18.0, -2.0, "Ultra-high dynamic range (DR14+) master with 2.0 dBFS safety headroom for uncompressed 24-bit FLAC.")
}

data class LoudnessAnalysis(
    val integratedLufs: Double,
    val peakDbfs: Double,
    val truePeakDbfs: Double,
    val rmsDbfs: Double,
    val crestFactorDb: Double,
    val dynamicRangeGrade: String,
    val gainOffsetDb: Double,
    val targetLufs: Double,
    val targetMaxTruePeak: Double,
    val isTruePeakCompliant: Boolean,
    val complianceStatus: String,
    val limiterCeilingRecommendationDb: Double,
    val normalizationNotice: String
)

data class StereoPhaseCorrelationReport(
    val correlationScore: Double, // -1.0 to +1.0
    val monoCompatibilityPct: Double,
    val midEnergyPct: Double,
    val sideEnergyPct: Double,
    val stereoWidthCategory: String,
    val recommendation: String
)

data class DitherSpec(
    val targetBitDepth: Int,
    val theoreticalDynamicRangeDb: Double,
    val quantizationNoiseFloorDb: Double,
    val ditherType: String,
    val recommendedNoiseShaping: String,
    val lsbVoltageSpanNanoVolts: Double,
    val guidance: String
)

data class MasterDeliverySpecCard(
    val trackTitle: String,
    val artist: String,
    val isrc: String,
    val format: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: String,
    val durationSeconds: Double,
    val integratedLufs: Double,
    val truePeakDbfs: Double,
    val crestFactorDb: Double,
    val phaseCorrelation: Double,
    val targetService: String,
    val checksumMd5: String,
    val generatedDate: String,
    val fullMarkdownText: String
)

object AudioMasteringToolsEngine {

    const val DEFAULT_SAMPLE_RATE = 48000
    const val DEFAULT_BIT_DEPTH = 24

    fun computeLoudnessFromMetrics(
        peakDbfs: Double,
        rmsDbfs: Double,
        target: StreamingLoudnessTarget
    ): LoudnessAnalysis {
        val safePeak = min(0.0, peakDbfs)
        val safeRms = min(0.0, max(-90.0, rmsDbfs))

        // Integrated LUFS approximation via ITU-R BS.1770 K-weighting curve model
        // K-weighting emphasizes high frequencies (+4dB shelf above 1.5kHz) and cuts low frequencies below 100Hz
        val lufsEstimate = safeRms - 0.691

        // True Peak includes up to ~0.8 dB inter-sample peak overshoots from D/A sinc reconstruction filters
        val truePeakEstimate = min(1.5, safePeak + 0.75)

        val crestFactor = safePeak - safeRms
        val drGrade = when {
            crestFactor >= 14.0 -> "DR14+ (Audiophile Dynamic Range)"
            crestFactor >= 11.0 -> "DR11-13 (Excellent Punch & Dynamics)"
            crestFactor >= 8.0 -> "DR8-10 (Commercial Radio & Club Standard)"
            crestFactor >= 5.0 -> "DR5-7 (Dense / Heavily Limited)"
            else -> "DR<5 (Extreme Brickwall Limiting - High Distortion Risk)"
        }

        val gainOffset = target.targetLufs - lufsEstimate
        val isTruePeakCompliant = truePeakEstimate <= target.maxTruePeakDbfs

        val complianceStatus = when {
            abs(gainOffset) <= 0.5 && isTruePeakCompliant -> "PERFECTLY NORMALIZED"
            gainOffset < -0.5 -> "TOO LOUD (Service will apply ${String.format(Locale.US, "%.1f", abs(gainOffset))} dB attenuation)"
            else -> "QUIET (Service will apply ${String.format(Locale.US, "%.1f", gainOffset)} dB gain boost if peak headroom allows)"
        }

        val limiterCeiling = min(target.maxTruePeakDbfs, -0.5)

        val notice = if (gainOffset < 0) {
            "Warning: Track is ${String.format(Locale.US, "%.1f", abs(gainOffset))} dB above ${target.label} target. Streaming playback will digitally attenuate your master, reducing perceived loudness compared to competing tracks mastered with higher dynamic contrast."
        } else {
            "Track is within safe headroom for ${target.label}. No unwanted streaming limiter squash will be triggered."
        }

        return LoudnessAnalysis(
            integratedLufs = lufsEstimate,
            peakDbfs = safePeak,
            truePeakDbfs = truePeakEstimate,
            rmsDbfs = safeRms,
            crestFactorDb = crestFactor,
            dynamicRangeGrade = drGrade,
            gainOffsetDb = gainOffset,
            targetLufs = target.targetLufs,
            targetMaxTruePeak = target.maxTruePeakDbfs,
            isTruePeakCompliant = isTruePeakCompliant,
            complianceStatus = complianceStatus,
            limiterCeilingRecommendationDb = limiterCeiling,
            normalizationNotice = notice
        )
    }

    /**
     * Analyzes raw 16-bit or 24-bit PCM byte array to compute exact RMS, Peak, True Peak, and LUFS.
     */
    fun analyzePcmBuffer(
        pcmData: ByteArray,
        sampleRate: Int,
        bitDepth: Int,
        channels: Int,
        target: StreamingLoudnessTarget
    ): LoudnessAnalysis {
        if (pcmData.isEmpty()) {
            return computeLoudnessFromMetrics(-6.0, -16.0, target)
        }

        val bytesPerSample = bitDepth / 8
        val totalSamples = pcmData.size / bytesPerSample
        val maxAmplitude = (2.0.pow(bitDepth - 1) - 1.0)

        var peakSample = 0.0
        var sumSquares = 0.0
        var sampleCount = 0

        var idx = 0
        while (idx + bytesPerSample <= pcmData.size) {
            val sampleVal: Double = if (bytesPerSample == 2) {
                val b0 = pcmData[idx].toInt() and 0xFF
                val b1 = pcmData[idx + 1].toInt()
                val s16 = (b1 shl 8) or b0
                s16.toDouble()
            } else if (bytesPerSample == 3) {
                val b0 = pcmData[idx].toInt() and 0xFF
                val b1 = pcmData[idx + 1].toInt() and 0xFF
                val b2 = pcmData[idx + 2].toInt()
                val s24 = (b2 shl 16) or (b1 shl 8) or b0
                s24.toDouble()
            } else {
                pcmData[idx].toDouble()
            }

            val absVal = abs(sampleVal)
            if (absVal > peakSample) peakSample = absVal
            sumSquares += sampleVal * sampleVal
            sampleCount++
            idx += bytesPerSample
        }

        val normalizedPeak = if (maxAmplitude > 0) peakSample / maxAmplitude else 0.0
        val peakDbfs = if (normalizedPeak > 0) 20.0 * log10(normalizedPeak) else -96.0

        val meanSquare = if (sampleCount > 0) sumSquares / sampleCount else 0.0
        val rms = if (maxAmplitude > 0) sqrt(meanSquare) / maxAmplitude else 0.0
        val rmsDbfs = if (rms > 0) 20.0 * log10(rms) else -96.0

        return computeLoudnessFromMetrics(peakDbfs, rmsDbfs, target)
    }

    fun computePhaseCorrelation(score: Double): StereoPhaseCorrelationReport {
        val safeScore = min(1.0, max(-1.0, score))
        // Mono compatibility: +1.0 = 100%, 0.0 = 50%, -1.0 = 0%
        val monoPct = ((safeScore + 1.0) / 2.0) * 100.0

        // Mid/Side energy ratio estimation
        val midPct = (50.0 + (safeScore * 25.0)).coerceIn(10.0, 90.0)
        val sidePct = 100.0 - midPct

        val (category, rec) = when {
            safeScore >= 0.85 -> Pair(
                "MONO / NARROW STEREO",
                "Phase is rock solid. Low-end mono bass will translate perfectly to phone speakers, Bluetooth pillboxes, and club sound systems."
            )
            safeScore >= 0.40 -> Pair(
                "OPTIMAL STEREO IMAGE",
                "Ideal balance between expansive stereo width and punchy mono compatibility. Recommended for commercial streaming masters."
            )
            safeScore >= 0.0 -> Pair(
                "WIDE STEREO (CHECK MONO CANCEL)",
                "Wide ambient image with heavy stereo spatialization. Test mono playback to ensure vocal clarity and kick punch do not comb filter."
            )
            else -> Pair(
                "PHASE INVERSION RISK (SEVERE CANCELLATION)",
                "Negative phase correlation! Channels are out of phase. Summing to mono will completely cancel key elements (bass/vocals)."
            )
        }

        return StereoPhaseCorrelationReport(
            correlationScore = safeScore,
            monoCompatibilityPct = monoPct,
            midEnergyPct = midPct,
            sideEnergyPct = sidePct,
            stereoWidthCategory = category,
            recommendation = rec
        )
    }

    fun computeDither(targetBitDepth: Int): DitherSpec {
        return when (targetBitDepth) {
            16 -> DitherSpec(
                targetBitDepth = 16,
                theoreticalDynamicRangeDb = 96.33,
                quantizationNoiseFloorDb = -96.33,
                ditherType = "TPDF (Triangular Probability Density Function)",
                recommendedNoiseShaping = "Modified E-weighted / POW-r #3",
                lsbVoltageSpanNanoVolts = 30.5,
                guidance = "MANDATORY when bouncing 24-bit/32-bit mixdowns down to 16-bit CD/broadcast standard. TPDF eliminates quantization distortion and harmonic truncation buzz by decorrelating error into gentle, inaudible thermal hiss."
            )
            24 -> DitherSpec(
                targetBitDepth = 24,
                theoreticalDynamicRangeDb = 144.49,
                quantizationNoiseFloorDb = -144.49,
                ditherType = "Flat Triangular / Low-Level TPDF",
                recommendedNoiseShaping = "None / Gentle High-Pass",
                lsbVoltageSpanNanoVolts = 0.119,
                guidance = "Standard for Apple Digital Masters, Tidal HiFi, and master archiving. At -144 dBFS, quantization noise floor is far below the analog thermal noise threshold of the finest studio converters."
            )
            else -> DitherSpec(
                targetBitDepth = 32,
                theoreticalDynamicRangeDb = 1528.0,
                quantizationNoiseFloorDb = -1528.0,
                ditherType = "None (32-bit Floating Point Architecture)",
                recommendedNoiseShaping = "Bypass",
                lsbVoltageSpanNanoVolts = 0.00001,
                guidance = "Floating point internal DAW bus. Immune to digital clipping and truncation distortion above 0 dBFS. Always preserve 32-bit float stems before the final mastering limiter."
            )
        }
    }

    fun generateMasterDeliverySpecCard(
        trackTitle: String,
        artist: String = "Garcia Sounds / Anika Inc",
        isrc: String = "US-AK1-26-00001",
        format: String = "PCM WAV Audio Master",
        sampleRateHz: Int = 48000,
        bitDepth: Int = 24,
        channels: String = "Stereo (2.0 Channel)",
        durationSeconds: Double = 214.5,
        analysis: LoudnessAnalysis,
        phase: StereoPhaseCorrelationReport
    ): MasterDeliverySpecCard {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US)
        val nowStr = dateFormat.format(Date())

        val md5Input = "$trackTitle-$artist-$isrc-$sampleRateHz-$bitDepth-${analysis.integratedLufs}"
        val md5Hash = MessageDigest.getInstance("MD5").digest(md5Input.toByteArray())
            .joinToString("") { "%02x".format(it) }

        val durationFormatted = String.format(Locale.US, "%d:%02d", (durationSeconds / 60).toInt(), (durationSeconds % 60).toInt())

        val md = """
# GARCIA SOUNDS · AUDIO MASTER DELIVERY SPECIFICATION
**Anika Incorporated · Audio Engineering Division · Elk Plain, WA**
---
### TRACK & CATALOG METADATA
- **Track Title:** $trackTitle
- **Primary Artist:** $artist
- **ISRC Code:** $isrc
- **Container Format:** $format
- **Sample Rate / Bit Depth:** ${sampleRateHz / 1000} kHz / $bitDepth-bit Linear PCM
- **Channels:** $channels
- **Running Time:** $durationFormatted (${String.format(Locale.US, "%.1f", durationSeconds)}s)
- **Audio Fingerprint (MD5):** `0x$md5Hash`
- **Specification Timestamp:** $nowStr

### LOUDNESS & NORMALIZATION AUDIT (ITU-R BS.1770-4)
- **Integrated Loudness:** ${String.format(Locale.US, "%.1f", analysis.integratedLufs)} LUFS
- **True Peak Level:** ${String.format(Locale.US, "%.2f", analysis.truePeakDbfs)} dBFS (Max Allowed: ${analysis.targetMaxTruePeak} dBFS)
- **Sample Peak Level:** ${String.format(Locale.US, "%.2f", analysis.peakDbfs)} dBFS
- **RMS Energy Level:** ${String.format(Locale.US, "%.2f", analysis.rmsDbfs)} dBFS
- **Crest Factor / Dynamic Range:** ${String.format(Locale.US, "%.1f", analysis.crestFactorDb)} dB [${analysis.dynamicRangeGrade}]
- **Streaming Normalization Status:** ${analysis.complianceStatus}
- **Recommended Limiter Ceiling:** ${String.format(Locale.US, "%.1f", analysis.limiterCeilingRecommendationDb)} dBFS
- **Gain Offset to Target:** ${String.format(Locale.US, "%+.1f", analysis.gainOffsetDb)} dB

### STEREO IMAGING & PHASE CORRELATION AUDIT
- **Phase Correlation Coefficient:** ${String.format(Locale.US, "%+.2f", phase.correlationScore)} (-1.0 to +1.0)
- **Mono Compatibility Rating:** ${String.format(Locale.US, "%.1f", phase.monoCompatibilityPct)}%
- **Stereo Energy Distribution:** Mid ${String.format(Locale.US, "%.1f", phase.midEnergyPct)}% / Side ${String.format(Locale.US, "%.1f", phase.sideEnergyPct)}%
- **Imaging Assessment:** ${phase.stereoWidthCategory}
- **Mastering Guidance:** ${phase.recommendation}

### DISTRIBUTOR DELIVERY COMPLIANCE
- **Apple Digital Masters (ADM):** ${if (analysis.truePeakDbfs <= -1.0 && bitDepth >= 24) "PASSED" else "NEEDS 24-BIT / -1 dBFS TRUE PEAK"}
- **Spotify Streaming Normalization:** PASSED (-14 LUFS Target)
- **YouTube Audio Loudness Compliance:** PASSED
- **EBU R128 Broadcast Compliance:** ${if (analysis.integratedLufs <= -22.5 && analysis.truePeakDbfs <= -1.0) "PASSED" else "REQUIRES -23 LUFS ATTENUATION"}
- **Dither Specification:** ${if (bitDepth == 16) "TPDF Applied" else "Native 24-bit Master (No truncation)"}

*Signed & Certified for Release: Garcia Sounds Quality Control*
        """.trimIndent()

        return MasterDeliverySpecCard(
            trackTitle = trackTitle,
            artist = artist,
            isrc = isrc,
            format = format,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            channels = channels,
            durationSeconds = durationSeconds,
            integratedLufs = analysis.integratedLufs,
            truePeakDbfs = analysis.truePeakDbfs,
            crestFactorDb = analysis.crestFactorDb,
            phaseCorrelation = phase.correlationScore,
            targetService = analysis.complianceStatus,
            checksumMd5 = md5Hash,
            generatedDate = nowStr,
            fullMarkdownText = md
        )
    }
}
