"""Synthetic delivery and local receipt comparison tests."""
import hashlib
import pathlib
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"tools/trust"))
import source_fetch as sf
import permission_delta as pd
import catalog_probe as cp
import catalog_store as cs

PAYLOAD=b"synthetic artifact"
SHA=hashlib.sha256(PAYLOAD).hexdigest()
PIN=sf.ORIGINS["Guardian"][0]
NOW=1800000000000

class FetchTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.db=pathlib.Path(self.tmp.name)/"state.sqlite"
        cs.init(self.db);cs.enroll(self.db,"Guardian",PIN)
        with cs.connection(self.db) as d:
            d.execute("INSERT INTO packages VALUES (?,?)",("Guardian","org.example.app"))
            d.execute("INSERT INTO releases VALUES (?,?,?,?,?,?,?)",("Guardian","org.example.app",SHA,1,len(PAYLOAD),"/test.apk",'["'+"a"*64+'"]'))
        self.row=(1,len(PAYLOAD),'["'+"a"*64+'"]',NOW-1000,NOW+100000,PIN,"b"*64,"c"*64,"c"*64,"full")
        self.calls=[]
    def run_fetch(self,outcomes):
        outcomes=iter(outcomes)
        def fetch(url,path,size):
            self.calls.append(url)
            rc,http,data=next(outcomes)
            if data is not None:path.write_bytes(data)
            return rc,http
        with patch.object(sf.ap,"catalog_row",return_value=self.row),patch.object(sf.ap,"verify",return_value={"installation_authorized":False}):
            return sf.acquire(self.db,"Guardian","org.example.app",SHA,pathlib.Path("unused"),NOW,fetch)
    def test_fallback(self):
        r=self.run_fetch([(0,404,b"missing"),(0,200,PAYLOAD)])
        self.assertEqual([a["status"] for a in r["transport_attempts"]],["unavailable","verified"])
        self.assertEqual(len(self.calls),2)
        self.assertIsNone(cs.status(self.db,NOW)[0].get("hold"))
    def test_large_file_gets_more_time_within_the_same_limits(self):
        with patch.object(sf.subprocess,"run") as run:
            run.return_value.stdout="200";run.return_value.returncode=0
            for size,seconds in ((1,75),(171*1024*1024,246)):
                sf.transport("https://a.example/x",pathlib.Path("unused"),size)
                args,options=run.call_args
                self.assertEqual(args[0][args[0].index("--max-time")+1],str(seconds))
                self.assertEqual(args[0][args[0].index("--max-filesize")+1],str(size))
                self.assertGreater(options["timeout"],seconds)
        self.assertEqual(sf.MAX_TRANSFER,sf.ap.MAX_APK)
    def test_digest_contradiction_holds_no_retry(self):
        with self.assertRaises(cp.Rejected):self.run_fetch([(0,200,b"x"*len(PAYLOAD))])
        self.assertEqual(len(self.calls),1)
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"held")
    def test_size_contradiction(self):
        with self.assertRaises(cp.Rejected):self.run_fetch([(0,200,b"x")])
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"held")
    def test_redirect_rejected_no_retry(self):
        with self.assertRaises(cp.Rejected):self.run_fetch([(0,302,None)])
        self.assertEqual(len(self.calls),1)
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"empty")
    def test_tls_failure_no_retry(self):
        with self.assertRaises(cp.Rejected):self.run_fetch([(60,0,None)])
        self.assertEqual(len(self.calls),1)
    def test_real_catalog_gate_refuses_hold(self):
        with cs.connection(self.db) as d:
            d.execute("UPDATE sources SET timestamp=?,entry_sha=?,index_sha=?,expires=? WHERE id='Guardian'",(NOW-1000,"b"*64,"c"*64,NOW+100000))
            d.execute("INSERT INTO snapshots VALUES (?,?,?,?)",("Guardian",b"synthetic","c"*64,"full"))
        self.assertEqual(sf.ap.catalog_row(self.db,"Guardian","org.example.app",SHA,NOW)[5],PIN)
        cs.hold(self.db,"Guardian","operator_review",NOW)
        with self.assertRaises(cp.Rejected):sf.ap.catalog_row(self.db,"Guardian","org.example.app",SHA,NOW)
    def test_unknown_origin(self):
        with self.assertRaises(cp.Rejected):sf.acquire(self.db,"unknown","org.example.app",SHA,pathlib.Path("unused"),NOW)
    def test_origin_pin_mismatch(self):
        self.row=(*self.row[:5],"f"*64,*self.row[6:])
        with self.assertRaises(cp.Rejected):self.run_fetch([])
        self.assertEqual(self.calls,[])

def receipt(v,rows):
    return {"schema":pd.SCHEMA,"source":"repo","package":"org.example.app",
        "version_code":v,"sha256":str(v)*64,"signers":["a"*64],
        "catalog":{"repository_pin":"b"*64},"result":"ARTIFACT_IDENTITY_VERIFIED",
        "installation_authorized":False,"evidence":{"permission_names":"observed_names"},
        "permission_observations":rows,"requested_permission_names":sorted({r["name"] for r in rows})}

def perm(name,**kwargs):return {"name":name,"tag":"uses-permission",**kwargs}

class DeltaTests(unittest.TestCase):
    def setUp(self):
        self.a=receipt(1,[perm("a.keep"),perm("a.remove"),perm("a.change",maxSdkVersion=28)])
        self.b=receipt(2,[perm("a.keep"),perm("a.add"),perm("a.change",maxSdkVersion=33)])
    def test_categories(self):
        r=pd.compare(self.a,self.b)
        self.assertEqual(r["added"],["a.add"]);self.assertEqual(r["removed"],["a.remove"])
        self.assertEqual(r["unchanged"],["a.keep"]);self.assertEqual(r["changed"][0]["name"],"a.change")
        self.assertFalse(r["installation_authorized"])
    def test_unknown_not_empty(self):
        self.b["evidence"]["permission_names"]="unavailable"
        self.assertIsNone(pd.compare(self.a,self.b)["added"])
    def test_signer_mismatch(self):
        self.b["signers"]=["c"*64]
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)
    def test_source_mismatch(self):
        self.b["source"]="other"
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)
    def test_non_upgrade(self):
        with self.assertRaises(cp.Rejected):pd.compare(self.b,self.a)
    def test_reused_artifact_digest_rejected(self):
        self.b["sha256"]=self.a["sha256"]
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)
    def test_inconsistent_names(self):
        self.b["requested_permission_names"]=[]
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)
    def test_unknown_qualifier(self):
        self.b["permission_observations"][0]["unexpected"]=True
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)
    def test_receipt_is_not_authority(self):
        self.b["installation_authorized"]=True
        with self.assertRaises(cp.Rejected):pd.compare(self.a,self.b)

if __name__=="__main__":unittest.main(verbosity=2)
