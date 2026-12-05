const BASE_CHAIN_ID = "0x2105"; // 8453 (Base Mainnet)
const IP_CATALOG_ADDR = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"; // Garcia Asset Registry / Anika IP Catalog on Base
const CONNECTOR_ADDR = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16";  // AnikaIPLiquidatorConnector Admin / Treasury

const CONNECTOR_ABI = [
  "function verifyAndLockIP(bytes32 recordId, uint256 valuationWei) external",
  "function isCollateralEligible(bytes32 recordId, address wallet) external view returns (bool eligible, bytes32 audioHash, string title)",
  "function positions(bytes32 recordId) external view returns (bytes32 recordId, bytes32 audioHash, address owner, uint256 valuationWei, uint256 loanDrawnWei, bool isLocked)"
];

async function connectAndSyncIPVault() {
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

  // 2. Authenticate wallet & sign challenge message
  const provider = new ethers.BrowserProvider(window.ethereum);
  const signer = await provider.getSigner();
  const walletAddress = await signer.getAddress();

  const challenge = `Anika Incorporated // Base Network\nIP-LIQUIDATOR Vault Authentication\nWallet: ${walletAddress}\nTimestamp: ${Date.now()}`;
  const signature = await signer.signMessage(challenge);

  // 3. Instantiate Vault Connector
  const connector = new ethers.Contract(CONNECTOR_ADDR, CONNECTOR_ABI, signer);

  return {
    walletAddress,
    signature,
    connector,
    async lockRecordAsCollateral(recordId, valuationEth) {
      const valuationWei = ethers.parseEther(valuationEth.toString());
      const tx = await connector.verifyAndLockIP(recordId, valuationWei);
      return await tx.wait();
    }
  };
}
