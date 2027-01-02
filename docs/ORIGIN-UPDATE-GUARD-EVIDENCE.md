# Origin acquisition and Update Guard — checkpoint 08

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T22:46:48+00:00 | Status: Host-only verification | Location: docs/ORIGIN-UPDATE-GUARD-EVIDENCE.md

Exactly fifteen provisional origin sets, using independently reviewed public pins and URLs from previous checkpoints. No catalog-supplied URL or production enrollment. Source fetch preserves strict HTTPS, no redirects/proxies, signed size/hash, SDK identity and catalog revision checks. Scratch database copied from v3; integrity OK, zero foreign-key errors and zero holds, 6,627 source-package rows, 6,126 package IDs, 19,633 releases. Original preserved.

Initial fresh acquisition 13/15, SimpleX and c:geo failed without hold; SimpleX bounded retry passed. Final receipts available at documentation observation: 14/15. Prior checkpoint 06 verified a real APK sample for all 15, distinct from this new origin-bound acquisition test. Unsuccessful acquisition is not evidence of bad signing identity. No APK executed or installed.

| Source | Repository certificate SHA-256 | Approved host origins | New acquisition |
|---|---|---|---|
| Bitwarden | bc54ea6fd1cd5175bcccc47c561c5726e1c3ed7e686b6db4b18bac843a3efe6c | https://mobileapp.bitwarden.com/fdroid/repo | Verified (200) |
| Cryptomator | f7c3ec3b0d588d3cb52983e9eb1a7421c93d4339a286398e71d7b651e8d8ecdd | https://static.cryptomator.org/android/fdroid/repo | Verified (200) |
| FDroid | 43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab | https://f-droid.org/repo | Verified (200) |
| FUTO | 39d47869d29cbfce4691d9f7e6946a7b6d7e6ff4883497e6e675744ecdfa6d6d | https://app.futo.org/fdroid/repo | Verified (200) |
| Fedilab | 11f0a69910a4280e2cd3ccc3146337d006be539b18e1a9feace15ff757a94feb | https://fdroid.fedilab.app/repo | Verified (200) |
| Guardian | b7c2eefd8dac7806af67dfcd92eb18126bc08312a7f2d6f3862e46013c7a6135 | https://guardianproject.github.io/fdroid-repo/fdroid/repo; https://guardianproject.info/fdroid/repo | Verified (404, 200) |
| IzzyOnDroid | 3bf0d6abfeae2f401707b6d966be743bf0eee49c2561b9ba39073711f628937a | https://apt.izzysoft.de/fdroid/repo | Verified (200) |
| KDE | 13784ba6c80ff4e2181e55c56f961eed5844cea16870d3b38d58780b85e1158f | https://cdn.kde.org/android/stable-releases/fdroid/repo | Verified (200) |
| MM20 | 156fbab952f6996415f198f3f29628d24b30e725b0f07a2b49c3a9b5161eee1a | https://fdroid.mm20.de/repo | Verified (200) |
| Molly | 3b7e93b1fe32c6e35a93d6ddfc5afbeb1239a7c6ea6af20ff33ed53cdc38b04a | https://molly.im/fdroid/repo | Verified (200) |
| Session | db0e5297eb65cc22d6bd93c869943bdcfcb6a07dc69a48a0dd8c7ba698ec04e6 | https://fdroid.getsession.org/fdroid/repo | Verified (200) |
| SimpleX | 9f358ff284d1f71656a2bfaf0e005deae6aa14143720e089f11ff2ddcfeb01ba | https://app.simplex.chat/fdroid/repo | Verified (200) |
| SpiritCroc | 6612ade7e93174a589cf5ba26ed3ab28231a789640546c8f30375ef045bc9242 | https://s2.spiritcroc.de/fdroid/repo | Verified (200) |
| cgeo | 370bb4d550c391d5dccb6c81fd82fda4892964764e085a09b7e075e9bad5ed98 | https://fdroid.cgeo.org/fdroid/repo | Not verified this pass |
| microG | 9bd06727e62796c0130eb6dab39b73157451582cbd138e86c468acc395d14165 | https://microg.org/fdroid/repo | Verified (200) |

## Source Fusion
500 package IDs occur in multiple repositories; 181 have multiple declared signer sets. Kvaesitso (de.mm20.launcher2.release) has ten release rows across three sources, grouped by two distinct declared signer sets: 85192966b7cfc30a2708845066267dbd312e42555631fb719ba50bfd923179c3 (F-Droid, three); bf65bbd617997397800d02e0ac2e45cee153151518545c23ef66b3cb2cfdf7bc (IzzyOnDroid/MM20, seven). Catalog declarations are not proof of interchangeability or signing lineage.

## Update Guard
Using prior verified Tiny Music Player v2 local receipt, F-Droid v3 and v4 are candidates requiring APK verification; IzzyOnDroid v3 and v4 require explicit source review; v2 cannot be an upgrade. Candidate matching requires higher version, distinct hash, same source, repository pin and signer set, cached non-held source. Receipt is locally trusted unsigned evidence, not an installed-app observation or authorization. No Android consent or update execution, no compatibility or lineage proof. Source Fusion is bounded to 2,000 rows per package and fails rather than truncating.

112 local tests passed (12 entry, 22 catalog, 33 store, 17 APK, 17 Sentinel, 11 new Guard). Documentation contract passed. Native Android/Codi bridge and exact upstream licensing/maintenance remain open. No release/deployment.

Final c:geo bounded retry: curl exit 28 (timeout) with HTTP 200; no completed artifact, no hold. No timeout override. Final acquisition count 14/15; earlier sample checks remain 15/15.
