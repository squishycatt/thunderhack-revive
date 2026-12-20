package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.shaders.Program;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thunder.hack.utility.render.shaders.satin.impl.SamplerAccess;

@Mixin(EffectInstance.class)
public abstract class JsonEffectGlShaderMixin implements SamplerAccess {

    @WrapOperation(at = @At(value = "INVOKE", target = "net/minecraft/util/Identifier.ofVanilla (Ljava/lang/String;)Lnet/minecraft/util/Identifier;", ordinal = 0), method = "<init>")
    Identifier constructProgramIdentifier(String arg, Operation<Identifier> original, ResourceProvider unused, String id) {
        if (!id.contains(":")) {
            return original.call(arg);
        }
        Identifier split = Identifier.parse(id);
        return Identifier.fromNamespaceAndPath(split.getNamespace(), "shaders/program/" + split.getPath() + ".json");
    }

    @WrapOperation(at = @At(value = "INVOKE", target = "net/minecraft/util/Identifier.ofVanilla (Ljava/lang/String;)Lnet/minecraft/util/Identifier;", ordinal = 0), method = "getOrCreate")
    private static Identifier constructProgramIdentifier(String arg, Operation<Identifier> original, ResourceProvider unused, Program.Type shaderType, String id) {
        if (!arg.contains(":")) {
            return original.call(arg);
        }
        Identifier split = Identifier.parse(id);
        return Identifier.fromNamespaceAndPath(split.getNamespace(), "shaders/program/" + split.getPath() + shaderType.getExtension());
    }
}
