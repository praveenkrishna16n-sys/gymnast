// Turns the male views of muscle-map-svg into the app's body.json: node tools/make-body.mjs <muscle-map-svg folder>
// This runs that project's library (geometry only, no network).
import {readFileSync, writeFileSync} from 'node:fs';
const R = process.argv[2];
const {createView} = await import(R + '/anatomy_svg/sdk/index.mjs');
// our muscle -> their names
const G = {
 'neck': /^(sternocleidomastoid|scalenus_|splenius_)/, 'upper traps': /^trapezius_upper/, 'mid back': /^trapezius_middle/, 'lower traps': /^trapezius_lower/,
 'front shoulders': /^deltoid_anterior/, 'side shoulders': /^deltoid_lateral/, 'rear shoulders': /^deltoid_posterior/, 'rotator cuff': /^(infraspinatus|teres_minor)/,
 'chest': /^(chest|pectoralis_major)/, 'serratus': /^serratus_anterior/, 'biceps': /^(biceps_brachii|biceps_(left|right)$|brachialis)/, 'triceps': /^triceps/,
 'forearms': /^(brachioradialis|anconeus|abductor_pollicis|extensor_(carpi|digiti|digitorum(?!_longus)|pollicis|indicis)|flexor_(carpi|digitorum_prof|pollicis)|palmaris|.*head_of_)/,
 'abs': /^rectus_abdominis/, 'obliques': /^external_oblique/, 'lats': /^(latissimus|teres_major)/, 'lower back': /^(iliocostalis_lumborum|longissimus|multifidus)/,
 'hip flexors': /^(sartorius|iliacus|psoas)/, 'quads': /^(rectus_femoris|vastus)/, 'inner thighs': /^(adductor|gracilis|pectineus)/, 'glutes': /^gluteus_maximus/,
 'side glutes': /^(gluteus_medius|tensor_fasciae)/, 'hamstrings': /^(biceps_femoris|semi)/, 'calves': /^(gastrocnemius|soleus)/, 'shins': /^(tibialis_anterior|extensor_digitorum_longus|extensor_hallucis_longus|fibularis)/ };
const group = id => Object.keys(G).find(n => G[n].test(id));
// Areas the atlas leaves blank or almost hidden. Kept inside the body outline by the page; first = drawn under the muscles.
const EXTRA = {
  front: [['neck', 'M150 104H310V178H150Z', true], ['feet', 'M0 1046H460V1130H0Z', true]],
  back: [['feet', 'M0 1046H460V1130H0Z', true], ['lower back', 'M229 372C246 400 258 432 256 462C250 484 240 496 229 504C218 496 208 484 202 462C200 432 212 400 229 372Z', false]]};
const out = {}, drawn = new Set(['feet']);
for (const side of ['front', 'back']) {
  const view = createView(JSON.parse(readFileSync(`${R}/views/male-${side}.json`)));
  const svg = view.render({
    highlights: Object.fromEntries(view.drawableIds.filter(group).map(id => [id, 1])),
    internal_muscles: {mode: 'none'}, styling: {path_precision: 1}});
  const muscles = [...svg.matchAll(/data-muscle-id="([^"]+)" d="([^"]+)"/g)].map(([, id, d]) => [group(id) ?? '', d]);
  muscles.forEach(([m]) => m && drawn.add(m));
  const extra = under => EXTRA[side].filter(e => e[2] === under).map(([m, d]) => [m, d, 1]);
  out[side] = [['', svg.match(/id="silhouette-shape"[^>]* d="([^"]+)"/)[1]], ...extra(true), ...muscles, ...extra(false)];
}
const plan = JSON.parse(readFileSync(new URL('../plan.json', import.meta.url)));
const missing = [...new Set(Object.values(plan.exercises).flatMap(x => x.main))].filter(m => !drawn.has(m));
if (missing.length) throw new Error('no shape for ' + missing);
console.log(drawn.size, 'muscles drawn');
writeFileSync(new URL('../app/src/main/assets/body.json', import.meta.url), JSON.stringify(out));
