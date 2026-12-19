package com.backpackmod;

import com.backpackmod.mixin.AbstractVillagerAccessor;
import com.backpackmod.mixin.MerchantMenuAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;

/**
 * Server-side Villager trade utility:
 * - Regenerates full trade offers across levels 1..villagerLevel cleanly on demand (Refresh ↻ button).
 * - Used both by the in-GUI Refresh button AND when spawning Pixel Spawn villagers so they start with rich offers.
 */
public final class PixelVillagerTradeHelper {
    public static void populateOffersForCurrentLevel(ServerLevel sl, Villager villager) {
        if (sl == null || villager == null) return;
        VillagerData data = villager.getVillagerData();
        VillagerProfession prof = data.profession().value();
        int maxLevel = Math.max(1, Math.min(5, data.level()));

        MerchantOffers fresh = new MerchantOffers();
        AbstractVillagerAccessor acc = (AbstractVillagerAccessor) villager;
        acc.backpackmod$setOffers(fresh);

        for (int lvl = 1; lvl <= maxLevel; lvl++) {
            ResourceKey<TradeSet> tradeSet = prof.getTrades(lvl);
            if (tradeSet != null) {
                acc.backpackmod$addOffersFromTradeSet(sl, fresh, tradeSet);
            }
        }
    }

    public static void handleRefreshRequest(ServerPlayer sp) {
        if (sp == null || !(sp.containerMenu instanceof MerchantMenu menu)) return;
        Merchant trader = ((MerchantMenuAccessor) menu).backpackmod$getTrader();
        if (!(trader instanceof Villager villager)) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.villager_refresh_unavailable")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (!ModConfig.get().villagerRefreshAnytime && villager.getVillagerXp() > 0 && !sp.isCreative()) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.villager_refresh_locked")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!(villager.level() instanceof ServerLevel sl)) return;

        populateOffersForCurrentLevel(sl, villager);
        MerchantOffers offers = villager.getOffers();
        menu.setOffers(offers);
        sp.sendMerchantOffers(
                menu.containerId,
                offers,
                villager.getVillagerData().level(),
                villager.getVillagerXp(),
                villager.showProgressBar(),
                villager.canRestock()
        );
        sl.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.85f, 1.15f);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                villager.getX(), villager.getY() + 1.5, villager.getZ(),
                8, 0.35, 0.35, 0.35, 0.05);
    }

    private PixelVillagerTradeHelper() {}
}
