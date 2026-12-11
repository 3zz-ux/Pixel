package com.backpackmod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu backing the Pixel Shop GUI.
 * Button IDs 0..99 execute Buy offers; 100..199 execute Sell offers.
 */
public class PixelShopMenu extends AbstractContainerMenu {
    public static final int SELL_OFFSET = 100;

    private final Player player;
    private final DataSlot coinBalanceData;

    public PixelShopMenu(int id, Inventory inv) {
        super(ModRegistry.PIXEL_SHOP_MENU, id);
        this.player = inv.player;
        this.coinBalanceData = addDataSlot(new DataSlot() {
            private int clientBalance = 0;
            @Override public int get() {
                if (!player.level().isClientSide()) {
                    return PixelShopCatalog.countInInventory(player.getInventory(), ModRegistry.GOLD_COIN);
                }
                return clientBalance;
            }
            @Override public void set(int v) { clientBalance = v; }
        });
    }

    public int coinBalance() {
        return coinBalanceData.get();
    }

    public static void open(ServerPlayer sp) {
        sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new PixelShopMenu(id, inv),
                Component.translatable("gui.backpackmod.shop_title")
        ));
    }

    @Override
    public boolean clickMenuButton(Player p, int buttonId) {
        if (p.level().isClientSide()) return true;

        if (buttonId >= 0 && buttonId < PixelShopCatalog.BUY_OFFERS.size()) {
            PixelShopCatalog.Offer offer = PixelShopCatalog.BUY_OFFERS.get(buttonId);
            if (!p.isCreative() && !PixelShopCatalog.consumeFromInventory(p.getInventory(), ModRegistry.GOLD_COIN, offer.coins())) {
                playSound(p, SoundEvents.VILLAGER_NO, 0.9f);
                return false;
            }
            PixelShopCatalog.giveOrDrop(p, offer.item(), offer.count());
            broadcastChanges();
            playSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15f);
            return true;
        }

        int sellIdx = buttonId - SELL_OFFSET;
        if (sellIdx >= 0 && sellIdx < PixelShopCatalog.SELL_OFFERS.size()) {
            PixelShopCatalog.Offer offer = PixelShopCatalog.SELL_OFFERS.get(sellIdx);
            if (!PixelShopCatalog.consumeFromInventory(p.getInventory(), offer.item(), offer.count())) {
                playSound(p, SoundEvents.VILLAGER_NO, 0.9f);
                return false;
            }
            PixelShopCatalog.giveOrDrop(p, ModRegistry.GOLD_COIN, offer.coins());
            broadcastChanges();
            playSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
            return true;
        }
        return false;
    }

    private static void playSound(Player p, net.minecraft.sounds.SoundEvent sound, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, 0.6f, pitch);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return true;
    }
}
