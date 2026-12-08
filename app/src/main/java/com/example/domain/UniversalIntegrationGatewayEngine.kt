package com.example.domain

// ==============================================================================
// ANIKA NEXUS — Universal Live Integration Gateway Engine
// Supports all 13 enterprise & Web3 protocols with honest per-provider live
// connection status, encrypted credential onboarding metadata, token refresh
// schedules, health probes, error reporting, and reconnection workflows.
// ==============================================================================

enum class GatewayProtocol(val label: String) {
    REST("REST API"),
    GRAPHQL("GraphQL"),
    WEBSOCKET("WebSocket"),
    JSON_RPC("JSON-RPC 2.0"),
    MCP("MCP"),
    A2A("A2A"),
    OAUTH2("OAuth 2.0"),
    BLOCKCHAIN_RPC("Blockchain RPC"),
    ENTERPRISE_ODATA("Enterprise OData"),
    CLOUD_DATABASE("Cloud Database"),
    SECURE_FILE_STORAGE("Secure File Storage"),
    EMAIL_SERVICE("Email Service"),
    DOCUMENT_SERVICE("Document Service")
}

enum class GatewayConnectionStatus(val label: String) {
    CONNECTED_LIVE("Connected (Live)"),
    CREDENTIALS_STAGED("Credentials Staged · Ready to Probe"),
    AWAITING_CREDENTIALS("Awaiting Credentials"),
    AWAITING_OAUTH("Awaiting OAuth Sign-In"),
    DEGRADED("Degraded · Retry Needed"),
    SUSPENDED("Suspended by Admin")
}

data class GatewayProviderState(
    val providerId: String,
    val displayName: String,
    val category: String,
    val protocols: List<GatewayProtocol>,
    val endpointUrl: String,
    val authMode: String,
    val isBuiltInLocalOrFirebase: Boolean = false,
    val hasSealedCredential: Boolean = false,
    val oauthAccountLabel: String = "",
    val tokenRefreshIntervalMinutes: Int = 60,
    val status: GatewayConnectionStatus = GatewayConnectionStatus.AWAITING_CREDENTIALS,
    val allowedDepartments: List<String> = emptyList(),
    val lastHealthCheckAtMillis: Long = 0L,
    val lastLatencyMs: Long? = null,
    val totalRequests: Int = 0,
    val errorCount: Int = 0,
    val lastErrorMessage: String? = null,
    val statusNote: String = ""
)

object UniversalIntegrationGatewayEngine {

    fun defaultProviders(
        baseRpcLive: Boolean = false,
        baseBlockNumber: Long? = null,
        cdpConfigured: Boolean = false,
        ifsConfigured: Boolean = false,
        firebaseAuthEmail: String? = null
    ): List<GatewayProviderState> = listOf(
        GatewayProviderState(
            providerId = "base_mainnet_rpc",
            displayName = "Base Mainnet RPC (8453)",
            category = "Blockchain",
            protocols = listOf(GatewayProtocol.BLOCKCHAIN_RPC, GatewayProtocol.JSON_RPC, GatewayProtocol.WEBSOCKET),
            endpointUrl = "https://mainnet.base.org",
            authMode = "Public HTTPS / Optional API Key",
            isBuiltInLocalOrFirebase = true,
            status = if (baseRpcLive) GatewayConnectionStatus.CONNECTED_LIVE else GatewayConnectionStatus.CREDENTIALS_STAGED,
            allowedDepartments = listOf("WEB3", "FIN", "UAM", "EXEC"),
            statusNote = baseBlockNumber?.let { "Synced block #$it on Base 8453" } ?: "Tap Sync RPC or Probe to verify live block height"
        ),
        GatewayProviderState(
            providerId = "base_sepolia_rpc",
            displayName = "Base Sepolia Testnet (84532)",
            category = "Blockchain",
            protocols = listOf(GatewayProtocol.BLOCKCHAIN_RPC, GatewayProtocol.JSON_RPC),
            endpointUrl = "https://sepolia.base.org",
            authMode = "Public HTTPS",
            isBuiltInLocalOrFirebase = true,
            status = GatewayConnectionStatus.CREDENTIALS_STAGED,
            allowedDepartments = listOf("WEB3", "AIRD"),
            statusNote = "Ready for testnet RPC health probe"
        ),
        GatewayProviderState(
            providerId = "room_universal_db",
            displayName = "Room SQLite Database (v10)",
            category = "Storage",
            protocols = listOf(GatewayProtocol.CLOUD_DATABASE),
            endpointUrl = "local://anika_nexus_room_v10",
            authMode = "App Sandbox · 50 Entities",
            isBuiltInLocalOrFirebase = true,
            status = GatewayConnectionStatus.CONNECTED_LIVE,
            allowedDepartments = AgentDepartment.entries.map { it.code },
            statusNote = "Active transactional persistence · Schema v10 compatible"
        ),
        GatewayProviderState(
            providerId = "keystore_nexus_drive",
            displayName = "Encrypted Nexus Drive (Keystore)",
            category = "Storage",
            protocols = listOf(GatewayProtocol.SECURE_FILE_STORAGE, GatewayProtocol.DOCUMENT_SERVICE),
            endpointUrl = "keystore://AES-256-GCM",
            authMode = "Android Keystore Hardware-Backed",
            isBuiltInLocalOrFirebase = true,
            status = GatewayConnectionStatus.CONNECTED_LIVE,
            allowedDepartments = AgentDepartment.entries.map { it.code },
            statusNote = "AES-256-GCM + SHA-256 tamper-evident sealing active"
        ),
        GatewayProviderState(
            providerId = "firebase_ai_gemini",
            displayName = "Google Gemini (Firebase AI Logic)",
            category = "AI Models",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.A2A),
            endpointUrl = "firebase://ai-logic/app-check",
            authMode = "Firebase App Check Attestation",
            isBuiltInLocalOrFirebase = true,
            status = GatewayConnectionStatus.CONNECTED_LIVE,
            allowedDepartments = AgentDepartment.entries.map { it.code },
            statusNote = "Primary + failover models ready (advisory-only mode)"
        ),
        GatewayProviderState(
            providerId = "firebase_firestore",
            displayName = "Firebase Firestore & Google Auth",
            category = "Cloud Database",
            protocols = listOf(GatewayProtocol.CLOUD_DATABASE, GatewayProtocol.OAUTH2),
            endpointUrl = "firebase://firestore",
            authMode = "Google Sign-In (Credential Manager)",
            isBuiltInLocalOrFirebase = true,
            oauthAccountLabel = firebaseAuthEmail.orEmpty(),
            status = if (!firebaseAuthEmail.isNullOrBlank()) GatewayConnectionStatus.CONNECTED_LIVE else GatewayConnectionStatus.AWAITING_OAUTH,
            allowedDepartments = listOf("EXEC", "UAM", "FIN", "ENT"),
            statusNote = if (!firebaseAuthEmail.isNullOrBlank()) "Signed in as $firebaseAuthEmail" else "Sign in with Google to enable cloud sync"
        ),
        GatewayProviderState(
            providerId = "coinbase_cdp",
            displayName = "Coinbase CDP Bundler & Paymaster",
            category = "Web3 / ERC-4337",
            protocols = listOf(GatewayProtocol.JSON_RPC, GatewayProtocol.REST),
            endpointUrl = "",
            authMode = "CDP API Key (Keystore cdp_api_key.enc)",
            hasSealedCredential = cdpConfigured,
            status = if (cdpConfigured) GatewayConnectionStatus.CREDENTIALS_STAGED else GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("WEB3", "FIN"),
            statusNote = if (cdpConfigured) "Staged in Coinbase Factory; run live probe with MFA" else CoinbaseContractFactoryEngine.LIVE_STATUS_AWAITING
        ),
        GatewayProviderState(
            providerId = "coinbase_account",
            displayName = "Coinbase Account / Advanced Trade",
            category = "Finance",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.WEBSOCKET, GatewayProtocol.OAUTH2),
            endpointUrl = "https://api.coinbase.com",
            authMode = "OAuth 2.0 / CDP Trade JWT (separate from deploy)",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("FIN", "EXEC"),
            statusNote = "Awaiting authorized Coinbase account credentials"
        ),
        GatewayProviderState(
            providerId = "basescan_api",
            displayName = "BaseScan Contract Verification API",
            category = "Blockchain",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.GRAPHQL),
            endpointUrl = "https://api.basescan.org/api",
            authMode = "BaseScan API Key (Keystore)",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("WEB3"),
            statusNote = "Awaiting BaseScan API key for automated verification"
        ),
        GatewayProviderState(
            providerId = "walletconnect_v2",
            displayName = "WalletConnect Relay",
            category = "Web3 / Wallets",
            protocols = listOf(GatewayProtocol.WEBSOCKET, GatewayProtocol.JSON_RPC),
            endpointUrl = "https://relay.walletconnect.com",
            authMode = "WalletConnect Project ID",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("WEB3", "FIN"),
            statusNote = "Awaiting WalletConnect Project ID"
        ),
        GatewayProviderState(
            providerId = "google_sheets_drive",
            displayName = "Google Sheets & Drive Inventory",
            category = "Workspace",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.OAUTH2, GatewayProtocol.DOCUMENT_SERVICE),
            endpointUrl = "https://sheets.googleapis.com/v4",
            authMode = "OAuth 2.0 (CSV/TSV 4-tab import active offline)",
            status = GatewayConnectionStatus.AWAITING_OAUTH,
            allowedDepartments = listOf("UAM", "MEDIA", "ENT", "EXEC"),
            statusNote = "Paste/import any of the 4 Sheets tabs locally now; live API awaits OAuth"
        ),
        GatewayProviderState(
            providerId = "ifs_cloud",
            displayName = "IFS Cloud ERP Connector",
            category = "Enterprise ERP",
            protocols = listOf(GatewayProtocol.ENTERPRISE_ODATA, GatewayProtocol.REST, GatewayProtocol.MCP, GatewayProtocol.OAUTH2),
            endpointUrl = "",
            authMode = "OAuth 2.0 Client Credentials (Keystore)",
            hasSealedCredential = ifsConfigured,
            status = if (ifsConfigured) GatewayConnectionStatus.CREDENTIALS_STAGED else GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("ENT", "UAM", "EXEC"),
            statusNote = IfsConnectorEngine.LIVE_STATUS_AWAITING
        ),
        GatewayProviderState(
            providerId = "openai_api",
            displayName = "OpenAI API Adapter",
            category = "AI Models",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.A2A),
            endpointUrl = "https://api.openai.com/v1",
            authMode = "Bearer API Key (Keystore)",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("AIRD"),
            statusNote = "Awaiting OpenAI API key"
        ),
        GatewayProviderState(
            providerId = "anthropic_claude",
            displayName = "Anthropic Claude Adapter",
            category = "AI Models",
            protocols = listOf(GatewayProtocol.REST, GatewayProtocol.MCP, GatewayProtocol.A2A),
            endpointUrl = "https://api.anthropic.com/v1",
            authMode = "x-api-key (Keystore)",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("AIRD"),
            statusNote = "Awaiting Anthropic API key"
        ),
        GatewayProviderState(
            providerId = "stripe_commerce",
            displayName = "Stripe Commerce Gateway",
            category = "Finance",
            protocols = listOf(GatewayProtocol.REST),
            endpointUrl = "https://api.stripe.com/v1",
            authMode = "Restricted Server Secret (Keystore)",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("FIN", "ENT"),
            statusNote = "Awaiting Stripe credentials"
        ),
        GatewayProviderState(
            providerId = "email_service",
            displayName = "Email Delivery & Draft Service",
            category = "Enterprise Ops",
            protocols = listOf(GatewayProtocol.EMAIL_SERVICE, GatewayProtocol.REST, GatewayProtocol.OAUTH2),
            endpointUrl = "",
            authMode = "Device mailto: ready · SMTP/API awaits creds",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("ENT", "EXEC", "EDU"),
            statusNote = "Device email handoff (mailto:) ready; automated API awaits credentials"
        ),
        GatewayProviderState(
            providerId = "esign_provider",
            displayName = "Electronic Signature Service",
            category = "Enterprise Ops",
            protocols = listOf(GatewayProtocol.DOCUMENT_SERVICE, GatewayProtocol.REST, GatewayProtocol.OAUTH2),
            endpointUrl = "",
            authMode = "Internal SHA-256 ack active · External awaits creds",
            status = GatewayConnectionStatus.AWAITING_CREDENTIALS,
            allowedDepartments = listOf("ENT", "UAM", "EXEC"),
            statusNote = "Internal cryptographic acknowledgment ready; DocuSign/Adobe Sign awaits creds"
        )
    )

    fun configureProvider(
        current: GatewayProviderState,
        endpointUrl: String,
        accountLabel: String,
        refreshMinutes: Int,
        hasSealedSecret: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<GatewayProviderState> {
        val cleanUrl = if (current.isBuiltInLocalOrFirebase && (
            endpointUrl.startsWith("local://") ||
            endpointUrl.startsWith("firebase://") ||
            endpointUrl.startsWith("keystore://")
        )) {
            endpointUrl.trim()
        } else {
            CoinbaseContractFactoryEngine.validateHttpsUrl(endpointUrl, "${current.displayName} Endpoint")
                .getOrElse { return Result.failure(it) }
        }
        val nextStatus = when {
            current.status == GatewayConnectionStatus.SUSPENDED -> GatewayConnectionStatus.SUSPENDED
            current.isBuiltInLocalOrFirebase -> current.status
            cleanUrl.isNotBlank() && hasSealedSecret -> GatewayConnectionStatus.CREDENTIALS_STAGED
            GatewayProtocol.OAUTH2 in current.protocols && accountLabel.isBlank() -> GatewayConnectionStatus.AWAITING_OAUTH
            else -> GatewayConnectionStatus.AWAITING_CREDENTIALS
        }
        return Result.success(
            current.copy(
                endpointUrl = cleanUrl,
                oauthAccountLabel = accountLabel.trim(),
                tokenRefreshIntervalMinutes = refreshMinutes.coerceIn(5, 1440),
                hasSealedCredential = hasSealedSecret,
                status = nextStatus,
                lastErrorMessage = null,
                lastHealthCheckAtMillis = nowMillis,
                statusNote = when (nextStatus) {
                    GatewayConnectionStatus.CREDENTIALS_STAGED -> "HTTPS URL + sealed credential staged · ready to probe"
                    GatewayConnectionStatus.AWAITING_OAUTH -> "Awaiting OAuth authorization"
                    GatewayConnectionStatus.AWAITING_CREDENTIALS -> "Awaiting provider API credentials"
                    else -> current.statusNote
                }
            )
        )
    }

    fun recordProbeOutcome(
        current: GatewayProviderState,
        succeeded: Boolean,
        latencyMs: Long,
        detail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): GatewayProviderState = current.copy(
        status = if (succeeded) GatewayConnectionStatus.CONNECTED_LIVE else GatewayConnectionStatus.DEGRADED,
        lastHealthCheckAtMillis = nowMillis,
        lastLatencyMs = latencyMs,
        totalRequests = current.totalRequests + 1,
        errorCount = if (succeeded) current.errorCount else current.errorCount + 1,
        lastErrorMessage = if (succeeded) null else detail.take(220),
        statusNote = detail.take(220)
    )

    fun allSupportedProtocolsCovered(providers: List<GatewayProviderState>): Boolean {
        val covered = providers.flatMap { it.protocols }.toSet()
        return GatewayProtocol.entries.all { it in covered }
    }
}
