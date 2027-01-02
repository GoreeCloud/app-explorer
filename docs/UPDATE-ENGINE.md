# App Explorer — UPDATE-ENGINE

Document revision: rev.2 | Edition: 0.1.0 (planning) | Last edited: 2027-01-02T00:27:45+00:00 | Status: Documentation-only plan | Location: docs/UPDATE-ENGINE.md

I require per-app source and signer continuity, stable/beta policy, version pin/ignore/defer, scheduled checks, changelog and permission delta, compatibility and vulnerability evidence. No automatic cross-signer replacement, no automatic uninstall, no downgrade bypass. Verify updated metadata and downloaded bytes before install. Auto-download and auto-install separately controlled, Android update ownership and OS policy determine unattended behavior; default review permission increases and block unexpected signing identity. Reconcile process death, duplicate and partial operations. Tests: same version different signer, legitimate lineage rotation, stale/replayed catalog, update owner conflict, cancellation, network loss and profile isolation.

## Checkpoint 10
The host reference now refreshes catalogs incrementally and summarizes each change. App updates themselves remain unimplemented.
