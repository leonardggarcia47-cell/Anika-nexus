// SPDX-License-Identifier: MIT
pragma solidity ^0.8.23;

interface IAnikaIPCatalog {
    struct IPRecord {
        string title;
        string ipfsMetadataURI;
        bytes32 audioHash;
        address owner;
        uint64 timestamp;
    }

    function records(bytes32 recordId)
        external
        view
        returns (
            string memory title,
            string memory ipfsMetadataURI,
            bytes32 audioHash,
            address owner,
            uint64 timestamp
        );
}

contract AnikaIPLiquidatorConnector {
    IAnikaIPCatalog public immutable ipCatalog;
    address public immutable vaultAdmin;

    struct CollateralPosition {
        bytes32 recordId;
        bytes32 audioHash;
        address owner;
        uint256 valuationWei;
        uint256 loanDrawnWei;
        bool isLocked;
    }

    mapping(bytes32 => CollateralPosition) public positions;

    event CollateralVerifiedAndLocked(
        bytes32 indexed recordId,
        address indexed owner,
        bytes32 indexed audioHash,
        uint256 valuationWei
    );
    event CollateralReleased(bytes32 indexed recordId, address indexed owner);

    error Unauthorized();
    error UnregisteredIP();
    error AlreadyLocked();
    error ActiveLoanBalance();

    modifier onlyAdmin() {
        if (msg.sender != vaultAdmin) revert Unauthorized();
        _;
    }

    constructor(address _ipCatalogAddress, address _vaultAdmin) {
        ipCatalog = IAnikaIPCatalog(_ipCatalogAddress);
        vaultAdmin = _vaultAdmin;
    }

    /**
     * @notice Verifies on-chain IP ownership from AnikaIPCatalog and locks the record as vault collateral.
     */
    function verifyAndLockIP(bytes32 recordId, uint256 valuationWei) external {
        (
            ,
            ,
            bytes32 audioHash,
            address owner,
            uint64 timestamp
        ) = ipCatalog.records(recordId);

        if (timestamp == 0 || owner == address(0)) revert UnregisteredIP();
        if (msg.sender != owner && msg.sender != vaultAdmin) revert Unauthorized();
        if (positions[recordId].isLocked) revert AlreadyLocked();

        positions[recordId] = CollateralPosition({
            recordId: recordId,
            audioHash: audioHash,
            owner: owner,
            valuationWei: valuationWei,
            loanDrawnWei: 0,
            isLocked: true
        });

        emit CollateralVerifiedAndLocked(recordId, owner, audioHash, valuationWei);
    }

    /**
     * @notice Releases the IP collateral lock once any associated loan balance is zero.
     */
    function releaseIPCollateral(bytes32 recordId) external {
        CollateralPosition storage pos = positions[recordId];
        if (msg.sender != pos.owner && msg.sender != vaultAdmin) revert Unauthorized();
        if (pos.loanDrawnWei > 0) revert ActiveLoanBalance();

        pos.isLocked = false;
        emit CollateralReleased(recordId, pos.owner);
    }

    /**
     * @notice Read-only verification check for the IP-LIQUIDATOR UI.
     */
    function isCollateralEligible(bytes32 recordId, address wallet)
        external
        view
        returns (bool eligible, bytes32 audioHash, string memory title)
    {
        uint64 timestamp;
        address owner;
        (title, , audioHash, owner, timestamp) = ipCatalog.records(recordId);
        eligible = (timestamp > 0 && owner == wallet && !positions[recordId].isLocked);
    }
}
