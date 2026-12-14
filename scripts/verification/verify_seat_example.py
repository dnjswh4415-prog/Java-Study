"""Check the post-submission walkthrough against fixed Spring reference code on H2."""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
LAB = ROOT / "labs/spring-implementation"
PACKAGE = Path("java/com/example/reservation")


def verify():
    with tempfile.TemporaryDirectory(prefix="seat-contract-") as path:
        tmp = Path(path)
        shutil.copy(LAB / "pom.xml", tmp)
        shutil.copytree(LAB / "src", tmp / "src")
        for name in ("ProductRepository", "ReservationController", "ReservationService"):
            shutil.copy(LAB / f"variants/seat-cancellation/{name}.java", tmp / "src/main" / PACKAGE)
        shutil.copy(ROOT / "scripts/verification/seat/SeatContractExampleTest.java", tmp / "src/test" / PACKAGE)
        resources = tmp / "src/test/resources"
        resources.mkdir(exist_ok=True)
        shutil.copy(ROOT / "frontend/src/seatSequence.json", resources)
        subprocess.run(["mvn", "-B", "-Dtest=SeatContractExampleTest,CancelFullTest",
                        "-Dspring.datasource.url=jdbc:h2:mem:seat-example;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
                        "test"], cwd=tmp, check=True, timeout=240)


if __name__ == "__main__":
    verify()
