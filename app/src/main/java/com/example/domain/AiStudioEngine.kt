package com.example.domain

enum class AiStudioMode(
    val id: String,
    val label: String,
    val promptPlaceholder: String,
    val systemInstruction: String
) {
    DEV_ASSISTANT(
        id = "dev_assistant",
        label = "Dev Assistant",
        promptPlaceholder = "Ask Kotlin, Jetpack Compose, Android 16 SDK 36, or Firebase questions...",
        systemInstruction = "You are the ANIKA Mobile AI Studio Lead Android Engineer targeting Motorola moto g (2025) XT2513V on Android 16 (compileSdk 36, targetSdk 36, ARM64). Provide concise, production-ready Kotlin / Jetpack Compose guidance with strict security hygiene."
    ),
    CODE_GEN(
        id = "code_gen",
        label = "Code Gen",
        promptPlaceholder = "Describe a Kotlin class, Compose screen, or Solidity function to generate...",
        systemInstruction = "You are a senior Kotlin, Jetpack Compose, and Solidity code generator for ANIKA INCORPORATED. Emit clean, compilable, null-safe code with explicit error handling and zero hardcoded API keys or wallet secrets."
    ),
    PROJECT_ANALYSIS(
        id = "project_analysis",
        label = "Project Analysis",
        promptPlaceholder = "Ask for an architecture review of Room, Firestore, Audio Engine, or Base Dev...",
        systemInstruction = "You are a Staff Android & Cloud Solutions Architect auditing the ANIKA Mobile AI Studio codebase (Room SQLite, Garcia Sounds MediaCodec WAV engine, Firebase AI Logic + App Check, Firestore per-user rules, Base Sepolia 84532 / Mainnet 8453 workspace)."
    ),
    ERROR_DIAGNOSIS(
        id = "error_diagnosis",
        label = "Error Diagnosis",
        promptPlaceholder = "Paste a Gradle error, stack trace, RPC revert, or Firebase exception...",
        systemInstruction = "You are an Android 16 & Web3 debugging specialist. Diagnose root causes cleanly, list concrete verification commands, and avoid speculative workarounds."
    ),
    DOCS_GEN(
        id = "docs_gen",
        label = "Docs Gen",
        promptPlaceholder = "Request API docs, security runbooks, or Garcia Sounds release notes...",
        systemInstruction = "You generate crisp, accurate engineering documentation, API specs, and release notes for ANIKA INCORPORATED and Garcia Sounds."
    ),
    BUILD_PLANNING(
        id = "build_planning",
        label = "Build Plan",
        promptPlaceholder = "Plan APK/AAB release milestones, Base Sepolia -> Mainnet rollout, or QA gates...",
        systemInstruction = "You are an engineering release manager. Create actionable milestone plans separating verified build steps, on-device Motorola XT2513V QA checks, and Base Sepolia testnet gates before Base Mainnet promotion."
    )
}

data class DeviceHardwareProfile(
    val deviceModel: String = "Motorola moto g (2025) · XT2513V",
    val androidVersion: String = "Android 16 (API 36)",
    val compileTargetSdk: String = "compileSdk 36 · targetSdk 36 · minSdk 24",
    val cpuAbi: String = "ARM64 (arm64-v8a)",
    val storageSpec: String = "64 GB Internal Storage",
    val kernelSpec: String = "Linux 5.15.189 (Owner Reported)",
    val companyName: String = "ANIKA INCORPORATED",
    val productName: String = "ANIKA Mobile AI Studio",
    val audioDivision: String = "Garcia Sounds"
)

enum class AcceptanceState(val label: String) {
    IMPLEMENTED("IMPLEMENTED"),
    PENDING("PENDING"),
    FAILED("FAILED")
}

data class AcceptanceCheckItem(
    val id: String,
    val component: String,
    val state: AcceptanceState,
    val detail: String,
    val verificationNote: String
)

object AiStudioEngine {

    val hardwareProfile = DeviceHardwareProfile()

    fun buildContextualPrompt(
        mode: AiStudioMode,
        userPrompt: String,
        activeProjectName: String?,
        activeNetworkLabel: String,
        assetCount: Int,
        wavExportCount: Int
    ): String {
        val projectLine = activeProjectName?.takeIf { it.isNotBlank() } ?: "ANIKA Mobile AI Studio Core"
        return buildString {
            appendLine("[Context]")
            appendLine("Target Device: ${hardwareProfile.deviceModel} | ${hardwareProfile.androidVersion} | ${hardwareProfile.cpuAbi}")
            appendLine("Workspace Project: $projectLine | Active Chain: $activeNetworkLabel")
            appendLine("Local State: $assetCount IP asset(s) in Room, $wavExportCount local Garcia Sounds WAV export(s)")
            appendLine("Mode: ${mode.label}")
            appendLine()
            appendLine("[Instructions]")
            appendLine(mode.systemInstruction)
            appendLine()
            appendLine("[Request]")
            append(userPrompt.trim())
        }
    }

    fun getAcceptanceMatrix(
        isFirebaseSignedIn: Boolean,
        appCheckReady: Boolean
    ): List<AcceptanceCheckItem> = listOf(
        AcceptanceCheckItem(
            id = "android_foundation",
            component = "1. Native Android 16 / SDK 36 Foundation",
            state = AcceptanceState.IMPLEMENTED,
            detail = "Kotlin + Jetpack Compose M3 adaptive UI (NavigationBar/NavigationRail), Room v4, ViewModel + StateFlow, Motorola XT2513V hardware profile.",
            verificationNote = "Compiled with compileSdk 36 / targetSdk 36."
        ),
        AcceptanceCheckItem(
            id = "garcia_audio_engine",
            component = "2. Garcia Sounds MP3 -> PCM -> WAV Engine",
            state = AcceptanceState.IMPLEMENTED,
            detail = "Zero-permission SAF MP3 picker, MediaExtractor + MediaCodec PCM16 decode, 44.1/48 kHz resampler, Mono/Stereo mixdown, progress/cancel, FileProvider Share, strictly local-only storage.",
            verificationNote = "DSP/WAV unit tests + Robolectric export intent tests."
        ),
        AcceptanceCheckItem(
            id = "gemini_ai_logic",
            component = "3. Google Gemini via Firebase AI Logic + App Check",
            state = AcceptanceState.IMPLEMENTED,
            detail = "gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL), 6 AI Studio modes, streaming output, Room-persisted conversation history, zero embedded API keys.",
            verificationNote = if (appCheckReady) "App Check initialized in MainActivity before setContent." else "Requires App Check debug/reCAPTCHA runtime token."
        ),
        AcceptanceCheckItem(
            id = "firebase_auth_firestore",
            component = "4a. Firebase Auth, Firestore, Rules & Audit Logs",
            state = AcceptanceState.IMPLEMENTED,
            detail = "Google Sign-In (Credential Manager), per-user /users/{uid}/ isolation for profiles, vault_assets, workspace_projects, transactions, split_agreements, and immutable audit_logs.",
            verificationNote = if (isFirebaseSignedIn) "Google session active; rules tested against emulator & deployed." else "Rules deployed; sign in with Google at runtime to sync."
        ),
        AcceptanceCheckItem(
            id = "base_sepolia_workspace",
            component = "4b. Base Blockchain Workspace (Sepolia 84532 & Mainnet 8453)",
            state = AcceptanceState.IMPLEMENTED,
            detail = "Isolated Base Sepolia (84532) default testnet & Base Mainnet (8453) switch, Solidity editor & static security analyzer, ABI selector parser, read-only RPC eth_getCode/eth_call, explicit human approval deployment gate (no private keys in Firestore).",
            verificationNote = "Solidity analyzer, ABI Keccak-256 selector & deployment gate unit tested."
        ),
        AcceptanceCheckItem(
            id = "cloud_storage_manual",
            component = "5. Firebase Cloud Storage Bucket (Explicit Upload Only)",
            state = AcceptanceState.PENDING,
            detail = "Not auto-provisionable via AI Studio automated RPC. Audio remains strictly local per Section 2.",
            verificationNote = "Pending manual Firebase Console Storage initialization if explicit cloud audio backup is later desired."
        ),
        AcceptanceCheckItem(
            id = "device_adb_verify",
            component = "6. Physical Motorola XT2513V Device Install & MediaCodec QA",
            state = AcceptanceState.PENDING,
            detail = "Cloud build container has no physical ADB bridge or XT2513V attached.",
            verificationNote = "Pending user APK install on XT2513V per ANDROID_BUILD_AND_DEVICE_GUIDE.md."
        ),
        AcceptanceCheckItem(
            id = "release_aab_keystore",
            component = "7. Release AAB Signing Keystore Environment Variables",
            state = AcceptanceState.PENDING,
            detail = "Release signingConfig reads KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD from CI/developer environment.",
            verificationNote = "Debug APK verified cleanly; supply upload keystore env vars to run bundleRelease."
        )
    )

    fun buildInstallationGuideMarkdown(): String = """
        # ANIKA Mobile AI Studio — Build & Motorola XT2513V Install Guide
        - Target Hardware: Motorola moto g (2025) XT2513V (Android 16 · API 36 · ARM64 · 64 GB)
        - Package ID: com.aistudio.anikanexus.osckyd
        - Build Debug APK: `gradle :app:assembleDebug`
        - Output APK: `app/build/outputs/apk/debug/app-debug.apk`
        - Build Release AAB (with upload keystore env vars): `gradle :app:bundleRelease`
        - Firebase Project: gen-lang-client-0554885419 (Firestore + Auth + AI Logic + App Check provisioned)
        - Cloud Storage Note: Audio stays strictly local unless Cloud Storage is manually enabled in Firebase Console.
    """.trimIndent()
}
