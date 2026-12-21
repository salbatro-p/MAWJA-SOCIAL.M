# Build and run

[Home](../README.md) · [Arabic setup](START-AR.md) · [Original packages](../releases/README.md) · [Test matrix](qa/README.md)

Use a Linux x86-64 machine or WSL2 with the Linux Android SDK. Keep the checkout in the Linux filesystem. This project uses the SDK command-line tools directly. All commands start in the repository root.

## Toolchain

| Target | Requirements |
| --- | --- |
| Archive restore | Bash, GNU Make, Python 3.9+ with standard zlib, curl, sha256sum |
| JVM tests | Bash, GNU Make, JDK 21, curl, sha256sum |
| Android builds | All of the above, unzip, GNU sed, SDK Platform 35, Build Tools 35.0.0 |
| Device testing | Android SDK Platform Tools, an authorized test device or an emulator |

Install the SDK packages in the SDK Manager or run the following with the Android command-line tools on PATH. Adjust the example SDK location to your environment.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
make verify
```

The scripts also accept `BUILD_TOOLS` and `ANDROID_JAR` for custom SDK paths. The first run contacts Maven Central. See [dependency pins](../third_party/README.md) for offline caching. No account, service credentials or public message delivery are needed for the tests.

## Optional GitHub run

The [Mawja Android workflow](../.github/workflows/android.yml) is manual. It has read access to repository contents and does not run on a push or pull request. Runs consume the account's GitHub Actions allowance. Use local commands if you want to avoid that usage.

Open [Actions](https://github.com/salbatro-p/MAWJA-SOCIAL.M/actions/workflows/android.yml), choose **Run workflow** on the trusted `main` branch and select one task.

- `verify` runs the repository checks, JVM tests, application build, probe compilation and lab build. It uploads no APK or signing key.
- `originals` reconstructs and verifies the four original files, then attaches them and their checksums as `mawja-originals` for one day. This is a workflow artifact inside the private project. It does not publish a GitHub Release.

## Choose the right output

| Target | File | Use |
| --- | --- | --- |
| `make original` | `build/originals/Mawja-2.0.apk` | Exact archived 2.0 test build |
| `make build` | `build/Mawja.apk` | Current development code, package `org.mawja.offline` |
| `make lab` | `build/lab/build/Mawja.apk` | Isolated instrumentation app, package `org.mawja.lab` |
| `make device-check` | `build/check.jar` | Compiled Android probe for a test device |

The build creates a disposable local test certificate in `build/local.p12`. The lab uses a separate one under `build/lab/build/`. Their passwords are public defaults for local use. Never reuse either key in production. Deleting a build directory also removes its local key. Keep existing installations and user data intact when certificates differ.

Use a fresh test emulator for the development APK. Run `adb devices` and select the intended device with `ANDROID_SERIAL` when multiple devices are connected.

```bash
adb install -r build/Mawja.apk
adb shell am start -W -n org.mawja.offline/.MainActivity
```

## Lab and troubleshooting

For a two-peer WebRTC smoke test on one emulator, disable the host audio input, then run the following. The lab grants its own test permissions at install time. A connected state alone says nothing about audible audio or geographic reach.

```bash
make lab
adb install -r -g build/lab/build/Mawja.apk
adb shell am start -W -n org.mawja.lab/org.mawja.offline.DeviceLab
adb logcat -s MawjaLab:I
```

- `bash scripts/check-device.sh` pushes the probe to an authorized disposable device and runs it. It prints synthetic test material. Omit keys and packet values from reports.
- On a failed dependency checksum, verify the local file and its origin. Restore a matching cache or redownload from the listed source. The downloader refuses mismatches.
- On an install signature mismatch, switch to an isolated emulator. Avoid uninstalling a device owner's copy.
- `make baseline` compares the current build with the archived 2.0 payload. Use it for this import or to investigate differences. Future intentional changes can change DEX or resources. Use `make verify` for ongoing work.
