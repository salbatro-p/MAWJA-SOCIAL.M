# How Mawja routes a message

[Home](../README.md) · [Android manifest](../app/src/main/AndroidManifest.xml) · [Java package](../app/src/main/java/org/mawja/offline/) · [Privacy](../SECURITY.md)

The Android package is `org.mawja.offline`. Its single launcher handles text sharing and extends the room interface. There are two entry paths. The account path uses a signed identity and contact approval. The guest path carries room packets under a shared room key.

```mermaid
flowchart TD
  UI[MainActivity] --> S[Account]
  UI --> G[Guest tools]
  S --> I[Identity and Book]
  I --> R{Known local peer?}
  R -->|Yes| B[Beacon TCP]
  R -->|No| N{Internet enabled?}
  N -->|Yes| H[Relay HTTPS]
  N -->|No| A[Ask or stop]
  G --> E[Room envelope]
  E --> T[Tones]
  E --> L[LAN]
  E --> X[Bridge]
```

## Account path

1. [Identity](../app/src/main/java/org/mawja/offline/Identity.java) creates and validates self-signed cards. Handles can collide. [Book](../app/src/main/java/org/mawja/offline/Book.java) indexes contacts by fingerprint and tracks requests, acceptance, blocking and recent messages.
2. [MainActivity](../app/src/main/java/org/mawja/offline/MainActivity.java) accepts a shared `MWC2.` card, local discovery or exact remote lookup. The public card lifetime in the client is 43,200 seconds. The external service can drop data sooner.
3. [Beacon](../app/src/main/java/org/mawja/offline/Beacon.java) uses UDP 38489 for discovery and TCP 38490 for packets to a discovered peer. A failed local send removes the cached address and reports the failure. It does not silently resend that packet online.
4. With no local address and online mode enabled, [Relay](../app/src/main/java/org/mawja/offline/Relay.java) posts and polls through ntfy.sh over HTTPS. A successful transport response does not confirm that the recipient read the message.
5. [Voice](../app/src/main/java/org/mawja/offline/Voice.java) negotiates audio via the same signalling choices. Audio flows between WebRTC peers. Online mode adds Google STUN. No TURN relay is configured. Leaving the foreground normally ends the call and stops local listeners.
6. [Vault](../app/src/main/java/org/mawja/offline/Vault.java) protects persistent data on the device. [Recovery](../app/src/main/java/org/mawja/offline/Recovery.java) supports a separate account export. The file omits chat history, room keys and pending requests.

## Room path

[RadioActivity](../app/src/main/java/org/mawja/offline/RadioActivity.java) drives the guest tools. [Envelope](../app/src/main/java/org/mawja/offline/Envelope.java) seals a packet before it enters one of three paths.

| Path | Implementation | Boundary |
| --- | --- | --- |
| Audible tones | [Acoustic](../app/src/main/java/org/mawja/offline/Acoustic.java), [Tones](../app/src/main/java/org/mawja/offline/Tones.java), [ReedSolomon](../app/src/main/java/org/mawja/offline/ReedSolomon.java) | 16-FSK audio, 160 UTF-8 bytes per text |
| Local socket | [Lan](../app/src/main/java/org/mawja/offline/Lan.java) | TCP 37461, one receive attempt per listener |
| Carried text | [Bridge](../app/src/main/java/org/mawja/offline/Bridge.java) | Full packet or two different parts of the same set |

The bridge requires someone or something to carry the data. Multiple parts tolerate loss only when two reach the recipient. Room membership is based on a shared key. A key holder can also create messages.

## Where to change the UI

[Art](../app/src/main/java/org/mawja/offline/Art.java) draws the night coast, symbols and profile emblems. Screen layout and states live in the two activity classes. Keep Arabic right-to-left layout, readable controls and microphone refusal paths visible when editing either screen. See the [device matrix](qa/README.md) for acceptance checks.
