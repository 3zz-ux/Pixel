package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative Creative-Only Pixel Admin Panel manager.
 * Strictly enforces sp.isCreative() on every packet so survival players can NEVER open or execute admin actions.
 */
public final class PixelAdminManager {
    public static void openOrSync(ServerPlayer sp, boolean openScreen) {
        if (sp == null || !sp.isCreative()) return;
        List<PixelAdminPayloads.ConfigEntry> list = new ArrayList<>();
        for (Map.Entry<String, Object> e : ModConfig.get().asMap().entrySet()) {
            boolean isBool = e.getValue() instanceof Boolean;
            list.add(new PixelAdminPayloads.ConfigEntry(e.getKey(), ModConfig.formatNumber(e.getValue()), isBool));
        }
        ServerPlayNetworking.send(sp, new PixelAdminPayloads.SyncAdminPayload(openScreen, list));
    }

    public static void handleAction(ServerPlayer sp, PixelAdminPayloads.AdminActionPayload payload) {
        if (sp == null || !sp.isCreative()) return; // Strict Creative-only security gate!

        switch (payload.action()) {
            case PixelAdminPayloads.ACT_OPEN -> openOrSync(sp, true);
            case PixelAdminPayloads.ACT_SET_CONFIG -> {
                ModConfig cfg = ModConfig.get();
                if (cfg.setSetting(payload.key(), payload.value())) {
                    ModConfig.save();
                    sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.55f, 1.2f);
                }
                openOrSync(sp, false);
            }
            case PixelAdminPayloads.ACT_OPEN_SHOP_EDITOR -> PixelShopManager.openShop(sp, 0, true);
            case PixelAdminPayloads.ACT_GIVE_SHOP_TOOL -> {
                ItemStack tool = new ItemStack(ModRegistry.PIXEL_SHOP_EDITOR);
                if (!sp.getInventory().add(tool)) sp.drop(tool, false);
                sp.sendOverlayMessage(Component.translatable("command.backpackmod.admin_gave_editor")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.2f);
            }
            case PixelAdminPayloads.ACT_SPAWN_MERCHANT -> {
                StoreSpawnerItem.spawnMerchantNpc(
                        sp.level(), sp.getX(), sp.getY(), sp.getZ(), sp.getYRot());
                sp.sendOverlayMessage(Component.translatable("command.backpackmod.admin_spawned_merchant")
                        .withStyle(ChatFormatting.GREEN));
            }
            case PixelAdminPayloads.ACT_RESET_SHOP -> {
                PixelShopManager.resetServerOffersToDefaults();
                sp.sendOverlayMessage(Component.translatable("command.backpackmod.admin_shop_reset")
                        .withStyle(ChatFormatting.GOLD));
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6f, 1.2f);
            }
            case PixelAdminPayloads.ACT_CLEAR_MARKET -> {
                int n = PixelShopManager.clearPlayerMarket();
                sp.sendOverlayMessage(Component.translatable("command.backpackmod.admin_market_cleared", n)
                        .withStyle(ChatFormatting.YELLOW));
            }
            case PixelAdminPayloads.ACT_RELOAD_CONFIG -> {
                ModConfig.reload();
                sp.sendOverlayMessage(Component.translatable("command.backpackmod.reloaded")
                        .withStyle(ChatFormatting.AQUA));
                openOrSync(sp, false);
            }
        }
    }

    private PixelAdminManager() {}
}
