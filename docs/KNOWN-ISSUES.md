# App Explorer — KNOWN-ISSUES

Document revision: rev.2 | Edition: 0.1.0 (planning) | Last edited: 2026-12-26T14:49:07+00:00 | Status: Documentation-only plan | Location: docs/KNOWN-ISSUES.md

Open planning gaps: 20 candidate endpoints/fingerprints/live signed indexes unverified; no authoritative popularity ranking; some candidates may not qualify; current Android distribution and update restrictions require confirmation; exact upstream code and license audits pending; APK Installer shared contracts and CI/device maturity require verification; GC UI/MIPS/Codi capability and adapter qualification pending; no implemented app, benchmark, integration, release, deployment or final brand assets. Preserve and track via the project work register; never mark these done without evidence.

Host entry probe is implemented but not production-qualified: untrusted local path races, JDK parser limits and alternate JAR layouts, Android/JDK behavior parity, algorithms and certificate policy, semantic JSON validation, catalog digest/size and freshness, persistence and APK signer checks remain open.
