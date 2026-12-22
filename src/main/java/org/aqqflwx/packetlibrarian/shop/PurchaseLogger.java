package org.aqqflwx.packetlibrarian.shop;

import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Daily-rotated purchase log ({@code logs/purchases-yyyy-MM-dd.log}).
 * Writes happen off the main thread; files older than the configured
 * retention period are deleted on startup.
 */
public class PurchaseLogger {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String FILE_PREFIX = "purchases-";
    private static final String FILE_SUFFIX = ".log";

    private final JavaPlugin plugin;
    private final MainConfig config;
    private final Path logsDir;

    private BufferedWriter currentWriter;
    private String currentDate;
    private volatile boolean shutdown;

    public PurchaseLogger(@NotNull JavaPlugin plugin, @NotNull MainConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.logsDir = plugin.getDataFolder().toPath().resolve("logs");

        if (config.isLoggingEnabled()) {
            try {
                Files.createDirectories(logsDir);
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to create logs directory", e);
            }
            Bukkit.getScheduler().runTaskAsynchronously(plugin, this::cleanOldLogs);
        }
    }

    public void log(@NotNull String playerName, @NotNull UUID uuid,
                    @NotNull String enchantmentKey, int level,
                    double price, double remainingBalance) {
        if (!config.isLoggingEnabled() || shutdown) {
            return;
        }

        String time = LocalTime.now().format(TIME_FORMAT);
        String date = LocalDate.now().format(DATE_FORMAT);
        String line = String.format("[%s] %s | %s | %s %d | %.0f$ | Баланс: %.0f$",
                time, playerName, uuid, enchantmentKey, level, price, remainingBalance);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(date, line));
    }

    private synchronized void write(@NotNull String date, @NotNull String line) {
        try {
            if (currentWriter == null || !date.equals(currentDate)) {
                closeWriter();
                Path logFile = logsDir.resolve(FILE_PREFIX + date + FILE_SUFFIX);
                currentWriter = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                currentDate = date;
            }
            currentWriter.write(line);
            currentWriter.newLine();
            currentWriter.flush();
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to write purchase log", e);
        }
    }

    public synchronized void close() {
        shutdown = true;
        closeWriter();
    }

    private void closeWriter() {
        if (currentWriter == null) {
            return;
        }
        try {
            currentWriter.close();
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to close purchase log writer", e);
        }
        currentWriter = null;
        currentDate = null;
    }

    private void cleanOldLogs() {
        LocalDate cutoff = LocalDate.now().minusDays(config.getRetentionDays());

        try (DirectoryStream<Path> files = Files.newDirectoryStream(logsDir, FILE_PREFIX + "*" + FILE_SUFFIX)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                String dateStr = name.substring(FILE_PREFIX.length(), name.length() - FILE_SUFFIX.length());
                try {
                    if (LocalDate.parse(dateStr, DATE_FORMAT).isBefore(cutoff)) {
                        Files.delete(file);
                        plugin.getLogger().info("Deleted old purchase log: " + name);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Skipping unrecognized log file: " + name);
                }
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to clean old purchase logs", e);
        }
    }
}
