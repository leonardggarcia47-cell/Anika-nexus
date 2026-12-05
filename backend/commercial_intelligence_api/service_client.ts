/**
 * ANIKA INC — Meta Muse Shared Commercial Intelligence TypeScript SDK
 * Connects separate web / Meta Muse deployments to the exact same documented REST contract
 * as the Anika Nexus Android application without creating duplicate conflicting ledgers.
 */

export type AuthorityTier =
  | 'VERIFIED_LEGAL_AUTHORITY'
  | 'AI_INTERPRETATION'
  | 'UNVERIFIED_INFORMATION'
  | 'REQUIRES_ATTORNEY_REVIEW';

export interface CitationVerifyResponse {
  citationText: string;
  isHttps: boolean;
  host: string;
  isAuthoritativeHost: boolean;
  authorityTier: AuthorityTier;
}

export interface WithdrawalPreflightPayload {
  operatorIdentity: string;
  sourceVaultType: 'SETTLEMENT_VAULT' | 'DIGITAL_ASSET_VAULT' | 'INSTRUMENT_VAULT' | 'COLLATERAL_VAULT';
  destinationType: string;
  destinationAddress?: string;
  amountCents: number;
  idempotencyKey: string;
  availableBalanceCents: number;
}

export class AnikaCommercialIntelligenceClient {
  private readonly baseUrl: string;
  private readonly getFirebaseIdToken: () => Promise<string>;
  private readonly getAppCheckToken?: () => Promise<string | null>;

  constructor(options: {
    baseUrl: string;
    getFirebaseIdToken: () => Promise<string>;
    getAppCheckToken?: () => Promise<string | null>;
  }) {
    const parsed = new URL(options.baseUrl);
    if (parsed.protocol !== 'https:') {
      throw new Error('Commercial Intelligence API baseUrl must use HTTPS.');
    }
    this.baseUrl = options.baseUrl.replace(/\/+$/, '');
    this.getFirebaseIdToken = options.getFirebaseIdToken;
    this.getAppCheckToken = options.getAppCheckToken;
  }

  private async authHeaders(): Promise<Record<string, string>> {
    const idToken = await this.getFirebaseIdToken();
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${idToken}`,
    };
    if (this.getAppCheckToken) {
      const appCheck = await this.getAppCheckToken();
      if (appCheck) headers['X-Firebase-AppCheck'] = appCheck;
    }
    return headers;
  }

  async checkHealth(): Promise<{ status: string; version: string; timestampMs: number }> {
    const res = await fetch(`${this.baseUrl}/api/v1/health`);
    if (!res.ok) throw new Error(`Health check failed: HTTP ${res.status}`);
    return res.json();
  }

  async verifyCitation(citationText: string, sourceUrl: string): Promise<CitationVerifyResponse> {
    const res = await fetch(`${this.baseUrl}/api/v1/legal/citations/verify`, {
      method: 'POST',
      headers: await this.authHeaders(),
      body: JSON.stringify({ citationText, sourceUrl }),
    });
    if (!res.ok) throw new Error(`Citation verify failed: HTTP ${res.status}`);
    return res.json();
  }

  async preflightWithdrawal(payload: WithdrawalPreflightPayload): Promise<Record<string, unknown>> {
    const res = await fetch(`${this.baseUrl}/api/v1/vaults/withdrawals/preflight`, {
      method: 'POST',
      headers: await this.authHeaders(),
      body: JSON.stringify(payload),
    });
    if (!res.ok) throw new Error(`Preflight failed: HTTP ${res.status}`);
    return res.json();
  }
}
