# KONKR MCU Flasher — 0.1.0-preview

Experimental unofficial Android app for KONKR Pocket FIT Elite (KR02 B), separate from the Input Fix kernel module. **This preview does not flash, open UART for writing, change power settings or reboot the device.** It checks device/root availability, creates the exact Alpha 6 image locally, exports it, checks a saved transfer log, and explains calibration. No vendor firmware, session logs, serial numbers or signing keys are distributed.

Import your own exact original `dfu_update_b_kr02.bin` (stock v8, 58,568 bytes). Only SHA-256 `fd48a4b0852e3f888874cf1acce4ca2cfd7225ad3b40581e144d69a6a9f1e3cd` is accepted. At file offset 0x8828 (Flash 0x08014828), 48 43 is replaced by 20 20. The candidate SHA-256 is `23b688c47f481ba1128fb61a805c63d131a9853380eaef96dc46b8e81dad0ff3`. This limits SPI slave BSY polling to 32. No input filter or calibration change. Device name/build/cached version are not proof of physical MCU variant. Do not apply to KR02 AB, regular Pocket FIT, other builds or a different MCU.

Candidate tested on one Elite: a 120-second capture had 21,173 cycles and zero detected signature errors or phantom RT events. The owner subsequently reported normal gaming on Armada OS, with calibration reset needed for RT. Universal compatibility and exact hardware cause remain unproven.

## After confirmed flash and reboot

After a confirmed transfer, UART release, reboot and working MCU, test buttons, both sticks and LT/RT. If a stick or trigger fails or has the wrong range, press **LB + RB + D-pad Left + B** together, then retest full range and release. This resets calibration; do not reset a working controller unnecessarily. Never use the combination during transfer or an uncertain session.

## Build and tests

Java 17+, Android SDK platform 35, build-tools 35.0.0, Bash, zip. Run `bash build.sh`; locally signed test APK in build/. The preview signing key is disposable. Android APK build and on-device root access are not verified in this environment. No network permissions.

```bash
mkdir -p build/test
javac --release 8 -d build/test src/dev/slimp/konkrmcu/{FirmwarePatch,TransferReport}.java tests/OfflineTest.java
java -cp build/test OfflineTest
# Optionally use your own original and candidate images and successful log:
java -cp build/test OfflineTest /path/to/stock.bin /path/to/alpha6.bin /path/to/alpha6-final-snapshot.log
```

A saved transfer log is not current device state or Flash readback. The app does not infer a live success from an imported log. See CODEX-NEXT.md for integration and release gates. UI: English and Russian; Chinese localization pending.
