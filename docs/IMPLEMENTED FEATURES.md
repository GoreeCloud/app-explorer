# App Explorer — IMPLEMENTED FEATURES

Document revision: rev.4 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T21:11:11+00:00 | Status: Documentation-only plan | Location: docs/IMPLEMENTED FEATURES.md

No application code, runtime, APK, repository sync, installation engine, integrated service or release has been verified. This is a documentation-only planning baseline. The separate App Store and APK Installer implementations are not App Explorer implementation evidence. Any subsequent feature entry must cite the exact revision, tests, supported platform and known gaps; distinguish source admission, build, installation, deployment and live behavior.

## Development reference probe
The host-only JDK EntryProbe validates the signed entry.json payload using JarFile verification and the SHA-256 certificate pin; rejects unexpected/duplicate members, missing payload, unsigned/tampered payload, invalid/wrong pin, oversized entry, symlink and truncated input. Twelve synthetic tests passed locally using JDK 21, compiled for Java 17. Six live entry signatures matched published pins; see [evidence](ENTRY-PROBE-EVIDENCE.md). No Android engine, index verification, persistent trust, APK verification, install, release or deployment.

## Checkpoint 02 — authenticated catalog bytes
Host reference now verifies strict entry descriptor fields, duplicate JSON members, expected full/diff file names, SHA-256, exact size, local 128 MiB bound, signed maxAge and local 30-day limit, five-minute future skew, optional caller-supplied baseline and timestamp conflict. 12 existing plus 22 new local tests passed. Ten pinned live entries checked; eight full-index byte receipts passed, two rejected for age. No persistent trust database, actual diff application, parsed package count, Android implementation, APK verification, release or deployment. See [checkpoint evidence](CATALOG-PROBE-EVIDENCE.md).

## Checkpoint 03 — durable host catalog
Explicit pin enrollment and persistent source timestamp/entry digest, SQLite atomic full-snapshot replacement, source-specific application and artifact records with declared signer sets, generic files isolated. 52/52 total local tests. 16 live signed entries, 13 authenticated full snapshots imported into an isolated development database, 6,623 source-package rows, 6,122 distinct package IDs, 19,605 release rows, 181 IDs with more than one declared signer set, one non-APK record; integrity_check ok and no foreign-key violations. Three expired sources refused. No APK artifact or signer itself inspected, no Android client, shipping search or release; no default activation.
