# App Explorer — REPOSITORY-REGISTRY

Document revision: rev.5 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T21:18:04+00:00 | Status: Documentation-only plan | Location: docs/REPOSITORY-REGISTRY.md

I require precisely 20 independently qualified default-enabled discovery sources at initial release. The following is the prior plan's curated candidate order, not an audited popularity ranking, a live verification, or proof of a compatible endpoint.
| # | Candidate | Intended coverage |
|---|---|---|
| 1 | F-Droid | General FOSS |
| 2 | IzzyOnDroid | Independent developer builds |
| 3 | Guardian Project | Privacy/security |
| 4 | KDE Stable | Productivity/utilities |
| 5 | NewPipe | Multimedia |
| 6 | Thunderbird | Email |
| 7 | Briar | Decentralized messaging |
| 8 | Molly | Secure messaging |
| 9 | SimpleX | Private communications |
| 10 | Session | Decentralized messaging |
| 11 | Cryptomator | File encryption |
| 12 | Fedilab | Social networking |
| 13 | MM20 Apps | Launchers/utilities |
| 14 | SpiritCroc | Matrix |
| 15 | c:geo | Geocaching |
| 16 | LibRetro | Gaming |
| 17 | Fcitx 5 | Input |
| 18 | Funkwhale | Multimedia |
| 19 | Conversations & Ltt.rs | Messaging/email |
| 20 | FUTO | Multimedia/input |
Every row is unqualified: establish canonical publisher URL, repository index format, independently obtained SHA-256 signing fingerprint, signed live index validation, freshness, package sample verification, maintenance, licensing, mirror and privacy policy. Some candidates may be unavailable, inactive or not independent compatible repos; replace failures with eligible alternatives rather than enabling unverifiable sources. FUTO licensing may be source-available; verify each app. Briar maintenance status requires confirmation. Do not treat F-Droid and developer signing identities as interchangeable. Additional directory target 75–100 qualified entries, no hard limit: microG, Calyx Institute, iodéOS, Shelter, PurpleI2P, FFUpdater, Wind Offline, Netsyms are research candidates; segregate archives/nightlies/OS-specific/unofficial. Enrollment via URL, QR, share, configuration and bundles; no fingerprint inferred from untrusted origin. Official protocol: https://f-droid.org/docs/ ; community directory https://forum.f-droid.org/ .

## First authentication checkpoint
Six candidate entries passed pinned JAR signature verification; 14 remain pending. All twenty remain disabled/unqualified for production. No full index, timestamp, APK or licensing verification yet. See [entry probe evidence](ENTRY-PROBE-EVIDENCE.md).

## Checkpoint 02 — 10 signed entries, 8 full-index byte receipts
F-Droid, IzzyOnDroid, Guardian Project, Molly, SimpleX, KDE Stable, Cryptomator and c:geo passed full-index digest/size/freshness under provisional policy. NewPipe and Thunderbird signatures matched but signed entries were too old; default enrollment remains blocked. Ten other candidates not checked. No fully qualified sources. See [evidence](CATALOG-PROBE-EVIDENCE.md).

## Checkpoint 03
16 pinned signed entries verified; 13 full catalog snapshots imported into private host test store. Briar joined NewPipe and Thunderbird as expired under provisional policy. Fedilab, MM20, FUTO, Session, SpiritCroc passed after generic non-APK support was added. Four pending: LibRetro, Fcitx 5, Funkwhale, Conversations & Ltt.rs. All 20 still require production source qualification, licensing, maintenance, APK samples and Android trust integration. No default activation. [Evidence](CATALOG-STORE-EVIDENCE.md).

## Checkpoint 04
Fcitx 5 plugin repository and Daniel Gultsch (Conversations & Ltt.rs) pinned signatures matched but expired under provisional freshness. LibRetro official directory lists legacy index-v1 and index.jar (2020), no v2 shown; Funkwhale entry fetch returned HTTP 502. 18/20 original signatures, 13 imported, five expired and two unverified; none fully qualified. All original candidates preliminarily investigated. Research seven replacement candidates if these cannot qualify; no silent expiry override. See CATALOG-SEARCH-EVIDENCE.md.
