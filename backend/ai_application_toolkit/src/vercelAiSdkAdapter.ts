/**
 * ANIKA Nexus — Provider-Independent Vercel AI SDK v7+ Adapter
 *
 * Wraps the OFFICIAL Vercel AI SDK (`npm install ai @ai-sdk/google @ai-sdk/openai zod`,
 * documented at https://ai-sdk.dev/) behind `AnikaAiProviderAdapter`.
 *
 * - Uses AI SDK v7+ APIs (`streamText`, `generateText`, `Output.object`, `tool`, `isStepCount`).
 * - Never references deprecated `generateObject` or `maxSteps`.
 * - Never loads third-party ad/tracking intermediaries (`trygravity.ai`).
 * - Reads provider API keys strictly from server environment variables (`process.env`).
 */

import type {
  AnikaAiProviderAdapter,
  BuilderIdentity,
  RegisteredToolSpec,
  StreamEventChunk,
} from "./sharedContract.js";

export interface VercelAdapterConfig {
  readonly provider: "google" | "openai";
  readonly modelId: string;
  readonly maxToolSteps?: number;
  readonly apiKeyEnvVar?: string;
}

export interface ToolApprovalHook {
  (request: {
    toolName: string;
    callerBuilder: BuilderIdentity;
    args: Record<string, unknown>;
    privileged: boolean;
  }): Promise<{ allowed: boolean; reason: string }>;
}

/**
 * Dynamically imports official `ai` v7+ + provider package when installed on a TypeScript host.
 * Rejects unconfigured provider credentials rather than silently returning mock AI answers.
 */
export class VercelAiSdkAdapter implements AnikaAiProviderAdapter {
  public readonly providerId: "vercel-ai-sdk-google" | "vercel-ai-sdk-openai";
  public readonly modelId: string;
  private readonly provider: "google" | "openai";
  private readonly maxToolSteps: number;
  private readonly apiKeyEnvVar: string;

  constructor(config: VercelAdapterConfig) {
    this.provider = config.provider;
    this.providerId =
      config.provider === "google" ? "vercel-ai-sdk-google" : "vercel-ai-sdk-openai";
    this.modelId = config.modelId;
    this.maxToolSteps = Math.max(1, Math.min(config.maxToolSteps ?? 5, 10));
    this.apiKeyEnvVar =
      config.apiKeyEnvVar ??
      (config.provider === "google" ? "GOOGLE_GENERATIVE_AI_API_KEY" : "OPENAI_API_KEY");
  }

  private assertServerCredentialPresent(): void {
    const val = process.env[this.apiKeyEnvVar]?.trim() ?? "";
    if (val.length < 16) {
      throw new Error(
        `Server credential ${this.apiKeyEnvVar} is not configured. Configure it in server secret manager (never hardcode keys).`
      );
    }
  }

  private async loadModel(): Promise<{ aiMod: Record<string, unknown>; model: unknown }> {
    this.assertServerCredentialPresent();
    const aiMod = (await import("ai")) as Record<string, unknown>;
    if (this.provider === "google") {
      const mod = (await import("@ai-sdk/google")) as { google: (id: string) => unknown };
      return { aiMod, model: mod.google(this.modelId) };
    }
    const mod = (await import("@ai-sdk/openai")) as { openai: (id: string) => unknown };
    return { aiMod, model: mod.openai(this.modelId) };
  }

  async *streamResponse(prompt: string, systemPrompt?: string): AsyncIterable<StreamEventChunk> {
    let seq = 0;
    yield { type: "status", sequence: seq++, status: "CONNECTING", model: this.modelId };
    try {
      const { aiMod, model } = await this.loadModel();
      const streamText = aiMod.streamText as (opts: Record<string, unknown>) => {
        textStream: AsyncIterable<string>;
      };
      const result = streamText({
        model,
        system: systemPrompt,
        prompt,
      });
      yield { type: "status", sequence: seq++, status: "STREAMING", model: this.modelId };
      for await (const delta of result.textStream) {
        if (delta.length > 0) {
          yield { type: "delta", sequence: seq++, text: delta, model: this.modelId };
        }
      }
      yield { type: "done", sequence: seq++, status: "COMPLETED", model: this.modelId };
    } catch (err) {
      yield {
        type: "error",
        sequence: seq++,
        error: err instanceof Error ? err.message : "Streaming failure",
        model: this.modelId,
      };
    }
  }

  async generateStructured<T>(
    prompt: string,
    _schemaName: string,
    zodSchema: unknown
  ): Promise<T> {
    const { aiMod, model } = await this.loadModel();
    const generateText = aiMod.generateText as (
      opts: Record<string, unknown>
    ) => Promise<{ output: T }>;
    const Output = aiMod.Output as { object: (opts: { schema: unknown }) => unknown };
    const { output } = await generateText({
      model,
      output: Output.object({ schema: zodSchema }),
      prompt,
    });
    return output;
  }

  async runWithGuardedTools(
    prompt: string,
    callerBuilder: BuilderIdentity,
    toolSpecs: readonly RegisteredToolSpec[],
    executors: Record<string, (args: Record<string, unknown>) => Promise<unknown>>,
    zodSchemas: Record<string, unknown>,
    approvalHook: ToolApprovalHook
  ): Promise<{ text: string; toolCalls: unknown[]; toolResults: unknown[] }> {
    const { aiMod, model } = await this.loadModel();
    const generateText = aiMod.generateText as (
      opts: Record<string, unknown>
    ) => Promise<{ text: string; toolCalls: unknown[]; toolResults: unknown[] }>;
    const tool = aiMod.tool as (opts: Record<string, unknown>) => unknown;
    const isStepCount = aiMod.isStepCount as (n: number) => unknown;

    const boundTools: Record<string, unknown> = {};
    for (const spec of toolSpecs) {
      const execFn = executors[spec.name];
      const inputSchema = zodSchemas[spec.name];
      if (!execFn || !inputSchema) continue;
      boundTools[spec.name] = tool({
        description: spec.description,
        inputSchema,
        execute: async (args: Record<string, unknown>) => {
          const verdict = await approvalHook({
            toolName: spec.name,
            callerBuilder,
            args,
            privileged: spec.privileged,
          });
          if (!verdict.allowed) {
            return { blocked: true, reason: verdict.reason, requiresFounderApproval: spec.requiresFounderMfaApproval };
          }
          return execFn(args);
        },
      });
    }

    return generateText({
      model,
      tools: boundTools,
      stopWhen: isStepCount(this.maxToolSteps),
      prompt,
    });
  }
}
