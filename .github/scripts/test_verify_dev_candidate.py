import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from verify_dev_candidate import verify


class VerifyDevCandidateTest(unittest.TestCase):
    def test_candidate_requires_exact_metadata_and_operator_digest(self):
        with TemporaryDirectory() as directory:
            apk = Path(directory) / "candidate.apk"
            metadata = Path(directory) / "version.txt"
            apk.write_bytes(b"dev build candidate")
            commit = "a" * 40
            digest = hashlib.sha256(apk.read_bytes()).hexdigest()
            metadata.write_text(f"versionName=1.0.5\nversionCode=10005\nsourceCommit={commit}\n")
            verify(apk, metadata, "1.0.5", "10005", commit, digest)
            with self.assertRaisesRegex(ValueError, "metadata"):
                verify(apk, metadata, "1.0.5", "10005", "b" * 40, digest)
            with self.assertRaisesRegex(ValueError, "metadata"):
                verify(apk, metadata, "1.0.6", "10006", commit, digest)
            apk.write_bytes(b"different APK bytes")
            with self.assertRaisesRegex(ValueError, "SHA-256"):
                verify(apk, metadata, "1.0.5", "10005", commit, digest)
