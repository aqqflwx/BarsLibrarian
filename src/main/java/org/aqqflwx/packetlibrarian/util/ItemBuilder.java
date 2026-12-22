package org.aqqflwx.packetlibrarian.util;

import com.google.common.collect.ArrayListMultimap;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Fluent {@link ItemStack} builder; all strings are rendered through MiniMessage. */
public class ItemBuilder {

    private final ItemStack itemStack;
    private final ItemMeta meta;

    public ItemBuilder(@NotNull Material material) {
        this.itemStack = new ItemStack(material);
        this.meta = itemStack.getItemMeta();
    }

    public ItemBuilder(@NotNull ItemStack itemStack) {
        this.itemStack = itemStack.clone();
        this.meta = this.itemStack.getItemMeta();
    }

    public @NotNull ItemBuilder name(@NotNull String name) {
        meta.displayName(ColorUtil.parse(name));
        return this;
    }

    public @NotNull ItemBuilder lore(@NotNull String... lines) {
        return lore(List.of(lines));
    }

    public @NotNull ItemBuilder lore(@NotNull List<String> lines) {
        meta.lore(lines.stream().map(ColorUtil::parse).toList());
        return this;
    }

    public @NotNull ItemBuilder hideFlags() {
        meta.addItemFlags(ItemFlag.values());
        return this;
    }

    /** An empty modifier map suppresses the default attribute tooltip on 1.21+. */
    public @NotNull ItemBuilder clearAttributes() {
        meta.setAttributeModifiers(ArrayListMultimap.create());
        return this;
    }

    public @NotNull ItemStack build() {
        itemStack.setItemMeta(meta);
        return itemStack;
    }
}
