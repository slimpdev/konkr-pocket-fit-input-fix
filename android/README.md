# KONKR Input Fix for Android — 0.1.1-alpha

**Experimental community software. Hardware testing required before a stable release.**

This Android app is separate from the existing Linux/InputPlumber filter. It targets only the exact tested Pocket FIT Elite Android kernel `6.6.82-android15-8-maybe-dirty-4k` and stock module SHA-256 `31ef3470afc8c614c29d3e94b80b22fc2726728708a6aeb869f4a678be599ecf`. Other models, firmware versions and kernel builds are rejected.

- Phantom button fix: the tested v1 transformation drops valid-signature frames whose button mask is 0x454F, preserving the previous input state. A genuine simultaneous combination with this exact mask is also dropped.
- Optional right-stick guard: an **unvalidated-on-hardware** narrow heuristic for RX collapsing near zero and RY resembling the preceding raw RX. It holds only the previous right-stick axes for one accepted frame at most, leaves button and trigger states alone, and does not debounce R3. Legitimate fast movements can still be affected. Off by default.
- Uses the vendor xsu backend, if available to the app. No Magisk installation, flashing, MCU writes, remounting or auto-start. Reboot restores the original module. The app attempts stock rollback if insertion or binding fails. Do not use during gameplay.
- The module is patched locally from the user's stock file. No vendor module or firmware is bundled. Patcher.java and spike-guard.S document the changes.
- Runtime module replacement and xsu access from this APK have **not** yet been verified on hardware. If root or compatibility checks fail, no swap is attempted.
- Close games, check compatibility, apply phantom-only first, follow the mandatory on-screen prompt to cycle the screen using the physical power button, verify all buttons/axes/rumble. Enable the spike guard separately and test. Reboot or use Restore stock if anything fails. R3 diagnosis remains pending.

## Download

[GitHub Releases — APK and SHA256SUMS](https://github.com/slimpdev/konkr-pocket-fit-input-fix/releases). This is a public test build, not a verified stable APK. The initial manual phantom patch was tested on one Elite; the installer and optional guard still need device tests.

## Build

Install Android SDK platform 35, build-tools 35.0.0 and Java 17+, then run `bash android/build.sh`. CI uploads an APK and SHA-256 checksum under Actions. A public prerelease is also published from the default branch. The alpha is signed with a disposable CI key: uninstall before installing a build signed with a different key. Do not treat it as a stable release. A permanent release signing key must be configured separately.

## Research

The raw nine-word frame contains buttons, four axes, triggers and signature 4159 414E 454F. Captured frames contained 454F in the button field while the signature was intact. The optional heuristic was derived from five matching one-frame excursions in an input trace; raw frames for those excursions were not captured, so their exact cause is unconfirmed. The raw XInput Y value is bitwise inverted by the driver. The guard checks |new RX| <= 512, |previous RX| and |previous RY| >= 8192, |new raw RY - previous raw RX| <= 2048, and |new raw RY - previous raw RY| >= 16000. A module-local one-byte flag ensures the following accepted frame is never held by this guard.

## Support

All fixes are free and open source. Donation links are pending maintainer configuration; no payment is required. Please report issues through this repository.
