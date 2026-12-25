#!/usr/bin/env python3
"""Add, remove or move a licence, and show answers used today.

Uses the same LICENSES_FILE and USAGE_FILE variables as sona_server.py.
Without them, it works on licenses.txt and usage.log next to this script.

    python admin.py add <licence-id>
    python admin.py remove <licence-id>
    python admin.py move <old-id> <new-id>
    python admin.py today
"""

import os
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import sona_server as s  # noqa: E402

USAGE = """Usage:
  python admin.py add <licence-id>
  python admin.py remove <licence-id>
  python admin.py move <old-id> <new-id>
  python admin.py today"""


class AdminError(Exception):
    pass


def _clean(licence_id):
    value = licence_id.strip()
    if not value or any(ch.isspace() for ch in value):
        raise AdminError("The licence id is empty or has spaces.")
    return value


def save(ids):
    """Write the file. Comment lines stay; ids are one per line, sorted."""
    comments = []
    if os.path.exists(s.LICENSES):
        with open(s.LICENSES, "r", encoding="utf-8") as f:
            comments = [line.rstrip("\n") for line in f if line.startswith("#")]
    folder = os.path.dirname(os.path.abspath(s.LICENSES))
    fd, tmp = tempfile.mkstemp(dir=folder, prefix="licenses.")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            for line in comments:
                f.write(line + "\n")
            for licence_id in sorted(ids):
                f.write(licence_id + "\n")
        os.replace(tmp, s.LICENSES)
    except Exception:
        if os.path.exists(tmp):
            os.remove(tmp)
        raise


def add(new_id):
    new_id = _clean(new_id)
    known = s.licences()
    if new_id in known:
        raise AdminError("%s is already in licenses.txt." % new_id)
    known.add(new_id)
    save(known)
    note = " It allows every phone. Use it only for testing." if new_id == "*" else ""
    return "Added %s.%s" % (new_id, note)


def remove(old_id):
    old_id = old_id.strip()
    known = s.licences()
    if old_id not in known:
        raise AdminError("%s is not in licenses.txt." % old_id)
    known.discard(old_id)
    save(known)
    return "Removed %s." % old_id


def move(old_id, new_id):
    old_id = old_id.strip()
    new_id = _clean(new_id)
    if old_id == new_id:
        raise AdminError("The old and the new id are the same.")
    known = s.licences()
    if old_id not in known:
        raise AdminError("%s is not in licenses.txt." % old_id)
    if new_id in known:
        raise AdminError("%s is already in licenses.txt. Remove it first." % new_id)
    known.discard(old_id)
    known.add(new_id)
    save(known)
    return "Moved %s to %s." % (old_id, new_id)


def usage_today():
    """device -> answers that worked today (UTC), from usage.log."""
    counts = {}
    if not os.path.exists(s.USAGE):
        return counts
    day = s.today()
    with open(s.USAGE, "r", encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 4 and parts[2] == "ok" and parts[0][:10] == day:
                counts[parts[1]] = counts.get(parts[1], 0) + 1
    return counts


def report_today():
    counts = usage_today()
    known = s.licences()
    rows = []
    for device in (known - {"*"}) | set(counts):
        note = "" if device in known else "  (not in licenses.txt)"
        rows.append((device, counts.get(device, 0), note))
    rows.sort(key=lambda row: (-row[1], row[0]))
    lines = ["Answers today (%s UTC):" % s.today()]
    if not rows:
        lines.append("  no licences yet")
    for device, used, note in rows:
        lines.append("  %-44s %4d%s" % (device, used, note))
    lines.append("Total: %d" % sum(counts.values()))
    return "\n".join(lines)


def main(argv):
    if len(argv) < 2:
        print(USAGE)
        return 2
    cmd, args = argv[1], argv[2:]
    try:
        if cmd == "add" and len(args) == 1:
            print(add(args[0]))
        elif cmd == "remove" and len(args) == 1:
            print(remove(args[0]))
        elif cmd == "move" and len(args) == 2:
            print(move(args[0], args[1]))
        elif cmd == "today" and not args:
            print(report_today())
        else:
            print(USAGE)
            return 2
    except AdminError as e:
        print("Error: %s" % e)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
