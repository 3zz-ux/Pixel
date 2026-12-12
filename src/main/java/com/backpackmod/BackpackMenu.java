package com.backpackmod;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class BackpackMenu extends AbstractContainerMenu {
    public static final int BTN_TOGGLE_MAGNET = 0;
    public static final int BTN_TOGGLE_FEED = 1;
    public static final int BTN_SORT = 2;
    public static final int BTN_DEPOSIT_MATCHING = 3;
    public static final int BTN_DEPOSIT_ALL = 4;
    public static final int BTN_PULL_ALL = 5;
    public static final int BTN_TOGGLE_REFILL = 6;
    public static final int BTN_TOGGLE_COMPACT = 7;

    private final BackpackTier tier;
    private final Container container;
    private final ItemStack backpack;
    private final DataSlot magnetData;
    private final DataSlot feedData;
    private final DataSlot refillData;
    private final DataSlot compactData;

    /** Client-side constructor (tier synced via ExtendedMenuType). */
    public BackpackMenu(int id, Inventory inv, int tierOrdinal) {
        this(id, inv, BackpackTier.byOrdinal(tierOrdinal),
                new SimpleContainer(BackpackTier.byOrdinal(tierOrdinal).slots()), ItemStack.EMPTY);
    }

    public BackpackMenu(int id, Inventory inv, BackpackTier tier, Container container, ItemStack backpack) {
        super(ModRegistry.BACKPACK_MENU, id);
        this.tier = tier;
        this.container = container;
        this.backpack = backpack;

        this.magnetData = addDataSlot(new DataSlot() {
            private int clientValue = 1;
            @Override public int get() { return !backpack.isEmpty() ? (BackpackLogic.upgrades(backpack).magnet() ? 1 : 0) : clientValue; }
            @Override public void set(int v) { clientValue = v; }
        });
        this.feedData = addDataSlot(new DataSlot() {
            private int clientValue = 1;
            @Override public int get() { return !backpack.isEmpty() ? (BackpackLogic.upgrades(backpack).autoFeed() ? 1 : 0) : clientValue; }
            @Override public void set(int v) { clientValue = v; }
        });
        this.refillData = addDataSlot(new DataSlot() {
            private int clientValue = 1;
            @Override public int get() { return !backpack.isEmpty() ? (BackpackLogic.upgrades(backpack).autoRefill() ? 1 : 0) : clientValue; }
            @Override public void set(int v) { clientValue = v; }
        });
        this.compactData = addDataSlot(new DataSlot() {
            private int clientValue = 0;
            @Override public int get() { return !backpack.isEmpty() ? (BackpackLogic.upgrades(backpack).autoCompact() ? 1 : 0) : clientValue; }
            @Override public void set(int v) { clientValue = v; }
        });

        int w = width(tier);
        int gx = (w - tier.cols * 18) / 2 + 1, gy = 18;
        for (int r = 0; r < tier.rows; r++) {
            for (int c = 0; c < tier.cols; c++) {
                addSlot(new Slot(container, r * tier.cols + c, gx + c * 18, gy + r * 18) {
                    @Override public boolean mayPlace(ItemStack s) { return !(s.getItem() instanceof BackpackItem); }
                });
            }
        }
        int ix = (w - 162) / 2 + 1, iy = gy + tier.rows * 18 + 14;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, c + r * 9 + 9, ix + c * 18, iy + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, ix + c * 18, iy + 58));
        }
    }

    public static int width(BackpackTier t) { return Math.max(t.cols, 9) * 18 + 14; }
    public static int height(BackpackTier t) { return 18 + t.rows * 18 + 14 + 58 + 18 + 7; }
    public BackpackTier tier() { return tier; }
    public ItemStack backpack() { return backpack; }
    public boolean isMagnetEnabled() { return magnetData.get() != 0; }
    public boolean isAutoFeedEnabled() { return feedData.get() != 0; }
    public boolean isAutoRefillEnabled() { return refillData.get() != 0; }
    public boolean isAutoCompactEnabled() { return compactData.get() != 0; }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (backpack.isEmpty()) return false;
        switch (buttonId) {
            case BTN_TOGGLE_MAGNET -> {
                BackpackUpgrades next = BackpackLogic.upgrades(backpack).toggleMagnet();
                backpack.set(ModRegistry.UPGRADES, next);
                broadcastChanges();
                playClickSound(player, next.magnet() ? 1.15f : 0.85f);
                return true;
            }
            case BTN_TOGGLE_FEED -> {
                BackpackUpgrades next = BackpackLogic.upgrades(backpack).toggleAutoFeed();
                backpack.set(ModRegistry.UPGRADES, next);
                broadcastChanges();
                playClickSound(player, next.autoFeed() ? 1.15f : 0.85f);
                return true;
            }
            case BTN_TOGGLE_REFILL -> {
                BackpackUpgrades next = BackpackLogic.upgrades(backpack).toggleAutoRefill();
                backpack.set(ModRegistry.UPGRADES, next);
                broadcastChanges();
                playClickSound(player, next.autoRefill() ? 1.15f : 0.85f);
                return true;
            }
            case BTN_TOGGLE_COMPACT -> {
                BackpackUpgrades next = BackpackLogic.upgrades(backpack).toggleAutoCompact();
                backpack.set(ModRegistry.UPGRADES, next);
                if (next.autoCompact()) CompactRecipes.compactContainer(container);
                broadcastChanges();
                playClickSound(player, next.autoCompact() ? 1.2f : 0.85f);
                return true;
            }
            case BTN_SORT -> {
                if (BackpackLogic.sortContainer(container)) {
                    broadcastChanges();
                    playClickSound(player, 1.05f);
                }
                return true;
            }
            case BTN_DEPOSIT_MATCHING -> {
                if (BackpackLogic.depositFromInventory(player, container, true) > 0) {
                    broadcastChanges();
                    playClickSound(player, 1.2f);
                }
                return true;
            }
            case BTN_DEPOSIT_ALL -> {
                if (BackpackLogic.depositFromInventory(player, container, false) > 0) {
                    broadcastChanges();
                    playClickSound(player, 1.0f);
                }
                return true;
            }
            case BTN_PULL_ALL -> {
                if (BackpackLogic.pullToInventory(player, container) > 0) {
                    broadcastChanges();
                    playClickSound(player, 0.9f);
                }
                return true;
            }
            default -> { return false; }
        }
    }

    private static void playClickSound(Player player, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, pitch);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (!backpack.isEmpty()) {
            if (slotId >= 0 && slotId < slots.size() && slots.get(slotId).getItem() == backpack) return;
            if (type == ContainerInput.SWAP) {
                if (button >= 0 && button < 9 && player.getInventory().getItem(button) == backpack) return;
                if (button == 40 && player.getOffhandItem() == backpack) return;
            }
            if (type == ContainerInput.THROW && slotId >= 0 && slotId < slots.size()
                    && slots.get(slotId).getItem() == backpack) return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (!backpack.isEmpty() && stack == backpack) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        int n = tier.slots();
        if (index < n) {
            if (!moveItemStackTo(stack, n, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (stack.getItem() instanceof BackpackItem) return ItemStack.EMPTY;
            if (!moveItemStackTo(stack, 0, n, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return backpack.isEmpty() || BackpackLogic.holds(p, backpack);
    }
}
