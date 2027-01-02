# Catalog synchronization — checkpoint 10

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2027-01-02T00:27:45+00:00 | Status: Host reference only | Location: docs/CATALOG-SYNC-EVIDENCE.md

Author self-review and tests, not an independent review. No application, APK download, installation, default activation, release or deployment.

## What was open
Since checkpoint 04, signed diffs had been applied only to synthetic catalogs. No publisher's own diff had been used, and a diff that contradicts the full catalog was refused but not held.

## Live F-Droid transition
The base was an older signed version, taken from an official mirror that lags behind, and verified with the same enrolled pin. The update itself came only from the reviewed origin.

| Measure | Result |
|---|---|
| Base to target timestamp | 1798641694915 to 1798779729419 |
| Downloaded with diff | 2,127,596 bytes, instead of 82,577,053 for the full catalog (97.4% less) |
| Changes | 36 packages added, 2 removed; 327 releases added, 234 removed; no unfamiliar signer set |
| Rebuilt catalog compared with the signed full catalog | Equal content |
| Repeat with nothing new | 2,600 bytes |
| Peak memory, diff only | 817 MiB |
| Time, diff only, busy shared server | 28 seconds |

## Live transitions from the stored December catalogs
A copy of the checkpoint 08 store was updated with `--confirm`, so every diff result was also compared with the signed full catalog. Source F-Droid was tested separately above.

| Source | Result | Path | Releases added / removed |
|---|---|---|---|
| IzzyOnDroid | Updated, confirmed equal | Diff, 1,139,682 bytes instead of 15,609,342 | 256 / 248 |
| KDE | Updated, confirmed equal | Diff | 4 / 4 |
| SimpleX | Updated, confirmed equal | Diff | 2 / 0 |
| Fedilab | Updated, confirmed equal | Diff | 1 / 0 |
| Guardian | Updated | Full; the mirror lacked the listed diff | 0 / 0 |
| MM20 | Updated | Full; stored version no longer a diff base | 1 / 2 |
| Bitwarden | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| Cryptomator | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| FUTO | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| Molly | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| Session | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| SpiritCroc | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| c:geo | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |
| microG | Unchanged since December; full catalog confirmed equal | Signed entry and full | 0 / 0 |

Guardian's first origin, its mirror, answers "not found" for a diff that the signed entry lists. Its primary origin has the file. The full catalog was used instead, as designed; trying the next origin for a missing diff is a possible saving. MM20 no longer lists the stored version as a diff base.

## All 15 sources in one run
The store from the F-Droid test then accepted the other 14 sources in one run, with F-Droid rechecked as current: 6,760 source-package rows, 6,257 distinct package IDs, 20,006 releases, 502 IDs in more than one source, 181 with more than one declared signer set. Zero holds, integrity check ok, zero foreign-key errors. An immediate second run found all 15 unchanged, downloading 43,633 bytes in 12 seconds.

## Declared licenses
Read from signed catalogs; declarations only. No license field: all five FUTO apps, Session, and one MM20 app. No source link: two F-Droid apps. These need a decision before production qualification.

## Tests
136 passed locally: 12 entry, 22 catalog, 33 store, 17 APK, 17 Sentinel, 11 Guard, 5 ADM and 19 new synchronization tests. The new tests cover diff preference, tampered and missing diffs, origin failover, bad signature, redirect, rollback by a lagging mirror, expiry, truncation, damaged store, contradiction, hold, recovery and unreviewed sources. They are not yet in the hosted workflow. Gitleaks over all 11 commits at e20ee194c44b9c3942ff345c08416ad5bcd2d790 and a Trivy secret scan of the tree found nothing.
