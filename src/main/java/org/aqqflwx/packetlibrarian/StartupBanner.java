package org.aqqflwx.packetlibrarian;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static net.kyori.adventure.text.Component.text;

/** A book drawn in the console once the plugin has started. ASCII only, so that any console encoding can show it. */
@UtilityClass
public class StartupBanner {

    private final TextColor COVER = TextColor.color(0x00DB00);
    private final TextColor PAGES = NamedTextColor.WHITE;
    private final TextColor DETAILS = NamedTextColor.GRAY;

    public @NotNull List<Component> lines(@NotNull String version, @NotNull String server, int npcs, int books) {
        return List.of(
                Component.empty(),
                text("   __ __", COVER),
                text().append(text("  |", COVER), text("==", PAGES), text("|", COVER), text("==", PAGES),
                        text("|    PacketLibrarian ", COVER), text("v" + version, PAGES)).build(),
                text().append(text("  |__|__|    ", COVER),
                        text(server + " | NPC: " + npcs + " | Books: " + books, DETAILS)).build(),
                Component.empty());
    }
}
