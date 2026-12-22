package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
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
 * Fake floating enchanted books orbiting each NPC. Fully packet-based: each viewer
 * gets their own set of ItemDisplays, which the client interpolates between rare
 * updates. Pre-1.19.4 clients get item entities teleported every tick instead.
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

    /** One update covers this many ticks; the client fills in the motion between them. */
    private static final int DISPLAY_UPDATE_TICKS = 4;

    private final JavaPlugin plugin;
    private final NpcManager npcManager;
    private final MainConfig config;

    // playerUUID → (npcId → orbs)
    private final Map<UUID, Map<Integer, OrbSet>> playerOrbs = new ConcurrentHashMap<>();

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

        Map<Integer, OrbSet> orbs = playerOrbs.get(uuid);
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

            Vector3d center = new Vector3d(npcLoc.getX(), npcLoc.getY() + yCenter, npcLoc.getZ());
            OrbSet orbSet = orbs.get(npc.getId());
            if (orbSet == null) {
                orbSet = spawnOrbs(player, center);
                orbs.put(npc.getId(), orbSet);
            }
            moveOrbs(player, center, orbSet);
        }

        // Destroy orbs of NPCs that went out of range
        if (orbs != null && !orbs.isEmpty()) {
            Set<Integer> visible = visibleNpcIds; // effectively final for the lambda
            orbs.entrySet().removeIf(entry -> {
                if (visible != null && visible.contains(entry.getKey())) {
                    return false;
                }
                PacketFactory.destroyEntities(player, entry.getValue().entityIds());
                return true;
            });
            if (orbs.isEmpty()) {
                playerOrbs.remove(uuid);
            }
        }
    }

    // ── Orbit ────────────────────────────────────────────────────────────────

    private @NotNull OrbSet spawnOrbs(@NotNull Player player, @NotNull Vector3d center) {
        boolean display = PacketFactory.supportsDisplayEntities(player);
        int[] ids = new int[orbCount];
        for (int i = 0; i < orbCount; i++) {
            ids[i] = display
                    ? PacketFactory.spawnOrbDisplay(player, center,
                            orbitOffset(i, tickCount), facingOutwards(i, tickCount), DISPLAY_UPDATE_TICKS)
                    : PacketFactory.spawnFloatingOrb(player, center.getX(), center.getY(), center.getZ());
        }
        return new OrbSet(ids, display);
    }

    private void moveOrbs(@NotNull Player player, @NotNull Vector3d center, @NotNull OrbSet orbSet) {
        int[] ids = orbSet.entityIds();
        if (!orbSet.display()) {
            for (int i = 0; i < ids.length; i++) {
                Vector3f offset = orbitOffset(i, tickCount);
                PacketFactory.teleportEntity(player, ids[i],
                        center.getX() + offset.getX(),
                        center.getY() + offset.getY(),
                        center.getZ() + offset.getZ());
            }
            return;
        }
        if (tickCount % DISPLAY_UPDATE_TICKS != 0) {
            return;
        }
        // Aim at where the orb should be when the next update arrives
        long targetTick = tickCount + DISPLAY_UPDATE_TICKS;
        for (int i = 0; i < ids.length; i++) {
            PacketFactory.moveOrbDisplay(player, ids[i],
                    orbitOffset(i, targetTick), facingOutwards(i, targetTick));
        }
    }

    private double orbitAngle(int orb, long tick) {
        return angularSpeedPerTick * tick + (2.0 * Math.PI / orbCount) * orb;
    }

    /** Position on the tilted orbit relative to its center. */
    private @NotNull Vector3f orbitOffset(int orb, long tick) {
        double angle = orbitAngle(orb, tick);
        double tilt = orb < tilts.length ? tilts[orb] : 0;
        return new Vector3f(
                (float) (radius * Math.cos(angle)),
                (float) (radius * Math.sin(angle) * Math.sin(tilt)),
                (float) (radius * Math.sin(angle) * Math.cos(tilt)));
    }

    /** Rotation around the Y axis that keeps the book cover turned away from the NPC. */
    private @NotNull Quaternion4f facingOutwards(int orb, long tick) {
        double halfYaw = (Math.PI / 2 - orbitAngle(orb, tick)) / 2;
        return new Quaternion4f(0f, (float) Math.sin(halfYaw), 0f, (float) Math.cos(halfYaw));
    }

    // ── Cleanup ──────────────────────────────────────────────────────────────

    private void destroyAll() {
        for (Map.Entry<UUID, Map<Integer, OrbSet>> entry : playerOrbs.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                for (OrbSet orbSet : entry.getValue().values()) {
                    PacketFactory.destroyEntities(player, orbSet.entityIds());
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
        Map<Integer, OrbSet> orbs = playerOrbs.remove(player.getUniqueId());
        if (orbs != null) {
            for (OrbSet orbSet : orbs.values()) {
                PacketFactory.destroyEntities(player, orbSet.entityIds());
            }
        }
    }

    /** Entity ids of one NPC's orbs for one viewer; {@code display} is false for legacy clients. */
    private record OrbSet(int[] entityIds, boolean display) {
    }
}
