#!/usr/bin/env python3
"""Checks the minimum app version rule.

Run: python test_version.py
"""

import json
import os
import sys
import tempfile
import threading
import urllib.error
import urllib.request

folder = tempfile.mkdtemp()
licence_file = os.path.join(folder, "licenses.txt")
with open(licence_file, "w", encoding="utf-8") as f:
    f.write("phone-1\n")

os.environ["LICENSES_FILE"] = licence_file
os.environ["USAGE_FILE"] = os.path.join(folder, "usage.log")
os.environ.pop("ARK_API_KEY", None)
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import sona_server as s  # noqa: E402

failures = 0


def check(name, got, want):
    global failures
    if got != want:
        failures += 1
        print("FAIL %s: got %r, want %r" % (name, got, want))
    else:
        print("ok   %s" % name)


check("no minimum by default", s.MIN_VERSION, 0)
check("every version allowed by default", s.too_old(1), False)
check("reads version number", s.app_version({"version": 3}), 3)
check("missing version is 0", s.app_version({}), 0)
check("bad version is 0", s.app_version({"version": "x"}), 0)

s.MIN_VERSION = 2
check("version 1 is too old", s.too_old(1), True)
check("version 2 is fine", s.too_old(2), False)
check("no version is too old", s.too_old(0), True)

# over HTTP
srv = s.ThreadingHTTPServer(("127.0.0.1", 0), s.Handler)
port = srv.server_address[1]
threading.Thread(target=srv.serve_forever, daemon=True).start()


def ask(body):
    req = urllib.request.Request(
        "http://127.0.0.1:%d/v1/chat" % port,
        data=json.dumps(body).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=5) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode("utf-8"))


msgs = [{"role": "user", "content": "hello"}]

code, body = ask({"license": "phone-1", "version": 1, "messages": msgs})
check("old app gets 426", code, 426)
check("old app is told to update", body.get("error"), "Please update Sona.")
check("old app sees the lowest version", body.get("min_version"), 2)

code, body = ask({"license": "phone-1", "messages": msgs})
check("app without a version gets 426", code, 426)

code, body = ask({"license": "phone-1", "version": 2, "messages": msgs})
check("current app passes the version gate", code, 500)  # this test has no model key

srv.shutdown()

print("")
print("FAILED: %d" % failures if failures else "all version checks passed")
sys.exit(1 if failures else 0)
