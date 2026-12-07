#!/usr/bin/env bash
# ANIKA Nexus — Reproducible Automated Security Pipeline
# Runs Android manifest/secrets/hardware policy checks, all 5 Android JVM security & execution
# acceptance suites, and the standalone Security API Marketplace live HTTP integration tests.
set -euo pipefail

echo "=== [1/3] Android Policy & Hygiene Checks ==="
gradle verifyAnikaManifestPolicy verifyAnikaSecretsHygiene verifyAnikaHardwareReadiness --console=plain

echo "=== [2/3] Android Security & Execution JVM Test Suites ==="
gradle :app:testDebugUnitTest \
  --tests "com.example.MainnetExecutionAndIpAccountingTest" \
  --tests "com.example.AnikaIpLiquidatorAndBulkImportTest" \
  --tests "com.example.NexusSuperBuildAcceptanceTest" \
  --tests "com.example.SecurityIntelligenceCenterTest" \
  --tests "com.example.SecurityExpansion2AcceptanceTest" \
  --console=plain

echo "=== [3/3] Security API Marketplace Backend Live HTTP Tests ==="
python3 -m unittest discover -s backend/security_api_marketplace -p "test_*.py" -v

echo "=== Security Pipeline PASSED ==="
