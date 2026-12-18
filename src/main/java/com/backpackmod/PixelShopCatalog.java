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

    public static final List<Offer> BUY_OFFERS = List.of(
            new Offer(() -> ModRegistry.PIXEL_TITLE_TICKET, 1, 5, false),
            new Offer(() -> Items.IRON_INGOT, 16, 4, false),
            new Offer(() -> Items.GOLD_INGOT, 8, 5, false),
            new Offer(() -> Items.DIAMOND, 4, 12, false),
            new Offer(() -> Items.NETHERITE_SCRAP, 2, 16, false),
            new Offer(() -> Items.ENDER_PEARL, 8, 4, false),
            new Offer(() -> Items.BLAZE_ROD, 4, 5, false),
            new Offer(() -> Items.EXPERIENCE_BOTTLE, 16, 4, false),
            new Offer(() -> Items.GOLDEN_APPLE, 4, 6, false),
            new Offer(() -> Items.TOTEM_OF_UNDYING, 1, 24, false),
            new Offer(() -> Items.ELYTRA, 1, 48, false),
            new Offer(() -> Items.SHULKER_SHELL, 2, 12, false),
            new Offer(() -> ModRegistry.PIXEL_RETURN_STONE, 1, 10, false),
            new Offer(() -> ModRegistry.PIXEL_HOUSE, 1, 20, false),
            new Offer(() -> ModRegistry.PIXEL_STORAGE, 1, 16, false),
            new Offer(() -> ModRegistry.PIXEL_PORTAL, 1, 18, false),
            new Offer(() -> ModRegistry.PIXEL_TOWER, 1, 22, false)
    );

    public static final List<Offer> SELL_OFFERS = List.of(
            new Offer(() -> Items.COBBLESTONE, 64, 1, true),
            new Offer(() -> Items.COAL, 32, 2, true),
            new Offer(() -> Items.COPPER_INGOT, 32, 2, true),
            new Offer(() -> Items.IRON_INGOT, 16, 2, true),
            new Offer(() -> Items.GOLD_INGOT, 8, 3, true),
            new Offer(() -> Items.LAPIS_LAZULI, 32, 3, true),
            new Offer(() -> Items.REDSTONE, 32, 2, true),
            new Offer(() -> Items.DIAMOND, 2, 4, true),
            new Offer(() -> Items.EMERALD, 4, 4, true),
            new Offer(() -> Items.WHEAT, 32, 2, true),
            new Offer(() -> Items.OAK_LOG, 64, 2, true),
            new Offer(() -> Items.ROTTEN_FLESH, 32, 1, true)
    );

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
