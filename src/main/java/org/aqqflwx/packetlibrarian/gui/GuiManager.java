package org.aqqflwx.packetlibrarian.gui;

import lombok.Getter;
import org.aqqflwx.packetlibrarian.config.CategoryDefinition;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.shop.PurchaseService;
import org.aqqflwx.packetlibrarian.util.HeadUtil;
import org.aqqflwx.packetlibrarian.util.ItemBuilder;
import org.aqqflwx.packetlibrarian.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Creates and opens menus, caches shared button items, tracks per-player shop state. */
public class GuiManager {

    private final JavaPlugin plugin;
    @Getter private final MainConfig config;
    @Getter private final PurchaseService purchaseService;

    @Getter private ItemStack exitButton;
    @Getter private ItemStack backButton;
    @Getter private ItemStack infoItem;

    /** NPC the player is currently shopping at — the anchor for the distance check. */
    private final Map<UUID, Location> playerNpcLocations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> toggleCooldowns = new ConcurrentHashMap<>();

    public GuiManager(@NotNull JavaPlugin plugin,
                      @NotNull MainConfig config,
                      @NotNull PurchaseService purchaseService) {
        this.plugin = plugin;
        this.config = config;
        this.purchaseService = purchaseService;
        rebuildCache();
    }

    /** Re-creates the shared button items; call after a config reload. */
    public void rebuildCache() {
        String exitTexture = config.getMainMenuExitTexture();
        exitButton = new ItemBuilder(HeadUtil.createHead(exitTexture))
                .name(config.getButtonCloseName())
                .build();

        backButton = new ItemBuilder(HeadUtil.createHead(exitTexture))
                .name(config.getButtonBackName())
                .lore(config.getButtonBackLore())
                .build();

        infoItem = new ItemBuilder(config.getInfoItemIcon())
                .name(config.getInfoItemDisplayName())
                .lore(config.getInfoItemLore())
                .hideFlags()
                .clearAttributes()
                .build();
    }

    public void openMainMenu(@NotNull Player player, @NotNull Location npcLocation) {
        playerNpcLocations.put(player.getUniqueId(), npcLocation);
        open(player, new MainMenuGui(this), config.getSoundOpenMenu());
    }

    /** Back navigation: re-opens the main menu keeping the stored NPC anchor. */
    public void openMainMenu(@NotNull Player player) {
        runAfterClick(player, () -> open(player, new MainMenuGui(this), config.getSoundClickBack()));
    }

    public void openCategory(@NotNull Player player, @NotNull String categoryKey) {
        runAfterClick(player, () -> {
            CategoryDefinition category = config.getCategory(categoryKey);
            if (category != null) {
                open(player, new CategoryGui(this, category, player), config.getSoundClickCategory());
            }
        });
    }

    public void openInfo(@NotNull Player player) {
        runAfterClick(player, () -> open(player, new InfoGui(this), config.getSoundClickCategory()));
    }

    public void closeMenu(@NotNull Player player) {
        runAfterClick(player, player::closeInventory);
    }

    /**
     * Bukkit forbids opening or closing inventories inside InventoryClickEvent, so the
     * change waits for the next tick. It is dropped if the player has left or is no longer
     * in the menu they clicked, which also collapses double clicks into one transition.
     */
    private void runAfterClick(@NotNull Player player, @NotNull Runnable action) {
        InventoryHolder clickedMenu = openMenuOf(player);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && openMenuOf(player) == clickedMenu) {
                action.run();
            }
        });
    }

    private static @Nullable InventoryHolder openMenuOf(@NotNull Player player) {
        return player.getOpenInventory().getTopInventory().getHolder();
    }

    private void open(@NotNull Player player, @NotNull AbstractAnimatedGui gui, @NotNull String soundKey) {
        gui.open(player, plugin);
        SoundUtil.playSound(player, soundKey);
    }

    /** Rate-limits the Q (drop) level switch to keep item rebuild spam in check. */
    public boolean canToggleLevel(@NotNull Player player) {
        long now = System.currentTimeMillis();
        Long last = toggleCooldowns.get(player.getUniqueId());
        if (last != null && now - last < config.getLevelToggleCooldownMs()) {
            return false;
        }
        toggleCooldowns.put(player.getUniqueId(), now);
        return true;
    }

    /**
     * True while the player stays within interaction range of the NPC they
     * opened the menu at. Players without an anchor are not restricted.
     */
    public boolean isPlayerNearNpc(@NotNull Player player) {
        Location npcLoc = playerNpcLocations.get(player.getUniqueId());
        if (npcLoc == null) {
            return true;
        }
        if (!player.getWorld().equals(npcLoc.getWorld())) {
            return false;
        }
        double maxDist = config.getInteractionDistance();
        return player.getLocation().distanceSquared(npcLoc) <= maxDist * maxDist;
    }

    public void removePlayer(@NotNull UUID playerId) {
        playerNpcLocations.remove(playerId);
        toggleCooldowns.remove(playerId);
    }

    /** Closes every plugin menu at once; used before reload and on disable, never from a click. */
    public void closeAllGuis() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (openMenuOf(player) instanceof LibrarianGui) {
                player.closeInventory();
            }
        }
    }
}
