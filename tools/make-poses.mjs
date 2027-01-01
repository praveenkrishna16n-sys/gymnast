// Works out every picture of every looping clip, for tools/render.py to draw in Blender: node tools/make-poses.mjs <full-body-male-mobile.glb> <out folder> <slug>
// Without a slug it lists them. Needs `npm install` in tools/ for Motion (motion.dev), which sets the timing. Nothing of it goes into the app.
import {readFileSync, writeFileSync, mkdirSync} from 'node:fs';
import {keyframes, cubicBezier} from 'motion';
import {load, solve, between, deform, box, rod} from './anatomy.mjs';
import {POSES as WEEK, STEPS as PATHS} from './poses.mjs';
const [glb, out, only] = process.argv.slice(2);
const plan = JSON.parse(readFileSync(new URL('../plan.json', import.meta.url))), TURN = 15; // the camera swings this many degrees to each side
const skills = JSON.parse(readFileSync(new URL('../skills.json', import.meta.url))), POSES = {...WEEK, ...PATHS};
const all = {...plan.exercises, ...plan.mobility, ...plan.stretches};
for (const k of Object.values(skills)) for (const s of k.steps) if (!all[s.clip]) all[s.clip] = plan.exercises[k.plan];
// stretch areas in the plan -> muscles that light up
const AREA = {shoulders: ['front shoulders', 'side shoulders', 'rear shoulders'], wrists: ['forearms'], 'upper spine': ['mid back', 'lower traps'], 'lower spine': ['lower back'], 'ankles and feet': ['shins', 'calves']};
const slug = n => n.toLowerCase().replace(/[^a-z0-9]+/g, '-');
const missing = Object.keys(all).filter(n => !POSES[n]), extra = Object.keys(POSES).filter(n => !all[n]);
if (missing.length || extra.length) throw new Error(`no pose: ${missing}; not in the plan: ${extra}`);
const mid = P => [0, 1, 2].map(k => {let lo = 9, hi = -9; for (let i = k; i < P.length; i += 3) {lo = Math.min(lo, P[i]); hi = Math.max(hi, P[i]);} return (lo + hi) / 2;});
// Gym tempo: lift in one second, lower in a second and a half. In these moves the first half is the way down.
const DOWN = /^(Flat bench|Decline bench|Push-up|Dip|Pike|Romanian|Barbell squat|Lunge|Squat to pistol|Nordic|Pistol|Bench dip)/, HELD = /^(?!Elbow|L-sit (side|to))(?=.*(lever|L-sit|Handstand|plank))/i;
const LIFT = [950, cubicBezier(.3, 0, .25, 1)], LOWER = [1500, cubicBezier(.4, 0, .4, 1)], EVEN = [1200, cubicBezier(.42, 0, .4, 1)];
/** How far along the move each picture of the loop is, and how long one picture lasts. */
function timeline(name, strength, stretch) {
  const [go, back] = stretch || !strength ? [EVEN, EVEN] : DOWN.test(name) ? [LOWER, LIFT] : [LIFT, LOWER], calm = cubicBezier(.42, 0, .58, 1);
  // a held position breathes: it eases off a little and settles again
  const still = stretch ? [3000, [1, .93, 1]] : HELD.test(name) ? [1500, [1, .975, 1]] : [350, [1, 1]], tick = stretch || HELD.test(name) ? 80 : 60;
  const parts = [[go[0], [0, 1], go[1]], [...still, calm], [back[0], [1, 0], back[1]], [300, [0, 0], calm]].map(([duration, keys, ease]) => [duration, keyframes({duration, keyframes: keys, ease})]);
  const long = parts.reduce((a, p) => a + p[0], 0), n = Math.round(long / tick);
  return {tick, at: Array.from({length: n}, (_, i) => {let t = i * long / n, k = 0; while (t >= parts[k][0]) t -= parts[k++][0]; return parts[k][1].next(t).value;})};
}
// equipment in the hands follows the hands
function held(p, S, A, B, t) {
  if (p.stick) {const h = S[1].at.hand; return [rod([-p.stick, h[1], h[2]], [p.stick, h[1], h[2]], .012)];}
  if (!p.pa) return p.p ?? [];
  const h = S[1].at.hand, off = [0, 1, 2].map(k => h[k] - A[1].at.hand[k] * (1 - t) - B[1].at.hand[k] * t), alone = p.a.R?.hand;
  return p.pa.map((o, n) => {const q = p.pb[n], side = !alone && Math.abs(mid(o.P)[0]) > .05 && mid(o.P)[0] < 0 ? -1 : 1;
    return {...o, P: o.P.map((v, i) => {const b = i - i % 3, moves = Math.hypot(...[0, 1, 2].map(k => q.P[b + k] - o.P[b + k])) > .025;
      return v + (q.P[i] - v) * t + (moves ? off[i % 3] * (i % 3 ? 1 : side) : 0);})};});
}
if (!only) {console.log(Object.keys(POSES).map(slug).join('\n')); process.exit();}
const [name, p] = Object.entries(POSES).find(([n]) => slug(n) == only), M = load(glb), D = Math.PI / 180;
const x = all[name], main = x.main ?? x.areas.flatMap(a => AREA[a] ?? [a]), helps = x.helps ?? [], keys = [p.a, ...(p.m ? [p.m] : []), p.b];
const frame = t => {const n = keys.length - 1, i = Math.min(n - 1, Math.floor(t * n)), u = t * n - i, S = between(keys[i], keys[i + 1], u); return {S, props: held(p, S, solve(keys[i]), solve(keys[i + 1]), u)};};
keys.forEach((k, i) => {const w = solve(k).warn; if (w.length) console.log(name, i, w.join(', '));});
// what is drawn, with the points that two triangles share joined so that the surface is smooth
const KINDS = ['body', 'bone', 'skin', 'main', 'helps', 'metal', 'plate', 'pad', 'floor', 'rope'], tris = [], kinds = [], lift = [], parts = [];
let count = 0;
const join = (idx, to, kind) => {for (let i = 0; i < idx.length; i += 3) {const t = [to[idx[i]], to[idx[i + 1]], to[idx[i + 2]]]; if (new Set(t).size == 3) {tris.push(...t); kinds.push(KINDS.indexOf(kind));}}};
for (const m of M) {
  const kind = main.includes(m.group) ? 'main' : helps.includes(m.group) ? 'helps' : m.bone ? 'bone' : m.skin ? 'skin' : 'body';
  if (m.deep && kind == 'body' && !/infrasp|teres|adductor_mag|semimem|triceps|pectineus|rhomb/.test(m.id)) continue;
  const seen = new Map(), to = [], keep = [];
  for (let i = 0; i < m.pos.length; i += 3) {const k = [0, 1, 2].map(j => Math.round(m.pos[i + j] * 2e4)).join(); if (!seen.has(k)) {seen.set(k, count++); keep.push(i); lift.push(kind == 'main' || kind == 'helps' ? /^(abs|lower back|hip flexors|serratus|rotator cuff)$/.test(m.group) ? .022 : .003 : 0);} to.push(seen.get(k));}
  join(m.idx, to, kind); parts.push([m, keep]);
}
const body = count, ticks = timeline(name, !!x.main, !x.main && plan.stretches[name]), poses = [], order = new Map();
const points = t => {const {S, props} = frame(t), P = []; for (const [m, keep] of parts) {const q = deform(m, S).P; for (const i of keep) P.push(q[i], q[i + 1], q[i + 2]);} return {P, props};};
const pose = t => {const k = Math.round(t * 200); if (!order.has(k)) {order.set(k, poses.length); poses.push(points(k / 200));} return order.get(k);};
const shown = ticks.at.map(pose), end = pose(1);
// the floor under the whole move
const low = [9, 9, 9], high = [-9, -9, -9]; for (const {P} of poses) for (let i = 0; i < P.length; i++) {low[i % 3] = Math.min(low[i % 3], P[i]); high[i % 3] = Math.max(high[i % 3], P[i]);}
if (low[1] < -.05) console.log(name, 'goes', low[1].toFixed(2), 'below the floor');
const stand = low[1] < .12 ? poses[0].props.filter(o => o.color == 'pad').flatMap(o => [...o.P]) : []; stand.forEach((v, i) => {low[i % 3] = Math.min(low[i % 3], v); high[i % 3] = Math.max(high[i % 3], v);});
const floor = low[1] < .12 ? [box([(low[0] + high[0]) / 2, -.012, (low[2] + high[2]) / 2], [high[0] - low[0] + .3, .015, high[2] - low[2] + .3], 0, 'floor')] : [];
for (const o of poses) {o.props.push(...floor);}
for (const o of poses[0].props) {const n = o.P.length / 3; join(o.idx, Array.from({length: n}, (_, i) => count + i), o.color); count += n; for (let i = 0; i < n; i++) lift.push(0);}
// the camera: the size stays, the middle follows while it swings round
const view = az => {const el = (p.el ?? 8) * D, a = az * D; return {d: [Math.sin(a) * Math.cos(el), Math.sin(el), Math.cos(a) * Math.cos(el)], r: [Math.cos(a), 0, -Math.sin(a)], u: [-Math.sin(a) * Math.sin(el), Math.cos(el), -Math.cos(a) * Math.sin(el)]};};
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], spots = [];
for (const {P, props} of poses) {for (let i = 0; i < P.length; i += 21) {const j = i - i % 3; spots.push([P[j], P[j + 1], P[j + 2]]);} for (const o of props) if (o.color != 'floor') for (let i = 0; i < o.P.length; i += 3) spots.push([o.P[i], o.P[i + 1], o.P[i + 2]]);}
const fits = az => {const {r, u} = view(az), lo = [9, 9], hi = [-9, -9]; for (const s of spots) {const q = [dot(s, r), dot(s, u)]; for (const k of [0, 1]) {lo[k] = Math.min(lo[k], q[k]); hi[k] = Math.max(hi[k], q[k]);}} return {c: [0, 1].map(k => (lo[k] + hi[k]) / 2), size: Math.max(hi[0] - lo[0], hi[1] - lo[1]) * 1.04};};
const AZ = p.az ?? 0, swing = ticks.at.map((_, i) => AZ + TURN * Math.sin(i / ticks.at.length * 2 * Math.PI)), fit = [...swing, AZ].map(fits), span = p.frame?.span ?? Math.max(...fit.map(f => f.size));
const camera = [...swing, AZ].map((az, i) => {const {d, r, u} = view(az), c = fit[i].c; return {d, r, u, at: p.frame?.at ?? [0, 1, 2].map(k => r[k] * c[0] + u[k] * c[1])};});
mkdirSync(out, {recursive: true});
const bin = (n, a) => writeFileSync(`${out}/${n}`, Buffer.from(a.buffer));
bin('tris', new Uint32Array(tris)); bin('kinds', new Uint32Array(kinds)); bin('lift', new Float32Array(lift));
poses.forEach((o, i) => bin(`pose${i}`, new Float32Array([...o.P, ...o.props.flatMap(q => [...q.P])])));
writeFileSync(`${out}/clip.json`, JSON.stringify({name, kinds: KINDS, body, tick: ticks.tick, shown, end, span, camera}));
