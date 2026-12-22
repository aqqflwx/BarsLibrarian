package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import net.kyori.adventure.text.Component;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Per-player text plates above each NPC. Modern clients get a single
 * TextDisplay; pre-1.19.4 clients (via ViaVersion) get an armor stand
 * hologram per line. Distance checks run off the main thread on snapshots.
 */
public class NpcDisplayManager implements Listener {

    private static final double LINE_SPACING = 0.28;
    /** Armor stand names render lower than a TextDisplay — lift the fallback up. */
    private static final double ARMOR_STAND_Y_EXTRA = 0.9;

    private final JavaPlugin plugin;
    private final NpcManager npcManager;
    private final MainConfig config;

    // playerUUID → (npcId → plate entity ids)
    private final Map<UUID, Map<Integer, int[]>> playerEntities = new ConcurrentHashMap<>();

    private BukkitTask task;
    private volatile boolean asyncRunning;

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
        if (asyncRunning) {
            return; // previous iteration still in flight
        }

        List<PlayerSnapshot> snapshots = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location loc = player.getLocation();
            snapshots.add(new PlayerSnapshot(
                    player, player.getUniqueId(),
                    loc.getX(), loc.getY(), loc.getZ(),
                    player.getWorld(),
                    supportsTextDisplay(player)
            ));
        }
        List<LibrarianNpc> npcs = List.copyOf(npcManager.getNpcs());

        asyncRunning = true;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                processSnapshots(snapshots, npcs);
            } finally {
                asyncRunning = false;
            }
        });
    }

    private void processSnapshots(@NotNull List<PlayerSnapshot> snapshots,
                                  @NotNull List<LibrarianNpc> npcs) {
        for (PlayerSnapshot snap : snapshots) {
            Player freshPlayer = Bukkit.getPlayer(snap.uuid());
            if (freshPlayer == null || !freshPlayer.isOnline()) {
                continue;
            }
            try {
                processPlayerSnapshot(snap, npcs);
            } catch (Exception e) {
                // Drop this player's plate state; it will be rebuilt on the next tick
                playerEntities.remove(snap.uuid());
                plugin.getLogger().log(Level.FINE, "Plate update failed for " + snap.uuid(), e);
            }
        }
        playerEntities.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    private void processPlayerSnapshot(@NotNull PlayerSnapshot snap,
                                       @NotNull List<LibrarianNpc> npcs) {
        Map<Integer, int[]> entities = playerEntities
                .computeIfAbsent(snap.uuid(), k -> new ConcurrentHashMap<>());

        Set<Integer> visibleNpcIds = new HashSet<>();

        for (LibrarianNpc npc : npcs) {
            Location npcLoc = npc.getLocation();
            if (npcLoc.getWorld() == null || !npcLoc.getWorld().equals(snap.world())) {
                continue;
            }

            double dx = snap.x() - npcLoc.getX();
            double dy = snap.y() - npcLoc.getY();
            double dz = snap.z() - npcLoc.getZ();
            if (dx * dx + dy * dy + dz * dz > viewDistSq) {
                continue;
            }

            visibleNpcIds.add(npc.getId());
            if (!entities.containsKey(npc.getId())) {
                if (!snap.player().isOnline()) {
                    return;
                }
                entities.put(npc.getId(), spawnPlateFor(snap.player(), npc, snap.textDisplay()));
            }
        }

        entities.entrySet().removeIf(entry -> {
            if (visibleNpcIds.contains(entry.getKey())) {
                return false;
            }
            if (snap.player().isOnline()) {
                PacketFactory.destroyEntities(snap.player(), entry.getValue());
            }
            return true;
        });
    }

    // ── Spawning ─────────────────────────────────────────────────────────────

    private int[] spawnPlateFor(@NotNull Player player, @NotNull LibrarianNpc npc, boolean textDisplay) {
        double x = npc.getLocation().getX();
        double baseY = npc.getLocation().getY() + yOffset;
        double z = npc.getLocation().getZ();

        if (textDisplay) {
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

    private boolean supportsTextDisplay(@NotNull Player player) {
        try {
            User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null) {
                return true;
            }
            ClientVersion version = user.getClientVersion();
            return version.isNewerThanOrEquals(ClientVersion.V_1_19_4);
        } catch (Exception e) {
            return true;
        }
    }

    // ── Cleanup ──────────────────────────────────────────────────────────────

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        playerEntities.remove(event.getPlayer().getUniqueId());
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

    /** Immutable view of a player taken on the main thread for async processing. */
    private record PlayerSnapshot(Player player, UUID uuid,
                                  double x, double y, double z,
                                  World world, boolean textDisplay) {
    }
}
