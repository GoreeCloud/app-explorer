import pathlib,sys,unittest,hashlib,tempfile,json
from unittest.mock import patch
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
    def test_permissions_names_only(self):
        self.assertEqual(ap.permission_evidence("package: org.example.app\nuses-permission: name='android.permission.INTERNET'\npermission: org.example.app.CUSTOM\nuses-permission-sdk-23: name='android.permission.CAMERA'", "org.example.app"),["android.permission.CAMERA","android.permission.INTERNET"])
    def test_permission_qualifiers_preserved(self):
        r=ap.permission_observations("package: org.example.app\nuses-permission: name='android.permission.NEARBY_WIFI_DEVICES' usesPermissionFlags='neverForLocation'\nuses-permission: name='android.permission.READ_EXTERNAL_STORAGE' maxSdkVersion='32'","org.example.app")
        self.assertEqual(r[0]["usesPermissionFlags"],"neverForLocation")
        self.assertEqual(r[1]["maxSdkVersion"],32)
    def test_unknown_permission_qualifier_rejected(self):
        with self.assertRaises(cp.Rejected):
            ap.permission_observations("package: org.example.app\nuses-permission: name='android.permission.INTERNET' unknown='1'","org.example.app")
    def test_permissions_wrong_package(self):
        with self.assertRaises(cp.Rejected):ap.permission_evidence("package: org.example.other", "org.example.app")
    def test_permissions_unknown_format(self):
        with self.assertRaises(cp.Rejected):ap.permission_evidence("package: org.example.app\nunknown record", "org.example.app")

class PassportTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.apk=pathlib.Path(self.tmp.name)/"sample.apk"
        self.payload=b"synthetic fixture, not an APK"
        self.apk.write_bytes(self.payload)
        self.sha=hashlib.sha256(self.payload).hexdigest()
        self.row=(2,len(self.payload),json.dumps(["a"*64]),1000,1000000,
                  "b"*64,"c"*64,"d"*64,"d"*64,"full")
    def verify(self,row_after=None,permissions=None,signer="a"*64,package="org.example.app"):
        def sdk(_sdk,name,args):
            if name=="apksigner":
                return "Number of signers: 1\nSigner #1 certificate SHA-256 digest: "+signer
            if args[1]=="badging":return "package: name='"+package+"' versionCode='2'"
            return permissions if permissions is not None else "package: org.example.app\nuses-permission: name='android.permission.INTERNET'"
        with patch.object(ap,"catalog_row",side_effect=[self.row,row_after or self.row]),patch.object(ap,"tool",side_effect=sdk):
            return ap.verify(pathlib.Path("unused"),"repo","org.example.app",self.sha,self.apk,pathlib.Path("unused"),2000)
    def test_evidence_provenance_and_no_authorization(self):
        r=self.verify()
        self.assertEqual(r["schema"],"goreecloud.app-explorer.trust-passport.v1")
        self.assertEqual(r["catalog"]["signed_entry_sha256"],"c"*64)
        self.assertEqual(r["evidence"]["vulnerabilities"],"not_assessed")
        self.assertEqual(r["requested_permission_names"],["android.permission.INTERNET"])
        self.assertFalse(r["installation_authorized"])
    def test_unknown_permission_evidence_not_empty(self):
        r=self.verify(permissions="unexpected")
        self.assertIsNone(r["requested_permission_names"])
        self.assertEqual(r["evidence"]["permission_names"],"unavailable")
    def test_changed_catalog_rejects(self):
        changed=list(self.row);changed[6]="e"*64
        with self.assertRaises(cp.Rejected):self.verify(row_after=tuple(changed))
    def test_wrong_signer_rejects(self):
        with self.assertRaises(cp.Rejected):self.verify(signer="b"*64)
    def test_wrong_manifest_rejects(self):
        with self.assertRaises(cp.Rejected):self.verify(package="org.example.other")
    def test_same_size_tampering_rejects(self):
        self.apk.write_bytes(b"x"*len(self.payload))
        with self.assertRaises(cp.Rejected):self.verify()

if __name__=="__main__":unittest.main(verbosity=2)
