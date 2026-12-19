package com.backpackmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S packet triggered by clicking the Refresh (↻) button in the Villager trade screen. */
public record VillagerRefreshPayload() implements CustomPacketPayload {
    public static final Type<VillagerRefreshPayload> TYPE = new Type<>(BackpackMod.id("villager_refresh_trades"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VillagerRefreshPayload> CODEC =
            StreamCodec.unit(new VillagerRefreshPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
