package org.aqqflwx.packetlibrarian.gui;

import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Order in which menu slots are revealed: rings spreading from the inventory center. */
@UtilityClass
class SlotWaves {

    /** Groups slots into rings by distance from the inventory center. */
    static @NotNull List<List<Integer>> compute(@NotNull Set<Integer> slots, int inventorySize) {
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
