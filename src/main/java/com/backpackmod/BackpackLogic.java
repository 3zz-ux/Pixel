package com.backpackmod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.gamerules.GameRules;

public final class BackpackLogic {
    private record HeldSnapshot(int selectedSlot, Item item, int count) {}
    private static final Map<UUID, HeldSnapshot> LAST_HELD = new ConcurrentHashMap<>();

    public static ItemStack equipped(Player p) { return p.getAttachedOrElse(ModRegistry.EQUIPPED, ItemStack.EMPTY); }

    public static BackpackUpgrades upgrades(ItemStack pack) {
        return pack.getOrDefault(ModRegistry.UPGRADES, BackpackUpgrades.DEFAULT);
    }

    public static void clearPlayerState(UUID uuid) {
        LAST_HELD.remove(uuid);
    }

    /** Equipped backpack first, then any backpacks in the inventory. */
    public static List<ItemStack> all(Player p) {
        List<ItemStack> out = new ArrayList<>();
        ItemStack e = equipped(p);
        if (e.getItem() instanceof BackpackItem) out.add(e);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.getItem() instanceof BackpackItem) out.add(s);
        }
        return out;
    }

    public static boolean holds(Player p, ItemStack s) {
        for (ItemStack o : all(p)) if (o == s) return true;
        return false;
    }

    public static boolean isOpen(Player p, ItemStack s) {
        return p.containerMenu instanceof BackpackMenu m && m.backpack() == s;
    }

    public static void openEquipped(ServerPlayer sp) {
        List<ItemStack> l = all(sp);
        if (!l.isEmpty()) BackpackItem.open(sp, l.get(0));
    }

    public static int countFilledSlots(ItemStack pack) {
        ItemContainerContents contents = pack.get(DataComponents.CONTAINER);
        if (contents == null) return 0;
        int count = 0;
        for (var ignored : contents.nonEmptyItems()) count++;
        return count;
    }

    /**
     * Intercepts direct playerTouch pickups BEFORE vanilla puts items into the main inventory,
     * routing drops straight into Magnet-enabled backpacks (unless ignored by that backpack's filter).
     * Returns true if the entire ItemEntity was absorbed.
     */
    public static boolean tryInterceptPickup(ServerPlayer p, ItemEntity entity) {
        if (p.isSpectator() || entity == null || !entity.isAlive() || entity.hasPickUpDelay()) return false;
        ItemStack stack = entity.getItem();
        if (stack.isEmpty() || stack.getItem() instanceof BackpackItem) return false;

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        boolean absorbedAny = false;

        for (ItemStack pack : all(p)) {
            if (isOpen(p, pack)) continue;
            BackpackUpgrades up = upgrades(pack);
            if (!up.magnet() || up.isIgnoredByMagnet(itemId)) continue;

            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackContainer c = new BackpackContainer(pack, b.tier().slots());
            int before = stack.getCount();
            ItemStack rest = c.addItem(stack.copy());
            int moved = before - rest.getCount();
            if (moved > 0) {
                absorbedAny = true;
                p.take(entity, moved);
                if (rest.isEmpty()) {
                    entity.discard();
                    return true;
                }
                entity.setItem(rest);
                stack = rest;
            }
        }
        return absorbedAny && !entity.isAlive();
    }

    /** Inserts a freshly mined/flattened ItemStack directly into Magnet-enabled backpacks first. Returns remainder. */
    public static ItemStack insertIntoMagnetBackpacks(ServerPlayer p, ItemStack incoming) {
        if (incoming == null || incoming.isEmpty() || incoming.getItem() instanceof BackpackItem) return incoming;
        String itemId = BuiltInRegistries.ITEM.getKey(incoming.getItem()).toString();
        ItemStack rem = incoming.copy();
        for (ItemStack pack : all(p)) {
            if (isOpen(p, pack)) continue;
            BackpackUpgrades up = upgrades(pack);
            if (!up.magnet() || up.isIgnoredByMagnet(itemId)) continue;
            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackContainer c = new BackpackContainer(pack, b.tier().slots());
            rem = c.addItem(rem);
            if (rem.isEmpty()) return ItemStack.EMPTY;
        }
        return rem;
    }

    /** Magnet upgrade: pulls nearby dropped items into backpacks that have Magnet enabled (honoring Ignore Filter). */
    public static void tickMagnet(ServerPlayer p) {
        if (p.isSpectator()) return;
        List<ItemStack> packs = all(p);
        if (packs.isEmpty()) return;

        List<ItemStack> active = null;
        for (ItemStack pack : packs) {
            if (!isOpen(p, pack) && upgrades(pack).magnet()) {
                if (active == null) active = new ArrayList<>();
                active.add(pack);
            }
        }
        if (active == null) return;

        int radius = ModConfig.get().magnetRadius;
        double maxDistSq = (double) radius * radius;
        var searchBox = p.getBoundingBox().inflate(radius);

        // Pull nearby XP orbs straight into the player so XP never gets stuck behind slabs/blocks!
        List<net.minecraft.world.entity.ExperienceOrb> xpOrbs = p.level().getEntitiesOfClass(
                net.minecraft.world.entity.ExperienceOrb.class, searchBox,
                orb -> orb.isAlive() && orb.distanceToSqr(p) <= maxDistSq);
        for (var orb : xpOrbs) {
            p.takeXpDelay = 0;
            orb.setPos(p.getX(), p.getY() + 0.5, p.getZ());
            orb.playerTouch(p);
        }

        List<ItemEntity> items = p.level().getEntitiesOfClass(ItemEntity.class, searchBox,
                ie -> ie.isAlive() && !ie.hasPickUpDelay() && ie.distanceToSqr(p) <= maxDistSq
                        && !(ie.getItem().getItem() instanceof BackpackItem));
        if (items.isEmpty()) return;

        for (ItemStack pack : active) {
            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackUpgrades up = upgrades(pack);
            BackpackContainer c = null;
            boolean anyLeft = false;
            for (ItemEntity e : items) {
                if (!e.isAlive()) continue;
                ItemStack st = e.getItem();
                if (st.isEmpty()) continue;
                String itemId = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
                if (up.isIgnoredByMagnet(itemId)) {
                    anyLeft = true;
                    continue;
                }
                if (c == null) c = new BackpackContainer(pack, b.tier().slots());
                int before = st.getCount();
                ItemStack rest = c.addItem(st.copy());
                int moved = before - rest.getCount();
                if (moved > 0) {
                    p.take(e, moved);
                    if (rest.isEmpty()) e.discard(); else e.setItem(rest);
                }
                if (e.isAlive()) anyLeft = true;
            }
            if (!anyLeft) break;
        }
    }

    /** Handles client filter edits for the currently open BackpackMenu. */
    public static void handleFilterAction(ServerPlayer p, BackpackFilterPayloads.FilterActionPayload payload) {
        if (!(p.containerMenu instanceof BackpackMenu menu)) return;
        ItemStack pack = menu.backpack();
        if (pack.isEmpty()) return;

        BackpackUpgrades cur = upgrades(pack);
        BackpackUpgrades next = switch (payload.action()) {
            case BackpackFilterPayloads.ACTION_ADD -> cur.addIgnoredItem(payload.itemId());
            case BackpackFilterPayloads.ACTION_REMOVE -> cur.removeIgnoredItem(payload.itemId());
            case BackpackFilterPayloads.ACTION_CLEAR -> cur.clearMagnetFilter();
            default -> cur;
        };
        if (next != cur) {
            pack.set(ModRegistry.UPGRADES, next);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.15f);
        }
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                p, new BackpackFilterPayloads.SyncFilterPayload(next.magnetFilter()));
    }

    /** Safely deletes all selected backpack slot indices submitted from Select-to-Trash mode. */
    public static void handleTrashSlots(ServerPlayer p, BackpackFilterPayloads.TrashSlotsPayload payload) {
        if (!(p.containerMenu instanceof BackpackMenu menu)) return;
        ItemStack pack = menu.backpack();
        if (pack.isEmpty()) return;

        int maxSlot = menu.tier().slots();
        Set<Integer> unique = new HashSet<>(payload.slotIndices());
        int deleted = 0;
        for (int idx : unique) {
            if (idx < 0 || idx >= maxSlot || idx >= menu.slots.size()) continue;
            var slot = menu.slots.get(idx);
            if (!slot.hasItem()) continue;
            if (slot.getItem() == pack) continue;
            slot.set(ItemStack.EMPTY);
            slot.setChanged();
            deleted++;
        }
        if (deleted > 0) {
            menu.broadcastChanges();
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.45f, 1.3f);
            p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "message.backpackmod.trash_deleted", deleted));
        }
    }

    /** Auto-Feed: eats the best safe food from backpacks with Auto-Feed enabled when hunger drops below 20. */
    public static void tickFeed(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return;
        if (p.getFoodData().getFoodLevel() >= 20) return;

        for (ItemStack pack : all(p)) {
            if (isOpen(p, pack) || !upgrades(pack).autoFeed()) continue;
            ItemContainerContents contents = pack.get(DataComponents.CONTAINER);
            if (contents == null || !contents.nonEmptyItems().iterator().hasNext()) continue;

            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackContainer c = new BackpackContainer(pack, b.tier().slots());
            int bestSlot = -1, bestNutrition = 0;
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (s.isEmpty()) continue;
                FoodProperties f = s.get(DataComponents.FOOD);
                if (f == null || s.has(DataComponents.USE_REMAINDER)) continue;
                Consumable cons = s.get(DataComponents.CONSUMABLE);
                if (cons != null && !cons.onConsumeEffects().isEmpty()) continue;
                if (bestSlot < 0 || f.nutrition() > bestNutrition) {
                    bestSlot = i;
                    bestNutrition = f.nutrition();
                }
            }
            if (bestSlot < 0) continue;
            ItemStack food = c.getItem(bestSlot);
            p.getFoodData().eat(food.get(DataComponents.FOOD));
            food.shrink(1);
            c.setItem(bestSlot, food.isEmpty() ? ItemStack.EMPTY : food);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, 1.0f);
            return;
        }
    }

    /**
     * Auto-Refill: when the last item in the player's main hand is placed/consumed (count drops from 1 -> 0
     * on the same hotbar slot while no container screen is open), pulls a replacement stack from any backpack
     * with Auto-Refill enabled.
     */
    public static void tickAutoRefill(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) {
            LAST_HELD.remove(p.getUUID());
            return;
        }
        // Pause refill tracking while a container menu (chest, backpack, shop) is open
        if (p.containerMenu != p.inventoryMenu) {
            LAST_HELD.remove(p.getUUID());
            return;
        }

        int slot = p.getInventory().getSelectedSlot();
        ItemStack current = p.getMainHandItem();
        HeldSnapshot prev = LAST_HELD.get(p.getUUID());

        if (prev != null && prev.selectedSlot() == slot && prev.count() == 1 && current.isEmpty()) {
            // Confirm it wasn't just dropped onto the ground right beside the player
            boolean recentlyDropped = !p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(2.5),
                    ie -> ie.isAlive() && ie.hasPickUpDelay() && ie.getItem().is(prev.item())).isEmpty();

            if (!recentlyDropped && pullRefillFromBackpacks(p, prev.item())) {
                current = p.getMainHandItem();
            }
        }

        if (current.isEmpty() || current.getMaxStackSize() <= 1 || current.getItem() instanceof BackpackItem) {
            LAST_HELD.remove(p.getUUID());
        } else {
            LAST_HELD.put(p.getUUID(), new HeldSnapshot(slot, current.getItem(), current.getCount()));
        }
    }

    private static boolean pullRefillFromBackpacks(ServerPlayer p, Item target) {
        for (ItemStack pack : all(p)) {
            if (isOpen(p, pack) || !upgrades(pack).autoRefill()) continue;
            ItemContainerContents contents = pack.get(DataComponents.CONTAINER);
            if (contents == null || !contents.nonEmptyItems().iterator().hasNext()) continue;

            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackContainer c = new BackpackContainer(pack, b.tier().slots());
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty() && s.is(target) && s.getComponentsPatch().isEmpty()) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, s.copy());
                    c.setItem(i, ItemStack.EMPTY);
                    p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                            SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.35f, 1.35f);
                    return true;
                }
            }
        }
        return false;
    }

    /** Auto-Compact: converts 9-to-1 reversible resources inside backpacks that have Auto-Compact enabled. */
    public static void tickAutoCompact(ServerPlayer p) {
        if (p.isSpectator()) return;
        for (ItemStack pack : all(p)) {
            if (isOpen(p, pack) || !upgrades(pack).autoCompact()) continue;
            ItemContainerContents contents = pack.get(DataComponents.CONTAINER);
            if (contents == null || !contents.nonEmptyItems().iterator().hasNext()) continue;

            BackpackItem b = (BackpackItem) pack.getItem();
            BackpackContainer c = new BackpackContainer(pack, b.tier().slots());
            CompactRecipes.compactContainer(c);
        }
    }

    /** Merges stackable items and sorts the backpack cleanly by item registry ID, name, and stack count. */
    public static boolean sortContainer(Container container) {
        int size = container.getContainerSize();
        List<ItemStack> merged = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            ItemStack incoming = stack.copy();
            for (ItemStack existing : merged) {
                if (ItemStack.isSameItemSameComponents(existing, incoming) && existing.getCount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    int move = Math.min(space, incoming.getCount());
                    existing.grow(move);
                    incoming.shrink(move);
                    if (incoming.isEmpty()) break;
                }
            }
            if (!incoming.isEmpty()) merged.add(incoming);
        }

        merged.sort(Comparator
                .comparing((ItemStack s) -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
                .thenComparing(s -> s.getHoverName().getString())
                .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()));

        boolean changed = false;
        for (int i = 0; i < size; i++) {
            ItemStack target = i < merged.size() ? merged.get(i) : ItemStack.EMPTY;
            ItemStack current = container.getItem(i);
            if (!ItemStack.matches(current, target)) changed = true;
            container.setItem(i, target);
        }
        if (changed) container.setChanged();
        return changed;
    }

    /** Moves items from main inventory (slots 9..35, preserving hotbar) into the backpack. */
    public static int depositFromInventory(Player player, Container container, boolean matchingOnly) {
        Set<Item> allowed = null;
        if (matchingOnly) {
            allowed = new HashSet<>();
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack s = container.getItem(i);
                if (!s.isEmpty()) allowed.add(s.getItem());
            }
            if (allowed.isEmpty()) return 0;
        }

        Inventory inv = player.getInventory();
        int movedStacks = 0;
        for (int i = 9; i < 36; i++) {
            ItemStack invStack = inv.getItem(i);
            if (invStack.isEmpty() || invStack.getItem() instanceof BackpackItem) continue;
            if (allowed != null && !allowed.contains(invStack.getItem())) continue;

            ItemStack remainder = insertIntoContainer(container, invStack.copy());
            if (remainder.getCount() != invStack.getCount()) {
                inv.setItem(i, remainder);
                movedStacks++;
            }
        }
        if (movedStacks > 0) {
            container.setChanged();
            inv.setChanged();
        }
        return movedStacks;
    }

    /** Moves items from the backpack into the player's inventory. */
    public static int pullToInventory(Player player, Container container) {
        Inventory inv = player.getInventory();
        int movedStacks = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack packStack = container.getItem(i);
            if (packStack.isEmpty()) continue;
            ItemStack copy = packStack.copy();
            int before = copy.getCount();
            inv.add(copy);
            if (copy.getCount() != before) {
                container.setItem(i, copy.isEmpty() ? ItemStack.EMPTY : copy);
                movedStacks++;
            }
        }
        if (movedStacks > 0) {
            container.setChanged();
            inv.setChanged();
        }
        return movedStacks;
    }

    private static ItemStack insertIntoContainer(Container container, ItemStack incoming) {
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

    /** Drop the equipped backpack on death unless keepInventory is on. */
    public static void dropOnDeath(ServerPlayer p) {
        if (p.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
        ItemStack s = equipped(p);
        if (s.isEmpty()) return;
        p.drop(s.copy(), true, false);
        p.setAttached(ModRegistry.EQUIPPED, ItemStack.EMPTY);
    }

    private BackpackLogic() {}
}
