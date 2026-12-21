# Verification record · سجل التحقق

[دليل المستخدم](../START-AR.md) · [Build and lab](../BUILD.md) · [Original APKs](../../releases/README.md)

## Import checks · 21 December 2026

| Check | Result | Scope |
| --- | --- | --- |
| Original archive recovery | Passed | Both APKs and both source ZIPs match the supplied files byte for byte |
| Android signatures | Passed | One shared test certificate, v2 and v3 verified on both archived APKs |
| Rebuild from source | Passed | All 14 non-signature APK entries matched, including classes.dex and the four native libraries |
| Room transport | Passed | 6,144 reconstructions, 1,000 correction trials, four clean and 24 impaired synthetic audio cases |
| Social JVM tests | Passed | Identity, backup, directory, requests, messages and 64 simulated signalling payloads |
| Device probe and WebRTC lab | Compiled | Device executable and isolated lab APK built. No new device run |
| Host TCP loop | Skipped | No suitable private IPv4 interface on the build host |

[Raw clean-build log](2.0/evidence/import-2026-12-21.txt) · [Source snapshot](https://github.com/salbatro-p/MAWJA-SOCIAL.M/tree/eac32a78740c9c8051c155347dc8682a31baefe3)

Validated on Linux with JDK 21, Platform 35 and Build Tools 35.0.0. Recovery also passed with zlib 1.3.1 and 1.4. The existing Java 8 source level and deprecated APIs produce compiler warnings. The local development APK uses a new test signer. Re-run with `make baseline` at the unchanged 2.0 baseline.

## Earlier evidence

- [2.0 Arabic report](2.0/README.md) · [raw logs](2.0/evidence/) · [WebRTC before](2.0/evidence/voice-before-fix.txt) · [WebRTC retest](2.0/evidence/voice.txt)
- [0.1 Arabic report](0.1/README.md) · [raw logs](0.1/evidence/)

The earlier Android checks used an emulator. The test relay models ntfy locally. No public contact cards were sent in these import tests.

## Field matrix · awaiting device results

| Setup | Action | Evidence to capture |
| --- | --- | --- |
| Two phones, same Wi-Fi, no internet | Discover, accept, exchange text, call and block | Both directions, receipt timing, failures and device isolation |
| Two phones, separate networks | With consent, publish a disposable profile and request contact | Exact handle lookup, duplicate names, missed requests and expiry |
| Active call | Test mute, speaker, reject, end and background transitions | Audibility in both directions, setup time and resource release |
| Guest tools | Send a short tone packet at fixed distances, then relay any two parts | Attempts, successful recovery, distance, noise and elapsed time |
| Spare device | Restore a test account from a separate file and code | Matching identity, contacts and blocks, expected absence of chat history |

Use disposable data. Record build hash, OS versions, device models, number of attempts and failures. Exclude names, network addresses, keys, messages and full identity cards. No field range, worldwide availability or security audit is claimed.
