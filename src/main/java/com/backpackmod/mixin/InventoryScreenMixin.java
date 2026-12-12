package com.backpackmod.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders an upgraded, high-detail dedicated Backpack equipment slot inside the Player Inventory screen
 * directly above the offhand shield slot, featuring a refined framed recess and embossed rucksack icon.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {
    public InventoryScreenMixin(InventoryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void backpackmod$drawBackpackSlot(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int x = this.leftPos + 76;
        int y = this.topPos + 43;
        boolean hovered = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18;

        // Subtle outer decorative rim matching the inventory panel with warm gold-bronze corner accents
        int cornerAccent = hovered ? 0xFFE6B84C : 0xFF9C7B49;
        g.fill(x - 1, y - 1, x + 19, y, 0xFF5A5248);
        g.fill(x - 1, y + 18, x + 19, y + 19, 0xFFDFD8CC);
        g.fill(x - 1, y, x, y + 18, 0xFF5A5248);
        g.fill(x + 18, y, x + 19, y + 18, 0xFFDFD8CC);
        // 4 subtle corner rivets
        g.fill(x - 1, y - 1, x + 1, y + 1, cornerAccent);
        g.fill(x + 17, y - 1, x + 19, y + 1, cornerAccent);
        g.fill(x - 1, y + 17, x + 1, y + 19, cornerAccent);
        g.fill(x + 17, y + 17, x + 19, y + 19, cornerAccent);

        // Recessed Minecraft 18x18 slot bevel
        g.fill(x, y, x + 18, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 18, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);

        // Soft vertical recessed interior shading (16x16)
        g.fillGradient(x + 1, y + 1, x + 17, y + 17, hovered ? 0xFF98948D : 0xFF83807A, hovered ? 0xFFA49F96 : 0xFF928E88);

        // Draw crisp embossed rucksack silhouette when the Backpack slot is empty
        if (!this.menu.slots.isEmpty()) {
            Slot backpackSlot = this.menu.slots.get(this.menu.slots.size() - 1);
            if (backpackSlot.getItem().isEmpty()) {
                int shadow = 0xFF55514B;
                int dark   = 0xFF66615A;
                int mid    = 0xFF757068;
                int light  = 0xFFA9A39A;
                int strap  = 0xFF4F4A44;
                int buckle = hovered ? 0xFFD9B25F : 0xFFC2A366;

                // Soft bottom drop shadow
                g.fill(x + 4, y + 15, x + 14, y + 16, 0xFF6A6660);

                // Curved top carry handle
                g.fill(x + 7, y + 2, x + 11, y + 3, light);
                g.fill(x + 6, y + 3, x + 7, y + 5, light);
                g.fill(x + 11, y + 3, x + 12, y + 5, light);
                g.fill(x + 7, y + 3, x + 11, y + 4, shadow);

                // Side pouches (rounded silhouette)
                g.fill(x + 3, y + 8, x + 4, y + 14, dark);
                g.fill(x + 14, y + 8, x + 15, y + 14, dark);
                g.fill(x + 3, y + 8, x + 4, y + 9, light);
                g.fill(x + 14, y + 8, x + 15, y + 9, light);

                // Main contoured rucksack body
                g.fill(x + 4, y + 5, x + 14, y + 15, mid);
                g.fill(x + 5, y + 4, x + 13, y + 5, light);
                // Bottom & right inner contour shade
                g.fill(x + 4, y + 14, x + 14, y + 15, shadow);
                g.fill(x + 13, y + 5, x + 14, y + 14, dark);

                // Stitched top flap with highlight & crease shadow
                g.fill(x + 4, y + 5, x + 14, y + 8, light);
                g.fill(x + 5, y + 6, x + 13, y + 8, mid);
                g.fill(x + 4, y + 8, x + 14, y + 9, shadow);

                // Vertical straps
                g.fill(x + 5, y + 5, x + 6, y + 14, strap);
                g.fill(x + 12, y + 5, x + 13, y + 14, strap);

                // Warm golden-bronze clasp buckles
                g.fill(x + 5, y + 8, x + 6, y + 10, buckle);
                g.fill(x + 12, y + 8, x + 13, y + 10, buckle);

                // Recessed front pouch pocket
                g.fill(x + 7, y + 10, x + 11, y + 14, dark);
                g.fill(x + 7, y + 10, x + 11, y + 11, light);
                g.fill(x + 8, y + 11, x + 10, y + 12, buckle);
            }
        }
    }
}
