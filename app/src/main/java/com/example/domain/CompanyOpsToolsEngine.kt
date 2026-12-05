package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale
import kotlin.math.roundToLong

// ==================== 1. GARCIA SOUNDS ISRC / GS1 BARCODE / RELEASE KIT ====================

data class IsrcValidationResult(
    val compactCode: String,
    val formattedCode: String,
    val countryCode: String,
    val registrantCode: String,
    val yearTwoDigit: String,
    val designationNumber: String,
    val isValid: Boolean,
    val detail: String
)

data class Gs1BarcodeResult(
    val rawDigits: String,
    val formatLabel: String,
    val payloadDigits: String,
    val checkDigit: Int,
    val completeBarcode: String,
    val isValid: Boolean,
    val detail: String
)

data class ReleaseReadinessSummary(
    val trackTitle: String,
    val artistName: String,
    val isrcFormatted: String,
    val upcOrEan: String,
    val completedGates: Int,
    val totalGates: Int,
    val readinessPct: Int,
    val pendingBlockers: List<String>,
    val isDistributionReady: Boolean,
    val manifestJson: String
)

// ==================== 2. ANIKA SYNC-LICENSING & DEAL QUOTE BUILDER ====================

enum class SyncUsageTier(
    val label: String,
    val baseAllInUsd: Double
) {
    INDIE_APP("Indie App / Utility", 750.0),
    CREATOR_SOCIAL("Commercial Social Campaign", 1_200.0),
    GAME_SOUNDTRACK("Game / Interactive Soundtrack", 3_500.0),
    BROADCAST_SPOT("Regional / National Broadcast Ad", 8_500.0),
    FILM_TRAILER("Film / Streaming Trailer", 15_000.0),
    ENTERPRISE_SAAS("Enterprise SaaS / SDK Audio Pack", 12_000.0)
}

enum class SyncTerritory(
    val label: String,
    val multiplier: Double
) {
    US_CANADA("US & Canada (1.0x)", 1.0),
    GLOBAL_DIGITAL("Global Digital Streaming (1.35x)", 1.35),
    WORLDWIDE_ALL_MEDIA("Worldwide All Media (1.75x)", 1.75)
}

enum class SyncTermDuration(
    val label: String,
    val multiplier: Double
) {
    MONTHS_6("6 Months (0.65x)", 0.65),
    YEAR_1("1 Year (1.0x)", 1.0),
    YEARS_3("3 Years (1.6x)", 1.6),
    PERPETUAL("Perpetual Buyout (2.4x)", 2.4)
}

enum class SyncExclusivity(
    val label: String,
    val multiplier: Double
) {
    NON_EXCLUSIVE("Non-Exclusive (1.0x)", 1.0),
    CATEGORY_EXCLUSIVE("Category Exclusive (1.5x)", 1.5),
    FULL_EXCLUSIVE("Full Exclusive Lock (2.5x)", 2.5)
}

data class SyncLicenseQuote(
    val licenseeName: String,
    val productionTitle: String,
    val trackOrIpTitle: String,
    val usageTier: SyncUsageTier,
    val territory: SyncTerritory,
    val term: SyncTermDuration,
    val exclusivity: SyncExclusivity,
    val controlledSharePct: Double,
    val masterFeeUsd: Double,
    val publishingFeeUsd: Double,
    val grossAllInUsd: Double,
    val payableAllInUsd: Double,
    val leonardShareUsd: Double,
    val anikaShareUsd: Double,
    val platformReserveUsd: Double,
    val dealMemoText: String
)

// ==================== 3. SLA ERROR BUDGET & INCIDENT RUNBOOK ====================

enum class IncidentSeverity(val code: String, val label: String, val responseTarget: String) {
    SEV1("SEV-1", "Critical Service Impact", "15 min"),
    SEV2("SEV-2", "Degraded Feature / RPC Timeout", "60 min"),
    SEV3("SEV-3", "Advisory / Minor Defect", "Next Business Day")
}

data class SlaErrorBudgetReport(
    val targetAvailabilityPct: Double,
    val windowDays: Int,
    val totalMinutesInWindow: Long,
    val allowedDowntimeMinutes: Double,
    val allowedDowntimeSeconds: Long,
    val totalRequestsObserved: Int,
    val failedRequestsObserved: Int,
    val observedAvailabilityPct: Double,
    val withinBudget: Boolean
)

object CompanyOpsToolsEngine {

    private val moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val ISRC_COMPACT_REGEX = Regex("^[A-Z]{2}[A-Z0-9]{3}[0-9]{7}$")

    fun validateIsrc(rawInput: String): IsrcValidationResult {
        val compact = rawInput.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        if (!ISRC_COMPACT_REGEX.matches(compact)) {
            return IsrcValidationResult(
                compactCode = compact,
                formattedCode = compact,
                countryCode = compact.take(2),
                registrantCode = compact.drop(2).take(3),
                yearTwoDigit = compact.drop(5).take(2),
                designationNumber = compact.drop(7).take(5),
                isValid = false,
                detail = "ISRC must match ISO 3901 (2 country letters + 3 alphanumeric registrant + 2 year digits + 5 track digits, e.g. US-ANK-26-00001)."
            )
        }
        val cc = compact.substring(0, 2)
        val reg = compact.substring(2, 5)
        val yy = compact.substring(5, 7)
        val des = compact.substring(7, 12)
        val formatted = "$cc-$reg-$yy-$des"
        return IsrcValidationResult(
            compactCode = compact,
            formattedCode = formatted,
            countryCode = cc,
            registrantCode = reg,
            yearTwoDigit = yy,
            designationNumber = des,
            isValid = true,
            detail = "Valid ISO 3901 ISRC ($formatted)."
        )
    }

    fun generateIsrc(
        countryCode: String = "US",
        registrantCode: String = "ANK",
        yearTwoDigit: String = "26",
        designationSequence: Int = 1
    ): Result<IsrcValidationResult> = runCatching {
        val cc = countryCode.uppercase(Locale.US).filter { it in 'A'..'Z' }
        val reg = registrantCode.uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }
        val yy = yearTwoDigit.filter { it in '0'..'9' }
        require(cc.length == 2) { "Country code must be 2 letters (e.g. US)." }
        require(reg.length == 3) { "Registrant code must be 3 alphanumeric characters (e.g. ANK)." }
        require(yy.length == 2) { "Year must be 2 digits (e.g. 26)." }
        require(designationSequence in 1..99_999) { "Sequence number must be between 1 and 99,999." }

        val des = String.format(Locale.US, "%05d", designationSequence)
        validateIsrc("$cc-$reg-$yy-$des")
    }

    fun computeGs1CheckDigit(payloadDigitsRaw: String): Result<Gs1BarcodeResult> = runCatching {
        val digits = payloadDigitsRaw.filter { it.isDigit() }
        require(digits.length == 11 || digits.length == 12) {
            "Enter 11 digits for UPC-A or 12 digits for EAN-13 (received ${digits.length})."
        }
        val check = calculateGs1Mod10(digits)
        val complete = "$digits$check"
        val formatLabel = if (digits.length == 11) "UPC-A (12-digit)" else "EAN-13 (13-digit)"
        Gs1BarcodeResult(
            rawDigits = digits,
            formatLabel = formatLabel,
            payloadDigits = digits,
            checkDigit = check,
            completeBarcode = complete,
            isValid = true,
            detail = "Calculated GS1 Mod-10 check digit '$check' -> $complete."
        )
    }

    fun verifyGs1Barcode(fullBarcodeRaw: String): Result<Gs1BarcodeResult> = runCatching {
        val digits = fullBarcodeRaw.filter { it.isDigit() }
        require(digits.length == 12 || digits.length == 13) {
            "Enter a 12-digit UPC-A or 13-digit EAN-13 barcode (received ${digits.length} digits)."
        }
        val payload = digits.dropLast(1)
        val actualCheck = digits.last().digitToInt()
        val expectedCheck = calculateGs1Mod10(payload)
        val formatLabel = if (digits.length == 12) "UPC-A (12-digit)" else "EAN-13 (13-digit)"
        val valid = actualCheck == expectedCheck
        Gs1BarcodeResult(
            rawDigits = digits,
            formatLabel = formatLabel,
            payloadDigits = payload,
            checkDigit = expectedCheck,
            completeBarcode = digits,
            isValid = valid,
            detail = if (valid) {
                "Valid $formatLabel barcode (check digit $actualCheck verified)."
            } else {
                "Invalid $formatLabel check digit: found $actualCheck, expected $expectedCheck."
            }
        )
    }

    private fun calculateGs1Mod10(payloadDigits: String): Int {
        var sum = 0
        for (i in payloadDigits.indices) {
            val digitFromRight = payloadDigits[payloadDigits.length - 1 - i].digitToInt()
            val weight = if (i % 2 == 0) 3 else 1
            sum += digitFromRight * weight
        }
        return (10 - (sum % 10)) % 10
    }

    fun evaluateReleaseReadiness(
        trackTitle: String,
        artistName: String,
        isrcInput: String,
        upcOrEanInput: String,
        audioMasterVerified: Boolean,
        splitSheetAgreed: Boolean,
        coverArtReady: Boolean,
        explicitTagReviewed: Boolean,
        sampleRateHz: Int = 48_000,
        channels: Int = 2
    ): ReleaseReadinessSummary {
        val isrcRes = validateIsrc(isrcInput)
        val barcodeRes = verifyGs1Barcode(upcOrEanInput).getOrNull()
        val barcodeOk = barcodeRes?.isValid == true

        val gates = listOf(
            "PCM WAV Master >= 44.1 kHz inspected" to audioMasterVerified,
            "Valid ISO 3901 ISRC" to isrcRes.isValid,
            "Valid GS1 UPC-A / EAN-13 barcode" to barcodeOk,
            "Anika / Garcia Sounds split sheet agreed" to splitSheetAgreed,
            "3000x3000px RGB cover artwork prepared" to coverArtReady,
            "Explicit / Clean advisory metadata reviewed" to explicitTagReviewed
        )
        val completed = gates.count { it.second }
        val blockers = gates.filterNot { it.second }.map { it.first }
        val pct = (completed * 100) / gates.size

        val manifestPayload = mapOf(
            "schema" to "anika-garcia-ddex-release-v1",
            "label" to "Garcia Sounds",
            "distributor" to AnikaConstants.DISTRIBUTOR,
            "parentEntity" to AnikaConstants.ORG_NAME,
            "trackTitle" to trackTitle.ifBlank { "Untitled Garcia Sounds Master" },
            "primaryArtist" to artistName.ifBlank { "Leonard G. Garcia" },
            "isrc" to if (isrcRes.isValid) isrcRes.formattedCode else isrcInput.trim(),
            "upcOrEan" to (barcodeRes?.completeBarcode ?: upcOrEanInput.trim()),
            "audioFormat" to mapOf(
                "encoding" to "PCM16_WAV",
                "sampleRateHz" to sampleRateHz,
                "channels" to channels
            ),
            "readinessPct" to pct,
            "isDistributionReady" to blockers.isEmpty(),
            "pendingBlockers" to blockers
        )
        val manifestJson = moshi.adapter(Map::class.java).indent("  ").toJson(manifestPayload)

        return ReleaseReadinessSummary(
            trackTitle = trackTitle.ifBlank { "Untitled Garcia Sounds Master" },
            artistName = artistName.ifBlank { "Leonard G. Garcia" },
            isrcFormatted = if (isrcRes.isValid) isrcRes.formattedCode else isrcInput.trim(),
            upcOrEan = barcodeRes?.completeBarcode ?: upcOrEanInput.trim(),
            completedGates = completed,
            totalGates = gates.size,
            readinessPct = pct,
            pendingBlockers = blockers,
            isDistributionReady = blockers.isEmpty(),
            manifestJson = manifestJson
        )
    }

    fun calculateSyncLicenseQuote(
        licenseeName: String,
        productionTitle: String,
        trackOrIpTitle: String,
        usageTier: SyncUsageTier,
        territory: SyncTerritory,
        term: SyncTermDuration,
        exclusivity: SyncExclusivity,
        controlledSharePct: Double = 100.0,
        splitTier: SplitTier = SplitAgreementEngine.TIER_GOOGLE_NEXUS
    ): Result<SyncLicenseQuote> = runCatching {
        val cleanLicensee = licenseeName.trim().ifBlank { "Prospective Licensee" }
        val cleanProduction = productionTitle.trim().ifBlank { "Commercial Production" }
        val cleanTrack = trackOrIpTitle.trim().ifBlank { "Garcia Sounds Master" }
        require(controlledSharePct in 1.0..100.0) { "Controlled share % must be between 1% and 100%." }

        val grossAllIn = usageTier.baseAllInUsd * territory.multiplier * term.multiplier * exclusivity.multiplier
        val payableAllIn = grossAllIn * (controlledSharePct / 100.0)
        val masterFee = payableAllIn * 0.50
        val publishingFee = payableAllIn * 0.50

        val leonardShare = payableAllIn * (splitTier.leonardPct / 100.0)
        val anikaShare = payableAllIn * (splitTier.anikaPct / 100.0)
        val reserveShare = payableAllIn * (splitTier.googlePlatformPct / 100.0)

        val memo = buildString {
            appendLine("=== ANIKA INC / GARCIA SOUNDS — SYNC LICENSE QUOTE MEMO ===")
            appendLine("Issuer: ${AnikaConstants.ORG_NAME} · Garcia Sounds (${AnikaConstants.ORG_LOCATION})")
            appendLine("Licensee: $cleanLicensee")
            appendLine("Production: $cleanProduction")
            appendLine("Work / IP Asset: $cleanTrack")
            appendLine("Scope: ${usageTier.label} · ${territory.label} · ${term.label} · ${exclusivity.label}")
            appendLine("Controlled Share (One-Stop M+P): ${String.format(Locale.US, "%.0f", controlledSharePct)}%")
            appendLine("Master Fee (50%): $${formatCurrency(masterFee)}")
            appendLine("Publishing Fee (50%): $${formatCurrency(publishingFee)}")
            appendLine("Total Quoted License Fee: $${formatCurrency(payableAllIn)}")
            appendLine("--- Internal Settlement Allocation (${splitTier.shortLabel}) ---")
            appendLine("Leonard G. Garcia (${splitTier.leonardPct.toInt()}%): $${formatCurrency(leonardShare)}")
            appendLine("Anika Incorporated (${splitTier.anikaPct.toInt()}%): $${formatCurrency(anikaShare)}")
            appendLine("Cloud/Infra Reserve (${splitTier.googlePlatformPct.toInt()}%): $${formatCurrency(reserveShare)}")
            append("NON-BINDING COMMERCIAL QUOTE · Subject to signed Master & Sync License Agreement.")
        }

        SyncLicenseQuote(
            licenseeName = cleanLicensee,
            productionTitle = cleanProduction,
            trackOrIpTitle = cleanTrack,
            usageTier = usageTier,
            territory = territory,
            term = term,
            exclusivity = exclusivity,
            controlledSharePct = controlledSharePct,
            masterFeeUsd = masterFee,
            publishingFeeUsd = publishingFee,
            grossAllInUsd = grossAllIn,
            payableAllInUsd = payableAllIn,
            leonardShareUsd = leonardShare,
            anikaShareUsd = anikaShare,
            platformReserveUsd = reserveShare,
            dealMemoText = memo
        )
    }

    fun calculateSlaErrorBudget(
        targetAvailabilityPct: Double,
        windowDays: Int = 30,
        totalRequestsObserved: Int = 0,
        failedRequestsObserved: Int = 0
    ): Result<SlaErrorBudgetReport> = runCatching {
        require(targetAvailabilityPct > 90.0 && targetAvailabilityPct < 100.0) {
            "SLA target must be between 90.0% and 99.999%."
        }
        require(windowDays in 1..365) { "Window days must be between 1 and 365." }
        val safeTotal = totalRequestsObserved.coerceAtLeast(0)
        val safeFailed = failedRequestsObserved.coerceIn(0, safeTotal)

        val totalMinutes = windowDays.toLong() * 24L * 60L
        val downtimeFraction = (100.0 - targetAvailabilityPct) / 100.0
        val allowedMinutes = totalMinutes.toDouble() * downtimeFraction
        val allowedSeconds = (allowedMinutes * 60.0).roundToLong()

        val observedAvailability = if (safeTotal == 0) {
            100.0
        } else {
            ((safeTotal - safeFailed).toDouble() / safeTotal.toDouble()) * 100.0
        }
        val withinBudget = observedAvailability >= targetAvailabilityPct

        SlaErrorBudgetReport(
            targetAvailabilityPct = targetAvailabilityPct,
            windowDays = windowDays,
            totalMinutesInWindow = totalMinutes,
            allowedDowntimeMinutes = allowedMinutes,
            allowedDowntimeSeconds = allowedSeconds,
            totalRequestsObserved = safeTotal,
            failedRequestsObserved = safeFailed,
            observedAvailabilityPct = observedAvailability,
            withinBudget = withinBudget
        )
    }

    fun buildIncidentPostmortemMarkdown(
        severity: IncidentSeverity,
        subsystem: String,
        summary: String,
        rootCause: String,
        mitigationSteps: String,
        activeNetwork: BaseNetworkEnvironment,
        rpcLatencyMs: Long?,
        rpcFailures: Int,
        isFirebaseSignedIn: Boolean,
        appCheckReady: Boolean
    ): String {
        val cleanSub = subsystem.trim().ifBlank { "Cloud / RPC Subsystem" }
        val cleanSummary = summary.trim().ifBlank { "Operational anomaly observed during studio diagnostics." }
        val cleanRoot = rootCause.trim().ifBlank { "Under engineering investigation." }
        val cleanMitigation = mitigationSteps.trim().ifBlank { "1. Verify endpoint health.\n2. Confirm App Check & Auth state." }

        return buildString {
            appendLine("# ANIKA INC — Incident & Escalation Report (${severity.code})")
            appendLine("- **Severity:** ${severity.code} (${severity.label}) · Target Response: ${severity.responseTarget}")
            appendLine("- **Subsystem:** $cleanSub")
            appendLine("- **Target Device:** ${AiStudioEngine.hardwareProfile.deviceModel} (Android 16 / SDK 36)")
            appendLine("- **Environment:** ${activeNetwork.networkName} (Chain ${activeNetwork.chainId}) · RPC Latency: ${rpcLatencyMs?.let { "${it}ms" } ?: "N/A"} · Observed Failures: $rpcFailures")
            appendLine("- **Auth & Security:** Firebase Auth=${if (isFirebaseSignedIn) "Authenticated" else "Signed Out"} · App Check=${if (appCheckReady) "Ready" else "Pending"}")
            appendLine()
            appendLine("## Summary")
            appendLine(cleanSummary)
            appendLine()
            appendLine("## Root Cause")
            appendLine(cleanRoot)
            appendLine()
            appendLine("## Mitigation & Next Actions")
            appendLine(cleanMitigation)
        }
    }

    private fun formatCurrency(value: Double): String = String.format(Locale.US, "%,.2f", value)
}
