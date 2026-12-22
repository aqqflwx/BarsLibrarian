package org.aqqflwx.packetlibrarian.config;

import lombok.Builder;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** A static informational item inside the "how it works" menu. */
@Builder
public record InfoItemDefinition(int slot,
                                 @NotNull Material icon,
                                 @NotNull String displayName,
                                 @NotNull List<String> lore) {
}
