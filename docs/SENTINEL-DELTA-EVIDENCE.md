# Repository Sentinel and Permission Delta — checkpoint 07

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T22:36:04+00:00 | Status: Host-only verification | Location: docs/SENTINEL-DELTA-EVIDENCE.md

Default discovery target remains 15, zero fully production-qualified. Development schema v2 copied through SQLite backup into separate private workspace; v3 migration creates source_holds and sentinel_events transactionally. Original v2 retained and version read back. V3 integrity check ok, zero foreign-key errors, unchanged 6,627 source-package rows, 6,126 distinct package IDs, 19,633 release rows. No in-place production migration.

## Live origin-bound acquisition and recovery
Guardian published primary and mirror: https://github.com/guardianproject/fdroid-repo and https://guardianproject.info/2014/06/30/new-official-guardian-project-app-repo-for-fdroid/ . Approved mirror https://guardianproject.github.io/fdroid-repo/fdroid/repo returned HTTP 404 for Ripple; bounded automatic fallback to https://guardianproject.info/fdroid/repo returned 200. Artifact info.guardianproject.ripple v168, 2,251,257 bytes, SHA-256 a933eba918cacf6e37a4f2d45188ab6d1abb64530031bd3d29f375e90c232b3c, actual certificate 927f7e38b6acbecd84e02dace33efa9a7a2f0979750f28f585688ee38b3a4e28. Identity matched signed catalog; final acquisition rerun passed. Manual operator hold in scratch store blocked acquisition; explicit recovery using original authenticated full snapshot succeeded, same timestamp and canonical contents; recorded hold/recovery events and zero remaining holds. This does not prove an offending origin repaired, or automatically qualify other mirrors. No actual integrity failure induced on public infrastructure. Synthetic wrong digest/size tests confirm durable hold and no fallback; transient fallback, redirect, TLS failure, unknown origin/pin and held gate also tested.

Host fetch allowlist only F-Droid and Guardian, exact source pin, bounded private ephemeral artifact, no URL from remote metadata, redirects or proxies. Catalog row rechecked before/after fetch and SDK inspection. Curl and SDK trusted host dependencies. No automatic hold for every metadata/signature/SDK failure, no per-endpoint suppression, no network sandbox or DNS/IP pinning. Recovery is explicit operator review plus full catalog authentication, not proof of endpoint repair. Cached search is labelled held; variant query is still raw metadata without hold label. No install-time lock, persistent download manager or production trust.

## Live permission comparisons
Local receipts verified using actual SDK tools and same source and signer identity; final comparison code run on all three pairs. Permission flags and SDK restrictions are static observed declarations only. Synthetic tests cover additions/removals/qualifier changes/unknown and incompatible receipts. See https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/res/res/values/attrs_manifest.xml .

| App | Package | Version codes | Before SHA-256 | After SHA-256 | Added | Removed | Changed qualifiers | Unchanged |
|---|---|---|---|---|---|---|---:|---|
| Search to browser | pro.rudloff.search_to_browser | 1 → 2 | f949e4c2235a7a0be07c7369b9782768c3faa4e131560098282d35d80a73ac62 | 8dcc801faed47a1d8043083117a09eeee972e0d1affabcacb88eee286e4df0a5 | None | None | 0 | None |
| RedScreen | org.vi_server.red_screen | 2 → 3 | 5d1131f6c1b93c6bee9731d1b08d60b82e1162e809c2a8595981660a64a0cbbd | 70e9b8490e5303210b93c7505e05f6b04724f20a426f5ac20c5d677b9147d085 | None | None | 0 | android.permission.SYSTEM_ALERT_WINDOW |
| Tiny Music Player | com.martinmimigames.tinymusicplayer | 2 → 3 | ed67e3095199377e6de4a4c0c6cab6a81b393900e209bae81b4bb7856eefd612 | 0f8957ad4043d4770c8cd17a89d0198704922e406d0404f34e50946d61fad26e | android.permission.READ_EXTERNAL_STORAGE | None | 0 | android.permission.FOREGROUND_SERVICE, android.permission.POST_NOTIFICATIONS |

Receipt comparison assumes trusted local evidence, does not cryptographically authenticate receipt files, establish signer rotation or runtime permissions, and never authorizes install. SDK output bounds/sandbox and Android production bridge remain unqualified. No APKs or database committed. No application installation, execution, release or deployment.

Local test results: 12 entry + 22 catalog + 33 store + 17 APK + 17 Sentinel/Delta = 101 passed; 21 additions. Existing entry/catalog rerun, complete store suite and final APK/Sentinel suites passed. Hosted CI verified separately.
