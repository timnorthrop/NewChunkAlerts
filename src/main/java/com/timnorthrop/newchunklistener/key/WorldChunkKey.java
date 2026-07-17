package com.timnorthrop.newchunklistener.key;

import java.util.UUID;

public record WorldChunkKey(UUID worldId, long packedCoords) {
    public WorldChunkKey(UUID worldId, int chunkX, int chunkZ) {
        this(worldId, pack(chunkX, chunkZ));
    }

    public static long pack(int x, int z) {
        return ((long) x & 0xFFFFFFFFL) | (((long) z & 0xFFFFFFFFL) << 32);
    }

    public int chunkX() {
        return (int) packedCoords;
    }

    public int chunkZ() {
        return (int) (packedCoords >>> 32);
    }
}
