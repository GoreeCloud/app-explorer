# App Explorer — IMPLEMENTED FEATURES

Document revision: rev.2 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T14:49:07+00:00 | Status: Documentation-only plan | Location: docs/IMPLEMENTED FEATURES.md

No application code, runtime, APK, repository sync, installation engine, integrated service or release has been verified. This is a documentation-only planning baseline. The separate App Store and APK Installer implementations are not App Explorer implementation evidence. Any subsequent feature entry must cite the exact revision, tests, supported platform and known gaps; distinguish source admission, build, installation, deployment and live behavior.

## Development reference probe
The host-only JDK EntryProbe validates the signed entry.json payload using JarFile verification and the SHA-256 certificate pin; rejects unexpected/duplicate members, missing payload, unsigned/tampered payload, invalid/wrong pin, oversized entry, symlink and truncated input. Twelve synthetic tests passed locally using JDK 21, compiled for Java 17. Six live entry signatures matched published pins; see [evidence](ENTRY-PROBE-EVIDENCE.md). No Android engine, index verification, persistent trust, APK verification, install, release or deployment.
