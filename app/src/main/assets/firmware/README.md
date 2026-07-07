# UEFI firmware goes here

Expected files (fetched by `scripts/fetch-firmware.sh`, not committed as
binary blobs):

- `OVMF_CODE.fd`, `OVMF_VARS.fd` — edk2 OVMF firmware for the `X86_64_PC` profile.
- `QEMU_EFI_CODE.fd`, `QEMU_EFI_VARS.fd` — edk2 QEMU_EFI firmware for the `ARM64_VIRT` profile.

Run `scripts/fetch-firmware.sh` once before building, or let CI produce them.
