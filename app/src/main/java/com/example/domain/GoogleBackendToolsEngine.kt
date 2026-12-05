package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.URI
import java.util.Base64

data class JwtClaimsSnapshot(
    val subjectUid: String,
    val email: String?,
    val issuer: String?,
    val audience: String?,
    val signInProvider: String?,
    val issuedAtEpochSec: Long?,
    val expiresAtEpochSec: Long?,
    val maskedTokenPreview: String,
    val rawPayloadPrettyJson: String
)

data class FirestoreCollectionSchemaInfo(
    val pathPattern: String,
    val schemaTitle: String,
    val allowedOps: String,
    val securityNote: String
)

data class GoogleBackendAuditResult(
    val healthStatus: String,
    val authGateStatus: String,
    val firestoreReadiness: String,
    val aiLogicStatus: String,
    val recommendedNextGate: String,
    val securityChecklist: List<String>,
    val summary: String,
    val latencyMs: Long,
    val rawJson: String
)

object GoogleBackendToolsEngine {

    const val DEFAULT_PROJECT_ID = "gen-lang-client-0554885419"
    const val DEFAULT_PROJECT_NUMBER = "679743672051"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
    private val prettyAdapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

    fun decodeJwtPayloadClaims(idToken: String): Result<JwtClaimsSnapshot> = runCatching {
        val clean = idToken.trim()
        val parts = clean.split('.')
        require(parts.size == 3 && parts[1].isNotBlank()) {
            "Invalid JWT format: expected header.payload.signature."
        }
        val decodedBytes = Base64.getUrlDecoder().decode(parts[1])
        val payloadStr = String(decodedBytes, Charsets.UTF_8)
        val claimsMap = mapAdapter.fromJson(payloadStr)
            ?: throw IllegalArgumentException("Empty JWT payload.")

        val firebaseObj = claimsMap["firebase"] as? Map<*, *>
        val provider = firebaseObj?.get("sign_in_provider")?.toString()
        val sub = claimsMap["sub"]?.toString()?.takeIf { it.isNotBlank() }
            ?: claimsMap["user_id"]?.toString()
            ?: "unknown"

        val masked = if (clean.length > 32) {
            "${clean.take(18)}...${clean.takeLast(10)}"
        } else {
            "***"
        }

        JwtClaimsSnapshot(
            subjectUid = sub,
            email = claimsMap["email"]?.toString(),
            issuer = claimsMap["iss"]?.toString(),
            audience = claimsMap["aud"]?.toString(),
            signInProvider = provider,
            issuedAtEpochSec = (claimsMap["iat"] as? Number)?.toLong(),
            expiresAtEpochSec = (claimsMap["exp"] as? Number)?.toLong(),
            maskedTokenPreview = masked,
            rawPayloadPrettyJson = prettyAdapter.toJson(claimsMap)
        )
    }

    fun validateCloudRunGatewayUrl(rawUrl: String): Result<String> = runCatching {
        val clean = rawUrl.trim()
        require(clean.isNotEmpty()) { "Enter a Google Cloud Run or gateway URL." }
        val uri = URI(clean)
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https" || (scheme == "http" && (uri.host == "localhost" || uri.host == "10.0.2.2" || uri.host == "127.0.0.1"))) {
            "Gateway URL must use https:// (or http://localhost / 10.0.2.2 for local bridge testing)."
        }
        require(!uri.host.isNullOrBlank()) { "Gateway URL is missing a valid host." }
        clean
    }

    fun buildCloudRunCurlCommand(
        gatewayUrl: String,
        method: String,
        idToken: String?,
        appCheckToken: String?,
        bodyJson: String
    ): String {
        val cleanUrl = gatewayUrl.trim().ifEmpty { "https://anika-google-bridge-uc.a.run.app/health" }
        val bearerValue = if (!idToken.isNullOrBlank()) idToken.take(24) + "..." else "<FIREBASE_ID_TOKEN>"
        val appCheckValue = if (!appCheckToken.isNullOrBlank()) appCheckToken.take(20) + "..." else "<APP_CHECK_TOKEN>"
        val normalizedMethod = if (method.equals("POST", ignoreCase = true)) "POST" else "GET"
        return buildString {
            appendLine("curl -i -X $normalizedMethod \"$cleanUrl\" \\")
            appendLine("  -H \"Authorization: Bearer $bearerValue\" \\")
            appendLine("  -H \"X-Firebase-AppCheck: $appCheckValue\" \\")
            append("  -H \"Content-Type: application/json\"")
            if (normalizedMethod == "POST" && bodyJson.isNotBlank()) {
                val singleLineBody = bodyJson.replace("\n", " ").replace("'", "\\'").trim()
                append(" \\\n  -d '$singleLineBody'")
            }
        }
    }

    fun buildOkHttpInterceptorSnippet(gatewayUrl: String): String = """
        // Cloud Run Gateway Authenticated Interceptor (Firebase Auth + App Check)
        val authInterceptor = Interceptor { chain ->
            val idToken = Tasks.await(Firebase.auth.currentUser!!.getIdToken(false)).token
            val appCheck = Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(false)).token
            val req = chain.request().newBuilder()
                .header("Authorization", "Bearer ${'$'}idToken")
                .header("X-Firebase-AppCheck", appCheck)
                .build()
            chain.proceed(req)
        }
        // Target: ${gatewayUrl.trim().ifEmpty { "https://anika-google-bridge-uc.a.run.app" }}
    """.trimIndent()

    fun getFirestoreSchemaChecklist(): List<FirestoreCollectionSchemaInfo> = listOf(
        FirestoreCollectionSchemaInfo(
            pathPattern = "/users/{userId}",
            schemaTitle = "UserProfile",
            allowedOps = "get, create, update (owner-only)",
            securityNote = "Enforces immutable userId & createdAt; updates limited to profile/wallet fields."
        ),
        FirestoreCollectionSchemaInfo(
            pathPattern = "/users/{userId}/vault_assets/{assetId}",
            schemaTitle = "VaultAsset",
            allowedOps = "get, list, create, update, delete",
            securityNote = "Non-negative valuationUsd/supply/unitPrice checks + strict field allowlist."
        ),
        FirestoreCollectionSchemaInfo(
            pathPattern = "/users/{userId}/transactions/{txId}",
            schemaTitle = "TransactionRecord",
            allowedOps = "get, list, create (immutable)",
            securityNote = "Updates and deletes blocked (false) to guarantee an append-only audit trail."
        ),
        FirestoreCollectionSchemaInfo(
            pathPattern = "/users/{userId}/split_agreements/{agreementId}",
            schemaTitle = "SplitAgreement",
            allowedOps = "get, list, create, update, delete",
            securityNote = "Validates 0..100 split percentages for Leonard, Anika Inc., and Google reserve."
        )
    )
}
