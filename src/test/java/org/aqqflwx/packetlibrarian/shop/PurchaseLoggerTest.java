package org.aqqflwx.packetlibrarian.shop;

import org.aqqflwx.packetlibrarian.config.MainConfig;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PurchaseLoggerTest {

    @TempDir
    private Path dataFolder;
    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final MainConfig config = mock(MainConfig.class);

    @BeforeEach
    void setUp() {
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(config.getRetentionDays()).thenReturn(7);
    }

    @Test
    void closeWritesEverythingQueuedInOrder() throws IOException {
        // Hold the writer thread in the startup cleanup, so close() is called with a full queue
        Files.createDirectories(dataFolder.resolve("logs"));
        CountDownLatch queued = new CountDownLatch(1);
        when(config.getRetentionDays()).thenAnswer(call -> {
            queued.await();
            Thread.sleep(100);
            return 7;
        });
        when(config.isLoggingEnabled()).thenReturn(true);
        PurchaseLogger logger = new PurchaseLogger(plugin, config);

        for (int i = 0; i < 500; i++) {
            logger.log("player" + i, new UUID(0, i), "sharpness", 1, 3500, 0);
        }
        queued.countDown();
        logger.close();

        List<String> lines = readLog();
        assertEquals(500, lines.size());
        for (int i = 0; i < 500; i++) {
            assertTrue(lines.get(i).contains(" player" + i + " | "), lines.get(i));
        }
    }

    @Test
    void worksWhenLoggingIsEnabledLater() throws IOException {
        when(config.isLoggingEnabled()).thenReturn(false);
        PurchaseLogger logger = new PurchaseLogger(plugin, config);
        logger.log("early", new UUID(0, 0), "mending", 1, 5000, 0);
        assertFalse(Files.exists(dataFolder.resolve("logs")));

        when(config.isLoggingEnabled()).thenReturn(true);
        logger.log("late", new UUID(0, 1), "mending", 1, 5000, 0);
        logger.close();

        List<String> lines = readLog();
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().contains("late"));
    }

    @Test
    void deletesOnlyExpiredLogsOnStartup() throws IOException {
        when(config.isLoggingEnabled()).thenReturn(true);
        Path logs = Files.createDirectories(dataFolder.resolve("logs"));
        Path expired = Files.createFile(logs.resolve("purchases-" + LocalDate.now().minusDays(8) + ".log"));
        Path recent = Files.createFile(logs.resolve("purchases-" + LocalDate.now().minusDays(6) + ".log"));

        new PurchaseLogger(plugin, config).close();

        assertFalse(Files.exists(expired));
        assertTrue(Files.exists(recent));
    }

    /** Reads all files, so a test running across midnight still sees every line. */
    private List<String> readLog() throws IOException {
        List<String> lines = new ArrayList<>();
        try (Stream<Path> files = Files.list(dataFolder.resolve("logs"))) {
            for (Path file : files.sorted().toList()) {
                lines.addAll(Files.readAllLines(file));
            }
        }
        return lines;
    }
}
