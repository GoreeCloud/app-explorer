# App Explorer — UPSTREAM-AUDIT

Document revision: rev.10 | Edition: 0.1.0 (planning) | Last edited: 2026-12-28T02:15:06+00:00 | Status: Documentation-only plan | Location: docs/UPSTREAM-AUDIT.md

Research candidates (not imports): https://gitlab.com/fdroid/fdroidclient ; https://gitlab.com/fdroid/fdroidserver ; https://codeberg.org/droidify/client ; https://github.com/NeoApplications/Neo-Store ; https://github.com/ImranR98/Obtainium ; https://github.com/accrescent ; https://android.googlesource.com/platform/tools/apksig/ ; https://github.com/GoreeCloud/apk-installer . I will pin exact commits/tags, validate origin/signatures where available, inspect architecture, protocol APIs, tests, dependencies, license/NOTICE and maintenance, audit vulnerabilities and compare independent implementation, dependency use, fork or import. Preserve authorship and attribution, SBOM and immutable provenance; no code admission before review. Verify current Android official PackageInstaller docs and developer distribution policy at https://developer.android.com/reference/android/content/pm/PackageInstaller . No claim of exact-revision inspection yet.

## Protocol contract observations
F-Droid official APIs: https://f-droid.org/docs/All_our_APIs/ ; v2 EntryVerifier API: https://fdroid.gitlab.io/fdroidclient/libs/index/--index--/org.fdroid.index.v2/-entry-verifier/index.html ; security model: https://f-droid.org/docs/Security_Model/ . Signed entry.jar contains entry.json; repository signer pin uses SHA-256 of the encoded signing certificate. Signed entry references full index and diffs by hash. No upstream source imported; exact revision source/license audit remains open. Public certificate evidence and dated probe results: [ENTRY-PROBE-EVIDENCE.md](ENTRY-PROBE-EVIDENCE.md).

## Checkpoint 02 publisher and protocol observations
Additional official publisher pin pages: KDE https://origin.cdn.kde.org/android/stable-releases/fdroid/repo/ ; Thunderbird https://thunderbird.github.io/fdroid-thunderbird/ (K-9 beta); Cryptomator https://static.cryptomator.org/android/fdroid/repo/index.html ; c:geo https://fdroid.cgeo.org/repo/ . The upstream config documents maxAge in days; the official v2 API documents entry timestamp, version, maxAge and file size/hash. The v2 release explanation identifies JSON Merge Patch, not a byte-for-byte reconstruction promise. No exact source revision audit or code import. [Evidence](CATALOG-PROBE-EVIDENCE.md).

## Checkpoint 03
F-Droid's common module docs https://fdroid.gitlab.io/fdroidserver/fdroidserver.common.html document generic non-APK SHA-256 package IDs and Android application-ID restrictions; corrected initial Fedilab rejection accordingly. Publisher pages and pins in CATALOG-STORE-EVIDENCE.md. Codi SQLite source at 1f050263a2e5f610f72a16bbd9b139dda830c873 reviewed; no exact upstream code/license audit completed.

## Checkpoint 04
Reviewed F-Droid APIs (https://fdroid.org/docs/All_our_APIs/) and index-v2 diff null-removal contract (https://fdroid.gitlab.io/fdroidserver/fdroidserver.index.html), RFC 7396 (https://www.rfc-editor.org/rfc/rfc7396). No upstream code imported. Fcitx plugin and Gultsch publisher pages provide pins; LibRetro published legacy directory and Funkwhale failed endpoint recorded in evidence. Exact upstream revisions/licenses and shipping Codi bridge still open.

## Checkpoint 05
Publisher sources: https://microg.org/fdroid/repo/ and https://bitwarden.com/download/ . SDK verification contracts: https://developer.android.com/tools/apksigner and https://developer.android.com/tools/aapt2 . No upstream code imported. Exact upstream source/license audit and production bridge pending.

Checkpoint 06: 15 sample APK identities verified using installed SDK Build Tools 36.0.0. Catalog license/source fields inspected as declarations, not independent license decisions. Codi and GC UI source reviewed for Android bridge prerequisites. Exact source/license qualification remains open.

Checkpoint 07: publisher's documented Guardian mirror and primary endpoints validated with real artifact fallback; Android platform attrs_manifest.xml reviewed for permission qualifiers. No imported code or completed exact upstream licensing audit. [Evidence](SENTINEL-DELTA-EVIDENCE.md).

Checkpoint 08: prior reviewed publisher pins and endpoints reused and compared with enrolled source records. New acquisition evidence for 14 sources, c:geo timeout. No upstream code import or completed exact source/license audit.

Checkpoint 09: UCLI ADM owner main 86e928a8a9ea508d86c2c144eaec948d8d9a9735 reviewed; strict candidate [PR #97](https://github.com/GoreeCloud/UCLI-tools/pull/97). Reuse existing engine via opt-in CLI, no code copied. Native bridge and exact upstream licensing audit pending.
