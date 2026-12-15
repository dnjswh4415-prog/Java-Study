import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "engineering_gate.py"

class EngineeringGateTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.repo = Path(self.tmp.name)
        self.git("init", "-b", "main")
        self.git("config", "user.email", "test@example.invalid")
        self.git("config", "user.name", "Test")
        self.write("src/App.java", "class App {}\n")
        self.write("src/main/resources/schema.sql", "CREATE TABLE demo(id INT);\n")
        self.write("src/main/resources/application.yml", "server: {}\n")
        self.write("tests/test_app.py", "assert True\n")
        self.git("add", ".")
        self.git("commit", "-m", "base")
        self.git("switch", "-c", "feature")

    def git(self, *args):
        return subprocess.run(["git", *args], cwd=self.repo, check=True,
                              stdout=subprocess.PIPE, stderr=subprocess.PIPE).stdout

    def write(self, path, text):
        p = self.repo / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")

    def run_gate(self, *args, expected=0):
        result = subprocess.run([sys.executable, str(SCRIPT), "--base", "main", *args],
                                cwd=self.repo, capture_output=True, text=True)
        self.assertEqual(expected, result.returncode, result.stdout + result.stderr)
        return json.loads(result.stdout)

    def staged(self, expected=0):
        self.git("add", "-A")
        return self.run_gate("--staged", expected=expected)

    def test_safe_add_and_modify(self):
        self.write("src/App.java", "class App { int x; }\n")
        self.write("docs/notes.md", "Notes\n")
        self.assertEqual("pass", self.staged()["status"])

    def test_sensitive_file_and_secret_redaction(self):
        self.write(".env", "TOKEN=placeholder\n")
        secret = "ghp_" + "a" * 36
        self.write("src/App.java", "String key = \"" + secret + "\";\n")
        report = self.staged(1)
        self.assertNotIn(secret, json.dumps(report))
        self.assertEqual({"sensitive-file", "possible-secret"},
                         {v["rule"] for v in report["violations"]})

    def test_schema_and_runtime_config(self):
        self.write("src/main/resources/schema.sql", "DROP TABLE demo;\n")
        self.write("src/main/resources/application.yml", "server: changed\n")
        self.assertEqual({"database-change-review", "runtime-config-review"},
                         {v["rule"] for v in self.staged(1)["violations"]})

    def test_deletion_and_rename(self):
        self.git("mv", "src/App.java", "src/Renamed.java")
        (self.repo / "tests/test_app.py").unlink()
        self.assertEqual({"src/App.java", "tests/test_app.py"},
                         {v["path"] for v in self.staged(1)["violations"]})

    def test_main_and_missing_base(self):
        self.git("switch", "main")
        self.assertEqual("protected-or-unknown-branch", self.run_gate(expected=1)["violations"][0]["rule"])
        result = subprocess.run([sys.executable, str(SCRIPT), "--base", "missing"],
                                cwd=self.repo, capture_output=True, text=True)
        self.assertEqual(2, result.returncode)
        self.assertEqual("error", json.loads(result.stdout)["status"])

    def test_unstaged_and_untracked(self):
        self.write("src/App.java", "dirty\n")
        self.write("new.txt", "untracked\n")
        self.assertEqual("unstaged-or-untracked-work",
                         self.run_gate("--staged", expected=1)["violations"][0]["rule"])

    def test_committed_ci_and_json_report(self):
        self.write("docs/notes.md", "Notes\n")
        self.git("add", ".")
        self.git("commit", "-m", "safe")
        report_path = Path(self.tmp.name) / "report.json"
        report = self.run_gate("--head", "HEAD", "--branch", "feature", "--report", str(report_path))
        self.assertEqual(report, json.loads(report_path.read_text()))

    def test_symlink_and_literal_paths(self):
        (self.repo / "link").symlink_to("src/App.java")
        self.write("docs/[literal].md", "test\n")
        self.assertEqual("symlink-or-submodule-review", self.staged(1)["violations"][0]["rule"])

if __name__ == "__main__":
    unittest.main()
