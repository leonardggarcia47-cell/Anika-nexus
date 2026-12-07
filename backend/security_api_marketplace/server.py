#!/usr/bin/env python3
"""ANIKA Nexus Security API Marketplace — Standalone Authenticated Backend.

Uses Python 3 standard library only (http.server, sqlite3, hashlib.scrypt, hmac, secrets)
so it runs cleanly behind any TLS reverse proxy and can be executed/tested directly with
zero external pip dependencies.

Security guarantees:
- Admin onboarding requires ANIKA_MARKETPLACE_ADMIN_KEY from environment (returns 503 if unset).
- Tenant API keys are salted and hashed with scrypt; plaintext keys are returned ONLY ONCE.
- Constant-time signature/digest checks via hmac.compare_digest.
- 100% parameterized SQLite queries (?) with strict tenant_id isolation (404 on cross-tenant access).
- Per-tenant sliding-window rate limiter returning HTTP 429 + Retry-After header.
- Request body hard cap (256 KiB).
- Private, loopback, link-local, and cloud metadata hosts are blocked on target URL inputs.
- No wildcard CORS headers on authenticated endpoints; no simulated payment capture.
"""

from __future__ import annotations

import collections
import datetime
import hashlib
import hmac
import ipaddress
import json
import os
import pathlib
import re
import secrets
import sqlite3
import threading
import time
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any, Callable

MAX_BODY_BYTES = 262_144  # 256 KiB
SCRYPT_N = 16_384
SCRYPT_R = 8
SCRYPT_P = 1
SCRYPT_DKLEN = 32

UNIT_PRICING_CENTS: dict[str, int] = {
    "smart_contract": 25,
    "nft_contract": 35,
    "dependencies": 15,
    "api_security": 30,
    "monitor_register": 10,
}

PLAN_DEFAULT_RPM: dict[str, int] = {
    "starter": 30,
    "growth": 120,
    "enterprise": 600,
}

PERIOD_RE = re.compile(r"^\d{4}-(0[1-9]|1[0-2])$")
ID_RE = re.compile(r"^[a-zA-Z0-9_\-]{6,64}$")
EVM_ADDR_RE = re.compile(r"^0x[0-9a-fA-F]{40}$")
EMAIL_RE = re.compile(r"^[^@\s]{1,64}@[^@\s]{1,128}\.[^@\s]{2,32}$")

BLOCKED_HOSTNAMES = {
    "localhost",
    "localhost.localdomain",
    "metadata.google.internal",
    "metadata",
    "instance-data",
}

SECRET_LEAK_PATTERNS = [
    ("EXPOSED_GOOGLE_KEY", re.compile(r"AIza[0-9A-Za-z\-_]{35}")),
    ("EXPOSED_PRIVATE_KEY_PEM", re.compile(r"-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----")),
    ("EXPOSED_BEARER_TOKEN", re.compile(r"(?i)authorization\s*:\s*bearer\s+[A-Za-z0-9._\-]{20,}")),
    ("EXPOSED_HEX_PRIVATE_KEY", re.compile(r"(?i)(?:private[_-]?key|mnemonic|seed[_-]?phrase)\s*[:=]\s*['\"]?[0-9a-fA-Fx ]{24,}")),
]

# Known risky/legacy coordinates flagged deterministically alongside unpinned checks.
KNOWN_ADVISORY_COORDS: dict[str, tuple[str, str, str]] = {
    "com.squareup.okhttp3:okhttp": ("4.9.2", "MEDIUM", "Upgrade OkHttp to 4.10.0+ to avoid legacy HTTP/2 & header parsing issues."),
    "log4j:log4j": ("2.17.0", "CRITICAL", "Legacy Log4j series carries critical remote code execution advisories."),
    "org.apache.logging.log4j:log4j-core": ("2.17.1", "CRITICAL", "Ensure log4j-core is >= 2.17.1 (CVE-2021-44228/45046)."),
    "com.fasterxml.jackson.core:jackson-databind": ("2.13.4", "HIGH", "Ensure jackson-databind >= 2.13.4.2 for deserialization hardening."),
}


def utc_now_iso() -> str:
    return datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0).isoformat()


def current_period_ym() -> str:
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m")


def sha256_hex(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def hash_api_key(plaintext_key: str, salt: bytes) -> str:
    digest = hashlib.scrypt(
        plaintext_key.encode("utf-8"),
        salt=salt,
        n=SCRYPT_N,
        r=SCRYPT_R,
        p=SCRYPT_P,
        dklen=SCRYPT_DKLEN,
    )
    return digest.hex()


def mint_api_key() -> tuple[str, str, str, str]:
    """Return (plaintext_key, key_prefix, salt_hex, scrypt_hash_hex)."""
    raw_secret = secrets.token_urlsafe(32)
    plaintext = f"anika_sec_{raw_secret}"
    prefix = plaintext[:18]
    salt = secrets.token_bytes(16)
    digest_hex = hash_api_key(plaintext, salt)
    return plaintext, prefix, salt.hex(), digest_hex


def validate_public_url(raw_url: str, require_https: bool = True) -> tuple[bool, str]:
    clean = (raw_url or "").strip()
    if not clean or len(clean) > 512:
        return False, "URL is empty or exceeds 512 characters."
    parsed = urllib.parse.urlparse(clean)
    scheme = parsed.scheme.lower()
    if require_https and scheme != "https":
        return False, "Only HTTPS target URLs are permitted."
    if scheme not in ("https", "http"):
        return False, "Unsupported URL scheme."
    host = (parsed.hostname or "").strip().lower().rstrip(".")
    if not host:
        return False, "URL host is missing."
    if host in BLOCKED_HOSTNAMES or host.endswith(".local") or host.endswith(".internal"):
        return False, "Loopback, local, and cloud metadata hosts are blocked."
    try:
        ip_obj = ipaddress.ip_address(host)
        if (
            ip_obj.is_private
            or ip_obj.is_loopback
            or ip_obj.is_link_local
            or ip_obj.is_multicast
            or ip_obj.is_reserved
            or ip_obj.is_unspecified
        ):
            return False, "Private, loopback, link-local, or reserved IP targets are blocked."
    except ValueError:
        if "." not in host:
            return False, "Host must be a valid public domain name."
    return True, clean


def analyze_solidity_contract(contract_name: str, source: str) -> list[dict[str, str]]:
    """Deterministic static Solidity security rules (SOL-001..SOL-012)."""
    findings: list[dict[str, str]] = []
    rules: list[tuple[str, str, str, str, bool]] = [
        ("SOL-001", "HIGH", "Uses tx.origin for authorization", r"\btx\.origin\b", True),
        ("SOL-002", "CRITICAL", "Uses deprecated selfdestruct opcode", r"\bselfdestruct\s*\(", True),
        ("SOL-003", "CRITICAL", "Unrestricted delegatecall invocation", r"\.delegatecall\s*\(", True),
        ("SOL-004", "HIGH", "Low-level external call value without ReentrancyGuard", r"\.call\s*\{[^}]*value\s*:", True),
        ("SOL-005", "MEDIUM", "Floating pragma caret version", r"pragma\s+solidity\s+\^", True),
        ("SOL-006", "MEDIUM", "Weak randomness relying on block.timestamp/prevrandao", r"\b(block\.timestamp|block\.difficulty|block\.prevrandao)\b.*%", True),
        ("SOL-007", "HIGH", "Missing zero-address check on ownership/admin setter", r"function\s+transferOwnership\s*\(", False),
        ("SOL-008", "MEDIUM", "Inline assembly block requires manual verification", r"\bassembly\s*\{", True),
        ("SOL-009", "HIGH", "Unchecked ERC-20 transfer return value", r"\.transfer\s*\(", False),
        ("SOL-010", "MEDIUM", "Unbounded loop over dynamic storage array", r"for\s*\([^;]*;[^;]*\.length\s*;", True),
        ("SOL-011", "CRITICAL", "Unprotected external mint function", r"function\s+mint\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyMinter))", True),
        ("SOL-012", "CRITICAL", "Unprotected external withdraw/sweep function", r"function\s+(?:withdraw|sweep|drain)\w*\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyTreasury))", True),
    ]
    for rule_id, severity, title, pattern, direct in rules:
        if rule_id == "SOL-004":
            if re.search(pattern, source) and "nonReentrant" not in source and "ReentrancyGuard" not in source:
                findings.append({"rule_id": rule_id, "severity": severity, "title": title, "contract": contract_name})
        elif rule_id == "SOL-007":
            if re.search(pattern, source) and "address(0)" not in source:
                findings.append({"rule_id": rule_id, "severity": severity, "title": title, "contract": contract_name})
        elif rule_id == "SOL-009":
            if re.search(r"\bIERC20\b", source) and re.search(pattern, source) and "safeTransfer" not in source and "require(" not in source:
                findings.append({"rule_id": rule_id, "severity": severity, "title": title, "contract": contract_name})
        elif direct and re.search(pattern, source, flags=re.DOTALL):
            findings.append({"rule_id": rule_id, "severity": severity, "title": title, "contract": contract_name})
    return findings


def analyze_nft_contract(contract_name: str, standard: str, source: str) -> tuple[list[dict[str, str]], list[dict[str, Any]]]:
    """7-dimension ERC-20/721/1155 token & NFT security audit."""
    findings = analyze_solidity_contract(contract_name, source)
    std = (standard or "ERC-721").upper()
    dimensions: list[dict[str, Any]] = []

    def add_dim(name: str, passed: bool, severity: str, detail: str) -> None:
        dimensions.append({"dimension": name, "passed": passed, "detail": detail})
        if not passed:
            findings.append({"rule_id": f"NFT-{len(dimensions):02d}", "severity": severity, "title": f"{name}: {detail}", "contract": contract_name})

    # 1. Standard Compliance
    std_ok = (
        ("ERC721" in source or "ownerOf" in source) if "721" in std else
        ("ERC1155" in source or "balanceOfBatch" in source) if "1155" in std else
        ("ERC20" in source or "totalSupply" in source)
    )
    add_dim("Standard Compliance", std_ok, "MEDIUM", f"Expected {std} interface signatures." if not std_ok else f"{std} interface markers detected.")

    # 2. Minting Permissions
    unprotected_mint = bool(re.search(r"function\s+(?:safe)?[Mm]int\w*\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyMinter|require\s*\(\s*msg\.sender))", source, flags=re.DOTALL))
    add_dim("Minting Permissions", not unprotected_mint, "CRITICAL", "Public/external mint lacks access modifier." if unprotected_mint else "Minting access controlled.")

    # 3. Royalty Distribution (EIP-2981)
    excessive_royalty = False
    for m in re.finditer(r"(?:royalty|feeNumerator|royaltyBps)\w*\s*=\s*(\d+)", source, flags=re.IGNORECASE):
        val = int(m.group(1))
        if val > 2500:
            excessive_royalty = True
    add_dim("Royalty Distribution", not excessive_royalty, "HIGH", "Royalty basis points exceed 25% (2500 bps)." if excessive_royalty else "No excessive royalty (>2500 bps) detected.")

    # 4. Marketplace Approvals
    forced_approval = bool(re.search(r"setApprovalForAll\s*\([^)]*true\s*\)", source) and "isApprovedForAll" in source and "msg.sender" not in source)
    add_dim("Marketplace Approvals", not forced_approval, "HIGH", "Unscoped operator approval detected." if forced_approval else "Approval flows look scoped.")

    # 5. Token Ownership & Transfer Safety
    unprotected_ownership = bool(re.search(r"function\s+transferOwnership\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole))", source, flags=re.DOTALL))
    add_dim("Token Ownership Controls", not unprotected_ownership, "CRITICAL", "transferOwnership lacks onlyOwner/onlyRole." if unprotected_ownership else "Ownership transfer guarded.")

    # 6. Upgrade Permissions
    unprotected_init = bool(re.search(r"function\s+initialize\s*\([^)]*\)\s*(?:external|public)(?![^{]*\binitializer\b)", source, flags=re.DOTALL))
    unprotected_upgrade = bool(re.search(r"function\s+_authorizeUpgrade\s*\([^)]*\)[^{]*(?![^{]*(?:onlyOwner|onlyRole))", source, flags=re.DOTALL))
    add_dim("Upgrade Permissions", not (unprotected_init or unprotected_upgrade), "CRITICAL", "Upgrade/initializer function missing guard." if (unprotected_init or unprotected_upgrade) else "Upgrade guards intact or non-upgradeable.")

    # 7. Treasury Access Controls
    unguarded_treasury = bool(re.search(r"function\s+(?:withdraw|release|claimTreasury|sweep)\w*\s*\([^)]*\)\s*(?:external|public)(?![^{]*(?:onlyOwner|onlyRole|onlyTreasury|nonReentrant))", source, flags=re.DOTALL))
    add_dim("Treasury Access Controls", not unguarded_treasury, "CRITICAL", "Treasury withdrawal lacks access modifier." if unguarded_treasury else "Treasury access guarded.")

    return findings, dimensions


def _version_lt(current: str, minimum: str) -> bool:
    def parts(v: str) -> list[int]:
        nums = re.findall(r"\d+", v)
        return [int(x) for x in nums[:4]] + [0] * max(0, 4 - len(nums))
    return parts(current) < parts(minimum)


def analyze_dependencies(deps: list[dict[str, Any]]) -> list[dict[str, str]]:
    findings: list[dict[str, str]] = []
    for item in deps[:200]:
        name = str(item.get("name") or "").strip()
        version = str(item.get("version") or "").strip()
        ecosystem = str(item.get("ecosystem") or "Maven").strip()
        if not name:
            continue
        if not version or "+" in version or "*" in version or version.lower() in ("latest", "release") or "snapshot" in version.lower():
            findings.append({
                "rule_id": "DEP-PIN-001",
                "severity": "HIGH",
                "title": f"Unpinned dependency version: {ecosystem}:{name}:{version or '<missing>'}",
                "recommendation": "Pin exact immutable release versions in version catalog / lockfile.",
            })
        elif name in KNOWN_ADVISORY_COORDS:
            min_ver, sev, msg = KNOWN_ADVISORY_COORDS[name]
            if _version_lt(version, min_ver):
                findings.append({
                    "rule_id": "DEP-ADV-001",
                    "severity": sev,
                    "title": f"{name}:{version} below hardened floor {min_ver}",
                    "recommendation": msg,
                })
    return findings


def analyze_api_security(payload: dict[str, Any]) -> tuple[bool, str, list[dict[str, str]]]:
    url = str(payload.get("url") or "").strip()
    ok, err_or_url = validate_public_url(url, require_https=False)
    if not ok:
        return False, err_or_url, []

    findings: list[dict[str, str]] = []
    if err_or_url.lower().startswith("http://"):
        findings.append({
            "rule_id": "API-TLS-001",
            "severity": "CRITICAL",
            "title": "Plaintext HTTP endpoint lacks TLS transport encryption.",
        })
    cors = str(payload.get("cors_header") or "").strip()
    auth_scheme = str(payload.get("auth_scheme") or "").strip().lower()
    if cors == "*" and auth_scheme not in ("", "none", "public"):
        findings.append({
            "rule_id": "API-CORS-001",
            "severity": "HIGH",
            "title": "Wildcard Access-Control-Allow-Origin (*) paired with authenticated endpoint.",
        })
    if auth_scheme in ("", "none", "query_param"):
        findings.append({
            "rule_id": "API-AUTH-001",
            "severity": "HIGH" if auth_scheme == "query_param" else "MEDIUM",
            "title": "API key in query parameter leaks via logs/referrers." if auth_scheme == "query_param" else "No authentication header declared for API assessment.",
        })
    sample_body = str(payload.get("sample_body") or "")
    for rule_id, regex in SECRET_LEAK_PATTERNS:
        if regex.search(sample_body):
            findings.append({
                "rule_id": rule_id,
                "severity": "CRITICAL",
                "title": f"Potential credential/secret exposure detected ({rule_id}).",
            })
    return True, err_or_url, findings


def count_severities(findings: list[dict[str, Any]]) -> tuple[int, int, int]:
    crit = sum(1 for f in findings if str(f.get("severity", "")).upper() == "CRITICAL")
    high = sum(1 for f in findings if str(f.get("severity", "")).upper() == "HIGH")
    med = sum(1 for f in findings if str(f.get("severity", "")).upper() == "MEDIUM")
    return crit, high, med


class SlidingWindowRateLimiter:
    """Thread-safe per-tenant 60-second sliding-window rate limiter."""

    def __init__(self, clock: Callable[[], float] = time.monotonic) -> None:
        self._lock = threading.Lock()
        self._clock = clock
        self._buckets: dict[str, collections.deque[float]] = collections.defaultdict(collections.deque)

    def check_and_consume(self, tenant_id: str, limit_per_minute: int) -> tuple[bool, int, int]:
        """Return (allowed, remaining, retry_after_seconds)."""
        now = self._clock()
        cutoff = now - 60.0
        with self._lock:
            dq = self._buckets[tenant_id]
            while dq and dq[0] <= cutoff:
                dq.popleft()
            if len(dq) >= limit_per_minute:
                oldest = dq[0]
                retry_after = max(1, int(60.0 - (now - oldest)) + 1)
                return False, 0, retry_after
            dq.append(now)
            return True, max(0, limit_per_minute - len(dq)), 0

    def remaining(self, tenant_id: str, limit_per_minute: int) -> int:
        now = self._clock()
        cutoff = now - 60.0
        with self._lock:
            dq = self._buckets[tenant_id]
            while dq and dq[0] <= cutoff:
                dq.popleft()
            return max(0, limit_per_minute - len(dq))


class MarketplaceStore:
    """Thread-safe SQLite repository with 100% parameterized queries."""

    def __init__(self, db_path: str, schema_path: str | None = None) -> None:
        self.db_path = db_path
        self._lock = threading.Lock()
        default_schema = pathlib.Path(__file__).resolve().parent / "schema.sql"
        self.schema_path = pathlib.Path(schema_path) if schema_path else default_schema
        self._init_db()

    def _connect(self) -> sqlite3.Connection:
        conn = sqlite3.connect(self.db_path, timeout=15.0)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON;")
        return conn

    def _init_db(self) -> None:
        sql = self.schema_path.read_text(encoding="utf-8")
        with self._lock, self._connect() as conn:
            conn.executescript(sql)

    def create_tenant(
        self,
        organization_name: str,
        contact_email: str,
        plan_tier: str = "starter",
        rate_limit_per_minute: int | None = None,
    ) -> dict[str, Any]:
        tier = plan_tier.lower().strip()
        if tier not in PLAN_DEFAULT_RPM:
            raise ValueError("plan_tier must be starter, growth, or enterprise.")
        if not organization_name.strip() or len(organization_name.strip()) > 120:
            raise ValueError("organization_name is required (1..120 chars).")
        if not EMAIL_RE.match(contact_email.strip()):
            raise ValueError("Valid contact_email is required.")
        rpm = PLAN_DEFAULT_RPM[tier] if rate_limit_per_minute is None else int(rate_limit_per_minute)
        if not (1 <= rpm <= 10_000):
            raise ValueError("rate_limit_per_minute must be between 1 and 10000.")

        tenant_id = f"ten_{secrets.token_hex(8)}"
        key_id = f"key_{secrets.token_hex(8)}"
        plaintext_key, prefix, salt_hex, hash_hex = mint_api_key()
        now = utc_now_iso()

        with self._lock, self._connect() as conn:
            conn.execute(
                """
                INSERT INTO tenants (tenant_id, organization_name, contact_email, plan_tier, rate_limit_per_minute, active, created_at)
                VALUES (?, ?, ?, ?, ?, 1, ?)
                """,
                (tenant_id, organization_name.strip(), contact_email.strip().lower(), tier, rpm, now),
            )
            conn.execute(
                """
                INSERT INTO api_keys (key_id, tenant_id, key_label, key_prefix, salt_hex, scrypt_hash_hex, revoked, created_at)
                VALUES (?, ?, ?, ?, ?, ?, 0, ?)
                """,
                (key_id, tenant_id, "initial-key", prefix, salt_hex, hash_hex, now),
            )
            conn.commit()

        return {
            "tenant_id": tenant_id,
            "organization_name": organization_name.strip(),
            "plan_tier": tier,
            "rate_limit_per_minute": rpm,
            "key_id": key_id,
            "key_prefix": prefix,
            "api_key": plaintext_key,
            "notice": "Store api_key securely now; plaintext cannot be retrieved again.",
            "created_at": now,
        }

    def issue_api_key(self, tenant_id: str, key_label: str = "rotated-key") -> dict[str, Any] | None:
        plaintext_key, prefix, salt_hex, hash_hex = mint_api_key()
        key_id = f"key_{secrets.token_hex(8)}"
        now = utc_now_iso()
        label = (key_label or "rotated-key").strip()[:64]
        with self._lock, self._connect() as conn:
            row = conn.execute(
                "SELECT tenant_id FROM tenants WHERE tenant_id = ? AND active = 1",
                (tenant_id,),
            ).fetchone()
            if row is None:
                return None
            conn.execute(
                """
                INSERT INTO api_keys (key_id, tenant_id, key_label, key_prefix, salt_hex, scrypt_hash_hex, revoked, created_at)
                VALUES (?, ?, ?, ?, ?, ?, 0, ?)
                """,
                (key_id, tenant_id, label, prefix, salt_hex, hash_hex, now),
            )
            conn.commit()
        return {
            "key_id": key_id,
            "tenant_id": tenant_id,
            "key_label": label,
            "key_prefix": prefix,
            "api_key": plaintext_key,
            "notice": "Store api_key securely now; plaintext cannot be retrieved again.",
            "created_at": now,
        }

    def revoke_api_key(self, key_id: str) -> bool:
        now = utc_now_iso()
        with self._lock, self._connect() as conn:
            cur = conn.execute(
                "UPDATE api_keys SET revoked = 1, revoked_at = ? WHERE key_id = ? AND revoked = 0",
                (now, key_id),
            )
            conn.commit()
            return cur.rowcount > 0

    def authenticate_api_key(self, raw_key: str) -> dict[str, Any] | None:
        clean = (raw_key or "").strip()
        if not clean.startswith("anika_sec_") or len(clean) < 28 or len(clean) > 128:
            return None
        prefix = clean[:18]
        with self._lock, self._connect() as conn:
            rows = conn.execute(
                """
                SELECT k.key_id, k.tenant_id, k.salt_hex, k.scrypt_hash_hex, k.scopes,
                       t.plan_tier, t.rate_limit_per_minute, t.organization_name
                FROM api_keys k
                JOIN tenants t ON t.tenant_id = k.tenant_id
                WHERE k.key_prefix = ? AND k.revoked = 0 AND t.active = 1
                """,
                (prefix,),
            ).fetchall()
        for row in rows:
            salt = bytes.fromhex(row["salt_hex"])
            computed = hash_api_key(clean, salt)
            if hmac.compare_digest(computed, row["scrypt_hash_hex"]):
                return {
                    "key_id": row["key_id"],
                    "tenant_id": row["tenant_id"],
                    "plan_tier": row["plan_tier"],
                    "rate_limit_per_minute": int(row["rate_limit_per_minute"]),
                    "organization_name": row["organization_name"],
                    "scopes": set(str(row["scopes"]).split(",")),
                }
        return None

    def record_assessment(
        self,
        tenant_id: str,
        key_id: str,
        endpoint: str,
        assessment_type: str,
        target_name: str,
        findings: list[dict[str, Any]],
        summary: str,
        source_sha256: str,
        unit_cost_cents: int,
    ) -> dict[str, Any]:
        job_id = f"job_{secrets.token_hex(8)}"
        event_id = f"evt_{secrets.token_hex(8)}"
        now = utc_now_iso()
        period = current_period_ym()
        crit, high, med = count_severities(findings)
        findings_json = json.dumps(findings, separators=(",", ":"))
        with self._lock, self._connect() as conn:
            conn.execute(
                """
                INSERT INTO assessment_jobs (
                    job_id, tenant_id, assessment_type, target_name, status,
                    critical_count, high_count, medium_count, findings_json,
                    summary, source_sha256, unit_cost_cents, created_at
                ) VALUES (?, ?, ?, ?, 'completed', ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    job_id,
                    tenant_id,
                    assessment_type,
                    target_name[:120],
                    crit,
                    high,
                    med,
                    findings_json,
                    summary[:500],
                    source_sha256,
                    unit_cost_cents,
                    now,
                ),
            )
            conn.execute(
                """
                INSERT INTO usage_events (event_id, tenant_id, key_id, endpoint, http_status, unit_cost_cents, period_ym, created_at)
                VALUES (?, ?, ?, ?, 201, ?, ?, ?)
                """,
                (event_id, tenant_id, key_id, endpoint, unit_cost_cents, period, now),
            )
            conn.commit()
        return {
            "job_id": job_id,
            "assessment_type": assessment_type,
            "target_name": target_name[:120],
            "status": "completed",
            "critical_count": crit,
            "high_count": high,
            "medium_count": med,
            "findings": findings,
            "summary": summary[:500],
            "source_sha256": source_sha256,
            "unit_cost_cents": unit_cost_cents,
            "disclaimer": "Automated static security check only — not a formal audit or manual penetration test.",
            "created_at": now,
        }

    def list_assessments(self, tenant_id: str, limit: int = 50) -> list[dict[str, Any]]:
        safe_limit = max(1, min(limit, 100))
        with self._lock, self._connect() as conn:
            rows = conn.execute(
                """
                SELECT job_id, assessment_type, target_name, status,
                       critical_count, high_count, medium_count,
                       summary, source_sha256, unit_cost_cents, created_at
                FROM assessment_jobs
                WHERE tenant_id = ?
                ORDER BY created_at DESC
                LIMIT ?
                """,
                (tenant_id, safe_limit),
            ).fetchall()
        return [dict(r) for r in rows]

    def get_assessment(self, tenant_id: str, job_id: str) -> dict[str, Any] | None:
        with self._lock, self._connect() as conn:
            row = conn.execute(
                """
                SELECT job_id, assessment_type, target_name, status,
                       critical_count, high_count, medium_count,
                       findings_json, summary, source_sha256, unit_cost_cents, created_at
                FROM assessment_jobs
                WHERE tenant_id = ? AND job_id = ?
                """,
                (tenant_id, job_id),
            ).fetchone()
        if row is None:
            return None
        out = dict(row)
        out["findings"] = json.loads(out.pop("findings_json"))
        return out

    def register_monitor(
        self,
        tenant_id: str,
        key_id: str,
        target_type: str,
        target_name: str,
        identifier: str,
        interval_minutes: int,
    ) -> dict[str, Any]:
        allowed_types = {"base_contract", "nft_collection", "https_api", "dependency_manifest"}
        if target_type not in allowed_types:
            raise ValueError(f"target_type must be one of {sorted(allowed_types)}.")
        clean_name = target_name.strip()[:120]
        clean_id = identifier.strip()[:512]
        if not clean_name or not clean_id:
            raise ValueError("target_name and identifier are required.")
        if target_type == "https_api":
            ok, msg = validate_public_url(clean_id, require_https=True)
            if not ok:
                raise ValueError(msg)
        elif target_type in ("base_contract", "nft_collection"):
            if not EVM_ADDR_RE.match(clean_id):
                raise ValueError("Base contract identifier must be a valid 0x 40-hex address.")
        interval = int(interval_minutes)
        if not (5 <= interval <= 10_080):
            raise ValueError("interval_minutes must be between 5 and 10080.")

        monitor_id = f"mon_{secrets.token_hex(8)}"
        event_id = f"evt_{secrets.token_hex(8)}"
        cost = UNIT_PRICING_CENTS["monitor_register"]
        now = utc_now_iso()
        period = current_period_ym()
        with self._lock, self._connect() as conn:
            conn.execute(
                """
                INSERT INTO monitored_targets (
                    monitor_id, tenant_id, target_type, target_name, identifier,
                    interval_minutes, active, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, 1, ?)
                """,
                (monitor_id, tenant_id, target_type, clean_name, clean_id, interval, now),
            )
            conn.execute(
                """
                INSERT INTO usage_events (event_id, tenant_id, key_id, endpoint, http_status, unit_cost_cents, period_ym, created_at)
                VALUES (?, ?, ?, '/v1/monitors', 201, ?, ?, ?)
                """,
                (event_id, tenant_id, key_id, cost, period, now),
            )
            conn.commit()
        return {
            "monitor_id": monitor_id,
            "target_type": target_type,
            "target_name": clean_name,
            "identifier": clean_id,
            "interval_minutes": interval,
            "unit_cost_cents": cost,
            "active": True,
            "created_at": now,
        }

    def list_monitors(self, tenant_id: str) -> list[dict[str, Any]]:
        with self._lock, self._connect() as conn:
            rows = conn.execute(
                """
                SELECT monitor_id, target_type, target_name, identifier,
                       interval_minutes, active, created_at, last_checked_at
                FROM monitored_targets
                WHERE tenant_id = ?
                ORDER BY created_at DESC
                """,
                (tenant_id,),
            ).fetchall()
        out = []
        for r in rows:
            d = dict(r)
            d["active"] = bool(d["active"])
            out.append(d)
        return out

    def get_usage(self, tenant_id: str, plan_tier: str, rpm: int, window_remaining: int) -> dict[str, Any]:
        with self._lock, self._connect() as conn:
            totals = conn.execute(
                """
                SELECT COUNT(*) AS req_count, COALESCE(SUM(unit_cost_cents), 0) AS cents
                FROM usage_events
                WHERE tenant_id = ?
                """,
                (tenant_id,),
            ).fetchone()
            rows = conn.execute(
                """
                SELECT endpoint, COUNT(*) AS calls, COALESCE(SUM(unit_cost_cents), 0) AS cents
                FROM usage_events
                WHERE tenant_id = ?
                GROUP BY endpoint
                ORDER BY endpoint ASC
                """,
                (tenant_id,),
            ).fetchall()
        return {
            "tenant_id": tenant_id,
            "plan_tier": plan_tier,
            "total_requests": int(totals["req_count"]),
            "total_billable_cents": int(totals["cents"]),
            "rate_limit_per_minute": rpm,
            "window_remaining": window_remaining,
            "breakdown_by_endpoint": [dict(r) for r in rows],
            "pricing_cents": UNIT_PRICING_CENTS,
        }

    def get_or_refresh_invoice(self, tenant_id: str, period_ym: str) -> dict[str, Any]:
        if not PERIOD_RE.match(period_ym):
            raise ValueError("period must match YYYY-MM.")
        now = utc_now_iso()
        with self._lock, self._connect() as conn:
            agg = conn.execute(
                """
                SELECT COUNT(*) AS req_count, COALESCE(SUM(unit_cost_cents), 0) AS cents
                FROM usage_events
                WHERE tenant_id = ? AND period_ym = ?
                """,
                (tenant_id, period_ym),
            ).fetchone()
            req_count = int(agg["req_count"])
            total_cents = int(agg["cents"])
            existing = conn.execute(
                "SELECT invoice_id FROM billing_invoices WHERE tenant_id = ? AND period_ym = ?",
                (tenant_id, period_ym),
            ).fetchone()
            invoice_id = existing["invoice_id"] if existing else f"inv_{secrets.token_hex(8)}"
            conn.execute(
                """
                INSERT INTO billing_invoices (invoice_id, tenant_id, period_ym, request_count, total_cents, currency, status, updated_at)
                VALUES (?, ?, ?, ?, ?, 'USD', 'UNPAID_STATEMENT', ?)
                ON CONFLICT(tenant_id, period_ym) DO UPDATE SET
                    request_count = excluded.request_count,
                    total_cents = excluded.total_cents,
                    updated_at = excluded.updated_at
                """,
                (invoice_id, tenant_id, period_ym, req_count, total_cents, now),
            )
            conn.commit()
            row = conn.execute(
                """
                SELECT invoice_id, tenant_id, period_ym, request_count, total_cents,
                       currency, status, payment_note, updated_at
                FROM billing_invoices
                WHERE tenant_id = ? AND period_ym = ?
                """,
                (tenant_id, period_ym),
            ).fetchone()
        return dict(row)


class MarketplaceHTTPServer(ThreadingHTTPServer):
    allow_reuse_address = True

    def __init__(
        self,
        server_address: tuple[str, int],
        store: MarketplaceStore,
        rate_limiter: SlidingWindowRateLimiter,
        admin_key_provider: Callable[[], str | None],
    ) -> None:
        self.store = store
        self.rate_limiter = rate_limiter
        self.admin_key_provider = admin_key_provider
        super().__init__(server_address, MarketplaceRequestHandler)


class MarketplaceRequestHandler(BaseHTTPRequestHandler):
    server: MarketplaceHTTPServer

    def log_message(self, format: str, *args: Any) -> None:  # noqa: A002
        # Never log headers/API keys; emit compact structured access log when enabled.
        if os.environ.get("ANIKA_MARKETPLACE_QUIET") == "1":
            return
        super().log_message(format, *args)

    def _send_json(self, status: int, body: dict[str, Any], extra_headers: dict[str, str] | None = None) -> None:
        raw = json.dumps(body, separators=(",", ":")).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Referrer-Policy", "no-referrer")
        if extra_headers:
            for k, v in extra_headers.items():
                self.send_header(k, v)
        self.end_headers()
        self.wfile.write(raw)

    def _read_json_body(self) -> tuple[dict[str, Any] | None, tuple[int, str] | None]:
        length_raw = self.headers.get("Content-Length", "0").strip()
        try:
            length = int(length_raw)
        except ValueError:
            return None, (400, "Invalid Content-Length header.")
        if length < 0 or length > MAX_BODY_BYTES:
            return None, (413, f"Request body exceeds limit of {MAX_BODY_BYTES} bytes.")
        if length == 0:
            return {}, None
        raw = self.rfile.read(length)
        try:
            parsed = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            return None, (400, "Malformed UTF-8 JSON body.")
        if not isinstance(parsed, dict):
            return None, (400, "JSON body must be an object.")
        return parsed, None

    def _require_admin(self) -> bool:
        expected = (self.server.admin_key_provider() or "").strip()
        if len(expected) < 16:
            self._send_json(503, {"error": "Admin onboarding unavailable: ANIKA_MARKETPLACE_ADMIN_KEY is not configured."})
            return False
        provided = (self.headers.get("X-Admin-Key") or "").strip()
        if not provided or not hmac.compare_digest(provided, expected):
            self._send_json(401, {"error": "Unauthorized admin request."})
            return False
        return True

    def _require_tenant(self, consume_rate_limit: bool = True) -> tuple[dict[str, Any] | None, int]:
        api_key = self.headers.get("X-API-Key") or ""
        principal = self.server.store.authenticate_api_key(api_key)
        if principal is None:
            self._send_json(401, {"error": "Missing, invalid, or revoked X-API-Key."})
            return None, 0
        rpm = principal["rate_limit_per_minute"]
        if consume_rate_limit:
            allowed, remaining, retry_after = self.server.rate_limiter.check_and_consume(principal["tenant_id"], rpm)
            if not allowed:
                self._send_json(
                    429,
                    {"error": "Per-tenant rate limit exceeded.", "retry_after_seconds": retry_after},
                    extra_headers={"Retry-After": str(retry_after), "X-RateLimit-Limit": str(rpm), "X-RateLimit-Remaining": "0"},
                )
                return None, 0
            return principal, remaining
        remaining = self.server.rate_limiter.remaining(principal["tenant_id"], rpm)
        return principal, remaining

    def do_GET(self) -> None:  # noqa: N802
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        query = urllib.parse.parse_qs(parsed.query)

        if path == "/v1/health":
            self._send_json(200, {"status": "ok", "service": "anika-security-marketplace", "version": "2.0.0"})
            return

        if path == "/v1/assessments":
            principal, rem = self._require_tenant(consume_rate_limit=True)
            if not principal:
                return
            try:
                limit = int((query.get("limit") or ["50"])[0])
            except ValueError:
                limit = 50
            items = self.server.store.list_assessments(principal["tenant_id"], limit=limit)
            self._send_json(200, {"assessments": items, "count": len(items)}, {"X-RateLimit-Remaining": str(rem)})
            return

        if path.startswith("/v1/assessments/"):
            job_id = path[len("/v1/assessments/"):]
            if not ID_RE.match(job_id):
                self._send_json(400, {"error": "Invalid job_id format."})
                return
            principal, rem = self._require_tenant(consume_rate_limit=True)
            if not principal:
                return
            item = self.server.store.get_assessment(principal["tenant_id"], job_id)
            if item is None:
                # Strict tenant isolation: always 404 whether nonexistent or owned by another tenant.
                self._send_json(404, {"error": "Assessment job not found."})
                return
            self._send_json(200, item, {"X-RateLimit-Remaining": str(rem)})
            return

        if path == "/v1/monitors":
            principal, rem = self._require_tenant(consume_rate_limit=True)
            if not principal:
                return
            items = self.server.store.list_monitors(principal["tenant_id"])
            self._send_json(200, {"monitors": items, "count": len(items)}, {"X-RateLimit-Remaining": str(rem)})
            return

        if path == "/v1/usage":
            principal, rem = self._require_tenant(consume_rate_limit=True)
            if not principal:
                return
            summary = self.server.store.get_usage(
                principal["tenant_id"],
                principal["plan_tier"],
                principal["rate_limit_per_minute"],
                rem,
            )
            self._send_json(200, summary, {"X-RateLimit-Remaining": str(rem)})
            return

        if path == "/v1/billing/invoice":
            principal, rem = self._require_tenant(consume_rate_limit=True)
            if not principal:
                return
            period = (query.get("period") or [current_period_ym()])[0]
            try:
                inv = self.server.store.get_or_refresh_invoice(principal["tenant_id"], period)
            except ValueError as exc:
                self._send_json(400, {"error": str(exc)})
                return
            self._send_json(200, inv, {"X-RateLimit-Remaining": str(rem)})
            return

        self._send_json(404, {"error": "Route not found."})

    def do_POST(self) -> None:  # noqa: N802
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        body, err = self._read_json_body()
        if err is not None:
            self._send_json(err[0], {"error": err[1]})
            return
        assert body is not None

        # Admin routes
        if path == "/v1/admin/tenants":
            if not self._require_admin():
                return
            try:
                created = self.server.store.create_tenant(
                    organization_name=str(body.get("organization_name") or ""),
                    contact_email=str(body.get("contact_email") or ""),
                    plan_tier=str(body.get("plan_tier") or "starter"),
                    rate_limit_per_minute=body.get("rate_limit_per_minute"),
                )
            except (ValueError, TypeError) as exc:
                self._send_json(400, {"error": str(exc)})
                return
            self._send_json(201, created)
            return

        m_issue = re.fullmatch(r"/v1/admin/tenants/([a-zA-Z0-9_\-]{6,64})/keys", path)
        if m_issue:
            if not self._require_admin():
                return
            created = self.server.store.issue_api_key(m_issue.group(1), str(body.get("key_label") or "rotated-key"))
            if created is None:
                self._send_json(404, {"error": "Tenant not found."})
                return
            self._send_json(201, created)
            return

        m_revoke = re.fullmatch(r"/v1/admin/keys/([a-zA-Z0-9_\-]{6,64})/revoke", path)
        if m_revoke:
            if not self._require_admin():
                return
            revoked = self.server.store.revoke_api_key(m_revoke.group(1))
            if not revoked:
                self._send_json(404, {"error": "Active key not found."})
                return
            self._send_json(200, {"key_id": m_revoke.group(1), "revoked": True})
            return

        # Authenticated tenant routes
        principal, rem = self._require_tenant(consume_rate_limit=True)
        if not principal:
            return
        headers = {"X-RateLimit-Remaining": str(rem)}

        if path == "/v1/assessments/smart-contract":
            name = str(body.get("contract_name") or "").strip() or "UnnamedContract"
            src = str(body.get("solidity_source") or "")
            if len(src.strip()) < 10:
                self._send_json(400, {"error": "solidity_source is required."})
                return
            findings = analyze_solidity_contract(name, src)
            crit, high, med = count_severities(findings)
            summary = f"Smart contract {name}: {crit} critical, {high} high, {med} medium findings (automated static scan)."
            res = self.server.store.record_assessment(
                tenant_id=principal["tenant_id"],
                key_id=principal["key_id"],
                endpoint=path,
                assessment_type="smart_contract",
                target_name=name,
                findings=findings,
                summary=summary,
                source_sha256=sha256_hex(src),
                unit_cost_cents=UNIT_PRICING_CENTS["smart_contract"],
            )
            self._send_json(201, res, headers)
            return

        if path == "/v1/assessments/nft-contract":
            name = str(body.get("contract_name") or "").strip() or "UnnamedNft"
            standard = str(body.get("standard") or "ERC-721").strip()
            src = str(body.get("solidity_source") or "")
            if len(src.strip()) < 10:
                self._send_json(400, {"error": "solidity_source is required."})
                return
            findings, dims = analyze_nft_contract(name, standard, src)
            crit, high, med = count_severities(findings)
            summary = f"NFT/Token {name} ({standard}): {crit} critical, {high} high, {med} medium across 7 dimensions."
            res = self.server.store.record_assessment(
                tenant_id=principal["tenant_id"],
                key_id=principal["key_id"],
                endpoint=path,
                assessment_type="nft_contract",
                target_name=name,
                findings=findings,
                summary=summary,
                source_sha256=sha256_hex(src),
                unit_cost_cents=UNIT_PRICING_CENTS["nft_contract"],
            )
            res["standard"] = standard
            res["dimensions"] = dims
            res["passed_production_gate"] = crit == 0
            self._send_json(201, res, headers)
            return

        if path == "/v1/assessments/dependencies":
            deps = body.get("dependencies")
            if not isinstance(deps, list) or not deps:
                self._send_json(400, {"error": "dependencies must be a non-empty list."})
                return
            clean_deps = [d for d in deps if isinstance(d, dict)]
            findings = analyze_dependencies(clean_deps)
            crit, high, med = count_severities(findings)
            summary = f"Scanned {len(clean_deps)} dependencies: {crit} critical, {high} high, {med} medium findings."
            res = self.server.store.record_assessment(
                tenant_id=principal["tenant_id"],
                key_id=principal["key_id"],
                endpoint=path,
                assessment_type="dependencies",
                target_name=str(body.get("project_name") or "dependency-manifest"),
                findings=findings,
                summary=summary,
                source_sha256=sha256_hex(json.dumps(clean_deps, sort_keys=True)),
                unit_cost_cents=UNIT_PRICING_CENTS["dependencies"],
            )
            self._send_json(201, res, headers)
            return

        if path == "/v1/assessments/api-security":
            ok, url_or_err, findings = analyze_api_security(body)
            if not ok:
                self._send_json(400, {"error": url_or_err})
                return
            crit, high, med = count_severities(findings)
            target_name = str(body.get("target_name") or url_or_err)
            summary = f"API security check for {target_name}: {crit} critical, {high} high, {med} medium findings."
            res = self.server.store.record_assessment(
                tenant_id=principal["tenant_id"],
                key_id=principal["key_id"],
                endpoint=path,
                assessment_type="api_security",
                target_name=target_name,
                findings=findings,
                summary=summary,
                source_sha256=sha256_hex(url_or_err),
                unit_cost_cents=UNIT_PRICING_CENTS["api_security"],
            )
            self._send_json(201, res, headers)
            return

        if path == "/v1/monitors":
            try:
                mon = self.server.store.register_monitor(
                    tenant_id=principal["tenant_id"],
                    key_id=principal["key_id"],
                    target_type=str(body.get("target_type") or ""),
                    target_name=str(body.get("target_name") or ""),
                    identifier=str(body.get("identifier") or ""),
                    interval_minutes=int(body.get("interval_minutes") or 60),
                )
            except (ValueError, TypeError) as exc:
                self._send_json(400, {"error": str(exc)})
                return
            self._send_json(201, mon, headers)
            return

        self._send_json(404, {"error": "Route not found."})


def create_server(
    host: str = "127.0.0.1",
    port: int = 8454,
    db_path: str = "anika_security_marketplace.db",
    admin_key_provider: Callable[[], str | None] | None = None,
) -> MarketplaceHTTPServer:
    store = MarketplaceStore(db_path=db_path)
    limiter = SlidingWindowRateLimiter()
    provider = admin_key_provider or (lambda: os.environ.get("ANIKA_MARKETPLACE_ADMIN_KEY"))
    return MarketplaceHTTPServer((host, port), store, limiter, provider)


def main() -> None:
    host = os.environ.get("ANIKA_MARKETPLACE_HOST", "127.0.0.1")
    port = int(os.environ.get("ANIKA_MARKETPLACE_PORT", "8454"))
    db_path = os.environ.get("ANIKA_MARKETPLACE_DB", "anika_security_marketplace.db")
    srv = create_server(host=host, port=port, db_path=db_path)
    print(f"ANIKA Security API Marketplace listening on http://{host}:{port} (terminate TLS via reverse proxy)")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        srv.server_close()


if __name__ == "__main__":
    main()
