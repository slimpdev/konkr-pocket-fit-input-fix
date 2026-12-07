# KONKR Input Fix — Android 0.1.1-alpha

## Changes since 0.1.0-alpha

- Mandatory, non-cancelable screen-cycle dialog after a successful live driver replacement or stock restore (including successful automatic rollback).
- The dialog explains how to turn the screen off and back on using the physical power button. Acknowledgment is manual; the app does not verify the power-button sequence.
- Driver patch logic is unchanged.
- This build uses a different disposable alpha signing key. If upgrading from 0.1.0-alpha, reboot first, uninstall the previous app and install this APK.

Public test build for **KONKR Pocket FIT Elite on stock Android**.

- Phantom multiple-button fix: drops MCU frames with the known erroneous `0x454F` button mask. The manually loaded v1 driver was tested on one Elite.
- Optional right-stick spike guard (off by default): experimental one-frame heuristic. No R3 debounce on Android.
- Checks exact model, kernel and stock module SHA-256 before replacing the live driver.
- Local patching, no vendor binaries included, no firmware flashing, no system partition writes, no automatic boot persistence. Reboot restores the stock driver.
- Compatibility check, restore button and kernel diagnostics.

**Important:** this is a prerelease for testers. The APK's root access and the experimental spike guard have not been verified on hardware. The guard may suppress a legitimate frame. A genuine simultaneous `0x454F` button combination is also discarded. Kernel module replacement can interrupt input or crash the device. Close games before applying; keep the touchscreen/power button available. Check compatibility, apply phantom-only first, cycle the screen, and test controls. Reboot if needed. Other Android versions and the standard Pocket FIT are not supported yet.

Download `KONKR-Input-Fix-alpha.apk` directly below; `SHA256SUMS` contains its checksum. Signed with a disposable alpha key, not a permanent production signing identity. Future updates may require uninstalling the alpha first.

The existing Linux/InputPlumber filter is unchanged. See [README](https://github.com/slimpdev/konkr-pocket-fit-input-fix#readme) and [Android documentation](https://github.com/slimpdev/konkr-pocket-fit-input-fix/tree/main/android).
