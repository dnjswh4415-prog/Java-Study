#!/usr/bin/env python3
"""Explicitly authorized Codex CLI worker for engineering_cycle.py."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

from engineering_cycle import git, plan


def work(task, timeout):
    plan({'tasks': [dict(task, depends_on=[])]})
    if any(os.environ.get(key) for key in ('OPENAI_API_KEY', 'CODEX_API_KEY', 'ANTHROPIC_API_KEY')):
        raise ValueError('Remove provider API keys before running the worker')
    cli = shutil.which('codex')
    if not cli:
        raise ValueError('Codex CLI unavailable')
    root = Path.cwd()
    branch = git(root, 'branch', '--show-current').strip()
    head = git(root, 'rev-parse', 'HEAD').strip()
    if not branch.startswith('engineering/') or git(root, 'status', '--porcelain', '-z'):
        raise ValueError('Requires a clean engineering worker worktree')
    prompt = ('Read AGENTS.md and .agents/skills/' + task['skill'] + '/SKILL.md. '
              'Implement the following bounded task in this worktree only. Do not stage, commit, push, '
              'merge, deploy, change DB schemas, use external models or access learner data. '
              'Preserve existing behavior. Do not edit unrelated paths or weaken tests. '
              'Stop if permissions or acceptance criteria cannot be met. Task JSON:\n' + json.dumps(task))
    command = [cli, 'exec', '--sandbox', 'workspace-write', '--ask-for-approval', 'never', '-']
    result = subprocess.run(command, input=prompt.encode('utf-8'), cwd=root, timeout=timeout, check=False)
    if result.returncode or git(root, 'rev-parse', 'HEAD').strip() != head or git(root, 'branch', '--show-current').strip() != branch:
        return 1
    changes = set(git(root, 'diff', '--name-only', '--no-renames', '-z', head, '--').split('\0'))
    changes.update(git(root, 'ls-files', '--others', '--exclude-standard', '-z').split('\0'))
    changes.discard('')
    if not changes or not all(any(p == allowed or p.startswith(allowed + '/') for allowed in task['paths']) for p in changes):
        return 1
    for path in sorted(changes):
        git(root, '--literal-pathspecs', 'add', '-A', '--', path)
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--allow-codex-usage', action='store_true', help='Explicitly authorize Codex quota/cost consumption')
    parser.add_argument('--timeout', type=int, default=90)
    args = parser.parse_args()
    if not args.allow_codex_usage or not 1 <= args.timeout <= 1700:
        print('Codex usage requires explicit authorization and bounded timeout', file=sys.stderr)
        return 2
    try:
        return work(json.load(sys.stdin), args.timeout)
    except (ValueError, TypeError, KeyError, OSError, subprocess.SubprocessError):
        print('Codex worker blocked or failed', file=sys.stderr)
        return 1


if __name__ == '__main__':
    sys.exit(main())
