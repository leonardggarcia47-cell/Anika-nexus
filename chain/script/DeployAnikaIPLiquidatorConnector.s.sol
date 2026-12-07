// SPDX-License-Identifier: MIT
pragma solidity ^0.8.23;

import "../AnikaIPLiquidatorConnector.sol";

interface Vm {
    function envUint(string calldata name) external view returns (uint256);
    function envOr(string calldata name, address defaultValue) external view returns (address);
    function startBroadcast(uint256 privateKey) external;
    function stopBroadcast() external;
}

/**
 * @title DeployAnikaIPLiquidatorConnector
 * @notice Self-contained Foundry deployment script for Base Mainnet (Chain ID 8453).
 *
 * Required environment variables:
 *   DEPLOYER_PRIVATE_KEY  — deployer private key (never commit to source control)
 * Optional overrides:
 *   IP_CATALOG_ADDRESS    — defaults to 0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF
 *   VAULT_ADMIN_ADDRESS   — defaults to 0x2E85106E70B556bc88dd36131A2650b1bd81dF16
 *
 * Usage:
 *   forge script script/DeployAnikaIPLiquidatorConnector.s.sol:DeployAnikaIPLiquidatorConnector \
 *     --rpc-url base_mainnet --broadcast --verify
 */
contract DeployAnikaIPLiquidatorConnector {
    Vm private constant vm = Vm(address(uint160(uint256(keccak256("hevm cheat code")))));

    address public constant DEFAULT_IP_CATALOG = 0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF;
    address public constant DEFAULT_VAULT_ADMIN = 0x2E85106E70B556bc88dd36131A2650b1bd81dF16;

    function run() external returns (AnikaIPLiquidatorConnector connector) {
        uint256 deployerKey = vm.envUint("DEPLOYER_PRIVATE_KEY");
        address ipCatalog = vm.envOr("IP_CATALOG_ADDRESS", DEFAULT_IP_CATALOG);
        address vaultAdmin = vm.envOr("VAULT_ADMIN_ADDRESS", DEFAULT_VAULT_ADMIN);

        vm.startBroadcast(deployerKey);
        connector = new AnikaIPLiquidatorConnector(ipCatalog, vaultAdmin);
        vm.stopBroadcast();
    }
}
