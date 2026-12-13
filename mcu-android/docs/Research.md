# Technical research

The desktop 0.13.0 experiment targeted a suspected long wait for SPI BSY in the controller. Alpha 6 changes one Thumb instruction at file offset `0x8828` (address `0x08014828`). Bytes `48 43` (muls r0, r1, r0) become `20 20` (movs r0, #32). This limits the wait. No calibration tables, interrupt priorities, sensitivity, RGB, vibration, version field or button logic were patched.

[ST errata sheet, section 2.12.5](https://www.st.com/resource/en/errata_sheet/dm00037591.pdf#page=28) describes an SPI busy flag issue in slave mode. This is a hypothesis. The precise MCU revision, applicability of this erratum and physical BSY timing are unconfirmed.

| 120-second observation | Alpha 4 | Alpha 5 | Alpha 6 |
|---|---:|---:|---:|
| Poll cycles | 20,226 | 23,163 | 21,173 |
| SPI signature errors | 45 | 51 | 0 |
| Shifted EO words | 16 | 27 | 0 |
| Nonzero trigger words without intended presses | 12 | 21 | 0 |
| Unexpected Android RT events | 7 | 8 | 0 |

These are prior measurements on one Pocket FIT Elite during right-stick movement. Poll timing differed. One clean run cannot establish universal compatibility or working trigger travel. The owner also reported normal gameplay under Armada OS after calibration. The Android app itself has not flashed hardware.

## Transport

The ARM64 engine comes from the 0.13.0 package. Each executable accepts a single SHA-256 digest. The Alpha 6 digest is `23b688c47f481ba1128fb61a805c63d131a9853380eaef96dc46b8e81dad0ff3`. Stock uses the [original digest](Installation.md). The app recreates the candidate from the private original. The hardware engine handles exclusive access, marker detection, a 45-second manual authorization window, countdown, 1,010 sequential packets with 58 payload bytes except 46 in the last, full ACK checks, quit and startup. No transport retry occurs.

A detached shell worker owns the engine and files under a root-only ticket directory. The Activity observes the transcript and reconstructs progress. The two layers currently reject physical preparation. Vendor xsu behavior, SELinux, process survival, power management and the mobile transition to bootloader mode still need physical testing.
