package com.oliver.oikos.client;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Client preference. The switch item carries no shader or machine-specific settings. */
final class LightingControl {
    static final int MIN = 25, MAX = 250;
    private static int saved = 100;

    static int fromTrack(double t) {
        return Math.max(MIN, Math.min(MAX, MIN + 5 * (int) Math.round(Math.max(0, Math.min(1, t)) * 45)));
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("melia-brightness.txt");
    }

    static void load() {
        try {
            if (Files.isRegularFile(path())) {
                int value = Integer.parseInt(Files.readString(path()).trim());
                PictureLighting.intensity = saved = Math.max(MIN, Math.min(MAX, value));
            }
        } catch (IOException | NumberFormatException err) {
            LoggerFactory.getLogger("oikos").warn("Could not read Melia brightness", err);
        }
    }

    static void save() {
        if (saved == PictureLighting.intensity) return;
        try {
            Files.writeString(path(), PictureLighting.intensity + "\n");
            saved = PictureLighting.intensity;
        } catch (IOException err) {
            LoggerFactory.getLogger("oikos").warn("Could not save Melia brightness", err);
        }
    }
}
