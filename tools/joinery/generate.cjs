'use strict';

// 64 units per block, from the left-hand edge of the finished face.
// The four bits below match JoineryBlock.mask. Bake once for both timbers.
const geometry = require('../bedroom/geometry.cjs');
const writeMeshes = require('../mesh-writer.cjs');
const path = require('node:path');
const groups = new Map();
const snap = v => Math.round(v*256)/256;
function section(key,build) {
  const quads=[];
  build(geometry((m,points)=>{
    const pts=points.map(([x,y,z])=>[snap(x),snap(y),snap(64-z)]).reverse();
    if(pts.length===3)pts.push(pts[2]);
    quads.push({kind:m==='wood'?0:1,pts});
  }));
  groups.set(key,quads);
}

function joinery({box,panel,beam},style,form,mask) {
  const left=!(mask&1),right=!(mask&2),top=!(mask&4),foot=!(mask&8);
  const georgian=style==='georgian', gothic=style==='gothic';
  const niche=form==='alcove', surround=form==='surround';
  const z=surround?11:61;
  const faces=niche||surround?[1]:[1,-1];
  const relief=(s,d)=>s===1?z+d:64-z-d;
  const back=form==='arch'?3:0;
  const depth=(x,y,w,h)=>box('wood',x,y,(z+back)/2,w,h,z-back);
  const strip=(x,y,w,h,offset,d,mat='wood')=>{
    for(const side of faces)box(mat,x,y,relief(side,offset),w,h,d);
  };
  if(niche){
    box('wood',32,32,2,64,64,4);
    if(foot)box('wood',32,2,34,64,4,60);
    for(const x of [left?9:null,right?55:null])if(x!==null){
      box('wood',x,32,4.6,2,64,1.2);
      box('inlay',x,32,5.27,.55,64,.17);
    }
    if(foot)box('wood',32,5,4.5,64,2,1);
  }
  if(surround&&foot){
    box('wood',32,1.25,9,64,2.5,18);
    box('wood',32,3.25,8,64,1.5,16);
  }
  const curve=top&&!surround&&(georgian||gothic);
  for(const x of [left?3.5:null,right?60.5:null])if(x!==null){
    depth(x,32,7,64);
    const base=foot?8:0, end=top?(curve?(gothic?13:30):54):64;
    const h=end-base;
    strip(x,base+h/2,5.5,h,0.57,1.14);
    if(georgian)for(const dx of [-1.6,0,1.6])strip(x+dx,base+h/2,.78,h,1.49,.84);
    if(gothic){
      strip(x,base+h/2,3.35,h,1.52,1.05);
      strip(x,base+h/2,1.2,h,2.16,.49,'inlay');
    }
    if(foot){
      strip(x,4,7,8,1,2);
      strip(x,7,7,1,2.35,.7);
    }
    if(top){
      strip(x,end-.75,7,1.5,1.4,2.8);
      strip(x,end-2,7,1,1.11,2.22);
    }
  }
  if(!top)return;
  const x1=left?7:0,x2=right?57:64;
  depth((x1+x2)/2,59.5,x2-x1,9);
  if(curve){
    const half=left&&right?25:57;
    const point=(t,sign)=>[sign===1?7+t*half:57-t*half,
      gothic?13+42*Math.sqrt(t*(1.30-.30*t)):30+25*Math.sqrt(t*(2-t))];
    for(const sign of [1,-1]){
      if(sign===1?!left:!right)continue;
      const arc=Array.from({length:13},(_,i)=>point((i/12)**2,sign));
      panel('wood',[...arc,[arc[0][0],55]],(z+back)/2,z-back);
      // Concentric, mitred archivolts. Each strip meets the next at a shared point.
      for(const s of faces){
        const path=d=>arc.map(([x,y],i)=>{
          const t=i/12;
          return [x-sign*d*(1-t*t),y+d*t];
        });
        for(const [a,b,d,mat] of [[.25,1.25,.74,'wood'],[1.4,2,1.02,'inlay'],[2.12,3.9,1.42,'wood'],[4.2,4.85,.73,'wood']]){
          panel(mat,[...path(a),...path(b).reverse()],relief(s,d/2),d);
        }
      }
    }
    if(georgian&&(left===right))for(const s of faces){
      panel('wood',[[29,54],[35,54],[37,62],[27,62]],relief(s,1.23),2.46);
    }
  }
  if(gothic&&surround)for(const x of [8,24,40,56]){
    for(const dir of [-1,1])beam('wood',[x+dir*5,55.7,z+.57],[x,60.4,z+.57],.9,1.12);
    panel('inlay',[[x,55.8],[x+1.3,57.7],[x,59.6],[x-1.3,57.7]],z+.25,.51);
  }
  if(surround){
    box('wood',32,62.8,10.5,64,2.4,21);
    box('wood',32,60.8,8.5,64,1.6,17);
  }else{
    strip(32,63,64,2,1.5,3);
    strip(32,61.25,64,1.5,.94,1.88);
  }
  if(georgian)for(let x=2;x<64;x+=4){
    if(!(left===right&&Math.abs(x-32)<5))strip(x,59.85,2,1.68,1,2);
  }
  if(!gothic&&!georgian)strip(32,56.6,64,1.2,.21,.42,'inlay');
}

function blind({box},position,head){
  if(head){
    box('wood',32,62,5,64,4,10);
    box('inlay',32,60.85,9.95,64,.55,.1);
  }
  if(position==='raised'){
    if(head)box('wood',32,59,5,64,2,9);
    return;
  }
  // Eight pitches. At tilt the projected face is 8 sin(a) + .7 cos(a) = 4.
  const angle=position==='closed'?Math.PI/2:Math.asin(4/Math.hypot(8,.7))-Math.atan(.7/8);
  for(let i=0;i<8;i++){
    const last=head&&i===7;
    if(last&&position==='closed')box('wood',32,58,5,64,4,1.1);
    else if(!last)box('wood',32,i*8+4,5,64,.7,8,0,0,-angle);
  }
  // Closed slats meet at exact block edges. The lip and cords are surface detail.
  if(position==='closed')for(let y=8;y<=56;y+=8)box('wood',32,y,5.66,64,.56,.24);
  for(const x of [7,57])box('inlay',x,head?30:32,position==='closed'?5.96:5,.52,head?60:64,.42);
}
for(const style of ['modern','georgian','gothic'])for(const form of ['arch','alcove','surround']){
  for(let mask=0;mask<16;mask++)section(style+'_'+form+'/'+mask,g=>joinery(g,style,form,mask));
}
for(const position of ['closed','tilted','raised'])for(const head of [0,1]){
  section('blind/'+position+head,g=>blind(g,position,head));
}
writeMeshes(path.join(__dirname,'../../src/main/resources/assets/oikos/joinery'),groups,
    q=>({kind:q.kind,uv:q.pts.map(()=>[0,0])}));
