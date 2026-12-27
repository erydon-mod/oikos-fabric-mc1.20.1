package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.Direction;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Shared OIK1 loader. Orient first, then project every board onto the Synapheia grid. */
class FurnitureMeshes {
    static final int WOOD = 0, INLAY = 1, PALETTE = 2, GLASS = 3, BRASS = 4;
    final Renderer renderer;
    final Sprite palette, brass;
    private final Map<String, Mesh[]> groups = new HashMap<>();

    FurnitureMeshes(Renderer renderer, String asset, Sprite palette) {
        this(renderer, asset, palette, null);
    }

    // Optional finishes follow the five built-in materials in the OIK1 table.
    record Finish(Sprite sprite, RenderMaterial material) {}

    FurnitureMeshes(Renderer renderer, String asset, Sprite palette, Sprite brass, Finish... finishes) {
        this.renderer = renderer;
        this.palette = palette;
        this.brass = brass;
        RenderMaterial solid = renderer.materialFinder().blendMode(BlendMode.SOLID).find();
        RenderMaterial translucent = renderer.materialFinder().blendMode(BlendMode.TRANSLUCENT).find();
        MeshBuilder[] builders = new MeshBuilder[4];
        for (int i = 0; i < 4; i++) builders[i] = renderer.meshBuilder();

        // OIK1 uses fixed point coordinates, 1/256 of a native texel for
        // positions and 1/1024 of a model UV unit for textures.
        try (var file = FurnitureMeshes.class.getResourceAsStream(asset)) {
            if (file == null) throw new IOException("Missing " + asset);
            try (var input = new DataInputStream(new BufferedInputStream(new GZIPInputStream(file)))) {
                if (input.readInt() != 0x4f494b31) throw new IOException("Unknown furniture mesh version");
                int count = input.readUnsignedShort();
                for (int group = 0; group < count; group++) {
                    String name = input.readUTF();
                    int faces = input.readUnsignedShort();
                    // Item icons use only the unrotated mesh. Keep legacy furniture
                    // orientation rules untouched for groups outside the finish table.
                    boolean icon = finishes.length != 0 && name.endsWith("/icon");
                    var emitters = new QuadEmitter[4];
                    for (int i = 0; i < 4; i++) emitters[i] = builders[i].getEmitter();
                    for (int j = 0; j < faces; j++) {
                        int kind = input.readUnsignedByte();
                        Sprite material = kind == BRASS ? brass : palette;
                        RenderMaterial surface = kind == GLASS ? translucent : solid;
                        if (kind > BRASS) {
                            int index = kind - BRASS - 1;
                            if (index >= finishes.length) throw new IOException("Unknown finish in " + name);
                            material = finishes[index].sprite();
                            surface = finishes[index].material();
                        }
                        if (material == null && kind >= PALETTE) {
                            throw new IOException("Unknown material in " + name);
                        }
                        for (int i = 3; i >= 0; i--) {
                            // Left to right on the north face is decreasing X.
                            float x = 1 - input.readShort() / 16384f;
                            float y = input.readShort() / 16384f;
                            float z = input.readShort() / 16384f;
                            float u = input.readUnsignedShort() / 1024f;
                            float v = input.readUnsignedShort() / 1024f;
                            if (kind >= PALETTE) {
                                u = material.getFrameU(u);
                                v = material.getFrameV(v);
                            }
                            emitters[Direction.NORTH.getHorizontal()].pos(i, x, y, z).uv(i, u, v);
                            if (icon) continue;
                            emitters[Direction.EAST.getHorizontal()].pos(i, 1-z, y, x).uv(i, u, v);
                            emitters[Direction.SOUTH.getHorizontal()].pos(i, 1-x, y, 1-z).uv(i, u, v);
                            emitters[Direction.WEST.getHorizontal()].pos(i, z, y, 1-x).uv(i, u, v);
                        }
                        for (QuadEmitter out : emitters) {
                            if (icon && out != emitters[Direction.NORTH.getHorizontal()]) continue;
                            finishFace(out, kind < PALETTE);
                            if (surface.emissive()) out.lightmap(0xf000f0, 0xf000f0, 0xf000f0, 0xf000f0);
                            out.color(-1, -1, -1, -1).colorIndex(-1).tag(kind).material(surface).emit();
                        }
                    }
                    Mesh[] baked = new Mesh[4];
                    for (int i = 0; i < 4; i++) baked[i] = builders[i].build();
                    if (groups.put(name, baked) != null) throw new IOException("Duplicate furniture part " + name);
                }
                if (input.read() != -1) throw new IOException("Trailing data in " + asset);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    // Orient and size a board first. Its light face determines which world
    // plane carries its texture, including the reveals on a recessed panel.
    static void finishFace(QuadEmitter out, boolean wood) {
        if (wood) {
            Direction face = out.lightFace();
            for (int i = 0; i < 4; i++) {
                out.uv(i, Synapheia.u(face, out.x(i), out.z(i)) * 16,
                        Synapheia.v(face, out.y(i), out.z(i)) * 16);
            }
        }
        var normal = out.faceNormal();
        for (int i = 0; i < 4; i++) out.normal(i, normal.x(), normal.y(), normal.z());
    }

    Mesh[] group(String name) {
        Mesh[] group = groups.get(name);
        if (group == null) throw new IllegalArgumentException("Missing furniture part " + name);
        return group;
    }
}
