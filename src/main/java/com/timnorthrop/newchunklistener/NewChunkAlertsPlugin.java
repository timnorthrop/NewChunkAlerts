package com.timnorthrop.newchunklistener;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.timnorthrop.newchunklistener.listener.NewChunkListener;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;

public class NewChunkAlertsPlugin extends JavaPlugin {

    private final Set<UUID> disabledNotifications = new HashSet<>();

    public boolean notificationsEnabled(UUID playerId) {
        return !disabledNotifications.contains(playerId);
    }

    public boolean toggleNotifications(UUID playerId) {
        List<String> list = getConfig().getStringList("disabled-notifications");
        if (disabledNotifications.remove(playerId)) {
            if (!list.isEmpty()) {
                list.remove(playerId.toString());
                getConfig().set("disabled-notifications", list);
                saveConfig();
            }
            return true;
        }

        disabledNotifications.add(playerId);
        list.add(playerId.toString());
        getConfig().set("disabled-notifications", list);
        saveConfig();
        return false;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();

        List<String> disabled = getConfig().getStringList("disabled-notifications");
        List<String> toRemove = new ArrayList<>();
        if (!disabled.isEmpty()) {
            for (String s : disabled) {
                try {
                    disabledNotifications.add(UUID.fromString(s));
                } catch (IllegalArgumentException e) {
                    toRemove.add(s);
                    getLogger().info("Invalid UUID found in config: " + s);
                }
            }
        }
        if (!toRemove.isEmpty()) {
            disabled.removeAll(toRemove);
            getConfig().set("disabled-notifications", disabled);
            saveConfig();
        }
        long chunkQueueCleanupCooldownMs = getConfig().getLong("chunk-queue-cleanup-cooldown-ms", 15_000);
        long chunkQueueEntryExpirationTimeMs = getConfig().getLong("chunk-queue-entry-expiration-time-ms",
                180_000);
        int maxQueuedChunks = getConfig().getInt("max-queued-chunks", 100_000);
        long notificationCooldownMs = getConfig().getLong("notification-cooldown-ms", 60_000);

        NewChunkListener ncl = new NewChunkListener(
                this,
                chunkQueueCleanupCooldownMs,
                chunkQueueEntryExpirationTimeMs,
                maxQueuedChunks,
                notificationCooldownMs
        );

        getServer().getPluginManager().registerEvents(ncl, this);

        LiteralArgumentBuilder<CommandSourceStack> cmd = Commands.literal("newchunkalerts").executes(
                ctx -> {
            if (!(ctx.getSource().getSender() instanceof Player player)) {
                ctx.getSource().getSender().sendMessage("Only players can use this command.");
                return Command.SINGLE_SUCCESS;
            }

            boolean enabled = toggleNotifications(player.getUniqueId());

            player.sendRichMessage(enabled
                    ? "<gray>New chunk alerts enabled."
                    : "<gray>New chunk alerts disabled.");

            return Command.SINGLE_SUCCESS;
        });

        LiteralCommandNode<CommandSourceStack> built = cmd.build();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                commands -> {
            commands.registrar().register(built, "Toggle new chunk alert notifications", List.of("nca"));
        });

        getLogger().info("New Chunk Alerts enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("New Chunk Alerts disabled!");
    }
}
