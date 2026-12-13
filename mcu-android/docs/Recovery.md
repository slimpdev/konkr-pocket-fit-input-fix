# Recovery guide

**If transfer status is uncertain, keep external power connected. Do not press Power, retry, reboot, recalibrate, clear app data or launch another updater.** Keep the session intact. A failed controller can leave the handheld without usable game controls.

| What you see | Next step |
|---|---|
| Blocked before preparation | Review compatibility and the original hash. Do not force a different variant. |
| App closed during a managed operation | Reopen it to inspect the same ticket. Never start a second worker. |
| Waiting for authorization | Only a separate confirmation after the expected boot marker can arm the worker. Declining sends no command. Timeout leaves the controller state uncertain. |
| Writing or unknown state | Leave the console alone and keep power connected. Preserve local logs. Seek help from the maintainer and AYANEO before changing anything. |
| Transfer confirmed | This means 1010 ordered block acknowledgments, quit, startup, clean exit and UART release. It cannot verify Flash contents. Follow the approved restart procedure only after those checks. |
| Controller check required | Use the [calibration guide](Calibration.md). Confirm only after the controller works. Previous power settings are restored on confirmed completion. |

## Original firmware

Vendor recovery previously worked on a single unit. Recovery cannot be guaranteed. Ask AYANEO for the appropriate procedure for the exact physical board and state. A stock restore is a separate operation for a working controller with a known state, using the original verified image, the stock-only engine and both confirmations. It is also locked in this build. No automatic rollback, reset, retry or reboot occurs. Android partition backups are not MCU backups.
