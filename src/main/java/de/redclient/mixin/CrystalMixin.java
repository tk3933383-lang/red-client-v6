package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(EndCrystalEntityRenderer.class)
public class CrystalMixin {
    private static final String SCALE = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V";

    private static float factor() { return RedClient.config.get("crystal.size", 100) / 100f; }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = SCALE), index = 0, require = 0)
    private float redclient$x(float value) { return value * factor(); }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = SCALE), index = 1, require = 0)
    private float redclient$y(float value) { return value * factor(); }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = SCALE), index = 2, require = 0)
    private float redclient$z(float value) { return value * factor(); }
}
