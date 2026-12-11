package com.backpackmod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Custom data component holding the toggleable Magnet and Auto-Feed settings of a backpack. */
public record BackpackUpgrades(boolean magnet, boolean autoFeed) {
    public static final BackpackUpgrades DEFAULT = new BackpackUpgrades(true, true);
    public static final BackpackUpgrades NONE = new BackpackUpgrades(false, false);

    public static final Codec<BackpackUpgrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("magnet", true).forGetter(BackpackUpgrades::magnet),
            Codec.BOOL.optionalFieldOf("auto_feed", true).forGetter(BackpackUpgrades::autoFeed)
    ).apply(i, BackpackUpgrades::new));

    public static final StreamCodec<ByteBuf, BackpackUpgrades> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BackpackUpgrades::magnet,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoFeed,
            BackpackUpgrades::new);

    public BackpackUpgrades withMagnet() { return new BackpackUpgrades(true, autoFeed); }
    public BackpackUpgrades withAutoFeed() { return new BackpackUpgrades(magnet, true); }
    public BackpackUpgrades withMagnet(boolean enabled) { return new BackpackUpgrades(enabled, autoFeed); }
    public BackpackUpgrades withAutoFeed(boolean enabled) { return new BackpackUpgrades(magnet, enabled); }
    public BackpackUpgrades toggleMagnet() { return new BackpackUpgrades(!magnet, autoFeed); }
    public BackpackUpgrades toggleAutoFeed() { return new BackpackUpgrades(magnet, !autoFeed); }
}
