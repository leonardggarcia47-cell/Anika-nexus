#!/usr/bin/env python3
"""Live HTTP + SQLite integration tests for the ANIKA Security API Marketplace backend."""

from __future__ import annotations

import json
import os
import pathlib
import sys
import tempfile
import threading
import unittest
import urllib.error
import urllib.request

os.environ["ANIKA_MARKETPLACE_QUIET"] = "1"
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import server as marketplace  # noqa: E402


class SecurityApiMarketplaceIntegrationTest(unittest.TestCase):
    def setUp(self) -> None:
        self._tmpdir = tempfile.TemporaryDirectory()
        self.db_path = str(pathlib.Path(self._tmpdir.name) / "marketplace_test.db")
        self.admin_key = "adm_test_" + "9f8e7d6c5b4a3210fedcba"
        self.active_admin_key: str | None = self.admin_key
        self.httpd = marketplace.create_server(
            host="127.0.0.1",
            port=0,
            db_path=self.db_path,
            admin_key_provider=lambda: self.active_admin_key,
        )
        self.port = self.httpd.server_address[1]
        self.base_url = f"http://127.0.0.1:{self.port}"
        self.thread = threading.Thread(target=self.httpd.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self) -> None:
        self.httpd.shutdown()
        self.httpd.server_close()
        self.thread.join(timeout=3)
        self._tmpdir.cleanup()

    def _request(
        self,
        method: str,
        path: str,
        body: dict | None = None,
        headers: dict[str, str] | None = None,
    ) -> tuple[int, dict, dict[str, str]]:
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req_headers = {"Accept": "application/json"}
        if data is not None:
            req_headers["Content-Type"] = "application/json"
        if headers:
            req_headers.update(headers)
        req = urllib.request.Request(f"{self.base_url}{path}", data=data, headers=req_headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=10) as resp:
                raw = resp.read().decode("utf-8")
                return resp.status, json.loads(raw), {k.lower(): v for k, v in resp.headers.items()}
        except urllib.error.HTTPError as err:
            raw = err.read().decode("utf-8")
            return err.code, json.loads(raw), {k.lower(): v for k, v in err.headers.items()}

    def _onboard_tenant(self, name: str, email: str, plan: str = "starter", rpm: int = 30) -> dict:
        status, payload, _ = self._request(
            "POST",
            "/v1/admin/tenants",
            {
                "organization_name": name,
                "contact_email": email,
                "plan_tier": plan,
                "rate_limit_per_minute": rpm,
            },
            headers={"X-Admin-Key": self.admin_key},
        )
        self.assertEqual(status, 201, f"Onboarding failed: {payload}")
        return payload

    def test_01_health_and_security_headers(self) -> None:
        status, body, hdrs = self._request("GET", "/v1/health")
        self.assertEqual(status, 200)
        self.assertEqual(body["status"], "ok")
        self.assertEqual(hdrs.get("x-content-type-options"), "nosniff")
        self.assertEqual(hdrs.get("cache-control"), "no-store")
        self.assertNotIn("access-control-allow-origin", hdrs)

    def test_02_admin_key_unset_returns_503_and_wrong_key_returns_401(self) -> None:
        self.active_admin_key = None
        status, _, _ = self._request(
            "POST",
            "/v1/admin/tenants",
            {"organization_name": "Acme", "contact_email": "sec@acme.example"},
            headers={"X-Admin-Key": "anything_long_enough_12345"},
        )
        self.assertEqual(status, 503)

        self.active_admin_key = self.admin_key
        status, _, _ = self._request(
            "POST",
            "/v1/admin/tenants",
            {"organization_name": "Acme", "contact_email": "sec@acme.example"},
            headers={"X-Admin-Key": "wrong_admin_key_value_12345"},
        )
        self.assertEqual(status, 401)

    def test_03_missing_invalid_and_revoked_api_keys_rejected(self) -> None:
        # Missing key
        status, _, _ = self._request("GET", "/v1/usage")
        self.assertEqual(status, 401)

        # Invalid key
        status, _, _ = self._request("GET", "/v1/usage", headers={"X-API-Key": "anika_sec_invalid_key_1234567890abcdef"})
        self.assertEqual(status, 401)

        # Plaintext key is NOT stored in SQLite
        t = self._onboard_tenant("KeyCheck LLC", "ops@keycheck.example")
        raw_db_bytes = pathlib.Path(self.db_path).read_bytes()
        self.assertNotIn(t["api_key"].encode("utf-8"), raw_db_bytes)

        # Valid key succeeds
        status, _, _ = self._request("GET", "/v1/usage", headers={"X-API-Key": t["api_key"]})
        self.assertEqual(status, 200)

        # Revoke key and confirm immediate 401
        r_status, r_body, _ = self._request(
            "POST",
            f"/v1/admin/keys/{t['key_id']}/revoke",
            {},
            headers={"X-Admin-Key": self.admin_key},
        )
        self.assertEqual(r_status, 200)
        self.assertTrue(r_body["revoked"])

        status, _, _ = self._request("GET", "/v1/usage", headers={"X-API-Key": t["api_key"]})
        self.assertEqual(status, 401)

    def test_04_all_five_endpoints_and_usage_billing_ledger(self) -> None:
        t = self._onboard_tenant("BaseBuilder Labs", "dev@basebuilder.example", plan="growth", rpm=100)
        auth = {"X-API-Key": t["api_key"]}

        # 1. Smart contract (25 cents)
        s1, b1, _ = self._request(
            "POST",
            "/v1/assessments/smart-contract",
            {
                "contract_name": "UnsafeVault",
                "solidity_source": "pragma solidity ^0.8.24; contract UnsafeVault { function withdraw() external { payable(msg.sender).call{value: 1 ether}(\"\"); } }",
            },
            headers=auth,
        )
        self.assertEqual(s1, 201)
        self.assertEqual(b1["unit_cost_cents"], 25)
        self.assertGreaterEqual(b1["critical_count"], 1)

        # 2. NFT contract (35 cents)
        s2, b2, _ = self._request(
            "POST",
            "/v1/assessments/nft-contract",
            {
                "contract_name": "OpenMint721",
                "standard": "ERC-721",
                "solidity_source": "pragma solidity 0.8.24; contract OpenMint721 { uint256 royaltyBps = 4000; function mint(address to) external {} }",
            },
            headers=auth,
        )
        self.assertEqual(s2, 201)
        self.assertEqual(b2["unit_cost_cents"], 35)
        self.assertFalse(b2["passed_production_gate"])
        self.assertEqual(len(b2["dimensions"]), 7)

        # 3. Dependencies (15 cents)
        s3, b3, _ = self._request(
            "POST",
            "/v1/assessments/dependencies",
            {
                "project_name": "anika-client",
                "dependencies": [
                    {"ecosystem": "Maven", "name": "com.squareup.okhttp3:okhttp", "version": "4.10.0"},
                    {"ecosystem": "Maven", "name": "com.example:sdk", "version": "1.2.+"},
                    {"ecosystem": "Maven", "name": "org.apache.logging.log4j:log4j-core", "version": "2.14.1"},
                ],
            },
            headers=auth,
        )
        self.assertEqual(s3, 201)
        self.assertEqual(b3["unit_cost_cents"], 15)
        self.assertEqual(b3["critical_count"], 1)
        self.assertEqual(b3["high_count"], 1)

        # 4. API security check (30 cents)
        s4, b4, _ = self._request(
            "POST",
            "/v1/assessments/api-security",
            {
                "target_name": "PublicGateway",
                "url": "http://api.basebuilder.example/v1",
                "cors_header": "*",
                "auth_scheme": "bearer",
                "sample_body": "ok",
            },
            headers=auth,
        )
        self.assertEqual(s4, 201)
        self.assertEqual(b4["unit_cost_cents"], 30)
        self.assertGreaterEqual(b4["critical_count"], 1)
        self.assertGreaterEqual(b4["high_count"], 1)

        # 5. Continuous monitoring registration (10 cents)
        s5, b5, _ = self._request(
            "POST",
            "/v1/monitors",
            {
                "target_type": "base_contract",
                "target_name": "AnikaIPCatalog",
                "identifier": "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
                "interval_minutes": 15,
            },
            headers=auth,
        )
        self.assertEqual(s5, 201)
        self.assertEqual(b5["unit_cost_cents"], 10)

        # Total expected = 25 + 35 + 15 + 30 + 10 = 115 cents across 5 billable calls
        su, usage, _ = self._request("GET", "/v1/usage", headers=auth)
        self.assertEqual(su, 200)
        self.assertEqual(usage["tenant_id"], t["tenant_id"])
        self.assertEqual(usage["total_requests"], 5)
        self.assertEqual(usage["total_billable_cents"], 115)

        si, invoice, _ = self._request("GET", "/v1/billing/invoice", headers=auth)
        self.assertEqual(si, 200)
        self.assertEqual(invoice["request_count"], 5)
        self.assertEqual(invoice["total_cents"], 115)
        self.assertEqual(invoice["status"], "UNPAID_STATEMENT")

    def test_05_strict_cross_tenant_isolation(self) -> None:
        tenant_a = self._onboard_tenant("Tenant Alpha", "a@alpha.example")
        tenant_b = self._onboard_tenant("Tenant Beta", "b@beta.example")
        auth_a = {"X-API-Key": tenant_a["api_key"]}
        auth_b = {"X-API-Key": tenant_b["api_key"]}

        # Tenant A creates an assessment and a monitor
        sa, job_a, _ = self._request(
            "POST",
            "/v1/assessments/smart-contract",
            {"contract_name": "AlphaSecret", "solidity_source": "pragma solidity 0.8.24; contract AlphaSecret {}"},
            headers=auth_a,
        )
        self.assertEqual(sa, 201)
        sm, _, _ = self._request(
            "POST",
            "/v1/monitors",
            {
                "target_type": "https_api",
                "target_name": "AlphaAPI",
                "identifier": "https://api.alpha.example/status",
                "interval_minutes": 30,
            },
            headers=auth_a,
        )
        self.assertEqual(sm, 201)

        # Tenant B cannot read Tenant A's job by ID (must be 404)
        sb, _, _ = self._request("GET", f"/v1/assessments/{job_a['job_id']}", headers=auth_b)
        self.assertEqual(sb, 404)

        # Tenant B lists return 0 items & 0 cents
        sl, list_b, _ = self._request("GET", "/v1/assessments", headers=auth_b)
        self.assertEqual(sl, 200)
        self.assertEqual(list_b["count"], 0)

        sml, mon_b, _ = self._request("GET", "/v1/monitors", headers=auth_b)
        self.assertEqual(sml, 200)
        self.assertEqual(mon_b["count"], 0)

        su, usage_b, _ = self._request("GET", "/v1/usage", headers=auth_b)
        self.assertEqual(su, 200)
        self.assertEqual(usage_b["total_requests"], 0)
        self.assertEqual(usage_b["total_billable_cents"], 0)

    def test_06_sliding_window_rate_limit_enforces_429(self) -> None:
        t = self._onboard_tenant("TightQuota Inc", "q@quota.example", rpm=3)
        auth = {"X-API-Key": t["api_key"]}
        for _ in range(3):
            st, _, _ = self._request("GET", "/v1/usage", headers=auth)
            self.assertEqual(st, 200)
        st4, body4, hdrs4 = self._request("GET", "/v1/usage", headers=auth)
        self.assertEqual(st4, 429)
        self.assertIn("retry-after", hdrs4)
        self.assertGreaterEqual(body4["retry_after_seconds"], 1)

    def test_07_blocks_private_loopback_and_metadata_targets(self) -> None:
        t = self._onboard_tenant("HostCheck Corp", "h@hostcheck.example")
        auth = {"X-API-Key": t["api_key"]}
        blocked_urls = [
            "https://localhost/admin",
            "https://127.0.0.1:8080/internal",
            "http://169.254.169.254/latest/meta-data/",
            "https://10.0.0.5/secret",
            "https://192.168.1.1/router",
            "https://metadata.google.internal/computeMetadata/v1/",
        ]
        for bad_url in blocked_urls:
            st, _, _ = self._request(
                "POST",
                "/v1/assessments/api-security",
                {"target_name": "Blocked", "url": bad_url},
                headers=auth,
            )
            self.assertEqual(st, 400, f"Expected 400 for blocked URL {bad_url}")

            stm, _, _ = self._request(
                "POST",
                "/v1/monitors",
                {"target_type": "https_api", "target_name": "BlockedMon", "identifier": bad_url, "interval_minutes": 15},
                headers=auth,
            )
            self.assertEqual(stm, 400, f"Expected 400 for blocked monitor URL {bad_url}")


if __name__ == "__main__":
    unittest.main(verbosity=2)
