package org.aqqflwx.packetlibrarian;

import com.github.retrooper.packetevents.PacketEvents;
import net.milkbowl.vault.economy.Economy;
import org.aqqflwx.packetlibrarian.command.LibrarianCommand;
import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.aqqflwx.packetlibrarian.gui.GuiClickListener;
import org.aqqflwx.packetlibrarian.gui.GuiManager;
import org.aqqflwx.packetlibrarian.npc.NpcDisplayManager;
import org.aqqflwx.packetlibrarian.npc.NpcInteractListener;
import org.aqqflwx.packetlibrarian.npc.NpcManager;
import org.aqqflwx.packetlibrarian.npc.OrbAnimationManager;
import org.aqqflwx.packetlibrarian.shop.PurchaseLogger;
import org.aqqflwx.packetlibrarian.shop.PurchaseService;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class PacketLibrarian extends JavaPlugin {

    private Economy economy;
    private PurchaseLogger purchaseLogger;
    private NpcManager npcManager;
    private NpcDisplayManager npcDisplayManager;
    private OrbAnimationManager orbAnimationManager;
    private GuiManager guiManager;
    private NpcInteractListener npcInteractListener;

    @Override
    public void onEnable() {
        if (setupEconomy()) {
            start();
            return;
        }
        // The economy plugin may simply be enabled after this one. The first tick runs once
        // every plugin is up, so a provider still missing by then is really missing.
        Bukkit.getScheduler().runTask(this, () -> {
            if (setupEconomy()) {
                start();
                return;
            }
            getLogger().severe("Vault economy provider not found, disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
        });
    }

    private void start() {
        MainConfig config = new MainConfig(this);

        purchaseLogger = new PurchaseLogger(this, config);
        PurchaseService purchaseService = new PurchaseService(economy, config, purchaseLogger);

        npcManager = new NpcManager(this);
        npcManager.loadNpcs();
        npcManager.startTasks();

        npcDisplayManager = new NpcDisplayManager(this, npcManager, config);
        npcDisplayManager.startup();

        orbAnimationManager = new OrbAnimationManager(this, npcManager, config);
        orbAnimationManager.startup();

        guiManager = new GuiManager(this, config, purchaseService);

        npcInteractListener = new NpcInteractListener(this, npcManager, config, guiManager::openMainMenu);
        PacketEvents.getAPI().getEventManager().registerListener(npcInteractListener);

        getServer().getPluginManager().registerEvents(npcManager, this);
        getServer().getPluginManager().registerEvents(npcDisplayManager, this);
        getServer().getPluginManager().registerEvents(orbAnimationManager, this);
        getServer().getPluginManager().registerEvents(
                new GuiClickListener(this, guiManager, purchaseService, npcInteractListener), this);

        LibrarianCommand command = new LibrarianCommand(
                config, npcManager, npcDisplayManager, orbAnimationManager, guiManager);
        PluginCommand librarian = Objects.requireNonNull(getCommand("librarian"),
                "Command 'librarian' is not defined in plugin.yml");
        librarian.setExecutor(command);
        librarian.setTabCompleter(command);

        // Players may already be online after /reload or a plugin manager restart
        Bukkit.getOnlinePlayers().forEach(npcManager::spawnForPlayer);

        printBanner(config);
    }

    private void printBanner(MainConfig config) {
        int books = config.getCategories().stream().mapToInt(category -> category.books().size()).sum();
        StartupBanner.lines(getPluginMeta().getVersion(), getServer().getName() + " " + getServer().getMinecraftVersion(),
                npcManager.getNpcs().size(), books).forEach(getServer().getConsoleSender()::sendMessage);
    }

    @Override
    public void onDisable() {
        if (orbAnimationManager != null) {
            orbAnimationManager.shutdown();
        }
        if (npcDisplayManager != null) {
            npcDisplayManager.shutdown();
        }
        if (guiManager != null) {
            guiManager.closeAllGuis();
        }
        if (npcManager != null) {
            npcManager.stopTasks();
            npcManager.destroyAll();
        }
        if (purchaseLogger != null) {
            purchaseLogger.close();
        }
        if (npcInteractListener != null) {
            // PacketEvents may already be shut down at this point
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(npcInteractListener);
            } catch (Exception e) {
                getLogger().warning("Failed to unregister PacketEvents listener: " + e.getMessage());
            }
            npcInteractListener = null;
        }
    }

    private boolean setupEconomy() {
        RegisteredServiceProvider<Economy> provider =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (provider == null) {
            return false;
        }
        economy = provider.getProvider();
        return true;
    }
}
