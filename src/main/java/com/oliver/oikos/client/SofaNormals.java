package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;

/**
 * Sodium 0.5 has no normal on ChunkVertexEncoder.Vertex. During a single silk
 * emission, retain the four source normals in Indium's actual buffer order
 * until Iris serialises those same vertices. No atlas or world state is cached.
 */
public final class SofaNormals {
    public interface Context {
        SofaNormals oikos$sofaNormals();
    }

    private static final ThreadLocal<SofaNormals> CURRENT = new ThreadLocal<>();
    private final int[] ordered = new int[4];
    private QuadView fabric;
    private int count, mask, cursor;

    void emit(QuadEmitter emitter) {
        // Indium buffers synchronously. A nested emitter must never inherit the
        // previous quad, even if a transform cancels a draw or throws.
        if (fabric != null) {
            mask = 0;
            emitter.emit();
            return;
        }
        var previous = CURRENT.get();
        fabric = emitter;
        count = mask = cursor = 0;
        try {
            CURRENT.set(this);
            emitter.emit();
        } finally {
            fabric = null;
            CURRENT.set(previous);
        }
    }

    public void capture(Object quad, int vertex) {
        if (fabric == null || quad != fabric || count >= 4 || vertex < 0 || vertex >= 4) return;
        if (!fabric.hasNormal(vertex)) return;
        float x = fabric.normalX(vertex), y = fabric.normalY(vertex), z = fabric.normalZ(vertex);
        float length2 = x*x + y*y + z*z;
        if (!(length2 > .9f && length2 < 1.1f)) return;
        // Same signed XYZ byte layout as Iris NormI8. The authoring format
        // already uses signed bytes, so round back to the nearest sample.
        ordered[count++] = (Math.round(x * 127) & 255) | ((Math.round(y * 127) & 255) << 8)
                | ((Math.round(z * 127) & 255) << 16);
        mask |= 1 << vertex;
    }

    /** Missing, incomplete or reordered-by-an-unknown-transform data stays flat. */
    public static int next(int face) {
        var state = CURRENT.get();
        if (state == null || state.mask != 15 || state.cursor >= 4) return face;
        return state.ordered[state.cursor++];
    }
}
