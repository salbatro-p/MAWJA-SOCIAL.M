# Dependency ledger

[Build](../docs/BUILD.md) · [Downloader](fetch.sh) · [Bundled notices](../app/src/main/assets/)

| Component | Usage | Location |
| --- | --- | --- |
| [WebRTC Android 150.7871.10](https://repo.maven.apache.org/maven2/io/github/webrtc-sdk/android/150.7871.10/) | Runtime Java and native audio | `third_party/webrtc-150.7871.10.aar` |
| [org.json 20250517](https://repo.maven.apache.org/maven2/org/json/json/20250517/) | JVM tests only. Android supplies its own JSON API | `build/json.jar` |
| IBM Plex Sans Arabic, Medium and Bold | Bundled interface fonts | [app assets](../app/src/main/assets/) |

Run `bash third_party/fetch.sh webrtc` and `bash third_party/fetch.sh json` to populate both caches. For offline use copy preverified binaries to the paths above. Every build that consumes a cache checks its SHA-256. Maven dependencies and temporary downloads stay outside version control.

```text
a7fce0bd117e52e7dcf5f89a8a706ff4b7c03fb54f496fb404a03f87b215e343  third_party/webrtc-150.7871.10.aar
3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796  build/json.jar
```

The archive restorer uses the original WebRTC bytes. Keep that version available separately if the development dependency changes. The app ships the [IBM font licence](../app/src/main/assets/OFL.txt), [WebRTC wrapper licence](../app/src/main/assets/WebRTC-LICENSE.txt), [WebRTC BSD notice](../app/src/main/assets/WebRTC-BSD.txt) and [patent grant](../app/src/main/assets/WebRTC-PATENTS.txt). These notices apply to their respective components. No project-wide distribution licence has been selected.
