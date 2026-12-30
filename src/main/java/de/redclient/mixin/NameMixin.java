package de.redclient.mixin;

import de.redclient.RedClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class NameMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
    private void redclient$color(CallbackInfoReturnable<Text> cir) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        boolean own = player == MinecraftClient.getInstance().player;
        if (!own && !RedClient.config.isFriend(player.getName().getString())) return;
        var name = cir.getReturnValue().copy();
        if (own) {
            String nick = RedClient.config.nick.trim();
            if (!nick.isEmpty()) name = Text.literal(nick);
            int choice = RedClient.config.get("cos.name", 0);
            if (choice > 0) name.styled(st -> st.withColor(RedClient.nameColor(choice - 1)));
        }
        name = Text.empty().append(Text.literal("\uE000 ").styled(st -> st.withColor(0xFFFFFF))).append(name);
        cir.setReturnValue(name);
    }
}
