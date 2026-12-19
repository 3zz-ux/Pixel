package com.backpackmod.mixin;

import com.backpackmod.ClaimManager;
import com.backpackmod.GravestoneManager;
import com.backpackmod.ModConfig;
import com.backpackmod.PadlockManager;
import com.backpackmod.ProtectedStructureManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anti-Grief & Smart Mob Grief Control:
 * - Prevents Creepers from destroying blocks anywhere when smartMobGriefControl is enabled (damage remains intact!).
 * - Protects all Claimed Pixel Land chunks, Pixel Gravestones, Pixel Padlock containers, and Admin Protected Structures
 *   (like Pixel Mob Traps) from ALL explosions & fire.
 */
@Mixin(ServerExplosion.class)
public class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Entity source;

    @Inject(method = "interactWithBlocks", at = @At("HEAD"))
    private void backpackmod$protectBlocks(List<BlockPos> positions, CallbackInfo ci) {
        if (this.level == null || positions == null) return;
        if (ModConfig.get().smartMobGriefControl && this.source instanceof Creeper) {
            positions.clear();
            return;
        }
        positions.removeIf(pos -> ClaimManager.isClaimed(this.level, pos)
                || GravestoneManager.isGraveAt(this.level, pos)
                || PadlockManager.isLocked(this.level, pos)
                || ProtectedStructureManager.isProtected(this.level, pos));
    }

    @Inject(method = "createFire", at = @At("HEAD"))
    private void backpackmod$protectFire(List<BlockPos> positions, CallbackInfo ci) {
        if (this.level == null || positions == null) return;
        if (ModConfig.get().smartMobGriefControl && this.source instanceof Creeper) {
            positions.clear();
            return;
        }
        positions.removeIf(pos -> ClaimManager.isClaimed(this.level, pos)
                || GravestoneManager.isGraveAt(this.level, pos)
                || PadlockManager.isLocked(this.level, pos)
                || ProtectedStructureManager.isProtected(this.level, pos));
    }
}
