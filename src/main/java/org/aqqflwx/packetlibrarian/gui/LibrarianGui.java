package org.aqqflwx.packetlibrarian.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Marker for all plugin menus. {@link GuiClickListener} recognizes plugin
 * inventories by this holder type — no title matching, no metadata.
 */
public interface LibrarianGui extends InventoryHolder {

    /** Handles a click on the top inventory; the event is already cancelled. */
    void handleClick(@NotNull Player player, int slot, @NotNull ClickType clickType);
}
