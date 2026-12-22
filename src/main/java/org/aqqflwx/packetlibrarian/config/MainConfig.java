package org.aqqflwx.packetlibrarian.config;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Typed snapshot of config.yml, rebuilt atomically on {@link #reload()}.
 * Missing keys fall back to the defaults bundled in the jar — Bukkit merges
 * them automatically, so code-level defaults stay minimal.
 */
@Getter
public class MainConfig {

    private static final int DEFAULT_PLATE_BACKGROUND = 0xC0101010;

    @Getter(AccessLevel.NONE)
    private final JavaPlugin plugin;

    // NPC
    private double interactionDistance;

    // Hover plate (TextDisplay above the NPC)
    private List<String> plateLines;
    private int plateBgColor;
    private boolean plateShadow;
    private boolean plateSeeThrough;
    private float plateScale;
    private double plateYOffset;
    private double plateViewDistance;

    // Orbiting book entities
    private boolean orbsEnabled;
    private int orbsCount;
    private double orbsRadius;
    private double orbsSpeed;
    private double orbsYOffset;
    private double orbsViewDistance;

    // Main menu
    private String mainMenuTitle;
    private int mainMenuSize;
    private int mainMenuInfoSlot;
    private int mainMenuExitSlot;
    private String mainMenuExitTexture;
    private List<Integer> mainMenuLimeSlots;
    private List<Integer> mainMenuGreenSlots;

    // Shared navigation buttons
    private String buttonCloseName;
    private String buttonBackName;
    private List<String> buttonBackLore;

    // "How it works" button
    private Material infoItemIcon;
    private String infoItemDisplayName;
    private List<String> infoItemLore;

    // Info menu
    private String infoTitle;
    private int infoSize;
    private int infoBackSlot;
    private List<Integer> infoLimeSlots;
    private List<Integer> infoGreenSlots;
    private List<InfoItemDefinition> infoItems;

    // Book item template
    private String bookTemplateName;
    private List<String> bookTemplateLore;
    private String bookTemplateSingleLevelName;
    private List<String> bookTemplateSingleLevelLore;
    private String bookTemplateLoreCanAfford;
    private String bookTemplateLoreNoMoney;
    private String bookTemplateLoreToggleLevel;

    // Mechanics
    private long levelToggleCooldownMs;

    // Messages
    private String msgPurchaseSuccess;
    private String msgNoMoney;
    private String msgInventoryFull;
    private String msgNpcSpawned;
    private String msgNpcRemoved;
    private String msgNpcNoneNearby;
    private String msgNpcListEmpty;
    private String msgNpcListHeader;
    private String msgNpcListEntry;
    private String msgConfigReloaded;
    private String msgNoPermission;

    // Sounds
    private String soundOpenMenu;
    private String soundPurchaseSuccess;
    private String soundPurchaseError;
    private String soundClickCategory;
    private String soundClickBack;
    private String soundLevelToggle;

    // Logging
    private boolean loggingEnabled;
    private int retentionDays;

    // Categories
    private List<CategoryDefinition> categories;
    @Getter(AccessLevel.NONE)
    private Map<String, CategoryDefinition> categoryByKey;

    public MainConfig(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        loadNpc(cfg);
        loadGui(cfg);
        loadMessages(cfg);
        loadSounds(cfg);

        loggingEnabled = cfg.getBoolean("logging.enabled", true);
        retentionDays = cfg.getInt("logging.retention-days", 7);

        loadCategories(cfg);
    }

    public @Nullable CategoryDefinition getCategory(@NotNull String key) {
        return categoryByKey.get(key);
    }

    private void loadNpc(@NotNull FileConfiguration cfg) {
        interactionDistance = cfg.getDouble("npc.interaction-distance", 5.0);

        plateLines = cfg.getStringList("npc.plate.lines");
        if (plateLines.isEmpty()) {
            plateLines = List.of("&#FFD700📖  &f&nБиблиотекарь");
        }
        plateBgColor = parseArgb(cfg.getString("npc.plate.background-color", "C0101010"));
        plateShadow = cfg.getBoolean("npc.plate.shadow", true);
        plateSeeThrough = cfg.getBoolean("npc.plate.see-through", false);
        plateScale = (float) cfg.getDouble("npc.plate.scale", 0.7);
        plateYOffset = cfg.getDouble("npc.plate.y-offset", 2.3);
        plateViewDistance = cfg.getDouble("npc.plate.view-distance", 32.0);

        orbsEnabled = cfg.getBoolean("npc.orbs.enabled", true);
        orbsCount = Math.clamp(cfg.getInt("npc.orbs.count", 3), 1, 8);
        orbsRadius = cfg.getDouble("npc.orbs.radius", 1.2);
        orbsSpeed = cfg.getDouble("npc.orbs.speed", 3.0);
        orbsYOffset = cfg.getDouble("npc.orbs.y-offset", 1.0);
        orbsViewDistance = cfg.getDouble("npc.orbs.view-distance", 32.0);
    }

    private void loadGui(@NotNull FileConfiguration cfg) {
        mainMenuTitle = cfg.getString("gui.main-menu.title", "Библиотекарь");
        mainMenuSize = cfg.getInt("gui.main-menu.size", 54);
        mainMenuInfoSlot = cfg.getInt("gui.main-menu.info-slot", 4);
        mainMenuExitSlot = cfg.getInt("gui.main-menu.exit-slot", 49);
        mainMenuExitTexture = cfg.getString("gui.main-menu.exit-texture", "");
        mainMenuLimeSlots = cfg.getIntegerList("gui.main-menu.lime-slots");
        mainMenuGreenSlots = cfg.getIntegerList("gui.main-menu.green-slots");

        buttonCloseName = cfg.getString("gui.buttons.close-name", "<#EF5350>✘ Закрыть");
        buttonBackName = cfg.getString("gui.buttons.back-name", "<#81C784>← Назад");
        buttonBackLore = cfg.getStringList("gui.buttons.back-lore");

        infoItemIcon = matchMaterial(cfg.getString("gui.info-item.icon"),
                Material.KNOWLEDGE_BOOK, "gui.info-item.icon");
        infoItemDisplayName = cfg.getString("gui.info-item.display-name", "<yellow>Библиотека знаний");
        infoItemLore = cfg.getStringList("gui.info-item.lore");

        infoTitle = cfg.getString("gui.info.title", "Библиотека знаний");
        infoSize = cfg.getInt("gui.info.size", 54);
        infoBackSlot = cfg.getInt("gui.info.back-slot", 49);
        infoLimeSlots = orDefault(cfg.getIntegerList("gui.info.lime-slots"), mainMenuLimeSlots);
        infoGreenSlots = orDefault(cfg.getIntegerList("gui.info.green-slots"), mainMenuGreenSlots);
        infoItems = loadInfoItems(cfg.getConfigurationSection("gui.info.items"));

        bookTemplateName = cfg.getString("gui.book-template.name", "{enchantment} {level}");
        bookTemplateLore = orDefault(cfg.getStringList("gui.book-template.lore"), List.of("{description}"));
        bookTemplateSingleLevelName = cfg.getString("gui.book-template.single-level-name", bookTemplateName);
        bookTemplateSingleLevelLore = orDefault(cfg.getStringList("gui.book-template.single-level-lore"), bookTemplateLore);
        bookTemplateLoreCanAfford = cfg.getString("gui.book-template.lore-can-afford", "<#4CAF50>▸ ЛКМ/ПКМ — Купить");
        bookTemplateLoreNoMoney = cfg.getString("gui.book-template.lore-no-money", "<#EF5350>✘ Недостаточно средств");
        bookTemplateLoreToggleLevel = cfg.getString("gui.book-template.lore-toggle-level", "<#A5D6A7>▸ Q — Сменить уровень");

        levelToggleCooldownMs = cfg.getLong("gui.level-toggle-cooldown-ms", 350L);
    }

    private void loadMessages(@NotNull FileConfiguration cfg) {
        msgPurchaseSuccess = cfg.getString("messages.purchase-success",
                "<#DDB300>ⓘ <#FCFCE3>Вы приобрели {book} за {price} ⛃");
        msgNoMoney = cfg.getString("messages.purchase-no-money",
                "<#DDB300>ⓘ <#FCFCE3>Недостаточно средств. Нужно: <#FFD54F>{price} ⛃");
        msgInventoryFull = cfg.getString("messages.purchase-inventory-full",
                "<#DDB300>ⓘ <#FCFCE3>Ваш инвентарь переполнен!");
        msgNpcSpawned = cfg.getString("messages.npc-spawned",
                "<#DDB300>ⓘ <#FCFCE3>Библиотекарь создан.");
        msgNpcRemoved = cfg.getString("messages.npc-removed",
                "<#DDB300>ⓘ <#FCFCE3>Библиотекарь удалён.");
        msgNpcNoneNearby = cfg.getString("messages.npc-none-nearby",
                "<#DDB300>ⓘ <#FCFCE3>Рядом нет NPC-Библиотекарей.");
        msgNpcListEmpty = cfg.getString("messages.npc-list-empty",
                "<#DDB300>ⓘ <#FCFCE3>NPC-Библиотекарей не найдено.");
        msgNpcListHeader = cfg.getString("messages.npc-list-header",
                "<#4CAF50>✦ <#E8F5E9>Список NPC-Библиотекарей:");
        msgNpcListEntry = cfg.getString("messages.npc-list-entry",
                "<#81C784>#{id} <#A5D6A7>— {world} <#E8F5E9>{x} {y} {z}");
        msgConfigReloaded = cfg.getString("messages.config-reloaded",
                "<#DDB300>ⓘ <#FCFCE3>Конфигурация перезагружена.");
        msgNoPermission = cfg.getString("messages.no-permission",
                "<#DDB300>ⓘ <#FCFCE3>У вас нет прав для этого.");
    }

    private void loadSounds(@NotNull FileConfiguration cfg) {
        soundOpenMenu = cfg.getString("sounds.open-menu", "item.book.page_turn");
        soundPurchaseSuccess = cfg.getString("sounds.purchase-success", "entity.experience_orb.pickup");
        soundPurchaseError = cfg.getString("sounds.purchase-error", "entity.villager.no");
        soundClickCategory = cfg.getString("sounds.click-category", "item.book.page_turn");
        soundClickBack = cfg.getString("sounds.click-back", "item.book.page_turn");
        soundLevelToggle = cfg.getString("sounds.level-toggle", "ui.button.click");
    }

    private @NotNull List<InfoItemDefinition> loadInfoItems(@Nullable ConfigurationSection items) {
        if (items == null) {
            return List.of();
        }
        List<InfoItemDefinition> result = new ArrayList<>();
        for (String key : items.getKeys(false)) {
            ConfigurationSection item = items.getConfigurationSection(key);
            if (item == null) {
                continue;
            }
            result.add(InfoItemDefinition.builder()
                    .slot(item.getInt("slot", 0))
                    .icon(matchMaterial(item.getString("icon"), Material.PAPER, "gui.info.items." + key + ".icon"))
                    .displayName(item.getString("display-name", key))
                    .lore(item.getStringList("lore"))
                    .build());
        }
        return List.copyOf(result);
    }

    private void loadCategories(@NotNull FileConfiguration cfg) {
        ConfigurationSection root = cfg.getConfigurationSection("categories");
        if (root == null) {
            plugin.getLogger().warning("No 'categories' section in config.yml — the shop will be empty");
            categories = List.of();
            categoryByKey = Map.of();
            return;
        }

        List<CategoryDefinition> loaded = new ArrayList<>();
        Map<String, CategoryDefinition> byKey = new LinkedHashMap<>();

        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            CategoryDefinition category = CategoryDefinition.builder()
                    .key(key)
                    .displayName(section.getString("display-name", key))
                    .icon(matchMaterial(section.getString("icon"), Material.BOOK, "categories." + key + ".icon"))
                    .lore(section.getStringList("lore"))
                    .mainMenuSlot(section.getInt("main-menu-slot", 0))
                    .title(section.getString("title", key))
                    .size(section.getInt("size", 54))
                    .iconSlot(section.getInt("icon-slot", 3))
                    .infoSlot(section.getInt("info-slot", 5))
                    .backSlot(section.getInt("back-slot", 49))
                    .limeSlots(section.getIntegerList("lime-slots"))
                    .greenSlots(section.getIntegerList("green-slots"))
                    .books(loadBooks(key, section.getConfigurationSection("books")))
                    .build();

            loaded.add(category);
            byKey.put(key, category);
        }

        categories = List.copyOf(loaded);
        categoryByKey = Map.copyOf(byKey);

        int totalBooks = categories.stream().mapToInt(c -> c.books().size()).sum();
        plugin.getLogger().info("Loaded " + categories.size() + " categories with " + totalBooks + " books");
    }

    private @NotNull List<BookDefinition> loadBooks(@NotNull String categoryKey,
                                                    @Nullable ConfigurationSection books) {
        if (books == null) {
            return List.of();
        }
        List<BookDefinition> result = new ArrayList<>();
        for (String key : books.getKeys(false)) {
            ConfigurationSection book = books.getConfigurationSection(key);
            if (book == null) {
                continue;
            }

            String enchantmentKey = book.getString("enchantment", key);
            Enchantment enchantment = resolveEnchantment(enchantmentKey);
            if (enchantment == null) {
                plugin.getLogger().warning("Unknown enchantment '" + enchantmentKey
                        + "' for book '" + categoryKey + "." + key + "', skipping");
                continue;
            }

            int maxLevel = Math.max(1, book.getInt("max-level", 1));
            Map<Integer, Double> prices;
            try {
                prices = BookDefinition.readPrices(book, maxLevel);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Book '" + categoryKey + "." + key + "': " + e.getMessage() + ", skipping");
                continue;
            }

            result.add(BookDefinition.builder()
                    .key(key)
                    .enchantment(enchantment)
                    .enchantmentName(book.getString("enchantment-name", key))
                    .slot(book.getInt("slot", 0))
                    .maxLevel(maxLevel)
                    .prices(prices)
                    .description(book.getStringList("description"))
                    .build());
        }
        return List.copyOf(result);
    }

    private @Nullable Enchantment resolveEnchantment(@NotNull String key) {
        NamespacedKey namespacedKey = NamespacedKey.fromString(key.toLowerCase(Locale.ROOT));
        if (namespacedKey == null) {
            return null;
        }
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(namespacedKey);
    }

    private int parseArgb(@NotNull String hex) {
        try {
            return (int) Long.parseLong(hex, 16);
        } catch (NumberFormatException e) {
            plugin.getLogger().warning("Invalid ARGB color '" + hex
                    + "' at 'npc.plate.background-color', using default");
            return DEFAULT_PLATE_BACKGROUND;
        }
    }

    private @NotNull Material matchMaterial(@Nullable String name, @NotNull Material fallback,
                                            @NotNull String path) {
        Material material = name == null ? null : Material.matchMaterial(name);
        if (material == null) {
            plugin.getLogger().warning("Unknown material '" + name + "' at '" + path + "', using " + fallback);
            return fallback;
        }
        return material;
    }

    private static <T> @NotNull List<T> orDefault(@NotNull List<T> list, @NotNull List<T> fallback) {
        return list.isEmpty() ? fallback : list;
    }
}
