# Security and privacy

Mawja 2.0 is an experimental Android build. The 0.1 snapshot is preserved for comparison. Neither build has an independent security audit. Avoid sensitive or emergency communication.

## Reporting a problem

Use an existing private channel to the repository owner. If GitHub offers **Report a vulnerability** in the Security tab, that is also suitable. Send a minimal description, affected version, impact and reproduction steps using a disposable account. Omit contact cards, account exports, identity keys, room codes, private messages, IP addresses and unredacted logcat output. Avoid posting a live vulnerability in a regular issue.

## Data boundaries

- Local visibility, remote networking and public card publication are separate choices. Public profiles disclose the name, handle, emblem and public keys. Turning publication off cannot remove copies already obtained.
- A card is self-signed. Compare the fingerprint through a trusted independent channel. The relay can see traffic metadata. The peer may learn network addresses during direct calls. Text chats do not provide forward secrecy.
- Room keys are shared secrets. Anyone with one can create room messages. Separating a packet into parts adds resilience to loss. Treat all parts as potentially sensitive.
- Store a recovery file and its code separately. The export includes account identity, friends and blocks. It excludes chat history, room keys and pending requests.
- The signing certificate in the archive is for tests. No private signing key belongs in source control, issue attachments or build logs. Keep a separate protected signing plan for any future distribution.

See the [Arabic user guide](docs/START-AR.md), [routing details](docs/ARCHITECTURE.md) and [original package record](releases/README.md).
