package org.aqqflwx.packetlibrarian.util;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@UtilityClass
public class ColorUtil {

    private final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private final Pattern LEGACY_HEX_PATTERN = Pattern.compile("&#([0-9a-fA-F]{6})");

    /**
     * Parses a MiniMessage string. The leading {@code <!italic>} suppresses
     * the vanilla italics applied to custom item names and lore.
     */
    public @NotNull Component parse(@NotNull String text) {
        return MINI_MESSAGE.deserialize("<!italic>" + text);
    }

    /**
     * Parses legacy {@code &}-codes with {@code &#RRGGBB} hex support.
     * Kept for NPC plates whose config historically uses legacy formatting.
     */
    public @NotNull Component parseLegacy(@NotNull String text) {
        Matcher matcher = LEGACY_HEX_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : matcher.group(1).toCharArray()) {
                replacement.append('§').append(c);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(sb);
        String result = sb.toString().replace('&', '§');
        return LegacyComponentSerializer.legacySection().deserialize(result);
    }

    /** Formats a price with thousands separators: {@code 4500 -> "4,500"}. */
    public @NotNull String formatPrice(double price) {
        return String.format(Locale.US, "%,d", Math.round(price));
    }

    public @NotNull String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> String.valueOf(level);
        };
    }
}
