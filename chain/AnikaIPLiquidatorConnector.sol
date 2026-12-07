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

/**
 * @title AnikaIPLiquidatorConnector
 * @notice On-chain collateral verification, locking, ETH loan drawdown/repayment,
 *         repayment-protection grace period, and liquidation adapter for AnikaIPCatalog
 *         on Base Mainnet (Chain ID 8453).
 */
contract AnikaIPLiquidatorConnector {
    IAnikaIPCatalog public immutable ipCatalog;
    address public immutable vaultAdmin;

    uint256 public constant BPS_DENOMINATOR = 10_000;
    uint256 public constant MAX_LTV_BPS = 5_000;          // 50% max initial Loan-to-Value
    uint256 public constant LIQUIDATION_LTV_BPS = 7_500;  // 75% LTV liquidation threshold
    uint64 public constant DEFAULT_LOAN_TERM = 90 days;
    uint64 public constant REPAYMENT_GRACE_PERIOD = 14 days;

    struct CollateralPosition {
        bytes32 recordId;
        bytes32 audioHash;
        address owner;
        uint256 valuationWei;
        uint256 loanDrawnWei;
        uint64 lockedAt;
        uint64 dueAt;
        uint64 graceEndsAt;
        bool isLocked;
        bool isLiquidated;
    }

    mapping(bytes32 => CollateralPosition) public positions;
    uint256 public totalLockedValuationWei;
    uint256 public totalOutstandingDebtWei;
    uint256 public activePositionCount;
    bool public paused;

    uint256 private _unlocked = 1;

    event CollateralVerifiedAndLocked(
        bytes32 indexed recordId,
        address indexed owner,
        bytes32 indexed audioHash,
        uint256 valuationWei,
        uint64 lockedAt
    );
    event ValuationUpdated(
        bytes32 indexed recordId,
        uint256 previousValuationWei,
        uint256 newValuationWei,
        address indexed updatedBy
    );
    event LoanDrawn(
        bytes32 indexed recordId,
        address indexed borrower,
        uint256 amountWei,
        uint256 totalDebtWei,
        uint64 dueAt,
        uint64 graceEndsAt
    );
    event LoanRepaid(
        bytes32 indexed recordId,
        address indexed borrower,
        uint256 amountWei,
        uint256 remainingDebtWei
    );
    event RepaymentProtectionExtended(
        bytes32 indexed recordId,
        uint64 newDueAt,
        uint64 newGraceEndsAt,
        address indexed grantedBy
    );
    event CollateralReleased(bytes32 indexed recordId, address indexed owner);
    event CollateralLiquidated(
        bytes32 indexed recordId,
        address indexed previousOwner,
        address indexed beneficiary,
        uint256 settledDebtWei,
        uint256 valuationAtLiquidationWei,
        string reason
    );
    event LiquidityDeposited(address indexed sender, uint256 amountWei);
    event LiquidityWithdrawn(address indexed recipient, uint256 amountWei);
    event PauseStateChanged(bool paused, address indexed changedBy);

    error ZeroAddress();
    error ZeroAmount();
    error Unauthorized();
    error ContractPaused();
    error ReentrancyDetected();
    error UnregisteredIP();
    error AlreadyLocked();
    error NotLocked();
    error AlreadyLiquidated();
    error ActiveLoanBalance();
    error ExceedsLtvLimit();
    error InsufficientVaultLiquidity();
    error TransferFailed();
    error InsufficientRepayment();
    error NotLiquidatable();
    error InvalidExtension();

    modifier onlyAdmin() {
        if (msg.sender != vaultAdmin) revert Unauthorized();
        _;
    }

    modifier whenNotPaused() {
        if (paused) revert ContractPaused();
        _;
    }

    modifier nonReentrant() {
        if (_unlocked != 1) revert ReentrancyDetected();
        _unlocked = 2;
        _;
        _unlocked = 1;
    }

    constructor(address _ipCatalogAddress, address _vaultAdmin) {
        if (_ipCatalogAddress == address(0) || _vaultAdmin == address(0)) revert ZeroAddress();
        ipCatalog = IAnikaIPCatalog(_ipCatalogAddress);
        vaultAdmin = _vaultAdmin;
    }

    function setPaused(bool _paused) external onlyAdmin {
        paused = _paused;
        emit PauseStateChanged(_paused, msg.sender);
    }

    /**
     * @notice Funds the vault with ETH liquidity for collateralized loan drawdowns.
     */
    function depositLiquidity() external payable {
        if (msg.value == 0) revert ZeroAmount();
        emit LiquidityDeposited(msg.sender, msg.value);
    }

    /**
     * @notice Allows vault admin to withdraw idle ETH liquidity not needed by active transfers.
     */
    function withdrawExcessLiquidity(address payable recipient, uint256 amountWei)
        external
        onlyAdmin
        nonReentrant
    {
        if (recipient == address(0)) revert ZeroAddress();
        if (amountWei == 0) revert ZeroAmount();
        if (amountWei > address(this).balance) revert InsufficientVaultLiquidity();

        (bool success, ) = recipient.call{value: amountWei}("");
        if (!success) revert TransferFailed();
        emit LiquidityWithdrawn(recipient, amountWei);
    }

    /**
     * @notice Verifies on-chain IP ownership from AnikaIPCatalog and locks the record as vault collateral.
     */
    function verifyAndLockIP(bytes32 recordId, uint256 valuationWei) external whenNotPaused {
        if (valuationWei == 0) revert ZeroAmount();

        (
            ,
            ,
            bytes32 audioHash,
            address owner,
            uint64 timestamp
        ) = ipCatalog.records(recordId);

        if (timestamp == 0 || owner == address(0)) revert UnregisteredIP();
        if (msg.sender != owner && msg.sender != vaultAdmin) revert Unauthorized();

        CollateralPosition storage existing = positions[recordId];
        if (existing.isLocked) revert AlreadyLocked();
        if (existing.isLiquidated) revert AlreadyLiquidated();

        uint64 nowTs = uint64(block.timestamp);
        positions[recordId] = CollateralPosition({
            recordId: recordId,
            audioHash: audioHash,
            owner: owner,
            valuationWei: valuationWei,
            loanDrawnWei: 0,
            lockedAt: nowTs,
            dueAt: 0,
            graceEndsAt: 0,
            isLocked: true,
            isLiquidated: false
        });

        totalLockedValuationWei += valuationWei;
        activePositionCount += 1;

        emit CollateralVerifiedAndLocked(recordId, owner, audioHash, valuationWei, nowTs);
    }

    /**
     * @notice Updates appraisal valuation for a locked IP position (reconciles LTV & health factor).
     */
    function updateValuation(bytes32 recordId, uint256 newValuationWei) external onlyAdmin {
        if (newValuationWei == 0) revert ZeroAmount();
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();

        uint256 prev = pos.valuationWei;
        pos.valuationWei = newValuationWei;
        totalLockedValuationWei = totalLockedValuationWei - prev + newValuationWei;

        emit ValuationUpdated(recordId, prev, newValuationWei, msg.sender);
    }

    /**
     * @notice Draws ETH liquidity against locked IP collateral up to the 50% MAX_LTV_BPS limit.
     *         Automatically sets the default 90-day maturity and 14-day repayment protection grace period.
     */
    function drawLoan(bytes32 recordId, uint256 amountWei) external whenNotPaused nonReentrant {
        if (amountWei == 0) revert ZeroAmount();
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();
        if (msg.sender != pos.owner) revert Unauthorized();

        uint256 maxLoan = (pos.valuationWei * MAX_LTV_BPS) / BPS_DENOMINATOR;
        if (pos.loanDrawnWei + amountWei > maxLoan) revert ExceedsLtvLimit();
        if (amountWei > address(this).balance) revert InsufficientVaultLiquidity();

        pos.loanDrawnWei += amountWei;
        totalOutstandingDebtWei += amountWei;

        if (pos.dueAt == 0) {
            uint64 due = uint64(block.timestamp) + DEFAULT_LOAN_TERM;
            pos.dueAt = due;
            pos.graceEndsAt = due + REPAYMENT_GRACE_PERIOD;
        }

        (bool success, ) = payable(msg.sender).call{value: amountWei}("");
        if (!success) revert TransferFailed();

        emit LoanDrawn(recordId, msg.sender, amountWei, pos.loanDrawnWei, pos.dueAt, pos.graceEndsAt);
    }

    /**
     * @notice Repays active loan debt against locked IP collateral. Refunds any overpayment automatically.
     *         Paying down to healthy LTV keeps repayment protection intact; zero debt clears maturity.
     */
    function repayLoan(bytes32 recordId) external payable nonReentrant {
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();
        if (msg.value == 0 || pos.loanDrawnWei == 0) revert InsufficientRepayment();

        uint256 applied;
        uint256 refund;
        if (msg.value >= pos.loanDrawnWei) {
            applied = pos.loanDrawnWei;
            refund = msg.value - pos.loanDrawnWei;
            pos.loanDrawnWei = 0;
            pos.dueAt = 0;
            pos.graceEndsAt = 0;
        } else {
            applied = msg.value;
            pos.loanDrawnWei -= applied;
        }

        totalOutstandingDebtWei -= applied;

        if (refund > 0) {
            (bool success, ) = payable(msg.sender).call{value: refund}("");
            if (!success) revert TransferFailed();
        }

        emit LoanRepaid(recordId, msg.sender, applied, pos.loanDrawnWei);
    }

    /**
     * @notice Grants an explicit repayment-protection extension (forbearance window) to a borrower.
     */
    function extendRepaymentProtection(bytes32 recordId, uint64 additionalSeconds) external onlyAdmin {
        if (additionalSeconds == 0) revert InvalidExtension();
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();
        if (pos.loanDrawnWei == 0) revert InvalidExtension();

        uint64 baseDue = pos.dueAt > uint64(block.timestamp) ? pos.dueAt : uint64(block.timestamp);
        pos.dueAt = baseDue + additionalSeconds;
        pos.graceEndsAt = pos.dueAt + REPAYMENT_GRACE_PERIOD;

        emit RepaymentProtectionExtended(recordId, pos.dueAt, pos.graceEndsAt, msg.sender);
    }

    /**
     * @notice Releases the IP collateral lock once any associated loan balance is zero.
     */
    function releaseIPCollateral(bytes32 recordId) external {
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();
        if (msg.sender != pos.owner && msg.sender != vaultAdmin) revert Unauthorized();
        if (pos.loanDrawnWei > 0) revert ActiveLoanBalance();

        pos.isLocked = false;
        totalLockedValuationWei -= pos.valuationWei;
        activePositionCount -= 1;

        emit CollateralReleased(recordId, pos.owner);
    }

    /**
     * @notice Marks an eligible delinquent or under-collateralized position as liquidated after
     *         repayment-protection checks pass. Admin-only to enforce formal notice & audit trail.
     */
    function liquidateCollateral(bytes32 recordId, address beneficiary) external onlyAdmin {
        if (beneficiary == address(0)) revert ZeroAddress();
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) revert NotLocked();

        (bool eligible, string memory reason) = isLiquidatable(recordId);
        if (!eligible) revert NotLiquidatable();

        address previousOwner = pos.owner;
        uint256 settledDebt = pos.loanDrawnWei;
        uint256 valuation = pos.valuationWei;

        pos.isLocked = false;
        pos.isLiquidated = true;
        pos.loanDrawnWei = 0;
        pos.owner = beneficiary;

        totalLockedValuationWei -= valuation;
        totalOutstandingDebtWei -= settledDebt;
        activePositionCount -= 1;

        emit CollateralLiquidated(recordId, previousOwner, beneficiary, settledDebt, valuation, reason);
    }

    /**
     * @notice Returns outstanding loan debt for a recordId.
     */
    function getOutstandingBalance(bytes32 recordId) external view returns (uint256) {
        return positions[recordId].loanDrawnWei;
    }

    /**
     * @notice Returns remaining borrowable credit in wei under MAX_LTV_BPS.
     */
    function getAvailableCredit(bytes32 recordId) external view returns (uint256) {
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked) return 0;
        uint256 maxLoan = (pos.valuationWei * MAX_LTV_BPS) / BPS_DENOMINATOR;
        return maxLoan > pos.loanDrawnWei ? maxLoan - pos.loanDrawnWei : 0;
    }

    /**
     * @notice Returns health factor in basis points relative to LIQUIDATION_LTV_BPS.
     *         10_000 = exactly at liquidation threshold; type(uint256).max when debt is 0.
     */
    function getHealthFactorBps(bytes32 recordId) public view returns (uint256) {
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked || pos.loanDrawnWei == 0) return type(uint256).max;
        uint256 liqThresholdWei = (pos.valuationWei * LIQUIDATION_LTV_BPS) / BPS_DENOMINATOR;
        return (liqThresholdWei * BPS_DENOMINATOR) / pos.loanDrawnWei;
    }

    /**
     * @notice Checks liquidation eligibility while honoring the 14-day repayment protection grace period.
     *         A position is liquidatable only when debt > 0 AND either:
     *         (1) LTV >= 75% (health factor < 10_000 bps) after initial lock, or
     *         (2) current timestamp is strictly past graceEndsAt.
     */
    function isLiquidatable(bytes32 recordId)
        public
        view
        returns (bool eligible, string memory reason)
    {
        CollateralPosition storage pos = positions[recordId];
        if (!pos.isLocked || pos.loanDrawnWei == 0) {
            return (false, "NO_ACTIVE_DEBT");
        }
        if (pos.graceEndsAt > 0 && block.timestamp > pos.graceEndsAt) {
            return (true, "PAST_GRACE_PERIOD");
        }
        if (getHealthFactorBps(recordId) < BPS_DENOMINATOR) {
            return (true, "EXCEEDS_LIQUIDATION_LTV");
        }
        if (pos.dueAt > 0 && block.timestamp > pos.dueAt) {
            return (false, "IN_REPAYMENT_GRACE_PERIOD");
        }
        return (false, "HEALTHY");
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
        CollateralPosition storage pos = positions[recordId];
        eligible = (timestamp > 0 && owner == wallet && !pos.isLocked && !pos.isLiquidated);
    }

    receive() external payable {
        if (msg.value > 0) {
            emit LiquidityDeposited(msg.sender, msg.value);
        }
    }
}
