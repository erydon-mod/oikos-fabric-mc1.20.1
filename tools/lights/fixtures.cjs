'use strict';
const path = require('node:path');
const write = require('../mesh-writer.cjs');
const modern = require('./modern.cjs');
const georgian = require('./georgian.cjs');
const gothic = require('./gothic.cjs');
const tableLamp = require('./table.cjs');
const drawSwitch = require('./switches.cjs');

// 0..4 are reserved for standard FurnitureMeshes materials. Order matches LightFixtureModel.
const materials = [
  'dark',
  'bronze',
  'antique',
  'black',
  'iron',
  'wax',
  'wick',
  'brass',
  'glass',
  'bulb',
  'selenephos',
  'glass_lit',
  'bulb_lit',
  'selenephos_lit',
  'flame',
  'heart',
  'porcelain',
  'oyster',
  'binding',
  'porcelain_lit',
  'oyster_lit',
  'binding_lit',
];
const diffusers = new Set(['glass', 'bulb', 'selenephos', 'porcelain', 'oyster', 'binding']);
const names = {
  picture: 'picture_light',
  desk: 'desk_lamp',
  table: 'table_lamp',
  wall: 'wall_sconce',
  flush: 'flush_ceiling_light',
  pendant: 'pendant_light',
};
const groups = new Map();
// Three sixteenths from the soffit to the flat field, in model units.
const rise = 12;
const lift = ([x, y, z]) => [x, y + rise, z];

function fitting(style, build, type) {
  const plate = type === 'switch';
  const id = style + '_' + (plate ? 'light_switch' : names[type]);
  const wall = plate || type === 'picture' || type === 'wall';
  const y0 = plate ? 32 : wall ? (type === 'wall' && style !== 'modern' ? 42 : 46) : type === 'desk' || type === 'table' ? 0 : 64;
  const z0 = wall ? 64 : 32;

  function group(suffix, faces, lit = false, transform = (p) => p) {
    groups.set(
      id + suffix,
      faces.map(({ kind, pts }) => {
        // +Z in the study points into the room. Reflect it for a north-facing
        // Minecraft block and restore winding before encoding the triangles.
        const vertices = pts.map(([x, y, z]) => [32 + x, y0 + y, z0 - z]).reverse();
        if (vertices.length === 3) vertices.push(vertices[2]);
        const uv =
          kind === 'selenephos'
            ? vertices.map(([x, y, z]) => [x / 4, 8 + (z0 - z) / 4])
            : [
                [1, 1],
                [15, 1],
                [15, 15],
                [1, 15],
              ];
        const index = materials.indexOf(
          kind + (lit && diffusers.has(kind) ? '_lit' : '')
        );
        if (index < 0 || vertices.length !== 4) throw new Error(id + ': ' + kind);
        return { pts: vertices.map(transform), kind: index + 5, uv };
      })
    );
  }

  // A metal spigot seats the plate in the carved field. Its rear ring is
  // moved to the timber at render time; the face of the lamp stays put.
  if (wall && !plate) {
    const radius = { modern: 2.35, georgian: 4.1, gothic: 2.21 }[style];
    const ring = Array.from({ length: 16 }, (_, i) => {
      const angle = (i * Math.PI) / 8;
      return [radius * Math.cos(angle), radius * Math.sin(angle)];
    });
    group(
      '/spigot',
      ring.map((p, i) => {
        const q = ring[(i + 1) % ring.length];
        return {
          kind: style === 'gothic' ? 'iron' : 'antique',
          pts: [
            [...p, -1],
            [...q, -1],
            [...q, 0.1],
            [...p, 0.1],
          ],
        };
      })
    );
  }

  if (plate) return drawSwitch(style, id, group);

  // Only candle fittings resize. A Modern table light changes shade profile instead.
  const alternate = type === 'table' ? (style === 'modern' ? '/round' : null)
    : style === 'gothic' ? '/large' : null;
  for (const prefix of alternate ? ['', alternate] : ['']) {
    const large = prefix === '/large';
    const body = [],
      shades = [],
      flames = [];
    // Share shades, candles, bowls and rims. Only the suspension above
    // them changes length when a rose moves into a coffer.
    const stays = type === 'pendant' ? [] : null;
    for (const face of build(type, 'body', false, large, { stays, round: prefix === '/round' })) {
      if (face.kind === 'flame' || face.kind === 'heart') flames.push(face);
      else if (diffusers.has(face.kind)) shades.push(face);
      else body.push(face);
    }
    group(prefix, body);
    group(prefix + '/off', shades);
    group(prefix + '/on', [...shades, ...flames], true);
    if (stays) {
      group(prefix + '/stays', stays);
      const longer = [];
      build(type, 'body', false, large, { rise, stays: longer });
      group(prefix + '/raised_stays', longer);
    } else if (type === 'flush') {
      group('/raised', body, false, lift);
      group('/raised/off', shades, false, lift);
      group('/raised/on', shades, true, lift);
    }
  }

  // A lighter mesh for the item, with fewer radial segments and simpler
  // chains. Fit even the 112-texel crossbar inside the inventory frame.
  const icon = build(type, 'body', true);
  if (type === 'pendant') icon.push(...build(type, 'canopy', true));
  const min = [Infinity, Infinity, Infinity],
    max = min.map(() => -Infinity);
  for (const { pts } of icon)
    for (const p of pts)
      p.forEach((v, i) => {
        min[i] = Math.min(min[i], v);
        max[i] = Math.max(max[i], v);
      });
  const centre = min.map((v, i) => (v + max[i]) / 2);
  const scale = 57.6 / Math.max(...max.map((v, i) => v - min[i]));
  group('/icon', icon, true, ([x, y, z]) => [
    32 + (x - 32 - centre[0]) * scale,
    32 + (y - y0 - centre[1]) * scale,
    32 + (z - z0 + centre[2]) * scale,
  ]);

  if (type === 'pendant') {
    group('/canopy', build(type, 'canopy'));
    group('/raised_canopy', build(type, 'canopy', false, false, { rise }), false, lift);
    group('/bottom', build(type, 'bottom'));
    for (const part of ['top', 'rod']) {
      const first = part === 'rod' ? 0 : style === 'gothic' ? 2 : 1;
      const metal = style === 'gothic' ? 'iron' : 'bronze';
      if (part === 'top') {
        group(
          '/raised_top',
          style === 'modern'
            ? build(type, part, false, false, { rise })
            : gothic('chain', { first: first - rise / 4, metal })
        );
      }
      group(
        '/' + part,
        style === 'modern'
          ? build(type, part)
          : gothic('chain', { first, metal })
      );
    }
  }
}

for (const type of ['picture', 'desk', 'wall', 'flush', 'pendant']) fitting('modern', modern, type);
for (const type of ['desk', 'wall', 'flush', 'pendant']) fitting('georgian', georgian, type);
for (const type of ['desk', 'wall', 'pendant']) fitting('gothic', gothic, type);

// The Gothic fluted urn shares the same turned brass and Selenephos as the Georgian bowls.
fitting('gothic', (_, part, icon) => georgian('urn', part, icon), 'table');
for (const style of ['georgian', 'modern']) {
  fitting(style, (_, part, icon, large, {round} = {}) => tableLamp(style, icon, round), 'table');
}
for (const style of ['georgian', 'gothic', 'modern']) fitting(style, null, 'switch');

// The wide Modern pendant spans 112/64 blocks.
write(path.join(__dirname, '../../src/main/resources/assets/oikos/fixtures'), groups, (quad) => quad, 24);
