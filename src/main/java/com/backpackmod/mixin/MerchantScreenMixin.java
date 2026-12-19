package com.backpackmod.mixin;

import com.backpackmod.VillagerRefreshPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a sleek Refresh (↻) button to the top-right header of the Villager trading screen so players
 * can reroll villager trades with a single click instead of breaking and replacing workstations.
 */
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<MerchantMenu> {
    @Shadow private int shopItem;
    @Shadow private int scrollOff;

    protected MerchantScreenMixin(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void backpackmod$addRefreshTradesButton(CallbackInfo ci) {
        // Place neatly in the top-right corner of the Merchant panel (no overlap with title, XP bar, or slots!)
        int bx = this.leftPos + this.imageWidth - 58;
        int by = this.topPos + 3;
        Button refreshBtn = Button.builder(
                        Component.translatable("gui.backpackmod.villager_refresh_btn")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        btn -> {
                            this.shopItem = 0;
                            this.scrollOff = 0;
                            ClientPlayNetworking.send(new VillagerRefreshPayload());
                        })
                .bounds(bx, by, 54, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.backpackmod.villager_refresh_tip")))
                .build();
        this.addRenderableWidget(refreshBtn);
    }
}
