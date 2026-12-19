package com.backpackmod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared placement engine for instant structures (Pixel House, Storage, Portal, Store):
 * - Rotates coordinates & block states to match the player's look direction.
 * - Requires double-click confirmation within a configurable window to prevent accidental builds.
 * - Protects unbreakable blocks (bedrock) and block entities (chests, furnaces, shulkers, beacons).
 * - Snapshots overwritten blocks so /pixel undo can cleanly revert the last structure.
 */
public final class StructureBuilder {
    public record Bounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {}

    private record PendingConfirm(String structureId, BlockPos origin, Direction facing, long expiresAtMs) {}

    private record UndoEntry(
            String structureNameKey,
            ResourceKey<Level> dimension,
            Map<BlockPos, BlockState> previousStates,
            List<UUID> spawnedEntities,
            List<String> protectedBoxIds,
            ItemStack refundItem
    ) {}

    private static final Map<UUID, PendingConfirm> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, UndoEntry> LAST_UNDO = new ConcurrentHashMap<>();

    /**
     * All structures are authored with their front entrance on the -Z (NORTH) side, extending into +Z.
     * When a player looks in {@code playerFacing}, the front entrance should face them:
     * - Looking SOUTH (+Z) -> NONE (front is -Z, facing the player)
     * - Looking WEST  (-X) -> CLOCKWISE_90
     * - Looking NORTH (-Z) -> CLOCKWISE_180
     * - Looking EAST  (+X) -> COUNTERCLOCKWISE_90
     */
    public static Rotation rotationForPlayerFacing(Direction playerFacing) {
        return switch (playerFacing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Pure coordinate rotation matching Minecraft's BlockState#rotate(Rotation) around Y axis. */
    public static int[] rotateOffsetCoords(int dx, int dy, int dz, Rotation rotation) {
        return switch (rotation) {
            case NONE -> new int[] { dx, dy, dz };
            case CLOCKWISE_90 -> new int[] { -dz, dy, dx };
            case CLOCKWISE_180 -> new int[] { -dx, dy, -dz };
            case COUNTERCLOCKWISE_90 -> new int[] { dz, dy, -dx };
        };
    }

    public static float rotateYaw(float baseYaw, Rotation rotation) {
        float delta = switch (rotation) {
            case NONE -> 0f;
            case CLOCKWISE_90 -> 90f;
            case CLOCKWISE_180 -> 180f;
            case COUNTERCLOCKWISE_90 -> 270f;
        };
        float y = (baseYaw + delta) % 360f;
        return y < 0f ? y + 360f : y;
    }

    public static BlockPos transform(BlockPos origin, int dx, int dy, int dz, Rotation rotation) {
        int[] c = rotateOffsetCoords(dx, dy, dz, rotation);
        return origin.offset(c[0], c[1], c[2]);
    }

    public static InteractionResult placeStructure(
            UseOnContext ctx,
            String structureId,
            String structureNameKey,
            String builtMessageKey,
            Bounds bounds,
            boolean creativeOnly,
            boolean consumeInSurvival,
            SoundEvent[] sounds,
            Consumer<Placer> buildFn
    ) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        if (creativeOnly && player != null && !player.isCreative()) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.creative_only"));
            return InteractionResult.FAIL;
        }

        BlockPos origin = ctx.getClickedPos().above();
        Direction facing = player != null ? player.getDirection() : Direction.SOUTH;
        Rotation rotation = rotationForPlayerFacing(facing);

        // 0a. Check Admin Protected Structure overlap (non-Creative players can never overwrite Mob Traps/Spawn!)
        BlockPos protectedConflict = ProtectedStructureManager.findConflict(player, level, origin, bounds, rotation);
        if (protectedConflict != null) {
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.backpackmod.protected_structure_blocked"));
            }
            return InteractionResult.FAIL;
        }

        // 0b. Check Pixel Land Claim protection across entire structure footprint
        BlockPos claimConflict = ClaimManager.findClaimConflict(player, level, origin, bounds, rotation);
        if (claimConflict != null) {
            if (player != null) {
                ClaimManager.ClaimProfile owner = ClaimManager.getOwnerAt(level, claimConflict);
                player.sendSystemMessage(Component.translatable(
                        "message.backpackmod.claim_structure_blocked",
                        owner != null ? owner.landName : "Claimed Land",
                        owner != null ? owner.ownerName : "Player"
                ));
            }
            return InteractionResult.FAIL;
        }

        // 1. Check valuable/protected blocks before building (skipped for Creative-only Admin structures like Spawn
        //    so underground dungeon/mineshaft chests don't block leveling a Spawn city!)
        if (ModConfig.get().structureProtectValuableBlocks && !creativeOnly) {
            BlockPos blocked = findProtectedBlock(level, origin, bounds, rotation);
            if (blocked != null) {
                if (player != null) {
                    player.sendSystemMessage(Component.translatable(
                            "message.backpackmod.structure_blocked",
                            blocked.getX(), blocked.getY(), blocked.getZ()
                    ));
                }
                return InteractionResult.FAIL;
            }
        }

        // 2. Double-click confirmation (when enabled and a player is present)
        int confirmSec = ModConfig.get().structureConfirmSeconds;
        if (player != null && confirmSec > 0) {
            long now = System.currentTimeMillis();
            PendingConfirm prev = PENDING.get(player.getUUID());
            boolean confirmed = prev != null
                    && prev.structureId().equals(structureId)
                    && prev.origin().equals(origin)
                    && prev.facing() == facing
                    && now <= prev.expiresAtMs();
            if (!confirmed) {
                PENDING.put(player.getUUID(), new PendingConfirm(
                        structureId, origin.immutable(), facing, now + confirmSec * 1000L));
                player.sendOverlayMessage(Component.translatable(
                        "message.backpackmod.structure_confirm",
                        Component.translatable(structureNameKey),
                        Component.translatable("direction.backpackmod." + facing.getSerializedName()),
                        confirmSec
                ));
                return InteractionResult.SUCCESS;
            }
            PENDING.remove(player.getUUID());
        }

        // 3. Build with rotation & undo capture
        Map<BlockPos, BlockState> snapshot = new LinkedHashMap<>();
        List<UUID> spawnedEntities = new ArrayList<>();
        List<String> protectedBoxIds = new ArrayList<>();
        Placer placer = new Placer(level, origin, rotation, snapshot, spawnedEntities, protectedBoxIds);
        buildFn.accept(placer);

        for (SoundEvent sound : sounds) {
            level.playSound(null, origin, sound, SoundSource.BLOCKS, 1.0f, 1.0f);
        }

        if (player != null) {
            ItemStack refund = ItemStack.EMPTY;
            if (consumeInSurvival && !player.isCreative()) {
                refund = ctx.getItemInHand().copyWithCount(1);
                ctx.getItemInHand().shrink(1);
            }
            LAST_UNDO.put(player.getUUID(), new UndoEntry(
                    structureNameKey, level.dimension(), snapshot, spawnedEntities, protectedBoxIds, refund));
            player.sendSystemMessage(Component.translatable(builtMessageKey));
            player.sendSystemMessage(Component.translatable("message.backpackmod.structure_undo_hint"));
        }

        return InteractionResult.SUCCESS;
    }

    /** Records an external bulk block operation (such as Pixel Area Flattener) so Undo can revert it cleanly. */
    public static void recordExternalUndo(ServerPlayer player, String nameKey, ResourceKey<Level> dimension, Map<BlockPos, BlockState> previousStates) {
        if (player == null || previousStates == null || previousStates.isEmpty()) return;
        LAST_UNDO.put(player.getUUID(), new UndoEntry(nameKey, dimension, previousStates, List.of(), List.of(), ItemStack.EMPTY));
    }

    /** Reverts the last structure placed by {@code player} in their current dimension. */
    public static boolean undoLast(ServerPlayer player) {
        UndoEntry entry = LAST_UNDO.get(player.getUUID());
        if (entry == null) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.undo_empty"));
            return false;
        }
        ServerLevel level = player.level();
        if (!level.dimension().equals(entry.dimension())) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.undo_wrong_dimension"));
            return false;
        }

        for (String boxId : entry.protectedBoxIds()) {
            ProtectedStructureManager.unregisterBox(boxId);
        }

        for (UUID entityId : entry.spawnedEntities()) {
            var entity = level.getEntity(entityId);
            if (entity != null) {
                entity.discard();
            }
        }

        List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(entry.previousStates().entrySet());
        // Restore in reverse order so attached blocks (torches, lanterns, doors) revert cleanly
        for (int i = entries.size() - 1; i >= 0; i--) {
            Map.Entry<BlockPos, BlockState> e = entries.get(i);
            level.setBlockAndUpdate(e.getKey(), e.getValue());
        }

        if (!entry.refundItem().isEmpty() && !player.isCreative()) {
            ItemStack copy = entry.refundItem().copy();
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }

        LAST_UNDO.remove(player.getUUID());
        player.sendSystemMessage(Component.translatable(
                "message.backpackmod.undo_success",
                Component.translatable(entry.structureNameKey())
        ));
        return true;
    }

    public static void clearPlayerState(UUID uuid) {
        PENDING.remove(uuid);
        LAST_UNDO.remove(uuid);
    }

    private static BlockPos findProtectedBlock(Level level, BlockPos origin, Bounds b, Rotation rotation) {
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int y = b.minY(); y <= b.maxY(); y++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    BlockPos pos = transform(origin, x, y, z, rotation);
                    BlockState existing = level.getBlockState(pos);
                    if (existing.isAir()) continue;
                    if (existing.getDestroySpeed(level, pos) < 0 || existing.hasBlockEntity()) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    public static final class Placer {
        private final Level level;
        private final BlockPos origin;
        private final Rotation rotation;
        private final int offX;
        private final int offY;
        private final int offZ;
        private final Map<BlockPos, BlockState> snapshot;
        private final List<UUID> spawnedEntities;
        private final List<String> protectedBoxIds;

        private Placer(Level level, BlockPos origin, Rotation rotation,
                       Map<BlockPos, BlockState> snapshot, List<UUID> spawnedEntities,
                       List<String> protectedBoxIds) {
            this(level, origin, rotation, 0, 0, 0, snapshot, spawnedEntities, protectedBoxIds);
        }

        private Placer(Level level, BlockPos origin, Rotation rotation,
                       int offX, int offY, int offZ,
                       Map<BlockPos, BlockState> snapshot, List<UUID> spawnedEntities,
                       List<String> protectedBoxIds) {
            this.level = level;
            this.origin = origin;
            this.rotation = rotation;
            this.offX = offX;
            this.offY = offY;
            this.offZ = offZ;
            this.snapshot = snapshot;
            this.spawnedEntities = spawnedEntities;
            this.protectedBoxIds = protectedBoxIds;
        }

        public Placer offset(int dx, int dy, int dz) {
            return new Placer(level, origin, rotation,
                    offX + dx, offY + dy, offZ + dz,
                    snapshot, spawnedEntities, protectedBoxIds);
        }

        public Level level() {
            return level;
        }

        public BlockPos origin() {
            return origin;
        }

        public Rotation rotation() {
            return rotation;
        }

        public BlockPos worldPos(int dx, int dy, int dz) {
            return transform(origin, offX + dx, offY + dy, offZ + dz, rotation).immutable();
        }

        public float rotateYaw(float baseYaw) {
            return StructureBuilder.rotateYaw(baseYaw, rotation);
        }

        public void trackSpawnedEntity(UUID entityUuid) {
            if (entityUuid != null) spawnedEntities.add(entityUuid);
        }

        public String registerProtectedBounds(Bounds bounds, String label) {
            return registerProtectedBounds(bounds, label, false, true);
        }

        public String registerProtectedBounds(Bounds bounds, String label, boolean safeZone, boolean allowMobSpawns) {
            Bounds shifted = new Bounds(
                    bounds.minX() + offX, bounds.maxX() + offX,
                    bounds.minY() + offY, bounds.maxY() + offY,
                    bounds.minZ() + offZ, bounds.maxZ() + offZ
            );
            String id = ProtectedStructureManager.registerFromBounds(
                    level, origin, shifted, rotation, label, safeZone, allowMobSpawns);
            if (id != null) protectedBoxIds.add(id);
            return id;
        }

        public void clearIfNotAir(int dx, int dy, int dz) {
            BlockPos worldPos = transform(origin, offX + dx, offY + dy, offZ + dz, rotation).immutable();
            BlockState current = level.getBlockState(worldPos);
            if (current.isAir()) return;
            snapshot.putIfAbsent(worldPos, current);
            level.setBlock(worldPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }

        public void set(int dx, int dy, int dz, BlockState state) {
            BlockPos worldPos = transform(origin, offX + dx, offY + dy, offZ + dz, rotation).immutable();
            snapshot.putIfAbsent(worldPos, level.getBlockState(worldPos));
            BlockState rotated = rotation == Rotation.NONE ? state : state.rotate(rotation);
            level.setBlockAndUpdate(worldPos, rotated);
        }
    }

    private StructureBuilder() {}
}
