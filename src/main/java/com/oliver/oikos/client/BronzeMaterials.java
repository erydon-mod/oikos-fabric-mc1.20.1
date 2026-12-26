package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;

import java.util.regex.Pattern;

/** Oikos sprites that can participate in ERYDON's metal atlas, at atlas upload only. */
public final class BronzeMaterials {
    private static final Pattern BINDING = Pattern.compile("block/(?:leather|alum_tawed)/[0-9]+");

    private BronzeMaterials() {}

    public static String classification(String namespace, String path) {
        if (!Oikos.MOD_ID.equals(namespace)) return null;
        return switch (path) {
            case "block/cabinet/brass", "block/chair/gilt", "block/door_pull" -> "block/cover_bronze_gloss";
            // Embedded leaf uses the original per-pixel specular mask, just like a bronze inlay.
            default -> BINDING.matcher(path).matches() ? "block/oikos_block_bronzetrim" : null;
        };
    }
}
