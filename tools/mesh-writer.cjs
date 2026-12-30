'use strict';
const fs = require('node:fs');
const zlib = require('node:zlib');

module.exports = function writeMeshes(directory, groups, material, overhang = 0, floatBoards = false) {
  // OIK1 is big-endian. Each named group holds a count followed by quads
  // (one material byte and 4 XYZUV tuples, fixed-point precision 8 and 10).
  const header = Buffer.alloc(6);
  // OIK2 stores XYZ as floats in block units. Wood-only joinery projects
  // its UVs after rotation and needs the source models' tiny depth offsets.
  header.write(floatBoards ? 'OIK2' : 'OIK1');
  header.writeUInt16BE(groups.size, 4);
  const parts = [header];
  for (const [name, quads] of groups) {
    const buf = Buffer.alloc(4 + name.length + (floatBoards ? 49 : 41) * quads.length);
    let p = buf.writeUInt16BE(name.length);
    p += buf.write(name, p, 'ascii');
    p = buf.writeUInt16BE(quads.length, p);
    for (const quad of quads) {
      const { kind, uv } = material(quad);
      p = buf.writeUInt8(kind, p);
      for (let i = 0; i < 4; i++) {
        for (const xyz of quad.pts[i]) {
          if (!(xyz >= -overhang && xyz <= 64 + overhang)) throw Error('Outside ' + name + ': ' + quad.pts[i]);
          p = floatBoards ? buf.writeFloatBE(xyz/64, p) : buf.writeInt16BE(Math.round(xyz * 256), p);
        }
        if (floatBoards) {
          if (kind > 1) throw Error('Only projected wood is supported in ' + name);
          continue;
        }
        for (const coord of uv[i]) {
          if (!(coord >= 0 && coord <= 16)) throw Error('Bad UV ' + name + ': ' + uv[i]);
          p = buf.writeUInt16BE(Math.round(coord * 1024), p);
        }
      }
    }
    console.log(name, quads.length, 'quads');
    parts.push(buf);
  }
  fs.mkdirSync(directory, { recursive: true });
  const compressed = zlib.gzipSync(Buffer.concat(parts), { level: 9 });
  fs.writeFileSync(directory + '/meshes.bin.gz', compressed);
};
