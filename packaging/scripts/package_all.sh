#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"

APK_PATH="${1:-}"
OUT_DIR="${2:-${REPO_ROOT}/dist}"

if [[ -z "${APK_PATH}" ]]; then
  for candidate in \
    "${REPO_ROOT}/app/build/outputs/apk/release/app-release.apk" \
    "${REPO_ROOT}/app/build/outputs/apk/release/app-release-unsigned.apk" \
    "${REPO_ROOT}/app/build/outputs/apk/debug/app-debug.apk"; do
    if [[ -f "${candidate}" ]]; then
      APK_PATH="${candidate}"
      break
    fi
  done
fi

if [[ -z "${APK_PATH}" || ! -f "${APK_PATH}" ]]; then
  echo "Error: APK not found. Build first or pass <apk-path> as the first argument." >&2
  exit 1
fi

mkdir -p "${OUT_DIR}"
STAGING_DIR="$(mktemp -d)"
trap 'rm -rf "${STAGING_DIR}"' EXIT

# 1. AOSP / ROM Build Tree
rm -rf "${OUT_DIR}/aosp-tree"
cp -a "${REPO_ROOT}/packaging/aosp-tree" "${OUT_DIR}/aosp-tree"
cp -f "${APK_PATH}" "${OUT_DIR}/aosp-tree/AppScaler.apk"

# 2. Android Kitchen system/
mkdir -p "${STAGING_DIR}/kitchen-system/system/priv-app/AppScaler"
cp -a "${REPO_ROOT}/packaging/kitchen/system/." "${STAGING_DIR}/kitchen-system/system/"
cp -f "${APK_PATH}" "${STAGING_DIR}/kitchen-system/system/priv-app/AppScaler/AppScaler.apk"
rm -f "${OUT_DIR}/AppScaler-kitchen-system.zip"
(cd "${STAGING_DIR}/kitchen-system" && zip -qr "${OUT_DIR}/AppScaler-kitchen-system.zip" .)

# 3. Android Kitchen product/
mkdir -p "${STAGING_DIR}/kitchen-product/product/priv-app/AppScaler"
cp -a "${REPO_ROOT}/packaging/kitchen/product/." "${STAGING_DIR}/kitchen-product/product/"
cp -f "${APK_PATH}" "${STAGING_DIR}/kitchen-product/product/priv-app/AppScaler/AppScaler.apk"
rm -f "${OUT_DIR}/AppScaler-kitchen-product.zip"
(cd "${STAGING_DIR}/kitchen-product" && zip -qr "${OUT_DIR}/AppScaler-kitchen-product.zip" .)

# 4. Magisk / KernelSU / APatch module
cp -a "${REPO_ROOT}/packaging/magisk-module" "${STAGING_DIR}/magisk-module"
mkdir -p "${STAGING_DIR}/magisk-module/system/priv-app/AppScaler"
cp -f "${APK_PATH}" "${STAGING_DIR}/magisk-module/system/priv-app/AppScaler/AppScaler.apk"
rm -f "${OUT_DIR}/AppScaler-magisk-ksu.zip"
(cd "${STAGING_DIR}/magisk-module" && zip -qr "${OUT_DIR}/AppScaler-magisk-ksu.zip" .)

echo "Packaged deliverables in ${OUT_DIR}:"
ls -lh "${OUT_DIR}"
