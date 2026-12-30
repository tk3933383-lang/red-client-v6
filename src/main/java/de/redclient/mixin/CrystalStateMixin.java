package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import net.minecraft.client.render.entity.state.EndCrystalEntityRenderState;
import net.minecraft.entity.decoration.EndCrystalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndCrystalEntityRenderer.class)
public class CrystalStateMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/decoration/EndCrystalEntity;Lnet/minecraft/client/render/entity/state/EndCrystalEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void redclient$speed(EndCrystalEntity entity, EndCrystalEntityRenderState state, float delta, CallbackInfo ci) {
        state.age *= RedClient.config.get("crystal.speed", 100) / 100f;
    }
}
