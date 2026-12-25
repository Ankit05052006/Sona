#!/usr/bin/env python3
"""Checks the daily cap, including many requests at the same time.

Run: python test_cap.py
"""

import os
import sys
import threading

os.environ["DAILY_CAP"] = "10"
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


device = "test-device-cap"

# --- a device uses its slots one by one ---

with s.LOCK:
    s.COUNTS.clear()

check("cap is 10", s.DAILY_CAP, 10)
check("nobody used it yet", s.used_today(device), 0)
check("not over cap", s.over_cap(device), False)

check("first slot", s.reserve(device), True)
check("one use", s.used_today(device), 1)

for _ in range(9):
    s.reserve(device)
check("ten uses", s.used_today(device), 10)
check("now over cap", s.over_cap(device), True)
check("refused at the cap", s.reserve(device), False)

# --- a failed model call gives the slot back ---

s.release(device)
check("release frees a slot", s.used_today(device), 9)
check("can reserve again", s.reserve(device), True)
check("back at ten", s.used_today(device), 10)

# --- other devices are not affected ---

check("other device is free", s.used_today("another-device"), 0)
check("other device can ask", s.reserve("another-device"), True)

# --- many requests at the same time must not pass the cap ---

with s.LOCK:
    s.COUNTS.clear()

results = []
start = threading.Barrier(50)


def worker():
    start.wait()
    results.append(s.reserve("thread-device"))


threads = [threading.Thread(target=worker) for _ in range(50)]
for t in threads:
    t.start()
for t in threads:
    t.join()

check("50 threads, 10 allowed", results.count(True), 10)
check("50 threads, 40 refused", results.count(False), 40)
check("count matches the cap", s.used_today("thread-device"), 10)
check("one more is refused", s.reserve("thread-device"), False)

# --- zero means no limit ---

s.DAILY_CAP = 0
with s.LOCK:
    s.COUNTS.clear()
for _ in range(20):
    s.reserve(device)
check("zero means no limit", s.over_cap(device), False)
check("still counts", s.used_today(device), 20)

print("")
print("FAILED: %d" % failures if failures else "all cap checks passed")
sys.exit(1 if failures else 0)
