#!/usr/bin/env python3
"""Check that the operator-approved APK bytes match the tagged source metadata."""

import argparse
import hashlib
from pathlib import Path


def verify(apk: Path, metadata: Path, version: str, code: str, commit: str, digest: str) -> None:
    expected = f"versionName={version}\nversionCode={code}\nsourceCommit={commit}\n"
    if metadata.read_bytes() != expected.encode("ascii"):
        raise ValueError("Candidate metadata does not match the tagged source and version")
    with apk.open("rb") as payload:
        if hashlib.file_digest(payload, "sha256").hexdigest() != digest:
            raise ValueError("Candidate APK does not match the operator-approved SHA-256")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("metadata", type=Path)
    parser.add_argument("version")
    parser.add_argument("code")
    parser.add_argument("commit")
    parser.add_argument("digest")
    try:
        verify(**vars(parser.parse_args()))
    except (OSError, ValueError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
