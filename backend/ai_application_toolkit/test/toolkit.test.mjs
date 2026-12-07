import { describe, it, before, after } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { createToolkitServer } from "../server.mjs";

describe("ANIKA AI Application Toolkit Backend (v3.0.0) Live HTTP + SSE Tests", () => {
  let tmpDir;
  let dbPath;
  let server;
  let baseUrl;
  const adminSecret = "adm_tk_test_" + "887766554433221100aabbcc";
  let activeAdminKey = adminSecret;

  before(async () => {
    tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "anika-tk-"));
    dbPath = path.join(tmpDir, "toolkit.db");
    server = createToolkitServer({ dbPath, adminKeyProvider: () => activeAdminKey });
    await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
    const addr = server.address();
    baseUrl = `http://127.0.0.1:${addr.port}`;
  });

  after(async () => {
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(tmpDir, { recursive: true, force: true });
  });

  async function reqJson(method, route, body = undefined, headers = {}) {
    const res = await fetch(`${baseUrl}${route}`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
        ...headers,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
    const text = await res.text();
    return { status: res.status, headers: res.headers, body: text ? JSON.parse(text) : {} };
  }

  async function createTenant(org, rpm = 60, builder = "FOUNDER_HUMAN", role = "FOUNDER_ADMIN") {
    const r = await reqJson(
      "POST",
      "/v1/admin/tenants",
      { organization_name: org, plan_tier: "builder", rate_limit_per_minute: rpm, builder_identity: builder, role },
      { "X-Admin-Key": adminSecret }
    );
    assert.equal(r.status, 201);
    return r.body;
  }

  it("01 health returns 200 with security headers and no wildcard CORS", async () => {
    const r = await reqJson("GET", "/v1/health");
    assert.equal(r.status, 200);
    assert.equal(r.body.contract_version, "3.0.0");
    assert.equal(r.headers.get("x-content-type-options"), "nosniff");
    assert.equal(r.headers.get("cache-control"), "no-store");
    assert.equal(r.headers.get("access-control-allow-origin"), null);
  });

  it("02 unset admin key returns 503 and plaintext API keys are never stored in SQLite", async () => {
    activeAdminKey = "";
    const denied = await reqJson(
      "POST",
      "/v1/admin/tenants",
      { organization_name: "Blocked" },
      { "X-Admin-Key": "anything_long_enough_12345" }
    );
    assert.equal(denied.status, 503);
    activeAdminKey = adminSecret;

    const t = await createTenant("Anika Core Org");
    const dbBytes = fs.readFileSync(dbPath);
    assert.equal(dbBytes.includes(Buffer.from(t.api_key, "utf8")), false);

    // Revoke key -> 401
    const rev = await reqJson("POST", `/v1/admin/keys/${t.key_id}/revoke`, {}, { "X-Admin-Key": adminSecret });
    assert.equal(rev.status, 200);
    const afterRev = await reqJson("GET", "/v1/contract", undefined, { "X-API-Key": t.api_key });
    assert.equal(afterRev.status, 401);
  });

  it("03 contract exposes verified trygravity.ai rejection vs official Vercel AI SDK", async () => {
    const t = await createTenant("ContractVerify");
    const r = await reqJson("GET", "/v1/contract", undefined, { "X-API-Key": t.api_key });
    assert.equal(r.status, 200);
    const grav = r.body.provider_verification.find((p) => p.observed_destination_host === "trygravity.ai");
    assert.equal(grav.is_vercel_owned_sdk, false);
    assert.equal(grav.decision, "REJECTED_AD_INTERMEDIARY");
    const vercel = r.body.provider_verification.find((p) => p.observed_destination_host === "ai-sdk.dev");
    assert.equal(vercel.is_vercel_owned_sdk, true);
    assert.equal(vercel.decision, "APPROVED_OFFICIAL_SDK");
  });

  it("04 permission-aware RAG enforces FOUNDER_ONLY isolation and blocks private/ad hosts", async () => {
    const founder = await createTenant("RagOrg");
    const pubKey = (
      await reqJson(
        "POST",
        `/v1/admin/tenants/${founder.tenant_id}/keys`,
        { builder_identity: "META_MUSE", role: "PUBLIC" },
        { "X-Admin-Key": adminSecret }
      )
    ).body.api_key;
    const builderKey = (
      await reqJson(
        "POST",
        `/v1/admin/tenants/${founder.tenant_id}/keys`,
        { builder_identity: "GEMINI_AI_STUDIO", role: "BUILDER" },
        { "X-Admin-Key": adminSecret }
      )
    ).body.api_key;

    // Blocked private & trygravity.ai URLs
    for (const badUri of ["https://169.254.169.254/latest", "https://localhost/doc", "https://trygravity.ai/track", "http://example.com/a"]) {
      const bad = await reqJson(
        "POST",
        "/v1/rag/documents",
        { title: "Bad", content: "Blocked source uri test document.", source_uri: badUri, access_scope: "PUBLIC" },
        { "X-API-Key": founder.api_key }
      );
      assert.equal(bad.status, 400, `Expected 400 for ${badUri}`);
    }

    // Ingest PUBLIC and FOUNDER_ONLY docs
    const dPub = await reqJson(
      "POST",
      "/v1/rag/documents",
      {
        title: "Base Mainnet Policy Guide",
        content: "ANIKA Nexus uses Base Mainnet chain 8453 with 0.05 ETH per transaction limit and 0.10 ETH daily limit.",
        source_uri: "repo://docs/policy.md",
        access_scope: "PUBLIC",
      },
      { "X-API-Key": founder.api_key }
    );
    assert.equal(dPub.status, 201);

    const dSecret = await reqJson(
      "POST",
      "/v1/rag/documents",
      {
        title: "Founder Emergency Key Rotation Runbook",
        content: "Founder treasury recovery protocol for Base Mainnet chain 8453 vault emergency rotation.",
        source_uri: "internal://runbooks/founder-rotation",
        access_scope: "FOUNDER_ONLY",
      },
      { "X-API-Key": founder.api_key }
    );
    assert.equal(dSecret.status, 201);

    // PUBLIC and BUILDER MUST NOT see FOUNDER_ONLY doc
    const qPub = await reqJson("POST", "/v1/rag/query", { query: "Founder emergency rotation Base Mainnet" }, { "X-API-Key": pubKey });
    assert.equal(qPub.status, 200);
    assert.equal(qPub.body.results.some((x) => x.access_scope === "FOUNDER_ONLY"), false);

    const qBuilder = await reqJson("POST", "/v1/rag/query", { query: "Founder emergency rotation Base Mainnet" }, { "X-API-Key": builderKey });
    assert.equal(qBuilder.body.results.some((x) => x.access_scope === "FOUNDER_ONLY"), false);

    // FOUNDER_ADMIN sees both with citations and SHA-256
    const qFounder = await reqJson("POST", "/v1/rag/query", { query: "Founder emergency rotation Base Mainnet" }, { "X-API-Key": founder.api_key });
    assert.equal(qFounder.body.results.some((x) => x.access_scope === "FOUNDER_ONLY"), true);
    assert.ok(qFounder.body.results[0].content_sha256.length === 64);
  });

  it("05 SSE streaming endpoint emits status, citation, delta, and done frames", async () => {
    const t = await createTenant("StreamOrg");
    await reqJson(
      "POST",
      "/v1/rag/documents",
      { title: "Garcia Catalog", content: "AnikaIPCatalog resides at 0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF on Base 8453.", access_scope: "PUBLIC" },
      { "X-API-Key": t.api_key }
    );
    const res = await fetch(`${baseUrl}/v1/ai/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json", "X-API-Key": t.api_key },
      body: JSON.stringify({ prompt: "Where is AnikaIPCatalog deployed?", use_rag: true }),
    });
    assert.equal(res.status, 200);
    assert.ok(res.headers.get("content-type").includes("text/event-stream"));
    const body = await res.text();
    assert.ok(body.includes("event: status"));
    assert.ok(body.includes("event: citation"));
    assert.ok(body.includes("event: delta"));
    assert.ok(body.includes("event: done"));
  });

  it("06 tool calling queues privileged actions and blocks AI agent self-approval", async () => {
    const founder = await createTenant("ToolOrg");
    const museKey = (
      await reqJson(
        "POST",
        `/v1/admin/tenants/${founder.tenant_id}/keys`,
        { builder_identity: "META_MUSE", role: "FOUNDER_ADMIN" },
        { "X-Admin-Key": adminSecret }
      )
    ).body.api_key;

    // Non-privileged tool executes immediately
    const ro = await reqJson("POST", "/v1/tools/execute", { tool_name: "inspect_base_mainnet_policy", args: {} }, { "X-API-Key": museKey });
    assert.equal(ro.status, 200);
    assert.equal(ro.body.result.chain_id, 8453);

    // Privileged tool queues as 202 PENDING_FOUNDER_APPROVAL
    const priv = await reqJson(
      "POST",
      "/v1/tools/execute",
      { tool_name: "stage_contract_manifest", args: { contract_name: "AnikaPass721", standard: "ERC-721" } },
      { "X-API-Key": museKey }
    );
    assert.equal(priv.status, 202);
    const logId = priv.body.log_id;

    // META_MUSE AI builder CANNOT self-approve even with FOUNDER_ADMIN role!
    const aiSelf = await reqJson("POST", `/v1/tools/approvals/${logId}`, { approve: true, mfa_verified: true }, { "X-API-Key": museKey });
    assert.equal(aiSelf.status, 403);

    // FOUNDER_HUMAN without MFA is blocked!
    const noMfa = await reqJson("POST", `/v1/tools/approvals/${logId}`, { approve: true, mfa_verified: false }, { "X-API-Key": founder.api_key });
    assert.equal(noMfa.status, 403);

    // FOUNDER_HUMAN + MFA succeeds
    const ok = await reqJson("POST", `/v1/tools/approvals/${logId}`, { approve: true, mfa_verified: true }, { "X-API-Key": founder.api_key });
    assert.equal(ok.status, 200);
    assert.equal(ok.body.status, "APPROVED_EXECUTED");
  });

  it("07 structured JSON schema validation, TS SDK v7 generation, and coordinator conflict detection", async () => {
    const t = await createTenant("CoordOrg");
    const hdr = { "X-API-Key": t.api_key };

    const valid = await reqJson(
      "POST",
      "/v1/structured/validate",
      {
        schema_name: "smart_contract_plan",
        payload: { contractName: "GarciaRoyalty", standard: "ERC-721", chainId: 8453, accessControl: "Ownable", royaltyBps: 500 },
      },
      hdr
    );
    assert.equal(valid.body.valid, true);

    const invalid = await reqJson(
      "POST",
      "/v1/structured/validate",
      {
        schema_name: "smart_contract_plan",
        payload: { contractName: "Bad", standard: "ERC-999", chainId: 1, accessControl: "Ownable", royaltyBps: 9000 },
      },
      hdr
    );
    assert.equal(invalid.body.valid, false);
    assert.ok(invalid.body.errors.length >= 3);

    // TypeScript SDK v7 generation uses Output.object and excludes trygravity.ai
    const sdk = await reqJson("POST", "/v1/sdk/generate", { pattern: "structured_output", provider: "google" }, hdr);
    assert.equal(sdk.status, 200);
    assert.equal(sdk.body.excludes_ad_intermediaries, true);
    assert.equal(sdk.body.uses_v7_apis_only, true);
    assert.ok(sdk.body.code.includes("Output.object"));

    // Coordinator detects overlapping touched file between Gemini and Muse
    await reqJson(
      "POST",
      "/v1/coordinator/tasks",
      { title: "Add RAG tab", module_name: "UI", assigned_builder: "GEMINI_AI_STUDIO", touched_files: ["app/ui/Hub.kt", "app/ui/ToolCenter.kt"] },
      hdr
    );
    const t2 = await reqJson(
      "POST",
      "/v1/coordinator/tasks",
      { title: "Update Hub header", module_name: "UI", assigned_builder: "META_MUSE", touched_files: ["app/ui/Hub.kt"] },
      hdr
    );
    assert.equal(t2.status, 201);
    assert.equal(t2.body.conflicts_detected.length, 1);
    assert.equal(t2.body.conflicts_detected[0].file_path, "app/ui/hub.kt");

    // Diff comparison
    const diff = await reqJson("POST", "/v1/coordinator/diff", { before_text: "const a = 1;\nconst b = 2;", after_text: "const a = 1;\nconst b = 3;", label: "index.ts" }, hdr);
    assert.equal(diff.body.lines_added, 1);
    assert.equal(diff.body.lines_removed, 1);
  });

  it("08 strict cross-tenant isolation and per-tenant 429 rate limiting", async () => {
    const a = await createTenant("TenantA", 30);
    const b = await createTenant("TenantB", 2);

    await reqJson("POST", "/v1/rag/documents", { title: "AlphaOnly", content: "Confidential alpha data chunk.", access_scope: "PUBLIC" }, { "X-API-Key": a.api_key });
    const bDocs = await reqJson("GET", "/v1/rag/documents", undefined, { "X-API-Key": b.api_key });
    assert.equal(bDocs.body.count, 0);

    // 2nd call succeeds, 3rd hits 429
    const b2 = await reqJson("GET", "/v1/tools", undefined, { "X-API-Key": b.api_key });
    assert.equal(b2.status, 200);
    const b3 = await reqJson("GET", "/v1/tools", undefined, { "X-API-Key": b.api_key });
    assert.equal(b3.status, 429);
    assert.ok(Number(b3.headers.get("retry-after")) >= 1);
  });
});
