"""Draws the looping clips in Blender's light version (bpy, no windows), 720 x 720 with a see-through background:
  tools/blender/bin/python tools/render.py <full-body-male-mobile.glb> <clips folder> <ends folder> [name part] [i/n] [--ends]
make-poses.mjs works out the pictures, this draws them. Set up once: python3.13 -m venv tools/blender, then
tools/blender/bin/pip install --no-deps bpy==5.3.1 && tools/blender/bin/pip install numpy. Also needs cwebp and webpmux."""
import json, math, pathlib, re, shutil, subprocess, sys, tempfile, time
from concurrent.futures import ThreadPoolExecutor
import bpy, numpy as np
from mathutils import Matrix, Vector

args = [a for a in sys.argv[1:] if a != "--ends"]
glb, clips, ends = args[0], *map(pathlib.Path, args[1:3])
part = next((a for a in args[3:] if re.fullmatch(r"\d+/\d+", a)), "1/1"); only = next((a for a in args[3:] if a != part), "")
here, SIZE = pathlib.Path(__file__).parent, 720
# colours in sRGB, then how rough and how metallic
LOOK = {"body": ("BFC4D2", .5, 0), "bone": ("E9E6DD", .55, 0), "skin": ("E2E2E6", .5, 0), "main": ("1F55E0", .38, 0), "helps": ("7FA6F5", .42, 0),
        "metal": ("8A8F9C", .3, .7), "plate": ("3C4250", .45, .2), "pad": ("4A5468", .6, 0), "floor": ("A9AFC0", .8, 0), "rope": ("A07F45", .8, 0)}
yup = lambda v: np.stack([v[..., 0], -v[..., 2], v[..., 1]], -1)  # the poses have Y up, Blender has Z up

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene; r = scene.render
r.engine = "BLENDER_EEVEE"; r.resolution_x = r.resolution_y = SIZE; r.film_transparent = True
r.image_settings.file_format = "PNG"; r.image_settings.color_mode = "RGBA"; r.image_settings.compression = 15
scene.view_settings.view_transform = "Standard"; scene.eevee.taa_render_samples = 16
scene.eevee.use_raytracing = True; scene.eevee.fast_gi_method = "AMBIENT_OCCLUSION_ONLY"; scene.eevee.fast_gi_distance = .2
world = scene.world = bpy.data.worlds.new("w"); world.use_nodes = True
world.node_tree.nodes["Background"].inputs[0].default_value = (.86, .9, 1, 1); world.node_tree.nodes["Background"].inputs[1].default_value = .38
cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam")); scene.collection.objects.link(cam); scene.camera = cam
cam.data.type = "ORTHO"; cam.data.clip_end = 30
def light(name, strength, x, y, z, soft):  # lights hang on the camera, so every side is lit the same; x right, y up, z toward the viewer
    o = bpy.data.objects.new(name, bpy.data.lights.new(name, "SUN")); o.data.energy = strength; o.data.angle = soft
    scene.collection.objects.link(o); return o, np.array([x, y, z], float) / np.linalg.norm([x, y, z])
LIGHTS = [light("key", 2.1, -.5, .8, .75, .25), light("fill", .35, .9, .1, .7, .8), light("rim", 1.6, .5, .7, -.8, .3)]
def linear(h): return [(c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4) for c in (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))] + [1]
MATERIALS = {}
for kind, (colour, rough, metallic) in LOOK.items():
    m = MATERIALS[kind] = bpy.data.materials.new(kind); m.use_nodes = True; b = m.node_tree.nodes["Principled BSDF"].inputs
    b["Base Color"].default_value = linear(colour); b["Roughness"].default_value = rough; b["Metallic"].default_value = metallic

def aim(c):
    d, rt, u, at = (yup(np.array(c[k])) for k in "d r u at".split())
    cam.matrix_world = Matrix([[rt[i], u[i], d[i], at[i] + d[i] * 8] for i in range(3)] + [[0, 0, 0, 1]])
    for o, v in LIGHTS: o.rotation_euler = (Matrix((rt, u, d)).transposed() @ Vector(v)).to_track_quat("Z", "Y").to_euler()
    return d

def clip(slug, tmp):
    print(subprocess.run(["node", here / "make-poses.mjs", glb, tmp, slug], check=True, capture_output=True, text=True).stdout, end="")
    c = json.loads((tmp / "clip.json").read_text()); read = lambda n, t: np.fromfile(tmp / n, t)
    tris, lift = read("tris", np.uint32).astype(np.int32), read("lift", np.float32)
    poses = [yup(read(f"pose{i}", np.float32).reshape(-1, 3)) for i in range(max(c["shown"] + [c["end"]]) + 1)]
    mesh = bpy.data.meshes.new(slug); n = len(tris) // 3
    mesh.vertices.add(len(lift)); mesh.loops.add(n * 3); mesh.polygons.add(n)
    mesh.loops.foreach_set("vertex_index", tris); mesh.polygons.foreach_set("loop_start", np.arange(0, n * 3, 3, dtype=np.int32))
    mesh.vertices.foreach_set("co", poses[0].ravel()); mesh.polygons.foreach_set("material_index", read("kinds", np.uint32).astype(np.int32))
    for k in c["kinds"]: mesh.materials.append(MATERIALS[k])
    mesh.update(calc_edges=True); mesh.shade_smooth()
    o = bpy.data.objects.new(slug, mesh); scene.collection.objects.link(o); cam.data.ortho_scale = c["span"]
    def shot(pose, camera, file):
        d = aim(camera); mesh.vertices.foreach_set("co", (poses[pose] + d.astype(np.float32) * lift[:, None]).ravel()); mesh.update()
        r.filepath = str(file); bpy.ops.render.render(write_still=True)
    shot(c["end"], c["camera"][-1], tmp / "end.png")
    subprocess.run(["cwebp", "-quiet", "-q", "82", tmp / "end.png", "-o", ends / f"{slug}.webp"], check=True)
    if "--ends" not in sys.argv:
        files = []
        for i, pose in enumerate(c["shown"]): files.append(tmp / f"{i:03}.png"); shot(pose, c["camera"][i], files[-1])
        # picture by picture, because img2webp cannot shrink the see-through part, which is half of the file
        def pack(f): subprocess.run(["cwebp", "-quiet", "-q", "45", "-alpha_q", "10", "-m", "6", f, "-o", f.with_suffix(".webp")], check=True); return ["-frame", f.with_suffix(".webp"), f"+{c['tick']}+0+0+0-b"]
        with ThreadPoolExecutor(4) as pool: frames = sum(pool.map(pack, files), [])
        subprocess.run(["webpmux", *frames, "-loop", "0", "-o", clips / f"{slug}.webp"], check=True, capture_output=True)
    bpy.data.objects.remove(o); bpy.data.meshes.remove(mesh)

clips.mkdir(parents=True, exist_ok=True); ends.mkdir(parents=True, exist_ok=True)
names = subprocess.run(["node", here / "make-poses.mjs", glb, "-"], check=True, capture_output=True, text=True).stdout.split()
i, n = map(int, part.split("/"))
for slug in [s for s in names if re.search(only, s)][i - 1::n]:
    t = time.time(); tmp = pathlib.Path(tempfile.mkdtemp())
    try: clip(slug, tmp)
    finally: shutil.rmtree(tmp)
    print(f"{slug} {time.time() - t:.0f} s", flush=True)
