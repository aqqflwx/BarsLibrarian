package org.aqqflwx.packetlibrarian.gui;

import org.aqqflwx.packetlibrarian.config.CategoryDefinition;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/** Root menu: one icon per category plus info and exit buttons. */
public class MainMenuGui extends AbstractAnimatedGui {

    private final Map<Integer, String> slotToCategory = new HashMap<>();
    private final int infoSlot;
    private final int exitSlot;

    public MainMenuGui(@NotNull GuiManager guiManager) {
        super(guiManager, guiManager.getConfig().getMainMenuSize(), guiManager.getConfig().getMainMenuTitle());
        MainConfig config = guiManager.getConfig();

        this.infoSlot = config.getMainMenuInfoSlot();
        this.exitSlot = config.getMainMenuExitSlot();

        addPanes(config.getMainMenuLimeSlots(), config.getMainMenuGreenSlots());
        pendingItems.put(infoSlot, guiManager.getInfoItem());

        for (CategoryDefinition category : config.getCategories()) {
            pendingItems.put(category.mainMenuSlot(), new ItemBuilder(category.icon())
                    .name(category.displayName())
                    .lore(category.lore())
                    .hideFlags()
                    .clearAttributes()
                    .build());
            slotToCategory.put(category.mainMenuSlot(), category.key());
        }

        pendingItems.put(exitSlot, guiManager.getExitButton());
    }

    @Override
    protected void onClick(@NotNull Player player, int slot, @NotNull ClickType clickType) {
        String categoryKey = slotToCategory.get(slot);
        if (categoryKey != null) {
            guiManager.openCategory(player, categoryKey);
            return;
        }
        if (slot == infoSlot) {
            guiManager.openInfo(player);
        } else if (slot == exitSlot) {
            guiManager.closeMenu(player);
        }
    }
}
