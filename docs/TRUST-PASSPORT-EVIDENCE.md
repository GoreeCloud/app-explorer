# Trust Passport and APK evidence

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T22:25:48+00:00 | Status: Host-only verification | Location: docs/TRUST-PASSPORT-EVIDENCE.md

December 26, 2026: 15 provisional default candidates, one sample each, 515,346,686 verified bytes. Samples selected for bounded size, not latest release or compatibility coverage. No installation or execution. SDK Build Tools 36.0.0, apksigner 0.9, AAPT2 2.20-13193326.

| Source | Package | Version code | Bytes | APK SHA-256 | Signer SHA-256 | Observed permission names |
|---|---|---:|---:|---|---|---:|
| Bitwarden | com.x8bit.bitwarden | 21929 | 91578509 | d09124150e0d3714745ffa4b5b08908e9639ca97e53acd7c47aafe4df0e352fb | de6ec91431557995297bf3e65bc80349bc603a04708160618c86bc9994171c90 | 14 |
| Cryptomator | org.cryptomator | 3293 | 38341335 | b35cf0439571110d0a6182907b261837d63d23ae274362c064e36fccdc92a2cf | f7c3ec3b0d588d3cb52983e9eb1a7421c93d4339a286398e71d7b651e8d8ecdd | 16 |
| FDroid | org.vi_server.red_screen | 1 | 8647 | 02386bb83983d8ca8a1e9d7972f169d9ec4723fd99758a93c6aeb587f4537006 | b9a9bdf27b4ab9c43a0c25d012ff7a3065703d64d45be5ecde378e76491cf100 | 1 |
| FUTO | org.futo.voiceinput | 31 | 59624939 | 9b24378a3c9b260a28dffe3d9b08d58f69975053a453f824f9cf171273f67d54 | 743fad5864abc426500b2dc2c47c8ad324cbcd16033f8016994841356374f995 | 6 |
| Fedilab | app.fedilab.nitterizemelite | 30 | 3789402 | f02a4b34b8c44260168e86009441cfac13a36a183f995cc3218ee46599125e51 | c3e653ab30093f058a33fba9598c84c345cdb6b74a5656a1dca06ee10271bb03 | 3 |
| Guardian | info.guardianproject.ripple | 168 | 2251257 | a933eba918cacf6e37a4f2d45188ab6d1abb64530031bd3d29f375e90c232b3c | 927f7e38b6acbecd84e02dace33efa9a7a2f0979750f28f585688ee38b3a4e28 | 0 |
| IzzyOnDroid | com.programminghoch10.RotationControl | 37 | 7852 | 96512ce9041d9b32aa25bb80aeac3ef0ceec05fef1fcab3d6d45f6c5dbe18ef6 | 70692bac877fad4481f01c181125ebb66d0e234f45f7e88e4200fb566c7207c9 | 0 |
| KDE | org.kde.tokodon | 1792107905 | 35489202 | 733565863aba9c099f2e2694978c660eea3597fe28327b6cd22d5fe3d1b44806 | 0a76bf13db69500b2e6a6d2fe0fa0e9f904bf02b9ae2ab3e77b45b6a54c3dcb3 | 2 |
| MM20 | com.leekleak.kvaesitsometeolt | 1 | 159235 | d268efc61553ace3bab4011aad89c58deb65dd1d5034eb3fd4313b3b0ba10835 | 1937361a6c50ba2dee02d77200a0c38ece93e818f597b3b599a01f4dd06cdf20 | 1 |
| Molly | im.molly.app | 177501 | 95689412 | 9896f4f6494b74a49ccb33cb9d795c53391b0aafcd58a1674b784951d47e61d4 | 6aa80fdf4a8cc13737cfb434fc0cde486f09cf8fcda21a67bea5ee1ca2700886 | 73 |
| Session | network.loki.messenger | 4571 | 50248253 | fea671465013f234b7cf64cd5d7d49f5fee9ef75d5d1587c08d535f1619626b8 | f2a0ecf70686447d1d6c6cbbf58c42890500ccf41af372ae2099303980824edd | 36 |
| SimpleX | chat.simplex.app | 351 | 84248335 | eab7f3b966ee2fc6d89b595b76abf10c8fabbcf8a28770d0bb9caee637d8c5dc | 3c52c4fd3cad1c07c9b00a7080e358fab9fefcb8af5aec147765f16d0f21ad85 | 21 |
| SpiritCroc | de.spiritcroc.modular_remote | 9 | 2143440 | 7b77cbf58dc495127d1e12d4687b3252d74e130be899861b7f83babff7fe3813 | 6612ade7e93174a589cf5ba26ed3ab28231a789640546c8f30375ef045bc9242 | 4 |
| cgeo | cgeo.geocaching | 202611292 | 51744996 | 9bcfe53c7c94176a82bebd3d8bd2132b536e65296a10a9f324877b2a283e6d25 | 3db1dd8443b96fe9f7680eea4f7f9d0234f8407283ffe3e6a43ad68adcfdc5e4 | 15 |
| microG | com.google.android.gsf | 8 | 21872 | 86891b174301f06a1c84187b545a0a2a57044c6b768f3e84e865908743349692 | 9bd06727e62796c0130eb6dab39b73157451582cbd138e86c468acc395d14165 | 2 |

All 15 final local receipts passed exact artifact identity and catalog revision checks. Guardian Project Pages endpoint returned 404 for several listed artifacts; its documented primary origin supplied Ripple and the original authenticated digest and signer matched. See https://github.com/guardianproject/fdroid-repo and https://guardianproject.info/2014/06/30/new-official-guardian-project-app-repo-for-fdroid/ . Manual retry only; no automatic failover.

Molly and c:geo initially returned unavailable permission observations because SDK output contained maxSdkVersion and usesPermissionFlags qualifiers. Added support and regression tests; final checks passed. Unknown qualifiers remain unavailable. Permissions are static observations, not runtime grants. Tool-output length checked after capture; hostile parser sandbox remains unqualified.

Signed metadata inventory: 6,627 application rows, seven missing declared license (FUTO five, MM20 one, Session one), two missing sourceCode (F-Droid). Populated metadata is not independent licensing, source or provenance verification. No production default qualified.

Codi main fec00bfb3277ccc6d022160ef021b90c03f03a27 includes generated Kotlin/JNI runtime and Android test harness; GC UI main 917c489eea8ca055d995dbda74d9c69541929886 includes the Android Material 3 Compose module. No Codi Candidate inventory entry; App Explorer bridge not built or device-tested. Native AEX-003 depends on AEX-002.

80 local automated tests passed (12 entry, 22 catalog, 29 store, 17 APK; 11 additional APK cases). Mocked SDK parser/policy tests distinct from real APK inspection. No APKs or private database in repository. Local receipts do not authorize installation. No release or deployment.
