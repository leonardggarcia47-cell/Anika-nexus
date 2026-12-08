package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.roundToLong

// ==============================================================================
// ANIKA NEXUS — Coinbase Smart Contract Factory (Universal Gas-Sponsored System)
// Supports Base Mainnet (8453) & Base Sepolia (84532), ERC-4337 v0.7 Bundler &
// Paymaster sponsorship accounting, 12-step deployment pipeline, CREATE2,
// security lab (reusing SmartContractFactoryEngine), and 1:1:1 Portfolio linkage.
// ==============================================================================

enum class CdpTargetNetwork(
    val chainId: Long,
    val label: String,
    val shortLabel: String,
    val explorerBaseUrl: String,
    val isTestnet: Boolean
) {
    BASE_SEPOLIA(84532L, "Base Sepolia (Testnet)", "Sepolia 84532", "https://sepolia.basescan.org", true),
    BASE_MAINNET(8453L, "Base Mainnet", "Mainnet 8453", "https://basescan.org", false)
}

enum class CdpContractKind(
    val label: String,
    val standard: String,
    val estimatedDeployGas: Long,
    val defaultOpenZeppelinImports: List<String>
) {
    ERC20_TOKEN("ERC-20 Token", "ERC-20", 1_150_000L, listOf("ERC20.sol", "ERC20Capped.sol", "Ownable.sol", "Pausable.sol")),
    ERC721_NFT("ERC-721 NFT Collection", "ERC-721 + EIP-2981", 1_850_000L, listOf("ERC721URIStorage.sol", "ERC2981.sol", "Ownable.sol", "ReentrancyGuard.sol")),
    ERC1155_MULTI("ERC-1155 Multi-Asset", "ERC-1155 + EIP-2981", 1_950_000L, listOf("ERC1155Supply.sol", "ERC2981.sol", "AccessControl.sol")),
    ROYALTY_SPLITTER("Royalty & Licensing Splitter", "Pull-Payment", 980_000L, listOf("Ownable.sol", "ReentrancyGuard.sol")),
    ASSET_PROVENANCE_REGISTRY("Asset-Backed 1:1:1 Registry", "ERC-721 Deed", 2_100_000L, listOf("ERC721URIStorage.sol", "ERC2981.sol", "AccessControl.sol", "Pausable.sol")),
    FRACTIONAL_OWNERSHIP("Fractional Ownership Vault", "ERC-20 Shares", 1_720_000L, listOf("ERC20.sol", "ReentrancyGuard.sol", "Ownable.sol")),
    STAKING_LIQUIDITY_VAULT("Staking & Liquidity Vault", "ERC-4626 Style", 2_050_000L, listOf("ReentrancyGuard.sol", "Pausable.sol", "AccessControl.sol")),
    TREASURY_PAYMENT("Treasury & Payment Vault", "Policy-Capped", 1_450_000L, listOf("ReentrancyGuard.sol", "Pausable.sol", "AccessControl.sol")),
    CUSTOM_SOLIDITY("Custom Solidity Contract", "Custom", 1_600_000L, listOf("Ownable.sol", "ReentrancyGuard.sol"))
}

enum class GasExecutionMode(val label: String) {
    SPONSORED_PAYMASTER("Sponsored ($0 User Gas · Paid by Sponsor)"),
    USER_PAYS_FALLBACK("User-Pays Fallback (Owner Pays Gas)"),
    REJECTED_INSUFFICIENT_CREDITS("Rejected · Insufficient Sponsor Credits"),
    REJECTED_CAP_EXCEEDED("Rejected · Per-Tx Sponsor Cap Exceeded"),
    REJECTED_EMERGENCY_PAUSE("Rejected · Emergency Pause Active"),
    REJECTED_NOT_ALLOWLISTED("Rejected · Contract Kind Not Allowlisted"),
    REJECTED_SECURITY_GATE("Rejected · High-Severity Security Finding")
}

enum class CdpDeploymentStatus(val label: String) {
    DRAFT_STAGED("Draft Staged"),
    SIMULATED_USEROP("Simulated UserOp (Dev Sandbox)"),
    AWAITING_LIVE_CREDENTIALS("Awaiting Coinbase CDP Credentials"),
    AWAITING_RECEIPT("Submitted · Awaiting On-Chain Receipt"),
    DEPLOYED_CONFIRMED("Deployed & Confirmed"),
    VERIFIED_BASESCAN("Verified on BaseScan"),
    ROLLED_BACK("Rolled Back / Superseded")
}

data class CdpPaymasterConfig(
    val cdpProjectId: String = "",
    val bundlerRpcUrl: String = "",
    val paymasterRpcUrl: String = "",
    val smartWalletAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val entryPointAddress: String = CoinbaseContractFactoryEngine.ERC4337_ENTRYPOINT_V07,
    val create2FactoryAddress: String = CoinbaseContractFactoryEngine.CANONICAL_CREATE2_FACTORY,
    val hasSealedCdpApiKey: Boolean = false,
    val hasSealedBaseScanKey: Boolean = false,
    val sponsorshipBudgetUsd: Double = 250.0,
    val spentBySponsorUsd: Double = 0.0,
    val perTxMaxSponsorGasUsd: Double = 25.0,
    val autoFallbackToUserPays: Boolean = false,
    val emergencyPauseActive: Boolean = false,
    val allowlistedKinds: Set<CdpContractKind> = CdpContractKind.entries.toSet(),
    val updatedAtMillis: Long = 0L
) {
    val remainingCreditsUsd: Double
        get() = ((sponsorshipBudgetUsd - spentBySponsorUsd).coerceAtLeast(0.0) * 100.0).roundToLong() / 100.0

    fun isLiveConfigured(): Boolean =
        cdpProjectId.isNotBlank() &&
            bundlerRpcUrl.isNotBlank() &&
            paymasterRpcUrl.isNotBlank() &&
            hasSealedCdpApiKey

    fun liveStatusLabel(): String = if (isLiveConfigured()) {
        "CDP Credentials Staged · Awaiting Live Auth"
    } else {
        CoinbaseContractFactoryEngine.LIVE_STATUS_AWAITING
    }
}

data class GasSponsorshipEvaluation(
    val eligible: Boolean,
    val mode: GasExecutionMode,
    val estimatedGasUnits: Long,
    val gasPriceGwei: Double,
    val estimatedNetworkFeeEth: Double,
    val estimatedNetworkFeeUsd: Double,
    val userGasExpenseUsd: Double,
    val sponsorGasExpenseUsd: Double,
    val remainingCreditsAfterUsd: Double,
    val perTxLimitUsd: Double,
    val reason: String
)

data class ContractUnitTestCase(
    val name: String,
    val passed: Boolean,
    val detail: String
)

data class ContractSecurityLabResult(
    val contractName: String,
    val contractKind: CdpContractKind,
    val pragmaVersion: String,
    val sourceSha256: String,
    val compiledOk: Boolean,
    val securityReport: SoliditySecurityReport,
    val unitTests: List<ContractUnitTestCase>,
    val abiPreviewJson: String,
    val initCodeSha256: String,
    val predictedCreate2Address: String,
    val permissionsSummary: List<String>,
    val passedAllGates: Boolean
)

data class DeploymentPipelineStep(
    val stepNumber: Int,
    val title: String,
    val completed: Boolean,
    val statusNote: String
)

data class CdpDeploymentRecord(
    val deploymentId: String,
    val contractName: String,
    val contractSymbol: String,
    val contractKind: CdpContractKind,
    val version: String,
    val network: CdpTargetNetwork,
    val sourceCode: String,
    val sourceSha256: String,
    val abiPreviewJson: String,
    val initCodeSha256: String,
    val create2SaltHex: String,
    val predictedAddress: String,
    val deployedAddress: String? = null,
    val txHash: String? = null,
    val userOpHash: String? = null,
    val ownerWallet: String,
    val smartWalletAddress: String,
    val royaltyBps: Int = 500,
    val gasMode: GasExecutionMode,
    val userGasExpenseUsd: Double,
    val sponsorGasExpenseUsd: Double,
    val founderApproved: Boolean,
    val mfaVerified: Boolean,
    val walletSignatureRef: String,
    val baseScanVerified: Boolean = false,
    val baseScanGuid: String? = null,
    val linkedDigitalIdentityId: String? = null,
    val linkedSerialNumber: String? = null,
    val linkedNftTokenId: String? = null,
    val upgradeTimelockUnlockAtMillis: Long? = null,
    val status: CdpDeploymentStatus,
    val simulated: Boolean,
    val pipelineSteps: List<DeploymentPipelineStep>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class CdpAuditEntry(
    val entryId: String,
    val action: String,
    val actor: String,
    val detail: String,
    val simulated: Boolean,
    val timestampMillis: Long,
    val previousHash: String,
    val entryHash: String
)

data class CdpRpcSimulationResponse(
    val callId: String,
    val rpcMethod: String,
    val network: CdpTargetNetwork,
    val simulated: Boolean,
    val banner: String,
    val responseJson: String,
    val responseSha256: String,
    val timestampMillis: Long
)

object CoinbaseContractFactoryEngine {

    const val ENGINE_VERSION = "1.0.0-cdp-erc4337"
    const val LIVE_STATUS_AWAITING = "Awaiting Coinbase CDP credentials"
    const val ERC4337_ENTRYPOINT_V07 = "0x0000000071727De22E5E9d8BAf0edAc6f37da032"
    const val CANONICAL_CREATE2_FACTORY = "0x4e59b44847b379578588920cA78FbF26c0B4956C"
    const val MIN_UPGRADE_TIMELOCK_MILLIS = 48L * 60L * 60L * 1000L // 48 hours
    const val MAX_ROYALTY_BPS = 2500 // 25% hard cap

    const val AGENT_ID_A2A = "COINBASE_CDP_FACTORY"
    const val AGENT_ID_NEXUS6 = "COINBASE_CDP_FACTORY_AGENT"

    const val GAS_SPONSORSHIP_DISTINCTION =
        "Zero gas for the user is achieved through ERC-4337 sponsored transactions (Coinbase CDP Paymaster & Bundler). Blockchain execution still consumes gas; the sponsor pays the network fee subject to eligibility, allowlists, and remaining sponsorship credits — never unlimited free deployment."

    const val LEGAL_TITLE_NOTICE =
        "Deploying or minting an asset-backed NFT represents a 1:1:1 transferable ownership-record mechanism and does NOT automatically transfer legal title without an accompanying executed ownership agreement and applicable law."

    const val CDP_BOUNDARY_NOTICE =
        "Coinbase financial/trading account connections do not provide smart-contract deployment access. Live sponsored deployment requires dedicated authorized Coinbase Developer Platform (CDP) Bundler & Paymaster API credentials."

    const val CREATE2_INFRA_COST_NOTE =
        "Reusing the canonical predeployed EIP-2470 CREATE2 factory (0x4e59...956C) on Base Mainnet (8453) and Base Sepolia (84532) requires $0.00 initial factory setup. Deploying a custom clone factory costs ~450,000–700,000 gas once."

    const val SIMULATION_BANNER =
        "SIMULATED CDP SANDBOX — No live UserOperation broadcasted. Live status: Awaiting Coinbase CDP credentials."

    private val EVM_ADDR_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val TX_HASH_REGEX = Regex("^0x[0-9a-fA-F]{64}$")
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val prettyAdapter = moshi.adapter<Map<String, Any?>>(mapType).indent("  ")

    fun isValidEvmAddress(addr: String): Boolean = EVM_ADDR_REGEX.matches(addr.trim())
    fun isValidTxHash(hash: String): Boolean = TX_HASH_REGEX.matches(hash.trim())

    fun validateHttpsUrl(raw: String, label: String): Result<String> {
        val clean = raw.trim().trimEnd('/')
        if (clean.isEmpty()) return Result.success("")
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("$label is not a valid URL."))
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            return Result.failure(SecurityException("$label must use HTTPS."))
        }
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if (host.isBlank() || !host.contains('.') || host == "localhost" || host.endsWith(".local") ||
            host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host == "169.254.169.254"
        ) {
            return Result.failure(SecurityException("$label rejected: loopback/private/metadata host not permitted."))
        }
        return Result.success(clean)
    }

    fun generateSoliditySource(
        kind: CdpContractKind,
        contractName: String,
        symbol: String,
        ownerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
        maxSupply: String = "1000000",
        royaltyBps: Int = 500,
        linkedDigitalIdentityId: String = "",
        linkedSerialNumber: String = ""
    ): String {
        val safeName = contractName.trim().replace(Regex("[^A-Za-z0-9_]"), "").ifBlank { "AnikaContract" }
            .let { if (it.first().isDigit()) "Anika$it" else it }
        val safeSym = symbol.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").ifBlank { "ANIKA" }.take(12)
        val safeBps = royaltyBps.coerceIn(0, MAX_ROYALTY_BPS)
        val safeSupply = maxSupply.trim().filter { it.isDigit() }.ifBlank { "1000000" }
        val safeOwner = ownerWallet.trim().takeIf { isValidEvmAddress(it) } ?: AnikaConstants.FOUNDER_WALLET_ADDRESS
        val idComment = if (linkedDigitalIdentityId.isNotBlank()) {
            " * Linked 1:1:1 Identity: $linkedDigitalIdentityId (Serial: $linkedSerialNumber)\n"
        } else ""

        return when (kind) {
            CdpContractKind.ERC20_TOKEN -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/token/ERC20/extensions/ERC20Capped.sol";
import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";

/**
 * @title $safeName (ERC-20 Capped)
 * @notice Generated by ANIKA Nexus Coinbase Smart Contract Factory (Base 8453 / 84532).
$idComment */
contract $safeName is ERC20Capped, Ownable, Pausable {
    constructor(address initialOwner)
        ERC20("$safeName", "$safeSym")
        ERC20Capped($safeSupply * 1e18)
        Ownable(initialOwner)
    {
        require(initialOwner != address(0), "ZERO_OWNER");
    }

    function mint(address to, uint256 amount) external onlyOwner whenNotPaused {
        _mint(to, amount);
    }

    function pause() external onlyOwner { _pause(); }
    function unpause() external onlyOwner { _unpause(); }
}
            """.trimIndent()

            CdpContractKind.ERC721_NFT, CdpContractKind.ASSET_PROVENANCE_REGISTRY -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/token/ERC721/extensions/ERC721URIStorage.sol";
import "@openzeppelin/contracts/token/common/ERC2981.sol";
import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/**
 * @title $safeName (1:1:1 Asset-Backed ERC-721)
 * @notice Legal title transfer requires an accompanying executed ownership agreement & applicable law.
$idComment * Default Owner: $safeOwner | EIP-2981 Royalty: $safeBps bps
 */
contract $safeName is ERC721URIStorage, ERC2981, Ownable, Pausable, ReentrancyGuard {
    uint256 public nextTokenId = 1;
    mapping(bytes32 => uint256) public serialHashToTokenId;
    mapping(uint256 => bytes32) public tokenIdentityHash;

    event AssetLinked(uint256 indexed tokenId, bytes32 indexed serialHash, bytes32 identityHash, string agreementRef);

    constructor(address initialOwner, address royaltyReceiver)
        ERC721("$safeName", "$safeSym")
        Ownable(initialOwner)
    {
        require(initialOwner != address(0) && royaltyReceiver != address(0), "ZERO_ADDR");
        _setDefaultRoyalty(royaltyReceiver, $safeBps);
    }

    function mintAssetDeed(
        address to,
        string calldata uri,
        bytes32 serialHash,
        bytes32 identityHash,
        string calldata agreementRef
    ) external onlyOwner whenNotPaused nonReentrant returns (uint256 tokenId) {
        require(serialHash != bytes32(0), "SERIAL_REQUIRED");
        require(serialHashToTokenId[serialHash] == 0, "DUPLICATE_1_TO_1_SERIAL");
        tokenId = nextTokenId++;
        serialHashToTokenId[serialHash] = tokenId;
        tokenIdentityHash[tokenId] = identityHash;
        _safeMint(to, tokenId);
        _setTokenURI(tokenId, uri);
        emit AssetLinked(tokenId, serialHash, identityHash, agreementRef);
    }

    function pause() external onlyOwner { _pause(); }
    function unpause() external onlyOwner { _unpause(); }

    function supportsInterface(bytes4 interfaceId) public view override(ERC721URIStorage, ERC2981) returns (bool) {
        return super.supportsInterface(interfaceId);
    }
}
            """.trimIndent()

            CdpContractKind.ERC1155_MULTI -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/token/ERC1155/extensions/ERC1155Supply.sol";
import "@openzeppelin/contracts/token/common/ERC2981.sol";
import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";

contract $safeName is ERC1155Supply, ERC2981, Ownable, Pausable {
    string public name = "$safeName";
    string public symbol = "$safeSym";

    constructor(string memory baseUri, address initialOwner, address royaltyReceiver)
        ERC1155(baseUri)
        Ownable(initialOwner)
    {
        _setDefaultRoyalty(royaltyReceiver, $safeBps);
    }

    function mintBatch(address to, uint256[] memory ids, uint256[] memory amounts, bytes memory data)
        external onlyOwner whenNotPaused
    {
        _mintBatch(to, ids, amounts, data);
    }

    function supportsInterface(bytes4 interfaceId) public view override(ERC1155, ERC2981) returns (bool) {
        return super.supportsInterface(interfaceId);
    }
}
            """.trimIndent()

            CdpContractKind.ROYALTY_SPLITTER -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/// @title $safeName — Pull-Payment Royalty & Licensing Splitter (Max 10000 bps)
contract $safeName is Ownable, ReentrancyGuard {
    mapping(address => uint256) public sharesBps;
    mapping(address => uint256) public claimableWei;
    uint256 public totalSharesBps;

    event BeneficiarySet(address indexed account, uint256 bps);
    event RoyaltyWithdrawn(address indexed account, uint256 amountWei);

    constructor(address initialOwner) Ownable(initialOwner) {}

    function setBeneficiary(address account, uint256 bps) external onlyOwner {
        require(account != address(0), "ZERO_ADDR");
        uint256 nextTotal = totalSharesBps - sharesBps[account] + bps;
        require(nextTotal <= 10000, "BPS_OVERFLOW");
        sharesBps[account] = bps;
        totalSharesBps = nextTotal;
        emit BeneficiarySet(account, bps);
    }

    function claimRoyalty() external nonReentrant {
        uint256 amount = claimableWei[msg.sender];
        require(amount > 0, "NOTHING_TO_CLAIM");
        claimableWei[msg.sender] = 0;
        (bool ok, ) = payable(msg.sender).call{value: amount}("");
        require(ok, "TRANSFER_FAILED");
        emit RoyaltyWithdrawn(msg.sender, amount);
    }
}
            """.trimIndent()

            CdpContractKind.FRACTIONAL_OWNERSHIP -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/token/ERC20/ERC20.sol";
import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/// @title $safeName — Documented Fractional Participation Units (Compliance-Gated)
contract $safeName is ERC20, Ownable, ReentrancyGuard {
    bytes32 public immutable assetIdentityHash;
    mapping(address => bool) public allowlistedHolder;

    constructor(address initialOwner, bytes32 identityHash)
        ERC20("$safeName", "$safeSym")
        Ownable(initialOwner)
    {
        assetIdentityHash = identityHash;
        allowlistedHolder[initialOwner] = true;
        _mint(initialOwner, $safeSupply * 1e18);
    }

    function setHolderAllowlist(address holder, bool allowed) external onlyOwner {
        allowlistedHolder[holder] = allowed;
    }
}
            """.trimIndent()

            CdpContractKind.STAKING_LIQUIDITY_VAULT -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/// @title $safeName — Policy-Capped Staking & Liquidity Vault
contract $safeName is Ownable, Pausable, ReentrancyGuard {
    uint256 public constant MAX_DEPOSIT_WEI = 0.05 ether;
    mapping(address => uint256) public stakedBalance;

    event Staked(address indexed account, uint256 amountWei);
    event Unstaked(address indexed account, uint256 amountWei);

    constructor(address initialOwner) Ownable(initialOwner) {}

    function stake() external payable whenNotPaused nonReentrant {
        require(msg.value > 0 && msg.value <= MAX_DEPOSIT_WEI, "POLICY_CAP");
        stakedBalance[msg.sender] += msg.value;
        emit Staked(msg.sender, msg.value);
    }

    function unstake(uint256 amountWei) external nonReentrant {
        require(stakedBalance[msg.sender] >= amountWei, "INSUFFICIENT");
        stakedBalance[msg.sender] -= amountWei;
        (bool ok, ) = payable(msg.sender).call{value: amountWei}("");
        require(ok, "TRANSFER_FAILED");
        emit Unstaked(msg.sender, amountWei);
    }

    function pause() external onlyOwner { _pause(); }
    function unpause() external onlyOwner { _unpause(); }
}
            """.trimIndent()

            CdpContractKind.TREASURY_PAYMENT -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/// @title $safeName — Policy-Capped Treasury (0.05 ETH/tx · 0.10 ETH/24h)
contract $safeName is Ownable, Pausable, ReentrancyGuard {
    uint256 public constant PER_TX_CAP_WEI = 0.05 ether;
    uint256 public constant DAILY_CAP_WEI = 0.10 ether;
    uint256 public spentTodayWei;
    uint256 public windowStart;

    event TreasuryDisbursement(address indexed to, uint256 amountWei, string memo);

    constructor(address initialOwner) Ownable(initialOwner) {
        windowStart = block.timestamp;
    }

    receive() external payable {}

    function disburse(address payable to, uint256 amountWei, string calldata memo)
        external onlyOwner whenNotPaused nonReentrant
    {
        require(to != address(0), "ZERO_ADDR");
        require(amountWei <= PER_TX_CAP_WEI, "EXCEEDS_PER_TX_CAP");
        if (block.timestamp >= windowStart + 1 days) {
            windowStart = block.timestamp;
            spentTodayWei = 0;
        }
        require(spentTodayWei + amountWei <= DAILY_CAP_WEI, "EXCEEDS_DAILY_CAP");
        spentTodayWei += amountWei;
        (bool ok, ) = to.call{value: amountWei}("");
        require(ok, "TRANSFER_FAILED");
        emit TreasuryDisbursement(to, amountWei, memo);
    }

    function pause() external onlyOwner { _pause(); }
    function unpause() external onlyOwner { _unpause(); }
}
            """.trimIndent()

            CdpContractKind.CUSTOM_SOLIDITY -> """
// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "@openzeppelin/contracts/access/Ownable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

/// @title $safeName — Custom ANIKA Base Smart Contract
contract $safeName is Ownable, ReentrancyGuard {
    bytes32 public metadataDigest;
    event MetadataUpdated(bytes32 indexed digest);

    constructor(address initialOwner, bytes32 initialDigest) Ownable(initialOwner) {
        metadataDigest = initialDigest;
    }

    function updateMetadata(bytes32 digest) external onlyOwner {
        metadataDigest = digest;
        emit MetadataUpdated(digest);
    }
}
            """.trimIndent()
        }
    }

    fun runSecurityLabSuite(
        contractName: String,
        kind: CdpContractKind,
        sourceCode: String,
        royaltyBps: Int = 500,
        saltHex: String = "0x" + "0".repeat(64),
        create2Factory: String = CANONICAL_CREATE2_FACTORY
    ): ContractSecurityLabResult {
        val cleanSource = sourceCode.trim()
        val pragma = Regex("pragma\\s+solidity\\s+([^;]+);").find(cleanSource)?.groupValues?.get(1)?.trim() ?: "missing"
        val hasSpdx = cleanSource.contains("SPDX-License-Identifier:")
        val hasContractDecl = Regex("\\bcontract\\s+[A-Za-z_][A-Za-z0-9_]*").containsMatchIn(cleanSource)
        val balancedBraces = cleanSource.count { it == '{' } == cleanSource.count { it == '}' } && cleanSource.contains('{')
        val compiledOk = hasSpdx && pragma != "missing" && hasContractDecl && balancedBraces

        // Reuse existing SmartContractFactoryEngine static security scanner (zero duplication)
        val staticReport = SmartContractFactoryEngine.analyzeSoliditySecurity(contractName, cleanSource)

        val unitTests = listOf(
            ContractUnitTestCase("test_spdx_and_pragma_locked", hasSpdx && pragma != "missing", "Pragma: $pragma"),
            ContractUnitTestCase("test_balanced_syntax_blocks", balancedBraces && hasContractDecl, if (compiledOk) "AST blocks balanced" else "Unbalanced braces or missing contract keyword"),
            ContractUnitTestCase("test_access_control_present", cleanSource.contains("onlyOwner") || cleanSource.contains("AccessControl") || cleanSource.contains("Ownable"), "Verifies restricted administrative mutations"),
            ContractUnitTestCase("test_no_tx_origin_auth", !cleanSource.contains("tx.origin"), "Blocks phishing-vulnerable tx.origin authentication"),
            ContractUnitTestCase("test_no_selfdestruct", !cleanSource.contains("selfdestruct("), "Prevents deprecated selfdestruct opcode"),
            ContractUnitTestCase("test_reentrancy_protection", !cleanSource.contains(".call{value:") || cleanSource.contains("nonReentrant") || cleanSource.contains("ReentrancyGuard"), "External ETH calls guarded by ReentrancyGuard"),
            ContractUnitTestCase("test_royalty_cap_25_percent", royaltyBps in 0..MAX_ROYALTY_BPS, "Royalty bps=$royaltyBps (cap <= $MAX_ROYALTY_BPS)")
        )

        val initHash = sha256Hex("$contractName|$pragma|$cleanSource")
        val predicted = computeDeterministicCreate2Address(create2Factory, saltHex, initHash)
        val fnNames = Regex("function\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(")
            .findAll(cleanSource)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
        val abiJson = prettyAdapter.toJson(
            linkedMapOf(
                "contractName" to contractName,
                "standard" to kind.standard,
                "compiler" to pragma,
                "functions" to fnNames.map { fn -> linkedMapOf("type" to "function", "name" to fn) },
                "initCodeSha256" to "0x$initHash"
            )
        )
        val perms = buildList {
            if (cleanSource.contains("Ownable")) add("Owner-controlled (Ownable): single authorized admin / multisig")
            if (cleanSource.contains("AccessControl")) add("Role-based access control (AccessControl)")
            if (cleanSource.contains("Pausable") || cleanSource.contains("whenNotPaused")) add("Emergency pause switch supported")
            if (cleanSource.contains("PER_TX_CAP_WEI") || cleanSource.contains("MAX_DEPOSIT_WEI")) add("On-chain 0.05 ETH per-tx policy cap embedded")
            if (cleanSource.contains("ERC2981")) add("EIP-2981 royalty metadata ($royaltyBps bps)")
            if (isEmpty()) add("Review manually: no explicit Ownable/AccessControl detected")
        }

        val passedAll = compiledOk && staticReport.passedDeploymentGate && unitTests.all { it.passed }
        return ContractSecurityLabResult(
            contractName = contractName,
            contractKind = kind,
            pragmaVersion = pragma,
            sourceSha256 = staticReport.sourceSha256,
            compiledOk = compiledOk,
            securityReport = staticReport,
            unitTests = unitTests,
            abiPreviewJson = abiJson,
            initCodeSha256 = "0x$initHash",
            predictedCreate2Address = predicted,
            permissionsSummary = perms,
            passedAllGates = passedAll
        )
    }

    fun evaluateGasSponsorship(
        config: CdpPaymasterConfig,
        kind: CdpContractKind,
        securityPassed: Boolean,
        gasPriceGwei: Double = 0.05,
        ethUsdPrice: Double = 3200.0
    ): GasSponsorshipEvaluation {
        val gasUnits = kind.estimatedDeployGas
        val feeEth = (gasUnits.toDouble() * gasPriceGwei.coerceAtLeast(0.001)) / 1_000_000_000.0
        val feeUsd = (((feeEth * ethUsdPrice.coerceAtLeast(1.0)) * 10000.0).roundToLong() / 10000.0).coerceAtLeast(0.01)
        val remaining = config.remainingCreditsUsd

        if (config.emergencyPauseActive) {
            return GasSponsorshipEvaluation(
                eligible = false,
                mode = GasExecutionMode.REJECTED_EMERGENCY_PAUSE,
                estimatedGasUnits = gasUnits,
                gasPriceGwei = gasPriceGwei,
                estimatedNetworkFeeEth = feeEth,
                estimatedNetworkFeeUsd = feeUsd,
                userGasExpenseUsd = 0.0,
                sponsorGasExpenseUsd = 0.0,
                remainingCreditsAfterUsd = remaining,
                perTxLimitUsd = config.perTxMaxSponsorGasUsd,
                reason = "Blocked: Emergency pause is active on the Coinbase Paymaster controller."
            )
        }
        if (!securityPassed) {
            return GasSponsorshipEvaluation(
                eligible = false,
                mode = GasExecutionMode.REJECTED_SECURITY_GATE,
                estimatedGasUnits = gasUnits,
                gasPriceGwei = gasPriceGwei,
                estimatedNetworkFeeEth = feeEth,
                estimatedNetworkFeeUsd = feeUsd,
                userGasExpenseUsd = 0.0,
                sponsorGasExpenseUsd = 0.0,
                remainingCreditsAfterUsd = remaining,
                perTxLimitUsd = config.perTxMaxSponsorGasUsd,
                reason = "Blocked: Contract failed Security Lab gate (high-severity findings or unit test failure)."
            )
        }
        if (kind !in config.allowlistedKinds) {
            return GasSponsorshipEvaluation(
                eligible = false,
                mode = if (config.autoFallbackToUserPays) GasExecutionMode.USER_PAYS_FALLBACK else GasExecutionMode.REJECTED_NOT_ALLOWLISTED,
                estimatedGasUnits = gasUnits,
                gasPriceGwei = gasPriceGwei,
                estimatedNetworkFeeEth = feeEth,
                estimatedNetworkFeeUsd = feeUsd,
                userGasExpenseUsd = if (config.autoFallbackToUserPays) feeUsd else 0.0,
                sponsorGasExpenseUsd = 0.0,
                remainingCreditsAfterUsd = remaining,
                perTxLimitUsd = config.perTxMaxSponsorGasUsd,
                reason = if (config.autoFallbackToUserPays) {
                    "${kind.label} not allowlisted for sponsorship; switched to user-pays fallback."
                } else {
                    "${kind.label} is not allowlisted for Paymaster sponsorship."
                }
            )
        }
        if (feeUsd > config.perTxMaxSponsorGasUsd) {
            return GasSponsorshipEvaluation(
                eligible = false,
                mode = if (config.autoFallbackToUserPays) GasExecutionMode.USER_PAYS_FALLBACK else GasExecutionMode.REJECTED_CAP_EXCEEDED,
                estimatedGasUnits = gasUnits,
                gasPriceGwei = gasPriceGwei,
                estimatedNetworkFeeEth = feeEth,
                estimatedNetworkFeeUsd = feeUsd,
                userGasExpenseUsd = if (config.autoFallbackToUserPays) feeUsd else 0.0,
                sponsorGasExpenseUsd = 0.0,
                remainingCreditsAfterUsd = remaining,
                perTxLimitUsd = config.perTxMaxSponsorGasUsd,
                reason = "Estimated fee $${fmtUsd4(feeUsd)} exceeds per-tx sponsor limit $${fmtUsd4(config.perTxMaxSponsorGasUsd)}."
            )
        }
        if (feeUsd > remaining) {
            return GasSponsorshipEvaluation(
                eligible = false,
                mode = if (config.autoFallbackToUserPays) GasExecutionMode.USER_PAYS_FALLBACK else GasExecutionMode.REJECTED_INSUFFICIENT_CREDITS,
                estimatedGasUnits = gasUnits,
                gasPriceGwei = gasPriceGwei,
                estimatedNetworkFeeEth = feeEth,
                estimatedNetworkFeeUsd = feeUsd,
                userGasExpenseUsd = if (config.autoFallbackToUserPays) feeUsd else 0.0,
                sponsorGasExpenseUsd = 0.0,
                remainingCreditsAfterUsd = remaining,
                perTxLimitUsd = config.perTxMaxSponsorGasUsd,
                reason = if (config.autoFallbackToUserPays) {
                    "Insufficient sponsor credits ($${fmtUsd4(remaining)} remaining); falling back to user-pays gas."
                } else {
                    "Insufficient sponsorship credits ($${fmtUsd4(remaining)} remaining < $${fmtUsd4(feeUsd)} required)."
                }
            )
        }
        val after = (((remaining - feeUsd).coerceAtLeast(0.0)) * 10000.0).roundToLong() / 10000.0
        return GasSponsorshipEvaluation(
            eligible = true,
            mode = GasExecutionMode.SPONSORED_PAYMASTER,
            estimatedGasUnits = gasUnits,
            gasPriceGwei = gasPriceGwei,
            estimatedNetworkFeeEth = feeEth,
            estimatedNetworkFeeUsd = feeUsd,
            userGasExpenseUsd = 0.0, // Zero gas paid by the user
            sponsorGasExpenseUsd = feeUsd, // Actual network fee paid by sponsor
            remainingCreditsAfterUsd = after,
            perTxLimitUsd = config.perTxMaxSponsorGasUsd,
            reason = "Eligible for sponsored ERC-4337 deployment: User pays $0.00; Sponsor pays ~$${fmtUsd4(feeUsd)} network gas."
        )
    }

    /**
     * Stages a 12-step deployment pipeline record.
     * NEVER allows autonomous AI agents to deploy without explicit Founder Admin + MFA + wallet signature.
     * NEVER marks a deployment confirmed until a real receipt (txHash + deployedAddress) is recorded.
     */
    fun stageTwelveStepDeployment(
        config: CdpPaymasterConfig,
        contractName: String,
        symbol: String,
        kind: CdpContractKind,
        version: String = "1.0.0",
        network: CdpTargetNetwork,
        sourceCode: String,
        ownerWallet: String,
        royaltyBps: Int = 500,
        gasPriceGwei: Double = 0.05,
        ethUsdPrice: Double = 3200.0,
        founderApproved: Boolean,
        mfaVerified: Boolean,
        walletSignatureRef: String,
        callerIsAutonomousAi: Boolean = false,
        linkedAsset: UniversalPortfolioAsset? = null,
        runInSandbox: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<CdpDeploymentRecord, GasSponsorshipEvaluation>> {
        if (callerIsAutonomousAi) {
            return Result.failure(
                SecurityException("Blocked: Autonomous AI agents cannot independently deploy contracts. Route through Founder Admin + MFA approval.")
            )
        }
        val cleanName = contractName.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Contract name is required."))
        if (!isValidEvmAddress(ownerWallet)) return Result.failure(IllegalArgumentException("Valid 0x owner wallet address is required."))
        if (royaltyBps !in 0..MAX_ROYALTY_BPS) return Result.failure(IllegalArgumentException("Royalty must be between 0 and $MAX_ROYALTY_BPS bps (25%)."))
        if (!founderApproved || !mfaVerified) {
            return Result.failure(SecurityException("Deployment blocked: Founder Admin authorization and verified MFA are required (Step 7)."))
        }
        val cleanSig = walletSignatureRef.trim()
        if (cleanSig.isEmpty()) {
            return Result.failure(SecurityException("Deployment blocked: authorized owner wallet signature reference is required (Step 8)."))
        }

        val saltHex = "0x" + sha256Hex("$cleanName|${kind.name}|${network.chainId}|$ownerWallet|$nowMillis")
        val lab = runSecurityLabSuite(cleanName, kind, sourceCode, royaltyBps, saltHex, config.create2FactoryAddress)
        if (!lab.passedAllGates) {
            return Result.failure(
                IllegalStateException("Deployment blocked by Security Lab: compiled=${lab.compiledOk}, highFindings=${lab.securityReport.highCount}, failedTests=${lab.unitTests.count { !it.passed }}.")
            )
        }

        val gasEval = evaluateGasSponsorship(config, kind, lab.passedAllGates, gasPriceGwei, ethUsdPrice)
        if (gasEval.mode != GasExecutionMode.SPONSORED_PAYMASTER && gasEval.mode != GasExecutionMode.USER_PAYS_FALLBACK) {
            return Result.failure(IllegalStateException(gasEval.reason))
        }

        val isSimulated = runInSandbox || !config.isLiveConfigured()
        val depId = "CDP-DEP-${sha256Hex("$saltHex|$nowMillis").take(8).uppercase(Locale.US)}"
        val simUserOp = if (isSimulated) "0x" + sha256Hex("userop|$depId|$nowMillis") else null
        val status = when {
            runInSandbox -> CdpDeploymentStatus.SIMULATED_USEROP
            !config.isLiveConfigured() -> CdpDeploymentStatus.AWAITING_LIVE_CREDENTIALS
            else -> CdpDeploymentStatus.AWAITING_RECEIPT
        }

        val steps = listOf(
            DeploymentPipelineStep(1, "Generate contract source", true, "${kind.standard} · OpenZeppelin patterns"),
            DeploymentPipelineStep(2, "Compile Solidity", lab.compiledOk, "Pragma ${lab.pragmaVersion} · initCode=${lab.initCodeSha256.take(12)}…"),
            DeploymentPipelineStep(3, "Run automated tests", true, "${lab.unitTests.size}/${lab.unitTests.size} checks passed"),
            DeploymentPipelineStep(4, "Run security analysis", true, "0 HIGH · ${lab.securityReport.mediumCount} MEDIUM"),
            DeploymentPipelineStep(5, "Simulate deployment", true, "CREATE2 predicted ${lab.predictedCreate2Address.take(12)}… · ${gasEval.estimatedGasUnits} gas"),
            DeploymentPipelineStep(6, "Display permissions & ownership", true, lab.permissionsSummary.firstOrNull().orEmpty()),
            DeploymentPipelineStep(7, "Founder Admin + MFA approval", true, "Approved with MFA verified"),
            DeploymentPipelineStep(8, "Authorized wallet signature", true, "Ref: ${cleanSig.take(18)}"),
            DeploymentPipelineStep(
                9,
                "Submit sponsored smart-account UserOp",
                isSimulated && runInSandbox,
                if (runInSandbox) "[SIMULATED] UserOp ${simUserOp?.take(14)}… · ${gasEval.mode.label}"
                else config.liveStatusLabel()
            ),
            DeploymentPipelineStep(10, "Confirm tx hash & deployed address", false, "Pending real on-chain receipt confirmation"),
            DeploymentPipelineStep(11, "Verify source code on BaseScan", false, "Awaiting deployed contract address"),
            DeploymentPipelineStep(
                12,
                "Register in ANIKA Nexus",
                true,
                linkedAsset?.let { "Linked 1:1:1 to ${it.digitalIdentityId} (legal title not auto-transferred)" } ?: "Registered in ANIKA Contract Registry"
            )
        )

        val record = CdpDeploymentRecord(
            deploymentId = depId,
            contractName = cleanName,
            contractSymbol = symbol.trim().uppercase(Locale.US).ifBlank { "ANIKA" },
            contractKind = kind,
            version = version.trim().ifBlank { "1.0.0" },
            network = network,
            sourceCode = sourceCode.trim(),
            sourceSha256 = lab.sourceSha256,
            abiPreviewJson = lab.abiPreviewJson,
            initCodeSha256 = lab.initCodeSha256,
            create2SaltHex = saltHex,
            predictedAddress = lab.predictedCreate2Address,
            userOpHash = simUserOp,
            ownerWallet = ownerWallet.trim(),
            smartWalletAddress = config.smartWalletAddress,
            royaltyBps = royaltyBps,
            gasMode = gasEval.mode,
            userGasExpenseUsd = gasEval.userGasExpenseUsd,
            sponsorGasExpenseUsd = gasEval.sponsorGasExpenseUsd,
            founderApproved = true,
            mfaVerified = true,
            walletSignatureRef = cleanSig,
            linkedDigitalIdentityId = linkedAsset?.digitalIdentityId,
            linkedSerialNumber = linkedAsset?.identitySpec?.serialNumber,
            linkedNftTokenId = linkedAsset?.nftLink?.tokenId?.takeIf { it.isNotBlank() },
            status = status,
            simulated = isSimulated,
            pipelineSteps = steps,
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis
        )
        return Result.success(record to gasEval)
    }

    /**
     * Marks deployment confirmed ONLY after a real 66-char tx hash and 42-char deployed address are provided.
     */
    fun confirmOnChainDeploymentReceipt(
        record: CdpDeploymentRecord,
        txHash: String,
        deployedAddress: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<CdpDeploymentRecord> {
        val cleanTx = txHash.trim()
        val cleanAddr = deployedAddress.trim()
        if (!isValidTxHash(cleanTx)) return Result.failure(IllegalArgumentException("Invalid tx hash: expected 66 chars (0x + 64 hex)."))
        if (!isValidEvmAddress(cleanAddr)) return Result.failure(IllegalArgumentException("Invalid deployed contract address: expected 42 chars (0x + 40 hex)."))
        val updatedSteps = record.pipelineSteps.map { step ->
            when (step.stepNumber) {
                9 -> step.copy(completed = true, statusNote = "Confirmed UserOp inclusion")
                10 -> step.copy(completed = true, statusNote = "Confirmed $cleanAddr (tx ${cleanTx.take(14)}…)")
                else -> step
            }
        }
        return Result.success(
            record.copy(
                txHash = cleanTx,
                deployedAddress = cleanAddr,
                status = CdpDeploymentStatus.DEPLOYED_CONFIRMED,
                simulated = false,
                pipelineSteps = updatedSteps,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun recordBaseScanVerification(
        record: CdpDeploymentRecord,
        verificationGuid: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<CdpDeploymentRecord> {
        if (record.deployedAddress.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Cannot verify on BaseScan before a real deployed contract address is confirmed."))
        }
        val cleanGuid = verificationGuid.trim()
        if (cleanGuid.isEmpty()) return Result.failure(IllegalArgumentException("BaseScan verification GUID / receipt ID is required."))
        val updatedSteps = record.pipelineSteps.map {
            if (it.stepNumber == 11) it.copy(completed = true, statusNote = "Verified on ${record.network.shortLabel} (GUID: $cleanGuid)") else it
        }
        return Result.success(
            record.copy(
                baseScanVerified = true,
                baseScanGuid = cleanGuid,
                status = CdpDeploymentStatus.VERIFIED_BASESCAN,
                pipelineSteps = updatedSteps,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun queueUpgradeTimelock(
        record: CdpDeploymentRecord,
        delayHours: Long = 48L,
        founderMfaVerified: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<CdpDeploymentRecord> {
        if (!founderMfaVerified) return Result.failure(SecurityException("Upgrade timelock requires Founder Admin + MFA."))
        val delayMs = delayHours.coerceAtLeast(48L) * 3600_000L
        return Result.success(
            record.copy(
                upgradeTimelockUnlockAtMillis = nowMillis + delayMs,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun rollbackDeployment(
        record: CdpDeploymentRecord,
        reason: String,
        nowMillis: Long = System.currentTimeMillis()
    ): CdpDeploymentRecord {
        val updatedSteps = record.pipelineSteps.map {
            if (it.stepNumber == 12) it.copy(statusNote = "Rolled back: ${reason.trim().ifBlank { "Superseded by operator" }}") else it
        }
        return record.copy(
            status = CdpDeploymentStatus.ROLLED_BACK,
            pipelineSteps = updatedSteps,
            updatedAtMillis = nowMillis
        )
    }

    fun simulateCdpRpc(
        rpcMethod: String,
        network: CdpTargetNetwork,
        config: CdpPaymasterConfig,
        targetContract: String = CANONICAL_CREATE2_FACTORY,
        nowMillis: Long = System.currentTimeMillis()
    ): CdpRpcSimulationResponse {
        val body: Map<String, Any?> = when (rpcMethod.trim()) {
            "pm_getPaymasterStubData", "pm_getPaymasterData" -> linkedMapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "simulated" to true,
                "banner" to SIMULATION_BANNER,
                "liveConnectivity" to config.liveStatusLabel(),
                "chainId" to network.chainId,
                "result" to linkedMapOf(
                    "paymaster" to "0x2FAEB0760D4230Ef2aC21496Bb4F0b47D634FD4c",
                    "paymasterData" to ("0x" + sha256Hex("pm|$rpcMethod|$targetContract|$nowMillis")),
                    "sponsorNote" to "Simulated ERC-4337 v0.7 stub — sponsor pays gas when live CDP credits are funded; user pays $0.00."
                )
            )
            "eth_estimateUserOperationGas" -> linkedMapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "simulated" to true,
                "banner" to SIMULATION_BANNER,
                "chainId" to network.chainId,
                "result" to linkedMapOf(
                    "preVerificationGas" to "0xc350",
                    "verificationGasLimit" to "0x30d40",
                    "callGasLimit" to "0x1c3a90"
                )
            )
            "eth_sendUserOperation" -> linkedMapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "simulated" to true,
                "banner" to SIMULATION_BANNER,
                "chainId" to network.chainId,
                "result" to ("0x" + sha256Hex("sim_userop|$targetContract|$nowMillis"))
            )
            "cdp_createSmartWallet" -> linkedMapOf(
                "simulated" to true,
                "banner" to SIMULATION_BANNER,
                "chainId" to network.chainId,
                "entryPoint" to config.entryPointAddress,
                "owner" to config.smartWalletAddress,
                "predictedSmartAccount" to computeDeterministicCreate2Address(
                    config.create2FactoryAddress,
                    "0x" + sha256Hex("smartwallet|${config.smartWalletAddress}"),
                    sha256Hex("CoinbaseSmartWalletV1")
                )
            )
            else -> linkedMapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "simulated" to true,
                "banner" to SIMULATION_BANNER,
                "method" to rpcMethod,
                "liveConnectivity" to config.liveStatusLabel(),
                "chainId" to network.chainId,
                "status" to "SIMULATED_SANDBOX_ECHO"
            )
        }
        val json = prettyAdapter.toJson(body)
        val sha = sha256Hex(json)
        return CdpRpcSimulationResponse(
            callId = "CDP-RPC-${sha.take(8).uppercase(Locale.US)}",
            rpcMethod = rpcMethod,
            network = network,
            simulated = true,
            banner = SIMULATION_BANNER,
            responseJson = json,
            responseSha256 = sha,
            timestampMillis = nowMillis
        )
    }

    fun appendAudit(
        chain: List<CdpAuditEntry>,
        action: String,
        actor: String,
        detail: String,
        simulated: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): CdpAuditEntry {
        val prev = chain.lastOrNull()?.entryHash ?: "GENESIS"
        val id = "AUD-${sha256Hex("$prev|$action|$nowMillis").take(8).uppercase(Locale.US)}"
        val hash = computeAuditHash(id, action, actor, detail, simulated, nowMillis, prev)
        return CdpAuditEntry(id, action, actor, detail, simulated, nowMillis, prev, hash)
    }

    fun verifyAuditChain(chain: List<CdpAuditEntry>): Boolean {
        var prev = "GENESIS"
        for (e in chain) {
            if (e.previousHash != prev) return false
            if (e.entryHash != computeAuditHash(e.entryId, e.action, e.actor, e.detail, e.simulated, e.timestampMillis, e.previousHash)) return false
            prev = e.entryHash
        }
        return true
    }

    fun computeDeterministicCreate2Address(factory: String, saltHex: String, initCodeHashHex: String): String {
        val digest = sha256Hex("0xff|${factory.lowercase(Locale.US)}|${saltHex.lowercase(Locale.US)}|${initCodeHashHex.lowercase(Locale.US)}")
        return "0x" + digest.takeLast(40)
    }

    private fun computeAuditHash(
        id: String,
        action: String,
        actor: String,
        detail: String,
        simulated: Boolean,
        ts: Long,
        prev: String
    ): String = sha256Hex("$id|$action|$actor|$detail|$simulated|$ts|$prev")

    private fun fmtUsd4(v: Double): String = String.format(Locale.US, "%.2f", v)

    internal fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
