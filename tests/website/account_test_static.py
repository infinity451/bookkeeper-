"""Static checks for the standalone website account test page.

This does not call any API. It verifies the deployment snapshot, the new
page's relative resources, the safe credential boundary, and the baseline
file hashes recorded by DSH.
"""

from __future__ import annotations

import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEBSITE = ROOT / "website"
MANIFEST = WEBSITE / "SNAPSHOT-MANIFEST.md"

BASELINE_INDEX_SHA256 = "CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791"
BASELINE_CHANGELOG_SHA256 = "346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC"


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest().upper()


def manifest_rows() -> list[tuple[str, str]]:
    text = MANIFEST.read_text(encoding="utf-8")
    rows = re.findall(
        r"^\|\s*\d+\s*\|\s*`([^`]+)`\s*\|\s*\d+\s*\|\s*`([0-9A-F]{64})`",
        text,
        flags=re.MULTILINE,
    )
    assert len(rows) == 20, f"manifest rows={len(rows)}"
    return rows


def check_baseline() -> None:
    rows = manifest_rows()
    missing = []
    mismatched = []
    for relative, expected in rows:
        path = WEBSITE / relative
        if relative == "downloads/bookkeeper-latest.apk":
            assert not path.exists(), "APK must not be tracked in the website snapshot"
            continue
        if not path.exists():
            missing.append(relative)
            continue
        actual = sha256(path)
        if actual != expected:
            mismatched.append(f"{relative}: expected {expected}, got {actual}")
    assert not missing, f"missing snapshot files: {missing}"
    assert not mismatched, "\n".join(mismatched)
    assert sha256(WEBSITE / "index.html") == BASELINE_INDEX_SHA256
    assert sha256(WEBSITE / "versions/changelog.md") == BASELINE_CHANGELOG_SHA256


def check_page() -> None:
    html = (WEBSITE / "account-test.html").read_text(encoding="utf-8")
    css = (WEBSITE / "assets/account-test.css").read_text(encoding="utf-8")
    js = (WEBSITE / "assets/account-test.js").read_text(encoding="utf-8")

    required_ids = [
        "page-status",
        "logged-out",
        "register-form",
        "register-email",
        "register-password",
        "register-confirm",
        "register-submit",
        "register-status",
        "login-form",
        "login-email",
        "login-password",
        "login-submit",
        "login-status",
        "session-panel",
        "user-id",
        "user-email",
        "user-status",
        "user-created",
        "session-expiry",
        "refresh-user",
        "logout",
        "session-status",
    ]
    for element_id in required_ids:
        assert f'id="{element_id}"' in html, f"missing id={element_id}"

    assert 'href="assets/account-test.css"' in html
    assert 'src="assets/account-test.js"' in html
    assert "/api/v1/auth/register" in js
    assert "/api/v1/auth/login" in js
    assert "/api/v1/users/me" in js

    forbidden_in_html = ["http://", "https://", "access_token"]
    for token in forbidden_in_html:
        assert token not in html, f"forbidden page text: {token}"
    assert ":8001" not in html and ":8443" not in html, "page must not hardcode alternate ports"

    for token in ["localStorage", "sessionStorage", "console.", "document.cookie"]:
        assert token not in js, f"forbidden credential persistence/logging: {token}"

    assert "Authorization" in js
    assert "Bearer ' + session.token" in js
    assert "access_token" in js
    assert "pagehide" in js
    assert not re.search(
        r"<(?:input|textarea)[^>]+(?:id|name)=['\"][^'\"]*token",
        html,
        flags=re.IGNORECASE,
    ), "page must not render a token field"
    assert css.strip(), "CSS must not be empty"


def main() -> int:
    try:
        check_baseline()
        check_page()
    except AssertionError as error:
        print(f"STATIC FAIL: {error}")
        return 1
    print(f"STATIC PASS: baseline={len(manifest_rows())} rows; account page assets present")
    return 0


if __name__ == "__main__":
    sys.exit(main())
