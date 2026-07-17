package com.timnorthrop.newchunklistener.listener;

import com.timnorthrop.newchunklistener.NewChunkAlertsPlugin;
import com.timnorthrop.newchunklistener.key.WorldChunkKey;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class NewChunkListener implements Listener {
    private final NewChunkAlertsPlugin ncaPlugin;
    private final long chunkQueueEntryExpirationTimeMs;
    private final long chunkQueueCleanupCooldownMs;
    private final int maxQueuedChunks;
    private final long notificationCooldownMs;

    private final Map<UUID, Long> lastNotificationTime = new HashMap<>();

    private final Map<WorldChunkKey, Long> chunksMap = new HashMap<>();
    private final ArrayDeque<WorldChunkKey> chunksQueue = new ArrayDeque<>();
    private long nextCleanupTime;

    public NewChunkListener(NewChunkAlertsPlugin plugin, long chunkQueueCleanupCooldownMs,
                            long chunkQueueEntryExpirationTimeMs, int maxQueuedChunks, long notificationCooldownMs) {
        this.ncaPlugin = plugin;
        this.chunkQueueCleanupCooldownMs = chunkQueueCleanupCooldownMs;
        this.chunkQueueEntryExpirationTimeMs = chunkQueueEntryExpirationTimeMs;
        this.maxQueuedChunks = maxQueuedChunks;
        this.notificationCooldownMs = notificationCooldownMs;

        nextCleanupTime = System.currentTimeMillis() + chunkQueueCleanupCooldownMs;
    }

    @EventHandler
    public void onPlayerChunkLoad(PlayerChunkLoadEvent event) {
        final Chunk c = event.getChunk();
        final WorldChunkKey ck = new WorldChunkKey(c.getWorld().getUID(), c.getX(), c.getZ());

        final long timestamp = chunksMap.getOrDefault(ck, 0L);
        if (timestamp != 0) {
            final Player p = event.getPlayer();
            if (!ncaPlugin.notificationsEnabled(p.getUniqueId())) {
                return;
            }
            final long now = System.currentTimeMillis();

            if (lastNotificationTime.getOrDefault(p.getUniqueId(), 0L) < now - notificationCooldownMs) {
                chunksMap.remove(ck);
                Location l = p.getLocation();
                int cx = c.getX() * 16 + 8;
                int cz = c.getZ() * 16 + 8;
                int dx = l.getBlockX() - cx;
                int dz = l.getBlockZ() - cz;
                int roundedDistance = (int) Math.round(Math.sqrt(dx*dx + dz*dz));
                p.sendRichMessage("<gray>You're exploring where no one's been before! The chunk centered at " +
                        cx + ", " + cz + " (" + roundedDistance + " blocks away) is newly generated.");
                p.sendRichMessage("<gray>If you're still exploring new territory in " +
                        ((int) Math.round(notificationCooldownMs / 1000.0)) + "s, I'll let you know...");
                lastNotificationTime.put(p.getUniqueId(), now);
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (event.isNewChunk()) {
            final Chunk c = event.getChunk();
            final WorldChunkKey ck = new WorldChunkKey(c.getWorld().getUID(), c.getX(), c.getZ());

            chunksQueue.addLast(ck);

            final long now = System.currentTimeMillis();
            chunksMap.put(ck, now);

            if (now > nextCleanupTime) {
                cleanup();
                nextCleanupTime = now + chunkQueueCleanupCooldownMs;
            }

            while (chunksQueue.size() > maxQueuedChunks) {
                WorldChunkKey old = chunksQueue.removeFirst();
                chunksMap.remove(old);
            }
        }
    }

    private void cleanup() {
        while (!chunksQueue.isEmpty()) {
            long cutoff = System.currentTimeMillis() - chunkQueueEntryExpirationTimeMs;
            WorldChunkKey key = chunksQueue.peekFirst();

            long timestamp = chunksMap.getOrDefault(key, 0L);
            if (timestamp == 0) {
                chunksQueue.removeFirst();
                continue;
            }

            if (timestamp < cutoff) {
                chunksQueue.removeFirst();
                chunksMap.remove(key);
            } else {
                break;
            }
        }
    }
}
