package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.web3j.crypto.Hash

enum class BaseNetworkEnvironment(
    val chainId: Long,
    val networkName: String,
    val shortLabel: String,
    val isTestnet: Boolean,
    val primaryRpcUrl: String,
    val fallbackRpcUrls: List<String>,
    val explorerBaseUrl: String,
    val nativeCurrencySymbol: String
) {
    BASE_SEPOLIA(
        chainId = 84532L,
        networkName = "Base Sepolia Testnet",
        shortLabel = "Sepolia 84532",
        isTestnet = true,
        primaryRpcUrl = "https://sepolia.base.org",
        fallbackRpcUrls = listOf(
            "https://sepolia.base.org",
            "https://base-sepolia-rpc.publicnode.com"
        ),
        explorerBaseUrl = "https://sepolia.basescan.org",
        nativeCurrencySymbol = "ETH"
    ),
    BASE_MAINNET(
        chainId = 8453L,
        networkName = "Base Mainnet",
        shortLabel = "Mainnet 8453",
        isTestnet = false,
        primaryRpcUrl = "https://mainnet.base.org",
        fallbackRpcUrls = listOf(
            "https://mainnet.base.org",
            "https://base-rpc.publicnode.com",
            "https://1rpc.io/base"
        ),
        explorerBaseUrl = "https://basescan.org",
        nativeCurrencySymbol = "ETH"
    )
}

data class SolidityTemplate(
    val id: String,
    val name: String,
    val description: String,
    val compilerPragma: String,
    val sourceCode: String,
    val abiJson: String
)

data class SolidityAnalysisReport(
    val contractNames: List<String>,
    val hasSpdxIdentifier: Boolean,
    val pragmaDirective: String?,
    val functionNames: List<String>,
    val eventNames: List<String>,
    val securityWarnings: List<String>,
    val lineCount: Int,
    val isReadyForCompilation: Boolean
)

data class ParsedAbiFunction(
    val name: String,
    val signature: String,
    val selectorHex: String,
    val stateMutability: String,
    val inputsSummary: String,
    val outputsSummary: String,
    val isReadOnly: Boolean
)

data class TestnetDeploymentPlan(
    val network: BaseNetworkEnvironment,
    val contractName: String,
    val bytecodeBytes: Int,
    val abiFunctionCount: Int,
    val estimatedGas: Long,
    val gasPriceGwei: String,
    val estimatedCostEth: String,
    val humanApproved: Boolean,
    val safetyNotice: String
)

object BaseDevWorkspaceEngine {

    val TEMPLATES: List<SolidityTemplate> = listOf(
        SolidityTemplate(
            id = "garcia_ip_registry",
            name = "GarciaSoundsIpRegistry",
            description = "Anchors Garcia Sounds SHA-256 WAV master digests & ISRC records on Base Sepolia / Mainnet.",
            compilerPragma = "^0.8.24",
            sourceCode = """
                // SPDX-License-Identifier: MIT
                pragma solidity ^0.8.24;

                contract GarciaSoundsIpRegistry {
                    struct MasterRecord {
                        bytes32 wavSha256;
                        string isrc;
                        address owner;
                        uint256 registeredAt;
                    }

                    address public immutable admin;
                    mapping(bytes32 => MasterRecord) public masters;

                    event MasterAnchored(bytes32 indexed wavSha256, string isrc, address indexed owner);

                    constructor() {
                        admin = msg.sender;
                    }

                    function anchorMaster(bytes32 wavSha256, string calldata isrc) external {
                        require(wavSha256 != bytes32(0), "Invalid digest");
                        require(masters[wavSha256].registeredAt == 0, "Already anchored");
                        masters[wavSha256] = MasterRecord({
                            wavSha256: wavSha256,
                            isrc: isrc,
                            owner: msg.sender,
                            registeredAt: block.timestamp
                        });
                        emit MasterAnchored(wavSha256, isrc, msg.sender);
                    }

                    function getMasterOwner(bytes32 wavSha256) external view returns (address) {
                        return masters[wavSha256].owner;
                    }
                }
            """.trimIndent(),
            abiJson = """
                [
                  {"type":"function","name":"admin","inputs":[],"outputs":[{"name":"","type":"address"}],"stateMutability":"view"},
                  {"type":"function","name":"anchorMaster","inputs":[{"name":"wavSha256","type":"bytes32"},{"name":"isrc","type":"string"}],"outputs":[],"stateMutability":"nonpayable"},
                  {"type":"function","name":"getMasterOwner","inputs":[{"name":"wavSha256","type":"bytes32"}],"outputs":[{"name":"","type":"address"}],"stateMutability":"view"}
                ]
            """.trimIndent()
        ),
        SolidityTemplate(
            id = "anika_royalty_splitter",
            name = "AnikaRoyaltySplitter",
            description = "Non-custodial ETH royalty distribution contract with explicit pull/release.",
            compilerPragma = "^0.8.24",
            sourceCode = """
                // SPDX-License-Identifier: MIT
                pragma solidity ^0.8.24;

                contract AnikaRoyaltySplitter {
                    address public immutable primaryCreator;
                    address public immutable studioTreasury;
                    uint256 public constant CREATOR_BPS = 5000;

                    event RoyaltyDistributed(uint256 totalWei, uint256 creatorWei, uint256 studioWei);

                    constructor(address _primaryCreator, address _studioTreasury) {
                        require(_primaryCreator != address(0) && _studioTreasury != address(0), "Zero address");
                        primaryCreator = _primaryCreator;
                        studioTreasury = _studioTreasury;
                    }

                    function distribute() external payable {
                        require(msg.value > 0, "Zero value");
                        uint256 creatorShare = (msg.value * CREATOR_BPS) / 10000;
                        uint256 studioShare = msg.value - creatorShare;
                        (bool ok1, ) = primaryCreator.call{value: creatorShare}("");
                        require(ok1, "Creator transfer failed");
                        (bool ok2, ) = studioTreasury.call{value: studioShare}("");
                        require(ok2, "Studio transfer failed");
                        emit RoyaltyDistributed(msg.value, creatorShare, studioShare);
                    }
                }
            """.trimIndent(),
            abiJson = """
                [
                  {"type":"function","name":"primaryCreator","inputs":[],"outputs":[{"name":"","type":"address"}],"stateMutability":"view"},
                  {"type":"function","name":"studioTreasury","inputs":[],"outputs":[{"name":"","type":"address"}],"stateMutability":"view"},
                  {"type":"function","name":"CREATOR_BPS","inputs":[],"outputs":[{"name":"","type":"uint256"}],"stateMutability":"view"},
                  {"type":"function","name":"distribute","inputs":[],"outputs":[],"stateMutability":"payable"}
                ]
            """.trimIndent()
        ),
        SolidityTemplate(
            id = "base_sepolia_erc20",
            name = "BaseTestnetErc20",
            description = "Lightweight ERC-20 testnet contract for Base Sepolia (84532) read/write inspection.",
            compilerPragma = "^0.8.24",
            sourceCode = """
                // SPDX-License-Identifier: MIT
                pragma solidity ^0.8.24;

                contract BaseTestnetErc20 {
                    string public name;
                    string public symbol;
                    uint8 public constant decimals = 18;
                    uint256 public totalSupply;
                    mapping(address => uint256) public balanceOf;

                    event Transfer(address indexed from, address indexed to, uint256 value);

                    constructor(string memory _name, string memory _symbol, uint256 initialSupply) {
                        name = _name;
                        symbol = _symbol;
                        totalSupply = initialSupply;
                        balanceOf[msg.sender] = initialSupply;
                        emit Transfer(address(0), msg.sender, initialSupply);
                    }

                    function transfer(address to, uint256 value) external returns (bool) {
                        require(to != address(0), "Invalid recipient");
                        require(balanceOf[msg.sender] >= value, "Insufficient balance");
                        balanceOf[msg.sender] -= value;
                        balanceOf[to] += value;
                        emit Transfer(msg.sender, to, value);
                        return true;
                    }
                }
            """.trimIndent(),
            abiJson = """
                [
                  {"type":"function","name":"name","inputs":[],"outputs":[{"name":"","type":"string"}],"stateMutability":"view"},
                  {"type":"function","name":"symbol","inputs":[],"outputs":[{"name":"","type":"string"}],"stateMutability":"view"},
                  {"type":"function","name":"decimals","inputs":[],"outputs":[{"name":"","type":"uint8"}],"stateMutability":"view"},
                  {"type":"function","name":"totalSupply","inputs":[],"outputs":[{"name":"","type":"uint256"}],"stateMutability":"view"},
                  {"type":"function","name":"balanceOf","inputs":[{"name":"account","type":"address"}],"outputs":[{"name":"","type":"uint256"}],"stateMutability":"view"},
                  {"type":"function","name":"transfer","inputs":[{"name":"to","type":"address"},{"name":"value","type":"uint256"}],"outputs":[{"name":"","type":"bool"}],"stateMutability":"nonpayable"}
                ]
            """.trimIndent()
        )
    )

    fun analyzeSoliditySource(source: String): SolidityAnalysisReport {
        val lines = source.lines()
        val hasSpdx = lines.any { it.contains("SPDX-License-Identifier:", ignoreCase = true) }
        val pragmaLine = lines.firstOrNull { it.trim().startsWith("pragma solidity") }?.trim()

        val contractRegex = Regex("""\bcontract\s+([A-Za-z_][A-Za-z0-9_]*)""")
        val functionRegex = Regex("""\bfunction\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
        val eventRegex = Regex("""\bevent\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""")

        val contracts = contractRegex.findAll(source).map { it.groupValues[1] }.distinct().toList()
        val functions = functionRegex.findAll(source).map { it.groupValues[1] }.distinct().toList()
        val events = eventRegex.findAll(source).map { it.groupValues[1] }.distinct().toList()

        val warnings = mutableListOf<String>()
        if (!hasSpdx) {
            warnings.add("Missing SPDX-License-Identifier header.")
        }
        if (pragmaLine == null) {
            warnings.add("Missing `pragma solidity` compiler directive.")
        }
        if (contracts.isEmpty()) {
            warnings.add("No `contract` declaration detected.")
        }
        if (source.contains("tx.origin")) {
            warnings.add("Security risk: `tx.origin` authentication detected; prefer `msg.sender`.")
        }
        if (source.contains("selfdestruct")) {
            warnings.add("Deprecation warning: `selfdestruct` is restricted in recent EVM forks.")
        }
        if (source.contains("delegatecall")) {
            warnings.add("Audit notice: `delegatecall` detected; verify storage layout and target immutability.")
        }

        return SolidityAnalysisReport(
            contractNames = contracts,
            hasSpdxIdentifier = hasSpdx,
            pragmaDirective = pragmaLine,
            functionNames = functions,
            eventNames = events,
            securityWarnings = warnings,
            lineCount = lines.size,
            isReadyForCompilation = contracts.isNotEmpty() && pragmaLine != null
        )
    }

    private val abiListAdapter by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val listType = Types.newParameterizedType(List::class.java, Map::class.java)
        moshi.adapter<List<Map<String, Any?>>>(listType)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseAbiJson(abiJson: String): Result<List<ParsedAbiFunction>> = runCatching {
        val trimmed = abiJson.trim()
        require(trimmed.startsWith("[")) { "ABI JSON must be a JSON array `[...]`." }
        val arr = abiListAdapter.fromJson(trimmed) ?: emptyList()
        val out = mutableListOf<ParsedAbiFunction>()
        for (item in arr) {
            val type = (item["type"] as? String) ?: "function"
            if (type != "function") continue
            val name = (item["name"] as? String).orEmpty().trim()
            if (name.isEmpty()) continue

            val inputs = (item["inputs"] as? List<*>) ?: emptyList<Any?>()
            val inputTypes = mutableListOf<String>()
            val inputDescs = mutableListOf<String>()
            inputs.forEachIndexed { j, rawParam ->
                val p = rawParam as? Map<*, *> ?: return@forEachIndexed
                val pType = (p["type"] as? String).orEmpty().ifBlank { "uint256" }
                val pName = (p["name"] as? String).orEmpty().ifBlank { "arg$j" }
                inputTypes.add(pType)
                inputDescs.add("$pType $pName")
            }

            val outputs = (item["outputs"] as? List<*>) ?: emptyList<Any?>()
            val outputDescs = mutableListOf<String>()
            for (rawOut in outputs) {
                val o = rawOut as? Map<*, *> ?: continue
                outputDescs.add((o["type"] as? String).orEmpty().ifBlank { "bytes32" })
            }

            val signature = "$name(${inputTypes.joinToString(",")})"
            val hashHex = Hash.sha3String(signature)
            val selector = "0x" + hashHex.removePrefix("0x").take(8)
            val mutability = (item["stateMutability"] as? String).orEmpty().ifBlank { "nonpayable" }
            val isReadOnly = mutability == "view" || mutability == "pure"

            out.add(
                ParsedAbiFunction(
                    name = name,
                    signature = signature,
                    selectorHex = selector,
                    stateMutability = mutability,
                    inputsSummary = inputDescs.joinToString(", ").ifBlank { "none" },
                    outputsSummary = outputDescs.joinToString(", ").ifBlank { "void" },
                    isReadOnly = isReadOnly
                )
            )
        }
        out
    }

    fun validateDeploymentPreflight(
        network: BaseNetworkEnvironment,
        contractName: String,
        bytecodeHex: String,
        abiJson: String,
        estimatedGas: Long,
        gasPriceGwei: String,
        estimatedCostEth: String,
        humanApproved: Boolean
    ): Result<TestnetDeploymentPlan> = runCatching {
        require(contractName.trim().isNotEmpty()) { "Contract name is required." }
        val cleanHex = bytecodeHex.trim()
        require(cleanHex.startsWith("0x") && cleanHex.length > 2) {
            "Compiled EVM bytecode must start with 0x and be non-empty."
        }
        val payloadHex = cleanHex.removePrefix("0x")
        require(payloadHex.length % 2 == 0 && payloadHex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "Compiled bytecode must be valid even-length hex."
        }
        val parsedAbi = parseAbiJson(abiJson).getOrThrow()
        require(humanApproved) {
            "Explicit human approval required before preparing a ${network.networkName} deployment."
        }
        TestnetDeploymentPlan(
            network = network,
            contractName = contractName.trim(),
            bytecodeBytes = payloadHex.length / 2,
            abiFunctionCount = parsedAbi.size,
            estimatedGas = estimatedGas.coerceAtLeast(21_000L),
            gasPriceGwei = gasPriceGwei,
            estimatedCostEth = estimatedCostEth,
            humanApproved = true,
            safetyNotice = if (network.isTestnet) {
                "Testnet workflow (${network.shortLabel}). Private keys are never stored in Firestore or exposed in the UI; execute final broadcast in your hardware/non-custodial wallet."
            } else {
                "PRODUCTION Base Mainnet (${network.chainId}) selected. Double-check audited bytecode and confirm manually in your external signer."
            }
        )
    }
}
