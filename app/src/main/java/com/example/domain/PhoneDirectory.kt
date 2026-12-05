package com.example.domain

data class AnikaExtension(
    val extNumber: String,
    val department: String,
    val leadContact: String,
    val dialNumber: String,
    val roleSummary: String,
    val availability: String
)

object PhoneDirectory {
    const val SWITCHBOARD_MAIN_NUMBER = "+12535550199"
    const val STUDIO_LINE_NUMBER = "+12535550144"

    val extensions: List<AnikaExtension> = listOf(
        AnikaExtension(
            extNumber = "100",
            department = "Executive Switchboard",
            leadContact = "Leonard G. Garcia",
            dialNumber = "+12535550100",
            roleSummary = "Principal Executive · Garcia Holdings LLC (Elk Plain, WA)",
            availability = "DIRECT DESK"
        ),
        AnikaExtension(
            extNumber = "201",
            department = "Anika AI Receptionist",
            leadContact = "Gemini 3.8 Operator",
            dialNumber = "+12535550201",
            roleSummary = "24/7 Automated Call Screening, Script Drafting & Extension Routing",
            availability = "AI ACTIVE"
        ),
        AnikaExtension(
            extNumber = "301",
            department = "Studio & Suno A&R Desk",
            leadContact = "Sara / Anika / Muse",
            dialNumber = "+12535550301",
            roleSummary = "44-Track Suno Catalog, Mastering (432/528 Hz) & Video Production",
            availability = "STUDIO LINE"
        ),
        AnikaExtension(
            extNumber = "401",
            department = "Base L2 Treasury Desk",
            leadContact = "Settlement Coordinator",
            dialNumber = "+12535550401",
            roleSummary = "Chain 8453 Collateral Locks, Splits & TxHash Receipt Audits",
            availability = "CHAIN LINKED"
        ),
        AnikaExtension(
            extNumber = "501",
            department = "Partner Compliance Desk",
            leadContact = "Dossier & Rights Office",
            dialNumber = "+12535550501",
            roleSummary = "ISRC/UPC Licensing & Corporate Partnership Documentation",
            availability = "PARTNER DESK"
        )
    )
}
