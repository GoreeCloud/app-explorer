"""Host-only App Explorer admission to UCLI ADM strict resumable transfers."""
import argparse
import fcntl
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

import apk_probe as ap
import catalog_probe as cp
import catalog_store as cs
import source_fetch as sf

def private_dir(path):
    p=Path(path).absolute()
    st=p.lstat()
    cp.require(stat.S_ISDIR(st.st_mode) and st.st_uid==os.getuid() and not st.st_mode&0o077
               and p.resolve()==p,"private canonical job directory required")
    return p

def binary_pin(path,expected):
    p=Path(path).absolute()
    st=p.lstat()
    cp.require(p.resolve()==p and stat.S_ISREG(st.st_mode) and not st.st_mode&0o022
               and bool(st.st_mode&0o111),"reviewed regular ADM executable required")
    with p.open("rb") as f:
        cp.require(hashlib.file_digest(f,"sha256").hexdigest()==cp.digest(expected),"ADM binary digest mismatch")
    return p

def baseline(db,source,package,sha,now,origin_index):
    cp.require(source in sf.ORIGINS,"unknown source")
    cp.require(isinstance(package,str) and cs.PACKAGE.fullmatch(package),"invalid package")
    sha=cp.digest(sha)
    row=ap.catalog_row(db,source,package,sha,now)
    pin,origins=sf.ORIGINS[source]
    cp.require(row[5]==pin,"repository pin mismatch")
    cp.integer(origin_index,0,len(origins)-1)
    cp.integer(row[1],1,sf.MAX_TRANSFER)
    with cs.connection(db) as c:
        path=c.execute("SELECT path FROM releases WHERE source=? AND package=? AND sha=?",
                       (source,package,sha)).fetchone()
    cp.require(path and re.fullmatch(r"/[A-Za-z0-9_.+~-]+\.apk",path[0]),"invalid artifact path")
    return {"source":source,"package":package,"sha256":sha,"catalog_row":list(row),
            "url":origins[origin_index]+path[0]}

def run(db,workspace,source,package,sha,sdk,adm,adm_sha,origin_index=0,runner=subprocess.run,now_ms=None):
    start=time.monotonic_ns()
    now_ms=time.time_ns()//1000000 if now_ms is None else now_ms
    def now():return now_ms+(time.monotonic_ns()-start)//1000000
    root=private_dir(workspace)
    exe=binary_pin(adm,adm_sha)
    bound=baseline(db,source,package,sha,now(),origin_index)
    key=hashlib.sha256(cs.canonical({"binding":bound,"adm_sha256":cp.digest(adm_sha)})).hexdigest()
    job=root/key
    try:job.mkdir(mode=0o700)
    except FileExistsError:pass
    private_dir(job)
    lock=os.open(job/"aex.lock",os.O_CREAT|os.O_RDWR|os.O_NOFOLLOW,0o600)
    try:
        st=os.fstat(lock)
        cp.require(stat.S_ISREG(st.st_mode) and st.st_uid==os.getuid() and st.st_nlink==1
                   and not st.st_mode&0o077,"invalid lock")
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        cp.require(baseline(db,source,package,sha,now(),origin_index)==bound,"catalog changed")
        artifact=job/"artifact.apk"
        if not artifact.exists() and not artifact.is_symlink():
            args=[str(exe),"get","--strict-size",str(bound["catalog_row"][1]),"--sha256",bound["sha256"],
                  "--out",str(artifact),"--threads","2","--chunk-mib","4","--retries","0",
                  "--timeout","75s","--json",bound["url"]]
            result=runner(args,capture_output=True,text=True,timeout=300,
                          env={**os.environ,"LC_ALL":"C"})
            cp.require(result.returncode==0,"ADM transfer incomplete or rejected; private recovery state retained")
        cp.require(baseline(db,source,package,sha,now(),origin_index)==bound,"catalog changed during transfer")
        receipt=ap.verify(db,source,package,bound["sha256"],artifact,sdk,now())
        cp.require(baseline(db,source,package,sha,now(),origin_index)==bound,"catalog changed during inspection")
        receipt["download_engine"]="UCLI ADM strict host candidate"
        receipt["adm_sha256"]=cp.digest(adm_sha)
        receipt["job_id"]=key
        return receipt
    finally:
        os.close(lock)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for field in ("database","workspace","source","package","sha256","sdk_build_tools","adm_binary","adm_sha256"):
        p.add_argument(field)
    p.add_argument("--origin-index",type=int,default=0)
    a=p.parse_args()
    try:
        r=run(Path(a.database),Path(a.workspace),a.source,a.package,a.sha256,Path(a.sdk_build_tools),
              Path(a.adm_binary),a.adm_sha256,a.origin_index)
        print(json.dumps(r,sort_keys=True))
    except (ValueError,TypeError,OSError,sqlite3.Error,subprocess.SubprocessError):
        print("REJECTED: strict acquisition incomplete or trust check failed",file=sys.stderr)
        return 1
    return 0

if __name__=="__main__":sys.exit(main())
