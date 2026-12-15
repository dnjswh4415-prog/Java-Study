import os
from pathlib import Path
import subprocess
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import codex_worker as worker

TASK = {'id': 'sample', 'skill': 'java-development', 'paths': ['docs/notes.md'], 'depends_on': [], 'test': 'engineering', 'acceptance': 'notes'}


class WorkerTest(unittest.TestCase):
    def test_opt_in_required(self):
        with patch.object(sys, 'argv', ['codex_worker.py']), patch.object(worker, 'work') as run:
            self.assertEqual(2, worker.main())
            run.assert_not_called()

    def test_api_key_refusal(self):
        with patch.dict(os.environ, {'OPENAI_API_KEY': 'fixture'}, clear=True), patch.object(worker.subprocess, 'run') as run:
            with self.assertRaises(ValueError):
                worker.work(TASK, 90)
            run.assert_not_called()

    def test_cli_flags_and_scope(self):
        for path, expected in [('docs/notes.md', 0), ('outside.txt', 1)]:
            with self.subTest(path=path), patch.dict(os.environ, {}, clear=True), patch.object(worker.shutil, 'which', return_value='codex'), patch.object(worker, 'git') as git, patch.object(worker.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0)) as run:
                git.side_effect = ['engineering/fixture/sample\n', 'abc\n', '', 'abc\n', 'engineering/fixture/sample\n', path + '\0', '', '']
                self.assertEqual(expected, worker.work(TASK, 90))
                self.assertEqual(['codex', 'exec', '--sandbox', 'workspace-write', '--ask-for-approval', 'never', '-'], run.call_args.args[0])
                self.assertIn(b'java-development/SKILL.md', run.call_args.kwargs['input'])
                self.assertEqual(expected == 0, any('add' in call.args for call in git.call_args_list))


if __name__ == '__main__':
    unittest.main()
