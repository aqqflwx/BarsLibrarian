package org.aqqflwx.packetlibrarian.npc;

import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrbAnimationManagerTest {

    private static final int ORBS = 3;

    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final List<LibrarianNpc> npcs = new ArrayList<>();
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<PacketFactory> packets;
    private Runnable tick;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        packets = mockStatic(PacketFactory.class);
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player));

        Location location = new Location(world, 0, 64, 0);
        when(player.getUniqueId()).thenReturn(new UUID(0, 1));
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(location);
        npcs.add(new LibrarianNpc(1, location));

        NpcManager npcManager = mock(NpcManager.class);
        when(npcManager.getNpcs()).thenReturn(npcs);
        MainConfig config = mock(MainConfig.class);
        when(config.isOrbsEnabled()).thenReturn(true);
        when(config.getOrbsCount()).thenReturn(ORBS);
        when(config.getOrbsRadius()).thenReturn(1.0);
        when(config.getOrbsSpeed()).thenReturn(8.5);
        when(config.getOrbsViewDistance()).thenReturn(12.0);

        new OrbAnimationManager(mock(JavaPlugin.class), npcManager, config).startup();
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskTimer(any(), task.capture(), anyLong(), anyLong());
        tick = task.getValue();
    }

    @AfterEach
    void tearDown() {
        packets.close();
        bukkit.close();
    }

    @Test
    void removingTheLastNpcDestroysItsOrbs() {
        tick.run();
        npcs.clear();
        tick.run();

        packets.verify(() -> PacketFactory.destroyEntities(eq(player), any(int[].class)));
    }

    @Test
    void displayOrbsNeedFiveUpdatesPerSecond() {
        packets.when(() -> PacketFactory.supportsDisplayEntities(player)).thenReturn(true);

        runOneSecond();

        packets.verify(() -> PacketFactory.moveOrbDisplay(eq(player), anyInt(), any(), any()), times(ORBS * 5));
        packets.verify(() -> PacketFactory.teleportEntity(any(), anyInt(), anyDouble(), anyDouble(), anyDouble()),
                never());
    }

    @Test
    void legacyClientsAreStillTeleportedEveryTick() {
        packets.when(() -> PacketFactory.supportsDisplayEntities(player)).thenReturn(false);

        runOneSecond();

        packets.verify(() -> PacketFactory.teleportEntity(eq(player), anyInt(),
                anyDouble(), anyDouble(), anyDouble()), times(ORBS * 20));
    }

    private void runOneSecond() {
        for (int i = 0; i < 20; i++) {
            tick.run();
        }
    }
}
