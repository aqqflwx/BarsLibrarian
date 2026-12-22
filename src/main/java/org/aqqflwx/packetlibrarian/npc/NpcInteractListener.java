package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import org.aqqflwx.packetlibrarian.Permissions;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Intercepts clicks on virtual NPC entities. Packets arrive on a netty thread, where
 * only the NPC lookup and the cooldown happen; everything that touches the Bukkit API
 * (permission, distance, opening the GUI) runs on the main thread.
 */
public class NpcInteractListener extends PacketListenerAbstract {

    private static final long OPEN_COOLDOWN_MS = 600L;

    private final JavaPlugin plugin;
    private final NpcManager npcManager;
    private final MainConfig config;
    private final BiConsumer<Player, Location> openGuiHandler;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public NpcInteractListener(@NotNull JavaPlugin plugin,
                               @NotNull NpcManager npcManager,
                               @NotNull MainConfig config,
                               @NotNull BiConsumer<Player, Location> openGuiHandler) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
        this.npcManager = npcManager;
        this.config = config;
        this.openGuiHandler = openGuiHandler;
    }

    @Override
    public void onPacketReceive(@NotNull PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }

        WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
        LibrarianNpc npc = npcManager.getNpcByEntityId(wrapper.getEntityId());
        if (npc == null) {
            return;
        }

        // The entity does not exist server-side — never let the server process this packet
        event.setCancelled(true);

        // The client sends both INTERACT and INTERACT_AT for one click — handle only INTERACT
        if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.INTERACT) {
            return;
        }

        UUID uuid = event.getUser().getUUID();
        if (uuid == null || isOnCooldown(uuid)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> openGui(uuid, npc));
    }

    private void openGui(@NotNull UUID uuid, @NotNull LibrarianNpc npc) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.hasPermission(Permissions.USE)) {
            return;
        }
        // The NPC may have been removed between the click and this tick
        if (npcManager.getNpcByEntityId(npc.getEntityId()) != npc) {
            return;
        }

        Location playerLoc = player.getLocation();
        Location npcLoc = npc.getLocation();
        if (!playerLoc.getWorld().equals(npcLoc.getWorld())) {
            return;
        }
        double maxDist = config.getInteractionDistance();
        if (playerLoc.distanceSquared(npcLoc) > maxDist * maxDist) {
            return;
        }

        openGuiHandler.accept(player, npcLoc);
    }

    public void removeCooldown(@NotNull UUID uuid) {
        cooldowns.remove(uuid);
    }

    private boolean isOnCooldown(@NotNull UUID uuid) {
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(uuid);
        if (last != null && now - last < OPEN_COOLDOWN_MS) {
            return true;
        }
        cooldowns.put(uuid, now);
        return false;
    }
}
