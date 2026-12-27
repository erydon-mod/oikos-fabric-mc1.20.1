package com.oliver.oikos;

import org.jetbrains.annotations.Nullable;

/**
 * The local front axis controls the direction of shaded fittings. The model origin is measured
 * up from the floor of the cell. Aperture offsets and range use the artists' 64 units per block.
 */
public enum LightFixture {
    // ID, support, pivot Y, aperture delta Y and Z, forward slope, half angle, width/depth, signed range.
    // Positive ranges point up. The existing Georgian picture light keeps its shaped wall wash.
    GEORGIAN_PICTURE("georgian_picture_light", Mount.WALL, 46, -10, 30.5, -.45, 31, 1.44, -205),
    GEORGIAN_DESK("georgian_desk_lamp", Mount.DESK, 0, 27.558, 4.019, .2493, 38, 1.41, -65),
    GEORGIAN_TABLE("georgian_table_lamp", Mount.DESK, 0, 44.84, 0, 0, 56, 1, -102),
    GEORGIAN_WALL("georgian_wall_sconce", Mount.WALL, 42, 5.47, 6.37, -.08, 49, 1.26, 136),
    GEORGIAN_FLUSH("georgian_flush_ceiling_light", Mount.CEILING, 64, -16.762, 0, 0, 57, 1, -270),
    GEORGIAN_PENDANT("georgian_pendant_light", Mount.CEILING, 64, -37.87, 0, 0, 56, 1, 288),

    MODERN_PICTURE("modern_picture_light", Mount.WALL, 46, -9.672, 21.425, -.5317, 28, 1.76, -179),
    MODERN_DESK("modern_desk_lamp", Mount.DESK, 0, 18.238, 11.647, .2131, 42, 1.12, -68),
    MODERN_TABLE("modern_table_lamp", Mount.DESK, 0, 28.94, 0, 0, 61, 1, -90),
    MODERN_WALL("modern_wall_sconce", Mount.WALL, 46, -18.284, 9.302, -.0751, 34, 1.06, -176),
    MODERN_FLUSH("modern_flush_ceiling_light", Mount.CEILING, 64, -7.95, 0, 0, 52, 1, -288),
    MODERN_PENDANT("modern_pendant_light", Mount.CEILING, 64, -49.15, 0, 0, 31, 1.68, -265),

    GOTHIC_TABLE("gothic_table_lamp", Mount.DESK, 0, 29.5, 0, 0, 55, 1, -90),

    // Candle groups have no aim. Use the flame centre, half span, radius, falloff and output.
    GOTHIC_DESK("gothic_desk_lamp", Mount.DESK, 0, 38.25, 0, new Candle(0, 108, .17f, 3.8f)),
    GOTHIC_WALL("gothic_wall_sconce", Mount.WALL, 42, 15, 14.75, new Candle(11, 139, .18f, 3.2f)),
    GOTHIC_PENDANT("gothic_pendant_light", Mount.CEILING, 64, -36, 0, new Candle(31.92, 222, .62f, 4.8f));

    public enum Mount { WALL, DESK, CEILING }

    public final String id;
    public final Mount mount;
    public final double mountY, sourceY, sourceDepth;
    public final float slope, reach, spread, aspect;
    public record Candle(double halfSpan, int radius, float softness, float power) {}
    @Nullable public final Candle flames;

    LightFixture(String id, Mount mount, double pivot, double dy, double dz, double slope,
                 int halfAngle, double aspect, int signedRange) {
        this(id, mount, pivot, dy, dz, slope, halfAngle, aspect, signedRange, null);
    }

    LightFixture(String id, Mount mount, double pivot, double dy, double dz, Candle candle) {
        this(id, mount, pivot, dy, dz, 0, 0, 0, candle.radius, candle);
    }

    LightFixture(String id, Mount mount, double pivot, double dy, double dz, double slope,
                 int halfAngle, double aspect, int signedRange, @Nullable Candle candle) {
        this.id = id;
        this.mount = mount;
        this.mountY = pivot;
        this.sourceY = pivot + dy;
        this.sourceDepth = (mount == Mount.WALL ? 0 : 32) + dz;
        this.slope = (float) slope;
        this.reach = signedRange / 64f;
        this.spread = (float) Math.tan(Math.toRadians(halfAngle));
        this.aspect = (float) aspect;
        this.flames = candle;
    }

    public boolean picture() {
        return this == MODERN_PICTURE || this == GEORGIAN_PICTURE;
    }

    public boolean pendant() {
        return this == MODERN_PENDANT || this == GEORGIAN_PENDANT || this == GOTHIC_PENDANT;
    }

    @Nullable
    public static LightFixture fromId(String id) {
        for (var fixture : values()) if (fixture.id.equals(id)) return fixture;
        return null;
    }
}
