package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Pixel Land Claim Tool:
 * - Right-Click anywhere to open the unified Pixel Land Claim GUI (9x9 Chunk Map, Trust, Settings, Upgrades).
 * - Simply holding this item displays colored outer-perimeter particle borders around your claimed land!
 */
public class PixelLandClaimItem extends Item {
    public PixelLandClaimItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.claim_use")
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.claim_economy", ModConfig.get().claimUnlockCost)
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.claim_borders")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            ClaimManager.openGui(sp);
        }
        return InteractionResult.SUCCESS;
    }
}
