# App Explorer — IMPLEMENTED FEATURES

Document revision: rev.13 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T08:13:05+00:00 | Status: Development | Location: docs/IMPLEMENTED FEATURES.md

**No release.** There is a development preview for Android and a host reference. Nothing here is a Candidate or Stable, and no source is production-qualified. The separate App Store and APK Installer implementations are not App Explorer evidence.

## Development reference probe
The host-only JDK EntryProbe validates the signed entry.json payload using JarFile verification and the SHA-256 certificate pin; rejects unexpected/duplicate members, missing payload, unsigned/tampered payload, invalid/wrong pin, oversized entry, symlink and truncated input. Twelve synthetic tests passed locally using JDK 21, compiled for Java 17. Six live entry signatures matched published pins; see [evidence](ENTRY-PROBE-EVIDENCE.md). No Android engine, index verification, persistent trust, APK verification, install, release or deployment.

## Checkpoint 02 — authenticated catalog bytes
Host reference now verifies strict entry descriptor fields, duplicate JSON members, expected full/diff file names, SHA-256, exact size, local 128 MiB bound, signed maxAge and local 30-day limit, five-minute future skew, optional caller-supplied baseline and timestamp conflict. 12 existing plus 22 new local tests passed. Ten pinned live entries checked; eight full-index byte receipts passed, two rejected for age. No persistent trust database, actual diff application, parsed package count, Android implementation, APK verification, release or deployment. See [checkpoint evidence](CATALOG-PROBE-EVIDENCE.md).

## Checkpoint 03 — durable host catalog
Explicit pin enrollment and persistent source timestamp/entry digest, SQLite atomic full-snapshot replacement, source-specific application and artifact records with declared signer sets, generic files isolated. 52/52 total local tests. 16 live signed entries, 13 authenticated full snapshots imported into an isolated development database, 6,623 source-package rows, 6,122 distinct package IDs, 19,605 release rows, 181 IDs with more than one declared signer set, one non-APK record; integrity_check ok and no foreign-key violations. Three expired sources refused. No APK artifact or signer itself inspected, no Android client, shipping search or release; no default activation.

## Checkpoint 04 — incremental catalog and local search
Host-only v2 SQLite reference: authenticated signed JSON merge patch applied atomically with package/release/generic-file rows and FTS5 index; verified base timestamp/local raw digest, target signed count and semantic validation, distinct full-index and reconstructed hashes. Same-timestamp full confirmation compares canonical JSON; conflicts rejected, not automatically repaired/quarantined. Localized names and package prefix search, freshness label, bounded variant lookup. 63 tests (12+22+29); 13 authenticated full snapshots reimported; 6,122 distinct IDs, 6,623 searchable rows, 19,605 release rows. 100 warm host searches: median 0.50 ms, p95 0.89 ms; not Android qualification. 18/20 original candidate signatures, five expired, two unverified. No publisher live diff transition, shipping application, installable APK, release or default enrollment. See CATALOG-SEARCH-EVIDENCE.md.

## Checkpoint 05 — revised scope and APK identity probe
Founder reduces default discovery target to 15. All 15 provisional catalogs imported; 6,126 distinct package IDs, 6,627 source rows, 19,633 release rows; integrity ok, zero FK errors. Host APK probe compares exact artifact bytes and actual SDK-verified signer set/package/version with fresh source record. One real F-Droid sample passed; appended-byte negative rejected. Six parser tests added (69 total); no install, production qualification, release or deployment.

Checkpoint 06: one actual APK sample from each of the 15 provisional default sources verified; 515,346,686 total bytes. 80 tests passed locally. Structured Trust Passport receipt includes exact catalog provenance and post-inspection recheck, observed permission qualifiers, explicit unknown evidence and no installation authorization. See [evidence](TRUST-PASSPORT-EVIDENCE.md).

## Checkpoint 07
Host schema v3 with durable repository holds and local event history, explicit full-catalog recovery, held search labels and refusal of normal ingest/APK inspection. Bounded origin-bound artifact acquisition for F-Droid and Guardian with approved fallback on selected delivery failures; completed wrong-size/digest responses hold source. Real Guardian mirror HTTP 404 → primary 200 → verified artifact; manual hold and full recovery demonstrated on migrated copy. Permission Delta compares same package/source/pin/signer set and higher version with distinct hash, preserves unknowns and qualifiers. Three real APK version-pair comparisons passed; Tiny Music Player v2→v3 added READ_EXTERNAL_STORAGE. 101/101 local tests, 21 additional. No production app, source activation, install or release. [Evidence](SENTINEL-DELTA-EVIDENCE.md).

## Checkpoint 08
All 15 provisional source/pin origin sets configured. Live fresh acquisition 14/15 after SimpleX retry; c:geo retry timed out, no hold, prior 15 sample checks retained. Source Fusion groups declared signer sets and preserves origins; Update Guard rejects non-higher versions, same artifact, source/pin/signer changes, held or non-fresh source. Eligible candidates still require actual APK verification. Real Kvaesitso and Tiny Music Player examples; 112/112 local tests (11 added). No install, release or production qualification.

## Checkpoint 09
First-party ADM strict transport candidate and App Explorer host adapter implemented; five new adapter tests. Live F-Droid and c:geo strict acquisitions passed, resolving prior incomplete c:geo transfer. 15/15 successful origin acquisitions across checkpoints 08–09. Full ADM Go tests/vet and strict TLS interrupted recovery passed. No installed binary replacement or native app. [Evidence](ADM-DOWNLOAD-EVIDENCE.md).

## Checkpoint 10 — live catalog synchronization
Host reference only. For each reviewed source it fetches the signed entry, then the publisher's diff, and the full catalog only when no diff applies or the diff fails. First live publisher diff transitions verified, each rebuilt catalog equal to the signed full catalog. All 15 provisional sources refreshed in one run. Unchanged sources cost one signed entry. An update reports added and removed packages and releases, and any signer set not declared before for a known package. Disagreement between a signed diff and the signed full catalog holds the source; only an explicit recovery from the full catalog releases it. 136 local tests (19 new). No application, installation, default activation or release. See [evidence](CATALOG-SYNC-EVIDENCE.md).

## Checkpoint 11
Host reference only. Search, variants and Source Fusion hide sources not updated in 30 days, and status reports whether each source is shown. Optional sources are separate from the 15 defaults. The download ceiling now equals the inspector's 256 MiB, with a time limit that grows with size. 140 local tests. No application or release.

## Android preview 0.1.0-dev.1 — January 2, 2027
Kotlin and Compose, Android 12 and later. Setup, Discover, search with filters, app pages, Library, Updates, Sources, settings, three tips and three animations, from the founder-approved drawings. The engine checks the pinned signature, age and rollback, streams a whole list, and applies publisher differences app by app. Installing uses the App Store installer: exact size and SHA-256, then name, version, signers and permissions, then Android's own question. Daily checks and one notification are optional. See [evidence and limits](ANDROID-EVIDENCE.md).

## Android preview 0.1.0-dev.2 — January 2, 2027
Screenshots on app pages: each is shown only when its hash matches the signed list, and loads when it comes into view. If the chosen source has none, those of another source are shown with its name. An app without any says so.
