# ANIKA INC — Hardware Research & Build Architecture Specification
## Target Platform: Motorola moto g (2025) `XT2513V` · Android 16 (SDK 36)

---

### 1. Verified Target Hardware Profile (`XT2513V`)
| Subsystem | Specification | Engineering Impact on ANIKA Mobile AI Studio |
|---|---|---|
| **SoC / CPU** | MediaTek Dimensity 6300 (`MT6835V`, 6 nm), Octa-core (`2x 2.4 GHz Cortex-A76` + `6x 2.0 GHz Cortex-A55`) | Keep heavy PCM16 WAV DSP & SHA-256 hashing on `Dispatchers.IO` / `Dispatchers.Default`; keep APK ABI-universal in debug for emulator testing while targeting `arm64-v8a` on device. |
| **GPU / Display** | ARM Mali-G57 MC2 · 6.7" 120 Hz IPS LCD (`1604 x 720`) | Render Compose `Canvas` waveform meters smoothly at 120 Hz without main-thread frame drops. |
| **Memory & Storage** | 4 GB LPDDR4X RAM · 64 GB UFS internal (+ microSD expandable) | Enforce strict chunked PCM buffering (avoid loading huge MP3->WAV arrays twice) and monitor live `StatFs` + `ActivityManager.MemoryInfo`. |
| **Audio Path** | Stereo speakers (`tfa98xx` dual amps) + 3.5 mm jack + USB-C / BLE Audio | Native HAL rate is typically `48,000 Hz`. Exporting Garcia Sounds WAVs at `48 kHz` avoids OS sample-rate conversion (`SRC`), minimizing round-trip latency and preserving headroom. |
| **Sensor Array** | `lsm6dso_acc`, `lsm6dso_gyro`, `stk3a5x` (light/prox), `qmc6308` (compass), `icp201xx` (barometer), Goodix side fingerprint | Enumerated live with zero permissions via `SensorManager.getSensorList(Sensor.TYPE_ALL)`. |
| **Power & Thermals** | 5,000 mAh battery · 30W TurboPower · Android 16 ADPF | Poll `PowerManager.getThermalHeadroom(30)` (throttled safely >= 10s apart) + `getCurrentThermalStatus()` to scale down intensive local DSP/AI batch workloads before throttling occurs. |

---

### 2. Android 16 (API 36) Zero-Permission Hardware APIs Implemented
- **ADPF Thermal Headroom (`PowerManager`)**: Uses `getCurrentThermalStatus()` and `getThermalHeadroom(30)` with Android's recommended `NaN`/`0f` support check and threshold heuristics (`> 1.0` severe, `> 0.95` moderate, `> 0.85` light).
- **Audio HAL & Device Routing (`AudioManager` / `AudioDeviceInfo`)**: Reads `PROPERTY_OUTPUT_SAMPLE_RATE`, `PROPERTY_OUTPUT_FRAMES_PER_BUFFER`, and active `AudioDeviceInfo` outputs/inputs (`Speaker`, `Wired 3.5mm`, `USB`, `Bluetooth`).
- **Sensor & Feature Matrix (`SensorManager` / `PackageManager`)**: Discovers all physical sensors, display refresh modes (`Display.supportedModes`), Vulkan feature flags, and battery telemetry (`BatteryManager`).

---

### 3. Build Infrastructure & Verification Pipeline
- **`gradle verifyAnikaHardwareReadiness`**: Validates SDK 36 target configuration, zero prohibited hardware permissions, and ProGuard/R8 rules.
- **`gradle verifyAnikaAll`**: Runs `verifyAnikaManifestPolicy`, `verifyAnikaSecretsHygiene`, `verifyAnikaHardwareReadiness`, and all 55+ JVM & Robolectric unit tests.
- **`./scripts/verify_build_infra.sh`**: Runs full Gradle verification, chain ledger tests (`node --test chain/ledger.test.js`), Debug APK assembly (`:app:assembleDebug`), and computes APK SHA-256 checksums.
