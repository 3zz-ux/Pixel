package com.backpackmod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Custom data component holding toggleable Backpack upgrades (Magnet, Auto-Feed, Auto-Refill, Auto-Compact)
 * plus the Magnet Ignore Filter blacklist (up to 9 item registry IDs ignored by Magnet pickup).
 */
public record BackpackUpgrades(
        boolean magnet,
        boolean autoFeed,
        boolean autoRefill,
        boolean autoCompact,
        List<String> magnetFilter
) {
    public static final int MAX_FILTER_ITEMS = 9;
    public static final BackpackUpgrades DEFAULT = new BackpackUpgrades(true, true, true, false, List.of());
    public static final BackpackUpgrades NONE = new BackpackUpgrades(false, false, false, false, List.of());

    public BackpackUpgrades {
        magnetFilter = magnetFilter == null ? List.of() : List.copyOf(magnetFilter);
    }

    public BackpackUpgrades(boolean magnet, boolean autoFeed, boolean autoRefill, boolean autoCompact) {
        this(magnet, autoFeed, autoRefill, autoCompact, List.of());
    }

    public static final Codec<BackpackUpgrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("magnet", true).forGetter(BackpackUpgrades::magnet),
            Codec.BOOL.optionalFieldOf("auto_feed", true).forGetter(BackpackUpgrades::autoFeed),
            Codec.BOOL.optionalFieldOf("auto_refill", true).forGetter(BackpackUpgrades::autoRefill),
            Codec.BOOL.optionalFieldOf("auto_compact", false).forGetter(BackpackUpgrades::autoCompact),
            Codec.STRING.listOf().optionalFieldOf("magnet_filter", List.of()).forGetter(BackpackUpgrades::magnetFilter)
    ).apply(i, BackpackUpgrades::new));

    public static final StreamCodec<ByteBuf, BackpackUpgrades> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BackpackUpgrades::magnet,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoFeed,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoRefill,
            ByteBufCodecs.BOOL, BackpackUpgrades::autoCompact,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), BackpackUpgrades::magnetFilter,
            BackpackUpgrades::new);

    public boolean isIgnoredByMagnet(String itemId) {
        return itemId != null && magnetFilter.contains(itemId);
    }

    public BackpackUpgrades addIgnoredItem(String itemId) {
        if (itemId == null || itemId.isBlank() || magnetFilter.contains(itemId) || magnetFilter.size() >= MAX_FILTER_ITEMS) {
            return this;
        }
        List<String> next = new ArrayList<>(magnetFilter);
        next.add(itemId);
        return new BackpackUpgrades(magnet, autoFeed, autoRefill, autoCompact, next);
    }

    public BackpackUpgrades removeIgnoredItem(String itemId) {
        if (itemId == null || !magnetFilter.contains(itemId)) return this;
        List<String> next = new ArrayList<>(magnetFilter);
        next.remove(itemId);
        return new BackpackUpgrades(magnet, autoFeed, autoRefill, autoCompact, next);
    }

    public BackpackUpgrades clearMagnetFilter() {
        if (magnetFilter.isEmpty()) return this;
        return new BackpackUpgrades(magnet, autoFeed, autoRefill, autoCompact, List.of());
    }

    public BackpackUpgrades withMagnet() { return new BackpackUpgrades(true, autoFeed, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades withAutoFeed() { return new BackpackUpgrades(magnet, true, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades withMagnet(boolean enabled) { return new BackpackUpgrades(enabled, autoFeed, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades withAutoFeed(boolean enabled) { return new BackpackUpgrades(magnet, enabled, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades withAutoRefill(boolean enabled) { return new BackpackUpgrades(magnet, autoFeed, enabled, autoCompact, magnetFilter); }
    public BackpackUpgrades withAutoCompact(boolean enabled) { return new BackpackUpgrades(magnet, autoFeed, autoRefill, enabled, magnetFilter); }
    public BackpackUpgrades toggleMagnet() { return new BackpackUpgrades(!magnet, autoFeed, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades toggleAutoFeed() { return new BackpackUpgrades(magnet, !autoFeed, autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades toggleAutoRefill() { return new BackpackUpgrades(magnet, autoFeed, !autoRefill, autoCompact, magnetFilter); }
    public BackpackUpgrades toggleAutoCompact() { return new BackpackUpgrades(magnet, autoFeed, autoRefill, !autoCompact, magnetFilter); }
}
