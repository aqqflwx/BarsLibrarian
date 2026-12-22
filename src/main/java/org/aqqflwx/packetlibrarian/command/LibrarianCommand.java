package org.aqqflwx.packetlibrarian.command;

import org.aqqflwx.packetlibrarian.Permissions;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.gui.GuiManager;
import org.aqqflwx.packetlibrarian.npc.LibrarianNpc;
import org.aqqflwx.packetlibrarian.npc.NpcDisplayManager;
import org.aqqflwx.packetlibrarian.npc.NpcManager;
import org.aqqflwx.packetlibrarian.npc.OrbAnimationManager;
import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Admin command: /librarian &lt;spawn|remove|reload|list&gt;. */
public class LibrarianCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUB_COMMANDS = List.of("spawn", "remove", "reload", "list");
    private static final double REMOVE_SEARCH_RADIUS = 5.0;

    private final MainConfig config;
    private final NpcManager npcManager;
    private final NpcDisplayManager npcDisplayManager;
    private final OrbAnimationManager orbAnimationManager;
    private final GuiManager guiManager;

    public LibrarianCommand(@NotNull MainConfig config,
                            @NotNull NpcManager npcManager,
                            @NotNull NpcDisplayManager npcDisplayManager,
                            @NotNull OrbAnimationManager orbAnimationManager,
                            @NotNull GuiManager guiManager) {
        this.config = config;
        this.npcManager = npcManager;
        this.npcDisplayManager = npcDisplayManager;
        this.orbAnimationManager = orbAnimationManager;
        this.guiManager = guiManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда доступна только игрокам.");
            return true;
        }
        if (!player.hasPermission(Permissions.ADMIN)) {
            player.sendMessage(ColorUtil.parse(config.getMsgNoPermission()));
            return true;
        }
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "spawn" -> handleSpawn(player);
            case "remove" -> handleRemove(player);
            case "reload" -> handleReload(player);
            case "list" -> handleList(player);
            default -> sendUsage(player);
        }
        return true;
    }

    private void handleSpawn(@NotNull Player player) {
        npcManager.spawnNpc(player.getLocation());
        player.sendMessage(ColorUtil.parse(config.getMsgNpcSpawned()));
    }

    private void handleRemove(@NotNull Player player) {
        LibrarianNpc nearest = npcManager.findNearestNpc(player.getLocation(), REMOVE_SEARCH_RADIUS);
        if (nearest == null) {
            player.sendMessage(ColorUtil.parse(config.getMsgNpcNoneNearby()));
            return;
        }
        npcManager.removeNpc(nearest);
        player.sendMessage(ColorUtil.parse(config.getMsgNpcRemoved()));
    }

    private void handleReload(@NotNull Player player) {
        guiManager.closeAllGuis();
        config.reload();
        guiManager.rebuildCache();
        npcDisplayManager.reload();
        orbAnimationManager.reload();
        npcManager.respawnAll();
        player.sendMessage(ColorUtil.parse(config.getMsgConfigReloaded()));
    }

    private void handleList(@NotNull Player player) {
        List<LibrarianNpc> npcs = npcManager.getNpcs();
        if (npcs.isEmpty()) {
            player.sendMessage(ColorUtil.parse(config.getMsgNpcListEmpty()));
            return;
        }

        player.sendMessage(ColorUtil.parse(config.getMsgNpcListHeader()));
        for (LibrarianNpc npc : npcs) {
            Location loc = npc.getLocation();
            String world = loc.getWorld() != null ? loc.getWorld().getName() : "?";
            player.sendMessage(ColorUtil.parse(config.getMsgNpcListEntry()
                    .replace("{id}", String.valueOf(npc.getId()))
                    .replace("{world}", world)
                    .replace("{x}", formatCoordinate(loc.getX()))
                    .replace("{y}", formatCoordinate(loc.getY()))
                    .replace("{z}", formatCoordinate(loc.getZ()))));
        }
    }

    private void sendUsage(@NotNull Player player) {
        player.sendMessage(ColorUtil.parse("<#4CAF50>✦ <#E8F5E9>PacketLibrarian:"));
        player.sendMessage(ColorUtil.parse("<#81C784>/librarian spawn <#A5D6A7>— Создать NPC"));
        player.sendMessage(ColorUtil.parse("<#81C784>/librarian remove <#A5D6A7>— Удалить ближайшего NPC"));
        player.sendMessage(ColorUtil.parse("<#81C784>/librarian reload <#A5D6A7>— Перезагрузить конфиг"));
        player.sendMessage(ColorUtil.parse("<#81C784>/librarian list <#A5D6A7>— Список всех NPC"));
    }

    private static @NotNull String formatCoordinate(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(Permissions.ADMIN)) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUB_COMMANDS.stream().filter(sub -> sub.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
