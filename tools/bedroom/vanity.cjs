'use strict';

// Freestanding dressing tables. The silvered glass is a separate wall piece.
// Every top is 54/64 m above the floor and fits inside a 2 × 1 block footprint.
module.exports = function vanity(style,g) {
  const {box,lathe,rod,face,panel,frame}=g;
  const W='wood', V='inlay', B='brass', S='shade';
  const signs=[-1,1];
  const rectangle=(x,y,w,h)=>[
    [x-w/2,y-h/2],[x+w/2,y-h/2],[x+w/2,y+h/2],[x-w/2,y+h/2]
  ];

  function band(w,d,inset,k) {
    const x=w/2-inset, z=d/2-inset;
    for (const sign of signs) {
      box(V,0,54,sign*z,2*x+k,.045,k);
      box(V,sign*x,54,0,k,.045,2*z-k);
    }
  }
  function compass(cx,cy,r,z) {
    for (let i=0;i<8;i++) {
      const a=i*Math.PI/4, c=Math.cos(a), s=Math.sin(a);
      const at=(u,v)=>[cx+r*(u*c-v*s),cy+r*(u*s+v*c),z];
      face(V,at(.21,0),at(.39,-.16),at(i%2?.76:1,0),at(.39,.16));
    }
    box(V,cx,cy,z,.24*r,.24*r,.04,Math.PI/4);
  }
  function ringPull(x,y,z,scale) {
    const r=1.81*scale, cy=y-.16*scale;
    rod(B,[x,cy+r,z],[x,cy+r,z+.46],1.06*scale,10);
    rod(B,[x,cy+r,z+.46],[x,cy+r,z+1.51],.54*scale,8);
    const at=i=>[x+r*Math.sin(i*Math.PI/6),cy+r*Math.cos(i*Math.PI/6),z+1.25];
    for (let i=0;i<12;i++) rod(B,at(i),at(i+1),.325*scale,6);
    box(B,x,cy-r,z+1.25,1.16,.75,.74);
  }
  function drawer(x,y,w,h,z) {
    box(W,x,y,z-.72,w,h,1.44);
    frame(W,rectangle(x,y,w-1.38,h-1.38),z+.13,.59,.39);
    frame(V,rectangle(x,y,w-2.73,h-2.73),z+.035,.19,.1);
    ringPull(x,y,z,Math.min(1,h/7));
  }
  if (style==='georgian') {
    // Breakfront dressing chest. The feet are centred under the end
    // stiles. A pair of smaller drawers flank the broad key drawer.
    for (const s of signs) for (const t of signs) {
      const x=50*s,z=18*t;
      lathe(W,x,z,[
        [0,1.6],[.47,2.05],[1.31,2.05],[2.35,1.44],
        [4.01,1.24],[19.73,1.91],[20.08,2.35],[20.78,2.35],
        [21.49,1.86],[25,1.66],[26.06,2.12],[27.03,2.55],
        [29.8,3.05],[30.87,2.78],[32.32,2.28],[33.21,2.97],[34.35,2.97]
      ],10);
      box(W,x,34.73,z,6.5,1.2,6.5);
    }
    for (const s of signs) {
      const x=s*43.5;
      box(W,x,42.77,-1.2,22,15.67,42.5);
      box(W,x,35.58,0,22.8,1.75,44);
      box(W,x,36.76,0,22.5,.68,44.6);
      box(S,x,43.54,20.36,21,13.1,1.05);
      drawer(x,43.56,20.3,12.36,22.22);
      for (const sign of signs) compass(x+sign*6,43.53,2,22.29);
    }
    // A shallow central drawer leaves a full metre between the side banks.
    box(W,0,48.69,.04,65.1,4.32,44.5);
    box(S,0,48.52,22.35,64.94,3.56,.5);
    box(W,0,46.72,.4,65,.44,47.8);
    drawer(0,48.56,64.3,3.18,24.02);
    for (const sign of signs) compass(sign*24,48.58,1.04,24.08);
    box(W,0,50.21,0,111,.88,46.95);
    box(W,0,51.2,0,112.61,1.12,48.3);
    box(W,0,51.99,0,114.22,.51,49.43);
    box(W,0,53.1,0,116,1.8,51.5);
    band(116,51.5,2.55,.42);
    return;
  }

  if (style==='modern') {
    // The two shallow pencil drawers share the straight lines, slim legs
    // and inset finger pulls of the bedside. Leave the full width open.
    for (const x of [-51,51]) for (const z of [-18.75,18.75])
      box(W,x,23,z,3.2,46,3.2);
    box(W,0,48.92,-1.15,110,5.84,43.7);
    box(W,0,46.1,21.83,110,.2,2.26);
    box(S,0,48.92,20.8,107.6,5.84,.2);
    for (const s of signs) {
      box(W,54.4*s,48.92,21.83,1.2,5.84,2.26);
      const x=26.88*s;
      panel(W,[[x-26.65,46.3],[x+26.65,46.3],[x+26.65,51.52],[x+6.4,51.52],
               [x+6.4,49.89],[x-6.4,49.89],[x-6.4,51.52],[x-26.65,51.52]],21.89,1.98);
      box(B,x,50.1,21.85,12.8,.42,1.88);
    }
    box(W,0,52.92,0,112,2.16,48);
    return;
  }

  // The Gothic leg pairs are braced only front to back. Keep the entire
  // centre block clear below the top for the chair and the sitter’s feet.
  for (const s of signs) {
    const x=s*50;
    for (const t of signs) {
      const z=t*18.64;
      lathe(W,x,z,[
        [0,2.78],[2.24,2.78],[3.29,2.06],[27.43,2.06],
        [28.78,2.51],[30.16,3.16],[31.26,3.16],[31.9,2.79],
        [32.38,3.12],[34.16,3.12]
      ],8);
      box(W,x,35.61,z,6.12,4.56,6.12);
    }
    box(W,x,7.2,0,2.33,2.55,36.5);
    box(W,x,8.69,0,2.57,.49,36.5);
  }

  const diamond=(x,y,w,h)=>[[x-w,y],[x,y-h],[x+w,y],[x,y+h]];
  for (const s of signs) {
    const x=43.27*s;
    box(W,x,42.32,-1.2,21.5,15.67,42.7);
    box(W,x,34.4,0,22.54,1.57,44.8);
    box(S,x,42.59,20.43,20.78,14.67,.84);
    box(W,x,42.62,21.33,20.08,13.75,1.69);
    frame(W,rectangle(x,42.62,18.37,11.9),22.32,.88,.84);
    for(const side of signs) {
      const cx=x+side*5.3;
      frame(V,diamond(cx,42.62,2.57,4.76),22.29,.47,.36);
      panel(V,diamond(cx,42.62,.94,1.98),22.27,.27);
    }
    box(B,x,44.87,22.54,2.44,2.44,.84,Math.PI/4);
    rod(B,[x,44.86,22.45],[x,44.86,23.93],.61,8);
    lathe(B,x,23.64,[[38.64,.16],[39.89,.75],[41.23,.4],[44.9,.29]],6);
  }
  box(W,0,50.23,0,110,1.2,46.8);
  box(W,0,51.11,0,112,.63,48.38);
  box(W,0,52.07,0,113.57,1.43,49.95);
  box(W,0,53.38,0,116,1.24,51.64);
  band(116,51.64,2.52,.5);
};
