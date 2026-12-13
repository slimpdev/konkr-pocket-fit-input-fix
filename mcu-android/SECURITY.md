# Security and privacy

This test build has no network permission. It uses Android's document picker for local imports and explicit exports. A chosen document provider may synchronize files. Use local storage for private material. The optional support link delegates an HTTPS URL to an external browser. No telemetry, advertising, payment library or automatic upload is present.

The compatibility probe runs only on the reference platform. It checks vendor xsu identity, SELinux context, power, UART ownership and a private staging directory. The helper receives empty input and must fail its image check before opening the UART. The probe creates temporary files under /data/local/konkr-mcu. No OS partition or Android root framework is changed.

Treat root access as privileged. Never run untrusted builds. A compromised OS or root process can tamper with local records. The checks do not protect against a hostile platform. Do not remove the hardware interlocks based on a cached version or a manually entered string.

Report security problems privately to the maintainer using GitHub private vulnerability reporting if enabled. Keep sensitive details out of public issues. Never send firmware, signing material, serial numbers, account data, tickets, raw logs or ADB identifiers. For normal bugs use the MCU report template and inspect every field before submitting.
