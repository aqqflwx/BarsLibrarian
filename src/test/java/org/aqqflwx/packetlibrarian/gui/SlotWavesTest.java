package org.aqqflwx.packetlibrarian.gui;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlotWavesTest {

    @Test
    void revealsEverySlotExactlyOnce() {
        Set<Integer> slots = IntStream.range(0, 54).boxed().collect(Collectors.toSet());

        List<Integer> revealed = SlotWaves.compute(slots, 54).stream().flatMap(List::stream).toList();

        assertEquals(slots.size(), revealed.size());
        assertEquals(slots, new HashSet<>(revealed));
    }

    @Test
    void spreadsFromTheCenter() {
        // 3 rows: slot 13 is the exact center, 12 and 14 are next to it, 0 is a corner
        assertEquals(List.of(List.of(13), List.of(12, 14), List.of(0)),
                SlotWaves.compute(Set.of(0, 12, 13, 14), 27).stream()
                        .map(wave -> wave.stream().sorted().toList()).toList());
    }

    @Test
    void laterWavesAreNeverCloserToTheCenter() {
        Set<Integer> slots = IntStream.range(0, 45).boxed().collect(Collectors.toSet());
        double previousFarthest = 0;
        for (List<Integer> wave : SlotWaves.compute(slots, 45)) {
            assertTrue(wave.stream().mapToDouble(SlotWavesTest::distanceIn5Rows).min().orElseThrow() >= previousFarthest);
            previousFarthest = wave.stream().mapToDouble(SlotWavesTest::distanceIn5Rows).max().orElseThrow();
        }
    }

    @Test
    void emptyMenuHasNoWaves() {
        assertEquals(List.of(), SlotWaves.compute(Set.of(), 54));
    }

    private static double distanceIn5Rows(int slot) {
        return Math.hypot(slot / 9 - 2, slot % 9 - 4);
    }
}
