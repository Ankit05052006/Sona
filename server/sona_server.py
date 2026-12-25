#!/usr/bin/env python3
"""Sona licence server.

Holds the model key, checks a per-device licence and forwards chat requests.
Uses only the Python standard library.

Run:
    set ARK_API_KEY=your-key      (Windows)
    export ARK_API_KEY=your-key   (Linux, Mac)
    python sona_server.py

Test:
    curl http://127.0.0.1:8080/health
    curl -X POST http://127.0.0.1:8080/v1/chat -H "Content-Type: application/json" \
         -d "{\"license\":\"test-device\",\"messages\":[{\"role\":\"user\",\"content\":\"hello\"}]}"
"""

import json
import os
import sys
import threading
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

def _port():
    raw = os.environ.get("PORT", "").strip()
    return int(raw) if raw.isdigit() and int(raw) > 0 else 8080


def _daily_cap():
    """Answers per device per day. 0 means no limit."""
    raw = os.environ.get("DAILY_CAP", "").strip()
    return int(raw) if raw.isdigit() else 300


def _min_version():
    """Lowest app version code that may use the server. 0 means every version."""
    raw = os.environ.get("MIN_VERSION", "").strip()
    return int(raw) if raw.isdigit() else 0


def _rate_limit():
    """Requests per minute per licence. 0 means no limit."""
    raw = os.environ.get("RATE_LIMIT", "").strip()
    return int(raw) if raw.isdigit() else 30


PORT = _port()
DAILY_CAP = _daily_cap()
MIN_VERSION = _min_version()
RATE_LIMIT = _rate_limit()
API_KEY = os.environ.get("ARK_API_KEY", "").strip()
MODEL = os.environ.get("ARK_MODEL", "dola-seed-2-1-turbo-260628")
UPSTREAM = "https://ark.ap-southeast.bytepluses.com/api/v3/chat/completions"
HERE = os.path.dirname(os.path.abspath(__file__))


def _file(variable, default):
    """A file next to this script, or a full path from the environment."""
    raw = os.environ.get(variable, "").strip()
    return raw if raw else os.path.join(HERE, default)


LICENSES = _file("LICENSES_FILE", "licenses.txt")
USAGE = _file("USAGE_FILE", "usage.log")

# (device, day) -> answers today. Loaded from usage.log so a restart does not reset it.
# Several requests run at the same time, so every change goes through this lock.
COUNTS = {}
LOCK = threading.Lock()

# device -> request times in the last minute. One lock for the sliding window.
RATE_HITS = {}
RATE_LOCK = threading.Lock()


def licences():
    """One licence id per line. A line with '*' means every device is allowed."""
    if not os.path.exists(LICENSES):
        return set()
    with open(LICENSES, "r", encoding="utf-8") as f:
        return {line.strip() for line in f if line.strip() and not line.startswith("#")}


def match(device, old_id=""):
    """How a request is licensed: 'all', 'id', 'old id', or None.

    'old id' is the Android device id that older app versions sent. A phone that
    paid before this version keeps working until its new id is added to the file.
    """
    known = licences()
    if "*" in known:
        return "all"
    if device in known:
        return "id"
    if old_id and old_id in known:
        return "old id"
    return None


def allowed(device, old_id=""):
    return match(device, old_id) is not None


def app_version(data):
    """The app version code from a request. Old apps send none, so 0."""
    try:
        return int(data.get("version", 0))
    except (TypeError, ValueError):
        return 0


def too_old(version):
    return MIN_VERSION > 0 and version < MIN_VERSION


def today():
    return datetime.now(timezone.utc).strftime("%Y-%m-%d")


def load_counts():
    """Count only the answers that worked, from today and older days in the log."""
    if not os.path.exists(USAGE):
        return
    with open(USAGE, "r", encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 4 and parts[2] == "ok":
                key = (parts[1], parts[0][:10])
                with LOCK:
                    COUNTS[key] = COUNTS.get(key, 0) + 1


def used_today(device):
    with LOCK:
        return COUNTS.get((device, today()), 0)


def over_cap(device):
    if DAILY_CAP <= 0:
        return False
    return used_today(device) >= DAILY_CAP


def reserve(device):
    """Takes one answer slot before the model call. False when the cap is reached.

    The check and the count happen together under the lock, so 20 requests that
    arrive at the same moment cannot push a device past its cap.
    """
    with LOCK:
        key = (device, today())
        used = COUNTS.get(key, 0)
        if DAILY_CAP > 0 and used >= DAILY_CAP:
            return False
        COUNTS[key] = used + 1
        return True


def release(device):
    """Gives the slot back when the model call fails."""
    with LOCK:
        key = (device, today())
        if COUNTS.get(key, 0) > 0:
            COUNTS[key] -= 1


def allow_rate(device):
    """One-minute limit per licence. False when the device must wait."""
    if RATE_LIMIT <= 0:
        return True
    now = time.monotonic()
    with RATE_LOCK:
        recent = [t for t in RATE_HITS.get(device, []) if now - t < 60]
        if len(recent) >= RATE_LIMIT:
            RATE_HITS[device] = recent
            return False
        recent.append(now)
        RATE_HITS[device] = recent
        return True


def log_use(device, ok, note):
    line = "%s\t%s\t%s\t%s\n" % (
        datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        device,
        "ok" if ok else "fail",
        note,
    )
    with open(USAGE, "a", encoding="utf-8") as f:
        f.write(line)


def model_payload(messages, max_tokens, tools=None, tool_choice=None):
    """The body sent to the model. Tool calls pass through unchanged."""
    payload = {
        "model": MODEL,
        "messages": messages,
        "max_tokens": max_tokens,
        "temperature": 0.6,
    }
    if tools:
        payload["tools"] = tools
    if tool_choice:
        payload["tool_choice"] = tool_choice
    return payload


def parse_completion(data):
    """Returns (text, tool_calls) from a model reply."""
    message = data["choices"][0]["message"]
    text = (message.get("content") or "").strip()
    calls = message.get("tool_calls") or []
    return text, calls


def call_model(messages, max_tokens, tools=None, tool_choice=None):
    body = json.dumps(model_payload(messages, max_tokens, tools, tool_choice)).encode("utf-8")
    req = urllib.request.Request(
        UPSTREAM,
        data=body,
        headers={
            "Content-Type": "application/json",
            "Authorization": "Bearer " + API_KEY,
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=40) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    return parse_completion(data)


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, payload):
        raw = json.dumps(payload).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.path.startswith("/health"):
            self._send(200, {"ok": True, "key": bool(API_KEY), "model": MODEL, "daily_cap": DAILY_CAP, "min_version": MIN_VERSION, "rate_limit": RATE_LIMIT})
        else:
            self._send(404, {"error": "not found"})

    def do_POST(self):
        if not self.path.startswith("/v1/chat"):
            self._send(404, {"error": "not found"})
            return
        length = int(self.headers.get("Content-Length", "0"))
        try:
            data = json.loads(self.rfile.read(length).decode("utf-8"))
        except Exception:
            self._send(400, {"error": "bad json"})
            return

        device = str(data.get("license", "")).strip()
        old_id = str(data.get("legacy", "")).strip()
        if too_old(app_version(data)):
            log_use(device or "unknown", False, "old version")
            self._send(426, {"error": "Please update Sona.", "min_version": MIN_VERSION})
            return
        if not device:
            self._send(403, {"error": "No licence. Update the app."})
            return
        how = match(device, old_id)
        if how is None:
            log_use(device, False, "not licensed")
            self._send(403, {
                "error": "This phone is not licensed. Send this licence id to support.",
                "licence_id": device,
            })
            return
        if how == "old id":
            print("Licensed by the old id %s. Add this line to licenses.txt: %s" % (old_id, device))
        if not API_KEY:
            log_use(device, False, "server has no key")
            self._send(500, {"error": "The server has no model key yet."})
            return
        if not allow_rate(device):
            log_use(device, False, "rate limit")
            self._send(429, {"error": "Too many requests. Wait a minute and try again."})
            return

        messages = data.get("messages") or []
        if not messages:
            self._send(400, {"error": "no messages"})
            return
        if not reserve(device):
            log_use(device, False, "over daily cap")
            self._send(429, {"error": "Daily limit of %d answers reached. Try again tomorrow." % DAILY_CAP})
            return

        max_tokens = int(data.get("max_tokens", 220))
        tools = data.get("tools")
        tool_choice = data.get("tool_choice")
        try:
            reply, calls = call_model(messages, max_tokens, tools, tool_choice)
        except urllib.error.HTTPError as e:
            release(device)
            log_use(device, False, "model " + str(e.code))
            self._send(502, {"error": "The model said error %s." % e.code})
            return
        except Exception:
            release(device)
            log_use(device, False, "network")
            self._send(502, {"error": "The server could not reach the model."})
            return

        log_use(device, True, "ok" if how != "old id" else "ok by old id")
        out = {
            "reply": reply,
            "licence_id": device,
            "used_today": used_today(device),
            "daily_cap": DAILY_CAP,
        }
        if calls:
            out["tool_calls"] = calls
        self._send(200, out)

    def log_message(self, fmt, *args):
        sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))


if __name__ == "__main__":
    load_counts()
    if DAILY_CAP > 0:
        print("Daily cap: %d answers per device" % DAILY_CAP)
    else:
        print("Daily cap: none")
    if MIN_VERSION > 0:
        print("Lowest app version: %d" % MIN_VERSION)
    if not API_KEY:
        print("WARNING: ARK_API_KEY is not set. /v1/chat will answer with an error.")
    if not os.path.exists(LICENSES):
        print("WARNING: no licences.txt. Every device is refused until you add one.")
    print("Sona server on http://0.0.0.0:%d" % PORT)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
