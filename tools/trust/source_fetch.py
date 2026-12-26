"""Host reference origin-bound APK acquisition. No installation or persisted APK."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import tempfile
import time

import apk_probe as ap
import catalog_probe as cp
import catalog_store as cs

# Explicitly reviewed publisher origins; never use URL from catalog metadata.
ORIGINS = {
    "Guardian": ("b7c2eefd8dac7806af67dfcd92eb18126bc08312a7f2d6f3862e46013c7a6135",
                 ("https://guardianproject.github.io/fdroid-repo/fdroid/repo",
                  "https://guardianproject.info/fdroid/repo")),
    "FDroid": ("43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab",
               ("https://f-droid.org/repo",)),
}
MAX_TRANSFER = 128 * 1024 * 1024

def transport(url, path, size):
    # -q first prevents user curl config; explicit HTTPS only, no redirects or proxies.
    result=subprocess.run(["/usr/bin/curl","-q","--silent","--show-error",
        "--noproxy","*","--proto","=https","--connect-timeout","10","--max-time","75",
        "--max-filesize",str(size),"--output",str(path),"--write-out","%{http_code}",url],
        capture_output=True,text=True,timeout=80)
    code=result.stdout.strip()
    cp.require(re.fullmatch(r"[0-9]{3}",code) is not None,"invalid transport response")
    return result.returncode,int(code)

def acquire(db,source,package,sha,sdk,now_ms,fetch=transport):
    cp.require(source in ORIGINS,"source origin not qualified for host fetch")
    sha=cp.digest(sha)
    start=time.monotonic_ns()
    def current_time():
        return now_ms+(time.monotonic_ns()-start)//1000000
    baseline=ap.catalog_row(db,source,package,sha,now_ms)
    pin,urls=ORIGINS[source]
    cp.require(baseline[5]==pin,"origin pin mismatch")
    size=cp.integer(baseline[1],1,MAX_TRANSFER)
    with cs.connection(db) as conn:
        row=conn.execute("SELECT path FROM releases WHERE source=? AND package=? AND sha=?",
                         (source,package,sha)).fetchone()
    cp.require(row and re.fullmatch(r"/[A-Za-z0-9_.+~-]+\.apk",row[0]),"invalid artifact path")
    path=row[0]
    attempts=[]
    with tempfile.TemporaryDirectory(prefix="aex-fetch-") as tmp:
        for base in urls:
            cp.require(ap.catalog_row(db,source,package,sha,current_time())==baseline,
                       "catalog changed before fetch")
            target=Path(tmp)/"artifact.apk"
            if target.exists():target.unlink()
            rc,http=fetch(base+path,target,size)
            cp.require(ap.catalog_row(db,source,package,sha,current_time())==baseline,
                       "catalog changed during transfer")
            if http in (404,410,429,500,502,503,504) or (http==0 and rc in (6,7,28,52,55,56)):
                attempts.append({"origin":base,"status":"unavailable","http":http})
                continue
            # Size/digest contradictions on a completed HTTP 200 hold the source.
            if http==200 and rc==63:
                cs.hold(db,source,"artifact_size_mismatch",current_time())
                raise cp.Rejected("source held: transfer exceeds signed size")
            cp.require(rc==0 and http==200,"transport rejected")
            cp.require(target.is_file() and not target.is_symlink(),"invalid transport artifact")
            if target.stat().st_size!=size:
                cs.hold(db,source,"artifact_size_mismatch",current_time())
                raise cp.Rejected("source held: signed size mismatch")
            with target.open("rb") as f:
                digest=hashlib.file_digest(f,"sha256").hexdigest()
            if digest!=sha:
                cs.hold(db,source,"artifact_digest_mismatch",current_time())
                raise cp.Rejected("source held: signed digest mismatch")
            receipt=ap.verify(db,source,package,sha,target,sdk,current_time())
            cp.require(ap.catalog_row(db,source,package,sha,current_time())==baseline,
                       "catalog changed during fetch")
            attempts.append({"origin":base,"status":"verified","http":http})
            receipt["transport_attempts"]=attempts
            return receipt
    raise cp.Rejected("all approved origins unavailable")

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for field in ("database","source","package","sha256","sdk_build_tools"):p.add_argument(field)
    a=p.parse_args()
    try:
        print(json.dumps(acquire(Path(a.database),a.source,a.package,a.sha256,
                                 Path(a.sdk_build_tools),time.time_ns()//1000000),sort_keys=True))
    except (ValueError,TypeError,OSError,sqlite3.Error,subprocess.SubprocessError):
        print("REJECTED: acquisition, trust or transport policy failed",file=sys.stderr);return 1
    return 0

if __name__=="__main__":sys.exit(main())
