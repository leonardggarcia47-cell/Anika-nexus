/**
 * ANIKA Nexus — Shared Muse & Gemini Integration Contract (v3.0.0)
 *
 * Canonical TypeScript contract shared between Google AI Studio Gemini, Meta Muse,
 * the Android Universal Developer Tool Center, and TypeScript AI backend services.
 */

export const SHARED_CONTRACT_VERSION = "3.0.0" as const;

export type BuilderIdentity = "GEMINI_AI_STUDIO" | "META_MUSE" | "FOUNDER_HUMAN";

export type AccessRole = "PUBLIC" | "BUILDER" | "FOUNDER_ADMIN";

export type KnowledgeAccessScope = "PUBLIC" | "BUILDER" | "FOUNDER_ONLY";

export interface ProviderVerificationRecord {
  readonly sponsoredCardLabel: string;
  readonly observedDestinationHost: string;
  readonly actualDestinationProvider: string;
  readonly isVercelOwnedSdk: boolean;
  readonly decision: "REJECTED_AD_INTERMEDIARY" | "APPROVED_OFFICIAL_SDK";
  readonly officialSdkPackage: string;
  readonly officialDocsUrl: string;
  readonly officialRepoUrl: string;
  readonly verifiedDateIso: string;
  readonly notes: string;
}

export const PROVIDER_VERIFICATION_MANIFEST: readonly ProviderVerificationRecord[] = [
  {
    sponsoredCardLabel: "Vercel (Sponsored Card)",
    observedDestinationHost: "trygravity.ai",
    actualDestinationProvider: "Gravity (AI-native advertising & monetization network)",
    isVercelOwnedSdk: false,
    decision: "REJECTED_AD_INTERMEDIARY",
    officialSdkPackage: "N/A — do not install ad/tracking SDKs",
    officialDocsUrl: "https://ai-sdk.dev/",
    officialRepoUrl: "https://github.com/vercel/ai",
    verifiedDateIso: "2026-12-06",
    notes:
      "Verified that trygravity.ai operates an AI advertising network used by enterprise brands (including Vercel) to place sponsored developer cards inside AI answers. Do not route code, telemetry, or SDK installs through trygravity.ai.",
  },
  {
    sponsoredCardLabel: "Official Vercel AI SDK",
    observedDestinationHost: "ai-sdk.dev",
    actualDestinationProvider: "Vercel Inc. (npm package: ai v7+)",
    isVercelOwnedSdk: true,
    decision: "APPROVED_OFFICIAL_SDK",
    officialSdkPackage: "ai@^7.0.0",
    officialDocsUrl: "https://ai-sdk.dev/",
    officialRepoUrl: "https://github.com/vercel/ai",
    verifiedDateIso: "2026-12-06",
    notes:
      "Official TypeScript AI toolkit supporting streamText, generateText, Output.object({ schema }), tool({ description, inputSchema, execute }), and stopWhen: isStepCount(n) across modular provider adapters (@ai-sdk/google, @ai-sdk/openai).",
  },
] as const;

export interface RegisteredToolSpec {
  readonly name: string;
  readonly version: string;
  readonly description: string;
  readonly minRole: AccessRole;
  readonly privileged: boolean;
  readonly requiresFounderMfaApproval: boolean;
  readonly allowedBuilders: readonly BuilderIdentity[];
  readonly inputSchema: Record<string, unknown>;
}

export interface StreamEventChunk {
  readonly type: "status" | "citation" | "delta" | "done" | "error";
  readonly sequence: number;
  readonly text?: string;
  readonly status?: string;
  readonly model?: string;
  readonly citations?: readonly RagCitation[];
  readonly error?: string;
}

export interface RagCitation {
  readonly docId: string;
  readonly title: string;
  readonly sourceUri: string;
  readonly chunkIndex: number;
  readonly score: number;
  readonly accessScope: KnowledgeAccessScope;
  readonly contentSha256: string;
  readonly excerpt: string;
}

export interface CoordinatedBuildTask {
  readonly taskId: string;
  readonly title: string;
  readonly moduleName: string;
  readonly assignedBuilder: BuilderIdentity;
  readonly versionTag: string;
  readonly status:
    | "SPEC_DRAFT"
    | "IN_PROGRESS"
    | "IN_REVIEW"
    | "VERIFIED"
    | "BLOCKED_CONFLICT"
    | "DEPLOYED";
  readonly touchedFiles: readonly string[];
  readonly specSummary: string;
  readonly contractVersion: string;
  readonly updatedAt: string;
}

export interface AnikaAiProviderAdapter {
  readonly providerId: "vercel-ai-sdk-google" | "vercel-ai-sdk-openai" | "firebase-ai-logic-android";
  readonly modelId: string;
  streamResponse(prompt: string, systemPrompt?: string): AsyncIterable<StreamEventChunk>;
  generateStructured<T>(prompt: string, schemaName: string, zodSchema: unknown): Promise<T>;
}
