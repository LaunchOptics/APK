#!/usr/bin/env bash
#
# Fetches the UEFI firmware pair the ARM64_VIRT profile boots with and
# places it under app/src/main/assets/firmware/ as:
#   QEMU_EFI_CODE.fd, QEMU_EFI_VARS.fd
#
# Source: Debian's "qemu-efi-aarch64" package, which ships edk2's AAVMF
# firmware (the aarch64 counterpart to OVMF) as AAVMF_CODE.fd / AAVMF_VARS.fd
# — this is the same firmware basically every "QEMU + aarch64 + UEFI" guide
# points at, and it's licensed BSD-2-Clause-Patent (edk2's license), so
# redistributing it is fine; we still don't commit the binary to the repo,
# just fetch it at build time like the QEMU binaries themselves.

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="${ROOT_DIR}/app/src/main/assets/firmware"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "${WORK_DIR}"' EXIT

mkdir -p "${DEST_DIR}"

if [ -f "${DEST_DIR}/QEMU_EFI_CODE.fd" ] && [ -f "${DEST_DIR}/QEMU_EFI_VARS.fd" ]; then
    echo "Firmware already present in ${DEST_DIR}, skipping fetch"
    exit 0
fi

if command -v apt-get >/dev/null 2>&1; then
    echo "Fetching qemu-efi-aarch64 via apt-get download..."
    (cd "${WORK_DIR}" && apt-get download qemu-efi-aarch64)
else
    # Direct .deb download fallback (works on any host with curl/dpkg-deb,
    # e.g. macOS with dpkg installed via Homebrew, or non-apt CI containers).
    # Pin bumped periodically; if this 404s, browse
    # https://packages.debian.org/source/sid/edk2 for the current filename.
    DEB_URL="https://ftp.debian.org/debian/pool/main/e/edk2/qemu-efi-aarch64_2024.02-2_all.deb"
    echo "Fetching firmware package directly from ${DEB_URL}..."
    curl -fL "${DEB_URL}" -o "${WORK_DIR}/qemu-efi-aarch64.deb"
fi

DEB_FILE="$(ls "${WORK_DIR}"/*.deb)"
dpkg-deb -x "${DEB_FILE}" "${WORK_DIR}/extracted"

CODE_SRC="$(find "${WORK_DIR}/extracted" -name 'AAVMF_CODE.fd' | head -1)"
VARS_SRC="$(find "${WORK_DIR}/extracted" -name 'AAVMF_VARS.fd' | head -1)"

if [ -z "${CODE_SRC}" ] || [ -z "${VARS_SRC}" ]; then
    echo "Could not find AAVMF_CODE.fd / AAVMF_VARS.fd in the downloaded package" >&2
    exit 1
fi

cp "${CODE_SRC}" "${DEST_DIR}/QEMU_EFI_CODE.fd"
cp "${VARS_SRC}" "${DEST_DIR}/QEMU_EFI_VARS.fd"

echo "Firmware written to ${DEST_DIR}/QEMU_EFI_{CODE,VARS}.fd"
