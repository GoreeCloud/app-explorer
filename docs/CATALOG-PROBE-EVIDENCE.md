# Catalog probe evidence — checkpoint 02

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T20:59:48+00:00 | Status: Partial verification only | Location: docs/CATALOG-PROBE-EVIDENCE.md

Observed on 2026-12-26 UTC. Fixed HTTPS endpoints, no redirects, bounded downloads (entry 8 MiB; index 128 MiB) and timeouts. Ten entries matched published pins (prior six pins in ENTRY-PROBE-EVIDENCE.md); eight authenticated index-byte receipts passed. Two failed signed-entry freshness before artifact acceptance. The package count is signed descriptor metadata, not a parsed or deduplicated catalog count. No APK retrieved or installed, no default trust activated.

| Source | Signed timestamp UTC | Generator version | Declared index bytes | Declared packages | Catalog byte policy | Signed entry SHA-256 | Declared index SHA-256 |
|---|---|---:|---:|---:|---|---|---|
| F-Droid | 2026-12-23T17:56:33.533000+00:00 | 30000 | 79537131 | 5169 | Pass | d7555d517e26ece0b49a5449be9b0d77010c26911696dd02fa28cb0b5e1fb9ab | 6fb4a8ad167e4279d4aba41fb09e58db11fe513c77b00680b68f6d061a2032ff |
| IzzyOnDroid | 2026-12-25T18:53:06+00:00 | 20002 | 15523342 | 1406 | Pass | f924d44a89e50f24bf587ee46c6436749ae7d51b40f06a7a75e64c0266bc0b40 | 8f2e50a88da2594af1596a95fb3473492b12c858c6e7206c6d966143ddeca869 |
| Guardian Project | 2026-12-26T08:26:04.388000+00:00 | 30000 | 686011 | 15 | Pass | 6a544484e643db1da97a2dfef801af6702dfe47fbfe52823ff8897860dcde845 | 166c0a4007afe9567d821e28ce673a8a1f8b8837c4ac846fd9034d263af5e89d |
| NewPipe | 2026-11-10T09:52:23+00:00 | 20002 | 63798 | 1 | Expired; no catalog acceptance | 1ede88a3b3941b7a7c27a8a6d896d688ab12411d43aa859cac87369f23d4e957 | 1e56c387be64f25ea179fd876eb34c057d370e1c52a6e85edff69fca6afd868f |
| Molly | 2026-12-04T13:14:33+00:00 | 20002 | 29013 | 1 | Pass | 8d911413e9417d1cc90f4b4d25ef9b9abad7db3a410a2aa8efc41662be1e28e0 | 1b329406eec67993734f706f7dd96d19bea225f6f8deecfe28907c347a2f1628 |
| SimpleX | 2026-12-18T15:26:02+00:00 | 20002 | 131697 | 1 | Pass | 01613f6280f6c687f7fa5acf18bf6f77e05380501ff417de033ff3c63da7a220 | 6618fabbe1de9b46b3e88e91e37f88cf770519eae247864cfc34039c28bedd9a |
| KDE Stable | 2026-12-26T14:44:20+00:00 | 20002 | 150082 | 4 | Pass | dc342931504ae7a339ceb06b59ddb3106f3b6dbacf53bcbe663d6203ee9fb645 | 16db179462f1738908619358a3a80386c870265963c2df6d218ab10b6e56d3b0 |
| Thunderbird | 2024-03-12T13:21:30+00:00 | 20002 | 41327 | 1 | Expired; no catalog acceptance | 3bc62803ab63d3ad896b10c43ceddf8323a8cb22ea15e5a2ad37d88caa8c5100 | 96a4682814dd442619664d93e1d2a5e92b352e25c3edabf7f1cc258499cbfe65 |
| Cryptomator | 2026-12-21T12:07:23+00:00 | 20002 | 12752 | 1 | Pass | 7bae919a6bb2ce3ba2f871a0e18c16e88a30b0bd6162530c41250854de8b6c8d | 14a950ff76b681845f9b2ca95e89096293264c4b52379e5b7ba4e567aa99d093 |
| c:geo | 2026-12-24T14:38:07+00:00 | 20002 | 10426 | 1 | Pass | 4eae2ed05a8a5bd6aef1c0608576b4c95b3aa30563a05ebab83a2814dd6d9467 | 2de2115c58ee133adf9cfec26d29193821864ae757fbefab79c145a998dd4491 |

New publisher-sourced pin evidence:

| Source | Base URL | SHA-256 certificate pin | Published page |
|---|---|---|---|
| KDE Stable | https://cdn.kde.org/android/stable-releases/fdroid/repo | 13784BA6C80FF4E2181E55C56F961EED5844CEA16870D3B38D58780B85E1158F | https://origin.cdn.kde.org/android/stable-releases/fdroid/repo/ |
| Thunderbird | https://thunderbird.github.io/fdroid-thunderbird/repo | 8B86E5D48983F0875F7EB7A1B2F91B225EE5B997E463E3D63D0E2556E53666BE | https://thunderbird.github.io/fdroid-thunderbird/ |
| Cryptomator | https://static.cryptomator.org/android/fdroid/repo | F7C3EC3B0D588D3CB52983E9EB1A7421C93D4339A286398E71D7B651E8D8ECDD | https://static.cryptomator.org/android/fdroid/repo/index.html |
| c:geo | https://fdroid.cgeo.org/fdroid/repo | 370BB4D550C391D5DCCB6C81FD82FDA4892964764E085A09B7E075E9BAD5ED98 | https://fdroid.cgeo.org/repo/ |

Local tests: 12 prior signature tests + 22 new tests, including signed full/diff byte verification, duplicate fields, invalid values/paths, same-size wrong hash, stale/future, rollback/conflicting timestamp, missing prior state and symlink rejection. No real historical baseline was established for live diff application; only synthetic signed-diff verification tested. The host probe authenticates bytes only, does not parse the full catalog or authorize installation. The local 30-day limit, future tolerance, supported generator versions and size bound are provisional engineering decisions. Source maintenance, package/license evidence, Android and Codi integration remain open; no claim of 20 qualified sources.
