package com.backpackmod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModRegistry {
    public static final EnumMap<BackpackTier, Item> BACKPACKS = new EnumMap<>(BackpackTier.class);
    public static final List<Item> HAMMERS = new ArrayList<>();
    public static final List<Item> EXCAVATORS = new ArrayList<>();

    public static DataComponentType<BackpackUpgrades> UPGRADES;
    public static DataComponentType<BlockPos> FLATTENER_POS;
    public static AttachmentType<ItemStack> EQUIPPED;
    public static AttachmentType<HomeLocation> HOME_LOCATION;
    public static AttachmentType<Boolean> XP_MARK;

    public static MenuType<BackpackMenu> BACKPACK_MENU;
    public static RecipeSerializer<UpgradeRecipe> UPGRADE_RECIPE;

    public static Block PIXEL_WAYSTONE_BLOCK;
    public static Block PIXEL_WORKBENCH_BLOCK;
    public static Block PIXEL_GRAVESTONE_BLOCK;
    public static Block PIXEL_CHUNK_ANCHOR_BLOCK;

    public static Item GOLD_COIN;
    public static Item PIXEL_WORKBENCH_ITEM;
    public static Item PIXEL_GRAVESTONE_ITEM;
    public static Item PIXEL_CHUNK_ANCHOR_ITEM;
    public static Item PIXEL_VILLAGER_ORB;
    public static Item PIXEL_PADLOCK;
    public static Item PIXEL_TITLE_TICKET;
    public static Item PIXEL_SHOP;
    public static Item PIXEL_SHOP_EDITOR;
    public static Item PIXEL_TRADE;
    public static Item PIXEL_FLATTENER;
    public static Item PIXEL_RETURN_STONE;
    public static Item PIXEL_WAYSTONE_ITEM;
    public static Item PIXEL_STORAGE;
    public static Item PIXEL_PORTAL;
    public static Item PIXEL_HOUSE;
    public static Item PIXEL_FARM;
    public static Item PIXEL_MOB_TRAP;
    public static Item PIXEL_ANIMAL_RANCH;
    public static Item PIXEL_AUTO_FARM;
    public static Item PIXEL_TOWER;
    public static Item PIXEL_STORE_SPAWNER;
    public static Item PIXEL_SPAWN_CORE;
    public static Item PIXEL_LAND_CLAIM;

    private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackpackMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, BackpackMod.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
    }

    private record ToolSpec(String name, ToolMaterial material, int size) {}

    public static void init() {
        UPGRADES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, BackpackMod.id("upgrades"),
                DataComponentType.<BackpackUpgrades>builder()
                        .persistent(BackpackUpgrades.CODEC)
                        .networkSynchronized(BackpackUpgrades.STREAM_CODEC).build());

        FLATTENER_POS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, BackpackMod.id("flattener_pos"),
                DataComponentType.<BlockPos>builder()
                        .persistent(BlockPos.CODEC)
                        .networkSynchronized(BlockPos.STREAM_CODEC).build());

        EQUIPPED = AttachmentRegistry.create(BackpackMod.id("equipped_backpack"), b -> b
                .persistent(ItemStack.OPTIONAL_CODEC)
                .syncWith(ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.all())
                .copyOnDeath());

        // Kept for seamless migration of legacy Wave 2 homes into Waystones
        HOME_LOCATION = AttachmentRegistry.create(BackpackMod.id("home_location"), b -> b
                .persistent(HomeLocation.CODEC)
                .copyOnDeath());

        XP_MARK = AttachmentRegistry.create(BackpackMod.id("xp_x6"), b -> b.persistent(Codec.BOOL));

        PIXEL_WAYSTONE_BLOCK = block("pixel_waystone", PixelWaystoneBlock::new,
                BlockBehaviour.Properties.of()
                        .strength(3.5f, 12.0f)
                        .sound(SoundType.AMETHYST)
                        .lightLevel(s -> 10)
                        .noOcclusion());

        PIXEL_WORKBENCH_BLOCK = block("pixel_workbench", PixelWorkbenchBlock::new,
                BlockBehaviour.Properties.of()
                        .strength(2.5f, 8.0f)
                        .sound(SoundType.WOOD)
                        .lightLevel(s -> 4));

        PIXEL_GRAVESTONE_BLOCK = block("pixel_gravestone", PixelGravestoneBlock::new,
                BlockBehaviour.Properties.of()
                        .strength(4.0f, 3600000.0f)
                        .sound(SoundType.STONE)
                        .lightLevel(s -> 7)
                        .noOcclusion());

        PIXEL_CHUNK_ANCHOR_BLOCK = block("pixel_chunk_anchor", PixelChunkAnchorBlock::new,
                BlockBehaviour.Properties.of()
                        .strength(3.5f, 18.0f)
                        .sound(SoundType.AMETHYST)
                        .lightLevel(s -> 9));

        for (BackpackTier t : BackpackTier.values()) {
            Item.Properties p = new Item.Properties().stacksTo(1)
                    .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .component(UPGRADES, BackpackUpgrades.DEFAULT);
            if (t.fireproof) p.fireResistant();
            BACKPACKS.put(t, item(t.id + "_backpack", props -> new BackpackItem(props, t), p));
        }

        List<ToolSpec> toolSpecs = List.of(
                new ToolSpec("wooden", ToolMaterial.WOOD, 3),
                new ToolSpec("stone", ToolMaterial.STONE, 4),
                new ToolSpec("iron", ToolMaterial.IRON, 5),
                new ToolSpec("golden", ToolMaterial.GOLD, 5),
                new ToolSpec("diamond", ToolMaterial.DIAMOND, 6),
                new ToolSpec("netherite", ToolMaterial.NETHERITE, 7)
        );

        for (ToolSpec h : toolSpecs) {
            Item.Properties p = new Item.Properties()
                    .pickaxe(h.material(), 1.0f, -2.8f)
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
            HAMMERS.add(item(h.name() + "_hammer", props -> new HammerItem(props, h.size()), p));
        }

        for (ToolSpec e : toolSpecs) {
            Item.Properties p = new Item.Properties()
                    .shovel(e.material(), 1.5f, -3.0f)
                    .component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
            EXCAVATORS.add(item(e.name() + "_excavator", props -> new ExcavatorItem(props, e.size()), p));
        }

        GOLD_COIN = item("gold_coin", Item::new, new Item.Properties());
        PIXEL_WORKBENCH_ITEM = item("pixel_workbench",
                props -> new BlockItem(PIXEL_WORKBENCH_BLOCK, props),
                new Item.Properties().rarity(Rarity.RARE));
        PIXEL_GRAVESTONE_ITEM = item("pixel_gravestone",
                props -> new BlockItem(PIXEL_GRAVESTONE_BLOCK, props),
                new Item.Properties().rarity(Rarity.RARE));
        PIXEL_CHUNK_ANCHOR_ITEM = item("pixel_chunk_anchor",
                props -> new BlockItem(PIXEL_CHUNK_ANCHOR_BLOCK, props),
                new Item.Properties().rarity(Rarity.EPIC));
        PIXEL_VILLAGER_ORB = item("pixel_villager_orb", PixelVillagerOrbItem::new,
                new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        PIXEL_PADLOCK = item("pixel_padlock", PixelPadlockItem::new,
                new Item.Properties().rarity(Rarity.UNCOMMON));
        PIXEL_TITLE_TICKET = item("pixel_title_ticket", PixelTitleTicketItem::new,
                new Item.Properties().rarity(Rarity.EPIC));
        PIXEL_SHOP = item("pixel_shop", PixelShopItem::new, new Item.Properties());
        PIXEL_SHOP_EDITOR = item("pixel_shop_editor", ShopEditorItem::new, new Item.Properties());
        PIXEL_TRADE = item("pixel_trade", PixelTradeItem::new, new Item.Properties());
        PIXEL_FLATTENER = item("pixel_flattener", PixelFlattenerItem::new, new Item.Properties());
        PIXEL_RETURN_STONE = item("pixel_return_stone", ReturnStoneItem::new, new Item.Properties());
        PIXEL_WAYSTONE_ITEM = item("pixel_waystone",
                props -> new BlockItem(PIXEL_WAYSTONE_BLOCK, props),
                new Item.Properties().rarity(Rarity.RARE));
        PIXEL_STORAGE = item("pixel_storage", PixelStorageItem::new, new Item.Properties());
        PIXEL_PORTAL = item("pixel_portal", PixelPortalItem::new, new Item.Properties());
        PIXEL_HOUSE = item("pixel_house", PixelHouseItem::new, new Item.Properties());
        PIXEL_FARM = item("pixel_farm", PixelFarmItem::new, new Item.Properties());
        PIXEL_MOB_TRAP = item("pixel_mob_trap", PixelMobTrapItem::new, new Item.Properties());
        PIXEL_ANIMAL_RANCH = item("pixel_animal_ranch", PixelAnimalRanchItem::new, new Item.Properties());
        PIXEL_AUTO_FARM = item("pixel_auto_farm", PixelAutoFarmItem::new, new Item.Properties());
        PIXEL_TOWER = item("pixel_tower", PixelTowerItem::new, new Item.Properties());
        PIXEL_STORE_SPAWNER = item("pixel_store_spawner", StoreSpawnerItem::new, new Item.Properties());
        PIXEL_SPAWN_CORE = item("pixel_spawn_core", PixelSpawnItem::new, new Item.Properties());
        PIXEL_LAND_CLAIM = item("pixel_land_claim", PixelLandClaimItem::new, new Item.Properties());

        BACKPACK_MENU = Registry.register(BuiltInRegistries.MENU, BackpackMod.id("backpack"),
                new ExtendedMenuType<BackpackMenu, Integer>(BackpackMenu::new, ByteBufCodecs.VAR_INT));
        UPGRADE_RECIPE = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, BackpackMod.id("backpack_upgrade"),
                new RecipeSerializer<UpgradeRecipe>(MapCodec.unit(UpgradeRecipe::new), StreamCodec.unit(new UpgradeRecipe())));
    }

    private ModRegistry() {}
}
