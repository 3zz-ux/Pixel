package com.backpackmod.mixin;

import com.backpackmod.BackpackItem;
import com.backpackmod.BackpackSlot;
import com.backpackmod.EquipContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the backpack slot above the offhand slot (appended last, so vanilla slot indices are unchanged)
 * and supports Shift-Click to equip/unequip backpacks cleanly.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractContainerMenu {
    @Unique private int backpackmod$slotIndex = -1;

    protected InventoryMenuMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void backpackmod$addSlot(Inventory inv, boolean active, Player owner, CallbackInfo ci) {
        Slot added = this.addSlot(new BackpackSlot(new EquipContainer(owner), 77, 44));
        this.backpackmod$slotIndex = added.index;
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void backpackmod$shiftClickBackpack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if (backpackmod$slotIndex < 0 || index < 0 || index >= this.slots.size()) return;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return;
        ItemStack stack = slot.getItem();

        // Shift-click FROM equipped backpack slot -> move back to player inventory (9..45)
        if (index == backpackmod$slotIndex) {
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 9, 45, false)) {
                cir.setReturnValue(ItemStack.EMPTY);
                return;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            cir.setReturnValue(copy);
            return;
        }

        // Shift-click a BackpackItem in player inventory (9..44) -> equip into empty backpack slot
        if (index >= 9 && index < 45 && stack.getItem() instanceof BackpackItem) {
            Slot equipSlot = this.slots.get(backpackmod$slotIndex);
            if (!equipSlot.hasItem() && equipSlot.mayPlace(stack)) {
                ItemStack copy = stack.copy();
                if (this.moveItemStackTo(stack, backpackmod$slotIndex, backpackmod$slotIndex + 1, false)) {
                    if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
                    else slot.setChanged();
                    cir.setReturnValue(copy);
                }
            }
        }
    }
}
