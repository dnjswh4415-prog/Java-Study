#!/usr/bin/env python3
"""Read-only Git change-policy gate. Not a sandbox or a secret scanner."""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path, PurePosixPath

KEYS = (
    re.compile(r"-----BEGIN (?:[A-Z]+ )*PRIVATE KEY-----"),
    re.compile(r"\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|sk-(?:proj-|ant-)?[A-Za-z0-9_-]{24,}|AKIA[A-Z0-9]{16})\b"),
)

def git(*args):
    return subprocess.run(["git", *args], check=True, stdout=subprocess.PIPE,
                          stderr=subprocess.PIPE).stdout

def commit(ref):
    return git("rev-parse", "--verify", "--end-of-options", ref + "^{commit}").decode().strip()

def reason(path):
    p = PurePosixPath(path.lower())
    name = p.name
    if (name == ".env" or (name.startswith(".env.") and name not in {".env.example", ".env.sample", ".env.template"})
            or name.endswith((".pem", ".key", ".p12", ".pfx", ".jks", ".mv.db", ".sqlite", ".sqlite3", ".db", ".sql.gz"))
            or name in {"credentials.json", "secrets.json", "id_rsa", "id_ed25519"}
            or any(x in {"backups", "secrets", "private-keys"} for x in p.parts)):
        return "sensitive-file"
    if (name.startswith("schema") and name.endswith(".sql")
            or name.endswith(".sql") and ("migration" in p.parts or "migrations" in p.parts or "main" in p.parts or name == "init.sql")
            or "migration" in p.parts or "migrations" in p.parts):
        return "database-change-review"
    if (name.startswith("application") and name.endswith((".yml", ".yaml", ".properties")) and "main" in p.parts
            or name.startswith(("docker-compose", "compose.")) or name == "dockerfile"
            or any(x in {"deploy", "deployment", "production", "infra", "infrastructure"} for x in p.parts)):
        return "runtime-config-review"
    return None

def parse_changes(raw):
    parts = raw.split(b"\0")
    if parts[-1] != b"" or (len(parts)-1) % 2:
        raise ValueError("Unexpected Git name-status format")
    return [(parts[i].decode("ascii"), parts[i+1].decode("utf-8", "surrogateescape"))
            for i in range(0, len(parts)-1, 2)]

def inspect(base, head, staged=False):
    flags = ["--cached", base] if staged else [base, head]
    raw = git("diff", "--name-status", "-z", "--no-renames", *flags, "--")
    changes = parse_changes(raw)
    violations = []
    def add(rule, path):
        item = {"rule": rule, "path": path}
        if item not in violations:
            violations.append(item)
    for status, path in changes:
        if status != "A" and status != "M":
            add("deletion-or-type-change-review", path)
        policy = reason(path)
        if policy:
            add(policy, path)
        patch = git("--literal-pathspecs", "diff", "--no-ext-diff", "--no-textconv", "--unified=0",
                    "--no-renames", *flags, "--", path).decode("utf-8", "replace")
        for line in patch.splitlines():
            if line.startswith("+") and not line.startswith("+++ ") and any(k.search(line[1:]) for k in KEYS):
                add("possible-secret", path)
        # Reject new/changed symlinks and submodules, including additions.
        modes = git("--literal-pathspecs", "ls-files", "--stage", "-z", "--", path) if staged else git(
            "--literal-pathspecs", "ls-tree", "-z", head, "--", path)
        if any(record.startswith((b"120000 ", b"160000 ")) for record in modes.split(b"\0")):
            add("symlink-or-submodule-review", path)
    return {"changes": [{"status": s, "path": p} for s, p in changes], "violations": violations}

def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--base", required=True, help="Comparison base ref (normally target branch)")
    group = p.add_mutually_exclusive_group()
    group.add_argument("--head", help="Committed head (default HEAD)")
    group.add_argument("--staged", action="store_true", help="Check index; reject unstaged/untracked work")
    p.add_argument("--branch", help="Explicit PR source branch in CI")
    p.add_argument("--report", type=Path)
    args = p.parse_args(argv)
    report = {"status": "error", "scope": "staged" if args.staged else "committed", "violations": []}
    try:
        branch = args.branch or git("branch", "--show-current").decode().strip()
        if not branch or branch.lower() in {"main", "master"}:
            report["violations"].append({"rule": "protected-or-unknown-branch", "path": ""})
        head = commit(args.head or "HEAD")
        base = git("merge-base", commit(args.base), head).decode().strip()
        if args.staged and (git("diff", "--name-only", "-z", "--") or git("ls-files", "--others", "--exclude-standard", "-z")):
            report["violations"].append({"rule": "unstaged-or-untracked-work", "path": ""})
        result = inspect(base, head, args.staged)
        report.update(branch=branch, base=base, head=head, changes=result["changes"])
        report["violations"].extend(result["violations"])
        report["status"] = "blocked" if report["violations"] else "pass"
    except (subprocess.CalledProcessError, OSError, ValueError):
        # Do not print raw Git stderr: it may contain sensitive paths or values.
        report["status"] = "error"
        report["error"] = "Git inspection failed; verify refs, repository and environment."
    encoded = json.dumps(report, indent=2, ensure_ascii=True)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(encoded + "\n", encoding="utf-8")
    print(encoded)
    return {"pass": 0, "blocked": 1, "error": 2}[report["status"]]

if __name__ == "__main__":
    sys.exit(main())
