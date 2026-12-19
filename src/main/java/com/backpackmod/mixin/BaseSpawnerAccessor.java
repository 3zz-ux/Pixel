package com.backpackmod.mixin;

import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BaseSpawner.class)
public interface BaseSpawnerAccessor {
    @Accessor("requiredPlayerRange")
    void backpackmod$setRequiredPlayerRange(int range);

    @Accessor("minSpawnDelay")
    void backpackmod$setMinSpawnDelay(int delay);

    @Accessor("maxSpawnDelay")
    void backpackmod$setMaxSpawnDelay(int delay);

    @Accessor("spawnCount")
    void backpackmod$setSpawnCount(int count);

    @Accessor("maxNearbyEntities")
    void backpackmod$setMaxNearbyEntities(int max);
}
