package com.backpackmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Networking payloads for the Pixel Workbench GUI:
 * - S2C SyncWorkbenchPayload: live server-authoritative resource counts (Inventory + Equipped Backpack)
 *   and per-recipe max craftable batches.
 * - C2S CraftWorkbenchPayload: requests crafting a locked recipe N times (or executing a preserving backpack upgrade).
 */
public final class WorkbenchPayloads {
    public record RecipeStatus(
            String recipeId,
            int maxCraftable,
            boolean hasBaseBackpack,
            int[] ingredientOwned
    ) {}

    public record SyncWorkbenchPayload(
            boolean openScreen,
            boolean hasEquippedBackpack,
            int coinBalance,
            List<RecipeStatus> statuses
    ) implements CustomPacketPayload {
        public static final Type<SyncWorkbenchPayload> TYPE = new Type<>(BackpackMod.id("sync_workbench"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncWorkbenchPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBoolean(p.openScreen);
                    buf.writeBoolean(p.hasEquippedBackpack);
                    buf.writeVarInt(p.coinBalance);
                    int n = Math.min(256, p.statuses.size());
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        RecipeStatus st = p.statuses.get(i);
                        buf.writeUtf(st.recipeId == null ? "" : st.recipeId, 48);
                        buf.writeVarInt(st.maxCraftable);
                        buf.writeBoolean(st.hasBaseBackpack);
                        int m = st.ingredientOwned == null ? 0 : Math.min(16, st.ingredientOwned.length);
                        buf.writeVarInt(m);
                        for (int k = 0; k < m; k++) {
                            buf.writeVarInt(st.ingredientOwned[k]);
                        }
                    }
                },
                buf -> {
                    boolean open = buf.readBoolean();
                    boolean hasBp = buf.readBoolean();
                    int coins = buf.readVarInt();
                    int n = Math.min(256, Math.max(0, buf.readVarInt()));
                    List<RecipeStatus> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        String id = buf.readUtf(48);
                        int max = buf.readVarInt();
                        boolean hasBase = buf.readBoolean();
                        int m = Math.min(16, Math.max(0, buf.readVarInt()));
                        int[] owned = new int[m];
                        for (int k = 0; k < m; k++) owned[k] = buf.readVarInt();
                        list.add(new RecipeStatus(id, max, hasBase, owned));
                    }
                    return new SyncWorkbenchPayload(open, hasBp, coins, list);
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CraftWorkbenchPayload(String recipeId, int times) implements CustomPacketPayload {
        public static final Type<CraftWorkbenchPayload> TYPE = new Type<>(BackpackMod.id("craft_workbench"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CraftWorkbenchPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeUtf(p.recipeId == null ? "" : p.recipeId, 48);
                    buf.writeVarInt(p.times);
                },
                buf -> new CraftWorkbenchPayload(buf.readUtf(48), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private WorkbenchPayloads() {}
}
