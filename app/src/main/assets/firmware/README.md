# UEFI firmware goes here

Expected files (fetched by `scripts/fetch-firmware.sh`, not committed as
binary blobs):

- `QEMU_EFI_CODE.fd`, `QEMU_EFI_VARS.fd` — edk2 QEMU_EFI firmware for the `ARM64_VIRT` profile.

Run `scripts/fetch-firmware.sh` once before building, or let CI produce them.
