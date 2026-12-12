"""CI-only bounded retry for Maven Central dependency transfer HTTP 429 failures.
Never retry test/compile failures or successful commands. Retain each attempt log.
"""
import argparse
import re
import subprocess
import sys
import time
from pathlib import Path

def retryable(output):
    # A warning alone is insufficient: require an actual failed dependency transfer.
    if re.search(r"\b(COMPILATION ERROR|Tests run:.*(?:Failures: [1-9]|Errors: [1-9])|There are test failures)\b", output):
        return False
    return any(
        ("[ERROR]" in line or "[FATAL]" in line)
        and ("Could not transfer artifact" in line or "Could not resolve dependencies" in line
             or "Non-resolvable parent POM" in line or "PluginResolutionException" in line)
        and ("HTTP Status: 429" in line or "status code: 429" in line or "status: 429" in line)
        and "repo.maven.apache.org" in line
        for line in output.splitlines()
    )

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--log-dir", required=True, type=Path)
    p.add_argument("command", nargs=argparse.REMAINDER)
    args = p.parse_args()
    cmd = args.command
    if cmd and cmd[0] == "--":
        cmd = cmd[1:]
    if not cmd:
        p.error("command required")
    args.log_dir.mkdir(parents=True, exist_ok=True)
    for i in range(1, 4):
        log = args.log_dir / f"attempt-{i}.log"
        with log.open("w", encoding="utf-8") as file:
            with subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                  text=True, encoding="utf-8", errors="replace") as proc:
                for line in proc.stdout:
                    sys.stdout.write(line)
                    sys.stdout.flush()
                    file.write(line)
                rc = proc.wait()
        if rc == 0:
            return 0
        if i == 3 or not retryable(log.read_text(encoding="utf-8")):
            return rc if rc > 0 else 1
        delay = 30 * i
        print(f"CI infrastructure: Maven Central 429; retry {i+1}/3 after {delay}s", flush=True)
        time.sleep(delay)
    return 1

if __name__ == "__main__":
    raise SystemExit(main())
