package org.aqqflwx.packetlibrarian.gui;

import org.aqqflwx.packetlibrarian.config.BookDefinition;
import org.aqqflwx.packetlibrarian.config.CategoryDefinition;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.shop.PurchaseService;
import org.aqqflwx.packetlibrarian.util.ColorUtil;
import org.aqqflwx.packetlibrarian.util.ItemBuilder;
import org.aqqflwx.packetlibrarian.util.SoundUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Category sub-menu with purchasable books. Built per player: lore lines
 * (affordability hints) and the selected level are viewer-specific.
 */
public class CategoryGui extends AbstractAnimatedGui {

    private final PurchaseService purchaseService;
    private final CategoryDefinition category;
    private final Player player;
    private final Map<Integer, BookDefinition> slotToBook = new HashMap<>();
    private final Map<Integer, Integer> slotToLevel = new HashMap<>();

    public CategoryGui(@NotNull GuiManager guiManager,
                       @NotNull CategoryDefinition category,
                       @NotNull Player player) {
        super(guiManager, category.size(), category.title());
        this.purchaseService = guiManager.getPurchaseService();
        this.category = category;
        this.player = player;

        addPanes(category.limeSlots(), category.greenSlots());

        pendingItems.put(category.iconSlot(), new ItemBuilder(category.icon())
                .name(category.displayName().strip())
                .hideFlags()
                .clearAttributes()
                .build());
        pendingItems.put(category.infoSlot(), guiManager.getInfoItem());
        pendingItems.put(category.backSlot(), guiManager.getBackButton());

        for (BookDefinition book : category.books()) {
            slotToBook.put(book.slot(), book);
            slotToLevel.put(book.slot(), 1);
            pendingItems.put(book.slot(), buildBookItem(book, 1));
        }
    }

    @Override
    protected void onClick(@NotNull Player player, int slot, @NotNull ClickType clickType) {
        if (slot == category.backSlot()) {
            guiManager.openMainMenu(player);
            return;
        }
        if (slot == category.infoSlot()) {
            guiManager.openInfo(player);
            return;
        }

        BookDefinition book = slotToBook.get(slot);
        if (book == null) {
            return;
        }

        if (clickType == ClickType.DROP) {
            toggleLevel(player, book, slot);
        } else if (clickType == ClickType.LEFT || clickType == ClickType.RIGHT) {
            purchaseService.purchase(player, book, slotToLevel.get(slot));
            refreshBooks(); // balance changed — affordability hints may differ on every book
        }
    }

    private void toggleLevel(@NotNull Player player, @NotNull BookDefinition book, int slot) {
        if (!book.hasMultipleLevels() || !guiManager.canToggleLevel(player)) {
            return;
        }
        int nextLevel = slotToLevel.get(slot) % book.maxLevel() + 1;
        slotToLevel.put(slot, nextLevel);
        getInventory().setItem(slot, buildBookItem(book, nextLevel));
        SoundUtil.playSound(player, guiManager.getConfig().getSoundLevelToggle());
    }

    private void refreshBooks() {
        slotToBook.forEach((slot, book) ->
                getInventory().setItem(slot, buildBookItem(book, slotToLevel.get(slot))));
    }

    private @NotNull ItemStack buildBookItem(@NotNull BookDefinition book, int level) {
        MainConfig config = guiManager.getConfig();
        double price = book.price(level);

        boolean singleLevel = !book.hasMultipleLevels();
        String roman = ColorUtil.toRoman(level);
        String formattedPrice = ColorUtil.formatPrice(price);

        String name = applyPlaceholders(
                singleLevel ? config.getBookTemplateSingleLevelName() : config.getBookTemplateName(),
                book, roman, formattedPrice);

        List<String> templateLore = singleLevel
                ? config.getBookTemplateSingleLevelLore()
                : config.getBookTemplateLore();

        List<String> lore = new ArrayList<>();
        for (String line : templateLore) {
            if (line.contains("{description}")) {
                lore.addAll(book.description());
            } else {
                lore.add(applyPlaceholders(line, book, roman, formattedPrice));
            }
        }

        lore.add(purchaseService.canAfford(player, price)
                ? config.getBookTemplateLoreCanAfford()
                : config.getBookTemplateLoreNoMoney());
        if (book.hasMultipleLevels()) {
            lore.add(config.getBookTemplateLoreToggleLevel());
        }
        lore.add("");

        return new ItemBuilder(Material.ENCHANTED_BOOK)
                .name(name)
                .lore(lore)
                .build();
    }

    private static @NotNull String applyPlaceholders(@NotNull String template,
                                                     @NotNull BookDefinition book,
                                                     @NotNull String roman,
                                                     @NotNull String price) {
        return template
                .replace("{enchantment}", book.enchantmentName())
                .replace("{level}", roman)
                .replace("{price}", price);
    }
}
