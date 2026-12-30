// LightGrid packs the local 3D index, light records and references into one
// nearest-filtered RGBA32F texture. Only surfaces in occupied cells trace rays.
uniform sampler2D oikosLightGrid;
uniform vec4 oikosLightView;
uniform vec4 oikosCandleChange;
uniform float oikosIntensity;

vec4 oikosFetch(int address) {
    return texelFetch(oikosLightGrid, ivec2(address % 1024, address / 1024), 0);
}

// A wine strip spans one case. Keep the light inside the half-block
// housing, independent of glass position, with no neighbour or shadow reads.
float oikosWineStrip(float facing, vec3 ray, vec3 surfaceNormal) {
    vec2 front = facing < 1.5 ? vec2(0.0, 1.0) : facing < 2.5 ? vec2(-1.0, 0.0)
               : facing < 3.5 ? vec2(0.0, -1.0) : vec2(1.0, 0.0);
    float side = dot(ray.xz, vec2(front.y, -front.x));
    float depth = dot(ray.xz, front);
    float drop = -ray.y;
    if (abs(side) >= 0.5 || depth >= 2.5/64.0 || depth <= -29.5/64.0
            || drop <= -2.0/64.0 || drop >= 60.0/64.0) return 0.0;

    // The nearest point on the line sits directly above this column of bottles.
    // Soft reflected light keeps the corks and vertical labels visible.
    vec3 toStrip = vec3(-front.x * depth, drop, -front.y * depth);
    float facingStrip = max(0.0, dot(surfaceNormal, toStrip)) * inversesqrt(0.008 + dot(toStrip, toStrip));
    float fade = smoothstep(-2.0/64.0, 0.0, drop) * (1.0 - smoothstep(0.89, 60.0/64.0, drop));
    return fade * (0.95 + 0.85 * facingStrip) / (1.0 + drop * drop + 2.4 * depth * depth);
}

float oikosPictureWash(int address, vec3 point, vec3 surfaceNormal, bool wax) {
    vec4 emitter = oikosFetch(address);
    vec3 ray = point - emitter.xyz;
    if (emitter.w < 0.0) return oikosWineStrip(-emitter.w, ray, surfaceNormal);
    vec4 cone = oikosFetch(address + 1);
    bool candle = cone.w < 0.0;
    float drop = sign(cone.y) * ray.y;
    float reach = abs(cone.y);
    float range2 = dot(ray, ray);
    if (candle ? range2 >= reach * reach : dot(ray.xz, ray.xz) > 12.25) return 0.0;
    vec4 optics = oikosFetch(address + 5);
    bool aimed = drop > 0.0 && drop < reach;
    if (!candle && !aimed && optics.y <= 0.0) return 0.0;
    int extra = int(emitter.w) / 16;
    float tag = emitter.w - float(extra * 16);
    bool picture = tag < 5.0;
    bool wall = tag < 9.0;
    float facing = mod(floor(tag) - 1.0, 4.0);
    vec2 front = facing < 0.5 ? vec2(0.0, 1.0) : facing < 1.5 ? vec2(-1.0, 0.0)
               : facing < 2.5 ? vec2(0.0, -1.0) : vec2(1.0, 0.0);
    if (!wall && fract(tag) > 0.25) front = vec2(front.x - front.y, front.x + front.y) * 0.70710678;
    float depth = dot(ray.xz, front);
    float side = dot(ray.xz, vec2(front.y, -front.x));
    float wallDepth = 2.0 * fract(tag);
    if (wall && depth < -wallDepth - 0.001) return 0.0;

    float beam = 0.0;
    float spill = 0.0;
    vec3 offset = vec3(0.0);
    if (candle) {
        // Keep one weighted shadow ray per pair or wheel. The light grid
        // supplies the steady output of the group, independent of distance.
        float r2 = cone.x * cone.x;
        float base = range2 + r2 + cone.z;
        if (wall) {
            float delta = 2.0 * cone.x * side;
            offset.xz = vec2(front.y, -front.x) * (cone.x * delta / base);
        } else {
            float denom = sqrt(base * base - 4.0 * r2 * dot(ray.xz, ray.xz));
            offset.xz = ray.xz * (2.0 * r2 / (base + denom));
        }
        beam = -cone.w * (1.0 + dot(optics, oikosCandleChange));
        ray -= offset;
    } else if (picture) {
        // Preserve the Georgian hood's asymmetric penumbra.
        // Trace from the nearest part of the bulb row. The centre of a
        // large shade would otherwise shadow its own outer lamps in niches.
        float shift = clamp(side, -optics.x, optics.x);
        offset.xz = vec2(front.y, -front.x) * shift;
        ray -= offset;
        float width = min(1.65, 0.32 + 0.67 * drop);
        float lateral = abs(side - shift);
        if (depth >= 0.38 || lateral >= width) return 0.0;
        beam = 1.0 - smoothstep(0.32, 1.0, lateral / width);
        beam *= smoothstep(0.0, 0.055 + 0.46 * max(0.0, -depth), drop);
        beam *= 1.0 - smoothstep(-0.08 - 0.10 * min(drop, 2.0), 0.38, depth);
    } else if (optics.y == 0.0 && optics.z > 0.0) {
        // Focused downlight. Keep the full 20 degree cutoff and a clear
        // central pool at floor height, then fade over the last four metres.
        float radius2 = dot(ray.xz, ray.xz) * cone.z * cone.z;
        if (radius2 >= drop * drop) return 0.0;
        beam = optics.z * (1.0 - smoothstep(0.60, 1.0, sqrt(radius2) / drop));
    } else {
        // A long opening casts a strip, including at short working distances.
        float shift = clamp(side, -optics.x, optics.x);
        // Twin opaque fittings select the nearer aperture. A single shadow ray
        // follows the actual bar or lamp head, keeping the unlit gap between.
        if (optics.y == 0.0 && optics.w > 0.0) {
            float rail = depth < 0.0 ? -optics.w : optics.w;
            offset.xz = front * rail;
            depth -= rail;
        } else if (optics.y == 0.0 && optics.w < 0.0) {
            shift = side < 0.0 ? optics.w : -optics.w;
        }
        offset.xz += vec2(front.y, -front.x) * shift;
        side -= shift;
        ray -= offset;
        float tilt = inversesqrt(1.0 + cone.x * cone.x);
        float axial = (drop + cone.x * depth) * tilt;
        vec2 across = vec2(side, (depth - cone.x * drop) * tilt) * cone.zw;
        float radius2 = dot(across, across);
        if (aimed && axial > 0.0 && radius2 < axial * axial) {
            beam = 1.0 - smoothstep(0.27, 1.0, sqrt(radius2) / axial);
            beam *= 1.0 - smoothstep(9.0, 12.25, dot(point.xz - emitter.xz, point.xz - emitter.xz));
        }
        // Only translucent bowls and fabric shades emit through the body. Share the shadow
        // ray with the main beam and move it towards the diffuser for spill.
        if (optics.y > 0.0) {
            vec3 delta = ray - vec3(0.0, optics.w, 0.0);
            float d2 = dot(delta, delta) / (optics.y * optics.y);
            spill = optics.z * (1.0 - smoothstep(0.06, 1.0, d2)) / (1.0 + 4.0 * d2);
            offset.y = optics.w * spill / max(0.0001, spill + beam);
            ray.y -= offset.y;
        }
        if (beam + spill <= 0.0) return 0.0;
    }

    // All main beams share the spotlight curve. Measure from the aperture
    // along the vertical for directed light and radially for candle groups.
    float distanceAlongBeam = candle ? sqrt(range2) : drop;
    beam *= 1.0 - smoothstep(0.5 * reach, reach, distanceAlongBeam);

    // Test the segment to the receiver, allowing contact at its near face.
    vec4 xBox = oikosFetch(address + 2);
    if (xBox.x != 0.0) {
        vec3 invRay = (step(vec3(0.0), ray) * 2.0 - 1.0) / max(abs(ray), vec3(0.00001));
        // Four nearest blockers live in the original record. Contiguous
        // batches follow the optics texel only when the room needs them.
        for (int batch = 0; batch <= extra; ++batch) {
            int at = batch == 0 ? address + 2 : address + 3 + 3 * batch;
            if (batch > 0) xBox = oikosFetch(at);
            vec4 yBox = oikosFetch(at + 1);
            vec4 zBox = oikosFetch(at + 2);
            for (int i = 0; i < 4; ++i) {
                vec3 bounds = vec3(abs(xBox[i]), yBox[i], zBox[i]);
                if (bounds.x == 0.0) break;
                // The high endpoint uses codes 1..4096, including +8.
                // Subtract one before splitting the two 12-bit coordinates.
                bounds -= 1.0;
                vec3 a = (floor(bounds / 4096.0) / 256.0 - 8.0 - offset) * invRay;
                vec3 b = ((mod(bounds, 4096.0) + 1.0) / 256.0 - 8.0 - offset) * invRay;
                vec3 entry = min(a, b);
                vec3 exitAt = max(a, b);
                // The packed bounds round out by up to one unit. Allow for the
                // error on each axis so a nearby ceiling or desktop lights itself.
                if (any(greaterThanEqual(entry, vec3(1.0) - abs(invRay) * 0.0043))) continue;
                float enter = max(entry.x, max(entry.y, entry.z));
                float leave = min(exitAt.x, min(exitAt.y, exitAt.z));
                enter = max(0.0, enter);
                leave = min(leave, 1.0);
                if (enter >= leave) continue;
                if (xBox[i] >= 0.0) return 0.0;
                // Tilted blinds have gaps centred at each eighth of a block.
                // The whole ray segment must stay inside the same gap. The
                // grid origin is integral, so the phase survives camera moves.
                float sourceY = emitter.y + offset.y;
                vec2 pitch = (sourceY + ray.y * vec2(enter, leave)) * 8.0;
                float gap = floor(min(pitch.x, pitch.y) + 0.25);
                if (max(pitch.x, pitch.y) > gap + 0.25) return 0.0;
            }
        }
    }
    // Scattering through thin wax softens the entire taper. Keep shadows
    // and distance falloff, without a dark terminator on the reverse face.
    if (wax) return (candle ? 0.34 : 0.7) * beam + 0.48 * spill;
    float cosine = max(0.0, dot(surfaceNormal, -normalize(ray)));
    float incidence = smoothstep(0.0, 0.12, cosine)
        * mix(1.0, cosine, 0.28 + OIKOS_DIRECTIONAL * 0.035);
    if (candle) return beam * smoothstep(0.0, 0.1, cosine) * (0.52 + 0.48 * cosine);
    return (picture ? 3.8 : 1.85) * beam * incidence
        + spill * smoothstep(0.0, 0.04, cosine) * (0.62 + 0.38 * cosine);
}

float oikosLightAt(vec3 eyeRelative, vec3 surfaceNormal) {
    if (oikosLightView.w < 0.5 || textureSize(oikosLightGrid, 0).x != 1024) return 0.0;
    vec3 point = oikosLightView.xyz + eyeRelative;
    ivec3 cell = ivec3(floor(point * 0.4));
    if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, ivec3(32)))) return 0.0;
    vec2 header = oikosFetch(cell.x + 32 * cell.y + 1024 * cell.z).xy;
    int count = int(min(header.y, oikosLightView.w));
    if (count == 0) return 0.0;
    bool wax = OIKOS_WAX;
    float wash = 0.0;
    for (int i = 0; i < count; i += 4) {
        ivec4 lamps = ivec4(oikosFetch(int(header.x) + i / 4));
        for (int j = 0; j < 4; j++) {
            if (i + j >= count) break;
            wash += oikosPictureWash(lamps[j], point, surfaceNormal, wax);
        }
        if (wash >= 3.5) break;
    }
    // Keep a bounded early-out independent of the user's dimmer setting.
    return min(wash, 3.5) * (1.5 * oikosIntensity) * (1.0 - smoothstep(900.0, 1024.0, dot(eyeRelative, eyeRelative)));
}
