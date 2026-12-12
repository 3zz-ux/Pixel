package com.backpackmod.mixin;

import com.backpackmod.ClaimManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anti-Grief protection: prevents Creepers, TNT, Ghasts, Withers, and Beds from destroying blocks
 * or starting fires inside any claimed Pixel Land chunk.
 */
@Mixin(ServerExplosion.class)
public class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "interactWithBlocks", at = @At("HEAD"))
    private void backpackmod$protectClaimedBlocks(List<BlockPos> positions, CallbackInfo ci) {
        if (this.level != null && positions != null) {
            positions.removeIf(pos -> ClaimManager.isClaimed(this.level, pos));
        }
    }

    @Inject(method = "createFire", at = @At("HEAD"))
    private void backpackmod$protectClaimedFire(List<BlockPos> positions, CallbackInfo ci) {
        if (this.level != null && positions != null) {
            positions.removeIf(pos -> ClaimManager.isClaimed(this.level, pos));
        }
    }
}
