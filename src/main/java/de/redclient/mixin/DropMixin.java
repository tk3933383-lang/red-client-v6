package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.Registries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Q-Schutz: geschützte Items werden nicht fallen gelassen
@Mixin(ClientPlayerEntity.class)
public class DropMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void redclient$keep(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        var item = ((ClientPlayerEntity) (Object) this).getMainHandStack().getItem();
        if (RedClient.config.dropLock.contains(Registries.ITEM.getId(item).toString())) cir.setReturnValue(false);
    }
}
