# App Explorer — DOWNLOAD-ENGINE

Document revision: rev.2 | Edition: 0.1.0 (planning) | Last edited: 2026-12-28T02:15:06+00:00 | Status: Documentation-only plan | Location: docs/DOWNLOAD-ENGINE.md

I will implement durable queue states queued/downloading/paused/verifying/ready/failed/cancelled; persist expected identity and byte count; resume only with validated range/validator and final digest. Bound concurrency, bytes, disk quotas, timeouts, retries/backoff and redirects; Wi-Fi/metered policy and bandwidth controls. Private temp staging, atomic verified promotion, cancel and cleanup owned files; do not execute partial data. Verified mirror origins only; store local receipts and retention limits. Android WorkManager for deferrable work, user-visible long-transfer mechanisms only where permitted. Test interruptions, server changes, low disk, duplicate jobs, process death, wrong length/hash and offline recovery.

## Checkpoint 09
I reuse UCLI ADM's existing range, validator, segment and no-overwrite engine. Owner draft PR #97 adds exact-size HTTPS/no redirects; App Explorer adapter binds private recovery job to source, pin, catalog row, artifact hash, URL and reviewed binary. 2 workers, 4 MiB segments, 75s per request and 300s invocation deadline. Controlled interrupted TLS transfer resumed without repeating a verified segment; actual F-Droid and c:geo acquisition passed. 15/15 successful origins across checkpoints 08–09. No native queue, per-job retention, automatic mirror resume, installation, or production release.
