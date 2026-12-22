package org.aqqflwx.packetlibrarian.npc;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class NpcManagerTest {

    @TempDir
    private Path dataFolder;
    private final World overworld = world("world");
    private final World arena = world("arena");
    private MockedStatic<Bukkit> bukkit;
    private NpcManager manager;

    @BeforeEach
    void setUp() throws IOException {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(overworld);

        Files.writeString(dataFolder.resolve("locations.yml"), """
                npcs:
                  '1': {world: world, x: 1.5, y: 64.0, z: 2.5, yaw: 90.0}
                  '7': {world: arena, x: 10.0, y: 70.0, z: -4.0, yaw: 45.0}
                """);
        manager = new NpcManager(plugin);
        manager.loadNpcs();
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void savingKeepsNpcsOfUnloadedWorlds() {
        assertEquals(List.of(1), activeIds());

        LibrarianNpc created = manager.spawnNpc(new Location(overworld, 0, 64, 0));

        assertEquals(8, created.getId(), "ids of NPCs in unloaded worlds must stay reserved");
        YamlConfiguration saved = savedFile();
        assertEquals("arena", saved.getString("npcs.7.world"));
        assertEquals(-4.0, saved.getDouble("npcs.7.z"));
        assertEquals(45.0, saved.getDouble("npcs.7.yaw"));
        assertTrue(saved.isConfigurationSection("npcs.8"));
    }

    @Test
    void npcAppearsWhenItsWorldLoads() {
        manager.onWorldLoad(new WorldLoadEvent(arena));

        assertEquals(List.of(1, 7), activeIds());
        assertEquals(new Location(arena, 10, 70, -4, 45, 0), manager.getNpcs().get(1).getLocation());
    }

    @Test
    void npcSurvivesWorldUnload() {
        manager.onWorldUnload(new WorldUnloadEvent(overworld));
        assertEquals(List.of(), activeIds());

        manager.saveLocations();
        assertEquals("world", savedFile().getString("npcs.1.world"));

        manager.onWorldLoad(new WorldLoadEvent(overworld));
        assertEquals(List.of(1), activeIds());
    }

    private List<Integer> activeIds() {
        return manager.getNpcs().stream().map(LibrarianNpc::getId).toList();
    }

    private YamlConfiguration savedFile() {
        return YamlConfiguration.loadConfiguration(dataFolder.resolve("locations.yml").toFile());
    }

    private static World world(String name) {
        World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        when(world.getPlayers()).thenReturn(List.of());
        return world;
    }
}
