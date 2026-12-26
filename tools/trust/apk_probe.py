"""Host-only APK evidence verifier; never executes or installs an APK."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import tempfile
import time

import catalog_store as cs
import catalog_probe as cp

MAX_APK = 256 * 1024 * 1024

def signer_set(output):
    count = re.findall(r"^Number of signers: ([0-9]+)$", output, re.M)
    pairs = re.findall(r"^Signer #([0-9]+) certificate SHA-256 digest: ([a-fA-F0-9]{64})$", output, re.M)
    cp.require(len(count)==1 and 1<=int(count[0])<=16 and len(pairs)==int(count[0]),
               "ambiguous signer output")
    cp.require({int(i) for i,_ in pairs}==set(range(1,int(count[0])+1)), "signer numbering")
    pins=sorted(cp.digest(p) for _,p in pairs)
    cp.require(len(set(pins))==len(pins),"duplicate signer")
    return pins

def manifest_identity(output):
    lines=[line for line in output.splitlines() if line.startswith("package: ")]
    cp.require(len(lines)==1,"ambiguous package output")
    m=re.match(r"^package: name='([^']+)' versionCode='([0-9]+)'(?: |$)",lines[0])
    cp.require(m is not None and cs.PACKAGE.fullmatch(m[1]),"invalid package identity")
    cp.require(not re.search(r"(?:^| )split='[^']+'",lines[0]),"split not supported")
    return m[1],cp.integer(int(m[2]),0,cp.MAX_INT)

def tool(sdk,name,args):
    executable=(Path(sdk)/name).resolve(strict=True)
    result=subprocess.run([str(executable),*args],capture_output=True,text=True,encoding="utf-8",
                          timeout=60,env={**os.environ,"LC_ALL":"C"})
    cp.require(result.returncode==0,"SDK verification failed")
    return result.stdout

def verify(db,source,package,sha,apk,sdk,now_ms):
    sha=cp.digest(sha)
    cp.require(cs.PACKAGE.fullmatch(package),"invalid package")
    with cs.connection(db) as conn:
        r=conn.execute("SELECT r.version_code,r.size,r.declared_signers,s.timestamp,s.expires "
                       "FROM releases r JOIN sources s ON s.id=r.source "
                       "WHERE r.source=? AND r.package=? AND r.sha=?",(source,package,sha)).fetchone()
    cp.require(r is not None,"artifact not in catalog")
    vc,size,declared,ts,expires=r
    cp.require(ts is not None and ts<=now_ms+300000 and expires>=now_ms,"catalog not fresh")
    cp.integer(size,1,MAX_APK)
    # Both SDK tools see the same authenticated private copy, never a re-opened input.
    with tempfile.TemporaryDirectory(prefix="aex-apk-") as tmp:
        copy=Path(tmp)/"sample.apk"
        fd=os.open(apk,os.O_RDONLY|os.O_NOFOLLOW|os.O_NONBLOCK)
        with os.fdopen(fd,"rb") as inp,copy.open("xb") as out:
            before=os.fstat(inp.fileno())
            cp.require(stat.S_ISREG(before.st_mode) and before.st_size==size,"artifact size/type")
            h=hashlib.sha256();count=0
            while chunk:=inp.read(65536):
                count+=len(chunk);cp.require(count<=size,"artifact grew")
                h.update(chunk);out.write(chunk)
            after=os.fstat(inp.fileno())
            cp.require(count==size and before.st_size==after.st_size and
                       before.st_mtime_ns==after.st_mtime_ns and before.st_ctime_ns==after.st_ctime_ns,
                       "artifact changed")
            cp.require(h.hexdigest()==sha,"artifact hash mismatch")
        copy.chmod(0o400)
        pins=signer_set(tool(sdk,"apksigner",["verify","--print-certs","--verbose",str(copy)]))
        cp.require(pins==json.loads(declared),"APK signer set differs from catalog")
        actual,version=manifest_identity(tool(sdk,"aapt2",["dump","badging",str(copy)]))
        cp.require(actual==package and version==vc,"APK manifest differs from catalog")
    return {"source":source,"package":package,"version_code":vc,"sha256":sha,"size":size,
            "signers":pins,"catalog_timestamp":ts,"result":"ARTIFACT_IDENTITY_VERIFIED",
            "installation_authorized":False}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for field in ("database","source","package","sha256","apk","sdk_build_tools"):
        p.add_argument(field)
    a=p.parse_args()
    try:
        print(json.dumps(verify(Path(a.database),a.source,a.package,a.sha256,Path(a.apk),
                                Path(a.sdk_build_tools),time.time_ns()//1000000),sort_keys=True))
    except (ValueError,TypeError,OSError,subprocess.SubprocessError):
        print("REJECTED: catalog, artifact or SDK verification failed",file=sys.stderr)
        return 1
    return 0

if __name__=="__main__":
    sys.exit(main())
