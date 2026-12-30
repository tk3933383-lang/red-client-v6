package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class ParticleMixin {
    // Alle Partikel inkl. Abbau-Partikel, plus Emitter (z.B. Totem)
    @Inject(method = {"addParticle(Lnet/minecraft/client/particle/Particle;)V", "addEmitter"},
            at = @At("HEAD"), cancellable = true)
    private void redclient$block(CallbackInfo ci) {
        if (RedClient.config.noParticles) ci.cancel();
    }
}
