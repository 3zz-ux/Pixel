package com.backpackmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-persisted Personal Container & Door Padlock system:
 * - Lets players personally lock chests, double chests, barrels, shulker boxes, furnaces, hoppers,
 *   and doors EVEN inside a shared Clan or Friend Land Claim!
 * - Blocks unauthorized opening, breaking, hopper-draining, and explosions.
 * - Supports trusting specific friends per lock or unlocking to refund the Padlock item.
 */
public final class PadlockManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class LockEntry {
        public String ownerUuid;
        public String ownerName;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public Map<String, String> trusted = new LinkedHashMap<>(); // uuid -> name

        public boolean canAccess(String playerUuid) {
            return ownerUuid != null && (ownerUuid.equals(playerUuid) || (trusted != null && trusted.containsKey(playerUuid)));
        }

        public String posKey() { return dimension + "|" + x + "|" + y + "|" + z; }
    }

    private static final class Persisted {
        public Map<String, LockEntry> locks = new LinkedHashMap<>();
    }

    private static final Map<String, LockEntry> LOCKS = new ConcurrentHashMap<>();
    private static Path saveFile;

    public static synchronized void loadForServer(MinecraftServer server) {
        saveFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("pixel_padlocks.json");
        LOCKS.clear();
        if (saveFile != null && Files.exists(saveFile)) {
            try {
                Persisted p = GSON.fromJson(Files.readString(saveFile), Persisted.class);
                if (p != null && p.locks != null) {
                    for (Map.Entry<String, LockEntry> e : p.locks.entrySet()) {
                        LockEntry le = e.getValue();
                        if (le == null || le.ownerUuid == null) continue;
                        if (le.trusted == null) le.trusted = new LinkedHashMap<>();
                        LOCKS.put(e.getKey(), le);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static synchronized void save() {
        if (saveFile == null) return;
        try {
            Files.createDirectories(saveFile.getParent());
            Persisted p = new Persisted();
            p.locks = new LinkedHashMap<>(LOCKS);
            Files.writeString(saveFile, GSON.toJson(p));
        } catch (IOException ignored) {
        }
    }

    public static boolean isLockableBlock(BlockState state) {
        if (state == null) return false;
        Block b = state.getBlock();
        return b instanceof ChestBlock
                || b instanceof BarrelBlock
                || b instanceof ShulkerBoxBlock
                || b instanceof AbstractFurnaceBlock
                || b instanceof HopperBlock
                || b instanceof DoorBlock
                || b instanceof TrapDoorBlock
                || b instanceof FenceGateBlock;
    }

    /** Returns the LockEntry for pos OR its connected double-chest / double-door half. */
    public static LockEntry getLock(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        LockEntry direct = LOCKS.get(posKey(level, pos));
        if (direct != null) return direct;
        BlockPos other = getConnectedHalf(level, pos);
        if (other != null) return LOCKS.get(posKey(level, other));
        return null;
    }

    public static boolean isLocked(Level level, BlockPos pos) {
        return getLock(level, pos) != null;
    }

    public static boolean canOpen(Player player, Level level, BlockPos pos) {
        LockEntry lock = getLock(level, pos);
        if (lock == null) return true;
        if (player == null) return false;
        if (player instanceof ServerPlayer sp && PixelCommands.isCreativeOrAdmin(sp)) return true;
        if (lock.canAccess(player.getStringUUID())) return true;
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_denied", lock.ownerName)
                    .withStyle(ChatFormatting.RED));
            sp.level().playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 1.3f);
        }
        return false;
    }

    public static boolean canBreak(Player player, Level level, BlockPos pos) {
        LockEntry lock = getLock(level, pos);
        if (lock == null) return true;
        if (player == null) return false;
        if (player instanceof ServerPlayer sp && PixelCommands.isCreativeOrAdmin(sp)) return true;
        if (lock.ownerUuid.equals(player.getStringUUID())) return true;
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_denied", lock.ownerName)
                    .withStyle(ChatFormatting.RED));
        }
        return false;
    }

    public static void onBlockBroken(Level level, BlockPos pos, ServerPlayer breaker) {
        LockEntry direct = LOCKS.remove(posKey(level, pos));
        if (direct != null) {
            save();
            if (breaker != null && !breaker.isCreative()) {
                ItemStack refund = new ItemStack(ModRegistry.PIXEL_PADLOCK);
                if (!breaker.getInventory().add(refund)) breaker.drop(refund, false);
            }
        }
    }

    /** Right-clicking a lockable block with a Pixel Padlock: locks it, or if owned & already locked, unlocks & refunds! */
    public static InteractionResult onPadlockUse(ServerPlayer sp, BlockPos pos, ItemStack held) {
        Level level = sp.level();
        BlockState state = level.getBlockState(pos);
        if (!isLockableBlock(state)) {
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_invalid_block")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }
        if (!ClaimManager.canModify(sp, level, pos)) {
            return InteractionResult.FAIL;
        }

        LockEntry existing = getLock(level, pos);
        if (existing != null) {
            if (existing.ownerUuid.equals(sp.getStringUUID()) || PixelCommands.isCreativeOrAdmin(sp)) {
                LOCKS.remove(existing.posKey());
                save();
                if (!sp.isCreative()) {
                    ItemStack refund = new ItemStack(ModRegistry.PIXEL_PADLOCK);
                    if (!sp.getInventory().add(refund)) sp.drop(refund, false);
                }
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, 1.25f);
                sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_unlocked")
                        .withStyle(ChatFormatting.AQUA));
                return InteractionResult.SUCCESS;
            } else {
                sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_denied", existing.ownerName)
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
        }

        // Canonical position (lower door half if door)
        BlockPos canon = canonicalPos(level, pos, state);
        LockEntry entry = new LockEntry();
        entry.ownerUuid = sp.getStringUUID();
        entry.ownerName = sp.getName().getString();
        entry.dimension = level.dimension().identifier().toString();
        entry.x = canon.getX();
        entry.y = canon.getY();
        entry.z = canon.getZ();
        LOCKS.put(entry.posKey(), entry);
        save();

        if (!sp.isCreative()) {
            held.shrink(1);
        }
        level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.2f);
        sp.sendOverlayMessage(Component.translatable("message.backpackmod.padlock_locked")
                .withStyle(ChatFormatting.GREEN));
        return InteractionResult.SUCCESS;
    }

    /** Trusts or untrusts a target player on all locks owned by the caller (or the nearest targeted lock). */
    public static boolean toggleTrustOnLocks(ServerPlayer owner, String targetUuid, String targetName) {
        int count = 0;
        boolean added = false;
        for (LockEntry le : LOCKS.values()) {
            if (!owner.getStringUUID().equals(le.ownerUuid)) continue;
            if (le.trusted.containsKey(targetUuid)) {
                le.trusted.remove(targetUuid);
            } else {
                le.trusted.put(targetUuid, targetName);
                added = true;
            }
            count++;
        }
        if (count > 0) save();
        return added;
    }

    public static int countLocksForOwner(String ownerUuid) {
        int n = 0;
        for (LockEntry le : LOCKS.values()) {
            if (ownerUuid.equals(le.ownerUuid)) n++;
        }
        return n;
    }

    public static List<String> getTrustedNames(String ownerUuid) {
        Map<String, String> merged = new LinkedHashMap<>();
        for (LockEntry le : LOCKS.values()) {
            if (ownerUuid.equals(le.ownerUuid) && le.trusted != null) {
                merged.putAll(le.trusted);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private static BlockPos canonicalPos(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof DoorBlock && state.hasProperty(DoorBlock.HALF)
                && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }

    private static BlockPos getConnectedHalf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)) {
            ChestType type = state.getValue(ChestBlock.TYPE);
            if (type != ChestType.SINGLE) {
                Direction connected = ChestBlock.getConnectedDirection(state);
                return pos.relative(connected);
            }
        }
        if (state.getBlock() instanceof DoorBlock && state.hasProperty(DoorBlock.HALF)) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
        }
        return null;
    }

    private static String posKey(Level level, BlockPos pos) {
        return level.dimension().identifier().toString() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private PadlockManager() {}
}
