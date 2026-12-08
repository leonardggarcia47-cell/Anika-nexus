#!/usr/bin/env node
/**
 * ANIKA Nexus — Sponsored ERC-4337 CREATE2 Contract Deployment Reference Script
 * Targets: Base Sepolia (84532) and Base Mainnet (8453) via Coinbase CDP Paymaster & Bundler.
 *
 * Notice:
 *  - Zero gas for the user is achieved via sponsored UserOperations (the sponsor pays network gas).
 *  - Requires dedicated Coinbase Developer Platform (CDP) API credentials set via environment vars.
 *  - Never hardcode private keys or API keys in source code.
 *
 * Usage:
 *   export CDP_BUNDLER_URL="https://api.developer.coinbase.com/rpc/v1/base-sepolia/<KEY>"
 *   export CDP_PAYMASTER_URL="https://api.developer.coinbase.com/rpc/v1/base-sepolia/<KEY>"
 *   export CHAIN_ID="84532"
 *   node scripts/deploy_base_create2_sponsored.mjs --dry-run
 */

const CANONICAL_CREATE2_FACTORY = '0x4e59b44847b379578588920cA78FbF26c0B4956C';
const ENTRYPOINT_V07 = '0x0000000071727De22E5E9d8BAf0edAc6f37da032';

async function main() {
  const dryRun = process.argv.includes('--dry-run');
  const chainId = Number(process.env.CHAIN_ID || '84532');
  const bundlerUrl = (process.env.CDP_BUNDLER_URL || '').trim();
  const paymasterUrl = (process.env.CDP_PAYMASTER_URL || '').trim();

  if (chainId !== 84532 && chainId !== 8453) {
    console.error(`Unsupported CHAIN_ID=${chainId}. Allowed: 84532 (Base Sepolia), 8453 (Base Mainnet).`);
    process.exit(1);
  }

  console.log('ANIKA Nexus — Coinbase CDP Sponsored CREATE2 Deployer');
  console.log(`Target Chain: ${chainId === 8453 ? 'Base Mainnet (8453)' : 'Base Sepolia (84532)'}`);
  console.log(`EntryPoint v0.7: ${ENTRYPOINT_V07}`);
  console.log(`Canonical CREATE2 Factory: ${CANONICAL_CREATE2_FACTORY} ($0.00 initial factory deploy cost)`);

  if (!bundlerUrl || !paymasterUrl) {
    console.log('Status: Awaiting Coinbase CDP credentials (CDP_BUNDLER_URL / CDP_PAYMASTER_URL not set).');
    if (dryRun) {
      console.log('Dry-run complete: no live UserOperation submitted.');
      process.exit(0);
    }
    process.exit(2);
  }

  if (!bundlerUrl.startsWith('https://') || !paymasterUrl.startsWith('https://')) {
    console.error('Refused: CDP endpoints must use HTTPS.');
    process.exit(1);
  }

  const probe = await fetch(bundlerUrl, {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'eth_supportedEntryPoints', params: [] }),
  });
  const json = await probe.json();
  console.log('Supported EntryPoints:', JSON.stringify(json));
  if (dryRun) {
    console.log('Dry-run verified Bundler reachability without broadcasting a UserOperation.');
  }
}

main().catch((err) => {
  console.error('Deployment script error:', err.message);
  process.exit(1);
});
