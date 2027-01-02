# App Explorer — CHANGELOGS

Document revision: rev.13 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T08:13:05+00:00 | Status: Development | Location: docs/CHANGELOGS.md

## 2026-12-26 — planning baseline
I establish the separate App Explorer product plan, native Android scope, 20-source qualification requirement, security model, signature features, roadmap, integration and testing requirements. This is documentation only; no implementation, upstream import, package, release or deployment.

## 2026-12-26 — host entry verification checkpoint
Added a development-only offline reference probe, synthetic tests and CI; six signed live entry checks. No app or release.

## 2026-12-26 — checkpoint 02
Extended draft host verifier to authenticate full and diff catalog bytes, freshness and optional baseline; 34 tests locally and ten live signature checks, eight full-index receipts. No release.

## 2026-12-26 — checkpoint 03
Add private SQLite host reference store with explicit enrollment, persistent baseline, semantic identity validation, atomic replacement and generic-file isolation. 18 new tests, 52 total. No release.

## 2026-12-26 — checkpoint 04
Add host schema v2 authenticated merge-patch application and atomic FTS5 localized search; bounded source-specific variant lookup. 11 additional tests (63 total). 18 candidate signatures, 13 private imports. No release.

## 2026-12-26 — checkpoint 05
Founder changes defaults from 20 to 15. Add microG and Bitwarden catalog evidence, revise candidate lineup and add host APK identity probe with six parser tests. One real sample verified, modified bytes rejected. No release.

Checkpoint 06: structured local Trust Passport receipts and actual samples from all fifteen provisional sources; 11 added tests (80 total). No release.

## 2026-12-26 — checkpoint 07
Add transactional development v2→v3 migration, source holds/recovery, fixed-origin ephemeral APK acquisition, live Guardian fallback and permission comparison with three live version pairs. 21 additional local tests (101 total). No release.

## 2026-12-26 — checkpoint 08
Expand fixed origin sets to 15, add signer-separated Source Fusion and conservative Update Guard advisory, 11 additional tests (112 total). 14 fresh acquisitions, one transfer timeout. No release.

## 2026-12-27 — checkpoint 09
Reuse UCLI ADM strict transfer candidate; implement catalog-bound host adapter, five new tests, controlled TLS resume and real F-Droid/c:geo success. No release.

## 2027-01-02 — checkpoint 10
Add origin-bound catalog synchronization: signed entry, publisher diff, full fallback, change summary and an honest stale state. Hold a source when its signed diff and signed full catalog disagree. First live publisher diff transitions. 19 additional tests (136 total). No release.

## 2027-01-02 — checkpoint 11
Hide sources not updated in 30 days. Make FUTO optional and add IronFox as a default candidate. Raise the download ceiling from 128 to 256 MiB. Run the synchronization tests in hosted CI. 4 tests added, 140 in total. No release.

## 2027-01-02 — Android preview 0.1.0-dev.1
First Android app, built from the approved drawings. It reads the 15 sources on the phone, with streamed lists and per-app differences, and installs only files that match the signed list. Engine, rules, database and installer tests. The documentation test now expects the honest status of a preview without a release. No release.

## 2027-01-02 — Android preview 0.1.0-dev.2
Screenshots on app pages, with a large view to swipe through. Pictures with spaces or other letters in their names load too, and a picture that failed for lack of a connection is asked for again. Clearing the search field keeps the keyboard. 1 test added. No release.
