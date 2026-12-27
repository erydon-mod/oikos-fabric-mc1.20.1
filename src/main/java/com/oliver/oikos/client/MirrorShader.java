package com.oliver.oikos.client;

import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

import java.util.regex.Pattern;

/** Share ERYDON's opaque Silver Gloss pass on just the mirror plate. */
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
}
