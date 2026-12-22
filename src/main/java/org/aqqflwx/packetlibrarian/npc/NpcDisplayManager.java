package org.aqqflwx.packetlibrarian.npc;

import net.kyori.adventure.text.Component;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-player text plates above each NPC. Modern clients get a single
 * TextDisplay; pre-1.19.4 clients (via ViaVersion) get an armor stand
 * hologram per line. Which plates a player sees is re-evaluated every two seconds.
 */
public class NpcDisplayManager implements Listener {

    private static final double LINE_SPACING = 0.28;
    /** Armor stand names render lower than a TextDisplay — lift the fallback up. */
    private static final double ARMOR_STAND_Y_EXTRA = 0.9;

    private final JavaPlugin plugin;
    private final NpcManager npcManager;
    private final MainConfig config;

    // playerUUID → (npcId → plate entity ids)
    private final Map<UUID, Map<Integer, int[]>> playerEntities = new HashMap<>();

    private BukkitTask task;

    // Cached plate data, rebuilt on reload
    private Component plateText;                  // TextDisplay: all lines joined with \n
    private List<Component> plateLineComponents;  // ArmorStand fallback: one component per line
    private int bgColor;
    private float scale;
    private byte textFlags;
    private double yOffset;
    private double viewDistSq;

    public NpcDisplayManager(@NotNull JavaPlugin plugin,
                             @NotNull NpcManager npcManager,
                             @NotNull MainConfig config) {
        this.plugin = plugin;
        this.npcManager = npcManager;
        this.config = config;
        rebuildCache();
    }

    public void rebuildCache() {
        List<String> lines = config.getPlateLines();

        plateText = ColorUtil.parseLegacy(String.join("\n", lines));

        // 📖 is not renderable on old clients — swap it for a supported glyph
        plateLineComponents = new ArrayList<>();
        for (String line : lines) {
            plateLineComponents.add(ColorUtil.parseLegacy(line.replace("📖", "☄")));
        }

        bgColor = config.getPlateBgColor();
        scale = config.getPlateScale();
        yOffset = config.getPlateYOffset();

        byte flags = 0;
        if (config.isPlateShadow()) {
            flags |= 0x01;
        }
        if (config.isPlateSeeThrough()) {
            flags |= 0x02;
        }
        textFlags = flags;

        double viewDist = config.getPlateViewDistance();
        viewDistSq = viewDist * viewDist;
    }

    public void startup() {
        if (task != null) {
            task.cancel();
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 40L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        destroyAllPlates();
    }

    public void reload() {
        destroyAllPlates();
        rebuildCache();
    }

    // ── Periodic tick ────────────────────────────────────────────────────────

    private void tick() {
        List<LibrarianNpc> npcs = npcManager.getNpcs();
        if (npcs.isEmpty() && playerEntities.isEmpty()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlates(player, npcs);
        }
    }

    private void updatePlates(@NotNull Player player, @NotNull List<LibrarianNpc> npcs) {
        Map<Integer, int[]> plates = playerEntities.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        Location playerLoc = player.getLocation();
        Set<Integer> visibleNpcIds = new HashSet<>();

        for (LibrarianNpc npc : npcs) {
            Location npcLoc = npc.getLocation();
            if (!player.getWorld().equals(npcLoc.getWorld())
                    || playerLoc.distanceSquared(npcLoc) > viewDistSq) {
                continue;
            }
            visibleNpcIds.add(npc.getId());
            if (!plates.containsKey(npc.getId())) {
                plates.put(npc.getId(), spawnPlateFor(player, npc));
            }
        }

        plates.entrySet().removeIf(entry -> {
            if (visibleNpcIds.contains(entry.getKey())) {
                return false;
            }
            PacketFactory.destroyEntities(player, entry.getValue());
            return true;
        });
        if (plates.isEmpty()) {
            playerEntities.remove(player.getUniqueId());
        }
    }

    // ── Spawning ─────────────────────────────────────────────────────────────

    private int[] spawnPlateFor(@NotNull Player player, @NotNull LibrarianNpc npc) {
        double x = npc.getLocation().getX();
        double baseY = npc.getLocation().getY() + yOffset;
        double z = npc.getLocation().getZ();

        if (PacketFactory.supportsDisplayEntities(player)) {
            return new int[]{
                    PacketFactory.spawnPlate(player, x, baseY, z, plateText, bgColor, scale, textFlags)
            };
        }

        // One armor stand per line, top to bottom
        baseY += ARMOR_STAND_Y_EXTRA;
        int[] ids = new int[plateLineComponents.size()];
        for (int i = 0; i < plateLineComponents.size(); i++) {
            ids[i] = PacketFactory.spawnHologramLine(player, x, baseY - i * LINE_SPACING, z,
                    plateLineComponents.get(i));
        }
        return ids;
    }


    // ── Cleanup ──────────────────────────────────────────────────────────────

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        playerEntities.remove(event.getPlayer().getUniqueId());
    }

    /** The client drops all entities on a world change; forget them so they respawn on return. */
    @EventHandler
    public void onPlayerChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        Map<Integer, int[]> plates = playerEntities.remove(event.getPlayer().getUniqueId());
        if (plates != null) {
            plates.values().forEach(ids -> PacketFactory.destroyEntities(event.getPlayer(), ids));
        }
    }

    private void destroyAllPlates() {
        for (Map.Entry<UUID, Map<Integer, int[]>> entry : playerEntities.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                for (int[] ids : entry.getValue().values()) {
                    PacketFactory.destroyEntities(player, ids);
                }
            }
        }
        playerEntities.clear();
    }
}
