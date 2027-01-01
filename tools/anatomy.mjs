// Poses the full-body-male-mobile.glb anatomy model. No dependencies.
// World: metres, Y up, body faces +Z, its left is +X. Limbs are placed by where the hands and feet are (two-bone reach).
import {readFileSync} from 'node:fs';
export const G = {
 'neck': /^(sternocleidomastoid|scalenus_|splenius_)/, 'upper traps': /^trapezius_upper/, 'mid back': /^(trapezius_middle|rhomboid)/, 'lower traps': /^trapezius_lower/,
 'front shoulders': /^deltoid_anterior/, 'side shoulders': /^deltoid_lateral/, 'rear shoulders': /^deltoid_posterior/, 'rotator cuff': /^(infraspinatus|teres_minor)/,
 'chest': /^pectoralis_major/, 'serratus': /^serratus_anterior/, 'biceps': /^(biceps_brachii|brachialis)/, 'triceps': /^triceps/,
 'forearms': /^(brachioradialis|anconeus|abductor_pollicis|extensor_(carpi|digiti|digitorum(?!_longus)|pollicis|indicis)|flexor_(carpi|digitorum_prof|pollicis)|palmaris|supinator|pronator|.*head_of_)/,
 'abs': /^rectus_abdominis/, 'obliques': /^external_oblique/, 'lats': /^(latissimus|teres_major)/, 'lower back': /^(iliocostalis_lumborum|longissimus|multifidus)/,
 'hip flexors': /^(sartorius|iliacus|psoas)/, 'quads': /^(rectus_femoris|vastus)/, 'inner thighs': /^(adductor|gracilis|pectineus)/, 'glutes': /^gluteus_maximus/,
 'side glutes': /^(gluteus_medius|tensor_fasciae)/, 'hamstrings': /^(biceps_femoris|semi)/, 'calves': /^(gastrocnemius|soleus)/, 'shins': /^(tibialis_anterior|extensor_digitorum_longus|extensor_hallucis_longus|fibularis)/ };
const add=(a,b)=>[a[0]+b[0],a[1]+b[1],a[2]+b[2]], sub=(a,b)=>[a[0]-b[0],a[1]-b[1],a[2]-b[2]], mul=(a,k)=>[a[0]*k,a[1]*k,a[2]*k];
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2], cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
const len=a=>Math.hypot(...a), norm=a=>mul(a,1/(len(a)||1)), D=Math.PI/180;
// quaternions [x,y,z,w]
const qm=(a,b)=>[a[3]*b[0]+a[0]*b[3]+a[1]*b[2]-a[2]*b[1],a[3]*b[1]-a[0]*b[2]+a[1]*b[3]+a[2]*b[0],a[3]*b[2]+a[0]*b[1]-a[1]*b[0]+a[2]*b[3],a[3]*b[3]-a[0]*b[0]-a[1]*b[1]-a[2]*b[2]];
const qi=q=>[-q[0],-q[1],-q[2],q[3]], qr=(q,v)=>{const t=mul(cross(q,v),2);return add(add(v,mul(t,q[3])),cross(q,t))};
const qa=(ax,deg)=>{const h=deg*D/2,s=Math.sin(h);return [ax[0]*s,ax[1]*s,ax[2]*s,Math.cos(h)]};
const euler=([x=0,y=0,z=0])=>qm(qa([0,1,0],y),qm(qa([1,0,0],x),qa([0,0,1],z)));
const part=(q,w)=>{if(q[3]<0)q=q.map(v=>-v);const h=Math.acos(Math.min(1,q[3]));if(h<1e-5)return [0,0,0,1];const s=Math.sin(h*w)/Math.sin(h);return [q[0]*s,q[1]*s,q[2]*s,Math.cos(h*w)]};
const fromFrame=(a,b)=>{ // rotation whose columns are x=a, y=b made square, z
  a=norm(a);b=norm(sub(b,mul(a,dot(a,b))));const c=cross(a,b),m=[a[0],b[0],c[0],a[1],b[1],c[1],a[2],b[2],c[2]],t=m[0]+m[4]+m[8];
  let q;if(t>0){const s=Math.sqrt(t+1)*2;q=[(m[7]-m[5])/s,(m[2]-m[6])/s,(m[3]-m[1])/s,s/4]}
  else if(m[0]>m[4]&&m[0]>m[8]){const s=Math.sqrt(1+m[0]-m[4]-m[8])*2;q=[s/4,(m[1]+m[3])/s,(m[2]+m[6])/s,(m[7]-m[5])/s]}
  else if(m[4]>m[8]){const s=Math.sqrt(1+m[4]-m[0]-m[8])*2;q=[(m[1]+m[3])/s,s/4,(m[5]+m[7])/s,(m[2]-m[6])/s]}
  else{const s=Math.sqrt(1+m[8]-m[0]-m[4])*2;q=[(m[2]+m[6])/s,(m[5]+m[7])/s,s/4,(m[3]-m[1])/s]}
  return q};
const turn=(a0,b0,a1,b1)=>qm(fromFrame(a1,b1),qi(fromFrame(a0,b0)));
const ss=(a,b,x)=>{const t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t)};
// joints of the left side at rest
const J={hipC:[0,.87,-.005],lumbar:[0,1,-.055],thorax:[0,1.2,-.07],neck:[0,1.43,-.04],clav:[.02,1.4,0],sh:[.178,1.372,-.03],el:[.217,1.1,-.036],wr:[.262,.86,.018],hand:[.275,.78,.045],
  hip:[.085,.87,-.005],kn:[.085,.455,-.018],an:[.08,.085,-.045]};
export const LENGTHS={upper:len(sub(J.el,J.sh)),fore:len(sub(J.hand,J.el)),wrist:len(sub(J.wr,J.el)),thigh:len(sub(J.kn,J.hip)),shank:len(sub(J.an,J.kn))};
const ARM=/^(biceps_brachii|brachialis|coraco|triceps)/, LEG=/^(rectus_fem|vastus|biceps_fem|semi|sartor|adductor|gracilis|pectineus|glut|iliacus|psoas|tensor|piri|quadratus_fem|obtur|gemell)/;
// muscles that run from the trunk or shoulder blade to the arm bone: they stretch in a straight line to where they attach
const TAUT=/^(latissimus|teres|infrasp|subscap|suprasp|pectoralis_major)/;
export function load(file){
  const b=readFileSync(file),n=b.readUInt32LE(12),j=JSON.parse(b.subarray(20,20+n)),bin=b.subarray(28+n);
  const read=i=>{const a=j.accessors[i],v=j.bufferViews[a.bufferView],o=(v.byteOffset??0)+(a.byteOffset??0),c=a.type=='VEC3'?3:1,f=a.componentType==5126,s=v.byteStride??c*(f?4:a.componentType==5125?4:2);
    const out=new (f?Float32Array:Uint32Array)(a.count*c);for(let k=0;k<a.count;k++)for(let q=0;q<c;q++){const p=o+k*s+q*(f||a.componentType==5125?4:2);out[k*c+q]=f?bin.readFloatLE(p):a.componentType==5125?bin.readUInt32LE(p):bin.readUInt16LE(p)}return out};
  return j.nodes.map(nd=>{const p=j.meshes[nd.mesh].primitives[0],id=nd.extras?.muscleId??nd.name,key=id.replace(/_(left|right)$/,'');
    const pos=read(p.attributes.POSITION),W=new Float32Array(pos.length/3*8);
    for(let i=0;i<pos.length/3;i++)W.set(weights(id,pos[i*3],pos[i*3+1],pos[i*3+2]),i*8);
    return {id,group:Object.keys(G).find(g=>G[g].test(id)),skin:/^head_/.test(id),bone:/^(skeleton|connective)/.test(id),deep:nd.extras?.layer=='deep',taut:TAUT.test(id),pos,nor:read(p.attributes.NORMAL),idx:read(p.indices),W}});
}
// how much each joint moves a point: lumbar, thorax, neck, clavicle, shoulder, elbow, hip, knee (ankle and wrist come from height)
function weights(id,x,y,z){
  const ax=Math.abs(x); let sh=0, hip=0;
  const loose=/^(skeleton|connective|head_)/.test(id);
  if(G.forearms.test(id)) sh=1;
  else if(ARM.test(id)) sh=ss(1.42,1.34,y);
  else if(/^deltoid/.test(id)) sh=Math.max(ss(.12,.19,ax),ss(1.36,1.3,y));
  else if(TAUT.test(id)) sh=/^lat/.test(id)?ss(.17,.02,Math.hypot(ax-.175,y-1.36,z+.025)):/^pec/.test(id)?ss(.13,.02,Math.hypot(ax-.187,y-1.34,z+.01)):ss(.1,.02,Math.hypot(ax-.18,y-1.37,z+.03));
  else if(loose&&y>.68){const t=y>1.3?.168:y>1.05?.172:.19;sh=ss(t-.006,t+.006,ax)}
  if(LEG.test(id)||(loose&&!sh)||y<.7&&!sh) hip=ss(.96,.8,y+(z<-.03?.03:0))*(loose&&y>.79?ss(.05,.09,ax):1);
  const ys=y+(1.37-y)*sh, el=sh&&!TAUT.test(id)?ss(1.135,1.065,y)*sh:0;
  return [ss(.93,1.08,ys)*(1-hip),ss(1.1,1.3,ys)*(1-hip),sh?0:ss(1.39,1.48,y),Math.max(sh,ss(.05,.15,ax)*ss(1.14,1.3,y)*ss(1.5,1.42,y)),sh,el,hip,ss(.51,.4,y)*hip];
}
const reach=(a,t,l1,l2,pole)=>{ // middle joint and end of a two-bone limb
  let d=sub(t,a),L=Math.min(len(d),(l1+l2)*.999);const u=norm(d);L=Math.max(L,Math.abs(l1-l2)+.01);
  let p=sub(pole,mul(u,dot(pole,u)));if(len(p)<.02)p=sub([0,0,1],mul(u,u[2]));p=norm(p);
  const c=(l1*l1+L*L-l2*l2)/(2*l1*L),m=add(a,add(mul(u,l1*c),mul(p,l1*Math.sqrt(Math.max(0,1-c*c)))));
  return {mid:m,end:add(a,mul(u,L)),pole:p,miss:len(d)-L,ext:len(d)/(l1+l2)}};
/* pose: hip [x,y,z] where the middle of the hips is, root [x,y,z] degrees (x+ leans forward), low / up / neck spine bends,
   shrug degrees up, L and R (R defaults to a mirror of L): {hand, elbow (pole), palm, foot (ankle), knee (pole), toe, }
   A hand resting flat on something: hand is where the palm touches, on the direction out of the surface, tip where the fingers point. */
const flip=v=>Array.isArray(v)?[-v[0],v[1],v[2]]:v;
export const mirror=o=>o&&Object.fromEntries(Object.entries(o).map(([k,v])=>[k,flip(v)]));
export function solve(p){
  const S={},rootQ=qm(qa([0,0,1],p.roll??0),euler(p.root??[])),hipAt=p.hip??J.hipC;
  const lumb=euler(p.low??[]),thor=euler(p.up??[]),neck=euler(p.neck??[]);
  const Wl=qm(rootQ,lumb),Wt=qm(Wl,thor);
  const toWorld=v=>add(qr(rootQ,sub(v,J.hipC)),hipAt);
  const torso=v=>{v=add(qr(thor,sub(v,J.thorax)),J.thorax);v=add(qr(lumb,sub(v,J.lumbar)),J.lumbar);return toWorld(v)};
  S.common={rootQ,hipAt,lumb,thor,neck};S.warn=[];
  for(const side of [1,-1]){
    const o={...p.L,...(side<0?{...mirror(p.L),...p.R}:{})},m=v=>[v[0]*side,v[1],v[2]];
    const shrug=qa([0,0,1],side*(o.shrug??p.shrug??0)),fwd=qa([0,1,0],-side*(o.protract??p.protract??0)),cl=qm(shrug,fwd),Wc=qm(Wt,cl);
    const shW=torso(add(qr(cl,sub(m(J.sh),m(J.clav))),m(J.clav)));
    const free=add(shW,qr(Wt,m([.09,-.575,.07]))),hand=typeof o.hand=='function'?o.hand(shW):o.hand??free;
    const toWr=o.wr||o.on,wrist=typeof o.wr=='function'?o.wr(shW):o.wr??(o.on&&add(hand,add(mul(o.tip,-.085),mul(o.on,.03))));
    const A=reach(shW,toWr?wrist:hand,LENGTHS.upper,toWr?LENGTHS.wrist:LENGTHS.fore,o.elbow??qr(Wt,m([.3,0,-1])));
    if(A.miss>.03)S.warn.push(`${side>0?'left':'right'} hand short by ${A.miss.toFixed(2)}`);
    const u=norm(sub(A.mid,shW)),f=norm(sub(A.end,A.mid)),h=cross(u,mul(A.pole,-1));
    const Wu=turn(sub(m(J.el),m(J.sh)),[-1,0,0],u,h);
    let Wf=turn(sub(m(toWr?J.wr:J.hand),m(J.el)),[-1,0,0],f,h),palm=o.palm,tw=side*75,bend=o.bend??null; // a relaxed forearm is half turned in
    if(o.on){const t=Math.atan2(-dot(f,o.on),dot(f,o.tip));palm=add(mul(o.on,-Math.cos(t)),mul(o.tip,-Math.sin(t)))}
    if(palm){ // turn the forearm so the palm faces this way
      const now=qr(Wf,[0,0,1]),a=sub(now,mul(f,dot(now,f))),b=sub(palm,mul(f,dot(palm,f)));
      if(len(b)>.1)tw=Math.atan2(dot(cross(a,b),f),dot(a,b))/D}
    if(o.on){const now=qm(Wf,qa(norm(sub(m(J.hand),m(J.el))),tw));bend=qm(qi(now),turn(sub(m(J.hand),m(J.wr)),[0,0,1],o.tip,mul(o.on,-1)))}
    else if(o.wrist)bend=euler(m(o.wrist).map((v,i)=>i==0?o.wrist[0]:v));
    const hipW=toWorld(m(J.hip)),foot=typeof o.foot=='function'?o.foot(hipW):o.foot??add(hipW,qr(rootQ,[0,-.78,0]));
    const B=reach(hipW,foot,LENGTHS.thigh,LENGTHS.shank,o.knee??qr(rootQ,m([.1,0,1])));
    if(B.miss>.04)S.warn.push(`${side>0?'left':'right'} foot short by ${B.miss.toFixed(2)}`);
    const t=norm(sub(B.mid,hipW)),s=norm(sub(B.end,B.mid)),k=cross(t,mul(B.pole,-1));
    const Wh=turn(sub(m(J.kn),m(J.hip)),[1,0,0],t,k),Wk=turn(sub(m(J.an),m(J.kn)),[1,0,0],s,k);
    // toe: world direction of the toes; default pointed is a number of degrees
    let foq=[0,0,0,1];if(Array.isArray(o.toe)){const up=o.sole??mul(s,-1);foq=qm(qi(Wk),turn([0,0,1],[0,1,0],o.toe,up))}else if(o.toe)foq=qa([1,0,0],o.toe);
    S[side]={cl,Wc,sh:qm(qi(Wc),Wu),el:qm(qi(Wu),Wf),tw,on:o.on,tip:o.tip,ext:A.ext,hip:qm(qi(rootQ),Wh),kn:qm(qi(Wh),Wk),an:foq,grip:o.grip??(o.on?-30:p.grip??0),handBend:bend,m,at:{sh:shW,el:A.mid,wr:toWr?A.end:add(A.mid,qr(Wf,sub(m(J.wr),m(J.el)))),hand:o.on?add(A.end,add(mul(o.tip,.085),mul(o.on,-.03))):toWr?add(A.end,qr(Wf,sub(m(J.hand),m(J.wr)))):A.end,hip:hipW,knee:B.mid,ankle:B.end},elbowPole:A.pole,kneePole:B.pole};
  }
  return S;
}
// The position t (0 to 1) of the way from pose a to pose b. Hands and feet that do not move stay planted, the others swing.
const mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t), pad=(a=[])=>[a[0]??0,a[1]??0,a[2]??0];
const swing=(a,b,t)=>{const c=Math.max(-1,Math.min(1,dot(a,b))),w=Math.acos(c);if(w<.01||w>3.1)return norm(mix(a,b,t));return add(mul(a,Math.sin((1-t)*w)/Math.sin(w)),mul(b,Math.sin(t*w)/Math.sin(w)))};
export function between(a,b,t){
  const A=solve(a),B=solve(b);if(t<=0)return A;if(t>=1)return B;
  const o={hip:mix(a.hip??J.hipC,b.hip??J.hipC,t),roll:(a.roll??0)+((b.roll??0)-(a.roll??0))*t};
  for(const k of ['root','low','up','neck'])o[k]=mix(pad(a[k]),pad(b[k]),t);
  const limb=(p,s,k)=>(({...p.L,...(s=='R'?{...mirror(p.L),...p.R}:{})})[k]??p[k]);
  for(const [s,i] of [['L',1],['R',-1]]){const x=A[i].at,y=B[i].at,l=o[s]={hand:undefined,wr:undefined,on:undefined,tip:undefined,bend:null},n=(k)=>{const u=limb(a,s,k)??0,v=limb(b,s,k)??0;return u+(v-u)*t};
    for(const k of ['shrug','protract'])l[k]=n(k);
    l.grip=A[i].grip+(B[i].grip-A[i].grip)*t;
    const rest=A[i].on&&B[i].on,flat=A[i].on||B[i].on; // a hand flat at one end only: the wrist leads and the hand turns over
    if(rest){l.on=norm(mix(A[i].on,B[i].on,t));l.tip=norm(mix(A[i].tip,B[i].tip,t))}
    else if(A[i].handBend||B[i].handBend)l.bend=qm(part(qm(B[i].handBend??[0,0,0,1],qi(A[i].handBend??[0,0,0,1])),t),A[i].handBend??[0,0,0,1]);
    const go=(from,mid,to,pole)=>{
      if(len(sub(x[to],y[to]))<.015)return {end:mix(x[to],y[to],t),pole:norm(mix(A[i][pole],B[i][pole],t))};
      const u=swing(norm(sub(x[mid],x[from])),norm(sub(y[mid],y[from])),t),f=swing(norm(sub(x[to],x[mid])),norm(sub(y[to],y[mid])),t);
      const l1=len(sub(x[mid],x[from])),l2=len(sub(x[to],x[mid])),rel=add(mul(u,l1),mul(f,l2)),r=norm(rel);
      return {end:at=>add(at,rel),pole:add(mul(sub(u,mul(r,dot(u,r))),10),mul(norm(mix(A[i][pole],B[i][pole],t)),.3))}};
    const h=rest?{end:mix(x.wr,y.wr,t),pole:norm(mix(A[i].elbowPole,B[i].elbowPole,t))}:go('sh','el',flat?'wr':'hand','elbowPole'),g=go('hip','knee','ankle','kneePole');
    l[flat?'wr':'hand']=h.end;l.elbow=h.pole;l.knee=g.pole;
    l.foot=typeof g.end!='function'?g.end:at=>{const e=g.end(at),low=Math.min(x.ankle[1],y.ankle[1]),step=Math.max(x.ankle[1],y.ankle[1])<.25&&len(sub(x.ankle,y.ankle))>.15;
      e[1]=Math.max(e[1],low+(step?.09*Math.sin(Math.PI*t):0));return e}; // a stepping foot lifts and never dips under the floor

    if(s=='L')o.shrug=undefined}
  const S=solve(o),shank=(S,i)=>qm(qm(S.common.rootQ,S[i].hip),S[i].kn),foot=(S,i)=>qm(shank(S,i),S[i].an); // feet turn against the room, so a flat foot stays flat
  for(const i of [1,-1]){const u=foot(A,i),v=foot(B,i);S[i].an=qm(qi(shank(S,i)),qm(part(qm(v,qi(u)),t),u));if(S[i].on)continue;let d=B[i].tw-A[i].tw;d-=360*Math.round(d/360);S[i].tw=A[i].tw+d*t}
  return S;
}
export function deform(mesh,S){
  const n=mesh.pos.length/3,P=new Float32Array(n*3),N=new Float32Array(n*3),C=S.common;
  for(let i=0;i<n;i++){
    let v=[mesh.pos[i*3],mesh.pos[i*3+1],mesh.pos[i*3+2]],q=[mesh.nor[i*3],mesh.nor[i*3+1],mesh.nor[i*3+2]];
    const [l,t,nk,c,sh,el,hip,kn]=mesh.W.subarray(i*8,i*8+8),y=v[1],s=S[v[0]>=0?1:-1],m=s.m;
    const go=(R,w,pv)=>{if(w<1e-3)return;const r=w>.999?R:part(R,w);v=add(qr(r,sub(v,pv)),pv);q=qr(r,q)};
    if(sh){
      if(s.grip>0)go(qa([1,0,0],-s.grip*.75),ss(.742,.722,y)*el,m([.275,.735,.06]));
      if(s.grip)go(qa([1,0,0],-s.grip),ss(.79,.71,y)*el,m([.275,.775,.055]));
      if(s.handBend)go(s.handBend,ss(.88,.84,y)*el,m(J.wr));
      if(s.tw){const ax=norm(sub(m(J.hand),m(J.el))),tq=qa(ax,s.tw*ss(1.08,.86,y));go(tq,1,m(J.el))}
      go(s.el,el,m(J.el));
      if(mesh.taut){const to=add(qr(s.sh,sub(v,m(J.sh))),m(J.sh)),n=qr(s.sh,q);v=mix(v,to,sh);q=norm(mix(q,n,sh))}else go(s.sh,sh,m(J.sh))}
    if(hip){go(s.an,ss(.115,.06,y),m(J.an));go(s.kn,kn,m(J.kn));go(s.hip,hip,m(J.hip))}
    go(s.cl,c,m(J.clav));go(C.neck,nk,J.neck);go(C.thor,t,J.thorax);go(C.lumb,l,J.lumbar);
    v=add(qr(C.rootQ,sub(v,J.hipC)),C.hipAt);q=qr(C.rootQ,q);
    P.set(v,i*3);N.set(q,i*3)}
  return {P,N,idx:mesh.idx};
}
// equipment
export const rod=(a,b,r,color='metal')=>{const u=norm(sub(b,a)),s=norm(cross(u,Math.abs(u[1])>.9?[1,0,0]:[0,1,0])),t=cross(u,s),P=[],N=[],idx=[],n=48;
  for(const [c,w] of [[a,-1],[b,1]]){const base=P.length/3;for(let i=0;i<n;i++){const d=add(mul(s,Math.cos(i/n*2*Math.PI)),mul(t,Math.sin(i/n*2*Math.PI)));P.push(...add(c,mul(d,r)));N.push(...d)}
    for(let i=0;i<n;i++){const d=add(mul(s,Math.cos(i/n*2*Math.PI)),mul(t,Math.sin(i/n*2*Math.PI)));P.push(...add(c,mul(d,r)));N.push(...mul(u,w))}
    for(let i=1;i<n-1;i++)idx.push(base+n,base+n+i,base+n+i+1)}
  for(let i=0;i<n;i++){const k=(i+1)%n;idx.push(i,k,2*n+i,k,2*n+k,2*n+i)}return {P,N,idx,color}};
export const box=(c,size,rx=0,color='pad')=>{const q=qa([1,0,0],rx),P=[],N=[],idx=[];for(let a=0;a<3;a++)for(const s of [1,-1]){const n=[0,0,0];n[a]=s;const b=P.length/3,u=(a+1)%3,v=(a+2)%3;
  for(const [i,k] of [[-1,-1],[1,-1],[1,1],[-1,1]]){const p=[0,0,0];p[a]=s*size[a]/2;p[u]=i*size[u]/2;p[v]=k*size[v]/2;P.push(...add(c,qr(q,p)));N.push(...qr(q,n))}idx.push(b,b+1,b+2,b,b+2,b+3)}return {P,N,idx,color}};
