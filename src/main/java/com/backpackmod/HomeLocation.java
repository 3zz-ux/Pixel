package com.backpackmod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Persistent player home coordinates + dimension for the Pixel Return Stone & /pixel home. */
public record HomeLocation(String dimension, double x, double y, double z, float yaw, float pitch) {
    public static final Codec<HomeLocation> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(HomeLocation::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(HomeLocation::x),
            Codec.DOUBLE.fieldOf("y").forGetter(HomeLocation::y),
            Codec.DOUBLE.fieldOf("z").forGetter(HomeLocation::z),
            Codec.FLOAT.optionalFieldOf("yaw", 0.0f).forGetter(HomeLocation::yaw),
            Codec.FLOAT.optionalFieldOf("pitch", 0.0f).forGetter(HomeLocation::pitch)
    ).apply(i, HomeLocation::new));
}
