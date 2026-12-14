"""Reproduce fixed debugger snapshots. No learner source or external model execution."""
import json
import pathlib
import subprocess
import tempfile
import shutil

ROOT = pathlib.Path(__file__).resolve().parents[2]
LAB = ROOT / "labs/java-execution-trace"
FIXTURE = ROOT / "frontend/src/javaExecutionTrace.json"

def verify_stdout(name, modes):
    source = LAB / f"{name}Demo.java"
    fixture = FIXTURE.parent / f"{name.lower()}Trace.json"
    expected = json.loads(fixture.read_text(encoding="utf-8"))
    if source.read_text(encoding="utf-8").splitlines() != expected["source"]:
        raise AssertionError(f"{name}: displayed source mismatch")
    if set(expected["scenarios"]) != set(modes):
        raise AssertionError(f"{name}: unexpected scenarios")
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-d", tmp, source], check=True, timeout=30)
        for mode in modes:
            output = subprocess.check_output(
                ["java", "-cp", tmp, f"{name}Demo", mode], text=True, timeout=10)
            if output.splitlines() != expected["scenarios"][mode]:
                raise AssertionError(f"{name}/{mode}: unexpected output {output!r}")
            print(f"{name}/{mode}: PASS")


def verify_capture():
    fixture = FIXTURE.parent / "captureEvidence.json"
    expected = json.loads(fixture.read_text(encoding="utf-8"))
    source = (LAB / "CaptureDemo.java").read_text(encoding="utf-8")
    if source.splitlines() != expected["source"] or source.count("policy.minimum = 20;") != 1:
        raise AssertionError("Lambda capture source mismatch")
    with tempfile.TemporaryDirectory() as tmp:
        target = pathlib.Path(tmp) / "CaptureDemo.java"
        target.write_text(source.replace("policy.minimum = 20;", "minimum = 20;"), encoding="utf-8")
        broken = subprocess.run(["javac", "-XDrawDiagnostics", target.name], cwd=tmp,
                                capture_output=True, text=True, timeout=30)
        if broken.returncode != 1 or broken.stderr.splitlines()[:1] != [expected["diagnostic"]]:
            raise AssertionError(f"Unexpected lambda diagnostic: {broken.stderr!r}")
        target.write_text(source, encoding="utf-8")
        subprocess.run(["javac", target.name], cwd=tmp, check=True, timeout=30)
        output = subprocess.check_output(["java", "CaptureDemo"], cwd=tmp, text=True, timeout=10)
        if output.splitlines() != expected["rows"]:
            raise AssertionError(f"Lambda capture output mismatch: {output!r}")
        print("CaptureDemo: PASS (reassignment diagnostic and two predicate observations)")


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
    parameters = json.loads((FIXTURE.parent / "parameterTrace.json").read_text(encoding="utf-8"))
    if parameters["source"] != (LAB / "ParameterDemo.java").read_text(encoding="utf-8").splitlines():
        raise AssertionError("Parameter source mismatch")
    if set(parameters["scenarios"]) != {"ignore", "assign", "update"}:
        raise AssertionError("Unexpected parameter modes")
    with tempfile.TemporaryDirectory() as tmp:
        for name in ("ParameterDemo.java", "ConstructorProbe.java"):
            shutil.copyfile(LAB / name, pathlib.Path(tmp) / name)
        subprocess.run(["javac", "-g", "ParameterDemo.java", "ConstructorProbe.java"],
                       cwd=tmp, check=True, timeout=30)
        for mode, expected_output in (("ignore", "2:2"), ("assign", "5:2"), ("update", "5:5")):
            rows = subprocess.check_output(["java", "--add-modules", "jdk.jdi", "ConstructorProbe", mode],
                                           cwd=tmp, text=True, timeout=30).splitlines()
            normal = subprocess.check_output(["java", "ParameterDemo", mode], cwd=tmp, text=True, timeout=10)
            if (rows != parameters["scenarios"][mode] or rows[-1] != "OUT\t" + expected_output
                    or normal.splitlines() != [expected_output]):
                raise AssertionError(f"Parameter trace mismatch for {mode}")
            print(f"ParameterDemo/{mode}: PASS ({expected_output})")
    ctor = json.loads((FIXTURE.parent / "constructorTrace.json").read_text(encoding="utf-8"))
    if (LAB / "ConstructorDemo.java").read_text(encoding="utf-8").splitlines() != ctor["source"]:
        raise AssertionError("Constructor source mismatch")
    with tempfile.TemporaryDirectory(prefix="java-constructor-trace-") as tmp:
        for name in ("ConstructorDemo.java", "ConstructorProbe.java"):
            shutil.copyfile(LAB / name, pathlib.Path(tmp) / name)
        subprocess.run(["javac", "-g", "ConstructorDemo.java", "ConstructorProbe.java"],
                       cwd=tmp, check=True, timeout=30)
        actual = subprocess.run(["java", "--add-modules", "jdk.jdi", "ConstructorProbe"],
                                cwd=tmp, check=True, capture_output=True, text=True, timeout=30)
        if actual.stdout.splitlines() != ctor["rows"]:
            raise AssertionError(f"Constructor debugger mismatch: {actual.stdout!r}")
        normal = subprocess.run(["java", "ConstructorDemo"], cwd=tmp, check=True,
                                capture_output=True, text=True, timeout=10)
        if normal.stdout.splitlines() != [r[4:] for r in ctor["rows"] if r.startswith("OUT\t")]:
            raise AssertionError("Constructor normal output mismatch")
        print("constructor: PASS (16 breakpoints, identity and fields)")
    flow = json.loads((FIXTURE.parent / "flowTrace.json").read_text(encoding="utf-8"))
    if (LAB / "FlowDemo.java").read_text(encoding="utf-8").splitlines() != flow["source"]:
        raise AssertionError("Flow source mismatch")
    if set(flow["scenarios"]) != {"loop", "recursion", "exception"}:
        raise AssertionError("Unexpected flow modes")
    with tempfile.TemporaryDirectory(prefix="java-control-flow-") as tmp:
        for name in ("FlowDemo.java", "FlowProbe.java"):
            shutil.copyfile(LAB / name, pathlib.Path(tmp) / name)
        subprocess.run(["javac", "-g", "FlowDemo.java", "FlowProbe.java"], cwd=tmp, check=True, timeout=30)
        for mode, rows in flow["scenarios"].items():
            actual = subprocess.run(["java", "--add-modules", "jdk.jdi", "FlowProbe", mode],
                                    cwd=tmp, check=True, capture_output=True, text=True, timeout=30)
            if actual.stdout.splitlines() != rows:
                raise AssertionError(f"{mode}: control flow trace mismatch: {actual.stdout!r}")
            normal = subprocess.run(["java", "FlowDemo", mode], cwd=tmp, check=True,
                                    capture_output=True, text=True, timeout=10)
            if normal.stdout.splitlines() != [r[4:] for r in rows if r.startswith("OUT\t")]:
                raise AssertionError(f"{mode}: normal stdout mismatch")
            print(f"{mode}: PASS ({sum(not r.startswith('OUT' + chr(9)) for r in rows)} recorded events)")
    collections = json.loads((FIXTURE.parent / "collectionTrace.json").read_text(encoding="utf-8"))
    if (LAB / "CollectionDemo.java").read_text(encoding="utf-8").splitlines() != collections["source"]:
        raise AssertionError("Collection source mismatch")
    if set(collections["scenarios"]) != {"array", "linked", "hash"}:
        raise AssertionError("Unexpected collection modes")
    with tempfile.TemporaryDirectory(prefix="java-collections-trace-") as tmp:
        shutil.copyfile(LAB / "CollectionDemo.java", pathlib.Path(tmp) / "CollectionDemo.java")
        subprocess.run(["javac", "CollectionDemo.java"], cwd=tmp, check=True, timeout=30)
        for mode, rows in collections["scenarios"].items():
            actual = subprocess.run(["java", "--add-opens", "java.base/java.util=ALL-UNNAMED",
                                     "CollectionDemo", mode], cwd=tmp, check=True,
                                    capture_output=True, text=True, timeout=15)
            if actual.stdout.splitlines() != rows:
                raise AssertionError(f"{mode}: collection snapshot mismatch: {actual.stdout!r}")
            print(f"{mode}: PASS ({sum(not r.startswith('OUT' + chr(9)) for r in rows)} measured snapshots)")
    verify_stdout("Stream", ("first", "all", "loop"))
    verify_stdout("Counter", ("split", "atomic"))
    verify_stdout("OrderKey", ("mutable", "id"))
    verify_capture()
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
