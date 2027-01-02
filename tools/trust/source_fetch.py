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
    'Bitwarden': ('bc54ea6fd1cd5175bcccc47c561c5726e1c3ed7e686b6db4b18bac843a3efe6c', ('https://mobileapp.bitwarden.com/fdroid/repo',)),
    'Cryptomator': ('f7c3ec3b0d588d3cb52983e9eb1a7421c93d4339a286398e71d7b651e8d8ecdd', ('https://static.cryptomator.org/android/fdroid/repo',)),
    'FDroid': ('43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab', ('https://f-droid.org/repo',)),
    'FUTO': ('39d47869d29cbfce4691d9f7e6946a7b6d7e6ff4883497e6e675744ecdfa6d6d', ('https://app.futo.org/fdroid/repo',)),
    'Fedilab': ('11f0a69910a4280e2cd3ccc3146337d006be539b18e1a9feace15ff757a94feb', ('https://fdroid.fedilab.app/repo',)),
    'Guardian': ('b7c2eefd8dac7806af67dfcd92eb18126bc08312a7f2d6f3862e46013c7a6135', ('https://guardianproject.github.io/fdroid-repo/fdroid/repo', 'https://guardianproject.info/fdroid/repo')),
    'IronFox': ('c5e291b5a571f9c8cd9a9799c2c94e02ec9703948893f2ca756d67b94204f904', ('https://fdroid.ironfoxoss.org/fdroid/repo',)),
    'IzzyOnDroid': ('3bf0d6abfeae2f401707b6d966be743bf0eee49c2561b9ba39073711f628937a', ('https://apt.izzysoft.de/fdroid/repo',)),
    'KDE': ('13784ba6c80ff4e2181e55c56f961eed5844cea16870d3b38d58780b85e1158f', ('https://cdn.kde.org/android/stable-releases/fdroid/repo',)),
    'MM20': ('156fbab952f6996415f198f3f29628d24b30e725b0f07a2b49c3a9b5161eee1a', ('https://fdroid.mm20.de/repo',)),
    'Molly': ('3b7e93b1fe32c6e35a93d6ddfc5afbeb1239a7c6ea6af20ff33ed53cdc38b04a', ('https://molly.im/fdroid/repo',)),
    'Session': ('db0e5297eb65cc22d6bd93c869943bdcfcb6a07dc69a48a0dd8c7ba698ec04e6', ('https://fdroid.getsession.org/fdroid/repo',)),
    'SimpleX': ('9f358ff284d1f71656a2bfaf0e005deae6aa14143720e089f11ff2ddcfeb01ba', ('https://app.simplex.chat/fdroid/repo',)),
    'SpiritCroc': ('6612ade7e93174a589cf5ba26ed3ab28231a789640546c8f30375ef045bc9242', ('https://s2.spiritcroc.de/fdroid/repo',)),
    'cgeo': ('370bb4d550c391d5dccb6c81fd82fda4892964764e085a09b7e075e9bad5ed98', ('https://fdroid.cgeo.org/fdroid/repo',)),
    'microG': ('9bd06727e62796c0130eb6dab39b73157451582cbd138e86c468acc395d14165', ('https://microg.org/fdroid/repo',)),
}
# Reviewed, but only used when a person adds them. Everything else is a default.
OPTIONAL = frozenset(('FUTO',))
DEFAULTS = tuple(sorted(set(ORIGINS) - OPTIONAL))
MAX_TRANSFER = ap.MAX_APK  # never fetch what the inspector would refuse for its size

def transport(url, path, size):
    # -q first prevents user curl config; explicit HTTPS only, no redirects or proxies.
    # Large files get more time, at no less than about 1 MiB per second.
    seconds=75+size//(1024*1024)
    result=subprocess.run(["/usr/bin/curl","-q","--silent","--show-error",
        "--noproxy","*","--proto","=https","--connect-timeout","10","--max-time",str(seconds),
        "--max-filesize",str(size),"--output",str(path),"--write-out","%{http_code}",url],
        capture_output=True,text=True,timeout=seconds+5)
    code=result.stdout.strip()
    cp.require(re.fullmatch(r"[0-9]{3}",code) is not None,"invalid transport response")
    return result.returncode,int(code)

def unavailable(rc,http):
    # Delivery failure only; never used for a completed but contradictory transfer.
    return http in (404,410,429,500,502,503,504) or (http==0 and rc in (6,7,28,52,55,56))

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
            if unavailable(rc,http):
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
