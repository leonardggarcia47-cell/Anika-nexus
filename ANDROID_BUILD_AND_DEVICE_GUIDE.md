# ANIKA INC — ANIKA Mobile AI Studio
## Android Build, Signing & Motorola XT2513V Device Guide

### 1. Target Device & SDK Profile
- **Company / Audio Division:** ANIKA INCORPORATED · Garcia Sounds
- **Product:** ANIKA Mobile AI Studio (`Anika Nexus`)
- **Application ID:** `com.aistudio.anikanexus.osckyd`
- **Target Device:** Motorola moto g (2025) · `XT2513V`
- **OS & Kernel Target:** Android 16 (API 36), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, ARM64 (`arm64-v8a`), 64 GB storage, Linux `5.15.189` (owner reported).

---

### 2. Building Debug APK (Local / Test Install)
> Note: Use `gradle` directly in this build container (do not use `./gradlew`).

```bash
gradle :app:assembleDebug
```

- **Verified Output Path:** `app/build/outputs/apk/debug/app-debug.apk`
- Signed automatically using `debugConfig` (`debug.keystore`).

### 3. Building Release AAB (Google Play Distribution)
The release `signingConfig` in `app/build.gradle.kts` reads upload keystore credentials from environment variables so no secrets are stored in source:

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
gradle :app:bundleRelease
```

- **Output Path:** `app/build/outputs/bundle/release/app-release.aab`

---

### 4. Installing & Verifying on Motorola XT2513V
1. Enable **Developer Options** and **USB Debugging** on the Motorola moto g (2025) (`XT2513V`), or transfer `app-debug.apk` directly to Downloads via USB/Nearby Share.
2. On desktop with ADB attached:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. Launch **Anika Nexus** and verify:
   - **AI Studio tab:** Switch across all 6 Gemini engineering modes, create a Workspace Project, and test streaming AI prompts (Firebase AI Logic + App Check).
   - **Audio (Garcia Sounds) tab:** Pick an MP3 via the system document picker (`OpenDocument`), convert to `44.1 kHz` / `48 kHz` and `Mono` / `Stereo` 16-bit PCM WAV, preview playback, test Save-As (`CreateDocument`), and Share via `FileProvider`. Audio stays local on device.
   - **Base Dev tab:** Verify **Base Sepolia (`84532`)** RPC connectivity (`eth_blockNumber`), test the Solidity editor static analyzer and ABI selector generator, run read-only `eth_call` / `eth_getCode`, and toggle **Base Mainnet (`8453`)** only when ready. Confirm explicit human approval is enforced before preparing any deployment plan.
   - **Cloud & Ops tab:** Sign in with Google (`CredentialManager`), verify Firestore per-user cloud sync (`/users/{uid}/...`), and inspect local/cloud Audit Logs.

---

### 5. Firebase & Security Integration Status
- **Provisioned Project:** `gen-lang-client-0554885419`
- **Firestore Database ID:** `ai-studio-android-anikanex-1905fcab-16a1-4cb9-8175-662dabd4d3b6`
- **Provisioned Services:** Firebase Authentication (Google Sign-In), Cloud Firestore (deployed per-user `firestore.rules` + immutable `audit_logs`), Firebase AI Logic (`Firebase.ai`), Firebase App Check (`AppCheckInit`).
- **Pending Manual Console Action:** **Firebase Cloud Storage** bucket setup is not auto-provisioned by the build environment. Audio exports intentionally stay local in app-private storage (`filesDir/garcia_sounds_wav`); if cloud audio backup is desired later, enable Cloud Storage in the Firebase Console and configure matching per-user Storage security rules.
- **Key & Credential Hygiene:**
  - Zero private Gemini API keys are embedded in Android code or APK resources.
  - Zero wallet private keys are stored in Firestore or exposed in the UI.
  - Broad media permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`) are omitted; all file imports use Android SAF / Photo Picker.
