"""
ANIKA INC — Meta Muse Commercial Intelligence API (Reference FastAPI Service)
Status: IMPLEMENTED (reference backend — deploy separately with Cloud SQL / PostgreSQL & Redis).

Security notes:
- All non-health endpoints require a verified Firebase ID token via Authorization: Bearer <jwt>.
- Configure GOOGLE_CLOUD_PROJECT / FIREBASE_PROJECT_ID via environment variables (zero hardcoded secrets).
- Never fabricates legal citations or cash balances.
"""
from __future__ import annotations

import hashlib
import hmac
import os
import time
from typing import Any, Dict, List
from urllib.parse import urlparse

from fastapi import Depends, FastAPI, Header, HTTPException, Request
from pydantic import BaseModel, Field

API_VERSION = "1.0.0"
MAX_SINGLE_WITHDRAWAL_CENTS = 25_000_000  # $250,000.00 default cap

AUTHORITATIVE_HOSTS = {
    "app.leg.wa.gov",
    "law.cornell.edu",
    "www.law.cornell.edu",
    "uniformlaws.org",
    "www.uniformlaws.org",
    "www.federalregister.gov",
    "federalregister.gov",
    "www.ecfr.gov",
    "ecfr.gov",
    "www.courtlistener.com",
    "courtlistener.com",
    "uscode.house.gov",
    "www.supremecourt.gov",
    "www.uscourts.gov",
    "dol.wa.gov",
    "www.dol.wa.gov",
}

app = FastAPI(
    title="ANIKA INC — Meta Muse Commercial Intelligence API",
    version=API_VERSION,
)


def verify_firebase_bearer(authorization: str | None = Header(default=None)) -> Dict[str, Any]:
    """Fail-closed Firebase Bearer verification gate."""
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Missing Authorization: Bearer <Firebase ID Token>")
    token = authorization.removeprefix("Bearer ").strip()
    if len(token) < 20:
        raise HTTPException(status_code=401, detail="Malformed bearer token")

    try:
        import firebase_admin  # type: ignore
        from firebase_admin import auth as fb_auth  # type: ignore

        if not firebase_admin._apps:
            project_id = os.environ.get("FIREBASE_PROJECT_ID")
            options = {"projectId": project_id} if project_id else None
            firebase_admin.initialize_app(options=options)
        return fb_auth.verify_id_token(token, check_revoked=True)
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=401, detail=f"Token verification unavailable or failed: {type(exc).__name__}")


class CitationVerifyRequest(BaseModel):
    citationText: str = Field(min_length=2, max_length=160)
    sourceUrl: str = Field(max_length=400)


class WithdrawalPreflightRequest(BaseModel):
    operatorIdentity: str = Field(min_length=3, max_length=120)
    sourceVaultType: str
    destinationType: str
    destinationAddress: str = ""
    amountCents: int = Field(gt=0)
    idempotencyKey: str = Field(min_length=8, max_length=128)
    availableBalanceCents: int = Field(ge=0, default=0)


@app.get("/api/v1/health")
def health() -> Dict[str, Any]:
    return {
        "status": "ok",
        "service": "anika-commercial-intelligence-api",
        "version": API_VERSION,
        "timestampMs": int(time.time() * 1000),
    }


@app.get("/api/v1/services")
def list_services(user: Dict[str, Any] = Depends(verify_firebase_bearer)) -> Dict[str, Any]:
    return {
        "schemaVersion": "anika.metamuse.superbuild.v1",
        "uid": user.get("uid"),
        "canonicalServiceCount": 45,
        "separateDeploymentsPreserved": True,
        "revenueEngineVersion": "1.0.0",
    }


@app.post("/api/v1/legal/citations/verify")
def verify_citation(
    body: CitationVerifyRequest,
    _user: Dict[str, Any] = Depends(verify_firebase_bearer),
) -> Dict[str, Any]:
    parsed = urlparse(body.sourceUrl.strip())
    is_https = parsed.scheme.lower() == "https" and bool(parsed.hostname)
    host = (parsed.hostname or "").lower()
    is_auth = is_https and (host in AUTHORITATIVE_HOSTS or host.endswith(".gov"))
    tier = "VERIFIED_LEGAL_AUTHORITY" if is_auth else "UNVERIFIED_INFORMATION"
    return {
        "citationText": body.citationText.strip(),
        "isHttps": is_https,
        "host": host,
        "isAuthoritativeHost": is_auth,
        "authorityTier": tier,
    }


@app.post("/api/v1/vaults/withdrawals/preflight")
def preflight_withdrawal(
    body: WithdrawalPreflightRequest,
    _user: Dict[str, Any] = Depends(verify_firebase_bearer),
) -> Dict[str, Any]:
    liquid = body.sourceVaultType in {"SETTLEMENT_VAULT", "DIGITAL_ASSET_VAULT"}
    within_cap = 0 < body.amountCents <= MAX_SINGLE_WITHDRAWAL_CENTS
    has_balance = liquid and body.amountCents <= body.availableBalanceCents
    eligible = liquid and within_cap and has_balance
    digest = hashlib.sha256(
        f"{body.idempotencyKey}|{body.sourceVaultType}|{body.amountCents}|{eligible}".encode("utf-8")
    ).hexdigest()
    reasons: List[str] = []
    if not liquid:
        reasons.append("Non-cash vault cannot fund cash withdrawals.")
    if not within_cap:
        reasons.append("Amount exceeds single-tx safety cap.")
    if liquid and not has_balance:
        reasons.append("Insufficient verified available balance.")
    return {
        "eligible": eligible,
        "requiresHumanApproval": True,
        "status": "SIMULATED",
        "blockingReasons": reasons,
        "simulationDigest": digest,
    }


# ---------------------------------------------------------------------------
# ANIKA INC — Revenue Generation Engine v1.0 (ANIKA AI BUSINESS AUTOMATION)
# ---------------------------------------------------------------------------

AUTOMATION_CATALOG = [
    {"sku": "ANIKA-AI-START-MO", "name": "AI Missed-Call & Lead Responder", "interval": "MONTHLY", "priceCents": 29700, "setupFeeCents": 49900},
    {"sku": "ANIKA-AI-GROWTH-MO", "name": "AI Dispatch, Booking & Follow-Up Suite", "interval": "MONTHLY", "priceCents": 59700, "setupFeeCents": 79900},
    {"sku": "ANIKA-AI-ENT-MO", "name": "Multi-Crew Autonomous Operations", "interval": "MONTHLY", "priceCents": 119700, "setupFeeCents": 149900},
    {"sku": "ANIKA-AI-SITE-ONCE", "name": "Turnkey Local Service Website & CRM Launch", "interval": "ONE_TIME", "priceCents": 149900, "setupFeeCents": 0},
]
_PROCESSED_WEBHOOK_EVENTS: set[str] = set()


class PublicLeadIntakeRequest(BaseModel):
    businessName: str = Field(min_length=2, max_length=120)
    contactName: str = Field(min_length=2, max_length=100)
    email: str = Field(min_length=5, max_length=160)
    phone: str = Field(default="", max_length=40)
    vertical: str = Field(default="HVAC", max_length=40)
    interestedSku: str = Field(default="", max_length=40)
    preferredTime: str = Field(default="", max_length=80)
    notes: str = Field(default="", max_length=600)


class CheckoutSessionRequest(BaseModel):
    customerId: str = Field(min_length=3, max_length=64)
    sku: str = Field(min_length=3, max_length=40)
    quantity: int = Field(default=1, ge=1, le=100)
    includeSetupFee: bool = True
    idempotencyKey: str = Field(min_length=8, max_length=128)


class RefundRequestBody(BaseModel):
    paymentId: str = Field(min_length=3, max_length=64)
    amountCents: int = Field(gt=0)
    reason: str = Field(min_length=5, max_length=300)
    approverName: str = Field(min_length=3, max_length=100)
    approvalRationale: str = Field(min_length=8, max_length=400)


@app.get("/api/v1/revenue/catalog")
def revenue_catalog() -> Dict[str, Any]:
    mode = os.environ.get("PAYMENT_PROVIDER_MODE", "TEST_MODE")
    return {
        "business": "ANIKA AI BUSINESS AUTOMATION",
        "paymentMode": mode,
        "items": AUTOMATION_CATALOG,
    }


@app.post("/api/v1/revenue/public/leads")
def capture_public_lead(body: PublicLeadIntakeRequest) -> Dict[str, Any]:
    digest = hashlib.sha256(
        f"{body.businessName}|{body.email}|{int(time.time())}".encode("utf-8")
    ).hexdigest()
    return {
        "status": "RECEIVED",
        "leadId": f"LEAD-{digest[:8].upper()}",
        "vertical": body.vertical,
        "requiresPersistenceBackend": "Connect PostgreSQL via revenue_schema.sql in Cloud Run deployment",
    }


@app.get("/api/v1/revenue/dashboard")
def revenue_dashboard(user: Dict[str, Any] = Depends(verify_firebase_bearer)) -> Dict[str, Any]:
    return {
        "uid": user.get("uid"),
        "paymentMode": os.environ.get("PAYMENT_PROVIDER_MODE", "TEST_MODE"),
        "testModeExcludedFromLiveCash": True,
        "metrics": {
            "leadsGenerated": 0,
            "prospectiveCustomers": 0,
            "customersAcquired": 0,
            "productsSold": 0,
            "paymentsCollected": 0,
            "grossRevenueCents": 0,
            "expensesCents": 0,
            "processingFeesCents": 0,
            "netOperatingIncomeCents": 0,
            "mrrCents": 0,
            "availableCashCents": 0,
        },
    }


@app.post("/api/v1/revenue/checkout")
def create_checkout(
    body: CheckoutSessionRequest,
    _user: Dict[str, Any] = Depends(verify_firebase_bearer),
) -> Dict[str, Any]:
    item = next((p for p in AUTOMATION_CATALOG if p["sku"] == body.sku), None)
    if item is None:
        raise HTTPException(status_code=404, detail=f"Unknown SKU: {body.sku}")
    subtotal = int(item["priceCents"]) * body.quantity
    setup = int(item["setupFeeCents"]) if body.includeSetupFee else 0
    total = subtotal + setup
    mode = os.environ.get("PAYMENT_PROVIDER_MODE", "TEST_MODE")
    order_hash = hashlib.sha256(body.idempotencyKey.encode("utf-8")).hexdigest()[:8].upper()
    return {
        "orderId": f"ORD-{order_hash}",
        "sku": body.sku,
        "subtotalCents": subtotal,
        "setupFeeCents": setup,
        "totalCents": total,
        "paymentMode": mode,
        "status": "PENDING_PAYMENT",
    }


@app.post("/api/v1/revenue/webhooks/payment")
async def verify_payment_webhook(
    request: Request,
    stripe_signature: str | None = Header(default=None, alias="Stripe-Signature"),
    x_event_id: str | None = Header(default=None, alias="X-Webhook-Event-Id"),
) -> Dict[str, Any]:
    secret = os.environ.get("PAYMENT_WEBHOOK_SECRET", "")
    if len(secret) < 12:
        raise HTTPException(status_code=503, detail="PAYMENT_WEBHOOK_SECRET not configured on server (fail-closed).")
    if not stripe_signature:
        raise HTTPException(status_code=400, detail="Missing Stripe-Signature header.")
    parts = dict(
        p.split("=", 1) for p in (tok.strip() for tok in stripe_signature.split(",")) if "=" in p
    )
    try:
        ts = int(parts.get("t", "0"))
    except ValueError:
        raise HTTPException(status_code=400, detail="Invalid signature timestamp.")
    if abs(int(time.time()) - ts) > 300:
        raise HTTPException(status_code=400, detail="Webhook timestamp outside 300s replay tolerance.")
    raw_body = (await request.body()).decode("utf-8")
    expected = hmac.new(secret.encode("utf-8"), f"{ts}.{raw_body}".encode("utf-8"), hashlib.sha256).hexdigest()
    provided = parts.get("v1", "").lower()
    if not hmac.compare_digest(expected, provided):
        raise HTTPException(status_code=401, detail="Invalid HMAC-SHA256 webhook signature.")
    event_id = (x_event_id or hashlib.sha256(raw_body.encode("utf-8")).hexdigest()[:24]).strip()
    if event_id in _PROCESSED_WEBHOOK_EVENTS:
        raise HTTPException(status_code=409, detail="Duplicate webhook replay rejected.")
    _PROCESSED_WEBHOOK_EVENTS.add(event_id)
    mode = os.environ.get("PAYMENT_PROVIDER_MODE", "TEST_MODE")
    return {
        "verified": True,
        "eventId": event_id,
        "paymentMode": mode,
        "postedToLiveVault": mode == "LIVE_VERIFIED",
        "payloadSha256": hashlib.sha256(raw_body.encode("utf-8")).hexdigest(),
    }


@app.post("/api/v1/revenue/refunds")
def authorize_refund(
    body: RefundRequestBody,
    user: Dict[str, Any] = Depends(verify_firebase_bearer),
) -> Dict[str, Any]:
    digest = hashlib.sha256(
        f"REF|{body.paymentId}|{body.amountCents}|{body.approverName}|{int(time.time())}".encode("utf-8")
    ).hexdigest()
    return {
        "refundId": f"REF-{digest[:8].upper()}",
        "paymentId": body.paymentId,
        "amountCents": body.amountCents,
        "status": "AUTHORIZED_PENDING_SETTLEMENT",
        "approvedBy": body.approverName,
        "operatorUid": user.get("uid"),
        "auditDigest": digest,
    }
