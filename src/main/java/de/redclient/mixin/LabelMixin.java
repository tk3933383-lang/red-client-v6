package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Zeigt den eigenen Nametag in der F5-Ansicht
@Mixin(LivingEntityRenderer.class)
public class LabelMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void redclient$own(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if ( entity == MinecraftClient.getInstance().player)
            cir.setReturnValue(true);
    }
}
