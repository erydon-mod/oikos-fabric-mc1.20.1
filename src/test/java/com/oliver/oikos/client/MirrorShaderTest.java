package com.oliver.oikos.client;

import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MirrorShaderTest {
    private static final String TERRAIN = """
            #version 330 compatibility
            flat out int mat;
            flat out vec2 midCoord;
            void main() {
                midCoord = (gl_TextureMatrix[0] * mc_midTexCoord).st;
                mat = int(mc_Entity.x + 0.5);
                erydonCtmPomApplyExactBounds(midCoord);
            }
            """;
    private static final String SILVER = "materialMask = OSIEBCA * (mat == 12061 ? 245.0 : 242.0);";

    @Test
    void selectSilverPerQuadBeforeThePomCorrection() {
        for (String pass : List.of("gbuffers_terrain", "gbuffers_terrain_cutout")) {
            String patched = MirrorShader.adaptVertex(pass, TERRAIN, SILVER);
            assertTrue(patched.startsWith("#version 330 compatibility\nuniform vec4 oikosSilverBounds;"));
            assertTrue(patched.contains("greaterThan(midCoord, oikosSilverBounds.xy)"));
            assertTrue(patched.contains("lessThan(midCoord, oikosSilverBounds.zw)"));
            assertTrue(patched.indexOf("mat = 12061;") > patched.indexOf("mat = int(mc_Entity.x"));
            assertTrue(patched.indexOf("mat = 12061;") < patched.indexOf("erydonCtmPomApplyExactBounds"));
            assertSame(patched, MirrorShader.adaptVertex(pass, patched, SILVER));
        }
    }

    @Test
    void leaveNativeMaterialAloneWithoutAnUnambiguousCompatiblePair() {
        String pass = "gbuffers_terrain";
        assertNull(MirrorShader.adaptVertex(pass, null, SILVER));
        assertSame(TERRAIN, MirrorShader.adaptVertex(pass, TERRAIN, null));
        assertSame(TERRAIN, MirrorShader.adaptVertex(pass, TERRAIN, SILVER.replace("245.0", "242.0")));
        assertSame(TERRAIN, MirrorShader.adaptVertex("gbuffers_water", TERRAIN, SILVER));
        for (String vertex : List.of(TERRAIN + TERRAIN, TERRAIN.replace("midCoord", "uv"),
                TERRAIN.replace("mc_Entity.x", "custom"), TERRAIN.replace("flat out int mat;", ""))) {
            assertSame(vertex, MirrorShader.adaptVertex(pass, vertex, SILVER));
        }
    }

    @Test
    void reloadUsesFreshAtlasCoordinatesAndNeverCoatsTheMissingSprite() {
        var atlas = new Identifier("minecraft", "textures/atlas/blocks.png");
        try (var plate = sprite("oikos:block/bedroom/silver"); var missing = sprite("minecraft:missingno")) {
            MirrorShader.silver(new Sprite(atlas, plate, 64, 32, 16, 0) {});
            assertEquals(new Vector4f(.25f, 0f, .5f, .5f), MirrorShader.bounds());
            MirrorShader.silver(new Sprite(atlas, plate, 32, 64, 0, 48) {});
            assertEquals(new Vector4f(0f, .75f, .5f, 1f), MirrorShader.bounds());
            MirrorShader.silver(new Sprite(atlas, missing, 32, 64, 0, 0) {});
            assertEquals(new Vector4f(), MirrorShader.bounds());
        }
    }

    private static SpriteContents sprite(String name) {
        return new SpriteContents(new Identifier(name), new SpriteDimensions(16, 16), new NativeImage(16, 16, false),
                AnimationResourceMetadata.EMPTY);
    }
}
