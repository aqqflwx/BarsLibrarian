package org.aqqflwx.packetlibrarian.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookDefinitionTest {

    @Test
    void readsOnePricePerLevel() {
        YamlConfiguration book = new YamlConfiguration();
        book.set("price-1", 3000);
        book.set("price-2", 4500.5);

        assertEquals(Map.of(1, 3000.0, 2, 4500.5), BookDefinition.readPrices(book, 2));
    }

    @Test
    void rejectsBookWithMissingPrice() {
        YamlConfiguration book = new YamlConfiguration();
        book.set("price-1", 3000);

        Exception e = assertThrows(IllegalArgumentException.class, () -> BookDefinition.readPrices(book, 2));
        assertTrue(e.getMessage().contains("price-2"));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void rejectsUnusablePrices(double price) {
        YamlConfiguration book = new YamlConfiguration();
        book.set("price-1", price);

        assertThrows(IllegalArgumentException.class, () -> BookDefinition.readPrices(book, 1));
    }

    @Test
    void neverSellsAnUnknownLevel() {
        BookDefinition book = book(2, Map.of(1, 3000.0, 2, 4500.0));

        assertEquals(4500.0, book.price(2));
        assertThrows(IllegalArgumentException.class, () -> book.price(3));
    }

    @Test
    void knowsWhetherLevelCanBeSwitched() {
        assertFalse(book(1, Map.of(1, 1.0)).hasMultipleLevels());
        assertTrue(book(2, Map.of(1, 1.0, 2, 2.0)).hasMultipleLevels());
    }

    /** The enchantment is left out: it needs a running server registry and does not affect prices. */
    private static BookDefinition book(int maxLevel, Map<Integer, Double> prices) {
        return new BookDefinition("test", null, "Test", 0, maxLevel, prices, List.of());
    }
}
