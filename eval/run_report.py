import json, collections, pathlib

p = pathlib.Path(__file__).with_name("questions.jsonl")
rows = [json.loads(l) for l in p.read_text(encoding="utf-8").splitlines() if l.strip()]
print("total:", len(rows))
print("by lang:", dict(collections.Counter(r["lang"] for r in rows)))
print("by type:", dict(collections.Counter(r["type"] for r in rows)))
# Device-free check: questions Sona answers locally (see PhraseMatcher/MathEval/Converter tests)
local_markers = ["+", "plus", "open camera", "what time", "tell me a joke", "set an alarm"]
local = sum(1 for r in rows if any(m in r["question"].lower() for m in local_markers))
print("locally answerable (rough marker):", local)
print("needs model or network:", len(rows) - local)
