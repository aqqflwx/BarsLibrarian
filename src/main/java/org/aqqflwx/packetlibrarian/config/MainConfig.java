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
 * Typed view of config.yml, re-read field by field on {@link #reload()}, main thread only.
 * Missing keys fall back to the config.yml bundled in the jar. This only works for getters
 * called without an explicit default, so none of the fixed paths below pass one.
 */
@Getter
public class MainConfig {

    private static final int DEFAULT_PLATE_BACKGROUND = 0xC0101010;

    @Getter(AccessLevel.NONE)
    private final JavaPlugin plugin;
    @Getter(AccessLevel.NONE)
    private final LayoutValidator layout;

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
        this.layout = new LayoutValidator(plugin.getLogger());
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

        loggingEnabled = cfg.getBoolean("logging.enabled");
        retentionDays = Math.max(0, cfg.getInt("logging.retention-days"));

        loadCategories(cfg);
    }

    public @Nullable CategoryDefinition getCategory(@NotNull String key) {
        return categoryByKey.get(key);
    }

    private void loadNpc(@NotNull FileConfiguration cfg) {
        interactionDistance = cfg.getDouble("npc.interaction-distance");

        plateLines = cfg.getStringList("npc.plate.lines");
        if (plateLines.isEmpty()) {
            plateLines = List.of("&fБиблиотекарь");
        }
        plateBgColor = parseArgb(cfg.getString("npc.plate.background-color"));
        plateShadow = cfg.getBoolean("npc.plate.shadow");
        plateSeeThrough = cfg.getBoolean("npc.plate.see-through");
        plateScale = (float) cfg.getDouble("npc.plate.scale");
        plateYOffset = cfg.getDouble("npc.plate.y-offset");
        plateViewDistance = cfg.getDouble("npc.plate.view-distance");

        orbsEnabled = cfg.getBoolean("npc.orbs.enabled");
        orbsCount = Math.clamp(cfg.getInt("npc.orbs.count"), 1, 8);
        orbsRadius = cfg.getDouble("npc.orbs.radius");
        orbsSpeed = cfg.getDouble("npc.orbs.speed");
        if (!(orbsSpeed > 0)) {
            // Seconds per turn is a divisor: zero would send NaN coordinates to clients
            double fallback = cfg.getDefaults().getDouble("npc.orbs.speed");
            plugin.getLogger().warning("'npc.orbs.speed' must be positive, using " + fallback);
            orbsSpeed = fallback;
        }
        orbsYOffset = cfg.getDouble("npc.orbs.y-offset");
        orbsViewDistance = cfg.getDouble("npc.orbs.view-distance");
    }

    private void loadGui(@NotNull FileConfiguration cfg) {
        mainMenuTitle = cfg.getString("gui.main-menu.title");
        mainMenuSize = layout.size(cfg.getInt("gui.main-menu.size"), "gui.main-menu.size");
        mainMenuInfoSlot = layout.slot(cfg.getInt("gui.main-menu.info-slot"),
                mainMenuSize, "gui.main-menu.info-slot");
        mainMenuExitSlot = layout.slot(cfg.getInt("gui.main-menu.exit-slot"),
                mainMenuSize, "gui.main-menu.exit-slot");
        mainMenuExitTexture = cfg.getString("gui.main-menu.exit-texture");
        mainMenuLimeSlots = layout.slots(cfg.getIntegerList("gui.main-menu.lime-slots"),
                mainMenuSize, "gui.main-menu.lime-slots");
        mainMenuGreenSlots = layout.slots(cfg.getIntegerList("gui.main-menu.green-slots"),
                mainMenuSize, "gui.main-menu.green-slots");

        buttonCloseName = cfg.getString("gui.buttons.close-name");
        buttonBackName = cfg.getString("gui.buttons.back-name");
        buttonBackLore = cfg.getStringList("gui.buttons.back-lore");

        infoItemIcon = matchMaterial(cfg.getString("gui.info-item.icon"),
                Material.KNOWLEDGE_BOOK, "gui.info-item.icon");
        infoItemDisplayName = cfg.getString("gui.info-item.display-name");
        infoItemLore = cfg.getStringList("gui.info-item.lore");

        infoTitle = cfg.getString("gui.info.title");
        infoSize = layout.size(cfg.getInt("gui.info.size"), "gui.info.size");
        infoBackSlot = layout.slot(cfg.getInt("gui.info.back-slot"), infoSize, "gui.info.back-slot");
        infoLimeSlots = layout.slots(orDefault(cfg.getIntegerList("gui.info.lime-slots"), mainMenuLimeSlots),
                infoSize, "gui.info.lime-slots");
        infoGreenSlots = layout.slots(orDefault(cfg.getIntegerList("gui.info.green-slots"), mainMenuGreenSlots),
                infoSize, "gui.info.green-slots");
        infoItems = loadInfoItems(cfg.getConfigurationSection("gui.info.items"));

        bookTemplateName = cfg.getString("gui.book-template.name");
        bookTemplateLore = orDefault(cfg.getStringList("gui.book-template.lore"), List.of("{description}"));
        bookTemplateSingleLevelName = cfg.getString("gui.book-template.single-level-name");
        bookTemplateSingleLevelLore = orDefault(cfg.getStringList("gui.book-template.single-level-lore"), bookTemplateLore);
        bookTemplateLoreCanAfford = cfg.getString("gui.book-template.lore-can-afford");
        bookTemplateLoreNoMoney = cfg.getString("gui.book-template.lore-no-money");
        bookTemplateLoreToggleLevel = cfg.getString("gui.book-template.lore-toggle-level");

        levelToggleCooldownMs = cfg.getLong("gui.level-toggle-cooldown-ms");
    }

    private void loadMessages(@NotNull FileConfiguration cfg) {
        msgPurchaseSuccess = cfg.getString("messages.purchase-success");
        msgNoMoney = cfg.getString("messages.purchase-no-money");
        msgInventoryFull = cfg.getString("messages.purchase-inventory-full");
        msgNpcSpawned = cfg.getString("messages.npc-spawned");
        msgNpcRemoved = cfg.getString("messages.npc-removed");
        msgNpcNoneNearby = cfg.getString("messages.npc-none-nearby");
        msgNpcListEmpty = cfg.getString("messages.npc-list-empty");
        msgNpcListHeader = cfg.getString("messages.npc-list-header");
        msgNpcListEntry = cfg.getString("messages.npc-list-entry");
        msgConfigReloaded = cfg.getString("messages.config-reloaded");
        msgNoPermission = cfg.getString("messages.no-permission");
    }

    private void loadSounds(@NotNull FileConfiguration cfg) {
        soundOpenMenu = cfg.getString("sounds.open-menu");
        soundPurchaseSuccess = cfg.getString("sounds.purchase-success");
        soundPurchaseError = cfg.getString("sounds.purchase-error");
        soundClickCategory = cfg.getString("sounds.click-category");
        soundClickBack = cfg.getString("sounds.click-back");
        soundLevelToggle = cfg.getString("sounds.level-toggle");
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
            int slot = layout.slot(item.getInt("slot", 0), infoSize, "gui.info.items." + key + ".slot");
            if (slot == LayoutValidator.NO_SLOT) {
                continue;
            }
            result.add(InfoItemDefinition.builder()
                    .slot(slot)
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
            String path = "categories." + key;
            int size = layout.size(section.getInt("size", 54), path + ".size");
            CategoryDefinition category = CategoryDefinition.builder()
                    .key(key)
                    .displayName(section.getString("display-name", key))
                    .icon(matchMaterial(section.getString("icon"), Material.BOOK, path + ".icon"))
                    .lore(section.getStringList("lore"))
                    .mainMenuSlot(layout.slot(section.getInt("main-menu-slot", 0),
                            mainMenuSize, path + ".main-menu-slot"))
                    .title(section.getString("title", key))
                    .size(size)
                    .iconSlot(layout.slot(section.getInt("icon-slot", 3), size, path + ".icon-slot"))
                    .infoSlot(layout.slot(section.getInt("info-slot", 5), size, path + ".info-slot"))
                    .backSlot(layout.slot(section.getInt("back-slot", size - 5), size, path + ".back-slot"))
                    .limeSlots(layout.slots(section.getIntegerList("lime-slots"), size, path + ".lime-slots"))
                    .greenSlots(layout.slots(section.getIntegerList("green-slots"), size, path + ".green-slots"))
                    .books(loadBooks(key, section.getConfigurationSection("books"), size))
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
                                                    @Nullable ConfigurationSection books,
                                                    int menuSize) {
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

            int slot = layout.slot(book.getInt("slot", 0), menuSize,
                    "categories." + categoryKey + ".books." + key + ".slot");
            if (slot == LayoutValidator.NO_SLOT) {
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
                    .slot(slot)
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
        if (material == null || material.isAir() || !material.isItem()) {
            plugin.getLogger().warning("Unknown item material '" + name + "' at '" + path + "', using " + fallback);
            return fallback;
        }
        return material;
    }

    private static <T> @NotNull List<T> orDefault(@NotNull List<T> list, @NotNull List<T> fallback) {
        return list.isEmpty() ? fallback : list;
    }
}
