import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / 'engineering_cycle.py'
spec = importlib.util.spec_from_file_location('cycle', SCRIPT)
c = importlib.util.module_from_spec(spec)
spec.loader.exec_module(c)


def task(key, path, deps=()):
    return {'id': key, 'paths': [path], 'depends_on': list(deps), 'skill': 'java-development', 'test': 'engineering', 'acceptance': 'fixture passes'}


class CycleTest(unittest.TestCase):
    def test_dependencies_and_conflicts(self):
        m = {'tasks': [task('a', 'src'), task('b', 'src/App.java'), task('c', 'docs'), task('d', 'tests', ['a', 'b'])]}
        self.assertEqual([['a', 'c'], ['b'], ['d']], c.plan(m))
        self.assertEqual([['a'], ['b'], ['c'], ['d']], c.plan(m, 1))

    def test_invalid_manifest(self):
        for tasks in ([task('a', '../bad')], [task('a', '/etc')], [task('a', 'src', ['b'])], [task('a', 'src', ['a'])], [task('a', 'src'), task('a', 'docs')]):
            with self.subTest(tasks=tasks), self.assertRaises(ValueError):
                c.plan({'tasks': tasks})

    def test_case_insensitive_overlap(self):
        self.assertEqual([['a'], ['b']], c.plan({'tasks': [task('a', 'Src'), task('b', 'src/X')]}))

    def test_failure_and_evidence(self):
        reports = [{'run_id': str(i), 'elapsed_seconds': 2, 'results': [{'id': 'a', 'status': 'test', 'worker_seconds': 1}]} for i in range(3)]
        out = c.summarize(reports)
        self.assertEqual(['a'], out['retry_blocked_tasks'])
        self.assertEqual(3, out['failed'])
        self.assertEqual(1, len(out['improvement_proposals']))
        self.assertIsNone(out['model_cost'])
        self.assertIsNone(out['integrated_verified_tasks'])
        with self.assertRaises(ValueError):
            c.summarize(reports + reports)

    def test_compare_evidence(self):
        a = {'scope': 'same fixtures and acceptance', 'evidence': ['local review record'], 'verified_tasks': 2, 'elapsed_seconds': 100, 'currency': 'KRW', 'model_cost': 0, 'model_cases': 10, 'model_correct': 7}
        b = dict(a, elapsed_seconds=50, model_correct=8, retention_cases=4, retention_correct=3)
        out = c.compare({'baseline': a, 'current': b})
        self.assertEqual(2, out['throughput_ratio'])
        self.assertEqual(.8, out['current']['model_rate'])
        self.assertEqual(.75, out['current']['retention_rate'])
        self.assertIsNone(out['baseline']['retention_rate'])

    def test_compare_rejects_mismatch_and_invalid_counts(self):
        a = {'scope': 'a', 'evidence': ['review'], 'verified_tasks': 1, 'elapsed_seconds': 100}
        for b in (dict(a, scope='b'), dict(a, elapsed_seconds=0), dict(a, model_cases=1, model_correct=2), dict(a, model_cost=1), dict(a, evidence=[])):
            with self.subTest(b=b), self.assertRaises(ValueError):
                c.compare({'baseline': a, 'current': b})

    def test_timeout(self):
        self.assertEqual('timeout', c.execute([sys.executable, '-c', 'import time; time.sleep(2)'], Path.cwd(), 0.05)[0])

    def test_real_parallel_worktrees_and_scope(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / 'repo'; root.mkdir()
            def git(*args):
                subprocess.run(['git', '-C', str(root), *args], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            git('init', '-b', 'feature'); git('config', 'user.name', 'Fixture'); git('config', 'user.email', 'fixture@example.invalid')
            scripts = root / 'scripts/engineering'; (scripts / 'tests').mkdir(parents=True)
            # A disposable gate fixture; the real V3 gate has its own suite.
            (scripts / 'engineering_gate.py').write_text('import sys\nsys.exit(0)\n')
            (scripts / 'tests/test_fixture.py').write_text('import unittest\nclass T(unittest.TestCase):\n def test_ok(self): self.assertTrue(True)\n')
            git('add', '.'); git('commit', '-m', 'fixture')
            worker = Path(tmp) / 'worker.py'
            worker.write_text('import json, pathlib, subprocess, sys\nt=json.load(sys.stdin)\np=pathlib.Path(t["paths"][0] if t["id"] != "bad" else "outside.txt")\np.write_text("fixture")\nsubprocess.run(["git","add",str(p)],check=True)\n')
            manifest = {'tasks': [task('a', 'a.txt'), task('b', 'b.txt'), task('bad', 'bad.txt'), task('later', 'c.txt', ['a'])]}
            out = c.run_wave(root, manifest, [sys.executable, str(worker)], [], 3, 20)
            try:
                self.assertEqual(['candidate', 'candidate', 'scope'], [x['status'] for x in out['results']])
                self.assertEqual([['later']], out['deferred_waves'])
                self.assertEqual('', c.git(root, 'status', '--porcelain'))
                self.assertEqual(2, c.summarize([out])['candidates'])
            finally:
                for item in out['results']:
                    git('worktree', 'remove', '--force', item['worktree'])
                Path(out['workspace']).rmdir()

    def test_retry_blocked_and_main(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            def git(*args):
                subprocess.run(['git', '-C', tmp, *args], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            git('init', '-b', 'main'); git('config', 'user.name', 'Fixture'); git('config', 'user.email', 'fixture@example.invalid')
            gate = root / 'scripts/engineering/engineering_gate.py'; gate.parent.mkdir(parents=True); gate.write_text('')
            git('add', '.'); git('commit', '-m', 'fixture')
            m = {'tasks': [task('a', 'a.txt')]}
            with self.assertRaises(ValueError):
                c.run_wave(root, m, [sys.executable], [])
            git('switch', '-c', 'feature')
            h = [{'run_id': str(i), 'results': [{'id': 'a', 'status': 'test'}]} for i in range(3)]
            out = c.run_wave(root, m, [sys.executable], h)
            try:
                self.assertEqual('retry-blocked', out['results'][0]['status'])
            finally:
                Path(out['workspace']).rmdir()


if __name__ == '__main__':
    unittest.main()
