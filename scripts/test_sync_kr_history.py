"""Small integration test: mixed KR commit must be reviewed and filtered."""

import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile


SCRIPT = Path(__file__).with_name("sync-kr-history.py")


def run(repo: Path, *args: str) -> str:
    result = subprocess.run(["git", "-C", str(repo), *args], capture_output=True, text=True)
    if result.returncode:
        raise AssertionError(result.stderr)
    return result.stdout.strip()


def main() -> None:
    spec = importlib.util.spec_from_file_location("sync_kr_history", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    with tempfile.TemporaryDirectory(prefix="hibari-sync-test-") as folder:
        root = Path(folder)
        kr, hibari, output = (root / name for name in ("KR", "Hibari", "preview"))
        for repo in (kr, hibari):
            repo.mkdir()
            run(repo, "init", "-b", "1.20.1")
            run(repo, "config", "user.name", "Test User")
            run(repo, "config", "user.email", "test@example.invalid")
        (kr / "public.txt").write_text("one\nshared\n")
        (kr / "private.txt").write_text("secret\n")
        run(kr, "add", ".")
        run(kr, "commit", "-m", "KR baseline")
        kr_base = run(kr, "rev-parse", "HEAD")
        (hibari / "public.txt").write_text("one\nshared\n")
        run(hibari, "add", ".")
        run(hibari, "commit", "-m", "Hibari baseline\n\nSource-KR-Head: " + kr_base)
        hibari_base = run(hibari, "rev-parse", "HEAD")
        (kr / "public.txt").write_text("two\nshared\n")
        (kr / "private.txt").write_text("secret2\n")
        run(kr, "add", ".")
        run(kr, "commit", "-m", "Improve public text and private feature")
        source_commit = run(kr, "rev-parse", "HEAD")
        rules = {
            "baseline_kr": kr_base,
            "baseline_hibari": hibari_base,
            "excluded_new_paths": [],
            "allowed_new_paths": {},
            "approved_mixed_commits": {},
            "approved_messages": {},
            "approved_legal_commits": {},
            "approved_binary_commits": {},
        }
        rules_file = root / "rules.json"
        rules_file.write_text(json.dumps(rules))
        module.HOME, module.RULES_FILE = hibari, rules_file
        sys.argv = [str(SCRIPT), "--kr-repo", str(kr), "--output", str(output)]
        try:
            module.main()
        except module.SyncError as error:
            assert "Mixed public/excluded" in str(error)
        else:
            raise AssertionError("Mixed commit was accepted without review")
        assert not output.exists()
        rules["approved_mixed_commits"][source_commit] = "Improve public text"
        rules_file.write_text(json.dumps(rules))
        assert module.main() == 0
        assert (output / "public.txt").read_text() == "two\nshared\n"
        assert not (output / "private.txt").exists()
        message = run(output, "log", "-1", "--format=%B")
        assert "Improve public text" in message
        assert "Source-KR-Commit: " + source_commit in message
        assert run(hibari, "rev-parse", "HEAD") == hibari_base
        assert run(kr, "rev-parse", "HEAD") == source_commit
        assert not run(output, "status", "--porcelain=v1")
    print("Mixed-commit filtering and isolated replay: OK")


if __name__ == "__main__":
    main()
