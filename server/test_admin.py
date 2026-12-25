#!/usr/bin/env python3
"""Checks the licence admin tool.

Run: python test_admin.py
"""

import os
import sys
import tempfile

folder = tempfile.mkdtemp()
licence_file = os.path.join(folder, "licenses.txt")
usage_file = os.path.join(folder, "usage.log")
with open(licence_file, "w", encoding="utf-8") as f:
    f.write("# allowed phones\n")
    f.write("id-one\n")
    f.write("old-android-222\n")

os.environ["LICENSES_FILE"] = licence_file
os.environ["USAGE_FILE"] = usage_file
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import sona_server as s  # noqa: E402
import admin  # noqa: E402

failures = 0


def check(name, got, want):
    global failures
    if got != want:
        failures += 1
        print("FAIL %s: got %r, want %r" % (name, got, want))
    else:
        print("ok   %s" % name)


def refused(name, fn):
    try:
        fn()
    except admin.AdminError as e:
        print("ok   %s (%s)" % (name, e))
        return
    global failures
    failures += 1
    print("FAIL %s: no error" % name)


def file_ids():
    return sorted(s.licences())


# add
check("add prints a line", admin.add("id-three"), "Added id-three.")
check("add writes the id", file_ids(), ["id-one", "id-three", "old-android-222"])
with open(licence_file, "r", encoding="utf-8") as f:
    check("add keeps the comment", f.readline().strip(), "# allowed phones")
refused("add refuses a duplicate", lambda: admin.add("id-one"))
refused("add refuses an empty id", lambda: admin.add("  "))
refused("add refuses an id with a space", lambda: admin.add("two words"))
check("add of '*' warns", admin.add("*").endswith("Use it only for testing."), True)
admin.remove("*")

# remove
check("remove prints a line", admin.remove("id-three"), "Removed id-three.")
check("remove deletes the id", file_ids(), ["id-one", "old-android-222"])
refused("remove refuses a missing id", lambda: admin.remove("no-such-id"))

# move
check("move prints a line", admin.move("old-android-222", "new-id-333"),
      "Moved old-android-222 to new-id-333.")
check("move replaces the id", file_ids(), ["id-one", "new-id-333"])
check("moved phone is still allowed", s.allowed("new-id-333"), True)
check("old id no longer matches", s.allowed("random", "old-android-222"), False)
refused("move refuses a missing old id", lambda: admin.move("no-such-id", "other"))
refused("move refuses an id already in the file", lambda: admin.move("new-id-333", "id-one"))
refused("move refuses the same id", lambda: admin.move("id-one", "id-one"))

# today
if os.path.exists(usage_file):
    os.remove(usage_file)
check("no log means zero answers", admin.usage_today(), {})
day = s.today()
with open(usage_file, "w", encoding="utf-8") as f:
    f.write("%sT10:00:00Z\tid-one\tok\tok\n" % day)
    f.write("%sT10:01:00Z\tid-one\tok\tok\n" % day)
    f.write("%sT10:02:00Z\tid-one\tfail\tover daily cap\n" % day)
    f.write("%sT10:03:00Z\tgone-id\tok\tok\n" % day)
    f.write("2000-01-01T10:00:00Z\tid-one\tok\tok\n")
check("counts only today and only ok", admin.usage_today(), {"id-one": 2, "gone-id": 1})
report = admin.report_today()
check("report shows a known licence", "id-one" in report and " 2" in report, True)
check("report shows a licence with zero", "new-id-333" in report, True)
check("report marks an unknown id", "gone-id" in report and "not in licenses.txt" in report, True)
check("report shows the total", report.splitlines()[-1], "Total: 3")

# command line exit codes
check("add from the command line", admin.main(["admin.py", "add", "id-four"]), 0)
check("bad command gives code 2", admin.main(["admin.py", "nope"]), 2)
check("missing id gives code 1", admin.main(["admin.py", "remove", "no-such-id"]), 1)

print("")
print("FAILED: %d" % failures if failures else "all admin checks passed")
sys.exit(1 if failures else 0)
