package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class ZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void redclient$zoom(CallbackInfoReturnable<Float> cir) {
        if (RedClient.config.on("zoom") && RedClient.zoom.isPressed()) cir.setReturnValue(cir.getReturnValue() / RedClient.config.get("zoom.power", 4));
    }
}
