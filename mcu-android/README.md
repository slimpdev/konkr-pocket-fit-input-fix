# KONKR MCU Flasher · Community Edition

**0.1.0-alpha · test builds only · physical installation and rollback locked**

This unofficial Android app prepares the v8.1 Alpha 6 SPI stability fix for the KONKR Pocket FIT Elite with a KR02 B controller. The two-byte change runs inside the controller. It applies no Android input filter and could affect controller behavior under both Android and Linux. The existing [Input Fix](../README.md) is a separate project with different risks.

**A failed MCU write can disable the controller.** The previous desktop workflow was tried on one handheld. The Android workflow has no physical validation. Do not enter the bootloader for this test build.

## Try the test build

1. Read the [compatibility matrix and installation guide](docs/Installation.md). All app text is in English.
2. Select **Check compatibility**. A blocked status is expected. On the exact reference platform this requests the vendor root identity and tests a helper with empty input. It never requests a firmware write.
3. Use **Test controller** and follow the [calibration guide](docs/Calibration.md). You can do this without root.
4. If you have an authorized original, import it through the system picker. Keep a separate private backup. The app creates and checks Alpha 6 locally. Neither image ships with the app.

See [Recovery](docs/Recovery.md), [FAQ](docs/FAQ.md), [Technical research](docs/Research.md), [Build and test](docs/Build.md), [Security](SECURITY.md), [Changelog](CHANGELOG.md) and [release gates](CODEX-NEXT.md).

## Support Development

**Enjoying KONKR MCU Flasher?**

This project is free and open source, developed independently for the KONKR community. If it helped fix your controller, consider supporting its development.

Support is entirely voluntary. Every feature and firmware operation is free. There are no ads, trackers, payment SDKs or donation prompts. The optional **Support development** link stays hidden on the home screen and in About until the author supplies a verified HTTPS address in [Config.java](src/dev/slimp/konkrmcu/Config.java). It opens outside the app.

The [MIT license](../LICENSE) covers project code. No vendor firmware distribution rights are implied.
