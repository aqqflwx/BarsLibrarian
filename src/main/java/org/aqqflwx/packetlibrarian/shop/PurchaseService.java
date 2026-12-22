package org.aqqflwx.packetlibrarian.shop;

import lombok.RequiredArgsConstructor;
import net.milkbowl.vault.economy.Economy;
import org.aqqflwx.packetlibrarian.config.BookDefinition;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.aqqflwx.packetlibrarian.util.SoundUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Handles the full purchase flow: cooldown, checks, withdrawal, delivery, logging. */
@RequiredArgsConstructor
public class PurchaseService {

    /** Guards against double-click purchases racing each other. */
    private static final long PURCHASE_COOLDOWN_MS = 500L;

    private final @NotNull Economy economy;
    private final @NotNull MainConfig config;
    private final @NotNull PurchaseLogger purchaseLogger;

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public void purchase(@NotNull Player player, @NotNull BookDefinition book, int level) {
        if (isOnCooldown(player.getUniqueId())) {
            return;
        }

        double price = book.price(level);

        if (player.getInventory().firstEmpty() == -1) {
            deny(player, config.getMsgInventoryFull());
            return;
        }

        // Explicit balance check first: some economy plugins allow going negative
        if (!canAfford(player, price)
                || !economy.withdrawPlayer(player, price).transactionSuccess()) {
            deny(player, config.getMsgNoMoney().replace("{price}", ColorUtil.formatPrice(price)));
            return;
        }

        giveBook(player, book, level);

        purchaseLogger.log(player.getName(), player.getUniqueId(),
                book.enchantment().getKey().getKey(), level, price, economy.getBalance(player));

        String bookName = book.hasMultipleLevels()
                ? book.enchantmentName() + " " + ColorUtil.toRoman(level)
                : book.enchantmentName();
        player.sendMessage(ColorUtil.parse(config.getMsgPurchaseSuccess()
                .replace("{book}", bookName)
                .replace("{price}", ColorUtil.formatPrice(price))));
        SoundUtil.playSound(player, config.getSoundPurchaseSuccess());
    }

    public boolean canAfford(@NotNull Player player, double price) {
        return economy.has(player, price);
    }

    public void removeCooldown(@NotNull UUID uuid) {
        cooldowns.remove(uuid);
    }

    private boolean isOnCooldown(@NotNull UUID uuid) {
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(uuid);
        if (last != null && now - last < PURCHASE_COOLDOWN_MS) {
            return true;
        }
        cooldowns.put(uuid, now);
        return false;
    }

    private void giveBook(@NotNull Player player, @NotNull BookDefinition book, int level) {
        ItemStack item = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) item.getItemMeta();
        meta.addStoredEnchant(book.enchantment(), level, true);
        item.setItemMeta(meta);

        // A free slot was verified, but another plugin could have filled it — drop leftovers
        player.getInventory().addItem(item).values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    private void deny(@NotNull Player player, @NotNull String message) {
        player.sendMessage(ColorUtil.parse(message));
        SoundUtil.playSound(player, config.getSoundPurchaseError());
    }
}
