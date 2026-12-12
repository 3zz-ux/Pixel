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
 * Creative / Admin-only tool to customize the Server Shop ("Buy Items") catalog:
 * Right-click opens Pixel Shop directly in Creative Editor mode to add/remove items with custom price & quantity.
 */
public class ShopEditorItem extends Item {
    public ShopEditorItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.backpackmod.creative_only")
                .withStyle(ChatFormatting.RED));
        tooltip.accept(Component.translatable("tooltip.backpackmod.shop_editor_hint")
                .withStyle(ChatFormatting.GOLD));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            if (!PixelCommands.isCreativeOrAdmin(sp)) {
                sp.sendSystemMessage(Component.translatable("message.backpackmod.creative_only"));
                return InteractionResult.FAIL;
            }
            PixelShopManager.openShop(sp, 0, true);
        }
        return InteractionResult.SUCCESS;
    }
}
