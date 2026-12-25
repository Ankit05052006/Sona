#!/usr/bin/env python3
"""Checks the server proxy: tool calls pass through and the rate limit works.

Run: python test_proxy.py
"""

import os
import sys
import time

os.environ["RATE_LIMIT"] = "3"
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


# --- tools pass to the model unchanged ---

tools = [{"type": "function", "function": {"name": "set_alarm", "parameters": {}}}]
body = s.model_payload([{"role": "user", "content": "hi"}], 100, tools, "auto")
check("rate default was set", s.RATE_LIMIT, 3)
check("tools are forwarded", body.get("tools"), tools)
check("tool choice is forwarded", body.get("tool_choice"), "auto")
plain = s.model_payload([{"role": "user", "content": "hi"}], 100)
check("no tools key without tools", "tools" in plain, False)

# --- tool calls come back from the model reply ---

calls = [{"id": "1", "type": "function", "function": {"name": "set_alarm", "arguments": "{\"time\":\"6\"}"}}]
data = {"choices": [{"message": {"content": "", "tool_calls": calls}}]}
text, got_calls = s.parse_completion(data)
check("empty text", text, "")
check("tool calls parsed", got_calls, calls)
data = {"choices": [{"message": {"content": " Hello "}}]}
text, got_calls = s.parse_completion(data)
check("plain text parsed", text, "Hello")
check("no calls", got_calls, [])

# --- the per-minute rate limit ---

s.RATE_LIMIT = 3
with s.RATE_LOCK:
    s.RATE_HITS.clear()
device = "test-device-rate"
check("first request allowed", s.allow_rate(device), True)
check("second request allowed", s.allow_rate(device), True)
check("third request allowed", s.allow_rate(device), True)
check("fourth request refused", s.allow_rate(device), False)
check("another device allowed", s.allow_rate("other-device"), True)

# Old hits leave the window after one minute.
with s.RATE_LOCK:
    s.RATE_HITS[device] = [time.monotonic() - 61]
check("old hits are dropped", s.allow_rate(device), True)

# Zero means no limit.
s.RATE_LIMIT = 0
for _ in range(20):
    s.allow_rate(device)
check("zero means no limit", s.allow_rate(device), True)

print("")
print("FAILED: %d" % failures if failures else "all proxy checks passed")
sys.exit(1 if failures else 0)
