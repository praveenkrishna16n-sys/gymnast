"""Writes preview/skills.js, then one self-contained page: python3 -I tools/pack-preview.py <out.html>"""
import base64, json, pathlib, re, sys
here = pathlib.Path(__file__).resolve().parent.parent
skills = json.loads((here / "skills.json").read_text())
(here / "preview/skills.js").write_text("const SKILLS=" + json.dumps(skills) + ";\n")
page = (here / "preview/index.html").read_text()
for f in ("body.js", "skills.js"):
    page = page.replace(f'<script src="{f}"></script>', "<script>" + (here / "preview" / f).read_text() + "</script>")
slug = lambda n: re.sub("[^a-z0-9]+", "-", n.lower())
used = {s["clip"] for k in skills.values() for s in k["steps"]} | set(re.findall(r"clip\('([^']+)'", page)) | set(re.findall(r"'([^']+)'", re.search(r'class="grid">\$\{\[(.*?)\]', page)[1]))
data = {slug(n): "data:image/webp;base64," + base64.b64encode((here / f"preview/clips/{slug(n)}.webp").read_bytes()).decode() for n in sorted(used)}
page = page.replace("const clip=", "const CLIPS=" + json.dumps(data) + ";\nconst clip=", 1).replace('src="clips/${slug(n)}.webp"', 'src="${CLIPS[slug(n)]}"')
pathlib.Path(sys.argv[1]).write_text(page)
print(len(used), "clips,", len(page) // 1024, "KB")
