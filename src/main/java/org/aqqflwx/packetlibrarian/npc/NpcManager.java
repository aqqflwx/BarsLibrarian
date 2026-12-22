package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Registry and lifecycle of all librarian NPCs: persistence in locations.yml,
 * per-player spawn packets, head tracking and ambient particles.
 */
public class NpcManager implements Listener {

    /** Players within this range make the NPC turn its head towards them. */
    private static final double HEAD_TRACK_RANGE = 5.0;
    /** Packets and particles are only sent to players within this range. */
    private static final double EFFECT_RANGE_SQ = 48 * 48;

    private final JavaPlugin plugin;
    private final Map<Integer, LibrarianNpc> npcsByEntityId = new ConcurrentHashMap<>();
    private final List<LibrarianNpc> npcs = new ArrayList<>();
    /** NPCs whose world is not loaded: kept out of the game but never dropped from storage. */
    private final Map<Integer, StoredLocation> dormantNpcs = new TreeMap<>();
    private final File locationsFile;
    private final Random random = new Random();

    private int nextId = 1;
    private BukkitTask headTrackTask;
    private BukkitTask particleTask;
    private long particleCounter;

    // Dust options are immutable — allocate once instead of every tick
    private final Particle.DustOptions neonGreen = new Particle.DustOptions(Color.fromRGB(0x39, 0xFF, 0x14), 1.0f);
    private final Particle.DustOptions limeGreen = new Particle.DustOptions(Color.fromRGB(0x76, 0xFF, 0x03), 0.9f);
    private final Particle.DustOptions yellowGold = new Particle.DustOptions(Color.fromRGB(0xFF, 0xD7, 0x40), 0.9f);
    private final Particle.DustOptions circleDust = new Particle.DustOptions(Color.fromRGB(0x00, 0xE6, 0x76), 1.2f);

    public NpcManager(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
        this.locationsFile = new File(plugin.getDataFolder(), "locations.yml");
    }

    /** @return read-only live view of all registered NPCs */
    public @NotNull List<LibrarianNpc> getNpcs() {
        return Collections.unmodifiableList(npcs);
    }

    public @Nullable LibrarianNpc getNpcByEntityId(int entityId) {
        return npcsByEntityId.get(entityId);
    }

    // ── Persistence ─────────────────────────────────────────────────────────

    public void loadNpcs() {
        npcs.clear();
        npcsByEntityId.clear();
        dormantNpcs.clear();
        nextId = 1;

        // Clean up an orphaned temp file left by a previous crash
        File tempFile = new File(plugin.getDataFolder(), "locations.yml.tmp");
        if (tempFile.exists() && !tempFile.delete()) {
            plugin.getLogger().warning("Failed to delete orphaned locations.yml.tmp");
        }

        if (!locationsFile.exists()) {
            return;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(locationsFile);
        ConfigurationSection npcsSection = config.getConfigurationSection("npcs");
        if (npcsSection == null) {
            return;
        }

        for (String key : npcsSection.getKeys(false)) {
            int id;
            try {
                id = Integer.parseInt(key);
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Invalid NPC id in locations.yml: " + key);
                continue;
            }

            ConfigurationSection npcSection = npcsSection.getConfigurationSection(key);
            if (npcSection == null) {
                continue;
            }

            // Ids of dormant NPCs count too, otherwise a new NPC could overwrite their entry
            nextId = Math.max(nextId, id + 1);

            StoredLocation stored = StoredLocation.read(npcSection);
            World world = stored.world() != null ? Bukkit.getWorld(stored.world()) : null;
            if (world == null) {
                plugin.getLogger().warning("World '" + stored.world() + "' is not loaded, NPC " + id
                        + " will appear once it is");
                dormantNpcs.put(id, stored);
                continue;
            }
            register(new LibrarianNpc(id, stored.toLocation(world)));
        }

        plugin.getLogger().info("Loaded " + npcs.size() + " NPC(s) from locations.yml");
    }

    /**
     * Saves all NPC locations via a temp file, so a crash mid-write cannot corrupt the data.
     * The final move is atomic wherever the file system supports it.
     */
    public void saveLocations() {
        YamlConfiguration config = new YamlConfiguration();
        for (LibrarianNpc npc : npcs) {
            StoredLocation.of(npc.getLocation()).write(config.createSection("npcs." + npc.getId()));
        }
        dormantNpcs.forEach((id, stored) -> stored.write(config.createSection("npcs." + id)));

        try {
            File tempFile = new File(plugin.getDataFolder(), "locations.yml.tmp");
            config.save(tempFile);
            try {
                Files.move(tempFile.toPath(), locationsFile.toPath(), StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile.toPath(), locationsFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save locations.yml", e);
        }
    }

    // ── Lifecycle ───────────────────────────────────────────────────────────

    public @NotNull LibrarianNpc spawnNpc(@NotNull Location location) {
        LibrarianNpc npc = new LibrarianNpc(nextId++, location);
        register(npc);
        saveLocations();
        npc.spawnForAll();
        return npc;
    }

    public void removeNpc(@NotNull LibrarianNpc npc) {
        npc.destroyForAll();
        npcs.remove(npc);
        npcsByEntityId.remove(npc.getEntityId());
        saveLocations();
    }

    public @Nullable LibrarianNpc findNearestNpc(@NotNull Location location, double maxDistance) {
        double maxDistSq = maxDistance * maxDistance;
        LibrarianNpc nearest = null;
        double nearestDistSq = Double.MAX_VALUE;

        for (LibrarianNpc npc : npcs) {
            Location npcLoc = npc.getLocation();
            if (npcLoc.getWorld() == null || !npcLoc.getWorld().equals(location.getWorld())) {
                continue;
            }
            double distSq = npcLoc.distanceSquared(location);
            if (distSq <= maxDistSq && distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearest = npc;
            }
        }
        return nearest;
    }

    public void spawnForPlayer(@NotNull Player player) {
        World playerWorld = player.getWorld();
        for (LibrarianNpc npc : npcs) {
            if (playerWorld.equals(npc.getLocation().getWorld())) {
                npc.spawn(player);
            }
        }
    }

    public void destroyForPlayer(@NotNull Player player, @NotNull World world) {
        for (LibrarianNpc npc : npcs) {
            if (world.equals(npc.getLocation().getWorld())) {
                npc.destroy(player);
            }
        }
    }

    public void destroyAll() {
        for (LibrarianNpc npc : npcs) {
            npc.destroyForAll();
        }
    }

    /** Full reset used by /librarian reload: despawn, re-read storage, respawn. */
    public void respawnAll() {
        stopTasks();
        destroyAll();
        loadNpcs();
        for (Player player : Bukkit.getOnlinePlayers()) {
            spawnForPlayer(player);
        }
        startTasks();
    }

    private void register(@NotNull LibrarianNpc npc) {
        npcs.add(npc);
        npcsByEntityId.put(npc.getEntityId(), npc);
    }

    // ── Tasks: head tracking + ambient particles ────────────────────────────

    public void startTasks() {
        headTrackTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickHeadTracking, 20L, 5L);
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickParticles, 20L, 40L);
    }

    public void stopTasks() {
        if (headTrackTask != null) {
            headTrackTask.cancel();
            headTrackTask = null;
        }
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
    }

    private void tickHeadTracking() {
        for (LibrarianNpc npc : npcs) {
            Location npcLoc = npc.getLocation();
            World world = npcLoc.getWorld();
            if (world == null) {
                continue;
            }

            Player nearest = null;
            double nearestDistSq = HEAD_TRACK_RANGE * HEAD_TRACK_RANGE;
            for (Player player : world.getPlayers()) {
                double distSq = player.getLocation().distanceSquared(npcLoc);
                if (distSq < nearestDistSq) {
                    nearestDistSq = distSq;
                    nearest = player;
                }
            }
            // No one nearby — keep the last look direction
            if (nearest == null) {
                continue;
            }

            Vector npcEyes = npcLoc.toVector().add(new Vector(0, 1.62, 0));
            Vector direction = nearest.getEyeLocation().toVector().subtract(npcEyes);
            float targetYaw = npcLoc.clone().setDirection(direction).getYaw();

            WrapperPlayServerEntityHeadLook headLook =
                    new WrapperPlayServerEntityHeadLook(npc.getEntityId(), targetYaw);
            for (Player viewer : world.getPlayers()) {
                if (viewer.getLocation().distanceSquared(npcLoc) <= EFFECT_RANGE_SQ) {
                    PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, headLook);
                }
            }
        }
    }

    private void tickParticles() {
        particleCounter++;
        for (LibrarianNpc npc : npcs) {
            Location loc = npc.getLocation();
            World world = loc.getWorld();
            if (world == null || !hasViewers(world, loc)) {
                continue;
            }

            // Ambient: 2-4 bright green motes floating around the NPC
            int count = 2 + random.nextInt(3);
            for (int i = 0; i < count; i++) {
                Particle.DustOptions dust = random.nextFloat() < 0.35f ? limeGreen : neonGreen;
                spawnDust(world, loc, 2.0, 0.3, dust);
            }

            // Rare golden sparks: 20% chance, 1-2 particles
            if (random.nextFloat() < 0.20f) {
                int sparks = 1 + random.nextInt(2);
                for (int i = 0; i < sparks; i++) {
                    spawnDust(world, loc, 1.8, 0.5, yellowGold);
                }
            }

            // Enchanting circle: every ~10s with 20% chance
            if (particleCounter % 5 == 0 && random.nextFloat() < 0.20f) {
                int points = 12;
                double radius = 1.0;
                double y = loc.getY() + 1.0;
                for (int i = 0; i < points; i++) {
                    double angle = 2 * Math.PI * i / points;
                    world.spawnParticle(Particle.DUST,
                            loc.getX() + radius * Math.cos(angle), y, loc.getZ() + radius * Math.sin(angle),
                            1, 0, 0, 0, 0, circleDust);
                }
            }
        }
    }

    private boolean hasViewers(@NotNull World world, @NotNull Location loc) {
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(loc) <= EFFECT_RANGE_SQ) {
                return true;
            }
        }
        return false;
    }

    private void spawnDust(@NotNull World world, @NotNull Location center,
                           double spread, double minY,
                           @NotNull Particle.DustOptions dust) {
        double ox = (random.nextDouble() - 0.5) * spread;
        double oy = minY + random.nextDouble() * spread;
        double oz = (random.nextDouble() - 0.5) * spread;
        world.spawnParticle(Particle.DUST,
                center.getX() + ox, center.getY() + oy, center.getZ() + oz,
                1, 0, 0, 0, 0, dust);
    }

    // ── World loading ───────────────────────────────────────────────────────

    @EventHandler
    public void onWorldLoad(@NotNull WorldLoadEvent event) {
        World world = event.getWorld();
        Iterator<Map.Entry<Integer, StoredLocation>> iterator = dormantNpcs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, StoredLocation> entry = iterator.next();
            if (!world.getName().equals(entry.getValue().world())) {
                continue;
            }
            iterator.remove();
            LibrarianNpc npc = new LibrarianNpc(entry.getKey(), entry.getValue().toLocation(world));
            register(npc);
            npc.spawnForAll();
        }
    }

    /** A Location throws once its world is unloaded, so such NPCs must leave the active list. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(@NotNull WorldUnloadEvent event) {
        World world = event.getWorld();
        npcs.removeIf(npc -> {
            if (!world.equals(npc.getLocation().getWorld())) {
                return false;
            }
            npc.destroyForAll();
            npcsByEntityId.remove(npc.getEntityId());
            dormantNpcs.put(npc.getId(), StoredLocation.of(npc.getLocation()));
            return true;
        });
    }

    // ── Re-spawn packets on player state changes ────────────────────────────

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        spawnLater(event.getPlayer(), 10L);
    }

    @EventHandler
    public void onPlayerChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        destroyForPlayer(event.getPlayer(), event.getFrom());
        spawnForPlayer(event.getPlayer());
    }

    @EventHandler
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        spawnLater(event.getPlayer(), 5L);
    }

    /** Spawn packets sent right at join/respawn get dropped by the client — delay a few ticks. */
    private void spawnLater(@NotNull Player player, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                spawnForPlayer(player);
            }
        }, delayTicks);
    }
}
