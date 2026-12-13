# Installation guide and compatibility matrix

| Check | Required for a future write | Current status |
|---|---|---|
| Product | Pocket FIT Elite, device PocketFITElite | Exact match required |
| Platform | SM8750P, sun, arm64-v8a | Checked before the vendor probe |
| Android build | 01.00_20260409_private_user | Other builds blocked |
| Controller | Working 4001:0428, physical KR02 B | Hardware revision unverified |
| Root | Vendor xsu, uid 0, u:r:xsud:s0 | APK access unverified |
| UART | /dev/ttyHS1, free, exclusive, matching termios | No physical APK test |
| Power | USB or AC, at least 60%, confirmed awake before authorization | Tested with mocks |
| Recovery | Verified vendor path and original stock v8 | Pending on target |
| Prior session | Resolved ticket, no concurrent updater | Required |
| Mobile bootloader sequence | Verified with the screen off and no writes | Pending |

KR02 AB, non-Elite Pocket FIT, other AYANEO devices and unknown variants are excluded. A cached version, input ID, image hash or platform alone cannot establish MCU identity. The app never reports the installed firmware based on these values.

## Local installation

1. Obtain the APK and SHA256SUMS from the same **MCU Android** test run. Compare the SHA-256 before installation. Test keys differ between independent builds. Back up stock and diagnostics before changing builds. Never uninstall or clear data with an unresolved session.
2. Open the APK from Files. If Android asks, allow installation for this file source and revoke that allowance afterwards. The app uses a separate package, dev.slimp.konkrmcu. No PC or ADB is required to use it.
3. Start with **Test controller**. Then run **Check compatibility**. Record only the listed failures. If xsu is unavailable, stop there. Do not modify the OS or install a root framework.

## Obtaining the original

Request the original **Pocket FIT Elite KR02 B controller firmware version 8** from AYANEO support or use your own authorized backup of its update package. Ask for the exact B payload and recovery instructions. A current updater may offer a different version. The factory Android image and the cached version number are not reliable sources. No verified public v8 download or dependable on-device cache was found.

Use **Import original firmware** to select the original file (usually dfu_update_b_kr02.bin) or a small unencrypted ZIP containing the exact unmodified file. For a larger package extract the vendor payload locally first. ZIP inspection stops at 512 entries or 32 MiB of input or expanded data. No archive paths are written to disk. Renaming a different file cannot make it valid.

The accepted image has 58,568 bytes and SHA-256 `fd48a4b0852e3f888874cf1acce4ca2cfd7225ad3b40581e144d69a6a9f1e3cd`. The app stores it privately and verifies the derived image before allowing export. Use **Back up original stock v8** to preserve your copy outside app storage. Never post either image publicly.
