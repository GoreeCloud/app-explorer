# Fifteen default candidates — checkpoint 05

Document revision: rev.1 | Edition: 0.1.0 (development evidence) | Last edited: 2026-12-26T21:23:51+00:00 | Status: Host reference only | Location: docs/DEFAULT-SOURCES-15-EVIDENCE.md

Founder scope: precisely 15 independently qualified default discovery sources; earlier 20-candidate research retained as evidence. Additional sources may be manually enrolled after qualification. No production enablement.

| Source | Base URL | Independently published pin | Signed entry SHA-256 | Catalog SHA-256 |
|---|---|---|---|---|
| microG | https://microg.org/fdroid/repo | 9BD06727E62796C0130EB6DAB39B73157451582CBD138E86C468ACC395D14165 | 02d2ef41ae60067645bc3b1e47f64e8b8f80bf1351bfb71b5acaddf8e43de04e | b0f06f8ea55060258e68f2905a0411d1a8156f2987321f7a7830517b3e8125a3 |
| Bitwarden | https://mobileapp.bitwarden.com/fdroid/repo | BC54EA6FD1CD5175BCCCC47C561C5726E1C3ED7E686B6DB4B18BAC843A3EFE6C | d5cc40ba84f5b21658ffa9bc4ba0a11987019b1f9b65fe9efba2ef4974f4681e | 4fa515ae6e51cc09eec5922514ff8c77030dfe1b07e83ab9e297738a61f37eb0 |

Publisher pins: https://microg.org/fdroid/repo/ and https://bitwarden.com/download/ . Imported microG 3 packages/23 release rows, Bitwarden 1/5. Copied prior v2 database via SQLite backup; original retained. 15 catalogs imported; 6,627 source-package/FTS rows, 6,126 distinct IDs, 19,633 releases; integrity ok and no foreign-key errors. Five original expired plus two unverified removed from provisional default lineup, not deleted from research. All 15 still require license, maintenance, device/OS compatibility, APK sample and native trust qualification.

Real APK reference evidence: public F-Droid Search to browser (pro.rudloff.search_to_browser), version 2, 12,691 bytes, URL https://f-droid.org/repo/pro.rudloff.search_to_browser_2.apk . Android SDK Build Tools 36.0.0, apksigner version 0.9, aapt2 2.20-13193326. Exact bytes, SHA-256, actual signer and manifest package/version matched; v2/v3 signatures verified. Appended-byte copy rejected. No APK installed, executed, committed or redistributed. Receipt:
```json
{
  "catalog_timestamp": 1798048593533,
  "installation_authorized": false,
  "package": "pro.rudloff.search_to_browser",
  "result": "ARTIFACT_IDENTITY_VERIFIED",
  "sha256": "8dcc801faed47a1d8043083117a09eeee972e0d1affabcacb88eee286e4df0a5",
  "signers": [
    "2516cfe3510b54245bea413af45c980701436a101321b7c18d982636f0d8d4a2"
  ],
  "size": 12691,
  "source": "FDroid",
  "version_code": 2
}
```
Six synthetic SDK-output parser tests; live sample separate. No split/rotation qualification or full hostile-parser isolation. Not a safety certificate. No default production trust enrollment, release or deployment.
