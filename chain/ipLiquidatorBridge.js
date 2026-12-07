const BASE_CHAIN_ID = "0x2105"; // 8453 (Base Mainnet)
const IP_CATALOG_ADDR = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"; // AnikaIPCatalog on Base Mainnet
const VAULT_ADMIN_ADDR = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"; // Founder / Vault Admin EOA

const CONNECTOR_ABI = [
  "function ipCatalog() external view returns (address)",
  "function vaultAdmin() external view returns (address)",
  "function MAX_LTV_BPS() external view returns (uint256)",
  "function LIQUIDATION_LTV_BPS() external view returns (uint256)",
  "function DEFAULT_LOAN_TERM() external view returns (uint64)",
  "function REPAYMENT_GRACE_PERIOD() external view returns (uint64)",
  "function verifyAndLockIP(bytes32 recordId, uint256 valuationWei) external",
  "function updateValuation(bytes32 recordId, uint256 newValuationWei) external",
  "function drawLoan(bytes32 recordId, uint256 amountWei) external",
  "function repayLoan(bytes32 recordId) external payable",
  "function extendRepaymentProtection(bytes32 recordId, uint64 additionalSeconds) external",
  "function releaseIPCollateral(bytes32 recordId) external",
  "function liquidateCollateral(bytes32 recordId, address beneficiary) external",
  "function depositLiquidity() external payable",
  "function withdrawExcessLiquidity(address recipient, uint256 amountWei) external",
  "function setPaused(bool _paused) external",
  "function getOutstandingBalance(bytes32 recordId) external view returns (uint256)",
  "function getAvailableCredit(bytes32 recordId) external view returns (uint256)",
  "function getHealthFactorBps(bytes32 recordId) external view returns (uint256)",
  "function isLiquidatable(bytes32 recordId) external view returns (bool eligible, string reason)",
  "function isCollateralEligible(bytes32 recordId, address wallet) external view returns (bool eligible, bytes32 audioHash, string title)",
  "function positions(bytes32 recordId) external view returns (bytes32 recordId, bytes32 audioHash, address owner, uint256 valuationWei, uint256 loanDrawnWei, uint64 lockedAt, uint64 dueAt, uint64 graceEndsAt, bool isLocked, bool isLiquidated)",
  "event CollateralVerifiedAndLocked(bytes32 indexed recordId, address indexed owner, bytes32 indexed audioHash, uint256 valuationWei, uint64 lockedAt)",
  "event ValuationUpdated(bytes32 indexed recordId, uint256 previousValuationWei, uint256 newValuationWei, address indexed updatedBy)",
  "event LoanDrawn(bytes32 indexed recordId, address indexed borrower, uint256 amountWei, uint256 totalDebtWei, uint64 dueAt, uint64 graceEndsAt)",
  "event LoanRepaid(bytes32 indexed recordId, address indexed borrower, uint256 amountWei, uint256 remainingDebtWei)",
  "event RepaymentProtectionExtended(bytes32 indexed recordId, uint64 newDueAt, uint64 newGraceEndsAt, address indexed grantedBy)",
  "event CollateralReleased(bytes32 indexed recordId, address indexed owner)",
  "event CollateralLiquidated(bytes32 indexed recordId, address indexed previousOwner, address indexed beneficiary, uint256 settledDebtWei, uint256 valuationAtLiquidationWei, string reason)"
];

/**
 * Connects a Base Mainnet Web3 wallet and binds to a deployed AnikaIPLiquidatorConnector contract.
 * @param {string} connectorAddress Deployed AnikaIPLiquidatorConnector address on Base Mainnet (8453).
 */
async function connectAndSyncIPVault(connectorAddress) {
  if (!connectorAddress || !/^0x[0-9a-fA-F]{40}$/.test(connectorAddress)) {
    throw new Error("Deploy AnikaIPLiquidatorConnector first and pass its valid 0x contract address.");
  }
  if (!window.ethereum) {
    throw new Error("No Base-compatible Web3 wallet detected.");
  }

  // 1. Switch or add Base Mainnet (8453)
  try {
    await window.ethereum.request({
      method: "wallet_switchEthereumChain",
      params: [{ chainId: BASE_CHAIN_ID }]
    });
  } catch (switchError) {
    if (switchError.code === 4902) {
      await window.ethereum.request({
        method: "wallet_addEthereumChain",
        params: [{
          chainId: BASE_CHAIN_ID,
          chainName: "Base Mainnet",
          nativeCurrency: { name: "Ether", symbol: "ETH", decimals: 18 },
          rpcUrls: ["https://mainnet.base.org"],
          blockExplorerUrls: ["https://basescan.org"]
        }]
      });
    } else {
      throw switchError;
    }
  }

  // 2. Authenticate wallet & sign EIP-191 challenge message
  const provider = new ethers.BrowserProvider(window.ethereum);
  const signer = await provider.getSigner();
  const walletAddress = await signer.getAddress();

  const challenge = `Anika Incorporated // Base Network\nIP-LIQUIDATOR Vault Authentication\nWallet: ${walletAddress}\nCatalog: ${IP_CATALOG_ADDR}\nConnector: ${connectorAddress}\nTimestamp: ${Date.now()}`;
  const signature = await signer.signMessage(challenge);

  // 3. Instantiate Vault Connector
  const connector = new ethers.Contract(connectorAddress, CONNECTOR_ABI, signer);

  return {
    walletAddress,
    vaultAdmin: VAULT_ADMIN_ADDR,
    ipCatalog: IP_CATALOG_ADDR,
    connectorAddress,
    signature,
    connector,
    async checkEligibility(recordId, owner = walletAddress) {
      return await connector.isCollateralEligible(recordId, owner);
    },
    async getPosition(recordId) {
      return await connector.positions(recordId);
    },
    async getOutstandingBalance(recordId) {
      return await connector.getOutstandingBalance(recordId);
    },
    async getAvailableCredit(recordId) {
      return await connector.getAvailableCredit(recordId);
    },
    async checkLiquidatable(recordId) {
      return await connector.isLiquidatable(recordId);
    },
    async lockRecordAsCollateral(recordId, valuationEth) {
      const valuationWei = ethers.parseEther(valuationEth.toString());
      const tx = await connector.verifyAndLockIP(recordId, valuationWei);
      return await tx.wait();
    },
    async drawLoan(recordId, amountEth) {
      const amountWei = ethers.parseEther(amountEth.toString());
      const tx = await connector.drawLoan(recordId, amountWei);
      return await tx.wait();
    },
    async repayLoan(recordId, amountEth) {
      const value = ethers.parseEther(amountEth.toString());
      const tx = await connector.repayLoan(recordId, { value });
      return await tx.wait();
    },
    async releaseCollateral(recordId) {
      const tx = await connector.releaseIPCollateral(recordId);
      return await tx.wait();
    },
    async liquidateCollateral(recordId, beneficiary = VAULT_ADMIN_ADDR) {
      const tx = await connector.liquidateCollateral(recordId, beneficiary);
      return await tx.wait();
    }
  };
}

if (typeof module !== "undefined" && module.exports) {
  module.exports = {
    BASE_CHAIN_ID,
    IP_CATALOG_ADDR,
    VAULT_ADMIN_ADDR,
    CONNECTOR_ABI,
    connectAndSyncIPVault
  };
}
