# App Explorer — INSTALLATION-ENGINE

Document revision: rev.2 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T08:13:05+00:00 | Status: Development | Location: docs/INSTALLATION-ENGINE.md

I will reuse qualified APK Installer components via reviewed contracts and licensing, otherwise a minimal native PackageInstaller.Session adapter. Validate package name, versionCode, signer lineage, hash, ABI, split set and storage before commit. Standard Android consent and unknown-source settings; handle pending user action, callback correlation, user denial and process death. Never auto-click or bypass OS confirmation. Persist owned session ID, reconcile outcome with permitted installed state, abandon only uncommitted owned sessions. Batch queue sequential confirmation unless actual platform policy permits otherwise; no universal silent install. Optional Access/Shizuku or managed-device adapters separately consented and qualified; no mandatory root. Downgrade, uninstall and work profiles governed by OS and explicit user authority.

## Android preview, January 2, 2027
Implemented with the installer of App Store, which comes from APK Installer. One app at a time. The permission list allows what Android itself adds for apps made for older versions, taken from Android's `platform.xml`, and refuses everything else that the source does not name. Downloads end when Android stops the app. Updates without a question, split packages and work profiles are not implemented.
