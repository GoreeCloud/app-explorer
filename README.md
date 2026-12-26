# GoreeCloud App Explorer

Document revision: rev.3 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T20:59:48+00:00 | Status: Documentation-only plan | Location: README.md

A native, decentralized Android client for discovering, verifying, downloading and managing third-party applications from F-Droid-compatible repositories. Target: 20 curated independently qualified sources enabled for discovery, optional developer release adapters, offline search, signer-aware updates and transparent provenance. Independent of GoreeCloud App Store. Kotlin + Jetpack Compose; GC UI and Material 3 Expressive. No required account, advertising or paywalls. No runnable application, APK, deployment or release yet. Apache-2.0 original work; no third-party code imported. See [roadmap](docs/ROADMAP.md), [planned features](docs/PLANNED%20FEATURES.md), [trust policy](docs/REPOSITORY-TRUST-POLICY.md) and [security](SECURITY.md).

## Host trust probe (development only)
Compile: `javac --release 17 -d build tools/trust/EntryProbe.java`. Run: `java -cp build org.goreecloud.appexplorer.tools.EntryProbe LOCAL_ENTRY_JAR EXPECTED_SHA256_CERT_PIN`. Use a bounded, private, immutable local file and an independently established repository certificate pin. A success receipt authenticates only entry.json bytes, not the JSON schema, timestamp, index or APK. Test with `python3 tests/test_entry_probe.py`. No app or Android integration.

## Catalog bytes verification (host development only)
After compiling EntryProbe, run `python3 tools/trust/catalog_probe.py build LOCAL_ENTRY_JAR EXPECTED_SHA256_CERT_PIN LOCAL_INDEX_JSON`. The tool verifies the signed entry before interpreting descriptors; requires exact length and SHA-256, limits metadata age, and optionally compares the caller's trusted previous timestamp and entry digest. A diff requires `--diff-from` and matching previous timestamp/digest; the diff bytes are verified, not applied. It does not parse or admit the full catalog, persist trust, download, install, or constitute an Android app. Use only private immutable local inputs. Run both synthetic suites: `python3 tests/test_entry_probe.py && python3 tests/test_catalog_probe.py`.
