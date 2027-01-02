"""Host-only offline verification of F-Droid index-v2 and diff bytes."""
import argparse
import hashlib
import hmac
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import time

DAY_MS = 86_400_000
MAX_BYTES = 128 * 1024 * 1024
MAX_ENTRY = 1024 * 1024
MAX_DIFFS = 100
MAX_INT = 2**63 - 1
PIN = re.compile(r"[0-9a-fA-F]{64}")

class Rejected(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise Rejected(message)

def integer(value, lo, hi):
    require(type(value) is int and lo <= value <= hi, "invalid integer")
    return value

def digest(value):
    require(isinstance(value, str) and PIN.fullmatch(value), "invalid SHA-256")
    return value.lower()

def unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "duplicate JSON member")
        result[key] = value
    return result

def no_constant(_):
    raise Rejected("non-finite JSON value")

def read_entry(payload):
    require(0 < len(payload) <= MAX_ENTRY, "entry size")
    data = json.loads(payload.decode("utf-8"), object_pairs_hook=unique_pairs,
                      parse_constant=no_constant)
    require(isinstance(data, dict), "entry must be an object")
    ts = integer(data.get("timestamp"), 1, MAX_INT)
    # Observed generator versions; no automatic admission of unknown versions.
    require(type(data.get("version")) is int and data["version"] in (20002, 30000),
            "unqualified generator version")
    max_age = data.get("maxAge", 0)
    if max_age is None:
        max_age = 0
    integer(max_age, 0, 2**31-1)
    def descriptor(value, name):
        require(isinstance(value, dict) and value.get("name") == name, "unexpected file name")
        return {"name": name, "size": integer(value.get("size"), 1, MAX_BYTES),
                "sha256": digest(value.get("sha256")),
                "numPackages": integer(value.get("numPackages"), 0, 1_000_000)}
    full = descriptor(data.get("index"), "/index-v2.json")
    diffs = data.get("diffs", {})
    require(isinstance(diffs, dict) and len(diffs) <= MAX_DIFFS, "invalid diffs")
    validated = {}
    for key, value in diffs.items():
        require(re.fullmatch(r"[1-9][0-9]{0,18}", key), "invalid diff timestamp")
        base = integer(int(key), 1, ts - 1)
        validated[base] = descriptor(value, f"/diff/{base}.json")
    return ts, max_age, full, validated

def policy(ts, max_age, entry_sha, now_ms, max_days, previous_ts=None, previous_sha=None):
    integer(now_ms, 1, MAX_INT)
    integer(max_days, 1, 365)
    # 0 / omitted means no publisher limit; local limit still applies.
    effective = min(max_days, max_age) if max_age else max_days
    require(ts <= now_ms + 300_000, "future timestamp")
    require(now_ms - ts <= effective * DAY_MS, "expired entry")
    require((previous_ts is None) == (previous_sha is None), "incomplete trusted baseline")
    if previous_ts is not None:
        integer(previous_ts, 1, MAX_INT)
        prior = digest(previous_sha)
        require(ts >= previous_ts, "rollback")
        require(ts != previous_ts or hmac.compare_digest(prior, entry_sha),
                "same timestamp, different signed entry")
    return effective

def hash_file(path, desc):
    # No symlinks or FIFOs; operate on the opened descriptor, not a path reread.
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        before = os.fstat(stream.fileno())
        require(stat.S_ISREG(before.st_mode), "not a regular file")
        require(before.st_size == desc["size"], "size mismatch")
        count = 0
        sha = hashlib.sha256()
        while chunk := stream.read(64 * 1024):
            count += len(chunk)
            require(count <= desc["size"], "file grew")
            sha.update(chunk)
        after = os.fstat(stream.fileno())
        require(count == desc["size"] and before.st_size == after.st_size
                and before.st_mtime_ns == after.st_mtime_ns
                and before.st_ctime_ns == after.st_ctime_ns, "file changed")
        require(hmac.compare_digest(sha.hexdigest(), desc["sha256"]), "hash mismatch")
    return sha.hexdigest()

def verify(classes, jar, pin, artifact, now_ms, max_days=30, previous_ts=None,
           previous_sha=None, diff_from=None):
    pin = digest(pin)
    # No independent re-opening of entry.jar after Java verification.
    proc = subprocess.run(["java", "-Xmx128m", "-cp", str(classes),
                           "org.goreecloud.appexplorer.tools.EntryProbe",
                           str(jar), pin, "--verified-payload"],
                          capture_output=True, timeout=20)
    require(proc.returncode == 0, "entry signature rejected")
    payload = proc.stdout
    ts, max_age, full, diffs = read_entry(payload)
    entry_sha = hashlib.sha256(payload).hexdigest()
    limit = policy(ts, max_age, entry_sha, now_ms, max_days, previous_ts, previous_sha)
    if diff_from is None:
        desc = full
    else:
        require(previous_ts == diff_from and previous_sha is not None,
                "diff requires a matching caller-supplied trusted base")
        require(diff_from in diffs, "diff not listed")
        desc = diffs[diff_from]
    file_sha = hash_file(artifact, desc)
    return {"result": "AUTHENTICATED_BYTES", "entry_sha256": entry_sha,
            "timestamp": ts, "max_age_days": limit, "name": desc["name"],
            "size": desc["size"], "sha256": file_sha, "num_packages": desc["numPackages"],
            "kind": "full" if diff_from is None else "diff",
            "previous_timestamp": previous_ts}

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("classes", type=Path)
    p.add_argument("entry_jar", type=Path)
    p.add_argument("certificate_pin")
    p.add_argument("artifact", type=Path)
    p.add_argument("--max-days", type=int, default=30)
    p.add_argument("--previous-timestamp", type=int)
    p.add_argument("--previous-entry-sha256")
    p.add_argument("--diff-from", type=int)
    args = p.parse_args()
    try:
        receipt = verify(args.classes, args.entry_jar, args.certificate_pin, args.artifact,
                         time.time_ns() // 1_000_000, args.max_days,
                         args.previous_timestamp, args.previous_entry_sha256, args.diff_from)
        print(json.dumps(receipt, sort_keys=True))
    except (ValueError, TypeError, OSError, RecursionError, subprocess.SubprocessError):
        print("REJECTED: signature, entry schema, freshness, baseline or artifact policy failed",
              file=sys.stderr)
        return 1
    return 0

if __name__ == "__main__":
    sys.exit(main())
