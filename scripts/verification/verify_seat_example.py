"""Check post-submission reservation and seat walkthroughs against fixed Spring reference code on H2."""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
LAB = ROOT / "labs/spring-implementation"
PACKAGE = Path("java/com/example/reservation")


def verify():
    # Compile the unmodified reservation reference separately from the seat variant.
    with tempfile.TemporaryDirectory(prefix="reservation-contract-") as path:
        tmp = Path(path)
        shutil.copy(LAB / "pom.xml", tmp)
        shutil.copytree(LAB / "src", tmp / "src")
        shutil.copy(ROOT / "scripts/verification/reservation/ReservationChecksTest.java", tmp / "src/test" / PACKAGE)
        shutil.copy(ROOT / "scripts/verification/reservation/HttpJourneyTest.java", tmp / "src/test" / PACKAGE)
        resources = tmp / "src/test/resources"
        resources.mkdir(exist_ok=True)
        shutil.copy(ROOT / "frontend/src/reservationChecks.json", resources)
        shutil.copy(ROOT / "frontend/src/httpJourney.json", resources)
        subprocess.run(["mvn", "-B", "-Dtest=ReservationChecksTest,HttpJourneyTest",
                        "-Dspring.datasource.url=jdbc:h2:mem:reservation-example;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
                        "test"], cwd=tmp, check=True, timeout=240)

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
