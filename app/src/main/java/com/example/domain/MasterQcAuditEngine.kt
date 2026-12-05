package com.example.domain

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class QcCheckItem(
    val title: String,
    val measuredValue: String,
    val targetThreshold: String,
    val passed: Boolean,
    val severity: String, // "CRITICAL", "WARNING", "INFO"
    val diagnosis: String
)

data class MasterQcCertificate(
    val releaseTitle: String,
    val isrc: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val overallPassed: Boolean,
    val passedCount: Int,
    val totalCount: Int,
    val certificationStatus: String,
    val checks: List<QcCheckItem>,
    val formattedReport: String,
    val verificationHash: String,
    val auditTimestamp: String
)

object MasterQcAuditEngine {

    fun performQcAudit(
        releaseTitle: String,
        isrc: String,
        sampleRateHz: Int,
        bitDepth: Int,
        peakDbfs: Double,
        truePeakDbfs: Double,
        integratedLufs: Double,
        rmsDbfs: Double,
        dcOffsetPct: Double,
        sub120HzPhaseScore: Double,
        leadInSilenceMs: Int,
        leadOutSilenceMs: Int
    ): MasterQcCertificate {
        val checks = mutableListOf<QcCheckItem>()

        // 1. DC Offset Check
        val dcPassed = abs(dcOffsetPct) <= 0.05
        checks.add(
            QcCheckItem(
                title = "DC Offset Bias",
                measuredValue = "${String.format(Locale.US, "%.3f", dcOffsetPct)}%",
                targetThreshold = "<= 0.050%",
                passed = dcPassed,
                severity = "CRITICAL",
                diagnosis = if (dcPassed) {
                    "DC bias is virtually zero. Transients will not offset converter voltage."
                } else {
                    "Significant DC bias detected! Apply a 10 Hz 24dB/oct high-pass filter to remove asymmetric offset and recover headroom."
                }
            )
        )

        // 2. Inter-Sample True Peak Check (Apple Digital Masters & Spotify rule)
        val truePeakPassed = truePeakDbfs <= -1.0
        checks.add(
            QcCheckItem(
                title = "Inter-Sample True Peak Headroom",
                measuredValue = "${String.format(Locale.US, "%.2f", truePeakDbfs)} dBFS",
                targetThreshold = "<= -1.00 dBFS",
                passed = truePeakPassed,
                severity = "CRITICAL",
                diagnosis = if (truePeakPassed) {
                    "Complies with Apple Digital Masters & Spotify -1.0 dBFS ceiling. Zero risk of D/A reconstruction clipping."
                } else {
                    "Exceeds -1.0 dBFS true peak ceiling! Lossy codecs (AAC/Ogg) will produce inter-sample digital clipping during encoding."
                }
            )
        )

        // 3. Sub-120Hz Low End Mono Phase
        val subBassPassed = sub120HzPhaseScore >= 0.88
        checks.add(
            QcCheckItem(
                title = "Sub-120Hz Mono Compatibility",
                measuredValue = "${String.format(Locale.US, "%+.2f", sub120HzPhaseScore)}",
                targetThreshold = ">= +0.88",
                passed = subBassPassed,
                severity = "CRITICAL",
                diagnosis = if (subBassPassed) {
                    "Low-end frequencies (< 120Hz) are focused in center mono. Club subwoofers and vinyl cutting lathes will track cleanly."
                } else {
                    "Stereo information in sub-bass (< 120Hz) poses severe phase cancellation risk. Re-master with an elliptical equalizer summing sub to mono."
                }
            )
        )

        // 4. Dynamic Range / Crest Factor
        val crest = peakDbfs - rmsDbfs
        val drPassed = crest >= 7.5
        checks.add(
            QcCheckItem(
                title = "Dynamic Range Integrity (Crest Factor)",
                measuredValue = "${String.format(Locale.US, "%.1f", crest)} dB",
                targetThreshold = ">= 7.5 dB (DR8+)",
                passed = drPassed,
                severity = "WARNING",
                diagnosis = if (drPassed) {
                    "Healthy dynamic contrast preserved. Kick and snare punch will punch cleanly above RMS level."
                } else {
                    "Over-compressed master (Crest < 7.5 dB). Music will fatigue listener ears and trigger aggressive streaming limiter pull-down."
                }
            )
        )

        // 5. Bit Depth & Archive Standard
        val bitDepthPassed = bitDepth >= 24
        checks.add(
            QcCheckItem(
                title = "Master Bit Depth Standard",
                measuredValue = "$bitDepth-bit",
                targetThreshold = ">= 24-bit PCM",
                passed = bitDepthPassed,
                severity = "WARNING",
                diagnosis = if (bitDepthPassed) {
                    "24-bit or 32-bit float studio master. Pristine 144+ dB dynamic range archive quality."
                } else {
                    "16-bit format provided. Ensure proper TPDF dither was applied when downsampling from 24-bit mix."
                }
            )
        )

        // 6. Lead-In Headroom (Silence before track start)
        val leadInPassed = leadInSilenceMs in 150..600
        checks.add(
            QcCheckItem(
                title = "Lead-In Start Buffer",
                measuredValue = "${leadInSilenceMs}ms",
                targetThreshold = "150ms - 600ms",
                passed = leadInPassed,
                severity = "INFO",
                diagnosis = if (leadInPassed) {
                    "Clean lead-in buffer prevents transient truncation on gapless streaming players."
                } else if (leadInSilenceMs < 150) {
                    "Lead-in silence is under 150ms! First transient or vocal breath risks being clipped by streaming crossfaders."
                } else {
                    "Lead-in silence is longer than 600ms. Consider trimming dead air before release."
                }
            )
        )

        // 7. Lead-Out Tail Headroom
        val leadOutPassed = leadOutSilenceMs >= 500
        checks.add(
            QcCheckItem(
                title = "Lead-Out Reverb Tail Buffer",
                measuredValue = "${leadOutSilenceMs}ms",
                targetThreshold = ">= 500ms",
                passed = leadOutPassed,
                severity = "INFO",
                diagnosis = if (leadOutPassed) {
                    "Reverb decays naturally into digital zero silence before track ends."
                } else {
                    "Lead-out tail is under 500ms! Natural reverb or delay tail may be cut off abruptly."
                }
            )
        )

        val passedCount = checks.count { it.passed }
        val overallPassed = checks.filter { it.severity == "CRITICAL" }.all { it.passed } && passedCount >= 5

        val status = if (overallPassed) {
            "CERTIFIED FOR WORLDWIDE DSP DISTRIBUTION"
        } else {
            "NEEDS RE-MASTERING (QC FAILURES DETECTED)"
        }

        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).format(Date())
        val hashInput = "$releaseTitle-$isrc-$sampleRateHz-$bitDepth-$truePeakDbfs-$passedCount"
        val hash = MessageDigest.getInstance("SHA-256").digest(hashInput.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16).uppercase(Locale.US)

        val sb = StringBuilder()
        sb.appendLine("# GARCIA SOUNDS · MASTER QUALITY CONTROL CERTIFICATE")
        sb.appendLine("**Anika Incorporated · Audio Engineering Quality Gate**")
        sb.appendLine("Verification Hash: 0x$hash · Timestamp: $nowStr")
        sb.appendLine("---")
        sb.appendLine("### TRACK METADATA")
        sb.appendLine("- Release Title: $releaseTitle")
        sb.appendLine("- ISRC Identifier: $isrc")
        sb.appendLine("- Delivery Format: ${sampleRateHz / 1000} kHz / $bitDepth-bit Linear PCM")
        sb.appendLine("- Integrated Loudness: ${String.format(Locale.US, "%.1f", integratedLufs)} LUFS")
        sb.appendLine("- Overall QC Verdict: **$status** ($passedCount / ${checks.size} Checks Passed)")
        sb.appendLine()
        sb.appendLine("### QUALITY AUDIT BREAKDOWN")
        checks.forEach { c ->
            val symbol = if (c.passed) "[PASS]" else "[FAIL]"
            sb.appendLine("$symbol **${c.title}** (${c.severity})")
            sb.appendLine("  Measured: ${c.measuredValue} | Threshold: ${c.targetThreshold}")
            sb.appendLine("  ${c.diagnosis}")
            sb.appendLine()
        }
        sb.appendLine("---")
        sb.appendLine("*Certified by Garcia Sounds Automated Mastering Gate*")

        return MasterQcCertificate(
            releaseTitle = releaseTitle,
            isrc = isrc,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            overallPassed = overallPassed,
            passedCount = passedCount,
            totalCount = checks.size,
            certificationStatus = status,
            checks = checks,
            formattedReport = sb.toString(),
            verificationHash = "0x$hash",
            auditTimestamp = nowStr
        )
    }
}
