# App Explorer — SIGNATURE-FEATURES

Document revision: rev.4 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T22:47:25+00:00 | Status: Documentation-only plan | Location: docs/SIGNATURE-FEATURES.md

I will develop twelve signature capabilities:
1. Application Trust Passport: independent repository, artifact, publisher, signer, reproducibility, permissions and vulnerability evidence; never a misleading single safety score.
2. Source Fusion Engine: unify discoverability across sources while retaining versions, build origin, signer, channel, compatibility and permissions.
3. Permission Delta: added, removed and unchanged permissions compared before update; distinguish request versus runtime grant.
4. Repository Sentinel: freshness, availability, key changes, mirror performance, disappeared apps, rollback and quarantine.
5. App Time Machine: history of releases, permissions, licenses, signers, sources, receipts and retained APKs; Android downgrade restrictions and separate data recovery.
6. Privacy Lens: GoreeShield evidence for tracking, anti-features, proprietary dependencies, account/network needs and alternatives; static vs runtime evidence.
7. Update Guard: policy, signer lineage, compatibility, permission delta and security review queue.
8. App Migration Assistant: import supported clients' lists, reconcile packages, identify incompatible signers, never auto-uninstall to switch.
9. App Packs: portable curated and user-defined privacy, self-hosted, developer, gaming, creative and offline collections; safe manifest sharing without private inventory.
10. App DNA: local package/source/signer/channel policy profile for replacement devices.
11. Catalog Relay: optional self-hosted caching, preserve upstream signatures, enforce redistribution rights and scoped access.
12. App Intelligence: optional AI search/comparison/explanations and alternatives; non-AI flows fully usable.
Acceptance per feature: explicit evidence provenance, failure/unknown states, local-first defaults, representative integration tests and accessible UI.

Checkpoint 06: host Trust Passport v1 implemented and tested. Verified artifact identity separated from unassessed publisher, licensing, reproducibility, vulnerability, runtime privacy, device compatibility and signer lineage properties. Static permission observations preserve recognized SDK qualifiers; no risk score or installation authorization.

## Checkpoint 07 — Sentinel and Permission Delta
Host Sentinel adds persistent source hold and recovery evidence, approved-origin fallback and completed-artifact size/digest mismatch handling. Permission Delta compares static local Trust Passport observations including qualifier changes; refuses identity mismatches and missing evidence is unknown. Three real pairs tested. Neither capability authorizes installation; no UI, runtime grants, signing lineage, network sandbox, live metadata sync or production quarantine policy qualified.

## Checkpoint 08 — Source Fusion and Update Guard
Host advisory groups releases by exact declared signer set and keeps origin/version/hash distinct; candidate review uses locally trusted receipt, same source/pin/signer set, higher version, distinct hash and fresh non-held source. No cross-source auto-switch, install authorization or actual installed-app observation. Kvaesitso three-source grouping and Tiny Music Player review verified.
