import fs from "node:fs/promises";
import path from "node:path";

const DEFAULT_LEDGER_PATH = path.resolve(process.cwd(), "chain/ledger.js");

/**
 * Normalizes output from `base_execute_to_ledger` and appends a single record
 * to `chain/ledger.js`. Does not use spend caps or timer loops.
 */
export async function appendExecutionToLedger(executionResult, ledgerPath = DEFAULT_LEDGER_PATH) {
  if (!executionResult || typeof executionResult !== "object") {
    throw new Error("Invalid base_execute_to_ledger output: expected an object.");
  }

  const entry = {
    requestId: executionResult.requestId,
    timestamp: executionResult.timestamp ?? new Date().toISOString(),
    chainId: executionResult.chainId ?? 8453,
    walletAddress: executionResult.walletAddress,
    actionType: executionResult.actionType,
    toAddress: executionResult.toAddress,
    valueWei: executionResult.valueWei ?? "0",
    txHash: executionResult.txHash ?? null,
    status: executionResult.status ?? "submitted",
  };

  if (!entry.requestId || !entry.walletAddress || !entry.toAddress || !entry.actionType) {
    throw new Error("Missing required fields in base_execute_to_ledger output.");
  }

  const resolvedPath = path.resolve(ledgerPath);
  await fs.mkdir(path.dirname(resolvedPath), { recursive: true });

  const serializedEntry = `  ${JSON.stringify(entry)},\n`;

  try {
    const currentContent = await fs.readFile(resolvedPath, "utf8");
    const marker = "export const ledgerEntries = [";
    const markerIndex = currentContent.indexOf(marker);

    if (markerIndex !== -1) {
      const insertAt = currentContent.indexOf("\n", markerIndex);
      if (insertAt !== -1) {
        const updated =
          currentContent.slice(0, insertAt + 1) +
          serializedEntry +
          currentContent.slice(insertAt + 1);
        await fs.writeFile(resolvedPath, updated, "utf8");
        return entry;
      }
    }
  } catch (err) {
    if (err.code !== "ENOENT") {
      throw err;
    }
  }

  const initialModule =
    `// Auto-appended execution ledger for Base (chainId 8453)\n` +
    `export const ledgerEntries = [\n` +
    serializedEntry +
    `];\n`;

  await fs.writeFile(resolvedPath, initialModule, "utf8");
  return entry;
}

export async function handleBaseExecuteToolResponse(toolOutput, ledgerPath) {
  const payload =
    typeof toolOutput === "string" ? JSON.parse(toolOutput) : toolOutput;
  const recordedEntry = await appendExecutionToLedger(payload, ledgerPath);
  return {
    ok: true,
    ledgerEntry: recordedEntry,
  };
}
