package com.oliver.oikos.mixin.client;

import com.oliver.oikos.client.PictureLightShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Compose with Erydon’s material transforms before Iris stores the expanded program. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.programs.ProgramSet", priority = 900, remap = false)
abstract class PictureLightProgramMixin {
    @ModifyArgs(method = "readProgramSource(Lnet/irisshaders/iris/shaderpack/include/AbsolutePackPath;"
            + "Ljava/util/function/Function;Ljava/lang/String;Lnet/irisshaders/iris/shaderpack/programs/ProgramSet;"
            + "Lnet/irisshaders/iris/shaderpack/properties/ShaderProperties;Lnet/irisshaders/iris/gl/blending/BlendModeOverride;"
            + "Z)Lnet/irisshaders/iris/shaderpack/programs/ProgramSource;", require = 0, remap = false,
            at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/shaderpack/programs/ProgramSource;<init>("
                    + "Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;"
                    + "Lnet/irisshaders/iris/shaderpack/programs/ProgramSet;Lnet/irisshaders/iris/shaderpack/properties/ShaderProperties;"
                    + "Lnet/irisshaders/iris/gl/blending/BlendModeOverride;)V"))
    private static void oikos$pictureLight(Args args) {
        String fragment = args.get(5);
        String patched = PictureLightShader.adapt(args.get(0), fragment, args.get(6));
        if (patched != fragment) args.set(5, patched);
    }
}
