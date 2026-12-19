package com.backpackmod;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pixel DPS Combat Training Dummy manager:
 * - Spawns an indestructible training Armor Stand right beside the Spawn 1v1 Arena.
 * - Captures real weapon damage (Sharpness, Crits, Strength, Bows, Tridents, Mace, etc.) and continuously
 *   accumulates Total Combo Damage + Hit Count + Live DPS as you keep striking!
 * - Resets automatically after 4.5 seconds of idle time so every new weapon test starts cleanly.
 */
public final class PixelDpsDummyManager {
    public static final String DUMMY_TAG = "pixel_dps_dummy";
    private static final long RESET_IDLE_MS = 4_500L;

    private static final class DummySession {
        long firstHitMs;
        long lastHitMs;
        double totalDamage;
        double lastHit;
        int hits;
        String dimKey;
    }

    private static final Map<UUID, DummySession> SESSIONS = new ConcurrentHashMap<>();

    public static boolean isDpsDummy(Entity e) {
        return e instanceof ArmorStand && e.entityTags().contains(DUMMY_TAG);
    }

    public static ArmorStand spawnDpsDummy(ServerLevel sl, double x, double y, double z, float yaw) {
        ArmorStand stand = EntityTypes.ARMOR_STAND.create(sl, EntitySpawnReason.STRUCTURE);
        if (stand == null) return null;
        stand.snapTo(x, y, z, yaw, 0.0f);
        stand.setYHeadRot(yaw);
        stand.setYBodyRot(yaw);
        stand.setNoGravity(true);
        stand.addTag(DUMMY_TAG);
        // Keep invulnerable = false so Player.attack computes 100% authentic weapon/enchant/crit damage;
        // ArmorStandMixin.hurtServer guarantees the dummy can never die or break!
        stand.setInvulnerable(false);
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        stand.setCustomName(idleName());
        stand.setCustomNameVisible(true);
        sl.addFreshEntity(stand);
        return stand;
    }

    public static void onDummyHit(ArmorStand dummy, ServerLevel sl, DamageSource source, float rawAmount) {
        if (rawAmount <= 0.01f) return;
        ServerPlayer attacker = extractAttacker(source);
        if (attacker == null) return;

        long now = System.currentTimeMillis();
        DummySession s = SESSIONS.computeIfAbsent(dummy.getUUID(), k -> new DummySession());
        if (s.hits == 0 || (now - s.lastHitMs) > RESET_IDLE_MS) {
            s.firstHitMs = now;
            s.totalDamage = 0.0;
            s.hits = 0;
        }
        s.lastHitMs = now;
        s.lastHit = rawAmount;
        s.totalDamage += rawAmount;
        s.hits++;
        s.dimKey = sl.dimension().identifier().toString();

        double elapsedSec = Math.max(1.0, (now - s.firstHitMs) / 1000.0);
        double dps = s.totalDamage / elapsedSec;

        String hitStr = fmt(rawAmount);
        String totalStr = fmt(s.totalDamage);
        String dpsStr = fmt(dps);

        // Update glowing overhead 3D readout directly on the dummy
        dummy.setCustomName(Component.literal("⚔ " + hitStr)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("  |  ∑ " + totalStr).withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                .append(Component.literal("  |  " + dpsStr + " DPS").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
        dummy.setCustomNameVisible(true);

        // Live localized Action Bar summary to the player
        attacker.sendOverlayMessage(Component.translatable(
                "message.backpackmod.dps_dummy_readout",
                hitStr, totalStr, s.hits, dpsStr).withStyle(ChatFormatting.GOLD));

        // Crisp wooden wobble animation + hit chime + sparkle particles
        sl.broadcastEntityEvent(dummy, (byte) 32);
        sl.playSound(null, dummy.blockPosition(), SoundEvents.ARMOR_STAND_HIT, SoundSource.PLAYERS, 0.9f, 1.15f);
        sl.playSound(null, dummy.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f,
                Math.min(1.8f, 0.9f + (float) (rawAmount / 25.0)));
        sl.sendParticles(rawAmount >= 12.0f ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR,
                dummy.getX(), dummy.getY() + 1.35, dummy.getZ(),
                Math.min(12, Math.max(3, (int) (rawAmount / 2.0f))), 0.25, 0.35, 0.25, 0.08);
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty() || server.getTickCount() % 20 != 0) return;
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, DummySession>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, DummySession> entry = it.next();
            DummySession s = entry.getValue();
            if (now - s.lastHitMs >= RESET_IDLE_MS) {
                for (ServerLevel sl : server.getAllLevels()) {
                    if (sl.dimension().identifier().toString().equals(s.dimKey)) {
                        Entity e = sl.getEntity(entry.getKey());
                        if (e instanceof ArmorStand stand && isDpsDummy(stand)) {
                            stand.setCustomName(idleName());
                            stand.setCustomNameVisible(true);
                        }
                        break;
                    }
                }
                it.remove();
            }
        }
    }

    private static Component idleName() {
        return Component.literal("⚔ دمية اختبار الدمج (اضرب للتجربة)")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    private static ServerPlayer extractAttacker(DamageSource source) {
        if (source == null) return null;
        if (source.getDirectEntity() instanceof ServerPlayer sp) return sp;
        if (source.getEntity() instanceof ServerPlayer sp) return sp;
        if (source.getDirectEntity() instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) return sp;
        return null;
    }

    private static String fmt(double val) {
        return String.format(Locale.US, "%.1f", val);
    }

    private PixelDpsDummyManager() {}
}
