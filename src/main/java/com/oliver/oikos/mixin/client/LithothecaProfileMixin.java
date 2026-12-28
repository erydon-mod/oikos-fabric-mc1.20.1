package com.oliver.oikos.mixin.client;

import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Supply an in-memory default to the catalogue builder. User imports always take precedence.
 * The versioned interchange reader and its package-private record belong to Lithotheca. */
@Pseudo
@Mixin(targets = "com.oliver.lithotheca.catalogue.CatalogueProfiles", remap = false)
abstract class LithothecaProfileMixin {
    @Unique private static volatile Object melia$defaults;

    @Inject(method = "activeProfiles", at = @At("RETURN"), cancellable = true)
    private static void melia$profile(CallbackInfoReturnable<Map<String, Object>> result) {
        if (result.getReturnValue().containsKey("oikos")) return;
        if (melia$defaults == null) {
            try (var stream = Objects.requireNonNull(com.oliver.oikos.Oikos.class
                    .getResourceAsStream("/assets/oikos/lithotheca.json"))) {
                var reader = Class.forName("com.oliver.lithotheca.catalogue.CatalogueProfile")
                        .getDeclaredMethod("read", byte[].class);
                reader.setAccessible(true);
                melia$defaults = reader.invoke(null, stream.readAllBytes());
            } catch (IOException | ReflectiveOperationException | RuntimeException error) {
                LoggerFactory.getLogger("oikos").warn("Could not load the Melia catalogue", error);
                return;
            }
        }
        var profiles = new HashMap<>(result.getReturnValue());
        profiles.put("oikos", melia$defaults);
        result.setReturnValue(Map.copyOf(profiles));
    }
}
