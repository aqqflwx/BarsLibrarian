package org.aqqflwx.packetlibrarian.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LayoutValidatorTest {

    private final LayoutValidator layout = new LayoutValidator(Logger.getAnonymousLogger());

    @ParameterizedTest
    @ValueSource(ints = {9, 27, 45, 54})
    void keepsValidSizes(int size) {
        assertEquals(size, layout.size(size, "size"));
    }

    @ParameterizedTest
    @ValueSource(ints = {-9, 0, 10, 63})
    void replacesSizesBukkitRejects(int size) {
        assertEquals(54, layout.size(size, "size"));
    }

    @Test
    void dropsSlotsOutsideTheMenu() {
        assertEquals(44, layout.slot(44, 45, "slot"));
        assertEquals(LayoutValidator.NO_SLOT, layout.slot(45, 45, "slot"));
        assertEquals(LayoutValidator.NO_SLOT, layout.slot(-3, 45, "slot"));
        assertEquals(List.of(0, 8), layout.slots(List.of(0, 8, 9), 9, "slots"));
    }
}
