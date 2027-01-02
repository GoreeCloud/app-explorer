"""Synthetic signed full-snapshot integration and transactional failure tests."""
import hashlib
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import unittest
import zipfile

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools/trust"))
import catalog_store as cs
import catalog_probe as cp

NOW=1_800_000_000_000
SIGNER="a"*64
HASH="b"*64

def catalog(ts, package="org.example.app", signer=SIGNER, sha=HASH):
    return {"repo":{"timestamp":ts},"packages":{package:{"metadata":{},
            "versions":{sha:{"file":{"name":"/sample.apk","size":100,"sha256":sha},
            "manifest":{"versionCode":1,"signer":{"sha256":[signer]}}}}}}}

class StoreTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp=tempfile.TemporaryDirectory()
        cls.root=Path(cls.tmp.name)
        cls.classes=cls.root/"classes";cls.classes.mkdir()
        subprocess.run(["javac","--release","17","-d",str(cls.classes),
                        str(ROOT/"tools/trust/EntryProbe.java")],check=True,timeout=30)
        cls.key=cls.root/"fixture.p12"
        subprocess.run(["keytool","-genkeypair","-alias","fixture","-keyalg","RSA",
                        "-keysize","2048","-validity","3","-dname","CN=Synthetic Only",
                        "-storetype","PKCS12","-keystore",str(cls.key),"-storepass","fixture-only",
                        "-keypass","fixture-only"],check=True,capture_output=True,timeout=30)
        cert=subprocess.check_output(["keytool","-exportcert","-alias","fixture",
                        "-keystore",str(cls.key),"-storepass","fixture-only"],timeout=30)
        cls.pin=hashlib.sha256(cert).hexdigest()
    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()
    def setUp(self):
        self.dir=tempfile.TemporaryDirectory(dir=self.root)
        self.addCleanup(self.dir.cleanup)
        self.path=Path(self.dir.name);self.db=self.path/"state.sqlite"
        cs.init(self.db);cs.enroll(self.db,"one",self.pin)
        self.counter=0
    def signed(self,ts,cat=None,count=1,base=None,patch=None):
        self.counter+=1
        raw=json.dumps(catalog(ts) if cat is None else cat).encode()
        f=self.path/f"{self.counter}.json";f.write_bytes(raw)
        j=self.path/f"{self.counter}.jar"
        e={"timestamp":ts,"version":30000,"index":{"name":"/index-v2.json","size":len(raw),
           "sha256":hashlib.sha256(raw).hexdigest(),"numPackages":count}}
        if base is not None:
            diff_raw=json.dumps(patch).encode()
            e["diffs"]={str(base):{"name":f"/diff/{base}.json","sha256":hashlib.sha256(diff_raw).hexdigest(),"size":len(diff_raw),"numPackages":1}}
            f.write_bytes(diff_raw)
        with zipfile.ZipFile(j,"w") as z:z.writestr("entry.json",json.dumps(e))
        subprocess.run(["jarsigner","-keystore",str(self.key),"-storepass","fixture-only",
                        "-digestalg","SHA-256","-sigalg","SHA256withRSA",str(j),"fixture"],
                        check=True,capture_output=True,timeout=30)
        return j,f
    def ingest(self,j,f,source="one",now=NOW):
        return cs.ingest(self.db,source,self.classes,j,f,now)
    def test_reopen_and_rollback(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        j,f=self.signed(NOW-2000)
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
        self.assertEqual(cs.status(self.db,NOW)[0]["timestamp"],NOW-1000)
    def test_atomic_replacement(self):
        j,f=self.signed(NOW-2000);self.ingest(j,f)
        j,f=self.signed(NOW-1000,catalog(NOW-1000,"org.example.next"));self.ingest(j,f)
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT package FROM packages").fetchall(),[("org.example.next",)])
    def test_invalid_new_snapshot_preserves_old(self):
        j,f=self.signed(NOW-2000);self.ingest(j,f)
        j,f=self.signed(NOW-1000,catalog(NOW-1000),count=2)
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
        self.assertEqual(cs.status(self.db,NOW)[0]["timestamp"],NOW-2000)
    def test_same_timestamp_conflict(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        j,f=self.signed(NOW-1000,catalog(NOW-1000,"org.example.other"))
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
    def test_idempotent(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        self.assertEqual(self.ingest(j,f)["status"],"unchanged")
    def test_variant_isolation(self):
        cs.enroll(self.db,"two",self.pin)
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        j,f=self.signed(NOW-1000,catalog(NOW-1000,signer="c"*64,sha="d"*64));self.ingest(j,f,"two")
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT count(*) FROM packages").fetchone()[0],2)
            self.assertEqual(d.execute("SELECT count(DISTINCT declared_signers) FROM releases").fetchone()[0],2)
    def test_unknown_source(self):
        j,f=self.signed(NOW-1000)
        with self.assertRaises(cp.Rejected):self.ingest(j,f,"unknown")
    def test_pin_rotation_refused(self):
        with self.assertRaises(cp.Rejected):cs.enroll(self.db,"one","c"*64)
    def test_no_implicit_creation(self):
        with self.assertRaises(FileNotFoundError):cs.status(self.path/"missing.sqlite",NOW)
        self.assertFalse((self.path/"missing.sqlite").exists())
    def test_reinit_refused(self):
        with self.assertRaises(FileExistsError):cs.init(self.db)
    def test_stale_cached_state(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        self.assertEqual(cs.status(self.db,NOW+31*cp.DAY_MS)[0]["state"],"stale")
    def test_corrupt_snapshot_rejected(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        with cs.connection(self.db) as d:d.execute("UPDATE snapshots SET raw=?", (b"bad",))
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
    def test_sql_failure_rolls_back(self):
        j,f=self.signed(NOW-2000);self.ingest(j,f)
        with cs.connection(self.db) as d:
            d.execute("CREATE TRIGGER fixture_fail BEFORE INSERT ON releases BEGIN SELECT RAISE(ABORT,'test'); END")
        j,f=self.signed(NOW-1000,catalog(NOW-1000,"org.example.next"))
        with self.assertRaises(sqlite3.Error):self.ingest(j,f)
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT package FROM packages").fetchall(),[("org.example.app",)])
            self.assertEqual(d.execute("SELECT timestamp FROM sources").fetchone()[0],NOW-2000)
    def test_invalid_semantics(self):
        ts=NOW-1000
        for kind in ("timestamp","hash","path","signer","bool","package","digit"):
            a=catalog(ts); v=a["packages"]["org.example.app"]["versions"][HASH]
            if kind=="timestamp":a["repo"]["timestamp"]+=1
            elif kind=="hash":v["file"]["sha256"]="d"*64
            elif kind=="path":v["file"]["name"]="/../app.apk"
            elif kind=="signer":v["manifest"]["signer"]["sha256"]=[]
            elif kind=="bool":v["manifest"]["versionCode"]=True
            elif kind=="digit":a=catalog(ts,"org.1bad")
            else:a=catalog(ts,"../bad")
            with self.subTest(kind=kind),self.assertRaises(cp.Rejected):
                cs.parse_catalog(json.dumps(a).encode(),ts,1)
    def test_generic_file_is_not_an_app(self):
        ts=NOW-1000
        a=catalog(ts)
        key="e"*64
        a["packages"][key]={"metadata":{},"versions":{key:{"file":{
            "name":"/categories.txt","sha256":key,"size":17},"manifest":{"versionCode":0}}}}
        j,f=self.signed(ts,a,count=2)
        r=self.ingest(j,f)
        self.assertEqual((r["packages"],r["releases"],r["non_apk"]),(1,1,1))
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT path FROM non_apk_files").fetchall(),[("/categories.txt",)])
    def test_generic_cannot_disguise_apk(self):
        ts=NOW-1000; key="e"*64
        a=catalog(ts,key,sha=key)
        with self.assertRaises(cp.Rejected):
            cs.parse_catalog(json.dumps(a).encode(),ts,1)
    def test_diff_replacement_and_full_confirmation(self):
        base=NOW-2000; target=NOW-1000
        j,f=self.signed(base);self.ingest(j,f)
        next_cat=catalog(target,"org.example.next")
        patch={"repo":{"timestamp":target},"packages":{"org.example.app":None,
               "org.example.next":next_cat["packages"]["org.example.next"]}}
        j,f=self.signed(target,next_cat,base=base,patch=patch)
        r=cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
        self.assertEqual(r["status"],"accepted")
        self.assertEqual(cs.search(self.db,"example next",NOW)[0]["package"],"org.example.next")
        self.assertEqual(cs.search(self.db,"example app",NOW),[])
        f.write_bytes(json.dumps(next_cat).encode())
        self.assertEqual(self.ingest(j,f)["status"],"unchanged")
        with cs.connection(self.db) as d:
            row=d.execute("SELECT raw_sha,kind FROM snapshots").fetchone()
            self.assertEqual(row[1],"diff")
            self.assertNotEqual(row[0],d.execute("SELECT index_sha FROM sources").fetchone()[0])
    def test_diff_conflicting_full_confirmation(self):
        base=NOW-2000;target=NOW-1000
        j,f=self.signed(base);self.ingest(j,f)
        full=catalog(target)
        patch={"repo":{"timestamp":target},"packages":{"org.example.app":{"metadata":{"flag":True}}}}
        j,f=self.signed(target,full,base=base,patch=patch)
        cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
        f.write_bytes(json.dumps(full).encode())
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
        self.assertEqual(cs.status(self.db,NOW)[0]["timestamp"],target)
    def test_diff_tampered_bytes_preserve_baseline(self):
        base=NOW-2000; target=NOW-1000
        j,f=self.signed(base);self.ingest(j,f)
        j,f=self.signed(target,base=base,patch={"repo":{"timestamp":target}})
        f.write_bytes(f.read_bytes()+b" ")
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
        self.assertEqual(cs.status(self.db,NOW)[0]["timestamp"],base)
    def test_diff_invalid_semantics_preserve_baseline(self):
        base=NOW-2000; target=NOW-1000
        j,f=self.signed(base);self.ingest(j,f)
        j,f=self.signed(target,base=base,patch={"repo":{"timestamp":target},"packages":{"org.example.app":None}})
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
        self.assertEqual(cs.status(self.db,NOW)[0]["timestamp"],base)
    def test_diff_wrong_base(self):
        j,f=self.signed(NOW-2000);self.ingest(j,f)
        j,f=self.signed(NOW-1000,base=NOW-3000,patch={"repo":{"timestamp":NOW-1000}})
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
    def test_diff_corrupt_base(self):
        base=NOW-2000; target=NOW-1000
        j,f=self.signed(base);self.ingest(j,f)
        with cs.connection(self.db) as d:d.execute("UPDATE snapshots SET raw=?",(b"bad",))
        j,f=self.signed(target,base=base,patch={"repo":{"timestamp":target}})
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True)
    def test_merge_patch(self):
        self.assertEqual(cs.merge_patch({"a":{"b":1,"c":2},"arr":[1,2]},
               {"a":{"b":None,"d":3},"arr":[9]}),{"a":{"c":2,"d":3},"arr":[9]})
    def test_search_localized_names_and_stale(self):
        a=catalog(NOW-1000);a["packages"]["org.example.app"]["metadata"]["name"]={"en-US":"Signal Garden","de":"Garten"}
        j,f=self.signed(NOW-1000,a);self.ingest(j,f)
        self.assertEqual(cs.search(self.db,"sig gar",NOW)[0]["package"],"org.example.app")
        # Past the publisher's own limit but within 30 days: shown with a label.
        with cs.connection(self.db) as d:d.execute("UPDATE sources SET expires=?",(NOW+14*cp.DAY_MS,))
        self.assertEqual(cs.search(self.db,"garten",NOW+20*cp.DAY_MS)[0]["state"],"stale")
        self.assertEqual(cs.search(self.db,'signal OR nonexistent',NOW),[])
        self.assertEqual(cs.variants(self.db,"org.example.app",NOW)[0]["declared_signers"],[SIGNER])
    def test_source_not_updated_in_30_days_is_not_shown(self):
        signed=NOW-1000
        j,f=self.signed(signed);self.ingest(j,f)
        last=signed+30*cp.DAY_MS
        self.assertEqual(len(cs.search(self.db,"example",last)),1)
        self.assertEqual(len(cs.variants(self.db,"org.example.app",last)),1)
        self.assertTrue(cs.status(self.db,last)[0]["shown"])
        self.assertEqual(cs.search(self.db,"example",last+1),[])
        self.assertEqual(cs.variants(self.db,"org.example.app",last+1),[])
        self.assertEqual((cs.status(self.db,last+1)[0]["shown"],cs.status(self.db,last+1)[0]["state"]),(False,"stale"))
    def test_hidden_source_returns_after_an_update(self):
        later=NOW+40*cp.DAY_MS
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        self.assertEqual(cs.search(self.db,"example",later),[])
        j,f=self.signed(later-1000);self.ingest(j,f,now=later)
        self.assertEqual(len(cs.search(self.db,"example",later)),1)
    def test_search_bad_input(self):
        for q in ("", "***", "x "*13):
            with self.subTest(q=q),self.assertRaises(cp.Rejected):cs.search(self.db,q,NOW)
    def test_search_transaction_rollback(self):
        j,f=self.signed(NOW-2000);self.ingest(j,f)
        with cs.connection(self.db) as d:d.execute("CREATE TRIGGER fail_insert BEFORE INSERT ON releases BEGIN SELECT RAISE(ABORT,'test'); END")
        j,f=self.signed(NOW-1000,catalog(NOW-1000,"org.example.next"))
        with self.assertRaises(sqlite3.Error):self.ingest(j,f)
        self.assertEqual(cs.search(self.db,"example app",NOW)[0]["package"],"org.example.app")
        self.assertEqual(cs.search(self.db,"example next",NOW),[])
    def test_hold_blocks_ingest_and_labels_search(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        cs.hold(self.db,"one","operator_review",NOW)
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"held")
        self.assertEqual(cs.search(self.db,"example",NOW)[0]["state"],"held")
        with self.assertRaises(cp.Rejected):self.ingest(j,f)
        cs.ingest(self.db,"one",self.classes,j,f,NOW,recover=True)
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"cached")
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT event FROM sentinel_events ORDER BY id").fetchall(),[("hold",),("recovery",)])
    def test_failed_recovery_preserves_hold(self):
        j,f=self.signed(NOW-1000);self.ingest(j,f)
        cs.hold(self.db,"one","operator_review",NOW)
        f.write_bytes(b"bad")
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,recover=True)
        self.assertEqual(cs.status(self.db,NOW)[0]["state"],"held")
    def test_recovery_requires_full_and_hold(self):
        j,f=self.signed(NOW-1000)
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,recover=True)
        cs.hold(self.db,"one","operator_review",NOW)
        with self.assertRaises(cp.Rejected):cs.ingest(self.db,"one",self.classes,j,f,NOW,diff=True,recover=True)
    def test_migration_preserves_enrollment(self):
        with cs.connection(self.db) as d:
            d.execute("DROP TABLE source_holds");d.execute("DROP TABLE sentinel_events")
            d.execute("PRAGMA user_version=2")
        cs.migrate_v2(self.db)
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT pin FROM sources WHERE id='one'").fetchone()[0],self.pin)
        with self.assertRaises(cp.Rejected):cs.migrate_v2(self.db)
    def test_old_schema_refused(self):
        with cs.connection(self.db) as d:d.execute("PRAGMA user_version=1")
        with self.assertRaises(cp.Rejected):cs.status(self.db,NOW)
    def test_private_workspace(self):
        self.path.chmod(0o755)
        try:
            with self.assertRaises(cp.Rejected):cs.status(self.db,NOW)
        finally:self.path.chmod(0o700)
    def test_symlink_db(self):
        p=self.path/"link.sqlite";p.symlink_to(self.db)
        with self.assertRaises(cp.Rejected):cs.status(p,NOW)

if __name__=="__main__":
    unittest.main(verbosity=2)
