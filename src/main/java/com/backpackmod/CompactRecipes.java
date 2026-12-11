package com.backpackmod;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Reversible 9-to-1 auto-compacting table for the Backpack Auto-Compact upgrade.
 * Only compacts plain (unmodified component) items so custom/renamed stacks are never touched.
 */
public final class CompactRecipes {
    private static Map<Item, Item> rules;

    private static Map<Item, Item> rules() {
        if (rules == null) {
            Map<Item, Item> m = new LinkedHashMap<>();
            m.put(Items.IRON_NUGGET, Items.IRON_INGOT);
            m.put(Items.GOLD_NUGGET, Items.GOLD_INGOT);
            m.put(Items.RAW_IRON, Items.RAW_IRON_BLOCK);
            m.put(Items.RAW_GOLD, Items.RAW_GOLD_BLOCK);
            m.put(Items.RAW_COPPER, Items.RAW_COPPER_BLOCK);
            m.put(Items.IRON_INGOT, Items.IRON_BLOCK);
            m.put(Items.GOLD_INGOT, Items.GOLD_BLOCK);
            m.put(Items.COPPER_INGOT, Items.COPPER_BLOCK.weathering().unaffected());
            m.put(Items.DIAMOND, Items.DIAMOND_BLOCK);
            m.put(Items.EMERALD, Items.EMERALD_BLOCK);
            m.put(Items.COAL, Items.COAL_BLOCK);
            m.put(Items.REDSTONE, Items.REDSTONE_BLOCK);
            m.put(Items.LAPIS_LAZULI, Items.LAPIS_BLOCK);
            m.put(Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK);
            m.put(Items.WHEAT, Items.HAY_BLOCK);
            m.put(Items.BONE_MEAL, Items.BONE_BLOCK);
            m.put(Items.SLIME_BALL, Items.SLIME_BLOCK);
            rules = Map.copyOf(m);
        }
        return rules;
    }

    public static Item targetFor(Item source) {
        return rules().get(source);
    }

    /** Compacts all eligible 9-to-1 groups in {@code container}. Returns true if any items changed. */
    public static boolean compactContainer(Container container) {
        boolean anyChanged = false;
        // Two passes allow nuggets -> ingots -> blocks automatically
        for (int pass = 0; pass < 2; pass++) {
            boolean passChanged = false;
            Map<Item, Integer> counts = new LinkedHashMap<>();
            int size = container.getContainerSize();
            for (int i = 0; i < size; i++) {
                ItemStack s = container.getItem(i);
                if (s.isEmpty() || !s.getComponentsPatch().isEmpty()) continue;
                if (targetFor(s.getItem()) != null) {
                    counts.merge(s.getItem(), s.getCount(), Integer::sum);
                }
            }

            for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
                int batches = entry.getValue() / 9;
                if (batches <= 0) continue;
                Item source = entry.getKey();
                Item target = targetFor(source);
                int toConsume = batches * 9;

                // Consume 9*batches of source
                for (int i = 0; i < size && toConsume > 0; i++) {
                    ItemStack s = container.getItem(i);
                    if (s.isEmpty() || !s.is(source) || !s.getComponentsPatch().isEmpty()) continue;
                    int take = Math.min(toConsume, s.getCount());
                    s.shrink(take);
                    if (s.isEmpty()) container.setItem(i, ItemStack.EMPTY);
                    toConsume -= take;
                }

                // Insert batches of target (space is guaranteed since 9 items became 1)
                int toInsert = batches;
                while (toInsert > 0) {
                    int batch = Math.min(toInsert, target.getDefaultMaxStackSize());
                    ItemStack rem = insert(container, new ItemStack(target, batch));
                    if (!rem.isEmpty()) break;
                    toInsert -= batch;
                }
                passChanged = true;
                anyChanged = true;
            }
            if (!passChanged) break;
        }
        if (anyChanged) container.setChanged();
        return anyChanged;
    }

    private static ItemStack insert(Container container, ItemStack incoming) {
        int size = container.getContainerSize();
        for (int i = 0; i < size && !incoming.isEmpty(); i++) {
            ItemStack slot = container.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, incoming) && slot.getCount() < slot.getMaxStackSize()) {
                int move = Math.min(slot.getMaxStackSize() - slot.getCount(), incoming.getCount());
                slot.grow(move);
                incoming.shrink(move);
            }
        }
        for (int i = 0; i < size && !incoming.isEmpty(); i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, incoming.copy());
                incoming.setCount(0);
            }
        }
        return incoming;
    }

    private CompactRecipes() {}
}
