package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LegalContractType(
    val title: String,
    val costCenter: String,
    val summary: String
) {
    MUTUAL_NDA(
        title = "Mutual Non-Disclosure Agreement (MNDA)",
        costCenter = "LEGAL_IP_OPS",
        summary = "Washington State bilateral trade secret and proprietary asset confidentiality agreement under RCW 19.108."
    ),
    MASTER_SYNC_LICENSE(
        title = "Master Audio Sync Licensing Agreement",
        costCenter = "GARCIA_SOUNDS",
        summary = "Commercial synchronization license granting broadcast, streaming, and game media placement rights for Garcia Sounds masters."
    ),
    PRODUCER_WORK_FOR_HIRE(
        title = "Music Producer Work-For-Hire & Master Assignment",
        costCenter = "GARCIA_SOUNDS",
        summary = "Full sound recording copyright assignment with delivery specifications, warranties, and producer royalty points."
    ),
    SONGWRITER_SPLIT_SHEET(
        title = "Songwriter & Publishing Split Sheet",
        costCenter = "LEGAL_IP_OPS",
        summary = "Standard split agreement formalizing composition (music) vs lyrical shares with PRO registration details."
    )
}

data class GeneratedContract(
    val contractType: LegalContractType,
    val contractReferenceCode: String,
    val effectiveDate: String,
    val partyA: String,
    val partyB: String,
    val projectTitle: String,
    val financialConsiderationUsd: Double,
    val royaltyRatePct: Double,
    val governingJurisdiction: String,
    val fullContractText: String
)

object LegalContractEngine {

    const val DEFAULT_PARTY_A = "Anika Incorporated & Garcia Holdings LLC"
    const val DEFAULT_REPRESENTATIVE_A = "Leonard G. Garcia, Principal Executive"
    const val DEFAULT_JURISDICTION = "State of Washington (Pierce County)"

    fun generateReferenceCode(type: LegalContractType): String {
        val year = SimpleDateFormat("yyyy", Locale.US).format(Date())
        val randomHex = (1000..9999).random().toString(16).uppercase(Locale.US)
        val prefix = when (type) {
            LegalContractType.MUTUAL_NDA -> "NDA"
            LegalContractType.MASTER_SYNC_LICENSE -> "SYNC"
            LegalContractType.PRODUCER_WORK_FOR_HIRE -> "PROD"
            LegalContractType.SONGWRITER_SPLIT_SHEET -> "SPLIT"
        }
        return "AGMT-ANIKA-$prefix-$year-$randomHex"
    }

    fun buildContract(
        contractType: LegalContractType,
        partyBName: String,
        partyBEntity: String,
        projectTitle: String,
        considerationUsd: Double = 0.0,
        royaltyPct: Double = 0.0,
        territory: String = "Worldwide (All Media)",
        termYears: Int = 3
    ): GeneratedContract {
        val dateFormat = SimpleDateFormat("MMMM dd, yyyy", Locale.US)
        val effectiveDateStr = dateFormat.format(Date())
        val refCode = generateReferenceCode(contractType)
        val partyBFull = if (partyBEntity.isNotBlank()) "$partyBName ($partyBEntity)" else partyBName

        val text = when (contractType) {
            LegalContractType.MUTUAL_NDA -> generateMutualNdaText(
                refCode = refCode,
                effectiveDate = effectiveDateStr,
                partyA = DEFAULT_PARTY_A,
                partyB = partyBFull,
                projectTitle = projectTitle,
                termYears = termYears
            )
            LegalContractType.MASTER_SYNC_LICENSE -> generateMasterSyncLicenseText(
                refCode = refCode,
                effectiveDate = effectiveDateStr,
                licensor = DEFAULT_PARTY_A,
                licensee = partyBFull,
                workTitle = projectTitle,
                licenseFeeUsd = considerationUsd,
                territory = territory
            )
            LegalContractType.PRODUCER_WORK_FOR_HIRE -> generateProducerWorkForHireText(
                refCode = refCode,
                effectiveDate = effectiveDateStr,
                company = DEFAULT_PARTY_A,
                producer = partyBFull,
                trackTitle = projectTitle,
                feeUsd = considerationUsd,
                pointsPct = royaltyPct
            )
            LegalContractType.SONGWRITER_SPLIT_SHEET -> generateSongwriterSplitText(
                refCode = refCode,
                effectiveDate = effectiveDateStr,
                primaryWriter = DEFAULT_REPRESENTATIVE_A,
                collaborator = partyBFull,
                songTitle = projectTitle,
                collaboratorSplitPct = royaltyPct.coerceIn(1.0, 99.0)
            )
        }

        return GeneratedContract(
            contractType = contractType,
            contractReferenceCode = refCode,
            effectiveDate = effectiveDateStr,
            partyA = DEFAULT_PARTY_A,
            partyB = partyBFull,
            projectTitle = projectTitle,
            financialConsiderationUsd = considerationUsd,
            royaltyRatePct = royaltyPct,
            governingJurisdiction = DEFAULT_JURISDICTION,
            fullContractText = text
        )
    }

    private fun generateMutualNdaText(
        refCode: String,
        effectiveDate: String,
        partyA: String,
        partyB: String,
        projectTitle: String,
        termYears: Int
    ): String {
        return """
MUTUAL NON-DISCLOSURE & PROPRIETARY INFORMATION AGREEMENT
Document Reference: $refCode
Effective Date: $effectiveDate

This Mutual Non-Disclosure Agreement ("Agreement") is entered into by and between:

PARTIES:
1. $partyA, having its principal executive operations in Elk Plain, Washington ("Anika / Disclosing Party").
2. $partyB ("Collaborator / Counterparty").

RECITALS:
The Parties intend to explore and engage in mutual business discussions, technical collaboration, and proprietary evaluation regarding:
Project: "$projectTitle" (including Garcia Sounds audio engineering models, Base L2 blockchain contracts, IP-Liquidator asset valuation, and corporate finance architectures).

In connection with this Project, each Party may disclose to the other confidential and proprietary technical, creative, financial, and strategic information.

AGREEMENT:

1. DEFINITION OF CONFIDENTIAL INFORMATION:
"Confidential Information" encompasses all non-public information disclosed by either Party to the other, whether orally, in writing, electronically, or through inspection of tangible objects, including but not limited to: source code, audio master stems, DSP algorithms, smart contract bytecode, GSMC2 specifications, financial ledgers, balance sheets, client identities, and business strategies.

2. OBLIGATIONS OF RECEIVING PARTY:
The Receiving Party agrees to:
(a) Protect and preserve the Confidential Information using no less than a reasonable degree of care;
(b) Restrict disclosure solely to directors, officers, employees, and authorized legal/financial advisors who have a strict need-to-know;
(c) Refrain from reverse engineering, decompiling, disassembling, or copying any software, audio master, or data provided hereunder.

3. EXCLUSIONS:
Confidential Information does not include information that:
(a) Was already known to the Receiving Party without obligation of confidentiality prior to disclosure;
(b) Is or becomes publicly known through no act or omission of the Receiving Party;
(c) Is independently developed without reference to or reliance upon the Disclosing Party's Confidential Information.

4. TERM & SURVIVAL:
This Agreement shall remain in effect for a period of $termYears ($termYears) years from the Effective Date. Trade secrets covered under the Washington Uniform Trade Secrets Act (RCW 19.108) shall survive indefinitely until no longer qualifying as a trade secret under applicable law.

5. GOVERNING LAW & VENUE:
This Agreement shall be governed by and construed in accordance with the laws of the State of Washington, without giving effect to conflicts of law principles. Exclusive jurisdiction and venue for any legal proceeding shall lie in the state or federal courts located in Pierce County, Washington.

IN WITNESS WHEREOF, the Parties have executed this Agreement as of the Effective Date.

PARTY A:
$partyA
Signature: ___________________________________
By: $DEFAULT_REPRESENTATIVE_A
Date: $effectiveDate

PARTY B:
$partyB
Signature: ___________________________________
Date: $effectiveDate
        """.trimIndent()
    }

    private fun generateMasterSyncLicenseText(
        refCode: String,
        effectiveDate: String,
        licensor: String,
        licensee: String,
        workTitle: String,
        licenseFeeUsd: Double,
        territory: String
    ): String {
        val feeFormatted = String.format(Locale.US, "$%,.2f USD", licenseFeeUsd)
        return """
MASTER RECORDING SYNCHRONIZATION LICENSE AGREEMENT
Document Reference: $refCode
Effective Date: $effectiveDate

LICENSOR: $licensor ("Garcia Sounds / Licensor")
LICENSEE: $licensee ("Licensee")
LICENSED COMPOSITION & MASTER: "$workTitle"
SYNCHRONIZATION FEE: $feeFormatted

1. GRANT OF LICENSE:
In consideration of timely payment of the Synchronization Fee ($feeFormatted), Licensor hereby grants to Licensee the non-exclusive, irrevocable right and license to synchronize, record, and utilize the sound recording "$workTitle" in timed relation with Licensee's designated audio-visual production.

2. TERRITORY & MEDIA RIGHTS:
- Territory: $territory
- Permitted Media: Television broadcast, streaming video on demand (SVOD/AVOD), theatrical exhibitions, interactive digital games, and digital trailers.
- Term: In Perpetuity throughout the Territory.

3. CUE SHEET OBLIGATIONS:
Licensee shall accurately list the licensed Master Recording on all cue sheets filed with performing rights organizations (e.g., ASCAP, BMI, SESAC, PRS) naming Garcia Sounds / Anika Inc as the master copyright holder and publishing administrator.

4. REPRESENTATIONS & WARRANTIES:
Licensor warrants and represents that it is the sole and exclusive owner of the Master Recording and possesses full authority to grant this license without third-party encumbrances.

5. GOVERNING LAW:
This Agreement is governed by the laws of the State of Washington.

AGREED & ACCEPTED:

LICENSOR:
$licensor
Signature: ___________________________________
Date: $effectiveDate

LICENSEE:
$licensee
Signature: ___________________________________
Date: $effectiveDate
        """.trimIndent()
    }

    private fun generateProducerWorkForHireText(
        refCode: String,
        effectiveDate: String,
        company: String,
        producer: String,
        trackTitle: String,
        feeUsd: Double,
        pointsPct: Double
    ): String {
        val feeFormatted = String.format(Locale.US, "$%,.2f USD", feeUsd)
        val pointsFormatted = String.format(Locale.US, "%.1f%%", pointsPct)
        return """
MUSIC PRODUCER WORK-FOR-HIRE & MASTER ASSIGNMENT AGREEMENT
Document Reference: $refCode
Effective Date: $effectiveDate

HIRING COMPANY: $company ("Company")
PRODUCER: $producer ("Producer")
RECORDING: "$trackTitle"
PRODUCTION ADVANCE: $feeFormatted
PRODUCER BACKEND POINTS: $pointsFormatted of Net Master Revenue

1. WORK-FOR-HIRE & ASSIGNMENT:
Producer acknowledges that all services rendered, arrangements, recordings, and musical contributions in connection with "$trackTitle" are specially ordered and commissioned by Company as a "work-made-for-hire" under the United States Copyright Act (17 U.S.C. § 101). If any portion is deemed not to constitute a work-made-for-hire, Producer irrevocably assigns all right, title, and copyright in perpetuity to Company.

2. PRODUCTION COMPENSATION:
Company shall pay Producer the Production Advance of $feeFormatted upon complete delivery of all audio master assets, including 24-bit 48kHz uncompressed PCM WAV multitrack stems, dry vocal recordings, instrumental, and final stereo mixdown.
Producer shall additionally receive a backend royalty of $pointsFormatted calculated on Net Master Revenue collected by Company.

3. SAMPLES & ORIGINALITY WARRANTY:
Producer expressly warrants that the musical compositions and recordings delivered are 100% original, or contain samples that have been fully licensed and cleared in writing at Producer's sole expense. Producer agrees to indemnify and hold harmless Company from any third-party copyright claims.

4. JURISDICTION:
State of Washington (Pierce County).

EXECUTED:

COMPANY: $company
Signature: ___________________________________

PRODUCER: $producer
Signature: ___________________________________
        """.trimIndent()
    }

    private fun generateSongwriterSplitText(
        refCode: String,
        effectiveDate: String,
        primaryWriter: String,
        collaborator: String,
        songTitle: String,
        collaboratorSplitPct: Double
    ): String {
        val primarySplitPct = 100.0 - collaboratorSplitPct
        return """
SONGWRITER & PUBLISHING SPLIT SHEET AGREEMENT
Document Reference: $refCode
Effective Date: $effectiveDate

SONG TITLE: "$songTitle"
PUBLISHING ADMINISTRATOR: Garcia Holdings LLC / Anika Inc Publishing

WRITER A:
Name: $primaryWriter
Share of Composition & Lyrics: ${String.format(Locale.US, "%.1f%%", primarySplitPct)}
PRO Affiliation: BMI / SoundExchange
Publishing Entity: Garcia Sounds Publishing (100% Admin)

WRITER B:
Name: $collaborator
Share of Composition & Lyrics: ${String.format(Locale.US, "%.1f%%", collaboratorSplitPct)}
PRO Affiliation: ASCAP / BMI / SESAC
Publishing Entity: Self-Published / Co-Publishing

1. SPLIT ACKNOWLEDGEMENT:
The undersigned co-writers hereby certify and agree that the percentages set forth above represent their total, undivided shares in the musical composition, music, and lyrics of the song "$songTitle".

2. MECHANICAL & SYNCHRONIZATION ROYALTIES:
All mechanical royalties, public performance royalties, synchronization licensing proceeds, and digital streaming shares shall be distributed strictly in accordance with these agreed percentage shares.

3. ADMINISTRATION:
Each Party authorizes Garcia Holdings LLC / Anika Inc to register this split sheet with all relevant Performing Rights Organizations (PROs), SoundExchange, and the Mechanical Licensing Collective (MLC).

AGREED TO AND SIGNED:

WRITER A: $primaryWriter
Signature: ___________________________________ Date: $effectiveDate

WRITER B: $collaborator
Signature: ___________________________________ Date: $effectiveDate
        """.trimIndent()
    }
}
