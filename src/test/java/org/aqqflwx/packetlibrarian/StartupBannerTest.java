package org.aqqflwx.packetlibrarian;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StartupBannerTest {

    @Test
    void drawsBookWithDetails() {
        List<String> lines = StartupBanner.lines("1.0.0", "Paper 1.21.4", 3, 48).stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList();

        assertEquals(List.of(
                "",
                "   __ __",
                "  |==|==|    PacketLibrarian v1.0.0",
                "  |__|__|    Paper 1.21.4 | NPC: 3 | Books: 48",
                ""), lines);
    }
}
