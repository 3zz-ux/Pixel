package com.backpackmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.CreativeModeTabs;

public class BackpackMod implements ModInitializer {
    public static final String MOD_ID = "backpackmod";

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MOD_ID, path); }

    @Override
    public void onInitialize() {
        ModConfig.load(FabricLoader.getInstance().getConfigDir());
        ModRegistry.init();

        PayloadTypeRegistry.serverboundPlay().register(OpenBackpackPayload.TYPE, OpenBackpackPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenBackpackPayload.TYPE,
                (payload, ctx) -> BackpackLogic.openEquipped(ctx.player()));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                PixelCommands.register(dispatcher));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var uuid = handler.player.getUUID();
            StructureBuilder.clearPlayerState(uuid);
            BackpackLogic.clearPlayerState(uuid);
            HomeTeleport.clearCooldown(uuid);
        });

        PlayerBlockBreakEvents.BEFORE.register(BreakActions::before);
        UseBlockCallback.EVENT.register(CropHarvestHandler::onUseBlock);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) BackpackLogic.dropOnDeath(sp);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTickCount();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                BackpackLogic.tickAutoRefill(p);
                if (t % 2 == 0) BackpackLogic.tickMagnet(p);
                if (t % 4 == 0) BackpackLogic.tickFeed(p);
                if (t % 10 == 0) BackpackLogic.tickAutoCompact(p);
            }
        });

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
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
            out.accept(ModRegistry.GOLD_COIN);
            out.accept(ModRegistry.PIXEL_SHOP);
            out.accept(ModRegistry.PIXEL_RETURN_STONE);
            out.accept(ModRegistry.PIXEL_STORAGE);
            out.accept(ModRegistry.PIXEL_PORTAL);
            out.accept(ModRegistry.PIXEL_HOUSE);
            out.accept(ModRegistry.PIXEL_TOWER);
            out.accept(ModRegistry.PIXEL_STORE_SPAWNER);
        });
    }
}
