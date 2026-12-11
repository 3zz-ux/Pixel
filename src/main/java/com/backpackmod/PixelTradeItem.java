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
 * Pixel Trade Contract Item:
 * - Right-Click another player: Sends a trade request (or opens Trade GUI immediately if mutual!).
 * - Right-Click in air: Accepts an incoming pending trade request, or displays trade instructions.
 */
public class PixelTradeItem extends Item {
    public PixelTradeItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.trade_item_use")
                .withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.backpackmod.trade_item_accept")
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("tooltip.backpackmod.trade_item_cmd")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            if (TradeManager.hasPendingRequest(sp.getUUID())) {
                TradeManager.acceptRequest(sp);
            } else {
                sp.sendOverlayMessage(Component.translatable("message.backpackmod.trade_item_hint"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
