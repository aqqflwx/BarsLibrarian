package org.aqqflwx.packetlibrarian.util;

import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorUtilTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"0|0", "999|999", "4500|4,500", "1234567|1,234,567", "99.5|100"})
    void formatsPrices(double price, String expected) {
        assertEquals(expected, ColorUtil.formatPrice(price));
    }

    @ParameterizedTest
    @CsvSource({"1,I", "2,II", "3,III", "4,IV", "5,V", "6,VI", "7,VII", "8,VIII", "9,IX", "10,X", "11,11"})
    void convertsLevelsToRoman(int level, String expected) {
        assertEquals(expected, ColorUtil.toRoman(level));
    }

    @Test
    void parsesLegacyHexColors() {
        TextComponent text = (TextComponent) ColorUtil.parseLegacy("&#FFD700Книга");

        assertEquals("Книга", text.content());
        assertEquals(TextColor.color(0xFFD700), text.color());
    }
}
