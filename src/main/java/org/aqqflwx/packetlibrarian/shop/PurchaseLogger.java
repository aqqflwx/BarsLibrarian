package org.aqqflwx.packetlibrarian.shop;

import org.aqqflwx.packetlibrarian.config.MainConfig;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Daily-rotated purchase log ({@code logs/purchases-yyyy-MM-dd.log}).
 * All file access happens on one writer thread, in submission order, and
 * {@link #close()} waits for queued entries. Files older than the configured
 * retention period are deleted on startup.
 */
public class PurchaseLogger {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String FILE_PREFIX = "purchases-";
    private static final String FILE_SUFFIX = ".log";
    private static final long CLOSE_TIMEOUT_SECONDS = 5L;

    private final JavaPlugin plugin;
    private final MainConfig config;
    private final Path logsDir;
    private final ExecutorService writerThread = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("PacketLibrarian-purchase-log").daemon().factory());

    // Only touched from the writer thread
    private BufferedWriter currentWriter;
    private String currentDate;

    public PurchaseLogger(@NotNull JavaPlugin plugin, @NotNull MainConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.logsDir = plugin.getDataFolder().toPath().resolve("logs");

        if (config.isLoggingEnabled()) {
            writerThread.execute(this::cleanOldLogs);
        }
    }

    public void log(@NotNull String playerName, @NotNull UUID uuid,
                    @NotNull String enchantmentKey, int level,
                    double price, double remainingBalance) {
        if (!config.isLoggingEnabled() || writerThread.isShutdown()) {
            return;
        }

        String time = LocalTime.now().format(TIME_FORMAT);
        String date = LocalDate.now().format(DATE_FORMAT);
        String line = String.format("[%s] %s | %s | %s %d | %.0f$ | Баланс: %.0f$",
                time, playerName, uuid, enchantmentKey, level, price, remainingBalance);

        writerThread.execute(() -> write(date, line));
    }

    private void write(@NotNull String date, @NotNull String line) {
        try {
            if (currentWriter == null || !date.equals(currentDate)) {
                closeWriter();
                // Logging may have been enabled by a reload, so the folder is not guaranteed to exist
                Files.createDirectories(logsDir);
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

    /** Writes out everything still queued, then closes the file. */
    public void close() {
        if (writerThread.isShutdown()) {
            return;
        }
        writerThread.execute(this::closeWriter);
        writerThread.shutdown();
        try {
            if (!writerThread.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Purchase log was not fully written before shutdown");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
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
        if (!Files.isDirectory(logsDir)) {
            return;
        }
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
