"""Offline tests: real JDK signatures plus strict schema, policy and file checks."""
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("catalog_probe", ROOT / "tools/trust/catalog_probe.py")
cp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cp)
NOW = 1_800_000_000_000
TS = NOW - 1000
BASE = TS - 1000
DATA = b'{"repo":{},"packages":{}}'
DIFF = b'{"packages":{"test":null}}'
PREV = "a"*64

def descriptor(name, data):
    return {"name": name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest(),
            "numPackages": 0}

def sample():
    return {"timestamp": TS, "version": 30000, "maxAge": 14,
            "index": descriptor("/index-v2.json", DATA),
            "diffs": {str(BASE): descriptor(f"/diff/{BASE}.json", DIFF)}}

def read(obj):
    return cp.read_entry(json.dumps(obj).encode())

class CatalogProbeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.dir = Path(cls.tmp.name)
        cls.classes = cls.dir / "classes"
        cls.classes.mkdir()
        subprocess.run(["javac", "--release", "17", "-d", str(cls.classes),
                        str(ROOT / "tools/trust/EntryProbe.java")], check=True, timeout=30)
        cls.key = cls.dir / "fixture.p12"
        subprocess.run(["keytool", "-genkeypair", "-alias", "fixture", "-keyalg", "RSA",
                        "-keysize", "2048", "-validity", "3", "-dname", "CN=Synthetic Test Only",
                        "-storetype", "PKCS12", "-keystore", str(cls.key),
                        "-storepass", "fixture-only", "-keypass", "fixture-only"],
                       check=True, capture_output=True, timeout=30)
        cert = subprocess.check_output(["keytool", "-exportcert", "-alias", "fixture",
                        "-keystore", str(cls.key), "-storepass", "fixture-only"], timeout=30)
        cls.pin = hashlib.sha256(cert).hexdigest()
        cls.jar = cls.dir / "signed.jar"
        cls.payload = json.dumps(sample()).encode()
        with zipfile.ZipFile(cls.jar, "w") as z:
            z.writestr("entry.json", cls.payload)
        subprocess.run(["jarsigner", "-keystore", str(cls.key), "-storepass", "fixture-only",
                        "-digestalg", "SHA-256", "-sigalg", "SHA256withRSA", str(cls.jar),
                        "fixture"], check=True, capture_output=True, timeout=30)
        cls.full = cls.dir / "index.json"; cls.full.write_bytes(DATA)
        cls.diff = cls.dir / "diff.json"; cls.diff.write_bytes(DIFF)

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def test_full(self):
        result = cp.verify(self.classes, self.jar, self.pin, self.full, NOW)
        self.assertEqual(result["kind"], "full")
        self.assertEqual(result["sha256"], hashlib.sha256(DATA).hexdigest())
        self.assertEqual(result["max_age_days"], 14)

    def test_diff(self):
        result = cp.verify(self.classes, self.jar, self.pin, self.diff, NOW,
                           previous_ts=BASE, previous_sha=PREV, diff_from=BASE)
        self.assertEqual(result["kind"], "diff")

    def test_wrong_pin(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, PREV, self.full, NOW)

    def test_diff_requires_base(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, self.diff, NOW, diff_from=BASE)

    def test_wrong_diff_base(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, self.diff, NOW,
                      previous_ts=BASE-1, previous_sha=PREV, diff_from=BASE-1)

    def test_size_mismatch(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, self.diff, NOW)

    def test_same_size_wrong_hash(self):
        f = self.dir / "bad.json"; f.write_bytes(b"x"*len(DATA))
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, f, NOW)

    def test_symlink(self):
        f = self.dir / "linked"; f.symlink_to(self.full)
        with self.assertRaises(OSError):
            cp.verify(self.classes, self.jar, self.pin, f, NOW)

    def test_rollback(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, self.full, NOW,
                      previous_ts=TS+1, previous_sha=PREV)

    def test_same_timestamp_conflict(self):
        with self.assertRaises(cp.Rejected):
            cp.verify(self.classes, self.jar, self.pin, self.full, NOW,
                      previous_ts=TS, previous_sha=PREV)

    def test_idempotent(self):
        result = cp.verify(self.classes, self.jar, self.pin, self.full, NOW,
                           previous_ts=TS, previous_sha=hashlib.sha256(self.payload).hexdigest())
        self.assertEqual(result["timestamp"], TS)

    def test_expired(self):
        with self.assertRaises(cp.Rejected):
            cp.policy(TS, 14, PREV, TS+14*cp.DAY_MS+1, 30)

    def test_future(self):
        with self.assertRaises(cp.Rejected):
            cp.policy(TS, 14, PREV, TS-300_001, 30)

    def test_local_cap(self):
        self.assertEqual(cp.policy(TS, 90, PREV, NOW, 30), 30)
        self.assertEqual(cp.policy(TS, 0, PREV, NOW, 30), 30)

    def test_incomplete_baseline(self):
        with self.assertRaises(cp.Rejected):
            cp.policy(TS, 14, PREV, NOW, 30, previous_ts=BASE)

    def test_duplicate_json(self):
        with self.assertRaises(cp.Rejected):
            cp.read_entry(b'{"timestamp":1,"timestamp":2}')

    def test_nonfinite(self):
        with self.assertRaises(cp.Rejected):
            cp.read_entry(b'{"timestamp":NaN}')

    def test_invalid_utf8(self):
        with self.assertRaises(UnicodeError):
            cp.read_entry(b'\xff')

    def test_bad_path(self):
        for path in ("https://example.com/index-v2.json", "/../index-v2.json", "/index-v2.json?x"):
            data = sample(); data["index"]["name"] = path
            with self.subTest(path=path), self.assertRaises(cp.Rejected):
                read(data)

    def test_bad_fields(self):
        for field, value in (("timestamp", True), ("version", 99999), ("maxAge", -1)):
            data = sample(); data[field] = value
            with self.subTest(field=field), self.assertRaises(cp.Rejected):
                read(data)

    def test_bad_digest_and_size(self):
        for key, value in (("sha256", "x"*64), ("size", cp.MAX_BYTES+1), ("size", 0)):
            data = sample(); data["index"][key] = value
            with self.subTest(key=key,value=value), self.assertRaises(cp.Rejected):
                read(data)

    def test_bad_diff(self):
        data = sample(); data["diffs"][str(BASE)]["name"] = "/diff/other.json"
        with self.assertRaises(cp.Rejected):
            read(data)

if __name__ == "__main__":
    unittest.main(verbosity=2)
