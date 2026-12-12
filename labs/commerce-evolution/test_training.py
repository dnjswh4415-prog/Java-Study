import tempfile
import unittest
from pathlib import Path
import training

class TrainingTest(unittest.TestCase):
    def test_manifest_tracks_names_bytes_and_file_changes(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            (root / "A.java").write_bytes(b"a")
            (root / "B.java").write_bytes(b"b")
            initial, before = training.digest_tree(root)
            (root / "A.java").write_bytes(b"new")
            (root / "B.java").unlink()
            (root / "C.java").write_bytes(b"b")
            new, after = training.digest_tree(root)
            self.assertNotEqual(initial, new)
            self.assertEqual({"added":["C.java"], "deleted":["B.java"], "modified":["A.java"]}, training.diff(before, after))
            self.assertEqual(new, training.digest_tree(root)[0])

    def test_report_gate_rejects_missing_partial_skipped_or_failed(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            def write(name, count, failed=0, skipped=0):
                (root / ("TEST-com.example.evolution." + name + ".xml")).write_text(
                    f'<testsuite tests="{count}" failures="{failed}" errors="0" skipped="{skipped}"/>')
            self.assertFalse(training.complete_reports(root, 1))
            write("ProductV1ContractTest", 4)
            self.assertFalse(training.complete_reports(root, 1))
            write("ProductV1ContractTest", 5)
            self.assertTrue(training.complete_reports(root, 1))
            self.assertFalse(training.complete_reports(root, 2))
            write("MemberV2ContractTest", 6, skipped=1)
            self.assertFalse(training.complete_reports(root, 2))
            write("MemberV2ContractTest", 6, failed=1)
            self.assertFalse(training.complete_reports(root, 2))
            write("MemberV2ContractTest", 6)
            self.assertTrue(training.complete_reports(root, 2))

    def test_v2_without_baseline_fails_before_running_maven(self):
        with self.assertRaises(ValueError):
            training.verify(2, True, False, None)
        with self.assertRaises(ValueError):
            training.verify(2, False, False, "not-a-uuid")

if __name__ == "__main__":
    unittest.main()
