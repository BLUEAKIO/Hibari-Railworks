"""Validate a release tag before passing its version to Gradle or GitHub outputs."""
import os
import re
from pathlib import Path


def parse_version(tag: str, minecraft_version: str) -> str:
    prefix = minecraft_version + "-"
    if not tag.startswith(prefix):
        raise ValueError("Release tag must begin with " + prefix)
    version = tag[len(prefix):].removeprefix("v")
    if not re.fullmatch(
        r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?"
        r"(?:\+[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?", version
    ):
        raise ValueError("Release version must be major.minor.patch with an optional prerelease/build suffix")
    return version


def main() -> None:
    root = Path(__file__).resolve().parent.parent
    properties = dict(line.split("=", 1) for line in
                      (root / "gradle.properties").read_text(encoding="utf-8").splitlines()
                      if line and not line.startswith("#") and "=" in line)
    version = parse_version(os.environ["RELEASE_TAG"], properties["minecraft_version"].strip())
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write(f"mod_version={version}\n")
    print("Validated release version: " + version)


if __name__ == "__main__":
    main()
