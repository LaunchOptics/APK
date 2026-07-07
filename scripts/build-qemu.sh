#!/usr/bin/env bash
#
# Cross-compiles real upstream QEMU (qemu-system-aarch64 + qemu-img) for
# Android using the NDK toolchain, and drops the resulting binaries into
# app/src/main/jniLibs/<abi>/lib*.so where the app expects to find them
# (see QemuBinaryResolver.kt).
#
# This app ships ONE guest profile — a 64-bit ARM "virt" machine — so we only
# build qemu-system-aarch64, not the full QEMU target list. We build it for
# two *host* ABIs: arm64-v8a (phones — where the aarch64 guest can actually
# use KVM) and x86_64 (Chromebooks / the Android emulator, where it always
# falls back to TCG, but should still run).
#
# Building QEMU against Bionic (Android's libc) instead of glibc is a real,
# previously-solved problem — Termux ships working qemu-system-* builds via
# essentially this same recipe (github.com/termux/termux-packages, package
# "qemu"). If a new QEMU release trips over a Bionic quirk that isn't handled
# below (missing symbols, iconv, res_init, etc.), that repository's build
# patches are the first place to look for the fix; this script deliberately
# keeps the QEMU feature set minimal (headless, VNC only, no GTK/SDL/PulseAudio/
# SASL/etc.) specifically to minimize how much Bionic-vs-glibc surface area
# there is to hit in the first place.
#
# Usage:
#   ANDROID_NDK_HOME=/path/to/ndk ./scripts/build-qemu.sh [qemu-version]
#
# Requires: a POSIX host (Linux/macOS), python3, ninja, pkg-config, glib2.0
# dev headers for the *build* machine (used by QEMU's configure/meson probes
# even when cross-compiling), and ~5-10 minutes per ABI.

set -euo pipefail

QEMU_VERSION="${1:-9.1.2}"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="${ROOT_DIR}/.qemu-src"
JNI_LIBS_DIR="${ROOT_DIR}/app/src/main/jniLibs"
ANDROID_API="${ANDROID_API:-26}"

: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to your Android NDK install (e.g. \$ANDROID_HOME/ndk/26.3.11579264)}"
NDK="${ANDROID_NDK_HOME}"

HOST_TAG=""
case "$(uname -s)" in
    Linux) HOST_TAG="linux-x86_64" ;;
    Darwin) HOST_TAG="darwin-x86_64" ;;
    *) echo "Unsupported build host: $(uname -s)" >&2; exit 1 ;;
esac
TOOLCHAIN="${NDK}/toolchains/llvm/prebuilt/${HOST_TAG}"
if [ ! -d "${TOOLCHAIN}" ]; then
    echo "NDK toolchain not found at ${TOOLCHAIN} — check ANDROID_NDK_HOME" >&2
    exit 1
fi

fetch_source() {
    if [ -d "${SRC_DIR}/qemu-${QEMU_VERSION}" ]; then
        echo "QEMU ${QEMU_VERSION} source already present, skipping download"
        return
    fi
    mkdir -p "${SRC_DIR}"
    echo "Downloading QEMU ${QEMU_VERSION} source..."
    curl -fL "https://download.qemu.org/qemu-${QEMU_VERSION}.tar.xz" \
        -o "${SRC_DIR}/qemu-${QEMU_VERSION}.tar.xz"
    tar -xJf "${SRC_DIR}/qemu-${QEMU_VERSION}.tar.xz" -C "${SRC_DIR}"
}

# Maps our Android ABI names to the NDK's clang target triples and the
# jniLibs directory each build's output should land in.
build_for_abi() {
    local abi="$1" triple="$2"
    local clang="${TOOLCHAIN}/bin/${triple}${ANDROID_API}-clang"
    local build_dir="${SRC_DIR}/build-${abi}"

    echo "=== Building QEMU for ${abi} (${triple}) ==="
    mkdir -p "${build_dir}"
    pushd "${build_dir}" >/dev/null

    # QEMU's ./configure cross-compiles fine given an explicit --cc pointing
    # at the NDK clang wrapper (which already bakes in --target=<triple> and
    # the sysroot); --cross-prefix is left empty since clang doesn't use one.
    "${SRC_DIR}/qemu-${QEMU_VERSION}/configure" \
        --cc="${clang}" \
        --cxx="${clang}++" \
        --host-cc=cc \
        --cross-prefix= \
        --target-list=aarch64-softmmu \
        --enable-kvm \
        --enable-tcg \
        --enable-vnc \
        --enable-slirp \
        --disable-vnc-sasl \
        --disable-vnc-jpeg \
        --disable-gtk \
        --disable-sdl \
        --disable-opengl \
        --disable-gnutls \
        --disable-nettle \
        --disable-gcrypt \
        --disable-curses \
        --disable-pulseaudio \
        --disable-alsa \
        --disable-oss \
        --disable-cocoa \
        --disable-spice \
        --disable-libusb \
        --disable-docs \
        --disable-guest-agent \
        --static \
        2>&1 | tee configure.log

    # NOTE: QEMU's configure/meson flag surface shifts between releases, and
    # Bionic occasionally trips a probe that assumes glibc (missing symbols,
    # iconv, res_init/res_9_init...). If configure or ninja fails here, diff
    # against Termux's qemu build recipe (termux/termux-packages, package
    # "qemu") for the patch/flag that release needs — this is a known,
    # previously-solved class of problem, not a dead end.

    ninja qemu-system-aarch64 qemu-img

    popd >/dev/null

    mkdir -p "${JNI_LIBS_DIR}/${abi}"
    cp "${build_dir}/qemu-system-aarch64" "${JNI_LIBS_DIR}/${abi}/libqemu-system-aarch64.so"
    cp "${build_dir}/qemu-img" "${JNI_LIBS_DIR}/${abi}/libqemu-img.so"
    chmod +x "${JNI_LIBS_DIR}/${abi}/libqemu-system-aarch64.so" "${JNI_LIBS_DIR}/${abi}/libqemu-img.so"
    echo "=== ${abi} binaries written to ${JNI_LIBS_DIR}/${abi} ==="
}

fetch_source
build_for_abi "arm64-v8a" "aarch64-linux-android"
build_for_abi "x86_64" "x86_64-linux-android"

echo
echo "Done. Native binaries are in ${JNI_LIBS_DIR}/{arm64-v8a,x86_64}/"
echo "They are gitignored on purpose — see app/src/main/jniLibs/README.md."
