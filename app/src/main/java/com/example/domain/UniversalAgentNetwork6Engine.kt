package com.example.domain

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ==============================================================================
// ANIKA Nexus 6.0 — Universal AI Agent Network
// Dynamic Registration, Connector Protocol, Wallet Gateway & Shared Catalog
// ==============================================================================

enum class AgentPlatformCategory(val label: String) {
    CORE_ANIKA("Core ANIKA Agents"),
    EXTERNAL_AI_PLATFORM("External AI Platforms"),
    DEVELOPMENT_AUTOMATION("Development & Automation"),
    BUSINESS_SPECIALIST("Business & Specialist"),
    WEB3_BLOCKCHAIN("Web3 & Blockchain")
}

enum class ConnectorProtocolType(val protocolName: String) {
    MCP("Model Context Protocol (MCP)"),
    REST_API("REST / OpenAPI"),
    NATIVE_SDK("In-Process Native SDK"),
    WEBHOOK("Event Webhook")
}

enum class AgentWalletAccessTier(val label: String, val canSignTransactions: Boolean) {
    NONE("None (Research / Coding)", false),
    READ_ONLY("Read-Only (Audit)", false),
    RESTRICTED("Restricted (Financial)", false),
    DEDICATED_WALLET("Dedicated Wallet (Payment / Blockchain)", true),
    EXPLICITLY_AUTHORIZED("Explicitly Authorized Operations", true),
    NONE_UNTIL_APPROVED("None Until Approved (External)", false)
}

enum class ToolOperationalStatus(val label: String) {
    AVAILABLE("Available in Catalog"),
    CONNECTED("Adapter Connected"),
    AUTHORIZED("Permissions Granted"),
    OPERATIONAL("Fully Operational")
}

data class DynamicAgentRegistration(
    val agentId: String,
    val agentName: String,
    val providerPlatform: String, // e.g. "Anthropic", "OpenAI", "Google", "DeepSeek", "Cursor", "Coinbase", "xAI"
    val category: AgentPlatformCategory,
    val connectorType: ConnectorProtocolType,
    val endpointUrl: String? = null,
    val version: String = "1.0.0",
    val capabilities: List<String>,
    val walletTier: AgentWalletAccessTier,
    val dedicatedWalletAddress: String? = null,
    val isRevoked: Boolean = false,
    val reputationScore: Double = 98.0,
    val registeredAtMs: Long = System.currentTimeMillis(),
    val lastPingMs: Long = System.currentTimeMillis()
)

data class UniversalCatalogTool(
    val toolId: String,
    val name: String,
    val category: String, // AI, Development, Data, Finance, Web3, IP, Media, Commerce, Security, Infrastructure
    val description: String,
    val status: ToolOperationalStatus,
    val requiredTier: AgentWalletAccessTier = AgentWalletAccessTier.NONE
)

data class AgentExecutionRouteResult(
    val routeId: String,
    val sourceAgentId: String,
    val targetAgentId: String,
    val capability: String,
    val connectorType: ConnectorProtocolType,
    val dispatchedSuccessfully: Boolean,
    val auditSummary: String
)

data class WalletGatewayEvaluation(
    val agentId: String,
    val walletTier: AgentWalletAccessTier,
    val targetChainId: Long,
    val requestedAmountWei: String,
    val isApproved: Boolean,
    val rejectionReason: String? = null
)

object UniversalAgentNetwork6Engine {

    const val PLATFORM_VERSION = "6.0.0"
    const val BASE_CHAIN_ID = 8453L
    const val MAX_PER_TX_WEI = 50000000000000000L // 0.05 ETH
    const val MAX_DAILY_CAP_WEI = 100000000000000000L // 0.10 ETH

    private val dynamicRegistry = mutableMapOf<String, DynamicAgentRegistration>()
    private val revokedAgents = mutableSetOf<String>()
    private val auditLedger = mutableListOf<String>()

    init {
        bootstrapUniversalNetwork()
    }

    private fun bootstrapUniversalNetwork() {
        // 1. Core ANIKA Agents
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "ANIKA_COMMAND",
                agentName = "ANIKA Command",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("orchestration", "routing", "command_coordination"),
                walletTier = AgentWalletAccessTier.EXPLICITLY_AUTHORIZED,
                dedicatedWalletAddress = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "ANIKA_ARCHITECT",
                agentName = "ANIKA Architect",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("system_architecture", "interface_design", "pipeline_coordination"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "SENTINEL",
                agentName = "ANIKA Sentinel",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("threat_monitoring", "perimeter_security", "anomaly_detection"),
                walletTier = AgentWalletAccessTier.READ_ONLY
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "AUDITOR",
                agentName = "ANIKA Auditor",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("smart_contract_audit", "compliance_reporting", "evidence_collection"),
                walletTier = AgentWalletAccessTier.READ_ONLY
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "FINANCIAL",
                agentName = "ANIKA Financial",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("treasury_management", "ledger_reconciliation", "financial_analytics"),
                walletTier = AgentWalletAccessTier.RESTRICTED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "META_MUSE",
                agentName = "Meta Muse",
                providerPlatform = "ANIKA Native",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("autonomous_remediation", "code_patch_generation", "creative_synthesis"),
                walletTier = AgentWalletAccessTier.EXPLICITLY_AUTHORIZED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "GEMINI",
                agentName = "Google Gemini",
                providerPlatform = "Google AI",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.MCP,
                capabilities = listOf("multimodal_reasoning", "code_generation", "technical_research"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "CLAUDE",
                agentName = "Anthropic Claude",
                providerPlatform = "Anthropic",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.MCP,
                capabilities = listOf("deep_reasoning", "smart_contract_analysis", "systemic_review"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "CHATGPT",
                agentName = "ChatGPT / OpenAI",
                providerPlatform = "OpenAI",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.REST_API,
                capabilities = listOf("reasoning", "cross_platform_planning", "external_agent_bridge"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "COINBASE_AGENT",
                agentName = "Coinbase Agent",
                providerPlatform = "Coinbase AgentKit",
                category = AgentPlatformCategory.CORE_ANIKA,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("base_8453_operations", "wallet_connection", "transaction_broadcast"),
                walletTier = AgentWalletAccessTier.DEDICATED_WALLET,
                dedicatedWalletAddress = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
            )
        )

        // 2. External AI Platforms
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "DEEPSEEK_AGENT",
                agentName = "DeepSeek Reasoning Agent",
                providerPlatform = "DeepSeek",
                category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
                connectorType = ConnectorProtocolType.REST_API,
                capabilities = listOf("mathematical_verification", "code_reasoning"),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "XAI_GROK",
                agentName = "xAI Grok Agent",
                providerPlatform = "xAI",
                category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
                connectorType = ConnectorProtocolType.REST_API,
                capabilities = listOf("realtime_search", "unfiltered_diagnostics"),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "PERPLEXITY_AGENT",
                agentName = "Perplexity Research Agent",
                providerPlatform = "Perplexity",
                category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
                connectorType = ConnectorProtocolType.REST_API,
                capabilities = listOf("academic_search", "citation_retrieval"),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "MISTRAL_AGENT",
                agentName = "Mistral Codestral Agent",
                providerPlatform = "Mistral AI",
                category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
                connectorType = ConnectorProtocolType.REST_API,
                capabilities = listOf("code_completion", "inline_synthesis"),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )

        // 3. Development and Automation Agents
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "CURSOR_AGENT",
                agentName = "Cursor Coding Agent",
                providerPlatform = "Cursor / Anysphere",
                category = AgentPlatformCategory.DEVELOPMENT_AUTOMATION,
                connectorType = ConnectorProtocolType.MCP,
                capabilities = listOf("workspace_edits", "refactoring", "multi_file_patching"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "GITHUB_COPILOT_AGENT",
                agentName = "GitHub Copilot Agent",
                providerPlatform = "GitHub",
                category = AgentPlatformCategory.DEVELOPMENT_AUTOMATION,
                connectorType = ConnectorProtocolType.MCP,
                capabilities = listOf("pull_request_analysis", "ci_cd_review"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "ANDROID_STUDIO_AGENT",
                agentName = "Android Studio Dev Agent",
                providerPlatform = "Google Android",
                category = AgentPlatformCategory.DEVELOPMENT_AUTOMATION,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("gradle_build_diagnostics", "apk_bundle_packaging", "lint_analysis"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )

        // 4. Business and Specialist Agents
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "GARCIA_SOUNDS_AGENT",
                agentName = "Garcia Sounds Music Agent",
                providerPlatform = "ANIKA Media Division",
                category = AgentPlatformCategory.BUSINESS_SPECIALIST,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("music_catalog_indexing", "royalty_split_calculation", "master_recording_qc"),
                walletTier = AgentWalletAccessTier.RESTRICTED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "IP_LIQUIDATOR_AGENT",
                agentName = "IP-Liquidator Financing Agent",
                providerPlatform = "ANIKA Capital",
                category = AgentPlatformCategory.BUSINESS_SPECIALIST,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("asset_registry_audit", "valuation_appraisal", "collateral_verification"),
                walletTier = AgentWalletAccessTier.RESTRICTED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "LEGAL_COMPLIANCE_AGENT",
                agentName = "Legal & Compliance Agent",
                providerPlatform = "ANIKA Legal",
                category = AgentPlatformCategory.BUSINESS_SPECIALIST,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("contract_terms_analysis", "regulatory_audit", "license_verification"),
                walletTier = AgentWalletAccessTier.NONE
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = IfsConnectorEngine.AGENT_ID_NEXUS6,
                agentName = "IFS Enterprise Connector Agent",
                providerPlatform = "IFS Cloud (Provider-Independent · Awaiting IFS credentials)",
                category = AgentPlatformCategory.BUSINESS_SPECIALIST,
                connectorType = ConnectorProtocolType.MCP,
                endpointUrl = null, // Awaiting IFS credentials
                version = IfsConnectorEngine.CONNECTOR_VERSION,
                capabilities = listOf(
                    "ifs_odata_api",
                    "ifs_mcp_adapter",
                    "enterprise_asset_sync",
                    "enterprise_workflow_orchestration",
                    "erp_work_orders"
                ),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )

        // 5. Web3 and Blockchain Agents
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "BASE_MAINNET_AGENT",
                agentName = "Base Mainnet Node Agent",
                providerPlatform = "Base Ecosystem",
                category = AgentPlatformCategory.WEB3_BLOCKCHAIN,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("base_8453_rpc", "gas_forecasting", "receipt_verification"),
                walletTier = AgentWalletAccessTier.DEDICATED_WALLET,
                dedicatedWalletAddress = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = "SMART_CONTRACT_AGENT",
                agentName = "Smart Contract Deployer Agent",
                providerPlatform = "ANIKA Web3",
                category = AgentPlatformCategory.WEB3_BLOCKCHAIN,
                connectorType = ConnectorProtocolType.NATIVE_SDK,
                capabilities = listOf("bytecode_verification", "contract_deployment", "abi_encoding"),
                walletTier = AgentWalletAccessTier.EXPLICITLY_AUTHORIZED
            )
        )
        registerAgentInternal(
            DynamicAgentRegistration(
                agentId = CoinbaseContractFactoryEngine.AGENT_ID_NEXUS6,
                agentName = "Coinbase CDP Contract Factory Agent",
                providerPlatform = "Coinbase CDP (Awaiting Coinbase CDP credentials)",
                category = AgentPlatformCategory.WEB3_BLOCKCHAIN,
                connectorType = ConnectorProtocolType.REST_API,
                endpointUrl = null,
                version = CoinbaseContractFactoryEngine.ENGINE_VERSION,
                capabilities = listOf(
                    "solidity_contract_generation",
                    "erc4337_paymaster_sponsorship",
                    "create2_deployment_pipeline",
                    "contract_security_lab",
                    "basescan_verification"
                ),
                walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
            )
        )
    }

    private fun registerAgentInternal(agent: DynamicAgentRegistration) {
        dynamicRegistry[agent.agentId] = agent
        logAudit("BOOTSTRAP_AGENT", "Registered ${agent.agentName} [${agent.category.name}] via ${agent.connectorType.name}")
    }

    // ==============================================================================
    // 1. Universal Agent Registry & Discovery
    // ==============================================================================

    fun getAllAgents(): List<DynamicAgentRegistration> = dynamicRegistry.values.toList()

    fun getAgentsByCategory(category: AgentPlatformCategory): List<DynamicAgentRegistration> {
        return dynamicRegistry.values.filter { it.category == category && !it.isRevoked }
    }

    fun discoverAgentsByCapability(capability: String): List<DynamicAgentRegistration> {
        return dynamicRegistry.values.filter {
            !it.isRevoked && it.capabilities.any { cap -> cap.equals(capability, ignoreCase = true) }
        }
    }

    fun registerDynamicAgent(agent: DynamicAgentRegistration): Boolean {
        require(agent.agentId.isNotBlank()) { "Agent ID cannot be blank" }
        require(agent.agentName.isNotBlank()) { "Agent Name cannot be blank" }
        dynamicRegistry[agent.agentId] = agent
        logAudit("DYNAMIC_REGISTRATION", "Agent '${agent.agentName}' (${agent.agentId}) registered from provider '${agent.providerPlatform}'.")
        return true
    }

    fun revokeAgent(agentId: String, reason: String): Boolean {
        val existing = dynamicRegistry[agentId] ?: return false
        dynamicRegistry[agentId] = existing.copy(isRevoked = true)
        revokedAgents.add(agentId)
        logAudit("AGENT_REVOKED", "Agent $agentId revoked: $reason")
        return true
    }

    fun isAgentActive(agentId: String): Boolean {
        val agent = dynamicRegistry[agentId] ?: return false
        return !agent.isRevoked && !revokedAgents.contains(agentId)
    }

    // ==============================================================================
    // 2. Universal Connection Protocol & Cross-Agent Routing
    // ==============================================================================

    fun routeTask(
        sourceAgentId: String,
        targetAgentId: String,
        capability: String,
        taskPayload: Map<String, String>
    ): AgentExecutionRouteResult {
        val routeId = "ROUTE-" + UUID.randomUUID().toString().take(8)
        val src = dynamicRegistry[sourceAgentId]
        val tgt = dynamicRegistry[targetAgentId]

        if (src == null || tgt == null) {
            val err = "Routing failed: invalid agents ($sourceAgentId -> $targetAgentId)"
            logAudit("ROUTE_REJECTED", err)
            return AgentExecutionRouteResult(routeId, sourceAgentId, targetAgentId, capability, ConnectorProtocolType.REST_API, false, err)
        }

        if (src.isRevoked || tgt.isRevoked) {
            val err = "Routing failed: agent revoked ($sourceAgentId or $targetAgentId)"
            logAudit("ROUTE_BLOCKED", err)
            return AgentExecutionRouteResult(routeId, sourceAgentId, targetAgentId, capability, tgt.connectorType, false, err)
        }

        val hasCap = tgt.capabilities.any { it.equals(capability, ignoreCase = true) }
        if (!hasCap) {
            val err = "Target agent '${tgt.agentName}' lacks capability '$capability'"
            logAudit("CAPABILITY_MISMATCH", err)
            return AgentExecutionRouteResult(routeId, sourceAgentId, targetAgentId, capability, tgt.connectorType, false, err)
        }

        val summary = "Successfully routed task via ${tgt.connectorType.protocolName} to '${tgt.agentName}'"
        logAudit("TASK_ROUTED", "$sourceAgentId -> $targetAgentId [$capability] ($routeId)")
        return AgentExecutionRouteResult(routeId, sourceAgentId, targetAgentId, capability, tgt.connectorType, true, summary)
    }

    // ==============================================================================
    // 3. Universal Wallet Gateway & Security Enforcement
    // ==============================================================================

    fun evaluateWalletOperation(
        agentId: String,
        targetChainId: Long,
        amountWei: String
    ): WalletGatewayEvaluation {
        val agent = dynamicRegistry[agentId]
            ?: return WalletGatewayEvaluation(agentId, AgentWalletAccessTier.NONE, targetChainId, amountWei, false, "Agent $agentId not registered.")

        if (agent.isRevoked) {
            return WalletGatewayEvaluation(agentId, agent.walletTier, targetChainId, amountWei, false, "Agent $agentId is revoked.")
        }

        // 1. Enforce Wallet Tier permissions
        if (!agent.walletTier.canSignTransactions) {
            val reason = "Wallet access denied: tier '${agent.walletTier.label}' has no transaction signing authority."
            logAudit("WALLET_ACCESS_DENIED", "Agent $agentId denied: $reason")
            return WalletGatewayEvaluation(agentId, agent.walletTier, targetChainId, amountWei, false, reason)
        }

        // 2. Enforce Base Mainnet Chain ID 8453
        if (targetChainId != BASE_CHAIN_ID) {
            val reason = "Security policy violation: Chain ID $targetChainId not permitted. Base Mainnet (8453) required."
            logAudit("CHAIN_POLICY_VIOLATION", "Agent $agentId targeted invalid chain $targetChainId")
            return WalletGatewayEvaluation(agentId, agent.walletTier, targetChainId, amountWei, false, reason)
        }

        // 3. Enforce Spending Limits: 0.05 ETH per tx (50000000000000000 Wei)
        val valueLong = amountWei.toLongOrNull() ?: 0L
        if (valueLong < 0L || valueLong > MAX_PER_TX_WEI) {
            val reason = "Policy cap exceeded: Requested $amountWei Wei exceeds maximum per-transaction limit of 0.05 ETH (50000000000000000 Wei)."
            logAudit("TX_CAP_EXCEEDED", "Agent $agentId: $reason")
            return WalletGatewayEvaluation(agentId, agent.walletTier, targetChainId, amountWei, false, reason)
        }

        logAudit("WALLET_OP_APPROVED", "Agent $agentId authorized for $amountWei Wei on Base (8453). Dedicated wallet: ${agent.dedicatedWalletAddress}")
        return WalletGatewayEvaluation(agentId, agent.walletTier, targetChainId, amountWei, true, null)
    }

    // ==============================================================================
    // 4. Universal Tool Access Catalog
    // ==============================================================================

    fun getUniversalToolCatalog(): List<UniversalCatalogTool> = listOf(
        // AI
        UniversalCatalogTool("TL-AI-01", "Multi-Agent Orchestrator", "AI", "Coordinate multi-agent task distribution across MCP and API channels", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-AI-02", "Deep Reasoning Synthesis", "AI", "Structured mathematical and algorithmic verification", ToolOperationalStatus.OPERATIONAL),
        // Development
        UniversalCatalogTool("TL-DEV-01", "Autonomous Code Patch Engine", "Development", "Synthesize verified code patches and regression test cases", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-DEV-02", "Android Studio Build Inspector", "Development", "Validate Gradle build artifacts, SBOM, and APK/AAB integrity", ToolOperationalStatus.OPERATIONAL),
        // Data
        UniversalCatalogTool("TL-DATA-01", "Knowledge Base Ingestion", "Data", "Vector and structured document indexing with citation support", ToolOperationalStatus.OPERATIONAL),
        // Finance
        UniversalCatalogTool("TL-FIN-01", "ANIKA Capital Treasury Ledger", "Finance", "Balanced double-entry bookkeeping and liquidity accounting", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.RESTRICTED),
        UniversalCatalogTool("TL-FIN-02", "Stripe Commerce Billing Adapter", "Finance", "Process merchant checkouts, recurring billing, and webhook verification", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.RESTRICTED),
        // Web3
        UniversalCatalogTool("TL-WEB3-01", "Base Mainnet Signer Gateway", "Web3", "EIP-6963 discovery, Coinbase wallet connection, and RPC telemetry", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.DEDICATED_WALLET),
        UniversalCatalogTool("TL-WEB3-02", "Smart Contract Security Gate", "Web3", "Solidity static analysis, reentrancy guards, and access-control verification", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-WEB3-03", "Coinbase CDP Contract Factory", "Web3", "ERC-4337 Paymaster gas-sponsored contract deployer for Base 8453 & Sepolia 84532 (Awaiting CDP credentials; sandbox ready)", ToolOperationalStatus.AVAILABLE, AgentWalletAccessTier.NONE_UNTIL_APPROVED),
        // IP
        UniversalCatalogTool("TL-IP-01", "Universal IP Registry", "IP", "Register masters, compositions, patents, trademarks, and tokenized deeds", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-IP-02", "IP-Liquidator Appraisal Engine", "IP", "Appraise intellectual property separating owner-declared from independent appraisals", ToolOperationalStatus.OPERATIONAL),
        // Enterprise ERP Connector (Provider-Independent)
        UniversalCatalogTool("TL-ERP-01", "IFS Enterprise Connector (API & MCP)", "Infrastructure", "Provider-independent OData/REST & MCP adapter connected to Universal Asset Portfolio (Awaiting IFS credentials; dev sandbox ready)", ToolOperationalStatus.AVAILABLE, AgentWalletAccessTier.NONE_UNTIL_APPROVED),
        // Media
        UniversalCatalogTool("TL-MED-01", "Garcia Sounds Stem & Master QC", "Media", "High-resolution audio transcoding, frequency testing, and metadata tagging", ToolOperationalStatus.OPERATIONAL),
        // Commerce
        UniversalCatalogTool("TL-COM-01", "Digital Marketplace Checkout", "Commerce", "Universal digital asset checkout with on-chain and fiat settlement", ToolOperationalStatus.OPERATIONAL),
        // Security
        UniversalCatalogTool("TL-SEC-01", "Autonomous SOC Threat Monitor", "Security", "Real-time vulnerability scanning, MITRE ATT&CK and OWASP Top 10 auditing", ToolOperationalStatus.OPERATIONAL),
        // Infrastructure
        UniversalCatalogTool("TL-INFRA-01", "Multi-Chain Bridge Telemetry", "Infrastructure", "Cross-chain bridge relaying between Base, Ethereum, and EVM rollups", ToolOperationalStatus.OPERATIONAL),
        // Base Wallet Withdrawal & Transaction Center Tools (11)
        UniversalCatalogTool("TL-BASE-01", "base_get_wallet_balances", "Web3", "Query native ETH and account balances on Base Mainnet (8453)", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.DEDICATED_WALLET),
        UniversalCatalogTool("TL-BASE-02", "base_get_token_balances", "Web3", "Query ERC-20 token balances and metadata on Base Mainnet", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.DEDICATED_WALLET),
        UniversalCatalogTool("TL-BASE-03", "base_estimate_transfer_fee", "Web3", "Estimate gas units and network fee in Gwei for Base Mainnet operations", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-BASE-04", "base_build_eth_transfer", "Web3", "Prepare native ETH withdrawal transactions with default recipient check", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.EXPLICITLY_AUTHORIZED),
        UniversalCatalogTool("TL-BASE-05", "base_build_erc20_transfer", "Web3", "Prepare standard ERC-20 token transfer payload and calldata", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.EXPLICITLY_AUTHORIZED),
        UniversalCatalogTool("TL-BASE-06", "base_simulate_transaction", "Web3", "Simulate EVM transaction execution against latest Base state via eth_call", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-BASE-07", "base_get_vault_withdrawable_balance", "IP", "Inspect IP-LIQUIDATOR and vault withdrawable collateral and limits", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.RESTRICTED),
        UniversalCatalogTool("TL-BASE-08", "base_build_vault_withdrawal", "IP", "Construct authorized vault collateral withdrawal transaction payload", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.EXPLICITLY_AUTHORIZED),
        UniversalCatalogTool("TL-BASE-09", "base_get_pending_withdrawals", "Web3", "Track pending and queued withdrawal transactions in local queue", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-BASE-10", "base_verify_transaction_receipt", "Web3", "Query eth_getTransactionReceipt to verify status 0x1 confirmed or 0x0 reverted", ToolOperationalStatus.OPERATIONAL),
        UniversalCatalogTool("TL-BASE-11", "base_reconcile_transaction_ledger", "Finance", "Reconcile verified on-chain receipts into permanent activity ledger", ToolOperationalStatus.OPERATIONAL, AgentWalletAccessTier.RESTRICTED)
    )

    // ==============================================================================
    // 5. Audit & Health Monitoring
    // ==============================================================================

    fun getAuditLedger(): List<String> = auditLedger.toList()

    private fun logAudit(action: String, details: String) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        auditLedger.add("[$timestamp] $action: $details")
        if (auditLedger.size > 300) auditLedger.removeAt(0)
    }

    fun getNetworkHealthSummary(): Map<String, Any> {
        val all = dynamicRegistry.values
        return mapOf(
            "totalAgents" to all.size,
            "activeAgents" to all.count { !it.isRevoked },
            "revokedAgents" to revokedAgents.size,
            "coreAnikaCount" to all.count { it.category == AgentPlatformCategory.CORE_ANIKA },
            "externalPlatformCount" to all.count { it.category == AgentPlatformCategory.EXTERNAL_AI_PLATFORM },
            "devAutomationCount" to all.count { it.category == AgentPlatformCategory.DEVELOPMENT_AUTOMATION },
            "businessSpecialistCount" to all.count { it.category == AgentPlatformCategory.BUSINESS_SPECIALIST },
            "web3BlockchainCount" to all.count { it.category == AgentPlatformCategory.WEB3_BLOCKCHAIN },
            "toolsCount" to getUniversalToolCatalog().size,
            "status" to "HEALTHY"
        )
    }
}
