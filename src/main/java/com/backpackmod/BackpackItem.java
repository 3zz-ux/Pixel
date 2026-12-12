package com.backpackmod;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class BackpackItem extends Item {
    private final BackpackTier tier;

    public BackpackItem(Properties p, BackpackTier tier) {
        super(p);
        this.tier = tier;
    }

    public BackpackTier tier() { return tier; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) open(sp, player.getItemInHand(hand));
        return InteractionResult.SUCCESS; // right-click only opens the GUI; never dumps items
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        int filled = BackpackLogic.countFilledSlots(stack);
        BackpackUpgrades up = BackpackLogic.upgrades(stack);

        tooltip.accept(Component.translatable("tooltip.backpackmod.backpack_slots", filled, tier.slots())
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.magnet_status",
                        Component.translatable(up.magnet() ? "tooltip.backpackmod.on" : "tooltip.backpackmod.off")
                                .withStyle(up.magnet() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.feed_status",
                        Component.translatable(up.autoFeed() ? "tooltip.backpackmod.on" : "tooltip.backpackmod.off")
                                .withStyle(up.autoFeed() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.refill_status",
                        Component.translatable(up.autoRefill() ? "tooltip.backpackmod.on" : "tooltip.backpackmod.off")
                                .withStyle(up.autoRefill() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.backpackmod.compact_status",
                        Component.translatable(up.autoCompact() ? "tooltip.backpackmod.on" : "tooltip.backpackmod.off")
                                .withStyle(up.autoCompact() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .withStyle(ChatFormatting.GRAY));
        if (tier.fireproof) {
            tooltip.accept(Component.translatable("tooltip.backpackmod.fireproof")
                    .withStyle(ChatFormatting.GOLD));
        }
        tooltip.accept(Component.translatable("tooltip.backpackmod.backpack_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void open(ServerPlayer sp, ItemStack stack) {
        if (!(stack.getItem() instanceof BackpackItem b)) return;
        sp.openMenu(new ExtendedMenuProvider<Integer>() {
            @Override public Integer getScreenOpeningData(ServerPlayer p) { return b.tier.ordinal(); }
            @Override public Component getDisplayName() { return stack.getHoverName(); }
            @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return new BackpackMenu(id, inv, b.tier, new BackpackContainer(stack, b.tier.slots()), stack);
            }
        });
    }
}
