package com.backpackmod;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Server-authoritative buy & sell catalog for the Pixel Shop using ModRegistry.GOLD_COIN ("Pixel").
 */
public final class PixelShopCatalog {
    public record Offer(Supplier<Item> itemSupplier, int count, int coins, boolean sell) {
        public Item item() { return itemSupplier.get(); }
        public ItemStack createStack() { return new ItemStack(item(), count); }
    }

    // Shop starts 100% empty — only Admins in Creative mode add items to the Server Shop!
    public static final List<Offer> BUY_OFFERS = List.of();

    public static final List<Offer> SELL_OFFERS = List.of();

    public static int countInInventory(Inventory inv, Item target) {
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(target) && s.getComponentsPatch().isEmpty()) total += s.getCount();
        }
        return total;
    }

    public static boolean consumeFromInventory(Inventory inv, Item target, int amount) {
        if (countInInventory(inv, target) < amount) return false;
        int remaining = amount;
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(target) || !s.getComponentsPatch().isEmpty()) continue;
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            if (s.isEmpty()) inv.setItem(i, ItemStack.EMPTY);
            remaining -= take;
        }
        inv.setChanged();
        return true;
    }

    public static void giveOrDrop(Player player, Item item, int totalCount) {
        int left = totalCount;
        int max = item.getDefaultMaxStackSize();
        while (left > 0) {
            int batch = Math.min(left, max);
            ItemStack stack = new ItemStack(item, batch);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            left -= batch;
        }
        player.getInventory().setChanged();
    }

    private PixelShopCatalog() {}
}
