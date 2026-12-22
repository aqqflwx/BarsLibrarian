package org.aqqflwx.packetlibrarian.config;

import lombok.Builder;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A purchasable enchanted book within a category. */
@Builder
public record BookDefinition(@NotNull String key,
                             @NotNull Enchantment enchantment,
                             @NotNull String enchantmentName,
                             int slot,
                             int maxLevel,
                             @NotNull Map<Integer, Double> prices,
                             @NotNull List<String> description) {

    /**
     * Reads {@code price-1} … {@code price-N}.
     *
     * @throws IllegalArgumentException if any level has no positive price
     */
    static @NotNull Map<Integer, Double> readPrices(@NotNull ConfigurationSection book, int maxLevel) {
        Map<Integer, Double> prices = new HashMap<>();
        for (int level = 1; level <= maxLevel; level++) {
            double price = book.getDouble("price-" + level, 0);
            if (!(price > 0) || Double.isInfinite(price)) {
                throw new IllegalArgumentException("'price-" + level + "' is missing or not positive");
            }
            prices.put(level, price);
        }
        return Map.copyOf(prices);
    }

    public double price(int level) {
        Double price = prices.get(level);
        if (price == null) {
            throw new IllegalArgumentException("Book '" + key + "' has no price for level " + level);
        }
        return price;
    }

    public boolean hasMultipleLevels() {
        return maxLevel > 1;
    }
}
