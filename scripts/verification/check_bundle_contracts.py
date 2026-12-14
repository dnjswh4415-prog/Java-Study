"""Check the fixed bundle solution and two intentionally faulty variants on disposable H2."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET

LAB = Path(__file__).resolve().parents[2] / "labs/spring-implementation"
PACKAGE = Path("java/com/example/reservation")
TEST = "BundleFullTest"


def check():
    with tempfile.TemporaryDirectory(prefix="bundle-reference-") as work:
        app = Path(work)
        shutil.copy(LAB / "pom.xml", app)
        shutil.copytree(LAB / "src/main", app / "src/main")
        tests = app / "src/test" / PACKAGE
        tests.mkdir(parents=True)
        shutil.copy(LAB / "src/test" / PACKAGE / "EngineVerification.java", tests)
        shutil.copy(LAB / "bundle-tests" / (TEST + ".java"), tests)
        for file in ("ProductRepository", "ReservationService", "ReservationController"):
            shutil.copy(LAB / "variants/bundle-reservation" / (file + ".java"), app / "src/main" / PACKAGE)
        service = app / "src/main" / PACKAGE / "ReservationService.java"
        source = service.read_text(encoding="utf-8")
        report = app / ("target/surefire-reports/TEST-com.example.reservation." + TEST + ".xml")
        for method, old, new in [
            ("", "", ""),
            ("pairPersists", "right.take(quantity);", "// missing second deduction"),
            ("auditRollback", "@Transactional", "@Transactional(noRollbackFor=IllegalStateException.class)"),
        ]:
            if method and source.count(old) != 1:
                raise RuntimeError("Reference changed; review the mutation")
            service.write_text(source.replace(old, new) if method else source, encoding="utf-8")
            report.unlink(missing_ok=True)
            selection = TEST + ("#" + method if method else "")
            run = subprocess.run(["mvn", "-B", "-ntp", "-Dtest=" + selection,
                                  "-Dspring.datasource.url=jdbc:h2:mem:bundle_reference",
                                  "-Dspring.datasource.driver-class-name=org.h2.Driver", "test"],
                                 cwd=app, env={**os.environ, "SPRINGLAB_EXPECTED_ENGINE": "H2"}, timeout=180)
            suite = ET.parse(report).getroot()
            failures = [case.get("name") for case in suite.findall("testcase") if case.find("failure") is not None]
            if (int(suite.get("errors")) or int(suite.get("skipped"))
                    or int(suite.get("tests")) != (1 if method else 12)
                    or failures != ([method] if method else [])
                    or run.returncode != (1 if method else 0)):
                raise RuntimeError("Unexpected contract result for " + selection)
            print("Verified " + (method + " detects the defect" if method else "12 reference contracts"), flush=True)


if __name__ == "__main__":
    check()
