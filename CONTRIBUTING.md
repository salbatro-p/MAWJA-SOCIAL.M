# Working on Mawja

[Build](docs/BUILD.md) · [Architecture](docs/ARCHITECTURE.md) · [Test matrix](docs/qa/README.md) · [Privacy](SECURITY.md)

1. Start from `main`. Use a short branch such as `fix/call-timeout` or `docs/device-guide`. Keep changes focused on one problem.
2. Describe the affected route, expected behavior and observed result. Use synthetic data. For a security issue, follow the private reporting path.
3. Add a regression test in [tests](tests/) where practical. Run `make test` for the host suite and `make verify` for Android changes. Record skipped checks separately.
4. For UI work, check Arabic layout, TalkBack labels, large text, Back navigation and permission denial. Attach only sanitized evidence from a test build. For transport work, separate the results for the host, emulator and physical devices.
5. Update user-facing behavior in [the Arabic guide](docs/START-AR.md) or [room tools](docs/RADIO-AR.md). Record meaningful changes in [the changelog](CHANGELOG.md). Keep unshipped features in [the proposed roadmap](docs/ROADMAP.md).
6. Run `git diff --cached --check` and `make audit` before submitting. Preserve existing release bytes and historical evidence. Add new results with a date and the exact commit under test.

Use concise commit titles such as `fix: handle a declined microphone prompt`. State why a dependency changed, its source, digest and any new permissions or external traffic. Keep key stores, exported accounts, developer paths and raw personal data out of the diff.
