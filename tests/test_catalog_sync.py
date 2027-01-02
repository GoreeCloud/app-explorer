"""Synthetic signed synchronization tests: diff first, full fallback, origin failover."""
import json
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools/trust"))
import test_catalog_store as fx
import catalog_probe as cp
import catalog_store as cs
import catalog_sync as sy
import source_fetch as sf

NOW, BASE, TARGET = fx.NOW, fx.NOW - 2000, fx.NOW - 1000
A, B = "https://a.example/repo", "https://b.example/repo"


class SyncTests(unittest.TestCase):
    setUpClass = classmethod(fx.StoreTests.setUpClass.__func__)
    tearDownClass = classmethod(fx.StoreTests.tearDownClass.__func__)
    signed = fx.StoreTests.signed

    def setUp(self):
        fx.StoreTests.setUp(self)
        origins = patch.dict(sf.ORIGINS, {"one": (self.pin, (A, B))})
        origins.start()
        self.addCleanup(origins.stop)
        self.served, self.calls = {}, []

    def publish(self, ts, cat=None, base=None, patch_=None, origins=(A, B)):
        cat = fx.catalog(ts) if cat is None else cat
        jar, body = self.signed(ts, cat, base=base, patch=patch_)
        for origin in origins:
            self.served[origin + "/entry.jar"] = jar.read_bytes()
            self.served[origin + "/index-v2.json"] = json.dumps(cat).encode()
            if base is not None:
                self.served[f"{origin}/diff/{base}.json"] = body.read_bytes()

    def fetch(self, url, path, size):
        self.calls.append(url.replace("https://", ""))
        answer = self.served.get(url, (0, 404))
        if isinstance(answer, tuple):
            return answer
        path.write_bytes(answer)
        return 0, 200

    def sync(self, **options):
        self.calls = []
        return sy.sync(self.db, "one", self.classes, NOW, self.fetch, **options)

    def timestamp(self):
        return cs.status(self.db, NOW)[0]["timestamp"]

    def next_release(self, signer=fx.SIGNER):
        """A second release of the known app, as catalog and as publisher diff."""
        cat = fx.catalog(TARGET)
        extra = fx.catalog(TARGET, signer=signer, sha="d" * 64)["packages"]["org.example.app"]
        cat["packages"]["org.example.app"]["versions"].update(extra["versions"])
        return cat, {"repo": {"timestamp": TARGET},
                     "packages": {"org.example.app": {"versions": extra["versions"]}}}

    def start_from_base(self):
        self.publish(BASE)
        self.assertEqual(self.sync()["method"], "full")

    def test_first_sync_uses_full(self):
        self.publish(BASE)
        r = self.sync()
        self.assertEqual((r["result"], r["method"], r["changes"]["packages_added"]),
                         ("updated", "full", 1))

    def test_diff_is_preferred(self):
        self.start_from_base()
        cat, diff = self.next_release()
        self.publish(TARGET, cat, BASE, diff)
        r = self.sync()
        self.assertEqual((r["result"], r["method"], r["full_confirmed"]), ("updated", "diff", False))
        self.assertEqual(self.calls, ["a.example/repo/entry.jar", f"a.example/repo/diff/{BASE}.json"])
        self.assertEqual((r["changes"]["releases_added"], r["changes"]["new_signer_sets"]), (1, 0))

    def test_confirm_compares_diff_with_full(self):
        self.start_from_base()
        cat, diff = self.next_release()
        self.publish(TARGET, cat, BASE, diff)
        r = self.sync(confirm=True)
        self.assertEqual((r["method"], r["full_confirmed"]), ("diff", True))

    def test_current_needs_only_the_entry(self):
        self.start_from_base()
        r = self.sync()
        self.assertEqual((r["result"], self.calls), ("current", ["a.example/repo/entry.jar"]))

    def test_current_reports_damaged_store(self):
        self.start_from_base()
        with cs.connection(self.db) as d:
            d.execute("UPDATE snapshots SET raw=?", (b"bad",))
        with self.assertRaises(cp.Rejected):
            self.sync()

    def test_tampered_diff_falls_back_to_full(self):
        self.start_from_base()
        cat, diff = self.next_release()
        self.publish(TARGET, cat, BASE, diff)
        url = f"{A}/diff/{BASE}.json"
        self.served[url] = self.served[url].replace(b"sample", b"xample")
        r = self.sync()
        self.assertEqual((r["result"], r["method"]), ("updated", "full"))
        self.assertIn({"origin": A, "step": "diff", "status": "rejected"}, r["attempts"])

    def test_missing_diff_falls_back_to_full(self):
        self.start_from_base()
        cat, diff = self.next_release()
        self.publish(TARGET, cat, BASE, diff)
        del self.served[f"{A}/diff/{BASE}.json"]
        r = self.sync()
        self.assertEqual(r["method"], "full")
        self.assertIn({"origin": A, "step": "diff", "status": "unavailable"}, r["attempts"])

    def test_unavailable_origin_uses_next(self):
        self.publish(BASE, origins=(B,))
        r = self.sync()
        self.assertEqual((r["result"], r["attempts"][0]["status"]), ("updated", "unavailable"))

    def test_bad_signature_never_admitted(self):
        self.publish(BASE, origins=(A,))
        self.served[A + "/entry.jar"] = b"not an archive"
        r = self.sync()
        self.assertEqual((r["result"], r["attempts"][0]["status"]), ("refused", "rejected"))
        self.assertIsNone(self.timestamp())

    def test_stale_mirror_cannot_roll_back(self):
        self.publish(TARGET)
        self.sync()
        self.publish(BASE)
        r = self.sync()
        self.assertEqual((r["result"], [x["status"] for x in r["attempts"]]),
                         ("refused", ["behind", "behind"]))
        self.assertEqual(self.timestamp(), TARGET)

    def test_expired_entry_refused(self):
        self.publish(NOW - 40 * cp.DAY_MS)
        self.assertEqual(self.sync()["result"], "refused")

    def test_unchanged_but_old_source_is_stale_not_refused(self):
        self.start_from_base()
        later = NOW + 31 * cp.DAY_MS
        r = sy.sync(self.db, "one", self.classes, later, self.fetch)
        self.assertEqual((r["result"], {x["status"] for x in r["attempts"]}), ("stale", {"expired"}))
        self.assertEqual(cs.status(self.db, later)[0]["state"], "stale")

    def test_second_origin_can_refresh_an_old_source(self):
        self.start_from_base()
        later = NOW + 31 * cp.DAY_MS
        self.publish(later - 1000, origins=(B,))
        r = sy.sync(self.db, "one", self.classes, later, self.fetch)
        self.assertEqual((r["result"], r["attempts"][0]["status"]), ("updated", "expired"))

    def test_redirect_refused(self):
        self.served[A + "/entry.jar"] = self.served[B + "/entry.jar"] = (0, 302)
        self.assertEqual({x["status"] for x in self.sync()["attempts"]}, {"rejected"})

    def test_truncated_full_keeps_old_catalog(self):
        self.start_from_base()
        self.publish(TARGET)
        for origin in (A, B):
            self.served[origin + "/index-v2.json"] = self.served[origin + "/index-v2.json"][:-1]
        self.assertEqual(self.sync()["result"], "refused")
        self.assertEqual(self.timestamp(), BASE)

    def test_new_signer_set_is_reported(self):
        self.start_from_base()
        cat, diff = self.next_release(signer="c" * 64)
        self.publish(TARGET, cat, BASE, diff)
        r = self.sync()
        self.assertEqual(r["changes"]["new_signer_packages"], ["org.example.app"])

    def test_contradiction_holds_and_full_recovers(self):
        self.start_from_base()
        cat, diff = self.next_release()
        diff["packages"]["org.example.app"]["metadata"] = {"flag": True}
        self.publish(TARGET, cat, BASE, diff)
        with self.assertRaises(cs.Contradiction):
            self.sync(confirm=True)
        self.assertEqual(cs.status(self.db, NOW)[0]["state"], "held")
        with self.assertRaises(cp.Rejected):
            self.sync()
        r = self.sync(recover=True)
        self.assertEqual((r["method"], r["full_confirmed"]), ("full", True))
        self.assertEqual(cs.status(self.db, NOW)[0]["state"], "cached")
        with cs.connection(self.db) as d:
            self.assertEqual(d.execute("SELECT kind FROM snapshots").fetchone()[0], "full")
        self.assertEqual(self.sync()["result"], "current")

    def test_recovery_needs_a_hold(self):
        self.start_from_base()
        with self.assertRaises(cp.Rejected):
            self.sync(recover=True)

    def test_unreviewed_source_and_pin(self):
        with self.assertRaises(cp.Rejected):
            sy.sync(self.db, "other", self.classes, NOW, self.fetch)
        with patch.dict(sf.ORIGINS, {"one": ("0" * 64, (A,))}), self.assertRaises(cp.Rejected):
            self.sync()
        self.assertEqual(self.calls, [])


if __name__ == "__main__":
    unittest.main(verbosity=2)
