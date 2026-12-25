#!/usr/bin/env python3
"""Checks the licence rules, including the old Android device id.

Run: python test_licence.py
"""

import os
import sys
import tempfile

folder = tempfile.mkdtemp()
licence_file = os.path.join(folder, "licenses.txt")
with open(licence_file, "w", encoding="utf-8") as f:
    f.write("# allowed phones\n")
    f.write("new-id-111\n")
    f.write("old-android-222\n")

os.environ["LICENSES_FILE"] = licence_file
os.environ["USAGE_FILE"] = os.path.join(folder, "usage.log")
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


check("reads the file", sorted(s.licences()), ["new-id-111", "old-android-222"])

# the new random licence id
check("new id is licensed", s.match("new-id-111"), "id")
check("new id is allowed", s.allowed("new-id-111"), True)

# a phone that paid before the random id existed: only the old Android id matches
check("old id alone is licensed", s.match("random-333", "old-android-222"), "old id")
check("old id alone is allowed", s.allowed("random-333", "old-android-222"), True)

# an unknown phone stays out
check("unknown phone refused", s.match("random-333", "old-android-999"), None)
check("unknown phone not allowed", s.allowed("random-333", "old-android-999"), False)
check("empty ids refused", s.allowed("", ""), False)

# the standard id wins over the old one
check("new id comes first", s.match("new-id-111", "old-android-222"), "id")

# '*' allows every phone
with open(licence_file, "a", encoding="utf-8") as f:
    f.write("*\n")
check("star allows all", s.match("anything", ""), "all")
check("star allows an unknown phone", s.allowed("anything", "nothing"), True)

print("")
print("FAILED: %d" % failures if failures else "all licence checks passed")
sys.exit(1 if failures else 0)
