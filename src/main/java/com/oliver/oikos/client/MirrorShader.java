package com.oliver.oikos.client;

import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

import java.util.regex.Pattern;

/** Local reflection for mirror plates with ERYDON's Silver Gloss as an optional fallback. */
public final class MirrorShader {
    static final String UNIFORM = "oikosSilverBounds";
    private static final Identifier SILVER = new Identifier("oikos", "block/bedroom/silver");
    private static final Pattern MATERIAL = Pattern.compile(
            "(?m)^[ \\t]*mat\\s*=\\s*int\\s*\\(\\s*mc_Entity\\.x\\s*\\+\\s*0\\.5f?\\s*\\)\\s*;");
    private static final Pattern COATING = Pattern.compile(
            "materialMask\\s*=\\s*OSIEBCA\\s*\\*\\s*\\(\\s*mat\\s*==\\s*12061\\s*\\?\\s*245\\.0f?\\s*:\\s*242\\.0f?\\s*\\)\\s*;");
    private static volatile Vector4f bounds = new Vector4f();

    private MirrorShader() {}

    // A reload can move or remove the sprite. Never coat the missing-texture atlas entry.
    static void silver(Sprite sprite) {
        bounds = SILVER.equals(sprite.getContents().getId())
                ? new Vector4f(sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV())
                : new Vector4f();
    }

    static Vector4f bounds() {
        return bounds;
    }

    // Test the quad midpoint before CTM/POM adjusts it. The flat material varying
    // reaches both ERYDON's conductor exclusion and the mask-245 reflection branch.
    public static String adaptVertex(String pass, String vertex, String fragment) {
        if (!("gbuffers_terrain".equals(pass) || "gbuffers_terrain_cutout".equals(pass))
                || vertex == null || fragment == null || vertex.contains(UNIFORM)
                || !COATING.matcher(fragment).find()) return vertex;
        int declaration = vertex.indexOf("flat out int mat;");
        int midpoint = vertex.indexOf("midCoord = (gl_TextureMatrix[0] * mc_midTexCoord).st;");
        var material = MATERIAL.matcher(vertex);
        if (declaration < 0 || midpoint < declaration || !material.find() || midpoint > material.start()) return vertex;
        int insertion = material.end();
        if (material.find()) return vertex;

        if ("gbuffers_terrain".equals(pass)) {
            LoggerFactory.getLogger(MirrorShader.class).info("[oikos] Mirrors use ERYDON Silver Gloss");
        }
        return vertex.substring(0, declaration) + "uniform vec4 " + UNIFORM + ";\n"
                + vertex.substring(declaration, insertion) + """

                    if (all(greaterThan(midCoord, oikosSilverBounds.xy))
                            && all(lessThan(midCoord, oikosSilverBounds.zw))) mat = 12061;
                """ + vertex.substring(insertion);
    }

    // Run after CU's terrain lighting but before it packs deferred material masks. Both the
    // lighting and the projection in a local sample are already evaluated on the other wall.
    // Let CU handle uncovered pixels (open sky, out of range), and never reflect the frame.
    public static String adaptFragment(String pass, String fragment) {
        if (!("gbuffers_terrain".equals(pass) || "gbuffers_terrain_cutout".equals(pass))
                || fragment == null || !fragment.contains("oikosLightAt(")
                || !fragment.contains("in vec2 texCoord;") || !fragment.contains("vec3 playerPos =")
                || !fragment.contains("float smoothnessD =") || !fragment.contains("materialMask =")
                || fragment.contains("oikosMirrorPlane")) return fragment;
        int main = fragment.indexOf("void main()");
        String write = "gl_FragData[0] = color;";
        int out = fragment.indexOf(write);
        if (main < 0 || out <= main || fragment.lastIndexOf(write) != out) return fragment;
        if (pass.equals("gbuffers_terrain")) {
            LoggerFactory.getLogger(MirrorShader.class).info("[oikos] Local mirror reflections enabled");
        }
        return fragment.substring(0, main) + """
                uniform vec4 oikosSilverBounds;
                uniform vec4 oikosMirrorPlane;
                uniform sampler2D oikosMirrorRoom;
                """ + fragment.substring(main, out) + """
                if (oikosMirrorPlane.w != 0.0 && all(greaterThan(texCoord, oikosSilverBounds.xy))
                        && all(lessThan(texCoord, oikosSilverBounds.zw))) {
                    vec3 delta = playerPos - oikosMirrorPlane.xyz;
                    vec3 local = oikosMirrorPlane.w > 0.0 ? delta : delta.zyx;
                    vec2 uv = local.xy / abs(oikosMirrorPlane.w) + 0.5;
                    if (abs(local.z) < 0.016 && all(lessThan(abs(uv - 0.5), vec2(0.5)))) {
                        vec4 room = textureLod(oikosMirrorRoom, uv, 0.0);
                        if (room.a > 0.5) {
                            color.rgb = room.rgb / room.a;
                            smoothnessD = 0.0;
                            materialMask = 0.0;
                        }
                    }
                }
                """ + fragment.substring(out);
    }
}
