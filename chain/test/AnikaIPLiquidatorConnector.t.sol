// SPDX-License-Identifier: MIT
pragma solidity ^0.8.23;

import "../AnikaIPLiquidatorConnector.sol";

interface VmTest {
    function prank(address msgSender) external;
    function deal(address who, uint256 newBalance) external;
    function warp(uint256 newTimestamp) external;
    function expectRevert(bytes4 revertSelector) external;
}

contract MockAnikaIPCatalog is IAnikaIPCatalog {
    mapping(bytes32 => IPRecord) private _records;

    function register(
        bytes32 recordId,
        string calldata title,
        string calldata uri,
        bytes32 audioHash,
        address owner
    ) external {
        _records[recordId] = IPRecord({
            title: title,
            ipfsMetadataURI: uri,
            audioHash: audioHash,
            owner: owner,
            timestamp: uint64(block.timestamp)
        });
    }

    function records(bytes32 recordId)
        external
        view
        override
        returns (
            string memory title,
            string memory ipfsMetadataURI,
            bytes32 audioHash,
            address owner,
            uint64 timestamp
        )
    {
        IPRecord storage r = _records[recordId];
        return (r.title, r.ipfsMetadataURI, r.audioHash, r.owner, r.timestamp);
    }
}

contract AnikaIPLiquidatorConnectorTest {
    VmTest private constant vm = VmTest(address(uint160(uint256(keccak256("hevm cheat code")))));

    MockAnikaIPCatalog internal catalog;
    AnikaIPLiquidatorConnector internal connector;

    address internal constant ADMIN = address(0xA11CE);
    address internal constant OWNER = address(0xB0B);
    address internal constant STRANGER = address(0xCAFE);
    bytes32 internal constant RECORD_ID = keccak256("garcia-sounds:suno_01");
    bytes32 internal constant AUDIO_HASH = keccak256("audio:wav:suno_01");

    function setUp() public {
        vm.warp(1_700_000_000);
        catalog = new MockAnikaIPCatalog();
        connector = new AnikaIPLiquidatorConnector(address(catalog), ADMIN);
        catalog.register(RECORD_ID, "them dirty rymes", "ipfs://QmSuno01", AUDIO_HASH, OWNER);
        vm.deal(address(connector), 20 ether);
        vm.deal(OWNER, 10 ether);
    }

    function testLockDrawRepayAndReleaseLifecycle() public {
        (bool eligible, bytes32 h, ) = connector.isCollateralEligible(RECORD_ID, OWNER);
        require(eligible && h == AUDIO_HASH, "should be eligible");

        vm.prank(OWNER);
        connector.verifyAndLockIP(RECORD_ID, 4 ether);
        require(connector.getAvailableCredit(RECORD_ID) == 2 ether, "50% LTV credit mismatch");

        vm.prank(OWNER);
        connector.drawLoan(RECORD_ID, 1.5 ether);
        require(connector.getOutstandingBalance(RECORD_ID) == 1.5 ether, "debt mismatch");

        // Cannot release while loan active
        vm.prank(OWNER);
        vm.expectRevert(AnikaIPLiquidatorConnector.ActiveLoanBalance.selector);
        connector.releaseIPCollateral(RECORD_ID);

        // Repay with overpayment refund
        uint256 beforeBal = OWNER.balance;
        vm.prank(OWNER);
        connector.repayLoan{value: 2 ether}(RECORD_ID);
        require(connector.getOutstandingBalance(RECORD_ID) == 0, "debt should be zero");
        require(OWNER.balance == beforeBal - 1.5 ether, "refund mismatch");

        vm.prank(OWNER);
        connector.releaseIPCollateral(RECORD_ID);
        (, , , , , , , , bool isLocked, ) = connector.positions(RECORD_ID);
        require(!isLocked, "should be unlocked");
    }

    function testPreventDuplicateLockAndLtvOverflow() public {
        vm.prank(OWNER);
        connector.verifyAndLockIP(RECORD_ID, 2 ether);

        vm.prank(OWNER);
        vm.expectRevert(AnikaIPLiquidatorConnector.AlreadyLocked.selector);
        connector.verifyAndLockIP(RECORD_ID, 2 ether);

        vm.prank(OWNER);
        vm.expectRevert(AnikaIPLiquidatorConnector.ExceedsLtvLimit.selector);
        connector.drawLoan(RECORD_ID, 1.01 ether);
    }

    function testGracePeriodProtectionAndLiquidation() public {
        vm.prank(OWNER);
        connector.verifyAndLockIP(RECORD_ID, 4 ether);

        vm.prank(OWNER);
        connector.drawLoan(RECORD_ID, 2 ether);

        // 1 day past dueAt (still inside 14-day grace period) -> protected!
        vm.warp(block.timestamp + connector.DEFAULT_LOAN_TERM() + 1 days);
        (bool liqDuringGrace, ) = connector.isLiquidatable(RECORD_ID);
        require(!liqDuringGrace, "must honor repayment grace period");

        // Past graceEndsAt -> liquidatable by admin
        vm.warp(block.timestamp + connector.REPAYMENT_GRACE_PERIOD() + 1);
        (bool liqAfterGrace, ) = connector.isLiquidatable(RECORD_ID);
        require(liqAfterGrace, "should be liquidatable after grace period");

        vm.prank(STRANGER);
        vm.expectRevert(AnikaIPLiquidatorConnector.Unauthorized.selector);
        connector.liquidateCollateral(RECORD_ID, ADMIN);

        vm.prank(ADMIN);
        connector.liquidateCollateral(RECORD_ID, ADMIN);
        require(connector.totalOutstandingDebtWei() == 0, "debt accounting cleared");
    }
}
