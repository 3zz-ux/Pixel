package com.backpackmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Fixed, locked hardcore long-term survival crafting recipes for the Pixel Workbench.
 * Players and admins cannot modify or bypass these recipes — every Pixel mod item and backpack upgrade
 * is crafted exclusively here with high-stack resource costs.
 */
public final class PixelWorkbenchRecipes {
    public static final int CAT_TOOLS = 0;
    public static final int CAT_BACKPACKS = 1;
    public static final int CAT_UTILITIES = 2;
    public static final int CAT_BUILDINGS = 3;

    public enum RecipeKind {
        STANDARD,             // Standard high-stack item crafting (supports multi-craft if stackable)
        BACKPACK_TIER_UPGRADE,// Upgrades source BackpackTier -> target BackpackTier, preserving ALL items & upgrades
        BACKPACK_ADD_MAGNET,  // Installs Magnet upgrade onto equipped/inventory backpack (preserves all items)
        BACKPACK_ADD_FEED     // Installs Auto-Feed upgrade onto equipped/inventory backpack (preserves all items)
    }

    /**
     * Ingredient matching either an exact Item OR an ItemTag (e.g. any wood planks / any logs / any stone)
     * with high stack count support (e.g. 64x, 128x).
     */
    public record IngredientReq(
            Item displayItem,
            TagKey<Item> tag,
            String customLabelKey,
            int count
    ) {
        public static IngredientReq of(Item item, int count) {
            return new IngredientReq(item, null, "", count);
        }

        public static IngredientReq planks(int count) {
            return new IngredientReq(Items.OAK_PLANKS, ItemTags.PLANKS, "gui.backpackmod.wb_any_planks", count);
        }

        public static IngredientReq logs(int count) {
            return new IngredientReq(Items.OAK_LOG, ItemTags.LOGS, "gui.backpackmod.wb_any_logs", count);
        }

        public static IngredientReq stone(int count) {
            return new IngredientReq(Items.COBBLESTONE, ItemTags.STONE_CRAFTING_MATERIALS, "gui.backpackmod.wb_any_stone", count);
        }

        public boolean matches(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            if (tag != null) return stack.is(tag);
            return stack.is(displayItem);
        }

        public Component displayName() {
            if (customLabelKey != null && !customLabelKey.isEmpty()) {
                return Component.translatable(customLabelKey);
            }
            return displayItem.getDefaultInstance().getHoverName();
        }
    }

    public record WorkbenchRecipe(
            String id,
            int category,
            RecipeKind kind,
            Item outputItem,
            int outputCount,
            String titleKeyOverride,
            String subtitleKey,
            BackpackTier sourceBackpackTier,
            BackpackTier targetBackpackTier,
            List<IngredientReq> ingredients
    ) {
        public boolean isMultiCraftable() {
            return kind == RecipeKind.STANDARD && outputItem.getDefaultMaxStackSize() > 1;
        }

        public Component displayTitle() {
            if (titleKeyOverride != null && !titleKeyOverride.isEmpty()) {
                return Component.translatable(titleKeyOverride);
            }
            return outputItem.getDefaultInstance().getHoverName();
        }
    }

    private static List<WorkbenchRecipe> allRecipes = List.of();
    private static Map<String, WorkbenchRecipe> byId = Map.of();

    public static List<WorkbenchRecipe> all() {
        ensureLoaded();
        return allRecipes;
    }

    public static WorkbenchRecipe byId(String id) {
        ensureLoaded();
        return byId.get(id);
    }

    public static List<WorkbenchRecipe> byCategory(int category) {
        ensureLoaded();
        List<WorkbenchRecipe> out = new ArrayList<>();
        for (WorkbenchRecipe r : allRecipes) {
            if (r.category() == category) out.add(r);
        }
        return out;
    }

    private static synchronized void ensureLoaded() {
        if (!allRecipes.isEmpty()) return;

        List<WorkbenchRecipe> list = new ArrayList<>();

        Item woodHammer = ModRegistry.HAMMERS.get(0);
        Item stoneHammer = ModRegistry.HAMMERS.get(1);
        Item ironHammer = ModRegistry.HAMMERS.get(2);
        Item goldHammer = ModRegistry.HAMMERS.get(3);
        Item diamondHammer = ModRegistry.HAMMERS.get(4);
        Item netheriteHammer = ModRegistry.HAMMERS.get(5);

        Item woodExc = ModRegistry.EXCAVATORS.get(0);
        Item stoneExc = ModRegistry.EXCAVATORS.get(1);
        Item ironExc = ModRegistry.EXCAVATORS.get(2);
        Item goldExc = ModRegistry.EXCAVATORS.get(3);
        Item diamondExc = ModRegistry.EXCAVATORS.get(4);
        Item netheriteExc = ModRegistry.EXCAVATORS.get(5);

        Item leatherPack = ModRegistry.BACKPACKS.get(BackpackTier.LEATHER);
        Item ironPack = ModRegistry.BACKPACKS.get(BackpackTier.IRON);
        Item goldPack = ModRegistry.BACKPACKS.get(BackpackTier.GOLDEN);
        Item diamondPack = ModRegistry.BACKPACKS.get(BackpackTier.DIAMOND);
        Item netheritePack = ModRegistry.BACKPACKS.get(BackpackTier.NETHERITE);

        // ==================== CATEGORY 0: TOOLS (Hardcore Survival Costs) ====================
        list.add(standard("wooden_hammer", CAT_TOOLS, woodHammer, 1, "gui.backpackmod.wb_sub_hammer_3",
                IngredientReq.planks(64), IngredientReq.logs(16), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("stone_hammer", CAT_TOOLS, stoneHammer, 1, "gui.backpackmod.wb_sub_hammer_4",
                IngredientReq.stone(128), IngredientReq.of(Items.COAL, 16), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("iron_hammer", CAT_TOOLS, ironHammer, 1, "gui.backpackmod.wb_sub_hammer_5",
                IngredientReq.of(Items.IRON_INGOT, 48), IngredientReq.of(Items.IRON_BLOCK, 4), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("golden_hammer", CAT_TOOLS, goldHammer, 1, "gui.backpackmod.wb_sub_hammer_5g",
                IngredientReq.of(Items.GOLD_INGOT, 48), IngredientReq.of(Items.GOLD_BLOCK, 4), IngredientReq.of(Items.BLAZE_ROD, 16)));

        list.add(standard("diamond_hammer", CAT_TOOLS, diamondHammer, 1, "gui.backpackmod.wb_sub_hammer_6",
                IngredientReq.of(Items.DIAMOND, 32), IngredientReq.of(Items.OBSIDIAN, 16),
                IngredientReq.of(Items.BLAZE_ROD, 16), IngredientReq.of(ModRegistry.GOLD_COIN, 2)));

        list.add(standard("netherite_hammer", CAT_TOOLS, netheriteHammer, 1, "gui.backpackmod.wb_sub_hammer_7",
                IngredientReq.of(diamondHammer, 1), IngredientReq.of(Items.NETHERITE_SCRAP, 8),
                IngredientReq.of(Items.OBSIDIAN, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 8)));

        list.add(standard("wooden_excavator", CAT_TOOLS, woodExc, 1, "gui.backpackmod.wb_sub_exc_3",
                IngredientReq.planks(64), IngredientReq.logs(8), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("stone_excavator", CAT_TOOLS, stoneExc, 1, "gui.backpackmod.wb_sub_exc_4",
                IngredientReq.stone(128), IngredientReq.of(Items.COAL, 16), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("iron_excavator", CAT_TOOLS, ironExc, 1, "gui.backpackmod.wb_sub_exc_5",
                IngredientReq.of(Items.IRON_INGOT, 36), IngredientReq.of(Items.IRON_BLOCK, 2), IngredientReq.of(Items.STICK, 16)));

        list.add(standard("golden_excavator", CAT_TOOLS, goldExc, 1, "gui.backpackmod.wb_sub_exc_5g",
                IngredientReq.of(Items.GOLD_INGOT, 36), IngredientReq.of(Items.GOLD_BLOCK, 2), IngredientReq.of(Items.BLAZE_ROD, 8)));

        list.add(standard("diamond_excavator", CAT_TOOLS, diamondExc, 1, "gui.backpackmod.wb_sub_exc_6",
                IngredientReq.of(Items.DIAMOND, 24), IngredientReq.of(Items.OBSIDIAN, 16),
                IngredientReq.of(Items.BLAZE_ROD, 8), IngredientReq.of(ModRegistry.GOLD_COIN, 2)));

        list.add(standard("netherite_excavator", CAT_TOOLS, netheriteExc, 1, "gui.backpackmod.wb_sub_exc_7",
                IngredientReq.of(diamondExc, 1), IngredientReq.of(Items.NETHERITE_SCRAP, 6),
                IngredientReq.of(Items.OBSIDIAN, 24), IngredientReq.of(ModRegistry.GOLD_COIN, 6)));

        // ==================== CATEGORY 1: BACKPACKS & PRESERVING UPGRADES (Classic Accessible Costs) ====================
        list.add(standard("leather_backpack", CAT_BACKPACKS, leatherPack, 1, "gui.backpackmod.wb_sub_bp_27",
                IngredientReq.of(Items.LEATHER, 8), IngredientReq.of(Items.CHEST, 1)));

        list.add(tierUpgrade("upgrade_iron_backpack", BackpackTier.LEATHER, BackpackTier.IRON, ironPack,
                "gui.backpackmod.wb_sub_bp_up_36",
                IngredientReq.of(Items.IRON_INGOT, 8)));

        list.add(tierUpgrade("upgrade_golden_backpack", BackpackTier.IRON, BackpackTier.GOLDEN, goldPack,
                "gui.backpackmod.wb_sub_bp_up_45",
                IngredientReq.of(Items.GOLD_INGOT, 8)));

        list.add(tierUpgrade("upgrade_diamond_backpack", BackpackTier.GOLDEN, BackpackTier.DIAMOND, diamondPack,
                "gui.backpackmod.wb_sub_bp_up_54",
                IngredientReq.of(Items.DIAMOND, 8)));

        list.add(tierUpgrade("upgrade_netherite_backpack", BackpackTier.DIAMOND, BackpackTier.NETHERITE, netheritePack,
                "gui.backpackmod.wb_sub_bp_up_63",
                IngredientReq.of(Items.NETHERITE_SCRAP, 8)));

        list.add(new WorkbenchRecipe(
                "install_magnet", CAT_BACKPACKS, RecipeKind.BACKPACK_ADD_MAGNET, Items.ENDER_EYE, 1,
                "gui.backpackmod.wb_mod_magnet_title", "gui.backpackmod.wb_mod_magnet_sub",
                null, null,
                List.of(IngredientReq.of(Items.ENDER_EYE, 1))));

        list.add(new WorkbenchRecipe(
                "install_autofeed", CAT_BACKPACKS, RecipeKind.BACKPACK_ADD_FEED, Items.GOLDEN_CARROT, 1,
                "gui.backpackmod.wb_mod_feed_title", "gui.backpackmod.wb_mod_feed_sub",
                null, null,
                List.of(IngredientReq.of(Items.GOLDEN_CARROT, 1))));

        // ==================== CATEGORY 2: UTILITIES (Pixel Tools & Economy) ====================
        list.add(standard("gold_coin", CAT_UTILITIES, ModRegistry.GOLD_COIN, 1, "gui.backpackmod.wb_sub_coin",
                IngredientReq.of(Items.GOLD_INGOT, 4)));

        list.add(standard("pixel_land_claim", CAT_UTILITIES, ModRegistry.PIXEL_LAND_CLAIM, 1, "gui.backpackmod.wb_sub_claim",
                IngredientReq.of(Items.GOLD_INGOT, 16), IngredientReq.of(Items.DIAMOND, 8),
                IngredientReq.of(Items.AMETHYST_SHARD, 32), IngredientReq.of(Items.COMPASS, 4)));

        list.add(standard("pixel_waystone", CAT_UTILITIES, ModRegistry.PIXEL_WAYSTONE_ITEM, 1, "gui.backpackmod.wb_sub_tp_block",
                IngredientReq.of(Items.STONE_BRICKS, 16), IngredientReq.of(Items.AMETHYST_SHARD, 16),
                IngredientReq.of(Items.ENDER_PEARL, 8), IngredientReq.of(ModRegistry.GOLD_COIN, 2)));

        list.add(standard("pixel_return_stone", CAT_UTILITIES, ModRegistry.PIXEL_RETURN_STONE, 1, "gui.backpackmod.wb_sub_tp_stone",
                IngredientReq.of(Items.ENDER_PEARL, 16), IngredientReq.of(Items.AMETHYST_SHARD, 16),
                IngredientReq.of(Items.DIAMOND, 4), IngredientReq.of(ModRegistry.GOLD_COIN, 3)));

        list.add(standard("pixel_shop", CAT_UTILITIES, ModRegistry.PIXEL_SHOP, 1, "gui.backpackmod.wb_sub_shop",
                IngredientReq.of(Items.CHEST, 1), IngredientReq.of(Items.GOLD_INGOT, 2), IngredientReq.planks(4)));

        list.add(standard("pixel_trade", CAT_UTILITIES, ModRegistry.PIXEL_TRADE, 1, "gui.backpackmod.wb_sub_trade",
                IngredientReq.of(Items.PAPER, 2), IngredientReq.of(Items.GOLD_INGOT, 1)));

        list.add(standard("pixel_flattener", CAT_UTILITIES, ModRegistry.PIXEL_FLATTENER, 1, "gui.backpackmod.wb_sub_flattener",
                IngredientReq.of(Items.DIAMOND, 8), IngredientReq.of(Items.IRON_INGOT, 32),
                IngredientReq.of(Items.REDSTONE, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 4)));

        list.add(standard("pixel_villager_orb", CAT_UTILITIES, ModRegistry.PIXEL_VILLAGER_ORB, 1, "gui.backpackmod.wb_sub_villager_orb",
                IngredientReq.of(Items.ENDER_PEARL, 16), IngredientReq.of(Items.GOLD_INGOT, 8),
                IngredientReq.of(Items.DIAMOND, 4), IngredientReq.of(ModRegistry.GOLD_COIN, 2)));

        list.add(standard("pixel_chunk_anchor", CAT_UTILITIES, ModRegistry.PIXEL_CHUNK_ANCHOR_ITEM, 1, "gui.backpackmod.wb_sub_chunk_anchor",
                IngredientReq.of(Items.OBSIDIAN, 16), IngredientReq.of(Items.REDSTONE, 16),
                IngredientReq.of(Items.ENDER_EYE, 8), IngredientReq.of(ModRegistry.GOLD_COIN, 4)));

        list.add(standard("pixel_padlock", CAT_UTILITIES, ModRegistry.PIXEL_PADLOCK, 1, "gui.backpackmod.wb_sub_padlock",
                IngredientReq.of(Items.IRON_INGOT, 8), IngredientReq.of(Items.GOLD_INGOT, 2)));

        // ==================== CATEGORY 3: BUILDINGS & FARMS (Endgame Megastructures) ====================
        list.add(standard("pixel_house", CAT_BUILDINGS, ModRegistry.PIXEL_HOUSE, 1, "tooltip.backpackmod.house_features",
                IngredientReq.logs(128), IngredientReq.stone(128),
                IngredientReq.of(Items.GLASS, 64), IngredientReq.of(ModRegistry.GOLD_COIN, 8)));

        list.add(standard("pixel_storage", CAT_BUILDINGS, ModRegistry.PIXEL_STORAGE, 1, "tooltip.backpackmod.storage_features",
                IngredientReq.logs(128), IngredientReq.of(Items.CHEST, 64),
                IngredientReq.of(Items.IRON_INGOT, 64), IngredientReq.of(ModRegistry.GOLD_COIN, 10)));

        list.add(standard("pixel_portal", CAT_BUILDINGS, ModRegistry.PIXEL_PORTAL, 1, "tooltip.backpackmod.portal_features",
                IngredientReq.of(Items.OBSIDIAN, 64), IngredientReq.of(Items.STONE_BRICKS, 64),
                IngredientReq.of(Items.AMETHYST_SHARD, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 12)));

        list.add(standard("pixel_tower", CAT_BUILDINGS, ModRegistry.PIXEL_TOWER, 1, "tooltip.backpackmod.tower_features",
                IngredientReq.of(Items.BOOKSHELF, 64), IngredientReq.of(Items.DIAMOND, 16),
                IngredientReq.of(Items.OBSIDIAN, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 12)));

        list.add(standard("pixel_farm", CAT_BUILDINGS, ModRegistry.PIXEL_FARM, 1, "tooltip.backpackmod.farm_features",
                IngredientReq.logs(128), IngredientReq.of(Items.WHEAT, 64),
                IngredientReq.of(Items.IRON_INGOT, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 8)));

        list.add(standard("pixel_animal_ranch", CAT_BUILDINGS, ModRegistry.PIXEL_ANIMAL_RANCH, 1, "tooltip.backpackmod.animal_ranch_features",
                IngredientReq.planks(128), IngredientReq.of(Items.WHEAT, 64),
                IngredientReq.of(Items.LEATHER, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 10)));

        list.add(standard("pixel_auto_farm", CAT_BUILDINGS, ModRegistry.PIXEL_AUTO_FARM, 1, "tooltip.backpackmod.auto_farm_features",
                IngredientReq.of(Items.PISTON, 64), IngredientReq.of(Items.OBSERVER, 64),
                IngredientReq.of(Items.REDSTONE, 64), IngredientReq.of(ModRegistry.GOLD_COIN, 12)));

        list.add(standard("pixel_mob_trap", CAT_BUILDINGS, ModRegistry.PIXEL_MOB_TRAP, 1, "tooltip.backpackmod.mob_trap_features",
                IngredientReq.of(Items.STONE_BRICKS, 128), IngredientReq.of(Items.DIAMOND, 32),
                IngredientReq.of(Items.IRON_BLOCK, 32), IngredientReq.of(ModRegistry.GOLD_COIN, 20)));

        Map<String, WorkbenchRecipe> map = new LinkedHashMap<>();
        for (WorkbenchRecipe r : list) {
            map.put(r.id(), r);
        }
        allRecipes = Collections.unmodifiableList(list);
        byId = Collections.unmodifiableMap(map);
    }

    private static WorkbenchRecipe standard(String id, int cat, Item output, int outCount, String subKey, IngredientReq... reqs) {
        return new WorkbenchRecipe(id, cat, RecipeKind.STANDARD, output, outCount, "", subKey, null, null, List.of(reqs));
    }

    private static WorkbenchRecipe tierUpgrade(String id, BackpackTier from, BackpackTier to, Item targetItem,
                                               String subKey, IngredientReq... reqs) {
        return new WorkbenchRecipe(id, CAT_BACKPACKS, RecipeKind.BACKPACK_TIER_UPGRADE, targetItem, 1,
                "", subKey, from, to, List.of(reqs));
    }

    private PixelWorkbenchRecipes() {}
}
