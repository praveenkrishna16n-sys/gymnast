"""Turns tools/form.txt into the app's form.json, adds the video makers to skills.json for the app, and checks both: python3 tools/make-form.py"""
import json, pathlib, re
here = pathlib.Path(__file__).resolve().parent.parent
plan = json.loads((here / "plan.json").read_text())
need = {**plan["exercises"], **plan["mobility"], **plan["stretches"]}
credit = json.loads((here / "tools/credits.json").read_text())
out, last = {}, None
for line in (here / "tools/form.txt").read_text().splitlines():
    if not line or line[0] == "#":
        continue
    if line[0] == ">":
        out[last]["ladder"] = [dict(zip(("name", "next", "v"), re.fullmatch(r"(.+?) \((.+)\) (\S+)", s.strip()).groups())) for s in line[1:].split(" ; ")]
        continue
    last, why, steps, wrong, meta, swap = [x.strip() for x in line.split(" | ")]
    load, unit, side, span = meta.split()
    lo, hi = map(int, span.split("-"))
    assert load in ("bar", "db", "stack", "none") and unit in ("reps", "secs") and side in ("both", "each") and lo <= hi, last
    steps, wrong = steps.split(" ; "), [w.split(": ", 1) for w in wrong.split(" ; ")]
    assert last not in out and 3 <= len(steps) <= 4 and all(len(w) == 2 for w in wrong), last
    out[last] = {"why": why, "steps": steps, "wrong": wrong, "load": load, "unit": unit, "each": side == "each", "lo": lo, "hi": hi}
    if swap != "-":
        out[last]["swap"] = swap
assert set(out) == set(need), set(out) ^ set(need)
for n, f in out.items():
    assert f.get("swap", "Lunge") in need and f.get("swap") != n, n
    v = need[n]["v"].split("@")[0]
    f["by"] = "Goulart, wger.de (CC BY-SA 4.0)" if v.startswith("wger") else credit[v]
skills = json.loads((here / "skills.json").read_text())
steps = [s for x in (*out.values(), *skills.values()) for s in (x["ladder"] if "ladder" in x else x["steps"] if "needs" in x else [])]
for s in steps:
    assert re.fullmatch(r"[\w-]{11}(@\d+-\d+)?", s["v"]), s
    s["by"] = credit[s["v"][:11]]
(here / "app/src/main/assets/skills.json").write_text(json.dumps(skills, ensure_ascii=False))
(here / "app/src/main/assets/form.json").write_text(json.dumps(out, ensure_ascii=False))
print(len(out), "form pages,", sum("ladder" in f for f in out.values()), "ladders,", len(steps), "steps, each with a video")
