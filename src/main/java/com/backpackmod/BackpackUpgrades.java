package com.backpackmod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Custom data component holding the toggleable Magnet, Auto-Feed, Auto-Refill, and Auto-Compact settings. */
public record BackpackUpgrades(boolean magnet, boolean autoFeed, boolean autoRefill, boolean autoCompact) {
    public static final BackpackUpgrades DEFAULT = new BackpackUpgrades(true, true, true, false);
    public static final BackpackUpgrades NONE = new BackpackUpgrades(false, false, false, false);

    public static final Codec<BackpackUpgrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("magnet", true).forGetter(BackpackUpgrades::magnet),
            Codec.BOOL.optionalFieldOf("auto_feed", true).forGetter(BackpackUpgrades::autoFeed),
            Codec.BOOL.optionalFieldOf("auto_refill", true).forGetter(BackpackUpgrades::autoRefill),
            Codec.BOOL.optionalFieldOf("auto_compact", false).forGetter(BackpackUpgrades::autoCompact)
    ).apply(i, BackpackUpgrades::new));

    public static final StreamCodec<ByteBuf, BackpackUpgrades> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BackpackUpgrades::magnet,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoFeed,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoRefill,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoCompact,
            BackpackUpgrades::new);

    public BackpackUpgrades withMagnet() { return new BackpackUpgrades(true, autoFeed, autoRefill, autoCompact); }
    public BackpackUpgrades withAutoFeed() { return new BackpackUpgrades(magnet, true, autoRefill, autoCompact); }
    public BackpackUpgrades withMagnet(boolean enabled) { return new BackpackUpgrades(enabled, autoFeed, autoRefill, autoCompact); }
    public BackpackUpgrades withAutoFeed(boolean enabled) { return new BackpackUpgrades(magnet, enabled, autoRefill, autoCompact); }
    public BackpackUpgrades withAutoRefill(boolean enabled) { return new BackpackUpgrades(magnet, autoFeed, enabled, autoCompact); }
    public BackpackUpgrades withAutoCompact(boolean enabled) { return new BackpackUpgrades(magnet, autoFeed, autoRefill, enabled); }
    public BackpackUpgrades toggleMagnet() { return new BackpackUpgrades(!magnet, autoFeed, autoRefill, autoCompact); }
    public BackpackUpgrades toggleAutoFeed() { return new BackpackUpgrades(magnet, !autoFeed, autoRefill, autoCompact); }
    public BackpackUpgrades toggleAutoRefill() { return new BackpackUpgrades(magnet, autoFeed, !autoRefill, autoCompact); }
    public BackpackUpgrades toggleAutoCompact() { return new BackpackUpgrades(magnet, autoFeed, autoRefill, !autoCompact); }
}
