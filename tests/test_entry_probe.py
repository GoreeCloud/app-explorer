"""Synthetic ephemeral JDK signed-JAR interoperability; no production keys or network."""
import hashlib
import pathlib
import shutil
import subprocess
import tempfile
import unittest
import warnings
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]

def run(*args, **kwargs):
    return subprocess.run(args, capture_output=True, timeout=45, **kwargs)

class EntryProbeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.path = pathlib.Path(cls.tmp.name)
        cls.classes = cls.path / "classes"
        cls.classes.mkdir()
        subprocess.run(["javac", "--release", "17", "-d", str(cls.classes),
                        str(ROOT / "tools/trust/EntryProbe.java")], check=True, timeout=30)
        cls.key = cls.path / "synthetic.p12"
        subprocess.run(["keytool", "-genkeypair", "-alias", "fixture", "-keyalg", "RSA",
                        "-keysize", "2048", "-validity", "3", "-dname", "CN=Synthetic Test Only",
                        "-storetype", "PKCS12", "-keystore", str(cls.key),
                        "-storepass", "fixture-only", "-keypass", "fixture-only"],
                       check=True, capture_output=True, timeout=30)
        cert = subprocess.check_output(["keytool", "-exportcert", "-alias", "fixture",
                        "-keystore", str(cls.key), "-storepass", "fixture-only"], timeout=30)
        cls.pin = hashlib.sha256(cert).hexdigest()
        cls.unsigned = cls.path / "unsigned.jar"
        cls.content = b'{"timestamp":123,"version":20002,"index":{"name":"/index-v2.json"}}'
        with zipfile.ZipFile(cls.unsigned, "w") as jar:
            jar.writestr("entry.json", cls.content)
        cls.signed = cls.path / "signed.jar"
        shutil.copyfile(cls.unsigned, cls.signed)
        subprocess.run(["jarsigner", "-keystore", str(cls.key), "-storepass", "fixture-only",
                        "-digestalg", "SHA-256", "-sigalg", "SHA256withRSA",
                        str(cls.signed), "fixture"], check=True, capture_output=True, timeout=30)

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def probe(self, path, pin=None):
        return run("java", "-cp", str(self.classes),
                   "org.goreecloud.appexplorer.tools.EntryProbe", str(path),
                   self.pin if pin is None else pin)

    def rejected(self, path, pin=None):
        result = self.probe(path, pin)
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertEqual(result.stdout, b"")
        self.assertIn(b"REJECTED", result.stderr)

    def rewritten(self, name, transform):
        dst = self.path / name
        with zipfile.ZipFile(self.signed) as old, zipfile.ZipFile(dst, "w") as new:
            for item in old.infolist():
                new.writestr(item.filename, transform(item.filename, old.read(item)))
        return dst

    def test_valid_exact_pin(self):
        result = self.probe(self.signed)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn(hashlib.sha256(self.content).hexdigest().encode(), result.stdout)

    def test_uppercase_pin(self):
        self.assertEqual(self.probe(self.signed, self.pin.upper()).returncode, 0)

    def test_wrong_pin(self):
        self.rejected(self.signed, "0" * 64)

    def test_invalid_pin(self):
        self.rejected(self.signed, "not-a-pin")

    def test_unsigned(self):
        self.rejected(self.unsigned)

    def test_tampered(self):
        self.rejected(self.rewritten("tampered.jar", lambda n,b: b+b"x" if n=="entry.json" else b))

    def test_duplicate_payload(self):
        dst = self.path / "duplicate.jar"
        shutil.copyfile(self.signed, dst)
        with warnings.catch_warnings(), zipfile.ZipFile(dst, "a") as jar:
            warnings.simplefilter("ignore")
            jar.writestr("entry.json", self.content)
        self.rejected(dst)

    def test_extra_payload(self):
        dst = self.path / "extra.jar"
        shutil.copyfile(self.signed, dst)
        with zipfile.ZipFile(dst, "a") as jar:
            jar.writestr("untrusted.json", b"{}")
        self.rejected(dst)

    def test_large_entry(self):
        dst = self.path / "large.jar"
        with zipfile.ZipFile(dst, "w", compression=zipfile.ZIP_DEFLATED) as jar:
            jar.writestr("entry.json", b"x" * (1024*1024+1))
        self.rejected(dst)

    def test_missing_entry(self):
        dst = self.path / "missing.jar"
        with zipfile.ZipFile(dst, "w") as jar:
            jar.writestr("other.json", b"{}")
        self.rejected(dst)

    def test_symlink(self):
        link = self.path / "link.jar"
        link.symlink_to(self.signed)
        self.rejected(link)

    def test_truncated(self):
        dst = self.path / "truncated.jar"
        dst.write_bytes(self.signed.read_bytes()[:30])
        self.rejected(dst)

if __name__ == "__main__":
    unittest.main(verbosity=2)
