"""Every muscle: trained on 2+ days, with 6+ weekly sets (4+ for small ones). Main muscle = 1 set, helping = half."""
import json, pathlib, collections, re
p = json.loads((pathlib.Path(__file__).parent / "plan.json").read_text())
trained, used, moves = set(), set(), p["mobility"] | p["stretches"]
for second in (False, True): # every day has two versions that take turns; both must pass
    turn = lambda day, n: p["second"].get(day, {}).get(n, n) if second else n
    week = {d: {turn(d, n): k for n, k in t.items()} for d, t in p["week"].items()}
    flex = {d: {k: [turn(d, n) for n in v] for k, v in t.items()} for d, t in p["flex_week"].items()}
    assert all(len(week[d]) == len(t) for d, t in p["week"].items())
    print("\n== second version" if second else "== first version")
    sets, days = collections.Counter(), collections.defaultdict(set)
    for day, todo in week.items():
        print(f"{day}: {sum(todo.values())} sets")
        for name, n in todo.items():
            x = p["exercises"][name]
            for share, muscles in ((1, x["main"]), (.5, x["helps"])):
                for m in muscles:
                    sets[m] += n * share
                    days[m].add(day)
    bad = []
    for m in sorted({m for x in p["exercises"].values() for m in x["main"] + x["helps"]} | set(p["small"])):
        ok = len(days[m]) >= 2 and sets[m] >= (4 if m in p["small"] else 6)
        bad += [] if ok else [m]
        print(f"{'ok ' if ok else 'LOW'} {m:16} {sets[m]:5} sets, {len(days[m])} days")
    trained |= {n for t in week.values() for n in t}
    assert not bad, bad

    # Stretching and mobility: every area on 2+ days, every drill used
    area_days = collections.defaultdict(set)
    for day, parts in flex.items():
        for name in (n for part in parts.values() for n in part):
            used.add(name)
            for a in moves[name]["areas"]:
                area_days[a].add(day)
    for a in sorted({a for x in moves.values() for a in x["areas"]}):
        print(f"{'ok ' if len(area_days[a]) >= 2 else 'LOW'} {a:16} {len(area_days[a])} days")
    low = [a for a, d in area_days.items() if len(d) < 2]
    assert not low, low

    # Skills: handstand on 4 days, the other upper-body skills on 2+; one heavy lift a day, never a repeat
    for skill, least in {"Handstand ladder": 4, "L-sit ladder": 2, "Tuck front lever press": 2, "Plank lean": 2}.items():
        n = sum(skill in todo for todo in week.values())
        print(f"{skill}: {n} days")
        assert n >= least, skill
    assert set(p["heavy"]) == set(week) and len(set(p["heavy"].values())) == len(week)
    assert all(week[d][x] == 4 for d, x in p["heavy"].items())

    # Shoulders and wrists need a break: nobody trains front shoulders all six days or past 28 sets (26 until pike push-ups joined the week, agreed on 31 December 2026)
    print("front shoulders:", sets["front shoulders"], "sets,", len(days["front shoulders"]), "days")
    assert len(days["front shoulders"]) < 6 and sets["front shoulders"] <= 28
assert trained == set(p["exercises"]) and used == set(moves), (set(p["exercises"]) - trained, set(moves) - used)
assert all(n in p["week"][d] or any(n in v for v in p["flex_week"][d].values()) for d, t in p["second"].items() for n in t)

# Skill paths: every helper and clip exists, targets are filled in, the skill is practised in the week
skills = json.load(open(pathlib.Path(__file__).with_name("skills.json")))
clips = pathlib.Path(__file__).with_name("preview") / "clips"
slug = lambda n: re.sub("[^a-z0-9]+", "-", n.lower())
known = {**p["exercises"], **p["mobility"], **p["stretches"]}
for name, k in skills.items():
    assert any(k["plan"] in todo for todo in p["week"].values()), name
    assert set(k["helpers"]) <= set(known), (name, set(k["helpers"]) - set(known))
    assert all(s["do"] and s["next"] and s["from"] in ("coach", "wiki", "mine") for s in k["steps"]), name
gone = [n for n in [*known, *(s["clip"] for k in skills.values() for s in k["steps"])] if not (clips / f"{slug(n)}.webp").exists()]
assert not gone, gone
print(len(skills), "skill paths,", sum(len(k["steps"]) for k in skills.values()), "steps, every clip present")
