package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative crafting engine for the Pixel Workbench:
 * - Counts & pulls materials seamlessly from Player Inventory + Equipped Pixel Backpack
 * - Executes multi-craft batches atomically for stackable items
 * - Upgrades Backpacks directly (in equipped slot or inventory) while preserving 100% of stored items & upgrades
 */
public final class PixelWorkbenchManager {

    public static void openGui(ServerPlayer player) {
        syncTo(player, true);
    }

    public static void syncTo(ServerPlayer player, boolean openScreen) {
        ItemStack equipped = BackpackLogic.equipped(player);
        boolean hasEquippedBp = equipped.getItem() instanceof BackpackItem;
        int coins = countMatching(player, PixelWorkbenchRecipes.IngredientReq.of(ModRegistry.GOLD_COIN, 1));

        List<PixelWorkbenchRecipes.WorkbenchRecipe> recipes = PixelWorkbenchRecipes.all();
        List<WorkbenchPayloads.RecipeStatus> statuses = new ArrayList<>(recipes.size());

        for (PixelWorkbenchRecipes.WorkbenchRecipe r : recipes) {
            int reqCount = r.ingredients().size();
            int[] owned = new int[reqCount];
            int maxTimes = r.isMultiCraftable() ? 64 : 1;

            for (int i = 0; i < reqCount; i++) {
                var req = r.ingredients().get(i);
                int have = countMatching(player, req);
                owned[i] = have;
                int possible = req.count() <= 0 ? maxTimes : (have / req.count());
                maxTimes = Math.min(maxTimes, possible);
            }

            boolean hasBaseBp = true;
            if (r.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_TIER_UPGRADE) {
                hasBaseBp = findBackpackForTier(player, r.sourceBackpackTier()) != null;
                if (!hasBaseBp) maxTimes = 0;
            } else if (r.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_ADD_MAGNET) {
                hasBaseBp = findBackpackMissingUpgrade(player, true) != null;
                if (!hasBaseBp) maxTimes = 0;
            } else if (r.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_ADD_FEED) {
                hasBaseBp = findBackpackMissingUpgrade(player, false) != null;
                if (!hasBaseBp) maxTimes = 0;
            }

            statuses.add(new WorkbenchPayloads.RecipeStatus(r.id(), Math.max(0, maxTimes), hasBaseBp, owned));
        }

        ServerPlayNetworking.send(player, new WorkbenchPayloads.SyncWorkbenchPayload(
                openScreen, hasEquippedBp, coins, statuses));
    }

    public static void handleCraft(ServerPlayer player, WorkbenchPayloads.CraftWorkbenchPayload payload) {
        PixelWorkbenchRecipes.WorkbenchRecipe recipe = PixelWorkbenchRecipes.byId(payload.recipeId());
        if (recipe == null) {
            syncTo(player, false);
            return;
        }

        int times = recipe.isMultiCraftable()
                ? Math.max(1, Math.min(64, payload.times()))
                : 1;

        ServerLevel level = player.level();

        // 1. Validate backpack target if upgrade recipe
        BackpackTarget bpTarget = null;
        if (recipe.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_TIER_UPGRADE) {
            bpTarget = findBackpackForTier(player, recipe.sourceBackpackTier());
            if (bpTarget == null) {
                failSound(player, level, "message.backpackmod.wb_missing_backpack");
                syncTo(player, false);
                return;
            }
        } else if (recipe.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_ADD_MAGNET) {
            bpTarget = findBackpackMissingUpgrade(player, true);
            if (bpTarget == null) {
                failSound(player, level, "message.backpackmod.wb_no_upgradeable_bp");
                syncTo(player, false);
                return;
            }
        } else if (recipe.kind() == PixelWorkbenchRecipes.RecipeKind.BACKPACK_ADD_FEED) {
            bpTarget = findBackpackMissingUpgrade(player, false);
            if (bpTarget == null) {
                failSound(player, level, "message.backpackmod.wb_no_upgradeable_bp");
                syncTo(player, false);
                return;
            }
        }

        // 2. Atomic check of all ingredients across Inventory + Equipped Backpack (unless Creative)
        if (!player.isCreative()) {
            for (var req : recipe.ingredients()) {
                int needed = req.count() * times;
                if (countMatching(player, req) < needed) {
                    failSound(player, level, "message.backpackmod.wb_not_enough");
                    syncTo(player, false);
                    return;
                }
            }

            // 3. Consume ingredients cleanly (Inventory first, then Equipped Backpack)
            for (var req : recipe.ingredients()) {
                consumeMatching(player, req, req.count() * times);
            }
        }

        // 4. Produce result / apply preserving backpack upgrade
        switch (recipe.kind()) {
            case STANDARD -> {
                int total = recipe.outputCount() * times;
                int maxStack = Math.max(1, recipe.outputItem().getDefaultMaxStackSize());
                while (total > 0) {
                    int chunk = Math.min(total, maxStack);
                    ItemStack out = new ItemStack(recipe.outputItem(), chunk);
                    if (!player.getInventory().add(out)) {
                        player.drop(out, false);
                    }
                    total -= chunk;
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.55f, 1.15f);
            }
            case BACKPACK_TIER_UPGRADE -> {
                // Re-fetch live stack in case materials were pulled from inside this very backpack!
                ItemStack livePack = bpTarget.getLive(player);
                if (livePack.isEmpty() || !(livePack.getItem() instanceof BackpackItem)) {
                    syncTo(player, false);
                    return;
                }
                ItemStack upgraded = livePack.transmuteCopy(ModRegistry.BACKPACKS.get(recipe.targetBackpackTier()));
                bpTarget.setLive(player, upgraded);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
                player.sendOverlayMessage(Component.translatable(
                        "message.backpackmod.wb_bp_upgraded", upgraded.getHoverName()));
            }
            case BACKPACK_ADD_MAGNET -> {
                ItemStack livePack = bpTarget.getLive(player);
                if (livePack.isEmpty() || !(livePack.getItem() instanceof BackpackItem)) {
                    syncTo(player, false);
                    return;
                }
                ItemStack updated = livePack.copy();
                BackpackUpgrades up = updated.getOrDefault(ModRegistry.UPGRADES, BackpackUpgrades.DEFAULT);
                updated.set(ModRegistry.UPGRADES, up.withMagnet(true));
                bpTarget.setLive(player, updated);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
                player.sendOverlayMessage(Component.translatable("message.backpackmod.wb_bp_magnet_done"));
            }
            case BACKPACK_ADD_FEED -> {
                ItemStack livePack = bpTarget.getLive(player);
                if (livePack.isEmpty() || !(livePack.getItem() instanceof BackpackItem)) {
                    syncTo(player, false);
                    return;
                }
                ItemStack updated = livePack.copy();
                BackpackUpgrades up = updated.getOrDefault(ModRegistry.UPGRADES, BackpackUpgrades.DEFAULT);
                updated.set(ModRegistry.UPGRADES, up.withAutoFeed(true));
                bpTarget.setLive(player, updated);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
                player.sendOverlayMessage(Component.translatable("message.backpackmod.wb_bp_feed_done"));
            }
        }

        player.getInventory().setChanged();
        syncTo(player, false);
    }

    private static void failSound(ServerPlayer player, ServerLevel level, String msgKey) {
        player.sendOverlayMessage(Component.translatable(msgKey));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.65f, 1.0f);
    }

    // ==================== INVENTORY + EQUIPPED BACKPACK RESOURCE HELPERS ====================

    /** Counts matching items across main inventory AND equipped Pixel Backpack. */
    public static int countMatching(ServerPlayer player, PixelWorkbenchRecipes.IngredientReq req) {
        int total = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (req.matches(st)) total += st.getCount();
        }
        ItemStack equipped = BackpackLogic.equipped(player);
        if (equipped.getItem() instanceof BackpackItem bi && !BackpackLogic.isOpen(player, equipped)) {
            BackpackContainer bc = new BackpackContainer(equipped, bi.tier().slots());
            for (int i = 0; i < bc.getContainerSize(); i++) {
                ItemStack st = bc.getItem(i);
                if (req.matches(st)) total += st.getCount();
            }
        }
        return total;
    }

    /** Consumes matching items from main inventory first, then pulls remainder from equipped Pixel Backpack. */
    public static boolean consumeMatching(ServerPlayer player, PixelWorkbenchRecipes.IngredientReq req, int needed) {
        if (needed <= 0) return true;
        if (countMatching(player, req) < needed) return false;
        int rem = needed;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && rem > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (req.matches(st)) {
                int take = Math.min(rem, st.getCount());
                st.shrink(take);
                if (st.isEmpty()) inv.setItem(i, ItemStack.EMPTY);
                rem -= take;
            }
        }
        if (rem > 0) {
            ItemStack equipped = BackpackLogic.equipped(player);
            if (equipped.getItem() instanceof BackpackItem bi && !BackpackLogic.isOpen(player, equipped)) {
                BackpackContainer bc = new BackpackContainer(equipped, bi.tier().slots());
                boolean changed = false;
                for (int i = 0; i < bc.getContainerSize() && rem > 0; i++) {
                    ItemStack st = bc.getItem(i);
                    if (req.matches(st)) {
                        int take = Math.min(rem, st.getCount());
                        st.shrink(take);
                        if (st.isEmpty()) bc.setItem(i, ItemStack.EMPTY);
                        rem -= take;
                        changed = true;
                    }
                }
                if (changed) {
                    bc.setChanged();
                    player.setAttached(ModRegistry.EQUIPPED, equipped);
                }
            }
        }
        inv.setChanged();
        return rem == 0;
    }

    // ==================== BACKPACK TARGET LOCATOR (EQUIPPED OR INVENTORY) ====================

    private record BackpackTarget(boolean isEquipped, int invSlot) {
        ItemStack getLive(ServerPlayer player) {
            return isEquipped ? BackpackLogic.equipped(player) : player.getInventory().getItem(invSlot);
        }

        void setLive(ServerPlayer player, ItemStack updated) {
            if (isEquipped) {
                player.setAttached(ModRegistry.EQUIPPED, updated);
            } else {
                player.getInventory().setItem(invSlot, updated);
            }
        }
    }

    private static BackpackTarget findBackpackForTier(ServerPlayer player, BackpackTier tier) {
        if (tier == null) return null;
        ItemStack eq = BackpackLogic.equipped(player);
        if (eq.getItem() instanceof BackpackItem bi && bi.tier() == tier) {
            return new BackpackTarget(true, -1);
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.getItem() instanceof BackpackItem bi && bi.tier() == tier) {
                return new BackpackTarget(false, i);
            }
        }
        return null;
    }

    private static BackpackTarget findBackpackMissingUpgrade(ServerPlayer player, boolean magnet) {
        ItemStack eq = BackpackLogic.equipped(player);
        if (eq.getItem() instanceof BackpackItem) {
            BackpackUpgrades up = BackpackLogic.upgrades(eq);
            if (magnet ? !up.magnet() : !up.autoFeed()) {
                return new BackpackTarget(true, -1);
            }
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.getItem() instanceof BackpackItem) {
                BackpackUpgrades up = BackpackLogic.upgrades(st);
                if (magnet ? !up.magnet() : !up.autoFeed()) {
                    return new BackpackTarget(false, i);
                }
            }
        }
        return null;
    }

    private PixelWorkbenchManager() {}
}
