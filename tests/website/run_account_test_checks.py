"""Run static checks and the headless-browser account page interaction tests.

The browser test uses a loopback-only static server and a fake fetch handler.
It never sends a request to production or any real API.
"""

from __future__ import annotations

import subprocess
import sys
import tempfile
import threading
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STATIC_CHECK = Path(__file__).with_name("account_test_static.py")
HARNESS = "/tests/website/account_test_harness.html"


class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, _format, *args):
        return


def find_browser() -> Path:
    candidates = [
        Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"),
        Path(r"C:\Program Files\Microsoft\Edge\Application\msedge.exe"),
        Path(r"C:\Program Files\Google\Chrome\Application\chrome.exe"),
    ]
    for candidate in candidates:
        if candidate.exists():
            return candidate
    raise RuntimeError("Edge/Chrome not found")


def run_browser() -> tuple[int, str]:
    handler = lambda *args, **kwargs: QuietHandler(*args, directory=str(ROOT), **kwargs)
    server = ThreadingHTTPServer(("127.0.0.1", 0), handler)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    port = server.server_address[1]
    browser = find_browser()

    try:
        with tempfile.TemporaryDirectory(prefix="bk-account-test-") as profile:
            command = [
                str(browser),
                "--headless=new",
                "--disable-gpu",
                "--no-first-run",
                "--no-default-browser-check",
                "--disable-extensions",
                "--virtual-time-budget=10000",
                f"--user-data-dir={profile}",
                "--dump-dom",
                f"http://127.0.0.1:{port}{HARNESS}",
            ]
            completed = subprocess.run(
                command,
                capture_output=True,
                text=True,
                timeout=60,
                encoding="utf-8",
                errors="replace",
            )
    finally:
        server.shutdown()
        server.server_close()

    output = completed.stdout or ""
    start_marker = '<pre id="test-results">'
    start = output.find(start_marker)
    if start < 0:
        return 1, output + "\n" + (completed.stderr or "")
    start += len(start_marker)
    end = output.find("</pre>", start)
    if end < 0:
        end = len(output)
    summary = output[start:end].strip()
    return (0 if summary.startswith("ACCOUNT_TEST_RESULTS: PASS") else 1), summary


def main() -> int:
    static = subprocess.run([sys.executable, str(STATIC_CHECK)], text=True)
    if static.returncode != 0:
        return static.returncode

    code, summary = run_browser()
    print(summary)
    if code != 0:
        print("Browser harness failed; inspect the summary above.")
    return code


if __name__ == "__main__":
    sys.exit(main())
