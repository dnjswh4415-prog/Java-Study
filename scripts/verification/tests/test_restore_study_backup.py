import hashlib
import tempfile
import unittest
import zipfile
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from restore_study_backup import restore

class RestoreTest(unittest.TestCase):
    def test_new_folder_only_and_integrity(self):
        with tempfile.TemporaryDirectory() as raw:
            root=Path(raw);source=root/"backup";source.mkdir()
            z=source/"study-backup.zip";h=source/"study-backup.sha256"
            with zipfile.ZipFile(z,"w") as f:f.writestr("study-coach-db.mv.db",b"test db")
            h.write_text(hashlib.sha256(z.read_bytes()).hexdigest())
            out=root/"restored"
            self.assertEqual(restore(source,out).read_bytes(),b"test db")
            with self.assertRaises(FileExistsError):restore(source,out)
            h.write_text("0"*64)
            with self.assertRaises(ValueError):restore(source,root/"bad")
            self.assertFalse((root/"bad").exists())
    def test_traversal_rejected(self):
        with tempfile.TemporaryDirectory() as raw:
            root=Path(raw);z=root/"study-backup.zip"
            with zipfile.ZipFile(z,"w") as f:f.writestr("../study-coach-db.mv.db",b"x")
            (root/"study-backup.sha256").write_text(hashlib.sha256(z.read_bytes()).hexdigest())
            with self.assertRaises(ValueError):restore(root,root/"new")
