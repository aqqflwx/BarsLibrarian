package org.aqqflwx.packetlibrarian.npc;

import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fake floating enchanted books orbiting each NPC. Fully packet-based:
 * each viewer gets their own set of item entities, teleported every tick.
 */
public class OrbAnimationManager implements Listener {

    /** Orbit plane tilts (radians) per orb count, so rings do not overlap visually. */
    private static final double[][] TILTS = {
            {},
            {0},
            {Math.PI / 4, -Math.PI / 4},
            {0, Math.PI / 3, -Math.PI / 3},
            {0, Math.PI / 4, -Math.PI / 4, Math.PI / 2},
            {0, Math.PI / 5, -Math.PI / 5, 2 * Math.PI / 5, -2 * Math.PI / 5},
    };

    private final JavaPlugin plugin;
    private final NpcManager npcManager;
    private final MainConfig config;

    // playerUUID → (npcId → orb entity ids)
    private final Map<UUID, Map<Integer, int[]>> playerOrbs = new ConcurrentHashMap<>();

    private BukkitTask animationTask;
    private long tickCount;

    // Cached config values, refreshed on reload
    private int orbCount;
    private double radius;
    private double yCenter;
    private double angularSpeedPerTick;
    private double viewDistSq;
    private double[] tilts;

    public OrbAnimationManager(@NotNull JavaPlugin plugin,
                               @NotNull NpcManager npcManager,
                               @NotNull MainConfig config) {
        this.plugin = plugin;
        this.npcManager = npcManager;
        this.config = config;
    }

    public void startup() {
        if (!config.isOrbsEnabled()) {
            return;
        }
        if (animationTask != null) {
            animationTask.cancel();
        }
        cacheConfig();
        animationTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
    }

    public void shutdown() {
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
        destroyAll();
    }

    public void reload() {
        shutdown();
        startup();
    }

    private void cacheConfig() {
        orbCount = config.getOrbsCount();
        radius = config.getOrbsRadius();
        yCenter = config.getOrbsYOffset();
        angularSpeedPerTick = (2.0 * Math.PI) / (config.getOrbsSpeed() * 20.0);
        double viewDist = config.getOrbsViewDistance();
        viewDistSq = viewDist * viewDist;
        tilts = orbCount < TILTS.length ? TILTS[orbCount] : TILTS[TILTS.length - 1];
    }

    // ── Main tick ────────────────────────────────────────────────────────────

    private void tick() {
        tickCount++;

        List<LibrarianNpc> npcs = npcManager.getNpcs();
        // Keep going while orbs are still tracked: the last NPC may have just been removed
        if (npcs.isEmpty() && playerOrbs.isEmpty()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            processPlayer(player, npcs);
        }
    }

    private void processPlayer(@NotNull Player player, @NotNull List<LibrarianNpc> npcs) {
        UUID uuid = player.getUniqueId();
        World playerWorld = player.getWorld();
        double px = player.getLocation().getX();
        double py = player.getLocation().getY();
        double pz = player.getLocation().getZ();

        Map<Integer, int[]> orbs = playerOrbs.get(uuid);
        Set<Integer> visibleNpcIds = null; // lazily allocated — most players see no NPCs

        for (LibrarianNpc npc : npcs) {
            Location npcLoc = npc.getLocation();
            if (!playerWorld.equals(npcLoc.getWorld())) {
                continue;
            }

            double dx = px - npcLoc.getX();
            double dy = py - npcLoc.getY();
            double dz = pz - npcLoc.getZ();
            if (dx * dx + dy * dy + dz * dz > viewDistSq) {
                continue;
            }

            if (visibleNpcIds == null) {
                visibleNpcIds = new HashSet<>();
            }
            visibleNpcIds.add(npc.getId());

            if (orbs == null) {
                orbs = new ConcurrentHashMap<>();
                playerOrbs.put(uuid, orbs);
            }

            int[] ids = orbs.get(npc.getId());

            // Spawn orbs if missing (or the count changed after a reload)
            if (ids == null || ids.length != orbCount) {
                if (ids != null) {
                    PacketFactory.destroyEntities(player, ids);
                }
                ids = new int[orbCount];
                for (int i = 0; i < orbCount; i++) {
                    ids[i] = PacketFactory.spawnFloatingOrb(player,
                            npcLoc.getX(), npcLoc.getY() + yCenter, npcLoc.getZ());
                }
                orbs.put(npc.getId(), ids);
            }

            double cx = npcLoc.getX();
            double cy = npcLoc.getY() + yCenter;
            double cz = npcLoc.getZ();

            for (int i = 0; i < ids.length; i++) {
                double angle = angularSpeedPerTick * tickCount + (2.0 * Math.PI / orbCount) * i;
                double tilt = i < tilts.length ? tilts[i] : 0;

                PacketFactory.teleportEntity(player, ids[i],
                        cx + radius * Math.cos(angle),
                        cy + radius * Math.sin(angle) * Math.sin(tilt),
                        cz + radius * Math.sin(angle) * Math.cos(tilt));
            }
        }

        // Destroy orbs of NPCs that went out of range
        if (orbs != null && !orbs.isEmpty()) {
            Set<Integer> visible = visibleNpcIds; // effectively final for the lambda
            orbs.entrySet().removeIf(entry -> {
                if (visible != null && visible.contains(entry.getKey())) {
                    return false;
                }
                PacketFactory.destroyEntities(player, entry.getValue());
                return true;
            });
            if (orbs.isEmpty()) {
                playerOrbs.remove(uuid);
            }
        }
    }

    // ── Cleanup ──────────────────────────────────────────────────────────────

    private void destroyAll() {
        for (Map.Entry<UUID, Map<Integer, int[]>> entry : playerOrbs.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                for (int[] ids : entry.getValue().values()) {
                    PacketFactory.destroyEntities(player, ids);
                }
            }
        }
        playerOrbs.clear();
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        playerOrbs.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        Map<Integer, int[]> orbs = playerOrbs.remove(player.getUniqueId());
        if (orbs != null) {
            for (int[] ids : orbs.values()) {
                PacketFactory.destroyEntities(player, ids);
            }
        }
    }
}
