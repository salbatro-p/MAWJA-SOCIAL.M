# Original test builds · النسخ الأصلية

[Home](../README.md) · [Checksums](SHA256SUMS) · [Build from source](../docs/BUILD.md)

من الهاتف يمكنك اختيار `originals` في [تشغيل GitHub اليدوي](https://github.com/salbatro-p/MAWJA-SOCIAL.M/actions/workflows/android.yml). راجع [طريقة التنزيل](../README.md) لاستهلاك الحصة وفترة الاحتفاظ.

لاسترجاع ملفات التسليم الأربعة كما هي، شغّل الأوامر التالية من جذر المشروع على Linux أو WSL. ستجد ملف التثبيت الأحدث باسم `build/originals/Mawja-2.0.apk`. تحتاج العملية الأولى إلى مكتبة WebRTC من Maven Central أو نسخة مطابقة في ذاكرة التخزين المحلية.

```bash
make original
(cd build/originals && sha256sum -c ../../releases/SHA256SUMS)
```

| Version | APK | Source ZIP | App version code |
| --- | --- | --- | --- |
| 2.0 | `Mawja-2.0.apk` · 23,221,470 bytes | `Mawja-2.0-Source.zip` · 49,588,104 bytes | 2 |
| 0.1 | [Mawja.apk](0.1/Mawja.apk) · 82,384 bytes | [Mawja-Source.zip](0.1/Mawja-Source.zip) · 34,112 bytes | 1 |

## Integrity and signing

Both APKs use the package ID `org.mawja.offline` and the same **test** certificate. Its SHA-256 fingerprint is `5fd49fa6f313dd65c30651244855b684f6f3814ac3cfc36b14d89dd47ecc0526`. The signing key was absent from the original source packages. It cannot be used here to sign new builds. Keep any existing installation intact when testing a different signer.

```bash
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs build/originals/Mawja-2.0.apk
```

## Storage format

The 0.1 files are small enough to store directly. The two 2.0 packages share the same WebRTC dependency. To avoid storing it twice, the [restore script](../scripts/restore.py) uses an exact copy fetched by [SHA-256](../third_party/README.md).

- `2.0/source.bin` contains the original ZIP bytes around its single stored AAR. The script inserts the AAR at the recorded offset.
- `2.0/mawja.bin` contains the original APK bytes including its signing blocks, excluding only four compressed native payloads. The script regenerates the streams using raw DEFLATE level 6. [Layout](2.0/layout.json) offsets refer to the compact files.
- Both binary fragments are archival data. Never try to install or execute them. The script checks all four hashes before writing the files. A different compression implementation may produce different bytes, in which case recovery stops. Use standard zlib on Linux or WSL.

The restored ZIPs preserve the old directory structure, scripts and guides. Work from the [current source tree](../app/src/main/) for further development. For a future release, preserve these inputs, assign a new version code, record new hashes and prepare a separate, securely signed distribution through the repository's release channel.
