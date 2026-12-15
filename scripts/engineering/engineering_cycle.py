#!/usr/bin/env python3
"""Opt-in local worker orchestration; no model calls or automatic merge."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import json
import math
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import uuid

SKILLS = set('project-analysis java-development spring-development mysql-analysis learning-design test-engineering regression-check security-review ai-optimization git-management productivity-analysis project-handoff'.split())
RECIPES = {'engineering': ([sys.executable, '-m', 'unittest', 'discover', '-s', 'scripts/engineering/tests', '-v'], '.'), 'java': (['mvn', '-B', 'test'], '.'), 'frontend': (['npm', 'test'], 'frontend')}
FAILURES = {'worker-failed', 'timeout', 'scope', 'gate', 'test', 'setup'}


def git(root, *args):
    return subprocess.check_output(['git', '-C', str(root), *args], stderr=subprocess.DEVNULL).decode('utf-8', 'surrogateescape')


def valid_path(value):
    return isinstance(value, str) and bool(re.fullmatch(r'[A-Za-z0-9_. /-]+', value)) and all(x not in ('', '.', '..', '.git') for x in value.split('/'))


def overlap(a, b):
    a, b = a.casefold(), b.casefold()
    return a == b or a.startswith(b + '/') or b.startswith(a + '/')


def plan(manifest, limit=3):
    if not 1 <= limit <= 8 or not isinstance(manifest, dict) or not isinstance(manifest.get('tasks'), list) or not 1 <= len(manifest['tasks']) <= 32:
        raise ValueError('Expected 1–32 tasks and 1–8 workers')
    tasks = {}
    for t in manifest['tasks']:
        if not isinstance(t, dict) or not isinstance(t.get('id'), str) or not re.fullmatch(r'[a-z][a-z0-9-]{0,39}', t['id']) or t['id'] in tasks:
            raise ValueError('Invalid or duplicate task id')
        if t.get('skill') not in SKILLS or t.get('test') not in RECIPES or not isinstance(t.get('paths'), list) or not t['paths'] or not all(valid_path(p) for p in t['paths']):
            raise ValueError('Invalid skill, test recipe or paths')
        if not isinstance(t.get('depends_on'), list) or not all(isinstance(d, str) for d in t['depends_on']) or not isinstance(t.get('acceptance'), str) or not t['acceptance'].strip():
            raise ValueError('Dependencies and acceptance criteria required')
        tasks[t['id']] = t
    if any(set(t['depends_on']) - tasks.keys() for t in tasks.values()):
        raise ValueError('Unknown dependency')
    done, waves = set(), []
    while len(done) < len(tasks):
        wave = []
        for key, t in tasks.items():
            if key in done or not set(t['depends_on']) <= done:
                continue
            if any(overlap(a, b) for other in wave for a in t['paths'] for b in tasks[other]['paths']):
                continue
            wave.append(key)
            if len(wave) == limit:
                break
        if not wave:
            raise ValueError('Dependency cycle')
        waves.append(wave)
        done.update(wave)
    return waves


def history_stats(reports):
    seen, attempts, causes = set(), {}, {}
    for report in reports:
        rid = report['run_id']
        if rid in seen:
            raise ValueError('Duplicate run evidence')
        seen.add(rid)
        for item in report['results']:
            if item['status'] in FAILURES:
                key = item['id']
                attempts[key] = attempts.get(key, 0) + 1
                cause = key + ':' + item['status']
                causes[cause] = causes.get(cause, 0) + 1
    return attempts, causes


def summarize(reports):
    attempts, causes = history_stats(reports)
    items = [item for report in reports for item in report['results']]
    elapsed = sum(r['elapsed_seconds'] for r in reports)
    candidates = sum(x['status'] == 'candidate' for x in items)
    return {'runs': len(reports), 'attempted': sum(x['status'] != 'retry-blocked' for x in items), 'candidates': candidates,
            'failed': sum(attempts.values()), 'blocked_retries': sum(x['status'] == 'retry-blocked' for x in items),
            'elapsed_seconds': round(elapsed, 3), 'worker_seconds': round(sum(x.get('worker_seconds', 0) for x in items), 3),
            'candidate_per_hour': round(3600 * candidates / elapsed, 3) if elapsed > 0 else None,
            'integrated_verified_tasks': None, 'human_seconds': None, 'model_cost': None, 'learning_effect': None,
            'failure_patterns': causes, 'retry_blocked_tasks': sorted(k for k, v in attempts.items() if v >= 3),
            'improvement_proposals': [{'task': k.split(':')[0], 'failure': k.split(':')[1], 'count': n,
                                       'action': 'Reproduce with a focused test; review scope or configuration before retrying.'} for k, n in sorted(causes.items()) if n >= 2]}



def compare(evidence):
    """Compare owner-reported equivalent scopes; this does not authenticate evidence."""
    def number(value):
        return type(value) in (int, float) and math.isfinite(value) and value >= 0
    def measure(record):
        if not isinstance(record.get('scope'), str) or not record['scope'].strip() or not isinstance(record.get('evidence'), list) or not record['evidence'] or not all(isinstance(x, str) and x.strip() for x in record['evidence']):
            raise ValueError('Scope and evidence references required')
        verified, elapsed = record.get('verified_tasks'), record.get('elapsed_seconds')
        if type(verified) is not int or verified < 0 or not number(elapsed) or elapsed <= 0:
            raise ValueError('Invalid task count or elapsed time')
        result = {'verified_per_hour': verified * 3600 / elapsed}
        for key in ('human_seconds', 'rework_seconds', 'model_cost'):
            value = record.get(key)
            if value is not None and not number(value):
                raise ValueError('Invalid measurement')
            result[key] = value
        for prefix in ('model', 'retention', 'transfer'):
            n, correct = record.get(prefix + '_cases'), record.get(prefix + '_correct')
            if n is None and correct is None:
                result[prefix + '_rate'] = None
            elif type(n) is int and type(correct) is int and 0 <= correct <= n and n > 0:
                result[prefix + '_rate'] = correct / n
            else:
                raise ValueError('Invalid evaluation counts')
        return result
    a, b = evidence['baseline'], evidence['current']
    if a.get('scope') != b.get('scope'):
        raise ValueError('Non-comparable scope')
    baseline, current = measure(a), measure(b)
    if a.get('currency') != b.get('currency') or ((baseline['model_cost'] is not None or current['model_cost'] is not None) and not a.get('currency')):
        raise ValueError('Cost currency must match')
    ratio = current['verified_per_hour'] / baseline['verified_per_hour'] if baseline['verified_per_hour'] > 0 else None
    return {'source': 'owner-reported, not independently authenticated', 'scope': a['scope'], 'currency': a.get('currency'),
            'baseline': baseline, 'current': current, 'throughput_ratio': ratio,
            'limitations': 'Scope equality is declared; control for task difficulty, cohort, test coverage and timing. No causal learning or model-quality claim.'}


def execute(command, root, timeout, payload=None):
    start = time.monotonic()
    try:
        result = subprocess.run(command, cwd=root, input=payload, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=timeout, check=False, env={**os.environ, 'PYTHONDONTWRITEBYTECODE': '1'})
        status = 'ok' if result.returncode == 0 else 'failed'
    except subprocess.TimeoutExpired:
        status = 'timeout'
    except OSError:
        status = 'failed'
    return status, round(time.monotonic() - start, 3)


def scope_ok(root, base, branch, paths):
    if git(root, 'rev-parse', 'HEAD').strip() != base or git(root, 'branch', '--show-current').strip() != branch:
        return False
    if git(root, 'diff', '--name-only', '-z', '--') or git(root, 'ls-files', '--others', '--exclude-standard', '-z'):
        return False
    changed = [p for p in git(root, 'diff', '--cached', '--name-only', '--no-renames', '-z', base, '--').split('\0') if p]
    return bool(changed) and all(any(p == s or p.startswith(s + '/') for s in paths) for p in changed)


def run_wave(root, manifest, worker, history, limit=3, timeout=120):
    if not 1 <= timeout <= 1800 or not worker:
        raise ValueError('Worker and bounded timeout required')
    root = Path(root).resolve()
    waves = plan(manifest, limit)
    attempts, _ = history_stats(history)
    base = git(root, 'rev-parse', 'HEAD').strip()
    branch = git(root, 'branch', '--show-current').strip()
    if not branch or branch.lower() in {'main', 'master'} or git(root, 'status', '--porcelain', '-z'):
        raise ValueError('Use a clean non-main integration branch')
    gate = root / 'scripts/engineering/engineering_gate.py'
    if not gate.is_file():
        raise ValueError('V3 gate missing')
    tasks = {t['id']: t for t in manifest['tasks']}
    rid = uuid.uuid4().hex[:12]
    workspace = Path(tempfile.mkdtemp(prefix='java-study-cycle-' + rid + '-'))
    start = time.monotonic()

    def run(key):
        t = tasks[key]
        item = {'id': key, 'status': 'setup', 'test': t['test'], 'worker_seconds': 0}
        if attempts.get(key, 0) >= 3:
            return dict(item, status='retry-blocked')
        path = workspace / key
        name = 'engineering/' + rid + '/' + key
        item.update(worktree=str(path), branch=name)
        try:
            git(root, 'worktree', 'add', '-b', name, str(path), base)
            state, seconds = execute(worker, path, timeout, json.dumps(t).encode('utf-8'))
            item['worker_seconds'] = seconds
            if state != 'ok':
                return dict(item, status='timeout' if state == 'timeout' else 'worker-failed')
            if not scope_ok(path, base, name, t['paths']):
                return dict(item, status='scope')
            cmd = [sys.executable, str(gate), '--base', base, '--staged']
            if execute(cmd, path, timeout)[0] != 'ok':
                return dict(item, status='gate')
            test, cwd = RECIPES[t['test']]
            state, seconds = execute(test, path / cwd, timeout)
            item['test_seconds'] = seconds
            if state != 'ok':
                return dict(item, status='test')
            if not scope_ok(path, base, name, t['paths']) or execute(cmd, path, timeout)[0] != 'ok':
                return dict(item, status='gate')
            return dict(item, status='candidate')
        except (subprocess.CalledProcessError, OSError):
            return item

    with ThreadPoolExecutor(max_workers=limit) as pool:
        results = list(pool.map(run, waves[0]))
    return {'run_id': rid, 'base': base, 'workspace': str(workspace), 'elapsed_seconds': round(time.monotonic() - start, 3),
            'results': results, 'deferred_waves': waves[1:], 'integration': 'manual-review-required'}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest='mode', required=True)
    q = sub.add_parser('plan'); q.add_argument('manifest', type=Path); q.add_argument('--workers', type=int, default=3)
    q = sub.add_parser('run-wave'); q.add_argument('manifest', type=Path); q.add_argument('--workers', type=int, default=3); q.add_argument('--timeout', type=int, default=120); q.add_argument('--history', type=Path, nargs='*', default=[]); q.add_argument('--out', type=Path, required=True); q.add_argument('--worker', nargs=argparse.REMAINDER, required=True)
    q = sub.add_parser('report'); q.add_argument('reports', type=Path, nargs='+')
    q = sub.add_parser('compare'); q.add_argument('evidence', type=Path)
    a = p.parse_args()
    read = lambda f: json.loads(f.read_text(encoding='utf-8'))
    try:
        if a.mode == 'plan':
            result = {'waves': plan(read(a.manifest), a.workers)}
        elif a.mode == 'report':
            result = summarize([read(f) for f in a.reports])
        elif a.mode == 'compare':
            result = compare(read(a.evidence))
        else:
            with a.out.open('x', encoding='utf-8') as output:
                result = run_wave(Path.cwd(), read(a.manifest), a.worker, [read(f) for f in a.history], a.workers, a.timeout)
                json.dump(result, output, indent=2)
        print(json.dumps(result, indent=2))
        return 1 if a.mode == 'run-wave' and any(x['status'] != 'candidate' for x in result['results']) else 0
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as exc:
        print('Engineering cycle blocked: ' + type(exc).__name__, file=sys.stderr)
        return 2


if __name__ == '__main__':
    sys.exit(main())
