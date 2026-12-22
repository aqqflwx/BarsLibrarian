package org.aqqflwx.packetlibrarian.gui;

import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.aqqflwx.packetlibrarian.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Base for all plugin menus. Subclasses {@link #place} items in their
 * constructor; on open the items are revealed in waves radiating from the
 * inventory center. Clicks are ignored until the reveal finishes.
 */
abstract class AbstractAnimatedGui implements LibrarianGui {

    private static final long WAVE_DELAY_TICKS = 1L;
    private static final long WAVE_PERIOD_TICKS = 2L;

    protected final GuiManager guiManager;
    private final Map<Integer, ItemStack> pendingItems = new LinkedHashMap<>();
    private final Inventory inventory;
    private volatile boolean animating = true;

    protected AbstractAnimatedGui(@NotNull GuiManager guiManager, int size, @NotNull String title) {
        this.guiManager = guiManager;
        this.inventory = Bukkit.createInventory(this, size, ColorUtil.parse(title));
    }

    /** Queues an item for the reveal; the config marks unusable slots as negative. */
    protected void place(int slot, @NotNull ItemStack item) {
        if (slot >= 0) {
            pendingItems.put(slot, item);
        }
    }

    /** Decorative glass frame shared by every menu layout. */
    protected void addPanes(@NotNull List<Integer> limeSlots, @NotNull List<Integer> greenSlots) {
        ItemStack lime = new ItemBuilder(Material.LIME_STAINED_GLASS_PANE).name(" ").build();
        ItemStack green = new ItemBuilder(Material.GREEN_STAINED_GLASS_PANE).name(" ").build();
        limeSlots.forEach(slot -> place(slot, lime));
        greenSlots.forEach(slot -> place(slot, green));
    }

    /** Opens the (still empty) inventory and starts the reveal animation. */
    void open(@NotNull Player player, @NotNull JavaPlugin plugin) {
        player.openInventory(inventory);
        playAnimation(player, plugin);
    }

    private void playAnimation(@NotNull Player player, @NotNull JavaPlugin plugin) {
        List<List<Integer>> waves = computeWaves(pendingItems.keySet(), inventory.getSize());
        new BukkitRunnable() {
            private int wave = 0;

            @Override
            public void run() {
                // Stop if the player left or switched to another inventory mid-reveal
                if (!player.isOnline()
                        || player.getOpenInventory().getTopInventory().getHolder() != AbstractAnimatedGui.this
                        || wave >= waves.size()) {
                    finish();
                    return;
                }

                for (int slot : waves.get(wave)) {
                    inventory.setItem(slot, pendingItems.get(slot));
                }
                if (++wave >= waves.size()) {
                    finish();
                }
            }

            private void finish() {
                animating = false;
                cancel();
            }
        }.runTaskTimer(plugin, WAVE_DELAY_TICKS, WAVE_PERIOD_TICKS);
    }

    @Override
    public final void handleClick(@NotNull Player player, int slot, @NotNull ClickType clickType) {
        if (animating) {
            return;
        }
        onClick(player, slot, clickType);
    }

    /** Invoked for top-inventory clicks once the reveal animation is done. */
    protected abstract void onClick(@NotNull Player player, int slot, @NotNull ClickType clickType);

    @Override
    public final @NotNull Inventory getInventory() {
        return inventory;
    }

    /** Groups slots into rings by distance from the inventory center. */
    private static @NotNull List<List<Integer>> computeWaves(@NotNull Set<Integer> slots, int inventorySize) {
        int rows = inventorySize / 9;
        double centerRow = (rows - 1) / 2.0;
        double centerCol = 4.0;

        Map<Integer, Double> distances = new HashMap<>();
        for (int slot : slots) {
            double dRow = slot / 9 - centerRow;
            double dCol = slot % 9 - centerCol;
            distances.put(slot, Math.sqrt(dRow * dRow + dCol * dCol));
        }

        List<Integer> sorted = new ArrayList<>(slots);
        sorted.sort(Comparator.comparingDouble(distances::get));

        List<List<Integer>> waves = new ArrayList<>();
        List<Integer> currentWave = new ArrayList<>();
        double ringEnd = 1.0;

        for (int slot : sorted) {
            double dist = distances.get(slot);
            if (dist >= ringEnd && !currentWave.isEmpty()) {
                waves.add(currentWave);
                currentWave = new ArrayList<>();
                ringEnd = Math.floor(dist) + 1.0;
            }
            currentWave.add(slot);
        }
        if (!currentWave.isEmpty()) {
            waves.add(currentWave);
        }
        return waves;
    }
}
