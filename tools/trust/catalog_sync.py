"""Host reference catalog synchronization from reviewed publisher origins.

Order for every source: signed entry, then the publisher's own diff, then the full
catalog. Nothing is admitted before catalog_store has authenticated it, so a failing
origin can only delay an update. Downloads stay in a private temporary directory.
"""
import argparse
import hashlib
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import time

import catalog_probe as cp
import catalog_store as cs
import source_fetch as sf

MAX_ENTRY_JAR = 1024 * 1024
MAX_LISTED = 50
# A failure of one origin, as opposed to a local database fault, which must surface.
ORIGIN_FAULTS = (ValueError, TypeError, OSError, RecursionError, subprocess.SubprocessError)


class Unavailable(cp.Rejected):
    """The origin did not deliver a complete file. Says nothing about its content."""


def download(fetch, url, target, size, exact):
    if target.exists():
        target.unlink()
    rc, http = fetch(url, target, size)
    if sf.unavailable(rc, http):
        raise Unavailable("origin unavailable")
    cp.require(rc == 0 and http == 200, "transport rejected")
    cp.require(target.is_file() and not target.is_symlink(), "invalid transport artifact")
    received = target.stat().st_size
    cp.require(0 < received <= size and (received == size or not exact), "size mismatch")
    return received


def signed_entry(classes, jar, pin):
    proc = subprocess.run(["java", "-Xmx128m", "-cp", str(classes),
                           "org.goreecloud.appexplorer.tools.EntryProbe", str(jar), pin,
                           "--verified-payload"], capture_output=True, timeout=20)
    cp.require(proc.returncode == 0, "entry signature rejected")
    return hashlib.sha256(proc.stdout).hexdigest(), cp.read_entry(proc.stdout)


def baseline(db, source):
    with cs.connection(db) as conn:
        row = conn.execute("SELECT pin,timestamp,entry_sha,expires FROM sources WHERE id=?",
                           (source,)).fetchone()
        cp.require(row is not None, "source not enrolled")
        return (*row, cs.held(conn, source) is not None)


def verify_stored(db, source):
    with cs.connection(db) as conn:
        row = conn.execute("SELECT raw,raw_sha FROM snapshots WHERE source=?", (source,)).fetchone()
    cp.require(row is not None and hashlib.sha256(row[0]).hexdigest() == row[1],
               "stored snapshot missing or corrupted")


def release_set(db, source):
    with cs.connection(db) as conn:
        return set(conn.execute("SELECT package,sha,declared_signers FROM releases WHERE source=?",
                                (source,)))


def changes(before, after):
    """Summarize what an accepted update changed, without judging it."""
    old = {row[0] for row in before}
    new = {row[0] for row in after}
    signers = {}
    for package, _, declared in before:
        signers.setdefault(package, set()).add(declared)
    # A signer set never declared before for a known package needs review, not trust.
    unfamiliar = sorted({package for package, _, declared in after - before
                         if package in old and declared not in signers[package]})
    return {"packages_added": len(new - old), "packages_removed": len(old - new),
            "releases_added": len(after - before), "releases_removed": len(before - after),
            "new_signer_sets": len(unfamiliar), "new_signer_packages": unfamiliar[:MAX_LISTED]}


def sync(db, source, classes, now_ms, fetch=sf.transport, confirm=False, recover=False):
    cp.require(source in sf.ORIGINS, "source origin not reviewed")
    start = time.monotonic_ns()

    def now():
        return now_ms + (time.monotonic_ns() - start) // 1_000_000

    pin, origins = sf.ORIGINS[source]
    enrolled, prev, prev_sha, expires, is_held = baseline(db, source)
    cp.require(enrolled == pin, "origin pin mismatch")
    cp.require(is_held == recover, "source held or invalid recovery")
    before = release_set(db, source)
    receipt = {"source": source, "result": "refused", "method": None, "from_timestamp": prev,
               "bytes_downloaded": 0, "full_confirmed": False, "attempts": []}

    with tempfile.TemporaryDirectory(prefix="aex-sync-") as tmp:
        jar, body = Path(tmp) / "entry.jar", Path(tmp) / "catalog.json"

        def note(origin, step, status):
            receipt["attempts"].append({"origin": origin, "step": step, "status": status})

        def obtain(origin, step, desc, **options):
            """Download one described file and let the store authenticate and admit it."""
            try:
                receipt["bytes_downloaded"] += download(fetch, origin + desc["name"], body,
                                                        desc["size"], True)
                result = cs.ingest(db, source, classes, jar, body, now(), **options)
            except cs.Contradiction:
                # Publisher-signed full and publisher-signed diff disagree.
                cs.hold(db, source, "catalog_reconstruction_mismatch", now())
                raise
            except Unavailable:
                note(origin, step, "unavailable")
                return None
            except ORIGIN_FAULTS:
                note(origin, step, "rejected")
                return None
            note(origin, step, result["status"])
            return result

        for origin in origins:
            try:
                receipt["bytes_downloaded"] += download(fetch, origin + "/entry.jar", jar,
                                                        MAX_ENTRY_JAR, False)
                entry_sha, (ts, max_age, full, diffs) = signed_entry(classes, jar, pin)
                if prev is not None and ts < prev:
                    note(origin, "entry", "behind")
                    continue
                if (ts, entry_sha) == (prev, prev_sha) and now() > expires and not recover:
                    # The publisher has signed nothing newer. Still refused as an update
                    # source, but reported as old rather than as untrustworthy.
                    note(origin, "entry", "expired")
                    receipt.update(result="stale", timestamp=ts)
                    continue
                cp.policy(ts, max_age, entry_sha, now(), 30, prev, prev_sha)
            except Unavailable:
                note(origin, "entry", "unavailable")
                continue
            except ORIGIN_FAULTS:
                note(origin, "entry", "rejected")
                continue
            note(origin, "entry", "verified")
            receipt.update(timestamp=ts, full_size=full["size"])

            if ts == prev and not confirm and not recover:
                verify_stored(db, source)
                receipt.update(result="current", method="entry")
                return receipt
            result = None
            if prev in diffs and not recover:
                result = obtain(origin, "diff", diffs[prev], diff=True)
                if result:
                    receipt["method"] = "diff"
            if result is None or confirm:
                checked = obtain(origin, "full", full, recover=recover)
                if checked:
                    receipt["full_confirmed"] = True
                    receipt["method"] = receipt["method"] or "full"
                result = result or checked
            if result is None:
                continue
            receipt["result"] = "updated" if ts != prev else "current"
            receipt.update({k: result[k] for k in ("packages", "releases", "non_apk")})
            receipt["changes"] = changes(before, release_set(db, source))
            return receipt
    return receipt


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("database", type=Path)
    p.add_argument("classes", type=Path)
    p.add_argument("source", nargs="+", help="enrolled source IDs, or 'all' for every default source")
    p.add_argument("--confirm", action="store_true",
                   help="also download the full catalog and compare it with the diff result")
    p.add_argument("--recover", action="store_true",
                   help="re-authenticate a held source from its full catalog")
    a = p.parse_args()
    failed = False
    for source in sf.DEFAULTS if a.source == ["all"] else a.source:
        began = time.monotonic()
        try:
            receipt = sync(a.database, source, a.classes, time.time_ns() // 1_000_000,
                           confirm=a.confirm, recover=a.recover)
        except (*ORIGIN_FAULTS, sqlite3.Error):
            receipt = {"source": source, "result": "refused",
                       "reason": "trust, hold or local store policy"}
        receipt["seconds"] = round(time.monotonic() - began, 1)
        failed |= receipt["result"] == "refused"
        print(json.dumps(receipt, sort_keys=True), flush=True)
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())
