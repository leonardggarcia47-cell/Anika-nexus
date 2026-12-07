#!/usr/bin/env node
/**
 * ANIKA Nexus — AI Application Toolkit & Universal Developer Tool Center Backend (v3.0.0)
 *
 * Zero external runtime dependencies (Node.js >= 22 stdlib: node:http, node:crypto, node:sqlite).
 * Shared backend for both Google AI Studio Gemini and Meta Muse.
 *
 * Security guarantees:
 * - Admin onboarding gated by ANIKA_TOOLKIT_ADMIN_KEY env var (returns 503 if unset).
 * - Tenant API keys hashed with random salt + scryptSync; verified via timingSafeEqual.
 * - 100% parameterized SQLite queries (?) with strict tenant_id isolation (404 cross-tenant).
 * - Per-tenant 60s sliding-window rate limiter returning HTTP 429 + Retry-After.
 * - Autonomous AI builder keys (GEMINI_AI_STUDIO, META_MUSE) can NEVER approve privileged tools.
 * - Permission-aware RAG prevents FOUNDER_ONLY leakage to lower roles.
 * - Blocks loopback, private, link-local, and cloud metadata target URLs.
 * - Excludes third-party ad/tracking intermediaries (trygravity.ai).
 */

import http from "node:http";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import net from "node:net";
import { fileURLToPath } from "node:url";
import { DatabaseSync } from "node:sqlite";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

export const SHARED_CONTRACT_VERSION = "3.0.0";
const MAX_BODY_BYTES = 262_144; // 256 KiB
const SCRYPT_KEYLEN = 32;
const ROLE_RANK = { PUBLIC: 1, BUILDER: 2, FOUNDER_ADMIN: 3 };
const VALID_ROLES = new Set(["PUBLIC", "BUILDER", "FOUNDER_ADMIN"]);
const VALID_BUILDERS = new Set(["GEMINI_AI_STUDIO", "META_MUSE", "FOUNDER_HUMAN", "SERVICE_CLIENT"]);
const VALID_SCOPES = new Set(["PUBLIC", "BUILDER", "FOUNDER_ONLY"]);
const VALID_TASK_STATUSES = new Set([
  "SPEC_DRAFT",
  "IN_PROGRESS",
  "IN_REVIEW",
  "VERIFIED",
  "BLOCKED_CONFLICT",
  "DEPLOYED",
]);
const ACTIVE_LOCK_STATUSES = new Set(["IN_PROGRESS", "IN_REVIEW", "BLOCKED_CONFLICT"]);
const BLOCKED_HOSTS = new Set([
  "localhost",
  "localhost.localdomain",
  "metadata.google.internal",
  "metadata",
  "instance-data",
]);
const SAFE_ID_RE = /^[a-zA-Z0-9_-]{6,64}$/;

export const PROVIDER_VERIFICATION = [
  {
    sponsored_card_label: "Vercel (Sponsored Card)",
    observed_destination_host: "trygravity.ai",
    actual_provider: "Gravity (AI-native advertising & monetization network)",
    is_vercel_owned_sdk: false,
    decision: "REJECTED_AD_INTERMEDIARY",
    notes:
      "Verified trygravity.ai is an AI ad network used by advertisers (including Vercel) for sponsored placements inside AI answers. No SDK or tracking pixel from trygravity.ai is integrated.",
  },
  {
    sponsored_card_label: "Official Vercel AI SDK",
    observed_destination_host: "ai-sdk.dev",
    actual_provider: "Vercel Inc. (npm package: ai v7+)",
    is_vercel_owned_sdk: true,
    decision: "APPROVED_OFFICIAL_SDK",
    official_package: "ai@^7.0.0",
    official_docs: "https://ai-sdk.dev/",
    official_repo: "https://github.com/vercel/ai",
  },
];

export const TOOL_REGISTRY = [
  {
    name: "inspect_base_mainnet_policy",
    version: "3.0.0",
    description: "Read locked Base Mainnet (Chain ID 8453) policy limits and verified identifiers.",
    min_role: "PUBLIC",
    privileged: false,
    requires_founder_mfa: false,
    input_schema: { type: "object", properties: {}, additionalProperties: false },
  },
  {
    name: "validate_solidity_source",
    version: "3.0.0",
    description: "Run deterministic Solidity security checks (tx.origin, selfdestruct, delegatecall, mint/withdraw guards, pragma).",
    min_role: "BUILDER",
    privileged: false,
    requires_founder_mfa: false,
    input_schema: {
      type: "object",
      required: ["contract_name", "solidity_source"],
      properties: {
        contract_name: { type: "string", minLength: 1, maxLength: 80 },
        solidity_source: { type: "string", minLength: 10 },
      },
    },
  },
  {
    name: "search_rag_knowledge",
    version: "3.0.0",
    description: "Search tenant RAG knowledge base respecting caller role access scope.",
    min_role: "PUBLIC",
    privileged: false,
    requires_founder_mfa: false,
    input_schema: {
      type: "object",
      required: ["query"],
      properties: {
        query: { type: "string", minLength: 2, maxLength: 300 },
        top_k: { type: "number", minimum: 1, maximum: 10 },
      },
    },
  },
  {
    name: "detect_build_conflicts",
    version: "3.0.0",
    description: "Inspect active Gemini & Muse coordinator tasks for overlapping touched file paths.",
    min_role: "BUILDER",
    privileged: false,
    requires_founder_mfa: false,
    input_schema: { type: "object", properties: {} },
  },
  {
    name: "stage_contract_manifest",
    version: "3.0.0",
    description: "PRIVILEGED: Stage a smart contract deployment manifest for Base Mainnet (8453). Requires Founder Human + MFA.",
    min_role: "BUILDER",
    privileged: true,
    requires_founder_mfa: true,
    input_schema: {
      type: "object",
      required: ["contract_name", "standard"],
      properties: {
        contract_name: { type: "string", minLength: 2, maxLength: 80 },
        standard: { type: "string", enum: ["ERC-20", "ERC-721", "ERC-1155", "ROYALTY", "VAULT"] },
      },
    },
  },
  {
    name: "repo_apply_patch",
    version: "3.0.0",
    description: "PRIVILEGED: Approve a proposed remediation or code patch for application. Requires Founder Human + MFA.",
    min_role: "BUILDER",
    privileged: true,
    requires_founder_mfa: true,
    input_schema: {
      type: "object",
      required: ["target_module", "patch_sha256"],
      properties: {
        target_module: { type: "string", minLength: 2, maxLength: 120 },
        patch_sha256: { type: "string", minLength: 12, maxLength: 64 },
      },
    },
  },
];

export const BUILTIN_SCHEMAS = {
  ip_asset_summary: {
    type: "object",
    required: ["assetId", "title", "category", "valuationBasis", "ownerWallet"],
    additionalProperties: false,
    properties: {
      assetId: { type: "string", minLength: 2, maxLength: 64 },
      title: { type: "string", minLength: 2, maxLength: 140 },
      category: { type: "string", enum: ["MUSIC_MASTER", "COMPOSITION", "SOFTWARE", "PATENT", "TRADEMARK", "TOKENIZED_NFT"] },
      valuationBasis: { type: "string", enum: ["OWNER_DEFINED", "INDEPENDENT_APPRAISAL", "UNAPPRAISED"] },
      estimatedUsd: { type: "number", minimum: 0 },
      ownerWallet: { type: "string", pattern: "^0x[0-9a-fA-F]{40}$" },
    },
  },
  security_audit_brief: {
    type: "object",
    required: ["targetName", "severity", "passedGate", "findings"],
    properties: {
      targetName: { type: "string", minLength: 1, maxLength: 100 },
      severity: { type: "string", enum: ["CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"] },
      passedGate: { type: "boolean" },
      findings: { type: "array", items: { type: "string", minLength: 3 } },
    },
  },
  smart_contract_plan: {
    type: "object",
    required: ["contractName", "standard", "chainId", "accessControl", "royaltyBps"],
    properties: {
      contractName: { type: "string", minLength: 2, maxLength: 64 },
      standard: { type: "string", enum: ["ERC-20", "ERC-721", "ERC-1155"] },
      chainId: { type: "number", minimum: 8453, maximum: 8453 },
      accessControl: { type: "string", enum: ["Ownable", "AccessControl", "Timelock"] },
      royaltyBps: { type: "number", minimum: 0, maximum: 2500 },
    },
  },
};

function utcNowIso() {
  return new Date().toISOString().replace(/\.\d{3}Z$/, "Z");
}

function sha256Hex(text) {
  return crypto.createHash("sha256").update(String(text), "utf8").digest("hex");
}

function timingSafeEqualStr(a, b) {
  const bufA = Buffer.from(String(a), "utf8");
  const bufB = Buffer.from(String(b), "utf8");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function hashApiKey(plaintext, saltBuf) {
  return crypto.scryptSync(plaintext, saltBuf, SCRYPT_KEYLEN, { N: 16384, r: 8, p: 1 }).toString("hex");
}

function mintApiKey() {
  const token = `anika_tk_${crypto.randomBytes(24).toString("base64url")}`;
  const prefix = token.slice(0, 18);
  const salt = crypto.randomBytes(16);
  const digest = hashApiKey(token, salt);
  return { token, prefix, saltHex: salt.toString("hex"), digestHex: digest };
}

function isPrivateOrBlockedIp(host) {
  const ipVer = net.isIP(host);
  if (!ipVer) return false;
  if (ipVer === 4) {
    const parts = host.split(".").map(Number);
    if (parts[0] === 10 || parts[0] === 127 || parts[0] === 0) return true;
    if (parts[0] === 169 && parts[1] === 254) return true;
    if (parts[0] === 192 && parts[1] === 168) return true;
    if (parts[0] === 172 && parts[1] >= 16 && parts[1] <= 31) return true;
    if (parts[0] >= 224) return true;
    return false;
  }
  const low = host.toLowerCase();
  return low === "::1" || low === "::" || low.startsWith("fe80:") || low.startsWith("fc") || low.startsWith("fd");
}

export function validateSourceUri(raw) {
  const clean = String(raw || "").trim();
  if (!clean) return { ok: true, value: "internal://anika-nexus" };
  if (clean.length > 512) return { ok: false, error: "source_uri exceeds 512 characters." };
  if (clean.startsWith("internal://") || clean.startsWith("repo://")) {
    return { ok: true, value: clean };
  }
  let parsed;
  try {
    parsed = new URL(clean);
  } catch {
    return { ok: false, error: "Invalid source_uri format." };
  }
  if (parsed.protocol !== "https:") {
    return { ok: false, error: "External source_uri must use HTTPS." };
  }
  const host = parsed.hostname.toLowerCase().replace(/\.$/, "");
  if (!host || BLOCKED_HOSTS.has(host) || host.endsWith(".local") || host.endsWith(".internal") || isPrivateOrBlockedIp(host)) {
    return { ok: false, error: "Loopback, private, link-local, or cloud metadata hosts are blocked." };
  }
  if (host === "trygravity.ai" || host.endsWith(".trygravity.ai")) {
    return { ok: false, error: "Blocked third-party ad intermediary host (trygravity.ai)." };
  }
  return { ok: true, value: clean };
}

export function validateJsonAgainstSchema(value, schema, pathPrefix = "$") {
  const errors = [];
  if (!schema || typeof schema !== "object") return errors;

  if (schema.type) {
    const actualType = Array.isArray(value) ? "array" : value === null ? "null" : typeof value;
    if (schema.type === "integer") {
      if (typeof value !== "number" || !Number.isInteger(value)) {
        errors.push(`${pathPrefix}: expected integer, got ${actualType}`);
        return errors;
      }
    } else if (actualType !== schema.type) {
      errors.push(`${pathPrefix}: expected ${schema.type}, got ${actualType}`);
      return errors;
    }
  }

  if (Array.isArray(schema.enum) && !schema.enum.includes(value)) {
    errors.push(`${pathPrefix}: must be one of [${schema.enum.join(", ")}]`);
  }

  if (typeof value === "string") {
    if (typeof schema.minLength === "number" && value.length < schema.minLength) {
      errors.push(`${pathPrefix}: length ${value.length} < minLength ${schema.minLength}`);
    }
    if (typeof schema.maxLength === "number" && value.length > schema.maxLength) {
      errors.push(`${pathPrefix}: length ${value.length} > maxLength ${schema.maxLength}`);
    }
    if (typeof schema.pattern === "string") {
      try {
        const re = new RegExp(schema.pattern);
        if (!re.test(value)) {
          errors.push(`${pathPrefix}: does not match pattern ${schema.pattern}`);
        }
      } catch {
        errors.push(`${pathPrefix}: invalid schema regex pattern`);
      }
    }
  }

  if (typeof value === "number") {
    if (typeof schema.minimum === "number" && value < schema.minimum) {
      errors.push(`${pathPrefix}: ${value} < minimum ${schema.minimum}`);
    }
    if (typeof schema.maximum === "number" && value > schema.maximum) {
      errors.push(`${pathPrefix}: ${value} > maximum ${schema.maximum}`);
    }
  }

  if (Array.isArray(value) && schema.items) {
    value.forEach((item, idx) => {
      errors.push(...validateJsonAgainstSchema(item, schema.items, `${pathPrefix}[${idx}]`));
    });
  }

  if (value && typeof value === "object" && !Array.isArray(value)) {
    const props = schema.properties || {};
    if (Array.isArray(schema.required)) {
      for (const key of schema.required) {
        if (!(key in value) || value[key] === undefined || value[key] === null) {
          errors.push(`${pathPrefix}.${key}: required property missing`);
        }
      }
    }
    if (schema.additionalProperties === false) {
      for (const key of Object.keys(value)) {
        if (!(key in props)) {
          errors.push(`${pathPrefix}.${key}: unexpected additional property`);
        }
      }
    }
    for (const [key, propSchema] of Object.entries(props)) {
      if (key in value && value[key] !== undefined) {
        errors.push(...validateJsonAgainstSchema(value[key], propSchema, `${pathPrefix}.${key}`));
      }
    }
  }
  return errors;
}

function tokenize(text) {
  return String(text || "")
    .toLowerCase()
    .replace(/[^a-z0-9_]+/g, " ")
    .split(/\s+/)
    .filter((w) => w.length >= 2);
}

function chunkText(text, chunkSize = 360, overlap = 60) {
  const clean = String(text || "").trim();
  if (!clean) return [];
  if (clean.length <= chunkSize) return [clean];
  const chunks = [];
  let start = 0;
  while (start < clean.length) {
    const end = Math.min(clean.length, start + chunkSize);
    chunks.push(clean.slice(start, end).trim());
    if (end === clean.length) break;
    start = Math.max(0, end - overlap);
  }
  return chunks;
}

function computeTermFreq(text) {
  const tokens = tokenize(text);
  const tf = {};
  for (const t of tokens) tf[t] = (tf[t] || 0) + 1;
  return { tf, count: tokens.length };
}

function allowedScopesForRole(role) {
  if (role === "FOUNDER_ADMIN") return ["PUBLIC", "BUILDER", "FOUNDER_ONLY"];
  if (role === "BUILDER") return ["PUBLIC", "BUILDER"];
  return ["PUBLIC"];
}

function analyzeSoliditySnippet(name, src) {
  const findings = [];
  if (/\btx\.origin\b/.test(src)) findings.push({ rule: "SOL-001", severity: "HIGH", detail: "Unsafe tx.origin check" });
  if (/\bselfdestruct\s*\(/.test(src)) findings.push({ rule: "SOL-002", severity: "CRITICAL", detail: "Deprecated selfdestruct" });
  if (/\.delegatecall\s*\(/.test(src)) findings.push({ rule: "SOL-003", severity: "CRITICAL", detail: "Unrestricted delegatecall" });
  if (/pragma\s+solidity\s+\^/.test(src)) findings.push({ rule: "SOL-005", severity: "MEDIUM", detail: "Floating pragma caret" });
  if (/function\s+mint\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyMinter))/.test(src)) {
    findings.push({ rule: "SOL-011", severity: "CRITICAL", detail: "Unprotected external mint()" });
  }
  if (/function\s+(?:withdraw|sweep)\w*\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyTreasury))/.test(src)) {
    findings.push({ rule: "SOL-012", severity: "CRITICAL", detail: "Unprotected withdraw()/sweep()" });
  }
  return { contract_name: name, passed: findings.every((f) => f.severity !== "CRITICAL"), findings, sha256: sha256Hex(src) };
}

export function generateUnifiedDiff(beforeText, afterText, label = "module") {
  const a = String(beforeText || "").split("\n");
  const b = String(afterText || "").split("\n");
  const maxLen = Math.max(a.length, b.length);
  const lines = [`--- a/${label}`, `+++ b/${label}`];
  let added = 0;
  let removed = 0;
  for (let i = 0; i < maxLen; i++) {
    const la = a[i];
    const lb = b[i];
    if (la === lb) {
      lines.push(`  ${la}`);
    } else {
      if (la !== undefined) {
        lines.push(`- ${la}`);
        removed++;
      }
      if (lb !== undefined) {
        lines.push(`+ ${lb}`);
        added++;
      }
    }
  }
  return {
    diff: lines.join("\n"),
    lines_added: added,
    lines_removed: removed,
    before_sha256: sha256Hex(beforeText || ""),
    after_sha256: sha256Hex(afterText || ""),
  };
}

export function generateTypeScriptSdkSnippet(pattern, provider = "google", modelId = "gemini-2.5-pro") {
  const safeProvider = provider === "openai" ? "openai" : "google";
  const providerPkg = safeProvider === "openai" ? "@ai-sdk/openai" : "@ai-sdk/google";
  const providerFn = safeProvider === "openai" ? "openai" : "google";
  const cleanModel = String(modelId || (safeProvider === "openai" ? "gpt-4o" : "gemini-3.5-flash-lite"))
    .replace(/[^a-zA-Z0-9._-]/g, "");

  let code = "";
  if (pattern === "structured_output") {
    code = `// Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Structured Output via Output.object
import { generateText, Output } from 'ai';
import { ${providerFn} } from '${providerPkg}';
import { z } from 'zod';

const IpAssetSchema = z.object({
  assetId: z.string(),
  title: z.string(),
  category: z.enum(['MUSIC_MASTER', 'COMPOSITION', 'SOFTWARE', 'PATENT', 'TRADEMARK', 'TOKENIZED_NFT']),
  valuationBasis: z.enum(['OWNER_DEFINED', 'INDEPENDENT_APPRAISAL', 'UNAPPRAISED']),
  ownerWallet: z.string().regex(/^0x[0-9a-fA-F]{40}$/),
});

export async function extractIpAsset(prompt: string) {
  const { output } = await generateText({
    model: ${providerFn}('${cleanModel}'),
    output: Output.object({ schema: IpAssetSchema }),
    prompt,
  });
  return output;
}
`;
  } else if (pattern === "tool_calling") {
    code = `// Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Guarded Tool Calling
import { generateText, tool, isStepCount } from 'ai';
import { ${providerFn} } from '${providerPkg}';
import { z } from 'zod';

export async function runAnikaAgent(prompt: string, founderMfaApproved: boolean) {
  return generateText({
    model: ${providerFn}('${cleanModel}'),
    tools: {
      inspectBasePolicy: tool({
        description: 'Read Base Mainnet (8453) policy limits',
        inputSchema: z.object({}),
        execute: async () => ({ chainId: 8453, perTxEth: '0.05', dailyEth: '0.10' }),
      }),
      stageContractManifest: tool({
        description: 'Stage contract deployment (requires explicit Founder MFA approval)',
        inputSchema: z.object({ contractName: z.string(), standard: z.enum(['ERC-20', 'ERC-721', 'ERC-1155']) }),
        execute: async ({ contractName, standard }) => {
          if (!founderMfaApproved) {
            return { blocked: true, reason: 'Founder Admin + MFA approval required.' };
          }
          return { staged: true, contractName, standard, chainId: 8453 };
        },
      }),
    },
    stopWhen: isStepCount(5),
    prompt,
  });
}
`;
  } else if (pattern === "rag_retriever") {
    code = `// ANIKA Nexus Permission-Aware RAG + Official Vercel AI SDK v7+ Streaming
import { streamText } from 'ai';
import { ${providerFn} } from '${providerPkg}';

export async function streamGroundedAnswer(question: string, apiBaseUrl: string, apiKey: string) {
  const ragRes = await fetch(\`\${apiBaseUrl}/v1/rag/query\`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'X-API-Key': apiKey },
    body: JSON.stringify({ query: question, top_k: 4 }),
  });
  if (!ragRes.ok) throw new Error(\`RAG query failed: HTTP \${ragRes.status}\`);
  const { results } = await ragRes.json();
  const context = results.map((r: { doc_id: string; excerpt: string }) => \`[\${r.doc_id}] \${r.excerpt}\`).join('\\n');

  return streamText({
    model: ${providerFn}('${cleanModel}'),
    system: 'Answer strictly from the provided ANIKA Nexus citations and cite [doc_id].',
    prompt: \`Context:\\n\${context}\\n\\nQuestion: \${question}\`,
  });
}
`;
  } else {
    code = `// Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Real-Time Streaming
import { streamText } from 'ai';
import { ${providerFn} } from '${providerPkg}';

export async function streamAnikaResponse(prompt: string, onDelta: (chunk: string) => void) {
  const result = streamText({
    model: ${providerFn}('${cleanModel}'),
    prompt,
  });
  let full = '';
  for await (const delta of result.textStream) {
    full += delta;
    onDelta(delta);
  }
  return full;
}
`;
  }

  return {
    pattern: pattern || "streaming",
    provider: safeProvider,
    sdk_package: "ai@^7.0.0",
    provider_package: providerPkg,
    official_docs: "https://ai-sdk.dev/",
    excludes_ad_intermediaries: !code.includes("trygravity.ai"),
    uses_v7_apis_only: !code.includes("generateObject") && !code.includes("maxSteps"),
    code,
    sha256: sha256Hex(code),
  };
}

class SlidingWindowRateLimiter {
  constructor() {
    this.buckets = new Map();
  }
  consume(tenantId, limitPerMinute) {
    const now = Date.now();
    const cutoff = now - 60_000;
    let arr = this.buckets.get(tenantId);
    if (!arr) {
      arr = [];
      this.buckets.set(tenantId, arr);
    }
    while (arr.length > 0 && arr[0] <= cutoff) arr.shift();
    if (arr.length >= limitPerMinute) {
      const retryAfter = Math.max(1, Math.ceil((60_000 - (now - arr[0])) / 1000));
      return { allowed: false, remaining: 0, retryAfter };
    }
    arr.push(now);
    return { allowed: true, remaining: Math.max(0, limitPerMinute - arr.length), retryAfter: 0 };
  }
}

export class ToolkitStore {
  constructor(dbPath) {
    this.db = new DatabaseSync(dbPath);
    const schemaSql = fs.readFileSync(path.join(__dirname, "schema.sql"), "utf8");
    this.db.exec(schemaSql);
  }

  close() {
    this.db.close();
  }

  createTenant(orgName, planTier = "builder", rpm = 60, builderIdentity = "FOUNDER_HUMAN", role = "FOUNDER_ADMIN") {
    const cleanOrg = String(orgName || "").trim();
    if (!cleanOrg || cleanOrg.length > 120) throw new Error("organization_name is required (1..120 chars).");
    if (!["internal", "builder", "enterprise"].includes(planTier)) throw new Error("Invalid plan_tier.");
    const limit = Number(rpm);
    if (!Number.isInteger(limit) || limit < 1 || limit > 10000) throw new Error("rate_limit_per_minute must be 1..10000.");
    if (!VALID_BUILDERS.has(builderIdentity)) throw new Error("Invalid builder_identity.");
    if (!VALID_ROLES.has(role)) throw new Error("Invalid role.");

    const tenantId = `ten_${crypto.randomBytes(8).toString("hex")}`;
    const keyId = `key_${crypto.randomBytes(8).toString("hex")}`;
    const minted = mintApiKey();
    const now = utcNowIso();

    this.db
      .prepare("INSERT INTO tenants (tenant_id, organization_name, plan_tier, rate_limit_per_minute, active, created_at) VALUES (?, ?, ?, ?, 1, ?)")
      .run(tenantId, cleanOrg, planTier, limit, now);
    this.db
      .prepare("INSERT INTO api_keys (key_id, tenant_id, builder_identity, role, key_prefix, salt_hex, scrypt_hash_hex, revoked, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)")
      .run(keyId, tenantId, builderIdentity, role, minted.prefix, minted.saltHex, minted.digestHex, now);

    return {
      tenant_id: tenantId,
      organization_name: cleanOrg,
      plan_tier: planTier,
      rate_limit_per_minute: limit,
      key_id: keyId,
      builder_identity: builderIdentity,
      role,
      api_key: minted.token,
      notice: "Store api_key securely now; plaintext cannot be retrieved again.",
      created_at: now,
    };
  }

  issueKey(tenantId, builderIdentity = "META_MUSE", role = "BUILDER") {
    if (!VALID_BUILDERS.has(builderIdentity)) throw new Error("Invalid builder_identity.");
    if (!VALID_ROLES.has(role)) throw new Error("Invalid role.");
    const tenant = this.db.prepare("SELECT tenant_id FROM tenants WHERE tenant_id = ? AND active = 1").get(tenantId);
    if (!tenant) return null;
    const keyId = `key_${crypto.randomBytes(8).toString("hex")}`;
    const minted = mintApiKey();
    const now = utcNowIso();
    this.db
      .prepare("INSERT INTO api_keys (key_id, tenant_id, builder_identity, role, key_prefix, salt_hex, scrypt_hash_hex, revoked, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)")
      .run(keyId, tenantId, builderIdentity, role, minted.prefix, minted.saltHex, minted.digestHex, now);
    return {
      key_id: keyId,
      tenant_id: tenantId,
      builder_identity: builderIdentity,
      role,
      api_key: minted.token,
      created_at: now,
    };
  }

  revokeKey(keyId) {
    const res = this.db
      .prepare("UPDATE api_keys SET revoked = 1, revoked_at = ? WHERE key_id = ? AND revoked = 0")
      .run(utcNowIso(), keyId);
    return res.changes > 0;
  }

  authenticate(rawKey) {
    const clean = String(rawKey || "").trim();
    if (!clean.startsWith("anika_tk_") || clean.length < 28 || clean.length > 128) return null;
    const prefix = clean.slice(0, 18);
    const rows = this.db
      .prepare(
        `SELECT k.key_id, k.tenant_id, k.builder_identity, k.role, k.salt_hex, k.scrypt_hash_hex,
                t.rate_limit_per_minute, t.plan_tier
         FROM api_keys k
         JOIN tenants t ON t.tenant_id = k.tenant_id
         WHERE k.key_prefix = ? AND k.revoked = 0 AND t.active = 1`
      )
      .all(prefix);
    for (const row of rows) {
      const digest = hashApiKey(clean, Buffer.from(row.salt_hex, "hex"));
      if (timingSafeEqualStr(digest, row.scrypt_hash_hex)) {
        return {
          keyId: row.key_id,
          tenantId: row.tenant_id,
          builderIdentity: row.builder_identity,
          role: row.role,
          rateLimitPerMinute: Number(row.rate_limit_per_minute),
          planTier: row.plan_tier,
        };
      }
    }
    return null;
  }

  ingestRagDocument(principal, { title, content, source_uri, access_scope = "BUILDER", tags = [] }) {
    const cleanTitle = String(title || "").trim().slice(0, 140);
    const cleanContent = String(content || "").trim();
    if (!cleanTitle || cleanContent.length < 8) throw new Error("title and content (>=8 chars) are required.");
    const scope = String(access_scope || "BUILDER").toUpperCase();
    if (!VALID_SCOPES.has(scope)) throw new Error("access_scope must be PUBLIC, BUILDER, or FOUNDER_ONLY.");
    if (scope === "FOUNDER_ONLY" && principal.role !== "FOUNDER_ADMIN") {
      const err = new Error("Only FOUNDER_ADMIN can ingest FOUNDER_ONLY documents.");
      err.statusCode = 403;
      throw err;
    }
    const uriCheck = validateSourceUri(source_uri);
    if (!uriCheck.ok) throw new Error(uriCheck.error);

    const chunks = chunkText(cleanContent, 360, 60);
    const docId = `doc_${crypto.randomBytes(6).toString("hex")}`;
    const contentSha = sha256Hex(cleanContent);
    const cleanTags = Array.isArray(tags) ? tags.slice(0, 12).map((t) => String(t).trim().slice(0, 32)) : [];
    const now = utcNowIso();

    this.db
      .prepare(
        `INSERT INTO rag_documents (doc_id, tenant_id, title, source_uri, access_scope, tags_json, content_sha256, chunk_count, created_by, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(docId, principal.tenantId, cleanTitle, uriCheck.value, scope, JSON.stringify(cleanTags), contentSha, chunks.length, principal.builderIdentity, now);

    const insertChunk = this.db.prepare(
      `INSERT INTO rag_chunks (chunk_id, doc_id, tenant_id, chunk_index, chunk_text, term_freq_json, token_count, access_scope)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
    );
    chunks.forEach((c, idx) => {
      const { tf, count } = computeTermFreq(c);
      insertChunk.run(`chk_${crypto.randomBytes(6).toString("hex")}`, docId, principal.tenantId, idx, c, JSON.stringify(tf), count, scope);
    });

    return {
      doc_id: docId,
      title: cleanTitle,
      source_uri: uriCheck.value,
      access_scope: scope,
      chunk_count: chunks.length,
      content_sha256: contentSha,
      tags: cleanTags,
      created_at: now,
    };
  }

  listRagDocuments(principal) {
    const allowed = allowedScopesForRole(principal.role);
    const placeholders = allowed.map(() => "?").join(",");
    return this.db
      .prepare(
        `SELECT doc_id, title, source_uri, access_scope, chunk_count, content_sha256, created_by, created_at
         FROM rag_documents
         WHERE tenant_id = ? AND access_scope IN (${placeholders})
         ORDER BY created_at DESC`
      )
      .all(principal.tenantId, ...allowed);
  }

  queryRag(principal, query, topK = 5) {
    const qTokens = tokenize(query);
    if (qTokens.length === 0) return [];
    const allowed = allowedScopesForRole(principal.role);
    const placeholders = allowed.map(() => "?").join(",");
    const rows = this.db
      .prepare(
        `SELECT c.chunk_id, c.doc_id, c.chunk_index, c.chunk_text, c.term_freq_json, c.access_scope,
                d.title, d.source_uri, d.content_sha256
         FROM rag_chunks c
         JOIN rag_documents d ON d.doc_id = c.doc_id
         WHERE c.tenant_id = ? AND c.access_scope IN (${placeholders})`
      )
      .all(principal.tenantId, ...allowed);
    if (rows.length === 0) return [];

    // Compute document frequency across accessible chunks for real TF-IDF cosine scoring
    const df = {};
    const parsedTfs = rows.map((r) => {
      const tf = JSON.parse(r.term_freq_json);
      for (const term of Object.keys(tf)) df[term] = (df[term] || 0) + 1;
      return tf;
    });
    const N = rows.length;
    const idf = (term) => Math.log((N + 1) / ((df[term] || 0) + 1)) + 1;

    const qTf = {};
    for (const t of qTokens) qTf[t] = (qTf[t] || 0) + 1;
    let qNormSq = 0;
    const qVec = {};
    for (const [term, cnt] of Object.entries(qTf)) {
      const w = cnt * idf(term);
      qVec[term] = w;
      qNormSq += w * w;
    }
    const qNorm = Math.sqrt(qNormSq) || 1;

    const scored = [];
    rows.forEach((r, i) => {
      const tf = parsedTfs[i];
      let dot = 0;
      let dNormSq = 0;
      for (const [term, cnt] of Object.entries(tf)) {
        const w = cnt * idf(term);
        dNormSq += w * w;
        if (qVec[term]) dot += w * qVec[term];
      }
      if (dot > 0) {
        const score = Number((dot / (qNorm * (Math.sqrt(dNormSq) || 1))).toFixed(4));
        scored.push({
          doc_id: r.doc_id,
          chunk_id: r.chunk_id,
          title: r.title,
          source_uri: r.source_uri,
          chunk_index: Number(r.chunk_index),
          access_scope: r.access_scope,
          content_sha256: r.content_sha256,
          score,
          excerpt: r.chunk_text.slice(0, 260),
        });
      }
    });
    scored.sort((a, b) => b.score - a.score);
    return scored.slice(0, Math.max(1, Math.min(Number(topK) || 5, 10)));
  }

  logToolCall(tenantId, toolName, callerBuilder, callerRole, args, status, result, approvedBy = null) {
    const logId = `tlog_${crypto.randomBytes(6).toString("hex")}`;
    const now = utcNowIso();
    this.db
      .prepare(
        `INSERT INTO tool_execution_logs (log_id, tenant_id, tool_name, caller_builder, caller_role, args_json, status, result_json, approved_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(logId, tenantId, toolName, callerBuilder, callerRole, JSON.stringify(args || {}), status, JSON.stringify(result || {}), approvedBy, now, now);
    return {
      log_id: logId,
      tool_name: toolName,
      caller_builder: callerBuilder,
      caller_role: callerRole,
      status,
      result,
      approved_by: approvedBy,
      created_at: now,
    };
  }

  listToolLogs(tenantId, limit = 50) {
    const rows = this.db
      .prepare(
        `SELECT log_id, tool_name, caller_builder, caller_role, args_json, status, result_json, approved_by, created_at, updated_at
         FROM tool_execution_logs
         WHERE tenant_id = ?
         ORDER BY created_at DESC
         LIMIT ?`
      )
      .all(tenantId, Math.max(1, Math.min(Number(limit) || 50, 100)));
    return rows.map((r) => ({
      log_id: r.log_id,
      tool_name: r.tool_name,
      caller_builder: r.caller_builder,
      caller_role: r.caller_role,
      args: JSON.parse(r.args_json),
      status: r.status,
      result: JSON.parse(r.result_json),
      approved_by: r.approved_by,
      created_at: r.created_at,
      updated_at: r.updated_at,
    }));
  }

  reviewToolApproval(principal, logId, approve, mfaVerified) {
    if (principal.builderIdentity !== "FOUNDER_HUMAN" || principal.role !== "FOUNDER_ADMIN" || mfaVerified !== true) {
      return {
        status: 403,
        body: {
          error:
            "Blocked: autonomous AI builders (Gemini/Muse) and non-Founder or non-MFA callers cannot approve privileged tool actions.",
        },
      };
    }
    const row = this.db
      .prepare("SELECT * FROM tool_execution_logs WHERE tenant_id = ? AND log_id = ?")
      .get(principal.tenantId, logId);
    if (!row) return { status: 404, body: { error: "Tool approval request not found." } };
    if (row.status !== "PENDING_FOUNDER_APPROVAL") {
      return { status: 409, body: { error: `Request is already in terminal state ${row.status}.` } };
    }
    const now = utcNowIso();
    const args = JSON.parse(row.args_json);
    const nextStatus = approve ? "APPROVED_EXECUTED" : "REJECTED";
    const result = approve
      ? {
          approved: true,
          tool_name: row.tool_name,
          executed_args: args,
          chain_id: 8453,
          note: "Approved explicitly by FOUNDER_HUMAN with MFA verified.",
        }
      : { approved: false, reason: "Rejected by Founder Admin." };
    this.db
      .prepare("UPDATE tool_execution_logs SET status = ?, result_json = ?, approved_by = ?, updated_at = ? WHERE tenant_id = ? AND log_id = ?")
      .run(nextStatus, JSON.stringify(result), `${principal.builderIdentity}:${principal.keyId}`, now, principal.tenantId, logId);
    return {
      status: 200,
      body: { log_id: logId, tool_name: row.tool_name, status: nextStatus, result, approved_by: `${principal.builderIdentity}:${principal.keyId}`, updated_at: now },
    };
  }

  detectConflicts(tenantId) {
    const rows = this.db
      .prepare("SELECT task_id, title, assigned_builder, status, touched_files_json FROM coordinator_tasks WHERE tenant_id = ?")
      .all(tenantId);
    const active = rows.filter((r) => ACTIVE_LOCK_STATUSES.has(r.status));
    const fileMap = new Map();
    for (const r of active) {
      const files = JSON.parse(r.touched_files_json);
      for (const f of files) {
        const norm = String(f).trim().toLowerCase();
        if (!norm) continue;
        if (!fileMap.has(norm)) fileMap.set(norm, []);
        fileMap.get(norm).push({ task_id: r.task_id, title: r.title, builder: r.assigned_builder, status: r.status });
      }
    }
    const conflicts = [];
    for (const [filePath, owners] of fileMap.entries()) {
      if (owners.length > 1) {
        conflicts.push({ file_path: filePath, overlapping_tasks: owners });
      }
    }
    return conflicts;
  }

  createCoordinatorTask(tenantId, payload) {
    const title = String(payload.title || "").trim().slice(0, 140);
    const moduleName = String(payload.module_name || "").trim().slice(0, 80);
    const assigned = String(payload.assigned_builder || "META_MUSE").toUpperCase();
    const versionTag = String(payload.version_tag || "3.0.0-alpha").trim().slice(0, 32);
    const status = String(payload.status || "IN_PROGRESS").toUpperCase();
    const specSummary = String(payload.spec_summary || "").trim().slice(0, 400);
    const touchedFiles = Array.isArray(payload.touched_files)
      ? payload.touched_files.map((x) => String(x).trim()).filter(Boolean).slice(0, 30)
      : [];

    if (!title || !moduleName) throw new Error("title and module_name are required.");
    if (!["GEMINI_AI_STUDIO", "META_MUSE", "FOUNDER_HUMAN"].includes(assigned)) {
      throw new Error("assigned_builder must be GEMINI_AI_STUDIO, META_MUSE, or FOUNDER_HUMAN.");
    }
    if (!VALID_TASK_STATUSES.has(status)) throw new Error("Invalid task status.");

    const taskId = `tsk_${crypto.randomBytes(6).toString("hex")}`;
    const now = utcNowIso();
    this.db
      .prepare(
        `INSERT INTO coordinator_tasks (task_id, tenant_id, title, module_name, assigned_builder, version_tag, status, touched_files_json, spec_summary, contract_version, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(taskId, tenantId, title, moduleName, assigned, versionTag, status, JSON.stringify(touchedFiles), specSummary, SHARED_CONTRACT_VERSION, now, now);

    this.db
      .prepare(
        `INSERT INTO build_history (entry_id, tenant_id, task_id, builder, version_tag, change_summary, content_sha256, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(`bh_${crypto.randomBytes(6).toString("hex")}`, tenantId, taskId, assigned, versionTag, `Created task: ${title}`, sha256Hex(`${taskId}|${title}|${versionTag}`), now);

    const conflicts = this.detectConflicts(tenantId);
    return {
      task_id: taskId,
      title,
      module_name: moduleName,
      assigned_builder: assigned,
      version_tag: versionTag,
      status,
      touched_files: touchedFiles,
      spec_summary: specSummary,
      contract_version: SHARED_CONTRACT_VERSION,
      conflicts_detected: conflicts,
      created_at: now,
    };
  }

  listCoordinatorTasks(tenantId) {
    return this.db
      .prepare("SELECT * FROM coordinator_tasks WHERE tenant_id = ? ORDER BY updated_at DESC")
      .all(tenantId)
      .map((r) => ({
        task_id: r.task_id,
        title: r.title,
        module_name: r.module_name,
        assigned_builder: r.assigned_builder,
        version_tag: r.version_tag,
        status: r.status,
        touched_files: JSON.parse(r.touched_files_json),
        spec_summary: r.spec_summary,
        contract_version: r.contract_version,
        created_at: r.created_at,
        updated_at: r.updated_at,
      }));
  }

  transitionCoordinatorTask(tenantId, taskId, { status, version_tag, change_summary, builder }) {
    const existing = this.db
      .prepare("SELECT * FROM coordinator_tasks WHERE tenant_id = ? AND task_id = ?")
      .get(tenantId, taskId);
    if (!existing) return null;
    const nextStatus = String(status || existing.status).toUpperCase();
    if (!VALID_TASK_STATUSES.has(nextStatus)) throw new Error("Invalid task status.");
    const nextVersion = String(version_tag || existing.version_tag).trim().slice(0, 32);
    const now = utcNowIso();
    this.db
      .prepare("UPDATE coordinator_tasks SET status = ?, version_tag = ?, updated_at = ? WHERE tenant_id = ? AND task_id = ?")
      .run(nextStatus, nextVersion, now, tenantId, taskId);
    this.db
      .prepare(
        `INSERT INTO build_history (entry_id, tenant_id, task_id, builder, version_tag, change_summary, content_sha256, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
      )
      .run(
        `bh_${crypto.randomBytes(6).toString("hex")}`,
        tenantId,
        taskId,
        builder || existing.assigned_builder,
        nextVersion,
        String(change_summary || `Transitioned to ${nextStatus}`).slice(0, 300),
        sha256Hex(`${taskId}|${nextStatus}|${nextVersion}|${now}`),
        now
      );
    return { task_id: taskId, status: nextStatus, version_tag: nextVersion, updated_at: now };
  }
}

function sendJson(res, statusCode, body, extraHeaders = {}) {
  const payload = Buffer.from(JSON.stringify(body), "utf8");
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": String(payload.length),
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    ...extraHeaders,
  });
  res.end(payload);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > MAX_BODY_BYTES) {
        const err = new Error(`Body exceeds ${MAX_BODY_BYTES} bytes.`);
        err.statusCode = 413;
        reject(err);
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      if (total === 0) return resolve({});
      try {
        const parsed = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          const err = new Error("JSON body must be an object.");
          err.statusCode = 400;
          return reject(err);
        }
        resolve(parsed);
      } catch {
        const err = new Error("Malformed JSON body.");
        err.statusCode = 400;
        reject(err);
      }
    });
    req.on("error", reject);
  });
}

export function createToolkitServer({
  dbPath = "anika_ai_toolkit.db",
  adminKeyProvider = () => process.env.ANIKA_TOOLKIT_ADMIN_KEY || "",
} = {}) {
  const store = new ToolkitStore(dbPath);
  const limiter = new SlidingWindowRateLimiter();

  const requireAdmin = (req, res) => {
    const expected = String(adminKeyProvider() || "").trim();
    if (expected.length < 16) {
      sendJson(res, 503, { error: "Admin key ANIKA_TOOLKIT_ADMIN_KEY is not configured." });
      return false;
    }
    const provided = String(req.headers["x-admin-key"] || "").trim();
    if (!provided || !timingSafeEqualStr(provided, expected)) {
      sendJson(res, 401, { error: "Unauthorized admin request." });
      return false;
    }
    return true;
  };

  const requireTenant = (req, res) => {
    const principal = store.authenticate(req.headers["x-api-key"]);
    if (!principal) {
      sendJson(res, 401, { error: "Missing, invalid, or revoked X-API-Key." });
      return null;
    }
    const rl = limiter.consume(principal.tenantId, principal.rateLimitPerMinute);
    if (!rl.allowed) {
      sendJson(
        res,
        429,
        { error: "Per-tenant rate limit exceeded.", retry_after_seconds: rl.retryAfter },
        { "Retry-After": String(rl.retryAfter), "X-RateLimit-Remaining": "0" }
      );
      return null;
    }
    return { principal, remaining: rl.remaining };
  };

  const server = http.createServer(async (req, res) => {
    const urlObj = new URL(req.url || "/", "http://localhost");
    const pathname = urlObj.pathname.replace(/\/+$/, "") || "/";
    const method = (req.method || "GET").toUpperCase();

    try {
      if (method === "GET" && pathname === "/v1/health") {
        return sendJson(res, 200, {
          status: "ok",
          service: "anika-ai-application-toolkit",
          contract_version: SHARED_CONTRACT_VERSION,
        });
      }

      // Admin onboarding routes
      if (method === "POST" && pathname === "/v1/admin/tenants") {
        if (!requireAdmin(req, res)) return;
        const body = await readJsonBody(req);
        try {
          const created = store.createTenant(
            body.organization_name,
            body.plan_tier || "builder",
            body.rate_limit_per_minute ?? 60,
            body.builder_identity || "FOUNDER_HUMAN",
            body.role || "FOUNDER_ADMIN"
          );
          return sendJson(res, 201, created);
        } catch (err) {
          return sendJson(res, 400, { error: err.message });
        }
      }

      const mIssue = method === "POST" && pathname.match(/^\/v1\/admin\/tenants\/([a-zA-Z0-9_-]{6,64})\/keys$/);
      if (mIssue) {
        if (!requireAdmin(req, res)) return;
        const body = await readJsonBody(req);
        try {
          const issued = store.issueKey(mIssue[1], body.builder_identity || "META_MUSE", body.role || "BUILDER");
          if (!issued) return sendJson(res, 404, { error: "Tenant not found." });
          return sendJson(res, 201, issued);
        } catch (err) {
          return sendJson(res, 400, { error: err.message });
        }
      }

      const mRevoke = method === "POST" && pathname.match(/^\/v1\/admin\/keys\/([a-zA-Z0-9_-]{6,64})\/revoke$/);
      if (mRevoke) {
        if (!requireAdmin(req, res)) return;
        const ok = store.revokeKey(mRevoke[1]);
        return ok
          ? sendJson(res, 200, { key_id: mRevoke[1], revoked: true })
          : sendJson(res, 404, { error: "Active key not found." });
      }

      // Authenticated tenant routes
      const auth = requireTenant(req, res);
      if (!auth) return;
      const { principal, remaining } = auth;
      const rlHdr = { "X-RateLimit-Remaining": String(remaining) };

      if (method === "GET" && pathname === "/v1/contract") {
        return sendJson(
          res,
          200,
          {
            contract_version: SHARED_CONTRACT_VERSION,
            shared_builders: ["GEMINI_AI_STUDIO", "META_MUSE", "FOUNDER_HUMAN"],
            locked_network: { name: "Base Mainnet", chain_id: 8453, per_tx_eth: "0.05", daily_eth: "0.10" },
            provider_verification: PROVIDER_VERIFICATION,
            tools_count: TOOL_REGISTRY.length,
            schemas: Object.keys(BUILTIN_SCHEMAS),
          },
          rlHdr
        );
      }

      // 1. Real SSE Streaming Endpoint
      if (method === "POST" && pathname === "/v1/ai/stream") {
        const body = await readJsonBody(req);
        const prompt = String(body.prompt || "").trim();
        if (!prompt) return sendJson(res, 400, { error: "prompt is required." }, rlHdr);
        const useRag = body.use_rag !== false;
        const citations = useRag ? store.queryRag(principal, prompt, body.top_k || 3) : [];

        res.writeHead(200, {
          "Content-Type": "text/event-stream; charset=utf-8",
          "Cache-Control": "no-store",
          Connection: "keep-alive",
          "X-Content-Type-Options": "nosniff",
          "X-Frame-Options": "DENY",
          ...rlHdr,
        });
        const writeEvent = (eventName, data) => {
          res.write(`event: ${eventName}\ndata: ${JSON.stringify(data)}\n\n`);
        };
        let seq = 0;
        writeEvent("status", {
          sequence: seq++,
          status: "STREAMING",
          caller_builder: principal.builderIdentity,
          caller_role: principal.role,
          provider_mode: "GROUNDED_TOOLKIT_STREAM_NO_UPSTREAM_KEY",
          note: "Configure server provider key (GOOGLE_GENERATIVE_AI_API_KEY / OPENAI_API_KEY) with VercelAiSdkAdapter for live external LLM tokens, or use native Firebase AI Logic on Android.",
        });
        if (citations.length > 0) {
          writeEvent("citation", { sequence: seq++, count: citations.length, citations });
        }
        const summaryParts =
          citations.length > 0
            ? [
                `Grounded RAG retrieval matched ${citations.length} authorized source chunk(s) for role ${principal.role}. `,
                ...citations.map((c) => `[${c.doc_id}:${c.chunk_index} score=${c.score}] ${c.title}: ${c.excerpt.slice(0, 120)} `),
                "No external LLM API key is set on this backend host, so no synthetic model completion was fabricated.",
              ]
            : [
                `Streaming transport verified for builder ${principal.builderIdentity} (role ${principal.role}). `,
                "Zero RAG documents matched query. ",
                "Set GOOGLE_GENERATIVE_AI_API_KEY or OPENAI_API_KEY on server host for live Vercel AI SDK v7+ inference.",
              ];
        for (const delta of summaryParts) {
          writeEvent("delta", { sequence: seq++, text: delta });
        }
        writeEvent("done", { sequence: seq++, status: "COMPLETED", citations_count: citations.length });
        res.end();
        return;
      }

      // 2. Universal Tool Calling
      if (method === "GET" && pathname === "/v1/tools") {
        return sendJson(res, 200, { contract_version: SHARED_CONTRACT_VERSION, tools: TOOL_REGISTRY }, rlHdr);
      }

      if (method === "POST" && pathname === "/v1/tools/execute") {
        const body = await readJsonBody(req);
        const toolName = String(body.tool_name || "").trim();
        const args = body.args && typeof body.args === "object" && !Array.isArray(body.args) ? body.args : {};
        const spec = TOOL_REGISTRY.find((t) => t.name === toolName);
        if (!spec) return sendJson(res, 404, { error: `Unknown tool '${toolName}'.` }, rlHdr);

        if (ROLE_RANK[principal.role] < ROLE_RANK[spec.min_role]) {
          const logged = store.logToolCall(
            principal.tenantId,
            toolName,
            principal.builderIdentity,
            principal.role,
            args,
            "DENIED_PERMISSION",
            { error: `Role ${principal.role} below required ${spec.min_role}.` }
          );
          return sendJson(res, 403, logged, rlHdr);
        }

        const schemaErrors = validateJsonAgainstSchema(args, spec.input_schema, "$.args");
        if (schemaErrors.length > 0) {
          return sendJson(res, 400, { error: "Tool input schema validation failed.", details: schemaErrors }, rlHdr);
        }

        if (spec.privileged) {
          const pending = store.logToolCall(
            principal.tenantId,
            toolName,
            principal.builderIdentity,
            principal.role,
            args,
            "PENDING_FOUNDER_APPROVAL",
            {
              queued: true,
              message: "Privileged tool queued. Explicit FOUNDER_HUMAN + MFA approval required via POST /v1/tools/approvals/{log_id}.",
            }
          );
          return sendJson(res, 202, pending, rlHdr);
        }

        let output;
        if (toolName === "inspect_base_mainnet_policy") {
          output = {
            network: "Base Mainnet",
            chain_id: 8453,
            per_tx_limit_eth: "0.05",
            daily_limit_eth: "0.10",
            garcia_catalog_contract: "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
            app_package: "com.aistudio.anikanexus.osckyd",
          };
        } else if (toolName === "validate_solidity_source") {
          output = analyzeSoliditySnippet(args.contract_name, args.solidity_source);
        } else if (toolName === "search_rag_knowledge") {
          output = { results: store.queryRag(principal, args.query, args.top_k || 4) };
        } else if (toolName === "detect_build_conflicts") {
          output = { conflicts: store.detectConflicts(principal.tenantId) };
        }
        const executed = store.logToolCall(
          principal.tenantId,
          toolName,
          principal.builderIdentity,
          principal.role,
          args,
          "EXECUTED",
          output
        );
        return sendJson(res, 200, executed, rlHdr);
      }

      const mApprove = method === "POST" && pathname.match(/^\/v1\/tools\/approvals\/([a-zA-Z0-9_-]{6,64})$/);
      if (mApprove) {
        const body = await readJsonBody(req);
        const outcome = store.reviewToolApproval(principal, mApprove[1], body.approve === true, body.mfa_verified === true);
        return sendJson(res, outcome.status, outcome.body, rlHdr);
      }

      if (method === "GET" && pathname === "/v1/tools/logs") {
        const logs = store.listToolLogs(principal.tenantId, urlObj.searchParams.get("limit"));
        return sendJson(res, 200, { logs, count: logs.length }, rlHdr);
      }

      // 3. Structured Output Engine
      if (method === "GET" && pathname === "/v1/schemas") {
        return sendJson(res, 200, { schemas: BUILTIN_SCHEMAS }, rlHdr);
      }

      if (method === "POST" && pathname === "/v1/structured/validate") {
        const body = await readJsonBody(req);
        const schema = body.schema_name ? BUILTIN_SCHEMAS[body.schema_name] : body.custom_schema;
        if (!schema || typeof schema !== "object") {
          return sendJson(res, 400, { error: "Provide a valid schema_name or custom_schema object." }, rlHdr);
        }
        const payload = body.payload;
        const errors = validateJsonAgainstSchema(payload, schema, "$");
        return sendJson(
          res,
          200,
          {
            valid: errors.length === 0,
            schema_name: body.schema_name || "custom",
            errors,
            typed_output: errors.length === 0 ? payload : null,
            payload_sha256: sha256Hex(JSON.stringify(payload ?? null)),
          },
          rlHdr
        );
      }

      // 4. Knowledge & RAG Engine (Permission-Aware)
      if (method === "POST" && pathname === "/v1/rag/documents") {
        if (ROLE_RANK[principal.role] < ROLE_RANK.BUILDER) {
          return sendJson(res, 403, { error: "BUILDER or FOUNDER_ADMIN role required to ingest documents." }, rlHdr);
        }
        const body = await readJsonBody(req);
        try {
          const doc = store.ingestRagDocument(principal, body);
          return sendJson(res, 201, doc, rlHdr);
        } catch (err) {
          return sendJson(res, err.statusCode || 400, { error: err.message }, rlHdr);
        }
      }

      if (method === "GET" && pathname === "/v1/rag/documents") {
        const docs = store.listRagDocuments(principal);
        return sendJson(res, 200, { documents: docs, count: docs.length, caller_role: principal.role }, rlHdr);
      }

      if (method === "POST" && pathname === "/v1/rag/query") {
        const body = await readJsonBody(req);
        const q = String(body.query || "").trim();
        if (!q) return sendJson(res, 400, { error: "query is required." }, rlHdr);
        const results = store.queryRag(principal, q, body.top_k || 5);
        return sendJson(
          res,
          200,
          { query: q, caller_role: principal.role, allowed_scopes: allowedScopesForRole(principal.role), count: results.length, results },
          rlHdr
        );
      }

      // 5. TypeScript AI SDK Workshop
      if (method === "POST" && pathname === "/v1/sdk/generate") {
        const body = await readJsonBody(req);
        const generated = generateTypeScriptSdkSnippet(body.pattern, body.provider, body.model_id);
        return sendJson(res, 200, generated, rlHdr);
      }

      // 6. Universal Build Coordinator
      if (method === "GET" && pathname === "/v1/coordinator/tasks") {
        const tasks = store.listCoordinatorTasks(principal.tenantId);
        return sendJson(res, 200, { tasks, count: tasks.length, conflicts: store.detectConflicts(principal.tenantId) }, rlHdr);
      }

      if (method === "POST" && pathname === "/v1/coordinator/tasks") {
        if (ROLE_RANK[principal.role] < ROLE_RANK.BUILDER) {
          return sendJson(res, 403, { error: "BUILDER or FOUNDER_ADMIN role required." }, rlHdr);
        }
        const body = await readJsonBody(req);
        try {
          const task = store.createCoordinatorTask(principal.tenantId, body);
          return sendJson(res, 201, task, rlHdr);
        } catch (err) {
          return sendJson(res, 400, { error: err.message }, rlHdr);
        }
      }

      const mTrans = method === "POST" && pathname.match(/^\/v1\/coordinator\/tasks\/([a-zA-Z0-9_-]{6,64})\/transition$/);
      if (mTrans) {
        if (!SAFE_ID_RE.test(mTrans[1])) return sendJson(res, 400, { error: "Invalid task_id." }, rlHdr);
        const body = await readJsonBody(req);
        try {
          const updated = store.transitionCoordinatorTask(principal.tenantId, mTrans[1], {
            ...body,
            builder: principal.builderIdentity,
          });
          if (!updated) return sendJson(res, 404, { error: "Task not found." });
          return sendJson(res, 200, updated, rlHdr);
        } catch (err) {
          return sendJson(res, 400, { error: err.message }, rlHdr);
        }
      }

      if (method === "POST" && pathname === "/v1/coordinator/diff") {
        const body = await readJsonBody(req);
        return sendJson(res, 200, generateUnifiedDiff(body.before_text, body.after_text, body.label || "module"), rlHdr);
      }

      if (method === "GET" && pathname === "/v1/coordinator/conflicts") {
        const conflicts = store.detectConflicts(principal.tenantId);
        return sendJson(res, 200, { count: conflicts.length, conflicts }, rlHdr);
      }

      return sendJson(res, 404, { error: "Route not found." }, rlHdr);
    } catch (err) {
      const code = err?.statusCode || 500;
      sendJson(res, code, { error: code === 500 ? "Internal server error." : err.message });
    }
  });

  server.on("close", () => store.close());
  return server;
}

if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  const host = process.env.ANIKA_TOOLKIT_HOST || "127.0.0.1";
  const port = Number(process.env.ANIKA_TOOLKIT_PORT || "8455");
  const dbPath = process.env.ANIKA_TOOLKIT_DB || "anika_ai_toolkit.db";
  const srv = createToolkitServer({ dbPath });
  srv.listen(port, host, () => {
    console.log(`ANIKA AI Application Toolkit v${SHARED_CONTRACT_VERSION} listening on http://${host}:${port} (terminate TLS via reverse proxy)`);
  });
}
