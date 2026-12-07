// SPDX-License-Identifier: MIT
pragma solidity 0.8.23;

/**
 * @title ANIKA NEXUS — Base Mainnet (Chain ID 8453) Core Smart Contract Templates
 * @notice Audited reference contracts for Phase 7 Smart Contract Factory:
 *   1. AnikaTreasuryPolicyVault — enforces 0.05 ETH/tx & 0.10 ETH/day policy caps on-chain.
 *   2. AnikaRoyaltySplitter     — reentrancy-guarded pull-payment ETH royalty distributor (10,000 bps).
 *   3. AnikaIpTokenERC20        — supply-capped, owner-gated ERC-20 linked to an AnikaIPCatalog recordId.
 */

contract AnikaTreasuryPolicyVault {
    uint256 public constant MAX_PER_TX = 0.05 ether;
    uint256 public constant MAX_DAILY = 0.10 ether;

    address public immutable admin;
    uint256 private _locked;
    mapping(uint256 => uint256) public dailySpent;

    event TreasuryDeposited(address indexed from, uint256 amount);
    event TreasuryDisbursed(address indexed to, uint256 amount, uint256 indexed dayBucket);

    error Unauthorized();
    error ReentrantCall();
    error ZeroAddress();
    error ZeroAmount();
    error PerTxLimitExceeded();
    error DailyLimitExceeded();
    error TransferFailed();

    modifier onlyAdmin() {
        if (msg.sender != admin) revert Unauthorized();
        _;
    }

    modifier nonReentrant() {
        if (_locked == 1) revert ReentrantCall();
        _locked = 1;
        _;
        _locked = 0;
    }

    constructor(address _admin) {
        if (_admin == address(0)) revert ZeroAddress();
        admin = _admin;
    }

    receive() external payable {
        emit TreasuryDeposited(msg.sender, msg.value);
    }

    function remainingDailyLimit() external view returns (uint256) {
        uint256 spent = dailySpent[block.timestamp / 1 days];
        return spent >= MAX_DAILY ? 0 : MAX_DAILY - spent;
    }

    function disburse(address payable to, uint256 amount) external onlyAdmin nonReentrant {
        if (to == address(0)) revert ZeroAddress();
        if (amount == 0) revert ZeroAmount();
        if (amount > MAX_PER_TX) revert PerTxLimitExceeded();

        uint256 dayBucket = block.timestamp / 1 days;
        if (dailySpent[dayBucket] + amount > MAX_DAILY) revert DailyLimitExceeded();
        dailySpent[dayBucket] += amount;

        (bool ok, ) = to.call{value: amount}("");
        if (!ok) revert TransferFailed();

        emit TreasuryDisbursed(to, amount, dayBucket);
    }
}

contract AnikaRoyaltySplitter {
    uint256 private _locked;
    uint256 public totalReceived;
    mapping(address => uint16) public sharesBps;
    mapping(address => uint256) public released;

    event RoyaltyDeposited(address indexed from, uint256 amount);
    event RoyaltyClaimed(address indexed account, uint256 amount);

    error ReentrantCall();
    error InvalidStakeholders();
    error NothingDue();
    error TransferFailed();

    modifier nonReentrant() {
        if (_locked == 1) revert ReentrantCall();
        _locked = 1;
        _;
        _locked = 0;
    }

    constructor(address[] memory payees, uint16[] memory bps) {
        if (payees.length == 0 || payees.length != bps.length) revert InvalidStakeholders();
        uint256 totalBps;
        for (uint256 i = 0; i < payees.length; ++i) {
            address p = payees[i];
            uint16 s = bps[i];
            if (p == address(0) || s == 0 || sharesBps[p] != 0) revert InvalidStakeholders();
            sharesBps[p] = s;
            totalBps += s;
        }
        if (totalBps != 10_000) revert InvalidStakeholders();
    }

    receive() external payable {
        totalReceived += msg.value;
        emit RoyaltyDeposited(msg.sender, msg.value);
    }

    function pendingClaim(address account) public view returns (uint256) {
        uint256 entitled = (totalReceived * sharesBps[account]) / 10_000;
        return entitled > released[account] ? entitled - released[account] : 0;
    }

    function claim() external nonReentrant {
        uint256 due = pendingClaim(msg.sender);
        if (due == 0) revert NothingDue();
        released[msg.sender] += due;

        (bool ok, ) = payable(msg.sender).call{value: due}("");
        if (!ok) revert TransferFailed();

        emit RoyaltyClaimed(msg.sender, due);
    }
}

contract AnikaIpTokenERC20 {
    string public name;
    string public symbol;
    uint8 public constant decimals = 18;
    bytes32 public immutable ipRecordId;
    uint256 public immutable maxSupply;
    uint256 public totalSupply;
    address public owner;

    mapping(address => uint256) public balanceOf;
    mapping(address => mapping(address => uint256)) public allowance;

    event Transfer(address indexed from, address indexed to, uint256 value);
    event Approval(address indexed owner, address indexed spender, uint256 value);

    error Unauthorized();
    error ZeroAddress();
    error SupplyCapExceeded();
    error InsufficientBalance();
    error InsufficientAllowance();

    modifier onlyOwner() {
        if (msg.sender != owner) revert Unauthorized();
        _;
    }

    constructor(
        string memory _name,
        string memory _symbol,
        bytes32 _ipRecordId,
        uint256 _maxSupply,
        address _owner
    ) {
        if (_owner == address(0)) revert ZeroAddress();
        require(_maxSupply > 0, "ZERO_CAP");
        name = _name;
        symbol = _symbol;
        ipRecordId = _ipRecordId;
        maxSupply = _maxSupply;
        owner = _owner;
    }

    function mint(address to, uint256 amount) external onlyOwner {
        if (to == address(0)) revert ZeroAddress();
        if (totalSupply + amount > maxSupply) revert SupplyCapExceeded();
        totalSupply += amount;
        balanceOf[to] += amount;
        emit Transfer(address(0), to, amount);
    }

    function approve(address spender, uint256 amount) external returns (bool) {
        if (spender == address(0)) revert ZeroAddress();
        allowance[msg.sender][spender] = amount;
        emit Approval(msg.sender, spender, amount);
        return true;
    }

    function transfer(address to, uint256 amount) external returns (bool) {
        if (to == address(0)) revert ZeroAddress();
        if (balanceOf[msg.sender] < amount) revert InsufficientBalance();
        balanceOf[msg.sender] -= amount;
        balanceOf[to] += amount;
        emit Transfer(msg.sender, to, amount);
        return true;
    }

    function transferFrom(address from, address to, uint256 amount) external returns (bool) {
        if (to == address(0)) revert ZeroAddress();
        uint256 allowed = allowance[from][msg.sender];
        if (allowed < amount) revert InsufficientAllowance();
        if (balanceOf[from] < amount) revert InsufficientBalance();
        allowance[from][msg.sender] = allowed - amount;
        balanceOf[from] -= amount;
        balanceOf[to] += amount;
        emit Transfer(from, to, amount);
        return true;
    }
}
