package com.backpackmod.mixin;

import com.backpackmod.PixelSocialManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Displays [AFK], [ClanTag], and [CustomTitle] prefixes automatically on Player display names in chat & messages.
 */
@Mixin(Player.class)
public class PlayerDisplayNameMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void backpackmod$formatDisplayName(CallbackInfoReturnable<Component> cir) {
        Player self = (Player) (Object) this;
        if (self.level() != null && !self.level().isClientSide()) {
            cir.setReturnValue(PixelSocialManager.formatDisplayName(self, cir.getReturnValue()));
        }
    }
}
