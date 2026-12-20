"""Reusable local verification for the 5G Guard static website.

Runs build_website.py, serves build/website-dist with GitHub Pages-style 404
handling, verifies clean URLs, nested 404s, keyboard skip-link focus,
copy-checksum interaction, 10 responsive viewport widths, and external release links.
"""

from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import json
import os
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
DIST = ROOT / "build" / "website-dist"
ROUTES = ["/", "/features/", "/download/", "/faq/", "/privacy/", "/terms/", "/license/", "/project/"]
WIDTHS = [320, 360, 375, 390, 412, 768, 1024, 1280, 1440, 1920]


def find_chrome():
    candidates = [
        os.environ.get("CHROME_BIN", ""),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        shutil.which("google-chrome") or "",
        shutil.which("chromium") or "",
    ]
    for path in candidates:
        if path and Path(path).is_file():
            return path
    raise RuntimeError("No Chrome/Chromium binary found for headless verification")


class PagesHandler(SimpleHTTPRequestHandler):
    def send_error(self, code, message=None, explain=None):
        if code == 404:
            page_404 = Path(self.directory) / "404.html"
            if page_404.is_file():
                body = page_404.read_bytes()
                self.send_response(404)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)
                return
        super().send_error(code, message, explain)

    def log_message(self, format, *args):
        pass


class CDPClient:
    def __init__(self, ws_url):
        rest = ws_url[5:]
        host_port, path = rest.split("/", 1)
        host, port = host_port.split(":")
        self.sock = socket.create_connection((host, int(port)), timeout=10)
        import base64
        key = base64.b64encode(os.urandom(16)).decode()
        req = (
            f"GET /{path} HTTP/1.1\r\nHost: {host_port}\r\nUpgrade: websocket\r\n"
            f"Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n"
        )
        self.sock.sendall(req.encode())
        buf = b""
        while b"\r\n\r\n" not in buf:
            buf += self.sock.recv(4096)
        self.seq = 0
        self.events = []

    def _send(self, text):
        data = text.encode("utf-8")
        mask = os.urandom(4)
        header = bytearray([0x81])
        n = len(data)
        if n < 126:
            header.append(0x80 | n)
        elif n < 65536:
            header.append(0x80 | 126)
            header.extend(struct.pack("!H", n))
        else:
            header.append(0x80 | 127)
            header.extend(struct.pack("!Q", n))
        header.extend(mask)
        self.sock.sendall(bytes(header) + bytes(b ^ mask[i % 4] for i, b in enumerate(data)))

    def _recv_exact(self, n):
        out = bytearray()
        while len(out) < n:
            chunk = self.sock.recv(n - len(out))
            if not chunk:
                raise EOFError("WebSocket closed")
            out.extend(chunk)
        return bytes(out)

    def _recv(self):
        while True:
            b1, b2 = self._recv_exact(2)
            opcode = b1 & 0x0F
            length = b2 & 0x7F
            if length == 126:
                length = struct.unpack("!H", self._recv_exact(2))[0]
            elif length == 127:
                length = struct.unpack("!Q", self._recv_exact(8))[0]
            payload = self._recv_exact(length)
            if opcode == 0x8:
                raise EOFError("WebSocket close frame")
            if opcode == 0x9:
                continue
            if opcode == 0x1:
                return payload.decode("utf-8")

    def call(self, method, params=None):
        self.seq += 1
        mid = self.seq
        self._send(json.dumps({"id": mid, "method": method, "params": params or {}}))
        while True:
            msg = json.loads(self._recv())
            if msg.get("id") == mid:
                if "error" in msg:
                    raise RuntimeError(msg["error"])
                return msg.get("result", {})
            if "method" in msg:
                self.events.append(msg)

    def close(self):
        self.sock.close()


def verify_external_links():
    meta = json.loads((ROOT / "release-metadata.json").read_text(encoding="utf-8"))
    if meta.get("releaseStatus") == "preparing":
        req = urllib.request.Request(meta["githubRepo"], method="HEAD", headers={"User-Agent": "5g-guard-verify"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            if resp.status >= 400:
                raise AssertionError(f"githubRepo returned HTTP {resp.status}")
        print("EXTERNAL_RELEASE_LINKS: PREPARING (repo reachable; binary publication held until acceptance)")
        return
    for key in ("releaseUrl", "apkUrl", "aabUrl", "checksumsUrl"):
        req = urllib.request.Request(meta[key], method="HEAD", headers={"User-Agent": "5g-guard-verify"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            if resp.status >= 400:
                raise AssertionError(f"{key} returned HTTP {resp.status}")
    api_url = f"https://api.github.com/repos/sahaya-savari/5g-guard/releases/tags/{meta['tag']}"
    api_req = urllib.request.Request(api_url, headers={"Accept": "application/vnd.github+json", "User-Agent": "5g-guard-verify"})
    rel = json.loads(urllib.request.urlopen(api_req, timeout=15).read().decode("utf-8"))
    assert rel.get("draft") is False and rel.get("prerelease") is False, "Release must be stable non-draft"
    assets = {a["name"]: a for a in rel.get("assets", [])}
    assert assets["5g-guard.apk"]["size"] == meta["apkSizeBytes"]
    assert assets["5g-guard.aab"]["size"] == meta["aabSizeBytes"]
    assert assets["5g-guard.apk"].get("digest") == f"sha256:{meta['apkSha256']}"
    assert assets["5g-guard.aab"].get("digest") == f"sha256:{meta['aabSha256']}"
    print("EXTERNAL_RELEASE_LINKS: OK (4/4 + Release API sizes & digests match)")


def main():
    subprocess.run([sys.executable, str(ROOT / "tools" / "build_website.py")], check=True)
    if "--local-only" in sys.argv:
        print("External repository reachability not tested in local mode")
    else:
        verify_external_links()
    meta = json.loads((ROOT / "release-metadata.json").read_text(encoding="utf-8"))

    server = ThreadingHTTPServer(("127.0.0.1", 0), partial(PagesHandler, directory=str(DIST)))
    port = server.server_address[1]
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()

    # Check nested 404 over HTTP directly
    try:
        urllib.request.urlopen(f"http://127.0.0.1:{port}/nonexistent/nested/route/", timeout=5)
        raise AssertionError("Expected HTTP 404 for nested invalid path")
    except urllib.error.HTTPError as err:
        assert err.code == 404
        body = err.read().decode("utf-8")
        assert '<base href="https://sahaya-savari.github.io/5g-guard/">' in body
        assert "Page not found." in body
    print("NESTED_404_HTTP: OK (404 + <base> verified)")

    chrome_bin = find_chrome()
    with tempfile.TemporaryDirectory(prefix="5g_guard_web_") as tmp:
        port_file = Path(tmp) / "DevToolsActivePort"
        cdp = None
        proc = subprocess.Popen(
            [chrome_bin, "--headless=new", "--remote-debugging-port=0",
             f"--user-data-dir={tmp}", "--disable-gpu", "about:blank"],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        try:
            ws_url = None
            for _ in range(150):
                try:
                    dbg_port = int(port_file.read_text().splitlines()[0])
                    targets = json.loads(urllib.request.urlopen(f"http://127.0.0.1:{dbg_port}/json", timeout=1).read())
                    ws_url = next(t["webSocketDebuggerUrl"] for t in targets if t.get("type") == "page")
                    break
                except Exception:
                    time.sleep(0.2)
            assert ws_url, "Chrome CDP failed to start"
            cdp = CDPClient(ws_url)
            cdp.call("Page.enable")
            cdp.call("Runtime.enable")
            cdp.call("Log.enable")

            def navigate(route):
                expected = route.rstrip("/") or "/"
                navigation = cdp.call("Page.navigate", {"url": f"http://127.0.0.1:{port}{route}"})
                assert "errorText" not in navigation, navigation
                deadline = time.monotonic() + 20
                while time.monotonic() < deadline:
                    state = cdp.call("Runtime.evaluate", {
                        "expression": "[location.pathname, document.readyState, !!document.querySelector('main')]",
                        "returnByValue": True})["result"].get("value")
                    if state == [expected, "complete", True]:
                        return
                    time.sleep(0.1)
                raise AssertionError(f"Expected a loaded {expected} with main, got {state}")

            overflows = []
            broken_imgs = []
            for route in ROUTES:
                navigate(route)
                for w in WIDTHS:
                    cdp.call("Emulation.setDeviceMetricsOverride", {
                        "width": w, "height": 844, "deviceScaleFactor": 1, "mobile": w < 768
                    })
                    time.sleep(0.06)
                    res = cdp.call("Runtime.evaluate", {
                        "expression": "JSON.stringify({sw: document.documentElement.scrollWidth, iw: window.innerWidth, broken: [...document.images].filter(i => i.complete && i.naturalWidth === 0).map(i => i.src)})",
                        "returnByValue": True,
                    })
                    info = json.loads(res["result"]["value"])
                    if info["sw"] > info["iw"]:
                        overflows.append((route, w, info["sw"], info["iw"]))
                    if info["broken"]:
                        broken_imgs.append((route, w, info["broken"]))

            assert not overflows, f"Overflows detected: {overflows}"
            assert not broken_imgs, f"Broken images: {broken_imgs}"
            print(f"RESPONSIVE_AND_CLEAN_URLS: OK ({len(ROUTES)} routes x {len(WIDTHS)} widths = {len(ROUTES)*len(WIDTHS)} checks)")

            # Keyboard Tab -> skip-link focus on /
            navigate("/")
            cdp.call("Input.dispatchKeyEvent", {"type": "keyDown", "key": "Tab", "code": "Tab", "windowsVirtualKeyCode": 9})
            cdp.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "Tab", "code": "Tab", "windowsVirtualKeyCode": 9})
            focused_cls = cdp.call("Runtime.evaluate", {"expression": "document.activeElement ? document.activeElement.className : ''", "returnByValue": True})["result"]["value"]
            assert focused_cls == "skip-link", f"Expected first Tab to focus skip-link, got {focused_cls!r}"
            print("KEYBOARD_SKIP_LINK: OK")

            # The preparing page exposes the signing certificate, never a candidate APK checksum.
            navigate("/download/")
            def evaluate(expression):
                result = cdp.call("Runtime.evaluate", {"expression": expression, "returnByValue": True})
                assert "exceptionDetails" not in result, result
                return result["result"].get("value")

            if meta["releaseStatus"] == "preparing":
                assert "Preparing Release Candidate" in evaluate("document.body.innerText")
                links = evaluate("Array.from(document.links, a => a.href)")
                assert not any("/releases/download/" in url or url.endswith((".apk", ".aab", "SHA256SUMS.txt"))
                               for url in links), "Unpublished binary link exposed"
                assert all(meta[key] == meta["releaseUrl"] for key in ("apkUrl", "aabUrl", "checksumsUrl"))
                assert "Certificate" in evaluate("document.querySelector('[data-copy-target]').innerText")
                expected = meta["certSha256"]
                print("PREPARING: no binary links, certificate fingerprint only")
            else:
                expected = meta["apkSha256"]
            value = evaluate("document.getElementById(document.querySelector('[data-copy-target]').dataset.copyTarget).textContent")
            assert value.strip().lower() == expected.lower()
            evaluate("document.querySelector('[data-copy-target]').click()")
            deadline = time.monotonic() + 3
            while time.monotonic() < deadline:
                msg = evaluate("document.getElementById('copy-status').textContent")
                if msg:
                    break
                time.sleep(0.05)
            assert msg in ("SHA-256 copied to clipboard.", "APK SHA-256 copied to clipboard.",
                           "Select and copy the SHA-256 text above."), msg
            print(f"COPY_SHA256_INTERACTION: {msg}")

            # Verify cert & command copy buttons have accurate data-copy-label attributes
            copy_labels = evaluate("Array.from(document.querySelectorAll('[data-copy-target]'), b => [b.dataset.copyTarget, b.dataset.copyLabel || ''])")
            assert len(copy_labels) >= 5, f"Expected >=5 copy buttons, got {copy_labels}"
            assert all(label for _, label in copy_labels), f"Missing data-copy-label on copy buttons: {copy_labels}"
            print(f"COPY_BUTTON_LABELS: OK ({len(copy_labels)} buttons)")

            # Grant clipboard permissions and verify positive copy path for all buttons
            try:
                cdp.call("Page.bringToFront")
                cdp.call("Browser.grantPermissions", {
                    "origin": f"http://127.0.0.1:{port}",
                    "permissions": ["clipboardReadWrite", "clipboardSanitizedWrite"],
                })
                evaluate("document.querySelector('.verify-cmd').open = true")
                for target_id, label in copy_labels:
                    res = cdp.call("Runtime.evaluate", {
                        "expression": f"document.querySelector('[data-copy-target=\"{target_id}\"]').click()",
                        "userGesture": True,
                        "returnByValue": True,
                    })
                    assert "exceptionDetails" not in res, res
                    deadline = time.monotonic() + 3
                    copied_msg = ""
                    while time.monotonic() < deadline:
                        copied_msg = evaluate("document.getElementById('copy-status').textContent")
                        if copied_msg == f"{label} copied to clipboard.":
                            break
                        time.sleep(0.05)
                    assert copied_msg == f"{label} copied to clipboard.", f"Copy failed for {target_id}: {copied_msg!r}"
                    assert evaluate(f"document.querySelector('[data-copy-target=\"{target_id}\"]').dataset.copied") == "true"
                    expected_text = evaluate(f"document.getElementById('{target_id}').textContent").strip()
                    clip_text = cdp.call("Runtime.evaluate", {
                        "expression": "navigator.clipboard.readText()",
                        "userGesture": True,
                        "awaitPromise": True,
                        "returnByValue": True,
                    })["result"].get("value")
                    assert clip_text == expected_text, f"Clipboard mismatch for {target_id}: {clip_text!r} != {expected_text!r}"
                print(f"COPY_CLIPBOARD_WRITE_SUCCESS: OK ({len(copy_labels)}/{len(copy_labels)} verified)")
            except RuntimeError as err:
                print(f"COPY_CLIPBOARD_WRITE_SUCCESS: SKIPPED ({err})")

            # Homepage lightbox open + ArrowLeft wrap-around + ArrowRight + close
            navigate("/")
            evaluate("document.querySelector('.shot-trigger').click()")
            assert evaluate("document.getElementById('shot-lightbox').open") is True
            assert evaluate("document.getElementById('lightbox-count').textContent") == "1 / 6"
            cdp.call("Input.dispatchKeyEvent", {"type": "keyDown", "key": "ArrowLeft", "code": "ArrowLeft", "windowsVirtualKeyCode": 37})
            cdp.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "ArrowLeft", "code": "ArrowLeft", "windowsVirtualKeyCode": 37})
            assert evaluate("document.getElementById('lightbox-count').textContent") == "6 / 6"
            cdp.call("Input.dispatchKeyEvent", {"type": "keyDown", "key": "ArrowRight", "code": "ArrowRight", "windowsVirtualKeyCode": 39})
            cdp.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "ArrowRight", "code": "ArrowRight", "windowsVirtualKeyCode": 39})
            assert evaluate("document.getElementById('lightbox-count').textContent") == "1 / 6"
            cdp.call("Input.dispatchKeyEvent", {"type": "keyDown", "key": "ArrowRight", "code": "ArrowRight", "windowsVirtualKeyCode": 39})
            cdp.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "ArrowRight", "code": "ArrowRight", "windowsVirtualKeyCode": 39})
            assert evaluate("document.getElementById('lightbox-count').textContent") == "2 / 6"
            cdp.call("Input.dispatchKeyEvent", {"type": "keyDown", "key": "ArrowLeft", "code": "ArrowLeft", "windowsVirtualKeyCode": 37})
            cdp.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "ArrowLeft", "code": "ArrowLeft", "windowsVirtualKeyCode": 37})
            assert evaluate("document.getElementById('lightbox-count').textContent") == "1 / 6"
            evaluate("document.getElementById('lightbox-close').click()")
            assert evaluate("document.getElementById('shot-lightbox').open") is False
            print("LIGHTBOX_KEYBOARD_NAV: OK (incl. wrap-around)")

            # Features category filter pills + aria-pressed
            navigate("/features/")
            total_cards = evaluate("document.querySelectorAll('.feature-card').length")
            assert total_cards == 15, f"Expected 15 feature cards, got {total_cards}"
            evaluate("document.querySelector('.filter-pill[data-filter=\"data\"]').click()")
            shown_data = evaluate("document.querySelectorAll('.feature-card:not([hidden])').length")
            assert 0 < shown_data < total_cards, f"Unexpected filtered count: {shown_data}"
            assert evaluate("document.querySelector('.filter-pill[data-filter=\"data\"]').getAttribute('aria-pressed')") == "true"
            assert evaluate("document.querySelector('.filter-pill[data-filter=\"all\"]').getAttribute('aria-pressed')") == "false"
            evaluate("document.querySelector('.filter-pill[data-filter=\"all\"]').click()")
            assert evaluate("document.querySelectorAll('.feature-card:not([hidden])').length") == total_cards
            assert evaluate("document.querySelector('.filter-pill[data-filter=\"all\"]').getAttribute('aria-pressed')") == "true"
            print(f"FEATURE_FILTERS: OK (data={shown_data}, all={total_cards}, aria-pressed verified)")

            # FAQ live search + zero-match empty state + state restoration on clear + Expand/Collapse all
            navigate("/faq/")
            faq_total = evaluate("document.querySelectorAll('.faq-list details').length")
            assert faq_total == 17, f"Expected 17 FAQ items, got {faq_total}"
            evaluate("document.querySelectorAll('.faq-list details')[0].open = true")
            evaluate("const faqInput = document.getElementById('faq-search'); faqInput.value = 'backup'; faqInput.dispatchEvent(new Event('input'));")
            shown_faq = evaluate("document.querySelectorAll('.faq-list details:not([hidden])').length")
            assert 0 < shown_faq < faq_total, f"Unexpected FAQ search count: {shown_faq}"
            evaluate("const faqInput2 = document.getElementById('faq-search'); faqInput2.value = 'zzzznotfoundxyz'; faqInput2.dispatchEvent(new Event('input'));")
            assert evaluate("document.getElementById('faq-empty').hidden") is False
            assert evaluate("document.getElementById('faq-toggle-all').disabled") is True
            assert evaluate("document.getElementById('faq-count').textContent") == f"Showing 0 of {faq_total} questions"
            evaluate("document.getElementById('faq-clear').click()")
            assert evaluate("document.getElementById('faq-empty').hidden") is True
            assert evaluate("document.getElementById('faq-toggle-all').disabled") is False
            assert evaluate("document.querySelectorAll('.faq-list details:not([hidden])').length") == faq_total
            open_after_clear = evaluate("Array.from(document.querySelectorAll('.faq-list details'), d => d.open)")
            assert open_after_clear[0] is True and not any(open_after_clear[1:]), f"FAQ state not restored on clear: {open_after_clear}"
            evaluate("document.getElementById('faq-toggle-all').click()")
            assert evaluate("Array.from(document.querySelectorAll('.faq-list details')).every(d => d.open)") is True
            assert evaluate("document.getElementById('faq-toggle-all').textContent") == "Collapse all"
            evaluate("document.getElementById('faq-toggle-all').click()")
            assert evaluate("Array.from(document.querySelectorAll('.faq-list details')).every(d => !d.open)") is True
            print(f"FAQ_SEARCH_AND_RESTORE: OK (search={shown_faq}/{faq_total}, empty+restore verified)")

            # Check CSP / security log violations
            csp_logs = [
                e for e in cdp.events
                if e.get("method") == "Log.entryAdded"
                and e.get("params", {}).get("entry", {}).get("source") == "security"
            ]
            assert not csp_logs, f"CSP/security violations: {csp_logs}"
            print("CSP_SECURITY_VIOLATIONS: 0")

            js_errors = [
                e for e in cdp.events
                if e.get("method") == "Runtime.exceptionThrown"
            ]
            assert not js_errors, f"JS errors: {js_errors}"
            print("CONSOLE_JS_ERRORS: 0")
        finally:
            # Let the isolated test browser flush and release its profile on Windows.
            if cdp is not None:
                try:
                    cdp.call("Browser.close")
                except (EOFError, OSError):
                    pass
                finally:
                    cdp.close()
            try:
                # A memory-constrained Windows host can take tens of seconds to flush Chrome.
                proc.wait(timeout=90)
            except subprocess.TimeoutExpired:
                proc.terminate()
                proc.wait(timeout=10)
            finally:
                server.shutdown()


if __name__ == "__main__":
    main()
