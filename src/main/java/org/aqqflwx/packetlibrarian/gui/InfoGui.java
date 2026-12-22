package org.aqqflwx.packetlibrarian.gui;

import org.aqqflwx.packetlibrarian.config.InfoItemDefinition;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

/** Static "how it works" menu; the only interactive slot is the back button. */
public class InfoGui extends AbstractAnimatedGui {

    private final int backSlot;

    public InfoGui(@NotNull GuiManager guiManager) {
        super(guiManager, guiManager.getConfig().getInfoSize(), guiManager.getConfig().getInfoTitle());
        MainConfig config = guiManager.getConfig();
        this.backSlot = config.getInfoBackSlot();

        addPanes(config.getInfoLimeSlots(), config.getInfoGreenSlots());

        for (InfoItemDefinition item : config.getInfoItems()) {
            pendingItems.put(item.slot(), new ItemBuilder(item.icon())
                    .name(item.displayName())
                    .lore(item.lore())
                    .hideFlags()
                    .clearAttributes()
                    .build());
        }

        pendingItems.put(backSlot, guiManager.getBackButton());
    }

    @Override
    protected void onClick(@NotNull Player player, int slot, @NotNull ClickType clickType) {
        if (slot == backSlot) {
            guiManager.openMainMenu(player);
        }
    }
}
