"""Compare local Trust Passport observations; never authorize updates."""
import argparse
import json
from pathlib import Path
import re
import sys

import apk_probe as ap
import catalog_probe as cp
import catalog_store as cs

SCHEMA="goreecloud.app-explorer.trust-passport.v1"
MAX_RECEIPT=1024*1024

def observations(r):
    if r["evidence"].get("permission_names")!="observed_names":
        return None
    rows=r.get("permission_observations")
    cp.require(isinstance(rows,list) and len(rows)<=1024,"invalid observations")
    result={}
    for row in rows:
        cp.require(isinstance(row,dict) and set(row)<=
                   {"name","tag","maxSdkVersion","usesPermissionFlags"},"invalid observation")
        name=row.get("name");tag=row.get("tag")
        cp.require(isinstance(name,str) and ap.PERMISSION_NAME.fullmatch(name)
                   and isinstance(tag,str) and re.fullmatch(r"uses-permission(?:-sdk-[0-9]+)?",tag),
                   "invalid observation identity")
        if "maxSdkVersion" in row:cp.integer(row["maxSdkVersion"],0,999999999)
        if "usesPermissionFlags" in row:
            cp.require(isinstance(row["usesPermissionFlags"],str) and
                       re.fullmatch(r"[A-Za-z0-9_|]{1,100}",row["usesPermissionFlags"]),"invalid flags")
        result.setdefault(name,set()).add(cs.canonical(row).decode())
    cp.require(r.get("requested_permission_names")==sorted(result),"inconsistent permission names")
    return result

def identity(r):
    cp.require(isinstance(r,dict) and r.get("schema")==SCHEMA and
               r.get("result")=="ARTIFACT_IDENTITY_VERIFIED" and
               r.get("installation_authorized") is False,"unsupported receipt")
    cp.require(isinstance(r.get("package"),str) and cs.PACKAGE.fullmatch(r["package"]),"invalid package")
    cp.require(isinstance(r.get("source"),str) and cs.ID.fullmatch(r["source"]),"invalid source")
    cp.integer(r.get("version_code"),0,cp.MAX_INT);cp.digest(r.get("sha256"))
    pins=r.get("signers")
    cp.require(isinstance(pins,list) and 1<=len(pins)<=16,"invalid signers")
    normalized=sorted(cp.digest(x) for x in pins)
    cp.require(len(set(normalized))==len(normalized),"duplicate signer")
    cp.require(isinstance(r.get("catalog"),dict) and isinstance(r.get("evidence"),dict),"missing evidence")
    return r["package"],r["source"],cp.digest(r["catalog"].get("repository_pin")),normalized

def compare(old,new):
    a,b=identity(old),identity(new)
    cp.require(a==b,"package, source, repository pin or signer set differs")
    cp.require(new["version_code"]>old["version_code"],"target is not a higher version")
    cp.require(cp.digest(new["sha256"])!=cp.digest(old["sha256"]),"artifact digest reused across versions")
    x,y=observations(old),observations(new)
    base={"package":a[0],"source":a[1],"from_version":old["version_code"],
          "to_version":new["version_code"],"from_sha256":old["sha256"],"to_sha256":new["sha256"],
          "installation_authorized":False,"evidence_scope":"local_receipt_comparison_only"}
    if x is None or y is None:
        return {**base,"status":"unavailable","added":None,"removed":None,"changed":None,"unchanged":None}
    common=set(x)&set(y)
    return {**base,"status":"compared","added":sorted(set(y)-set(x)),
            "removed":sorted(set(x)-set(y)),"unchanged":sorted(k for k in common if x[k]==y[k]),
            "changed":[{"name":k,"before":[json.loads(v) for v in sorted(x[k])],
                         "after":[json.loads(v) for v in sorted(y[k])]}
                        for k in sorted(common) if x[k]!=y[k]]}

def load(path):
    with Path(path).open("rb") as f:data=f.read(MAX_RECEIPT+1)
    cp.require(len(data)<=MAX_RECEIPT,"receipt too large")
    return cs.strict_json(data)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("before");p.add_argument("after");a=p.parse_args()
    try:print(json.dumps(compare(load(a.before),load(a.after)),sort_keys=True))
    except (ValueError,TypeError,OSError,KeyError,RecursionError):
        print("REJECTED: incompatible or malformed receipt",file=sys.stderr);return 1
    return 0

if __name__=="__main__":sys.exit(main())
