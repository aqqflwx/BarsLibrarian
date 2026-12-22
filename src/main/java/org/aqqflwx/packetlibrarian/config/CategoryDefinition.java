package org.aqqflwx.packetlibrarian.config;

import lombok.Builder;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** A shop category: its main-menu icon plus the layout of its own sub-menu. */
@Builder
public record CategoryDefinition(@NotNull String key,
                                 @NotNull String displayName,
                                 @NotNull Material icon,
                                 @NotNull List<String> lore,
                                 int mainMenuSlot,
                                 @NotNull String title,
                                 int size,
                                 int iconSlot,
                                 int infoSlot,
                                 int backSlot,
                                 @NotNull List<Integer> limeSlots,
                                 @NotNull List<Integer> greenSlots,
                                 @NotNull List<BookDefinition> books) {
}
