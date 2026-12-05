#!/usr/bin/env bash
set -euo pipefail

echo "=== ANIKA INC — Build Infrastructure Verification ==="
echo "Target: Motorola moto g (2025) XT2513V · Android 16 (SDK 36)"

gradle verifyAnikaAll :app:assembleDebug

echo ""
echo "=== Chain Module Offline Tests ==="
node --test chain/ledger.test.js

APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_PATH" ]; then
  echo ""
  echo "=== Debug APK Artifact ==="
  ls -lh "$APK_PATH"
  sha256sum "$APK_PATH"
fi

echo "VERIFICATION COMPLETE"
