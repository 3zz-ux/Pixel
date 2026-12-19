package com.backpackmod.client;

import com.backpackmod.BackpackFilterPayloads;
import com.backpackmod.BackpackMod;
import com.backpackmod.ClaimPayloads;
import com.backpackmod.ModRegistry;
import com.backpackmod.OpenBackpackPayload;
import com.backpackmod.PadlockPayloads;
import com.backpackmod.PixelAdminPayloads;
import com.backpackmod.PixelHudPayloads;
import com.backpackmod.PixelMapPayloads;
import com.backpackmod.PixelSocialPayloads;
import com.backpackmod.ShopPayloads;
import com.backpackmod.TradePayloads;
import com.backpackmod.WaystonePayloads;
import com.backpackmod.WorkbenchPayloads;
import com.backpackmod.client.xaero.PixelXaeroCompat;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;

@SuppressWarnings({"rawtypes", "unchecked"})
public class BackpackClient implements ClientModInitializer {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackpackMod.id("backpack"), "main");
    private static KeyMapping openKey;
    private static KeyMapping nightVisionKey;
    private static KeyMapping hudToggleKey;
    private static KeyMapping pixelHubKey;
    private static KeyMapping adminPanelKey;
    private static boolean nightVisionActive = false;

    public static boolean isNightVisionActive() {
        return nightVisionActive;
    }

    @Override
    public void onInitializeClient() {
        PixelHudPrefs.load();
        MenuScreens.register(ModRegistry.BACKPACK_MENU, BackpackScreen::new);
        ModelLayerRegistry.registerModelLayer(LAYER, BackpackModel::createLayer);

        // S2C receivers: Backpack Magnet Filter, Waystones, Pixel Shop, Pixel Trade
        ClientPlayNetworking.registerGlobalReceiver(BackpackFilterPayloads.SyncFilterPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    if (ctx.client().gui.screen() instanceof BackpackScreen bs) {
                        bs.updateMagnetFilter(payload.ignoredIds());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(WaystonePayloads.SyncWaystonesPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof WaystoneScreen ws) {
                        ws.updateData(payload.entries(), payload.canAdmin(), payload.playerUuid(), payload.promptNewName(), payload.requiredNameId());
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new WaystoneScreen(
                                payload.entries(), payload.canAdmin(), payload.playerUuid(), payload.promptNewName(), payload.requiredNameId()));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(ShopPayloads.SyncShopPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof PixelShopScreen shop) {
                        shop.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelShopScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(TradePayloads.SyncTradePayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof PixelTradeScreen ts) {
                        ts.updateData(payload);
                    } else if (payload.openScreen() && !payload.closeScreen()) {
                        mc.gui.setScreen(new PixelTradeScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(ClaimPayloads.SyncClaimPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof PixelClaimScreen cs) {
                        cs.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelClaimScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(WorkbenchPayloads.SyncWorkbenchPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof PixelWorkbenchScreen ws) {
                        ws.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelWorkbenchScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(PixelSocialPayloads.SyncSocialPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.gui.screen() instanceof PixelHubScreen hub) {
                        hub.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelHubScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(PadlockPayloads.SyncPadlockPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (payload.closeScreen()) {
                        if (mc.gui.screen() instanceof PixelPadlockScreen) mc.gui.setScreen(null);
                        return;
                    }
                    if (mc.gui.screen() instanceof PixelPadlockScreen ps) {
                        ps.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelPadlockScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(PixelAdminPayloads.SyncAdminPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    var mc = ctx.client();
                    if (mc.player == null || !mc.player.isCreative()) return;
                    if (mc.gui.screen() instanceof PixelAdminScreen as) {
                        as.updateData(payload);
                    } else if (payload.openScreen()) {
                        mc.gui.setScreen(new PixelAdminScreen(payload));
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(PixelHudPayloads.SyncHudStatePayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> PixelHudState.applySync(payload)));

        ClientPlayNetworking.registerGlobalReceiver(PixelHudPayloads.PixelToastPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> PixelToastManager.pushFromPayload(payload)));

        ClientPlayNetworking.registerGlobalReceiver(PixelMapPayloads.SyncTerritoriesPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> PixelClientMapData.applyTerritories(payload)));

        ClientPlayNetworking.registerGlobalReceiver(PixelMapPayloads.SyncGravesPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> PixelClientMapData.applyGraves(payload)));

        ClientPlayNetworking.registerGlobalReceiver(PixelMapPayloads.SyncClanRadarPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> PixelClientMapData.applyClanRadar(payload)));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PixelHudState.clear();
            PixelLootFeed.clear();
            PixelToastManager.clear();
            PixelOverheadHealthRenderer.clear();
            PixelClientMapData.clear();
        });

        KeyMapping.Category pixelCategory = KeyMapping.Category.register(BackpackMod.id("main"));

        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backpackmod.open", InputConstants.KEY_B, pixelCategory));
        nightVisionKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backpackmod.night_vision", InputConstants.KEY_V, pixelCategory));
        hudToggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backpackmod.toggle_hud", InputConstants.KEY_H, pixelCategory));
        pixelHubKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backpackmod.pixel_menu", InputConstants.KEY_P, pixelCategory));
        adminPanelKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backpackmod.admin_panel", InputConstants.KEY_O, pixelCategory));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            PixelLootFeed.onClientTick(mc);
            PixelXaeroCompat.onClientTick(mc);

            while (openKey.consumeClick()) {
                if (mc.player != null) ClientPlayNetworking.send(new OpenBackpackPayload());
            }

            while (pixelHubKey.consumeClick()) {
                if (mc.player != null) {
                    ClientPlayNetworking.send(new PixelSocialPayloads.SocialActionPayload(
                            PixelSocialPayloads.ACT_OPEN_HUB, "", "", PixelSocialPayloads.TAB_SETTINGS));
                }
            }

            while (adminPanelKey.consumeClick()) {
                if (mc.player != null && mc.player.isCreative()) {
                    ClientPlayNetworking.send(new PixelAdminPayloads.AdminActionPayload(
                            PixelAdminPayloads.ACT_OPEN, "", ""));
                }
            }

            while (nightVisionKey.consumeClick()) {
                if (mc.player != null) {
                    nightVisionActive = !nightVisionActive;
                    mc.player.sendOverlayMessage(Component.translatable(
                            nightVisionActive ? "message.backpackmod.night_vision_on" : "message.backpackmod.night_vision_off"));
                }
            }

            while (hudToggleKey.consumeClick()) {
                if (mc.player != null) {
                    PixelHudOverlay.HudMode next = PixelHudOverlay.cycleMode();
                    String key = switch (next) {
                        case FULL -> "message.backpackmod.hud_full";
                        case COMPACT -> "message.backpackmod.hud_compact";
                        case OFF -> "message.backpackmod.hud_off";
                    };
                    mc.player.sendOverlayMessage(Component.translatable(key));
                }
            }
        });

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof AvatarRenderer)
                helper.register(new BackpackLayer((RenderLayerParent) renderer, new BackpackModel(ctx.bakeLayer(LAYER))));
        });

        HammerOutlineRenderer.register();
        PixelOverheadHealthRenderer.register();
        PixelHudOverlay.register();
        PixelXaeroCompat.init();
    }
}
