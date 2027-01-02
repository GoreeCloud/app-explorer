"""Host-only Source Fusion and Update Guard advisory; never authorizes installation."""
import argparse
import json
from pathlib import Path
import sqlite3
import sys
import time
import catalog_probe as cp
import catalog_store as cs
import permission_delta as pd

def catalog_variants(db, package, now_ms):
    cp.require(isinstance(package,str) and len(package)<=255 and cs.PACKAGE.fullmatch(package),"invalid package")
    with cs.connection(db) as c:
        rows=c.execute("""SELECT r.source,r.sha,r.version_code,r.size,r.declared_signers,
              s.pin,s.timestamp,s.expires,h.reason
              FROM releases r JOIN sources s ON r.source=s.id
              LEFT JOIN source_holds h ON h.source=s.id WHERE r.package=?
              ORDER BY r.version_code DESC,r.source,r.sha LIMIT 2001""",(package,)).fetchall()
    cp.require(len(rows)<=2000,"variant limit; no partial ranking")
    result=[]
    for source,sha,version,size,signers,pin,ts,expires,hold in rows:
        pins=json.loads(signers)
        cp.require(isinstance(pins,list) and 1<=len(pins)<=16,"invalid signer set")
        pins=sorted(cp.digest(x) for x in pins)
        cp.require(len(pins)==len(set(pins)),"duplicate signer")
        state="held" if hold else "unavailable" if ts is None or expires is None else "future" if ts>now_ms+300000 else "stale" if expires<now_ms else "cached"
        result.append({"source":source,"sha256":cp.digest(sha),"version_code":version,
                       "size":size,"declared_signers":pins,"repository_pin":cp.digest(pin),"state":state,
                       "shown":cs.shown(ts,now_ms)})
    return result

def fusion(db,package,now_ms):
    groups={}
    # Discovery hides old sources. Review below still explains them for an installed app.
    for row in catalog_variants(db,package,now_ms):
        if row["shown"]:groups.setdefault(tuple(row["declared_signers"]),[]).append(row)
    return {"package":package,"evidence_scope":"catalog_declared_signers_only",
            "signer_groups":[{"declared_signers":list(k),"releases":v} for k,v in sorted(groups.items())],
            "installation_authorized":False}

def review(db,old,now_ms):
    package,source,pin,pins=pd.identity(old)
    variants=catalog_variants(db,package,now_ms)
    results=[]
    for row in variants:
        reasons=[]
        if row["state"]!="cached":reasons.append("source_"+row["state"])
        if row["declared_signers"]!=pins:reasons.append("signer_set_differs")
        if row["source"]!=source:reasons.append("source_change_requires_review")
        elif row["repository_pin"]!=pin:reasons.append("repository_pin_differs")
        if row["version_code"]<=old["version_code"]:reasons.append("not_higher_version")
        if row["sha256"]==cp.digest(old["sha256"]):reasons.append("same_artifact")
        results.append({**row,"status":"blocked" if reasons else "candidate_requires_apk_verification",
                        "reasons":reasons})
    return {"package":package,"baseline_version":old["version_code"],"baseline_source":source,
            "evidence_scope":"local_receipt_and_catalog_advisory_only","candidates":results,
            "installation_authorized":False}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("database",type=Path)
    sub=p.add_subparsers(dest="command",required=True)
    f=sub.add_parser("fusion");f.add_argument("package")
    u=sub.add_parser("review");u.add_argument("receipt")
    a=p.parse_args()
    try:
        now=time.time_ns()//1000000
        result=fusion(a.database,a.package,now) if a.command=="fusion" else review(a.database,pd.load(a.receipt),now)
        print(json.dumps(result,sort_keys=True))
    except (ValueError,TypeError,OSError,KeyError,sqlite3.Error,RecursionError):
        print("REJECTED: catalog or baseline receipt policy failed",file=sys.stderr);return 1
    return 0

if __name__=="__main__":sys.exit(main())
