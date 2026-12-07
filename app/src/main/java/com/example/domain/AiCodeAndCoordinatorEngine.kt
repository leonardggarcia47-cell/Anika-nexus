package com.example.domain

import java.util.Locale

// ==================== UNIVERSAL BUILD COORDINATOR & AI CODE WORKSHOP ====================

enum class CoordinatorTaskStatus(val label: String) {
    SPEC_DRAFT("SPEC DRAFT"),
    IN_PROGRESS("IN PROGRESS"),
    IN_REVIEW("IN REVIEW"),
    VERIFIED("VERIFIED"),
    BLOCKED_CONFLICT("CONFLICT"),
    DEPLOYED("DEPLOYED")
}

data class CoordinatedBuildTaskRecord(
    val taskId: String,
    val title: String,
    val moduleName: String,
    val assignedBuilder: SharedBuilderIdentity,
    val versionTag: String,
    val status: CoordinatorTaskStatus,
    val touchedFiles: List<String>,
    val specSummary: String,
    val contractVersion: String = UniversalDevToolCenterEngine.SHARED_CONTRACT_VERSION,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class BuildHistoryRecord(
    val entryId: String,
    val taskId: String,
    val builder: SharedBuilderIdentity,
    val versionTag: String,
    val changeSummary: String,
    val contentSha256: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class BuildFileConflict(
    val filePath: String,
    val taskIds: List<String>,
    val builders: List<SharedBuilderIdentity>
)

data class VersionDiffResult(
    val label: String,
    val diffText: String,
    val linesAdded: Int,
    val linesRemoved: Int,
    val beforeSha256: String,
    val afterSha256: String
)

enum class WorkshopLanguage(val label: String, val ext: String) {
    TYPESCRIPT("TypeScript (AI SDK v7)", "ts"),
    KOTLIN("Kotlin (Firebase AI)", "kt"),
    PYTHON("Python (Backend)", "py"),
    SOLIDITY("Solidity (Base 8453)", "sol")
}

enum class TypeScriptSdkPattern(val id: String, val label: String) {
    STREAMING("streaming", "streamText"),
    STRUCTURED_OUTPUT("structured_output", "Output.object"),
    TOOL_CALLING("tool_calling", "tool() + isStepCount"),
    RAG_RETRIEVER("rag_retriever", "RAG Grounding"),
    PROVIDER_ADAPTER("provider_adapter", "Provider Interface")
}

data class CodeValidationFinding(
    val severity: SocSeverity,
    val ruleId: String,
    val message: String
)

data class CodeValidationReport(
    val language: WorkshopLanguage,
    val passed: Boolean,
    val lineCount: Int,
    val sha256: String,
    val findings: List<CodeValidationFinding>
)

/**
 * Pure-JVM deterministic engine for:
 * - TypeScript AI SDK v7+ Workshop (official `ai` package at ai-sdk.dev; zero `trygravity.ai`)
 * - Multi-language AI Code Workshop (TypeScript, Kotlin, Python, Solidity generation & validation)
 * - Universal Build Coordinator (shared Muse + Gemini task registry, versions, diffs, file conflict detection)
 * - Smart Contract Workshop filtering (reuses existing `SmartContractFactoryEngine.TEMPLATES` with zero duplication)
 */
object AiCodeAndCoordinatorEngine {

    private val ACTIVE_LOCK_STATUSES = setOf(
        CoordinatorTaskStatus.IN_PROGRESS,
        CoordinatorTaskStatus.IN_REVIEW,
        CoordinatorTaskStatus.BLOCKED_CONFLICT
    )

    private val SECRET_PATTERNS = listOf(
        "SEC-001" to Regex("AIza[0-9A-Za-z\\-_]{35}"),
        "SEC-002" to Regex("-----BEGIN (?:EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        "SEC-003" to Regex("(?i)(?:api[_-]?key|private[_-]?key|mnemonic)\\s*[:=]\\s*['\"][A-Za-z0-9._\\-]{20,}['\"]")
    )

    fun defaultCoordinatorTasks(): List<CoordinatedBuildTaskRecord> = listOf(
        CoordinatedBuildTaskRecord(
            taskId = "TSK-300-1",
            title = "Shared v3.0.0 AI Toolkit Backend & OpenAPI",
            moduleName = "backend/ai_application_toolkit",
            assignedBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
            versionTag = "3.0.0",
            status = CoordinatorTaskStatus.VERIFIED,
            touchedFiles = listOf("backend/ai_application_toolkit/server.mjs", "backend/ai_application_toolkit/openapi.yaml"),
            specSummary = "Node 22 stdlib SSE streaming, scrypt API keys, guarded tools, JSON schema validator, TF-IDF RAG."
        ),
        CoordinatedBuildTaskRecord(
            taskId = "TSK-300-2",
            title = "TypeScript Vercel AI SDK v7 Adapter Contracts",
            moduleName = "backend/ai_application_toolkit/src",
            assignedBuilder = SharedBuilderIdentity.META_MUSE,
            versionTag = "3.0.0",
            status = CoordinatorTaskStatus.VERIFIED,
            touchedFiles = listOf("backend/ai_application_toolkit/src/vercelAiSdkAdapter.ts", "backend/ai_application_toolkit/src/sharedContract.ts"),
            specSummary = "Provider-independent adapter using official ai v7+ (streamText, Output.object, tool, isStepCount); excludes trygravity.ai."
        ),
        CoordinatedBuildTaskRecord(
            taskId = "TSK-300-3",
            title = "Base 8453 ERC-721 / ERC-1155 Contract Hardening",
            moduleName = "SmartContractFactoryEngine",
            assignedBuilder = SharedBuilderIdentity.META_MUSE,
            versionTag = "3.0.0",
            status = CoordinatorTaskStatus.IN_REVIEW,
            touchedFiles = listOf("app/src/main/java/com/example/domain/SmartContractFactoryEngine.kt"),
            specSummary = "Enforce 7-dimension NFT Factory security audit gate prior to staging."
        )
    )

    fun detectBuildConflicts(tasks: List<CoordinatedBuildTaskRecord>): List<BuildFileConflict> {
        val active = tasks.filter { it.status in ACTIVE_LOCK_STATUSES }
        val byFile = linkedMapOf<String, MutableList<CoordinatedBuildTaskRecord>>()
        for (task in active) {
            for (rawPath in task.touchedFiles) {
                val norm = rawPath.trim().lowercase(Locale.US)
                if (norm.isEmpty()) continue
                byFile.getOrPut(norm) { mutableListOf() }.add(task)
            }
        }
        return byFile.entries
            .filter { it.value.size > 1 }
            .map { (path, owners) ->
                BuildFileConflict(
                    filePath = path,
                    taskIds = owners.map { it.taskId },
                    builders = owners.map { it.assignedBuilder }.distinct()
                )
            }
    }

    fun compareCodeVersions(beforeText: String, afterText: String, label: String = "module"): VersionDiffResult {
        val a = beforeText.replace("\r\n", "\n").split("\n")
        val b = afterText.replace("\r\n", "\n").split("\n")
        val maxLen = maxOf(a.size, b.size)
        val out = StringBuilder()
        out.appendLine("--- a/${label.trim().ifBlank { "module" }}")
        out.appendLine("+++ b/${label.trim().ifBlank { "module" }}")
        var added = 0
        var removed = 0
        for (i in 0 until maxLen) {
            val la = a.getOrNull(i)
            val lb = b.getOrNull(i)
            if (la == lb) {
                out.appendLine("  ${la.orEmpty()}")
            } else {
                if (la != null) {
                    out.appendLine("- $la")
                    removed++
                }
                if (lb != null) {
                    out.appendLine("+ $lb")
                    added++
                }
            }
        }
        return VersionDiffResult(
            label = label.trim().ifBlank { "module" },
            diffText = out.toString().trimEnd(),
            linesAdded = added,
            linesRemoved = removed,
            beforeSha256 = UniversalDevToolCenterEngine.sha256Hex(beforeText),
            afterSha256 = UniversalDevToolCenterEngine.sha256Hex(afterText)
        )
    }

    fun generateTypeScriptSdkCode(
        pattern: TypeScriptSdkPattern,
        provider: String = "google",
        modelId: String = "gemini-3.5-flash-lite"
    ): String {
        val isOpenAi = provider.equals("openai", ignoreCase = true)
        val pkg = if (isOpenAi) "@ai-sdk/openai" else "@ai-sdk/google"
        val fn = if (isOpenAi) "openai" else "google"
        val safeModel = modelId.replace(Regex("[^a-zA-Z0-9._-]"), "").ifBlank {
            if (isOpenAi) "gpt-4o" else "gemini-3.5-flash-lite"
        }
        return when (pattern) {
            TypeScriptSdkPattern.STREAMING -> """
                // Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Streaming Engine
                // Note: Verified official npm 'ai' package (trygravity.ai ad host excluded).
                import { streamText } from 'ai';
                import { $fn } from '$pkg';

                export async function streamAnikaReply(prompt: string, onChunk: (delta: string) => void) {
                  const result = streamText({
                    model: $fn('$safeModel'),
                    prompt,
                  });
                  let fullText = '';
                  for await (const delta of result.textStream) {
                    fullText += delta;
                    onChunk(delta);
                  }
                  return fullText;
                }
            """.trimIndent()

            TypeScriptSdkPattern.STRUCTURED_OUTPUT -> """
                // Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Output.object
                import { generateText, Output } from 'ai';
                import { $fn } from '$pkg';
                import { z } from 'zod';

                export const ContractPlanSchema = z.object({
                  contractName: z.string().min(2),
                  standard: z.enum(['ERC-20', 'ERC-721', 'ERC-1155']),
                  chainId: z.literal(8453),
                  royaltyBps: z.number().int().min(0).max(2500),
                });

                export async function planBaseContract(prompt: string) {
                  const { output } = await generateText({
                    model: $fn('$safeModel'),
                    output: Output.object({ schema: ContractPlanSchema }),
                    prompt,
                  });
                  return output;
                }
            """.trimIndent()

            TypeScriptSdkPattern.TOOL_CALLING -> """
                // Official Vercel AI SDK v7+ (https://ai-sdk.dev/) — Guarded Tool Calling
                import { generateText, tool, isStepCount } from 'ai';
                import { $fn } from '$pkg';
                import { z } from 'zod';

                export async function runGuardedAnikaAgent(prompt: string, founderMfaApproved: boolean) {
                  return generateText({
                    model: $fn('$safeModel'),
                    tools: {
                      inspectBasePolicy: tool({
                        description: 'Read Base Mainnet (8453) policy limits',
                        inputSchema: z.object({}),
                        execute: async () => ({ chainId: 8453, perTxEth: '0.05', dailyEth: '0.10' }),
                      }),
                      stageManifest: tool({
                        description: 'PRIVILEGED: Stage contract deployment manifest',
                        inputSchema: z.object({ name: z.string(), standard: z.enum(['ERC-20', 'ERC-721', 'ERC-1155']) }),
                        execute: async ({ name, standard }) => {
                          if (!founderMfaApproved) {
                            return { blocked: true, reason: 'Explicit Founder Admin + MFA approval required.' };
                          }
                          return { staged: true, name, standard, chainId: 8453 };
                        },
                      }),
                    },
                    stopWhen: isStepCount(5),
                    prompt,
                  });
                }
            """.trimIndent()

            TypeScriptSdkPattern.RAG_RETRIEVER -> """
                // ANIKA Permission-Aware RAG + Official Vercel AI SDK v7+ Streaming
                import { streamText } from 'ai';
                import { $fn } from '$pkg';

                export async function streamRagGrounded(question: string, baseUrl: string, apiKey: string) {
                  const res = await fetch(`${'$'}{baseUrl}/v1/rag/query`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json', 'X-API-Key': apiKey },
                    body: JSON.stringify({ query: question, top_k: 4 }),
                  });
                  if (!res.ok) throw new Error(`RAG HTTP ${'$'}{res.status}`);
                  const { results } = await res.json();
                  const context = results.map((r: { doc_id: string; excerpt: string }) => `[${'$'}{r.doc_id}] ${'$'}{r.excerpt}`).join('\n');
                  return streamText({
                    model: $fn('$safeModel'),
                    system: 'Cite every factual statement with [doc_id] from provided context.',
                    prompt: `Context:\n${'$'}{context}\n\nQuestion: ${'$'}{question}`,
                  });
                }
            """.trimIndent()

            TypeScriptSdkPattern.PROVIDER_ADAPTER -> """
                // Provider-Independent ANIKA AI Adapter Contract (v3.0.0)
                export interface AnikaAiProviderAdapter {
                  readonly providerId: string;
                  readonly modelId: string;
                  streamResponse(prompt: string, systemPrompt?: string): AsyncIterable<{ type: string; text?: string }>;
                  generateStructured<T>(prompt: string, schemaName: string, schema: unknown): Promise<T>;
                }
            """.trimIndent()
        }
    }

    fun generateMultiLanguageTemplate(language: WorkshopLanguage, moduleName: String): String {
        val clean = moduleName.replace(Regex("[^A-Za-z0-9_]"), "").ifBlank { "AnikaModule" }
        return when (language) {
            WorkshopLanguage.TYPESCRIPT -> generateTypeScriptSdkCode(TypeScriptSdkPattern.STREAMING)
            WorkshopLanguage.KOTLIN -> """
                // ANIKA Nexus Native Android Streaming (Firebase AI Logic — App Check attested)
                package com.example.domain

                import com.example.ui.screens.GeminiFailoverHelper
                import com.google.firebase.ai.type.ThinkingLevel

                class ${clean}Client {
                    private val primary by lazy {
                        GeminiFailoverHelper.createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
                    }
                    private val fallback by lazy {
                        GeminiFailoverHelper.createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
                    }

                    suspend fun stream(prompt: String, onDelta: (String, String) -> Unit): Pair<String, String> =
                        GeminiFailoverHelper.streamText(primary, fallback, prompt, onDelta)
                }
            """.trimIndent()

            WorkshopLanguage.PYTHON -> """
                # ANIKA Nexus Authenticated Backend Connector ($clean)
                import os
                import urllib.request
                import json

                def fetch_shared_contract(base_url: str) -> dict:
                    if not base_url.startswith("https://"):
                        raise ValueError("HTTPS required")
                    api_key = os.environ["ANIKA_TOOLKIT_API_KEY"]
                    req = urllib.request.Request(
                        f"{base_url.rstrip('/')}/v1/contract",
                        headers={"X-API-Key": api_key, "Accept": "application/json"},
                    )
                    with urllib.request.urlopen(req, timeout=15) as resp:
                        return json.loads(resp.read().decode("utf-8"))
            """.trimIndent()

            WorkshopLanguage.SOLIDITY -> """
                // SPDX-License-Identifier: MIT
                pragma solidity 0.8.23;

                /// @title $clean — Base Mainnet (Chain ID 8453) Guarded Contract Skeleton
                contract $clean {
                    address public owner;

                    modifier onlyOwner() {
                        require(msg.sender == owner, "UNAUTH");
                        _;
                    }

                    constructor(address initialOwner) {
                        require(initialOwner != address(0), "ZERO_OWNER");
                        owner = initialOwner;
                    }
                }
            """.trimIndent()
        }
    }

    fun validateWorkshopCode(language: WorkshopLanguage, source: String): CodeValidationReport {
        val clean = source.trim()
        val findings = mutableListOf<CodeValidationFinding>()

        if (clean.isEmpty()) {
            findings.add(CodeValidationFinding(SocSeverity.HIGH, "CODE-000", "Source code is empty."))
        }
        // Check balanced delimiters
        var curly = 0
        var paren = 0
        var square = 0
        for (ch in clean) {
            when (ch) {
                '{' -> curly++
                '}' -> curly--
                '(' -> paren++
                ')' -> paren--
                '[' -> square++
                ']' -> square--
            }
        }
        if (curly != 0 || paren != 0 || square != 0) {
            findings.add(
                CodeValidationFinding(
                    SocSeverity.HIGH,
                    "SYN-001",
                    "Unbalanced delimiters detected (braces=$curly, parens=$paren, brackets=$square)."
                )
            )
        }
        // Secret leakage detection
        for ((ruleId, regex) in SECRET_PATTERNS) {
            if (regex.containsMatchIn(clean)) {
                findings.add(CodeValidationFinding(SocSeverity.CRITICAL, ruleId, "Hardcoded credential/private key pattern detected."))
            }
        }
        // Ad-network intermediary block
        if (clean.contains("trygravity.ai", ignoreCase = true) && !clean.contains("excluded", ignoreCase = true)) {
            findings.add(
                CodeValidationFinding(
                    SocSeverity.CRITICAL,
                    "SDK-AD-001",
                    "Blocked reference to trygravity.ai (third-party ad network, NOT Vercel's official AI SDK)."
                )
            )
        }
        // Dynamic code execution block
        if (Regex("\\b(eval|new Function)\\s*\\(").containsMatchIn(clean)) {
            findings.add(CodeValidationFinding(SocSeverity.CRITICAL, "SEC-EVAL", "Unsafe dynamic code evaluation detected."))
        }
        when (language) {
            WorkshopLanguage.TYPESCRIPT -> {
                if (Regex("\\bgenerateObject\\s*\\(").containsMatchIn(clean)) {
                    findings.add(CodeValidationFinding(SocSeverity.MEDIUM, "AISDK-001", "Legacy generateObject() detected — use generateText({ output: Output.object({ schema }) }) in AI SDK v7+."))
                }
                if (Regex("\\bmaxSteps\\s*:").containsMatchIn(clean)) {
                    findings.add(CodeValidationFinding(SocSeverity.MEDIUM, "AISDK-002", "Legacy maxSteps detected — use stopWhen: isStepCount(n) in AI SDK v7+."))
                }
            }
            WorkshopLanguage.SOLIDITY -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity("WorkshopContract", clean)
                rep.findings.forEach { f ->
                    val sev = when (f.severity) {
                        SecurityFindingSeverity.HIGH -> SocSeverity.HIGH
                        SecurityFindingSeverity.MEDIUM -> SocSeverity.MEDIUM
                        else -> SocSeverity.LOW
                    }
                    findings.add(CodeValidationFinding(sev, f.ruleId, f.detail))
                }
            }
            WorkshopLanguage.KOTLIN -> {
                if (clean.contains("BuildConfig.GEMINI_API_KEY")) {
                    findings.add(CodeValidationFinding(SocSeverity.HIGH, "KT-AI-001", "Use Firebase AI Logic (Firebase.ai + App Check) instead of client-side GEMINI_API_KEY."))
                }
            }
            WorkshopLanguage.PYTHON -> {
                if (Regex("f[\"'].*(SELECT|INSERT|UPDATE|DELETE)\\s").containsMatchIn(clean)) {
                    findings.add(CodeValidationFinding(SocSeverity.CRITICAL, "PY-SQL-001", "Possible f-string SQL interpolation detected — use parameterized '?' queries."))
                }
            }
        }
        val passed = findings.none { it.severity == SocSeverity.CRITICAL || it.severity == SocSeverity.HIGH }
        return CodeValidationReport(
            language = language,
            passed = passed,
            lineCount = if (clean.isEmpty()) 0 else clean.lines().size,
            sha256 = UniversalDevToolCenterEngine.sha256Hex(clean),
            findings = findings
        )
    }

    /**
     * Reuses existing `SmartContractFactoryEngine.TEMPLATES` without duplicating templates.
     */
    fun templatesForStandard(standardFilter: String): List<SmartContractTemplate> {
        val clean = standardFilter.trim().uppercase(Locale.US)
        if (clean.isEmpty() || clean == "ALL") return SmartContractFactoryEngine.TEMPLATES
        return SmartContractFactoryEngine.TEMPLATES.filter { tpl ->
            tpl.type.standard.uppercase(Locale.US).contains(clean) ||
                tpl.name.uppercase(Locale.US).contains(clean)
        }
    }
}
