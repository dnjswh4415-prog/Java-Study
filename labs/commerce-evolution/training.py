"""Local learner workspace and reproducible cumulative tests. Not a trusted attestation."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import uuid
import xml.etree.ElementTree as ET
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parent
WORK = ROOT / "workspace"
REFERENCE = ROOT / "src/main/java"
PACKAGE = Path("com/example/evolution")
EXPECTED = {"ProductV1ContractTest": 5, "MemberV2ContractTest": 6, "AuthV3ContractTest": 7, "OrderV4ContractTest": 8, "ConcurrencyV5ContractTest": 8}
TESTS = {1: "ProductV1ContractTest", 2: "ProductV1ContractTest,MemberV2ContractTest", 3: "ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest", 4: "ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest,OrderV4ContractTest", 5: "ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest,OrderV4ContractTest,ConcurrencyV5ContractTest"}

def digest_tree(path):
    if not path.is_dir() or path.is_symlink():
        raise ValueError("Source directory missing or symlink")
    manifest = {}
    for file in sorted(path.rglob("*")):
        if file.is_symlink():
            raise ValueError("Symlinks are not supported")
        if file.is_file():
            if file.suffix != ".java":
                raise ValueError("Only Java source files are supported: " + str(file))
            manifest[file.relative_to(path).as_posix()] = hashlib.sha256(file.read_bytes()).hexdigest()
    if not manifest:
        raise ValueError("Empty source tree")
    encoded = json.dumps(manifest, sort_keys=True, separators=(",", ":")).encode()
    return hashlib.sha256(encoded).hexdigest(), manifest

def contract_hash(stage=3):
    paths = [ROOT / "pom.xml"] + sorted((ROOT / "src/test").rglob("*.java")) + sorted((ROOT / "src/main/resources").rglob("*"))
    manifest = {p.relative_to(ROOT).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest() for p in paths if p.is_file() and p.name != "ConcurrencyExperimentTest.java" and (stage >= 4 or p.name != "OrderV4ContractTest.java") and (stage >= 5 or p.name != "ConcurrencyV5ContractTest.java")}
    return hashlib.sha256(json.dumps(manifest, sort_keys=True).encode()).hexdigest()

def complete_reports(directory, stage):
    for name in TESTS[stage].split(","):
        file = directory / ("TEST-com.example.evolution." + name + ".xml")
        if not file.is_file():
            return False
        suite = ET.parse(file).getroot()
        if int(suite.get("tests", "-1")) != EXPECTED[name] or any(int(suite.get(k, "-1")) != 0 for k in ("failures", "errors", "skipped")):
            return False
    return True

def init():
    if WORK.exists():
        raise ValueError("Workspace already exists; it will never be overwritten")
    shutil.copytree(REFERENCE, WORK / "source")
    for name in ("ProductService.java", "MemberService.java", "AuthService.java", "SecurityConfig.java", "OrderService.java"):
        shutil.copyfile(ROOT / "starter" / name, WORK / "source" / PACKAGE / name)
    print("Edit", WORK / "source", "in your IDE. Do not edit contract tests.")

def upgrade():
    target = WORK / "source" / PACKAGE
    if not target.is_dir():
        raise ValueError("Initialize workspace first")
    for name in ("AuthController.java", "AuthService.java", "SecurityConfig.java"):
        origin = (REFERENCE / PACKAGE if name == "AuthController.java" else ROOT / "starter") / name
        if not (target / name).exists():
            shutil.copyfile(origin, target / name)
    for name in ("Inventory.java", "InventoryRepository.java", "PurchaseOrder.java", "PurchaseLine.java", "PurchaseOrderRepository.java", "OrderController.java", "OrderService.java"):
        origin = (ROOT / "starter" if name == "OrderService.java" else REFERENCE / PACKAGE) / name
        if not (target / name).exists():
            shutil.copyfile(origin, target / name)
    print("Missing V3/V4 files added; existing sources unchanged.")

def diff(before, after):
    return {
        "added": sorted(after.keys() - before.keys()),
        "deleted": sorted(before.keys() - after.keys()),
        "modified": sorted(k for k in before.keys() & after.keys() if before[k] != after[k]),
    }

def verify(stage, mysql, reference, baseline):
    if reference and baseline:
        raise ValueError("Reference and learner baseline are separate")
    if stage == 1 and baseline:
        raise ValueError("V1 does not use a baseline")
    baseline_manifest = None
    contracts = contract_hash(stage)
    if stage > 1 and not reference:
        if not baseline or not mysql:
            raise ValueError("V2/V3/V4/V5 require --baseline ID and --mysql (both engines)")
        baseline = str(uuid.UUID(baseline))
        saved = WORK / "history" / baseline
        record = json.loads((saved / "report.json").read_text(encoding="utf-8"))
        old_hash, baseline_manifest = digest_tree(saved / "source")
        if record.get("stage") != stage - 1 or record.get("reference") or record.get("sourceHash") != old_hash or record.get("contractHash") != contract_hash(stage - 1) or record.get("engines") != {"H2": 0, "MYSQL": 0}:
            raise ValueError("Baseline must be the preceding stage snapshot passing both engines with current contracts")
    origin = REFERENCE if reference else WORK / "source"
    digest_tree(origin)
    with tempfile.TemporaryDirectory(prefix="evolution-") as tmp:
        frozen = Path(tmp) / "source"
        shutil.copytree(origin, frozen)
        if reference and stage == 1:
            shutil.copyfile(ROOT / "starter/MemberService.java", frozen / PACKAGE / "MemberService.java")
        if reference and stage < 3:
            for name in ("AuthService.java", "SecurityConfig.java"):
                shutil.copyfile(ROOT / "starter" / name, frozen / PACKAGE / name)
        if reference and stage < 4:
            for name in ("Inventory.java", "InventoryRepository.java", "PurchaseOrder.java", "PurchaseLine.java", "PurchaseOrderRepository.java", "OrderController.java", "OrderService.java"):
                (frozen / PACKAGE / name).unlink()
        source_hash, manifest = digest_tree(frozen)
        changes = diff(baseline_manifest, manifest) if baseline_manifest is not None else None
        if changes is not None and not any(changes.values()):
            raise ValueError("Next stage requires a changed source tree")
        run_id = str(uuid.uuid4())
        output = ROOT / "target/reference-evidence" / run_id if reference else WORK / "history" / run_id
        output.mkdir(parents=True)
        shutil.copytree(frozen, output / "source")
        report = {"schema": "commerce-evolution-v1", "id": run_id, "stage": stage,
                  "reference": reference, "sourceHash": source_hash, "contractHash": contracts, "baseline": baseline,
                  "changes": changes, "engines": {}, "createdAt": datetime.now(timezone.utc).isoformat(),
                  "notice": "Local Maven result; not a trusted attestation or proof of authorship."}
        def save():
            (output / "report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
        save()
        for engine in (["H2", "MYSQL"] if mysql else ["H2"]):
            env = dict(os.environ, EVOLUTION_MYSQL="true" if engine == "MYSQL" else "false")
            # Use a fresh module copy for each run, including POM/tests/resources, so Maven clean cannot remove evidence.
            lab = Path(tmp) / engine
            lab.mkdir()
            shutil.copyfile(ROOT / "pom.xml", lab / "pom.xml")
            shutil.copytree(ROOT / "src", lab / "src")
            cmd = ["mvn.cmd" if os.name == "nt" else "mvn", "-B", "-f", str(lab / "pom.xml"),
                   "-Devolution.sources=" + str(frozen), "-Dtest=" + TESTS[stage], "test"]
            rc = subprocess.run(cmd, env=env, check=False).returncode
            if digest_tree(frozen)[0] != source_hash:
                raise ValueError("Source changed during verification")
            reports = lab / "target/surefire-reports"
            if rc == 0 and not complete_reports(reports, stage):
                rc = 1
            report["engines"][engine] = rc
            if reports.is_dir():
                shutil.copytree(reports, output / engine)
            save()
        print(json.dumps(report, ensure_ascii=False, indent=2))
        print("Evidence:", output)
        return 0 if all(v == 0 for v in report["engines"].values()) else 1

def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest="command", required=True)
    sub.add_parser("init")
    sub.add_parser("upgrade")
    v = sub.add_parser("verify")
    v.add_argument("--stage", type=int, choices=[1, 2, 3, 4, 5], required=True)
    v.add_argument("--mysql", action="store_true", help="Explicitly allow disposable local MySQL tests")
    v.add_argument("--reference", action="store_true")
    v.add_argument("--baseline", help="Accepted preceding-stage local report UUID")
    args = p.parse_args()
    try:
        if args.command == "init":
            init()
            return 0
        if args.command == "upgrade":
            upgrade()
            return 0
        return verify(args.stage, args.mysql, args.reference, args.baseline)
    except (OSError, ValueError, KeyError, ET.ParseError) as exc:
        print("Verification stopped:", exc)
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
