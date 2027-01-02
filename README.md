# GoreeCloud App Explorer

Document revision: rev.13 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T08:13:05+00:00 | Status: Development | Location: README.md

A native, decentralized Android client for discovering, verifying, downloading and managing third-party applications from F-Droid-compatible repositories. Target: 15 curated independently qualified sources enabled for discovery, optional developer release adapters, offline search, signer-aware updates and transparent provenance. Independent of GoreeCloud App Store. Kotlin + Jetpack Compose; GC UI and Material 3 Expressive. No required account, advertising or paywalls. **Development only. No release.** An [Android preview](android/README.md) exists since January 2, 2027: it reads 15 signed sources, shows and searches their apps, and hands a checked file to Android. The tools below are the host reference it was built from. Apache-2.0 original work; no third-party code imported. See [roadmap](docs/ROADMAP.md), [planned features](docs/PLANNED%20FEATURES.md), [trust policy](docs/REPOSITORY-TRUST-POLICY.md) and [security](SECURITY.md).

## Host trust probe (development only)
Compile: `javac --release 17 -d build tools/trust/EntryProbe.java`. Run: `java -cp build org.goreecloud.appexplorer.tools.EntryProbe LOCAL_ENTRY_JAR EXPECTED_SHA256_CERT_PIN`. Use a bounded, private, immutable local file and an independently established repository certificate pin. A success receipt authenticates only entry.json bytes, not the JSON schema, timestamp, index or APK. Test with `python3 tests/test_entry_probe.py`. No app or Android integration.

## Catalog bytes verification (host development only)
After compiling EntryProbe, run `python3 tools/trust/catalog_probe.py build LOCAL_ENTRY_JAR EXPECTED_SHA256_CERT_PIN LOCAL_INDEX_JSON`. The tool verifies the signed entry before interpreting descriptors; requires exact length and SHA-256, limits metadata age, and optionally compares the caller's trusted previous timestamp and entry digest. A diff requires `--diff-from` and matching previous timestamp/digest; the diff bytes are verified, not applied. It does not parse or admit the full catalog, persist trust, download, install, or constitute an Android app. Use only private immutable local inputs. Run both synthetic suites: `python3 tests/test_entry_probe.py && python3 tests/test_catalog_probe.py`.

## Private offline catalog store (development only)
Create an owner-only working directory, compile EntryProbe as above, then run `python3 tools/trust/catalog_store.py PRIVATE_DIR/catalog.sqlite init`. Explicitly enroll a source using `enroll SOURCE_ID EXPECTED_SHA256_PIN`, import signed full snapshots using `ingest SOURCE_ID CLASSES ENTRY_JAR INDEX_JSON`, and inspect freshness with `status`. The store keeps raw authenticated bytes and separate package/version/signer rows per repository. No automatic pin rotation, no network download and no APK installation. It is a host reference, not production Android code. Run `python3 tests/test_catalog_store.py`.

## Incremental and offline discovery reference
Development schema v2 requires a new private database (v1 is refused; no migration or deletion). Rebuild using independently authenticated full snapshots. Apply an authenticated publisher diff with `ingest SOURCE_ID CLASSES ENTRY_JAR DIFF_JSON --diff` only when its signed base timestamp matches the stored snapshot. Inspect via `search QUERY` (localized names and IDs; maximum 30 default rows) or `variants PACKAGE_ID` (up to 500 source-specific release rows). Signed full hash and reconstructed local snapshot hash are distinct. Live publisher diffs are verified since checkpoint 10. Search results are untrusted display metadata, not verified APKs. No Android app or release.

## Host APK identity probe
Use `python3 tools/trust/apk_probe.py DATABASE SOURCE PACKAGE SHA256 APK SDK_BUILD_TOOLS`. Verifies fresh catalog lookup, exact size/digest, Android SDK apksigner verification and declared signer set, and AAPT2 package/version identity on an isolated private copy. No installation or execution; host reference only.

The development APK verifier now emits a versioned local Trust Passport receipt bound to the catalog revision and expiry, actual APK identity and observed permission qualifiers. See [evidence](docs/TRUST-PASSPORT-EVIDENCE.md). It does not authorize installation.

## Repository Sentinel and Permission Delta (host reference)
New scratch stores use schema v3. Preserve a verified v2 backup before explicit `catalog_store.py DATABASE migrate-v2`. Use `hold SOURCE` and `ingest SOURCE CLASSES ENTRY_JAR INDEX_JSON --recover` only after operator review; a fresh authenticated full catalog is required, not proof of endpoint repair. `source_fetch.py DATABASE SOURCE PACKAGE SHA256 SDK_BUILD_TOOLS` supports the two explicitly bound sources (F-Droid and Guardian); temporary fallback only, size/digest mismatch holds the source. `permission_delta.py BEFORE_RECEIPT AFTER_RECEIPT` compares trusted local observations, never authorizes installation. [Evidence](docs/SENTINEL-DELTA-EVIDENCE.md).

## Checkpoint 08 — all provisional origin sets and update review
The host source_fetch.py now has 15 explicit source/pin origin sets, superseding the two-source scope above. Use `python3 tools/trust/update_guard.py DATABASE fusion PACKAGE` or `review LOCAL_RECEIPT` for signer-separated release groups and conservative update-candidate review. No install authorization. [Evidence](docs/ORIGIN-UPDATE-GUARD-EVIDENCE.md).

## Strict ADM integration (host development)
Use `python3 tools/trust/adm_download.py DATABASE PRIVATE_WORKSPACE SOURCE PACKAGE SHA256 SDK_BUILD_TOOLS REVIEWED_ADM_BINARY ADM_BINARY_SHA256` with a reviewed strict-size candidate from [UCLI PR #97](https://github.com/GoreeCloud/UCLI-tools/pull/97). Private job key binds exact catalog and binary; all output must pass SDK identity verification. See [evidence](docs/ADM-DOWNLOAD-EVIDENCE.md). No install authorization.

## Catalog synchronization (host development)
Run `python3 tools/trust/catalog_sync.py DATABASE CLASSES all` with an enrolled private store, or name single sources; `all` means the 15 defaults, without optional ones. Sources not updated in 30 days are not shown in search. It downloads the signed entry, then the publisher's diff, and the full catalog only if needed. `--confirm` also compares the result with the full catalog. `--recover` re-authenticates a held source after review. The exit code is 1 if any source was refused. Test with `python3 tests/test_catalog_sync.py`. See [evidence](docs/CATALOG-SYNC-EVIDENCE.md). No app or installation.
