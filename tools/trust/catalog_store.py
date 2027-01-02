"""Offline host reference: explicitly enrolled source pins and atomic catalog snapshots."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import stat
import subprocess
import sys
import time
from contextlib import contextmanager

import catalog_probe as cp

ID = re.compile(r"[A-Za-z0-9][A-Za-z0-9._-]{0,79}")
PACKAGE = re.compile(r"[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+")
MAX_RELEASES = 250_000
# Founder rule: a source its publisher has not updated in this time is not shown.
# Trust limits stay separate and may be stricter, never looser.
SHOW_DAYS = 30
SCHEMA = """
CREATE TABLE sources (
 id TEXT PRIMARY KEY, pin TEXT NOT NULL,
 timestamp INTEGER, entry_sha TEXT, index_sha TEXT,
 expires INTEGER, package_count INTEGER, release_count INTEGER,
 CHECK ((timestamp IS NULL AND entry_sha IS NULL AND index_sha IS NULL AND expires IS NULL)
 OR (timestamp IS NOT NULL AND entry_sha IS NOT NULL AND index_sha IS NOT NULL AND expires IS NOT NULL))
);
CREATE TABLE snapshots (
 source TEXT PRIMARY KEY REFERENCES sources(id), raw BLOB NOT NULL,
 raw_sha TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('full','diff'))
);
CREATE TABLE packages (
 source TEXT NOT NULL REFERENCES sources(id), package TEXT NOT NULL,
 PRIMARY KEY(source,package)
);
CREATE TABLE releases (
 source TEXT NOT NULL, package TEXT NOT NULL, sha TEXT NOT NULL,
 version_code INTEGER NOT NULL, size INTEGER NOT NULL,
 path TEXT NOT NULL, declared_signers TEXT NOT NULL,
 PRIMARY KEY(source,package,sha),
 FOREIGN KEY(source,package) REFERENCES packages(source,package)
);
CREATE TABLE non_apk_files (
 source TEXT NOT NULL REFERENCES sources(id), sha TEXT NOT NULL,
 path TEXT NOT NULL, size INTEGER NOT NULL, PRIMARY KEY(source,sha)
);
CREATE INDEX package_lookup ON packages(package);
CREATE VIRTUAL TABLE app_search USING fts5(source UNINDEXED, package, names, tokenize='unicode61');
CREATE TABLE source_holds (
 source TEXT PRIMARY KEY REFERENCES sources(id), reason TEXT NOT NULL,
 observed_at INTEGER NOT NULL
);
CREATE TABLE sentinel_events (
 id INTEGER PRIMARY KEY, source TEXT NOT NULL REFERENCES sources(id),
 event TEXT NOT NULL, reason TEXT NOT NULL, observed_at INTEGER NOT NULL
);
PRAGMA user_version=3;
"""

def check_path(path, create=False):
    path = Path(path).absolute()
    parent = path.parent
    # Owner-only host workspace; no promise against a hostile same-UID process.
    st = parent.lstat()
    cp.require(stat.S_ISDIR(st.st_mode) and st.st_uid == os.getuid()
               and st.st_mode & 0o077 == 0, "private owner directory required")
    cp.require(parent.resolve() == parent, "symlinked parent")
    if not create:
        st = path.lstat()
        cp.require(stat.S_ISREG(st.st_mode) and st.st_uid == os.getuid()
                   and st.st_mode & 0o077 == 0 and st.st_nlink == 1,
                   "private regular database required")
    return path

def init(path):
    path = check_path(path, create=True)
    fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY | os.O_NOFOLLOW, 0o600)
    os.close(fd)
    with connection(path, initialize=True) as db:
        db.executescript("BEGIN IMMEDIATE;\n" + SCHEMA + "\nCOMMIT;")

@contextmanager
def connection(path, initialize=False):
    path = check_path(path)
    db = sqlite3.connect(path.as_uri()+"?mode=rw", uri=True, isolation_level=None, timeout=5)
    try:
        db.execute("PRAGMA foreign_keys=ON")
        db.execute("PRAGMA synchronous=FULL")
        if not initialize:
            cp.require(db.execute("PRAGMA user_version").fetchone()[0] == 3,
                       "unsupported database version")
        yield db
    finally:
        db.close()

@contextmanager
def transaction(db):
    db.execute("BEGIN IMMEDIATE")
    try:
        yield
        db.execute("COMMIT")
    except BaseException:
        db.execute("ROLLBACK")
        raise

def migrate_v2(path):
    # Explicit host migration; caller preserves a verified backup first.
    with connection(path, initialize=True) as db, transaction(db):
        cp.require(db.execute("PRAGMA user_version").fetchone()[0]==2,"expected v2")
        db.execute("CREATE TABLE source_holds (source TEXT PRIMARY KEY REFERENCES sources(id), reason TEXT NOT NULL, observed_at INTEGER NOT NULL)")
        db.execute("CREATE TABLE sentinel_events (id INTEGER PRIMARY KEY, source TEXT NOT NULL REFERENCES sources(id), event TEXT NOT NULL, reason TEXT NOT NULL, observed_at INTEGER NOT NULL)")
        db.execute("PRAGMA user_version=3")
        cp.require(db.execute("PRAGMA integrity_check").fetchone()==("ok",),"database integrity")
        cp.require(not db.execute("PRAGMA foreign_key_check").fetchall(),"foreign key integrity")

HOLD_REASONS = frozenset(("artifact_digest_mismatch","artifact_size_mismatch","operator_review",
                          "catalog_reconstruction_mismatch"))

class Contradiction(cp.Rejected):
    """Authenticated full catalog differs from the stored snapshot of the same signed entry."""

def hold(path, source, reason, now_ms):
    cp.require(reason in HOLD_REASONS,"unknown hold reason")
    cp.integer(now_ms,1,cp.MAX_INT)
    with connection(path) as db, transaction(db):
        cp.require(db.execute("SELECT 1 FROM sources WHERE id=?",(source,)).fetchone() is not None,"source not enrolled")
        db.execute("INSERT INTO source_holds VALUES (?,?,?) ON CONFLICT(source) DO NOTHING",(source,reason,now_ms))
        db.execute("INSERT INTO sentinel_events(source,event,reason,observed_at) VALUES (?,'hold',?,?)",(source,reason,now_ms))

def held(db,source):
    return db.execute("SELECT reason FROM source_holds WHERE source=?",(source,)).fetchone()

def clear_verified_hold(db,source,now_ms):
    cp.require(held(db,source) is not None,"source not held")
    db.execute("DELETE FROM source_holds WHERE source=?",(source,))
    db.execute("INSERT INTO sentinel_events(source,event,reason,observed_at) VALUES (?,'recovery','verified_full_catalog',?)",(source,now_ms))

def enroll(path, source, pin):
    cp.require(isinstance(source,str) and ID.fullmatch(source), "invalid source ID")
    pin = cp.digest(pin)
    with connection(path) as db, transaction(db):
        cp.require(db.execute("SELECT 1 FROM sources WHERE id=?", (source,)).fetchone() is None,
                   "source already enrolled; no implicit pin rotation")
        db.execute("INSERT INTO sources(id,pin) VALUES (?,?)", (source,pin))

def read_authenticated_artifact(path, desc):
    # Hash and parse the same bytes, not a separately re-opened pathname.
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as f:
        before = os.fstat(f.fileno())
        cp.require(stat.S_ISREG(before.st_mode) and before.st_size == desc["size"],
                   "invalid artifact size/type")
        data = f.read(desc["size"] + 1)
        after = os.fstat(f.fileno())
        cp.require(len(data) == desc["size"] and before.st_mtime_ns == after.st_mtime_ns
                   and before.st_ctime_ns == after.st_ctime_ns and before.st_size == after.st_size,
                   "artifact changed")
    cp.require(hashlib.sha256(data).hexdigest() == desc["sha256"], "artifact hash mismatch")
    return data

def parse_catalog(raw, timestamp, count):
    # Validate identity-bearing fields only; other metadata is untrusted display data.
    a = json.loads(raw.decode("utf-8"), object_pairs_hook=cp.unique_pairs,
                   parse_constant=cp.no_constant)
    cp.require(isinstance(a,dict) and isinstance(a.get("repo"),dict)
               and isinstance(a.get("packages"),dict), "invalid catalog structure")
    cp.require(type(a["repo"].get("timestamp")) is int and a["repo"]["timestamp"] == timestamp,
               "catalog timestamp mismatch")
    packages = a["packages"]
    cp.require(len(packages) == count and count <= 100_000, "package count mismatch/limit")
    rows = []
    app_ids = []
    non_apk = []
    for name, package in packages.items():
        cp.require(isinstance(package,dict) and isinstance(package.get("metadata"),dict)
                   and isinstance(package.get("versions"),dict) and package["versions"],
                   "invalid package record")
        # F-Droid also indexes generic non-APK files using a SHA-256 package ID.
        # They are evidence-only, never exposed in the Android release table.
        if cp.PIN.fullmatch(name):
            key = cp.digest(name)
            versions = package["versions"]
            cp.require(len(versions)==1 and name in versions,"unsupported generic record")
            v=versions[name]
            cp.require(isinstance(v,dict) and isinstance(v.get("file"),dict)
                       and isinstance(v.get("manifest"),dict),"invalid generic record")
            f,m=v["file"],v["manifest"]
            path=f.get("name")
            cp.require(cp.digest(f.get("sha256"))==key and isinstance(path,str)
                       and len(path)<=512 and re.fullmatch(r"/[A-Za-z0-9_.+~-]+",path)
                       and path not in ("/.","/..") and not path.lower().endswith(".apk")
                       and "signer" not in m,"unsupported generic file")
            non_apk.append((key,path,cp.integer(f.get("size"),1,cp.MAX_INT)))
            continue
        cp.require(len(name)<=255 and PACKAGE.fullmatch(name),"invalid package ID")
        app_ids.append(name)
        for sha, version in package["versions"].items():
            sha = cp.digest(sha)
            cp.require(isinstance(version,dict) and isinstance(version.get("file"),dict)
                       and isinstance(version.get("manifest"),dict), "invalid release")
            f,m = version["file"],version["manifest"]
            cp.require(cp.digest(f.get("sha256")) == sha,"release hash key mismatch")
            name_path=f.get("name")
            cp.require(isinstance(name_path,str) and len(name_path)<=512
                       and re.fullmatch(r"/[A-Za-z0-9_.+~-]+\.apk", name_path),
                       "unsupported APK path")
            size=cp.integer(f.get("size"),1,cp.MAX_INT)
            vc=cp.integer(m.get("versionCode"),0,cp.MAX_INT)
            signer=m.get("signer")
            cp.require(isinstance(signer,dict) and isinstance(signer.get("sha256"),list)
                       and 1<=len(signer["sha256"])<=16, "missing declared signer")
            pins=[cp.digest(v) for v in signer["sha256"]]
            cp.require(len(set(pins))==len(pins),"duplicate declared signer")
            rows.append((name,sha,vc,size,name_path,json.dumps(sorted(pins),separators=(",",":"))))
            cp.require(len(rows)<=MAX_RELEASES, "release limit exceeded")
    return app_ids,rows,non_apk

def strict_json(raw):
    return json.loads(raw.decode("utf-8"), object_pairs_hook=cp.unique_pairs,
                      parse_constant=cp.no_constant)

def canonical(value):
    return json.dumps(value,ensure_ascii=True,sort_keys=True,separators=(",",":"),allow_nan=False).encode()

def merge_patch(base, patch, depth=0):
    # RFC 7396: null removes a member; arrays and scalars replace.
    cp.require(depth<=64,"merge depth limit")
    if not isinstance(patch,dict):
        return patch
    result=dict(base) if isinstance(base,dict) else {}
    for key,value in patch.items():
        if value is None:
            result.pop(key,None)
        else:
            result[key]=merge_patch(result.get(key),value,depth+1)
    return result

def search_names(raw, packages):
    data=strict_json(raw)["packages"]
    for package in packages:
        localized=data[package]["metadata"].get("name",{})
        names=[]
        if isinstance(localized,dict):
            names=[v[:256] for k,v in sorted(localized.items())[:64]
                   if isinstance(v,str)]
        yield package," ".join(names)

def ingest(path, source, classes, jar, artifact, now_ms, max_days=30, diff=False, recover=False):
    with connection(path) as db, transaction(db):
        old=db.execute("SELECT pin,timestamp,entry_sha,index_sha FROM sources WHERE id=?",
                       (source,)).fetchone()
        cp.require(old is not None,"source not enrolled")
        quarantine=held(db,source)
        cp.require((recover and quarantine is not None and not diff) or
                   (not recover and quarantine is None),"source held or invalid recovery")
        pin,prev,prev_sha,prev_index=old
        proc=subprocess.run(["java","-Xmx128m","-cp",str(classes),
                             "org.goreecloud.appexplorer.tools.EntryProbe",str(jar),pin,
                             "--verified-payload"],capture_output=True,timeout=20)
        cp.require(proc.returncode==0,"entry signature rejected")
        ts,age,desc,diffs=cp.read_entry(proc.stdout)
        entry_sha=hashlib.sha256(proc.stdout).hexdigest()
        limit=cp.policy(ts,age,entry_sha,now_ms,max_days,prev,prev_sha)
        if diff:
            cp.require(prev is not None and ts>prev and prev in diffs,
                       "no applicable authenticated diff")
            existing=db.execute("SELECT raw,raw_sha FROM snapshots WHERE source=?", (source,)).fetchone()
            cp.require(existing is not None and hashlib.sha256(existing[0]).hexdigest()==existing[1],
                       "stored snapshot missing or corrupted")
            patch=strict_json(read_authenticated_artifact(artifact,diffs[prev]))
            cp.require(isinstance(patch,dict),"diff must be an object")
            merged=merge_patch(strict_json(existing[0]),patch)
            raw=json.dumps(merged,ensure_ascii=True,separators=(",",":"),allow_nan=False).encode()
            cp.require(len(raw)<=cp.MAX_BYTES,"merged snapshot too large")
        else:
            raw=read_authenticated_artifact(artifact,desc)
        packages,releases,non_apk=parse_catalog(raw,ts,desc["numPackages"])
        if prev==ts:
            cp.require(prev_index==desc["sha256"],"same timestamp conflicting catalog")
            existing=db.execute("SELECT raw,raw_sha,kind FROM snapshots WHERE source=?", (source,)).fetchone()
            cp.require(existing is not None and hashlib.sha256(existing[0]).hexdigest()==existing[1],
                       "stored snapshot missing or corrupted")
            same=canonical(strict_json(existing[0]))==canonical(strict_json(raw))
            # Only an explicit recovery of exactly this hold lets the signed full
            # catalog replace a snapshot that was rebuilt from a diff.
            replace=(not same and recover and existing[2]=="diff"
                     and quarantine[0]=="catalog_reconstruction_mismatch")
            if not same and not replace:
                raise Contradiction("reconstruction mismatch")
            # A full verification can confirm a reconstructed snapshot, but do not
            # silently overwrite the existing baseline at the same timestamp.
            if not replace:
                if recover:
                    clear_verified_hold(db,source,now_ms)
                return {"source":source,"status":"unchanged","timestamp":ts,
                        "packages":len(packages),"releases":len(releases),"non_apk":len(non_apk)}
        db.execute("DELETE FROM app_search WHERE source=?", (source,))
        db.execute("DELETE FROM non_apk_files WHERE source=?", (source,))
        db.execute("DELETE FROM releases WHERE source=?", (source,))
        db.execute("DELETE FROM packages WHERE source=?", (source,))
        db.executemany("INSERT INTO packages(source,package) VALUES (?,?)",
                       ((source,p) for p in packages))
        db.executemany("INSERT INTO releases VALUES (?,?,?,?,?,?,?)",
                       ((source,*r) for r in releases))
        db.executemany("INSERT INTO non_apk_files VALUES (?,?,?,?)",
                       ((source,*r) for r in non_apk))
        db.executemany("INSERT INTO app_search(source,package,names) VALUES (?,?,?)",
                       ((source,p,n) for p,n in search_names(raw,packages)))
        db.execute("INSERT INTO snapshots(source,raw,raw_sha,kind) VALUES (?,?,?,?) "
                   "ON CONFLICT(source) DO UPDATE SET raw=excluded.raw,raw_sha=excluded.raw_sha,"
                   "kind=excluded.kind",(source,raw,hashlib.sha256(raw).hexdigest(),"diff" if diff else "full"))
        db.execute("UPDATE sources SET timestamp=?,entry_sha=?,index_sha=?,expires=?,"
                   "package_count=?,release_count=? WHERE id=?",
                   (ts,entry_sha,desc["sha256"],ts+limit*cp.DAY_MS,len(packages),len(releases),source))
        if recover:
            clear_verified_hold(db,source,now_ms)
        return {"source":source,"status":"accepted","timestamp":ts,
                "packages":len(packages),"releases":len(releases),"non_apk":len(non_apk)}

def shown(timestamp, now_ms):
    return timestamp is not None and now_ms-timestamp<=SHOW_DAYS*cp.DAY_MS

def status(path, now_ms):
    with connection(path) as db:
        return [{"source":r[0],"timestamp":r[1],"packages":r[2],"releases":r[3],
                 "shown":shown(r[1],now_ms),
                 "state":"held" if r[5] is not None else "empty" if r[1] is None else "stale" if now_ms>r[4]
                 else "future" if r[1]>now_ms+300_000 else "cached"}
                for r in db.execute("SELECT s.id,s.timestamp,s.package_count,s.release_count,s.expires,h.reason "
                                    "FROM sources s LEFT JOIN source_holds h ON h.source=s.id ORDER BY s.id")]

def search(path, query, now_ms, limit=30):
    cp.require(isinstance(query,str) and 0<len(query)<=256,"invalid search query")
    cp.integer(limit,1,100)
    terms=re.findall(r"[^\W_]+",query,flags=re.UNICODE)
    cp.require(0<len(terms)<=12,"invalid search terms")
    expression=" AND ".join('"'+term+'"*' for term in terms)
    with connection(path) as db:
        rows=db.execute("""SELECT a.source,a.package,a.names,
            CASE WHEN h.reason IS NOT NULL THEN 'held' WHEN s.expires<? THEN 'stale' WHEN s.timestamp>? THEN 'future' ELSE 'cached' END
            FROM app_search a JOIN sources s ON a.source=s.id LEFT JOIN source_holds h ON h.source=s.id
            WHERE app_search MATCH ? AND s.timestamp>=? ORDER BY bm25(app_search),a.package,a.source LIMIT ?""",
            (now_ms,now_ms+300000,expression,now_ms-SHOW_DAYS*cp.DAY_MS,limit))
        return [{"source":r[0],"package":r[1],"names":r[2],"state":r[3]} for r in rows]

def variants(path, package, now_ms):
    cp.require(isinstance(package,str) and len(package)<=255 and PACKAGE.fullmatch(package),
               "invalid package ID")
    with connection(path) as db:
        return [{"source":r[0],"sha256":r[1],"version_code":r[2],
                 "size":r[3],"declared_signers":json.loads(r[4])}
                for r in db.execute("SELECT r.source,r.sha,r.version_code,r.size,r.declared_signers "
                "FROM releases r JOIN sources s ON r.source=s.id WHERE r.package=? AND s.timestamp>=? "
                "ORDER BY r.version_code DESC,r.source,r.sha LIMIT 500",
                (package,now_ms-SHOW_DAYS*cp.DAY_MS))]

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("database",type=Path)
    sub=p.add_subparsers(dest="command",required=True)
    sub.add_parser("init")
    sub.add_parser("migrate-v2")
    en=sub.add_parser("enroll");en.add_argument("source");en.add_argument("pin")
    ing=sub.add_parser("ingest");ing.add_argument("source");ing.add_argument("classes",type=Path)
    ing.add_argument("jar",type=Path);ing.add_argument("artifact",type=Path)
    ing.add_argument("--diff",action="store_true")
    ing.add_argument("--recover",action="store_true")
    h=sub.add_parser("hold");h.add_argument("source")
    sub.add_parser("status")
    se=sub.add_parser("search");se.add_argument("query")
    va=sub.add_parser("variants");va.add_argument("package")
    a=p.parse_args()
    now=time.time_ns()//1_000_000
    try:
        if a.command=="init":init(a.database);result={"status":"initialized"}
        elif a.command=="migrate-v2":migrate_v2(a.database);result={"status":"migrated"}
        elif a.command=="hold":hold(a.database,a.source,"operator_review",now);result={"status":"held"}
        elif a.command=="enroll":enroll(a.database,a.source,a.pin);result={"status":"enrolled"}
        elif a.command=="ingest":result=ingest(a.database,a.source,a.classes,a.jar,a.artifact,now,diff=a.diff,recover=a.recover)
        elif a.command=="search":result=search(a.database,a.query,now)
        elif a.command=="variants":result=variants(a.database,a.package,now)
        else:result=status(a.database,now)
        print(json.dumps(result,sort_keys=True))
    except (ValueError,TypeError,OSError,sqlite3.Error,RecursionError,subprocess.SubprocessError):
        print("REJECTED: store, trust or catalog policy failed",file=sys.stderr)
        return 1
    return 0

if __name__=="__main__":
    sys.exit(main())
