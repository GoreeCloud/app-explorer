import hashlib,pathlib,sys,tempfile,unittest,types
from unittest.mock import patch
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"tools/trust"))
import adm_download as ad
import catalog_probe as cp
class AdapterTests(unittest.TestCase):
    def setUp(self):
        t=tempfile.TemporaryDirectory();self.addCleanup(t.cleanup)
        self.root=pathlib.Path(t.name);self.exe=self.root/"adm";self.exe.write_bytes(b"fixture");self.exe.chmod(0o700)
        self.digest=hashlib.sha256(b"fixture").hexdigest()
        self.binding={"source":"FDroid","package":"org.example.app","sha256":"a"*64,
                      "catalog_row":[2,7],"url":"https://f-droid.org/repo/sample.apk"}
    def invoke(self,runner,side=None):
        with patch.object(ad,"baseline",side_effect=side or (lambda *a:self.binding)),patch.object(ad.ap,"verify",return_value={"installation_authorized":False}) as verify:
            r=ad.run(self.root/"db",self.root,"FDroid","org.example.app","a"*64,self.root,self.exe,self.digest,runner=runner,now_ms=1800000000000)
            verify.assert_called_once();return r
    def test_exact_flags_and_reuse(self):
        def runner(args,**kw):
            self.assertEqual(args[args.index("--strict-size")+1],"7")
            self.assertEqual(args[-1],self.binding["url"])
            pathlib.Path(args[args.index("--out")+1]).write_bytes(b"payload")
            return types.SimpleNamespace(returncode=0)
        r=self.invoke(runner);self.assertFalse(r["installation_authorized"])
        self.assertEqual(self.invoke(lambda *a,**k:self.fail("existing candidate should be reverified"))["job_id"],r["job_id"])
    def test_incomplete_refused(self):
        with self.assertRaises(cp.Rejected):self.invoke(lambda *a,**k:types.SimpleNamespace(returncode=1))
    def test_changed_catalog_refused(self):
        changed={**self.binding,"catalog_row":[3,7]}
        with self.assertRaises(cp.Rejected):self.invoke(lambda *a,**k:self.fail("changed catalog"),[self.binding,changed])
    def test_wrong_binary_pin(self):
        self.digest="0"*64
        with self.assertRaises(cp.Rejected):self.invoke(lambda *a,**k:self.fail("wrong binary"))
    def test_nonprivate_workspace(self):
        self.root.chmod(0o755)
        with self.assertRaises(cp.Rejected):self.invoke(lambda *a,**k:self.fail("public workspace"))
if __name__=="__main__":unittest.main(verbosity=2)
