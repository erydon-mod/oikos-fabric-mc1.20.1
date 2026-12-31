package com.oliver.oikos;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaterPluginTest {
    @Test
    void theWaterHooksAreExclusiveToTheReviewedStackWithoutDaedalon() {
        String sodium = "0.5.13+mc1.20.1", indium = "1.0.36+mc1.20.1", iris = "1.7.6+mc1.20.1";
        assertEquals(List.of("IndiumSofaNormalsMixin", "IrisSofaNormalsMixin",
                        "IndiumWaterMixin", "IrisWaterIdsMixin", "IrisWaterVertexMixin", "IrisWaterProgramMixin"),
                OikosMixinPlugin.terrainHooks(sodium, indium, iris, false));
        assertEquals(List.of("IndiumSofaNormalsMixin", "IrisSofaNormalsMixin"),
                OikosMixinPlugin.terrainHooks(sodium, indium, iris, true));
        assertTrue(OikosMixinPlugin.terrainHooks(sodium, indium, null, false).isEmpty());
        assertTrue(OikosMixinPlugin.terrainHooks(null, null, null, false).isEmpty());
        assertTrue(OikosMixinPlugin.terrainHooks("0.5.12+mc1.20.1", indium, iris, false).isEmpty());
        assertTrue(OikosMixinPlugin.terrainHooks(sodium, "1.0.35+mc1.20.1", iris, false).isEmpty());
        assertTrue(OikosMixinPlugin.terrainHooks(sodium, indium, "1.7.5+mc1.20.1", false).isEmpty());
        assertEquals(List.of("SodiumCabinetMixin", "SodiumMeshingMixin", "SodiumGlassMixin"),
                OikosMixinPlugin.terrainHooks(sodium, null, iris, false));
    }
}
