"""Automated security gate and sanitized source-review packager for 5G Guard."""

import hashlib
import io
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUT = ROOT / "docs" / "verification" / "final-release-audit" / "5G_Guard_Final_Source_Review.zip"

ALLOWED_ROOT_FILES = {
    "settings.gradle",
    "gradle.properties",
    "gradlew",
    "gradlew.bat",
    "README.md",
    "CHANGELOG.md",
    "CONTRIBUTING.md",
    "SECURITY.md",
    "LICENSE",
    "NOT_VERIFIED.md",
    "FINAL_ACCEPTANCE_CHECKLIST.md",
    "FINAL_DEFECT_REGISTER.md",
    "FINAL_REVIEW_INDEX.md",
    ".gitignore",
}

ALLOWED_PREFIXES = (
    "app/src/",
    "app/build.gradle",
    "app/proguard-rules.pro",
    "gradle/wrapper/",
    "tools/",
    "website/",
    ".github/",
)

ALLOWED_DOCS = {
    "docs/planning/V2_REQUIREMENTS_MATRIX.md",
    "docs/release/V2_RELEASE_CHECKLIST.md",
    "docs/security/NETWORK_PRIVACY_AUDIT.md",
    "docs/verification/LOCAL_QA_REPORT.md",
    "docs/verification/V2_VERIFICATION_REPORT.md",
    "docs/verification/COMPONENT_INTERACTION_MATRIX.md",
    "docs/verification/DEVICE_COMPATIBILITY.md",
    "docs/verification/EDGE_CASE_VERIFICATION_MATRIX.md",
    "docs/verification/PERFORMANCE_REPORT.md",
    "docs/verification/SCREEN_BY_SCREEN_MATRIX.md",
    "docs/verification/SETTINGS_MATRIX.md",
    "docs/verification/UI_UX_POLISH_REPORT.md",
    "docs/verification/VISUALIZATION_VERIFICATION_MATRIX.md",
}

REQUIRED_ENTRIES = {
    "settings.gradle",
    "app/build.gradle",
    "app/src/main/AndroidManifest.xml",
}

ALLOWED_PROPERTIES_FILES = {
    "gradle.properties",
    "gradle/wrapper/gradle-wrapper.properties",
}

FORBIDDEN_EXTS = {".jks", ".keystore", ".p12", ".pfx", ".pem", ".key", ".db", ".sqlite", ".bak", ".apk", ".aab", ".env"}
FORBIDDEN_NAMES = {
    "keystore.properties", "local.properties", "signing.properties",
    "release.keystore", "keystore.jks", "credentials.json", ".env",
}
SECRET_PATTERNS = [
    re.compile(rb"storePassword\s*="),
    re.compile(rb"keyPassword\s*="),
    re.compile(rb"-----BEGIN\s+(?:RSA\s+|EC\s+|OPENSSH\s+|DSA\s+)?PRIVATE\s+KEY-----"),
    re.compile(rb"\"private_key\"\s*:"),
    re.compile(rb"ghp_[A-Za-z0-9]{20,}"),
    re.compile(rb"github_pat_[A-Za-z0-9_]{20,}"),
    re.compile(rb"glpat-[A-Za-z0-9_\-]{16,}"),
    re.compile(rb"AKIA[0-9A-Z]{16}"),
    re.compile(rb"xox[baprs]-[A-Za-z0-9\-]{10,}"),
]

GRADLE_HARDCODED_SIGNING = re.compile(
    rb"(?:storePassword|keyPassword|storeFile|keyAlias)\s*(?:=|\s)\s*['\"][^'\"]+['\"]"
)


def is_allowed(rel_posix: str, path: Path) -> bool:
    low_name = path.name.lower()
    low_ext = path.suffix.lower()
    if low_name in FORBIDDEN_NAMES or low_ext in FORBIDDEN_EXTS:
        return False
    if low_ext == ".properties" and rel_posix not in ALLOWED_PROPERTIES_FILES:
        return False
    if "original-private" in rel_posix.lower():
        return False
    if rel_posix in ALLOWED_ROOT_FILES or rel_posix in ALLOWED_DOCS:
        return True
    if any(rel_posix.startswith(p) for p in ALLOWED_PREFIXES):
        return True
    return False


def scan_gradle(rel_posix: str, data: bytes) -> None:
    for line in data.splitlines():
        low = line.lower()
        if b"system.getenv(" in low or b"ksprops.getproperty(" in low:
            continue
        if GRADLE_HARDCODED_SIGNING.search(line):
            raise RuntimeError(f"Hardcoded signing credential detected in {rel_posix}")
        for pat in SECRET_PATTERNS:
            if pat.search(line):
                raise RuntimeError(f"Secret pattern matched in {rel_posix}")


def scan_bytes(rel_posix: str, data: bytes) -> None:
    if rel_posix == "app/build.gradle":
        scan_gradle(rel_posix, data)
        return
    for pat in SECRET_PATTERNS:
        if pat.search(data):
            raise RuntimeError(f"Secret pattern matched in {rel_posix}")


def inspect_nested_archive(parent_name: str, data: bytes, depth: int = 0) -> None:
    if depth > 3:
        raise RuntimeError(f"Nested archive depth exceeded in {parent_name}")
    with zipfile.ZipFile(io.BytesIO(data), "r") as nested:
        if nested.testzip() is not None:
            raise RuntimeError(f"Corrupted nested archive: {parent_name}")
        for nname in nested.namelist():
            if nname.endswith("/"):
                continue
            nb = Path(nname).name.lower()
            next_ext = Path(nname).suffix.lower()
            if nb in FORBIDDEN_NAMES or next_ext in FORBIDDEN_EXTS or "original-private" in nname.lower():
                raise RuntimeError(f"Prohibited nested entry in {parent_name}: {nname}")
            ndata = nested.read(nname)
            if next_ext in {".zip", ".jar"}:
                inspect_nested_archive(f"{parent_name}!{nname}", ndata, depth + 1)
            elif next_ext != ".class":
                scan_bytes(f"{parent_name}!{nname}", ndata)


def verify_zip(zip_path: Path) -> tuple[int, str]:
    with zipfile.ZipFile(zip_path, "r") as zf:
        bad = zf.testzip()
        if bad is not None:
            raise RuntimeError(f"Corrupted ZIP entry: {bad}")
        names = set(zf.namelist())
        for req in REQUIRED_ENTRIES:
            if req not in names:
                raise RuntimeError(f"Missing required entry: {req}")
        for name in sorted(names):
            low = name.lower()
            base = Path(name).name.lower()
            ext = Path(name).suffix.lower()
            if (base in FORBIDDEN_NAMES or ext in FORBIDDEN_EXTS
                    or (ext == ".properties" and name not in ALLOWED_PROPERTIES_FILES)
                    or low.startswith(".git/") or "original-private" in low):
                raise RuntimeError(f"Prohibited entry detected in archive: {name}")
            data = zf.read(name)
            scan_bytes(name, data)
            if ext in {".zip", ".jar"}:
                inspect_nested_archive(name, data)
    sha = hashlib.sha256(zip_path.read_bytes()).hexdigest().upper()
    return len(names), sha


def main() -> int:
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUT
    out.parent.mkdir(parents=True, exist_ok=True)
    if out.exists():
        out.unlink()

    try:
        included = []
        for p in sorted(ROOT.rglob("*")):
            if not p.is_file():
                continue
            rel = p.relative_to(ROOT).as_posix()
            if is_allowed(rel, p):
                scan_bytes(rel, p.read_bytes())
                included.append((rel, p))

        with zipfile.ZipFile(out, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for rel, p in included:
                zf.write(p, rel)

        count, sha = verify_zip(out)
        print(f"VERIFIED_SOURCE_ZIP: path={out} files={count} size={out.stat().st_size} sha256={sha}")
        return 0
    except Exception:
        if out.exists():
            out.unlink()
        raise


if __name__ == "__main__":
    raise SystemExit(main())
