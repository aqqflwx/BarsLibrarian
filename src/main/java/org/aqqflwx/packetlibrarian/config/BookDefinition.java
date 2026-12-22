package org.aqqflwx.packetlibrarian.config;

import lombok.Builder;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.NotNull;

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

    public double price(int level) {
        return prices.getOrDefault(level, prices.getOrDefault(1, 0.0));
    }

    public boolean hasMultipleLevels() {
        return maxLevel > 1;
    }
}
