package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Bake the visible faces once per profile, sharing the result across both woods. */
final class PanellingMeshes extends FurnitureMeshes {
    private record Profile(Mesh source, Direction growth, int layers, boolean hideFront, boolean hideBack) {}
    private final Map<Profile, Mesh> profiles = new ConcurrentHashMap<>();

    PanellingMeshes(Renderer renderer) {
        super(renderer, "/assets/oikos/panelling/meshes.bin.gz", null);
    }

    Mesh sized(Mesh shape, Direction growth, int layers, boolean hideFront, boolean hideBack) {
        return profiles.computeIfAbsent(new Profile(shape, growth, layers, hideFront, hideBack), this::size);
    }

    // Preserve the first 2.5 texels of relief, including all the cornice and
    // dentils. Only the deeper cuts need compressing to fit two carved faces.
    private static float recess(float depth, int layers, boolean inlay) {
        float z = .25f - depth;
        if (layers >= 3 || z <= 2.5f / 64) return z;
        float scale = layers == 1 ? .21875f : .90625f;
        // Retain the veneer clearance after chunk vertex quantisation.
        return 2.5f / 64 + (z - 2.5f / 64) * scale - (inlay ? (1 - scale) / 1024 : 0);
    }

    private Mesh size(Profile key) {
        var builder = renderer.meshBuilder();
        var out = builder.getEmitter();
        int dx = key.growth.getOffsetX(), dz = key.growth.getOffsetZ();
        float thickness = key.layers / 8f;
        float[] depth = new float[4];
        key.source.forEach(q -> {
            int back = 0;
            for (int i = 0; i < 4; i++) {
                depth[i] = .5f + (q.x(i) - .5f) * dx + (q.z(i) - .5f) * dz;
                if (depth[i] == 0) back++;
            }
            if (back == 4) return; // Omit the template's flat backing.
            if (back == 2) {
                // Each return joins the two profiles with one quad. At each
                // rear corner, the adjacent front corner supplies its recess.
                out.copyFrom(q).nominalFace(null);
                for (int i = 0; i < 4; i++) {
                    boolean rear = depth[i] == 0;
                    int corner = rear ? (depth[(i+1)&3] == 0 ? (i+3)&3 : (i+1)&3) : i;
                    float inset = recess(depth[corner], key.layers, false);
                    float target = rear ? (key.hideBack ? 0 : inset) : thickness - (key.hideFront ? 0 : inset);
                    shift(q, out, i, i, target - depth[i], dx, dz);
                }
                finishFace(out, true);
                out.emit();
                return;
            }
            if (!key.hideFront) carve(q, out, depth, dx, dz, thickness, key.layers, false);
            if (!key.hideBack) carve(q, out, depth, dx, dz, thickness, key.layers, true);
        });
        return builder.build();
    }

    private static void carve(QuadView q, QuadEmitter out, float[] depth, int dx, int dz,
                              float thickness, int layers, boolean rear) {
        out.copyFrom(q).nominalFace(null);
        for (int i = 0; i < 4; i++) {
            float inset = recess(depth[i], layers, q.tag() == INLAY);
            float target = rear ? inset : thickness - inset;
            // Reverse the winding on reflection so both faces point outwards.
            shift(q, out, i, rear ? 3-i : i, target - depth[i], dx, dz);
        }
        finishFace(out, true);
        out.emit();
    }

    private static void shift(QuadView q, QuadEmitter out, int source, int dest, float delta, int dx, int dz) {
        out.pos(dest, q.x(source) + delta * dx, q.y(source), q.z(source) + delta * dz);
    }
}
