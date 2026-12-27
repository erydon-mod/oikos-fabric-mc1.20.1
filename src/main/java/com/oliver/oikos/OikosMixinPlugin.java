package com.oliver.oikos;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Load only the compatibility hooks for the installed mods and distribution. */
public final class OikosMixinPlugin implements IMixinConfigPlugin {
    private boolean common;

    @Override
    public void onLoad(String mixinPackage) {
        common = mixinPackage.equals("com.oliver.oikos.mixin.cabinet");
    }

    @Override
    public List<String> getMixins() {
        var loader = FabricLoader.getInstance();
        if (common) {
            var axiom = loader.getModContainer("axiom");
            if (axiom.isEmpty()) return List.of();
            String packet = "com/moulberry/axiom/packets/AxiomServerboundSetBuffer";
            if (axiom.get().findPath(packet + "$SetBlockBufferChunkProcessHandler.class").isPresent()) {
                return List.of("AxiomStackMixin");
            }
            return axiom.get().findPath(packet + ".class").isPresent() ? List.of("AxiomLegacyStackMixin") : List.of();
        }
        var hooks = new ArrayList<String>();
        if (loader.getModContainer("erydon").flatMap(mod ->
                mod.findPath("com/oliver/erydon/client/pom/MetallicLookupTexture.class")).isPresent()) {
            hooks.add("ErydonBronzeMixin");
        }
        // Only instrument the known Iris uniform and in-memory program APIs.
        if (supportsPictureLights()) {
            hooks.addAll(List.of("PictureLightWorldMixin", "PictureLightProgramMixin",
                    "PictureLightUniformMixin", "PictureLightSamplerMixin"));
            if (loader.isModLoaded("erydon")) hooks.add("MirrorProgramMixin");
        }
        if (loader.isModLoaded("indium")) return hooks;
        boolean supported = loader.getModContainer("sodium").map(mod ->
                mod.getMetadata().getVersion().getFriendlyString().equals("0.5.13+mc1.20.1")).orElse(false);
        if (supported) hooks.addAll(List.of("SodiumCabinetMixin", "SodiumMeshingMixin", "SodiumGlassMixin"));
        return hooks;
    }

    /** Gate both the Iris hooks and the client chunk index on the same API version. */
    public static boolean supportsPictureLights() {
        return FabricLoader.getInstance().getModContainer("iris").map(mod ->
                mod.getMetadata().getVersion().getFriendlyString().equals("1.7.6+mc1.20.1")).orElse(false);
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> ours, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
