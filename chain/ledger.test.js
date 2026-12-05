import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { appendExecutionToLedger, handleBaseExecuteToolResponse } from "./ledger-handler.js";

test("appendExecutionToLedger self-initializes ledger.js and appends entries in a single pass", async () => {
  const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), "anika-ledger-"));
  const ledgerPath = path.join(tmpDir, "chain/ledger.js");

  const first = await appendExecutionToLedger(
    {
      requestId: "req-001",
      walletAddress: "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
      actionType: "CONTRACT_CALL",
      toAddress: "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
      txHash: "0xffd6b5834e4a850f3496bdebf64e99634d437027ea645a5b8975addce5a48896",
    },
    ledgerPath
  );

  assert.equal(first.chainId, 8453);
  assert.equal(first.valueWei, "0");
  assert.equal(first.status, "submitted");
  assert.ok(first.timestamp);

  const secondResponse = await handleBaseExecuteToolResponse(
    JSON.stringify({
      requestId: "req-002",
      timestamp: "2026-12-02T01:00:00.000Z",
      chainId: 8453,
      walletAddress: "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
      actionType: "ASSET_ANCHOR",
      toAddress: "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
      valueWei: "1000000000000000",
      txHash: "0x" + "a".repeat(64),
      status: "confirmed",
    }),
    ledgerPath
  );

  assert.equal(secondResponse.ok, true);
  assert.equal(secondResponse.ledgerEntry.requestId, "req-002");

  const mod = await import(`${pathToFileURL(ledgerPath).href}?t=${Date.now()}`);
  assert.equal(mod.ledgerEntries.length, 2);
  assert.equal(mod.ledgerEntries[0].requestId, "req-002");
  assert.equal(mod.ledgerEntries[1].requestId, "req-001");

  await fs.rm(tmpDir, { recursive: true, force: true });
});

test("appendExecutionToLedger rejects missing required fields", async () => {
  const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), "anika-ledger-err-"));
  const ledgerPath = path.join(tmpDir, "ledger.js");

  await assert.rejects(
    () => appendExecutionToLedger({ requestId: "req-bad" }, ledgerPath),
    /Missing required fields/
  );

  await fs.rm(tmpDir, { recursive: true, force: true });
});
