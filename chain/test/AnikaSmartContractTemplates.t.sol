// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

import "../contracts/AnikaSmartContractTemplates.sol";

interface VmTemplates {
    function prank(address msgSender) external;
    function deal(address who, uint256 newBalance) external;
    function warp(uint256 newTimestamp) external;
    function expectRevert(bytes4 revertSelector) external;
}

/**
 * @title AnikaSmartContractTemplatesTest
 * @notice Foundry unit tests for Phase 7 audited Base Mainnet (Chain ID 8453) templates:
 *         AnikaTreasuryPolicyVault, AnikaRoyaltySplitter, and AnikaIpTokenERC20.
 */
contract AnikaSmartContractTemplatesTest {
    VmTemplates private constant vm = VmTemplates(address(uint160(uint256(keccak256("hevm cheat code")))));

    address private constant FOUNDER = address(0x2E85106E70B556bc88dd36131A2650b1bd81dF16);
    address private constant PAYEE_A = address(0xA11CE);
    address private constant PAYEE_B = address(0xB0B);
    address private constant STRANGER = address(0xBAD);

    function testTreasuryEnforcesPerTxAndDailyLimits() public {
        AnikaTreasuryPolicyVault vault = new AnikaTreasuryPolicyVault(FOUNDER);
        vm.deal(address(vault), 1 ether);
        vm.warp(1_700_000_000);

        // Unauthorized caller blocked
        vm.prank(STRANGER);
        vm.expectRevert(AnikaTreasuryPolicyVault.Unauthorized.selector);
        vault.disburse(payable(STRANGER), 0.01 ether);

        // Above 0.05 ETH per-tx limit blocked
        vm.prank(FOUNDER);
        vm.expectRevert(AnikaTreasuryPolicyVault.PerTxLimitExceeded.selector);
        vault.disburse(payable(PAYEE_A), 0.051 ether);

        // Two 0.05 ETH payouts hit exact 0.10 ETH daily cap
        vm.prank(FOUNDER);
        vault.disburse(payable(PAYEE_A), 0.05 ether);
        vm.prank(FOUNDER);
        vault.disburse(payable(PAYEE_A), 0.05 ether);
        require(vault.remainingDailyLimit() == 0, "EXPECTED_ZERO_REMAINING");

        // Third payout on same day reverts with DailyLimitExceeded
        vm.prank(FOUNDER);
        vm.expectRevert(AnikaTreasuryPolicyVault.DailyLimitExceeded.selector);
        vault.disburse(payable(PAYEE_A), 0.001 ether);

        // Next UTC day resets rolling bucket
        vm.warp(1_700_000_000 + 1 days);
        require(vault.remainingDailyLimit() == 0.10 ether, "EXPECTED_DAILY_RESET");
        vm.prank(FOUNDER);
        vault.disburse(payable(PAYEE_B), 0.02 ether);
        require(PAYEE_B.balance == 0.02 ether, "EXPECTED_PAYEE_B_RECEIPT");
    }

    function testRoyaltySplitterDistributesExactSharesAndBlocksDoubleClaim() public {
        address[] memory payees = new address[](2);
        payees[0] = PAYEE_A;
        payees[1] = PAYEE_B;
        uint16[] memory bps = new uint16[](2);
        bps[0] = 7000;
        bps[1] = 3000;

        AnikaRoyaltySplitter splitter = new AnikaRoyaltySplitter(payees, bps);
        vm.deal(address(this), 2 ether);
        (bool ok, ) = address(splitter).call{value: 1 ether}("");
        require(ok, "DEPOSIT_FAILED");

        require(splitter.pendingClaim(PAYEE_A) == 0.7 ether, "BAD_SHARE_A");
        require(splitter.pendingClaim(PAYEE_B) == 0.3 ether, "BAD_SHARE_B");

        vm.prank(PAYEE_A);
        splitter.claim();
        require(PAYEE_A.balance == 0.7 ether, "BAD_PAYOUT_A");

        // Second claim reverts with NothingDue
        vm.prank(PAYEE_A);
        vm.expectRevert(AnikaRoyaltySplitter.NothingDue.selector);
        splitter.claim();
    }

    function testRoyaltySplitterRejectsInvalidBpsSum() public {
        address[] memory payees = new address[](1);
        payees[0] = PAYEE_A;
        uint16[] memory bps = new uint16[](1);
        bps[0] = 9500;

        vm.expectRevert(AnikaRoyaltySplitter.InvalidStakeholders.selector);
        new AnikaRoyaltySplitter(payees, bps);
    }

    function testIpTokenErc20EnforcesOwnerAndSupplyCap() public {
        bytes32 recordId = keccak256("suno:track-1:base-anthem");
        AnikaIpTokenERC20 token = new AnikaIpTokenERC20("Garcia Master", "GSND", recordId, 1000 ether, FOUNDER);

        vm.prank(STRANGER);
        vm.expectRevert(AnikaIpTokenERC20.Unauthorized.selector);
        token.mint(STRANGER, 1 ether);

        vm.prank(FOUNDER);
        token.mint(PAYEE_A, 600 ether);
        require(token.totalSupply() == 600 ether, "BAD_SUPPLY");

        vm.prank(FOUNDER);
        vm.expectRevert(AnikaIpTokenERC20.SupplyCapExceeded.selector);
        token.mint(PAYEE_A, 401 ether);

        vm.prank(PAYEE_A);
        require(token.transfer(PAYEE_B, 100 ether), "TRANSFER_FAILED");
        require(token.balanceOf(PAYEE_B) == 100 ether, "BAD_BAL_B");
    }
}
