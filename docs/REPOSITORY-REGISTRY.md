# App Explorer — REPOSITORY-REGISTRY

Document revision: rev.12 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T00:36:45+00:00 | Status: Documentation-only plan | Location: docs/REPOSITORY-REGISTRY.md

Founder revision 2026-12-26: I require precisely 15 independently qualified default-enabled discovery sources at initial release (supersedes earlier 20). The provisional list below reflects successful host catalog import, not popularity rank or production trust enrollment.
| # | Provisional default candidate | Intended coverage |
|---|---|---|
| 1 | F-Droid | General FOSS |
| 2 | IzzyOnDroid | Independent developer builds |
| 3 | Guardian Project | Privacy/security |
| 4 | KDE Stable | Productivity/utilities |
| 5 | Molly | Secure messaging |
| 6 | SimpleX | Private communications |
| 7 | Session | Decentralized messaging |
| 8 | Cryptomator | File encryption |
| 9 | Fedilab | Social networking |
| 10 | MM20 Apps | Launchers/utilities |
| 11 | SpiritCroc | Android utilities |
| 12 | c:geo | Geocaching |
| 13 | IronFox | Private web browser |
| 14 | microG | Google services alternatives |
| 15 | Bitwarden | Password management |
Every row is unqualified for production: establish canonical publisher URL, repository index format, independently obtained SHA-256 signing fingerprint, signed live index validation, freshness, package sample verification, maintenance, licensing, mirror and privacy policy. Some candidates may be unavailable, inactive or not independent compatible repos; replace failures with eligible alternatives rather than enabling unverifiable sources. FUTO licensing may be source-available; verify each app. Briar maintenance status requires confirmation. Do not treat F-Droid and developer signing identities as interchangeable. Additional directory target 75–100 qualified entries, no hard limit: microG, Calyx Institute, iodéOS, Shelter, PurpleI2P, FFUpdater, Wind Offline, Netsyms are research candidates; segregate archives/nightlies/OS-specific/unofficial. Enrollment via URL, QR, share, configuration and bundles; no fingerprint inferred from untrusted origin. Official protocol: https://f-droid.org/docs/ ; community directory https://forum.f-droid.org/ .

## First authentication checkpoint
Six candidate entries passed pinned JAR signature verification; 14 remain pending. All twenty remain disabled/unqualified for production. No full index, timestamp, APK or licensing verification yet. See [entry probe evidence](ENTRY-PROBE-EVIDENCE.md).

## Checkpoint 02 — 10 signed entries, 8 full-index byte receipts
F-Droid, IzzyOnDroid, Guardian Project, Molly, SimpleX, KDE Stable, Cryptomator and c:geo passed full-index digest/size/freshness under provisional policy. NewPipe and Thunderbird signatures matched but signed entries were too old; default enrollment remains blocked. Ten other candidates not checked. No fully qualified sources. See [evidence](CATALOG-PROBE-EVIDENCE.md).

## Checkpoint 03
16 pinned signed entries verified; 13 full catalog snapshots imported into private host test store. Briar joined NewPipe and Thunderbird as expired under provisional policy. Fedilab, MM20, FUTO, Session, SpiritCroc passed after generic non-APK support was added. Four pending: LibRetro, Fcitx 5, Funkwhale, Conversations & Ltt.rs. All 20 still require production source qualification, licensing, maintenance, APK samples and Android trust integration. No default activation. [Evidence](CATALOG-STORE-EVIDENCE.md).

## Checkpoint 04
Fcitx 5 plugin repository and Daniel Gultsch (Conversations & Ltt.rs) pinned signatures matched but expired under provisional freshness. LibRetro official directory lists legacy index-v1 and index.jar (2020), no v2 shown; Funkwhale entry fetch returned HTTP 502. 18/20 original signatures, 13 imported, five expired and two unverified; none fully qualified. All original candidates preliminarily investigated. Research seven replacement candidates if these cannot qualify; no silent expiry override. See CATALOG-SEARCH-EVIDENCE.md.

## Checkpoint 05 — founder scope revision
15 defaults, no upper limit on separately qualified optional discovery sources. Original candidates excluded from current default lineup: NewPipe, Thunderbird, Briar, Fcitx 5, Conversations & Ltt.rs (expired), LibRetro (legacy), Funkwhale (failed fetch). Retain historical evidence and allow later optional qualification. microG and Bitwarden both passed independently pinned entry, exact catalog bytes, freshness, semantic import; all 15 provisional catalogs now imported in private host store. microG OS/signature-spoofing compatibility, FUTO/source-available classifications, Bitwarden and Cryptomator licensing/feature boundaries still require review. Zero production-qualified defaults. [Evidence](DEFAULT-SOURCES-15-EVIDENCE.md).

Checkpoint 06: 15/15 provisional sources have one actual APK identity sample verified. Guardian Pages returned 404; manually retried documented primary origin successfully. Seven app rows lack declared license, two lack sourceCode. No source fully production-qualified. [Evidence](TRUST-PASSPORT-EVIDENCE.md).

## Checkpoint 07
All fifteen provisional sources retain authenticated catalog and sample evidence. Host automatic origin-bound acquisition only for F-Droid and Guardian; live Guardian Pages 404 fallback to documented primary passed. No arbitrary metadata URL used and no other endpoints automatically added. Zero production-qualified defaults. [Evidence](SENTINEL-DELTA-EVIDENCE.md).

## Checkpoint 08
15/15 provisional host origin sets configured, 14/15 new acquisition receipts passed; SimpleX bounded retry passed, c:geo HTTP 200 transfer timeout (curl 28), no hold. Prior APK sample checks 15/15 preserved. No production activation. [Evidence](ORIGIN-UPDATE-GUARD-EVIDENCE.md).

## Checkpoint 09
Prior c:geo incomplete acquisition resolved through strict ADM candidate; 51,744,996 exact bytes and signed artifact/manifest identity verified. All 15 have successful origin-bound acquisitions across checkpoints 08–09, not simultaneous refresh. Zero production-qualified defaults.

## Checkpoint 10
All 15 provisional sources synchronized in one run on 2027-01-02 UTC, zero holds. Publisher-declared license fields: absent for all five FUTO apps, for Session and for one MM20 app; source link absent for two F-Droid apps. A declaration is not a license decision. Molly last signed on 2026-12-04 and passes the 30-day limit on 2027-01-03. Zero production-qualified defaults. See [evidence](CATALOG-SYNC-EVIDENCE.md).

## Checkpoint 11 — founder decisions of 2027-01-01
- **FUTO is optional.** It stays reviewed and can be added by a person, but is not a default.
- **IronFox takes its default place.** One private web browser and its nightly channel, declared MPL-2.0 with a source link, at https://fdroid.ironfoxoss.org/fdroid/repo . Pin C5E291B5A571F9C8CD9A9799C2C94E02EC9703948893F2CA756D67B94204F904, read from the project's GitHub and GitLab pages and its own download page. Its publisher advises against F-Droid clients in general, because of concerns about F-Droid itself, and prefers its own download. Neither F-Droid nor IzzyOnDroid carries it in the catalogs checked.
- **Considered instead:** Cromite (GPL-3.0, server answered 502), Collabora Office (no license declared), Breezy Weather and Threema Libre (already in F-Droid), Calyx Institute (aimed at CalyxOS), PurpleI2P (not updated for 66 days).
- **A source not updated in the last 30 days is not shown.** It returns by itself after its publisher's next update. Molly is the next one affected, on 2027-01-03, unless it updates.

One real artifact was acquired from the reviewed origin and verified with SDK Build Tools 36.0.0: org.ironfoxoss.ironfox, version code 2016202986 (arm64), 172,683,759 bytes, SHA-256 731d2adac42f25aa4451d66b945de3cb8184a43dfad19fadbad1178aa384d178, declared and actual signer equal. It was not installed or executed. IronFox is as unqualified for production as the other fourteen.
