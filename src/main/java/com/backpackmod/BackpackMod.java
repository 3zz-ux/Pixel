package com.backpackmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

public class BackpackMod implements ModInitializer {
    public static final String MOD_ID = "backpackmod";

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MOD_ID, path); }

    @Override
    public void onInitialize() {
        ModConfig.load(FabricLoader.getInstance().getConfigDir());
        ModRegistry.init();

        // Networking payloads (C2S & S2C)
        PayloadTypeRegistry.serverboundPlay().register(OpenBackpackPayload.TYPE, OpenBackpackPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BackpackFilterPayloads.FilterActionPayload.TYPE, BackpackFilterPayloads.FilterActionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BackpackFilterPayloads.TrashSlotsPayload.TYPE, BackpackFilterPayloads.TrashSlotsPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BackpackFilterPayloads.SyncFilterPayload.TYPE, BackpackFilterPayloads.SyncFilterPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WaystonePayloads.SyncWaystonesPayload.TYPE, WaystonePayloads.SyncWaystonesPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(WaystonePayloads.WaystoneActionPayload.TYPE, WaystonePayloads.WaystoneActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShopPayloads.SyncShopPayload.TYPE, ShopPayloads.SyncShopPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShopPayloads.ShopActionPayload.TYPE, ShopPayloads.ShopActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TradePayloads.SyncTradePayload.TYPE, TradePayloads.SyncTradePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(TradePayloads.TradeActionPayload.TYPE, TradePayloads.TradeActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClaimPayloads.SyncClaimPayload.TYPE, ClaimPayloads.SyncClaimPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ClaimPayloads.ClaimActionPayload.TYPE, ClaimPayloads.ClaimActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClaimPayloads.SyncVisibleBordersPayload.TYPE, ClaimPayloads.SyncVisibleBordersPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ClaimPayloads.SyncClientPerfPayload.TYPE, ClaimPayloads.SyncClientPerfPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenBackpackPayload.TYPE,
                (payload, ctx) -> BackpackLogic.openEquipped(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(BackpackFilterPayloads.FilterActionPayload.TYPE,
                (payload, ctx) -> BackpackLogic.handleFilterAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(BackpackFilterPayloads.TrashSlotsPayload.TYPE,
                (payload, ctx) -> BackpackLogic.handleTrashSlots(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(WaystonePayloads.WaystoneActionPayload.TYPE,
                (payload, ctx) -> WaystoneManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ShopPayloads.ShopActionPayload.TYPE,
                (payload, ctx) -> PixelShopManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(TradePayloads.TradeActionPayload.TYPE,
                (payload, ctx) -> TradeManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ClaimPayloads.ClaimActionPayload.TYPE,
                (payload, ctx) -> ClaimManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ClaimPayloads.SyncClientPerfPayload.TYPE,
                (payload, ctx) -> ClaimManager.updateClientPerf(ctx.player(), payload.borderViewChunks(), payload.particleDensity()));

        // World persistence lifecycle for Waystones, Pixel Shop/Market, & Land Claims
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            WaystoneManager.loadForServer(server);
            PixelShopManager.loadForServer(server);
            ClaimManager.loadForServer(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            WaystoneManager.save();
            PixelShopManager.save();
            ClaimManager.save();
            SitHandler.cleanupAll(server);
            TradeManager.clearAll();
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                PixelCommands.register(dispatcher));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            PixelShopManager.notifyPendingOnJoin(handler.player);
            ClaimManager.syncVisibleBordersTo(handler.player);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer sp = handler.player;
            var uuid = sp.getUUID();
            StructureBuilder.clearPlayerState(uuid);
            BackpackLogic.clearPlayerState(uuid);
            HomeTeleport.clearCooldown(uuid);
            WaystoneManager.clearPlayerState(uuid);
            PixelShopManager.clearPlayerState(uuid);
            ClaimManager.clearPlayerState(uuid);
            PixelFlattenerItem.clearPlayerState(uuid);
            TradeManager.cancelForPlayer(sp);
            SitHandler.cleanupPlayer(sp);
        });

        // Pixel Land Claim protection callbacks (registered before interactive handlers)
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) ->
                level.isClientSide() || ClaimManager.canModify(player, level, pos));

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level.isClientSide() || player == null || hitResult == null) return InteractionResult.PASS;
            ItemStack held = player.getItemInHand(hand);
            if (held.is(ModRegistry.PIXEL_LAND_CLAIM)) return InteractionResult.PASS;
            var hitPos = hitResult.getBlockPos();
            var state = level.getBlockState(hitPos);
            if (!ClaimManager.canInteract(player, level, hitPos, state)) {
                return InteractionResult.FAIL;
            }
            if (!held.isEmpty() && isBlockModifyingItem(held)) {
                var placePos = hitPos.relative(hitResult.getDirection());
                if (!ClaimManager.canModify(player, level, placePos)) {
                    return InteractionResult.FAIL;
                }
            }
            return InteractionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()) return InteractionResult.PASS;
            return ClaimManager.canAttackEntity(player, entity) ? InteractionResult.PASS : InteractionResult.FAIL;
        });

        PlayerBlockBreakEvents.BEFORE.register(BreakActions::before);
        AttackBlockCallback.EVENT.register(PixelFlattenerItem::onAttackBlock);
        UseBlockCallback.EVENT.register(CropHarvestHandler::onUseBlock);
        UseBlockCallback.EVENT.register(SitHandler::onUseBlock);

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (entity == null) return InteractionResult.PASS;

            // Pixel Merchant NPC opens Pixel Shop
            if (entity.entityTags().contains(StoreSpawnerItem.MERCHANT_TAG)) {
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
                    boolean holdingEditor = sp.getItemInHand(hand).is(ModRegistry.PIXEL_SHOP_EDITOR)
                            && PixelCommands.isCreativeOrAdmin(sp);
                    PixelShopManager.openShop(sp, 0, holdingEditor);
                }
                return InteractionResult.SUCCESS;
            }

            // Right-clicking another player with Pixel Trade item sends request & opens Trade Hub (or Trade Window if mutual)
            if (entity instanceof ServerPlayer target && player.getItemInHand(hand).is(ModRegistry.PIXEL_TRADE)) {
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
                    TradeManager.requestTrade(sp, target);
                    if (!TradeManager.hasActiveSession(sp.getUUID())) {
                        TradeManager.openTradeHub(sp);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (level.isClientSide() && entity instanceof net.minecraft.world.entity.player.Player
                    && player.getItemInHand(hand).is(ModRegistry.PIXEL_TRADE)) {
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) {
                TradeManager.cancelForPlayer(sp);
                SitHandler.cleanupPlayer(sp);
                BackpackLogic.dropOnDeath(sp);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTickCount();
            TradeManager.tick(server);
            SitHandler.tick(server);
            ClaimManager.tick(server);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                BackpackLogic.tickAutoRefill(p);
                BackpackLogic.tickMagnet(p); // every tick so drops never slip past magnet!
                if (t % 4 == 0) BackpackLogic.tickFeed(p);
                if (t % 10 == 0) BackpackLogic.tickAutoCompact(p);
            }
        });

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Monster monster
                    && !monster.isPersistenceRequired()
                    && !monster.hasCustomName()
                    && ClaimManager.isNoMobSpawnAt(level, monster.blockPosition())) {
                monster.discard();
                return;
            }
            int mult = ModConfig.get().xpMultiplier;
            if (mult > 1 && entity instanceof ExperienceOrb orb && !orb.hasAttached(ModRegistry.XP_MARK)) {
                orb.setAttached(ModRegistry.XP_MARK, true);
                long scaled = (long) orb.getValue() * mult;
                int clamped = (int) Math.min(Integer.MAX_VALUE / 2, scaled);
                ((com.backpackmod.mixin.ExperienceOrbAccessor) orb).backpackmod$setValue(clamped);
            }
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> {
            for (var item : ModRegistry.BACKPACKS.values()) out.accept(item);
            for (var item : ModRegistry.HAMMERS) out.accept(item);
            for (var item : ModRegistry.EXCAVATORS) out.accept(item);
            out.accept(ModRegistry.PIXEL_FLATTENER);
            out.accept(ModRegistry.PIXEL_LAND_CLAIM);
            out.accept(ModRegistry.GOLD_COIN);
            out.accept(ModRegistry.PIXEL_SHOP);
            out.accept(ModRegistry.PIXEL_SHOP_EDITOR);
            out.accept(ModRegistry.PIXEL_TRADE);
            out.accept(ModRegistry.PIXEL_RETURN_STONE);
            out.accept(ModRegistry.PIXEL_WAYSTONE_ITEM);
            out.accept(ModRegistry.PIXEL_STORAGE);
            out.accept(ModRegistry.PIXEL_PORTAL);
            out.accept(ModRegistry.PIXEL_HOUSE);
            out.accept(ModRegistry.PIXEL_FARM);
            out.accept(ModRegistry.PIXEL_MOB_TRAP);
            out.accept(ModRegistry.PIXEL_ANIMAL_RANCH);
            out.accept(ModRegistry.PIXEL_AUTO_FARM);
            out.accept(ModRegistry.PIXEL_TOWER);
            out.accept(ModRegistry.PIXEL_STORE_SPAWNER);
        });
    }

    private static boolean isBlockModifyingItem(ItemStack stack) {
        var item = stack.getItem();
        return item instanceof BlockItem
                || item instanceof BucketItem
                || item instanceof FlintAndSteelItem
                || item instanceof FireChargeItem
                || item instanceof BoneMealItem
                || item instanceof SpawnEggItem
                || item instanceof HangingEntityItem;
    }
}
