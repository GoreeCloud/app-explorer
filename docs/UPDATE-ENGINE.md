# App Explorer — UPDATE-ENGINE

Document revision: rev.1 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T14:38:08+00:00 | Status: Documentation-only plan | Location: docs/UPDATE-ENGINE.md

I require per-app source and signer continuity, stable/beta policy, version pin/ignore/defer, scheduled checks, changelog and permission delta, compatibility and vulnerability evidence. No automatic cross-signer replacement, no automatic uninstall, no downgrade bypass. Verify updated metadata and downloaded bytes before install. Auto-download and auto-install separately controlled, Android update ownership and OS policy determine unattended behavior; default review permission increases and block unexpected signing identity. Reconcile process death, duplicate and partial operations. Tests: same version different signer, legitimate lineage rotation, stale/replayed catalog, update owner conflict, cancellation, network loss and profile isolation.
