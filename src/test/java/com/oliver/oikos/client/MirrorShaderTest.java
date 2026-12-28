package com.oliver.oikos.client;

import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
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

    private static final String LIGHTED = """
            #version 330 compatibility
            in vec2 texCoord;
            float oikosLightAt(vec3 point, vec3 normal) { return 0.0; }
            void main() {
                vec3 playerPos = vertexPos;
                float smoothnessD = 1.0, materialMask = 245.0 / 255.0;
                DoLighting(color);
                gl_FragData[0] = color;
                gl_FragData[1] = vec4(smoothnessD, materialMask, 0.0, 0.0);
            }
            """;

    @Test
    void localSamplesReplaceOnlyCoveredPlatePixelsAfterLighting() {
        for (String pass : List.of("gbuffers_terrain", "gbuffers_terrain_cutout")) {
            String patched = MirrorShader.adaptFragment(pass, LIGHTED);
            assertTrue(patched.contains("uniform sampler2D oikosMirrorRoom;"));
            assertTrue(patched.contains("greaterThan(texCoord, oikosSilverBounds.xy)"));
            assertTrue(patched.contains("lessThan(texCoord, oikosSilverBounds.zw)"));
            assertTrue(patched.contains("abs(local.z) < 0.016"));
            int valid = patched.indexOf("room.a > 0.5");
            assertTrue(valid > patched.indexOf("DoLighting(color)"));
            assertTrue(valid < patched.indexOf("materialMask = 0.0"));
            assertTrue(valid < patched.indexOf("smoothnessD = 0.0"));
            assertTrue(patched.indexOf("materialMask = 0.0") < patched.indexOf("gl_FragData[0]"));
            assertSame(patched, MirrorShader.adaptFragment(pass, patched));
        }
    }

    @Test
    void unknownSourcesAndPassesKeepTheirOwnMaterial() {
        assertNull(MirrorShader.adaptFragment("gbuffers_terrain", null));
        for (String pass : List.of("gbuffers_entities", "gbuffers_water", "shadow", "deferred")) {
            assertSame(LIGHTED, MirrorShader.adaptFragment(pass, LIGHTED));
        }
        for (String marker : List.of("oikosLightAt(", "in vec2 texCoord;", "vec3 playerPos =",
                "float smoothnessD =", "materialMask =", "void main()", "gl_FragData[0] = color;")) {
            String foreign = LIGHTED.replace(marker, "");
            assertSame(foreign, MirrorShader.adaptFragment("gbuffers_terrain", foreign));
        }
        String ambiguous = LIGHTED + LIGHTED;
        assertSame(ambiguous, MirrorShader.adaptFragment("gbuffers_terrain", ambiguous));
    }

    @Test
    void centreUsesTheExactMeshPlaneEvenOnRecessedPanels() {
        var origin = new BlockPos(-133, 64, 237);
        for (Direction front : Direction.Type.HORIZONTAL) for (int inset = 0; inset < 8; inset++) {
            var fromBack = Vec3d.ofCenter(origin).offset(front, -.5);
            var expected = fromBack.offset(front, 2 / 64.0 - inset / 8.0);
            assertEquals(expected, MirrorScene.centre(origin, front, inset));
        }
    }

    @Test
    void daylightDropsInsideAtNightAndUnderCloudCover() {
        assertEquals(1f, MirrorSurface.daylight(0, 0));
        assertTrue(MirrorSurface.daylight(.5f, 0) < .1f);
        assertTrue(MirrorSurface.daylight(0, 1) < MirrorSurface.daylight(0, 0));
    }

    @Test
    void areaBudgetPreservesLargeFacesAndDegenerateTriangleQuads() {
        int one = Float.floatToIntBits(1);
        int[] face = {0,0,0, one,0,0, one,one,0, 0,one,0};
        assertEquals(2f, MirrorMesh.twiceArea(face, 3));
        face[9] = one;
        assertEquals(1f, MirrorMesh.twiceArea(face, 3));
    }
}
