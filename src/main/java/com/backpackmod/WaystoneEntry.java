package com.backpackmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A saved teleportation Waystone (either a placed Pixel Waystone block or a personal Warp Stone bookmark).
 */
public record WaystoneEntry(
        String id,
        String name,
        String dimension,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        String ownerUuid,
        String ownerName,
        boolean global,
        boolean blockBound
) {
    public static final StreamCodec<RegistryFriendlyByteBuf, WaystoneEntry> STREAM_CODEC = StreamCodec.of(
            (buf, e) -> {
                buf.writeUtf(e.id == null ? "" : e.id, 64);
                buf.writeUtf(e.name == null ? "" : e.name, 64);
                buf.writeUtf(e.dimension == null ? "minecraft:overworld" : e.dimension, 128);
                buf.writeDouble(e.x);
                buf.writeDouble(e.y);
                buf.writeDouble(e.z);
                buf.writeFloat(e.yaw);
                buf.writeFloat(e.pitch);
                buf.writeUtf(e.ownerUuid == null ? "" : e.ownerUuid, 64);
                buf.writeUtf(e.ownerName == null ? "" : e.ownerName, 64);
                buf.writeBoolean(e.global);
                buf.writeBoolean(e.blockBound);
            },
            buf -> new WaystoneEntry(
                    buf.readUtf(64),
                    buf.readUtf(64),
                    buf.readUtf(128),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readUtf(64),
                    buf.readUtf(64),
                    buf.readBoolean(),
                    buf.readBoolean()
            )
    );

    public WaystoneEntry withName(String newName) {
        return new WaystoneEntry(id, newName, dimension, x, y, z, yaw, pitch, ownerUuid, ownerName, global, blockBound);
    }

    public WaystoneEntry withGlobal(boolean newGlobal) {
        return new WaystoneEntry(id, name, dimension, x, y, z, yaw, pitch, ownerUuid, ownerName, newGlobal, blockBound);
    }

    public boolean isVisibleTo(String viewerUuid, boolean isAdmin) {
        return isAdmin || global || (ownerUuid != null && ownerUuid.equals(viewerUuid));
    }

    public boolean canManage(String viewerUuid, boolean isAdmin) {
        return isAdmin || (ownerUuid != null && ownerUuid.equals(viewerUuid));
    }
}
