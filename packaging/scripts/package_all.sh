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

map_abi_to_arch() {
  case "$1" in
    arm64-v8a) echo "arm64" ;;
    armeabi-v7a) echo "arm" ;;
    x86_64) echo "x86_64" ;;
    x86) echo "x86" ;;
    *) echo "$1" ;;
  esac
}

EXTRACT_RAW="${STAGING_DIR}/raw-libs"
LIBS_DIR="${STAGING_DIR}/privapp-libs"
mkdir -p "${EXTRACT_RAW}" "${LIBS_DIR}"
unzip -q -o "${APK_PATH}" "lib/*" -d "${EXTRACT_RAW}" 2>/dev/null || true
if [[ -d "${EXTRACT_RAW}/lib" ]]; then
  for abi_dir in "${EXTRACT_RAW}/lib"/*; do
    [[ -d "${abi_dir}" ]] || continue
    abi="$(basename "${abi_dir}")"
    arch="$(map_abi_to_arch "${abi}")"
    mkdir -p "${LIBS_DIR}/${arch}"
    cp -a "${abi_dir}/." "${LIBS_DIR}/${arch}/"
  done
fi

# 1. AOSP / ROM Build Tree
rm -rf "${OUT_DIR}/aosp-tree"
cp -a "${REPO_ROOT}/packaging/aosp-tree" "${OUT_DIR}/aosp-tree"
cp -f "${APK_PATH}" "${OUT_DIR}/aosp-tree/AppScaler.apk"

mkdir -p "${STAGING_DIR}/aosp-zip/AppScaler"
cp -a "${OUT_DIR}/aosp-tree/." "${STAGING_DIR}/aosp-zip/AppScaler/"
rm -f "${OUT_DIR}/AppScaler-aosp-tree.zip"
(cd "${STAGING_DIR}/aosp-zip" && zip -qr "${OUT_DIR}/AppScaler-aosp-tree.zip" .)

# 2. Android Kitchen system/
mkdir -p "${STAGING_DIR}/kitchen-system/system/priv-app/AppScaler"
cp -a "${REPO_ROOT}/packaging/kitchen/system/." "${STAGING_DIR}/kitchen-system/system/"
cp -f "${APK_PATH}" "${STAGING_DIR}/kitchen-system/system/priv-app/AppScaler/AppScaler.apk"
if [[ -d "${LIBS_DIR}" && -n "$(ls -A "${LIBS_DIR}")" ]]; then
  cp -a "${LIBS_DIR}" "${STAGING_DIR}/kitchen-system/system/priv-app/AppScaler/lib"
fi
rm -f "${OUT_DIR}/AppScaler-kitchen-system.zip"
(cd "${STAGING_DIR}/kitchen-system" && zip -qr "${OUT_DIR}/AppScaler-kitchen-system.zip" .)

# 3. Android Kitchen product/
mkdir -p "${STAGING_DIR}/kitchen-product/product/priv-app/AppScaler"
cp -a "${REPO_ROOT}/packaging/kitchen/product/." "${STAGING_DIR}/kitchen-product/product/"
cp -f "${APK_PATH}" "${STAGING_DIR}/kitchen-product/product/priv-app/AppScaler/AppScaler.apk"
if [[ -d "${LIBS_DIR}" && -n "$(ls -A "${LIBS_DIR}")" ]]; then
  cp -a "${LIBS_DIR}" "${STAGING_DIR}/kitchen-product/product/priv-app/AppScaler/lib"
fi
rm -f "${OUT_DIR}/AppScaler-kitchen-product.zip"
(cd "${STAGING_DIR}/kitchen-product" && zip -qr "${OUT_DIR}/AppScaler-kitchen-product.zip" .)

# 4. Magisk / KernelSU / APatch module
cp -a "${REPO_ROOT}/packaging/magisk-module" "${STAGING_DIR}/magisk-module"
mkdir -p "${STAGING_DIR}/magisk-module/system/priv-app/AppScaler"
cp -f "${APK_PATH}" "${STAGING_DIR}/magisk-module/system/priv-app/AppScaler/AppScaler.apk"
if [[ -d "${LIBS_DIR}" && -n "$(ls -A "${LIBS_DIR}")" ]]; then
  cp -a "${LIBS_DIR}" "${STAGING_DIR}/magisk-module/system/priv-app/AppScaler/lib"
fi
rm -f "${OUT_DIR}/AppScaler-magisk-ksu.zip"
(cd "${STAGING_DIR}/magisk-module" && zip -qr "${OUT_DIR}/AppScaler-magisk-ksu.zip" .)

echo "Packaged deliverables in ${OUT_DIR}:"
ls -lh "${OUT_DIR}"
