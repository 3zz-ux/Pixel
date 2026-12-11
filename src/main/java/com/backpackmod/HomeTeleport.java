package com.backpackmod;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** Manages saving and teleporting to a player's personal Pixel Home across dimensions with cooldowns. */
public final class HomeTeleport {
    private static final Map<UUID, Long> LAST_TELEPORT_MS = new ConcurrentHashMap<>();

    public static void setHome(ServerPlayer player) {
        String dim = player.level().dimension().identifier().toString();
        HomeLocation loc = new HomeLocation(dim, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        player.setAttached(ModRegistry.HOME_LOCATION, loc);

        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.7, 0.5, 0.1);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.85f, 1.15f);

        player.sendSystemMessage(Component.translatable(
                "message.backpackmod.home_set",
                Math.round(loc.x()), Math.round(loc.y()), Math.round(loc.z())
        ));
    }

    public static boolean teleportHome(ServerPlayer player) {
        HomeLocation loc = player.getAttached(ModRegistry.HOME_LOCATION);
        if (loc == null) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.home_not_set"));
            return false;
        }

        int cooldownSec = ModConfig.get().homeTeleportCooldownSeconds;
        long now = System.currentTimeMillis();
        if (!player.isCreative() && cooldownSec > 0) {
            long last = LAST_TELEPORT_MS.getOrDefault(player.getUUID(), 0L);
            long remainingMs = (last + cooldownSec * 1000L) - now;
            if (remainingMs > 0) {
                long sec = (remainingMs + 999) / 1000;
                player.sendOverlayMessage(Component.translatable("message.backpackmod.home_cooldown", sec));
                return false;
            }
        }

        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(loc.dimension()));
        ServerLevel targetLevel = player.level().getServer().getLevel(targetKey);
        if (targetLevel == null) {
            player.sendSystemMessage(Component.translatable("message.backpackmod.home_missing_dim"));
            return false;
        }
        if (!player.isCreative() && cooldownSec > 0) {
            LAST_TELEPORT_MS.put(player.getUUID(), now);
        }

        ServerLevel originLevel = player.level();
        originLevel.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 32, 0.4, 0.8, 0.4, 0.2);
        originLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.0f);

        player.teleportTo(targetLevel, loc.x(), loc.y(), loc.z(), Set.of(), loc.yaw(), loc.pitch(), true);
        player.fallDistance = 0.0f;

        targetLevel.sendParticles(ParticleTypes.PORTAL, loc.x(), loc.y() + 1.0, loc.z(), 36, 0.4, 0.8, 0.4, 0.2);
        targetLevel.playSound(null, loc.x(), loc.y(), loc.z(),
                SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.15f);
        player.sendOverlayMessage(Component.translatable("message.backpackmod.home_teleported"));
        return true;
    }

    public static void clearCooldown(UUID uuid) {
        LAST_TELEPORT_MS.remove(uuid);
    }

    private HomeTeleport() {}
}
