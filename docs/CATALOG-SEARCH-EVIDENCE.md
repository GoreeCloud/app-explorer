# Catalog search and synchronization evidence — checkpoint 04

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T21:18:04+00:00 | Status: Host reference only | Location: docs/CATALOG-SEARCH-EVIDENCE.md

New candidate research and probes, 2026-12-26 UTC:

| Source | Base URL | Published or candidate pin | Finding | Signed timestamp UTC | Entry SHA-256 |
|---|---|---|---|---|---|
| Fcitx5 | https://f5a.torus.icu/fdroid/repo | 5D87CE1FAD3772425C2A7ED987A57595A20B07543B9595A7FD2CED25DFF3CF12 | Signature matched; expired | 2026-10-25T04:29:01+00:00 | 14e7164786443a1a27982d5f593137f5c880cae770cd87568cc19b003693d683 |
| Gultsch | https://gultsch.dev/fdroid/repo | 9C2E57C85C279E5E1A427F6E87927FC1E2278F62D61D7FCEFDE9346E568CCF86 | Signature matched; expired | 2026-11-26T14:21:36+00:00 | a2895a1d00fb03b59724123e73b5985b7db2580a5a5207ed7d3db21bd009d1c4 |
| Funkwhale | https://fdroid.funkwhale.audio | 103063BC7189C91CE727DBF8266B07662518096E1686B6A088253933A3D0788F (community directory only) | HTTP 502; not verified | — | — |

Publisher links: [Fcitx plugin repository](https://f5a.torus.icu/fdroid/repo/), [Gultsch](https://gultsch.dev/fdroid/repo/), [LibRetro directory](https://fdroid.libretro.com/repo/) (legacy files dated 2020; no v2 shown; no signature checked); [community directory](https://forum.f-droid.org/t/known-repositories/721) lists Funkwhale but the entry fetch returned 502. No trust established for these last two. Previous ten plus six signed entries reauthenticated from private captured data. Five expired sources refused, 13 full snapshots imported; no new default source activated.

Validation database: 6623 package rows, 6122 unique IDs, 19605 release rows, 6623 FTS rows, integrity ok and 0 foreign-key errors, 105390080 bytes. Benchmark: 10 public search terms repeated 10 times (100 measured host queries, including connection open/close; local warm cache). Median 0.497 ms, empirical p95 0.885 ms; no mobile latency, memory or cold-start claim.

63 local tests: 12 entry + 22 catalog + 29 store. Synthetic signed diff replacement/removal and full confirmation, contradictory full refusal, corrupted base, wrong base, tampered bytes, semantic failure, transaction rollback, FTS query sanitization, localized search, stale label, old schema refusal. Live full reimport and search benchmark are separate from synthetic diff tests. No live publisher transition, APK download or signature proof. Prior v1 scratch database retained; v2 built separately. No production migration or release.
