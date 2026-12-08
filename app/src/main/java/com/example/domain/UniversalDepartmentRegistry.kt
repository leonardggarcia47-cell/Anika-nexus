package com.example.domain

// ==============================================================================
// ANIKA NEXUS — Universal Agent Network Department Registry
// All 8 organizational departments and all 70 explicitly named agents, each with
// unique ID, profile, protocol bindings (MCP/A2A/REST/JSON-RPC), RBAC role,
// non-autonomous wallet access tier, shared tool permissions, and event bus subscriptions.
// ==============================================================================

enum class AgentDepartment(
    val code: String,
    val label: String,
    val mission: String
) {
    EXECUTIVE_INTELLIGENCE("EXEC", "Executive Intelligence", "Strategic orchestration, founder briefings, project coordination & compliance oversight"),
    FINANCIAL_INTELLIGENCE("FIN", "Financial Intelligence", "ANIKA Capital, treasury, Coinbase ops, market research, risk & double-entry reporting"),
    WEB3_BLOCKCHAIN("WEB3", "Web3 & Blockchain", "Solidity contracts, ERC-4337 paymaster, NFTs, Base 8453/84532 verification & wallet routing"),
    UNIVERSAL_ASSET_MANAGEMENT("UAM", "Universal Asset Management", "1:1:1 physical/digital/NFT identity, valuation separation, provenance, licensing & collateral"),
    AI_RESEARCH_DEV("AIRD", "AI Research & Development", "Multi-model integration, MCP/A2A protocols, knowledge graphs, engineering & QA"),
    MUSIC_ENTERTAINMENT("MEDIA", "Music & Entertainment", "Garcia Sounds, Suno catalog, audio mastering, motion picture scripts, video & music NFTs"),
    ENTERPRISE_OPERATIONS("ENT", "Enterprise Operations", "IFS Cloud connector, document filing, email ops, e-signatures, contracts & records"),
    EDUCATION_RESEARCH("EDU", "Education & Research", "Marine biology, giant clam & pearl research, conservation, nonprofit & grant development")
}

enum class NexusEventType(val label: String, val topic: String) {
    ASSET_CREATED("Asset Created", "asset.created"),
    ASSET_MODIFIED("Asset Modified", "asset.modified"),
    VALUATION_UPDATED("Valuation Updated", "asset.valuation_updated"),
    NFT_MINTED("NFT Minted", "web3.nft_minted"),
    CONTRACT_DEPLOYED("Contract Deployed", "web3.contract_deployed"),
    BLOCKCHAIN_TRANSACTION("Blockchain Transaction", "web3.transaction"),
    OWNERSHIP_UPDATED("Ownership Updated", "asset.ownership_updated"),
    LICENSING_CHANGED("Licensing Changed", "asset.licensing_changed"),
    ROYALTY_PAYMENT("Royalty Payment", "finance.royalty_payment"),
    DOCUMENT_UPLOADED("Document Uploaded", "enterprise.document_uploaded"),
    AGENT_TASK_COMPLETED("Agent Task Completed", "agent.task_completed"),
    EXTERNAL_PROVIDER_SYNC("External Provider Sync", "gateway.provider_sync")
}

enum class AgentRuntimeStatus(val label: String) {
    OPERATIONAL("Operational"),
    AWAITING_PROVIDER_CREDENTIALS("Awaiting Credentials"),
    PAUSED("Paused")
}

data class DepartmentAgentManifest(
    val agentId: String,
    val displayName: String,
    val department: AgentDepartment,
    val summary: String,
    val protocols: List<String> = listOf("A2A", "MCP", "REST", "EVENT_BUS"),
    val minRole: NexusRole = NexusRole.READ_ONLY_VIEWER,
    val walletTier: AgentWalletAccessTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED,
    val portfolioAccess: String = "READ_AUTHORIZED",
    val subscribedEvents: Set<NexusEventType> = emptySet(),
    val assignedToolNames: List<String> = emptyList(),
    val requiresExternalProviderId: String? = null,
    val autonomousExecutionAllowed: Boolean = false // Hard guardrail: privileged actions require Founder + MFA
) {
    fun runtimeStatus(connectedProviderIds: Set<String>, emergencyPause: Boolean): AgentRuntimeStatus = when {
        emergencyPause -> AgentRuntimeStatus.PAUSED
        requiresExternalProviderId != null && requiresExternalProviderId !in connectedProviderIds ->
            AgentRuntimeStatus.AWAITING_PROVIDER_CREDENTIALS
        else -> AgentRuntimeStatus.OPERATIONAL
    }
}

object UniversalDepartmentRegistry {

    private fun a(
        dept: AgentDepartment,
        num: Int,
        name: String,
        summary: String,
        events: Set<NexusEventType>,
        tools: List<String> = emptyList(),
        role: NexusRole = NexusRole.AI_AGENT_AUDITOR,
        portfolioAccess: String = "READ_AUTHORIZED",
        providerId: String? = null,
        protocols: List<String> = listOf("A2A", "MCP", "REST", "EVENT_BUS")
    ) = DepartmentAgentManifest(
        agentId = "AGT-${dept.code}-${num.toString().padStart(2, '0')}",
        displayName = name,
        department = dept,
        summary = summary,
        protocols = protocols,
        minRole = role,
        walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED,
        portfolioAccess = portfolioAccess,
        subscribedEvents = events,
        assignedToolNames = tools,
        requiresExternalProviderId = providerId,
        autonomousExecutionAllowed = false
    )

    val ALL_AGENTS: List<DepartmentAgentManifest> = listOf(
        // 1. Executive Intelligence (6)
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 1, "ANIKA Executive Director", "Coordinates all 8 departments, KPI telemetry, and founder priorities.", NexusEventType.entries.toSet(), listOf("system_inspect_architecture"), NexusRole.FOUNDER_ADMIN, "READ_WRITE_GATED"),
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 2, "Founder Assistant", "Prepares executive briefs, approval queues, and leonardg.base.eth summaries.", setOf(NexusEventType.AGENT_TASK_COMPLETED, NexusEventType.DOCUMENT_UPLOADED, NexusEventType.EXTERNAL_PROVIDER_SYNC), role = NexusRole.FOUNDER_ADMIN),
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 3, "Operations Director", "Tracks cross-department SLAs, workflow dependencies, and error recovery.", setOf(NexusEventType.AGENT_TASK_COMPLETED, NexusEventType.EXTERNAL_PROVIDER_SYNC, NexusEventType.ASSET_MODIFIED)),
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 4, "Strategic Research Agent", "Synthesizes market, IP, and partnership opportunities with source citations.", setOf(NexusEventType.VALUATION_UPDATED, NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 5, "Project Management Agent", "Maintains roadmaps, milestones, task delegations, and blocker status.", setOf(NexusEventType.AGENT_TASK_COMPLETED, NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EXECUTIVE_INTELLIGENCE, 6, "Compliance Coordination Agent", "Monitors audit trails, MFA approvals, policy caps, and legal gates.", setOf(NexusEventType.OWNERSHIP_UPDATED, NexusEventType.CONTRACT_DEPLOYED, NexusEventType.LICENSING_CHANGED), role = NexusRole.FOUNDER_ADMIN),

        // 2. Financial Intelligence (9)
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 1, "ANIKA Capital Agent", "Coordinates capital structuring, valuation workbenches, and financing workflows.", setOf(NexusEventType.VALUATION_UPDATED, NexusEventType.ROYALTY_PAYMENT), role = NexusRole.TREASURY_OPERATOR),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 2, "Coinbase Operations Agent", "Reconciles authorized Coinbase account telemetry (strictly separated from CDP deploy).", setOf(NexusEventType.BLOCKCHAIN_TRANSACTION), providerId = "coinbase_account"),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 3, "Cryptocurrency Research Agent", "Analyzes Base L2 ecosystems, ETH gas trends, and digital-asset metrics.", setOf(NexusEventType.BLOCKCHAIN_TRANSACTION, NexusEventType.EXTERNAL_PROVIDER_SYNC)),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 4, "Equities Research Agent", "Tracks public equities research notes clearly tagged as analysis.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC)),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 5, "Bonds and Fixed Income Agent", "Monitors fixed-income benchmarks, yield curves, and treasury duration.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC)),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 6, "Portfolio Analysis Agent", "Computes separate owner-declared, appraised, and market totals across assets.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.VALUATION_UPDATED)),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 7, "Treasury Agent", "Prepares policy-capped (0.05 ETH/tx · 0.10 ETH/24h) payouts for founder approval.", setOf(NexusEventType.ROYALTY_PAYMENT, NexusEventType.BLOCKCHAIN_TRANSACTION), role = NexusRole.TREASURY_OPERATOR),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 8, "Risk Monitoring Agent", "Audits LTV thresholds, concentration exposure, and spending cap proximity.", setOf(NexusEventType.VALUATION_UPDATED, NexusEventType.BLOCKCHAIN_TRANSACTION)),
        a(AgentDepartment.FINANCIAL_INTELLIGENCE, 9, "Financial Reporting Agent", "Compiles double-entry balance sheets, income statements, and royalty schedules.", setOf(NexusEventType.ROYALTY_PAYMENT, NexusEventType.VALUATION_UPDATED, NexusEventType.ASSET_MODIFIED)),

        // 3. Web3 and Blockchain (10)
        a(AgentDepartment.WEB3_BLOCKCHAIN, 1, "Smart Contract Architect", "Designs OpenZeppelin v5 contract architectures and 48h timelock upgrade plans.", setOf(NexusEventType.CONTRACT_DEPLOYED), listOf("cdp_generate_solidity_contract")),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 2, "Solidity Development Agent", "Generates ERC-20, ERC-721, ERC-1155, splitter, vault, and deed contracts.", setOf(NexusEventType.CONTRACT_DEPLOYED), listOf("cdp_generate_solidity_contract")),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 3, "Contract Security Agent", "Runs static security lab scans, tx.origin/reentrancy checks, and royalty caps.", setOf(NexusEventType.CONTRACT_DEPLOYED), listOf("cdp_run_contract_security_lab"), role = NexusRole.AI_AGENT_AUDITOR),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 4, "Deployment Agent", "Stages 12-step CREATE2 deployments; requires Founder + MFA + wallet signature.", setOf(NexusEventType.CONTRACT_DEPLOYED), listOf("cdp_stage_sponsored_deployment"), role = NexusRole.TREASURY_OPERATOR, providerId = "coinbase_cdp"),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 5, "NFT Generation Agent", "Builds 1:1:1 asset-backed ERC-721 & multi-edition ERC-1155 metadata manifests.", setOf(NexusEventType.NFT_MINTED, NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 6, "Tokenization Agent", "Links Universal Asset IDs to compliance-gated fractional unit specifications.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.CONTRACT_DEPLOYED)),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 7, "Base Network Agent", "Monitors live Base Mainnet (8453) and Base Sepolia (84532) JSON-RPC health.", setOf(NexusEventType.BLOCKCHAIN_TRANSACTION), protocols = listOf("JSON_RPC", "A2A", "MCP", "EVENT_BUS")),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 8, "Wallet Integration Agent", "Manages authorized Coinbase Smart Wallet, external EIP-1193, and WalletConnect flows.", setOf(NexusEventType.BLOCKCHAIN_TRANSACTION)),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 9, "Paymaster Agent", "Tracks ERC-4337 sponsorship budgets, per-tx caps, and user vs sponsor gas fees.", setOf(NexusEventType.CONTRACT_DEPLOYED, NexusEventType.BLOCKCHAIN_TRANSACTION), listOf("cdp_check_gas_sponsorship", "cdp_simulate_bundler_rpc", "cdp_activate_live_paymaster"), providerId = "coinbase_cdp"),
        a(AgentDepartment.WEB3_BLOCKCHAIN, 10, "Blockchain Verification Agent", "Verifies real 66-char tx hashes, contract addresses, and BaseScan source GUIDs.", setOf(NexusEventType.CONTRACT_DEPLOYED, NexusEventType.NFT_MINTED, NexusEventType.BLOCKCHAIN_TRANSACTION), providerId = "basescan_api"),

        // 4. Universal Asset Management (8)
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 1, "Physical Asset Registry Agent", "Maintains unique serials, dimensions, weights, and photo digests.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.ASSET_MODIFIED), role = NexusRole.IP_CUSTODIAN, portfolioAccess = "READ_WRITE_GATED"),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 2, "Digital Identity Agent", "Assigns deterministic permanent Universal Asset IDs and deduplicates versions.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.ASSET_MODIFIED), role = NexusRole.IP_CUSTODIAN, portfolioAccess = "READ_WRITE_GATED"),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 3, "Asset Valuation Agent", "Enforces strict separation of owner-declared, appraised, and market observations.", setOf(NexusEventType.VALUATION_UPDATED)),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 4, "Provenance Agent", "Appends SHA-256-chained custody, origin, and scientific examination logs.", setOf(NexusEventType.OWNERSHIP_UPDATED, NexusEventType.ASSET_MODIFIED)),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 5, "Licensing Agent", "Manages reproduction, display, commercial, and IP rights scopes independently.", setOf(NexusEventType.LICENSING_CHANGED)),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 6, "Royalty Management Agent", "Audits EIP-2981 bps caps (<=25%) and pull-payment split waterfalls.", setOf(NexusEventType.ROYALTY_PAYMENT, NexusEventType.LICENSING_CHANGED)),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 7, "Collateral Monitoring Agent", "Links IP-Liquidator vaults, lien checks, and collateral positions to assets.", setOf(NexusEventType.VALUATION_UPDATED, NexusEventType.OWNERSHIP_UPDATED)),
        a(AgentDepartment.UNIVERSAL_ASSET_MANAGEMENT, 8, "Asset Documentation Agent", "Verifies every asset links to SHA-256 sealed ownership and supporting documents.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.ASSET_CREATED)),

        // 5. AI Research and Development (10)
        a(AgentDepartment.AI_RESEARCH_DEV, 1, "OpenAI Integration Agent", "Adapter for OpenAI REST endpoints once authorized API credentials are supplied.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC), providerId = "openai_api"),
        a(AgentDepartment.AI_RESEARCH_DEV, 2, "Gemini Integration Agent", "Routes advisory queries through Firebase AI Logic with App Check & failover.", setOf(NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.AI_RESEARCH_DEV, 3, "Claude Integration Agent", "Adapter for Anthropic Claude API endpoints once authorized credentials are supplied.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC), providerId = "anthropic_claude"),
        a(AgentDepartment.AI_RESEARCH_DEV, 4, "MCP Integration Agent", "Discovers and invokes Model Context Protocol tools, resources, and prompts.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC), listOf("ifs_mcp_call_sandbox"), protocols = listOf("MCP", "A2A", "EVENT_BUS")),
        a(AgentDepartment.AI_RESEARCH_DEV, 5, "A2A Network Agent", "Brokers authenticated Agent-to-Agent envelopes and cross-department handoffs.", setOf(NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.AI_RESEARCH_DEV, 6, "Model Evaluation Agent", "Tracks latency, grounding citations, and accuracy across configured models.", setOf(NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.AI_RESEARCH_DEV, 7, "Knowledge Development Agent", "Curates verified records separately from generated analysis and unverified notes.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.AI_RESEARCH_DEV, 8, "Software Engineering Agent", "Assists with code reviews, Kotlin/Solidity modules, and diff inspection.", setOf(NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.AI_RESEARCH_DEV, 9, "Infrastructure Agent", "Tracks Room v10 integrity, Android Keystore stores, and background workers.", setOf(NexusEventType.EXTERNAL_PROVIDER_SYNC)),
        a(AgentDepartment.AI_RESEARCH_DEV, 10, "Quality Assurance Agent", "Verifies regression test coverage, schema seals, and release checklists.", setOf(NexusEventType.AGENT_TASK_COMPLETED, NexusEventType.CONTRACT_DEPLOYED)),

        // 6. Music and Entertainment (11)
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 1, "Anika Music Director", "Directs Garcia Sounds catalog strategy, creative roles, and intro/outro rap direction.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.ROYALTY_PAYMENT)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 2, "Leonard Performance Agent", "Tracks Leonard G. Garcia vocal masters, cuts, ISRC codes, and lead verse credits.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.ASSET_MODIFIED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 3, "Sara Vocal and Hook Agent", "Coordinates hook vocal arrangements, harmonies, and vocal stem versioning.", setOf(NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 4, "Muse Music Production Agent", "Organizes beats, BPM/key sheets, 432/528 Hz tuning specs, and production notes.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 5, "Gemini Sound Effects Agent", "Catalogs foley, transitions, bells, switches, and sound design cues.", setOf(NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 6, "Music Rights Agent", "Links publishing splits, Jumpstr distribution IDs, ISRC/UPC, and mechanical rights.", setOf(NexusEventType.LICENSING_CHANGED, NexusEventType.ROYALTY_PAYMENT)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 7, "Audio Mastering Agent", "Logs loudness, headroom, format conversions, and final master checksums.", setOf(NexusEventType.ASSET_MODIFIED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 8, "Music NFT Agent", "Maps original master recordings to Base 8453 ERC-721 / ERC-1155 NFT drops.", setOf(NexusEventType.NFT_MINTED, NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 9, "Video Production Agent", "Links music videos, H.264/4K renders, and timelines to source audio masters.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 10, "Motion Picture Development Agent", "Coordinates film scripts, scene plans, character arcs, mocap, and animation specs.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.MUSIC_ENTERTAINMENT, 11, "Distribution and Marketing Agent", "Prepares release checklists, press kits, and campaign metadata across platforms.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.NFT_MINTED)),

        // 7. Enterprise Operations (8)
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 1, "IFS Connector Agent", "Provider-independent IFS Cloud OData/REST & MCP asset/work-order adapter.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.EXTERNAL_PROVIDER_SYNC), listOf("ifs_probe_connector_status", "ifs_test_simulated_endpoint", "ifs_map_portfolio_asset", "ifs_activate_live_connection"), providerId = "ifs_cloud", protocols = listOf("ENTERPRISE_ODATA", "MCP", "REST", "A2A")),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 2, "Business Administration Agent", "Tracks LLC governance filings, vendor records, and operational checklists.", setOf(NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 3, "Document Filing Agent", "Seals SHA-256 digests and indexes supporting docs in encrypted Nexus Drive.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.ASSET_CREATED)),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 4, "Email Operations Agent", "Prepares zero-permission mailto drafts and logs delivery once SMTP/OAuth active.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.AGENT_TASK_COMPLETED), providerId = "email_service"),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 5, "Electronic Signature Agent", "Tracks timestamped acknowledgment envelopes and approval routing logs.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.OWNERSHIP_UPDATED), providerId = "esign_provider"),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 6, "Contract Administration Agent", "Links NDAs, licensing deals, and transfer agreements to Universal Asset IDs.", setOf(NexusEventType.LICENSING_CHANGED, NexusEventType.OWNERSHIP_UPDATED)),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 7, "Records Management Agent", "Maintains retention schedules, revision lineage, and tamper-evident archives.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.ASSET_MODIFIED)),
        a(AgentDepartment.ENTERPRISE_OPERATIONS, 8, "Customer Relations Agent", "Organizes partner inquiries, collector dossier exports, and support logs.", setOf(NexusEventType.AGENT_TASK_COMPLETED)),

        // 8. Education and Research (8)
        a(AgentDepartment.EDUCATION_RESEARCH, 1, "Educational Development Agent", "Designs public curriculum modules and registers educational IP assets.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 2, "Scientific Research Agent", "Indexes peer-reviewed citations, lab protocols, and verification records.", setOf(NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 3, "Marine Biology Agent", "Curates coral reef ecology and bivalve taxonomy reference libraries.", setOf(NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 4, "Giant Clam and Pearl Research Agent", "Documents Tridacna gigas & non-nacreous calcareous pearl formation literature.", setOf(NexusEventType.ASSET_CREATED, NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 5, "Conservation Program Agent", "Tracks reef stewardship milestones and CITES compliance documentation.", setOf(NexusEventType.ASSET_MODIFIED, NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 6, "Nonprofit Development Agent", "Supports educational nonprofit charter records, bylaws, and governance docs.", setOf(NexusEventType.DOCUMENT_UPLOADED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 7, "Grant Research Agent", "Logs grant eligibility deadlines, proposal drafts, and sponsor criteria.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.AGENT_TASK_COMPLETED)),
        a(AgentDepartment.EDUCATION_RESEARCH, 8, "Sponsorship Development Agent", "Tracks institutional sponsorship packages, deliverables, and attribution notes.", setOf(NexusEventType.DOCUMENT_UPLOADED, NexusEventType.ROYALTY_PAYMENT))
    )

    fun byDepartment(dept: AgentDepartment): List<DepartmentAgentManifest> =
        ALL_AGENTS.filter { it.department == dept }

    fun findById(agentId: String): DepartmentAgentManifest? =
        ALL_AGENTS.firstOrNull { it.agentId.equals(agentId.trim(), ignoreCase = true) }

    fun subscribersFor(eventType: NexusEventType): List<DepartmentAgentManifest> =
        ALL_AGENTS.filter { eventType in it.subscribedEvents }
}
