package com.backpackmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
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
        PayloadTypeRegistry.clientboundPlay().register(WorkbenchPayloads.SyncWorkbenchPayload.TYPE, WorkbenchPayloads.SyncWorkbenchPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(WorkbenchPayloads.CraftWorkbenchPayload.TYPE, WorkbenchPayloads.CraftWorkbenchPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelSocialPayloads.SyncSocialPayload.TYPE, PixelSocialPayloads.SyncSocialPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PixelSocialPayloads.SocialActionPayload.TYPE, PixelSocialPayloads.SocialActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PadlockPayloads.SyncPadlockPayload.TYPE, PadlockPayloads.SyncPadlockPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PadlockPayloads.PadlockActionPayload.TYPE, PadlockPayloads.PadlockActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelAdminPayloads.SyncAdminPayload.TYPE, PixelAdminPayloads.SyncAdminPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PixelAdminPayloads.AdminActionPayload.TYPE, PixelAdminPayloads.AdminActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelHudPayloads.SyncHudStatePayload.TYPE, PixelHudPayloads.SyncHudStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelHudPayloads.PixelToastPayload.TYPE, PixelHudPayloads.PixelToastPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelMapPayloads.SyncTerritoriesPayload.TYPE, PixelMapPayloads.SyncTerritoriesPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelMapPayloads.SyncGravesPayload.TYPE, PixelMapPayloads.SyncGravesPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PixelMapPayloads.SyncClanRadarPayload.TYPE, PixelMapPayloads.SyncClanRadarPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(VillagerRefreshPayload.TYPE, VillagerRefreshPayload.CODEC);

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
        ServerPlayNetworking.registerGlobalReceiver(WorkbenchPayloads.CraftWorkbenchPayload.TYPE,
                (payload, ctx) -> PixelWorkbenchManager.handleCraft(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PixelSocialPayloads.SocialActionPayload.TYPE,
                (payload, ctx) -> PixelSocialManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PadlockPayloads.PadlockActionPayload.TYPE,
                (payload, ctx) -> PadlockManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PixelAdminPayloads.AdminActionPayload.TYPE,
                (payload, ctx) -> PixelAdminManager.handleAction(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(VillagerRefreshPayload.TYPE,
                (payload, ctx) -> PixelVillagerTradeHelper.handleRefreshRequest(ctx.player()));

        // World persistence lifecycle
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            WaystoneManager.loadForServer(server);
            PixelShopManager.loadForServer(server);
            ClaimManager.loadForServer(server);
            ClanManager.loadForServer(server);
            PixelSocialManager.loadForServer(server);
            GravestoneManager.loadForServer(server);
            PadlockManager.loadForServer(server);
            ProtectedStructureManager.loadForServer(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            WaystoneManager.save();
            PixelShopManager.save();
            ClaimManager.save();
            ClanManager.save();
            GravestoneManager.save();
            PadlockManager.save();
            ProtectedStructureManager.save();
            PixelSocialManager.shutdown(server);
            PixelMapSyncManager.clearAll();
            SitHandler.cleanupAll(server);
            TradeManager.clearAll();
        });

        // Slash commands intentionally removed — all controls live in the Pixel Hub [P] and Creative-only Admin Panel [O]!

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            PixelShopManager.notifyPendingOnJoin(handler.player);
            PixelSocialManager.onPlayerJoin(handler.player);
            PixelHudSyncManager.syncForPlayer(handler.player);
            PixelMapSyncManager.syncAllForPlayer(handler.player);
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
            ProtectedStructureManager.clearPlayerState(uuid);
            PixelMapSyncManager.clearPlayerState(uuid);
            PixelFlattenerItem.clearPlayerState(uuid);
            TradeManager.cancelForPlayer(sp);
            SitHandler.cleanupPlayer(sp);
            PixelSocialManager.onPlayerDisconnect(sp);
        });

        // Pixel Land Claim, Gravestone, Padlock, & Protected Admin Structure callbacks
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
            if (level.isClientSide()) return true;
            if (!ProtectedStructureManager.canModify(player, level, pos)) return false;
            if (!GravestoneManager.canBreak(player, level, pos)) return false;
            if (!PadlockManager.canBreak(player, level, pos)) return false;
            return ClaimManager.canModify(player, level, pos);
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                PadlockManager.onBlockBroken(level, pos, sp);
            }
        });

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level.isClientSide() || player == null || hitResult == null) return InteractionResult.PASS;
            ItemStack held = player.getItemInHand(hand);
            if (held.is(ModRegistry.PIXEL_LAND_CLAIM)) return InteractionResult.PASS;
            var hitPos = hitResult.getBlockPos();
            var state = level.getBlockState(hitPos);
            // Mob Trap ON/OFF Power Switch (toggles all 16 spawners cleanly to eliminate lag!)
            if (hand == InteractionHand.MAIN_HAND && ProtectedStructureManager.tryToggleMobTrapSwitch(player, level, hitPos)) {
                return InteractionResult.SUCCESS;
            }
            // Shift + Right-Click your locked container/door (when not placing a block) to open the Padlock Manager GUI
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp
                    && !isBlockModifyingItem(held)
                    && PadlockManager.tryOpenManagerOnSneak(sp, level, hitPos)) {
                return InteractionResult.SUCCESS;
            }
            // Personal Padlock protection (works even inside shared Clan/Friend Land Claims!)
            if (!held.is(ModRegistry.PIXEL_PADLOCK) && !PadlockManager.canOpen(player, level, hitPos)) {
                return InteractionResult.FAIL;
            }
            if (!ClaimManager.canInteract(player, level, hitPos, state)) {
                return InteractionResult.FAIL;
            }
            if (!held.isEmpty() && isBlockModifyingItem(held)) {
                var placePos = hitPos.relative(hitResult.getDirection());
                if (!ProtectedStructureManager.canModify(player, level, placePos)
                        || !ProtectedStructureManager.canModify(player, level, hitPos)) {
                    return InteractionResult.FAIL;
                }
                if (!ClaimManager.canModify(player, level, placePos)) {
                    return InteractionResult.FAIL;
                }
            }
            return InteractionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) PixelSocialManager.markActivity(sp);
            if (player instanceof ServerPlayer sp && entity instanceof ServerPlayer target) {
                if (PixelSocialManager.isInActiveDuel(sp.getUUID()) || PixelSocialManager.isInActiveDuel(target.getUUID())) {
                    return InteractionResult.PASS; // Duel isolation handled strictly by ALLOW_DAMAGE
                }
            }
            return ClaimManager.canAttackEntity(player, entity) ? InteractionResult.PASS : InteractionResult.FAIL;
        });

        PlayerBlockBreakEvents.BEFORE.register(BreakActions::before);
        AttackBlockCallback.EVENT.register(PixelFlattenerItem::onAttackBlock);
        UseBlockCallback.EVENT.register(CropHarvestHandler::onUseBlock);
        UseBlockCallback.EVENT.register(SitHandler::onUseBlock);

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (entity == null) return InteractionResult.PASS;

            // Pixel Villager Orb: captures VILLAGERS ONLY!
            if (entity instanceof net.minecraft.world.entity.npc.villager.Villager villager
                    && player.getItemInHand(hand).is(ModRegistry.PIXEL_VILLAGER_ORB)) {
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
                    return PixelVillagerOrbItem.tryCaptureVillager(sp, hand, villager);
                }
                return InteractionResult.SUCCESS;
            }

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

        // Safe-Zone Invulnerability (except active 1v1 Duels!), PvP Toggle, Smart AFK Shield, Clan Friendly Fire, and Strict 1v1 Duel Isolation
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp) {
                if (ProtectedStructureManager.isInSafeZone(sp.level(), sp.blockPosition())
                        && !PixelSocialManager.isInActiveDuel(sp.getUUID())) {
                    return false;
                }
                return PixelSocialManager.allowDamage(sp, source);
            }
            return true;
        });

        // Safe 1v1 Duel non-lethal finish + Pixel Gravestone item capture on actual death
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damageAmount) -> {
            if (entity instanceof ServerPlayer sp) {
                if (!PixelSocialManager.allowDeath(sp)) {
                    return false; // Duel ended safely with zero item loss!
                }
                GravestoneManager.captureOnDeath(sp);
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) {
                TradeManager.cancelForPlayer(sp);
                SitHandler.cleanupPlayer(sp);
                BackpackLogic.dropOnDeath(sp);
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            GravestoneManager.notifyTrailOnRespawn(newPlayer);
            PixelSocialManager.refreshPlayerName(newPlayer);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTickCount();
            TradeManager.tick(server);
            SitHandler.tick(server);
            ClaimManager.tick(server);
            ProtectedStructureManager.tick(server);
            PixelDpsDummyManager.tick(server);
            GravestoneManager.tick(server);
            PixelSocialManager.tick(server);
            PixelHudSyncManager.tick(server);
            PixelMapSyncManager.tick(server);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                BackpackLogic.tickAutoRefill(p);
                BackpackLogic.tickMagnet(p); // every tick so drops never slip past magnet!
                if (t % 4 == 0) {
                    BackpackLogic.tickFeed(p);
                    if (p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu) {
                        var orbs = p.level().getEntitiesOfClass(ExperienceOrb.class,
                                p.getBoundingBox().inflate(6.0), ExperienceOrb::isAlive);
                        for (ExperienceOrb orb : orbs) {
                            p.takeXpDelay = 0;
                            orb.setPos(p.getX(), p.getY() + 0.5, p.getZ());
                            orb.playerTouch(p);
                        }
                    }
                }
                if (t % 10 == 0) BackpackLogic.tickAutoCompact(p);
            }
        });

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Monster monster
                    && !monster.isPersistenceRequired()
                    && !monster.hasCustomName()
                    && (ClaimManager.isNoMobSpawnAt(level, monster.blockPosition())
                            || ProtectedStructureManager.isNoMobSpawnAt(level, monster.blockPosition()))) {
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
            out.accept(ModRegistry.PIXEL_WORKBENCH_ITEM);
            for (var item : ModRegistry.BACKPACKS.values()) out.accept(item);
            for (var item : ModRegistry.HAMMERS) out.accept(item);
            for (var item : ModRegistry.EXCAVATORS) out.accept(item);
            out.accept(ModRegistry.PIXEL_FLATTENER);
            out.accept(ModRegistry.PIXEL_LAND_CLAIM);
            out.accept(ModRegistry.PIXEL_PADLOCK);
            out.accept(ModRegistry.PIXEL_VILLAGER_ORB);
            out.accept(ModRegistry.PIXEL_TITLE_TICKET);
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
            out.accept(ModRegistry.PIXEL_SPAWN_CORE);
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
