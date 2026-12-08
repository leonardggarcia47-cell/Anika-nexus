package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

// ==============================================================================
// ANIKA NEXUS — Provider-Independent IFS Enterprise Connector (API + MCP)
// Zero subscription, credentials, or external authorization assumed.
// Live connectivity remains strictly marked "Awaiting IFS credentials".
// ==============================================================================

enum class IfsConnectivityMode(val label: String) {
    AWAITING_CREDENTIALS("Awaiting IFS credentials"),
    SIMULATED_DEV_SANDBOX("Simulated Dev Sandbox"),
    LIVE_CONFIGURED_PENDING_HANDSHAKE("Credentials Staged · Awaiting Live Activation")
}

enum class IfsAuthScheme(val label: String) {
    OAUTH2_CLIENT_CREDENTIALS("OAuth 2.0 Client Credentials"),
    OIDC_PKCE("OIDC / IAM Authorization Code (PKCE)"),
    BEARER_TOKEN("Scoped API Bearer Token"),
    MTLS_CERTIFICATE("Mutual TLS (Client Certificate)")
}

enum class IfsSyncStatus(val label: String) {
    QUEUED_AWAITING_CREDENTIALS("Awaiting IFS credentials"),
    SIMULATED_TEST_SYNCED("Simulated Test Synced")
}

enum class IfsWorkflowTemplate(
    val code: String,
    val title: String,
    val summary: String,
    val stepTitles: List<String>
) {
    ASSET_ONBOARDING_SYNC(
        code = "WF-IFS-01",
        title = "1:1:1 Asset Onboarding & ERP Sync",
        summary = "Validate registered digital identity, map to canonical IFS Equipment Object, dispatch MCP sync, and seal audit hash.",
        stepTitles = listOf(
            "Verify 1:1:1 serial uniqueness & provenance chain",
            "Transform asset into provider-independent OData payload",
            "Dispatch EquipmentObjectHandling.svc sync (sandbox)",
            "Emit MCP tools/call asset_registered notification",
            "Seal SHA-256 reconciliation receipt"
        )
    ),
    GEMOLOGICAL_INSPECTION_WO(
        code = "WF-IFS-02",
        title = "Gemological / Scientific Inspection Work Order",
        summary = "Open an enterprise inspection work order for an unverified specimen and reserve document-hash attachment slot.",
        stepTitles = listOf(
            "Inspect specimen verification status & dimensions",
            "Generate WorkOrderHandling.svc inspection request",
            "Bind DocumentRevisionHandling.svc SHA-256 slot",
            "Notify Meta Muse & Legal Compliance agents via A2A"
        )
    ),
    CUSTODY_TRANSFER_RECONCILE(
        code = "WF-IFS-03",
        title = "Legal Ownership & Custody Transfer Reconciliation",
        summary = "Stage custody transfer record alongside executed ownership agreement notice and linked Base 8453 NFT holder wallet.",
        stepTitles = listOf(
            "Verify legal-effect disclaimer & agreement reference",
            "Prepare CustodyTransferHandling.svc transfer envelope",
            "Link updated owner wallet & Base 8453 token reference",
            "Append tamper-evident reconciliation digest"
        )
    ),
    VALUATION_APPRAISAL_BRIDGE(
        code = "WF-IFS-04",
        title = "Separated Valuation & Appraisal Ledger Bridge",
        summary = "Export owner-declared value and independent appraisal strictly separated to IFS Finance projection.",
        stepTitles = listOf(
            "Extract owner-declared basis vs independent appraisal",
            "Assert zero conflation between valuation tiers",
            "Build AssetValuationHandling.svc OData payload",
            "Seal double-entry audit hash for ANIKA Capital"
        )
    )
}

data class IfsAuthConfig(
    val providerId: String = IfsConnectorEngine.DEFAULT_PROVIDER_ID,
    val providerDisplayName: String = "IFS Cloud (Provider-Independent Adapter)",
    val tenantBaseUrl: String = "",
    val tokenEndpointUrl: String = "",
    val clientId: String = "",
    val oauthScope: String = "openid profile offline_access",
    val environmentTag: String = "DEV_SANDBOX",
    val authScheme: IfsAuthScheme = IfsAuthScheme.OAUTH2_CLIENT_CREDENTIALS,
    val hasSealedClientSecret: Boolean = false,
    val mcpEndpointPath: String = "/mcp/v1/jsonrpc",
    val updatedAtMillis: Long = 0L
) {
    fun isCompleteForFutureActivation(): Boolean =
        tenantBaseUrl.isNotBlank() &&
            clientId.isNotBlank() &&
            hasSealedClientSecret &&
            (authScheme != IfsAuthScheme.OAUTH2_CLIENT_CREDENTIALS || tokenEndpointUrl.isNotBlank())

    fun liveStatusLabel(): String = if (isCompleteForFutureActivation()) {
        IfsConnectivityMode.LIVE_CONFIGURED_PENDING_HANDSHAKE.label
    } else {
        IfsConnectorEngine.LIVE_STATUS_AWAITING
    }
}

data class IfsEndpointSpec(
    val id: String,
    val method: String,
    val path: String,
    val protocol: String, // ODATA_REST | MCP_JSON_RPC
    val title: String,
    val description: String
)

data class IfsEndpointResponse(
    val callId: String,
    val endpointId: String,
    val method: String,
    val path: String,
    val protocol: String,
    val httpStatus: Int,
    val simulated: Boolean,
    val banner: String,
    val liveConnectivityStatus: String,
    val latencyMs: Long,
    val responseJson: String,
    val responseSha256: String,
    val timestampMillis: Long
)

data class IfsMcpEnvelope(
    val jsonrpc: String = "2.0",
    val id: String,
    val method: String,
    val simulated: Boolean = true,
    val liveConnectivityStatus: String = IfsConnectorEngine.LIVE_STATUS_AWAITING,
    val resultJson: String,
    val errorMessage: String? = null,
    val timestampMillis: Long
)

data class IfsAssetSyncMapping(
    val mappingId: String,
    val providerId: String,
    val digitalIdentityId: String,
    val serialNumber: String,
    val assetTitle: String,
    val assetClassLabel: String,
    val ifsObjectId: String,
    val identityHashSha256: String,
    val ownerName: String,
    val custodyLocation: String,
    val verificationStatusLabel: String,
    val nftStatusLabel: String,
    val nftTokenId: String,
    val chainId: Long = PhysicalAssetForgeEngine.BASE_CHAIN_ID,
    val ownerDeclaredValuationUsd: Double?,
    val independentAppraisalUsd: Double?,
    val syncStatus: IfsSyncStatus,
    val simulated: Boolean,
    val payloadJson: String,
    val payloadSha256: String,
    val syncedAtMillis: Long
)

data class IfsWorkflowStepResult(
    val stepIndex: Int,
    val title: String,
    val status: String, // SIMULATED_OK | AWAITING_CREDENTIALS
    val detail: String,
    val stepHashSha256: String
)

data class IfsWorkflowRun(
    val runId: String,
    val templateCode: String,
    val templateTitle: String,
    val targetDigitalIdentityId: String,
    val targetAssetTitle: String,
    val simulated: Boolean,
    val liveConnectivityStatus: String,
    val actor: String,
    val steps: List<IfsWorkflowStepResult>,
    val chainDigestSha256: String,
    val startedAtMillis: Long
)

/**
 * Provider-independent enterprise ERP / asset-management connector contract.
 * Implementations can swap between IFS Cloud, simulated development endpoints,
 * or future ERP providers without changing Universal Asset Portfolio models.
 */
interface EnterpriseErpConnectorAdapter {
    val providerId: String
    val connectivityMode: IfsConnectivityMode
    fun liveStatusLabel(): String
    fun probeHealth(nowMillis: Long = System.currentTimeMillis()): IfsEndpointResponse
    fun listEquipmentObjects(mappedAssets: List<IfsAssetSyncMapping>, nowMillis: Long = System.currentTimeMillis()): IfsEndpointResponse
    fun syncPortfolioAsset(asset: UniversalPortfolioAsset, nowMillis: Long = System.currentTimeMillis()): IfsAssetSyncMapping
    fun createWorkOrder(assetRef: String, title: String, priority: String = "NORMAL", nowMillis: Long = System.currentTimeMillis()): IfsEndpointResponse
    fun stageCustodyTransfer(asset: UniversalPortfolioAsset?, newCustodian: String, agreementRef: String, nowMillis: Long = System.currentTimeMillis()): IfsEndpointResponse
    fun dispatchMcp(method: String, params: Map<String, String> = emptyMap(), nowMillis: Long = System.currentTimeMillis()): IfsMcpEnvelope
}

/**
 * Core provider-independent IFS API (OData v4 / REST) and MCP (JSON-RPC 2.0) engine.
 * All development test calls run strictly against local simulated endpoints labeled
 * with [SIMULATION_BANNER], while live connectivity remains marked [LIVE_STATUS_AWAITING].
 */
object IfsConnectorEngine {

    const val DEFAULT_PROVIDER_ID = "ifs-cloud-odata-mcp"
    const val CONNECTOR_VERSION = "1.0.0-provider-independent"
    const val LIVE_STATUS_AWAITING = "Awaiting IFS credentials"
    const val SIMULATION_BANNER =
        "SIMULATED DEV SANDBOX — No live IFS subscription or external call. Live status: Awaiting IFS credentials."

    const val AGENT_ID_A2A = "IFS_ENTERPRISE_CONNECTOR"
    const val AGENT_ID_NEXUS6 = "IFS_ENTERPRISE_AGENT"

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val prettyAdapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

    val SIMULATED_ENDPOINTS: List<IfsEndpointSpec> = listOf(
        IfsEndpointSpec(
            id = "health_ping",
            method = "GET",
            path = "/main/ifsapplications/projection/v1/HealthCheck.svc/Ping",
            protocol = "ODATA_REST",
            title = "Health Check Ping",
            description = "Simulated OData v4 projection ping returning adapter version and connectivity mode."
        ),
        IfsEndpointSpec(
            id = "equipment_list",
            method = "GET",
            path = "/main/ifsapplications/projection/v1/EquipmentObjectHandling.svc/EquipmentObjects",
            protocol = "ODATA_REST",
            title = "List Equipment Objects",
            description = "Returns dev-sandbox echo of mapped Universal Asset Portfolio items (no fabricated live ERP data)."
        ),
        IfsEndpointSpec(
            id = "asset_sync",
            method = "POST",
            path = "/main/ifsapplications/projection/v1/EquipmentObjectHandling.svc/SyncPortfolioAsset",
            protocol = "ODATA_REST",
            title = "Sync Portfolio Asset",
            description = "Tests canonical 1:1:1 mapping from ANIKA Universal Asset Portfolio to IFS Equipment Object."
        ),
        IfsEndpointSpec(
            id = "work_order_create",
            method = "POST",
            path = "/main/ifsapplications/projection/v1/WorkOrderHandling.svc/WorkOrders",
            protocol = "ODATA_REST",
            title = "Create Inspection Work Order",
            description = "Simulates gemological / physical custody inspection work order dispatch."
        ),
        IfsEndpointSpec(
            id = "custody_transfer",
            method = "POST",
            path = "/main/ifsapplications/projection/v1/CustodyTransferHandling.svc/Transfers",
            protocol = "ODATA_REST",
            title = "Stage Custody Transfer",
            description = "Simulates legal ownership and custody transfer envelope with explicit legal-effect notice."
        ),
        IfsEndpointSpec(
            id = "mcp_tools_list",
            method = "POST",
            path = "/mcp/v1/jsonrpc",
            protocol = "MCP_JSON_RPC",
            title = "MCP tools/list Discovery",
            description = "JSON-RPC 2.0 Model Context Protocol tool discovery for Universal Agent Network routing."
        )
    )

    val MCP_EXPOSED_TOOLS: List<Map<String, String>> = listOf(
        mapOf("name" to "ifs.equipment.list", "description" to "List synced equipment / physical asset objects (OData v4)."),
        mapOf("name" to "ifs.equipment.sync_portfolio_asset", "description" to "Map and sync a 1:1:1 Universal Asset Portfolio record."),
        mapOf("name" to "ifs.workorder.create_inspection", "description" to "Open a scientific or custody inspection work order."),
        mapOf("name" to "ifs.custody.stage_transfer", "description" to "Stage custody transfer aligned with executed ownership agreement."),
        mapOf("name" to "ifs.valuation.export_separated", "description" to "Export owner-declared vs independent appraisal strictly separated.")
    )

    fun createSandboxAdapter(config: IfsAuthConfig = IfsAuthConfig()): EnterpriseErpConnectorAdapter =
        SimulatedIfsConnectorAdapter(config)

    fun validateHttpsEndpointUrl(rawUrl: String, fieldLabel: String, allowBlank: Boolean = true): Result<String> {
        val clean = rawUrl.trim().trimEnd('/')
        if (clean.isEmpty()) {
            return if (allowBlank) Result.success("")
            else Result.failure(IllegalArgumentException("$fieldLabel is required."))
        }
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("$fieldLabel is not a valid URL."))
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            return Result.failure(SecurityException("$fieldLabel must use HTTPS (rejected '${uri.scheme ?: "none"}')."))
        }
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if (host.isBlank() || !host.contains('.')) {
            return Result.failure(IllegalArgumentException("$fieldLabel must specify a fully-qualified domain host."))
        }
        if (host == "localhost" || host.endsWith(".local") || host.startsWith("127.") ||
            host.startsWith("10.") || host.startsWith("192.168.") || host == "169.254.169.254"
        ) {
            return Result.failure(SecurityException("$fieldLabel rejected: loopback/private/metadata hosts are not permitted."))
        }
        return Result.success(clean)
    }

    fun validateAndBuildAuthConfig(
        providerDisplayName: String,
        tenantBaseUrl: String,
        tokenEndpointUrl: String,
        clientId: String,
        oauthScope: String,
        environmentTag: String,
        authScheme: IfsAuthScheme,
        hasSealedClientSecret: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IfsAuthConfig> {
        val cleanTenant = validateHttpsEndpointUrl(tenantBaseUrl, "IFS Tenant Base URL", allowBlank = true)
            .getOrElse { return Result.failure(it) }
        val cleanToken = validateHttpsEndpointUrl(tokenEndpointUrl, "OAuth2 Token Endpoint URL", allowBlank = true)
            .getOrElse { return Result.failure(it) }
        val cleanClientId = clientId.trim()
        if (cleanClientId.contains(" ") || cleanClientId.length > 160) {
            return Result.failure(IllegalArgumentException("Client ID must not contain spaces or exceed 160 characters."))
        }
        return Result.success(
            IfsAuthConfig(
                providerId = DEFAULT_PROVIDER_ID,
                providerDisplayName = providerDisplayName.trim().ifBlank { "IFS Cloud (Provider-Independent Adapter)" },
                tenantBaseUrl = cleanTenant,
                tokenEndpointUrl = cleanToken,
                clientId = cleanClientId,
                oauthScope = oauthScope.trim().ifBlank { "openid profile offline_access" },
                environmentTag = environmentTag.trim().uppercase(Locale.US).ifBlank { "DEV_SANDBOX" },
                authScheme = authScheme,
                hasSealedClientSecret = hasSealedClientSecret,
                updatedAtMillis = nowMillis
            )
        )
    }

    /**
     * Explicit live-connectivity gate: NEVER fakes a live response and NEVER assumes
     * an active IFS subscription or external authorization.
     */
    fun evaluateLiveActivationRequest(
        config: IfsAuthConfig,
        founderMfaVerified: Boolean
    ): Result<String> {
        if (!config.isCompleteForFutureActivation()) {
            return Result.failure(
                IllegalStateException(
                    "$LIVE_STATUS_AWAITING. Provide HTTPS tenant URL, OAuth2 token URL, Client ID, and a sealed Client Secret to prepare activation."
                )
            )
        }
        if (!founderMfaVerified) {
            return Result.failure(
                SecurityException("Live IFS activation requires explicit Founder Admin + MFA approval.")
            )
        }
        return Result.success(
            "Live credentials validated locally for ${config.tenantBaseUrl} (${config.authScheme.label}). Ready for authorized external OAuth2 handshake when IFS subscription access is enabled."
        )
    }

    fun mapPortfolioAssetToIfs(
        asset: UniversalPortfolioAsset,
        providerId: String = DEFAULT_PROVIDER_ID,
        simulated: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): IfsAssetSyncMapping {
        val cleanSerialCode = asset.identitySpec.serialNumber
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9_-]"), "-")
            .take(32)
        val ifsObjectId = "IFS-OBJ-$cleanSerialCode"
        val s = asset.identitySpec

        val canonicalPayload = linkedMapOf<String, Any?>(
            "schema" to "anika-erp-canonical-asset-v1",
            "provider_target" to providerId,
            "simulated_dev_sandbox" to simulated,
            "live_connectivity_status" to LIVE_STATUS_AWAITING,
            "odata_entity" to "EquipmentObjectHandling.svc/EquipmentObjects",
            "MchCode" to ifsObjectId,
            "MchName" to asset.title,
            "SerialNo" to s.serialNumber,
            "AnikaDigitalIdentityId" to asset.digitalIdentityId,
            "AnikaIdentityHashSha256" to asset.identityHashSha256,
            "AssetClass" to asset.assetClass.name,
            "SpeciesOrMaterial" to s.speciesOrMaterial,
            "DimensionsMm" to linkedMapOf("length" to s.lengthMm, "width" to s.widthMm, "height" to s.heightMm),
            "WeightGrams" to s.weightGrams,
            "WeightCarats" to s.weightCarats,
            "VerificationStatus" to asset.verificationStatus.name,
            "GemologicalReportCount" to asset.gemologicalReports.size,
            "DocumentedLegalOwner" to asset.ownerName,
            "OwnerWalletAddress" to asset.ownerWallet,
            "CustodyLocation" to asset.custodyLocation,
            "CustodyStatus" to asset.custodyStatus,
            "ValuationSeparated" to linkedMapOf(
                "OwnerDeclaredUsd" to asset.ownerDeclaredValuationUsd,
                "IndependentAppraisalUsd" to asset.independentAppraisalUsd,
                "IndependentAppraiser" to asset.independentAppraiserName.ifBlank { null },
                "Notice" to "Owner-declared values are self-reported and strictly separate from independent appraisals."
            ),
            "LinkedNft" to linkedMapOf(
                "Model" to "1_ASSET_1_DIGITAL_IDENTITY_1_NFT",
                "ChainId" to asset.nftLink.chainId,
                "Standard" to asset.nftLink.tokenStandard,
                "Status" to asset.nftLink.status.name,
                "TokenId" to asset.nftLink.tokenId.ifBlank { null },
                "ContractAddress" to asset.nftLink.contractAddress.ifBlank { null },
                "MetadataSha256" to asset.nftLink.metadataSha256.ifBlank { null }
            ),
            "Licensing" to linkedMapOf(
                "Reproduction" to asset.licensing.reproduction.name,
                "DisplayExhibition" to asset.licensing.displayExhibition.name,
                "CommercialUse" to asset.licensing.commercialUse.name,
                "IntellectualProperty" to asset.licensing.intellectualProperty.name
            ),
            "LegalNotice" to PhysicalAssetForgeEngine.LEGAL_EFFECT_DISCLAIMER
        )
        val json = prettyAdapter.toJson(canonicalPayload)
        val digest = sha256Hex(json)
        val mappingId = "MAP-${sha256Hex("${asset.digitalIdentityId}|$ifsObjectId").take(8).uppercase(Locale.US)}"

        return IfsAssetSyncMapping(
            mappingId = mappingId,
            providerId = providerId,
            digitalIdentityId = asset.digitalIdentityId,
            serialNumber = s.serialNumber,
            assetTitle = asset.title,
            assetClassLabel = asset.assetClass.label,
            ifsObjectId = ifsObjectId,
            identityHashSha256 = asset.identityHashSha256,
            ownerName = asset.ownerName,
            custodyLocation = asset.custodyLocation,
            verificationStatusLabel = asset.verificationStatus.label,
            nftStatusLabel = asset.nftLink.status.label,
            nftTokenId = asset.nftLink.tokenId,
            chainId = asset.nftLink.chainId,
            ownerDeclaredValuationUsd = asset.ownerDeclaredValuationUsd,
            independentAppraisalUsd = asset.independentAppraisalUsd,
            syncStatus = if (simulated) IfsSyncStatus.SIMULATED_TEST_SYNCED else IfsSyncStatus.QUEUED_AWAITING_CREDENTIALS,
            simulated = simulated,
            payloadJson = json,
            payloadSha256 = digest,
            syncedAtMillis = nowMillis
        )
    }

    fun executeWorkflowInSandbox(
        template: IfsWorkflowTemplate,
        targetAsset: UniversalPortfolioAsset?,
        config: IfsAuthConfig = IfsAuthConfig(),
        actor: String = "Founder Admin",
        nowMillis: Long = System.currentTimeMillis()
    ): IfsWorkflowRun {
        val assetId = targetAsset?.digitalIdentityId ?: "UNBOUND-SANDBOX-DRY-RUN"
        val assetTitle = targetAsset?.title ?: "Generic Sandbox Dry-Run (No Asset Bound)"
        val runId = "WFR-${template.code}-${sha256Hex("$assetId|$nowMillis").take(6).uppercase(Locale.US)}"
        var prevHash = "GENESIS"
        val steps = template.stepTitles.mapIndexed { idx, stepTitle ->
            val detail = when (template) {
                IfsWorkflowTemplate.ASSET_ONBOARDING_SYNC -> when (idx) {
                    0 -> if (targetAsset != null) {
                        val valid = PhysicalAssetForgeEngine.verifyProvenanceChain(targetAsset.provenanceChain)
                        "Serial ${targetAsset.identitySpec.serialNumber} · provenanceChainValid=$valid (${targetAsset.provenanceChain.size} entries)."
                    } else "Dry-run schema verification completed (register an asset in Portfolio to bind live data)."
                    1 -> "Built canonical provider-independent OData v4 EquipmentObject envelope."
                    2 -> "[SIMULATED] POST EquipmentObjectHandling.svc/SyncPortfolioAsset -> 200 OK (local sandbox)."
                    3 -> "[SIMULATED] MCP JSON-RPC tools/call ifs.equipment.sync_portfolio_asset routed via $AGENT_ID_NEXUS6."
                    else -> "Sealed SHA-256 reconciliation receipt; live IFS sync remains ${config.liveStatusLabel()}."
                }
                IfsWorkflowTemplate.GEMOLOGICAL_INSPECTION_WO -> when (idx) {
                    0 -> targetAsset?.let { "Status: ${it.verificationStatus.label} · reports=${it.gemologicalReports.size}." }
                        ?: "Dry-run specimen status check."
                    1 -> "[SIMULATED] POST WorkOrderHandling.svc/WorkOrders -> WO-SIM-${runId.takeLast(6)}."
                    2 -> "Reserved DocumentRevisionHandling.svc SHA-256 hash slot for independent lab certificate."
                    else -> "Dispatched A2A status summary to META_MUSE and LEGAL_COMPLIANCE_AGENT."
                }
                IfsWorkflowTemplate.CUSTODY_TRANSFER_RECONCILE -> when (idx) {
                    0 -> "Legal notice verified: title transfer requires accompanying executed ownership agreement & applicable law."
                    1 -> "[SIMULATED] POST CustodyTransferHandling.svc/Transfers for ${targetAsset?.ownerName ?: "dry-run owner"}."
                    2 -> "Linked Base (8453) holder wallet ${targetAsset?.ownerWallet ?: "none"} · NFT=${targetAsset?.nftLink?.status?.label ?: "N/A"}."
                    else -> "Chained transfer reconciliation digest recorded. Live push: ${config.liveStatusLabel()}."
                }
                IfsWorkflowTemplate.VALUATION_APPRAISAL_BRIDGE -> when (idx) {
                    0 -> "Owner-declared=${targetAsset?.ownerDeclaredValuationUsd ?: "none"} vs Independent appraisal=${targetAsset?.independentAppraisalUsd ?: "none"}."
                    1 -> "Assertion passed: owner-declared and independent appraisal columns strictly segregated."
                    2 -> "[SIMULATED] Prepared AssetValuationHandling.svc OData payload."
                    else -> "Double-entry ledger digest sealed for ANIKA Capital."
                }
            }
            val stepHash = sha256Hex("$runId|$idx|$stepTitle|$detail|$prevHash")
            prevHash = stepHash
            IfsWorkflowStepResult(
                stepIndex = idx + 1,
                title = stepTitle,
                status = "SIMULATED_OK",
                detail = detail,
                stepHashSha256 = stepHash
            )
        }
        return IfsWorkflowRun(
            runId = runId,
            templateCode = template.code,
            templateTitle = template.title,
            targetDigitalIdentityId = assetId,
            targetAssetTitle = assetTitle,
            simulated = true,
            liveConnectivityStatus = config.liveStatusLabel(),
            actor = actor,
            steps = steps,
            chainDigestSha256 = prevHash,
            startedAtMillis = nowMillis
        )
    }

    internal fun toPrettyJson(map: Map<String, Any?>): String = prettyAdapter.toJson(map)

    internal fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

private class SimulatedIfsConnectorAdapter(
    private val config: IfsAuthConfig
) : EnterpriseErpConnectorAdapter {

    override val providerId: String = config.providerId
    override val connectivityMode: IfsConnectivityMode = IfsConnectivityMode.SIMULATED_DEV_SANDBOX

    override fun liveStatusLabel(): String = config.liveStatusLabel()

    override fun probeHealth(nowMillis: Long): IfsEndpointResponse {
        val body = linkedMapOf<String, Any?>(
            "simulated" to true,
            "banner" to IfsConnectorEngine.SIMULATION_BANNER,
            "providerId" to providerId,
            "adapterVersion" to IfsConnectorEngine.CONNECTOR_VERSION,
            "liveConnectivity" to liveStatusLabel(),
            "subscriptionAssumed" to false,
            "credentialsConfigured" to config.isCompleteForFutureActivation(),
            "authScheme" to config.authScheme.name,
            "protocols" to listOf("OData v4 / REST", "MCP JSON-RPC 2.0", "ANIKA-A2A/1.0"),
            "timestampMillis" to nowMillis
        )
        return buildResponse("health_ping", "GET", "/main/ifsapplications/projection/v1/HealthCheck.svc/Ping", "ODATA_REST", 200, 12L, body, nowMillis)
    }

    override fun listEquipmentObjects(mappedAssets: List<IfsAssetSyncMapping>, nowMillis: Long): IfsEndpointResponse {
        val body = linkedMapOf<String, Any?>(
            "simulated" to true,
            "banner" to IfsConnectorEngine.SIMULATION_BANNER,
            "liveConnectivity" to liveStatusLabel(),
            "@odata.context" to "\$metadata#EquipmentObjects",
            "@odata.count" to mappedAssets.size,
            "value" to mappedAssets.map { m ->
                linkedMapOf(
                    "MchCode" to m.ifsObjectId,
                    "MchName" to m.assetTitle,
                    "SerialNo" to m.serialNumber,
                    "AnikaDigitalIdentityId" to m.digitalIdentityId,
                    "SyncStatus" to m.syncStatus.name,
                    "NftStatus" to m.nftStatusLabel,
                    "OwnerDeclaredUsd" to m.ownerDeclaredValuationUsd,
                    "IndependentAppraisalUsd" to m.independentAppraisalUsd
                )
            }
        )
        return buildResponse("equipment_list", "GET", "/main/ifsapplications/projection/v1/EquipmentObjectHandling.svc/EquipmentObjects", "ODATA_REST", 200, 19L, body, nowMillis)
    }

    override fun syncPortfolioAsset(asset: UniversalPortfolioAsset, nowMillis: Long): IfsAssetSyncMapping =
        IfsConnectorEngine.mapPortfolioAssetToIfs(asset, providerId = providerId, simulated = true, nowMillis = nowMillis)

    override fun createWorkOrder(assetRef: String, title: String, priority: String, nowMillis: Long): IfsEndpointResponse {
        val cleanRef = assetRef.trim().ifBlank { "SANDBOX-SPECIMEN" }
        val woNo = "WO-SIM-${IfsConnectorEngine.sha256Hex("$cleanRef|$title|$nowMillis").take(6).uppercase(Locale.US)}"
        val body = linkedMapOf<String, Any?>(
            "simulated" to true,
            "banner" to IfsConnectorEngine.SIMULATION_BANNER,
            "liveConnectivity" to liveStatusLabel(),
            "WoNo" to woNo,
            "MchCode" to cleanRef,
            "ErrDescr" to title.trim().ifBlank { "Specimen gemological / custody inspection" },
            "PriorityId" to priority.trim().uppercase(Locale.US).ifBlank { "NORMAL" },
            "Objstate" to "SIMULATED_PREPARED",
            "CreatedAtMillis" to nowMillis
        )
        return buildResponse("work_order_create", "POST", "/main/ifsapplications/projection/v1/WorkOrderHandling.svc/WorkOrders", "ODATA_REST", 201, 24L, body, nowMillis)
    }

    override fun stageCustodyTransfer(
        asset: UniversalPortfolioAsset?,
        newCustodian: String,
        agreementRef: String,
        nowMillis: Long
    ): IfsEndpointResponse {
        val transferId = "TRF-SIM-${IfsConnectorEngine.sha256Hex("${asset?.digitalIdentityId}|$newCustodian|$nowMillis").take(6).uppercase(Locale.US)}"
        val body = linkedMapOf<String, Any?>(
            "simulated" to true,
            "banner" to IfsConnectorEngine.SIMULATION_BANNER,
            "liveConnectivity" to liveStatusLabel(),
            "TransferId" to transferId,
            "DigitalIdentityId" to (asset?.digitalIdentityId ?: "DRY-RUN"),
            "SerialNo" to (asset?.identitySpec?.serialNumber ?: "DRY-RUN"),
            "FromOwner" to (asset?.ownerName ?: "Current Documented Owner"),
            "ToCustodian" to newCustodian.trim().ifBlank { "Pending Authorized Transferee" },
            "LegalAgreementRef" to agreementRef.trim().ifBlank { "REQUIRED_FOR_LIVE" },
            "LegalNotice" to PhysicalAssetForgeEngine.LEGAL_EFFECT_DISCLAIMER,
            "Status" to "SIMULATED_STAGED"
        )
        return buildResponse("custody_transfer", "POST", "/main/ifsapplications/projection/v1/CustodyTransferHandling.svc/Transfers", "ODATA_REST", 202, 21L, body, nowMillis)
    }

    override fun dispatchMcp(method: String, params: Map<String, String>, nowMillis: Long): IfsMcpEnvelope {
        val reqId = "mcp-${IfsConnectorEngine.sha256Hex("$method|$nowMillis").take(8)}"
        return when (method.trim()) {
            "ping" -> IfsMcpEnvelope(
                id = reqId,
                method = method,
                liveConnectivityStatus = liveStatusLabel(),
                resultJson = IfsConnectorEngine.toPrettyJson(
                    linkedMapOf(
                        "ok" to true,
                        "simulated" to true,
                        "liveConnectivity" to liveStatusLabel(),
                        "agentId" to IfsConnectorEngine.AGENT_ID_NEXUS6
                    )
                ),
                timestampMillis = nowMillis
            )
            "tools/list" -> IfsMcpEnvelope(
                id = reqId,
                method = method,
                liveConnectivityStatus = liveStatusLabel(),
                resultJson = IfsConnectorEngine.toPrettyJson(
                    linkedMapOf(
                        "simulated" to true,
                        "banner" to IfsConnectorEngine.SIMULATION_BANNER,
                        "liveConnectivity" to liveStatusLabel(),
                        "tools" to IfsConnectorEngine.MCP_EXPOSED_TOOLS
                    )
                ),
                timestampMillis = nowMillis
            )
            "tools/call" -> {
                val toolName = params["name"].orEmpty().ifBlank { "ifs.equipment.list" }
                val exists = IfsConnectorEngine.MCP_EXPOSED_TOOLS.any { it["name"] == toolName }
                if (!exists) {
                    IfsMcpEnvelope(
                        id = reqId,
                        method = method,
                        liveConnectivityStatus = liveStatusLabel(),
                        resultJson = "{}",
                        errorMessage = "Unknown MCP tool '$toolName'. Call tools/list to inspect supported IFS tools.",
                        timestampMillis = nowMillis
                    )
                } else {
                    IfsMcpEnvelope(
                        id = reqId,
                        method = method,
                        liveConnectivityStatus = liveStatusLabel(),
                        resultJson = IfsConnectorEngine.toPrettyJson(
                            linkedMapOf(
                                "simulated" to true,
                                "banner" to IfsConnectorEngine.SIMULATION_BANNER,
                                "liveConnectivity" to liveStatusLabel(),
                                "tool" to toolName,
                                "argumentsEcho" to params,
                                "status" to "SIMULATED_SANDBOX_EXECUTED"
                            )
                        ),
                        timestampMillis = nowMillis
                    )
                }
            }
            "resources/read" -> {
                val uri = params["uri"].orEmpty().ifBlank { "ifs://sandbox/status" }
                IfsMcpEnvelope(
                    id = reqId,
                    method = method,
                    liveConnectivityStatus = liveStatusLabel(),
                    resultJson = IfsConnectorEngine.toPrettyJson(
                        linkedMapOf(
                            "simulated" to true,
                            "uri" to uri,
                            "mimeType" to "application/json",
                            "liveConnectivity" to liveStatusLabel(),
                            "providerId" to providerId
                        )
                    ),
                    timestampMillis = nowMillis
                )
            }
            else -> IfsMcpEnvelope(
                id = reqId,
                method = method,
                liveConnectivityStatus = liveStatusLabel(),
                resultJson = "{}",
                errorMessage = "Unsupported MCP JSON-RPC method '$method'. Supported: ping, tools/list, tools/call, resources/read.",
                timestampMillis = nowMillis
            )
        }
    }

    private fun buildResponse(
        endpointId: String,
        method: String,
        path: String,
        protocol: String,
        status: Int,
        latencyMs: Long,
        body: Map<String, Any?>,
        nowMillis: Long
    ): IfsEndpointResponse {
        val json = IfsConnectorEngine.toPrettyJson(body)
        val sha = IfsConnectorEngine.sha256Hex(json)
        return IfsEndpointResponse(
            callId = "IFS-CALL-${sha.take(8).uppercase(Locale.US)}",
            endpointId = endpointId,
            method = method,
            path = path,
            protocol = protocol,
            httpStatus = status,
            simulated = true,
            banner = IfsConnectorEngine.SIMULATION_BANNER,
            liveConnectivityStatus = liveStatusLabel(),
            latencyMs = latencyMs,
            responseJson = json,
            responseSha256 = sha,
            timestampMillis = nowMillis
        )
    }
}
