"""Compile and run the exact Java examples shown in the depth reader with Java 21."""
import json
import pathlib
import subprocess
import tempfile

root = pathlib.Path(__file__).resolve().parents[2]
units = json.loads((root / "frontend/src/java-depth.json").read_text(encoding="utf-8"))
catalog = json.loads((root / "src/main/resources/workbench/catalog.json").read_text(encoding="utf-8"))
expected_ids = {l["id"] for l in catalog["lessons"] if l["topic"] == "JAVA"}
assert len(units) == len(expected_ids) and {u["id"] for u in units} == expected_ids
assert all(len(u["questions"]) == 3 and len({q["prompt"] for q in u["questions"]}) == 3 for u in units)
imports = "import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;import java.util.function.*;import java.math.*;import java.io.*;"
with tempfile.TemporaryDirectory() as folder:
    path = pathlib.Path(folder)
    src = path / "DepthExamples.java"
    methods = "\n".join(f"static void u{i}() throws Exception {{\n{u['code']}\n}}" for i,u in enumerate(units))
    cases = "\n".join(f"case {i}: u{i}(); break;" for i in range(len(units)))
    src.write_text(imports + "\npublic class DepthExamples {\n"+ methods + "\npublic static void main(String[] args) throws Exception {switch(Integer.parseInt(args[0])) {\n"+cases+"\ndefault:throw new IllegalArgumentException();}}}", encoding="utf-8")
    subprocess.run(["javac","--release","21",str(src)],check=True,timeout=60)
    for i,u in enumerate(units):
        p = subprocess.run(["java","-cp",folder,"DepthExamples",str(i)],capture_output=True,text=True,encoding="utf-8",check=True,timeout=15)
        actual = p.stdout.strip()
        if actual != u["expected"]:
            raise AssertionError(f"{u['id']}: {actual!r} != {u['expected']!r}")
        print(f"PASS {u['id']}")
print(f"{len(units)} Java 21 depth examples passed; {sum(len(u['questions']) for u in units)} self-check prompts are editorial, not auto-scored.")

backend = json.loads((root / "frontend/src/backend-depth.json").read_text(encoding="utf-8"))
spring = json.loads((root / "src/main/resources/spring-course/catalog.json").read_text(encoding="utf-8"))
mysql = json.loads((root / "src/main/resources/mysql-course/catalog.json").read_text(encoding="utf-8"))
expected_backend = {("SPRING", u["id"]) for u in spring} | {("MYSQL",u["id"]) for u in mysql} | {("H2",u["id"]) for u in catalog["lessons"] if u["id"] in ("sql-group","sql-having")}
assert len(backend) == len(expected_backend) and {(u["domain"],u["id"]) for u in backend} == expected_backend
assert all(len(u["questions"]) == 3 and len({q["prompt"] for q in u["questions"]}) == 3 and u["experiment"] for u in backend)
print(f"{len(backend)} backend depth units, {sum(len(u['questions']) for u in backend)} self-check prompts mapped to existing labs; mapping audit only, not independent factual certification.")


# Verify editorial cases cover the exact existing curriculum and point to same-domain evidence.
transfer = json.loads((root / "frontend/src/lesson-transfer-cases.json").read_text(encoding="utf-8"))
cards = {c["id"]: c for c in json.loads((root / "src/main/resources/grounded-learning/cards.json").read_text(encoding="utf-8"))}
expected_transfer = {("JAVA", i) for i in expected_ids} | expected_backend
assert len(transfer) == len(expected_transfer) == 49
assert {(c["domain"], c["id"]) for c in transfer} == expected_transfer
for c in transfer:
    assert all(isinstance(c[k], str) and c[k].strip() for k in ("scenario","expected","check","query","sourceId")), c["id"]
    assert cards[c["sourceId"]]["domain"] == c["domain"], c["id"]
assert len({c["scenario"] for c in transfer}) == len(transfer)
assert len({c["check"] for c in transfer}) == len(transfer)
print("49 transfer scenarios: curriculum coverage, distinct text and source-domain mapping checked; editorial outcomes are not execution certificates.")

# These workbench excerpts supply the missing inputs for specific recall/interview
# questions. They differ from the depth reader units above. Only checked-in lessons
# are compiled; no saved answer, API input or submitted source enters this program.
predictions = [lesson for lesson in catalog["lessons"] if lesson["id"].startswith("deep-")
               or lesson["id"] in {"advanced-jvm", "advanced-hashmap", "advanced-stream", "advanced-future"}]
assert len(predictions) == 16
with tempfile.TemporaryDirectory() as folder:
    path = pathlib.Path(folder)
    files = []
    for index, lesson in enumerate(predictions):
        parts = lesson["example"].split("\n\n")
        assert len(parts) in (1, 2), lesson["id"]
        members = parts[0] if len(parts) == 2 else ""
        main = parts[-1]
        source = path / f"Prediction{index}.java"
        source.write_text(f"""{imports}
class Prediction{index} {{
{members}
public static void main(String[] args) throws Exception {{
{main}
}}
}}
""", encoding="utf-8")
        files.append(source)
    subprocess.run(["javac", "--release", "21", *files], check=True, timeout=60)
    for source, lesson in zip(files, predictions):
        result = subprocess.check_output(["java", "-cp", folder, source.stem], text=True, timeout=10)
        if result.splitlines() != lesson["output"].splitlines():
            raise AssertionError(f"{lesson['id']}: unexpected prediction output {result!r}")
print("16 Java prediction excerpts matched the workbench outputs.")
