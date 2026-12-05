package com.example.domain

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class FacebookPostTone(val label: String) {
    VIRAL("Viral & Engaging Announcement"),
    INVESTOR("Institutional Investor Pitch"),
    MUSIC("Garcia Sounds Music Drop"),
    WEB3("Base L2 Web3 Drop"),
    GOOGLE("Google Cloud & AI Integration")
}

data class FacebookPostDraft(
    val title: String,
    val content: String,
    val hashtags: List<String>,
    val tone: FacebookPostTone
)

object FacebookPostEngine {

    private val geminiModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    suspend fun generateFacebookPost(
        assetTitle: String,
        category: String,
        valuationUsd: Double,
        tokenSymbol: String,
        tone: FacebookPostTone
    ): FacebookPostDraft = withContext(Dispatchers.IO) {
        val prompt = buildString {
            append("Write a professional, high-converting Facebook post for Anika Inc. and Garcia Sounds regarding the following tokenized asset:\n")
            append("- Asset Title: $assetTitle\n")
            append("- Category: $category\n")
            append("- Valuation: \$${String.format(Locale.US, "%,.2f", valuationUsd)}\n")
            append("- Token Symbol: $tokenSymbol\n")
            append("- Tone/Style: ${tone.label}\n\n")
            append("Requirements for the Facebook post:\n")
            append("1. Catchy hook with relevant emojis.\n")
            append("2. Highlighting sovereign asset backing, Base Mainnet (Chain 8453), and Google Cloud / AI integration.\n")
            append("3. Professional CTA (Call to Action) inviting investors and partners to review the Sovereign Partner Submission Dossier.\n")
            append("4. Include 5-7 relevant hashtags at the bottom (#AnikaInc #GarciaSounds #BaseMainnet #Web3 #AIStudio etc.).\n")
        }

        try {
            val response = geminiModel.generateContent(prompt)
            val text = response.text
            if (!text.isNullOrBlank()) {
                val hashtags = text.split("\\s+".toRegex()).filter { it.startsWith("#") }
                FacebookPostDraft(
                    title = "$assetTitle ($tokenSymbol)",
                    content = text,
                    hashtags = if (hashtags.isNotEmpty()) hashtags else listOf("#AnikaInc", "#GarciaSounds", "#BaseMainnet", "#Web3", "#AIStudio"),
                    tone = tone
                )
            } else {
                buildFallbackPost(assetTitle, category, valuationUsd, tokenSymbol, tone)
            }
        } catch (e: Exception) {
            buildFallbackPost(assetTitle, category, valuationUsd, tokenSymbol, tone)
        }
    }

    private fun buildFallbackPost(
        assetTitle: String,
        category: String,
        valuationUsd: Double,
        tokenSymbol: String,
        tone: FacebookPostTone
    ): FacebookPostDraft {
        val valStr = "\$" + String.format(Locale.US, "%,.2f", valuationUsd)
        val content = when (tone) {
            FacebookPostTone.VIRAL -> "🚀 Big Announcement from Anika Inc. & Garcia Sounds! We are thrilled to showcase our tokenized $category asset: *$assetTitle* ($tokenSymbol) valued at $valStr! Anchored on Base Mainnet (Chain 8453) with Google Cloud sovereign security. Check out the partner dossier today! 🔥📈"
            FacebookPostTone.INVESTOR -> "💼 Institutional Asset Capitalization Update: *$assetTitle* ($tokenSymbol) is officially cataloged at $valStr under strict sovereign oversight. Powered by Anika Inc., Garcia Sounds, and Google Cloud AI infrastructure. Read the full partner submission dossier for details."
            FacebookPostTone.MUSIC -> "🎶 Fresh Garcia Sounds Drop! *$assetTitle* ($tokenSymbol) is now live in the sovereign token ledger with a valuation of $valStr. Experience the future of royalty-backed music intellectual property on Base L2! 🎧✨"
            FacebookPostTone.WEB3 -> "⚡ Web3 & Base Mainnet (Chain 8453) Milestone: *$assetTitle* ($tokenSymbol) has achieved pre-flight verification and smart contract deployment staging at $valStr. Sovereign crypto infrastructure built for scale! 🌐🛡️"
            FacebookPostTone.GOOGLE -> "☁️ Google Cloud & AI Studio Integration: Anika Inc. leverages cutting-edge Vertex AI & Firebase AI Logic to appraise and audit sovereign assets like *$assetTitle* ($tokenSymbol) valued at $valStr. Innovation meets precision! 🤖📊"
        }
        val hashtags = listOf("#AnikaInc", "#GarciaSounds", "#BaseMainnet", "#Web3", "#AIStudio", "#GoogleCloud", "#CryptoIP")
        return FacebookPostDraft(
            title = "$assetTitle ($tokenSymbol)",
            content = content,
            hashtags = hashtags,
            tone = tone
        )
    }
}
