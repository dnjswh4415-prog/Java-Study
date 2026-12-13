"""Reproduce fixed debugger snapshots. No learner source or external model execution."""
import json
import pathlib
import subprocess
import tempfile
import shutil

ROOT = pathlib.Path(__file__).resolve().parents[2]
LAB = ROOT / "labs/java-execution-trace"
FIXTURE = ROOT / "frontend/src/javaExecutionTrace.json"

def main():
    expected = json.loads(FIXTURE.read_text(encoding="utf-8"))
    source = (LAB / "DispatchDemo.java").read_text(encoding="utf-8").splitlines()
    if source != expected["source"]:
        raise AssertionError("Displayed source differs from actual Java source")
    if set(expected["scenarios"]) != {"overload", "override", "super"}:
        raise AssertionError("Unexpected scenario catalog")
    with tempfile.TemporaryDirectory(prefix="java-execution-trace-") as tmp:
        for name in ("DispatchDemo.java", "TraceProbe.java"):
            shutil.copyfile(LAB / name, pathlib.Path(tmp) / name)
        subprocess.run(["javac", "-g", "DispatchDemo.java", "TraceProbe.java"],
                       cwd=tmp, check=True, timeout=30)
        for mode, rows in expected["scenarios"].items():
            proc = subprocess.run(["java", "--add-modules", "jdk.jdi", "TraceProbe",
                                   "DispatchDemo.java", mode], cwd=tmp, check=True,
                                  capture_output=True, text=True, timeout=30)
            actual = proc.stdout.splitlines()
            if actual != rows:
                raise AssertionError(f"{mode}: debugger trace mismatch\nEXPECTED {rows!r}\nACTUAL {actual!r}")
            # Also check independent normal execution (without debugger).
            output = subprocess.run(["java", "DispatchDemo", mode], cwd=tmp,
                                    check=True, capture_output=True, text=True, timeout=10)
            if output.stdout.splitlines() != [r[4:] for r in rows if r.startswith("OUT\t")]:
                raise AssertionError(f"{mode}: normal stdout mismatch")
            print(f"{mode}: PASS ({sum(not r.startswith('OUT' + chr(9)) for r in rows)} breakpoints)")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
