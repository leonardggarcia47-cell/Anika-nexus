// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "../contracts/AnikaSmartContractTemplates.sol";

interface VmDeploy {
    function startBroadcast() external;
    function stopBroadcast() external;
    function envOr(string calldata name, address defaultValue) external returns (address);
}

/**
 * @title DeployAnikaTemplates
 * @notice Explicit-authorization Foundry deployment script for Base Mainnet (Chain ID 8453).
 *         Run with encrypted keystore (`--account anika-founder`) or hardware wallet (`--ledger`).
 *         Never pass raw private keys in files or source control.
 *
 * Example:
 *   forge script script/DeployAnikaTemplates.s.sol:DeployAnikaTemplates \
 *     --rpc-url $BASE_MAINNET_RPC_URL --account anika-founder --broadcast --verify
 */
contract DeployAnikaTemplates {
    VmDeploy private constant vm = VmDeploy(address(uint160(uint256(keccak256("hevm cheat code")))));

    uint256 public constant BASE_MAINNET_CHAIN_ID = 8453;
    address public constant DEFAULT_FOUNDER_ADMIN = 0x2E85106E70B556bc88dd36131A2650b1bd81dF16;

    function run() external returns (AnikaTreasuryPolicyVault treasuryVault) {
        require(block.chainid == BASE_MAINNET_CHAIN_ID, "BASE_MAINNET_8453_ONLY");
        address admin = vm.envOr("ANIKA_FOUNDER_ADMIN", DEFAULT_FOUNDER_ADMIN);
        require(admin != address(0), "ZERO_ADMIN");

        vm.startBroadcast();
        treasuryVault = new AnikaTreasuryPolicyVault(admin);
        vm.stopBroadcast();
    }
}
