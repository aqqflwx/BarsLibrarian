package org.aqqflwx.packetlibrarian.gui;

import org.aqqflwx.packetlibrarian.npc.NpcInteractListener;
import org.aqqflwx.packetlibrarian.shop.PurchaseService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Routes inventory events to the open {@link LibrarianGui} and cleans up per-player state. */
public class GuiClickListener implements Listener {

    private final JavaPlugin plugin;
    private final GuiManager guiManager;
    private final PurchaseService purchaseService;
    private final NpcInteractListener npcInteractListener;

    public GuiClickListener(@NotNull JavaPlugin plugin,
                            @NotNull GuiManager guiManager,
                            @NotNull PurchaseService purchaseService,
                            @NotNull NpcInteractListener npcInteractListener) {
        this.plugin = plugin;
        this.guiManager = guiManager;
        this.purchaseService = purchaseService;
        this.npcInteractListener = npcInteractListener;
    }

    @EventHandler
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof LibrarianGui gui)) {
            return;
        }

        // Cancel everything, including clicks in the player's own inventory,
        // so items cannot be shift-clicked into the menu
        event.setCancelled(true);

        if (event.getClickedInventory() != event.getInventory()) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Cancelled clicks may leave ghost items on the client — resync next tick
        Bukkit.getScheduler().runTask(plugin, player::updateInventory);

        if (!guiManager.isPlayerNearNpc(player)) {
            guiManager.closeMenu(player);
            return;
        }

        gui.handleClick(player, event.getRawSlot(), event.getClick());
    }

    @EventHandler
    public void onInventoryDrag(@NotNull InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof LibrarianGui) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        guiManager.removePlayer(uuid);
        purchaseService.removeCooldown(uuid);
        npcInteractListener.removeCooldown(uuid);
    }
}
