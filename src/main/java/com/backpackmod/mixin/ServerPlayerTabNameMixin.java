package com.backpackmod.mixin;

import com.backpackmod.PixelSocialManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Displays [AFK], [ClanTag], and [CustomTitle] in the server Tab player list.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerTabNameMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void backpackmod$formatTabName(CallbackInfoReturnable<Component> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        Component base = cir.getReturnValue();
        if (base == null) base = self.getName();
        cir.setReturnValue(PixelSocialManager.formatDisplayName(self, base));
    }
}
