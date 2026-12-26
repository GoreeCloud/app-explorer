import pathlib,sys,unittest
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"tools/trust"))
import apk_probe as ap
import catalog_probe as cp

class ApkEvidenceTests(unittest.TestCase):
    def test_signer_set(self):
        self.assertEqual(ap.signer_set("Number of signers: 2\nSigner #2 certificate SHA-256 digest: "+"b"*64+"\nSigner #1 certificate SHA-256 digest: "+"a"*64),["a"*64,"b"*64])
    def test_missing_signers(self):
        with self.assertRaises(cp.Rejected):ap.signer_set("Number of signers: 1")
    def test_duplicate_number(self):
        with self.assertRaises(cp.Rejected):ap.signer_set("Number of signers: 2\nSigner #1 certificate SHA-256 digest: "+"a"*64+"\nSigner #1 certificate SHA-256 digest: "+"b"*64)
    def test_manifest(self):
        self.assertEqual(ap.manifest_identity("package: name='org.example.app' versionCode='2' versionName='1.0'"),("org.example.app",2))
    def test_split(self):
        with self.assertRaises(cp.Rejected):ap.manifest_identity("package: name='org.example.app' versionCode='2' split='feature'")
    def test_invalid_package(self):
        with self.assertRaises(cp.Rejected):ap.manifest_identity("package: name='../foo' versionCode='2'")
if __name__=="__main__":unittest.main(verbosity=2)
