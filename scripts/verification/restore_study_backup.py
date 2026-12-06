"""Restore a local H2 backup into a NEW directory. Never overwrite a live database."""
import argparse
import hashlib
import shutil
import zipfile
from pathlib import Path

def restore(source: Path, destination: Path):
    source=source.resolve(strict=True)
    archive=source/"study-backup.zip"
    expected=(source/"study-backup.sha256").read_text(encoding="ascii").strip()
    with archive.open("rb") as stream:
        actual=hashlib.file_digest(stream,"sha256").hexdigest()
    if len(expected)!=64 or actual!=expected:
        raise ValueError("Backup hash mismatch")
    with zipfile.ZipFile(archive) as z:
        entries=z.infolist()
        if len(entries)!=1 or entries[0].filename!="study-coach-db.mv.db":
            raise ValueError("Unexpected archive contents; only the learning DB is supported")
        member=entries[0]
        if member.file_size<=0 or member.file_size>2*1024**3:
            raise ValueError("Unsupported DB size")
        if z.testzip() is not None:
            raise ValueError("ZIP CRC failure")
        destination=destination.absolute()
        destination.mkdir(parents=False,exist_ok=False)
        target=destination/"study-coach-db.mv.db"
        try:
            with z.open(member) as src,target.open("xb") as dst:
                shutil.copyfileobj(src,dst,1024*1024)
        except Exception:
            target.unlink(missing_ok=True)
            destination.rmdir()
            raise
        return target

def main():
    p=argparse.ArgumentParser();p.add_argument("--backup",type=Path,required=True);p.add_argument("--destination",type=Path,required=True);a=p.parse_args()
    target=restore(a.backup,a.destination)
    print("Restored to new path:",target)
    print("Stop the existing application before switching DB. Keep the original database; inspect the restored copy first.")
if __name__=="__main__":main()
