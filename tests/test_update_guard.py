import pathlib,sys,tempfile,unittest,json
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"tools/trust"))
import update_guard as ug
import catalog_store as cs
import catalog_probe as cp
import source_fetch as sf

NOW=1800000000000
PKG="org.example.app"
class GuardTests(unittest.TestCase):
    def setUp(self):
        t=tempfile.TemporaryDirectory();self.addCleanup(t.cleanup)
        self.db=pathlib.Path(t.name)/"db.sqlite";cs.init(self.db)
        for n,pin in (("one","b"*64),("two","c"*64)):
            cs.enroll(self.db,n,pin)
            with cs.connection(self.db) as c:
                c.execute("UPDATE sources SET timestamp=?,entry_sha=?,index_sha=?,expires=? WHERE id=?",(NOW-1000,"d"*64,"e"*64,NOW+10000,n))
                c.execute("INSERT INTO packages VALUES (?,?)",(n,PKG))
        self.add("one",1,"1","a");self.add("one",2,"2","a");self.add("two",3,"3","a");self.add("two",4,"4","f")
        self.old={"schema":ug.pd.SCHEMA,"source":"one","package":PKG,"version_code":1,"sha256":"1"*64,"signers":["a"*64],"catalog":{"repository_pin":"b"*64},"result":"ARTIFACT_IDENTITY_VERIFIED","installation_authorized":False,"evidence":{}}
    def add(self,source,vc,h,s):
        with cs.connection(self.db) as c:
            c.execute("INSERT INTO releases VALUES (?,?,?,?,?,?,?)",(source,PKG,h*64,vc,100,"/test.apk",json.dumps([s*64])))
    def rows(self):return {r["version_code"]:r for r in ug.review(self.db,self.old,NOW)["candidates"]}
    def test_groups(self):
        r=ug.fusion(self.db,PKG,NOW);self.assertEqual(len(r["signer_groups"]),2);self.assertFalse(r["installation_authorized"])
    def test_candidate(self):
        r=self.rows();self.assertEqual(r[2]["status"],"candidate_requires_apk_verification");self.assertEqual(r[2]["reasons"],[])
    def test_same_artifact(self):self.assertIn("same_artifact",self.rows()[1]["reasons"])
    def test_cross_source(self):self.assertIn("source_change_requires_review",self.rows()[3]["reasons"])
    def test_signer_mismatch(self):self.assertIn("signer_set_differs",self.rows()[4]["reasons"])
    def test_hold(self):
        cs.hold(self.db,"one","operator_review",NOW);self.assertIn("source_held",self.rows()[2]["reasons"])
    def test_stale(self):
        with cs.connection(self.db) as c:c.execute("UPDATE sources SET expires=? WHERE id='one'",(NOW-1,))
        self.assertIn("source_stale",self.rows()[2]["reasons"])
    def test_pin_mismatch(self):
        self.old["catalog"]["repository_pin"]="0"*64;self.assertIn("repository_pin_differs",self.rows()[2]["reasons"])
    def test_no_authority(self):self.assertFalse(ug.review(self.db,self.old,NOW)["installation_authorized"])
    def test_exact_default_count(self):
        self.assertEqual(len(sf.DEFAULTS),15)
        self.assertLessEqual(sf.OPTIONAL,set(sf.ORIGINS));self.assertNotIn("FUTO",sf.DEFAULTS)
    def test_old_source_hidden_from_fusion_but_explained_in_review(self):
        with cs.connection(self.db) as c:
            c.execute("UPDATE sources SET timestamp=?,expires=? WHERE id='one'",(NOW-31*cp.DAY_MS,NOW-cp.DAY_MS))
        groups=ug.fusion(self.db,PKG,NOW)["signer_groups"]
        self.assertEqual({r["source"] for g in groups for r in g["releases"]},{"two"})
        self.assertEqual(self.rows()[2]["reasons"],["source_stale"])
    def test_invalid_package(self):
        with self.assertRaises(cp.Rejected):ug.fusion(self.db,"../bad",NOW)
if __name__=="__main__":unittest.main(verbosity=2)
