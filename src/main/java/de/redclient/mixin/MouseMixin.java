package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void redclient$click(long window, MouseInput input, int action, CallbackInfo ci) {
        if (input.button() == 0 && action == 1) RedClient.clicks.add(System.currentTimeMillis());
    }
}
