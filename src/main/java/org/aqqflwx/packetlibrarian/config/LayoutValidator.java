package org.aqqflwx.packetlibrarian.config;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.logging.Logger;

/** Reports menu sizes and slots that Bukkit would reject and replaces them with safe values. */
@RequiredArgsConstructor
final class LayoutValidator {

    /** Stands in for an unusable slot; menus do not place anything there. */
    static final int NO_SLOT = -1;

    private static final int ROW = 9;
    private static final int MAX_SIZE = 6 * ROW;

    private final @NotNull Logger logger;

    int size(int size, @NotNull String path) {
        if (size >= ROW && size <= MAX_SIZE && size % ROW == 0) {
            return size;
        }
        logger.warning("Invalid menu size " + size + " at '" + path
                + "', must be a multiple of 9 up to 54; using " + MAX_SIZE);
        return MAX_SIZE;
    }

    int slot(int slot, int menuSize, @NotNull String path) {
        if (slot >= 0 && slot < menuSize) {
            return slot;
        }
        logger.warning("Slot " + slot + " at '" + path + "' is outside the menu (0-"
                + (menuSize - 1) + "), skipping");
        return NO_SLOT;
    }

    @NotNull List<Integer> slots(@NotNull List<Integer> slots, int menuSize, @NotNull String path) {
        return slots.stream().filter(slot -> slot(slot, menuSize, path) != NO_SLOT).toList();
    }
}
