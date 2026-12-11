package com.backpackmod;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Sit Anywhere on Stairs & Bottom Slabs:
 * Right-click any upright Stair or bottom Slab with an empty main hand to sit down comfortably.
 * Uses a zero-hitbox invisible Interaction seat entity that auto-cleans up on dismount, block break, or disconnect.
 */
public final class SitHandler {
    public static final String SEAT_TAG = "pixel_seat";

    private record SeatRecord(UUID seatUuid, ResourceKey<Level> dimension, BlockPos blockPos) {}
    private static final Map<UUID, SeatRecord> ACTIVE_SEATS = new ConcurrentHashMap<>();

    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isShiftKeyDown() || player.isPassenger() || player.isSpectator()) return InteractionResult.PASS;
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;

        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!isSittable(state)) return InteractionResult.PASS;
        if (!level.getBlockState(pos.above()).isAir()) return InteractionResult.PASS;
        if (hit.getDirection() == Direction.DOWN) return InteractionResult.PASS;
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 16.0) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.PASS;

        // Avoid sitting on a block someone else is already sitting on
        for (SeatRecord rec : ACTIVE_SEATS.values()) {
            if (rec.dimension().equals(sl.dimension()) && rec.blockPos().equals(pos)) {
                return InteractionResult.PASS;
            }
        }

        Interaction seat = EntityTypes.INTERACTION.create(sl, EntitySpawnReason.EVENT);
        if (seat == null) return InteractionResult.PASS;

        float seatYaw = computeSeatYaw(state, sp.getYRot());
        seat.setWidth(0.0f);
        seat.setHeight(0.0f);
        seat.setInvulnerable(true);
        seat.setNoGravity(true);
        seat.setSilent(true);
        seat.addTag(SEAT_TAG);
        seat.snapTo(pos.getX() + 0.5, pos.getY() + 0.54, pos.getZ() + 0.5, seatYaw, 0.0f);
        sl.addFreshEntity(seat);

        ACTIVE_SEATS.put(sp.getUUID(), new SeatRecord(seat.getUUID(), sl.dimension(), pos.immutable()));
        sp.setYRot(seatYaw);
        sp.startRiding(seat, true, false);
        return InteractionResult.SUCCESS;
    }

    /** Pure check for valid stair/slab seat blocks (unit-testable). */
    public static boolean isSittable(BlockState state) {
        if (state == null) return false;
        if (state.getBlock() instanceof StairBlock) {
            return state.getValue(StairBlock.HALF) == Half.BOTTOM;
        }
        if (state.getBlock() instanceof SlabBlock) {
            return state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
        }
        return false;
    }

    private static float computeSeatYaw(BlockState state, float fallbackYaw) {
        if (state.getBlock() instanceof StairBlock) {
            // Stairs face toward their back; player should sit facing AWAY from the backrest
            Direction openSide = state.getValue(StairBlock.FACING).getOpposite();
            return openSide.toYRot();
        }
        return fallbackYaw;
    }

    /** Cleans up seats immediately when players stand up, disconnect, or the seat block is broken. */
    public static void tick(MinecraftServer server) {
        if (ACTIVE_SEATS.isEmpty()) return;
        Iterator<Map.Entry<UUID, SeatRecord>> it = ACTIVE_SEATS.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            UUID playerUuid = entry.getKey();
            SeatRecord rec = entry.getValue();
            ServerLevel sl = server.getLevel(rec.dimension());
            Entity seat = sl != null ? sl.getEntity(rec.seatUuid()) : null;
            ServerPlayer player = server.getPlayerList().getPlayer(playerUuid);

            boolean stillSitting = seat != null && !seat.isRemoved()
                    && player != null && player.getVehicle() == seat
                    && sl != null && isSittable(sl.getBlockState(rec.blockPos()));

            if (!stillSitting) {
                if (player != null && player.getVehicle() == seat) {
                    player.stopRiding();
                }
                if (seat != null && !seat.isRemoved()) {
                    seat.discard();
                }
                it.remove();
            }
        }
    }

    public static void cleanupPlayer(ServerPlayer player) {
        SeatRecord rec = ACTIVE_SEATS.remove(player.getUUID());
        if (rec == null) return;
        ServerLevel sl = player.level().getServer().getLevel(rec.dimension());
        if (sl != null) {
            Entity seat = sl.getEntity(rec.seatUuid());
            if (seat != null && !seat.isRemoved()) seat.discard();
        }
    }

    public static void cleanupAll(MinecraftServer server) {
        for (SeatRecord rec : ACTIVE_SEATS.values()) {
            ServerLevel sl = server.getLevel(rec.dimension());
            if (sl != null) {
                Entity seat = sl.getEntity(rec.seatUuid());
                if (seat != null && !seat.isRemoved()) seat.discard();
            }
        }
        ACTIVE_SEATS.clear();
    }

    private SitHandler() {}
}
